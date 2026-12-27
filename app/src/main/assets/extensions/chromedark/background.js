(() => {
    "use strict";
    let currentConfig = { enabled: true, amoled: false, disabledFor: [] };

    function broadcastConfig() {
        browser.storage.local.set({ rufoxChromeDarkCfg: currentConfig }).catch(() => {});
        browser.tabs.query({}).then((tabs) => {
            for (const tab of tabs) {
                if (tab.id != null) {
                    browser.tabs.sendMessage(tab.id, { type: "rufoxChromeDarkConfig", config: currentConfig }).catch(() => {});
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
            currentConfig = {
                enabled: Boolean(msg.enabled),
                amoled: Boolean(msg.amoled),
                disabledFor: Array.isArray(msg.disabledFor) ? msg.disabledFor.map((h) => String(h).toLowerCase()) : []
            };
            broadcastConfig();
        });
        port.onDisconnect.addListener(() => {
            setTimeout(connectNative, 1500);
        });
        try {
            port.postMessage({ type: "getChromeDarkConfig" });
        } catch {}
    }

    browser.runtime.onMessage.addListener((msg) => {
        if (msg && msg.type === "queryChromeDarkConfig") {
            return Promise.resolve(currentConfig);
        }
        return undefined;
    });

    connectNative();
})();
