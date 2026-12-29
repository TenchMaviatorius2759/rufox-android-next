(() => {
    "use strict";
    if (document.contentType && document.contentType !== "text/html" && document.contentType !== "application/xhtml+xml") {
        return;
    }

    const STYLE_ID = "rufox-chromedark-base";
    const VEIL_STYLE_ID = "rufox-chromedark-veil";
    const ATTR_MARK = "data-rufox-cd";
    const READY_ATTR = "data-rufox-cd-ready";
    const CACHE_KEY = "__rufox_argon_native_dark_v5";
    const DISABLED_CACHE_KEY = "__rufox_argon_disabled_v5";
    const MODE_CACHE_KEY = "__rufox_argon_mode_v5";
    const CFG_STORAGE_KEY = "rufoxArgonDarkCfg_v5";
    const SKIP_TAGS = new Set([
        "SCRIPT", "STYLE", "NOSCRIPT", "LINK", "META", "HEAD", "TITLE",
        "IMG", "VIDEO", "AUDIO", "CANVAS", "PICTURE", "SOURCE", "IFRAME",
        "OBJECT", "EMBED", "BR", "WBR", "TRACK", "MAP", "AREA"
    ]);
    const BORDER_SIDES = [
        ["borderTopWidth", "borderTopColor", "border-top-color", "bt0"],
        ["borderRightWidth", "borderRightColor", "border-right-color", "br0"],
        ["borderBottomWidth", "borderBottomColor", "border-bottom-color", "bb0"],
        ["borderLeftWidth", "borderLeftColor", "border-left-color", "bl0"]
    ];
    const DARK_CLASSES = [
        "dark", "dark-theme", "theme-dark", "dark-mode", "night-mode",
        "theme_dark", "b-page_theme_dark", "ym-dark-theme", "Theme_color_yandex-dark"
    ];
    const CHUNK_SYNC_LIMIT = 1600;
    const CHUNK_FRAME_LIMIT = 550;

    let cfg = { enabled: false, amoled: false, disabledFor: [], nativeDarkHosts: [] };
    let cfgLoaded = false;
    let active = false;
    let observer = null;
    let scanScheduled = false;
    let ownMutated = new Set();
    let ownClearTimer = 0;
    let pendingNodes = new Set();

    function markOwnMutated(el) {
        if (!el) return;
        ownMutated.add(el);
        if (!ownClearTimer) {
            ownClearTimer = setTimeout(() => {
                ownClearTimer = 0;
                ownMutated.clear();
            }, 0);
        }
    }
    let walkQueue = [];
    let walkRafId = 0;
    let sheetWaitTimer = 0;
    let verifyTimers = [];
    const touchedNodes = new Set();
    const bgCache = new Map();
    const amoledBgCache = new Map();
    const fgCache = new Map();
    const borderCache = new Map();

    function installEarlyVeil() {
        if (window !== window.top) return;
        if (document.readyState !== "loading") return;
        let knownNative = false;
        let knownDisabled = false;
        let savedMode = "";
        try {
            knownNative = sessionStorage.getItem(CACHE_KEY) === "1";
            knownDisabled = sessionStorage.getItem(DISABLED_CACHE_KEY) === "1";
            savedMode = sessionStorage.getItem(MODE_CACHE_KEY) || "";
        } catch {}
        if (knownNative || knownDisabled) return;
        const root = document.documentElement;
        if (!root || root.hasAttribute(READY_ATTR) || document.getElementById(VEIL_STYLE_ID)) return;
        const veilBg = savedMode === "amoled" ? "#000000" : "#121214";
        const veil = document.createElement("style");
        veil.id = VEIL_STYLE_ID;
        veil.textContent = `
            html:not([${READY_ATTR}])::after {
                content: "" !important;
                display: block !important;
                position: fixed !important;
                inset: 0 !important;
                background: ${veilBg} !important;
                z-index: 2147483647 !important;
                pointer-events: none !important;
                animation: rufox-veil-expire 1ms step-end 2200ms forwards !important;
            }
            @keyframes rufox-veil-expire {
                to { visibility: hidden; }
            }
        `;
        (document.head || root).appendChild(veil);
    }

    function markReady() {
        const root = document.documentElement;
        if (root && !root.hasAttribute(READY_ATTR)) {
            root.setAttribute(READY_ATTR, "1");
        }
        const veil = document.getElementById(VEIL_STYLE_ID);
        if (veil) veil.remove();
    }

    function normalizeHost(h) {
        return (h || "").toLowerCase().replace(/^www\./, "").trim();
    }

    function isHostInList(host, list) {
        const clean = normalizeHost(host);
        if (!clean || !Array.isArray(list)) return false;
        for (const item of list) {
            const rule = normalizeHost(String(item));
            if (rule && (clean === rule || clean.endsWith("." + rule))) return true;
        }
        return false;
    }

    function srgbToLinear(c) {
        const v = c / 255;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    function linearToSrgb(v) {
        const clamped = v < 0 ? 0 : v > 1 ? 1 : v;
        const s = clamped <= 0.0031308 ? 12.92 * clamped : 1.055 * Math.pow(clamped, 1 / 2.4) - 0.055;
        return Math.round(Math.max(0, Math.min(255, s * 255)));
    }

    function relativeLuminance(r, g, b) {
        return 0.2126 * srgbToLinear(r) + 0.7152 * srgbToLinear(g) + 0.0722 * srgbToLinear(b);
    }

    function contrastRatio(rgb1, rgb2) {
        const l1 = relativeLuminance(rgb1[0], rgb1[1], rgb1[2]);
        const l2 = relativeLuminance(rgb2[0], rgb2[1], rgb2[2]);
        const hi = Math.max(l1, l2);
        const lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    function rgbToLab(r, g, b) {
        const rl = srgbToLinear(r);
        const gl = srgbToLinear(g);
        const bl = srgbToLinear(b);
        const x = (0.4124564 * rl + 0.3575761 * gl + 0.1804375 * bl) / 0.95047;
        const y = 0.2126729 * rl + 0.7151522 * gl + 0.0721750 * bl;
        const z = (0.0193339 * rl + 0.1191920 * gl + 0.9503041 * bl) / 1.08883;
        const f = (t) => (t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116);
        const fx = f(x);
        const fy = f(y);
        const fz = f(z);
        return [116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)];
    }

    function labToRgb(L, a, b) {
        const fy = (L + 16) / 116;
        const fx = a / 500 + fy;
        const fz = fy - b / 200;
        const finv = (t) => {
            const t3 = t * t * t;
            return t3 > 0.008856 ? t3 : (t - 16 / 116) / 7.787;
        };
        const x = 0.95047 * finv(fx);
        const y = finv(fy);
        const z = 1.08883 * finv(fz);
        const rl = 3.2404542 * x - 1.5371385 * y - 0.4985314 * z;
        const gl = -0.9692660 * x + 1.8760108 * y + 0.0415560 * z;
        const bl = 0.0556434 * x - 0.2040259 * y + 1.0572252 * z;
        return [linearToSrgb(rl), linearToSrgb(gl), linearToSrgb(bl)];
    }

    function adjustGray(rgb) {
        const [r, g, b] = rgb;
        if (Math.abs(r - g) <= 2 && Math.abs(g - b) <= 2 && r >= 18 && r <= 32) {
            const lifted = Math.min(36, Math.round(r + (r - 18) * 0.25));
            return [lifted, lifted, lifted];
        }
        return rgb;
    }

    function parseRgb(str) {
        if (!str || str === "transparent" || str === "none") return null;
        const m = str.match(/rgba?\(\s*([\d.]+)\s*[,\s]\s*([\d.]+)\s*[,\s]\s*([\d.]+)(?:\s*[,/]\s*([\d.]+))?\s*\)/i);
        if (!m) return null;
        const a = m[4] !== undefined ? parseFloat(m[4]) : 1;
        if (a <= 0.01) return null;
        return [parseFloat(m[1]), parseFloat(m[2]), parseFloat(m[3]), a];
    }

    function formatRgba(nr, ng, nb, alpha) {
        return alpha >= 0.995
            ? `rgb(${nr}, ${ng}, ${nb})`
            : `rgba(${nr}, ${ng}, ${nb}, ${alpha.toFixed(3)})`;
    }

    function invertBackgroundColor(raw, amoled) {
        const cache = amoled ? amoledBgCache : bgCache;
        if (cache.has(raw)) return cache.get(raw);
        const rgba = parseRgb(raw);
        if (!rgba) {
            cache.set(raw, null);
            return null;
        }
        const [r, g, b, alpha] = rgba;
        const [L, a, lb] = rgbToLab(r, g, b);
        const minLightL = amoled ? 52 : 55;
        if (L < minLightL) {
            cache.set(raw, null);
            return null;
        }
        let nextL;
        if (amoled) {
            nextL = Math.max(0, Math.min(100 - L, 100));
        } else {
            nextL = Math.max(8, Math.min(110 - L, 100));
        }
        let rgb = labToRgb(nextL, a * 0.80, lb * 0.80);
        if (!amoled) {
            rgb = adjustGray(rgb);
        }
        const out = formatRgba(rgb[0], rgb[1], rgb[2], alpha);
        if (cache.size > 3000) cache.clear();
        cache.set(raw, out);
        return out;
    }

    function invertForegroundColor(raw) {
        if (fgCache.has(raw)) return fgCache.get(raw);
        const rgba = parseRgb(raw);
        if (!rgba) {
            fgCache.set(raw, null);
            return null;
        }
        const [r, g, b, alpha] = rgba;
        const [L, a, lb] = rgbToLab(r, g, b);
        if (L > 64) {
            fgCache.set(raw, null);
            return null;
        }
        let nextL = Math.max(70, Math.min(110 - L, 95));
        let rgb = labToRgb(nextL, a * 0.88, lb * 0.88);
        const canvasRef = [18, 18, 20];
        let guard = 0;
        while (contrastRatio(rgb, canvasRef) < 4.5 && nextL < 96 && guard < 6) {
            nextL = Math.min(96, nextL + 5);
            rgb = labToRgb(nextL, a * 0.82, lb * 0.82);
            guard += 1;
        }
        const out = formatRgba(rgb[0], rgb[1], rgb[2], alpha);
        if (fgCache.size > 3000) fgCache.clear();
        fgCache.set(raw, out);
        return out;
    }

    function invertBorderColor(raw) {
        if (borderCache.has(raw)) return borderCache.get(raw);
        const rgba = parseRgb(raw);
        if (!rgba) {
            borderCache.set(raw, null);
            return null;
        }
        const [r, g, b, alpha] = rgba;
        const [L, a, lb] = rgbToLab(r, g, b);
        if (L < 42) {
            borderCache.set(raw, null);
            return null;
        }
        const nextL = Math.max(18, Math.min(44, 16 + (100 - L) * 0.34));
        const rgb = labToRgb(nextL, a * 0.70, lb * 0.70);
        const out = formatRgba(rgb[0], rgb[1], rgb[2], alpha);
        if (borderCache.size > 2000) borderCache.clear();
        borderCache.set(raw, out);
        return out;
    }

    function invertGradientIfLight(bgImage, amoled) {
        if (!bgImage || bgImage === "none" || bgImage.includes("url(")) return null;
        if (!/(?:linear|radial|conic)-gradient\(/i.test(bgImage)) return null;
        let replaced = false;
        const next = bgImage.replace(/rgba?\([^)]+\)/gi, (match) => {
            const inv = invertBackgroundColor(match, amoled);
            if (inv) {
                replaced = true;
                return inv;
            }
            return match;
        });
        return replaced ? next : null;
    }

    function hasDarkRootAttributes() {
        const root = document.documentElement;
        const body = document.body;
        if (!root) return false;
        for (const cls of DARK_CLASSES) {
            if (root.classList.contains(cls) || (body && body.classList.contains(cls))) {
                return true;
            }
        }
        if (root.hasAttribute("dark") || (body && body.hasAttribute("dark"))) {
            return true;
        }
        const rTheme = (root.dataset.theme || "").toLowerCase();
        const bTheme = (body && body.dataset.theme ? body.dataset.theme : "").toLowerCase();
        const strictDark = (v) => Boolean(v) && !v.includes("light") && /(?:^|[-_\s])dark(?:$|[-_\s])/.test(v);
        if (strictDark(rTheme) || strictDark(bTheme)) return true;
        if (
            root.dataset.colorMode === "dark" ||
            root.dataset.colorScheme === "dark" ||
            root.dataset.bsTheme === "dark" ||
            (body && (body.dataset.colorScheme === "dark" || body.dataset.bsTheme === "dark"))
        ) {
            return true;
        }
        return false;
    }

    function sampleNativeTheme() {
        const ownStyle = document.getElementById(STYLE_ID);
        const veilStyle = document.getElementById(VEIL_STYLE_ID);
        const prevDisabled = ownStyle ? ownStyle.disabled : false;
        const prevVeilDisabled = veilStyle ? veilStyle.disabled : false;
        if (ownStyle) ownStyle.disabled = true;
        if (veilStyle) veilStyle.disabled = true;

        const savedInline = new Map();
        const suspendOwnInline = (el) => {
            if (!el || savedInline.has(el)) return;
            const bgAttr = ATTR_MARK + "-bg0";
            const fgAttr = ATTR_MARK + "-fg0";
            const hasBg = el.hasAttribute(bgAttr);
            const hasFg = el.hasAttribute(fgAttr);
            if (!hasBg && !hasFg) return;
            savedInline.set(el, [
                hasBg,
                hasBg ? el.style.getPropertyValue("background-color") : "",
                hasBg ? el.style.getPropertyPriority("background-color") : "",
                hasFg,
                hasFg ? el.style.getPropertyValue("color") : "",
                hasFg ? el.style.getPropertyPriority("color") : ""
            ]);
            if (hasBg) {
                const origBg = el.getAttribute(bgAttr);
                if (origBg) el.style.setProperty("background-color", origBg);
                else el.style.removeProperty("background-color");
            }
            if (hasFg) {
                const origFg = el.getAttribute(fgAttr);
                if (origFg) el.style.setProperty("color", origFg);
                else el.style.removeProperty("color");
            }
        };

        let canvasL = null;
        let darkSamples = 0;
        let lightSamples = 0;

        try {
            const rootTargets = [document.body, document.documentElement];
            for (const el of rootTargets) {
                if (!el) continue;
                markOwnMutated(el);
                suspendOwnInline(el);
                const cs = getComputedStyle(el);
                const rgba = parseRgb(cs.backgroundColor);
                if (rgba && rgba[3] > 0.7) {
                    const [L] = rgbToLab(rgba[0], rgba[1], rgba[2]);
                    canvasL = L;
                    break;
                }
            }

            const w = window.innerWidth || 0;
            const h = window.innerHeight || 0;
            if (w >= 64 && h >= 64 && typeof document.elementFromPoint === "function") {
                const cols = 4;
                const rows = 4;
                const stepX = w / cols;
                const stepY = h / rows;
                for (let ry = 0; ry < rows; ry++) {
                    const y = Math.floor(stepY * (ry + 0.5));
                    for (let cx = 0; cx < cols; cx++) {
                        const x = Math.floor(stepX * (cx + 0.5));
                        const hit = document.elementFromPoint(x, y);
                        if (!hit || hit.tagName === "IMG" || hit.tagName === "VIDEO") {
                            continue;
                        }
                        let cur = hit;
                        let depth = 0;
                        let resolvedBg = null;
                        while (cur && depth < 14) {
                            markOwnMutated(cur);
                            suspendOwnInline(cur);
                            const st = getComputedStyle(cur);
                            const rgba = parseRgb(st.backgroundColor);
                            if (rgba && rgba[3] >= 0.85) {
                                resolvedBg = rgba;
                                break;
                            }
                            if (cur === document.body || cur === document.documentElement) break;
                            cur = cur.parentElement;
                            depth += 1;
                        }
                        if (resolvedBg) {
                            const [L] = rgbToLab(resolvedBg[0], resolvedBg[1], resolvedBg[2]);
                            if (L < 38) darkSamples += 1;
                            else if (L > 56) lightSamples += 1;
                        } else if (hit !== document.documentElement && hit !== document.body) {
                            suspendOwnInline(hit);
                            const fgRgba = parseRgb(getComputedStyle(hit).color);
                            if (fgRgba) {
                                const [fgL] = rgbToLab(fgRgba[0], fgRgba[1], fgRgba[2]);
                                if (fgL > 65) darkSamples += 1;
                                else if (fgL < 42) lightSamples += 1;
                            }
                        }
                    }
                }
            }
        } finally {
            for (const [el, rec] of savedInline.entries()) {
                markOwnMutated(el);
                if (rec[0]) {
                    if (rec[1]) el.style.setProperty("background-color", rec[1], rec[2]);
                    else el.style.removeProperty("background-color");
                }
                if (rec[3]) {
                    if (rec[4]) el.style.setProperty("color", rec[4], rec[5]);
                    else el.style.removeProperty("color");
                }
            }
            if (ownStyle) ownStyle.disabled = prevDisabled;
            if (veilStyle) veilStyle.disabled = prevVeilDisabled;
        }

        return { canvasL, darkSamples, lightSamples };
    }

    function hasVerifiedNativeDark() {
        const { canvasL, darkSamples, lightSamples } = sampleNativeTheme();
        if (darkSamples > 0 && darkSamples >= lightSamples * 2) {
            return true;
        }
        if (lightSamples > 0 && lightSamples > darkSamples) {
            return false;
        }
        if (canvasL !== null) {
            if (canvasL < 38) return true;
            if (canvasL >= 58) return false;
        }
        if (hasDarkRootAttributes()) {
            return canvasL === null || canvasL < 58;
        }
        const meta = document.querySelector('meta[name="color-scheme"]');
        if (meta) {
            const content = (meta.content || "").trim().toLowerCase().replace(/\s+/g, " ");
            if (content === "dark" || content === "only dark") {
                return canvasL === null || canvasL < 58;
            }
        }
        const root = document.documentElement;
        if (root) {
            const scheme = (getComputedStyle(root).colorScheme || "").trim().toLowerCase().replace(/\s+/g, " ");
            if (scheme === "dark" || scheme === "only dark") {
                return canvasL === null || canvasL < 58;
            }
        }
        return false;
    }

    function reportNativeDark() {
        if (window !== window.top) return;
        try { sessionStorage.setItem(CACHE_KEY, "1"); } catch {}
        if (location.hostname && typeof browser !== "undefined" && browser.runtime?.sendMessage) {
            try {
                browser.runtime.sendMessage({ type: "rememberNativeDark", host: location.hostname }).catch(() => {});
            } catch {}
        }
    }

    function reportLightSite() {
        if (window !== window.top) return;
        try { sessionStorage.removeItem(CACHE_KEY); } catch {}
        if (location.hostname && typeof browser !== "undefined" && browser.runtime?.sendMessage) {
            try {
                browser.runtime.sendMessage({ type: "forgetNativeDark", host: location.hostname }).catch(() => {});
            } catch {}
        }
    }

    function installBaseStyle(amoled) {
        let style = document.getElementById(STYLE_ID);
        if (!style) {
            style = document.createElement("style");
            style.id = STYLE_ID;
            (document.head || document.documentElement).appendChild(style);
        }
        const bg = amoled ? "#000000" : "#121214";
        const surface = amoled ? "#0B0B0D" : "#1B1B1F";
        const border = amoled ? "#222226" : "#2E2E35";
        style.textContent = `
            :root { color-scheme: dark !important; }
            html, body { background-color: ${bg} !important; color: #E8EAED !important; }
            input, textarea, select {
                background-color: ${surface};
                color: #E8EAED;
                border-color: ${border};
            }
            ::placeholder { color: #9AA0A6 !important; }
            a { color: #8AB4F8; }
            a:visited { color: #C58AF9; }
            img, video, picture, canvas { filter: none !important; }
            [${ATTR_MARK}-svg="1"] { filter: invert(0.88) hue-rotate(180deg) !important; }
        `;
    }

    function processElement(el) {
        if (!active || !(el instanceof Element)) return;
        if (SKIP_TAGS.has(el.tagName)) return;
        if (el.id === STYLE_ID || el.id === VEIL_STYLE_ID) return;

        if (el.tagName === "SVG" || el.tagName === "svg") {
            const rect = el.getBoundingClientRect();
            if (rect.width > 0 && rect.width <= 48 && rect.height > 0 && rect.height <= 48) {
                const cs = getComputedStyle(el);
                const fillRgba = parseRgb(cs.fill) || parseRgb(cs.color) || parseRgb(cs.stroke);
                if (fillRgba) {
                    const [L] = rgbToLab(fillRgba[0], fillRgba[1], fillRgba[2]);
                    if (L < 38) {
                        markOwnMutated(el);
                        el.setAttribute(ATTR_MARK + "-svg", "1");
                        touchedNodes.add(el);
                    }
                }
            }
            return;
        }

        const cs = getComputedStyle(el);
        const bgInv = invertBackgroundColor(cs.backgroundColor, cfg.amoled);
        const gradInv = invertGradientIfLight(cs.backgroundImage, cfg.amoled);
        const fgInv = invertForegroundColor(cs.color);

        let changed = false;
        if (bgInv) {
            markOwnMutated(el);
            if (!el.hasAttribute(ATTR_MARK + "-bg0")) {
                el.setAttribute(ATTR_MARK + "-bg0", el.style.getPropertyValue("background-color"));
            }
            el.style.setProperty("background-color", bgInv, "important");
            changed = true;
        }
        if (gradInv) {
            markOwnMutated(el);
            if (!el.hasAttribute(ATTR_MARK + "-bgi0")) {
                el.setAttribute(ATTR_MARK + "-bgi0", el.style.getPropertyValue("background-image"));
            }
            el.style.setProperty("background-image", gradInv, "important");
            changed = true;
        }
        if (fgInv) {
            markOwnMutated(el);
            if (!el.hasAttribute(ATTR_MARK + "-fg0")) {
                el.setAttribute(ATTR_MARK + "-fg0", el.style.getPropertyValue("color"));
            }
            el.style.setProperty("color", fgInv, "important");
            changed = true;
        }
        for (const [wProp, cProp, cssProp, attrKey] of BORDER_SIDES) {
            if (cs[wProp] && cs[wProp] !== "0px") {
                const bInv = invertBorderColor(cs[cProp]);
                if (bInv) {
                    markOwnMutated(el);
                    if (!el.hasAttribute(ATTR_MARK + "-" + attrKey)) {
                        el.setAttribute(ATTR_MARK + "-" + attrKey, el.style.getPropertyValue(cssProp));
                    }
                    el.style.setProperty(cssProp, bInv, "important");
                    changed = true;
                }
            }
        }
        if (changed) {
            markOwnMutated(el);
            el.setAttribute(ATTR_MARK, "1");
            touchedNodes.add(el);
        }
        if (el.shadowRoot) {
            enqueueSubtree(el.shadowRoot);
        }
    }

    function drainWalkQueue(budget) {
        let processed = 0;
        while (active && walkQueue.length > 0 && processed < budget) {
            const walker = walkQueue[0];
            const node = walker.nextNode();
            if (!node) {
                walkQueue.shift();
                continue;
            }
            processElement(node);
            processed += 1;
        }
        if (active && walkQueue.length > 0 && !walkRafId) {
            walkRafId = requestAnimationFrame(() => {
                walkRafId = 0;
                drainWalkQueue(CHUNK_FRAME_LIMIT);
            });
        }
    }

    function enqueueSubtree(root) {
        if (!active || !root) return;
        if (root instanceof Element) processElement(root);
        const walker = document.createTreeWalker(root, NodeFilter.SHOW_ELEMENT);
        walkQueue.push(walker);
        drainWalkQueue(CHUNK_SYNC_LIMIT);
    }

    function flushPending() {
        scanScheduled = false;
        if (!active) {
            pendingNodes.clear();
            return;
        }
        const batch = Array.from(pendingNodes);
        pendingNodes.clear();
        for (const n of batch) {
            if (n.isConnected) enqueueSubtree(n);
        }
    }

    function scheduleSubtree(node) {
        if (!active || !node) return;
        pendingNodes.add(node);
        if (!scanScheduled) {
            scanScheduled = true;
            requestAnimationFrame(flushPending);
        }
    }

    function restoreProp(el, attrSuffix, cssProp) {
        const attr = ATTR_MARK + "-" + attrSuffix;
        if (el.hasAttribute(attr)) {
            const orig = el.getAttribute(attr);
            if (orig) el.style.setProperty(cssProp, orig);
            else el.style.removeProperty(cssProp);
            el.removeAttribute(attr);
        }
    }

    function clearVerifyTimers() {
        for (const id of verifyTimers) clearTimeout(id);
        verifyTimers = [];
    }

    function disableDark() {
        active = false;
        clearVerifyTimers();
        observer?.disconnect();
        observer = null;
        pendingNodes.clear();
        walkQueue = [];
        if (walkRafId) {
            cancelAnimationFrame(walkRafId);
            walkRafId = 0;
        }
        const style = document.getElementById(STYLE_ID);
        if (style) style.remove();
        for (const el of touchedNodes) {
            if (!el.isConnected) continue;
            markOwnMutated(el);
            restoreProp(el, "bg0", "background-color");
            restoreProp(el, "bgi0", "background-image");
            restoreProp(el, "fg0", "color");
            restoreProp(el, "bt0", "border-top-color");
            restoreProp(el, "br0", "border-right-color");
            restoreProp(el, "bb0", "border-bottom-color");
            restoreProp(el, "bl0", "border-left-color");
            el.removeAttribute(ATTR_MARK);
            el.removeAttribute(ATTR_MARK + "-svg");
        }
        touchedNodes.clear();
        markReady();
    }

    function hasPendingStylesheets() {
        const links = document.querySelectorAll('link[rel="stylesheet"]');
        for (const link of links) {
            if (link.disabled) continue;
            if (!link.sheet) return true;
        }
        return false;
    }

    function evaluateWhenStylesReady(forceRestyle = false) {
        if (!cfgLoaded) return;
        if (!cfg.enabled || isHostInList(location.hostname, cfg.disabledFor)) {
            disableDark();
            return;
        }
        if (document.readyState === "interactive" && hasPendingStylesheets() && !sheetWaitTimer) {
            sheetWaitTimer = setTimeout(() => {
                sheetWaitTimer = 0;
                evaluateAndApply(forceRestyle);
            }, 420);
            return;
        }
        if (sheetWaitTimer) {
            clearTimeout(sheetWaitTimer);
            sheetWaitTimer = 0;
        }
        evaluateAndApply(forceRestyle);
    }

    function schedulePostHydrationChecks() {
        clearVerifyTimers();
        for (const delay of [320, 1050]) {
            verifyTimers.push(
                setTimeout(() => {
                    if (!cfgLoaded || !cfg.enabled || isHostInList(location.hostname, cfg.disabledFor)) return;
                    if (document.body && hasVerifiedNativeDark()) {
                        reportNativeDark();
                        disableDark();
                    } else if (active && document.body) {
                        scheduleSubtree(document.body);
                    }
                }, delay)
            );
        }
    }

    function evaluateAndApply(forceRestyle = false) {
        if (!cfgLoaded) return;
        if (!cfg.enabled || isHostInList(location.hostname, cfg.disabledFor)) {
            disableDark();
            return;
        }
        if (document.body && hasVerifiedNativeDark()) {
            reportNativeDark();
            disableDark();
            return;
        }

        if (forceRestyle && active) {
            disableDark();
        }
        const wasActive = active;
        active = true;
        reportLightSite();
        installBaseStyle(cfg.amoled);
        if (document.body) {
            enqueueSubtree(document.body);
        }
        markReady();
        schedulePostHydrationChecks();

        if (!wasActive && !observer && document.documentElement) {
            observer = new MutationObserver((mutations) => {
                if (!active) return;
                let rootAttrChanged = false;
                for (const m of mutations) {
                    if (m.type === "attributes") {
                        if (m.attributeName === "style" && ownMutated.has(m.target)) {
                            continue;
                        }
                        if (m.target === document.documentElement || m.target === document.body) {
                            rootAttrChanged = true;
                        } else if (m.target instanceof Element) {
                            scheduleSubtree(m.target);
                        }
                    } else if (m.type === "childList") {
                        for (const added of m.addedNodes) {
                            if (added instanceof Element) {
                                processElement(added);
                                if (added.childElementCount > 0) {
                                    scheduleSubtree(added);
                                }
                            }
                        }
                    }
                }
                if (rootAttrChanged) {
                    if (hasVerifiedNativeDark()) {
                        reportNativeDark();
                        disableDark();
                        return;
                    }
                    if (document.body) {
                        scheduleSubtree(document.body);
                    }
                }
            });
            observer.observe(document.documentElement, {
                childList: true,
                subtree: true,
                attributes: true,
                attributeFilter: ["class", "style", "dark", "data-theme", "data-color-mode", "data-color-scheme", "data-bs-theme"]
            });
        }
    }

    function onConfigUpdated(nextCfg) {
        if (!nextCfg) return;
        cfgLoaded = true;
        const amoledChanged = cfg.amoled !== Boolean(nextCfg.amoled);
        cfg = {
            enabled: Boolean(nextCfg.enabled),
            amoled: Boolean(nextCfg.amoled),
            disabledFor: Array.isArray(nextCfg.disabledFor) ? nextCfg.disabledFor : [],
            nativeDarkHosts: Array.isArray(nextCfg.nativeDarkHosts) ? nextCfg.nativeDarkHosts : []
        };
        if (!cfg.enabled || isHostInList(location.hostname, cfg.disabledFor)) {
            try {
                sessionStorage.setItem(DISABLED_CACHE_KEY, "1");
            } catch {}
            disableDark();
            return;
        }
        try {
            sessionStorage.removeItem(DISABLED_CACHE_KEY);
            sessionStorage.setItem(MODE_CACHE_KEY, cfg.amoled ? "amoled" : "dark");
        } catch {}
        if (document.readyState !== "loading") {
            evaluateWhenStylesReady(amoledChanged);
        }
    }

    installEarlyVeil();
    setTimeout(markReady, 2200);

    document.addEventListener("load", (ev) => {
        const t = ev && ev.target;
        if (t && t.tagName === "LINK" && t.rel === "stylesheet" && cfgLoaded && cfg.enabled) {
            if (sheetWaitTimer && !hasPendingStylesheets()) {
                clearTimeout(sheetWaitTimer);
                sheetWaitTimer = 0;
                evaluateAndApply(false);
            } else if (active && document.body) {
                if (hasVerifiedNativeDark()) {
                    reportNativeDark();
                    disableDark();
                } else {
                    enqueueSubtree(document.body);
                }
            }
        }
    }, true);

    document.addEventListener("DOMContentLoaded", () => {
        evaluateWhenStylesReady(false);
    }, { once: true });

    window.addEventListener("load", () => {
        if (sheetWaitTimer) {
            clearTimeout(sheetWaitTimer);
            sheetWaitTimer = 0;
        }
        if (cfgLoaded && cfg.enabled && !isHostInList(location.hostname, cfg.disabledFor)) {
            evaluateAndApply(false);
        } else if (cfgLoaded) {
            markReady();
        }
    }, { once: true });

    window.addEventListener("popstate", () => {
        if (cfg.enabled) setTimeout(() => evaluateAndApply(false), 120);
    });
    window.addEventListener("hashchange", () => {
        if (cfg.enabled) setTimeout(() => evaluateAndApply(false), 120);
    });

    if (typeof browser !== "undefined" && browser.runtime?.onMessage) {
        browser.runtime.onMessage.addListener((msg) => {
            if (msg && msg.type === "rufoxChromeDarkConfig") {
                onConfigUpdated(msg.config);
            }
        });
    }

    if (typeof browser !== "undefined" && browser.storage?.local) {
        browser.storage.local.get(CFG_STORAGE_KEY).then((res) => {
            if (res && res[CFG_STORAGE_KEY]) {
                onConfigUpdated(res[CFG_STORAGE_KEY]);
            } else {
                return browser.runtime.sendMessage({ type: "queryChromeDarkConfig" }).then(onConfigUpdated);
            }
        }).catch(() => {
            markReady();
        });
    } else if (typeof globalThis.__rufoxTestConfig === "object" && globalThis.__rufoxTestConfig) {
        onConfigUpdated(globalThis.__rufoxTestConfig);
        if (document.readyState !== "loading") {
            evaluateAndApply(false);
        }
    }
})();
