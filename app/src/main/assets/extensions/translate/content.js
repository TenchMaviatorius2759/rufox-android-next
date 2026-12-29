"use strict";

(() => {
  if (window.__rufoxTranslate) {
    return;
  }
  window.__rufoxTranslate = true;

  const SKIP_TAGS = new Set([
    "SCRIPT", "STYLE", "NOSCRIPT", "TEMPLATE", "CODE", "PRE", "KBD", "SAMP", "VAR",
    "TEXTAREA", "INPUT", "SELECT", "OPTION", "SVG", "MATH", "CANVAS", "IFRAME",
  ]);
  const BLOCK_TAGS = new Set([
    "P", "LI", "H1", "H2", "H3", "H4", "H5", "H6", "BLOCKQUOTE",
    "FIGCAPTION", "DT", "DD", "TD", "TH", "LABEL", "SUMMARY", "CAPTION",
  ]);
  const INLINE_TAGS = new Set([
    "A", "B", "STRONG", "I", "EM", "U", "S", "SPAN", "MARK", "SMALL",
    "SUB", "SUP", "ABBR", "TIME", "CITE", "Q", "INS", "DEL", "BDI", "BDO",
  ]);
  const ATOMIC_INLINE_TAGS = new Set([
    "CODE", "KBD", "SAMP", "VAR", "IMG", "SVG", "BR", "WBR",
    "INPUT", "SELECT", "TEXTAREA", "CANVAS", "IFRAME", "AUDIO", "VIDEO",
  ]);
  const SKIP_SELECTOR =
    '[translate="no"], .notranslate, [contenteditable=""], [contenteditable="true"]';
  const ATTR_SELECTOR = "[placeholder], [title], [aria-label], img[alt]";
  const ATTR_NAMES = ["placeholder", "title", "aria-label", "alt"];
  const LETTER = /\p{L}/u;
  const CONCURRENCY = 3;
  const MAX_CACHE = 2500;
  const VIEWPORT_MARGIN = 360;

  const state = {
    active: false,
    options: null,
    cacheKey: "",
    cache: new Map(),
    originals: new Map(),
    blockOriginals: new Map(),
    attrOriginals: new Map(),
    doneNodes: new WeakSet(),
    doneBlocks: new WeakSet(),
    doneAttrs: new WeakMap(),
    observedMap: new Map(),
    io: null,
    observer: null,
    timer: null,
    drainTimer: null,
    idleQueue: [],
    inFlight: false,
    generation: 0,
  };

  function reportStatus(status, error = "") {
    try {
      browser.runtime.sendMessage({ cmd: "status", state: status, error });
    } catch (_) {
    }
  }

  function escapeHtml(text) {
    return text
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function cacheGet(format, text) {
    return state.cache.get(format + "|" + text);
  }

  function cachePut(format, text, translated) {
    if (!translated) return;
    const key = format + "|" + text;
    if (state.cache.size >= MAX_CACHE) {
      const firstKey = state.cache.keys().next().value;
      if (firstKey !== undefined) state.cache.delete(firstKey);
    }
    state.cache.set(key, translated);
  }

  function isSkippedElement(el) {
    if (!el || el.nodeType !== 1) return true;
    if (SKIP_TAGS.has(el.tagName.toUpperCase())) return true;
    return Boolean(el.closest(SKIP_SELECTOR));
  }

  function isNearViewport(el) {
    if (!el || !el.getBoundingClientRect) return true;
    const rect = el.getBoundingClientRect();
    if (rect.width === 0 && rect.height === 0) return false;
    return rect.bottom >= -VIEWPORT_MARGIN && rect.top <= window.innerHeight + VIEWPORT_MARGIN;
  }

  function isSimpleInlineElement(el) {
    if (!el || el.nodeType !== 1) return false;
    const tag = el.tagName.toUpperCase();
    if (!INLINE_TAGS.has(tag)) return false;
    if (el.matches(SKIP_SELECTOR)) return false;
    for (const child of el.childNodes) {
      if (child.nodeType === 1) return false;
    }
    return LETTER.test(el.textContent || "");
  }

  function buildRichBlockItem(blockEl, maxChars) {
    if (state.doneBlocks.has(blockEl) || isSkippedElement(blockEl)) return null;
    if (blockEl.querySelector("p, li, h1, h2, h3, h4, h5, h6, div, section, article, table, ul, ol, blockquote, pre")) {
      return null;
    }
    const children = Array.from(blockEl.childNodes);
    if (children.length < 2) return null;

    let inlineTranslatableCount = 0;
    let textSegmentCount = 0;
    const slots = [];
    const parts = [];

    for (const child of children) {
      if (child.nodeType === 3) {
        const val = child.nodeValue || "";
        if (LETTER.test(val)) textSegmentCount++;
        parts.push(escapeHtml(val));
      } else if (child.nodeType === 1) {
        const tag = child.tagName.toUpperCase();
        if (isSimpleInlineElement(child)) {
          const idx = slots.length;
          const innerText = child.textContent || "";
          slots.push({
            el: child,
            kind: "text",
            origText: innerText,
            origChildNodes: Array.from(child.childNodes),
          });
          inlineTranslatableCount++;
          textSegmentCount++;
          parts.push('<span data-r="' + idx + '">' + escapeHtml(innerText) + "</span>");
        } else if (ATOMIC_INLINE_TAGS.has(tag) || INLINE_TAGS.has(tag)) {
          const idx = slots.length;
          slots.push({ el: child, kind: "atomic" });
          parts.push('<u data-r="' + idx + '"></u>');
        } else {
          return null;
        }
      }
    }

    if (inlineTranslatableCount === 0 || textSegmentCount < 2) return null;
    const html = parts.join("").trim();
    if (!html || html.length > maxChars || !LETTER.test(html)) return null;

    return {
      kind: "block",
      format: "html",
      el: blockEl,
      slots,
      source: html,
      origChildren: children,
    };
  }

  function applyRichBlockTranslation(item, translatedHtml) {
    if (!translatedHtml || translatedHtml === item.source) {
      state.doneBlocks.add(item.el);
      return;
    }
    const doc = new DOMParser().parseFromString("<div>" + translatedHtml + "</div>", "text/html");
    const container = doc.body && doc.body.firstElementChild;
    if (!container) {
      state.doneBlocks.add(item.el);
      return;
    }

    if (!state.blockOriginals.has(item.el)) {
      state.blockOriginals.set(item.el, {
        origChildren: item.origChildren,
        slots: item.slots.map(s => ({
          el: s.el,
          kind: s.kind,
          origText: s.origText,
          origChildNodes: s.origChildNodes,
        })),
      });
    }

    const usedSlots = new Set();
    const frag = document.createDocumentFragment();

    function appendParsedNodes(parent) {
      for (const node of Array.from(parent.childNodes)) {
        if (node.nodeType === 3) {
          frag.appendChild(document.createTextNode(node.nodeValue || ""));
        } else if (node.nodeType === 1) {
          if (SKIP_TAGS.has(node.tagName.toUpperCase())) continue;
          const rAttr = node.getAttribute("data-r");
          if (rAttr !== null && /^\d+$/.test(rAttr)) {
            const idx = Number(rAttr);
            const slot = item.slots[idx];
            if (slot && !usedSlots.has(idx)) {
              usedSlots.add(idx);
              if (slot.kind === "text") {
                const newText = node.textContent || "";
                if (newText) {
                  if (slot.el.childNodes.length === 1 && slot.el.firstChild.nodeType === 3) {
                    slot.el.firstChild.nodeValue = newText;
                  } else {
                    slot.el.textContent = newText;
                  }
                }
              }
              frag.appendChild(slot.el);
              continue;
            }
          }
          appendParsedNodes(node);
        }
      }
    }

    appendParsedNodes(container);

    for (let i = 0; i < item.slots.length; i++) {
      if (!usedSlots.has(i)) {
        frag.appendChild(document.createTextNode(" "));
        frag.appendChild(item.slots[i].el);
      }
    }

    while (item.el.firstChild) {
      item.el.removeChild(item.el.firstChild);
    }
    item.el.appendChild(frag);
    state.doneBlocks.add(item.el);
    for (const slot of item.slots) {
      for (const child of slot.el.childNodes) {
        if (child.nodeType === 3) state.doneNodes.add(child);
      }
    }
    for (const child of item.el.childNodes) {
      if (child.nodeType === 3) state.doneNodes.add(child);
    }
  }

  function applyTextTranslation(item, translated) {
    state.doneNodes.add(item.node);
    const original = item.node.nodeValue;
    if (!original || !translated || translated === original.trim()) return;
    const lead = original.match(/^\s*/)[0];
    const trail = original.match(/\s*$/)[0];
    if (!state.originals.has(item.node)) {
      state.originals.set(item.node, original);
    }
    item.node.nodeValue = lead + translated + trail;
  }

  function applyAttrTranslation(item, translated) {
    let seen = state.doneAttrs.get(item.el);
    if (!seen) {
      seen = new Set();
      state.doneAttrs.set(item.el, seen);
    }
    seen.add(item.attr);
    const original = item.el.getAttribute(item.attr);
    if (!original || !translated || translated === original.trim()) return;
    let origMap = state.attrOriginals.get(item.el);
    if (!origMap) {
      origMap = new Map();
      state.attrOriginals.set(item.el, origMap);
    }
    if (!origMap.has(item.attr)) {
      origMap.set(item.attr, original);
    }
    item.el.setAttribute(item.attr, translated);
  }

  function applyItemTranslation(item, translated) {
    if (item.kind === "block") {
      applyRichBlockTranslation(item, translated);
    } else if (item.kind === "attr") {
      applyAttrTranslation(item, translated);
    } else {
      applyTextTranslation(item, translated);
    }
  }

  function collectItems(root) {
    const maxChars = (state.options && state.options.limits && state.options.limits.chars) || 3000;
    const blockClaimed = new WeakSet();
    const near = [];
    const far = [];

    const blockCandidates = root.querySelectorAll
      ? root.querySelectorAll("p, li, h1, h2, h3, h4, h5, h6, blockquote, figcaption, dt, dd, td, th, label, summary, caption")
      : [];

    for (const blockEl of blockCandidates) {
      const item = buildRichBlockItem(blockEl, maxChars);
      if (item) {
        blockClaimed.add(blockEl);
        (isNearViewport(blockEl) ? near : far).push(item);
      }
    }

    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
      acceptNode(node) {
        const text = node.nodeValue;
        if (!text || !LETTER.test(text) || state.doneNodes.has(node)) {
          return NodeFilter.FILTER_REJECT;
        }
        const parent = node.parentElement;
        if (!parent || isSkippedElement(parent)) {
          return NodeFilter.FILTER_REJECT;
        }
        let anc = parent;
        while (anc && anc !== root) {
          if (blockClaimed.has(anc) || state.doneBlocks.has(anc)) {
            return NodeFilter.FILTER_REJECT;
          }
          if (BLOCK_TAGS.has(anc.tagName.toUpperCase())) break;
          anc = anc.parentElement;
        }
        return NodeFilter.FILTER_ACCEPT;
      },
    });

    while (walker.nextNode()) {
      const node = walker.currentNode;
      const core = node.nodeValue.trim();
      if (!core || core.length > maxChars) continue;
      const item = {
        kind: "text",
        format: "plain",
        node,
        el: node.parentElement,
        source: core,
      };
      (isNearViewport(node.parentElement) ? near : far).push(item);
    }

    const attrNodes = root.querySelectorAll ? root.querySelectorAll(ATTR_SELECTOR) : [];
    for (const el of attrNodes) {
      if (el.closest(SKIP_SELECTOR)) continue;
      const seen = state.doneAttrs.get(el);
      for (const attr of ATTR_NAMES) {
        if (attr === "alt" && el.tagName.toUpperCase() !== "IMG") continue;
        if (seen && seen.has(attr)) continue;
        const val = el.getAttribute(attr);
        if (!val) continue;
        const trimmed = val.trim();
        if (!trimmed || trimmed.length > 400 || !LETTER.test(trimmed)) continue;
        const item = {
          kind: "attr",
          format: "plain",
          el,
          attr,
          source: trimmed,
        };
        (isNearViewport(el) ? near : far).push(item);
      }
    }

    return { near, far };
  }

  function buildBatches(items, format) {
    const maxTexts = (state.options && state.options.limits && state.options.limits.texts) || 20;
    const maxChars = (state.options && state.options.limits && state.options.limits.chars) || 3000;
    const uniqueMap = new Map();
    for (const item of items) {
      const cached = cacheGet(format, item.source);
      if (cached !== undefined) {
        applyItemTranslation(item, cached);
        continue;
      }
      let bucket = uniqueMap.get(item.source);
      if (!bucket) {
        bucket = [];
        uniqueMap.set(item.source, bucket);
      }
      bucket.push(item);
    }

    const result = [];
    let currentTexts = [];
    let currentBuckets = [];
    let chars = 0;

    for (const [text, bucket] of uniqueMap.entries()) {
      if (text.length > maxChars) continue;
      if (currentTexts.length >= maxTexts || chars + text.length > maxChars) {
        if (currentTexts.length) {
          result.push({ format, texts: currentTexts, buckets: currentBuckets });
        }
        currentTexts = [];
        currentBuckets = [];
        chars = 0;
      }
      currentTexts.push(text);
      currentBuckets.push(bucket);
      chars += text.length;
    }
    if (currentTexts.length) {
      result.push({ format, texts: currentTexts, buckets: currentBuckets });
    }
    return result;
  }

  async function translateBatch(batch, generation) {
    const reply = await browser.runtime.sendMessage({
      cmd: "tr",
      format: batch.format,
      texts: batch.texts,
    });
    if (generation !== state.generation || !state.active) {
      return;
    }
    if (!reply || !reply.ok || !Array.isArray(reply.texts) || reply.texts.length !== batch.texts.length) {
      throw new Error((reply && reply.error) || "bad reply");
    }
    for (let i = 0; i < batch.texts.length; i++) {
      const translated = String(reply.texts[i] || "");
      cachePut(batch.format, batch.texts[i], translated);
      for (const item of batch.buckets[i]) {
        applyItemTranslation(item, translated);
      }
    }
  }

  async function runItems(items, generation) {
    if (!items.length) return null;
    const htmlItems = [];
    const plainItems = [];
    for (const item of items) {
      if (item.format === "html") htmlItems.push(item);
      else plainItems.push(item);
    }
    const queue = buildBatches(htmlItems, "html").concat(buildBatches(plainItems, "plain"));
    if (!queue.length) return null;

    let failed = null;
    const worker = async () => {
      while (queue.length && generation === state.generation && state.active) {
        const next = queue.shift();
        try {
          await translateBatch(next, generation);
        } catch (e) {
          failed = e;
          queue.length = 0;
        }
      }
    };
    await Promise.all(Array.from({ length: Math.min(CONCURRENCY, queue.length) }, worker));
    return failed;
  }

  function setupIntersectionObserver(generation) {
    if (state.io) {
      state.io.disconnect();
      state.io = null;
    }
    state.observedMap.clear();
    if (typeof IntersectionObserver !== "function") return;
    state.io = new IntersectionObserver(
      entries => {
        if (!state.active || generation !== state.generation) return;
        const ready = [];
        for (const entry of entries) {
          if (!entry.isIntersecting) continue;
          const items = state.observedMap.get(entry.target);
          if (items && items.length) {
            ready.push(...items);
            state.observedMap.delete(entry.target);
          }
          state.io.unobserve(entry.target);
        }
        if (ready.length) {
          runItems(ready, generation);
        }
      },
      { rootMargin: "420px 0px" }
    );
  }

  function registerOffscreen(items, generation) {
    if (!items.length) return;
    if (!state.io) {
      runItems(items, generation);
      return;
    }
    for (const item of items) {
      const target = item.el;
      if (!target || target.nodeType !== 1) continue;
      let list = state.observedMap.get(target);
      if (!list) {
        list = [];
        state.observedMap.set(target, list);
        state.io.observe(target);
      }
      list.push(item);
    }
  }

  async function translatePage() {
    if (!document.body) {
      return;
    }
    const nextCacheKey = (state.options && state.options.cacheKey) || "";
    if (nextCacheKey && nextCacheKey !== state.cacheKey) {
      state.cache.clear();
      state.cacheKey = nextCacheKey;
    }
    state.active = true;
    const generation = ++state.generation;
    reportStatus("translating");
    setupIntersectionObserver(generation);

    const { near, far } = collectItems(document.body);
    const failed = await runItems(near, generation);
    if (generation !== state.generation) {
      return;
    }
    const translatedCount = state.originals.size + state.blockOriginals.size + state.attrOriginals.size;
    if (failed && translatedCount === 0) {
      state.active = false;
      reportStatus("error", failed.message || "");
      return;
    }
    reportStatus("translated");
    registerOffscreen(far, generation);
    watch();
  }

  function watch() {
    if (state.observer) {
      return;
    }
    state.observer = new MutationObserver(() => {
      clearTimeout(state.timer);
      state.timer = setTimeout(() => {
        if (!state.active) return;
        const { near, far } = collectItems(document.body);
        if (near.length) runItems(near, state.generation);
        if (far.length) registerOffscreen(far, state.generation);
      }, 650);
    });
    state.observer.observe(document.body, { childList: true, subtree: true });
  }

  function restore(silent) {
    state.generation++;
    state.active = false;
    clearTimeout(state.timer);
    clearTimeout(state.drainTimer);
    if (state.observer) {
      state.observer.disconnect();
      state.observer = null;
    }
    if (state.io) {
      state.io.disconnect();
      state.io = null;
    }
    state.observedMap.clear();

    for (const [blockEl, snap] of state.blockOriginals) {
      for (const slot of snap.slots) {
        if (slot.kind === "text") {
          while (slot.el.firstChild) slot.el.removeChild(slot.el.firstChild);
          for (const cn of slot.origChildNodes) {
            slot.el.appendChild(cn);
          }
          if (slot.el.childNodes.length === 1 && slot.el.firstChild.nodeType === 3) {
            slot.el.firstChild.nodeValue = slot.origText;
          }
        }
      }
      while (blockEl.firstChild) blockEl.removeChild(blockEl.firstChild);
      for (const child of snap.origChildren) {
        blockEl.appendChild(child);
      }
    }
    state.blockOriginals.clear();

    for (const [node, original] of state.originals) {
      node.nodeValue = original;
    }
    state.originals.clear();

    for (const [el, attrMap] of state.attrOriginals) {
      for (const [attr, original] of attrMap) {
        el.setAttribute(attr, original);
      }
    }
    state.attrOriginals.clear();

    state.doneNodes = new WeakSet();
    state.doneBlocks = new WeakSet();
    state.doneAttrs = new WeakMap();
    if (!silent) {
      reportStatus("original");
    }
  }

  browser.runtime.onMessage.addListener(message => {
    if (!message) {
      return;
    }
    if (message.cmd === "restore") {
      restore(false);
      return;
    }
    if (message.cmd === "translate") {
      state.options = message;
      if (state.active) {
        restore(true);
      }
      translatePage();
      return;
    }
    if (message.cmd === "toggle") {
      state.options = message;
      if (state.active) {
        restore(false);
      } else {
        translatePage();
      }
    }
  });
})();
