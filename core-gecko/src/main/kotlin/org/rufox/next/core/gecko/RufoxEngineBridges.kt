package org.rufox.next.core.gecko

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.ExperimentalGeckoViewApi
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.DomainCookieGroup
import org.rufox.next.core.model.GeckoPrefKind
import org.rufox.next.core.model.GeckoPrefState
import org.rufox.next.core.model.RufoxCookieItem
import org.rufox.next.core.model.RufoxGeckoPrefsCatalog
import org.rufox.next.core.model.ThemeMode
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object RufoxDarkModeBridge {
    private const val EXT_ID = "darkreader@rufox"
    private const val EXT_URI = "resource://android/assets/extensions/darkreader/"
    private const val NATIVE_APP = "rufox"

    @Volatile
    private var installed: Boolean = false

    @Volatile
    private var activePort: WebExtension.Port? = null

    @Volatile
    private var recolorEnabled: Boolean = true

    @Volatile
    private var disabledHosts: List<String> = emptyList()

    @OptIn(ExperimentalGeckoViewApi::class)
    fun syncSettings(runtime: GeckoRuntime, settings: BrowserSettings) {
        recolorEnabled = settings.darkSitesEnabled
        disabledHosts = settings.darkSitesExceptions
        val wantDarkContent = settings.darkSitesEnabled || settings.themeMode != ThemeMode.LIGHT
        val contentOverride = if (wantDarkContent) 0 else 1
        val darkBg = if (settings.themeMode == ThemeMode.AMOLED) "#000000" else "#15141A"

        runCatching {
            GeckoPreferenceController.setGeckoPref(
                "layout.css.prefers-color-scheme.content-override",
                contentOverride,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "nglayout.initialpaint.delay",
                0,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            GeckoPreferenceController.setGeckoPref(
                "browser.display.background_color.dark",
                darkBg,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }

        if (!installed) {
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
        } else {
            activePort?.let { sendSnapshot(it) }
        }
    }

    private fun sendSnapshot(port: WebExtension.Port) {
        val arr = JSONArray()
        disabledHosts.forEach { arr.put(it) }
        val payload = JSONObject()
            .put("disabledFor", arr)
            .put("recolor", recolorEnabled)
        runCatching { port.postMessage(payload) }
    }
}

object RufoxCookieBridge {
    private const val EXT_ID = "cookies@rufox"
    private const val EXT_URI = "resource://android/assets/extensions/cookies/"
    private const val NATIVE_APP = "rufox"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val seq = AtomicInteger(1)
    private val pendingCallbacks = ConcurrentHashMap<Int, (JSONObject) -> Unit>()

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

    fun listAllCookies(
        runtime: GeckoRuntime,
        containerIds: List<String>,
        onResult: (List<DomainCookieGroup>) -> Unit
    ) {
        ensureInstalled(runtime)
        dispatchWithRetry(attempt = 0) { port ->
            if (port == null) {
                onResult(emptyList())
                return@dispatchWithRetry
            }
            val id = seq.getAndIncrement()
            val ctxArr = JSONArray()
            containerIds.forEach { ctxArr.put(it) }
            val req = JSONObject()
                .put("id", id)
                .put("cmd", "listAll")
                .put("contextIds", ctxArr)
            pendingCallbacks[id] = { resp ->
                val list = parseCookies(resp.optJSONArray("cookies"))
                val grouped = list
                    .groupBy { it.domain.removePrefix(".").lowercase(Locale.ROOT) }
                    .entries
                    .filter { it.key.isNotBlank() }
                    .map { (host, cookies) -> DomainCookieGroup(host = host, cookies = cookies.sortedBy { c -> c.name }) }
                    .sortedWith(compareByDescending<DomainCookieGroup> { it.cookies.size }.thenBy { it.host })
                onResult(grouped)
            }
            runCatching { port.postMessage(req) }.onFailure {
                pendingCallbacks.remove(id)
                onResult(emptyList())
            }
        }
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
            pendingCallbacks[id] = { resp ->
                onDone(resp.optInt("removed", 0))
            }
            runCatching { port.postMessage(req) }.onFailure {
                pendingCallbacks.remove(id)
                onDone(0)
            }
        }
    }

    private fun dispatchWithRetry(attempt: Int, action: (WebExtension.Port?) -> Unit) {
        val current = activePort
        if (current != null) {
            action(current)
            return
        }
        if (attempt >= 4) {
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

@OptIn(ExperimentalGeckoViewApi::class)
object RufoxGeckoPrefsBridge {
    fun enforceZeroTelemetry() {
        RufoxGeckoPrefsCatalog.telemetryKeys.forEach { key ->
            runCatching {
                GeckoPreferenceController.setGeckoPref(key, false, GeckoPreferenceController.PREF_BRANCH_USER)
            }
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
