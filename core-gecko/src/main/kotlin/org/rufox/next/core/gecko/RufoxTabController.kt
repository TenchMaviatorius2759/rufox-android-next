package org.rufox.next.core.gecko

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.gecko.EventDispatcher
import org.mozilla.gecko.util.GeckoBundle
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ExperimentalGeckoViewApi
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import org.rufox.next.core.model.AutoplayPolicy
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.CertificateInfoParser
import org.rufox.next.core.model.ClosedTabQueueLogic
import org.rufox.next.core.model.ClosedTabSnapshot
import org.rufox.next.core.model.ContextMenuData
import org.rufox.next.core.model.ExternalAppRequest
import org.rufox.next.core.model.MediaPlaybackState
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.OpenLinksInAppsMode
import org.rufox.next.core.model.PermissionPolicy
import org.rufox.next.core.model.PersistedSessionState
import org.rufox.next.core.model.RecentlyClosedTabsLogic
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxTabGroupName
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.SearchEngineConfig
import org.rufox.next.core.model.SitePermissionsConfig
import org.rufox.next.core.model.SnippetTranslationState
import org.rufox.next.core.model.TabCertificateInfo
import org.rufox.next.core.model.TabHistoryEntry
import org.rufox.next.core.model.TabHistoryNavigationLogic
import org.rufox.next.core.model.TabPartitionLogic
import org.rufox.next.core.model.TabReorderLogic
import org.rufox.next.core.model.TabSwipeOutcome
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.TrackingProtectionLevel
import org.rufox.next.core.model.TranslationPhase
import org.rufox.next.core.model.TranslatorConfig
import org.rufox.next.core.model.UndoTabAction
import org.rufox.next.core.model.UndoTabActionKind
import org.rufox.next.core.model.UndoTabActionQueueLogic
import org.rufox.next.core.model.WebChoiceOption
import org.rufox.next.core.model.WebPromptRequest
import java.io.InputStream
import java.math.BigInteger
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

data class PendingDownloadRequest(
    val url: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val body: InputStream?,
    val spoolFilePath: String? = null,
    val skipConfirmation: Boolean = false
)

data class BrowserEngineState(
    val tabs: List<RufoxTab> = emptyList(),
    val groups: List<RufoxTabGroup> = emptyList(),
    val activeTabId: String? = null,
    val fullscreenTabId: String? = null,
    val tabHistory: Map<String, List<TabHistoryEntry>> = emptyMap(),
    val certificatesByTabId: Map<String, TabCertificateInfo> = emptyMap(),
    val awaitingFirstPaintTabIds: Set<String> = emptySet(),
    val undoActionsQueue: List<UndoTabAction> = emptyList(),
    val recentlyClosedTabs: List<ClosedTabSnapshot> = emptyList(),
    val sessionRevision: Int = 0
) {
    val lastUndoAction: UndoTabAction?
        get() = undoActionsQueue.lastOrNull()
    val activeTab: RufoxTab?
        get() = tabs.firstOrNull { it.id == activeTabId }
    val activeTabCertificate: TabCertificateInfo?
        get() = activeTabId?.let { certificatesByTabId[it] }

    val activeTabGroup: RufoxTabGroup?
        get() = TabPartitionLogic.groupForTab(activeTab, groups)

    val activeGroupTabs: List<RufoxTab>
        get() {
            val active = activeTab ?: return emptyList()
            val grp = activeTabGroup ?: return emptyList()
            return tabs.filter {
                it.groupId == grp.id &&
                    it.isPrivate == active.isPrivate &&
                    it.contextId == active.contextId
            }
        }

    val activeTabHistory: List<TabHistoryEntry>
        get() = activeTabId?.let { tabHistory[it] }.orEmpty()

    val isInFullscreen: Boolean
        get() = fullscreenTabId != null && fullscreenTabId == activeTabId

    val isActiveTabAwaitingFirstPaint: Boolean
        get() = activeTabId != null && activeTabId in awaitingFirstPaintTabIds

    val normalTabCount: Int
        get() = TabPartitionLogic.countableNormalTabs(tabs).size

    val canSwipePrevTab: Boolean
        get() {
            val active = activeTab ?: return false
            val ordered = TabPartitionLogic.orderedSwipeTabs(tabs, groups, active)
            val idx = ordered.indexOfFirst { it.id == active.id }
            return idx > 0
        }

    val canSwipeNextTab: Boolean
        get() {
            val active = activeTab ?: return false
            val ordered = TabPartitionLogic.orderedSwipeTabs(tabs, groups, active)
            val idx = ordered.indexOfFirst { it.id == active.id }
            return idx >= 0 && idx < ordered.lastIndex
        }
}

class RufoxTabController(
    private val appContext: Context,
    private val runtime: GeckoRuntime,
    private val settingsProvider: () -> BrowserSettings,
    private val onHistoryVisit: (url: String, title: String, contextId: String?) -> Unit,
    private val onContextMenu: (ContextMenuData) -> Unit,
    private val onExternalDownload: (PendingDownloadRequest) -> Unit,
    private val onExternalAppRequest: (ExternalAppRequest) -> Unit = {},
    private val onWebPrompt: (WebPromptRequest) -> Unit = {},
    private val onMediaPlaybackChanged: (MediaPlaybackState) -> Unit = {},
    private val onActiveScrollChanged: (scrollY: Int) -> Unit = {},
    private val onRequestNotificationPermission: () -> Unit = {},
    private val onSaveSitePermissionOverride: (host: String, permissionType: Int, allowed: Boolean) -> Unit = { _, _, _ -> },
    private val onPersistSession: (PersistedSessionState) -> Unit
) {
    private val sessions = LinkedHashMap<String, GeckoSession>()
    private val committedUrls = LinkedHashMap<String, String>()
    private val killedTabIds = HashSet<String>()
    private val ministryAutoAttemptAt = HashMap<String, Long>()
    private val doNotInterceptAppLinks = HashMap<String, Long>()
    private val recentActiveTabIds = ArrayDeque<String>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingPersistRunnable: Runnable? = null
    private var lastMarkedActiveTabId: String? = null
    @Volatile
    private var isActivityStarted: Boolean = true
    private var activityStoppedAtMs: Long = 0L
    private val _state = MutableStateFlow(BrowserEngineState())
    val state: StateFlow<BrowserEngineState> = _state.asStateFlow()
    private val _activeScrollY = MutableStateFlow(0)
    val activeScrollY: StateFlow<Int> = _activeScrollY.asStateFlow()
    private var restored = false
    private var activeMediaSession: MediaSession? = null
    private val tabMediaSessions = HashMap<String, MediaSession>()
    private var currentMediaState: MediaPlaybackState = MediaPlaybackState()
    @Volatile
    private var currentMediaArtwork: Bitmap? = null
    private var mediaArtworkRequestId: Long = 0L
    private var pipKeepActiveTabId: String? = null
    private val paintCurtainRunnables = LinkedHashMap<String, Runnable>()
    @Volatile
    private var clearColorArgb: Int = 0xFF15141A.toInt()

    fun updateSurfaceClearColor(colorArgb: Int) {
        clearColorArgb = colorArgb
        sessions.values.forEach { session ->
            if (session.isOpen) {
                runCatching { session.compositorController.setClearColor(colorArgb) }
            }
        }
    }

    fun getSession(tabId: String?): GeckoSession? {
        if (tabId == null) return null
        val existing = sessions[tabId]
        if (existing != null && existing.isOpen && tabId !in killedTabIds) return existing
        if (existing != null) {
            sessions.remove(tabId)
            RufoxWebExtensionManager.detachSession(tabId)
        }
        killedTabIds.remove(tabId)
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return null
        val created = createAndAttachSession(tab)
        sessions[tabId] = created
        created.open(runtime)
        created.compositorController.setClearColor(clearColorArgb)
        val isActive = tabId == _state.value.activeTabId
        created.setActive(isActive)
        if (isActive) {
            runtime.webExtensionController.setTabActive(created, true)
        }
        val canLoad = RufoxUrlResolver.isSafeNavigableUrl(tab.url) || RufoxUrlResolver.isSafeExtensionPageUrl(tab.url)
        if (tab.url.isNotBlank() && tab.url != "about:blank" && canLoad) {
            created.loadUri(tab.url)
        }
        return created
    }

    fun onActivityStarted() {
        isActivityStarted = true
    }

    fun onActivityResumed() {
        isActivityStarted = true
        val stoppedDurationMs = if (activityStoppedAtMs > 0L) {
            android.os.SystemClock.elapsedRealtime() - activityStoppedAtMs
        } else {
            0L
        }
        activityStoppedAtMs = 0L
        val activeId = _state.value.activeTabId ?: return
        val tab = _state.value.tabs.firstOrNull { it.id == activeId } ?: return
        val existing = sessions[activeId]
        if (existing == null || !existing.isOpen || activeId in killedTabIds) {
            recoverTabSession(activeId)
            return
        }
        if (!tab.isLoading && activeId in _state.value.awaitingFirstPaintTabIds) {
            clearTabAwaitingFirstPaint(activeId, delayMs = 0L)
        }
        existing.compositorController.setClearColor(clearColorArgb)
        existing.setActive(true)
        runtime.webExtensionController.setTabActive(existing, true)
        if (stoppedDurationMs >= 15_000L) {
            _state.update { it.copy(sessionRevision = it.sessionRevision + 1) }
        }
    }

    fun onActivityStopped() {
        isActivityStarted = false
        activityStoppedAtMs = android.os.SystemClock.elapsedRealtime()
    }

    private fun recoverTabSession(tabId: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return
        killedTabIds.remove(tabId)
        clearTabAwaitingFirstPaint(tabId, delayMs = 0L)
        sessions.remove(tabId)?.let { old ->
            if (old.isOpen) {
                runCatching { old.close() }
            }
        }
        RufoxWebExtensionManager.detachSession(tabId)
        val created = createAndAttachSession(tab)
        sessions[tabId] = created
        created.open(runtime)
        created.compositorController.setClearColor(clearColorArgb)
        val isActive = tabId == _state.value.activeTabId
        created.setActive(isActive)
        if (isActive) {
            runtime.webExtensionController.setTabActive(created, true)
        }
        val targetUrl = committedUrls[tabId]?.takeIf { it.isNotBlank() && it != "about:blank" } ?: tab.url
        val canLoad = RufoxUrlResolver.isSafeNavigableUrl(targetUrl) || RufoxUrlResolver.isSafeExtensionPageUrl(targetUrl)
        if (targetUrl.isNotBlank() && targetUrl != "about:blank" && canLoad) {
            created.loadUri(targetUrl)
        }
        _state.update { it.copy(sessionRevision = it.sessionRevision + 1) }
    }

    private fun createSafeSessionContextId(contextId: String?): String? {
        if (contextId == null) return null
        if (contextId.isEmpty()) return "gvctxempty"
        return String.format(Locale.ROOT, "gvctx%x", BigInteger(contextId.toByteArray(Charsets.UTF_8)))
    }

    private fun dispatchSetPermissionByUri(
        host: String,
        permType: String,
        geckoValue: Int,
        contextId: String?,
        isPrivate: Boolean
    ) {
        val cleanHost = host.trim().lowercase(Locale.ROOT)
        if (cleanHost.isEmpty()) return
        runCatching {
            val bundle = GeckoBundle(5)
            bundle.putString("uri", "https://$cleanHost/")
            bundle.putString("perm", permType)
            bundle.putInt("newValue", geckoValue)
            bundle.putInt("privateId", if (isPrivate) 1 else 0)
            val safeCtx = createSafeSessionContextId(contextId)
            if (safeCtx != null) {
                bundle.putString("contextId", safeCtx)
            }
            EventDispatcher.getInstance().dispatch("GeckoView:SetPermissionByURI", bundle)
        }
    }

    private fun isHostNotificationAllowed(url: String): Boolean {
        val host = RufoxUrlResolver.extractHost(url)
        if (host.isEmpty()) return false
        val cfg = settingsProvider().sitePermissions
        val hostOverride = cfg.hostOverrides[host]?.notifications
        if (hostOverride != null) return hostOverride == PermissionPolicy.ALLOW
        val isException = cfg.exceptions.any { rule ->
            val clean = MinistryCertPolicy.normalizeInput(rule)
            clean.isNotEmpty() && (host == clean || host.endsWith(".$clean"))
        }
        return if (isException) true else cfg.notifications == PermissionPolicy.ALLOW
    }

    private fun refreshTabPriorityHints() {
        val cur = _state.value
        val activeId = cur.activeTabId
        cur.tabs.forEach { tab ->
            val session = sessions[tab.id] ?: return@forEach
            if (!session.isOpen) return@forEach
            val high = tab.id == activeId || isHostNotificationAllowed(tab.url)
            runCatching {
                session.setPriorityHint(
                    if (high) GeckoSession.PRIORITY_HIGH else GeckoSession.PRIORITY_DEFAULT
                )
            }
        }
    }

    fun syncHostNotificationPermission(
        host: String,
        policy: PermissionPolicy,
        contextId: String? = null,
        isPrivate: Boolean = false
    ) {
        val cleanHost = host.trim().lowercase(Locale.ROOT)
        if (cleanHost.isEmpty()) return
        if (policy == PermissionPolicy.ALLOW) {
            onRequestNotificationPermission()
        }
        val geckoVal = policyToGeckoValue(policy)
        val uriVal = when (policy) {
            PermissionPolicy.ALLOW -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
            PermissionPolicy.BLOCK -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
            PermissionPolicy.ASK -> 0
        }
        mainHandler.post {
            dispatchSetPermissionByUri(
                host = cleanHost,
                permType = "desktop-notification",
                geckoValue = uriVal,
                contextId = contextId,
                isPrivate = isPrivate
            )
            runCatching {
                runtime.storageController.getPermissions("https://$cleanHost", contextId, isPrivate).accept(
                    { perms ->
                        perms.orEmpty()
                            .filter { it.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION }
                            .forEach { p ->
                                if (policy != PermissionPolicy.ASK) {
                                    runCatching { runtime.storageController.setPermission(p, geckoVal) }
                                }
                            }
                    },
                    {}
                )
            }
            refreshTabPriorityHints()
        }
    }

    fun syncGlobalNotificationPermission(policy: PermissionPolicy) {
        if (policy == PermissionPolicy.ALLOW) {
            onRequestNotificationPermission()
        }
        val geckoVal = policyToGeckoValue(policy)
        val defaultPrefVal = when (policy) {
            PermissionPolicy.ALLOW -> 1
            PermissionPolicy.BLOCK -> 2
            PermissionPolicy.ASK -> 0
        }
        val hostOverrides = settingsProvider().sitePermissions.hostOverrides
        mainHandler.post {
            runCatching {
                GeckoPreferenceController.setGeckoPref(
                    "permissions.default.desktop-notification",
                    defaultPrefVal,
                    GeckoPreferenceController.PREF_BRANCH_USER
                )
                GeckoPreferenceController.setGeckoPref(
                    "dom.webnotifications.requireuserinteraction",
                    policy == PermissionPolicy.BLOCK,
                    GeckoPreferenceController.PREF_BRANCH_USER
                )
            }
            runCatching {
                runtime.storageController.getAllPermissions().accept(
                    { perms ->
                        perms.orEmpty()
                            .filter { it.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION }
                            .forEach { p ->
                                val h = RufoxUrlResolver.extractHost(p.uri)
                                if (h.isEmpty() || hostOverrides[h]?.notifications == null) {
                                    if (policy == PermissionPolicy.ASK && h.isNotEmpty()) {
                                        dispatchSetPermissionByUri(
                                            host = h,
                                            permType = "desktop-notification",
                                            geckoValue = 0,
                                            contextId = p.contextId,
                                            isPrivate = p.privateMode
                                        )
                                    } else {
                                        runCatching { runtime.storageController.setPermission(p, geckoVal) }
                                    }
                                }
                            }
                    },
                    {}
                )
            }
            refreshTabPriorityHints()
        }
    }

    fun syncSavedHostNotificationPermissions(
        sitePermissions: SitePermissionsConfig,
        containerIds: List<String>
    ) {
        mainHandler.post {
            val contexts: List<String?> = listOf(null) + containerIds.distinct()
            sitePermissions.hostOverrides.forEach { (host, perms) ->
                val notif = perms.notifications ?: return@forEach
                val uriVal = when (notif) {
                    PermissionPolicy.ALLOW -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                    PermissionPolicy.BLOCK -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                    PermissionPolicy.ASK -> 0
                }
                contexts.forEach { ctxId ->
                    dispatchSetPermissionByUri(
                        host = host,
                        permType = "desktop-notification",
                        geckoValue = uriVal,
                        contextId = ctxId,
                        isPrivate = false
                    )
                }
            }
            sitePermissions.exceptions.forEach { rule ->
                val clean = MinistryCertPolicy.normalizeInput(rule)
                if (clean.isNotEmpty() && sitePermissions.hostOverrides[clean]?.notifications == null) {
                    contexts.forEach { ctxId ->
                        dispatchSetPermissionByUri(
                            host = clean,
                            permType = "desktop-notification",
                            geckoValue = GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW,
                            contextId = ctxId,
                            isPrivate = false
                        )
                    }
                }
            }
            refreshTabPriorityHints()
        }
    }

    fun selectTabByNotificationOrigin(originOrSource: String?): Boolean {
        val raw = originOrSource?.trim().orEmpty()
        if (raw.isEmpty()) return false
        val tabs = _state.value.tabs
        if (tabs.isEmpty()) return false
        val exact = tabs.firstOrNull { it.url == raw }
        if (exact != null) {
            selectTab(exact.id)
            return true
        }
        val cleanOrigin = raw.substringBefore('^')
        val targetHost = RufoxUrlResolver.extractHost(cleanOrigin)
        if (targetHost.isEmpty()) return false
        val matching = tabs.filter { RufoxUrlResolver.extractHost(it.url) == targetHost }
        if (matching.isEmpty()) return false
        val preferred = recentActiveTabIds.asReversed().firstNotNullOfOrNull { recentId ->
            matching.firstOrNull { it.id == recentId }
        } ?: matching.first()
        selectTab(preferred.id)
        return true
    }

    private fun recordActiveTab(tabId: String?) {
        if (tabId.isNullOrBlank()) return
        recentActiveTabIds.remove(tabId)
        recentActiveTabIds.addLast(tabId)
        while (recentActiveTabIds.size > 128) {
            recentActiveTabIds.removeFirst()
        }
    }

    fun restorePersistedSession(saved: PersistedSessionState) {
        if (restored) return
        restored = true
        if (saved.tabs.isEmpty() || _state.value.tabs.isNotEmpty()) return
        val safeTabs = saved.tabs
            .filter { it.url != "about:blank" && RufoxUrlResolver.isSafeNavigableUrl(it.url) }
            .map { it.copy(isPlayingMedia = false, isAudioMuted = false, isLoading = false, progress = 0) }
        if (safeTabs.isEmpty()) return
        val prunedGroups = TabPartitionLogic.pruneEmptyGroups(safeTabs, saved.groups)
        val activeId = saved.activeTabId?.takeIf { id -> safeTabs.any { it.id == id } } ?: safeTabs.lastOrNull()?.id
        recordActiveTab(activeId)
        _state.value = BrowserEngineState(
            tabs = safeTabs,
            groups = prunedGroups,
            activeTabId = activeId
        )
    }

    fun openNewTab(
        url: String,
        isPrivate: Boolean = false,
        contextId: String? = null,
        groupId: String? = null,
        desktopMode: Boolean = false,
        select: Boolean = true,
        allowExtensionUrl: Boolean = false
    ): RufoxTab {
        val safe = RufoxUrlResolver.isSafeNavigableUrl(url) ||
            (allowExtensionUrl && RufoxUrlResolver.isSafeExtensionPageUrl(url))
        val safeUrl = if (safe) url else "about:blank"
        val tabId = UUID.randomUUID().toString()
        val tab = RufoxTab(
            id = tabId,
            url = safeUrl,
            title = RufoxUrlResolver.extractHost(safeUrl).ifEmpty { "Новая вкладка" },
            isPrivate = isPrivate,
            contextId = if (isPrivate) null else contextId,
            groupId = groupId,
            isDesktopMode = desktopMode,
            isSecure = safeUrl.startsWith("https://") || safeUrl.startsWith("moz-extension://"),
            createdAt = System.currentTimeMillis()
        )
        val session = createAndAttachSession(tab)
        sessions[tabId] = session
        session.open(runtime)
        session.compositorController.setClearColor(clearColorArgb)
        _state.update { cur ->
            val nextTabs = if (groupId != null) {
                val lastGroupIdx = cur.tabs.indexOfLast { it.groupId == groupId }
                if (lastGroupIdx >= 0) {
                    val list = ArrayList<RufoxTab>(cur.tabs.size + 1)
                    list.addAll(cur.tabs)
                    list.add(lastGroupIdx + 1, tab)
                    list
                } else {
                    cur.tabs + tab
                }
            } else {
                cur.tabs + tab
            }
            cur.copy(
                tabs = nextTabs,
                activeTabId = if (select) tabId else cur.activeTabId
            )
        }
        if (select) {
            recordActiveTab(tabId)
            updateSessionActivity(tabId)
        } else {
            session.setActive(false)
        }
        if (safeUrl.isNotBlank() && safeUrl != "about:blank") {
            session.loadUri(safeUrl)
        }
        persistCurrent()
        return tab
    }

    fun getAllOpenSessions(): List<Pair<String, GeckoSession>> {
        return sessions.entries.map { it.key to it.value }
    }

    fun ensureActiveWebTabMarked() {
        val activeId = _state.value.activeTabId ?: return
        val session = sessions[activeId] ?: return
        if (session.isOpen) {
            runtime.webExtensionController.setTabActive(session, true)
        }
    }

    fun createOpenedPopupSession(
        isPrivate: Boolean,
        onCloseRequest: () -> Unit
    ): GeckoSession {
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(false)
            .build()
        val session = GeckoSession(settings)
        attachPromptDelegate(session)
        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                return handleContentPermissionRequest(session, perm)
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                handleMediaPermissionRequest(uri, video, audio, callback)
            }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onCloseRequest(session: GeckoSession) {
                onCloseRequest()
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                dispatchExternalResponse(response)
            }
        }
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                onCloseRequest()
                val child = registerUnopenedChildTab(
                    uri = uri,
                    isPrivate = isPrivate,
                    contextId = null,
                    groupId = null,
                    desktopMode = settingsProvider().sitePermissions.alwaysDesktopSite
                )
                return GeckoResult.fromValue(child)
            }
        }
        session.open(runtime)
        session.setActive(true)
        return session
    }

    fun createUnopenedExtensionTab(
        url: String,
        select: Boolean,
        isPrivate: Boolean = false
    ): GeckoSession {
        val safe = RufoxUrlResolver.isSafeNavigableUrl(url) || RufoxUrlResolver.isSafeExtensionPageUrl(url)
        val safeUrl = if (safe) url else "about:blank"
        val tabId = UUID.randomUUID().toString()
        val tab = RufoxTab(
            id = tabId,
            url = safeUrl,
            title = RufoxUrlResolver.extractHost(safeUrl).ifEmpty { "Новая вкладка" },
            isPrivate = isPrivate,
            contextId = null,
            groupId = null,
            isDesktopMode = false,
            isSecure = safeUrl.startsWith("https://") || safeUrl.startsWith("moz-extension://"),
            createdAt = System.currentTimeMillis()
        )
        val session = createAndAttachSession(tab)
        sessions[tabId] = session
        if (select) {
            recordActiveTab(tabId)
        }
        _state.update { cur ->
            cur.copy(
                tabs = cur.tabs + tab,
                activeTabId = if (select) tabId else cur.activeTabId
            )
        }
        return session
    }

    fun selectTab(tabId: String) {
        if (_state.value.tabs.none { it.id == tabId }) return
        val prevFullscreen = _state.value.fullscreenTabId
        if (prevFullscreen != null && prevFullscreen != tabId) {
            sessions[prevFullscreen]?.exitFullScreen()
        }
        getSession(tabId)
        recordActiveTab(tabId)
        _activeScrollY.value = 0
        _state.update {
            it.copy(
                activeTabId = tabId,
                fullscreenTabId = if (it.fullscreenTabId == tabId) it.fullscreenTabId else null
            )
        }
        updateSessionActivity(tabId)
        persistCurrent()
    }

    fun exitFullScreen(): Boolean {
        val fsId = _state.value.fullscreenTabId ?: return false
        sessions[fsId]?.exitFullScreen()
        _state.update { it.copy(fullscreenTabId = null) }
        if (currentMediaState.isMediaFullscreen) {
            currentMediaState = currentMediaState.copy(isMediaFullscreen = false)
            onMediaPlaybackChanged(currentMediaState)
        }
        return true
    }

    @OptIn(ExperimentalGeckoViewApi::class)
    fun setPipKeepActive(keepActive: Boolean) {
        val activeId = _state.value.activeTabId
        val prevId = pipKeepActiveTabId
        if (!keepActive) {
            if (prevId != null) {
                runCatching { sessions[prevId]?.sessionPictureInPicture?.setKeepActive(false) }
                pipKeepActiveTabId = null
            }
            return
        }
        if (prevId != null && prevId != activeId) {
            runCatching { sessions[prevId]?.sessionPictureInPicture?.setKeepActive(false) }
        }
        if (activeId != null) {
            pipKeepActiveTabId = activeId
            runCatching {
                sessions[activeId]?.let { session ->
                    session.sessionPictureInPicture.setKeepActive(true)
                    session.settings.setSuspendMediaWhenInactive(false)
                }
            }
        }
    }

    fun onPipModeChanged(enabled: Boolean, activityStarted: Boolean = true) {
        val activeId = _state.value.activeTabId
        setPipKeepActive(enabled)
        if (activeId != null) {
            sessions[activeId]?.let { session ->
                if (!session.isOpen) return@let
                if (enabled || activityStarted) {
                    session.setActive(true)
                }
                session.compositorController.onPipModeChanged(enabled)
            }
        }
    }

    fun syncMediaSettings(backgroundMediaPlayback: Boolean) {
        val keepAlive = backgroundMediaPlayback || settingsProvider().pictureInPictureEnabled
        val suspend = !keepAlive
        sessions.values.forEach { session ->
            runCatching { session.settings.setSuspendMediaWhenInactive(suspend) }
        }
    }

    fun pauseActiveMedia() {
        activeMediaSession?.pause()
    }

    fun playActiveMedia() {
        activeMediaSession?.play()
    }

    fun notifySystemAudioFocus(gain: Boolean, transient: Boolean = false) {
        val media = activeMediaSession ?: return
        val change = when {
            gain -> MediaSession.SYSTEM_AUDIO_FOCUS_GAIN
            transient -> MediaSession.SYSTEM_AUDIO_FOCUS_TRANSIENT_LOSS
            else -> MediaSession.SYSTEM_AUDIO_FOCUS_PERMANENT_LOSS
        }
        runCatching { media.notifySystemAudioFocusChange(change) }
    }

    fun currentMediaPlaybackState(): MediaPlaybackState = currentMediaState

    fun loadInActiveOrNew(
        rawInput: String,
        engine: SearchEngineConfig,
        isPrivate: Boolean,
        contextId: String?,
        desktopMode: Boolean = false
    ) {
        val resolved = RufoxUrlResolver.resolveInput(rawInput, engine)
        val current = _state.value.activeTab
        if (current != null && current.isPrivate == isPrivate && current.contextId == (if (isPrivate) null else contextId)) {
            getSession(current.id)?.loadUri(resolved)
            updateTab(current.id) { it.copy(url = resolved, isLoading = true) }
            persistCurrent()
        } else {
            openNewTab(url = resolved, isPrivate = isPrivate, contextId = contextId, desktopMode = desktopMode, select = true)
        }
    }

    fun goBack(): Boolean {
        val cur = _state.value
        val active = cur.activeTab ?: return false
        if (!active.canGoBack) return false
        val session = sessions[active.id] ?: return false
        val entries = cur.tabHistory[active.id].orEmpty()
        if (entries.isNotEmpty()) {
            val targetIdx = TabHistoryNavigationLogic.resolveBackTargetIndex(entries, active.url)
                ?: return false
            session.gotoHistoryIndex(targetIdx)
            return true
        }
        session.goBack()
        return true
    }

    fun goForward() {
        val cur = _state.value
        val active = cur.activeTab ?: return
        if (!active.canGoForward) return
        val session = sessions[active.id] ?: return
        val entries = cur.tabHistory[active.id].orEmpty()
        if (entries.isNotEmpty()) {
            val targetIdx = TabHistoryNavigationLogic.resolveForwardTargetIndex(entries, active.url)
                ?: return
            session.gotoHistoryIndex(targetIdx)
            return
        }
        session.goForward()
    }

    fun gotoHistoryIndex(index: Int) {
        val active = _state.value.activeTab ?: return
        if (index < 0) return
        sessions[active.id]?.gotoHistoryIndex(index)
    }

    fun reloadOrStop() {
        val active = _state.value.activeTab ?: return
        val session = getSession(active.id) ?: return
        if (active.isLoading) {
            session.stop()
            updateTab(active.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            val committed = committedUrls[active.id]
            val targetUrl = active.url
            val canLoad = RufoxUrlResolver.isSafeNavigableUrl(targetUrl) || RufoxUrlResolver.isSafeExtensionPageUrl(targetUrl)
            updateTab(active.id) { it.copy(isLoading = true, progress = 10) }
            if ((committed.isNullOrBlank() || committed == "about:blank") && targetUrl != "about:blank" && canLoad) {
                session.loadUri(targetUrl)
            } else {
                session.reload()
            }
        }
    }

    fun applyTrackingForActiveTab(reload: Boolean, overrideEnabled: Boolean? = null) {
        val active = _state.value.activeTab ?: return
        val session = getSession(active.id) ?: return
        session.settings.setUseTrackingProtection(overrideEnabled ?: isTrackingEnabledForUrl(active.url))
        if (reload) {
            session.reload()
        }
    }

    fun findInPage(query: String, backwards: Boolean, onResult: (current: Int, total: Int) -> Unit) {
        val active = _state.value.activeTab ?: return
        val session = getSession(active.id) ?: return
        if (query.isEmpty()) {
            session.finder.clear()
            onResult(0, 0)
            return
        }
        session.finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL)
        val flags = if (backwards) GeckoSession.FINDER_FIND_BACKWARDS else GeckoSession.FINDER_FIND_FORWARD
        session.finder.find(query, flags).accept(
            { res ->
                if (res != null) {
                    onResult(res.current, res.total)
                } else {
                    onResult(0, 0)
                }
            },
            { onResult(0, 0) }
        )
    }

    fun clearFindInPage() {
        val active = _state.value.activeTab ?: return
        sessions[active.id]?.finder?.clear()
    }

    fun toggleOrTranslateActiveTab(config: TranslatorConfig) {
        val active = _state.value.activeTab ?: return
        if (!RufoxPageTranslator.isWebPage(active.url)) return
        if (RufoxPageTranslator.isExternalActiveFor(active.url)) {
            restoreActiveTabTranslation()
        } else {
            translateActiveTabWith(config)
        }
    }

    fun translateActiveTabWith(config: TranslatorConfig) {
        val active = _state.value.activeTab ?: return
        getSession(active.id) ?: return
        if (!RufoxPageTranslator.isWebPage(active.url)) return
        ensureActiveWebTabMarked()
        RufoxPageTranslator.translate(runtime, config, active.url) {
            ensureActiveWebTabMarked()
        }
    }

    fun restoreActiveTabTranslation() {
        val active = _state.value.activeTab ?: return
        if (RufoxPageTranslator.externalStatusFor(active.url) != null || RufoxPageTranslator.isExternalActiveFor(active.url)) {
            RufoxPageTranslator.restore(active.url)
        }
    }

    fun clearActiveTranslationError() {
        val active = _state.value.activeTab ?: return
        if (RufoxPageTranslator.externalStatusFor(active.url)?.phase == TranslationPhase.ERROR) {
            RufoxPageTranslator.clearStatus()
        }
    }

    fun translateSnippet(
        config: TranslatorConfig,
        rawText: String,
        onResult: (SnippetTranslationState) -> Unit
    ) {
        RufoxPageTranslator.translateSnippet(config, rawText, onResult)
    }

    fun toggleDesktopModeForActiveTab(): Boolean {
        val active = _state.value.activeTab ?: return false
        val next = !active.isDesktopMode
        val session = getSession(active.id) ?: return false
        session.settings.setUserAgentMode(
            if (next) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        )
        session.settings.setViewportMode(
            if (next) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
            else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        )
        updateTab(active.id) { it.copy(isDesktopMode = next) }
        session.reload()
        persistCurrent()
        return next
    }

    fun swipeAdjacentTab(delta: Int): TabSwipeOutcome {
        val cur = _state.value
        val active = cur.activeTab ?: return TabSwipeOutcome.NONE
        val ordered = TabPartitionLogic.orderedSwipeTabs(cur.tabs, cur.groups, active)
        if (ordered.size <= 1) return TabSwipeOutcome.AT_BOUNDARY
        val index = ordered.indexOfFirst { it.id == active.id }
        if (index !in ordered.indices) return TabSwipeOutcome.NONE
        val nextIndex = index + delta
        if (nextIndex !in ordered.indices) return TabSwipeOutcome.AT_BOUNDARY
        selectTab(ordered[nextIndex].id)
        return if (nextIndex == 0 || nextIndex == ordered.lastIndex) {
            TabSwipeOutcome.REACHED_BOUNDARY
        } else {
            TabSwipeOutcome.SWITCHED
        }
    }

    fun reorderTab(draggedTabId: String, targetTabId: String, insertAfter: Boolean) {
        if (draggedTabId == targetTabId) return
        _state.update { cur ->
            val nextTabs = TabReorderLogic.reorderTabs(cur.tabs, draggedTabId, targetTabId, insertAfter)
            if (nextTabs == cur.tabs) return@update cur
            cur.copy(
                tabs = nextTabs,
                groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, cur.groups)
            )
        }
        persistCurrent()
    }

    fun moveGridItem(
        draggedId: String,
        draggedIsGroup: Boolean,
        targetId: String,
        targetIsGroup: Boolean,
        insertAfter: Boolean
    ) {
        if (draggedIsGroup == targetIsGroup && draggedId == targetId) return
        _state.update { cur ->
            val (nextTabs, nextGroups) = TabReorderLogic.moveGridItem(
                tabs = cur.tabs,
                groups = cur.groups,
                draggedId = draggedId,
                draggedIsGroup = draggedIsGroup,
                targetId = targetId,
                targetIsGroup = targetIsGroup,
                insertAfter = insertAfter
            )
            if (nextTabs == cur.tabs && nextGroups == cur.groups) return@update cur
            cur.copy(tabs = nextTabs, groups = nextGroups)
        }
        persistCurrent()
    }

    fun mergeGroups(sourceGroupId: String, targetGroupId: String) {
        if (sourceGroupId == targetGroupId) return
        val nowMs = System.currentTimeMillis()
        var mergedOk = false
        _state.update { cur ->
            val sourceGroup = cur.groups.firstOrNull { it.id == sourceGroupId } ?: return@update cur
            val targetGroup = cur.groups.firstOrNull { it.id == targetGroupId } ?: return@update cur
            val movedIds = cur.tabs
                .filter {
                    it.groupId == sourceGroupId &&
                        it.isPrivate == sourceGroup.isPrivate &&
                        it.contextId == sourceGroup.contextId
                }
                .map { it.id }
            val result = TabReorderLogic.mergeGroups(cur.tabs, cur.groups, sourceGroupId, targetGroupId)
                ?: return@update cur
            mergedOk = true
            val undoAction = UndoTabAction(
                id = "merge:${sourceGroup.id}:${targetGroup.id}:$nowMs",
                kind = UndoTabActionKind.GROUPS_MERGED,
                group = sourceGroup,
                tabIds = movedIds,
                secondaryTitle = targetGroup.title,
                createdAtMillis = nowMs
            )
            cur.copy(
                tabs = result.first,
                groups = result.second,
                undoActionsQueue = UndoTabActionQueueLogic.push(cur.undoActionsQueue, undoAction, nowMs)
            )
        }
        if (mergedOk) {
            persistCurrent()
        }
    }

    fun closeTabsInContainer(contextId: String) {
        val cur = _state.value
        val toRemove = cur.tabs.filter { !it.isPrivate && it.contextId == contextId }.map { it.id }.toSet()
        if (toRemove.isEmpty()) return
        stopMediaIfInTabs(toRemove)
        toRemove.forEach { id ->
            closeSessionForTab(id)
        }
        val remaining = cur.tabs.filterNot { it.id in toRemove }
        val nextActive = if (cur.activeTabId in toRemove) {
            remaining.lastOrNull { !it.isPrivate && it.contextId == null }?.id ?: remaining.lastOrNull()?.id
        } else {
            cur.activeTabId
        }
        _state.value = cur.copy(
            tabs = remaining,
            groups = TabPartitionLogic.pruneEmptyGroups(remaining, cur.groups),
            activeTabId = nextActive,
            fullscreenTabId = if (cur.fullscreenTabId in toRemove) null else cur.fullscreenTabId,
            tabHistory = cur.tabHistory - toRemove
        )
        updateSessionActivity(nextActive)
        persistCurrent()
    }

    private fun stopMediaIfInTabs(tabIds: Set<String>) {
        if (currentMediaState.tabId in tabIds) {
            stopActiveMedia()
        }
    }

    private fun closeSessionForTab(tabId: String) {
        val session = sessions.remove(tabId)
        if (session != null) {
            session.mediaSessionDelegate = null
            runCatching { session.close() }
        }
        tabMediaSessions.remove(tabId)
        committedUrls.remove(tabId)
        recentActiveTabIds.remove(tabId)
        paintCurtainRunnables.remove(tabId)?.let { mainHandler.removeCallbacks(it) }
        if (pipKeepActiveTabId == tabId) {
            pipKeepActiveTabId = null
        }
        RufoxWebExtensionManager.detachSession(tabId)
    }

    fun togglePinTab(tabId: String): Boolean {
        var nextPinned = false
        var changed = false
        _state.update { cur ->
            val target = cur.tabs.firstOrNull { it.id == tabId } ?: return@update cur
            nextPinned = !target.isPinned
            changed = true
            val updatedTab = target.copy(
                isPinned = nextPinned,
                groupId = if (nextPinned) null else target.groupId
            )
            val withoutTarget = cur.tabs.filterNot { it.id == tabId }
            val nextTabs = if (nextPinned) {
                val lastPinnedIdx = withoutTarget.indexOfLast {
                    it.isPinned && it.isPrivate == target.isPrivate && it.contextId == target.contextId
                }
                val list = ArrayList<RufoxTab>(cur.tabs.size)
                list.addAll(withoutTarget)
                if (lastPinnedIdx >= 0) list.add(lastPinnedIdx + 1, updatedTab) else list.add(0, updatedTab)
                list
            } else {
                val lastPinnedIdx = withoutTarget.indexOfLast {
                    it.isPinned && it.isPrivate == target.isPrivate && it.contextId == target.contextId
                }
                val list = ArrayList<RufoxTab>(cur.tabs.size)
                list.addAll(withoutTarget)
                list.add((lastPinnedIdx + 1).coerceAtMost(list.size), updatedTab)
                list
            }
            cur.copy(
                tabs = nextTabs,
                groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, cur.groups)
            )
        }
        if (changed) persistCurrent()
        return nextPinned
    }

    fun toggleTabAudioMute(tabId: String): Boolean {
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return false
        val nextMuted = !tab.isAudioMuted
        runCatching { tabMediaSessions[tabId]?.muteAudio(nextMuted) }
        updateTab(tabId) { it.copy(isAudioMuted = nextMuted) }
        return nextMuted
    }

    fun reloadActiveTab() {
        val activeId = _state.value.activeTabId ?: return
        val session = sessions[activeId] ?: return
        if (session.isOpen) {
            runCatching { session.reload() }
        }
    }

    fun suppressAppLinkAndLoadInTab(tabId: String?, uri: String, packageName: String) {
        val effectiveTabId = tabId ?: _state.value.activeTabId ?: return
        val key = appLinkSuppressionKey(effectiveTabId, uri, packageName)
        doNotInterceptAppLinks[key] = android.os.SystemClock.elapsedRealtime()
        if (RufoxUrlResolver.isSafeNavigableUrl(uri)) {
            val session = sessions[effectiveTabId]
            if (session != null && session.isOpen) {
                session.loadUri(uri)
            }
        }
    }

    private fun appLinkSuppressionKey(tabId: String, uri: String, packageName: String): String {
        val target = packageName.ifBlank { RufoxUrlResolver.extractHost(uri).ifBlank { uri.substringBefore(':') } }
        return "$tabId|$target"
    }

    private fun isAppLinkSuppressed(tabId: String, uri: String, packageName: String): Boolean {
        val key = appLinkSuppressionKey(tabId, uri, packageName)
        val ts = doNotInterceptAppLinks[key] ?: return false
        val alive = android.os.SystemClock.elapsedRealtime() - ts <= 300_000L
        if (!alive) {
            doNotInterceptAppLinks.remove(key)
        }
        return alive
    }

    fun saveActivePageAsPdf(onResult: (InputStream?) -> Unit) {
        val activeId = _state.value.activeTabId
        val session = activeId?.let { sessions[it] }
        if (session == null || !session.isOpen) {
            onResult(null)
            return
        }
        runCatching {
            session.saveAsPdf().accept(
                { stream -> onResult(stream) },
                { onResult(null) }
            )
        }.onFailure {
            onResult(null)
        }
    }

    fun closeAllTabsForExit() {
        val allIds = _state.value.tabs.map { it.id }.toSet()
        stopMediaIfInTabs(allIds)
        allIds.forEach { closeSessionForTab(it) }
        _state.value = BrowserEngineState()
        onPersistSession(PersistedSessionState())
    }

    fun closeTab(tabId: String): Boolean {
        val cur = _state.value
        val target = cur.tabs.firstOrNull { it.id == tabId } ?: return false
        stopMediaIfInTabs(setOf(tabId))
        closeSessionForTab(tabId)
        val remaining = cur.tabs.filterNot { it.id == tabId }
        val prunedGroups = TabPartitionLogic.pruneEmptyGroups(remaining, cur.groups)
        val samePartition = TabPartitionLogic.tabsInPartition(remaining, target.isPrivate, target.contextId)
        val emptiedActivePartition = cur.activeTabId == tabId && samePartition.isEmpty()
        val nextActiveId = if (cur.activeTabId == tabId) {
            resolveNextActiveAfterClose(cur, target, samePartition, remaining)
        } else {
            cur.activeTabId
        }
        if (cur.activeTabId == tabId) {
            recordActiveTab(nextActiveId)
        }
        val nowMs = System.currentTimeMillis()
        val snap = if (!target.isPrivate && RufoxUrlResolver.isSafeNavigableUrl(target.url) && target.url != "about:blank") {
            ClosedTabSnapshot(
                tab = target,
                group = target.groupId?.let { gid -> cur.groups.firstOrNull { it.id == gid } },
                closedAtMillis = nowMs,
                expiresAtMillis = nowMs + ClosedTabQueueLogic.UNDO_TIMEOUT_MS
            )
        } else {
            null
        }
        val nextUndoQueue = if (snap != null) {
            val undoAction = UndoTabAction(
                id = "tab:${target.id}:$nowMs",
                kind = UndoTabActionKind.TAB_CLOSED,
                closedTab = snap,
                createdAtMillis = nowMs,
                expiresAtMillis = snap.expiresAtMillis
            )
            UndoTabActionQueueLogic.push(cur.undoActionsQueue, undoAction, nowMs)
        } else {
            UndoTabActionQueueLogic.pruneExpired(cur.undoActionsQueue, nowMs)
        }
        val nextRecentlyClosed = if (snap != null) {
            RecentlyClosedTabsLogic.record(cur.recentlyClosedTabs, snap)
        } else {
            cur.recentlyClosedTabs
        }
        _state.value = cur.copy(
            tabs = remaining,
            groups = prunedGroups,
            activeTabId = nextActiveId,
            fullscreenTabId = if (cur.fullscreenTabId == tabId) null else cur.fullscreenTabId,
            tabHistory = cur.tabHistory - tabId,
            undoActionsQueue = nextUndoQueue,
            recentlyClosedTabs = nextRecentlyClosed
        )
        updateSessionActivity(nextActiveId)
        persistCurrent()
        return emptiedActivePartition
    }

    private fun resolveNextActiveAfterClose(
        before: BrowserEngineState,
        closed: RufoxTab,
        samePartitionRemaining: List<RufoxTab>,
        allRemaining: List<RufoxTab>
    ): String? {
        if (samePartitionRemaining.isEmpty()) {
            return allRemaining.lastOrNull { !it.isPrivate && it.contextId == null }?.id
                ?: allRemaining.lastOrNull()?.id
        }
        val sameGroupId = closed.groupId
        if (sameGroupId != null) {
            val groupRemainingIds = samePartitionRemaining
                .filter { it.groupId == sameGroupId }
                .map { it.id }
                .toSet()
            if (groupRemainingIds.isNotEmpty()) {
                val mruInGroup = recentActiveTabIds.asReversed().firstOrNull { it in groupRemainingIds }
                if (mruInGroup != null) return mruInGroup
                val groupBefore = before.tabs.filter {
                    it.groupId == sameGroupId &&
                        it.isPrivate == closed.isPrivate &&
                        it.contextId == closed.contextId
                }
                val idx = groupBefore.indexOfFirst { it.id == closed.id }
                if (idx >= 0) {
                    val prev = groupBefore.getOrNull(idx - 1)?.id
                    val next = groupBefore.getOrNull(idx + 1)?.id
                    if (prev != null && prev in groupRemainingIds) return prev
                    if (next != null && next in groupRemainingIds) return next
                }
            }
        }
        val partitionIds = samePartitionRemaining.map { it.id }.toSet()
        val mruInPartition = recentActiveTabIds.asReversed().firstOrNull { it in partitionIds }
        if (mruInPartition != null) return mruInPartition
        val orderedBefore = TabPartitionLogic.orderedSwipeTabs(before.tabs, before.groups, closed)
        val orderedIdx = orderedBefore.indexOfFirst { it.id == closed.id }
        if (orderedIdx >= 0) {
            val prev = orderedBefore.getOrNull(orderedIdx - 1)?.id
            val next = orderedBefore.getOrNull(orderedIdx + 1)?.id
            if (prev != null && prev in partitionIds) return prev
            if (next != null && next in partitionIds) return next
        }
        return samePartitionRemaining.lastOrNull()?.id
    }

    fun undoLastAction(select: Boolean = false): Boolean {
        val nowMs = System.currentTimeMillis()
        val (action, remainingQueue) = UndoTabActionQueueLogic.popLatestValid(_state.value.undoActionsQueue, nowMs)
        if (action == null) {
            if (_state.value.undoActionsQueue.isNotEmpty()) {
                _state.update { it.copy(undoActionsQueue = emptyList()) }
            }
            return false
        }
        return when (action.kind) {
            UndoTabActionKind.TAB_CLOSED -> {
                val snapshot = action.closedTab
                if (snapshot == null) {
                    _state.update { it.copy(undoActionsQueue = remainingQueue) }
                    return false
                }
                val savedTab = snapshot.tab
                val shouldSelect = select || _state.value.activeTabId == null
                val restoredGroupId = snapshot.group?.let { grp ->
                    val exists = _state.value.groups.any { it.id == grp.id }
                    if (!exists) {
                        _state.update { cur -> cur.copy(groups = cur.groups + grp) }
                    }
                    grp.id
                }
                _state.update { cur ->
                    cur.copy(
                        undoActionsQueue = remainingQueue,
                        recentlyClosedTabs = RecentlyClosedTabsLogic.remove(
                            cur.recentlyClosedTabs,
                            savedTab.id,
                            snapshot.closedAtMillis
                        )
                    )
                }
                restoreSavedTabs(
                    savedTabs = listOf(savedTab.copy(groupId = restoredGroupId)),
                    selectLast = shouldSelect
                )
                true
            }
            UndoTabActionKind.GROUP_UNGROUPED -> {
                val grp = action.group
                val memberIds = action.tabIds.toSet()
                if (grp == null || memberIds.isEmpty()) {
                    _state.update { it.copy(undoActionsQueue = remainingQueue) }
                    return false
                }
                var restoredAny = false
                _state.update { cur ->
                    val eligibleIds = cur.tabs.filter {
                        it.id in memberIds &&
                            it.isPrivate == grp.isPrivate &&
                            it.contextId == grp.contextId
                    }.map { it.id }.toSet()
                    if (eligibleIds.isEmpty()) {
                        cur.copy(undoActionsQueue = remainingQueue)
                    } else {
                        restoredAny = true
                        val nextTabs = cur.tabs.map { tab ->
                            if (tab.id in eligibleIds) tab.copy(groupId = grp.id) else tab
                        }
                        val nextGroups = if (cur.groups.any { it.id == grp.id }) {
                            cur.groups
                        } else {
                            cur.groups + grp
                        }
                        cur.copy(
                            tabs = nextTabs,
                            groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, nextGroups),
                            undoActionsQueue = remainingQueue
                        )
                    }
                }
                if (restoredAny) {
                    persistCurrent()
                }
                restoredAny
            }
            UndoTabActionKind.GROUP_DELETED -> {
                val grp = action.group
                val savedTabs = action.tabs
                if (grp == null || savedTabs.isEmpty()) {
                    _state.update { it.copy(undoActionsQueue = remainingQueue) }
                    return false
                }
                val restoredIds = savedTabs.map { it.id }.toSet()
                val shouldSelect = select || _state.value.activeTabId == null
                _state.update { cur ->
                    val nextGroups = if (cur.groups.any { it.id == grp.id }) cur.groups else cur.groups + grp
                    val nextRecent = cur.recentlyClosedTabs.filterNot { it.tab.id in restoredIds }
                    cur.copy(
                        groups = nextGroups,
                        undoActionsQueue = remainingQueue,
                        recentlyClosedTabs = nextRecent
                    )
                }
                restoreSavedTabs(
                    savedTabs = savedTabs.map { it.copy(groupId = grp.id) },
                    selectLast = shouldSelect
                )
                true
            }
            UndoTabActionKind.GROUPS_MERGED -> {
                val sourceGroup = action.group
                val memberIds = action.tabIds.toSet()
                if (sourceGroup == null || memberIds.isEmpty()) {
                    _state.update { it.copy(undoActionsQueue = remainingQueue) }
                    return false
                }
                var restoredAny = false
                _state.update { cur ->
                    val eligibleIds = cur.tabs.filter {
                        it.id in memberIds &&
                            it.isPrivate == sourceGroup.isPrivate &&
                            it.contextId == sourceGroup.contextId
                    }.map { it.id }.toSet()
                    if (eligibleIds.isEmpty()) {
                        cur.copy(undoActionsQueue = remainingQueue)
                    } else {
                        restoredAny = true
                        val nextTabs = cur.tabs.map { tab ->
                            if (tab.id in eligibleIds) tab.copy(groupId = sourceGroup.id) else tab
                        }
                        val nextGroups = if (cur.groups.any { it.id == sourceGroup.id }) {
                            cur.groups
                        } else {
                            cur.groups + sourceGroup
                        }
                        cur.copy(
                            tabs = nextTabs,
                            groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, nextGroups),
                            undoActionsQueue = remainingQueue
                        )
                    }
                }
                if (restoredAny) {
                    persistCurrent()
                }
                restoredAny
            }
        }
    }

    private fun restoreSavedTabs(savedTabs: List<RufoxTab>, selectLast: Boolean) {
        if (savedTabs.isEmpty()) return
        val existingIds = _state.value.tabs.map { it.id }.toSet()
        val restored = savedTabs.map { tab ->
            val safeUrl = if (RufoxUrlResolver.isSafeNavigableUrl(tab.url)) tab.url else "about:blank"
            val id = if (tab.id !in existingIds) tab.id else UUID.randomUUID().toString()
            tab.copy(
                id = id,
                url = safeUrl,
                isLoading = false,
                progress = 100
            )
        }
        val targetActiveId = if (selectLast) restored.lastOrNull()?.id else null
        _state.update { cur ->
            val nextTabs = cur.tabs + restored
            cur.copy(
                tabs = nextTabs,
                groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, cur.groups),
                activeTabId = targetActiveId ?: cur.activeTabId
            )
        }
        if (targetActiveId != null) {
            getSession(targetActiveId)
            recordActiveTab(targetActiveId)
            updateSessionActivity(targetActiveId)
        }
        persistCurrent()
    }

    fun restoreRecentlyClosedTab(snapshot: ClosedTabSnapshot, select: Boolean = true): Boolean {
        val savedTab = snapshot.tab
        val restoredGroupId = snapshot.group?.let { grp ->
            val exists = _state.value.groups.any { it.id == grp.id }
            if (!exists) {
                _state.update { cur -> cur.copy(groups = cur.groups + grp) }
            }
            grp.id
        }
        _state.update { cur ->
            cur.copy(
                recentlyClosedTabs = RecentlyClosedTabsLogic.remove(cur.recentlyClosedTabs, savedTab.id, snapshot.closedAtMillis),
                undoActionsQueue = cur.undoActionsQueue.filterNot { item ->
                    val snap = item.closedTab
                    item.kind == UndoTabActionKind.TAB_CLOSED &&
                        snap != null &&
                        snap.tab.id == savedTab.id &&
                        snap.closedAtMillis == snapshot.closedAtMillis
                }
            )
        }
        openNewTab(
            url = savedTab.url,
            isPrivate = savedTab.isPrivate,
            contextId = savedTab.contextId,
            groupId = restoredGroupId,
            desktopMode = savedTab.isDesktopMode,
            select = select
        )
        return true
    }

    fun clearRecentlyClosedTabs() {
        _state.update { it.copy(recentlyClosedTabs = emptyList()) }
    }

    fun createGroupFromSelection(tabIds: Set<String>): RufoxTabGroup? {
        if (tabIds.isEmpty()) return null
        val cur = _state.value
        val selected = cur.tabs.filter { it.id in tabIds }
        if (selected.isEmpty()) return null
        val first = selected.first()
        val samePartition = selected.filter { it.isPrivate == first.isPrivate && it.contextId == first.contextId }
        if (samePartition.isEmpty()) return null
        val existingNames = cur.groups.map { it.title }.toSet()
        val title = RufoxTabGroupName.suggestFromUrls(samePartition.map { it.url }, existingNames)
        val color = RufoxDefaults.groupPalette[cur.groups.size % RufoxDefaults.groupPalette.size]
        val group = RufoxTabGroup(
            id = UUID.randomUUID().toString(),
            title = title,
            colorArgb = color,
            isPrivate = first.isPrivate,
            contextId = first.contextId
        )
        val moveIds = samePartition.map { it.id }.toSet()
        _state.update { stateNow ->
            val firstIdx = stateNow.tabs.indexOfFirst { it.id in moveIds }
            val groupedMembers = stateNow.tabs.filter { it.id in moveIds }.map { it.copy(groupId = group.id) }
            val remaining = stateNow.tabs.filterNot { it.id in moveIds }
            val insertAt = firstIdx.coerceIn(0, remaining.size)
            val nextTabs = ArrayList<RufoxTab>(stateNow.tabs.size)
            nextTabs.addAll(remaining)
            nextTabs.addAll(insertAt, groupedMembers)
            stateNow.copy(
                tabs = nextTabs,
                groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, stateNow.groups + group)
            )
        }
        persistCurrent()
        return group
    }

    fun closeAllTabsOnPage(page: TabsPage): Boolean {
        val cur = _state.value
        val matching = cur.tabs.filter { tab ->
            !tab.isPinned && when (page) {
                TabsPage.NORMAL -> !tab.isPrivate && tab.contextId == null
                TabsPage.INCOGNITO -> tab.isPrivate
                TabsPage.CONTAINERS -> !tab.isPrivate && tab.contextId != null
            }
        }
        if (matching.isEmpty()) return false
        val removeIds = matching.map { it.id }.toSet()
        stopMediaIfInTabs(removeIds)
        val nowMs = System.currentTimeMillis()
        var nextRecent = cur.recentlyClosedTabs
        matching.forEachIndexed { idx, tab ->
            closeSessionForTab(tab.id)
            if (!tab.isPrivate && RufoxUrlResolver.isSafeNavigableUrl(tab.url) && tab.url != "about:blank") {
                val snap = ClosedTabSnapshot(
                    tab = tab,
                    group = tab.groupId?.let { gid -> cur.groups.firstOrNull { it.id == gid } },
                    closedAtMillis = nowMs + idx
                )
                nextRecent = RecentlyClosedTabsLogic.record(nextRecent, snap)
            }
        }
        val remaining = cur.tabs.filterNot { it.id in removeIds }
        val nextActive = if (cur.activeTabId in removeIds) {
            remaining.lastOrNull { !it.isPrivate && it.contextId == null }?.id ?: remaining.lastOrNull()?.id
        } else {
            cur.activeTabId
        }
        _state.value = cur.copy(
            tabs = remaining,
            groups = TabPartitionLogic.pruneEmptyGroups(remaining, cur.groups),
            activeTabId = nextActive,
            fullscreenTabId = if (cur.fullscreenTabId in removeIds) null else cur.fullscreenTabId,
            tabHistory = cur.tabHistory - removeIds,
            certificatesByTabId = cur.certificatesByTabId - removeIds,
            recentlyClosedTabs = nextRecent
        )
        updateSessionActivity(nextActive)
        persistCurrent()
        return true
    }

    fun dismissLastUndoAction() {
        val nowMs = System.currentTimeMillis()
        val next = UndoTabActionQueueLogic.dismissLatest(_state.value.undoActionsQueue, nowMs)
        if (next != _state.value.undoActionsQueue) {
            _state.update { it.copy(undoActionsQueue = next) }
        }
    }

    fun pruneExpiredUndoActions() {
        val nowMs = System.currentTimeMillis()
        val next = UndoTabActionQueueLogic.pruneExpired(_state.value.undoActionsQueue, nowMs)
        if (next != _state.value.undoActionsQueue) {
            _state.update { it.copy(undoActionsQueue = next) }
        }
    }

    fun createGroupFromTabs(draggedTabId: String, targetTabId: String): RufoxTabGroup? {
        if (draggedTabId == targetTabId) return null
        val cur = _state.value
        val dragged = cur.tabs.firstOrNull { it.id == draggedTabId } ?: return null
        val target = cur.tabs.firstOrNull { it.id == targetTabId } ?: return null
        if (dragged.isPrivate != target.isPrivate || dragged.contextId != target.contextId) return null
        val existingTargetGroupId = target.groupId
        if (existingTargetGroupId != null) {
            addTabToGroup(draggedTabId, existingTargetGroupId)
            return cur.groups.firstOrNull { it.id == existingTargetGroupId }
        }
        val existingNames = cur.groups.map { it.title }.toSet()
        val title = RufoxTabGroupName.suggestFromUrls(listOf(target.url, dragged.url), existingNames)
        val color = RufoxDefaults.groupPalette[cur.groups.size % RufoxDefaults.groupPalette.size]
        val group = RufoxTabGroup(
            id = UUID.randomUUID().toString(),
            title = title,
            colorArgb = color,
            isPrivate = target.isPrivate,
            contextId = target.contextId
        )
        _state.update { stateNow ->
            val draggedTab = stateNow.tabs.firstOrNull { it.id == dragged.id } ?: return@update stateNow
            val withoutDragged = stateNow.tabs.filterNot { it.id == dragged.id }.map { tab ->
                if (tab.id == target.id) tab.copy(groupId = group.id) else tab
            }
            val targetIdx = withoutDragged.indexOfFirst { it.id == target.id }
            val nextTabs = ArrayList<RufoxTab>(withoutDragged.size + 1)
            nextTabs.addAll(withoutDragged)
            val insertAt = if (targetIdx >= 0) targetIdx + 1 else nextTabs.size
            nextTabs.add(insertAt, draggedTab.copy(groupId = group.id))
            stateNow.copy(
                tabs = nextTabs,
                groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, stateNow.groups + group)
            )
        }
        persistCurrent()
        return group
    }

    fun recolorGroup(groupId: String, colorArgb: Long) {
        _state.update { cur ->
            cur.copy(groups = cur.groups.map { if (it.id == groupId) it.copy(colorArgb = colorArgb) else it })
        }
        persistCurrent()
    }

    fun openNewTabInGroup(groupId: String, url: String = "about:blank"): RufoxTab? {
        val group = _state.value.groups.firstOrNull { it.id == groupId } ?: return null
        return openNewTab(
            url = url,
            isPrivate = group.isPrivate,
            contextId = group.contextId,
            groupId = group.id,
            desktopMode = settingsProvider().sitePermissions.alwaysDesktopSite,
            select = true
        )
    }

    fun openUrlInGroupWithActive(url: String, select: Boolean = false): RufoxTab? {
        val active = _state.value.activeTab ?: return null
        val targetGroupId = active.groupId ?: createGroupForTab(active.id)?.id ?: return null
        return openNewTab(
            url = url,
            isPrivate = active.isPrivate,
            contextId = active.contextId,
            groupId = targetGroupId,
            desktopMode = settingsProvider().sitePermissions.alwaysDesktopSite,
            select = select
        )
    }

    fun createGroupForTab(tabId: String): RufoxTabGroup? {
        val cur = _state.value
        val targetTab = cur.tabs.firstOrNull { it.id == tabId } ?: return null
        val existingNames = cur.groups.map { it.title }.toSet()
        val title = RufoxTabGroupName.suggestFromUrls(listOf(targetTab.url), existingNames)
        val color = RufoxDefaults.groupPalette[cur.groups.size % RufoxDefaults.groupPalette.size]
        val group = RufoxTabGroup(
            id = UUID.randomUUID().toString(),
            title = title,
            colorArgb = color,
            isPrivate = targetTab.isPrivate,
            contextId = targetTab.contextId
        )
        _state.update { stateNow ->
            val nextTabs = stateNow.tabs.map { if (it.id == targetTab.id) it.copy(groupId = group.id) else it }
            stateNow.copy(
                tabs = nextTabs,
                groups = TabPartitionLogic.pruneEmptyGroups(nextTabs, stateNow.groups + group)
            )
        }
        persistCurrent()
        return group
    }

    fun addTabToGroup(tabId: String, groupId: String?) {
        _state.update { cur ->
            val moving = cur.tabs.firstOrNull { it.id == tabId } ?: return@update cur
            val updatedTabs = if (groupId == null) {
                cur.tabs.map { tab -> if (tab.id == tabId) tab.copy(groupId = null) else tab }
            } else {
                val targetGroup = cur.groups.firstOrNull { it.id == groupId }
                if (targetGroup == null || targetGroup.isPrivate != moving.isPrivate || targetGroup.contextId != moving.contextId) {
                    cur.tabs
                } else {
                    val withoutMoving = cur.tabs.filterNot { it.id == tabId }
                    val lastInGroupIdx = withoutMoving.indexOfLast { it.groupId == groupId }
                    val nextList = ArrayList<RufoxTab>(withoutMoving.size + 1)
                    nextList.addAll(withoutMoving)
                    val insertAt = if (lastInGroupIdx >= 0) lastInGroupIdx + 1 else nextList.size
                    nextList.add(insertAt, moving.copy(groupId = groupId))
                    nextList
                }
            }
            cur.copy(tabs = updatedTabs, groups = TabPartitionLogic.pruneEmptyGroups(updatedTabs, cur.groups))
        }
        persistCurrent()
    }

    fun removeTabsFromGroup(tabIds: Set<String>) {
        if (tabIds.isEmpty()) return
        _state.update { cur ->
            val updatedTabs = cur.tabs.map { tab ->
                if (tab.id in tabIds) tab.copy(groupId = null) else tab
            }
            cur.copy(tabs = updatedTabs, groups = TabPartitionLogic.pruneEmptyGroups(updatedTabs, cur.groups))
        }
        persistCurrent()
    }

    fun closeTabs(tabIds: Set<String>): Boolean {
        if (tabIds.isEmpty()) return false
        var emptied = false
        tabIds.forEach { id ->
            if (closeTab(id)) {
                emptied = true
            }
        }
        return emptied
    }

    fun renameGroup(groupId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        _state.update { cur ->
            cur.copy(groups = cur.groups.map { if (it.id == groupId) it.copy(title = clean) else it })
        }
        persistCurrent()
    }

    fun ungroup(groupId: String) {
        val nowMs = System.currentTimeMillis()
        _state.update { cur ->
            val targetGroup = cur.groups.firstOrNull { it.id == groupId } ?: return@update cur
            val memberIds = cur.tabs.filter { it.groupId == groupId }.map { it.id }
            val nextTabs = cur.tabs.map { if (it.groupId == groupId) it.copy(groupId = null) else it }
            val nextUndoQueue = if (memberIds.isNotEmpty()) {
                val action = UndoTabAction(
                    id = "ungroup:${targetGroup.id}:$nowMs",
                    kind = UndoTabActionKind.GROUP_UNGROUPED,
                    group = targetGroup,
                    tabIds = memberIds,
                    createdAtMillis = nowMs
                )
                UndoTabActionQueueLogic.push(cur.undoActionsQueue, action, nowMs)
            } else {
                UndoTabActionQueueLogic.pruneExpired(cur.undoActionsQueue, nowMs)
            }
            cur.copy(
                tabs = nextTabs,
                groups = cur.groups.filterNot { it.id == groupId },
                undoActionsQueue = nextUndoQueue
            )
        }
        persistCurrent()
    }

    fun deleteGroupAndTabs(groupId: String) {
        val cur = _state.value
        val targetGroup = cur.groups.firstOrNull { it.id == groupId } ?: return
        val removedTabs = cur.tabs.filter { it.groupId == groupId }
        val toRemove = removedTabs.map { it.id }.toSet()
        stopMediaIfInTabs(toRemove)
        val nowMs = System.currentTimeMillis()
        var nextRecent = cur.recentlyClosedTabs
        removedTabs.forEachIndexed { idx, tab ->
            closeSessionForTab(tab.id)
            if (!tab.isPrivate && RufoxUrlResolver.isSafeNavigableUrl(tab.url) && tab.url != "about:blank") {
                nextRecent = RecentlyClosedTabsLogic.record(
                    nextRecent,
                    ClosedTabSnapshot(tab = tab, group = targetGroup, closedAtMillis = nowMs + idx)
                )
            }
        }
        val restorableTabs = if (!targetGroup.isPrivate) {
            removedTabs.filter { RufoxUrlResolver.isSafeNavigableUrl(it.url) }
        } else {
            emptyList()
        }
        val nextUndoQueue = if (restorableTabs.isNotEmpty()) {
            val action = UndoTabAction(
                id = "delgrp:${targetGroup.id}:$nowMs",
                kind = UndoTabActionKind.GROUP_DELETED,
                group = targetGroup,
                tabs = restorableTabs,
                createdAtMillis = nowMs
            )
            UndoTabActionQueueLogic.push(cur.undoActionsQueue, action, nowMs)
        } else {
            UndoTabActionQueueLogic.pruneExpired(cur.undoActionsQueue, nowMs)
        }
        val remaining = cur.tabs.filterNot { it.id in toRemove }
        val nextActive = if (cur.activeTabId in toRemove) {
            remaining.lastOrNull { !it.isPrivate && it.contextId == null }?.id ?: remaining.lastOrNull()?.id
        } else {
            cur.activeTabId
        }
        _state.value = cur.copy(
            tabs = remaining,
            groups = TabPartitionLogic.pruneEmptyGroups(remaining, cur.groups.filterNot { it.id == groupId }),
            activeTabId = nextActive,
            fullscreenTabId = if (cur.fullscreenTabId in toRemove) null else cur.fullscreenTabId,
            tabHistory = cur.tabHistory - toRemove,
            undoActionsQueue = nextUndoQueue,
            recentlyClosedTabs = nextRecent
        )
        updateSessionActivity(nextActive)
        persistCurrent()
    }

    fun closeAllPrivateTabs() {
        val cur = _state.value
        val privateIds = cur.tabs.filter { it.isPrivate }.map { it.id }.toSet()
        if (privateIds.isEmpty()) return
        stopMediaIfInTabs(privateIds)
        privateIds.forEach { id ->
            closeSessionForTab(id)
        }
        val remaining = cur.tabs.filterNot { it.id in privateIds }
        val nextActive = if (cur.activeTabId in privateIds) {
            remaining.lastOrNull { !it.isPrivate && it.contextId == null }?.id ?: remaining.lastOrNull()?.id
        } else {
            cur.activeTabId
        }
        _state.value = cur.copy(
            tabs = remaining,
            groups = TabPartitionLogic.pruneEmptyGroups(remaining, cur.groups.filterNot { it.isPrivate }),
            activeTabId = nextActive,
            fullscreenTabId = if (cur.fullscreenTabId in privateIds) null else cur.fullscreenTabId,
            tabHistory = cur.tabHistory - privateIds
        )
        updateSessionActivity(nextActive)
        persistCurrent()
    }

    fun currentMediaArtwork(): Bitmap? = currentMediaArtwork

    fun toggleActiveMediaPlayPause() {
        if (activeMediaSession == null) return
        if (currentMediaState.isPlaying) {
            pauseActiveMedia()
        } else {
            playActiveMedia()
        }
    }

    fun seekActiveMediaTo(positionMs: Long) {
        val media = activeMediaSession ?: return
        val sec = (positionMs.coerceAtLeast(0L)) / 1000.0
        runCatching { media.seekTo(sec, false) }
    }

    fun nextActiveMediaTrack() {
        runCatching { activeMediaSession?.nextTrack() }
    }

    fun previousActiveMediaTrack() {
        runCatching { activeMediaSession?.previousTrack() }
    }

    fun stopActiveMedia() {
        val media = activeMediaSession
        clearActiveMediaState()
        media?.stop()
    }

    private fun clearActiveMediaState() {
        activeMediaSession = null
        mediaArtworkRequestId += 1L
        currentMediaArtwork = null
        currentMediaState = MediaPlaybackState()
        onMediaPlaybackChanged(currentMediaState)
    }

    private fun toSoftwareBitmap(src: Bitmap): Bitmap {
        return if (src.config == Bitmap.Config.HARDWARE) {
            src.copy(Bitmap.Config.ARGB_8888, false) ?: src
        } else {
            src
        }
    }

    private fun loadMediaArtwork(
        tabId: String,
        mediaSession: MediaSession,
        meta: MediaSession.Metadata,
        sizePx: Int,
        requestId: Long
    ) {
        val art = meta.artwork ?: return
        runCatching {
            art.getBitmap(sizePx).accept(
                { rawBmp ->
                    if (requestId != mediaArtworkRequestId) return@accept
                    if (activeMediaSession !== mediaSession && currentMediaState.tabId != tabId) return@accept
                    if (rawBmp != null && !rawBmp.isRecycled) {
                        currentMediaArtwork = toSoftwareBitmap(rawBmp)
                        currentMediaState = currentMediaState.copy(
                            artworkRevision = currentMediaState.artworkRevision + 1
                        )
                        onMediaPlaybackChanged(currentMediaState)
                    } else if (sizePx > 256) {
                        loadMediaArtwork(tabId, mediaSession, meta, 256, requestId)
                    }
                },
                {
                    if (requestId == mediaArtworkRequestId && sizePx > 256) {
                        loadMediaArtwork(tabId, mediaSession, meta, 256, requestId)
                    }
                }
            )
        }
    }

    fun persistNow() {
        persistCurrentNow()
    }

    fun releaseAll() {
        persistCurrentNow()
        paintCurtainRunnables.values.forEach { mainHandler.removeCallbacks(it) }
        paintCurtainRunnables.clear()
        setPipKeepActive(false)
        activeMediaSession = null
        mediaArtworkRequestId += 1L
        currentMediaArtwork = null
        sessions.keys.toList().forEach { id ->
            RufoxWebExtensionManager.detachSession(id)
        }
        sessions.values.forEach { it.close() }
        sessions.clear()
    }

    private fun persistCurrent() {
        pendingPersistRunnable?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            pendingPersistRunnable = null
            persistCurrentNow()
        }
        pendingPersistRunnable = task
        mainHandler.postDelayed(task, 600L)
    }

    private fun persistCurrentNow() {
        pendingPersistRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingPersistRunnable = null
        val cur = _state.value
        onPersistSession(
            PersistedSessionState(
                tabs = cur.tabs.filter { !it.isPrivate && it.url != "about:blank" && RufoxUrlResolver.isSafeNavigableUrl(it.url) },
                groups = cur.groups.filterNot { it.isPrivate },
                activeTabId = cur.activeTabId
            )
        )
    }

    private fun updateSessionActivity(activeId: String?) {
        lastMarkedActiveTabId = activeId
        val tabUrls = _state.value.tabs.associate { it.id to it.url }
        sessions.forEach { (id, session) ->
            if (session.isOpen) {
                val active = id == activeId
                session.setActive(active)
                runtime.webExtensionController.setTabActive(session, active)
                val keepHigh = active || isHostNotificationAllowed(tabUrls[id].orEmpty())
                runCatching {
                    session.setPriorityHint(
                        if (keepHigh) GeckoSession.PRIORITY_HIGH else GeckoSession.PRIORITY_DEFAULT
                    )
                }
            }
        }
    }

    private fun markTabAwaitingFirstPaint(tabId: String) {
        paintCurtainRunnables.remove(tabId)?.let { mainHandler.removeCallbacks(it) }
        _state.update { cur ->
            if (tabId in cur.awaitingFirstPaintTabIds) cur
            else cur.copy(awaitingFirstPaintTabIds = cur.awaitingFirstPaintTabIds + tabId)
        }
        val ceiling = Runnable {
            paintCurtainRunnables.remove(tabId)
            _state.update { cur ->
                if (tabId !in cur.awaitingFirstPaintTabIds) cur
                else cur.copy(awaitingFirstPaintTabIds = cur.awaitingFirstPaintTabIds - tabId)
            }
        }
        paintCurtainRunnables[tabId] = ceiling
        mainHandler.postDelayed(ceiling, 1100L)
    }

    private fun clearTabAwaitingFirstPaint(tabId: String, delayMs: Long) {
        if (tabId !in _state.value.awaitingFirstPaintTabIds) return
        paintCurtainRunnables.remove(tabId)?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            paintCurtainRunnables.remove(tabId)
            _state.update { cur ->
                if (tabId !in cur.awaitingFirstPaintTabIds) cur
                else cur.copy(awaitingFirstPaintTabIds = cur.awaitingFirstPaintTabIds - tabId)
            }
        }
        paintCurtainRunnables[tabId] = task
        if (delayMs <= 0L) {
            task.run()
        } else {
            mainHandler.postDelayed(task, delayMs)
        }
    }

    private fun updateTab(tabId: String, transform: (RufoxTab) -> RufoxTab) {
        _state.update { cur ->
            cur.copy(tabs = cur.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    private fun registerUnopenedChildTab(
        uri: String,
        isPrivate: Boolean,
        contextId: String?,
        groupId: String?,
        desktopMode: Boolean
    ): GeckoSession {
        val safe = RufoxUrlResolver.isSafeNavigableUrl(uri) || RufoxUrlResolver.isSafeExtensionPageUrl(uri)
        val safeUrl = if (safe) uri else "about:blank"
        val tabId = UUID.randomUUID().toString()
        val tab = RufoxTab(
            id = tabId,
            url = safeUrl,
            title = RufoxUrlResolver.extractHost(safeUrl).ifEmpty { "Новая вкладка" },
            isPrivate = isPrivate,
            contextId = if (isPrivate) null else contextId,
            groupId = groupId,
            isDesktopMode = desktopMode,
            isSecure = safeUrl.startsWith("https://") || safeUrl.startsWith("moz-extension://"),
            createdAt = System.currentTimeMillis()
        )
        val session = createAndAttachSession(tab)
        sessions[tabId] = session
        recordActiveTab(tabId)
        _state.update { cur ->
            cur.copy(
                tabs = cur.tabs + tab,
                activeTabId = tabId
            )
        }
        persistCurrent()
        return session
    }

    private fun isTrackingEnabledForUrl(url: String): Boolean {
        if (url.startsWith("moz-extension://") || url.startsWith("about:")) return false
        val settings = settingsProvider()
        if (settings.trackingLevel == TrackingProtectionLevel.OFF) return false
        val host = RufoxUrlResolver.extractHost(url)
        if (host.isEmpty()) return true
        return settings.trackingProtectionExceptions.none { rule ->
            val clean = MinistryCertPolicy.normalizeInput(rule)
            clean.isNotEmpty() && (host == clean || host.endsWith(".$clean"))
        }
    }

    private fun resolveContentPermission(perm: GeckoSession.PermissionDelegate.ContentPermission): Int {
        if (perm.uri.startsWith("moz-extension://", ignoreCase = true)) {
            return when (perm.permission) {
                GeckoSession.PermissionDelegate.PERMISSION_TRACKING,
                GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE,
                GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> {
                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                }
                else -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT
            }
        }
        if (perm.permission == GeckoSession.PermissionDelegate.PERMISSION_TRACKING) {
            return if (isTrackingEnabledForUrl(perm.uri)) {
                GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
            } else {
                GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
            }
        }
        val cfg = settingsProvider().sitePermissions
        val host = RufoxUrlResolver.extractHost(perm.uri)
        val hostOverride = if (host.isNotEmpty()) cfg.hostOverrides[host] else null
        val isException = host.isNotEmpty() && cfg.exceptions.any { rule ->
            val clean = MinistryCertPolicy.normalizeInput(rule)
            clean.isNotEmpty() && (host == clean || host.endsWith(".$clean"))
        }
        val effectiveAutoplay = hostOverride?.autoplay ?: cfg.autoplay
        return when (perm.permission) {
            GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                val p = hostOverride?.location ?: if (isException) PermissionPolicy.ALLOW else cfg.location
                policyToGeckoValue(p)
            }
            GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> {
                val p = hostOverride?.notifications ?: if (isException) PermissionPolicy.ALLOW else cfg.notifications
                policyToGeckoValue(p)
            }
            GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> {
                val p = hostOverride?.persistentStorage ?: if (isException) PermissionPolicy.ALLOW else cfg.persistentStorage
                policyToGeckoValue(p)
            }
            GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> {
                val p = hostOverride?.drmContent ?: if (isException) PermissionPolicy.ALLOW else cfg.drmContent
                policyToGeckoValue(p)
            }
            GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> {
                val p = hostOverride?.crossSiteCookies ?: if (isException) PermissionPolicy.ALLOW else cfg.crossSiteCookies
                policyToGeckoValue(p)
            }
            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS -> {
                val p = hostOverride?.deviceAppsAndServices ?: if (isException) PermissionPolicy.ALLOW else cfg.deviceAppsAndServices
                policyToGeckoValue(p)
            }
            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS -> {
                val p = hostOverride?.localNetworkDevices ?: if (isException) PermissionPolicy.ALLOW else cfg.localNetworkDevices
                policyToGeckoValue(p)
            }
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> when (effectiveAutoplay) {
                AutoplayPolicy.ALLOW -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                AutoplayPolicy.BLOCK_AUDIO, AutoplayPolicy.BLOCK_ALL -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
            }
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> when (effectiveAutoplay) {
                AutoplayPolicy.BLOCK_ALL -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                AutoplayPolicy.ALLOW, AutoplayPolicy.BLOCK_AUDIO -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
            }
            else -> if (isException) {
                GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
            } else {
                GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT
            }
        }
    }

    private fun handleContentPermissionRequest(
        session: GeckoSession,
        perm: GeckoSession.PermissionDelegate.ContentPermission
    ): GeckoResult<Int> {
        val resolved = resolveContentPermission(perm)
        if (resolved == GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW) {
            if (perm.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION) {
                onRequestNotificationPermission()
            }
            runCatching { runtime.storageController.setPermission(perm, resolved) }
            return GeckoResult.fromValue(resolved)
        }
        if (resolved == GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY) {
            return GeckoResult.fromValue(resolved)
        }
        val promptLabel = when (perm.permission) {
            GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "отправку уведомлений"
            GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "доступ к местоположению"
            GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "постоянное хранилище данных"
            GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "воспроизведение защищённого контента (DRM)"
            GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> "доступ к межсайтовым cookie"
            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS -> "доступ к устройствам и службам"
            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS -> "доступ к локальной сети"
            else -> return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT)
        }
        val host = RufoxUrlResolver.extractHost(perm.uri).ifBlank { perm.uri }
        val result = GeckoResult<Int>()
        onWebPrompt(
            WebPromptRequest.Confirm(
                title = "Разрешение для сайта",
                message = "Сайт $host запрашивает $promptLabel.",
                confirmLabel = "Разрешить",
                dismissLabel = "Запретить",
                onResult = { accepted ->
                    val geckoVal = if (accepted) {
                        GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                    } else {
                        GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                    }
                    if (accepted && perm.permission == GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION) {
                        onRequestNotificationPermission()
                    }
                    runCatching { runtime.storageController.setPermission(perm, geckoVal) }
                    val cleanHost = RufoxUrlResolver.extractHost(perm.uri)
                    if (cleanHost.isNotEmpty() && !session.settings.usePrivateMode) {
                        onSaveSitePermissionOverride(cleanHost, perm.permission, accepted)
                    }
                    result.complete(geckoVal)
                }
            )
        )
        return result
    }

    private fun handleMediaPermissionRequest(
        uri: String,
        video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
        audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
        callback: GeckoSession.PermissionDelegate.MediaCallback
    ) {
        val cfg = settingsProvider().sitePermissions
        val host = RufoxUrlResolver.extractHost(uri)
        val hostOverride = if (host.isNotEmpty()) cfg.hostOverrides[host] else null
        val isException = host.isNotEmpty() && cfg.exceptions.any { rule ->
            val clean = MinistryCertPolicy.normalizeInput(rule)
            clean.isNotEmpty() && (host == clean || host.endsWith(".$clean"))
        }
        val wantVideo = !video.isNullOrEmpty()
        val wantAudio = !audio.isNullOrEmpty()
        val camPolicy = hostOverride?.camera ?: if (isException) PermissionPolicy.ALLOW else cfg.camera
        val micPolicy = hostOverride?.microphone ?: if (isException) PermissionPolicy.ALLOW else cfg.microphone
        val videoBlocked = wantVideo && camPolicy == PermissionPolicy.BLOCK
        val audioBlocked = wantAudio && micPolicy == PermissionPolicy.BLOCK
        if (videoBlocked && audioBlocked || (wantVideo && !wantAudio && videoBlocked) || (wantAudio && !wantVideo && audioBlocked)) {
            callback.reject()
            return
        }
        val selectedVideo = if (wantVideo && !videoBlocked) video.firstOrNull() else null
        val selectedAudio = if (wantAudio && !audioBlocked) audio.firstOrNull() else null
        val needsPrompt = (selectedVideo != null && camPolicy == PermissionPolicy.ASK) ||
            (selectedAudio != null && micPolicy == PermissionPolicy.ASK)
        if (!needsPrompt) {
            callback.grant(selectedVideo, selectedAudio)
            return
        }
        val what = when {
            selectedVideo != null && selectedAudio != null -> "доступ к камере и микрофону"
            selectedVideo != null -> "доступ к камере"
            else -> "доступ к микрофону"
        }
        val displayHost = host.ifBlank { uri }
        onWebPrompt(
            WebPromptRequest.Confirm(
                title = "Доступ к медиа",
                message = "Сайт $displayHost запрашивает $what.",
                confirmLabel = "Разрешить",
                dismissLabel = "Запретить",
                onResult = { accepted ->
                    if (accepted) {
                        callback.grant(selectedVideo, selectedAudio)
                    } else {
                        callback.reject()
                    }
                }
            )
        )
    }

    private fun policyToGeckoValue(policy: PermissionPolicy): Int {
        return when (policy) {
            PermissionPolicy.ALLOW -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
            PermissionPolicy.BLOCK -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
            PermissionPolicy.ASK -> GeckoSession.PermissionDelegate.ContentPermission.VALUE_PROMPT
        }
    }

    private fun extractDownloadFileName(response: WebResponse, mimeType: String): String {
        return extractWebResponseFileName(response, mimeType)
    }

    private fun isAllowedDownloadUri(uri: String): Boolean {
        val lower = uri.trim().lowercase(Locale.ROOT)
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("blob:") ||
            lower.startsWith("data:")
    }

    private fun dispatchExternalResponse(response: WebResponse) {
        val uri = response.uri
        if (!isAllowedDownloadUri(uri)) {
            runCatching { response.body?.close() }
            return
        }
        val mime = response.headers.entries
            .firstOrNull { it.key.equals("content-type", ignoreCase = true) }
            ?.value
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?: "application/octet-stream"
        val contentLength = response.headers.entries
            .firstOrNull { it.key.equals("content-length", ignoreCase = true) }
            ?.value
            ?.toLongOrNull()
            ?: -1L
        onExternalDownload(
            PendingDownloadRequest(
                url = uri,
                fileName = extractDownloadFileName(response, mime),
                mimeType = mime,
                totalBytes = contentLength,
                body = response.body,
                skipConfirmation = response.skipConfirmation
            )
        )
    }

    private fun attachPromptDelegate(session: GeckoSession) {
        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                onWebPrompt(
                    WebPromptRequest.Alert(
                        title = prompt.title?.takeIf { it.isNotBlank() } ?: "Сообщение сайта",
                        message = prompt.message.orEmpty(),
                        onDismiss = { result.complete(prompt.dismiss()) }
                    )
                )
                return result
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                onWebPrompt(
                    WebPromptRequest.Confirm(
                        title = prompt.title?.takeIf { it.isNotBlank() } ?: "Подтверждение",
                        message = prompt.message.orEmpty(),
                        onResult = { accepted ->
                            val type = if (accepted) {
                                GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE
                            } else {
                                GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE
                            }
                            result.complete(prompt.confirm(type))
                        }
                    )
                )
                return result
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                onWebPrompt(
                    WebPromptRequest.TextInput(
                        title = prompt.title?.takeIf { it.isNotBlank() } ?: "Запрос сайта",
                        message = prompt.message.orEmpty(),
                        defaultValue = prompt.defaultValue.orEmpty(),
                        onResult = { text ->
                            if (text != null) {
                                result.complete(prompt.confirm(text))
                            } else {
                                result.complete(prompt.dismiss())
                            }
                        }
                    )
                )
                return result
            }

            override fun onChoicePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val flatOptions = buildList<WebChoiceOption> {
                    prompt.choices.forEach { ch ->
                        val children = ch.items
                        if (children != null && children.isNotEmpty()) {
                            children.forEach { sub ->
                                if (!sub.separator) {
                                    add(WebChoiceOption(sub.id, sub.label, sub.selected, sub.disabled))
                                }
                            }
                        } else if (!ch.separator) {
                            add(WebChoiceOption(ch.id, ch.label, ch.selected, ch.disabled))
                        }
                    }
                }
                val multi = prompt.type == GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE
                onWebPrompt(
                    WebPromptRequest.Choice(
                        title = prompt.title?.takeIf { it.isNotBlank() } ?: "Выберите вариант",
                        message = prompt.message.orEmpty(),
                        isMultiple = multi,
                        options = flatOptions,
                        onResult = { selectedIds ->
                            if (selectedIds == null) {
                                result.complete(prompt.dismiss())
                            } else if (multi) {
                                result.complete(prompt.confirm(selectedIds.toTypedArray()))
                            } else {
                                val firstId = selectedIds.firstOrNull()
                                if (firstId != null) {
                                    result.complete(prompt.confirm(firstId))
                                } else {
                                    result.complete(prompt.dismiss())
                                }
                            }
                        }
                    )
                )
                return result
            }

            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val multiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
                val mimes = prompt.mimeTypes?.filter { it.isNotBlank() }.orEmpty()
                onWebPrompt(
                    WebPromptRequest.FilePicker(
                        title = prompt.title?.takeIf { it.isNotBlank() } ?: "Выбор файла",
                        allowMultiple = multiple,
                        mimeTypes = mimes,
                        onResult = { uriStrings ->
                            if (uriStrings.isNullOrEmpty()) {
                                result.complete(prompt.dismiss())
                            } else {
                                val uris = uriStrings.mapNotNull { s -> runCatching { Uri.parse(s) }.getOrNull() }
                                if (uris.isEmpty()) {
                                    result.complete(prompt.dismiss())
                                } else if (multiple) {
                                    result.complete(prompt.confirm(appContext, uris.toTypedArray()))
                                } else {
                                    result.complete(prompt.confirm(appContext, uris.first()))
                                }
                            }
                        }
                    )
                )
                return result
            }
        }
    }

    private fun createAndAttachSession(tab: RufoxTab): GeckoSession {
        val settingsBuilder = GeckoSessionSettings.Builder()
            .usePrivateMode(tab.isPrivate)
            .useTrackingProtection(isTrackingEnabledForUrl(tab.url))
            .suspendMediaWhenInactive(!settingsProvider().backgroundMediaPlayback && !settingsProvider().pictureInPictureEnabled)
            .userAgentMode(
                if (tab.isDesktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (tab.isDesktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
        if (!tab.isPrivate && !tab.contextId.isNullOrBlank()) {
            settingsBuilder.contextId(tab.contextId)
        }
        val session = GeckoSession(settingsBuilder.build())
        val tabId = tab.id
        RufoxWebExtensionManager.attachSessionDelegates(session, tabId)

        session.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
                if (sessions[tabId] !== session) return
                tabMediaSessions[tabId] = mediaSession
                val switchedTab = currentMediaState.tabId != tabId
                activeMediaSession = mediaSession
                if (switchedTab) {
                    mediaArtworkRequestId += 1L
                    currentMediaArtwork = null
                }
                val currentTab = _state.value.tabs.firstOrNull { it.id == tabId }
                if (currentTab?.isAudioMuted == true) {
                    runCatching { mediaSession.muteAudio(true) }
                }
                updateTab(tabId) { it.copy(isPlayingMedia = true) }
                val tabTitle = currentTab?.title ?: "Медиа"
                val host = currentTab?.let { RufoxUrlResolver.extractHost(it.url) }.orEmpty()
                currentMediaState = MediaPlaybackState(
                    tabId = tabId,
                    title = tabTitle,
                    artist = host,
                    isPlaying = true,
                    isActive = true
                )
                onMediaPlaybackChanged(currentMediaState)
            }

            override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
                if (sessions[tabId] !== session) return
                if (tabMediaSessions[tabId] === mediaSession) {
                    tabMediaSessions.remove(tabId)
                }
                updateTab(tabId) { it.copy(isPlayingMedia = false) }
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId) {
                    clearActiveMediaState()
                }
            }

            override fun onAudioSessionTypeChanged(
                session: GeckoSession,
                mediaSession: MediaSession,
                type: String
            ) {
                if (sessions[tabId] !== session) return
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId) {
                    currentMediaState = currentMediaState.copy(
                        tabId = tabId,
                        audioSessionType = type.ifBlank { "auto" }
                    )
                    onMediaPlaybackChanged(currentMediaState)
                }
            }

            override fun onMetadata(
                session: GeckoSession,
                mediaSession: MediaSession,
                meta: MediaSession.Metadata
            ) {
                if (sessions[tabId] !== session) return
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId) {
                    val currentTab = _state.value.tabs.firstOrNull { it.id == tabId }
                    val metaTitle = meta.title?.takeIf { it.isNotBlank() } ?: currentTab?.title ?: currentMediaState.title
                    val metaArtist = meta.artist?.takeIf { it.isNotBlank() }
                        ?: currentTab?.let { RufoxUrlResolver.extractHost(it.url) }
                        ?: currentMediaState.artist
                    val metaAlbum = meta.album?.takeIf { it.isNotBlank() }.orEmpty()
                    val trackChanged = metaTitle != currentMediaState.title || currentMediaState.tabId != tabId
                    if (trackChanged && meta.artwork == null) {
                        mediaArtworkRequestId += 1L
                        currentMediaArtwork = null
                    }
                    currentMediaState = currentMediaState.copy(
                        tabId = tabId,
                        title = metaTitle,
                        artist = metaArtist,
                        album = metaAlbum,
                        isActive = true
                    )
                    onMediaPlaybackChanged(currentMediaState)
                    if (meta.artwork != null) {
                        val reqId = ++mediaArtworkRequestId
                        loadMediaArtwork(tabId, mediaSession, meta, 512, reqId)
                    }
                }
            }

            override fun onFeatures(
                session: GeckoSession,
                mediaSession: MediaSession,
                features: Long
            ) {
                if (sessions[tabId] !== session) return
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId) {
                    currentMediaState = currentMediaState.copy(
                        canSeek = (features and MediaSession.Feature.SEEK_TO) != 0L,
                        canNextTrack = (features and MediaSession.Feature.NEXT_TRACK) != 0L,
                        canPreviousTrack = (features and MediaSession.Feature.PREVIOUS_TRACK) != 0L
                    )
                    onMediaPlaybackChanged(currentMediaState)
                }
            }

            override fun onPositionState(
                session: GeckoSession,
                mediaSession: MediaSession,
                state: MediaSession.PositionState
            ) {
                if (sessions[tabId] !== session) return
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId) {
                    val durMs = if (state.duration.isFinite() && state.duration > 0.0) (state.duration * 1000.0).toLong() else 0L
                    val posMs = if (state.position.isFinite() && state.position >= 0.0) (state.position * 1000.0).toLong() else 0L
                    val rate = if (state.playbackRate.isFinite() && state.playbackRate > 0.0) state.playbackRate.toFloat() else 1f
                    currentMediaState = currentMediaState.copy(
                        durationMs = durMs,
                        positionMs = posMs,
                        playbackRate = rate
                    )
                    onMediaPlaybackChanged(currentMediaState)
                }
            }

            override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
                if (sessions[tabId] !== session) return
                tabMediaSessions[tabId] = mediaSession
                activeMediaSession = mediaSession
                val currentTab = _state.value.tabs.firstOrNull { it.id == tabId }
                if (currentTab?.isAudioMuted == true) {
                    runCatching { mediaSession.muteAudio(true) }
                }
                updateTab(tabId) { it.copy(isPlayingMedia = true) }
                currentMediaState = currentMediaState.copy(tabId = tabId, isPlaying = true, isActive = true)
                onMediaPlaybackChanged(currentMediaState)
            }

            override fun onPause(session: GeckoSession, mediaSession: MediaSession) {
                if (sessions[tabId] !== session) return
                updateTab(tabId) { it.copy(isPlayingMedia = false) }
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId) {
                    currentMediaState = currentMediaState.copy(isPlaying = false, isActive = true)
                    onMediaPlaybackChanged(currentMediaState)
                }
            }

            override fun onStop(session: GeckoSession, mediaSession: MediaSession) {
                if (sessions[tabId] !== session) return
                updateTab(tabId) { it.copy(isPlayingMedia = false) }
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId) {
                    clearActiveMediaState()
                }
            }

            override fun onFullscreen(
                session: GeckoSession,
                mediaSession: MediaSession,
                enabled: Boolean,
                meta: MediaSession.ElementMetadata?
            ) {
                if (sessions[tabId] !== session) return
                if (activeMediaSession === mediaSession || currentMediaState.tabId == tabId || enabled) {
                    if (enabled) {
                        activeMediaSession = mediaSession
                    }
                    val width = meta?.width ?: currentMediaState.videoWidth
                    val height = meta?.height ?: currentMediaState.videoHeight
                    val hasVideo = if (meta != null) meta.videoTrackCount > 0 || (meta.width > 0L && meta.height > 0L) else currentMediaState.hasVideo
                    currentMediaState = currentMediaState.copy(
                        tabId = tabId,
                        isActive = currentMediaState.isActive || enabled,
                        isMediaFullscreen = enabled,
                        videoWidth = if (enabled) width else 0L,
                        videoHeight = if (enabled) height else 0L,
                        hasVideo = hasVideo
                    )
                    onMediaPlaybackChanged(currentMediaState)
                }
            }
        }

        attachPromptDelegate(session)

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                return handleContentPermissionRequest(session, perm)
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                handleMediaPermissionRequest(uri, video, audio, callback)
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (url == "about:blank" && !committedUrls[tabId].isNullOrBlank() && committedUrls[tabId] != "about:blank") {
                    return
                }
                if (settingsProvider().darkSitesEnabled && (url.startsWith("http://") || url.startsWith("https://"))) {
                    markTabAwaitingFirstPaint(tabId)
                }
                if (tabId == _state.value.activeTabId) {
                    _activeScrollY.value = 0
                    onActiveScrollChanged(0)
                    if (lastMarkedActiveTabId != tabId) {
                        updateSessionActivity(tabId)
                    }
                }
                updateTab(tabId) { it.copy(url = url, isLoading = true, progress = 10) }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                clearTabAwaitingFirstPaint(tabId, delayMs = 110L)
                updateTab(tabId) { it.copy(isLoading = false, progress = if (success) 100 else 0) }
                val latest = _state.value.tabs.firstOrNull { it.id == tabId }
                if (latest != null && !latest.isPrivate && success && !latest.url.startsWith("moz-extension://")) {
                    onHistoryVisit(latest.url, latest.title, latest.contextId)
                    persistCurrent()
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                updateTab(tabId) { it.copy(progress = progress, isLoading = progress in 1..99) }
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                val cert = securityInfo.certificate
                val info = if (cert != null) {
                    val subjectDn = cert.subjectX500Principal?.name.orEmpty()
                    val issuerDn = cert.issuerX500Principal?.name.orEmpty()
                    val subjectCn = CertificateInfoParser.extractDnAttribute(subjectDn, "CN")
                    val subjectOrg = CertificateInfoParser.extractDnAttribute(subjectDn, "O")
                    val issuerCn = CertificateInfoParser.extractDnAttribute(issuerDn, "CN")
                    val issuerOrg = CertificateInfoParser.extractDnAttribute(issuerDn, "O")
                    val fp = runCatching {
                        val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
                        digest.joinToString(":") { b -> String.format(Locale.ROOT, "%02X", b) }
                    }.getOrDefault("")
                    val ministryVerified = CertificateInfoParser.isMinistryCaIssuer(issuerCn, issuerOrg) ||
                        RufoxMinistryCertVerifier.verifyLeafForHost(
                            context = appContext,
                            leafCert = cert,
                            host = securityInfo.host,
                            config = settingsProvider().ministryCert
                        )
                    TabCertificateInfo(
                        host = securityInfo.host,
                        isSecure = securityInfo.isSecure,
                        isException = securityInfo.isException,
                        isMinistryCa = ministryVerified,
                        subjectCn = subjectCn.ifBlank { securityInfo.host },
                        subjectOrg = subjectOrg,
                        issuerCn = issuerCn,
                        issuerOrg = issuerOrg,
                        validFromMillis = cert.notBefore?.time ?: 0L,
                        validToMillis = cert.notAfter?.time ?: 0L,
                        sha256Fingerprint = fp,
                        signatureAlgorithm = cert.sigAlgName.orEmpty()
                    )
                } else {
                    TabCertificateInfo(
                        host = securityInfo.host,
                        isSecure = securityInfo.isSecure,
                        isException = securityInfo.isException
                    )
                }
                _state.update { cur ->
                    cur.copy(
                        tabs = cur.tabs.map { if (it.id == tabId) it.copy(isSecure = securityInfo.isSecure) else it },
                        certificatesByTabId = cur.certificatesByTabId + (tabId to info)
                    )
                }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFirstContentfulPaint(session: GeckoSession) {
                clearTabAwaitingFirstPaint(tabId, delayMs = 130L)
            }

            override fun onKill(session: GeckoSession) {
                clearTabAwaitingFirstPaint(tabId, delayMs = 0L)
                if (sessions[tabId] === session) {
                    sessions.remove(tabId)
                    RufoxWebExtensionManager.detachSession(tabId)
                }
                killedTabIds.add(tabId)
                if (tabId == _state.value.activeTabId && isActivityStarted) {
                    mainHandler.post {
                        if (isActivityStarted && tabId == _state.value.activeTabId && tabId in killedTabIds) {
                            recoverTabSession(tabId)
                        }
                    }
                }
            }

            override fun onCrash(session: GeckoSession) {
                clearTabAwaitingFirstPaint(tabId, delayMs = 0L)
                if (sessions[tabId] === session) {
                    sessions.remove(tabId)
                    RufoxWebExtensionManager.detachSession(tabId)
                }
                killedTabIds.add(tabId)
                if (tabId == _state.value.activeTabId && isActivityStarted) {
                    mainHandler.post {
                        if (isActivityStarted && tabId == _state.value.activeTabId && tabId in killedTabIds) {
                            recoverTabSession(tabId)
                        }
                    }
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                _state.update { cur ->
                    val nextFs = if (fullScreen) {
                        tabId
                    } else if (cur.fullscreenTabId == tabId) {
                        null
                    } else {
                        cur.fullscreenTabId
                    }
                    cur.copy(fullscreenTabId = nextFs)
                }
                if (!fullScreen && currentMediaState.tabId == tabId && currentMediaState.isMediaFullscreen) {
                    currentMediaState = currentMediaState.copy(isMediaFullscreen = false)
                    onMediaPlaybackChanged(currentMediaState)
                }
            }

            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    updateTab(tabId) { it.copy(title = title) }
                }
            }

            override fun onCloseRequest(session: GeckoSession) {
                closeTab(tabId)
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                dispatchExternalResponse(response)
            }

            override fun onContextMenu(
                session: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                if (RufoxEdgeGestureGuard.shouldSuppressContextMenu(screenX)) {
                    return
                }
                val safeLink = element.linkUri?.takeIf { RufoxUrlResolver.isSafeNavigableUrl(it) }
                val safeSrc = element.srcUri?.takeIf { RufoxUrlResolver.isSafeNavigableUrl(it) }
                if (safeLink != null || safeSrc != null) {
                    onContextMenu(
                        ContextMenuData(
                            linkUri = safeLink,
                            srcUri = safeSrc,
                            title = element.title ?: element.altText,
                            linkText = element.linkText,
                            isImage = element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE,
                            isVideo = element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO,
                            screenX = screenX,
                            screenY = screenY
                        )
                    )
                }
            }
        }

        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                if (tabId == _state.value.activeTabId) {
                    _activeScrollY.value = scrollY
                    onActiveScrollChanged(scrollY)
                }
            }
        }

        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onHistoryStateChange(
                session: GeckoSession,
                historyList: GeckoSession.HistoryDelegate.HistoryList
            ) {
                val curIdx = runCatching { historyList.currentIndex }.getOrDefault(-1)
                val count = runCatching { historyList.size }.getOrDefault(0)
                val entries = buildList<TabHistoryEntry>(count) {
                    for (idx in 0 until count) {
                        val item = RufoxGeckoHistorySafe.itemAt(historyList, idx) ?: continue
                        val uri = RufoxGeckoHistorySafe.uri(item)?.trim().orEmpty()
                        if (uri.isEmpty()) continue
                        val rawTitle = RufoxGeckoHistorySafe.title(item)?.trim().orEmpty()
                        val label = rawTitle.ifBlank { RufoxUrlResolver.extractHost(uri).ifBlank { uri } }
                        add(
                            TabHistoryEntry(
                                index = idx,
                                title = label,
                                url = uri,
                                isCurrent = idx == curIdx
                            )
                        )
                    }
                }
                _state.update { cur ->
                    val tabUrl = cur.tabs.firstOrNull { it.id == tabId }?.url.orEmpty()
                    val effBack = TabHistoryNavigationLogic.resolveBackTargetIndex(entries, tabUrl) != null
                    val effForward = TabHistoryNavigationLogic.resolveForwardTargetIndex(entries, tabUrl) != null
                    cur.copy(
                        tabs = cur.tabs.map { tab ->
                            if (tab.id == tabId) {
                                tab.copy(canGoBack = effBack, canGoForward = effForward)
                            } else {
                                tab
                            }
                        },
                        tabHistory = cur.tabHistory + (tabId to entries)
                    )
                }
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!url.isNullOrBlank()) {
                    val prevCommitted = committedUrls[tabId]
                    if (url == "about:blank" && !prevCommitted.isNullOrBlank() && prevCommitted != "about:blank") {
                        return
                    }
                    committedUrls[tabId] = url
                    val highPriority = tabId == _state.value.activeTabId || isHostNotificationAllowed(url)
                    runCatching {
                        session.setPriorityHint(
                            if (highPriority) GeckoSession.PRIORITY_HIGH else GeckoSession.PRIORITY_DEFAULT
                        )
                    }
                    updateTab(tabId) { current ->
                        val fallbackTitle = RufoxUrlResolver.extractHost(url).ifEmpty { current.title }
                        current.copy(
                            url = url,
                            title = if (current.title == "Новая вкладка") fallbackTitle else current.title
                        )
                    }
                    persistCurrent()
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                val cur = _state.value
                val entries = cur.tabHistory[tabId].orEmpty()
                val effective = if (entries.isNotEmpty()) {
                    val tabUrl = cur.tabs.firstOrNull { it.id == tabId }?.url.orEmpty()
                    canGoBack && TabHistoryNavigationLogic.resolveBackTargetIndex(entries, tabUrl) != null
                } else {
                    canGoBack
                }
                updateTab(tabId) { it.copy(canGoBack = effective) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                val cur = _state.value
                val entries = cur.tabHistory[tabId].orEmpty()
                val effective = if (entries.isNotEmpty()) {
                    val tabUrl = cur.tabs.firstOrNull { it.id == tabId }?.url.orEmpty()
                    canGoForward && TabHistoryNavigationLogic.resolveForwardTargetIndex(entries, tabUrl) != null
                } else {
                    canGoForward
                }
                updateTab(tabId) { it.copy(canGoForward = effective) }
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val tab = _state.value.tabs.firstOrNull { it.id == tabId }
                val isPrivateTab = tab?.isPrivate == true
                val openMode = settingsProvider().openLinksInApps
                val currentSourceUrl = request.triggerUri?.takeIf { it.isNotBlank() }
                    ?: committedUrls[tabId]?.takeIf { it.isNotBlank() }
                    ?: tab?.url.orEmpty()
                val isWeb = request.uri.startsWith("http://", ignoreCase = true) ||
                    request.uri.startsWith("https://", ignoreCase = true)
                val isExt = request.uri.startsWith("moz-extension://", ignoreCase = true)

                if (!isWeb && !isExt) {
                    val externalReq = RufoxUrlResolver.classifyExternalAppRequest(
                        uri = request.uri,
                        triggerUri = currentSourceUrl,
                        isUserGesture = request.hasUserGesture || request.isDirectNavigation || request.isRedirect
                    )
                    if (externalReq != null) {
                        if (externalReq.isUserGesture) {
                            val resolved = RufoxAppLinkResolver.resolveForUrl(
                                context = appContext,
                                rawUri = externalReq.uri,
                                includeHttpAppLinks = false
                            )
                            val fallbackUrl = resolved?.fallbackUrl ?: externalReq.fallbackUrl
                            if (openMode == OpenLinksInAppsMode.NEVER && fallbackUrl != null) {
                                mainHandler.post {
                                    if (session.isOpen) session.loadUri(fallbackUrl)
                                }
                                return GeckoResult.fromValue(AllowOrDeny.DENY)
                            }
                            val enriched = externalReq.copy(
                                appName = resolved?.appName.orEmpty(),
                                packageName = resolved?.packageName.orEmpty(),
                                hasInstalledApp = resolved?.hasInstalledApp == true,
                                fallbackUrl = fallbackUrl,
                                autoLaunch = openMode == OpenLinksInAppsMode.ALWAYS &&
                                    !isPrivateTab &&
                                    resolved?.hasInstalledApp == true,
                                tabId = tabId
                            )
                            mainHandler.post { onExternalAppRequest(enriched) }
                        }
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                } else if (isWeb && openMode != OpenLinksInAppsMode.NEVER) {
                    val intentionalClickOrRedirect = (request.hasUserGesture || request.isRedirect) && !request.isDirectNavigation
                    val sameDomain = RufoxUrlResolver.isSameRegistrableDomain(currentSourceUrl, request.uri)
                    if (intentionalClickOrRedirect && !sameDomain) {
                        val resolved = RufoxAppLinkResolver.resolveForUrl(
                            context = appContext,
                            rawUri = request.uri,
                            includeHttpAppLinks = true
                        )
                        if (resolved != null && resolved.hasInstalledApp &&
                            !isAppLinkSuppressed(tabId, request.uri, resolved.packageName)
                        ) {
                            val triggerHost = currentSourceUrl.takeIf { it.isNotBlank() }
                                ?.let { RufoxUrlResolver.extractHost(it) }
                                .orEmpty()
                            val appReq = ExternalAppRequest(
                                uri = resolved.uri,
                                scheme = resolved.scheme,
                                sourceUrl = currentSourceUrl,
                                triggerHost = triggerHost,
                                fallbackUrl = null,
                                appName = resolved.appName,
                                packageName = resolved.packageName,
                                isHttpAppLink = true,
                                isUserGesture = true,
                                autoLaunch = openMode == OpenLinksInAppsMode.ALWAYS && !isPrivateTab,
                                tabId = tabId
                            )
                            mainHandler.post { onExternalAppRequest(appReq) }
                            return GeckoResult.fromValue(AllowOrDeny.DENY)
                        }
                    }
                }
                if (request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT) {
                    if (isWeb || isExt) {
                        val desired = if (isExt) false else isTrackingEnabledForUrl(request.uri)
                        if (session.settings.useTrackingProtection != desired) {
                            session.settings.setUseTrackingProtection(desired)
                        }
                    }
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                val parent = _state.value.tabs.firstOrNull { it.id == tabId }
                val unopenedChild = registerUnopenedChildTab(
                    uri = uri,
                    isPrivate = parent?.isPrivate ?: false,
                    contextId = parent?.contextId,
                    groupId = parent?.groupId,
                    desktopMode = parent?.isDesktopMode ?: false
                )
                return GeckoResult.fromValue(unopenedChild)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String> {
                clearTabAwaitingFirstPaint(tabId, delayMs = 0L)
                updateTab(tabId) { it.copy(isLoading = false, progress = 0) }
                val failedUri = uri.orEmpty()
                val host = RufoxUrlResolver.extractHost(failedUri)
                val settings = settingsProvider()
                val isCertError = error.code == WebRequestError.ERROR_SECURITY_BAD_CERT ||
                    error.code == WebRequestError.ERROR_BAD_HSTS_CERT
                val verifiedMinistry = isCertError &&
                    RufoxMinistryCertVerifier.verifyLeafForHost(
                        context = appContext,
                        leafCert = error.certificate,
                        host = host,
                        config = settings.ministryCert
                    )
                val autoMinistry = if (verifiedMinistry) {
                    if (error.code == WebRequestError.ERROR_SECURITY_BAD_CERT) {
                        val key = "$tabId|$host"
                        val now = System.currentTimeMillis()
                        val prev = ministryAutoAttemptAt[key] ?: 0L
                        if (now - prev > 15_000L) {
                            ministryAutoAttemptAt[key] = now
                            true
                        } else {
                            false
                        }
                    } else {
                        true
                    }
                } else {
                    false
                }
                val themeName = when (settings.themeMode) {
                    ThemeMode.AMOLED -> "amoled"
                    ThemeMode.LIGHT -> "light"
                    ThemeMode.DARK -> "dark"
                }
                val errorUri = RufoxMinistryCertVerifier.buildErrorPageUri(
                    failedUri = failedUri,
                    error = error,
                    autoMinistry = autoMinistry,
                    isPrivate = session.settings.usePrivateMode,
                    themeName = themeName
                )
                return GeckoResult.fromValue(errorUri)
            }
        }

        return session
    }
}
