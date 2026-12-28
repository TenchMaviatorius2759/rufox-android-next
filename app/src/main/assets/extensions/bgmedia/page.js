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

    const origHiddenDesc = Object.getOwnPropertyDescriptor(Document.prototype, "hidden");
    const origVisDesc = Object.getOwnPropertyDescriptor(Document.prototype, "visibilityState");
    const origHasFocus = Document.prototype.hasFocus;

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

    if (typeof origHasFocus === "function") {
        Document.prototype.hasFocus = function rufoxHasFocus() {
            if (isEnabled() && hasPlayingMedia()) return true;
            return origHasFocus.call(this);
        };
    }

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

    window.addEventListener("visibilitychange", blockVisibility, true);
    document.addEventListener("visibilitychange", blockVisibility, true);
    document.addEventListener("webkitvisibilitychange", blockVisibility, true);
    document.addEventListener("mozvisibilitychange", blockVisibility, true);
    window.addEventListener("pagehide", blockBlurDuringPlayback, true);
    window.addEventListener("blur", blockBlurDuringPlayback, true);
    document.addEventListener("blur", blockBlurDuringPlayback, true);
})();
