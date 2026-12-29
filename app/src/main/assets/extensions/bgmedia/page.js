(() => {
    "use strict";

    function isEnabled() {
        const root = document.documentElement;
        return !root || root.getAttribute("data-rufox-bg-media") !== "0";
    }

    function hasMediaElement() {
        try {
            return document.querySelector("video, audio") !== null;
        } catch {
            return false;
        }
    }

    function hasPlayingMedia() {
        try {
            const list = document.querySelectorAll("video, audio");
            for (const el of list) {
                if (!el.paused && !el.ended && el.readyState >= 2) {
                    return true;
                }
            }
            return false;
        } catch {
            return false;
        }
    }

    const nativeHiddenDesc = Object.getOwnPropertyDescriptor(Document.prototype, "hidden");
    const nativeVisDesc = Object.getOwnPropertyDescriptor(Document.prototype, "visibilityState");
    const nativeHasFocusFn = typeof Document.prototype.hasFocus === "function" ? Document.prototype.hasFocus : null;

    function getNativeHidden() {
        try {
            if (nativeHiddenDesc && typeof nativeHiddenDesc.get === "function") {
                return Boolean(nativeHiddenDesc.get.call(document));
            }
        } catch {}
        return false;
    }

    function getNativeVisibilityState() {
        try {
            if (nativeVisDesc && typeof nativeVisDesc.get === "function") {
                return String(nativeVisDesc.get.call(document));
            }
        } catch {}
        return "visible";
    }

    function getNativeHasFocus() {
        try {
            if (nativeHasFocusFn) {
                return Boolean(nativeHasFocusFn.call(document));
            }
        } catch {}
        return true;
    }

    const pageWin = (typeof window !== "undefined" && window.wrappedJSObject) ? window.wrappedJSObject : window;
    const pageDoc = (typeof document !== "undefined" && document.wrappedJSObject) ? document.wrappedJSObject : document;
    const pageDocProto = pageWin && pageWin.Document ? pageWin.Document.prototype : Document.prototype;
    const hasXray = typeof exportFunction === "function" && pageWin !== window;

    function definePageGetter(target, prop, fn) {
        if (!target) return;
        try {
            if (hasXray) {
                const desc = new pageWin.Object();
                desc.configurable = true;
                desc.enumerable = true;
                desc.get = exportFunction(fn, pageWin);
                pageWin.Object.defineProperty(target, prop, desc);
            } else {
                const existing = Object.getOwnPropertyDescriptor(target, prop);
                if (existing && existing.configurable === false) return;
                Object.defineProperty(target, prop, {
                    configurable: true,
                    enumerable: true,
                    get: fn
                });
            }
        } catch {}
    }

    function definePageMethod(target, prop, fn) {
        if (!target) return;
        try {
            if (hasXray) {
                const desc = new pageWin.Object();
                desc.configurable = true;
                desc.writable = true;
                desc.value = exportFunction(fn, pageWin);
                pageWin.Object.defineProperty(target, prop, desc);
            } else {
                const existing = Object.getOwnPropertyDescriptor(target, prop);
                if (existing && existing.configurable === false) return;
                Object.defineProperty(target, prop, {
                    configurable: true,
                    writable: true,
                    value: fn
                });
            }
        } catch {}
    }

    const hiddenGetter = function rufoxHiddenGetter() {
        if (isEnabled()) return false;
        return getNativeHidden();
    };

    const visGetter = function rufoxVisibilityGetter() {
        if (isEnabled()) return "visible";
        return getNativeVisibilityState();
    };

    const focusMethod = function rufoxHasFocus() {
        if (isEnabled() && (hasMediaElement() || hasPlayingMedia())) return true;
        return getNativeHasFocus();
    };

    const targets = [pageDocProto, pageDoc];
    if (pageWin && pageWin.HTMLDocument && pageWin.HTMLDocument.prototype && pageWin.HTMLDocument.prototype !== pageDocProto) {
        targets.push(pageWin.HTMLDocument.prototype);
    }

    for (const target of targets) {
        definePageGetter(target, "hidden", hiddenGetter);
        definePageGetter(target, "mozHidden", hiddenGetter);
        definePageGetter(target, "webkitHidden", hiddenGetter);
        definePageGetter(target, "visibilityState", visGetter);
        definePageGetter(target, "mozVisibilityState", visGetter);
        definePageGetter(target, "webkitVisibilityState", visGetter);
    }
    definePageMethod(pageDocProto, "hasFocus", focusMethod);

    let sawNativeHidden = false;
    const blockHiddenTransition = (event) => {
        if (!isEnabled()) return;
        const nativeHidden = getNativeHidden();
        if (nativeHidden) {
            sawNativeHidden = true;
            event.stopImmediatePropagation();
            event.stopPropagation();
        } else if (sawNativeHidden) {
            sawNativeHidden = false;
        } else if (hasMediaElement() || hasPlayingMedia()) {
            event.stopImmediatePropagation();
            event.stopPropagation();
        }
    };

    const blockBlurDuringPlayback = (event) => {
        if (isEnabled() && (hasPlayingMedia() || hasMediaElement())) {
            event.stopImmediatePropagation();
            event.stopPropagation();
        }
    };

    for (const evName of ["visibilitychange", "webkitvisibilitychange", "mozvisibilitychange", "freeze"]) {
        window.addEventListener(evName, blockHiddenTransition, true);
        document.addEventListener(evName, blockHiddenTransition, true);
    }
    window.addEventListener("pagehide", blockBlurDuringPlayback, true);
    window.addEventListener("blur", blockBlurDuringPlayback, true);
    document.addEventListener("blur", blockBlurDuringPlayback, true);

    if (hasXray) {
        try {
            const pageBlockVis = exportFunction(blockHiddenTransition, pageWin);
            const pageBlockBlur = exportFunction(blockBlurDuringPlayback, pageWin);
            for (const evName of ["visibilitychange", "webkitvisibilitychange", "mozvisibilitychange", "freeze"]) {
                pageWin.addEventListener(evName, pageBlockVis, true);
                pageDoc.addEventListener(evName, pageBlockVis, true);
            }
            pageWin.addEventListener("pagehide", pageBlockBlur, true);
            pageWin.addEventListener("blur", pageBlockBlur, true);
            pageDoc.addEventListener("blur", pageBlockBlur, true);
        } catch {}
    }
})();
