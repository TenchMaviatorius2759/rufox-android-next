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

    const origHiddenDesc = Object.getOwnPropertyDescriptor(Document.prototype, "hidden");
    const origVisDesc = Object.getOwnPropertyDescriptor(Document.prototype, "visibilityState");

    if (origHiddenDesc && origHiddenDesc.configurable) {
        Object.defineProperty(Document.prototype, "hidden", {
            configurable: true,
            get() {
                if (isEnabled() && hasMediaElement()) return false;
                return origHiddenDesc.get ? origHiddenDesc.get.call(this) : false;
            }
        });
    }

    if (origVisDesc && origVisDesc.configurable) {
        Object.defineProperty(Document.prototype, "visibilityState", {
            configurable: true,
            get() {
                if (isEnabled() && hasMediaElement()) return "visible";
                return origVisDesc.get ? origVisDesc.get.call(this) : "visible";
            }
        });
    }

    const blockVisibility = (event) => {
        if (isEnabled() && hasMediaElement()) {
            event.stopImmediatePropagation();
        }
    };

    window.addEventListener("visibilitychange", blockVisibility, true);
    document.addEventListener("visibilitychange", blockVisibility, true);
    document.addEventListener("webkitvisibilitychange", blockVisibility, true);
    document.addEventListener("mozvisibilitychange", blockVisibility, true);
})();
