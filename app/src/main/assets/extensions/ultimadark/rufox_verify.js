(() => {
    "use strict";

    function parseOpaqueRgb(str) {
        if (!str || str === "transparent") return null;
        const m = str.match(/^rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)$/);
        if (!m) return null;
        const alpha = m[4] === undefined ? 1 : Number(m[4]);
        if (!Number.isFinite(alpha) || alpha < 0.25) return null;
        return [Number(m[1]) / 255, Number(m[2]) / 255, Number(m[3]) / 255];
    }

    function luminance(rgb) {
        return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2];
    }

    function sampleViewportLuminance() {
        const w = window.innerWidth || document.documentElement.clientWidth || 360;
        const h = window.innerHeight || document.documentElement.clientHeight || 640;
        const samples = [];
        const xs = [0.15, 0.38, 0.62, 0.85];
        const ys = [0.20, 0.42, 0.64, 0.84];

        for (const fy of ys) {
            for (const fx of xs) {
                const x = Math.max(1, Math.min(w - 2, Math.floor(w * fx)));
                const y = Math.max(1, Math.min(h - 2, Math.floor(h * fy)));
                let found = null;
                try {
                    const stack = document.elementsFromPoint(x, y);
                    for (const el of stack) {
                        if (!el || el.tagName === "IMG" || el.tagName === "VIDEO" || el.tagName === "CANVAS") {
                            continue;
                        }
                        const bg = getComputedStyle(el).backgroundColor;
                        const rgb = parseOpaqueRgb(bg);
                        if (rgb) {
                            found = luminance(rgb);
                            break;
                        }
                    }
                } catch {}
                if (found === null) {
                    const bodyBg = document.body ? parseOpaqueRgb(getComputedStyle(document.body).backgroundColor) : null;
                    const htmlBg = document.documentElement ? parseOpaqueRgb(getComputedStyle(document.documentElement).backgroundColor) : null;
                    const fallback = bodyBg || htmlBg;
                    found = fallback ? luminance(fallback) : 1.0;
                }
                samples.push(found);
            }
        }

        if (!samples.length) return { medianL: 0.5, lightRatio: 0.5 };
        const sorted = samples.slice().sort((a, b) => a - b);
        const mid = Math.floor(sorted.length / 2);
        const medianL = sorted.length % 2 === 0 ? (sorted[mid - 1] + sorted[mid]) / 2 : sorted[mid];
        const lightCount = samples.filter((v) => v >= 0.62).length;
        return {
            medianL,
            lightRatio: lightCount / samples.length
        };
    }

    function runVerification() {
        const host = (window.location && window.location.hostname || "").toLowerCase().replace(/^www\./, "");
        if (!host) return;
        browser.runtime.sendMessage({ rufoxDarkCheck: true, host }).then((resp) => {
            if (!resp || !resp.verify) return;
            setTimeout(() => {
                const { medianL, lightRatio } = sampleViewportLuminance();
                const isActuallyLight = medianL >= 0.58 || lightRatio >= 0.65;
                browser.runtime.sendMessage({
                    rufoxDarkVerifyResult: isActuallyLight ? "verified_light" : "native_dark",
                    host
                }).catch(() => {});
            }, 350);
        }).catch(() => {});
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", runVerification, { once: true });
    } else {
        runVerification();
    }
})();
