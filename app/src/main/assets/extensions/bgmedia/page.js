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

    const pageWin = (typeof window !== "undefined" && window.wrappedJSObject) ? window.wrappedJSObject : window;
    const pageDoc = (typeof document !== "undefined" && document.wrappedJSObject) ? document.wrappedJSObject : document;
    const pageDocProto = pageWin && pageWin.Document ? pageWin.Document.prototype : Document.prototype;
    const useExport = typeof exportFunction === "function" && pageWin !== window;

    function wrapFn(fn) {
        return useExport ? exportFunction(fn, pageWin) : fn;
    }

    function defineGetterSafe(target, prop, getter) {
        if (!target) return;
        try {
            const desc = Object.getOwnPropertyDescriptor(target, prop);
            if (desc && desc.configurable === false) return;
            const origGet = desc && typeof desc.get === "function" ? desc.get : null;
            const wrappedGet = wrapFn(function () {
                return getter.call(this, origGet);
            });
            Object.defineProperty(target, prop, {
                configurable: true,
                enumerable: true,
                get: wrappedGet
            });
        } catch {}
    }

    const hiddenGetter = function (origGet) {
        if (isEnabled() && hasMediaElement()) return false;
        return origGet ? origGet.call(this) : false;
    };
    const visGetter = function (origGet) {
        if (isEnabled() && hasMediaElement()) return "visible";
        return origGet ? origGet.call(this) : "visible";
    };

    for (const target of [pageDocProto, pageDoc]) {
        defineGetterSafe(target, "hidden", hiddenGetter);
        defineGetterSafe(target, "mozHidden", hiddenGetter);
        defineGetterSafe(target, "webkitHidden", hiddenGetter);
        defineGetterSafe(target, "visibilityState", visGetter);
        defineGetterSafe(target, "mozVisibilityState", visGetter);
        defineGetterSafe(target, "webkitVisibilityState", visGetter);
    }

    try {
        const origHasFocus = pageDocProto && typeof pageDocProto.hasFocus === "function"
            ? pageDocProto.hasFocus
            : Document.prototype.hasFocus;
        if (pageDocProto && typeof origHasFocus === "function") {
            const patchedFocus = wrapFn(function rufoxHasFocus() {
                if (isEnabled() && hasPlayingMedia()) return true;
                return origHasFocus.call(this);
            });
            Object.defineProperty(pageDocProto, "hasFocus", {
                configurable: true,
                writable: true,
                value: patchedFocus
            });
        }
    } catch {}

    const blockVisibility = (event) => {
        if (isEnabled() && hasMediaElement()) {
            event.stopImmediatePropagation();
        }
    };

    const blockBlurDuringPlayback = (event) => {
        if (isEnabled() && hasPlayingMedia()) {
            event.stopImmediatePropagation();
        }
    };

    for (const evName of ["visibilitychange", "webkitvisibilitychange", "mozvisibilitychange"]) {
        window.addEventListener(evName, blockVisibility, true);
        document.addEventListener(evName, blockVisibility, true);
    }
    window.addEventListener("pagehide", blockBlurDuringPlayback, true);
    window.addEventListener("blur", blockBlurDuringPlayback, true);
    document.addEventListener("blur", blockBlurDuringPlayback, true);

    if (pageWin !== window) {
        try {
            const pageBlockVis = wrapFn(blockVisibility);
            const pageBlockBlur = wrapFn(blockBlurDuringPlayback);
            for (const evName of ["visibilitychange", "webkitvisibilitychange", "mozvisibilitychange"]) {
                pageWin.addEventListener(evName, pageBlockVis, true);
                pageDoc.addEventListener(evName, pageBlockVis, true);
            }
            pageWin.addEventListener("pagehide", pageBlockBlur, true);
            pageWin.addEventListener("blur", pageBlockBlur, true);
            pageDoc.addEventListener("blur", pageBlockBlur, true);
        } catch {}
    }
})();
