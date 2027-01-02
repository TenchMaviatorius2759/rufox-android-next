package org.rufox.next

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.provider.Settings
import android.security.KeyChain
import android.util.Rational
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoSession
import org.rufox.next.core.design.RufoxExtensionIconCache
import org.rufox.next.core.gecko.PendingDownloadRequest
import org.rufox.next.core.gecko.RufoxCookieBridge
import org.rufox.next.core.gecko.RufoxDarkModeBridge
import org.rufox.next.core.gecko.RufoxEdgeGestureGuard
import org.rufox.next.core.gecko.RufoxExtensionTabBridge
import org.rufox.next.core.gecko.RufoxGeckoPrefsBridge
import org.rufox.next.core.gecko.RufoxGeckoRuntime
import org.rufox.next.core.gecko.RufoxMinistryCertVerifier
import org.rufox.next.core.gecko.RufoxPageTranslator
import org.rufox.next.core.gecko.RufoxSiteCleaner
import org.rufox.next.core.gecko.RufoxTabController
import org.rufox.next.core.gecko.RufoxWebExtensionManager
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.ContextMenuData
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.ExternalAppRequest
import org.rufox.next.core.model.MediaPlaybackState
import org.rufox.next.core.model.PendingExtensionInstallPrompt
import org.rufox.next.core.model.PermissionPolicy
import org.rufox.next.core.model.RufoxDownloadItem
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.SiteHostPermissions
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.WebPromptRequest
import org.rufox.next.core.storage.RufoxDownloadManager
import org.rufox.next.core.storage.RufoxPreferencesRepository
import org.rufox.next.core.storage.StoredBrowserData
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private lateinit var repository: RufoxPreferencesRepository
    private lateinit var downloadManager: RufoxDownloadManager
    private lateinit var tabController: RufoxTabController
    private lateinit var siteCleaner: RufoxSiteCleaner

    @Volatile
    private var currentSettings: BrowserSettings = BrowserSettings()

    @Volatile
    private var currentDownloads: List<RufoxDownloadItem> = emptyList()

    private var pendingExternalUrl by mutableStateOf<String?>(null)
    private var launchAction by mutableStateOf<String?>(null)
    private var pendingContextMenu by mutableStateOf<ContextMenuData?>(null)
    private var pendingExtensionPrompt by mutableStateOf<PendingExtensionInstallPrompt?>(null)
    private var pendingExtensionError by mutableStateOf<String?>(null)
    private var pendingDownload by mutableStateOf<PendingDownloadRequest?>(null)
    private var pendingWebPrompt by mutableStateOf<WebPromptRequest?>(null)
    private var pendingExtensionOptionsUrl by mutableStateOf<String?>(null)
    private var pendingActivityNotice by mutableStateOf<Pair<String, Boolean>?>(null)
    private var pendingExternalAppRequest by mutableStateOf<ExternalAppRequest?>(null)
    private var pendingDownloadNotice by mutableStateOf<RufoxDownloadItem?>(null)
    private val notifiedDownloadStates = HashMap<String, DownloadStatus>()
    private var lastAppliedFontSizePercent: Int? = null
    private var popupRouteRequest by mutableIntStateOf(0)
    private var settledImeBottomPx by mutableIntStateOf(0)
    private var imeAnimationRunning: Boolean = false
    private val imeSafetyWatchdog = Runnable {
        if (imeAnimationRunning) {
            syncImeInsetNow(forceClearIfHidden = true)
        }
    }
    private var currentSurfaceColorArgb by mutableIntStateOf(Color.parseColor("#15141A"))
    private var lightStatusBarActive by mutableStateOf(false)
    private var lightNavBarActive by mutableStateOf(false)
    private var isInPipMode by mutableStateOf(false)
    private var latestMediaState by mutableStateOf(MediaPlaybackState())
    private var notifPermissionRequested: Boolean = false
    private var lastDownloadPruneAtMs: Long = 0L
    private var pendingEdgeDown: MotionEvent? = null
    private var edgeGestureSwallowing: Boolean = false
    private var replayingEdgeTouch: Boolean = false
    private var edgeDownX: Float = 0f
    private var edgeDownY: Float = 0f
    private var edgeDownTimeMs: Long = 0L
    private var cachedTouchSlop: Float = 24f

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        cachedTouchSlop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        window.decorView.setBackgroundColor(Color.parseColor("#15141A"))
        setupSettledImeObserver()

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
                val prevStatus = notifiedDownloadStates[item.id]
                if ((item.status == DownloadStatus.COMPLETED || item.status == DownloadStatus.FAILED) && prevStatus != item.status) {
                    notifiedDownloadStates[item.id] = item.status
                    runOnUiThread { pendingDownloadNotice = item }
                } else if (item.status == DownloadStatus.IN_PROGRESS) {
                    notifiedDownloadStates[item.id] = item.status
                }
            }
        )
        val runtime = RufoxGeckoRuntime.getOrCreate(applicationContext, BrowserSettings())
        RufoxGeckoPrefsBridge.enforceZeroTelemetry()
        RufoxNotificationHub.onNotificationPermissionMissing = {
            runOnUiThread { requestPostNotificationsIfNeeded(force = true) }
        }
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
                handleIncomingDownload(req, onFinished = null)
            },
            onExternalAppRequest = { req ->
                pendingExternalAppRequest = req
            },
            onWebPrompt = { request ->
                pendingWebPrompt = request
            },
            onMediaPlaybackChanged = { mediaState ->
                latestMediaState = mediaState
                if (mediaState.isActive) {
                    requestPostNotificationsIfNeeded()
                }
                RufoxNotificationHub.updateMediaNotification(
                    applicationContext,
                    mediaState,
                    tabController.currentMediaArtwork()
                )
            },
            onRequestNotificationPermission = {
                runOnUiThread { requestPostNotificationsIfNeeded(force = true) }
            },
            onSaveSitePermissionOverride = { host, permType, allowed ->
                val policy = if (allowed) PermissionPolicy.ALLOW else PermissionPolicy.BLOCK
                lifecycleScope.launch {
                    repository.updateSettings { cur ->
                        val prev = cur.sitePermissions.hostOverrides[host] ?: SiteHostPermissions()
                        val updated = when (permType) {
                            GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> prev.copy(notifications = policy)
                            GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> prev.copy(location = policy)
                            GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> prev.copy(persistentStorage = policy)
                            GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> prev.copy(drmContent = policy)
                            GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> prev.copy(crossSiteCookies = policy)
                            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_DEVICE_ACCESS -> prev.copy(deviceAppsAndServices = policy)
                            GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS -> prev.copy(localNetworkDevices = policy)
                            else -> prev
                        }
                        val nextMap = cur.sitePermissions.hostOverrides.toMutableMap()
                        nextMap[host] = updated
                        cur.copy(sitePermissions = cur.sitePermissions.copy(hostOverrides = nextMap))
                    }
                }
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

                override fun onExtensionDownloadReady(
                    request: PendingDownloadRequest,
                    onFinished: (completed: Boolean, totalBytes: Long, fileName: String, mimeType: String) -> Unit
                ) {
                    handleIncomingDownload(request) { item ->
                        onFinished(
                            item.status == DownloadStatus.COMPLETED,
                            item.downloadedBytes,
                            item.fileName,
                            item.mimeType
                        )
                    }
                }
            },
            onInstallPrompt = { prompt ->
                pendingExtensionPrompt = prompt
            },
            onStatusMessage = { msg ->
                pendingExtensionError = msg
            },
            onIconReady = { key, bmp ->
                RufoxExtensionIconCache.put(key, bmp)
            },
            onIconClear = { extId ->
                RufoxExtensionIconCache.clearExtension(extId)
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
        RufoxNotificationHub.onMediaPlay = {
            runOnUiThread { tabController.playActiveMedia() }
        }
        RufoxNotificationHub.onMediaPause = {
            runOnUiThread { tabController.pauseActiveMedia() }
        }
        RufoxNotificationHub.onMediaStop = {
            runOnUiThread { tabController.stopActiveMedia() }
        }
        RufoxNotificationHub.onMediaSeekTo = { posMs ->
            runOnUiThread { tabController.seekActiveMediaTo(posMs) }
        }
        RufoxNotificationHub.onMediaNext = {
            runOnUiThread { tabController.nextActiveMediaTrack() }
        }
        RufoxNotificationHub.onMediaPrevious = {
            runOnUiThread { tabController.previousActiveMediaTrack() }
        }
        RufoxNotificationHub.onAudioFocusChanged = { gain, transient ->
            runOnUiThread { tabController.notifySystemAudioFocus(gain, transient) }
        }
        RufoxNotificationHub.onCloseAllPrivateTabs = {
            runOnUiThread { tabController.closeAllPrivateTabs() }
        }
        RufoxNotificationHub.onDownloadPause = { id ->
            downloadManager.pauseDownload(id)
        }
        RufoxNotificationHub.onDownloadResume = { id ->
            val target = currentDownloads.firstOrNull { it.id == id }
            if (target != null) {
                downloadManager.resumeDownload(target)
            }
        }
        RufoxNotificationHub.onDownloadCancel = { id ->
            val target = currentDownloads.firstOrNull { it.id == id }
            if (target != null) {
                downloadManager.cancelDownloadItem(target)
            } else {
                downloadManager.cancelDownload(id)
            }
        }

        handleIntent(intent)

        setContent {
            val stored by repository.data.collectAsStateWithLifecycle(initialValue = StoredBrowserData())
            val engineState by tabController.state.collectAsStateWithLifecycle()
            val extensionsRevision by RufoxWebExtensionManager.revision.collectAsStateWithLifecycle()
            val activeExtensionPopup by RufoxWebExtensionManager.activePopup.collectAsStateWithLifecycle()
            val externalTranslation by RufoxPageTranslator.externalStatus.collectAsStateWithLifecycle()
            val privateTabCount = engineState.tabs.count { it.isPrivate }

            LaunchedEffect(Unit) {
                repository.ensureSchemaMigrated()
                RufoxGeckoPrefsBridge.enforceZeroTelemetry()
                RufoxCookieBridge.ensureInstalled(runtime)
            }

            LaunchedEffect(stored.downloads) {
                currentDownloads = stored.downloads
            }

            LaunchedEffect(privateTabCount) {
                if (privateTabCount > 0) {
                    requestPostNotificationsIfNeeded()
                }
                RufoxNotificationHub.updatePrivateTabsNotification(applicationContext, privateTabCount)
            }

            LaunchedEffect(stored.isLoaded, stored.settings) {
                currentSettings = stored.settings
                val bgHex = when (stored.settings.themeMode) {
                    ThemeMode.AMOLED -> "#000000"
                    ThemeMode.LIGHT -> "#F7F7FA"
                    ThemeMode.DARK -> "#15141A"
                }
                val bgInt = Color.parseColor(bgHex)
                currentSurfaceColorArgb = bgInt
                window.decorView.setBackgroundColor(bgInt)
                val barStyle = if (stored.settings.themeMode == ThemeMode.LIGHT) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                    window.isStatusBarContrastEnforced = false
                }
                val barController = WindowCompat.getInsetsController(window, window.decorView)
                barController.isAppearanceLightStatusBars = lightStatusBarActive
                barController.isAppearanceLightNavigationBars = lightNavBarActive
                tabController.updateSurfaceClearColor(bgInt)
                if (!stored.isLoaded) return@LaunchedEffect
                val prevFont = lastAppliedFontSizePercent
                val nextFont = stored.settings.fontSizePercent
                lastAppliedFontSizePercent = nextFont
                RufoxGeckoRuntime.applyRuntimeSettings(runtime, stored.settings)
                if (prevFont != null && prevFont != nextFont) {
                    tabController.reloadActiveTab()
                }
                RufoxDarkModeBridge.syncSettings(runtime, stored.settings)
                RufoxPageTranslator.syncRuntime(runtime, stored.settings.translator)
                tabController.syncMediaSettings(stored.settings.backgroundMediaPlayback)
                tabController.applyTrackingForActiveTab(reload = false)
            }

            LaunchedEffect(
                engineState.isInFullscreen,
                latestMediaState.isPlaying,
                latestMediaState.isPortraitVideo,
                isInPipMode,
                stored.settings.pictureInPictureEnabled
            ) {
                applyFullscreenAndPipState(
                    inFullscreen = engineState.isInFullscreen,
                    media = latestMediaState,
                    pipActive = isInPipMode,
                    pipAllowed = stored.settings.pictureInPictureEnabled
                )
            }

            LaunchedEffect(stored.isLoaded) {
                if (stored.isLoaded) {
                    tabController.restorePersistedSession(stored.savedSession)
                    val perms = stored.settings.sitePermissions
                    tabController.syncSavedHostNotificationPermissions(
                        sitePermissions = perms,
                        containerIds = stored.containers.map { it.id }
                    )
                    val hasAllowedSites = perms.notifications == PermissionPolicy.ALLOW ||
                        perms.hostOverrides.values.any { it.notifications == PermissionPolicy.ALLOW }
                    if (hasAllowedSites) {
                        requestPostNotificationsIfNeeded()
                    }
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
                externalTranslation = externalTranslation,
                settledImeBottomPx = settledImeBottomPx,
                surfaceColorArgb = currentSurfaceColorArgb,
                isInPipMode = isInPipMode,
                pendingExternalUrl = pendingExternalUrl,
                launchAction = launchAction,
                contextMenuData = pendingContextMenu,
                extensionPrompt = pendingExtensionPrompt,
                pendingExtensionError = pendingExtensionError,
                pendingDownload = pendingDownload,
                pendingWebPrompt = pendingWebPrompt,
                pendingExtensionOptionsUrl = pendingExtensionOptionsUrl,
                pendingActivityNotice = pendingActivityNotice,
                pendingExternalAppRequest = pendingExternalAppRequest,
                pendingDownloadNotice = pendingDownloadNotice,
                extensionsRevision = extensionsRevision,
                popupRouteRequest = popupRouteRequest,
                onClearExternalUrl = { pendingExternalUrl = null },
                onClearLaunchAction = { launchAction = null },
                onClearContextMenu = { pendingContextMenu = null },
                onClearExtensionPrompt = { pendingExtensionPrompt = null },
                onClearExtensionError = { pendingExtensionError = null },
                onClearPendingDownload = { closeStream ->
                    if (closeStream) {
                        disposePendingDownload(pendingDownload)
                    }
                    pendingDownload = null
                },
                onClearWebPrompt = { pendingWebPrompt = null },
                onClearExtensionOptionsUrl = { pendingExtensionOptionsUrl = null },
                onClearActivityNotice = { pendingActivityNotice = null },
                onClearExternalAppRequest = { pendingExternalAppRequest = null },
                onClearDownloadNotice = { pendingDownloadNotice = null },
                onResolveExternalAppLabel = { req -> resolveExternalAppLabel(req) },
                onLaunchExternalApp = { req -> launchExternalApp(req) },
                onSavePageAsPdf = { saveCurrentPageAsPdf() },
                onPrintPage = { printCurrentPage() },
                onRunExitClear = { finishApp -> performExitClear(runtime, finishApp) },
                onOpenSystemNotifications = {
                    RufoxNotificationHub.openSystemNotificationSettings(this@MainActivity)
                },
                onInstallMinistryRootCa = {
                    installMinistryRootCaInAndroid()
                },
                onUpdateSecureScreen = { secure ->
                    val currentFlags = window.attributes?.flags ?: 0
                    val isCurrentlySecure = (currentFlags and WindowManager.LayoutParams.FLAG_SECURE) != 0
                    if (secure && !isCurrentlySecure) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else if (!secure && isCurrentlySecure) {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                },
                onUpdateSystemBars = { lightStatusBar, lightNavBar ->
                    lightStatusBarActive = lightStatusBar
                    lightNavBarActive = lightNavBar
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = lightStatusBar
                    controller.isAppearanceLightNavigationBars = lightNavBar
                }
            )
        }
    }

    override fun onUserLeaveHint() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            ::tabController.isInitialized &&
            currentSettings.pictureInPictureEnabled &&
            !isInPictureInPictureMode &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val inFullscreen = tabController.state.value.isInFullscreen
            val media = tabController.currentMediaPlaybackState()
            if (inFullscreen && media.isPlaying) {
                tabController.setPipKeepActive(true)
                val entered = runCatching {
                    enterPictureInPictureMode(buildPipParams(media, autoEnter = false))
                }.getOrDefault(false)
                if (entered) {
                    return
                }
                tabController.setPipKeepActive(false)
            }
        }
        super.onUserLeaveHint()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val inPip = isInPictureInPictureMode
        RufoxNotificationHub.isInPipMode = inPip
        if (isInPipMode != inPip) {
            isInPipMode = inPip
        }
        syncImeInsetNow(forceClearIfHidden = true)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        RufoxNotificationHub.isInPipMode = isInPictureInPictureMode
        if (::tabController.isInitialized) {
            val started = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            tabController.onPipModeChanged(isInPictureInPictureMode, activityStarted = started)
            if (!isInPictureInPictureMode && !started) {
                tabController.pauseActiveMedia()
                tabController.exitFullScreen()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (::tabController.isInitialized) {
            tabController.onActivityStarted()
        }
    }

    override fun onResume() {
        super.onResume()
        RufoxNotificationHub.isInPipMode = isInPictureInPictureMode
        syncImeInsetNow(forceClearIfHidden = true)
        window.decorView.post { syncImeInsetNow(forceClearIfHidden = true) }
        if (::tabController.isInitialized) {
            tabController.onActivityResumed()
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        if (::downloadManager.isInitialized &&
            currentDownloads.isNotEmpty() &&
            nowElapsed - lastDownloadPruneAtMs >= 60_000L
        ) {
            lastDownloadPruneAtMs = nowElapsed
            lifecycleScope.launch {
                downloadManager.pruneMissingFiles(currentDownloads)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        window.decorView.removeCallbacks(imeSafetyWatchdog)
        imeAnimationRunning = false
        if (settledImeBottomPx != 0) {
            settledImeBottomPx = 0
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
        }
        if (::tabController.isInitialized) {
            tabController.onActivityStopped()
            tabController.persistNow()
            if (!isInPictureInPictureMode && !currentSettings.backgroundMediaPlayback) {
                tabController.pauseActiveMedia()
                if (tabController.state.value.isInFullscreen) {
                    tabController.exitFullScreen()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isInPictureInPictureMode) {
            moveTaskToBack(false)
            startActivity(
                Intent(this, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        }
        setIntent(intent)
        handleIntent(intent)
    }

    private fun disposePendingDownload(req: PendingDownloadRequest?) {
        if (req == null) return
        runCatching { req.body?.close() }
        val spool = req.spoolFilePath
        if (!spool.isNullOrBlank()) {
            runCatching { File(spool).delete() }
        }
    }

    private fun handleIncomingDownload(
        req: PendingDownloadRequest,
        onFinished: ((RufoxDownloadItem) -> Unit)?
    ) {
        val cfg = currentSettings.downloads
        val isHttp = req.url.startsWith("http://") || req.url.startsWith("https://")
        val isInlineExport = req.url.startsWith("blob:", ignoreCase = true) ||
            req.url.startsWith("data:", ignoreCase = true)

        if (cfg.externalManager && isHttp && onFinished == null) {
            disposePendingDownload(req)
            downloadManager.handoffExternalManager(req.url, req.mimeType)
            return
        }

        if (isInlineExport) {
            lifecycleScope.launch(Dispatchers.IO) {
                val spooled = downloadManager.spoolToCacheFile(req.url, req.body)
                val exactBytes = spooled?.length() ?: req.totalBytes
                val prepared = req.copy(
                    totalBytes = exactBytes,
                    body = null,
                    spoolFilePath = spooled?.absolutePath
                )
                withContext(Dispatchers.Main) {
                    val shouldAsk = cfg.askBeforeDownload && !prepared.skipConfirmation && onFinished == null
                    if (shouldAsk) {
                        disposePendingDownload(pendingDownload)
                        pendingDownload = prepared
                    } else {
                        downloadManager.enqueueStreamDownload(
                            url = prepared.url,
                            fileName = prepared.fileName,
                            mimeType = prepared.mimeType,
                            totalBytes = prepared.totalBytes,
                            body = null,
                            spoolFilePath = prepared.spoolFilePath,
                            onFinished = onFinished
                        )
                    }
                }
            }
            return
        }

        if (cfg.askBeforeDownload && !req.skipConfirmation && onFinished == null) {
            disposePendingDownload(pendingDownload)
            pendingDownload = req
        } else {
            downloadManager.enqueueStreamDownload(
                url = req.url,
                fileName = req.fileName,
                mimeType = req.mimeType,
                totalBytes = req.totalBytes,
                body = req.body,
                spoolFilePath = req.spoolFilePath,
                onFinished = onFinished
            )
        }
    }

    private fun syncImeInsetNow(forceClearIfHidden: Boolean) {
        val decor = window.decorView
        decor.removeCallbacks(imeSafetyWatchdog)
        imeAnimationRunning = false
        val root = ViewCompat.getRootWindowInsets(decor)
        if (root == null) {
            if (forceClearIfHidden && settledImeBottomPx != 0) {
                settledImeBottomPx = 0
            }
            return
        }
        val visible = root.isVisible(WindowInsetsCompat.Type.ime())
        val navBottom = root.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
        val rawBottom = if (visible) root.getInsets(WindowInsetsCompat.Type.ime()).bottom else 0
        val target = if (rawBottom > navBottom) rawBottom else 0
        if (settledImeBottomPx != target) {
            settledImeBottomPx = target
        }
    }

    private fun setupSettledImeObserver() {
        val decor = window.decorView
        ViewCompat.setWindowInsetsAnimationCallback(
            decor,
            object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                override fun onPrepare(animation: WindowInsetsAnimationCompat) {
                    if ((animation.typeMask and WindowInsetsCompat.Type.ime()) != 0) {
                        imeAnimationRunning = true
                        decor.removeCallbacks(imeSafetyWatchdog)
                        decor.postDelayed(imeSafetyWatchdog, 450L)
                    }
                }

                override fun onStart(
                    animation: WindowInsetsAnimationCompat,
                    bounds: WindowInsetsAnimationCompat.BoundsCompat
                ): WindowInsetsAnimationCompat.BoundsCompat {
                    if ((animation.typeMask and WindowInsetsCompat.Type.ime()) != 0) {
                        imeAnimationRunning = true
                        decor.removeCallbacks(imeSafetyWatchdog)
                        decor.postDelayed(imeSafetyWatchdog, 450L)
                        val opening = ViewCompat.getRootWindowInsets(decor)
                            ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                        if (!opening && settledImeBottomPx != 0) {
                            settledImeBottomPx = 0
                        }
                    }
                    return bounds
                }

                override fun onProgress(
                    insets: WindowInsetsCompat,
                    runningAnimations: List<WindowInsetsAnimationCompat>
                ): WindowInsetsCompat {
                    return insets
                }

                override fun onEnd(animation: WindowInsetsAnimationCompat) {
                    if ((animation.typeMask and WindowInsetsCompat.Type.ime()) != 0) {
                        syncImeInsetNow(forceClearIfHidden = true)
                    }
                }
            }
        )
        ViewCompat.setOnApplyWindowInsetsListener(decor) { view, insets ->
            val result = ViewCompat.onApplyWindowInsets(view, insets)
            val visible = result.isVisible(WindowInsetsCompat.Type.ime())
            val navBottom = result.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val rawBottom = if (visible) result.getInsets(WindowInsetsCompat.Type.ime()).bottom else 0
            val target = if (rawBottom > navBottom) rawBottom else 0
            if (!imeAnimationRunning || (!visible && settledImeBottomPx != 0)) {
                if (!visible) {
                    decor.removeCallbacks(imeSafetyWatchdog)
                    imeAnimationRunning = false
                }
                if (settledImeBottomPx != target) {
                    settledImeBottomPx = target
                }
            }
            result
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (replayingEdgeTouch || !ev.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) {
            return super.dispatchTouchEvent(ev)
        }
        if (RufoxEdgeGestureGuard.shouldBlockTouchNow()) {
            clearPendingEdgeTouch()
            return true
        }
        val (leftInset, rightInset) = currentSystemGestureHorizontalInsets()
        if (leftInset <= 0 && rightInset <= 0) {
            clearPendingEdgeTouch()
            return super.dispatchTouchEvent(ev)
        }
        val viewWidth = window.decorView.width
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                clearPendingEdgeTouch()
                val x = ev.x
                val inSystemEdge = viewWidth > 0 && (x <= leftInset || x >= viewWidth - rightInset)
                if (inSystemEdge) {
                    pendingEdgeDown = MotionEvent.obtain(ev)
                    edgeDownX = x
                    edgeDownY = ev.y
                    edgeDownTimeMs = SystemClock.uptimeMillis()
                    edgeGestureSwallowing = false
                    return true
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val pending = pendingEdgeDown
                if (pending != null) {
                    pendingEdgeDown = null
                    edgeGestureSwallowing = false
                    return replayBufferedEdgeEvent(pending, ev)
                }
                if (edgeGestureSwallowing) return true
            }
            MotionEvent.ACTION_MOVE -> {
                val pending = pendingEdgeDown
                if (pending != null) {
                    val dx = abs(ev.x - edgeDownX)
                    val dy = abs(ev.y - edgeDownY)
                    if (dy > cachedTouchSlop && dy > dx * 1.25f) {
                        pendingEdgeDown = null
                        edgeGestureSwallowing = false
                        return replayBufferedEdgeEvent(pending, ev)
                    }
                    if (dx > cachedTouchSlop) {
                        pending.recycle()
                        pendingEdgeDown = null
                        edgeGestureSwallowing = true
                    }
                    return true
                }
                if (edgeGestureSwallowing) return true
            }
            MotionEvent.ACTION_UP -> {
                val pending = pendingEdgeDown
                if (pending != null) {
                    pendingEdgeDown = null
                    edgeGestureSwallowing = false
                    val elapsed = SystemClock.uptimeMillis() - edgeDownTimeMs
                    val dx = abs(ev.x - edgeDownX)
                    val dy = abs(ev.y - edgeDownY)
                    return if (elapsed < 340L && dx <= cachedTouchSlop && dy <= cachedTouchSlop) {
                        replayBufferedEdgeEvent(pending, ev)
                    } else {
                        pending.recycle()
                        true
                    }
                }
                if (edgeGestureSwallowing) {
                    edgeGestureSwallowing = false
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (pendingEdgeDown != null || edgeGestureSwallowing) {
                    clearPendingEdgeTouch()
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun currentSystemGestureHorizontalInsets(): Pair<Int, Int> {
        val rootInsets = window.decorView.rootWindowInsets ?: return 0 to 0
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val g = rootInsets.getInsets(WindowInsets.Type.systemGestures())
            g.left to g.right
        } else {
            @Suppress("DEPRECATION")
            val g = rootInsets.systemGestureInsets
            g.left to g.right
        }
    }

    private fun replayBufferedEdgeEvent(downEvent: MotionEvent, followUp: MotionEvent): Boolean {
        replayingEdgeTouch = true
        return try {
            super.dispatchTouchEvent(downEvent)
            super.dispatchTouchEvent(followUp)
        } finally {
            replayingEdgeTouch = false
            downEvent.recycle()
        }
    }

    private fun clearPendingEdgeTouch() {
        pendingEdgeDown?.recycle()
        pendingEdgeDown = null
        edgeGestureSwallowing = false
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            clearPendingEdgeTouch()
        } else {
            syncImeInsetNow(forceClearIfHidden = true)
            window.decorView.post { syncImeInsetNow(forceClearIfHidden = true) }
        }
    }

    override fun onDestroy() {
        window.decorView.removeCallbacks(imeSafetyWatchdog)
        clearPendingEdgeTouch()
        disposePendingDownload(pendingDownload)
        if (isFinishing) {
            RufoxWebExtensionManager.closePopup()
            RufoxNotificationHub.updateMediaNotification(applicationContext, MediaPlaybackState(), null)
            RufoxNotificationHub.updatePrivateTabsNotification(applicationContext, 0)
            if (::tabController.isInitialized) {
                tabController.releaseAll()
            }
        }
        super.onDestroy()
    }

    private fun applyFullscreenAndPipState(
        inFullscreen: Boolean,
        media: MediaPlaybackState,
        pipActive: Boolean,
        pipAllowed: Boolean
    ) {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        if (!pipActive) {
            if (inFullscreen) {
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                }
            }
        }

        if (!pipActive) {
            requestedOrientation = when {
                !inFullscreen -> ActivityInfo.SCREEN_ORIENTATION_USER
                media.isPortraitVideo == true -> ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
                else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }

        if (inFullscreen && media.isPlaying) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        if (::tabController.isInitialized) {
            tabController.setPipKeepActive(pipAllowed && (pipActive || (inFullscreen && media.isPlaying)))
        }

        if (packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            val autoEnter = pipAllowed && inFullscreen && media.isPlaying
            runCatching {
                setPictureInPictureParams(buildPipParams(media, autoEnter = autoEnter))
            }
        }
    }

    private fun buildPipParams(media: MediaPlaybackState, autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        if (media.videoWidth > 0L && media.videoHeight > 0L) {
            builder.setAspectRatio(computeSafePipRatio(media.videoWidth, media.videoHeight))
        }
        val togglePi = PendingIntent.getBroadcast(
            this,
            RufoxNotificationHub.ID_MEDIA + 11,
            Intent(this, RufoxNotificationReceiver::class.java).apply {
                action = RufoxNotificationHub.ACTION_MEDIA_TOGGLE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val iconRes = if (media.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
        val label = if (media.isPlaying) "Пауза" else "Воспроизвести"
        builder.setActions(
            listOf(
                RemoteAction(
                    Icon.createWithResource(this, iconRes),
                    label,
                    label,
                    togglePi
                )
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun computeSafePipRatio(width: Long, height: Long): Rational {
        if (width <= 0L || height <= 0L) return Rational(16, 9)
        val ratio = width.toDouble() / height.toDouble()
        return when {
            ratio < 0.45 -> Rational(9, 20)
            ratio > 2.35 -> Rational(21, 9)
            else -> Rational(width.coerceAtMost(10_000L).toInt(), height.coerceAtMost(10_000L).toInt())
        }
    }

    private fun buildSafeExternalAppIntent(req: ExternalAppRequest): Intent? {
        return runCatching {
            val base = if (req.scheme == "intent") {
                Intent.parseUri(req.uri, Intent.URI_INTENT_SCHEME).apply {
                    component = null
                    selector = null
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(req.uri)).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            }
            base.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            base
        }.getOrNull()
    }

    private fun resolveExternalAppLabel(req: ExternalAppRequest): String? {
        val intent = buildSafeExternalAppIntent(req) ?: return null
        return runCatching {
            val info = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) ?: return null
            if (info.activityInfo?.packageName == packageName) return null
            info.loadLabel(packageManager)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun launchExternalApp(req: ExternalAppRequest): Boolean {
        val intent = buildSafeExternalAppIntent(req) ?: return false
        return runCatching {
            startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun sanitizePdfBaseName(rawTitle: String?): String {
        val clean = rawTitle.orEmpty()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), " ")
            .trim()
            .take(64)
        return clean.ifEmpty { "rufox-page-${System.currentTimeMillis()}" }
    }

    private fun saveCurrentPageAsPdf() {
        val activeTab = tabController.state.value.activeTab
        val baseName = sanitizePdfBaseName(activeTab?.title)
        val fileName = "$baseName.pdf"
        tabController.saveActivePageAsPdf { pdfStream ->
            if (pdfStream == null) {
                runOnUiThread {
                    pendingActivityNotice = "Не удалось сформировать PDF страницы" to true
                }
                return@saveActivePageAsPdf
            }
            lifecycleScope.launch(Dispatchers.IO) {
                val savedResult = writePdfToDownloads(fileName, pdfStream)
                withContext(Dispatchers.Main) {
                    if (savedResult != null) {
                        val (uriStr, totalBytes) = savedResult
                        val item = RufoxDownloadItem(
                            id = UUID.randomUUID().toString(),
                            fileName = fileName,
                            url = activeTab?.url.orEmpty(),
                            mimeType = "application/pdf",
                            totalBytes = totalBytes,
                            downloadedBytes = totalBytes,
                            status = DownloadStatus.COMPLETED,
                            contentUri = uriStr,
                            createdAt = System.currentTimeMillis(),
                            supportsResume = false
                        )
                        lifecycleScope.launch { repository.upsertDownload(item) }
                        pendingDownloadNotice = item
                    } else {
                        pendingActivityNotice = "Не удалось сохранить PDF в Загрузки" to true
                    }
                }
            }
        }
    }

    private fun writePdfToDownloads(fileName: String, stream: InputStream): Pair<String, Long>? {
        return stream.use { input ->
            val resolver = applicationContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return null
            var total = 0L
            val ok = runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        total += n
                    }
                    out.flush()
                    total > 0L
                } ?: false
            }.getOrDefault(false)
            if (!ok) {
                runCatching { resolver.delete(uri, null, null) }
                return null
            }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            runCatching { resolver.update(uri, done, null, null) }
            uri.toString() to total
        }
    }

    private fun printCurrentPage() {
        val activeTab = tabController.state.value.activeTab
        val jobName = sanitizePdfBaseName(activeTab?.title)
        tabController.saveActivePageAsPdf { pdfStream ->
            if (pdfStream == null) {
                runOnUiThread {
                    pendingActivityNotice = "Не удалось подготовить страницу к печати" to true
                }
                return@saveActivePageAsPdf
            }
            lifecycleScope.launch(Dispatchers.IO) {
                val tempFile = runCatching {
                    val file = File(cacheDir, "print_${System.currentTimeMillis()}.pdf")
                    pdfStream.use { input ->
                        FileOutputStream(file).use { out -> input.copyTo(out) }
                    }
                    file.takeIf { it.length() > 0L }
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (tempFile == null) {
                        pendingActivityNotice = "Не удалось подготовить страницу к печати" to true
                        return@withContext
                    }
                    val pm = getSystemService(PRINT_SERVICE) as? PrintManager
                    if (pm == null) {
                        tempFile.delete()
                        pendingActivityNotice = "Сервис печати недоступен" to true
                        return@withContext
                    }
                    runCatching {
                        pm.print(
                            jobName,
                            RufoxPdfPrintAdapter(tempFile, "$jobName.pdf"),
                            PrintAttributes.Builder().build()
                        )
                    }.onFailure {
                        tempFile.delete()
                        pendingActivityNotice = "Не удалось открыть печать" to true
                    }
                }
            }
        }
    }

    private fun performExitClear(runtime: org.mozilla.geckoview.GeckoRuntime, finishApp: Boolean) {
        val cfg = currentSettings.exitClear
        if (cfg.clearOpenTabs) {
            tabController.closeAllTabsForExit()
        }
        lifecycleScope.launch {
            if (cfg.clearHistory) {
                repository.clearHistorySince(0L)
            }
            if (cfg.clearDownloadsList) {
                repository.clearAllDownloadsList()
            }
            RufoxGeckoRuntime.clearDataForExit(
                runtime = runtime,
                clearCookiesAndSiteData = cfg.clearCookiesAndSiteData,
                clearCache = cfg.clearCache
            ) {
                runOnUiThread {
                    if (finishApp) {
                        RufoxNotificationHub.updatePrivateTabsNotification(applicationContext, 0)
                        RufoxMediaPlaybackService.sync(applicationContext, MediaPlaybackState())
                        finishAndRemoveTask()
                    } else {
                        pendingActivityNotice = "Выбранные данные очищены" to false
                    }
                }
            }
        }
    }

    private fun installMinistryRootCaInAndroid() {
        val der = RufoxMinistryCertVerifier.loadRootCaDer(applicationContext) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lifecycleScope.launch(Dispatchers.IO) {
                val saved = exportRootCaToDownloads(der)
                withContext(Dispatchers.Main) {
                    if (saved) {
                        Toast.makeText(
                            this@MainActivity,
                            "Файл russian_trusted_root_ca.cer сохранён в Загрузки. Откройте: Установить сертификат → Сертификат ЦС",
                            Toast.LENGTH_LONG
                        ).show()
                        val opened = runCatching {
                            startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                            true
                        }.getOrDefault(false)
                        if (!opened) {
                            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        }
                    } else {
                        pendingActivityNotice = "Не удалось сохранить сертификат в Загрузки" to true
                    }
                }
            }
            return
        }
        runCatching {
            val intent = KeyChain.createInstallIntent().apply {
                putExtra(KeyChain.EXTRA_CERTIFICATE, der)
                putExtra(KeyChain.EXTRA_NAME, "Russian Trusted Root CA")
            }
            startActivity(intent)
        }
    }

    private fun exportRootCaToDownloads(der: ByteArray): Boolean {
        val resolver = applicationContext.contentResolver
        val fileName = "russian_trusted_root_ca.cer"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/x-x509-ca-cert")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = runCatching {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return false
        val written = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(der)
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)
        if (!written) {
            runCatching { resolver.delete(uri, null, null) }
            return false
        }
        val done = ContentValues().apply {
            put(MediaStore.Downloads.IS_PENDING, 0)
        }
        runCatching { resolver.update(uri, done, null, null) }
        return true
    }

    private fun requestPostNotificationsIfNeeded(force: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (RufoxNotificationHub.hasNotificationPermission(applicationContext)) return
        if (!force && notifPermissionRequested) return
        if (notifPermissionRequested && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            if (force) {
                Toast.makeText(
                    this,
                    "Включите уведомления для Rufox в настройках Android",
                    Toast.LENGTH_LONG
                ).show()
                RufoxNotificationHub.openSystemNotificationSettings(this)
            }
            return
        }
        notifPermissionRequested = true
        requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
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
            RufoxNotificationHub.ACTION_SITE_NOTIF_CLICK -> {
                val notifId = intent.getIntExtra(RufoxNotificationHub.EXTRA_NOTIF_ID, -1)
                val actionName = intent.getStringExtra(RufoxNotificationHub.EXTRA_NOTIF_ACTION)
                val extraOrigin = intent.getStringExtra(RufoxNotificationHub.EXTRA_NOTIF_ORIGIN)
                val resolvedOrigin = if (notifId > 0) {
                    RufoxNotificationHub.handleWebNotificationClick(applicationContext, notifId, actionName)
                } else {
                    null
                }
                if (::tabController.isInitialized) {
                    tabController.selectTabByNotificationOrigin(resolvedOrigin ?: extraOrigin)
                }
                launchAction = ACTION_OPEN_BROWSER
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.dataString
                if (!uri.isNullOrBlank() &&
                    RufoxUrlResolver.isSafeNavigableUrl(uri) &&
                    !uri.startsWith("about:", ignoreCase = true)
                ) {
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

private class RufoxPdfPrintAdapter(
    private val pdfFile: File,
    private val documentName: String
) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(documentName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled()
            return
        }
        runCatching {
            FileInputStream(pdfFile).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onWriteCancelled()
                            return
                        }
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                    }
                    output.flush()
                }
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        }.onFailure { err ->
            callback.onWriteFailed(err.localizedMessage)
        }
    }

    override fun onFinish() {
        runCatching { pdfFile.delete() }
    }
}
