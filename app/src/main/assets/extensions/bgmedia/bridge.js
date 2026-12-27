(() => {
    "use strict";

    function applyFlag(enabled) {
        const root = document.documentElement;
        if (root) {
            root.setAttribute("data-rufox-bg-media", enabled ? "1" : "0");
        }
    }

    browser.runtime.onMessage.addListener((msg) => {
        if (msg && msg.type === "rufoxBgMedia") {
            applyFlag(Boolean(msg.enabled));
        }
    });

    browser.storage.local.get("rufoxBgMediaEnabled").then((res) => {
        if (res && typeof res.rufoxBgMediaEnabled === "boolean") {
            applyFlag(res.rufoxBgMediaEnabled);
        } else {
            applyFlag(true);
            return browser.runtime.sendMessage({ type: "queryBgMedia" }).then((r) => {
                if (r && typeof r.enabled === "boolean") applyFlag(r.enabled);
            });
        }
    }).catch(() => {
        applyFlag(true);
    });
})();
