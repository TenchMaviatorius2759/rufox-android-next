(() => {
    "use strict";
    if (document.contentType && document.contentType !== "text/html" && document.contentType !== "application/xhtml+xml") {
        return;
    }

    const STYLE_ID = "rufox-chromedark-base";
    const ATTR_MARK = "data-rufox-cd";
    const READY_ATTR = "data-rufox-cd-ready";
    const CACHE_KEY = "__rufox_cd_native_dark_v2";
    const SKIP_TAGS = new Set(["SCRIPT", "STYLE", "NOSCRIPT", "LINK", "META", "HEAD", "TITLE", "IMG", "VIDEO", "AUDIO", "CANVAS", "PICTURE", "SOURCE", "IFRAME", "OBJECT", "EMBED", "BR", "WBR"]);

    let cfg = { enabled: false, amoled: false, disabledFor: [], nativeDarkHosts: [] };
    let active = false;
    let observer = null;
    let scanScheduled = false;
    let pendingNodes = new Set();
    const touchedNodes = new Set();
    const colorCache = new Map();

    function markReady() {
        const root = document.documentElement;
        if (root && !root.hasAttribute(READY_ATTR)) {
            root.setAttribute(READY_ATTR, "1");
        }
    }

    function normalizeHost(h) {
        return (h || "").toLowerCase().replace(/^www\./, "");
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

    function parseRgb(str) {
        if (!str || str === "transparent" || str === "none") return null;
        const m = str.match(/rgba?\(\s*([\d.]+)\s*[,\s]\s*([\d.]+)\s*[,\s]\s*([\d.]+)(?:\s*[,/]\s*([\d.]+))?\s*\)/i);
        if (!m) return null;
        const a = m[4] !== undefined ? parseFloat(m[4]) : 1;
        if (a <= 0.01) return null;
        return [parseFloat(m[1]), parseFloat(m[2]), parseFloat(m[3]), a];
    }

    function invertLabColor(raw, role, amoled) {
        const key = role + "|" + (amoled ? "1" : "0") + "|" + raw;
        if (colorCache.has(key)) return colorCache.get(key);
        const rgba = parseRgb(raw);
        if (!rgba) {
            colorCache.set(key, null);
            return null;
        }
        const [r, g, b, alpha] = rgba;
        const [L, a, lb] = rgbToLab(r, g, b);
        let nextL = L;
        let chromaScale = 1.0;

        if (role === "bg") {
            if (L < 38) {
                colorCache.set(key, null);
                return null;
            }
            const floorL = amoled ? 0 : 7.5;
            const ceilL = amoled ? 24 : 28;
            const t = Math.max(0, Math.min(1, (100 - L) / 62));
            nextL = floorL + t * (ceilL - floorL);
            chromaScale = 0.78;
        } else if (role === "fg") {
            if (L > 64) {
                colorCache.set(key, null);
                return null;
            }
            const t = Math.max(0, Math.min(1, L / 64));
            nextL = 92 - t * 20;
            chromaScale = 0.85;
        } else {
            if (L < 42) {
                colorCache.set(key, null);
                return null;
            }
            nextL = 22 + (100 - L) * 0.22;
            chromaScale = 0.7;
        }

        const [nr, ng, nb] = labToRgb(nextL, a * chromaScale, lb * chromaScale);
        const out = alpha >= 0.995
            ? `rgb(${nr}, ${ng}, ${nb})`
            : `rgba(${nr}, ${ng}, ${nb}, ${alpha.toFixed(3)})`;
        if (colorCache.size > 4000) colorCache.clear();
        colorCache.set(key, out);
        return out;
    }

    function hasNativeDarkSignals() {
        const root = document.documentElement;
        if (root) {
            if (
                root.hasAttribute("dark") ||
                root.classList.contains("dark") ||
                root.classList.contains("dark-theme") ||
                root.classList.contains("theme-dark") ||
                root.classList.contains("dark-mode") ||
                root.classList.contains("night-mode") ||
                root.dataset.colorMode === "dark" ||
                root.dataset.colorScheme === "dark" ||
                root.dataset.bsTheme === "dark" ||
                (root.dataset.theme && root.dataset.theme.toLowerCase().includes("dark"))
            ) {
                return true;
            }
        }
        const meta = document.querySelector('meta[name="color-scheme"]');
        if (meta) {
            const content = (meta.content || "").trim().toLowerCase();
            const tokens = content ? content.split(/\s+/) : [];
            if (
                content === "dark" ||
                content === "only dark" ||
                (matchMedia("(prefers-color-scheme: dark)").matches && tokens.includes("dark"))
            ) {
                return true;
            }
        }
        return false;
    }

    function isPageBackgroundAlreadyDark() {
        const ownStyle = document.getElementById(STYLE_ID);
        const prevDisabled = ownStyle ? ownStyle.disabled : false;
        if (ownStyle) ownStyle.disabled = true;
        let result = false;
        try {
            const targets = [document.body, document.documentElement];
            for (const el of targets) {
                if (!el) continue;
                const cs = getComputedStyle(el);
                const rgba = parseRgb(cs.backgroundColor);
                if (rgba && rgba[3] > 0.4) {
                    const [L] = rgbToLab(rgba[0], rgba[1], rgba[2]);
                    result = L < 42;
                    break;
                }
            }
        } finally {
            if (ownStyle) ownStyle.disabled = prevDisabled;
        }
        return result;
    }

    function reportNativeDark() {
        if (window !== window.top) return;
        try { sessionStorage.setItem(CACHE_KEY, "1"); } catch {}
        if (location.hostname) {
            try {
                browser.runtime.sendMessage({ type: "rememberNativeDark", host: location.hostname }).catch(() => {});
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
        const surface = amoled ? "#0E0E10" : "#1B1B1F";
        const border = amoled ? "#242428" : "#2E2E35";
        style.textContent = `
            :root { color-scheme: dark !important; }
            html, body { background-color: ${bg} !important; color: #E8EAED !important; }
            input, textarea, select, button {
                background-color: ${surface};
                color: #E8EAED;
                border-color: ${border};
            }
            a { color: #8AB4F8; }
            a:visited { color: #C58AF9; }
            img, video, picture, canvas { filter: none !important; }
            [${ATTR_MARK}-svg="1"] { filter: invert(0.88) hue-rotate(180deg) !important; }
        `;
    }

    function processElement(el) {
        if (!active || !(el instanceof Element)) return;
        if (SKIP_TAGS.has(el.tagName)) return;
        if (el.id === STYLE_ID) return;

        if (el.tagName === "SVG" || el.tagName === "svg") {
            const rect = el.getBoundingClientRect();
            if (rect.width > 0 && rect.width <= 48 && rect.height > 0 && rect.height <= 48) {
                const cs = getComputedStyle(el);
                const fillRgba = parseRgb(cs.fill) || parseRgb(cs.color);
                if (fillRgba) {
                    const [L] = rgbToLab(fillRgba[0], fillRgba[1], fillRgba[2]);
                    if (L < 38) {
                        el.setAttribute(ATTR_MARK + "-svg", "1");
                        touchedNodes.add(el);
                    }
                }
            }
            return;
        }

        const cs = getComputedStyle(el);
        const bgInv = invertLabColor(cs.backgroundColor, "bg", cfg.amoled);
        const fgInv = invertLabColor(cs.color, "fg", cfg.amoled);
        const borderInv = cs.borderTopWidth !== "0px" ? invertLabColor(cs.borderTopColor, "border", cfg.amoled) : null;

        let changed = false;
        if (bgInv) {
            if (!el.hasAttribute(ATTR_MARK + "-bg0")) {
                el.setAttribute(ATTR_MARK + "-bg0", el.style.getPropertyValue("background-color"));
            }
            el.style.setProperty("background-color", bgInv, "important");
            changed = true;
        }
        if (fgInv) {
            if (!el.hasAttribute(ATTR_MARK + "-fg0")) {
                el.setAttribute(ATTR_MARK + "-fg0", el.style.getPropertyValue("color"));
            }
            el.style.setProperty("color", fgInv, "important");
            changed = true;
        }
        if (borderInv) {
            if (!el.hasAttribute(ATTR_MARK + "-bd0")) {
                el.setAttribute(ATTR_MARK + "-bd0", el.style.getPropertyValue("border-color"));
            }
            el.style.setProperty("border-color", borderInv, "important");
            changed = true;
        }
        if (changed) {
            el.setAttribute(ATTR_MARK, "1");
            touchedNodes.add(el);
        }
    }

    function processSubtree(root) {
        if (!active || !root) return;
        if (root instanceof Element) processElement(root);
        const walker = document.createTreeWalker(root, NodeFilter.SHOW_ELEMENT);
        let count = 0;
        let node = walker.nextNode();
        while (node && count < 2500) {
            processElement(node);
            count += 1;
            node = walker.nextNode();
        }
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
            if (n.isConnected) processSubtree(n);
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

    function disableDark() {
        active = false;
        observer?.disconnect();
        observer = null;
        pendingNodes.clear();
        const style = document.getElementById(STYLE_ID);
        if (style) style.remove();
        for (const el of touchedNodes) {
            if (!el.isConnected) continue;
            if (el.hasAttribute(ATTR_MARK + "-bg0")) {
                const orig = el.getAttribute(ATTR_MARK + "-bg0");
                if (orig) el.style.setProperty("background-color", orig);
                else el.style.removeProperty("background-color");
                el.removeAttribute(ATTR_MARK + "-bg0");
            }
            if (el.hasAttribute(ATTR_MARK + "-fg0")) {
                const orig = el.getAttribute(ATTR_MARK + "-fg0");
                if (orig) el.style.setProperty("color", orig);
                else el.style.removeProperty("color");
                el.removeAttribute(ATTR_MARK + "-fg0");
            }
            if (el.hasAttribute(ATTR_MARK + "-bd0")) {
                const orig = el.getAttribute(ATTR_MARK + "-bd0");
                if (orig) el.style.setProperty("border-color", orig);
                else el.style.removeProperty("border-color");
                el.removeAttribute(ATTR_MARK + "-bd0");
            }
            el.removeAttribute(ATTR_MARK);
            el.removeAttribute(ATTR_MARK + "-svg");
        }
        touchedNodes.clear();
        markReady();
    }

    function evaluateAndApply() {
        if (!cfg.enabled || isHostInList(location.hostname, cfg.disabledFor)) {
            disableDark();
            return;
        }
        if (isHostInList(location.hostname, cfg.nativeDarkHosts) || hasNativeDarkSignals()) {
            reportNativeDark();
            disableDark();
            return;
        }
        if (document.body && isPageBackgroundAlreadyDark()) {
            reportNativeDark();
            disableDark();
            return;
        }

        const wasActive = active;
        active = true;
        installBaseStyle(cfg.amoled);
        if (document.body) {
            processSubtree(document.body);
        }
        markReady();

        if (!wasActive && !observer && document.documentElement) {
            observer = new MutationObserver((mutations) => {
                if (!active) return;
                if (hasNativeDarkSignals()) {
                    reportNativeDark();
                    disableDark();
                    return;
                }
                for (const m of mutations) {
                    if (m.type === "childList") {
                        for (const added of m.addedNodes) {
                            if (added instanceof Element) scheduleSubtree(added);
                        }
                    }
                }
            });
            observer.observe(document.documentElement, {
                childList: true,
                subtree: true,
                attributes: true,
                attributeFilter: ["class", "dark", "data-theme", "data-color-mode", "data-bs-theme"]
            });
        }
    }

    function onConfigUpdated(nextCfg) {
        if (!nextCfg) return;
        const amoledChanged = cfg.amoled !== Boolean(nextCfg.amoled);
        cfg = {
            enabled: Boolean(nextCfg.enabled),
            amoled: Boolean(nextCfg.amoled),
            disabledFor: Array.isArray(nextCfg.disabledFor) ? nextCfg.disabledFor : [],
            nativeDarkHosts: Array.isArray(nextCfg.nativeDarkHosts) ? nextCfg.nativeDarkHosts : []
        };
        if (amoledChanged) colorCache.clear();
        if (!cfg.enabled || isHostInList(location.hostname, cfg.disabledFor) || isHostInList(location.hostname, cfg.nativeDarkHosts)) {
            disableDark();
            return;
        }
        let cachedNative = false;
        try { cachedNative = sessionStorage.getItem(CACHE_KEY) === "1"; } catch {}
        if (cachedNative || hasNativeDarkSignals()) {
            disableDark();
            return;
        }
        if (document.readyState !== "loading") {
            evaluateAndApply();
        }
    }

    if (hasNativeDarkSignals()) {
        markReady();
    }

    setTimeout(markReady, 1000);

    document.addEventListener("DOMContentLoaded", () => {
        evaluateAndApply();
    }, { once: true });

    window.addEventListener("load", () => {
        if (cfg.enabled && !isHostInList(location.hostname, cfg.disabledFor) && !isHostInList(location.hostname, cfg.nativeDarkHosts)) {
            evaluateAndApply();
        } else {
            markReady();
        }
    }, { once: true });

    browser.runtime.onMessage.addListener((msg) => {
        if (msg && msg.type === "rufoxChromeDarkConfig") {
            onConfigUpdated(msg.config);
        }
    });

    browser.storage.local.get("rufoxChromeDarkCfg").then((res) => {
        if (res && res.rufoxChromeDarkCfg) {
            onConfigUpdated(res.rufoxChromeDarkCfg);
        } else {
            return browser.runtime.sendMessage({ type: "queryChromeDarkConfig" }).then(onConfigUpdated);
        }
    }).catch(() => {
        markReady();
    });
})();
