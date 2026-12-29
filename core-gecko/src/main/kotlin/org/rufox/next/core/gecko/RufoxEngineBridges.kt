package org.rufox.next.core.gecko

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.DarkSitesMode
import org.rufox.next.core.model.DomainCookieGroup
import org.rufox.next.core.model.ExportedGeckoPref
import org.rufox.next.core.model.GeckoPrefKind
import org.rufox.next.core.model.GeckoPrefState
import org.rufox.next.core.model.RufoxContainerSpec
import org.rufox.next.core.model.RufoxCookieItem
import org.rufox.next.core.model.RufoxGeckoPrefsCatalog
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.ThemeMode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

object RufoxDarkModeBridge {
    private const val ULTIMA_EXT_ID = "ultimadark@rufox"
    private const val ULTIMA_EXT_URI = "resource://android/assets/extensions/ultimadark/"
    private const val EXT_ID = "darkreader@rufox"
    private const val EXT_URI = "resource://android/assets/extensions/darkreader/"
    private const val CHROME_EXT_ID = "chromedark@rufox"
    private const val CHROME_EXT_URI = "resource://android/assets/extensions/chromedark/"
    private const val BG_MEDIA_EXT_ID = "bgmedia@rufox"
    private const val BG_MEDIA_EXT_URI = "resource://android/assets/extensions/bgmedia/"
    private const val NATIVE_APP = "rufox"
    private const val DARK_INITIAL_PAINT_DELAY_MS = 180
    private val LEGACY_COLOR_PREFS = listOf(
        "browser.display.background_color",
        "browser.display.foreground_color",
        "browser.display.document_color_use",
        "browser.display.use_system_colors",
        "ui.systemUsesDarkTheme"
    )

    private val syncGeneration = AtomicLong(0L)

    @Volatile
    private var legacyPrefsCleared: Boolean = false

    @Volatile
    private var ultimaBinding: Boolean = false

    @Volatile
    private var ultimaPort: WebExtension.Port? = null

    @Volatile
    private var darkReaderBinding: Boolean = false

    @Volatile
    private var activePort: WebExtension.Port? = null

    @Volatile
    private var chromeBinding: Boolean = false

    @Volatile
    private var chromePort: WebExtension.Port? = null

    @Volatile
    private var bgMediaBinding: Boolean = false

    @Volatile
    private var bgMediaPort: WebExtension.Port? = null

    @Volatile
    private var ultimaDarkEnabled: Boolean = true

    @Volatile
    private var autoSkipDarkSites: Boolean = true

    @Volatile
    private var recolorEnabled: Boolean = false

    @Volatile
    private var chromeDarkEnabled: Boolean = false

    @Volatile
    private var amoledEnabled: Boolean = false

    @Volatile
    private var bgMediaEnabled: Boolean = true

    @Volatile
    private var disabledHosts: List<String> = emptyList()

    @Volatile
    private var activeHost: String? = null

    @Volatile
    private var lastAppliedSchemeKey: String = ""

    @Volatile
    private var lastSyncedSettings: BrowserSettings? = null

    @Volatile
    private var rfpAuditDone: Boolean = false

    private fun normalizeHost(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().lowercase().removePrefix("www.").removeSuffix(".")
        return cleaned.takeIf { it.isNotEmpty() }
    }

    private fun isHostExcluded(host: String?, exceptions: List<String>): Boolean {
        val cleanHost = normalizeHost(host) ?: return false
        return exceptions.any { rule ->
            val cleanRule = normalizeHost(rule) ?: return@any false
            cleanHost == cleanRule || cleanHost.endsWith(".$cleanRule")
        }
    }

    private fun clearLegacyColorPrefsOnce() {
        if (legacyPrefsCleared) return
        legacyPrefsCleared = true
        LEGACY_COLOR_PREFS.forEach { pref ->
            runCatching {
                GeckoPreferenceController.clearGeckoUserPref(pref).accept(
                    {},
                    { legacyPrefsCleared = false }
                )
            }.onFailure { legacyPrefsCleared = false }
        }
    }

    private fun ensureDarkCompatibleFingerprinting(runtime: GeckoRuntime, wantDarkContent: Boolean) {
        if (!wantDarkContent) return
        runCatching {
            GeckoPreferenceController.getGeckoPrefs(
                listOf("privacy.resistFingerprinting", "privacy.fingerprintingProtection")
            ).accept(
                { prefs ->
                    val byKey = prefs.orEmpty().associateBy { it.pref }
                    val legacyRfp = (byKey["privacy.resistFingerprinting"]?.getValue() as? Boolean) == true
                    val overrideValue = "-CSSPrefersColorScheme"
                    runCatching {
                        if (legacyRfp) {
                            GeckoPreferenceController.setGeckoPref(
                                "privacy.resistFingerprinting",
                                false,
                                GeckoPreferenceController.PREF_BRANCH_USER
                            )
                            GeckoPreferenceController.setGeckoPref(
                                "privacy.fingerprintingProtection",
                                true,
                                GeckoPreferenceController.PREF_BRANCH_USER
                            )
                            GeckoPreferenceController.setGeckoPref(
                                "privacy.fingerprintingProtection.pbmode",
                                true,
                                GeckoPreferenceController.PREF_BRANCH_USER
                            )
                            runtime.settings.setFingerprintingProtection(true)
                            runtime.settings.setFingerprintingProtectionPrivateBrowsing(true)
                        }
                        GeckoPreferenceController.setGeckoPref(
                            "privacy.fingerprintingProtection.overrides",
                            overrideValue,
                            GeckoPreferenceController.PREF_BRANCH_USER
                        )
                        GeckoPreferenceController.setGeckoPref(
                            "privacy.baselineFingerprintingProtection.overrides",
                            overrideValue,
                            GeckoPreferenceController.PREF_BRANCH_USER
                        )
                        runtime.settings.setFingerprintingProtectionOverrides(overrideValue)
                        runtime.settings.setBaselineFingerprintingProtectionOverrides(overrideValue)
                    }
                    rfpAuditDone = true
                },
                { rfpAuditDone = false }
            )
        }.onFailure { rfpAuditDone = false }
    }

    private fun applyColorSchemeForActiveHost(runtime: GeckoRuntime, settings: BrowserSettings) {
        clearLegacyColorPrefsOnce()
        val hostExcluded = isHostExcluded(activeHost, settings.darkSitesExceptions)
        val wantDarkContent = settings.themeMode != ThemeMode.LIGHT || (settings.darkSitesEnabled && !hostExcluded)
        val contentOverride = if (wantDarkContent) 0 else 1
        val paintDelayMs = if (
            settings.darkSitesEnabled &&
            settings.darkSitesMode != DarkSitesMode.ULTIMA_DARK &&
            !hostExcluded
        ) {
            DARK_INITIAL_PAINT_DELAY_MS
        } else {
            0
        }
        val darkBg = if (settings.themeMode == ThemeMode.AMOLED) "#000000" else "#121214"
        val schemeKey = "$wantDarkContent|$paintDelayMs|$darkBg"
        if (schemeKey == lastAppliedSchemeKey && rfpAuditDone) return
        lastAppliedSchemeKey = schemeKey

        ensureDarkCompatibleFingerprinting(runtime, wantDarkContent)

        runCatching {
            runtime.settings.setPreferredColorScheme(
                if (wantDarkContent) GeckoRuntimeSettings.COLOR_SCHEME_DARK
                else GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
            )
            GeckoPreferenceController.setGeckoPref(
                "layout.css.prefers-color-scheme.content-override",
                contentOverride,
                GeckoPreferenceController.PREF_BRANCH_USER
            ).accept({}, { lastAppliedSchemeKey = "" })
            GeckoPreferenceController.setGeckoPref(
                "nglayout.initialpaint.delay",
                paintDelayMs,
                GeckoPreferenceController.PREF_BRANCH_USER
            ).accept({}, { lastAppliedSchemeKey = "" })
            GeckoPreferenceController.setGeckoPref(
                "nglayout.initialpaint.delay_in_oopif",
                paintDelayMs,
                GeckoPreferenceController.PREF_BRANCH_USER
            ).accept({}, { lastAppliedSchemeKey = "" })
            GeckoPreferenceController.setGeckoPref(
                "browser.display.background_color.dark",
                darkBg,
                GeckoPreferenceController.PREF_BRANCH_USER
            ).accept({}, { lastAppliedSchemeKey = "" })
        }.onFailure { lastAppliedSchemeKey = "" }
    }

    fun onActiveUrlChanged(runtime: GeckoRuntime, url: String?, settings: BrowserSettings) {
        lastSyncedSettings = settings
        val extracted = url?.let { RufoxUrlResolver.extractHost(it) }
        val normalized = normalizeHost(extracted)
        if (normalized == activeHost && rfpAuditDone) return
        activeHost = normalized
        applyColorSchemeForActiveHost(runtime, settings)
    }

    fun syncSettings(runtime: GeckoRuntime, settings: BrowserSettings) {
        val gen = syncGeneration.incrementAndGet()
        lastSyncedSettings = settings
        val useUltima = settings.darkSitesEnabled && settings.darkSitesMode == DarkSitesMode.ULTIMA_DARK
        val useChromeLab = settings.darkSitesEnabled && settings.darkSitesMode == DarkSitesMode.CHROME_LAB
        val useDarkReader = settings.darkSitesEnabled && settings.darkSitesMode == DarkSitesMode.DARK_READER
        ultimaDarkEnabled = useUltima
        recolorEnabled = useDarkReader
        chromeDarkEnabled = useChromeLab
        amoledEnabled = settings.themeMode == ThemeMode.AMOLED
        autoSkipDarkSites = settings.darkSitesAutoDetect
        bgMediaEnabled = settings.backgroundMediaPlayback
        disabledHosts = settings.darkSitesExceptions

        lastAppliedSchemeKey = ""
        rfpAuditDone = false
        applyColorSchemeForActiveHost(runtime, settings)
        runCatching {
            GeckoPreferenceController.setGeckoPref(
                "media.suspend-bkgnd-video.enabled",
                !settings.backgroundMediaPlayback,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "media.block-autoplay-until-in-foreground",
                !settings.backgroundMediaPlayback,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }

        if (useUltima) {
            activePort?.let { sendSnapshot(it) }
            chromePort?.let { sendChromeSnapshot(it) }
            ensureUltimaDark(runtime)
            uninstallBuiltInIfPresent(runtime, EXT_ID, gen)
            uninstallBuiltInIfPresent(runtime, CHROME_EXT_ID, gen)
        } else if (useDarkReader) {
            ultimaPort?.let { sendUltimaSnapshot(it) }
            chromePort?.let { sendChromeSnapshot(it) }
            ensureDarkReader(runtime)
            uninstallBuiltInIfPresent(runtime, ULTIMA_EXT_ID, gen)
            uninstallBuiltInIfPresent(runtime, CHROME_EXT_ID, gen)
        } else if (useChromeLab) {
            ultimaPort?.let { sendUltimaSnapshot(it) }
            activePort?.let { sendSnapshot(it) }
            ensureChromeDark(runtime)
            uninstallBuiltInIfPresent(runtime, ULTIMA_EXT_ID, gen)
            uninstallBuiltInIfPresent(runtime, EXT_ID, gen)
        } else {
            ultimaPort?.let { sendUltimaSnapshot(it) }
            activePort?.let { sendSnapshot(it) }
            chromePort?.let { sendChromeSnapshot(it) }
            uninstallBuiltInIfPresent(runtime, ULTIMA_EXT_ID, gen)
            uninstallBuiltInIfPresent(runtime, EXT_ID, gen)
            uninstallBuiltInIfPresent(runtime, CHROME_EXT_ID, gen)
        }
        ensureBgMedia(runtime)
    }

    fun clearAutoDarkCache() {
        ultimaPort?.let { port ->
            sendUltimaSnapshot(port, clearAutoCache = true)
        }
    }

    fun forceIncludeDarkHost(host: String) {
        val clean = normalizeHost(host) ?: return
        ultimaPort?.let { port ->
            sendUltimaSnapshot(port, forceIncludeHost = clean)
        }
    }

    private fun uninstallBuiltInIfPresent(runtime: GeckoRuntime, extId: String, expectedGen: Long) {
        runtime.webExtensionController.list().accept(
            { list ->
                if (syncGeneration.get() != expectedGen) return@accept
                if (extId == ULTIMA_EXT_ID && ultimaDarkEnabled) return@accept
                if (extId == EXT_ID && recolorEnabled) return@accept
                if (extId == CHROME_EXT_ID && chromeDarkEnabled) return@accept
                val target = list.orEmpty().firstOrNull { it.id == extId }
                if (target != null) {
                    if (extId == ULTIMA_EXT_ID) {
                        ultimaPort?.let { runCatching { it.disconnect() } }
                        ultimaPort = null
                        ultimaBinding = false
                    } else if (extId == EXT_ID) {
                        activePort?.let { runCatching { it.disconnect() } }
                        activePort = null
                        darkReaderBinding = false
                    } else if (extId == CHROME_EXT_ID) {
                        chromePort?.let { runCatching { it.disconnect() } }
                        chromePort = null
                        chromeBinding = false
                    }
                    runCatching {
                        runtime.webExtensionController.uninstall(target).accept(
                            {
                                if (extId == ULTIMA_EXT_ID && ultimaDarkEnabled) {
                                    ensureUltimaDark(runtime)
                                } else if (extId == EXT_ID && recolorEnabled) {
                                    ensureDarkReader(runtime)
                                } else if (extId == CHROME_EXT_ID && chromeDarkEnabled) {
                                    ensureChromeDark(runtime)
                                }
                            },
                            {
                                if (extId == ULTIMA_EXT_ID && ultimaDarkEnabled) {
                                    ensureUltimaDark(runtime)
                                } else if (extId == EXT_ID && recolorEnabled) {
                                    ensureDarkReader(runtime)
                                } else if (extId == CHROME_EXT_ID && chromeDarkEnabled) {
                                    ensureChromeDark(runtime)
                                }
                            }
                        )
                    }
                }
            },
            {}
        )
    }

    private fun ensureUltimaDark(runtime: GeckoRuntime) {
        val currentPort = ultimaPort
        if (currentPort != null) {
            sendUltimaSnapshot(currentPort)
            return
        }
        if (ultimaBinding) return
        ultimaBinding = true
        runtime.webExtensionController.ensureBuiltIn(ULTIMA_EXT_URI, ULTIMA_EXT_ID).accept(
            { ext ->
                ultimaBinding = false
                if (!ultimaDarkEnabled) return@accept
                if (ext != null) {
                    ext.setMessageDelegate(
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                ultimaPort = port
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        if (obj.optString("type") == "getUltimaDarkConfig") {
                                            sendUltimaSnapshot(port)
                                        }
                                    }

                                    override fun onDisconnect(port: WebExtension.Port) {
                                        if (ultimaPort === port) {
                                            ultimaPort = null
                                        }
                                    }
                                })
                                sendUltimaSnapshot(port)
                                lastSyncedSettings?.let {
                                    lastAppliedSchemeKey = ""
                                    legacyPrefsCleared = false
                                    rfpAuditDone = false
                                    applyColorSchemeForActiveHost(runtime, it)
                                }
                            }
                        },
                        NATIVE_APP
                    )
                }
            },
            { ultimaBinding = false }
        )
    }

    private fun ensureDarkReader(runtime: GeckoRuntime) {
        val currentPort = activePort
        if (currentPort != null) {
            sendSnapshot(currentPort)
            return
        }
        if (darkReaderBinding) return
        darkReaderBinding = true
        runtime.webExtensionController.ensureBuiltIn(EXT_URI, EXT_ID).accept(
            { ext ->
                darkReaderBinding = false
                if (!recolorEnabled) return@accept
                if (ext != null) {
                    ext.setMessageDelegate(
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                activePort = port
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        if (obj.optString("type") == "getSiteExceptions") {
                                            sendSnapshot(port)
                                        }
                                    }

                                    override fun onDisconnect(port: WebExtension.Port) {
                                        if (activePort === port) {
                                            activePort = null
                                        }
                                    }
                                })
                                sendSnapshot(port)
                                lastSyncedSettings?.let {
                                    lastAppliedSchemeKey = ""
                                    legacyPrefsCleared = false
                                    rfpAuditDone = false
                                    applyColorSchemeForActiveHost(runtime, it)
                                }
                            }
                        },
                        NATIVE_APP
                    )
                }
            },
            { darkReaderBinding = false }
        )
    }

    private fun ensureChromeDark(runtime: GeckoRuntime) {
        val currentPort = chromePort
        if (currentPort != null) {
            sendChromeSnapshot(currentPort)
            return
        }
        if (chromeBinding) return
        chromeBinding = true
        runtime.webExtensionController.ensureBuiltIn(CHROME_EXT_URI, CHROME_EXT_ID).accept(
            { ext ->
                chromeBinding = false
                if (!chromeDarkEnabled) return@accept
                if (ext != null) {
                    ext.setMessageDelegate(
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                chromePort = port
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        if (obj.optString("type") == "getChromeDarkConfig") {
                                            sendChromeSnapshot(port)
                                        }
                                    }

                                    override fun onDisconnect(port: WebExtension.Port) {
                                        if (chromePort === port) {
                                            chromePort = null
                                        }
                                    }
                                })
                                sendChromeSnapshot(port)
                                lastSyncedSettings?.let {
                                    lastAppliedSchemeKey = ""
                                    legacyPrefsCleared = false
                                    rfpAuditDone = false
                                    applyColorSchemeForActiveHost(runtime, it)
                                }
                            }
                        },
                        NATIVE_APP
                    )
                }
            },
            { chromeBinding = false }
        )
    }

    private fun ensureBgMedia(runtime: GeckoRuntime) {
        val currentPort = bgMediaPort
        if (currentPort != null) {
            sendBgMediaSnapshot(currentPort)
            return
        }
        if (bgMediaBinding) return
        bgMediaBinding = true
        runtime.webExtensionController.ensureBuiltIn(BG_MEDIA_EXT_URI, BG_MEDIA_EXT_ID).accept(
            { ext ->
                bgMediaBinding = false
                if (ext != null) {
                    ext.setMessageDelegate(
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                bgMediaPort = port
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        if (obj.optString("type") == "getBgMedia") {
                                            sendBgMediaSnapshot(port)
                                        }
                                    }

                                    override fun onDisconnect(port: WebExtension.Port) {
                                        if (bgMediaPort === port) {
                                            bgMediaPort = null
                                        }
                                    }
                                })
                                sendBgMediaSnapshot(port)
                            }
                        },
                        NATIVE_APP
                    )
                }
            },
            { bgMediaBinding = false }
        )
    }

    private fun sendUltimaSnapshot(
        port: WebExtension.Port,
        clearAutoCache: Boolean = false,
        forceIncludeHost: String? = null
    ) {
        val arr = JSONArray()
        disabledHosts.forEach { arr.put(it) }
        val payload = JSONObject()
            .put("enabled", ultimaDarkEnabled)
            .put("amoled", amoledEnabled)
            .put("autoSkipDarkSites", autoSkipDarkSites)
            .put("disabledHosts", arr)
        if (clearAutoCache) {
            payload.put("clearAutoCache", true)
        }
        if (!forceIncludeHost.isNullOrBlank()) {
            payload.put("forceIncludeHost", forceIncludeHost)
        }
        runCatching { port.postMessage(payload) }
    }

    private fun sendSnapshot(port: WebExtension.Port) {
        val arr = JSONArray()
        disabledHosts.forEach { arr.put(it) }
        val payload = JSONObject()
            .put("disabledFor", arr)
            .put("recolor", recolorEnabled)
            .put("amoled", amoledEnabled)
        runCatching { port.postMessage(payload) }
    }

    private fun sendChromeSnapshot(port: WebExtension.Port) {
        val arr = JSONArray()
        disabledHosts.forEach { arr.put(it) }
        val payload = JSONObject()
            .put("disabledFor", arr)
            .put("enabled", chromeDarkEnabled)
            .put("amoled", amoledEnabled)
        runCatching { port.postMessage(payload) }
    }

    private fun sendBgMediaSnapshot(port: WebExtension.Port) {
        val payload = JSONObject().put("enabled", bgMediaEnabled)
        runCatching { port.postMessage(payload) }
    }
}

object RufoxCookieBridge {
    private const val EXT_ID = "cookies@rufox"
    private const val EXT_URI = "resource://android/assets/extensions/cookies/"
    private const val NATIVE_APP = "rufox"
    private const val SET_CHUNK = 200

    const val SITE_STORAGE_FLAGS: Long =
        StorageController.ClearFlags.COOKIES or
            StorageController.ClearFlags.DOM_STORAGES or
            StorageController.ClearFlags.ALL_CACHES or
            StorageController.ClearFlags.AUTH_SESSIONS

    private val mainHandler = Handler(Looper.getMainLooper())
    private val seq = AtomicInteger(1)
    private val pendingCallbacks = ConcurrentHashMap<Int, (JSONObject) -> Unit>()
    private const val CALLBACK_TIMEOUT_MS = 10_000L

    private fun registerCallback(id: Int, callback: (JSONObject) -> Unit) {
        pendingCallbacks[id] = callback
        mainHandler.postDelayed(
            {
                pendingCallbacks.remove(id)?.invoke(JSONObject())
            },
            CALLBACK_TIMEOUT_MS
        )
    }

    private fun drainPendingCallbacks() {
        val keys = pendingCallbacks.keys.toList()
        keys.forEach { key ->
            pendingCallbacks.remove(key)?.invoke(JSONObject())
        }
    }

    @Volatile
    private var installed: Boolean = false

    @Volatile
    private var activePort: WebExtension.Port? = null

    fun ensureInstalled(runtime: GeckoRuntime) {
        if (installed) return
        installed = true
        runtime.webExtensionController.ensureBuiltIn(EXT_URI, EXT_ID).accept(
            { ext ->
                if (ext != null) {
                    ext.setMessageDelegate(
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                activePort = port
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        val id = obj.optInt("id", -1)
                                        if (id > 0) {
                                            pendingCallbacks.remove(id)?.invoke(obj)
                                        }
                                    }

                                    override fun onDisconnect(port: WebExtension.Port) {
                                        if (activePort === port) {
                                            activePort = null
                                        }
                                        drainPendingCallbacks()
                                    }
                                })
                            }
                        },
                        NATIVE_APP
                    )
                } else {
                    installed = false
                }
            },
            { installed = false }
        )
    }

    fun listNormalCookies(
        runtime: GeckoRuntime,
        onResult: (List<RufoxCookieItem>) -> Unit
    ) {
        ensureInstalled(runtime)
        dispatchWithRetry(attempt = 0) { port ->
            if (port == null) {
                onResult(emptyList())
                return@dispatchWithRetry
            }
            val id = seq.getAndIncrement()
            val req = JSONObject()
                .put("id", id)
                .put("cmd", "list")
            registerCallback(id) { resp ->
                onResult(parseCookies(resp.optJSONArray("cookies")))
            }
            runCatching { port.postMessage(req) }.onFailure {
                pendingCallbacks.remove(id)
                onResult(emptyList())
            }
        }
    }

    fun listAllCookiesRaw(
        runtime: GeckoRuntime,
        containerIds: List<String>,
        onResult: (List<RufoxCookieItem>) -> Unit
    ) {
        ensureInstalled(runtime)
        dispatchWithRetry(attempt = 0) { port ->
            if (port == null) {
                onResult(emptyList())
                return@dispatchWithRetry
            }
            val id = seq.getAndIncrement()
            val ctxArr = JSONArray()
            containerIds.filter { RufoxContainerSpec.isValidContextId(it) }.forEach { ctxArr.put(it) }
            val req = JSONObject()
                .put("id", id)
                .put("cmd", "listAll")
                .put("contextIds", ctxArr)
            registerCallback(id) { resp ->
                onResult(parseCookies(resp.optJSONArray("cookies")))
            }
            runCatching { port.postMessage(req) }.onFailure {
                pendingCallbacks.remove(id)
                onResult(emptyList())
            }
        }
    }

    fun listAllCookies(
        runtime: GeckoRuntime,
        containerIds: List<String>,
        onResult: (List<DomainCookieGroup>) -> Unit
    ) {
        listAllCookiesRaw(runtime, containerIds) { list ->
            val grouped = list
                .groupBy { RufoxUrlResolver.baseDomain(it.host) }
                .entries
                .filter { it.key.isNotBlank() }
                .map { (base, cookies) ->
                    DomainCookieGroup(
                        host = base,
                        cookies = cookies.sortedWith(compareBy<RufoxCookieItem> { it.host }.thenBy { it.name })
                    )
                }
                .sortedBy { it.host }
            onResult(grouped)
        }
    }

    fun listUnpartitionedSite(
        runtime: GeckoRuntime,
        baseDomain: String,
        onResult: (List<RufoxCookieItem>) -> Unit
    ) {
        ensureInstalled(runtime)
        dispatchWithRetry(attempt = 0) { port ->
            if (port == null) {
                onResult(emptyList())
                return@dispatchWithRetry
            }
            val id = seq.getAndIncrement()
            val req = JSONObject()
                .put("id", id)
                .put("cmd", "listUnpartitionedSite")
                .put("domain", baseDomain)
            registerCallback(id) { resp ->
                onResult(parseCookies(resp.optJSONArray("cookies")))
            }
            runCatching { port.postMessage(req) }.onFailure {
                pendingCallbacks.remove(id)
                onResult(emptyList())
            }
        }
    }

    fun setCookies(
        runtime: GeckoRuntime,
        cookies: List<RufoxCookieItem>,
        onDone: (written: Int) -> Unit
    ) {
        if (cookies.isEmpty()) {
            onDone(0)
            return
        }
        ensureInstalled(runtime)
        val chunks = cookies.chunked(SET_CHUNK)
        fun sendChunk(index: Int, totalWritten: Int) {
            if (index >= chunks.size) {
                onDone(totalWritten)
                return
            }
            dispatchWithRetry(attempt = 0) { port ->
                if (port == null) {
                    onDone(totalWritten)
                    return@dispatchWithRetry
                }
                val id = seq.getAndIncrement()
                val arr = JSONArray()
                chunks[index].forEach { c ->
                    val obj = JSONObject()
                        .put("name", c.name)
                        .put("value", c.value)
                        .put("domain", c.domain)
                        .put("hostOnly", !c.domain.startsWith("."))
                        .put("path", c.path.ifBlank { "/" })
                        .put("secure", c.secure)
                        .put("httpOnly", c.httpOnly)
                        .put("sameSite", c.sameSite.ifBlank { "unspecified" })
                        .put("session", c.session)
                        .put("expirationDate", c.expirationDate)
                        .put("firstPartyDomain", c.firstPartyDomain)
                        .put("partitionTopLevelSite", c.partitionTopLevelSite)
                    if (RufoxContainerSpec.isValidContainerStoreId(c.storeId)) {
                        obj.put("storeId", c.storeId)
                    }
                    arr.put(obj)
                }
                val req = JSONObject()
                    .put("id", id)
                    .put("cmd", "set")
                    .put("cookies", arr)
                registerCallback(id) { resp ->
                    if (resp.length() == 0) {
                        onDone(totalWritten)
                    } else {
                        val added = resp.optInt("written", 0)
                        sendChunk(index + 1, totalWritten + added)
                    }
                }
                runCatching { port.postMessage(req) }.onFailure {
                    pendingCallbacks.remove(id)
                    onDone(totalWritten)
                }
            }
        }
        sendChunk(0, 0)
    }

    fun removeCookies(
        runtime: GeckoRuntime,
        cookies: List<RufoxCookieItem>,
        onDone: (Int) -> Unit
    ) {
        ensureInstalled(runtime)
        dispatchWithRetry(attempt = 0) { port ->
            if (port == null || cookies.isEmpty()) {
                onDone(0)
                return@dispatchWithRetry
            }
            val id = seq.getAndIncrement()
            val arr = JSONArray()
            cookies.forEach { c ->
                arr.put(
                    JSONObject()
                        .put("name", c.name)
                        .put("domain", c.domain)
                        .put("path", c.path)
                        .put("secure", c.secure)
                        .put("storeId", c.storeId)
                        .put("firstPartyDomain", c.firstPartyDomain)
                        .put("partitionTopLevelSite", c.partitionTopLevelSite)
                )
            }
            val req = JSONObject()
                .put("id", id)
                .put("cmd", "remove")
                .put("cookies", arr)
            registerCallback(id) { resp ->
                onDone(resp.optInt("removed", 0))
            }
            runCatching { port.postMessage(req) }.onFailure {
                pendingCallbacks.remove(id)
                onDone(0)
            }
        }
    }

    fun clearBaseDomain(
        runtime: GeckoRuntime,
        baseDomain: String,
        everything: Boolean,
        onDone: () -> Unit
    ) {
        val flags = if (everything) SITE_STORAGE_FLAGS else StorageController.ClearFlags.COOKIES
        runtime.storageController.clearDataFromBaseDomain(baseDomain, flags).accept(
            { onDone() },
            { onDone() }
        )
    }

    private fun dispatchWithRetry(attempt: Int, action: (WebExtension.Port?) -> Unit) {
        val current = activePort
        if (current != null) {
            action(current)
            return
        }
        if (attempt >= 8) {
            action(null)
            return
        }
        mainHandler.postDelayed({ dispatchWithRetry(attempt + 1, action) }, 300L)
    }

    private fun parseCookies(arr: JSONArray?): List<RufoxCookieItem> {
        if (arr == null) return emptyList()
        val result = ArrayList<RufoxCookieItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            result.add(
                RufoxCookieItem(
                    name = obj.optString("name"),
                    value = obj.optString("value"),
                    domain = obj.optString("domain"),
                    path = obj.optString("path", "/"),
                    secure = obj.optBoolean("secure", false),
                    httpOnly = obj.optBoolean("httpOnly", false),
                    sameSite = obj.optString("sameSite", "unspecified"),
                    session = obj.optBoolean("session", true),
                    expirationDate = obj.optDouble("expirationDate", 0.0),
                    storeId = obj.optString("storeId", "firefox-default"),
                    firstPartyDomain = obj.optString("firstPartyDomain", ""),
                    partitionTopLevelSite = obj.optString("partitionTopLevelSite", "")
                )
            )
        }
        return result
    }
}

object RufoxGeckoPrefsBridge {
    fun enforceZeroTelemetry() {
        RufoxGeckoPrefsCatalog.telemetryKeys.forEach { key ->
            runCatching {
                GeckoPreferenceController.setGeckoPref(key, false, GeckoPreferenceController.PREF_BRANCH_USER)
            }
        }
        enforceWebExtensionRuntimePrefs()
    }

    fun enforceWebExtensionRuntimePrefs() {
        runCatching {
            GeckoPreferenceController.setGeckoPref(
                "extensions.webextensions.early_background_wakeup_on_request",
                true,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "extensions.webextensions.background-delayed-startup",
                false,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "extensions.webextOptionalPermissionPrompts",
                true,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "extensions.strictCompatibility",
                false,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "extensions.quarantinedDomains.enabled",
                false,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "extensions.webextensions.restrictedDomains",
                "",
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
    }

    fun loadCuratedPrefs(onResult: (prefs: List<GeckoPrefState>, telemetryClean: Boolean) -> Unit) {
        val specKeys = RufoxGeckoPrefsCatalog.specs.map { it.key }
        val allKeys = specKeys + RufoxGeckoPrefsCatalog.telemetryKeys
        runCatching {
            GeckoPreferenceController.getGeckoPrefs(allKeys).accept(
                { loaded ->
                    val byName = loaded.orEmpty().associateBy { it.pref }
                    val states = RufoxGeckoPrefsCatalog.specs.map { spec ->
                        val pref = byName[spec.key]
                        val rawValue = pref?.getValue()
                        val modified = pref?.userValue != null
                        when (spec.kind) {
                            GeckoPrefKind.BOOL -> GeckoPrefState(
                                spec = spec,
                                boolValue = (rawValue as? Boolean) ?: spec.defaultBool,
                                isModified = modified
                            )
                            GeckoPrefKind.INT_CHOICE -> GeckoPrefState(
                                spec = spec,
                                intValue = (rawValue as? Number)?.toInt() ?: spec.defaultInt,
                                isModified = modified
                            )
                        }
                    }
                    val telemetryClean = RufoxGeckoPrefsCatalog.telemetryKeys.none { key ->
                        (byName[key]?.getValue() as? Boolean) == true
                    }
                    onResult(states, telemetryClean)
                },
                {
                    onResult(RufoxGeckoPrefsCatalog.specs.map { GeckoPrefState(spec = it) }, true)
                }
            )
        }.onFailure {
            onResult(RufoxGeckoPrefsCatalog.specs.map { GeckoPrefState(spec = it) }, true)
        }
    }

    fun exportModifiedPrefs(onResult: (List<ExportedGeckoPref>) -> Unit) {
        val specKeys = RufoxGeckoPrefsCatalog.specs.map { it.key }
        runCatching {
            GeckoPreferenceController.getGeckoPrefs(specKeys).accept(
                { loaded ->
                    val modified = loaded.orEmpty().mapNotNull { pref ->
                        val userVal = pref.userValue ?: return@mapNotNull null
                        when (userVal) {
                            is Boolean -> ExportedGeckoPref(key = pref.pref, boolValue = userVal)
                            is Number -> ExportedGeckoPref(key = pref.pref, intValue = userVal.toInt())
                            is String -> ExportedGeckoPref(key = pref.pref, stringValue = userVal)
                            else -> null
                        }
                    }
                    onResult(modified)
                },
                { onResult(emptyList()) }
            )
        }.onFailure { onResult(emptyList()) }
    }

    fun applyImportedPrefs(prefs: List<ExportedGeckoPref>, onDone: () -> Unit) {
        val allowed = RufoxGeckoPrefsCatalog.specs.map { it.key }.toSet()
        prefs.filter { it.key in allowed }.forEach { pref ->
            runCatching {
                val b = pref.boolValue
                val iv = pref.intValue
                val s = pref.stringValue
                when {
                    b != null -> GeckoPreferenceController.setGeckoPref(pref.key, b, GeckoPreferenceController.PREF_BRANCH_USER)
                    iv != null -> GeckoPreferenceController.setGeckoPref(pref.key, iv, GeckoPreferenceController.PREF_BRANCH_USER)
                    s != null -> GeckoPreferenceController.setGeckoPref(pref.key, s, GeckoPreferenceController.PREF_BRANCH_USER)
                }
            }
        }
        onDone()
    }

    fun setBoolPref(key: String, value: Boolean, onDone: () -> Unit) {
        runCatching {
            GeckoPreferenceController.setGeckoPref(key, value, GeckoPreferenceController.PREF_BRANCH_USER)
                .accept({ onDone() }, { onDone() })
        }.onFailure { onDone() }
    }

    fun setIntPref(key: String, value: Int, onDone: () -> Unit) {
        runCatching {
            GeckoPreferenceController.setGeckoPref(key, value, GeckoPreferenceController.PREF_BRANCH_USER)
                .accept({ onDone() }, { onDone() })
        }.onFailure { onDone() }
    }

    fun resetPref(key: String, onDone: () -> Unit) {
        runCatching {
            GeckoPreferenceController.clearGeckoUserPref(key)
                .accept({ onDone() }, { onDone() })
        }.onFailure { onDone() }
    }
}
