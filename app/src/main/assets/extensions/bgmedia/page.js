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
    const hasXray = typeof exportFunction === "function" && typeof cloneInto === "function" && pageWin !== window;

    const defProp = (hasXray && pageWin.Object && typeof pageWin.Object.defineProperty === "function")
        ? pageWin.Object.defineProperty
        : Object.defineProperty;
    const getDesc = (hasXray && pageWin.Object && typeof pageWin.Object.getOwnPropertyDescriptor === "function")
        ? pageWin.Object.getOwnPropertyDescriptor
        : Object.getOwnPropertyDescriptor;

    function defineGetterSafe(target, prop, getter) {
        if (!target) return;
        try {
            const desc = getDesc(target, prop);
            if (desc && desc.configurable === false) return;
            const origGet = desc && typeof desc.get === "function" ? desc.get : null;
            const rawGetter = function () {
                return getter.call(this, origGet);
            };
            const descriptor = hasXray
                ? cloneInto(
                    {
                        configurable: true,
                        enumerable: true,
                        get: exportFunction(rawGetter, pageWin)
                    },
                    pageWin,
                    { cloneFunctions: true }
                )
                : {
                    configurable: true,
                    enumerable: true,
                    get: rawGetter
                };
            defProp(target, prop, descriptor);
        } catch {}
    }

    const hiddenGetter = function (origGet) {
        if (isEnabled() && hasMediaElement()) return false;
        try {
            return origGet ? origGet.call(this) : false;
        } catch {
            return false;
        }
    };
    const visGetter = function (origGet) {
        if (isEnabled() && hasMediaElement()) return "visible";
        try {
            return origGet ? origGet.call(this) : "visible";
        } catch {
            return "visible";
        }
    };

    const targets = [pageDocProto, pageDoc];
    if (pageWin && pageWin.HTMLDocument && pageWin.HTMLDocument.prototype && pageWin.HTMLDocument.prototype !== pageDocProto) {
        targets.push(pageWin.HTMLDocument.prototype);
    }

    for (const target of targets) {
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
            const rawHasFocus = function rufoxHasFocus() {
                if (isEnabled() && hasPlayingMedia()) return true;
                try {
                    return origHasFocus.call(this);
                } catch {
                    return true;
                }
            };
            const desc = hasXray
                ? cloneInto(
                    {
                        configurable: true,
                        writable: true,
                        value: exportFunction(rawHasFocus, pageWin)
                    },
                    pageWin,
                    { cloneFunctions: true }
                )
                : {
                    configurable: true,
                    writable: true,
                    value: rawHasFocus
                };
            defProp(pageDocProto, "hasFocus", desc);
        }
    } catch {}

    const blockVisibility = (event) => {
        if (isEnabled() && hasMediaElement()) {
            event.stopImmediatePropagation();
            event.stopPropagation();
        }
    };

    const blockBlurDuringPlayback = (event) => {
        if (isEnabled() && hasPlayingMedia()) {
            event.stopImmediatePropagation();
            event.stopPropagation();
        }
    };

    for (const evName of ["visibilitychange", "webkitvisibilitychange", "mozvisibilitychange"]) {
        window.addEventListener(evName, blockVisibility, true);
        document.addEventListener(evName, blockVisibility, true);
    }
    window.addEventListener("pagehide", blockBlurDuringPlayback, true);
    window.addEventListener("blur", blockBlurDuringPlayback, true);
    document.addEventListener("blur", blockBlurDuringPlayback, true);

    if (hasXray) {
        try {
            const pageBlockVis = exportFunction(blockVisibility, pageWin);
            const pageBlockBlur = exportFunction(blockBlurDuringPlayback, pageWin);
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
