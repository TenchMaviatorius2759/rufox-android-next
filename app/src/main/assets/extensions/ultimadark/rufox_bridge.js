(() => {
    "use strict";

    const CACHE_KEY = "rufox_auto_dark_v1";
    const CACHE_TTL_MS = 14 * 24 * 60 * 60 * 1000;
    const MAX_CACHE_HOSTS = 300;
    const RELOAD_COOLDOWN_MS = 15000;

    let nativePort = null;
    let rufoxEnabled = true;
    let rufoxAmoled = false;
    let rufoxAutoSkip = true;
    let rufoxManualDisabled = [];
    let forceDarkHosts = new Set();
    let autoDarkCache = Object.create(null);
    let lastAppliedSignature = "";
    let syncScheduled = null;
    let cacheFlushTimer = null;

    const tabProbeState = new Map();
    const tabReloadGuard = new Map();
    const cssSniffBytesByTab = new Map();

    function normalizeHost(raw) {
        if (!raw || typeof raw !== "string") return "";
        let value = raw.trim().toLowerCase();
        if (value.includes("://")) {
            try {
                value = new URL(value).hostname.toLowerCase();
            } catch {
                return "";
            }
        }
        value = value.replace(/^www\./, "").replace(/\.$/, "");
        if (!value || value.includes("/") || value.includes(" ")) return "";
        return value;
    }

    function parseHexLuminance(rawColor) {
        if (!rawColor) return null;
        const hex = rawColor.trim().toLowerCase();
        let r = 0, g = 0, b = 0;
        if (/^#[0-9a-f]{3}$/.test(hex)) {
            r = parseInt(hex[1] + hex[1], 16) / 255;
            g = parseInt(hex[2] + hex[2], 16) / 255;
            b = parseInt(hex[3] + hex[3], 16) / 255;
        } else if (/^#[0-9a-f]{6}$/.test(hex)) {
            r = parseInt(hex.slice(1, 3), 16) / 255;
            g = parseInt(hex.slice(3, 5), 16) / 255;
            b = parseInt(hex.slice(5, 7), 16) / 255;
        } else {
            const m = hex.match(/^rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)/);
            if (!m) return null;
            r = Math.min(255, Number(m[1])) / 255;
            g = Math.min(255, Number(m[2])) / 255;
            b = Math.min(255, Number(m[3])) / 255;
        }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    function detectNativeDarkInRawHtml(rawHtml) {
        if (!rawHtml || typeof rawHtml !== "string") return null;
        const head = rawHtml.slice(0, 28000);

        const csMatch = head.match(/<meta\b[^>]*\bname\s*=\s*["']color-scheme["'][^>]*>/i);
        if (csMatch) {
            const contentMatch = csMatch[0].match(/\bcontent\s*=\s*["']([^"']+)["']/i);
            if (contentMatch) {
                const tokens = contentMatch[1].toLowerCase().trim().split(/\s+/);
                const hasDark = tokens.includes("dark");
                const hasLight = tokens.includes("light");
                const onlyLight = tokens.includes("only") && hasLight && !hasDark;
                if (hasDark && !onlyLight) {
                    return hasLight ? "candidate_dark" : "native_dark";
                }
            }
        }

        const themeColorTags = head.match(/<meta\b[^>]*\bname\s*=\s*["']theme-color["'][^>]*>/gi) || [];
        for (const tag of themeColorTags) {
            if (/prefers-color-scheme\s*:\s*dark/i.test(tag)) {
                const contentMatch = tag.match(/\bcontent\s*=\s*["']([^"']+)["']/i);
                const lum = contentMatch ? parseHexLuminance(contentMatch[1]) : null;
                if (lum !== null && lum <= 0.30) {
                    return "candidate_dark";
                }
            }
        }

        const rootTags = [
            (head.match(/<html\b[^>]*>/i) || [""])[0],
            (head.match(/<body\b[^>]*>/i) || [""])[0]
        ];
        for (const tag of rootTags) {
            if (!tag) continue;
            if (/\bdata-(?:bs-)?theme\s*=\s*["'][^"']*dark[^"']*["']/i.test(tag)) {
                return "candidate_dark";
            }
            if (/\bdata-color-mode\s*=\s*["']dark["']/i.test(tag)) {
                return "candidate_dark";
            }
            if (/\bdata-color-mode\s*=\s*["']auto["']/i.test(tag) && /\bdata-dark-theme\s*=/i.test(tag)) {
                return "candidate_dark";
            }
            if (/^<html\b[^>]*\sdark(?:\s*=|\s|>)/i.test(tag)) {
                return "candidate_dark";
            }
            const cls = tag.match(/\bclass\s*=\s*["']([^"']+)["']/i);
            if (cls && /(?:^|\s)(?:dark|theme-dark|dark-theme|dark-mode|night-mode|is-dark)(?:\s|$)/i.test(cls[1])) {
                return "candidate_dark";
            }
        }

        const styleBlocks = head.match(/<style\b[^>]*>[\s\S]*?<\/style>/gi) || [];
        for (const block of styleBlocks) {
            if (detectNativeDarkInRawCss(block)) {
                return "candidate_dark";
            }
        }

        return null;
    }

    function detectNativeDarkInRawCss(rawCss) {
        if (!rawCss || typeof rawCss !== "string") return false;
        const re = /@media[^{]*prefers-color-scheme\s*:\s*dark[^{]*\{([\s\S]{0,1200})/gi;
        let match;
        while ((match = re.exec(rawCss)) !== null) {
            const snippet = match[1] || "";
            if (/(?:background(?:-color)?\s*:|--[\w-]*(?:bg|background|surface|canvas|theme|page)[\w-]*\s*:|color-scheme\s*:\s*dark)/i.test(snippet)) {
                return true;
            }
        }
        return false;
    }

    function getCacheEntry(host) {
        const entry = autoDarkCache[host];
        if (!entry) return null;
        if (Date.now() - entry.ts > CACHE_TTL_MS) {
            delete autoDarkCache[host];
            schedulePersistCache();
            return null;
        }
        return entry;
    }

    function setCacheEntry(host, state) {
        if (!host) return;
        const prev = autoDarkCache[host];
        if (prev && prev.state === state && (Date.now() - prev.ts) < 3600000) {
            return;
        }
        autoDarkCache[host] = { state, ts: Date.now() };
        const keys = Object.keys(autoDarkCache);
        if (keys.length > MAX_CACHE_HOSTS) {
            keys.sort((a, b) => (autoDarkCache[a].ts || 0) - (autoDarkCache[b].ts || 0));
            for (let i = 0; i < keys.length - MAX_CACHE_HOSTS; i++) {
                delete autoDarkCache[keys[i]];
            }
        }
        schedulePersistCache();
    }

    function schedulePersistCache() {
        if (cacheFlushTimer) clearTimeout(cacheFlushTimer);
        cacheFlushTimer = setTimeout(() => {
            cacheFlushTimer = null;
            try {
                browser.storage.local.set({ [CACHE_KEY]: autoDarkCache });
            } catch {}
        }, 400);
    }

    function buildExclusionPatterns() {
        const hosts = new Set();
        for (const raw of rufoxManualDisabled) {
            const h = normalizeHost(raw);
            if (h) hosts.add(h);
        }
        if (rufoxAutoSkip) {
            const now = Date.now();
            for (const [host, entry] of Object.entries(autoDarkCache)) {
                if (!entry || now - entry.ts > CACHE_TTL_MS) continue;
                if (entry.state === "native_dark" && !forceDarkHosts.has(host)) {
                    hosts.add(host);
                }
            }
        }
        const patterns = [];
        for (const h of Array.from(hosts).sort()) {
            patterns.push(`*://${h}/*`);
            patterns.push(`*://*.${h}/*`);
        }
        return patterns.join("\n");
    }

    function applyConfigToUltimaDark(skipCacheFlush = false) {
        if (typeof uDark === "undefined" || !uDark.userSettings) return;
        const exclusionPatterns = buildExclusionPatterns();
        const nextSettings = {
            isEnabled: Boolean(rufoxEnabled),
            inclusionPatterns: "<all_urls>\n*://*/*",
            exclusionPatterns,
            min_bright_bg: rufoxAmoled ? 0 : 0.09,
            max_bright_bg: rufoxAmoled ? 0.28 : 0.36,
            min_bright_bg_trigger: 0.20,
            min_bright_fg: 0.65,
            max_bright_fg: 0.96,
            bg_negative_modifier: rufoxAmoled ? 0.08 : 0,
            fg_negative_modifier: 0,
            imageEditionEnabled: true,
            pooledWorkersEnabled: true,
            imageDecisionLogic: "pooledHeuristic",
            syncSettingsEnabled: false,
            syncListsEnabled: false,
            cacheEnabled: false
        };
        const sig = JSON.stringify(nextSettings);
        if (sig === lastAppliedSignature) return;
        lastAppliedSignature = sig;

        uDark._rufoxSkipCacheFlush = Boolean(skipCacheFlush);
        const prevEnabled = uDark.userSettings.isEnabled;
        Object.assign(uDark.userSettings, nextSettings);
        try {
            browser.storage.local.set(nextSettings).then(() => {
                if (prevEnabled === nextSettings.isEnabled && typeof uDark.setListener === "function") {
                    uDark.setListener();
                }
            }).catch(() => {});
        } catch {}
    }

    function scheduleSoftSync() {
        if (syncScheduled) clearTimeout(syncScheduled);
        syncScheduled = setTimeout(() => {
            syncScheduled = null;
            applyConfigToUltimaDark(true);
        }, 600);
    }

    function isManuallyExcluded(host) {
        if (!host) return false;
        return rufoxManualDisabled.some((raw) => {
            const rule = normalizeHost(raw);
            return rule && (host === rule || host.endsWith("." + rule));
        });
    }

    const RufoxDarkAuto = {
        normalizeHost,
        detectNativeDarkInRawHtml,
        detectNativeDarkInRawCss,

        shouldSkipRawHtml(details, rawHtml) {
            if (!rufoxEnabled || !rufoxAutoSkip) return false;
            if (!details || details.type !== "main_frame") return false;
            const host = normalizeHost(details.url);
            if (!host || isManuallyExcluded(host) || forceDarkHosts.has(host)) {
                tabProbeState.delete(details.tabId);
                return false;
            }
            cssSniffBytesByTab.delete(details.tabId);
            const cached = getCacheEntry(host);
            if (cached) {
                if (cached.state === "verified_light") {
                    tabProbeState.delete(details.tabId);
                    return false;
                }
                if (cached.state === "native_dark") {
                    tabProbeState.set(details.tabId, { host, skipped: true, needsVerify: false });
                    return true;
                }
                if (cached.state === "candidate_dark") {
                    tabProbeState.set(details.tabId, { host, skipped: true, needsVerify: true });
                    return true;
                }
            }
            const detected = detectNativeDarkInRawHtml(rawHtml);
            if (detected === "native_dark" || detected === "candidate_dark") {
                setCacheEntry(host, detected);
                tabProbeState.set(details.tabId, { host, skipped: true, needsVerify: true });
                if (detected === "native_dark") {
                    scheduleSoftSync();
                }
                return true;
            }
            tabProbeState.set(details.tabId, { host, skipped: false, needsVerify: false });
            return false;
        },

        isTabSkipped(tabId) {
            const st = tabProbeState.get(tabId);
            return Boolean(st && st.skipped);
        },

        inspectRawCss(details, rawCss) {
            if (!rufoxEnabled || !rufoxAutoSkip || !details || !rawCss) return;
            const tabId = details.tabId;
            if (tabId === undefined || tabId < 0) return;
            const st = tabProbeState.get(tabId);
            if (!st || st.skipped || !st.host || forceDarkHosts.has(st.host) || isManuallyExcluded(st.host)) {
                return;
            }
            const cached = getCacheEntry(st.host);
            if (cached && (cached.state === "verified_light" || cached.state === "native_dark")) {
                return;
            }
            const seen = cssSniffBytesByTab.get(tabId) || 0;
            if (seen > 65536) return;
            cssSniffBytesByTab.set(tabId, seen + rawCss.length);
            if (detectNativeDarkInRawCss(rawCss)) {
                setCacheEntry(st.host, "candidate_dark");
            }
        }
    };

    globalThis.RufoxDarkAuto = RufoxDarkAuto;

    browser.tabs.onRemoved.addListener((tabId) => {
        tabProbeState.delete(tabId);
        cssSniffBytesByTab.delete(tabId);
        for (const k of Array.from(tabReloadGuard.keys())) {
            if (k.startsWith(tabId + "|")) tabReloadGuard.delete(k);
        }
    });

    browser.runtime.onMessage.addListener((msg, sender) => {
        if (!msg || typeof msg !== "object") return undefined;
        const tabId = sender?.tab?.id;
        if (msg.rufoxDarkCheck) {
            const host = normalizeHost(msg.host || sender?.tab?.url || "");
            const st = tabId !== undefined ? tabProbeState.get(tabId) : null;
            if (st && st.skipped && st.needsVerify && st.host === host && !isManuallyExcluded(host)) {
                st.needsVerify = false;
                return Promise.resolve({ verify: true, host });
            }
            return Promise.resolve({ verify: false });
        }
        if (msg.rufoxDarkVerifyResult && msg.host) {
            const host = normalizeHost(msg.host);
            if (!host || isManuallyExcluded(host)) return Promise.resolve({ ok: true });
            if (msg.rufoxDarkVerifyResult === "native_dark") {
                setCacheEntry(host, "native_dark");
                scheduleSoftSync();
            } else if (msg.rufoxDarkVerifyResult === "verified_light") {
                setCacheEntry(host, "verified_light");
                if (tabId !== undefined && tabId >= 0) {
                    tabProbeState.delete(tabId);
                    const guardKey = `${tabId}|${host}`;
                    const now = Date.now();
                    const prevReload = tabReloadGuard.get(guardKey) || 0;
                    applyConfigToUltimaDark(true);
                    if (now - prevReload > RELOAD_COOLDOWN_MS) {
                        tabReloadGuard.set(guardKey, now);
                        setTimeout(() => {
                            try {
                                browser.tabs.reload(tabId);
                            } catch {}
                        }, 120);
                    }
                }
            }
            return Promise.resolve({ ok: true });
        }
        return undefined;
    });

    function handleNativeSnapshot(msg) {
        if (!msg || typeof msg !== "object") return;
        if (msg.clearAutoCache) {
            autoDarkCache = Object.create(null);
            forceDarkHosts.clear();
            schedulePersistCache();
        }
        if (typeof msg.forceIncludeHost === "string" && msg.forceIncludeHost.trim()) {
            const h = normalizeHost(msg.forceIncludeHost);
            if (h) {
                forceDarkHosts.add(h);
                setCacheEntry(h, "verified_light");
            }
        }
        if (typeof msg.enabled === "boolean") {
            rufoxEnabled = msg.enabled;
        }
        if (typeof msg.amoled === "boolean") {
            rufoxAmoled = msg.amoled;
        }
        if (typeof msg.autoSkipDarkSites === "boolean") {
            rufoxAutoSkip = msg.autoSkipDarkSites;
        }
        if (Array.isArray(msg.disabledHosts)) {
            rufoxManualDisabled = msg.disabledHosts.filter((x) => typeof x === "string");
            for (const raw of rufoxManualDisabled) {
                const h = normalizeHost(raw);
                if (h) forceDarkHosts.delete(h);
            }
        }
        applyConfigToUltimaDark(false);
    }

    function connectNativeBridge() {
        try {
            nativePort = browser.runtime.connectNative("rufox");
            nativePort.onMessage.addListener((msg) => {
                handleNativeSnapshot(msg);
            });
            nativePort.onDisconnect.addListener(() => {
                nativePort = null;
                setTimeout(connectNativeBridge, 2000);
            });
            nativePort.postMessage({ type: "getUltimaDarkConfig" });
        } catch {
            nativePort = null;
        }
    }

    browser.storage.local.get(CACHE_KEY).then((res) => {
        if (res && res[CACHE_KEY] && typeof res[CACHE_KEY] === "object") {
            autoDarkCache = res[CACHE_KEY];
        }
    }).catch(() => {}).finally(() => {
        connectNativeBridge();
    });
})();
