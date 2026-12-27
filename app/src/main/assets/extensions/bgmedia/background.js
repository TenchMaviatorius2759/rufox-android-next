(() => {
    "use strict";
    let enabled = true;

    function broadcast() {
        browser.storage.local.set({ rufoxBgMediaEnabled: enabled }).catch(() => {});
        browser.tabs.query({}).then((tabs) => {
            for (const tab of tabs) {
                if (tab.id != null) {
                    browser.tabs.sendMessage(tab.id, { type: "rufoxBgMedia", enabled }).catch(() => {});
                }
            }
        }).catch(() => {});
    }

    function connectNative() {
        let port;
        try {
            port = browser.runtime.connectNative("rufox");
        } catch {
            return;
        }
        port.onMessage.addListener((msg) => {
            if (!msg || typeof msg !== "object") return;
            enabled = Boolean(msg.enabled);
            broadcast();
        });
        port.onDisconnect.addListener(() => {
            setTimeout(connectNative, 1500);
        });
        try {
            port.postMessage({ type: "getBgMedia" });
        } catch {}
    }

    browser.runtime.onMessage.addListener((msg) => {
        if (msg && msg.type === "queryBgMedia") {
            return Promise.resolve({ enabled });
        }
        return undefined;
    });

    connectNative();
})();
