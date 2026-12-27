package org.rufox.next

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoRuntime
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.RufoxTheme
import org.rufox.next.core.gecko.BrowserEngineState
import org.rufox.next.core.gecko.RufoxGeckoRuntime
import org.rufox.next.core.gecko.RufoxTabController
import org.rufox.next.core.model.ContextMenuData
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.ImportPreviewStats
import org.rufox.next.core.model.InstalledExtensionInfo
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.PendingExtensionInstallPrompt
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.SearchEngineConfig
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.TabsViewMode
import org.rufox.next.core.model.TrackingProtectionLevel
import org.rufox.next.core.storage.RufoxBackupCrypto
import org.rufox.next.core.storage.RufoxPreferencesRepository
import org.rufox.next.core.storage.StoredBrowserData
import org.rufox.next.feature.browser.BrowserScreen
import org.rufox.next.feature.browser.RufoxContextMenuSheet
import org.rufox.next.feature.browser.RufoxMenuBottomSheet
import org.rufox.next.feature.browser.RufoxSiteInfoSheet
import org.rufox.next.feature.home.HomeScreen
import org.rufox.next.feature.settings.AboutScreen
import org.rufox.next.feature.settings.AppearanceSectionScreen
import org.rufox.next.feature.settings.BackupScreen
import org.rufox.next.feature.settings.BookmarksScreen
import org.rufox.next.feature.settings.ContainersScreen
import org.rufox.next.feature.settings.CookiesScreen
import org.rufox.next.feature.settings.DataSectionScreen
import org.rufox.next.feature.settings.DnsSettingsScreen
import org.rufox.next.feature.settings.DownloadsSettingsScreen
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
import org.rufox.next.feature.tabs.SideTabDrawerOverlay
import org.rufox.next.feature.tabs.TabsScreen
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.UUID

private sealed interface AppRoute {
    data object Home : AppRoute
    data object Browser : AppRoute
    data object Tabs : AppRoute
    data class Settings(val destination: SettingsDestination) : AppRoute
}

@Composable
fun RufoxAppRoot(
    runtime: GeckoRuntime,
    stored: StoredBrowserData,
    engineState: BrowserEngineState,
    repository: RufoxPreferencesRepository,
    tabController: RufoxTabController,
    pendingExternalUrl: String?,
    launchAction: String?,
    contextMenuData: ContextMenuData?,
    extensionPrompt: PendingExtensionInstallPrompt?,
    onClearExternalUrl: () -> Unit,
    onClearLaunchAction: () -> Unit,
    onClearContextMenu: () -> Unit,
    onClearExtensionPrompt: () -> Unit,
    onUpdateSecureScreen: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val backStack = remember { mutableStateListOf<AppRoute>(AppRoute.Home) }
    val currentRoute = backStack.last()
    val scrollStates = remember { mutableMapOf<SettingsDestination, LazyListState>() }
    var lastNavDepth by remember { mutableStateOf(1) }

    var restoredRouteApplied by remember { mutableStateOf(false) }
    var homeIsPrivate by remember { mutableStateOf(false) }
    var homeContainerId by remember { mutableStateOf<String?>(null) }
    var activeTabsPage by remember { mutableStateOf(TabsPage.NORMAL) }
    var menuOpen by remember { mutableStateOf(false) }
    var sideDrawerOpen by remember { mutableStateOf(false) }
    var addressEditorOpen by remember { mutableStateOf(false) }
    var siteInfoOpen by remember { mutableStateOf(false) }
    var findBarOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findMatchText by remember { mutableStateOf("") }
    var containerPickerUrl by remember { mutableStateOf<String?>(null) }

    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    var pendingRawImportJson by remember { mutableStateOf<String?>(null) }
    var needsImportPassword by remember { mutableStateOf(false) }
    var parsedImportPayload by remember { mutableStateOf<RufoxBackupPayload?>(null) }
    var importPreviewStats by remember { mutableStateOf<ImportPreviewStats?>(null) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var cookieStatus by remember { mutableStateOf<String?>(null) }

    var installedExtensions by remember { mutableStateOf<List<InstalledExtensionInfo>>(emptyList()) }
    var extensionStatus by remember { mutableStateOf<String?>(null) }

    val activeTab = engineState.activeTab
    val activeEngine = stored.settings.search.activeEngine()
    val effectivePrivate = when (currentRoute) {
        AppRoute.Browser -> activeTab?.isPrivate ?: homeIsPrivate
        AppRoute.Tabs -> activeTabsPage == TabsPage.INCOGNITO
        else -> homeIsPrivate
    }

    fun stateFor(dest: SettingsDestination): LazyListState {
        return scrollStates.getOrPut(dest) { LazyListState() }
    }

    LaunchedEffect(stored.isLoaded, engineState.activeTabId) {
        if (!restoredRouteApplied && stored.isLoaded) {
            if (stored.savedSession.tabs.isEmpty()) {
                restoredRouteApplied = true
            } else if (engineState.activeTabId != null) {
                restoredRouteApplied = true
                if (launchAction == null && pendingExternalUrl == null && backStack.lastOrNull() != AppRoute.Browser) {
                    backStack.add(AppRoute.Browser)
                }
            }
        }
    }

    LaunchedEffect(effectivePrivate, stored.settings.blockIncognitoScreenshots) {
        onUpdateSecureScreen(effectivePrivate && stored.settings.blockIncognitoScreenshots)
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute == AppRoute.Settings(SettingsDestination.EXTENSIONS)) {
            RufoxGeckoRuntime.listInstalledExtensions(runtime) { list ->
                installedExtensions = list
            }
        }
    }

    fun navigate(route: AppRoute) {
        if (backStack.lastOrNull() != route) {
            lastNavDepth = backStack.size
            backStack.add(route)
        }
    }

    fun navigateBack(): Boolean {
        return if (backStack.size > 1) {
            lastNavDepth = backStack.size
            backStack.removeAt(backStack.lastIndex)
            true
        } else {
            false
        }
    }

    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("URL", text))
    }

    fun shareText(text: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Поделиться ссылкой"))
    }

    fun openUrlInContext(rawInput: String, isPrivate: Boolean, contextId: String?) {
        val resolved = RufoxUrlResolver.resolveInput(rawInput, activeEngine)
        val effectiveContextId = when {
            isPrivate -> null
            contextId != null -> contextId
            else -> RufoxUrlResolver.findAutoContainerId(resolved, stored.containers)
        }
        tabController.openNewTab(
            url = resolved,
            isPrivate = isPrivate,
            contextId = effectiveContextId,
            desktopMode = stored.settings.sitePermissions.alwaysDesktopSite,
            select = true
        )
        if (backStack.lastOrNull() != AppRoute.Browser) {
            lastNavDepth = backStack.size
            backStack.add(AppRoute.Browser)
        }
    }

    LaunchedEffect(launchAction) {
        when (launchAction) {
            MainActivity.ACTION_NEW_TAB -> {
                homeIsPrivate = false
                homeContainerId = null
                backStack.clear()
                backStack.add(AppRoute.Home)
                addressEditorOpen = true
                onClearLaunchAction()
            }
            MainActivity.ACTION_NEW_PRIVATE_TAB -> {
                homeIsPrivate = true
                homeContainerId = null
                backStack.clear()
                backStack.add(AppRoute.Home)
                addressEditorOpen = true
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
        pendingExportPassword = null
        if (uri != null) {
            val payload = RufoxBackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                settings = stored.settings,
                containers = stored.containers,
                homeFolders = stored.homeFolders,
                homeShortcuts = stored.homeShortcuts,
                bookmarks = stored.bookmarks
            )
            backupStatus = "Шифрование и экспорт…"
            scope.launch {
                runCatching {
                    val outJson = withContext(Dispatchers.Default) {
                        RufoxBackupCrypto.exportToJson(payload, passwordCopy)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(outJson.toByteArray(StandardCharsets.UTF_8))
                        } ?: error("Не удалось записать файл")
                    }
                    backupStatus = if (passwordCopy.isNullOrEmpty()) "Экспорт завершён (JSON)" else "Экспорт завершён (AES-256-GCM)"
                }.onFailure {
                    backupStatus = "Ошибка экспорта: ${it.localizedMessage}"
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
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                            ?: error("Пустой файл")
                    }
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
                            existingShortcuts = stored.homeShortcuts
                        )
                        backupStatus = null
                    }
                }.onFailure {
                    backupStatus = "Ошибка чтения файла: ${it.localizedMessage}"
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
                    extensionStatus = "Установка расширения…"
                    RufoxGeckoRuntime.installExtensionFromUri(
                        runtime = runtime,
                        uri = tempFile.toURI().toString(),
                        onSuccess = { ext ->
                            tempFile.delete()
                            extensionStatus = "Установлено: ${ext.name}"
                            RufoxGeckoRuntime.listInstalledExtensions(runtime) { installedExtensions = it }
                        },
                        onError = { err ->
                            tempFile.delete()
                            extensionStatus = err
                        }
                    )
                }.onFailure {
                    extensionStatus = "Ошибка файла: ${it.localizedMessage}"
                }
            }
        }
    }

    BackHandler(
        enabled = addressEditorOpen || findBarOpen || sideDrawerOpen || menuOpen || siteInfoOpen ||
            contextMenuData != null || containerPickerUrl != null ||
            (currentRoute == AppRoute.Browser && activeTab?.canGoBack == true) ||
            backStack.size > 1
    ) {
        when {
            addressEditorOpen -> addressEditorOpen = false
            findBarOpen -> {
                findBarOpen = false
                findQuery = ""
                findMatchText = ""
                tabController.clearFindInPage()
            }
            sideDrawerOpen -> sideDrawerOpen = false
            menuOpen -> menuOpen = false
            siteInfoOpen -> siteInfoOpen = false
            contextMenuData != null -> onClearContextMenu()
            containerPickerUrl != null -> containerPickerUrl = null
            currentRoute == AppRoute.Browser && tabController.goBack() -> Unit
            else -> navigateBack()
        }
    }

    RufoxTheme(
        themeMode = stored.settings.themeMode,
        isIncognito = effectivePrivate
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            if (activeTab != null) {
                BrowserScreen(
                    activeTab = activeTab,
                    activeSession = tabController.getSession(activeTab.id),
                    containers = stored.containers,
                    tabCount = engineState.normalTabCount,
                    swipeEnabled = stored.settings.swipeToolbarToSwitchTabs,
                    hapticsEnabled = stored.settings.hapticsEnabled,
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
                    onGoBack = {
                        if (!tabController.goBack()) {
                            navigateBack()
                        }
                    },
                    onGoForward = { tabController.goForward() },
                    onReloadOrStop = { tabController.reloadOrStop() },
                    onOpenNewTab = { navigate(AppRoute.Home) },
                    onOpenTabs = {
                        activeTabsPage = when {
                            activeTab.isPrivate -> TabsPage.INCOGNITO
                            activeTab.contextId != null -> TabsPage.CONTAINERS
                            else -> TabsPage.NORMAL
                        }
                        navigate(AppRoute.Tabs)
                    },
                    onOpenMenu = { menuOpen = true },
                    onOpenSideDrawer = { sideDrawerOpen = true },
                    onOpenAddressEdit = { addressEditorOpen = true },
                    onOpenSiteInfo = { siteInfoOpen = true },
                    onSwipeTab = { delta -> tabController.swipeAdjacentTab(delta) }
                )
            }

            val isForward = backStack.size >= lastNavDepth
            AnimatedContent(
                targetState = currentRoute,
                transitionSpec = {
                    if (targetState == AppRoute.Browser || initialState == AppRoute.Browser) {
                        fadeIn(RufoxMotion.effectsSpec(170)) togetherWith fadeOut(RufoxMotion.effectsSpec(140))
                    } else if (isForward) {
                        (slideInHorizontally(RufoxMotion.effectsSpec(200)) { it / 10 } + fadeIn(RufoxMotion.effectsSpec(180))) togetherWith
                            (slideOutHorizontally(RufoxMotion.effectsSpec(180)) { -it / 16 } + fadeOut(RufoxMotion.effectsSpec(130)))
                    } else {
                        (slideInHorizontally(RufoxMotion.effectsSpec(200)) { -it / 10 } + fadeIn(RufoxMotion.effectsSpec(180))) togetherWith
                            (slideOutHorizontally(RufoxMotion.effectsSpec(180)) { it / 16 } + fadeOut(RufoxMotion.effectsSpec(130)))
                    }
                },
                label = "rufoxRouteTransition"
            ) { route ->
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
                        HomeScreen(
                            settings = stored.settings,
                            folders = stored.homeFolders,
                            shortcuts = stored.homeShortcuts,
                            tabCount = engineState.normalTabCount,
                            onOpenUrl = { url -> openUrlInContext(url, homeIsPrivate, homeContainerId) },
                            onSelectSearchEngine = { engineId ->
                                scope.launch {
                                    repository.updateSettings {
                                        it.copy(search = it.search.copy(defaultEngineId = engineId))
                                    }
                                }
                            },
                            onOpenAddressInput = { addressEditorOpen = true },
                            onOpenTabs = {
                                activeTabsPage = when {
                                    homeIsPrivate -> TabsPage.INCOGNITO
                                    homeContainerId != null -> TabsPage.CONTAINERS
                                    else -> TabsPage.NORMAL
                                }
                                navigate(AppRoute.Tabs)
                            },
                            onOpenMenu = { menuOpen = true },
                            onUpdateScale = { pct ->
                                scope.launch { repository.updateSettings { it.copy(homeTileScalePercent = pct) } }
                            },
                            onUpdateBookmarkSync = { sync ->
                                scope.launch { repository.updateSettings { it.copy(syncHomeWithBookmarks = sync) } }
                            },
                            onMoveShortcutToFolder = { scId, targetFolderId ->
                                scope.launch {
                                    repository.updateHome(
                                        transformFolders = { it },
                                        transformShortcuts = { list ->
                                            list.map { if (it.id == scId) it.copy(folderId = targetFolderId) else it }
                                        }
                                    )
                                }
                            },
                            onReorderShortcut = { draggedId, targetId, insertAfter ->
                                scope.launch {
                                    repository.updateHome(
                                        transformFolders = { it },
                                        transformShortcuts = { list ->
                                            val root = list.filter { it.folderId == null }.toMutableList()
                                            val inFolders = list.filter { it.folderId != null }
                                            val fromIdx = root.indexOfFirst { it.id == draggedId }
                                            if (fromIdx in root.indices) {
                                                val moved = root.removeAt(fromIdx)
                                                val targetIdx = root.indexOfFirst { it.id == targetId }
                                                if (targetIdx in root.indices) {
                                                    val insertIdx = (if (insertAfter) targetIdx + 1 else targetIdx).coerceIn(0, root.size)
                                                    root.add(insertIdx, moved)
                                                } else {
                                                    root.add(moved)
                                                }
                                            }
                                            root + inFolders
                                        }
                                    )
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
                                    repository.updateHome(
                                        transformFolders = { it },
                                        transformShortcuts = { list -> list.filterNot { it.id == scId } }
                                    )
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
                        TabsScreen(
                            tabs = engineState.tabs,
                            groups = engineState.groups,
                            containers = stored.containers,
                            activeTabId = engineState.activeTabId,
                            activePage = activeTabsPage,
                            viewMode = stored.settings.tabsViewMode,
                            hapticsEnabled = stored.settings.hapticsEnabled,
                            onSelectPage = { activeTabsPage = it },
                            onToggleViewMode = {
                                val next = if (stored.settings.tabsViewMode == TabsViewMode.LIST) TabsViewMode.GRID else TabsViewMode.LIST
                                scope.launch { repository.updateSettings { it.copy(tabsViewMode = next) } }
                            },
                            onSelectTab = { id ->
                                tabController.selectTab(id)
                                navigate(AppRoute.Browser)
                            },
                            onCloseTab = { id -> tabController.closeTab(id) },
                            onCreateTab = {
                                homeIsPrivate = activeTabsPage == TabsPage.INCOGNITO
                                homeContainerId = if (activeTabsPage == TabsPage.CONTAINERS) stored.containers.firstOrNull()?.id else null
                                navigate(AppRoute.Home)
                            },
                            onCreateGroup = {
                                val isPriv = activeTabsPage == TabsPage.INCOGNITO
                                val ctxId = if (activeTabsPage == TabsPage.CONTAINERS) {
                                    engineState.tabs.firstOrNull { !it.isPrivate && it.contextId != null }?.contextId
                                } else {
                                    null
                                }
                                tabController.createGroupFromActiveOrFirst(isPriv, ctxId)
                            },
                            onCreateGroupForTab = { tid -> tabController.createGroupForTab(tid) },
                            onMoveTabToGroup = { tid, gid -> tabController.addTabToGroup(tid, gid) },
                            onReorderTab = { dragId, targetId, after -> tabController.reorderTab(dragId, targetId, after) },
                            onToggleGroupCollapse = { gid -> tabController.toggleGroupCollapsed(gid) },
                            onRenameGroup = { gid, name -> tabController.renameGroup(gid, name) },
                            onUngroup = { gid -> tabController.ungroup(gid) },
                            onDeleteGroup = { gid -> tabController.deleteGroupAndTabs(gid) }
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
                                onOpenAboutConfig = { openUrlInContext("about:config", isPrivate = false, contextId = null) },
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
                                onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.DATA_SECTION -> DataSectionScreen(
                                settings = stored.settings,
                                listState = listState,
                                onNavigate = { target -> navigate(AppRoute.Settings(target)) },
                                onOpenAboutConfig = { openUrlInContext("about:config", isPrivate = false, contextId = null) },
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
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.SITE_PERMISSIONS -> SitePermissionsScreen(
                                settings = stored.settings,
                                listState = listState,
                                onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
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
                            SettingsDestination.COOKIES -> {
                                val cookieDomains = remember(stored.history, engineState.tabs) {
                                    (engineState.tabs.map { it.url } + stored.history.map { it.url })
                                        .mapNotNull { RufoxUrlResolver.extractHost(it).takeIf { h -> h.contains('.') } }
                                        .distinct()
                                }
                                CookiesScreen(
                                    domains = cookieDomains,
                                    statusMessage = cookieStatus,
                                    listState = listState,
                                    hapticsEnabled = stored.settings.hapticsEnabled,
                                    onClearDomainCookies = { host ->
                                        RufoxGeckoRuntime.clearCookiesForHost(runtime, host) {
                                            cookieStatus = "Cookie очищены: $host"
                                        }
                                    },
                                    onClearAllCookies = {
                                        RufoxGeckoRuntime.clearAllCookies(runtime) {
                                            cookieStatus = "Все cookie и хранилища очищены"
                                        }
                                    },
                                    onBack = {
                                        cookieStatus = null
                                        navigateBack()
                                    }
                                )
                            }
                            SettingsDestination.CONTAINERS -> ContainersScreen(
                                containers = stored.containers,
                                tabCountByContainer = engineState.tabs
                                    .filter { !it.isPrivate && it.contextId != null }
                                    .groupingBy { it.contextId.orEmpty() }
                                    .eachCount(),
                                listState = listState,
                                hapticsEnabled = stored.settings.hapticsEnabled,
                                onAddContainer = { name ->
                                    val color = RufoxDefaults.groupPalette[stored.containers.size % RufoxDefaults.groupPalette.size]
                                    val newContainer = RufoxContainer(
                                        id = "rufox-container-${UUID.randomUUID().toString().take(8)}",
                                        name = name,
                                        colorArgb = color,
                                        iconKey = "grid"
                                    )
                                    scope.launch { repository.updateContainers { it + newContainer } }
                                },
                                onDeleteContainer = { cid ->
                                    tabController.closeTabsInContainer(cid)
                                    RufoxGeckoRuntime.clearContainerData(runtime, cid)
                                    if (homeContainerId == cid) homeContainerId = null
                                    scope.launch { repository.updateContainers { list -> list.filterNot { it.id == cid } } }
                                },
                                onSelectContainerMode = { container ->
                                    homeIsPrivate = false
                                    homeContainerId = container.id
                                    navigate(AppRoute.Home)
                                },
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.DOWNLOADS -> DownloadsSettingsScreen(
                                settings = stored.settings,
                                listState = listState,
                                onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.BACKUP -> BackupScreen(
                                listState = listState,
                                hapticsEnabled = stored.settings.hapticsEnabled,
                                previewStats = importPreviewStats,
                                statusMessage = backupStatus,
                                onRequestExport = { password ->
                                    pendingExportPassword = password
                                    createBackupLauncher.launch("rufox-backup.json")
                                },
                                onRequestPickImport = {
                                    openBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onConfirmImport = {
                                    parsedImportPayload?.let { payload ->
                                        scope.launch {
                                            repository.applyBackupImport(payload)
                                            backupStatus = "Импорт успешно выполнен"
                                            parsedImportPayload = null
                                            importPreviewStats = null
                                        }
                                    }
                                },
                                onCancelImportPreview = {
                                    parsedImportPayload = null
                                    importPreviewStats = null
                                },
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.EXTENSIONS -> ExtensionsScreen(
                                extensions = installedExtensions,
                                statusMessage = extensionStatus,
                                listState = listState,
                                hapticsEnabled = stored.settings.hapticsEnabled,
                                onOpenAmoCatalog = {
                                    openUrlInContext("https://addons.mozilla.org/ru/android/", isPrivate = false, contextId = null)
                                },
                                onPickXpiFile = {
                                    pickXpiLauncher.launch(arrayOf("application/x-xpinstall", "application/zip", "*/*"))
                                },
                                onInstallFromUrl = { url ->
                                    extensionStatus = "Загрузка и установка…"
                                    RufoxGeckoRuntime.installExtensionFromUri(
                                        runtime = runtime,
                                        uri = url,
                                        onSuccess = { ext ->
                                            extensionStatus = "Установлено: ${ext.name}"
                                            RufoxGeckoRuntime.listInstalledExtensions(runtime) { installedExtensions = it }
                                        },
                                        onError = { err -> extensionStatus = err }
                                    )
                                },
                                onToggleExtension = { extId, nextEnabled ->
                                    RufoxGeckoRuntime.setExtensionEnabledById(runtime, extId, nextEnabled) {
                                        RufoxGeckoRuntime.listInstalledExtensions(runtime) { installedExtensions = it }
                                    }
                                },
                                onUninstallExtension = { extId ->
                                    RufoxGeckoRuntime.uninstallExtensionById(runtime, extId) {
                                        extensionStatus = "Расширение удалено"
                                        RufoxGeckoRuntime.listInstalledExtensions(runtime) { installedExtensions = it }
                                    }
                                },
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.ABOUT -> AboutScreen(
                                versionName = BuildConfig.VERSION_NAME,
                                listState = listState,
                                hapticsEnabled = stored.settings.hapticsEnabled,
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.BOOKMARKS -> BookmarksScreen(
                                bookmarks = stored.bookmarks,
                                listState = listState,
                                hapticsEnabled = stored.settings.hapticsEnabled,
                                onOpenUrl = { url -> openUrlInContext(url, homeIsPrivate, homeContainerId) },
                                onDeleteBookmark = { id ->
                                    scope.launch { repository.updateBookmarks { list -> list.filterNot { it.id == id } } }
                                },
                                onBack = { navigateBack() }
                            )
                            SettingsDestination.HISTORY -> HistoryScreen(
                                history = stored.history,
                                listState = listState,
                                hapticsEnabled = stored.settings.hapticsEnabled,
                                onOpenUrl = { url -> openUrlInContext(url, homeIsPrivate, homeContainerId) },
                                onClearHistoryRange = { range ->
                                    val cutoff = range.cutoffMillis(System.currentTimeMillis())
                                    scope.launch { repository.clearHistorySince(cutoff) }
                                },
                                onBack = { navigateBack() }
                            )
                        }
                    }
                }
                    }
                }
            }

            SideTabDrawerOverlay(
                visible = sideDrawerOpen,
                tabs = engineState.tabs,
                groups = engineState.groups,
                containers = stored.containers,
                activeTabId = engineState.activeTabId,
                viewMode = stored.settings.tabsViewMode,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onDismiss = { sideDrawerOpen = false },
                onSelectTab = { id -> tabController.selectTab(id) },
                onCloseTab = { id -> tabController.closeTab(id) },
                onToggleViewMode = {
                    val next = if (stored.settings.tabsViewMode == TabsViewMode.LIST) TabsViewMode.GRID else TabsViewMode.LIST
                    scope.launch { repository.updateSettings { it.copy(tabsViewMode = next) } }
                },
                onCreateTab = { isPriv, ctxId ->
                    homeIsPrivate = isPriv
                    homeContainerId = ctxId
                    navigate(AppRoute.Home)
                },
                onCreateGroup = { isPriv, ctxId ->
                    tabController.createGroupFromActiveOrFirst(isPriv, ctxId)
                },
                onCreateGroupForTab = { tid -> tabController.createGroupForTab(tid) },
                onMoveTabToGroup = { tid, gid -> tabController.addTabToGroup(tid, gid) },
                onReorderTab = { dragId, targetId, after -> tabController.reorderTab(dragId, targetId, after) },
                onToggleGroupCollapse = { gid -> tabController.toggleGroupCollapsed(gid) },
                onRenameGroup = { gid, name -> tabController.renameGroup(gid, name) },
                onUngroup = { gid -> tabController.ungroup(gid) },
                onDeleteGroup = { gid -> tabController.deleteGroupAndTabs(gid) }
            )

            if (addressEditorOpen) {
                AddressInputOverlay(
                    initialText = if (currentRoute == AppRoute.Browser) activeTab?.url.orEmpty() else "",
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
                        addressEditorOpen = false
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
                    onDismiss = { addressEditorOpen = false }
                )
            }
        }

        if (menuOpen) {
            val isBookmarked = activeTab != null && stored.bookmarks.any { it.url == activeTab.url }
            RufoxMenuBottomSheet(
                activeTab = activeTab,
                isBookmarked = isBookmarked,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onDismiss = { menuOpen = false },
                onCopyUrl = { copyToClipboard(it) },
                onShareUrl = { shareText(it) },
                onToggleBookmark = {
                    val tab = activeTab ?: return@RufoxMenuBottomSheet
                    scope.launch {
                        val existed = stored.bookmarks.any { it.url == tab.url }
                        repository.updateBookmarks { list ->
                            if (list.any { it.url == tab.url }) {
                                list.filterNot { it.url == tab.url }
                            } else {
                                listOf(
                                    RufoxBookmark(
                                        id = UUID.randomUUID().toString(),
                                        title = tab.title,
                                        url = tab.url,
                                        createdAt = System.currentTimeMillis()
                                    )
                                ) + list
                            }
                        }
                        if (stored.settings.syncHomeWithBookmarks) {
                            repository.updateHome(
                                transformFolders = { it },
                                transformShortcuts = { list ->
                                    if (existed) {
                                        list.filterNot { it.url == tab.url }
                                    } else if (list.none { it.url == tab.url }) {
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
                    }
                },
                onToggleDesktopTab = { tabController.toggleDesktopModeForActiveTab() },
                onTranslatePage = {
                    tabController.translateActiveTab(stored.settings.translator) { }
                },
                onFindInPage = {
                    if (currentRoute != AppRoute.Browser && activeTab != null) {
                        navigate(AppRoute.Browser)
                    }
                    findBarOpen = true
                },
                onOpenBookmarks = { navigate(AppRoute.Settings(SettingsDestination.BOOKMARKS)) },
                onOpenHistory = { navigate(AppRoute.Settings(SettingsDestination.HISTORY)) },
                onOpenSettings = { navigate(AppRoute.Settings(SettingsDestination.HUB)) }
            )
        }

        if (siteInfoOpen && activeTab != null) {
            val trackingLabel = when (stored.settings.trackingLevel) {
                TrackingProtectionLevel.OFF -> "Отключена"
                TrackingProtectionLevel.STANDARD -> "Стандартная"
                TrackingProtectionLevel.STRICT -> "Строгая"
                TrackingProtectionLevel.CUSTOM -> "Персональная"
            }
            val currentHost = RufoxUrlResolver.extractHost(activeTab.url)
            val isException = currentHost.isNotEmpty() && stored.settings.trackingProtectionExceptions.any {
                MinistryCertPolicy.normalizeInput(it) == currentHost
            }
            val trackingOnSite = stored.settings.trackingLevel != TrackingProtectionLevel.OFF && !isException
            RufoxSiteInfoSheet(
                tab = activeTab,
                trackingLabel = trackingLabel,
                trackingEnabledOnSite = trackingOnSite,
                ministrySummary = MinistryCertPolicy.summary(stored.settings.ministryCert),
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
                onOpenPermissions = { navigate(AppRoute.Settings(SettingsDestination.SITE_PERMISSIONS)) },
                onOpenMinistry = { navigate(AppRoute.Settings(SettingsDestination.MINISTRY)) }
            )
        }

        if (contextMenuData != null) {
            RufoxContextMenuSheet(
                data = contextMenuData,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onDismiss = onClearContextMenu,
                onOpenNewTab = { url -> openUrlInContext(url, isPrivate = false, contextId = null) },
                onOpenPrivateTab = { url -> openUrlInContext(url, isPrivate = true, contextId = null) },
                onOpenInContainer = { url -> containerPickerUrl = url },
                onCopyUrl = { copyToClipboard(it) },
                onShareUrl = { shareText(it) }
            )
        }

        if (extensionPrompt != null) {
            var allowPrivate by remember(extensionPrompt.id) { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = {
                    extensionPrompt.onRespond(false, false)
                    onClearExtensionPrompt()
                },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RufoxShapes.Dialog,
                title = {
                    Text(
                        text = "Установить ${extensionPrompt.name}?",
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
                        RufoxSwitchRow(
                            title = "Разрешить в Инкогнито",
                            checked = allowPrivate,
                            hapticsEnabled = stored.settings.hapticsEnabled,
                            onCheckedChange = { allowPrivate = it }
                        )
                    }
                },
                dismissButton = {
                    RufoxPillButton(text = "Отмена", primary = false) {
                        extensionPrompt.onRespond(false, false)
                        onClearExtensionPrompt()
                    }
                },
                confirmButton = {
                    RufoxPillButton(text = "Установить") {
                        extensionPrompt.onRespond(true, allowPrivate)
                        onClearExtensionPrompt()
                        RufoxGeckoRuntime.listInstalledExtensions(runtime) { installedExtensions = it }
                    }
                }
            )
        }

        containerPickerUrl?.let { targetUrl ->
            AlertDialog(
                onDismissRequest = { containerPickerUrl = null },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RufoxShapes.Dialog,
                title = { Text("Открыть в контейнере", style = MaterialTheme.typography.titleMedium) },
                text = {
                    RufoxSegmentedGroup {
                        stored.containers.forEachIndexed { idx, container ->
                            RufoxSegmentedRow(
                                title = container.name,
                                shape = RufoxShapes.segmented(idx, stored.containers.size),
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
            AlertDialog(
                onDismissRequest = {
                    needsImportPassword = false
                    pendingRawImportJson = null
                },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RufoxShapes.Dialog,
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
                                    existingShortcuts = stored.homeShortcuts
                                )
                                needsImportPassword = false
                                pendingRawImportJson = null
                                backupStatus = null
                            }.onFailure {
                                passErr = "Неверный пароль или повреждённый файл"
                            }
                        }
                    }
                }
            )
        }

        if (!pendingExternalUrl.isNullOrBlank() && stored.settings.askExternalLinkMode) {
            var urlExpanded by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = onClearExternalUrl,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RufoxShapes.Dialog,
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
                                shape = RufoxShapes.segmented(0, 2),
                                icon = Icons.Rounded.Public,
                                onClick = {
                                    openUrlInContext(pendingExternalUrl, isPrivate = false, contextId = null)
                                    onClearExternalUrl()
                                }
                            )
                            RufoxSegmentedRow(
                                title = "Инкогнито",
                                shape = RufoxShapes.segmented(1, 2),
                                icon = Icons.Rounded.Security,
                                onClick = {
                                    openUrlInContext(pendingExternalUrl, isPrivate = true, contextId = null)
                                    onClearExternalUrl()
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stored.containers.forEach { container ->
                                val c = Color(container.colorArgb)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.copy(alpha = 0.18f))
                                        .clickable {
                                            openUrlInContext(pendingExternalUrl, isPrivate = false, contextId = container.id)
                                            onClearExternalUrl()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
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
    val ext = LocalRufoxColors.current
    var text by remember(initialText) { mutableStateOf(initialText) }
    var enginePickerExpanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val suggestions = remember(text, bookmarks, history) {
        val q = text.trim().lowercase()
        val combined = bookmarks.map { it.title to it.url } + history.map { it.title to it.url }
        combined.distinctBy { it.second }
            .filter { q.isEmpty() || it.first.lowercase().contains(q) || it.second.lowercase().contains(q) }
            .take(8)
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
                    items(suggestions, key = { it.second }) { (title, url) ->
                        RufoxSegmentedRow(
                            title = title,
                            subtitle = url,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onSubmit(url) }
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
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
                            .padding(start = 6.dp, end = 12.dp),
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
                                value = text,
                                onValueChange = {
                                    text = it
                                    enginePickerExpanded = false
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
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { text = "" }
                            )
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
