(() => {
    "use strict";
    const NATIVE_DARK_KEY = "rufoxArgonDarkNativeHosts_v5";
    const CFG_KEY = "rufoxArgonDarkCfg_v5";
    const MAX_NATIVE_HOSTS = 500;
    const DEFAULT_NATIVE_DARK = [
        "youtube.com",
        "m.youtube.com",
        "github.com",
        "discord.com",
        "web.telegram.org",
        "twitch.tv",
        "spotify.com",
        "music.yandex.ru"
    ];

    let currentConfig = { enabled: false, amoled: false, disabledFor: [] };
    const nativeDarkHosts = new Set(DEFAULT_NATIVE_DARK);
    let prepaintReg = null;
    let prepaintKey = null;
    let prepaintQueue = Promise.resolve();

    function normalizeHost(h) {
        return String(h || "").toLowerCase().replace(/^www\./, "").trim();
    }

    function updatePrepaintRegistration() {
        const excluded = new Set();
        for (const h of currentConfig.disabledFor) {
            const c = normalizeHost(h);
            if (c) excluded.add(c);
        }
        for (const h of nativeDarkHosts) {
            const c = normalizeHost(h);
            if (c) excluded.add(c);
        }
        const modeTag = currentConfig.amoled ? "A" : "D";
        const key = currentConfig.enabled ? `${modeTag}|${Array.from(excluded).sort().join(",")}` : "__OFF__";
        if (key === prepaintKey) return;
        prepaintKey = key;

        prepaintQueue = prepaintQueue.then(async () => {
            if (prepaintReg) {
                try { await prepaintReg.unregister(); } catch {}
                prepaintReg = null;
            }
            if (!currentConfig.enabled || !browser.contentScripts?.register) return;
            const excludeMatches = [];
            for (const host of excluded) {
                if (/^[a-z0-9-]+(?:\.[a-z0-9-]+)+$/.test(host)) {
                    excludeMatches.push(`*://*.${host}/*`);
                }
            }
            const cssFile = currentConfig.amoled ? "/prepaint-amoled.css" : "/prepaint.css";
            try {
                prepaintReg = await browser.contentScripts.register({
                    matches: ["http://*/*", "https://*/*"],
                    excludeMatches,
                    excludeGlobs: ["*.pdf", "*.pdf?*", "*.pdf#*", "*.PDF", "*.PDF?*", "*.PDF#*"],
                    css: [{ file: cssFile }],
                    cssOrigin: "user",
                    runAt: "document_start",
                    allFrames: false
                });
            } catch {}
        });
    }

    function broadcastConfig() {
        const payload = {
            ...currentConfig,
            nativeDarkHosts: Array.from(nativeDarkHosts)
        };
        browser.storage.local.set({ [CFG_KEY]: payload }).catch(() => {});
        updatePrepaintRegistration();
        browser.tabs.query({}).then((tabs) => {
            for (const tab of tabs) {
                if (tab.id != null) {
                    browser.tabs.sendMessage(tab.id, { type: "rufoxChromeDarkConfig", config: payload }).catch(() => {});
                }
            }
        }).catch(() => {});
    }

    function rememberNativeDark(rawHost) {
        const host = normalizeHost(rawHost);
        if (!host || nativeDarkHosts.has(host)) return;
        nativeDarkHosts.add(host);
        while (nativeDarkHosts.size > MAX_NATIVE_HOSTS) {
            const first = nativeDarkHosts.values().next().value;
            nativeDarkHosts.delete(first);
        }
        browser.storage.local.set({ [NATIVE_DARK_KEY]: Array.from(nativeDarkHosts) }).catch(() => {});
        updatePrepaintRegistration();
    }

    function forgetNativeDark(rawHost) {
        const host = normalizeHost(rawHost);
        if (!host || !nativeDarkHosts.has(host)) return;
        nativeDarkHosts.delete(host);
        browser.storage.local.set({ [NATIVE_DARK_KEY]: Array.from(nativeDarkHosts) }).catch(() => {});
        updatePrepaintRegistration();
    }

    function connectNative() {
        let port;
        let answered = false;
        let closed = false;
        const reconnect = () => {
            if (closed) return;
            closed = true;
            try { port?.disconnect(); } catch {}
            setTimeout(connectNative, 1500);
        };
        try {
            port = browser.runtime.connectNative("rufox");
        } catch {
            closed = true;
            setTimeout(connectNative, 1500);
            return;
        }
        port.onMessage.addListener((msg) => {
            if (closed || !msg || typeof msg !== "object") return;
            answered = true;
            currentConfig = {
                enabled: Boolean(msg.enabled),
                amoled: Boolean(msg.amoled),
                disabledFor: Array.isArray(msg.disabledFor) ? msg.disabledFor.map((h) => String(h).toLowerCase()) : []
            };
            broadcastConfig();
        });
        port.onDisconnect.addListener(reconnect);
        try {
            port.postMessage({ type: "getChromeDarkConfig" });
        } catch {
            reconnect();
            return;
        }
        setTimeout(() => {
            if (!answered) reconnect();
        }, 5000);
    }

    browser.storage.local.get(NATIVE_DARK_KEY).then((res) => {
        const saved = res && Array.isArray(res[NATIVE_DARK_KEY]) ? res[NATIVE_DARK_KEY] : [];
        for (const h of saved) {
            const clean = normalizeHost(h);
            if (clean) nativeDarkHosts.add(clean);
        }
        updatePrepaintRegistration();
    }).catch(() => {});

    browser.runtime.onMessage.addListener((msg) => {
        if (!msg) return undefined;
        if (msg.type === "queryChromeDarkConfig") {
            return Promise.resolve({
                ...currentConfig,
                nativeDarkHosts: Array.from(nativeDarkHosts)
            });
        }
        if (msg.type === "rememberNativeDark" && msg.host) {
            rememberNativeDark(msg.host);
        }
        if (msg.type === "forgetNativeDark" && msg.host) {
            forgetNativeDark(msg.host);
        }
        return undefined;
    });

    connectNative();
})();
