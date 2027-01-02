package org.rufox.next

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.provider.OpenableColumns
import android.view.inputmethod.InputMethodManager
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoRuntime
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxBookmarkEditorOverlay
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxFloatingMenuOverlay
import org.rufox.next.core.design.RufoxFloatingMenuRow
import org.rufox.next.core.design.RufoxFloatingNotice
import org.rufox.next.core.design.RufoxFloatingNoticeBanner
import org.rufox.next.core.design.RufoxGlassDialog
import org.rufox.next.core.design.RufoxGlassDialogOverlay
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxNewTabGlassPopover
import org.rufox.next.core.design.RufoxNoticeTone
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.design.RufoxTabThumbnailCache
import org.rufox.next.core.design.RufoxTheme
import org.rufox.next.core.design.rememberDisplayCornerShape
import org.rufox.next.core.gecko.ActiveExtensionPopup
import org.rufox.next.core.gecko.BrowserEngineState
import org.rufox.next.core.gecko.PendingDownloadRequest
import org.rufox.next.core.gecko.RufoxAppLinkResolver
import org.rufox.next.core.gecko.RufoxCookieBridge
import org.rufox.next.core.gecko.RufoxEdgeGestureGuard
import org.rufox.next.core.gecko.RufoxGeckoCaptureHandle
import org.rufox.next.core.gecko.RufoxGeckoPrefsBridge
import org.rufox.next.core.gecko.RufoxGeckoRuntime
import org.rufox.next.core.gecko.RufoxSiteCleaner
import org.rufox.next.core.gecko.RufoxTabController
import org.rufox.next.core.gecko.RufoxWebExtensionManager
import org.rufox.next.core.model.BackupExportSelection
import org.rufox.next.core.model.ContextMenuData
import org.rufox.next.core.model.DomainCookieGroup
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.ExportedGeckoPref
import org.rufox.next.core.model.ExtensionMetaRecord
import org.rufox.next.core.model.ExternalAppRequest
import org.rufox.next.core.model.GeckoPrefState
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeFolderLogic
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.ImportPreviewStats
import org.rufox.next.core.model.InstalledExtensionInfo
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.OpenLinksInAppsMode
import org.rufox.next.core.model.PageTranslationState
import org.rufox.next.core.model.PendingExtensionInstallPrompt
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxContainerSpec
import org.rufox.next.core.model.RufoxCookieItem
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxDownloadItem
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxTranslationLanguages
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.SearchEngineConfig
import org.rufox.next.core.model.SnippetTranslationState
import org.rufox.next.core.model.StartupDestination
import org.rufox.next.core.model.TabHistoryEntry
import org.rufox.next.core.model.TabHistoryNavigationLogic
import org.rufox.next.core.model.TabPartitionLogic
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.TrackingProtectionLevel
import org.rufox.next.core.model.TranslationPhase
import org.rufox.next.core.model.TranslatorProvider
import org.rufox.next.core.model.WebPromptRequest
import org.rufox.next.core.storage.RufoxBackupCrypto
import org.rufox.next.core.storage.RufoxBookmarkHtmlCodec
import org.rufox.next.core.storage.RufoxCookieFile
import org.rufox.next.core.storage.RufoxCookieTransfer
import org.rufox.next.core.storage.RufoxDownloadManager
import org.rufox.next.core.storage.RufoxPreferencesRepository
import org.rufox.next.core.storage.RufoxWrongPasswordException
import org.rufox.next.core.storage.StoredBrowserData
import org.rufox.next.feature.browser.BrowserScreen
import org.rufox.next.feature.browser.RufoxContextMenuSheet
import org.rufox.next.feature.browser.RufoxExtensionPopupOverlay
import org.rufox.next.feature.browser.RufoxMenuBottomSheet
import org.rufox.next.feature.browser.RufoxSelectionTranslateSheet
import org.rufox.next.feature.browser.RufoxSiteInfoSheet
import org.rufox.next.feature.browser.RufoxTranslateSheet
import org.rufox.next.feature.home.HomeScreen
import org.rufox.next.feature.settings.AboutConfigScreen
import org.rufox.next.feature.settings.AboutScreen
import org.rufox.next.feature.settings.AppearanceSectionScreen
import org.rufox.next.feature.settings.BackupScreen
import org.rufox.next.feature.settings.BookmarksScreen
import org.rufox.next.feature.settings.ContainersScreen
import org.rufox.next.feature.settings.CookiesScreen
import org.rufox.next.feature.settings.DataSectionScreen
import org.rufox.next.feature.settings.DnsSettingsScreen
import org.rufox.next.feature.settings.DownloadsScreen
import org.rufox.next.feature.settings.DownloadsSettingsScreen
import org.rufox.next.feature.settings.ExitClearScreen
import org.rufox.next.feature.settings.ExtensionDetailScreen
import org.rufox.next.feature.settings.ExtensionsScreen
import org.rufox.next.feature.settings.HistoryScreen
import org.rufox.next.feature.settings.MinistryCertScreen
import org.rufox.next.feature.settings.PrivacySectionScreen
import org.rufox.next.feature.settings.SearchSettingsScreen
import org.rufox.next.feature.settings.SettingsDestination
import org.rufox.next.feature.settings.SettingsHubScreen
import org.rufox.next.feature.settings.SitePermissionsScreen
import org.rufox.next.feature.settings.ThemeAndSitesScreen
import org.rufox.next.feature.settings.TrackingProtectionScreen
import org.rufox.next.feature.settings.TranslatorSettingsScreen
import org.rufox.next.feature.tabs.RufoxTabGroupDialog
import org.rufox.next.feature.tabs.RufoxUndoClosedTabBanner
import org.rufox.next.feature.tabs.TabsScreen
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject

private sealed interface AppRoute {
    data object Home : AppRoute
    data object Browser : AppRoute
    data object Tabs : AppRoute
    data class Settings(val destination: SettingsDestination) : AppRoute
}

private data class RouteEntry(
    val id: Long,
    val route: AppRoute
)

@Composable
fun RufoxAppRoot(
    runtime: GeckoRuntime,
    stored: StoredBrowserData,
    engineState: BrowserEngineState,
    repository: RufoxPreferencesRepository,
    downloadManager: RufoxDownloadManager,
    tabController: RufoxTabController,
    siteCleaner: RufoxSiteCleaner,
    activeExtensionPopup: ActiveExtensionPopup?,
    externalTranslation: PageTranslationState? = null,
    settledImeBottomPx: Int = 0,
    surfaceColorArgb: Int = 0xFF15141A.toInt(),
    isInPipMode: Boolean = false,
    pendingExternalUrl: String?,
    launchAction: String?,
    contextMenuData: ContextMenuData?,
    extensionPrompt: PendingExtensionInstallPrompt?,
    pendingExtensionError: String?,
    pendingDownload: PendingDownloadRequest?,
    pendingWebPrompt: WebPromptRequest?,
    pendingExtensionOptionsUrl: String?,
    pendingActivityNotice: Pair<String, Boolean>? = null,
    pendingExternalAppRequest: ExternalAppRequest? = null,
    pendingDownloadNotice: RufoxDownloadItem? = null,
    extensionsRevision: Int,
    popupRouteRequest: Int,
    onClearExternalUrl: () -> Unit,
    onClearLaunchAction: () -> Unit,
    onClearContextMenu: () -> Unit,
    onClearExtensionPrompt: () -> Unit,
    onClearExtensionError: () -> Unit,
    onClearPendingDownload: (closeStream: Boolean) -> Unit,
    onClearWebPrompt: () -> Unit,
    onClearExtensionOptionsUrl: () -> Unit,
    onClearActivityNotice: () -> Unit = {},
    onClearExternalAppRequest: () -> Unit = {},
    onClearDownloadNotice: () -> Unit = {},
    onLaunchExternalApp: (ExternalAppRequest) -> Boolean = { false },
    onSavePageAsPdf: () -> Unit = {},
    onPrintPage: () -> Unit = {},
    onRunExitClear: (finishApp: Boolean) -> Unit = {},
    onOpenSystemNotifications: () -> Unit,
    onInstallMinistryRootCa: () -> Unit = {},
    onUpdateSecureScreen: (Boolean) -> Unit,
    onUpdateSystemBars: (lightStatusBar: Boolean, lightNavBar: Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var nextRouteId by remember { mutableLongStateOf(1L) }
    val backStack = remember { mutableStateListOf(RouteEntry(0L, AppRoute.Home)) }
    val currentEntry = backStack.last()
    val currentRoute = currentEntry.route
    val scrollStates = remember { mutableMapOf<SettingsDestination, LazyListState>() }

    val slideFractionState = remember { mutableFloatStateOf(0f) }
    val slideDirectionState = remember { mutableFloatStateOf(1f) }
    val predictiveParallaxState = remember { mutableStateOf(false) }
    var routeAnimJob by remember { mutableStateOf<Job?>(null) }
    var pendingPopEntryId by remember { mutableStateOf<Long?>(null) }
    val displayCornerShape = rememberDisplayCornerShape()

    var restoredRouteApplied by remember { mutableStateOf(false) }
    var browserShownOnce by remember { mutableStateOf(false) }
    var homeIsPrivate by remember { mutableStateOf(false) }
    var homeContainerId by remember { mutableStateOf<String?>(null) }
    var activeTabsPage by remember { mutableStateOf(TabsPage.NORMAL) }
    var menuOpen by remember { mutableStateOf(false) }
    var activeGroupMenuOpen by remember { mutableStateOf(false) }
    var addressEditorOpen by remember { mutableStateOf(false) }
    var addressEditorInitialText by remember { mutableStateOf("") }
    var pendingAddressGroupId by remember { mutableStateOf<String?>(null) }
    var pendingHomeGroupId by remember { mutableStateOf<String?>(null) }
    var siteInfoOpen by remember { mutableStateOf(false) }
    var findBarOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findMatchText by remember { mutableStateOf("") }
    var containerPickerUrl by remember { mutableStateOf<String?>(null) }
    var historySheetForward by remember { mutableStateOf<Boolean?>(null) }
    var addressMenuFromBrowser by remember { mutableStateOf<Boolean?>(null) }
    var tabButtonMenuCanClose by remember { mutableStateOf<Boolean?>(null) }
    var translateSheetOpen by remember { mutableStateOf(false) }
    var dismissedTranslationBannerKey by remember { mutableStateOf<String?>(null) }
    var snippetTranslation by remember { mutableStateOf<SnippetTranslationState?>(null) }
    var snippetRequestToken by remember { mutableLongStateOf(0L) }

    var pendingExportSelection by remember { mutableStateOf(BackupExportSelection()) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    var pendingRawImportJson by remember { mutableStateOf<String?>(null) }
    var needsImportPassword by remember { mutableStateOf(false) }
    var parsedImportPayload by remember { mutableStateOf<RufoxBackupPayload?>(null) }
    var importPreviewStats by remember { mutableStateOf<ImportPreviewStats?>(null) }
    var floatingNotice by remember { mutableStateOf<RufoxFloatingNotice?>(null) }
    var nextNoticeId by remember { mutableLongStateOf(1L) }
    var editingBrowserBookmark by remember { mutableStateOf<RufoxBookmark?>(null) }
    var manualExternalAppRequest by remember { mutableStateOf<ExternalAppRequest?>(null) }
    var pendingPageActionConfirm by remember { mutableStateOf<String?>(null) }
    val browserToolbarVisiblePx = remember { mutableIntStateOf(0) }

    var cookieGroups by remember { mutableStateOf<List<DomainCookieGroup>>(emptyList()) }
    var cookiesLoading by remember { mutableStateOf(false) }
    var pendingCookieExportText by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var lockedCookieEnvelope by remember { mutableStateOf<JSONObject?>(null) }
    var lockedCookieWrongPassword by remember { mutableStateOf(false) }
    var pendingCookieImportList by remember { mutableStateOf<List<RufoxCookieItem>?>(null) }

    var geckoPrefs by remember { mutableStateOf<List<GeckoPrefState>>(emptyList()) }
    var telemetryClean by remember { mutableStateOf(true) }

    var installedExtensions by remember { mutableStateOf<List<InstalledExtensionInfo>>(emptyList()) }
    var selectedExtensionId by remember { mutableStateOf<String?>(null) }

    val activeTab = engineState.activeTab
    val activeEngine = stored.settings.search.activeEngine()
    val activeTranslationState: PageTranslationState? = remember(activeTab?.url, externalTranslation) {
        val tabUrl = activeTab?.url
        externalTranslation?.takeIf { !tabUrl.isNullOrBlank() && it.url == tabUrl }
    }
    LaunchedEffect(activeTranslationState?.phase, activeTab?.id, activeTab?.url) {
        if (activeTranslationState == null || activeTranslationState.phase == TranslationPhase.TRANSLATING) {
            dismissedTranslationBannerKey = null
        }
    }
    val visibleTranslationBanner = activeTranslationState?.takeIf {
        val key = "${activeTab?.id}:${activeTab?.url}"
        dismissedTranslationBannerKey != key
    }
    val isPageTranslated = activeTranslationState?.phase == TranslationPhase.TRANSLATED ||
        activeTranslationState?.phase == TranslationPhase.TRANSLATING
    val activeDownloads = remember(stored.downloads) {
        stored.downloads.filter { it.status == DownloadStatus.IN_PROGRESS }
    }
    val activeDownloadCount = activeDownloads.size
    val activeDownloadProgress = remember(activeDownloads) {
        val known = activeDownloads.filter { it.totalBytes > 0L }
        if (known.isEmpty()) {
            null
        } else {
            val done = known.sumOf { it.downloadedBytes }
            val total = known.sumOf { it.totalBytes }.coerceAtLeast(1L)
            (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
    }
    val effectivePrivate = when (currentRoute) {
        AppRoute.Browser -> activeTab?.isPrivate ?: homeIsPrivate
        AppRoute.Tabs -> activeTabsPage == TabsPage.INCOGNITO
        else -> homeIsPrivate
    }

    fun stateFor(dest: SettingsDestination): LazyListState {
        return scrollStates.getOrPut(dest) { LazyListState() }
    }

    fun finishPendingPopSync() {
        val popId = pendingPopEntryId ?: return
        routeAnimJob?.cancel()
        routeAnimJob = null
        Snapshot.withMutableSnapshot {
            if (backStack.size > 1 && backStack.lastOrNull()?.id == popId) {
                backStack.removeAt(backStack.lastIndex)
            }
            pendingPopEntryId = null
            slideFractionState.floatValue = 0f
            predictiveParallaxState.value = false
        }
    }

    fun resetToHome() {
        routeAnimJob?.cancel()
        routeAnimJob = null
        Snapshot.withMutableSnapshot {
            pendingPopEntryId = null
            slideFractionState.floatValue = 0f
            predictiveParallaxState.value = false
            val homeEntry = backStack.firstOrNull { it.route == AppRoute.Home } ?: RouteEntry(0L, AppRoute.Home)
            backStack.clear()
            backStack.add(homeEntry)
        }
    }

    fun navigate(route: AppRoute) {
        finishPendingPopSync()
        if (backStack.lastOrNull()?.route == route) return
        routeAnimJob?.cancel()
        routeAnimJob = null
        val entry = RouteEntry(nextRouteId++, route)
        if (route is AppRoute.Settings) {
            Snapshot.withMutableSnapshot {
                slideDirectionState.floatValue = 1f
                predictiveParallaxState.value = false
                slideFractionState.floatValue = 1f
                backStack.add(entry)
            }
            routeAnimJob = scope.launch {
                withFrameNanos { }
                withFrameNanos { }
                animate(
                    initialValue = 1f,
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = RufoxMotion.SETTINGS_PUSH_DURATION_MS,
                        easing = RufoxMotion.settingsPushEasing
                    )
                ) { value, _ ->
                    slideFractionState.floatValue = value
                }
                if (pendingPopEntryId == null) {
                    slideFractionState.floatValue = 0f
                }
            }
        } else {
            Snapshot.withMutableSnapshot {
                slideFractionState.floatValue = 0f
                predictiveParallaxState.value = false
                backStack.add(entry)
            }
        }
    }

    fun navigateBack(instant: Boolean = false): Boolean {
        finishPendingPopSync()
        if (backStack.size <= 1) return false
        val top = backStack.last()
        routeAnimJob?.cancel()
        routeAnimJob = null
        if (!instant && top.route is AppRoute.Settings) {
            val poppingId = top.id
            val start = slideFractionState.floatValue.coerceIn(0f, 1f)
            pendingPopEntryId = poppingId
            slideDirectionState.floatValue = 1f
            predictiveParallaxState.value = false
            val durMs = (RufoxMotion.SETTINGS_POP_DURATION_MS * (1f - start))
                .toInt()
                .coerceIn(80, RufoxMotion.SETTINGS_POP_DURATION_MS)
            routeAnimJob = scope.launch {
                animate(
                    initialValue = start,
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = durMs,
                        easing = RufoxMotion.settingsPopEasing
                    )
                ) { value, _ ->
                    slideFractionState.floatValue = value
                }
                Snapshot.withMutableSnapshot {
                    if (pendingPopEntryId == poppingId && backStack.lastOrNull()?.id == poppingId && backStack.size > 1) {
                        backStack.removeAt(backStack.lastIndex)
                    }
                    pendingPopEntryId = null
                    slideFractionState.floatValue = 0f
                    predictiveParallaxState.value = false
                }
            }
            return true
        }
        Snapshot.withMutableSnapshot {
            backStack.removeAt(backStack.lastIndex)
            slideFractionState.floatValue = 0f
            predictiveParallaxState.value = false
        }
        return true
    }

    fun refreshExtensions() {
        RufoxWebExtensionManager.syncInstalledList(runtime) {
            installedExtensions = RufoxWebExtensionManager.snapshotInstalledExtensions(
                stored.extensionMeta,
                engineState.activeTabId
            )
        }
    }

    fun refreshCookies() {
        cookiesLoading = true
        RufoxCookieBridge.listAllCookies(runtime, stored.containers.map { it.id }) { groups ->
            cookieGroups = groups
            cookiesLoading = false
        }
    }

    fun refreshGeckoPrefs() {
        RufoxGeckoPrefsBridge.loadCuratedPrefs { prefs, clean ->
            geckoPrefs = prefs
            telemetryClean = clean
        }
    }

    fun showNotice(
        message: String,
        tone: RufoxNoticeTone = RufoxNoticeTone.NEUTRAL,
        icon: ImageVector? = null,
        actionLabel: String? = null,
        durationMillis: Long = if (tone == RufoxNoticeTone.PROGRESS) 0L else 3200L,
        onAction: (() -> Unit)? = null
    ) {
        val now = System.currentTimeMillis()
        floatingNotice = RufoxFloatingNotice(
            id = nextNoticeId++,
            message = message,
            tone = tone,
            icon = icon,
            actionLabel = actionLabel,
            durationMillis = durationMillis,
            createdAtMillis = now,
            expiresAtMillis = if (durationMillis > 0L) now + durationMillis else 0L,
            onAction = onAction
        )
    }

    fun dismissNotice() {
        floatingNotice = null
    }

    fun deleteBookmarkWithUndo(target: RufoxBookmark) {
        scope.launch {
            repository.deleteBookmarkEntries(emptySet(), setOf(target.id))
            if (stored.settings.syncHomeWithBookmarks) {
                repository.updateHome(
                    transformFolders = { it },
                    transformShortcuts = { list -> list.filterNot { it.url == target.url } }
                )
            }
            showNotice(
                message = "Удалено из закладок",
                tone = RufoxNoticeTone.NEUTRAL,
                icon = Icons.Rounded.BookmarkBorder,
                actionLabel = "Вернуть",
                durationMillis = 4000L
            ) {
                scope.launch {
                    repository.updateBookmarks { list ->
                        if (list.any { it.id == target.id }) list else list + target
                    }
                    if (stored.settings.syncHomeWithBookmarks) {
                        repository.updateHome(
                            transformFolders = { it },
                            transformShortcuts = { list ->
                                if (list.none { it.url == target.url }) {
                                    val color = RufoxDefaults.groupPalette[list.size % RufoxDefaults.groupPalette.size]
                                    list + HomeShortcut(
                                        id = UUID.randomUUID().toString(),
                                        title = target.title,
                                        url = target.url,
                                        badgeText = target.title.trim().take(2).uppercase(),
                                        colorArgb = color
                                    )
                                } else {
                                    list
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    fun copyToClipboard(text: String, noticeLabel: String = "Ссылка скопирована") {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("URL", text)
        if (effectivePrivate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        cm.setPrimaryClip(clip)
        showNotice(
            message = noticeLabel,
            tone = RufoxNoticeTone.OK,
            icon = Icons.Rounded.ContentCopy,
            durationMillis = 2400L
        )
    }

    fun readBoundedUtf8Text(uri: Uri, maxBytes: Int = 10 * 1024 * 1024): String {
        val stream = context.contentResolver.openInputStream(uri) ?: error("Пустой файл")
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) error("Файл слишком большой (макс. ${maxBytes / (1024 * 1024)} МБ)")
                out.write(buf, 0, read)
            }
            out.toString(StandardCharsets.UTF_8.name())
        }
    }

    fun readClipboardText(): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun shareText(text: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Поделиться ссылкой"))
        }.onFailure {
            showNotice("Нет приложения для отправки", tone = RufoxNoticeTone.WARN)
        }
    }

    fun startSnippetTranslation(rawText: String, providerOverride: TranslatorProvider? = null) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        val baseConfig = stored.settings.translator
        val cfg = if (providerOverride != null) baseConfig.copy(provider = providerOverride) else baseConfig
        val targetCode = RufoxTranslationLanguages.effectiveTargetCode(cfg.targetLanguage)
        val token = ++snippetRequestToken
        snippetTranslation = SnippetTranslationState(
            originalText = trimmed,
            translatedText = "",
            provider = cfg.provider,
            targetLanguage = targetCode,
            isLoading = true
        )
        tabController.translateSnippet(cfg, trimmed) { result ->
            if (token == snippetRequestToken && snippetTranslation != null) {
                snippetTranslation = result
            }
        }
    }

    fun openUrlInContext(
        rawInput: String,
        isPrivate: Boolean,
        contextId: String?,
        allowExtensionUrl: Boolean = false,
        groupId: String? = null
    ) {
        val resolved = if (allowExtensionUrl && RufoxUrlResolver.isSafeExtensionPageUrl(rawInput)) {
            rawInput
        } else {
            RufoxUrlResolver.resolveInput(rawInput, activeEngine)
        }
        val effectiveContextId = when {
            isPrivate -> null
            allowExtensionUrl -> null
            contextId != null -> contextId
            else -> RufoxUrlResolver.findAutoContainerId(resolved, stored.containers)
        }
        val effectiveGroupId = if (groupId != null && effectiveContextId == (if (isPrivate) null else contextId)) {
            groupId
        } else {
            null
        }
        tabController.openNewTab(
            url = resolved,
            isPrivate = isPrivate,
            contextId = effectiveContextId,
            groupId = effectiveGroupId,
            desktopMode = stored.settings.sitePermissions.alwaysDesktopSite,
            select = true,
            allowExtensionUrl = allowExtensionUrl
        )
        navigate(AppRoute.Browser)
    }

    fun openUrlsBatch(urls: List<String>, isPrivate: Boolean) {
        urls.forEachIndexed { idx, raw ->
            val resolved = RufoxUrlResolver.resolveInput(raw, activeEngine)
            val ctxId = if (isPrivate) null else RufoxUrlResolver.findAutoContainerId(resolved, stored.containers)
            tabController.openNewTab(
                url = resolved,
                isPrivate = isPrivate,
                contextId = ctxId,
                desktopMode = stored.settings.sitePermissions.alwaysDesktopSite,
                select = idx == urls.lastIndex
            )
        }
        if (urls.isNotEmpty()) {
            navigate(AppRoute.Browser)
        }
    }

    LaunchedEffect(stored.isLoaded, engineState.activeTabId, launchAction, pendingExternalUrl) {
        if (!restoredRouteApplied && stored.isLoaded) {
            if (launchAction != null || pendingExternalUrl != null) {
                restoredRouteApplied = true
            } else if (stored.settings.startupDestination == StartupDestination.HOME || stored.savedSession.tabs.isEmpty()) {
                restoredRouteApplied = true
            } else if (engineState.activeTabId != null) {
                restoredRouteApplied = true
                if (backStack.lastOrNull()?.route != AppRoute.Browser) {
                    backStack.add(RouteEntry(nextRouteId++, AppRoute.Browser))
                }
            }
        }
    }

    LaunchedEffect(popupRouteRequest) {
        if (popupRouteRequest > 0) {
            navigate(AppRoute.Browser)
        }
    }

    LaunchedEffect(effectivePrivate, stored.settings.blockIncognitoScreenshots) {
        onUpdateSecureScreen(effectivePrivate && stored.settings.blockIncognitoScreenshots)
    }

    var hadPrivateTabs by remember { mutableStateOf(false) }
    val privateTabCount = remember(engineState.tabs) { engineState.tabs.count { it.isPrivate } }
    LaunchedEffect(privateTabCount) {
        if (privateTabCount > 0) {
            hadPrivateTabs = true
        } else if (hadPrivateTabs) {
            hadPrivateTabs = false
            if (activeTabsPage == TabsPage.INCOGNITO) {
                activeTabsPage = TabsPage.NORMAL
            }
            if (homeIsPrivate) {
                homeIsPrivate = false
                homeContainerId = null
            }
        }
    }

    LaunchedEffect(stored.isLoaded) {
        if (stored.isLoaded && stored.downloads.isNotEmpty()) {
            downloadManager.pruneMissingFiles(stored.downloads)
        }
    }

    LaunchedEffect(stored.isLoaded, stored.extensionMeta, extensionsRevision, engineState.activeTabId) {
        if (stored.isLoaded) {
            installedExtensions = RufoxWebExtensionManager.snapshotInstalledExtensions(
                stored.extensionMeta,
                engineState.activeTabId
            )
        }
    }

    LaunchedEffect(pendingExtensionError) {
        val err = pendingExtensionError
        if (!err.isNullOrBlank()) {
            showNotice(err, tone = RufoxNoticeTone.ERROR, durationMillis = 4200L)
            onClearExtensionError()
        }
    }

    LaunchedEffect(pendingActivityNotice) {
        val notice = pendingActivityNotice
        if (notice != null) {
            showNotice(
                message = notice.first,
                tone = if (notice.second) RufoxNoticeTone.ERROR else RufoxNoticeTone.OK,
                durationMillis = 4200L
            )
            onClearActivityNotice()
        }
    }

    LaunchedEffect(pendingDownloadNotice) {
        val item = pendingDownloadNotice
        if (item != null) {
            when (item.status) {
                DownloadStatus.COMPLETED -> showNotice(
                    message = "Загружено: ${item.fileName}",
                    tone = RufoxNoticeTone.OK,
                    icon = Icons.Rounded.Download,
                    actionLabel = "Открыть",
                    durationMillis = 4500L
                ) {
                    if (!downloadManager.openDownload(item)) {
                        showNotice("Не удалось открыть файл", tone = RufoxNoticeTone.WARN)
                    }
                }
                DownloadStatus.FAILED -> showNotice(
                    message = "Ошибка загрузки: ${item.fileName}",
                    tone = RufoxNoticeTone.ERROR,
                    icon = Icons.Rounded.Download,
                    durationMillis = 4500L
                )
                else -> Unit
            }
            onClearDownloadNotice()
        }
    }

    LaunchedEffect(pendingExtensionOptionsUrl) {
        val target = pendingExtensionOptionsUrl
        if (!target.isNullOrBlank()) {
            onClearExtensionOptionsUrl()
            openUrlInContext(target, isPrivate = false, contextId = null, allowExtensionUrl = true)
        }
    }

    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            AppRoute.Browser -> browserShownOnce = true
            AppRoute.Settings(SettingsDestination.EXTENSIONS),
            AppRoute.Settings(SettingsDestination.EXTENSION_DETAIL) -> refreshExtensions()
            AppRoute.Settings(SettingsDestination.COOKIES),
            AppRoute.Settings(SettingsDestination.BACKUP) -> refreshCookies()
            AppRoute.Settings(SettingsDestination.ABOUT_CONFIG) -> refreshGeckoPrefs()
            AppRoute.Settings(SettingsDestination.DOWNLOADS_LIST) -> {
                scope.launch { downloadManager.pruneMissingFiles(stored.downloads) }
            }
            else -> Unit
        }
    }

    LaunchedEffect(launchAction) {
        when (launchAction) {
            MainActivity.ACTION_NEW_TAB -> {
                restoredRouteApplied = true
                homeIsPrivate = false
                homeContainerId = null
                resetToHome()
                pendingAddressGroupId = null
                addressEditorInitialText = ""
                addressEditorOpen = true
                onClearLaunchAction()
            }
            MainActivity.ACTION_NEW_PRIVATE_TAB -> {
                restoredRouteApplied = true
                homeIsPrivate = true
                homeContainerId = null
                resetToHome()
                pendingAddressGroupId = null
                addressEditorInitialText = ""
                addressEditorOpen = true
                onClearLaunchAction()
            }
            MainActivity.ACTION_OPEN_DOWNLOADS -> {
                restoredRouteApplied = true
                navigate(AppRoute.Settings(SettingsDestination.DOWNLOADS_LIST))
                onClearLaunchAction()
            }
            MainActivity.ACTION_OPEN_BROWSER -> {
                restoredRouteApplied = true
                if (engineState.activeTabId != null) {
                    navigate(AppRoute.Browser)
                }
                onClearLaunchAction()
            }
        }
    }

    LaunchedEffect(pendingExternalUrl, stored.settings.askExternalLinkMode) {
        if (!pendingExternalUrl.isNullOrBlank() && !stored.settings.askExternalLinkMode) {
            openUrlInContext(pendingExternalUrl, isPrivate = false, contextId = null)
            onClearExternalUrl()
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val passwordCopy = pendingExportPassword
        val selectionCopy = pendingExportSelection
        pendingExportPassword = null
        if (uri != null) {
            showNotice("Сбор данных и шифрование…", tone = RufoxNoticeTone.PROGRESS)
            scope.launch {
                runCatching {
                    val exportedCookies: List<RufoxCookieItem> = if (selectionCopy.includeCookies) {
                        suspendCancellableCoroutine { cont ->
                            RufoxCookieBridge.listAllCookiesRaw(runtime, stored.containers.map { it.id }) { list ->
                                if (cont.isActive) cont.resume(list)
                            }
                        }
                    } else {
                        emptyList()
                    }
                    val exportedPrefs: List<ExportedGeckoPref> = if (selectionCopy.includeSettings) {
                        suspendCancellableCoroutine { cont ->
                            RufoxGeckoPrefsBridge.exportModifiedPrefs { list ->
                                if (cont.isActive) cont.resume(list)
                            }
                        }
                    } else {
                        emptyList()
                    }
                    val payload = RufoxBackupPayload(
                        exportedAtMillis = System.currentTimeMillis(),
                        settings = if (selectionCopy.includeSettings) stored.settings else null,
                        cookies = exportedCookies,
                        geckoPrefs = exportedPrefs,
                        containers = if (selectionCopy.includeContainers) stored.containers else emptyList(),
                        homeFolders = if (selectionCopy.includeHome) stored.homeFolders else emptyList(),
                        homeShortcuts = if (selectionCopy.includeHome) stored.homeShortcuts else emptyList(),
                        bookmarkFolders = if (selectionCopy.includeBookmarks) stored.bookmarkFolders else emptyList(),
                        bookmarks = if (selectionCopy.includeBookmarks) stored.bookmarks else emptyList(),
                        history = if (selectionCopy.includeHistory) stored.history else emptyList()
                    )
                    val outJson = withContext(Dispatchers.Default) {
                        RufoxBackupCrypto.exportToJson(payload, passwordCopy)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(outJson.toByteArray(StandardCharsets.UTF_8))
                        } ?: error("Не удалось записать файл")
                    }
                    val encLabel = if (passwordCopy.isNullOrEmpty()) "JSON" else "AES-256-GCM"
                    val msg = if (exportedCookies.isNotEmpty()) {
                        "Экспорт завершён ($encLabel · cookie: ${exportedCookies.size})"
                    } else {
                        "Экспорт завершён ($encLabel)"
                    }
                    showNotice(msg, tone = RufoxNoticeTone.OK)
                }.onFailure {
                    showNotice("Ошибка экспорта: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                }
            }
        }
    }

    val createCookieExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pending = pendingCookieExportText
        pendingCookieExportText = null
        if (uri != null && pending != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(pending.first.toByteArray(StandardCharsets.UTF_8))
                        } ?: error("Не удалось записать файл")
                    }
                    showNotice("Экспортировано cookie: ${pending.second}", tone = RufoxNoticeTone.OK)
                }.onFailure {
                    showNotice("Ошибка экспорта: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                }
            }
        }
    }

    val openCookieImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = withContext(Dispatchers.IO) { readBoundedUtf8Text(uri) }
                    withContext(Dispatchers.Default) { RufoxCookieTransfer.read(raw) }
                }.onSuccess { parsed ->
                    when (parsed) {
                        is RufoxCookieFile.Encrypted -> {
                            lockedCookieWrongPassword = false
                            lockedCookieEnvelope = parsed.envelope
                        }
                        is RufoxCookieFile.Plain -> {
                            if (parsed.cookies.isEmpty()) {
                                showNotice("В файле не найдено cookie", tone = RufoxNoticeTone.WARN)
                            } else {
                                pendingCookieImportList = parsed.cookies
                            }
                        }
                    }
                }.onFailure {
                    showNotice("Не удалось прочитать файл cookie: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = withContext(Dispatchers.IO) { readBoundedUtf8Text(uri) }
                    if (RufoxBackupCrypto.isEncryptedBackup(raw)) {
                        pendingRawImportJson = raw
                        needsImportPassword = true
                    } else {
                        val payload = withContext(Dispatchers.Default) {
                            RufoxBackupCrypto.importFromJson(raw, null)
                        }
                        parsedImportPayload = payload
                        importPreviewStats = RufoxBackupCrypto.computeImportPreview(
                            incoming = payload,
                            existingBookmarks = stored.bookmarks,
                            existingFolders = stored.homeFolders,
                            existingShortcuts = stored.homeShortcuts,
                            existingBookmarkFolders = stored.bookmarkFolders,
                            existingContainers = stored.containers,
                            existingHistory = stored.history
                        )
                        dismissNotice()
                    }
                }.onFailure {
                    showNotice("Ошибка чтения файла: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                }
            }
        }
    }

    val pickXpiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val tempFile = withContext(Dispatchers.IO) {
                        val file = File(context.cacheDir, "addon_${System.currentTimeMillis()}.xpi")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            file.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Не удалось прочитать файл")
                        file
                    }
                    showNotice("Установка расширения…", tone = RufoxNoticeTone.PROGRESS)
                    RufoxWebExtensionManager.installExtensionFromUri(
                        runtime = runtime,
                        uri = tempFile.toURI().toString(),
                        onSuccess = { ext ->
                            tempFile.delete()
                            scope.launch {
                                repository.recordExtensionMeta(
                                    ExtensionMetaRecord(
                                        id = ext.id,
                                        installSource = "Локальный файл .xpi",
                                        installedAtMillis = System.currentTimeMillis()
                                    )
                                )
                            }
                            showNotice("Установлено: ${ext.name}", tone = RufoxNoticeTone.OK)
                            refreshExtensions()
                        },
                        onError = { err ->
                            tempFile.delete()
                            showNotice(err, tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                        }
                    )
                }.onFailure {
                    showNotice("Ошибка файла: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                }
            }
        }
    }

    val exportBookmarksHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val html = withContext(Dispatchers.Default) {
                        RufoxBookmarkHtmlCodec.exportToHtml(stored.bookmarkFolders, stored.bookmarks)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(html.toByteArray(StandardCharsets.UTF_8))
                        } ?: error("Не удалось записать файл")
                    }
                    showNotice("Экспортировано закладок: ${stored.bookmarks.size}", tone = RufoxNoticeTone.OK)
                }.onFailure {
                    showNotice("Ошибка экспорта: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                }
            }
        }
    }

    val importBookmarksHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = withContext(Dispatchers.IO) { readBoundedUtf8Text(uri) }
                    val parsed = withContext(Dispatchers.Default) {
                        RufoxBookmarkHtmlCodec.importFromHtml(raw)
                    }
                    val (addedFolders, addedBookmarks) = repository.mergeImportedBookmarks(
                        importedFolders = parsed.folders,
                        importedBookmarks = parsed.bookmarks
                    )
                    showNotice("Импортировано: +$addedBookmarks закладок, +$addedFolders папок", tone = RufoxNoticeTone.OK)
                }.onFailure {
                    showNotice("Ошибка импорта: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                }
            }
        }
    }

    val pickDownloadFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val readablePath = RufoxDownloadManager.formatTreeUriToPath(treeUri)
            scope.launch {
                repository.updateSettings {
                    it.copy(
                        downloads = it.downloads.copy(
                            downloadFolderUri = treeUri.toString(),
                            downloadFolderPath = readablePath
                        )
                    )
                }
            }
        }
    }

    var activeFilePrompt by remember { mutableStateOf<WebPromptRequest.FilePicker?>(null) }

    fun copyPickedUriToCache(uri: Uri): String? {
        return runCatching {
            val dir = File(context.cacheDir, "prompt_uploads").apply { mkdirs() }
            var displayName: String? = null
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = cursor.getString(idx)
                }
            }
            val safeName = (displayName ?: "file_${System.currentTimeMillis()}")
                .replace('/', '_')
                .replace('\\', '_')
                .take(120)
            val batchDir = File(dir, System.currentTimeMillis().toString()).apply { mkdirs() }
            val target = File(batchDir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            Uri.fromFile(target).toString()
        }.getOrNull()
    }

    val webFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val prompt = activeFilePrompt
        activeFilePrompt = null
        onClearWebPrompt()
        if (prompt != null) {
            if (result.resultCode != Activity.RESULT_OK) {
                prompt.onResult(null)
            } else {
                val intentData = result.data
                val picked = buildList<Uri> {
                    val clip = intentData?.clipData
                    if (clip != null && clip.itemCount > 0) {
                        for (i in 0 until clip.itemCount) {
                            clip.getItemAt(i)?.uri?.let { add(it) }
                        }
                    } else {
                        intentData?.data?.let { add(it) }
                    }
                }
                if (picked.isEmpty()) {
                    prompt.onResult(null)
                } else {
                    scope.launch {
                        val copied = withContext(Dispatchers.IO) {
                            picked.map { u -> copyPickedUriToCache(u) ?: u.toString() }
                        }
                        prompt.onResult(copied)
                    }
                }
            }
        }
    }

    LaunchedEffect(pendingWebPrompt) {
        val fp = pendingWebPrompt as? WebPromptRequest.FilePicker
        if (fp != null && activeFilePrompt !== fp) {
            activeFilePrompt = fp
            val normalizedMimes = fp.mimeTypes
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "*/*" && it.contains('/') }
                .distinct()
            val pickIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = if (normalizedMimes.size == 1) normalizedMimes.first() else "*/*"
                if (normalizedMimes.size > 1) {
                    putExtra(Intent.EXTRA_MIME_TYPES, normalizedMimes.toTypedArray())
                }
                if (fp.allowMultiple) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
            runCatching {
                webFilePickerLauncher.launch(pickIntent)
            }.onFailure {
                val fallback = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    if (fp.allowMultiple) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                runCatching {
                    webFilePickerLauncher.launch(fallback)
                }.onFailure {
                    activeFilePrompt = null
                    onClearWebPrompt()
                    fp.onResult(null)
                }
            }
        }
    }

    val activeUndoAction = engineState.lastUndoAction
    LaunchedEffect(activeUndoAction?.id, activeUndoAction?.expiresAtMillis) {
        if (activeUndoAction != null) {
            val remainingMs = (activeUndoAction.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remainingMs > 0L) {
                delay(remainingMs)
            }
            tabController.pruneExpiredUndoActions()
        }
    }

    LaunchedEffect(currentRoute, engineState.activeTabId) {
        if (currentRoute != AppRoute.Browser) {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    LaunchedEffect(engineState.isInFullscreen, isInPipMode) {
        if (engineState.isInFullscreen || isInPipMode) {
            findBarOpen = false
            menuOpen = false
            activeGroupMenuOpen = false
            siteInfoOpen = false
            addressEditorOpen = false
            pendingAddressGroupId = null
            translateSheetOpen = false
            snippetTranslation = null
            historySheetForward = null
            addressMenuFromBrowser = null
            tabButtonMenuCanClose = null
        }
    }

    val hasBlockingOverlay = engineState.isInFullscreen || activeExtensionPopup != null ||
        addressEditorOpen || findBarOpen || activeGroupMenuOpen || menuOpen || siteInfoOpen ||
        translateSheetOpen || snippetTranslation != null || historySheetForward != null || addressMenuFromBrowser != null ||
        tabButtonMenuCanClose != null || contextMenuData != null || containerPickerUrl != null
    val canPredictiveBackSettings = !hasBlockingOverlay && currentRoute is AppRoute.Settings && backStack.size > 1

    PredictiveBackHandler(enabled = canPredictiveBackSettings) { backFlow ->
        finishPendingPopSync()
        routeAnimJob?.cancel()
        routeAnimJob = null
        var crossed = false
        val targetEntryId = backStack.lastOrNull()?.id
        RufoxEdgeGestureGuard.markBackGestureActive(true)
        predictiveParallaxState.value = true
        try {
            backFlow.collect { event ->
                RufoxEdgeGestureGuard.recordBackGestureEvent()
                slideDirectionState.floatValue = if (event.swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                val p = event.progress.coerceIn(0f, 1f)
                slideFractionState.floatValue = p
                if (!crossed && p >= 0.18f) {
                    crossed = true
                    RufoxHaptics.tap(view, stored.settings.hapticsEnabled)
                } else if (crossed && p < 0.10f) {
                    crossed = false
                }
            }
            val start = slideFractionState.floatValue.coerceIn(0f, 1f)
            val remainingMs = (RufoxMotion.SETTINGS_POP_DURATION_MS * (1f - start))
                .toInt()
                .coerceIn(80, RufoxMotion.SETTINGS_POP_DURATION_MS)
            animate(
                initialValue = start,
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = remainingMs,
                    easing = RufoxMotion.settingsPopEasing
                )
            ) { value, _ ->
                slideFractionState.floatValue = value
            }
            Snapshot.withMutableSnapshot {
                if (backStack.size > 1 && backStack.lastOrNull()?.id == targetEntryId) {
                    backStack.removeAt(backStack.lastIndex)
                }
                slideFractionState.floatValue = 0f
                predictiveParallaxState.value = false
            }
        } catch (_: CancellationException) {
            val start = slideFractionState.floatValue.coerceIn(0f, 1f)
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = tween(220, easing = RufoxMotion.settingsPushEasing)
            ) { value, _ ->
                slideFractionState.floatValue = value
            }
            predictiveParallaxState.value = false
        } finally {
            RufoxEdgeGestureGuard.markBackGestureActive(false)
        }
    }

    BackHandler(
        enabled = !canPredictiveBackSettings && (
            hasBlockingOverlay ||
                (currentRoute == AppRoute.Browser && activeTab != null) ||
                backStack.size > 1
            )
    ) {
        when {
            engineState.isInFullscreen -> tabController.exitFullScreen()
            activeExtensionPopup != null -> RufoxWebExtensionManager.closePopup()
            addressEditorOpen -> {
                pendingAddressGroupId = null
                addressEditorOpen = false
            }
            translateSheetOpen -> translateSheetOpen = false
            snippetTranslation != null -> snippetTranslation = null
            historySheetForward != null -> historySheetForward = null
            addressMenuFromBrowser != null -> addressMenuFromBrowser = null
            tabButtonMenuCanClose != null -> tabButtonMenuCanClose = null
            findBarOpen -> {
                findBarOpen = false
                findQuery = ""
                findMatchText = ""
                tabController.clearFindInPage()
            }
            activeGroupMenuOpen -> activeGroupMenuOpen = false
            menuOpen -> menuOpen = false
            siteInfoOpen -> siteInfoOpen = false
            contextMenuData != null -> onClearContextMenu()
            containerPickerUrl != null -> containerPickerUrl = null
            currentRoute == AppRoute.Browser && activeTab != null -> {
                if (!tabController.goBack()) {
                    val closing = activeTab
                    RufoxTabThumbnailCache.remove(closing.id)
                    val emptied = tabController.closeTab(closing.id)
                    val nextTab = tabController.state.value.activeTab
                    if (emptied) {
                        pendingHomeGroupId = null
                        homeIsPrivate = false
                        homeContainerId = null
                        if (closing.isPrivate) {
                            activeTabsPage = TabsPage.NORMAL
                        }
                        if (!(closing.isPrivate && nextTab != null)) {
                            resetToHome()
                        }
                    } else if (nextTab == null) {
                        pendingHomeGroupId = null
                        homeIsPrivate = false
                        homeContainerId = null
                        resetToHome()
                    }
                }
            }
            else -> navigateBack()
        }
    }

    RufoxTheme(
        themeMode = stored.settings.themeMode,
        isIncognito = effectivePrivate
    ) {
        val geckoCaptureHandle = remember { RufoxGeckoCaptureHandle() }
        val hasBrowserModalOverlay = !isInPipMode &&
            (menuOpen || siteInfoOpen || activeGroupMenuOpen || tabButtonMenuCanClose != null || contextMenuData != null || activeExtensionPopup != null || pendingDownload != null)

        val baseLightBars = !effectivePrivate && stored.settings.themeMode == ThemeMode.LIGHT
        val effectiveLightStatusBar = if (!baseLightBars) false else !hasBrowserModalOverlay
        val effectiveLightNavBar = baseLightBars
        LaunchedEffect(effectiveLightStatusBar, effectiveLightNavBar, stored.settings.themeMode, effectivePrivate) {
            onUpdateSystemBars(effectiveLightStatusBar, effectiveLightNavBar)
        }

        LaunchedEffect(isInPipMode) {
            if (isInPipMode) {
                menuOpen = false
                siteInfoOpen = false
                translateSheetOpen = false
                activeGroupMenuOpen = false
                addressEditorOpen = false
                editingBrowserBookmark = null
                pendingAddressGroupId = null
                onClearContextMenu()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            val shouldMountBrowser = activeTab != null &&
                (currentRoute == AppRoute.Browser || browserShownOnce || engineState.isInFullscreen)
            if (shouldMountBrowser && activeTab != null) {
                val browserRouteActive = currentRoute == AppRoute.Browser &&
                    !addressEditorOpen &&
                    !activeGroupMenuOpen &&
                    !menuOpen &&
                    !siteInfoOpen &&
                    !translateSheetOpen
                BrowserScreen(
                    activeTab = activeTab,
                    activeSession = tabController.getSession(activeTab.id),
                    sessionRevision = engineState.sessionRevision,
                    activeGroup = engineState.activeTabGroup,
                    activeGroupTabs = engineState.activeGroupTabs,
                    containers = stored.containers,
                    tabCount = engineState.normalTabCount,
                    privateTabCount = privateTabCount,
                    swipeEnabled = stored.settings.swipeToolbarToSwitchTabs,
                    canSwipePrevTab = engineState.canSwipePrevTab,
                    canSwipeNextTab = engineState.canSwipeNextTab,
                    collapseToolbarOnScroll = stored.settings.collapseToolbarOnScroll,
                    activeScrollYFlow = tabController.activeScrollY,
                    isActiveBrowserRoute = browserRouteActive,
                    settledImeBottomPx = settledImeBottomPx,
                    surfaceColorArgb = surfaceColorArgb,
                    activeDownloadCount = activeDownloadCount,
                    activeDownloadProgress = activeDownloadProgress,
                    hapticsEnabled = stored.settings.hapticsEnabled,
                    newTabMenuOpen = tabButtonMenuCanClose == false && currentRoute == AppRoute.Browser,
                    isFullscreen = engineState.isInFullscreen,
                    isInPipMode = isInPipMode,
                    captureHandle = geckoCaptureHandle,
                    translationState = visibleTranslationBanner,
                    findBarOpen = findBarOpen,
                    findQuery = findQuery,
                    findMatchText = findMatchText,
                    onFindQueryChange = { q ->
                        findQuery = q
                        tabController.findInPage(q, backwards = false) { cur, total ->
                            findMatchText = if (q.isBlank()) "" else "$cur/$total"
                        }
                    },
                    onFindNext = {
                        if (findQuery.isNotBlank()) {
                            tabController.findInPage(findQuery, backwards = false) { cur, total ->
                                findMatchText = "$cur/$total"
                            }
                        }
                    },
                    onFindPrev = {
                        if (findQuery.isNotBlank()) {
                            tabController.findInPage(findQuery, backwards = true) { cur, total ->
                                findMatchText = "$cur/$total"
                            }
                        }
                    },
                    onCloseFindBar = {
                        findBarOpen = false
                        findQuery = ""
                        findMatchText = ""
                        tabController.clearFindInPage()
                    },
                    onRestoreTranslation = { tabController.restoreActiveTabTranslation() },
                    onRetryTranslation = { tabController.translateActiveTabWith(stored.settings.translator) },
                    onOpenTranslateSheet = { translateSheetOpen = true },
                    onDismissTranslationBanner = {
                        when (activeTranslationState?.phase) {
                            TranslationPhase.TRANSLATING -> tabController.restoreActiveTabTranslation()
                            TranslationPhase.ERROR -> tabController.clearActiveTranslationError()
                            else -> dismissedTranslationBannerKey = "${activeTab.id}:${activeTab.url}"
                        }
                    },
                    onOpenNewTab = {
                        val curTabId = activeTab.id
                        geckoCaptureHandle.capturePixels { bmp ->
                            if (bmp != null) RufoxTabThumbnailCache.put(curTabId, bmp)
                        }
                        pendingHomeGroupId = null
                        homeIsPrivate = activeTab.isPrivate
                        homeContainerId = if (activeTab.isPrivate) null else activeTab.contextId
                        navigate(AppRoute.Home)
                    },
                    onLongPressNewTab = { tabButtonMenuCanClose = false },
                    onOpenTabs = {
                        val curTabId = activeTab.id
                        geckoCaptureHandle.capturePixels { bmp ->
                            if (bmp != null) RufoxTabThumbnailCache.put(curTabId, bmp)
                        }
                        pendingHomeGroupId = null
                        activeTabsPage = when {
                            activeTab.isPrivate -> TabsPage.INCOGNITO
                            activeTab.contextId != null -> TabsPage.CONTAINERS
                            else -> TabsPage.NORMAL
                        }
                        navigate(AppRoute.Tabs)
                    },
                    onLongPressTabs = { tabButtonMenuCanClose = true },
                    onOpenMenu = { menuOpen = true },
                    onOpenDownloads = { navigate(AppRoute.Settings(SettingsDestination.DOWNLOADS_LIST)) },
                    onSelectGroupTab = { tid ->
                        val curTabId = activeTab.id
                        if (curTabId != tid) {
                            geckoCaptureHandle.capturePixels { bmp ->
                                if (bmp != null) RufoxTabThumbnailCache.put(curTabId, bmp)
                            }
                        }
                        tabController.selectTab(tid)
                    },
                    onCloseGroupTab = { tid ->
                        RufoxTabThumbnailCache.remove(tid)
                        val closingTab = engineState.tabs.firstOrNull { it.id == tid }
                        val closingActive = tid == engineState.activeTabId
                        val emptied = tabController.closeTab(tid)
                        if (closingActive && emptied) {
                            pendingHomeGroupId = null
                            homeIsPrivate = false
                            homeContainerId = null
                            if (closingTab?.isPrivate == true && tabController.state.value.activeTab != null) {
                                activeTabsPage = TabsPage.NORMAL
                            } else {
                                resetToHome()
                            }
                        }
                    },
                    onAddTabToActiveGroup = {
                        val grp = engineState.activeTabGroup
                        if (grp != null) {
                            val curTabId = activeTab.id
                            geckoCaptureHandle.capturePixels { bmp ->
                                if (bmp != null) RufoxTabThumbnailCache.put(curTabId, bmp)
                            }
                            pendingHomeGroupId = grp.id
                            homeIsPrivate = grp.isPrivate
                            homeContainerId = if (grp.isPrivate) null else grp.contextId
                            navigate(AppRoute.Home)
                        }
                    },
                    onOpenActiveGroupMenu = {
                        val curTabId = activeTab.id
                        geckoCaptureHandle.capturePixels { bmp ->
                            if (bmp != null) RufoxTabThumbnailCache.put(curTabId, bmp)
                        }
                        activeGroupMenuOpen = true
                    },
                    onOpenAddressEdit = {
                        pendingAddressGroupId = null
                        addressEditorInitialText = activeTab.url.takeUnless { it == "about:blank" }.orEmpty()
                        addressEditorOpen = true
                    },
                    onLongPressAddressBar = {
                        if (!activeTab.url.isBlank() || !readClipboardText().isNullOrBlank()) {
                            addressMenuFromBrowser = true
                        }
                    },
                    onOpenSiteInfo = { siteInfoOpen = true },
                    onTranslateSelection = { selectedText ->
                        startSnippetTranslation(selectedText)
                    },
                    onVisibleToolbarHeightChanged = { px -> browserToolbarVisiblePx.intValue = px },
                    onSwipeTab = { delta -> tabController.swipeAdjacentTab(delta) }
                )
            }

            if (!engineState.isInFullscreen && !isInPipMode) {
            val renderOverlayRoute: @Composable (AppRoute) -> Unit = { route ->
                if (route == AppRoute.Browser) {
                    if (activeTab == null) {
                        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        when (route) {
                            AppRoute.Browser -> Unit

                            AppRoute.Home -> {
                                val homeActiveContainer = stored.containers.firstOrNull { !homeIsPrivate && it.id == homeContainerId }
                                val homeUndoVisible = engineState.lastUndoAction != null &&
                                    !engineState.isInFullscreen &&
                                    !isInPipMode &&
                                    !hasBlockingOverlay
                                HomeScreen(
                                    settings = stored.settings,
                                    folders = stored.homeFolders,
                                    shortcuts = stored.homeShortcuts,
                                    tabCount = engineState.normalTabCount,
                                    privateTabCount = privateTabCount,
                                    hasUndoBanner = homeUndoVisible,
                                    isPrivate = homeIsPrivate,
                                    activeContainer = homeActiveContainer,
                                    containers = stored.containers,
                                    onSelectHomeMode = { priv, cid ->
                                        pendingHomeGroupId = null
                                        homeIsPrivate = priv
                                        homeContainerId = if (priv) null else cid
                                    },
                                    onOpenUrl = { url ->
                                        val targetGroupId = pendingHomeGroupId
                                        pendingHomeGroupId = null
                                        if (targetGroupId != null) {
                                            val resolved = RufoxUrlResolver.resolveInput(url, activeEngine)
                                            val opened = tabController.openNewTabInGroup(targetGroupId, resolved)
                                            if (opened != null) {
                                                navigate(AppRoute.Browser)
                                            } else {
                                                openUrlInContext(url, homeIsPrivate, homeContainerId)
                                            }
                                        } else {
                                            openUrlInContext(url, homeIsPrivate, homeContainerId)
                                        }
                                    },
                                    onSelectSearchEngine = { engineId ->
                                        scope.launch {
                                            repository.updateSettings {
                                                it.copy(search = it.search.copy(defaultEngineId = engineId))
                                            }
                                        }
                                    },
                                    onOpenAddressInput = {
                                        pendingAddressGroupId = pendingHomeGroupId
                                        addressEditorInitialText = ""
                                        addressEditorOpen = true
                                    },
                                    onLongPressAddressBar = {
                                        if (!readClipboardText().isNullOrBlank()) {
                                            addressMenuFromBrowser = false
                                        }
                                    },
                                    onOpenTabs = {
                                        activeTabsPage = when {
                                            homeIsPrivate -> TabsPage.INCOGNITO
                                            homeContainerId != null -> TabsPage.CONTAINERS
                                            else -> TabsPage.NORMAL
                                        }
                                        navigate(AppRoute.Tabs)
                                    },
                                    onLongPressTabs = { tabButtonMenuCanClose = false },
                                    onOpenMenu = { menuOpen = true },
                                    onMoveShortcutToFolder = { scId, targetFolderId ->
                                        scope.launch {
                                            repository.updateHomeAtomic { foldersNow, shortcutsNow ->
                                                HomeFolderLogic.moveShortcut(
                                                    folders = foldersNow,
                                                    shortcuts = shortcutsNow,
                                                    shortcutId = scId,
                                                    targetFolderId = targetFolderId
                                                )
                                            }
                                        }
                                    },
                                    onDropShortcutFromFolder = { scId, targetFolderId, reorderTargetKey, insertAfter ->
                                        scope.launch {
                                            repository.updateHomeWithOrder { foldersNow, shortcutsNow, orderNow ->
                                                val (nextFolders, nextShortcuts) = HomeFolderLogic.moveShortcut(
                                                    folders = foldersNow,
                                                    shortcuts = shortcutsNow,
                                                    shortcutId = scId,
                                                    targetFolderId = targetFolderId
                                                )
                                                val nextOrder = if (targetFolderId == null && reorderTargetKey != null) {
                                                    HomeFolderLogic.reorderRootTile(
                                                        folders = nextFolders,
                                                        shortcuts = nextShortcuts,
                                                        savedOrder = orderNow,
                                                        draggedKey = HomeFolderLogic.siteKey(scId),
                                                        targetKey = reorderTargetKey,
                                                        insertAfter = insertAfter
                                                    )
                                                } else {
                                                    HomeFolderLogic.orderedRootKeys(nextFolders, nextShortcuts, orderNow)
                                                }
                                                Triple(nextFolders, nextShortcuts, nextOrder)
                                            }
                                        }
                                    },
                                    onCreateFolderFromShortcuts = { draggedId, targetId, chosenName ->
                                        if (draggedId != targetId) {
                                            val newFolderId = UUID.randomUUID().toString()
                                            scope.launch {
                                                repository.updateHomeWithOrder { foldersNow, shortcutsNow, orderNow ->
                                                    val baseOrder = HomeFolderLogic.orderedRootKeys(foldersNow, shortcutsNow, orderNow)
                                                    val (nextFolders, nextShortcuts) = HomeFolderLogic.createFolderFromShortcuts(
                                                        folders = foldersNow,
                                                        shortcuts = shortcutsNow,
                                                        draggedId = draggedId,
                                                        targetId = targetId,
                                                        chosenName = chosenName,
                                                        newFolderId = newFolderId
                                                    )
                                                    val targetKey = HomeFolderLogic.siteKey(targetId)
                                                    val folderKey = HomeFolderLogic.folderKey(newFolderId)
                                                    val replaced = baseOrder.map { if (it == targetKey) folderKey else it }
                                                    val nextOrder = HomeFolderLogic.orderedRootKeys(nextFolders, nextShortcuts, replaced)
                                                    Triple(nextFolders, nextShortcuts, nextOrder)
                                                }
                                            }
                                        }
                                    },
                                    onReorderShortcut = { draggedId, targetId, insertAfter ->
                                        scope.launch {
                                            repository.updateHome(
                                                transformFolders = { it },
                                                transformShortcuts = { list ->
                                                    HomeFolderLogic.reorderShortcut(list, draggedId, targetId, insertAfter)
                                                }
                                            )
                                        }
                                    },
                                    onReorderHomeTile = { draggedKey, targetKey, insertAfter ->
                                        scope.launch {
                                            repository.updateHomeWithOrder { foldersNow, shortcutsNow, orderNow ->
                                                val nextOrder = HomeFolderLogic.reorderRootTile(
                                                    folders = foldersNow,
                                                    shortcuts = shortcutsNow,
                                                    savedOrder = orderNow,
                                                    draggedKey = draggedKey,
                                                    targetKey = targetKey,
                                                    insertAfter = insertAfter
                                                )
                                                Triple(foldersNow, shortcutsNow, nextOrder)
                                            }
                                        }
                                    },
                                    onUpdateShortcut = { scId, title, rawUrl ->
                                        val resolved = RufoxUrlResolver.resolveInput(rawUrl, activeEngine)
                                        scope.launch {
                                            repository.updateHome(
                                                transformFolders = { it },
                                                transformShortcuts = { list ->
                                                    list.map {
                                                        if (it.id == scId) {
                                                            it.copy(
                                                                title = title,
                                                                url = resolved,
                                                                badgeText = title.trim().take(2).uppercase()
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    },
                                    onRemoveShortcut = { scId ->
                                        scope.launch {
                                            repository.updateHomeAtomic { foldersNow, shortcutsNow ->
                                                val sourceFid = shortcutsNow.firstOrNull { it.id == scId }?.folderId
                                                val nextShortcuts = shortcutsNow.filterNot { it.id == scId }
                                                val nextFolders = HomeFolderLogic.pruneDissolvedFolder(
                                                    folders = foldersNow,
                                                    shortcuts = nextShortcuts,
                                                    sourceFolderId = sourceFid
                                                )
                                                nextFolders to nextShortcuts
                                            }
                                        }
                                    },
                                    onRenameFolder = { folderId, newName ->
                                        scope.launch {
                                            repository.updateHome(
                                                transformFolders = { list ->
                                                    list.map { if (it.id == folderId) it.copy(name = newName) else it }
                                                },
                                                transformShortcuts = { it }
                                            )
                                        }
                                    },
                                    onRemoveFolder = { folderId ->
                                        scope.launch {
                                            repository.updateHome(
                                                transformFolders = { list -> list.filterNot { it.id == folderId } },
                                                transformShortcuts = { list ->
                                                    list.map { if (it.folderId == folderId) it.copy(folderId = null) else it }
                                                }
                                            )
                                        }
                                    },
                                    onAddShortcut = { title, rawUrl ->
                                        val resolved = RufoxUrlResolver.resolveInput(rawUrl, activeEngine)
                                        val badge = title.trim().take(2).uppercase()
                                        val color = RufoxDefaults.groupPalette[stored.homeShortcuts.size % RufoxDefaults.groupPalette.size]
                                        scope.launch {
                                            repository.updateHome(
                                                transformFolders = { it },
                                                transformShortcuts = { list ->
                                                    list + HomeShortcut(
                                                        id = UUID.randomUUID().toString(),
                                                        title = title,
                                                        url = resolved,
                                                        badgeText = badge,
                                                        colorArgb = color
                                                    )
                                                }
                                            )
                                        }
                                    },
                                    onAddFolder = { name ->
                                        scope.launch {
                                            repository.updateHome(
                                                transformFolders = { list -> list + HomeFolder(UUID.randomUUID().toString(), name) },
                                                transformShortcuts = { it }
                                            )
                                        }
                                    }
                                )
                            }

                            AppRoute.Tabs -> {
                                val tabsUndoVisible = engineState.lastUndoAction != null &&
                                    !engineState.isInFullscreen &&
                                    !isInPipMode &&
                                    !hasBlockingOverlay
                                TabsScreen(
                                    tabs = engineState.tabs,
                                    groups = engineState.groups,
                                    containers = stored.containers,
                                    activeTabId = engineState.activeTabId,
                                    activePage = activeTabsPage,
                                    hapticsEnabled = stored.settings.hapticsEnabled,
                                    hasUndoBanner = tabsUndoVisible,
                                    recentlyClosedTabs = engineState.recentlyClosedTabs,
                                    onSelectPage = { activeTabsPage = it },
                                    onSelectTab = { id ->
                                        pendingHomeGroupId = null
                                        val selected = engineState.tabs.firstOrNull { it.id == id }
                                        if (selected != null) {
                                            homeIsPrivate = selected.isPrivate
                                            homeContainerId = if (selected.isPrivate) null else selected.contextId
                                        }
                                        tabController.selectTab(id)
                                        navigate(AppRoute.Browser)
                                    },
                                    onCloseTab = { id ->
                                        RufoxTabThumbnailCache.remove(id)
                                        tabController.closeTab(id)
                                    },
                                    onCloseTabs = { ids ->
                                        ids.forEach { RufoxTabThumbnailCache.remove(it) }
                                        tabController.closeTabs(ids)
                                    },
                                    onCloseAllTabsOnPage = { page ->
                                        val unpinned = engineState.tabs.filter { t ->
                                            !t.isPinned && when (page) {
                                                TabsPage.NORMAL -> !t.isPrivate && t.contextId == null
                                                TabsPage.INCOGNITO -> t.isPrivate
                                                TabsPage.CONTAINERS -> !t.isPrivate && t.contextId != null
                                            }
                                        }
                                        unpinned.forEach { RufoxTabThumbnailCache.remove(it.id) }
                                        val closedAny = tabController.closeAllTabsOnPage(page)
                                        if (!closedAny) {
                                            showNotice("Закреплённые вкладки не закрываются массово", tone = RufoxNoticeTone.NEUTRAL, icon = Icons.Rounded.PushPin)
                                        }
                                    },
                                    onCreateTab = { isPriv, ctxId ->
                                        pendingHomeGroupId = null
                                        homeIsPrivate = isPriv
                                        homeContainerId = if (isPriv) null else ctxId
                                        navigate(AppRoute.Home)
                                    },
                                    onCreateTabInGroup = { gid ->
                                        val grp = engineState.groups.firstOrNull { it.id == gid }
                                        if (grp != null) {
                                            pendingHomeGroupId = grp.id
                                            homeIsPrivate = grp.isPrivate
                                            homeContainerId = if (grp.isPrivate) null else grp.contextId
                                            navigate(AppRoute.Home)
                                        }
                                    },
                                    onCreateGroupForTab = { tid -> tabController.createGroupForTab(tid) },
                                    onCreateGroupFromTabs = { dragId, targetId -> tabController.createGroupFromTabs(dragId, targetId) },
                                    onCreateGroupFromSelection = { ids -> tabController.createGroupFromSelection(ids) },
                                    onMoveTabToGroup = { tid, gid -> tabController.addTabToGroup(tid, gid) },
                                    onRemoveTabsFromGroup = { ids -> tabController.removeTabsFromGroup(ids) },
                                    onReorderTab = { dragId, targetId, after -> tabController.reorderTab(dragId, targetId, after) },
                                    onMoveGridItem = { dragId, dragIsGrp, targetId, targetIsGrp, after ->
                                        tabController.moveGridItem(dragId, dragIsGrp, targetId, targetIsGrp, after)
                                    },
                                    onMergeGroups = { sourceId, targetId -> tabController.mergeGroups(sourceId, targetId) },
                                    onRenameGroup = { gid, name -> tabController.renameGroup(gid, name) },
                                    onRecolorGroup = { gid, colorArgb -> tabController.recolorGroup(gid, colorArgb) },
                                    onUngroup = { gid -> tabController.ungroup(gid) },
                                    onDeleteGroup = { gid -> tabController.deleteGroupAndTabs(gid) },
                                    onRestoreRecentlyClosedTab = { snap ->
                                        pendingHomeGroupId = null
                                        tabController.restoreRecentlyClosedTab(snap, select = true)
                                        navigate(AppRoute.Browser)
                                    },
                                    onClearRecentlyClosedTabs = { tabController.clearRecentlyClosedTabs() },
                                    onTogglePinTab = { tid ->
                                        val pinned = tabController.togglePinTab(tid)
                                        showNotice(
                                            message = if (pinned) "Вкладка закреплена" else "Вкладка откреплена",
                                            tone = RufoxNoticeTone.OK,
                                            icon = Icons.Rounded.PushPin,
                                            durationMillis = 2200L
                                        )
                                    },
                                    onToggleTabMute = { tid ->
                                        val muted = tabController.toggleTabAudioMute(tid)
                                        showNotice(
                                            message = if (muted) "Звук вкладки выключен" else "Звук вкладки включён",
                                            tone = RufoxNoticeTone.NEUTRAL,
                                            icon = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                            durationMillis = 2000L
                                        )
                                    },
                                    onCopyTabUrl = { copyToClipboard(it) },
                                    onShareTabUrl = { shareText(it) }
                                )
                            }

                            is AppRoute.Settings -> {
                                val dest = route.destination
                                val listState = stateFor(dest)
                                when (dest) {
                                    SettingsDestination.HUB -> SettingsHubScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onNavigate = { target -> navigate(AppRoute.Settings(target)) },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.APPEARANCE_SECTION -> AppearanceSectionScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onNavigate = { target -> navigate(AppRoute.Settings(target)) },
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.PRIVACY_SECTION -> PrivacySectionScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onNavigate = { target -> navigate(AppRoute.Settings(target)) },
                                        onOpenSystemNotifications = onOpenSystemNotifications,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.DATA_SECTION -> DataSectionScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onNavigate = { target -> navigate(AppRoute.Settings(target)) },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.THEME_AND_SITES -> ThemeAndSitesScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.SEARCH -> SearchSettingsScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.TRANSLATOR -> TranslatorSettingsScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.MINISTRY -> MinistryCertScreen(
                                        config = stored.settings.ministryCert,
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onUpdateConfig = { cfg ->
                                            scope.launch { repository.updateSettings { it.copy(ministryCert = cfg) } }
                                        },
                                        onInstallSystemRootCa = onInstallMinistryRootCa,
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.SITE_PERMISSIONS -> SitePermissionsScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform ->
                                            val prevNotif = stored.settings.sitePermissions.notifications
                                            val nextSettings = transform(stored.settings)
                                            val nextNotif = nextSettings.sitePermissions.notifications
                                            scope.launch { repository.updateSettings(transform) }
                                            if (nextNotif != prevNotif) {
                                                tabController.syncGlobalNotificationPermission(nextNotif)
                                            }
                                        },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.TRACKING_PROTECTION -> TrackingProtectionScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.DNS -> DnsSettingsScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.EXIT_CLEAR -> ExitClearScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onRunClearNow = { onRunExitClear(false) },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.COOKIES -> {
                                        val fallbackDomains = remember(stored.history, engineState.tabs) {
                                            (engineState.tabs.map { it.url } + stored.history.map { it.url })
                                                .mapNotNull {
                                                    val h = RufoxUrlResolver.extractHost(it)
                                                    if (h.contains('.')) RufoxUrlResolver.baseDomain(h) else null
                                                }
                                                .distinct()
                                        }
                                        val keptSet = remember(stored.settings.keptCookieSites) {
                                            stored.settings.keptCookieSites.map { RufoxUrlResolver.baseDomain(it) }.toSet()
                                        }
                                        CookiesScreen(
                                            cookieGroups = cookieGroups,
                                            fallbackDomains = fallbackDomains,
                                            containers = stored.containers,
                                            cookieAutoDelete = stored.settings.cookieAutoDelete,
                                            keptSites = keptSet,
                                            isLoading = cookiesLoading,
                                            listState = listState,
                                            hapticsEnabled = stored.settings.hapticsEnabled,
                                            onToggleAutoDelete = { enabled ->
                                                scope.launch {
                                                    repository.updateSettings { it.copy(cookieAutoDelete = enabled) }
                                                }
                                            },
                                            onToggleKeepSite = { baseDomain, keep ->
                                                val norm = RufoxUrlResolver.baseDomain(baseDomain)
                                                siteCleaner.onSiteKeptChanged(norm, keep)
                                                scope.launch {
                                                    repository.updateSettings { cur ->
                                                        val next = if (keep) {
                                                            (cur.keptCookieSites + norm).distinct()
                                                        } else {
                                                            cur.keptCookieSites.filterNot { RufoxUrlResolver.baseDomain(it) == norm }
                                                        }
                                                        cur.copy(keptCookieSites = next)
                                                    }
                                                }
                                            },
                                            onRefresh = { refreshCookies() },
                                            onRemoveSingleCookie = { item ->
                                                RufoxCookieBridge.removeCookies(runtime, listOf(item)) {
                                                    showNotice("Удалена cookie: ${item.name}", tone = RufoxNoticeTone.OK)
                                                    refreshCookies()
                                                }
                                            },
                                            onClearSite = { baseDomain, everything ->
                                                RufoxCookieBridge.clearBaseDomain(runtime, baseDomain, everything) {
                                                    val msg = if (everything) {
                                                        "Cookie и данные сайта очищены: $baseDomain"
                                                    } else {
                                                        "Cookie очищены: $baseDomain"
                                                    }
                                                    showNotice(msg, tone = RufoxNoticeTone.OK)
                                                    refreshCookies()
                                                }
                                            },
                                            onClearAllCookies = {
                                                RufoxGeckoRuntime.clearAllCookies(runtime) {
                                                    showNotice("Все cookie и хранилища очищены", tone = RufoxNoticeTone.OK)
                                                    refreshCookies()
                                                }
                                            },
                                            onExportCookies = { cookies, pass ->
                                                scope.launch {
                                                    runCatching {
                                                        val text = withContext(Dispatchers.Default) {
                                                            if (pass.isNullOrEmpty()) {
                                                                RufoxCookieTransfer.toPlainJson(cookies)
                                                            } else {
                                                                RufoxCookieTransfer.encrypt(cookies, pass.toCharArray())
                                                            }
                                                        }
                                                        val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                                                        pendingCookieExportText = text to cookies.size
                                                        createCookieExportLauncher.launch("rufox-cookies-$date.json")
                                                    }.onFailure {
                                                        showNotice("Ошибка экспорта: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                                                    }
                                                }
                                            },
                                            onExportSiteCookies = { baseDomain, pass ->
                                                RufoxCookieBridge.listUnpartitionedSite(runtime, baseDomain) { siteCookies ->
                                                    if (siteCookies.isEmpty()) {
                                                        showNotice("Нет собственных cookie для $baseDomain", tone = RufoxNoticeTone.WARN)
                                                    } else {
                                                        scope.launch {
                                                            runCatching {
                                                                val text = withContext(Dispatchers.Default) {
                                                                    RufoxCookieTransfer.encrypt(siteCookies, pass.toCharArray())
                                                                }
                                                                val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                                                                pendingCookieExportText = text to siteCookies.size
                                                                createCookieExportLauncher.launch("rufox-site-cookies-$date.json")
                                                            }.onFailure {
                                                                showNotice("Ошибка экспорта: ${it.localizedMessage}", tone = RufoxNoticeTone.ERROR, durationMillis = 4500L)
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            onImportCookies = {
                                                openCookieImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                            },
                                            onBack = { navigateBack() }
                                        )
                                    }
                                    SettingsDestination.CONTAINERS -> ContainersScreen(
                                        containers = stored.containers,
                                        tabDetailsByContainer = TabPartitionLogic.containerDetails(engineState.tabs),
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onOpenNewTabInContainer = { container, rawInput ->
                                            openUrlInContext(rawInput, isPrivate = false, contextId = container.id)
                                        },
                                        onSaveContainer = { existingId, name, colorArgb, iconKey, autoDomains ->
                                            scope.launch {
                                                repository.updateContainers { list ->
                                                    if (existingId == null) {
                                                        val newId = "rufox-${UUID.randomUUID().toString().take(8)}"
                                                        (list + RufoxContainer(
                                                            id = newId,
                                                            name = name,
                                                            colorArgb = colorArgb,
                                                            iconKey = iconKey,
                                                            autoDomains = autoDomains
                                                        )).take(RufoxContainerSpec.MAX_CONTAINERS)
                                                    } else {
                                                        list.map { c ->
                                                            if (c.id == existingId) {
                                                                c.copy(
                                                                    name = name,
                                                                    colorArgb = colorArgb,
                                                                    iconKey = iconKey,
                                                                    autoDomains = autoDomains
                                                                )
                                                            } else {
                                                                c
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        onCloseContainerTabs = { cid ->
                                            tabController.closeTabsInContainer(cid)
                                        },
                                        onClearContainerData = { cid ->
                                            RufoxGeckoRuntime.clearContainerData(runtime, cid)
                                            showNotice("Данные контейнера очищены", tone = RufoxNoticeTone.OK)
                                        },
                                        onDeleteContainer = { cid ->
                                            tabController.closeTabsInContainer(cid)
                                            RufoxGeckoRuntime.clearContainerData(runtime, cid)
                                            if (homeContainerId == cid) homeContainerId = null
                                            scope.launch { repository.updateContainers { list -> list.filterNot { it.id == cid } } }
                                        },
                                        onRestoreDefaults = {
                                            scope.launch {
                                                repository.updateContainers { existing ->
                                                    val custom = existing.filterNot { RufoxContainerSpec.isBuiltIn(it.id) }
                                                    (RufoxDefaults.containers + custom).distinctBy { it.id }.take(RufoxContainerSpec.MAX_CONTAINERS)
                                                }
                                            }
                                        },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.DOWNLOADS_LIST -> DownloadsScreen(
                                        downloads = stored.downloads,
                                        downloadFolderPath = stored.settings.downloads.downloadFolderPath,
                                        deletePolicy = stored.settings.downloads.deletePolicy,
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onOpenDownload = { item ->
                                            if (!downloadManager.openDownload(item)) {
                                                showNotice("Файл удалён с устройства и убран из списка", tone = RufoxNoticeTone.WARN)
                                            }
                                        },
                                        onShareDownload = { item ->
                                            if (!downloadManager.shareDownload(item)) {
                                                showNotice("Файл удалён с устройства и убран из списка", tone = RufoxNoticeTone.WARN)
                                            }
                                        },
                                        onCopyUrl = { url -> copyToClipboard(url) },
                                        onPauseDownload = { id -> downloadManager.pauseDownload(id) },
                                        onResumeDownload = { item -> downloadManager.resumeDownload(item) },
                                        onRetryDownload = { item -> downloadManager.retryDownload(item) },
                                        onCancelDownload = { item -> downloadManager.cancelDownloadItem(item) },
                                        onDeleteDownloads = { items, deleteFiles ->
                                            downloadManager.deleteDownloads(items, deleteFiles)
                                        },
                                        onClearFinished = { deleteFiles -> downloadManager.clearFinishedDownloads(stored.downloads, deleteFiles) },
                                        onOpenDownloadSettings = { navigate(AppRoute.Settings(SettingsDestination.DOWNLOADS)) },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.DOWNLOADS -> DownloadsSettingsScreen(
                                        settings = stored.settings,
                                        listState = listState,
                                        onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                        onPickDownloadFolder = { pickDownloadFolderLauncher.launch(null) },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.BACKUP -> {
                                        val allLoadedCookies = remember(cookieGroups) { cookieGroups.flatMap { it.cookies } }
                                        val containerCookieTotal = remember(allLoadedCookies) {
                                            allLoadedCookies.count { RufoxContainerSpec.isValidContainerStoreId(it.storeId) }
                                        }
                                        BackupScreen(
                                            cookiesCount = allLoadedCookies.size,
                                            containerCookiesCount = containerCookieTotal,
                                            containersCount = stored.containers.size,
                                            homeFoldersCount = stored.homeFolders.size,
                                            homeShortcutsCount = stored.homeShortcuts.size,
                                            bookmarkFoldersCount = stored.bookmarkFolders.size,
                                            bookmarksCount = stored.bookmarks.size,
                                            historyCount = stored.history.size,
                                            listState = listState,
                                            hapticsEnabled = stored.settings.hapticsEnabled,
                                            previewStats = importPreviewStats,
                                            onRequestExport = { selection, password ->
                                                pendingExportSelection = selection
                                                pendingExportPassword = password
                                                val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                                                createBackupLauncher.launch("rufox-backup-$date.json")
                                            },
                                            onRequestPickImport = {
                                                openBackupLauncher.launch(arrayOf("application/json", "text/html", "text/plain", "*/*"))
                                            },
                                            onConfirmImport = { selection ->
                                                parsedImportPayload?.let { payload ->
                                                    val statsSnapshot = importPreviewStats
                                                    scope.launch {
                                                        repository.applyBackupImport(payload, selection)
                                                        if (selection.includeSettings && payload.geckoPrefs.isNotEmpty()) {
                                                            RufoxGeckoPrefsBridge.applyImportedPrefs(payload.geckoPrefs) {}
                                                        }
                                                        val writtenCookies = if (selection.includeCookies && payload.cookies.isNotEmpty()) {
                                                            suspendCancellableCoroutine { cont ->
                                                                RufoxCookieBridge.setCookies(runtime, payload.cookies) { count ->
                                                                    if (cont.isActive) cont.resume(count)
                                                                }
                                                            }
                                                        } else {
                                                            0
                                                        }
                                                        val newBm = statsSnapshot?.newBookmarks ?: 0
                                                        val newSc = statsSnapshot?.newShortcuts ?: 0
                                                        val parts = buildList<String> {
                                                            if (writtenCookies > 0) add("cookie: $writtenCookies")
                                                            if (selection.includeBookmarks && newBm > 0) add("закладок: $newBm")
                                                            if (selection.includeHome && newSc > 0) add("ярлыков: $newSc")
                                                            if (selection.includeContainers && payload.containers.isNotEmpty()) {
                                                                add("контейнеров: ${payload.containers.size}")
                                                            }
                                                            if (selection.includeSettings && (payload.settings != null || payload.geckoPrefs.isNotEmpty())) {
                                                                add("настройки")
                                                            }
                                                        }
                                                        val importMsg = if (parts.isNotEmpty()) {
                                                            "Импорт выполнен (${parts.joinToString(" · ")})"
                                                        } else {
                                                            "Импорт завершён (новых записей не найдено)"
                                                        }
                                                        showNotice(importMsg, tone = RufoxNoticeTone.OK)
                                                        parsedImportPayload = null
                                                        importPreviewStats = null
                                                        refreshCookies()
                                                    }
                                                }
                                            },
                                            onCancelImportPreview = {
                                                parsedImportPayload = null
                                                importPreviewStats = null
                                            },
                                            onBack = { navigateBack() }
                                        )
                                    }
                                    SettingsDestination.ABOUT_CONFIG -> AboutConfigScreen(
                                        prefs = geckoPrefs,
                                        telemetryClean = telemetryClean,
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onToggleBoolPref = { key, value ->
                                            RufoxGeckoPrefsBridge.setBoolPref(key, value) { refreshGeckoPrefs() }
                                        },
                                        onSelectIntPref = { key, value ->
                                            RufoxGeckoPrefsBridge.setIntPref(key, value) { refreshGeckoPrefs() }
                                        },
                                        onResetPref = { key ->
                                            RufoxGeckoPrefsBridge.resetPref(key) { refreshGeckoPrefs() }
                                        },
                                        onOpenFullAboutConfig = {
                                            openUrlInContext("about:config", isPrivate = false, contextId = null)
                                        },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.EXTENSIONS -> ExtensionsScreen(
                                        extensions = installedExtensions,
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onOpenAmoCatalog = {
                                            openUrlInContext("https://addons.mozilla.org/ru/android/", isPrivate = false, contextId = null)
                                        },
                                        onPickXpiFile = {
                                            pickXpiLauncher.launch(arrayOf("application/x-xpinstall", "application/zip", "*/*"))
                                        },
                                        onInstallFromUrl = { url ->
                                            showNotice("Загрузка и установка…", tone = RufoxNoticeTone.PROGRESS)
                                            RufoxWebExtensionManager.installExtensionFromUri(
                                                runtime = runtime,
                                                uri = url,
                                                onSuccess = { ext ->
                                                    val host = RufoxUrlResolver.extractHost(url).ifBlank { url }
                                                    scope.launch {
                                                        repository.recordExtensionMeta(
                                                            ExtensionMetaRecord(
                                                                id = ext.id,
                                                                installSource = host,
                                                                installedAtMillis = System.currentTimeMillis()
                                                            )
                                                        )
                                                    }
                                                    showNotice("Установлено: ${ext.name}", tone = RufoxNoticeTone.OK)
                                                    refreshExtensions()
                                                },
                                                onError = { err -> showNotice(err, tone = RufoxNoticeTone.ERROR, durationMillis = 4500L) }
                                            )
                                        },
                                        onOpenExtensionDetail = { extInfo ->
                                            selectedExtensionId = extInfo.id
                                            navigate(AppRoute.Settings(SettingsDestination.EXTENSION_DETAIL))
                                        },
                                        onToggleExtension = { extId, nextEnabled ->
                                            RufoxWebExtensionManager.setExtensionEnabledById(runtime, extId, nextEnabled) {
                                                refreshExtensions()
                                            }
                                        },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.EXTENSION_DETAIL -> {
                                        val selected = installedExtensions.firstOrNull { it.id == selectedExtensionId }
                                        if (selected != null) {
                                            ExtensionDetailScreen(
                                                extension = selected,
                                                listState = listState,
                                                hapticsEnabled = stored.settings.hapticsEnabled,
                                                onToggleEnabled = { next ->
                                                    RufoxWebExtensionManager.setExtensionEnabledById(runtime, selected.id, next) {
                                                        refreshExtensions()
                                                    }
                                                },
                                                onTogglePrivateBrowsing = { allowed ->
                                                    RufoxWebExtensionManager.setExtensionAllowedInPrivateBrowsing(runtime, selected.id, allowed) {
                                                        refreshExtensions()
                                                    }
                                                },
                                                onCheckUpdate = {
                                                    showNotice("Проверка обновлений…", tone = RufoxNoticeTone.PROGRESS)
                                                    RufoxWebExtensionManager.updateExtensionById(runtime, selected.id) { updatedVersion ->
                                                        val updMsg = if (updatedVersion != null) {
                                                            "Обновлено до версии $updatedVersion"
                                                        } else {
                                                            "Установлена последняя доступная версия (${selected.version})"
                                                        }
                                                        showNotice(updMsg, tone = RufoxNoticeTone.OK)
                                                        refreshExtensions()
                                                    }
                                                },
                                                onOpenOptionsPage = { optUrl ->
                                                    openUrlInContext(optUrl, isPrivate = false, contextId = null, allowExtensionUrl = true)
                                                },
                                                onOpenPopupPanel = {
                                                    val triggered = RufoxWebExtensionManager.triggerExtensionAction(selected.id, engineState.activeTabId)
                                                    if (!triggered) {
                                                        val optUrl = selected.optionsPageUrl
                                                        if (!optUrl.isNullOrBlank()) {
                                                            openUrlInContext(optUrl, isPrivate = false, contextId = null, allowExtensionUrl = true)
                                                        }
                                                    }
                                                },
                                                onOpenHomepage = { homeUrl ->
                                                    openUrlInContext(homeUrl, isPrivate = false, contextId = null)
                                                },
                                                onUninstall = {
                                                    RufoxWebExtensionManager.uninstallExtensionById(runtime, selected.id) {
                                                        scope.launch { repository.removeExtensionMeta(selected.id) }
                                                        showNotice("Расширение удалено", tone = RufoxNoticeTone.NEUTRAL)
                                                        refreshExtensions()
                                                        navigateBack()
                                                    }
                                                },
                                                onBack = { navigateBack() }
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { navigateBack() }
                                        }
                                    }
                                    SettingsDestination.ABOUT -> AboutScreen(
                                        versionName = BuildConfig.VERSION_NAME,
                                        versionCode = BuildConfig.VERSION_CODE,
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onOpenUrl = { url -> openUrlInContext(url, isPrivate = false, contextId = null) },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.BOOKMARKS -> BookmarksScreen(
                                        folders = stored.bookmarkFolders,
                                        bookmarks = stored.bookmarks,
                                        sortOrder = stored.settings.bookmarkSortOrder,
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onOpenUrl = { url ->
                                            val gid = pendingHomeGroupId
                                            pendingHomeGroupId = null
                                            if (gid != null) {
                                                val resolved = RufoxUrlResolver.resolveInput(url, activeEngine)
                                                val opened = tabController.openNewTabInGroup(gid, resolved)
                                                if (opened != null) {
                                                    navigate(AppRoute.Browser)
                                                } else {
                                                    openUrlInContext(url, homeIsPrivate, homeContainerId)
                                                }
                                            } else {
                                                openUrlInContext(url, homeIsPrivate, homeContainerId)
                                            }
                                        },
                                        onOpenUrls = { urls, isPriv -> openUrlsBatch(urls, isPriv) },
                                        onCopyUrl = { url -> copyToClipboard(url) },
                                        onShareUrl = { url -> shareText(url) },
                                        onChangeSortOrder = { order ->
                                            scope.launch {
                                                repository.updateSettings { it.copy(bookmarkSortOrder = order) }
                                            }
                                        },
                                        onAddBookmark = { title, rawUrl, folderId ->
                                            val resolved = RufoxUrlResolver.resolveInput(rawUrl, activeEngine)
                                            scope.launch {
                                                repository.addBookmarkEntry(title, resolved, folderId)
                                                showNotice("Закладка добавлена", tone = RufoxNoticeTone.OK, icon = Icons.Rounded.Bookmark)
                                            }
                                        },
                                        onUpdateBookmark = { id, title, rawUrl, folderId ->
                                            val resolved = RufoxUrlResolver.resolveInput(rawUrl, activeEngine)
                                            scope.launch {
                                                repository.updateBookmarks { list ->
                                                    list.map {
                                                        if (it.id == id) it.copy(title = title, url = resolved, folderId = folderId) else it
                                                    }
                                                }
                                                showNotice("Закладка обновлена", tone = RufoxNoticeTone.OK, icon = Icons.Rounded.Bookmark)
                                            }
                                        },
                                        onAddFolder = { id, name, parentId ->
                                            scope.launch {
                                                repository.addBookmarkFolderEntry(name, parentId, id)
                                            }
                                        },
                                        onRenameFolder = { folderId, name ->
                                            scope.launch {
                                                repository.updateBookmarksAndFolders(
                                                    transformFolders = { list ->
                                                        list.map { if (it.id == folderId) it.copy(name = name) else it }
                                                    },
                                                    transformBookmarks = { it }
                                                )
                                            }
                                        },
                                        onCommitOrder = { parentFolderId, orderedEntries ->
                                            scope.launch {
                                                repository.commitBookmarkOrder(parentFolderId, orderedEntries)
                                            }
                                        },
                                        onMoveEntries = { folderIds, bookmarkIds, targetFolderId ->
                                            scope.launch {
                                                repository.moveBookmarkEntries(folderIds, bookmarkIds, targetFolderId)
                                                showNotice("Перемещено", tone = RufoxNoticeTone.OK)
                                            }
                                        },
                                        onDeleteEntries = { folderIds, bookmarkIds ->
                                            scope.launch {
                                                repository.deleteBookmarkEntries(folderIds, bookmarkIds)
                                                showNotice("Удалено", tone = RufoxNoticeTone.NEUTRAL)
                                            }
                                        },
                                        onDeleteBookmarkQuick = { bm -> deleteBookmarkWithUndo(bm) },
                                        onExportBookmarksHtml = {
                                            exportBookmarksHtmlLauncher.launch("rufox-bookmarks.html")
                                        },
                                        onImportBookmarksHtml = {
                                            importBookmarksHtmlLauncher.launch(arrayOf("text/html", "application/xhtml+xml", "*/*"))
                                        },
                                        onBack = { navigateBack() }
                                    )
                                    SettingsDestination.HISTORY -> HistoryScreen(
                                        history = stored.history,
                                        listState = listState,
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onOpenUrl = { url ->
                                            val gid = pendingHomeGroupId
                                            pendingHomeGroupId = null
                                            if (gid != null) {
                                                val resolved = RufoxUrlResolver.resolveInput(url, activeEngine)
                                                val opened = tabController.openNewTabInGroup(gid, resolved)
                                                if (opened != null) {
                                                    navigate(AppRoute.Browser)
                                                } else {
                                                    openUrlInContext(url, homeIsPrivate, homeContainerId)
                                                }
                                            } else {
                                                openUrlInContext(url, homeIsPrivate, homeContainerId)
                                            }
                                        },
                                        onOpenUrls = { urls, isPriv -> openUrlsBatch(urls, isPriv) },
                                        onCopyUrl = { url -> copyToClipboard(url) },
                                        onShareUrl = { url -> shareText(url) },
                                        onBookmarkItem = { title, url ->
                                            scope.launch {
                                                val created = repository.addBookmarkEntry(title, url, null)
                                                showNotice(
                                                    message = "Добавлено в закладки",
                                                    tone = RufoxNoticeTone.OK,
                                                    icon = Icons.Rounded.Bookmark,
                                                    actionLabel = "Изменить",
                                                    durationMillis = 4200L
                                                ) {
                                                    editingBrowserBookmark = created
                                                }
                                            }
                                        },
                                        onDeleteItems = { keys ->
                                            scope.launch { repository.removeHistoryEntries(keys) }
                                        },
                                        onClearHistoryRange = { range ->
                                            val cutoff = range.cutoffMillis(System.currentTimeMillis())
                                            scope.launch {
                                                repository.clearHistorySince(cutoff)
                                                showNotice("История очищена", tone = RufoxNoticeTone.OK)
                                            }
                                        },
                                        onBack = { navigateBack() }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val underEntry = if (currentRoute is AppRoute.Settings) {
                backStack.getOrNull(backStack.lastIndex - 1)
            } else {
                null
            }
            val visibleEntries = when {
                currentRoute == AppRoute.Browser -> emptyList()
                currentRoute is AppRoute.Settings -> {
                    if (underEntry != null && underEntry.route != AppRoute.Browser) {
                        listOf(underEntry, currentEntry)
                    } else {
                        listOf(currentEntry)
                    }
                }
                else -> listOf(currentEntry)
            }

            if (currentRoute is AppRoute.Settings && underEntry?.route == AppRoute.Browser) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val f = slideFractionState.floatValue.coerceIn(0f, 1f)
                            val alpha = (1f - f) * RufoxMotion.SETTINGS_MAX_SCRIM_ALPHA
                            if (alpha > 0.002f) {
                                drawRect(Color.Black.copy(alpha = alpha))
                            }
                        }
                )
            }

            visibleEntries.forEach { entry ->
                key(entry.id) {
                    val isTop = entry.id == currentEntry.id
                    val layerModifier = if (isTop) {
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val f = slideFractionState.floatValue.coerceIn(0f, 1f)
                                if (f > 0.0005f) {
                                    translationX = slideDirectionState.floatValue * size.width * f
                                    shape = displayCornerShape
                                    clip = true
                                    shadowElevation = 12.dp.toPx()
                                }
                            }
                    } else {
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val f = slideFractionState.floatValue.coerceIn(0f, 1f)
                                val parallax = if (predictiveParallaxState.value) {
                                    RufoxMotion.SETTINGS_PREDICTIVE_PARALLAX
                                } else {
                                    RufoxMotion.SETTINGS_PARALLAX_FRACTION
                                }
                                translationX = -slideDirectionState.floatValue * size.width * parallax * (1f - f)
                            }
                            .drawWithContent {
                                drawContent()
                                val f = slideFractionState.floatValue.coerceIn(0f, 1f)
                                val scrimAlpha = (1f - f) * RufoxMotion.SETTINGS_MAX_SCRIM_ALPHA
                                if (scrimAlpha > 0.002f) {
                                    drawRect(Color.Black.copy(alpha = scrimAlpha))
                                }
                            }
                    }
                    Box(modifier = layerModifier) {
                        renderOverlayRoute(entry.route)
                    }
                }
            }
            }

            if (!engineState.isInFullscreen && !isInPipMode) {
            val activeStripGroup = engineState.activeTabGroup
            RufoxTabGroupDialog(
                visible = activeGroupMenuOpen && activeStripGroup != null && engineState.activeGroupTabs.isNotEmpty(),
                group = activeStripGroup,
                groupTabs = engineState.activeGroupTabs,
                activeTabId = activeTab?.id,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onDismiss = { activeGroupMenuOpen = false },
                onSelectTab = { tid ->
                    activeGroupMenuOpen = false
                    tabController.selectTab(tid)
                },
                onToggleTabMute = { tid ->
                    tabController.toggleTabAudioMute(tid)
                },
                onCloseTab = { tid ->
                    RufoxTabThumbnailCache.remove(tid)
                    val closingTab = engineState.tabs.firstOrNull { it.id == tid }
                    val closingActive = tid == engineState.activeTabId
                    val emptied = tabController.closeTab(tid)
                    if (closingActive && emptied) {
                        activeGroupMenuOpen = false
                        pendingHomeGroupId = null
                        homeIsPrivate = false
                        homeContainerId = null
                        if (closingTab?.isPrivate == true && tabController.state.value.activeTab != null) {
                            activeTabsPage = TabsPage.NORMAL
                        } else {
                            resetToHome()
                        }
                    }
                },
                onCloseTabs = { ids ->
                    ids.forEach { RufoxTabThumbnailCache.remove(it) }
                    val allPrivate = ids.isNotEmpty() && ids.all { id -> engineState.tabs.firstOrNull { it.id == id }?.isPrivate == true }
                    val emptied = tabController.closeTabs(ids)
                    val remainingActive = tabController.state.value.activeTab
                    if (emptied || remainingActive == null) {
                        activeGroupMenuOpen = false
                        pendingHomeGroupId = null
                        homeIsPrivate = false
                        homeContainerId = null
                        if (allPrivate && remainingActive != null) {
                            activeTabsPage = TabsPage.NORMAL
                        } else {
                            resetToHome()
                        }
                    }
                },
                onAddTabInGroup = { gid ->
                    activeGroupMenuOpen = false
                    val grp = engineState.groups.firstOrNull { it.id == gid }
                    if (grp != null) {
                        pendingHomeGroupId = grp.id
                        homeIsPrivate = grp.isPrivate
                        homeContainerId = if (grp.isPrivate) null else grp.contextId
                        navigate(AppRoute.Home)
                    }
                },
                onReorderTab = { dragId, targetId, after ->
                    tabController.reorderTab(dragId, targetId, after)
                },
                onRemoveTabFromGroup = { tid ->
                    tabController.addTabToGroup(tid, null)
                },
                onRemoveTabsFromGroup = { ids ->
                    tabController.removeTabsFromGroup(ids)
                },
                onRenameGroup = { gid, newTitle ->
                    tabController.renameGroup(gid, newTitle)
                },
                onRecolorGroup = { gid, colorArgb ->
                    tabController.recolorGroup(gid, colorArgb)
                },
                onUngroup = { gid ->
                    activeGroupMenuOpen = false
                    tabController.ungroup(gid)
                },
                onDeleteGroup = { gid ->
                    activeGroupMenuOpen = false
                    tabController.deleteGroupAndTabs(gid)
                    if (tabController.state.value.activeTab == null) {
                        pendingHomeGroupId = null
                        navigate(AppRoute.Home)
                    }
                }
            )

            AnimatedVisibility(
                visible = addressEditorOpen,
                enter = RufoxMotion.overlaySheetEnter(),
                exit = RufoxMotion.overlaySheetExit()
            ) {
                AddressInputOverlay(
                    initialText = addressEditorInitialText,
                    engine = activeEngine,
                    enabledEngines = stored.settings.search.engines.filter { it.enabled },
                    bookmarks = if (stored.settings.search.searchBookmarks) stored.bookmarks else emptyList(),
                    history = if (stored.settings.search.searchHistory) stored.history else emptyList(),
                    hapticsEnabled = stored.settings.hapticsEnabled,
                    onSelectEngine = { engineId ->
                        scope.launch {
                            repository.updateSettings {
                                it.copy(search = it.search.copy(defaultEngineId = engineId))
                            }
                        }
                    },
                    onSubmit = { raw ->
                        val targetGroupId = pendingAddressGroupId ?: pendingHomeGroupId
                        pendingAddressGroupId = null
                        pendingHomeGroupId = null
                        addressEditorOpen = false
                        if (raw.isBlank()) return@AddressInputOverlay
                        if (targetGroupId != null) {
                            val resolved = RufoxUrlResolver.resolveInput(raw, activeEngine)
                            val opened = tabController.openNewTabInGroup(targetGroupId, resolved)
                            if (opened != null) {
                                navigate(AppRoute.Browser)
                            } else {
                                openUrlInContext(raw, homeIsPrivate, homeContainerId)
                            }
                            return@AddressInputOverlay
                        }
                        val isPriv = if (currentRoute == AppRoute.Browser) activeTab?.isPrivate ?: homeIsPrivate else homeIsPrivate
                        val ctxId = if (currentRoute == AppRoute.Browser) activeTab?.contextId else homeContainerId
                        if (currentRoute == AppRoute.Browser && activeTab != null) {
                            tabController.loadInActiveOrNew(
                                rawInput = raw,
                                engine = activeEngine,
                                isPrivate = isPriv,
                                contextId = ctxId,
                                desktopMode = stored.settings.sitePermissions.alwaysDesktopSite
                            )
                        } else {
                            openUrlInContext(raw, isPriv, ctxId)
                        }
                    },
                    onDismiss = {
                        pendingAddressGroupId = null
                        addressEditorOpen = false
                    }
                )
            }

            RufoxExtensionPopupOverlay(
                popup = activeExtensionPopup,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onOpenOptionsPage = { optUrl ->
                    RufoxWebExtensionManager.closePopup()
                    openUrlInContext(optUrl, isPrivate = false, contextId = null, allowExtensionUrl = true)
                },
                onDismiss = { RufoxWebExtensionManager.closePopup() }
            )
            }
        }

        fun requestOpenInExternalApp(url: String, sourceUrl: String = activeTab?.url.orEmpty()) {
            val req = RufoxAppLinkResolver.buildRequestForUrl(
                context = context,
                rawUri = url,
                sourceUrl = sourceUrl,
                includeHttpAppLinks = true,
                isUserGesture = true,
                isManualPrompt = true,
                tabId = activeTab?.id
            )
            if (req != null) {
                manualExternalAppRequest = req
            } else {
                showNotice("Нет приложения для открытия ссылки", tone = RufoxNoticeTone.WARN)
            }
        }

        val isBookmarked = activeTab != null && stored.bookmarks.any { it.url == activeTab.url }
        val menuExternalApp = remember(menuOpen, currentRoute, activeTab?.url) {
            if (menuOpen && currentRoute != AppRoute.Home && activeTab != null && activeTab.url.isNotBlank()) {
                RufoxAppLinkResolver.resolveForUrl(context, activeTab.url, includeHttpAppLinks = true)
            } else {
                null
            }
        }
        RufoxMenuBottomSheet(
            visible = menuOpen && !isInPipMode,
            activeTab = activeTab,
            isHomeScreen = currentRoute == AppRoute.Home,
            isBookmarked = isBookmarked,
            isPageTranslated = isPageTranslated,
            activeExtensions = installedExtensions,
            activeDownloadCount = activeDownloadCount,
            activeDownloadProgress = activeDownloadProgress,
            exitClearEnabled = stored.settings.exitClear.enabled,
            openInAppLabel = menuExternalApp?.appName,
            hapticsEnabled = stored.settings.hapticsEnabled,
            onDismiss = { menuOpen = false },
            onGoBack = {
                if (!tabController.goBack()) {
                    navigateBack()
                }
            },
            onLongPressBack = {
                if (activeTab?.canGoBack == true) {
                    historySheetForward = false
                }
            },
            onGoForward = { tabController.goForward() },
            onLongPressForward = {
                if (activeTab?.canGoForward == true) {
                    historySheetForward = true
                }
            },
            onReloadOrStop = { tabController.reloadOrStop() },
            onCopyUrl = { copyToClipboard(it) },
            onShareUrl = { shareText(it) },
            onToggleBookmark = {
                val tab = activeTab ?: return@RufoxMenuBottomSheet
                val existing = stored.bookmarks.firstOrNull { it.url == tab.url }
                if (existing != null) {
                    deleteBookmarkWithUndo(existing)
                } else {
                    scope.launch {
                        val created = repository.addBookmarkEntry(tab.title, tab.url, null)
                        if (stored.settings.syncHomeWithBookmarks) {
                            repository.updateHome(
                                transformFolders = { it },
                                transformShortcuts = { list ->
                                    if (list.none { it.url == tab.url }) {
                                        val color = RufoxDefaults.groupPalette[list.size % RufoxDefaults.groupPalette.size]
                                        list + HomeShortcut(
                                            id = UUID.randomUUID().toString(),
                                            title = tab.title,
                                            url = tab.url,
                                            badgeText = tab.title.trim().take(2).uppercase(),
                                            colorArgb = color
                                        )
                                    } else {
                                        list
                                    }
                                }
                            )
                        }
                        showNotice(
                            message = "Добавлено в закладки",
                            tone = RufoxNoticeTone.OK,
                            icon = Icons.Rounded.Bookmark,
                            actionLabel = "Изменить",
                            durationMillis = 4200L
                        ) {
                            editingBrowserBookmark = created
                        }
                    }
                }
            },
            onEditBookmark = {
                val tabUrl = activeTab?.url
                if (!tabUrl.isNullOrBlank()) {
                    editingBrowserBookmark = stored.bookmarks.firstOrNull { it.url == tabUrl }
                }
            },
            onToggleDesktopTab = { tabController.toggleDesktopModeForActiveTab() },
            onTranslatePage = {
                dismissedTranslationBannerKey = null
                tabController.toggleOrTranslateActiveTab(stored.settings.translator)
            },
            onLongPressTranslate = { translateSheetOpen = true },
            onFindInPage = {
                if (currentRoute != AppRoute.Browser && activeTab != null) {
                    navigate(AppRoute.Browser)
                }
                findBarOpen = true
            },
            onSaveAsPdf = { pendingPageActionConfirm = "pdf" },
            onPrintPage = { pendingPageActionConfirm = "print" },
            onOpenInApp = {
                val url = activeTab?.url
                if (!url.isNullOrBlank()) {
                    requestOpenInExternalApp(url, url)
                }
            },
            onOpenBookmarks = { navigate(AppRoute.Settings(SettingsDestination.BOOKMARKS)) },
            onOpenHistory = { navigate(AppRoute.Settings(SettingsDestination.HISTORY)) },
            onOpenDownloads = { navigate(AppRoute.Settings(SettingsDestination.DOWNLOADS_LIST)) },
            onOpenExtensionAction = { extInfo ->
                val triggered = RufoxWebExtensionManager.triggerExtensionAction(extInfo.id, engineState.activeTabId)
                if (!triggered) {
                    val optUrl = extInfo.optionsPageUrl
                    if (!optUrl.isNullOrBlank()) {
                        openUrlInContext(optUrl, isPrivate = false, contextId = null, allowExtensionUrl = true)
                    } else {
                        selectedExtensionId = extInfo.id
                        navigate(AppRoute.Settings(SettingsDestination.EXTENSION_DETAIL))
                    }
                }
            },
            onOpenSettings = { navigate(AppRoute.Settings(SettingsDestination.HUB)) },
            onExitBrowser = { onRunExitClear(true) }
        )

        val trackingLabel = when (stored.settings.trackingLevel) {
            TrackingProtectionLevel.OFF -> "Отключена"
            TrackingProtectionLevel.STANDARD -> "Стандартная"
            TrackingProtectionLevel.STRICT -> "Строгая"
            TrackingProtectionLevel.CUSTOM -> "Персональная"
        }
        val currentHost = activeTab?.let { RufoxUrlResolver.extractHost(it.url) }.orEmpty()
        val isException = currentHost.isNotEmpty() && stored.settings.trackingProtectionExceptions.any {
            MinistryCertPolicy.normalizeInput(it) == currentHost
        }
        val trackingOnSite = stored.settings.trackingLevel != TrackingProtectionLevel.OFF && !isException
        RufoxSiteInfoSheet(
            visible = siteInfoOpen && activeTab != null && !isInPipMode,
            tab = activeTab,
            certificateInfo = engineState.activeTabCertificate,
            trackingLabel = trackingLabel,
            trackingEnabledOnSite = trackingOnSite,
            sitePermissions = stored.settings.sitePermissions,
            ministryConfig = stored.settings.ministryCert,
            hapticsEnabled = stored.settings.hapticsEnabled,
            onDismiss = { siteInfoOpen = false },
            onToggleTrackingForSite = { enable ->
                if (currentHost.isNotEmpty()) {
                    scope.launch {
                        repository.updateSettings { cur ->
                            val nextExceptions = if (enable) {
                                cur.trackingProtectionExceptions.filterNot {
                                    MinistryCertPolicy.normalizeInput(it) == currentHost
                                }
                            } else {
                                (cur.trackingProtectionExceptions + currentHost).distinct()
                            }
                            val nextLevel = if (enable && cur.trackingLevel == TrackingProtectionLevel.OFF) {
                                TrackingProtectionLevel.STANDARD
                            } else {
                                cur.trackingLevel
                            }
                            cur.copy(
                                trackingLevel = nextLevel,
                                trackingProtectionExceptions = nextExceptions
                            )
                        }
                        tabController.applyTrackingForActiveTab(reload = true, overrideEnabled = enable)
                    }
                }
            },
            onUpdateHostPermissions = { host, updated ->
                val tab = activeTab ?: return@RufoxSiteInfoSheet
                val nextNotif = updated?.notifications ?: stored.settings.sitePermissions.notifications
                tabController.syncHostNotificationPermission(
                    host = host,
                    policy = nextNotif,
                    contextId = tab.contextId,
                    isPrivate = tab.isPrivate
                )
                scope.launch {
                    repository.updateSettings { cur ->
                        val nextMap = cur.sitePermissions.hostOverrides.toMutableMap()
                        if (updated == null) {
                            nextMap.remove(host)
                        } else {
                            nextMap[host] = updated
                        }
                        cur.copy(sitePermissions = cur.sitePermissions.copy(hostOverrides = nextMap))
                    }
                }
            },
            onToggleMinistryHost = { host, enable ->
                scope.launch {
                    repository.updateSettings { cur ->
                        val nextList = if (enable) {
                            when (val res = MinistryCertPolicy.validateNewDomain(host, cur.ministryCert)) {
                                is MinistryCertPolicy.DomainValidation.Valid -> cur.ministryCert.customDomains + res.normalized
                                is MinistryCertPolicy.DomainValidation.Invalid -> cur.ministryCert.customDomains
                            }
                        } else {
                            cur.ministryCert.customDomains.filterNot { MinistryCertPolicy.normalizeInput(it) == host }
                        }
                        cur.copy(ministryCert = cur.ministryCert.copy(customDomains = nextList))
                    }
                }
            },
            onCopyCertificateFingerprint = { fp ->
                copyToClipboard(fp, "Отпечаток SHA-256 скопирован")
            },
            onOpenGlobalPermissions = { navigate(AppRoute.Settings(SettingsDestination.SITE_PERMISSIONS)) },
            onOpenGlobalMinistry = { navigate(AppRoute.Settings(SettingsDestination.MINISTRY)) }
        )

        if (contextMenuData != null && !isInPipMode) {
            val ctxLinkUri = contextMenuData.linkUri
            val ctxExternalApp = remember(ctxLinkUri) {
                if (!ctxLinkUri.isNullOrBlank()) {
                    RufoxAppLinkResolver.resolveForUrl(context, ctxLinkUri, includeHttpAppLinks = true)
                } else {
                    null
                }
            }
            RufoxContextMenuSheet(
                data = contextMenuData,
                openInAppLabel = ctxExternalApp?.appName,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onDismiss = onClearContextMenu,
                onOpenNewTab = { url ->
                    val isPriv = activeTab?.isPrivate ?: false
                    val ctxId = if (isPriv) null else activeTab?.contextId
                    openUrlInContext(
                        rawInput = url,
                        isPrivate = isPriv,
                        contextId = ctxId,
                        groupId = activeTab?.groupId
                    )
                },
                onOpenBackgroundTab = { url ->
                    val resolved = RufoxUrlResolver.resolveInput(url, activeEngine)
                    val isPriv = activeTab?.isPrivate ?: homeIsPrivate
                    val ctxId = if (isPriv) null else activeTab?.contextId ?: RufoxUrlResolver.findAutoContainerId(resolved, stored.containers)
                    val inheritGroupId = if (activeTab != null && activeTab.isPrivate == isPriv && activeTab.contextId == ctxId) {
                        activeTab.groupId
                    } else {
                        null
                    }
                    tabController.openNewTab(
                        url = resolved,
                        isPrivate = isPriv,
                        contextId = ctxId,
                        groupId = inheritGroupId,
                        desktopMode = stored.settings.sitePermissions.alwaysDesktopSite,
                        select = false
                    )
                },
                onOpenInGroup = if (activeTab != null && activeTab.groupId == null) {
                    { url ->
                        val resolved = RufoxUrlResolver.resolveInput(url, activeEngine)
                        tabController.openUrlInGroupWithActive(resolved, select = false)
                    }
                } else {
                    null
                },
                onOpenPrivateTab = { url -> openUrlInContext(url, isPrivate = true, contextId = null) },
                onOpenInContainer = { url -> containerPickerUrl = url },
                onOpenInApp = { url -> requestOpenInExternalApp(url, activeTab?.url.orEmpty()) },
                onDownloadUrl = { url ->
                    val rawName = Uri.parse(url).lastPathSegment?.substringBefore('?')?.takeIf { it.isNotBlank() }
                        ?: "download_${System.currentTimeMillis()}"
                    downloadManager.enqueueStreamDownload(
                        url = url,
                        fileName = rawName,
                        mimeType = "application/octet-stream",
                        totalBytes = -1L,
                        body = null
                    )
                },
                onCopyText = { copyToClipboard(it, "Текст скопирован") },
                onCopyUrl = { copyToClipboard(it) },
                onShareUrl = { shareText(it) }
            )
        }

        when (val prompt = pendingWebPrompt) {
            is WebPromptRequest.Alert -> {
                RufoxGlassDialog(
                    onDismissRequest = {
                        prompt.onDismiss()
                        onClearWebPrompt()
                    },
                    title = { Text(prompt.title, style = MaterialTheme.typography.titleMedium) },
                    text = {
                        if (prompt.message.isNotBlank()) {
                            Text(prompt.message, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    confirmButton = {
                        RufoxPillButton(text = "ОК") {
                            prompt.onDismiss()
                            onClearWebPrompt()
                        }
                    }
                )
            }
            is WebPromptRequest.Confirm -> {
                RufoxGlassDialog(
                    onDismissRequest = {
                        prompt.onResult(false)
                        onClearWebPrompt()
                    },
                    title = { Text(prompt.title, style = MaterialTheme.typography.titleMedium) },
                    text = {
                        if (prompt.message.isNotBlank()) {
                            Text(prompt.message, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    dismissButton = {
                        RufoxPillButton(text = prompt.dismissLabel, primary = false) {
                            prompt.onResult(false)
                            onClearWebPrompt()
                        }
                    },
                    confirmButton = {
                        RufoxPillButton(text = prompt.confirmLabel) {
                            prompt.onResult(true)
                            onClearWebPrompt()
                        }
                    }
                )
            }
            is WebPromptRequest.TextInput -> {
                var value by remember(prompt) { mutableStateOf(prompt.defaultValue) }
                RufoxGlassDialog(
                    onDismissRequest = {
                        prompt.onResult(null)
                        onClearWebPrompt()
                    },
                    title = { Text(prompt.title, style = MaterialTheme.typography.titleMedium) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (prompt.message.isNotBlank()) {
                                Text(prompt.message, style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedTextField(
                                value = value,
                                onValueChange = { value = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    dismissButton = {
                        RufoxPillButton(text = "Отмена", primary = false) {
                            prompt.onResult(null)
                            onClearWebPrompt()
                        }
                    },
                    confirmButton = {
                        RufoxPillButton(text = "ОК") {
                            prompt.onResult(value)
                            onClearWebPrompt()
                        }
                    }
                )
            }
            is WebPromptRequest.Choice -> {
                var chosenIds by remember(prompt) {
                    mutableStateOf(prompt.options.filter { it.selected }.map { it.id }.toSet())
                }
                RufoxGlassDialog(
                    onDismissRequest = {
                        prompt.onResult(null)
                        onClearWebPrompt()
                    },
                    title = { Text(prompt.title, style = MaterialTheme.typography.titleMedium) },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            RufoxSegmentedGroup {
                                prompt.options.forEachIndexed { idx, opt ->
                                    val selected = opt.id in chosenIds
                                    RufoxSegmentedRow(
                                        title = opt.label,
                                        shape = RufoxShapes.segmented(idx, prompt.options.size),
                                        hapticsEnabled = stored.settings.hapticsEnabled,
                                        onClick = {
                                            if (opt.disabled) return@RufoxSegmentedRow
                                            if (prompt.isMultiple) {
                                                chosenIds = if (selected) chosenIds - opt.id else chosenIds + opt.id
                                            } else {
                                                prompt.onResult(listOf(opt.id))
                                                onClearWebPrompt()
                                            }
                                        },
                                        trailing = {
                                            Icon(
                                                imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    },
                    dismissButton = {
                        RufoxPillButton(text = "Отмена", primary = false) {
                            prompt.onResult(null)
                            onClearWebPrompt()
                        }
                    },
                    confirmButton = {
                        if (prompt.isMultiple) {
                            RufoxPillButton(text = "Готово") {
                                prompt.onResult(chosenIds.toList())
                                onClearWebPrompt()
                            }
                        }
                    }
                )
            }
            is WebPromptRequest.FilePicker, null -> Unit
        }

        var cachedPendingDownload by remember { mutableStateOf<PendingDownloadRequest?>(null) }
        if (pendingDownload != null) {
            cachedPendingDownload = pendingDownload
        }
        val activeDownloadReq = pendingDownload ?: cachedPendingDownload
        BackHandler(enabled = pendingDownload != null && !isInPipMode) {
            onClearPendingDownload(true)
        }
        val downloadGlass = LocalRufoxColors.current.glass
        val downloadExt = LocalRufoxColors.current
        RufoxGlassDialogOverlay(
            visible = pendingDownload != null && !isInPipMode,
            title = "Скачать файл?",
            onDismiss = { onClearPendingDownload(true) },
            buttons = {
                RufoxPillButton(
                    text = "Отмена",
                    primary = false,
                    containerColor = downloadGlass.modalInnerCardElevated,
                    hapticsEnabled = stored.settings.hapticsEnabled
                ) { onClearPendingDownload(true) }
                RufoxPillButton(
                    text = "Скачать",
                    hapticsEnabled = stored.settings.hapticsEnabled
                ) {
                    val req = pendingDownload
                    if (req != null) {
                        onClearPendingDownload(false)
                        downloadManager.enqueueStreamDownload(
                            url = req.url,
                            fileName = req.fileName,
                            mimeType = req.mimeType,
                            totalBytes = req.totalBytes,
                            body = req.body,
                            spoolFilePath = req.spoolFilePath
                        )
                    }
                }
            }
        ) {
            if (activeDownloadReq != null) {
                val isInline = activeDownloadReq.url.startsWith("blob:", ignoreCase = true) ||
                    activeDownloadReq.url.startsWith("data:", ignoreCase = true)
                val host = if (isInline) {
                    "Расширение / локальный файл"
                } else {
                    RufoxUrlResolver.extractHost(activeDownloadReq.url).ifBlank { "Загрузка" }
                }
                val sizeInfo = when {
                    activeDownloadReq.totalBytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f МБ", activeDownloadReq.totalBytes / (1024.0 * 1024.0))
                    activeDownloadReq.totalBytes >= 1024L -> "${activeDownloadReq.totalBytes / 1024L} КБ"
                    activeDownloadReq.totalBytes > 0L -> "${activeDownloadReq.totalBytes} Б"
                    else -> "Размер неизвестен"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(downloadGlass.modalInnerCard)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(downloadExt.primarySoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = activeDownloadReq.fileName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$sizeInfo · $host",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (extensionPrompt != null) {
            var allowPrivate by remember(extensionPrompt.id) { mutableStateOf(false) }
            val promptDownloadUrl = extensionPrompt.downloadUrl
            val isOptionalPrompt = extensionPrompt.isOptional
            RufoxGlassDialog(
                onDismissRequest = {
                    extensionPrompt.onRespond(false, false)
                    onClearExtensionPrompt()
                },
                title = {
                    Text(
                        text = if (isOptionalPrompt) "Разрешения для ${extensionPrompt.name}" else "Установить ${extensionPrompt.name}?",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Версия ${extensionPrompt.version}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (extensionPrompt.permissions.isNotEmpty()) {
                            Text(
                                text = "Разрешения: ${extensionPrompt.permissions.take(6).joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isOptionalPrompt) {
                            RufoxSwitchRow(
                                title = "Разрешить в Инкогнито",
                                checked = allowPrivate,
                                hapticsEnabled = stored.settings.hapticsEnabled,
                                onCheckedChange = { allowPrivate = it }
                            )
                        }
                    }
                },
                dismissButton = {
                    RufoxPillButton(text = "Отмена", primary = false) {
                        extensionPrompt.onRespond(false, false)
                        onClearExtensionPrompt()
                    }
                },
                confirmButton = {
                    RufoxPillButton(text = if (isOptionalPrompt) "Разрешить" else "Установить") {
                        val source = promptDownloadUrl?.let { RufoxUrlResolver.extractHost(it) }
                            ?.takeIf { it.isNotBlank() }
                            ?: "addons.mozilla.org"
                        val extId = extensionPrompt.id
                        extensionPrompt.onRespond(true, allowPrivate)
                        onClearExtensionPrompt()
                        if (!isOptionalPrompt) {
                            scope.launch {
                                repository.recordExtensionMeta(
                                    ExtensionMetaRecord(
                                        id = extId,
                                        installSource = source,
                                        installedAtMillis = System.currentTimeMillis()
                                    )
                                )
                                refreshExtensions()
                            }
                        }
                    }
                }
            )
        }

        lockedCookieEnvelope?.let { envelope ->
            var pass by remember(envelope) { mutableStateOf("") }
            RufoxGlassDialog(
                onDismissRequest = {
                    lockedCookieEnvelope = null
                    lockedCookieWrongPassword = false
                },
                title = { Text("Пароль от файла cookie", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pass,
                            onValueChange = {
                                pass = it
                                lockedCookieWrongPassword = false
                            },
                            label = { Text("Введите пароль") },
                            singleLine = true,
                            isError = lockedCookieWrongPassword,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (lockedCookieWrongPassword) {
                            Text(
                                text = "Неверный пароль",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                dismissButton = {
                    RufoxPillButton(text = "Отмена", primary = false) {
                        lockedCookieEnvelope = null
                        lockedCookieWrongPassword = false
                    }
                },
                confirmButton = {
                    RufoxPillButton(text = "Открыть") {
                        if (pass.isNotEmpty()) {
                            val passChars = pass.toCharArray()
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.Default) {
                                        RufoxCookieTransfer.decrypt(envelope, passChars)
                                    }
                                }.onSuccess { cookies ->
                                    lockedCookieEnvelope = null
                                    lockedCookieWrongPassword = false
                                    if (cookies.isEmpty()) {
                                        showNotice("В файле не найдено cookie", tone = RufoxNoticeTone.WARN)
                                    } else {
                                        pendingCookieImportList = cookies
                                    }
                                }.onFailure { err ->
                                    if (err is RufoxWrongPasswordException) {
                                        lockedCookieWrongPassword = true
                                    } else {
                                        lockedCookieEnvelope = null
                                        showNotice("Файл повреждён или не поддерживается", tone = RufoxNoticeTone.ERROR, durationMillis = 4200L)
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }

        pendingCookieImportList?.let { incomingCookies ->
            val siteCount = remember(incomingCookies) {
                incomingCookies.map { RufoxUrlResolver.baseDomain(it.host) }.distinct().size
            }
            RufoxGlassDialog(
                onDismissRequest = { pendingCookieImportList = null },
                title = { Text("Импорт cookie", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Text(
                        text = "Будет добавлено или обновлено ${incomingCookies.size} cookie для $siteCount сайтов.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                dismissButton = {
                    RufoxPillButton(text = "Отмена", primary = false) { pendingCookieImportList = null }
                },
                confirmButton = {
                    RufoxPillButton(text = "Импортировать") {
                        val listCopy = incomingCookies
                        pendingCookieImportList = null
                        RufoxCookieBridge.setCookies(runtime, listCopy) { written ->
                            showNotice("Импортировано cookie: $written из ${listCopy.size}", tone = RufoxNoticeTone.OK)
                            refreshCookies()
                        }
                    }
                }
            )
        }

        containerPickerUrl?.let { targetUrl ->
            RufoxGlassDialog(
                onDismissRequest = { containerPickerUrl = null },
                title = { Text("Открыть в контейнере", style = MaterialTheme.typography.titleMedium) },
                text = {
                    RufoxSegmentedGroup {
                        stored.containers.forEachIndexed { idx, container ->
                            val c = Color(container.colorArgb)
                            RufoxSegmentedRow(
                                title = container.name,
                                shape = RufoxShapes.segmented(idx, stored.containers.size),
                                icon = RufoxIcons.Container,
                                iconTint = c,
                                iconBackground = c.copy(alpha = 0.16f),
                                onClick = {
                                    containerPickerUrl = null
                                    openUrlInContext(targetUrl, isPrivate = false, contextId = container.id)
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    RufoxPillButton(text = "Отмена", primary = false) { containerPickerUrl = null }
                }
            )
        }

        if (needsImportPassword && pendingRawImportJson != null) {
            var pass by remember { mutableStateOf("") }
            var passErr by remember { mutableStateOf<String?>(null) }
            RufoxGlassDialog(
                onDismissRequest = {
                    needsImportPassword = false
                    pendingRawImportJson = null
                },
                title = { Text("Пароль от резервной копии", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pass,
                            onValueChange = {
                                pass = it
                                passErr = null
                            },
                            label = { Text("Введите пароль") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (passErr != null) {
                            Text(passErr.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                dismissButton = {
                    RufoxPillButton(text = "Отмена", primary = false) {
                        needsImportPassword = false
                        pendingRawImportJson = null
                    }
                },
                confirmButton = {
                    RufoxPillButton(text = "Расшифровать") {
                        val rawCopy = pendingRawImportJson.orEmpty()
                        val passCopy = pass
                        scope.launch {
                            runCatching {
                                val payload = withContext(Dispatchers.Default) {
                                    RufoxBackupCrypto.importFromJson(rawCopy, passCopy)
                                }
                                parsedImportPayload = payload
                                importPreviewStats = RufoxBackupCrypto.computeImportPreview(
                                    incoming = payload,
                                    existingBookmarks = stored.bookmarks,
                                    existingFolders = stored.homeFolders,
                                    existingShortcuts = stored.homeShortcuts,
                                    existingBookmarkFolders = stored.bookmarkFolders,
                                    existingContainers = stored.containers,
                                    existingHistory = stored.history
                                )
                                needsImportPassword = false
                                pendingRawImportJson = null
                                dismissNotice()
                            }.onFailure {
                                passErr = "Неверный пароль или повреждённый файл"
                            }
                        }
                    }
                }
            )
        }

        if (translateSheetOpen) {
            RufoxTranslateSheet(
                pageUrl = activeTab?.url,
                config = stored.settings.translator,
                activeTranslation = activeTranslationState,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onApplyAndTranslate = { provider, targetLangPref ->
                    val nextConfig = stored.settings.translator.copy(
                        provider = provider,
                        targetLanguage = targetLangPref
                    )
                    dismissedTranslationBannerKey = null
                    scope.launch {
                        repository.updateSettings { it.copy(translator = nextConfig) }
                    }
                    tabController.translateActiveTabWith(nextConfig)
                },
                onRestoreOriginal = {
                    tabController.restoreActiveTabTranslation()
                },
                onToggleNeverTranslateHost = { host, never ->
                    scope.launch {
                        repository.updateSettings { cur ->
                            val updated = if (never) {
                                (cur.translator.neverTranslateHosts + host).distinct()
                            } else {
                                cur.translator.neverTranslateHosts.filterNot { it.equals(host, ignoreCase = true) }
                            }
                            cur.copy(translator = cur.translator.copy(neverTranslateHosts = updated))
                        }
                    }
                },
                onSavePreferencesOnly = { provider, targetLangPref ->
                    if (provider != stored.settings.translator.provider || targetLangPref != stored.settings.translator.targetLanguage) {
                        scope.launch {
                            repository.updateSettings {
                                it.copy(
                                    translator = it.translator.copy(
                                        provider = provider,
                                        targetLanguage = targetLangPref
                                    )
                                )
                            }
                        }
                    }
                },
                onOpenSettings = {
                    navigate(AppRoute.Settings(SettingsDestination.TRANSLATOR))
                },
                onDismiss = { translateSheetOpen = false }
            )
        }

        snippetTranslation?.let { activeSnippet ->
            RufoxSelectionTranslateSheet(
                state = activeSnippet,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onSwitchProvider = { nextProvider ->
                    startSnippetTranslation(activeSnippet.originalText, providerOverride = nextProvider)
                },
                onRetry = {
                    startSnippetTranslation(activeSnippet.originalText, providerOverride = activeSnippet.provider)
                },
                onCopyResult = { translated ->
                    copyToClipboard(translated, "Перевод скопирован")
                },
                onDismiss = { snippetTranslation = null }
            )
        }

        TabHistoryBottomSheet(
            visible = historySheetForward != null,
            forward = historySheetForward == true,
            currentUrl = activeTab?.url.orEmpty(),
            entries = engineState.activeTabHistory,
            hapticsEnabled = stored.settings.hapticsEnabled,
            onSelectIndex = { targetIdx ->
                historySheetForward = null
                tabController.gotoHistoryIndex(targetIdx)
            },
            onDismiss = { historySheetForward = null }
        )

        val clipText = remember(addressMenuFromBrowser) {
            if (addressMenuFromBrowser != null) readClipboardText() else null
        }
        val addrExternalApp = remember(addressMenuFromBrowser, activeTab?.url) {
            val tabUrl = activeTab?.url
            if (addressMenuFromBrowser == true && !tabUrl.isNullOrBlank()) {
                RufoxAppLinkResolver.resolveForUrl(context, tabUrl, includeHttpAppLinks = true)
            } else {
                null
            }
        }
        AddressBarLongPressSheet(
            visible = addressMenuFromBrowser != null,
            fromBrowser = addressMenuFromBrowser == true,
            activeTabUrl = if (addressMenuFromBrowser == true) activeTab?.url else null,
            clipboardText = clipText,
            openInAppLabel = addrExternalApp?.appName,
            hapticsEnabled = stored.settings.hapticsEnabled,
            onPasteAndGo = { pasted ->
                val fromBrowser = addressMenuFromBrowser == true
                addressMenuFromBrowser = null
                if (fromBrowser && activeTab != null) {
                    tabController.loadInActiveOrNew(
                        rawInput = pasted,
                        engine = activeEngine,
                        isPrivate = activeTab.isPrivate,
                        contextId = activeTab.contextId,
                        desktopMode = stored.settings.sitePermissions.alwaysDesktopSite
                    )
                } else {
                    openUrlInContext(pasted, homeIsPrivate, homeContainerId)
                }
            },
            onPaste = { pasted ->
                addressMenuFromBrowser = null
                pendingAddressGroupId = null
                addressEditorInitialText = pasted
                addressEditorOpen = true
            },
            onCopyUrl = { url ->
                addressMenuFromBrowser = null
                copyToClipboard(url)
            },
            onShareUrl = { url ->
                addressMenuFromBrowser = null
                shareText(url)
            },
            onOpenInApp = { url ->
                addressMenuFromBrowser = null
                requestOpenInExternalApp(url, url)
            },
            onDismiss = { addressMenuFromBrowser = null }
        )

        var cachedBrowserPlusAnchor by remember { mutableStateOf(false) }
        var cachedCanCloseCurrent by remember { mutableStateOf(false) }
        if (tabButtonMenuCanClose != null) {
            cachedBrowserPlusAnchor = currentRoute == AppRoute.Browser && tabButtonMenuCanClose == false
            cachedCanCloseCurrent = tabButtonMenuCanClose == true && activeTab != null
        }
        val newTabMenuBottomPad = if (currentRoute == AppRoute.Browser && engineState.activeTabGroup != null) {
            122.dp
        } else {
            72.dp
        }
        RufoxNewTabGlassPopover(
            visible = tabButtonMenuCanClose != null && !isInPipMode,
            containers = stored.containers,
            hapticsEnabled = stored.settings.hapticsEnabled,
            canCloseCurrent = cachedCanCloseCurrent,
            alignment = Alignment.BottomEnd,
            endPadding = if (cachedBrowserPlusAnchor) 28.dp else 14.dp,
            bottomPadding = newTabMenuBottomPad,
            transformOrigin = if (cachedBrowserPlusAnchor) TransformOrigin(0.55f, 1f) else TransformOrigin(0.85f, 1f),
            onNewNormalTab = {
                tabButtonMenuCanClose = null
                homeIsPrivate = false
                homeContainerId = null
                navigate(AppRoute.Home)
            },
            onNewPrivateTab = {
                tabButtonMenuCanClose = null
                homeIsPrivate = true
                homeContainerId = null
                navigate(AppRoute.Home)
            },
            onNewContainerTab = { cid ->
                tabButtonMenuCanClose = null
                homeIsPrivate = false
                homeContainerId = cid
                navigate(AppRoute.Home)
            },
            onCloseCurrentTab = {
                tabButtonMenuCanClose = null
                val current = activeTab
                if (current != null) {
                    val emptied = tabController.closeTab(current.id)
                    val remainingActive = tabController.state.value.activeTab
                    if (emptied || remainingActive == null) {
                        homeIsPrivate = false
                        homeContainerId = null
                        if (current.isPrivate && remainingActive != null) {
                            activeTabsPage = TabsPage.NORMAL
                        } else {
                            resetToHome()
                        }
                    }
                }
            },
            onDismiss = { tabButtonMenuCanClose = null }
        )

        RufoxBookmarkEditorOverlay(
            visible = editingBrowserBookmark != null && !isInPipMode,
            editingBookmark = editingBrowserBookmark,
            folders = stored.bookmarkFolders,
            bookmarks = stored.bookmarks,
            hapticsEnabled = stored.settings.hapticsEnabled,
            onSave = { id, title, rawUrl, folderId ->
                val resolved = RufoxUrlResolver.resolveInput(rawUrl, activeEngine)
                val oldUrl = editingBrowserBookmark?.url
                if (id != null) {
                    scope.launch {
                        repository.updateBookmarks { list ->
                            list.map {
                                if (it.id == id) it.copy(title = title, url = resolved, folderId = folderId) else it
                            }
                        }
                        if (stored.settings.syncHomeWithBookmarks && oldUrl != null) {
                            repository.updateHome(
                                transformFolders = { it },
                                transformShortcuts = { list ->
                                    list.map { sc ->
                                        if (sc.url == oldUrl) {
                                            sc.copy(
                                                title = title,
                                                url = resolved,
                                                badgeText = title.trim().take(2).uppercase()
                                            )
                                        } else {
                                            sc
                                        }
                                    }
                                }
                            )
                        }
                        showNotice(
                            message = "Закладка обновлена",
                            tone = RufoxNoticeTone.OK,
                            icon = Icons.Rounded.Bookmark,
                            durationMillis = 2600L
                        )
                    }
                }
            },
            onDelete = { bm -> deleteBookmarkWithUndo(bm) },
            onCreateFolder = { id, name, parentId ->
                scope.launch { repository.addBookmarkFolderEntry(name, parentId, id) }
            },
            onDismiss = { editingBrowserBookmark = null }
        )

        val hasUndoBlockingOverlay = engineState.isInFullscreen || activeExtensionPopup != null ||
            addressEditorOpen || findBarOpen || menuOpen || siteInfoOpen ||
            translateSheetOpen || snippetTranslation != null || historySheetForward != null ||
            addressMenuFromBrowser != null || tabButtonMenuCanClose != null ||
            contextMenuData != null || containerPickerUrl != null || pendingDownload != null ||
            editingBrowserBookmark != null || pendingPageActionConfirm != null ||
            manualExternalAppRequest != null || pendingExternalAppRequest != null
        val showUndoClosedBanner = engineState.lastUndoAction != null &&
            !engineState.isInFullscreen &&
            !isInPipMode &&
            currentRoute !is AppRoute.Settings &&
            !hasUndoBlockingOverlay
        val showFloatingNotice = floatingNotice != null && !engineState.isInFullscreen && !isInPipMode
        val trackBrowserToolbar = currentRoute == AppRoute.Browser && !activeGroupMenuOpen && editingBrowserBookmark == null
        val floatingBottomPadding = when {
            editingBrowserBookmark != null -> 76.dp
            currentRoute is AppRoute.Settings -> 78.dp
            activeGroupMenuOpen -> 22.dp
            currentRoute == AppRoute.Tabs -> 148.dp
            currentRoute == AppRoute.Home -> 80.dp
            trackBrowserToolbar -> 12.dp
            else -> 80.dp
        }
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .offset {
                        IntOffset(0, if (trackBrowserToolbar) -browserToolbarVisiblePx.intValue else 0)
                    }
                    .padding(start = 16.dp, end = 16.dp, bottom = floatingBottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RufoxUndoClosedTabBanner(
                    action = if (showUndoClosedBanner) engineState.lastUndoAction else null,
                    hapticsEnabled = stored.settings.hapticsEnabled,
                    timeoutMillis = 3500,
                    onUndo = {
                        tabController.undoLastAction(select = currentRoute == AppRoute.Browser)
                    },
                    onDismiss = { tabController.dismissLastUndoAction() }
                )
                RufoxFloatingNoticeBanner(
                    notice = if (showFloatingNotice) floatingNotice else null,
                    hapticsEnabled = stored.settings.hapticsEnabled,
                    onDismiss = { dismissNotice() }
                )
            }
        }

        val pageConfirmKind = pendingPageActionConfirm
        if (pageConfirmKind != null && !isInPipMode) {
            val isPdf = pageConfirmKind == "pdf"
            val tabTitle = activeTab?.title?.takeIf { it.isNotBlank() } ?: "Текущая страница"
            val tabHost = activeTab?.url?.let { RufoxUrlResolver.extractHost(it) }.orEmpty()
            RufoxGlassDialog(
                onDismissRequest = { pendingPageActionConfirm = null },
                title = {
                    Text(
                        text = if (isPdf) "Сохранить страницу как PDF?" else "Распечатать страницу?",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RufoxShapes.Tile)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tabTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tabHost.isNotBlank()) {
                                Text(
                                    text = tabHost,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = if (isPdf) {
                                "PDF-документ будет сохранён в папку «Загрузки»."
                            } else {
                                "Откроется системный диалог печати Android."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                dismissButton = {
                    RufoxPillButton(text = "Отмена", primary = false, hapticsEnabled = stored.settings.hapticsEnabled) {
                        pendingPageActionConfirm = null
                    }
                },
                confirmButton = {
                    RufoxPillButton(
                        text = if (isPdf) "Сохранить" else "Печать",
                        hapticsEnabled = stored.settings.hapticsEnabled
                    ) {
                        pendingPageActionConfirm = null
                        if (isPdf) {
                            showNotice("Сохранение PDF…", tone = RufoxNoticeTone.PROGRESS)
                            onSavePageAsPdf()
                        } else {
                            showNotice("Подготовка к печати…", tone = RufoxNoticeTone.PROGRESS)
                            onPrintPage()
                        }
                    }
                }
            )
        }

        val activeExtAppReq = manualExternalAppRequest ?: pendingExternalAppRequest
        if (activeExtAppReq != null && !isInPipMode) {
            val isManualReq = manualExternalAppRequest != null
            val clearActiveExtAppReq = {
                if (isManualReq) {
                    manualExternalAppRequest = null
                } else {
                    onClearExternalAppRequest()
                }
            }
            RufoxAppLinkPreviewDialog(
                request = activeExtAppReq,
                isPrivate = effectivePrivate,
                showAlwaysCheckbox = !effectivePrivate &&
                    !activeExtAppReq.isManualPrompt &&
                    stored.settings.openLinksInApps != OpenLinksInAppsMode.ALWAYS,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onDismissOrStay = { stayInBrowser ->
                    val reqCopy = activeExtAppReq
                    clearActiveExtAppReq()
                    if (stayInBrowser && !reqCopy.isManualPrompt) {
                        val stayUrl = if (reqCopy.isHttpAppLink) reqCopy.uri else reqCopy.fallbackUrl
                        if (stayUrl != null) {
                            tabController.suppressAppLinkAndLoadInTab(reqCopy.tabId, stayUrl, reqCopy.packageName)
                        }
                    }
                },
                onConfirmOpen = { alwaysOpen ->
                    val reqCopy = activeExtAppReq
                    clearActiveExtAppReq()
                    if (alwaysOpen && !effectivePrivate) {
                        scope.launch {
                            repository.updateSettings { it.copy(openLinksInApps = OpenLinksInAppsMode.ALWAYS) }
                        }
                    }
                    val fallbackUrl = reqCopy.fallbackUrl
                    if (!reqCopy.hasInstalledApp && fallbackUrl != null) {
                        val tab = activeTab
                        if (tab != null) {
                            tabController.suppressAppLinkAndLoadInTab(tab.id, fallbackUrl, "")
                        } else {
                            openUrlInContext(fallbackUrl, effectivePrivate, homeContainerId)
                        }
                    } else {
                        val launched = onLaunchExternalApp(reqCopy)
                        if (!launched) {
                            if (fallbackUrl != null) {
                                val tab = activeTab
                                if (tab != null) {
                                    tabController.suppressAppLinkAndLoadInTab(tab.id, fallbackUrl, reqCopy.packageName)
                                } else {
                                    openUrlInContext(fallbackUrl, effectivePrivate, homeContainerId)
                                }
                            } else {
                                showNotice("Нет приложения для открытия (${reqCopy.scheme}://)", tone = RufoxNoticeTone.WARN)
                            }
                        }
                    }
                }
            )
        }

        if (!pendingExternalUrl.isNullOrBlank() && stored.settings.askExternalLinkMode) {
            var urlExpanded by remember { mutableStateOf(false) }
            val extDialogApp = remember(pendingExternalUrl) {
                RufoxAppLinkResolver.resolveForUrl(context, pendingExternalUrl, includeHttpAppLinks = true)
            }
            val totalExtRows = if (extDialogApp != null) 3 else 2
            RufoxGlassDialog(
                onDismissRequest = onClearExternalUrl,
                title = { Text("Открыть ссылку в", style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RufoxShapes.Tile)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable { urlExpanded = !urlExpanded }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = RufoxUrlResolver.extractHost(pendingExternalUrl),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = pendingExternalUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (urlExpanded) 6 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        RufoxSegmentedGroup {
                            RufoxSegmentedRow(
                                title = "Обычная вкладка",
                                shape = RufoxShapes.segmented(0, totalExtRows),
                                leadingContent = {
                                    RufoxTabCountIcon(
                                        count = engineState.normalTabCount,
                                        tint = MaterialTheme.colorScheme.primary,
                                        size = 19.dp
                                    )
                                },
                                onClick = {
                                    openUrlInContext(pendingExternalUrl, isPrivate = false, contextId = null)
                                    onClearExternalUrl()
                                }
                            )
                            RufoxSegmentedRow(
                                title = "Инкогнито",
                                shape = RufoxShapes.segmented(1, totalExtRows),
                                icon = RufoxIcons.IncognitoMask,
                                onClick = {
                                    openUrlInContext(pendingExternalUrl, isPrivate = true, contextId = null)
                                    onClearExternalUrl()
                                }
                            )
                            if (extDialogApp != null) {
                                val appTitle = if (extDialogApp.appName.isNotBlank()) {
                                    "Открыть в «${extDialogApp.appName}»"
                                } else {
                                    "Открыть в приложении"
                                }
                                RufoxSegmentedRow(
                                    title = appTitle,
                                    shape = RufoxShapes.segmented(2, totalExtRows),
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    onClick = {
                                        val urlCopy = pendingExternalUrl
                                        onClearExternalUrl()
                                        requestOpenInExternalApp(urlCopy, "")
                                    }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stored.containers.forEach { container ->
                                val c = Color(container.colorArgb)
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.copy(alpha = 0.18f))
                                        .clickable {
                                            openUrlInContext(pendingExternalUrl, isPrivate = false, contextId = container.id)
                                            onClearExternalUrl()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = RufoxIcons.Container,
                                        contentDescription = null,
                                        tint = c,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(text = container.name, style = MaterialTheme.typography.labelMedium, color = c)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    RufoxPillButton(text = "Отмена", primary = false, onClick = onClearExternalUrl)
                }
            )
        }
    }
}

private data class AddressSuggestionItem(
    val title: String,
    val url: String,
    val isBookmark: Boolean,
    val score: Int,
    val timestamp: Long
)

@Composable
private fun TabHistoryBottomSheet(
    visible: Boolean,
    forward: Boolean,
    currentUrl: String,
    entries: List<TabHistoryEntry>,
    hapticsEnabled: Boolean,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val items = remember(entries, currentUrl, forward) {
        TabHistoryNavigationLogic.filteredMenuEntries(entries, currentUrl, forward)
    }
    RufoxFloatingMenuOverlay(
        visible = visible,
        alignment = Alignment.BottomStart,
        bottomPadding = 76.dp,
        onDismiss = onDismiss
    ) {
        Text(
            text = if (forward) "История вперёд" else "История назад",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        if (items.isEmpty()) {
            Text(
                text = "Нет других страниц в истории",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items.forEach { entry ->
                    val host = RufoxUrlResolver.extractHost(entry.url).ifBlank { entry.url }
                    val title = entry.title.ifBlank { host }
                    RufoxFloatingMenuRow(
                        title = title,
                        subtitle = host,
                        hapticsEnabled = hapticsEnabled,
                        leadingContent = {
                            RufoxFaviconIcon(
                                url = entry.url,
                                fallbackText = title.take(2),
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                size = 22.dp,
                                cornerRadius = 6.dp
                            )
                        },
                        onClick = { onSelectIndex(entry.index) }
                    )
                }
            }
        }
    }
}

private data class AddressLongPressAction(
    val title: String,
    val subtitle: String?,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun AddressBarLongPressSheet(
    visible: Boolean,
    fromBrowser: Boolean,
    activeTabUrl: String?,
    clipboardText: String?,
    openInAppLabel: String? = null,
    hapticsEnabled: Boolean,
    onPasteAndGo: (String) -> Unit,
    onPaste: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onOpenInApp: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val liveActions = buildList<AddressLongPressAction> {
        if (!clipboardText.isNullOrBlank()) {
            val isUrlClip = clipboardText.contains("://") ||
                (!clipboardText.any { it.isWhitespace() } && clipboardText.contains('.'))
            val pasteGoTitle = if (isUrlClip) "Вставить и перейти" else "Вставить и найти"
            add(
                AddressLongPressAction(
                    title = pasteGoTitle,
                    subtitle = "Из буфера: ${clipboardText.take(64)}",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew
                ) { onPasteAndGo(clipboardText) }
            )
            add(AddressLongPressAction("Вставить", null, Icons.Rounded.ContentPaste) { onPaste(clipboardText) })
        }
        if (fromBrowser && !activeTabUrl.isNullOrBlank()) {
            val host = RufoxUrlResolver.extractHost(activeTabUrl).ifBlank { activeTabUrl }
            if (openInAppLabel != null && onOpenInApp != null) {
                val appTitle = if (openInAppLabel.isNotBlank()) "Открыть в «$openInAppLabel»" else "Открыть в приложении"
                add(AddressLongPressAction(appTitle, host, Icons.AutoMirrored.Rounded.OpenInNew) { onOpenInApp(activeTabUrl) })
            }
            add(AddressLongPressAction("Копировать ссылку", host, Icons.Rounded.ContentCopy) { onCopyUrl(activeTabUrl) })
            add(AddressLongPressAction("Поделиться ссылкой", null, Icons.Rounded.Share) { onShareUrl(activeTabUrl) })
        }
    }
    var cachedActions by remember { mutableStateOf<List<AddressLongPressAction>>(emptyList()) }
    var cachedFromBrowser by remember { mutableStateOf(fromBrowser) }
    if (visible && liveActions.isNotEmpty()) {
        cachedActions = liveActions
        cachedFromBrowser = fromBrowser
    }
    val renderActions = if (visible) liveActions else cachedActions
    val effectiveVisible = visible && liveActions.isNotEmpty()
    RufoxFloatingMenuOverlay(
        visible = effectiveVisible,
        alignment = Alignment.BottomCenter,
        bottomPadding = if (cachedFromBrowser) 124.dp else 76.dp,
        onDismiss = onDismiss
    ) {
        renderActions.forEach { item ->
            RufoxFloatingMenuRow(
                title = item.title,
                subtitle = item.subtitle,
                icon = item.icon,
                hapticsEnabled = hapticsEnabled,
                onClick = item.onClick
            )
        }
    }
}

@Composable
private fun AddressInputOverlay(
    initialText: String,
    engine: SearchEngineConfig,
    enabledEngines: List<SearchEngineConfig>,
    bookmarks: List<RufoxBookmark>,
    history: List<RufoxHistoryItem>,
    hapticsEnabled: Boolean,
    onSelectEngine: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var textFieldValue by remember(initialText) {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = if (initialText.isNotEmpty()) TextRange(0, initialText.length) else TextRange.Zero
            )
        )
    }
    val text = textFieldValue.text
    var userEdited by remember(initialText) { mutableStateOf(false) }
    var enginePickerExpanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val suggestions = remember(text, userEdited, initialText, bookmarks, history) {
        val q = text.trim().lowercase(Locale.ROOT)
        if (q.isEmpty() || (!userEdited && initialText.isNotBlank() && text == initialText)) {
            emptyList()
        } else {
            val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
            val byUrl = LinkedHashMap<String, AddressSuggestionItem>()

            fun consider(title: String, url: String, isBookmark: Boolean, timestamp: Long) {
                val titleLower = title.lowercase(Locale.ROOT)
                val urlLower = url.lowercase(Locale.ROOT)
                val hostLower = RufoxUrlResolver.extractHost(url).lowercase(Locale.ROOT)
                val cleanHost = hostLower.removePrefix("www.")
                if (tokens.any { token -> !titleLower.contains(token) && !urlLower.contains(token) && !hostLower.contains(token) }) {
                    return
                }
                val score = when {
                    cleanHost.startsWith(q) || hostLower.startsWith(q) -> 0
                    titleLower.startsWith(q) -> 1
                    cleanHost.contains(q) || titleLower.split(' ', '-', '_', '.', '/').any { it.startsWith(q) } -> 2
                    else -> 3
                }
                val existing = byUrl[url]
                if (existing == null ||
                    score < existing.score ||
                    (score == existing.score && isBookmark && !existing.isBookmark) ||
                    (score == existing.score && isBookmark == existing.isBookmark && timestamp > existing.timestamp)
                ) {
                    byUrl[url] = AddressSuggestionItem(
                        title = title.ifBlank { cleanHost.ifBlank { url } },
                        url = url,
                        isBookmark = isBookmark,
                        score = score,
                        timestamp = timestamp
                    )
                }
            }

            bookmarks.forEach { consider(it.title, it.url, isBookmark = true, timestamp = it.createdAt) }
            history.forEach { consider(it.title, it.url, isBookmark = false, timestamp = it.visitedAt) }

            byUrl.values
                .sortedWith(
                    compareBy<AddressSuggestionItem> { it.score }
                        .thenByDescending { it.isBookmark }
                        .thenByDescending { it.timestamp }
                )
                .take(8)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
            ) {
                if (enginePickerExpanded) {
                    item {
                        RufoxSegmentedGroup {
                            enabledEngines.forEachIndexed { idx, candidate ->
                                val selected = candidate.id == engine.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RufoxShapes.segmented(idx, enabledEngines.size))
                                        .background(if (selected) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
                                        .clickable {
                                            onSelectEngine(candidate.id)
                                            enginePickerExpanded = false
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RufoxFaviconIcon(
                                        url = candidate.searchTemplate.replace("{query}", ""),
                                        fallbackText = candidate.shortLabel,
                                        fallbackColor = MaterialTheme.colorScheme.primary,
                                        size = 24.dp,
                                        cornerRadius = 7.dp
                                    )
                                    Text(
                                        text = candidate.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(suggestions, key = { _, item -> item.url }) { idx, item ->
                        RufoxSegmentedRow(
                            title = item.title,
                            subtitle = item.url,
                            shape = RufoxShapes.segmented(idx, suggestions.size),
                            hapticsEnabled = hapticsEnabled,
                            leadingContent = {
                                RufoxFaviconIcon(
                                    url = item.url,
                                    fallbackText = item.title.take(2),
                                    fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    size = 24.dp,
                                    cornerRadius = 7.dp
                                )
                            },
                            trailing = {
                                Icon(
                                    imageVector = if (item.isBookmark) Icons.Rounded.Bookmark else Icons.Rounded.History,
                                    contentDescription = if (item.isBookmark) "Закладка" else "История",
                                    tint = if (item.isBookmark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = { onSubmit(item.url) }
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(start = 6.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { enginePickerExpanded = !enginePickerExpanded }
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            RufoxFaviconIcon(
                                url = engine.searchTemplate.replace("{query}", ""),
                                fallbackText = engine.shortLabel,
                                fallbackColor = MaterialTheme.colorScheme.primary,
                                size = 22.dp,
                                cornerRadius = 11.dp
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Выбрать поисковик",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (text.isEmpty()) {
                                Text(
                                    text = "Поиск в ${engine.name} или адрес",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = { next ->
                                    val changedText = next.text != textFieldValue.text
                                    textFieldValue = next
                                    if (changedText) {
                                        userEdited = next.text.isNotEmpty()
                                        enginePickerExpanded = false
                                    }
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        if (text.isNotBlank()) onSubmit(text)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }
                        if (text.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        textFieldValue = TextFieldValue("")
                                        userEdited = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Очистить строку",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    RufoxCircleButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        hapticsEnabled = hapticsEnabled,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun RufoxAppLinkPreviewDialog(
    request: ExternalAppRequest,
    isPrivate: Boolean,
    showAlwaysCheckbox: Boolean,
    hapticsEnabled: Boolean,
    onDismissOrStay: (stayInBrowser: Boolean) -> Unit,
    onConfirmOpen: (alwaysOpen: Boolean) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val colors = MaterialTheme.colorScheme
    val appIconBitmap = remember(request.packageName) {
        if (request.packageName.isNotBlank()) {
            RufoxAppLinkResolver.loadAppIconBitmap(context, request.packageName)
        } else {
            null
        }
    }
    var detailsExpanded by remember(request.uri, request.packageName) { mutableStateOf(false) }
    var alwaysOpenChecked by remember(request.uri, request.packageName) { mutableStateOf(false) }
    val sourceDomain = remember(request.sourceUrl, request.triggerHost) {
        val raw = request.triggerHost.ifBlank {
            request.sourceUrl.takeIf { it.isNotBlank() }?.let { RufoxUrlResolver.extractHost(it) }.orEmpty()
        }
        raw.removePrefix("www.")
    }
    val browserUrl = remember(request.isHttpAppLink, request.uri, request.fallbackUrl) {
        val rawFallback = request.fallbackUrl
        when {
            request.isHttpAppLink -> request.uri
            !rawFallback.isNullOrBlank() -> rawFallback
            else -> null
        }
    }
    val canStayInBrowser = !request.isManualPrompt && browserUrl != null
    val titleText = if (request.appName.isNotBlank()) {
        "Открыть ссылку в приложении ${request.appName}?"
    } else {
        "Открыть ссылку в другом приложении?"
    }
    val subtitleText = buildString {
        if (sourceDomain.isNotBlank()) {
            append("Ссылка с $sourceDomain")
        }
        if (isPrivate) {
            if (isNotEmpty()) append(" · ")
            append("вне Инкогнито")
        }
    }

    RufoxGlassDialog(
        onDismissRequest = { onDismissOrStay(canStayInBrowser) },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (appIconBitmap != null) colors.surfaceContainerHigh else ext.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    if (appIconBitmap != null) {
                        Image(
                            bitmap = appIconBitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitleText.isNotBlank()) {
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val previewHost = RufoxUrlResolver.extractHost(request.uri)
                    if (previewHost.isNotBlank()) {
                        Text(
                            text = previewHost,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = request.uri,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp)),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceContainer)
                            .clickable {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                detailsExpanded = !detailsExpanded
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (detailsExpanded) "Скрыть подробности" else "Показать подробности",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface
                        )
                        Icon(
                            imageVector = if (detailsExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = detailsExpanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (request.sourceUrl.isNotBlank()) {
                                AppLinkPreviewDetailRow(
                                    label = "URL источника",
                                    value = request.sourceUrl,
                                    maxLines = 4
                                )
                            }
                            AppLinkPreviewDetailRow(
                                label = "URL назначения",
                                value = request.uri,
                                maxLines = 4
                            )
                            AppLinkPreviewDetailRow(
                                label = "URL при открытии в Rufox",
                                value = browserUrl ?: "Нет",
                                maxLines = 3
                            )
                            if (request.packageName.isNotBlank()) {
                                AppLinkPreviewDetailRow(
                                    label = "Уникальный идентификатор",
                                    value = request.packageName,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (showAlwaysCheckbox) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                alwaysOpenChecked = !alwaysOpenChecked
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = alwaysOpenChecked,
                            onCheckedChange = { checked ->
                                RufoxHaptics.tap(view, hapticsEnabled)
                                alwaysOpenChecked = checked
                            }
                        )
                        Text(
                            text = "Всегда открывать ссылки в приложениях",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        dismissButton = {
            RufoxPillButton(
                text = if (canStayInBrowser) "Остаться в Rufox" else "Отмена",
                primary = false,
                hapticsEnabled = hapticsEnabled
            ) {
                onDismissOrStay(canStayInBrowser)
            }
        },
        confirmButton = {
            RufoxPillButton(
                text = if (!request.hasInstalledApp && request.fallbackUrl != null) "На сайте" else "Открыть",
                hapticsEnabled = hapticsEnabled
            ) {
                onConfirmOpen(alwaysOpenChecked)
            }
        }
    )
}

@Composable
private fun AppLinkPreviewDetailRow(
    label: String,
    value: String,
    maxLines: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}
