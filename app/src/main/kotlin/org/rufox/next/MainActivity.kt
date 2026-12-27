package org.rufox.next

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.rufox.next.core.gecko.PendingDownloadRequest
import org.rufox.next.core.gecko.RufoxCookieBridge
import org.rufox.next.core.gecko.RufoxDarkModeBridge
import org.rufox.next.core.gecko.RufoxExtensionTabBridge
import org.rufox.next.core.gecko.RufoxGeckoPrefsBridge
import org.rufox.next.core.gecko.RufoxGeckoRuntime
import org.rufox.next.core.gecko.RufoxSiteCleaner
import org.rufox.next.core.gecko.RufoxTabController
import org.rufox.next.core.gecko.RufoxWebExtensionManager
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.ContextMenuData
import org.rufox.next.core.model.MediaPlaybackState
import org.rufox.next.core.model.PendingExtensionInstallPrompt
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.WebPromptRequest
import org.rufox.next.core.storage.RufoxDownloadManager
import org.rufox.next.core.storage.RufoxPreferencesRepository
import org.rufox.next.core.storage.StoredBrowserData

class MainActivity : ComponentActivity() {
    private lateinit var repository: RufoxPreferencesRepository
    private lateinit var downloadManager: RufoxDownloadManager
    private lateinit var tabController: RufoxTabController
    private lateinit var siteCleaner: RufoxSiteCleaner

    @Volatile
    private var currentSettings: BrowserSettings = BrowserSettings()

    private var pendingExternalUrl by mutableStateOf<String?>(null)
    private var launchAction by mutableStateOf<String?>(null)
    private var pendingContextMenu by mutableStateOf<ContextMenuData?>(null)
    private var pendingExtensionPrompt by mutableStateOf<PendingExtensionInstallPrompt?>(null)
    private var pendingExtensionError by mutableStateOf<String?>(null)
    private var pendingDownload by mutableStateOf<PendingDownloadRequest?>(null)
    private var pendingWebPrompt by mutableStateOf<WebPromptRequest?>(null)
    private var pendingExtensionOptionsUrl by mutableStateOf<String?>(null)
    private var popupRouteRequest by mutableIntStateOf(0)
    private var notifPermissionRequested: Boolean = false

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.decorView.setBackgroundColor(Color.parseColor("#15141A"))

        RufoxNotificationHub.ensureChannels(applicationContext)

        repository = RufoxPreferencesRepository(applicationContext)
        downloadManager = RufoxDownloadManager(
            context = applicationContext,
            repository = repository,
            scope = lifecycleScope,
            downloadConfigProvider = { currentSettings.downloads },
            onDownloadNotification = { item ->
                requestPostNotificationsIfNeeded()
                RufoxNotificationHub.updateDownloadNotification(applicationContext, item)
            }
        )
        val runtime = RufoxGeckoRuntime.getOrCreate(applicationContext, BrowserSettings())
        RufoxNotificationHub.attachWebNotificationDelegate(applicationContext, runtime)

        tabController = RufoxTabController(
            appContext = applicationContext,
            runtime = runtime,
            settingsProvider = { currentSettings },
            onHistoryVisit = { url, title, contextId ->
                lifecycleScope.launch {
                    repository.addHistoryEntry(
                        RufoxHistoryItem(
                            url = url,
                            title = title,
                            visitedAt = System.currentTimeMillis(),
                            contextId = contextId
                        )
                    )
                }
            },
            onContextMenu = { data ->
                pendingContextMenu = data
            },
            onExternalDownload = { req ->
                val cfg = currentSettings.downloads
                if (cfg.externalManager && (req.url.startsWith("http://") || req.url.startsWith("https://"))) {
                    runCatching { req.body?.close() }
                    downloadManager.handoffExternalManager(req.url, req.mimeType)
                } else if (cfg.askBeforeDownload) {
                    runCatching { pendingDownload?.body?.close() }
                    pendingDownload = req
                } else {
                    downloadManager.enqueueStreamDownload(
                        url = req.url,
                        fileName = req.fileName,
                        mimeType = req.mimeType,
                        totalBytes = req.totalBytes,
                        body = req.body
                    )
                }
            },
            onWebPrompt = { request ->
                pendingWebPrompt = request
            },
            onMediaPlaybackChanged = { mediaState ->
                if (mediaState.isActive) {
                    requestPostNotificationsIfNeeded()
                }
                RufoxNotificationHub.updateMediaNotification(applicationContext, mediaState)
            },
            onPersistSession = { session ->
                lifecycleScope.launch {
                    repository.saveSession(session)
                }
            }
        )

        RufoxWebExtensionManager.initialize(
            runtime = runtime,
            bridge = object : RufoxExtensionTabBridge {
                override fun isInPrivateBrowsing(): Boolean {
                    return tabController.state.value.activeTab?.isPrivate == true
                }

                override fun getAllOpenSessions(): List<Pair<String, GeckoSession>> {
                    return tabController.getAllOpenSessions()
                }

                override fun ensureActiveWebTabMarked() {
                    tabController.ensureActiveWebTabMarked()
                }

                override fun createOpenedPopupSession(
                    isPrivate: Boolean,
                    onCloseRequest: () -> Unit
                ): GeckoSession {
                    return tabController.createOpenedPopupSession(isPrivate, onCloseRequest)
                }

                override fun createUnopenedExtensionTab(
                    url: String,
                    select: Boolean,
                    isPrivate: Boolean
                ): GeckoSession {
                    return tabController.createUnopenedExtensionTab(url, select, isPrivate)
                }

                override fun selectTabById(tabId: String) {
                    tabController.selectTab(tabId)
                }

                override fun closeTabById(tabId: String): Boolean {
                    val exists = tabController.state.value.tabs.any { it.id == tabId }
                    if (exists) {
                        tabController.closeTab(tabId)
                    }
                    return exists
                }

                override fun onExtensionRequestsBrowserRoute() {
                    popupRouteRequest += 1
                }

                override fun onOpenOptionsPageUrl(url: String) {
                    pendingExtensionOptionsUrl = url
                }
            },
            onInstallPrompt = { prompt ->
                pendingExtensionPrompt = prompt
            },
            onStatusMessage = { msg ->
                pendingExtensionError = msg
            }
        )

        siteCleaner = RufoxSiteCleaner(
            runtime = runtime,
            tabController = tabController,
            settingsProvider = { currentSettings },
            scope = lifecycleScope
        ).also { it.start() }

        RufoxNotificationHub.onMediaToggle = {
            runOnUiThread { tabController.toggleActiveMediaPlayPause() }
        }
        RufoxNotificationHub.onMediaStop = {
            runOnUiThread { tabController.stopActiveMedia() }
        }
        RufoxNotificationHub.onCloseAllPrivateTabs = {
            runOnUiThread { tabController.closeAllPrivateTabs() }
        }

        handleIntent(intent)

        setContent {
            val stored by repository.data.collectAsStateWithLifecycle(initialValue = StoredBrowserData())
            val engineState by tabController.state.collectAsStateWithLifecycle()
            val extensionsRevision by RufoxWebExtensionManager.revision.collectAsStateWithLifecycle()
            val activeExtensionPopup by RufoxWebExtensionManager.activePopup.collectAsStateWithLifecycle()
            val privateTabCount = engineState.tabs.count { it.isPrivate }

            LaunchedEffect(Unit) {
                repository.ensureSchemaMigrated()
                RufoxGeckoPrefsBridge.enforceZeroTelemetry()
                RufoxCookieBridge.ensureInstalled(runtime)
            }

            LaunchedEffect(privateTabCount) {
                if (privateTabCount > 0) {
                    requestPostNotificationsIfNeeded()
                }
                RufoxNotificationHub.updatePrivateTabsNotification(applicationContext, privateTabCount)
            }

            LaunchedEffect(stored.settings) {
                currentSettings = stored.settings
                val bgHex = when (stored.settings.themeMode) {
                    ThemeMode.AMOLED -> "#000000"
                    ThemeMode.LIGHT -> "#F7F7FA"
                    ThemeMode.DARK -> "#15141A"
                }
                window.decorView.setBackgroundColor(Color.parseColor(bgHex))
                RufoxGeckoRuntime.applyRuntimeSettings(runtime, stored.settings)
                RufoxDarkModeBridge.syncSettings(runtime, stored.settings)
                tabController.applyTrackingForActiveTab(reload = false)
            }

            LaunchedEffect(stored.isLoaded) {
                if (stored.isLoaded) {
                    tabController.restorePersistedSession(stored.savedSession)
                }
            }

            RufoxAppRoot(
                runtime = runtime,
                stored = stored,
                engineState = engineState,
                repository = repository,
                downloadManager = downloadManager,
                tabController = tabController,
                siteCleaner = siteCleaner,
                activeExtensionPopup = activeExtensionPopup,
                pendingExternalUrl = pendingExternalUrl,
                launchAction = launchAction,
                contextMenuData = pendingContextMenu,
                extensionPrompt = pendingExtensionPrompt,
                pendingExtensionError = pendingExtensionError,
                pendingDownload = pendingDownload,
                pendingWebPrompt = pendingWebPrompt,
                pendingExtensionOptionsUrl = pendingExtensionOptionsUrl,
                extensionsRevision = extensionsRevision,
                popupRouteRequest = popupRouteRequest,
                onClearExternalUrl = { pendingExternalUrl = null },
                onClearLaunchAction = { launchAction = null },
                onClearContextMenu = { pendingContextMenu = null },
                onClearExtensionPrompt = { pendingExtensionPrompt = null },
                onClearExtensionError = { pendingExtensionError = null },
                onClearPendingDownload = { closeStream ->
                    if (closeStream) {
                        runCatching { pendingDownload?.body?.close() }
                    }
                    pendingDownload = null
                },
                onClearWebPrompt = { pendingWebPrompt = null },
                onClearExtensionOptionsUrl = { pendingExtensionOptionsUrl = null },
                onOpenSystemNotifications = {
                    RufoxNotificationHub.openSystemNotificationSettings(this@MainActivity)
                },
                onUpdateSecureScreen = { secure ->
                    if (secure) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            )
        }
    }

    override fun onStop() {
        super.onStop()
        if (::tabController.isInitialized) {
            tabController.persistNow()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        runCatching { pendingDownload?.body?.close() }
        if (isFinishing) {
            RufoxWebExtensionManager.closePopup()
            RufoxNotificationHub.updateMediaNotification(applicationContext, MediaPlaybackState())
            RufoxNotificationHub.updatePrivateTabsNotification(applicationContext, 0)
            if (::tabController.isInitialized) {
                tabController.releaseAll()
            }
        }
        super.onDestroy()
    }

    private fun requestPostNotificationsIfNeeded() {
        if (notifPermissionRequested || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (!RufoxNotificationHub.hasNotificationPermission(applicationContext)) {
            notifPermissionRequested = true
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_NEW_TAB,
            ACTION_NEW_PRIVATE_TAB,
            ACTION_OPEN_DOWNLOADS,
            ACTION_OPEN_BROWSER -> {
                launchAction = intent.action
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.dataString
                if (!uri.isNullOrBlank() && (uri.startsWith("http://") || uri.startsWith("https://"))) {
                    pendingExternalUrl = uri
                }
            }
        }
    }

    companion object {
        const val ACTION_NEW_TAB = "org.rufox.next.ACTION_NEW_TAB"
        const val ACTION_NEW_PRIVATE_TAB = "org.rufox.next.ACTION_NEW_PRIVATE_TAB"
        const val ACTION_OPEN_DOWNLOADS = "org.rufox.next.ACTION_OPEN_DOWNLOADS"
        const val ACTION_OPEN_BROWSER = "org.rufox.next.ACTION_OPEN_BROWSER"
    }
}
