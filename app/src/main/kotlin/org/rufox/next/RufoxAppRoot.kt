package org.rufox.next

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxTheme
import org.rufox.next.core.gecko.BrowserEngineState
import org.rufox.next.core.gecko.RufoxTabController
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.ImportPreviewStats
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.SearchEngineId
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.TabsViewMode
import org.rufox.next.core.storage.RufoxBackupCrypto
import org.rufox.next.core.storage.RufoxPreferencesRepository
import org.rufox.next.core.storage.StoredBrowserData
import org.rufox.next.feature.browser.BrowserScreen
import org.rufox.next.feature.browser.RufoxMenuBottomSheet
import org.rufox.next.feature.home.HomeScreen
import org.rufox.next.feature.settings.AppearanceScreen
import org.rufox.next.feature.settings.BackupScreen
import org.rufox.next.feature.settings.BookmarksScreen
import org.rufox.next.feature.settings.ContainersScreen
import org.rufox.next.feature.settings.HistoryScreen
import org.rufox.next.feature.settings.MinistryCertScreen
import org.rufox.next.feature.settings.PrivacyScreen
import org.rufox.next.feature.settings.SettingsDestination
import org.rufox.next.feature.settings.SettingsHubScreen
import org.rufox.next.feature.tabs.SideTabDrawerOverlay
import org.rufox.next.feature.tabs.TabsScreen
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
    stored: StoredBrowserData,
    engineState: BrowserEngineState,
    repository: RufoxPreferencesRepository,
    tabController: RufoxTabController,
    pendingExternalUrl: String?,
    launchAction: String?,
    onClearExternalUrl: () -> Unit,
    onClearLaunchAction: () -> Unit,
    onUpdateSecureScreen: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val backStack = remember { mutableStateListOf<AppRoute>(AppRoute.Home) }
    val currentRoute = backStack.last()

    var homeIsPrivate by remember { mutableStateOf(false) }
    var homeContainerId by remember { mutableStateOf<String?>(null) }
    var activeTabsPage by remember { mutableStateOf(TabsPage.NORMAL) }
    var menuOpen by remember { mutableStateOf(false) }
    var sideDrawerOpen by remember { mutableStateOf(false) }
    var addressEditorOpen by remember { mutableStateOf(false) }
    var containerPickerForCurrentTab by remember { mutableStateOf(false) }

    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    var pendingRawImportJson by remember { mutableStateOf<String?>(null) }
    var needsImportPassword by remember { mutableStateOf(false) }
    var parsedImportPayload by remember { mutableStateOf<RufoxBackupPayload?>(null) }
    var importPreviewStats by remember { mutableStateOf<ImportPreviewStats?>(null) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val activeTab = engineState.activeTab
    val effectivePrivate = when (currentRoute) {
        AppRoute.Browser -> activeTab?.isPrivate ?: homeIsPrivate
        AppRoute.Tabs -> activeTabsPage == TabsPage.INCOGNITO
        else -> homeIsPrivate
    }

    LaunchedEffect(effectivePrivate, stored.settings.blockIncognitoScreenshots) {
        onUpdateSecureScreen(effectivePrivate && stored.settings.blockIncognitoScreenshots)
    }

    fun navigate(route: AppRoute) {
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
    }

    fun navigateBack(): Boolean {
        return if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            true
        } else {
            false
        }
    }

    fun openUrlInContext(rawInput: String, isPrivate: Boolean, contextId: String?) {
        val resolved = RufoxUrlResolver.resolveInput(rawInput, stored.settings.searchEngine)
        tabController.openNewTab(url = resolved, isPrivate = isPrivate, contextId = contextId, select = true)
        if (backStack.lastOrNull() != AppRoute.Browser) {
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
        if (uri != null) {
            val payload = RufoxBackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                settings = stored.settings,
                containers = stored.containers,
                homeFolders = stored.homeFolders,
                homeShortcuts = stored.homeShortcuts,
                bookmarks = stored.bookmarks
            )
            runCatching {
                val outJson = RufoxBackupCrypto.exportToJson(payload, pendingExportPassword)
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(outJson.toByteArray(StandardCharsets.UTF_8))
                }
                backupStatus = if (pendingExportPassword.isNullOrEmpty()) "Экспорт завершён (JSON)" else "Экспорт завершён (AES-256-GCM)"
            }.onFailure {
                backupStatus = "Ошибка экспорта: ${it.localizedMessage}"
            }
        }
        pendingExportPassword = null
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                    ?: error("Пустой файл")
                if (RufoxBackupCrypto.isEncryptedBackup(raw)) {
                    pendingRawImportJson = raw
                    needsImportPassword = true
                } else {
                    val payload = RufoxBackupCrypto.importFromJson(raw, null)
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

    BackHandler(
        enabled = addressEditorOpen || sideDrawerOpen || menuOpen || containerPickerForCurrentTab ||
            (currentRoute == AppRoute.Browser && activeTab?.canGoBack == true) ||
            backStack.size > 1
    ) {
        when {
            addressEditorOpen -> addressEditorOpen = false
            sideDrawerOpen -> sideDrawerOpen = false
            menuOpen -> menuOpen = false
            containerPickerForCurrentTab -> containerPickerForCurrentTab = false
            currentRoute == AppRoute.Browser && tabController.goBack() -> Unit
            else -> navigateBack()
        }
    }

    RufoxTheme(
        themeMode = stored.settings.themeMode,
        isIncognito = effectivePrivate
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val activeContainer = stored.containers.firstOrNull { it.id == homeContainerId }
            val modeLabel = when {
                homeIsPrivate -> "Инкогнито"
                activeContainer != null -> activeContainer.name
                else -> "Обычный"
            }
            val modeDotColor = when {
                homeIsPrivate -> MaterialTheme.colorScheme.primary
                activeContainer != null -> Color(activeContainer.colorArgb)
                else -> MaterialTheme.colorScheme.primary
            }

            when (currentRoute) {
                AppRoute.Home -> {
                    HomeScreen(
                        settings = stored.settings,
                        folders = stored.homeFolders,
                        shortcuts = stored.homeShortcuts,
                        modeLabel = modeLabel,
                        modeDotColor = modeDotColor,
                        tabCount = engineState.normalTabCount,
                        onOpenUrl = { url -> openUrlInContext(url, homeIsPrivate, homeContainerId) },
                        onCycleMode = {
                            val firstBank = stored.containers.firstOrNull { it.id == "rufox-container-bank" } ?: stored.containers.firstOrNull()
                            when {
                                !homeIsPrivate && homeContainerId == null && firstBank != null -> {
                                    homeContainerId = firstBank.id
                                }
                                !homeIsPrivate && homeContainerId != null -> {
                                    homeContainerId = null
                                    homeIsPrivate = true
                                }
                                else -> {
                                    homeIsPrivate = false
                                    homeContainerId = null
                                }
                            }
                        },
                        onCycleSearchEngine = {
                            val values = SearchEngineId.entries
                            val next = values[(values.indexOf(stored.settings.searchEngine) + 1) % values.size]
                            scope.launch { repository.updateSettings { it.copy(searchEngine = next) } }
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
                        onOpenMinistrySettings = { navigate(AppRoute.Settings(SettingsDestination.MINISTRY)) },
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
                        onShiftShortcut = { scId, delta ->
                            scope.launch {
                                repository.updateHome(
                                    transformFolders = { it },
                                    transformShortcuts = { list ->
                                        val root = list.filter { it.folderId == null }.toMutableList()
                                        val inFolders = list.filter { it.folderId != null }
                                        val idx = root.indexOfFirst { it.id == scId }
                                        val nextIdx = idx + delta
                                        if (idx in root.indices && nextIdx in root.indices) {
                                            val moved = root.removeAt(idx)
                                            root.add(nextIdx, moved)
                                        }
                                        root + inFolders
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
                        onAddShortcut = { title, rawUrl ->
                            val resolved = RufoxUrlResolver.resolveInput(rawUrl, stored.settings.searchEngine)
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

                AppRoute.Browser -> {
                    BrowserScreen(
                        activeTab = activeTab,
                        activeSession = tabController.getSession(activeTab?.id),
                        allTabs = engineState.tabs,
                        groups = engineState.groups,
                        containers = stored.containers,
                        barLayout = stored.settings.barLayout,
                        tabCount = engineState.normalTabCount,
                        hapticsEnabled = stored.settings.hapticsEnabled,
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
                                activeTab?.isPrivate == true -> TabsPage.INCOGNITO
                                activeTab?.contextId != null -> TabsPage.CONTAINERS
                                else -> TabsPage.NORMAL
                            }
                            navigate(AppRoute.Tabs)
                        },
                        onOpenMenu = { menuOpen = true },
                        onOpenSideDrawer = { sideDrawerOpen = true },
                        onOpenAddressEdit = { addressEditorOpen = true },
                        onOpenContainersSettings = { navigate(AppRoute.Settings(SettingsDestination.CONTAINERS)) },
                        onSelectTab = { id -> tabController.selectTab(id) },
                        onSwipeTab = { delta -> tabController.swipeAdjacentTab(delta) },
                        onResetDesktopMode = { tabController.toggleDesktopModeForActiveTab() }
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
                        onToggleGroupCollapse = { gid -> tabController.toggleGroupCollapsed(gid) },
                        onRenameGroup = { gid, name -> tabController.renameGroup(gid, name) },
                        onUngroup = { gid -> tabController.ungroup(gid) },
                        onDeleteGroup = { gid -> tabController.deleteGroupAndTabs(gid) },
                        onBackToBrowser = {
                            if (engineState.activeTab != null) {
                                navigate(AppRoute.Browser)
                            } else {
                                navigate(AppRoute.Home)
                            }
                        }
                    )
                }

                is AppRoute.Settings -> {
                    when (currentRoute.destination) {
                        SettingsDestination.HUB -> SettingsHubScreen(
                            settings = stored.settings,
                            containerCount = stored.containers.size,
                            onNavigate = { dest -> navigate(AppRoute.Settings(dest)) },
                            onBack = { navigateBack() }
                        )
                        SettingsDestination.APPEARANCE -> AppearanceScreen(
                            settings = stored.settings,
                            onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                            onBack = { navigateBack() }
                        )
                        SettingsDestination.MINISTRY -> MinistryCertScreen(
                            config = stored.settings.ministryCert,
                            hapticsEnabled = stored.settings.hapticsEnabled,
                            onUpdateConfig = { cfg ->
                                scope.launch { repository.updateSettings { it.copy(ministryCert = cfg) } }
                            },
                            onBack = { navigateBack() }
                        )
                        SettingsDestination.CONTAINERS -> ContainersScreen(
                            containers = stored.containers,
                            tabCountByContainer = engineState.tabs
                                .filter { !it.isPrivate && it.contextId != null }
                                .groupingBy { it.contextId.orEmpty() }
                                .eachCount(),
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
                            onSelectContainerMode = { container ->
                                homeIsPrivate = false
                                homeContainerId = container.id
                                navigate(AppRoute.Home)
                            },
                            onBack = { navigateBack() }
                        )
                        SettingsDestination.PRIVACY -> PrivacyScreen(
                            settings = stored.settings,
                            onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                            onBack = { navigateBack() }
                        )
                        SettingsDestination.BACKUP -> BackupScreen(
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
                        SettingsDestination.BOOKMARKS -> BookmarksScreen(
                            bookmarks = stored.bookmarks,
                            hapticsEnabled = stored.settings.hapticsEnabled,
                            onOpenUrl = { url -> openUrlInContext(url, homeIsPrivate, homeContainerId) },
                            onDeleteBookmark = { id ->
                                scope.launch { repository.updateBookmarks { list -> list.filterNot { it.id == id } } }
                            },
                            onBack = { navigateBack() }
                        )
                        SettingsDestination.HISTORY -> HistoryScreen(
                            history = stored.history,
                            hapticsEnabled = stored.settings.hapticsEnabled,
                            onOpenUrl = { url -> openUrlInContext(url, homeIsPrivate, homeContainerId) },
                            onClearHistory = { scope.launch { repository.clearHistory() } },
                            onBack = { navigateBack() }
                        )
                    }
                }
            }

            SideTabDrawerOverlay(
                visible = sideDrawerOpen,
                tabs = engineState.tabs,
                groups = engineState.groups,
                containers = stored.containers,
                activeTabId = engineState.activeTabId,
                isPrivate = activeTab?.isPrivate ?: false,
                contextId = activeTab?.contextId,
                viewMode = stored.settings.tabsViewMode,
                hapticsEnabled = stored.settings.hapticsEnabled,
                onDismiss = { sideDrawerOpen = false },
                onSelectTab = { id -> tabController.selectTab(id) },
                onCloseTab = { id -> tabController.closeTab(id) },
                onToggleViewMode = {
                    val next = if (stored.settings.tabsViewMode == TabsViewMode.LIST) TabsViewMode.GRID else TabsViewMode.LIST
                    scope.launch { repository.updateSettings { it.copy(tabsViewMode = next) } }
                },
                onOpenAllTabs = { navigate(AppRoute.Tabs) },
                onCreateTab = { navigate(AppRoute.Home) },
                onToggleGroupCollapse = { gid -> tabController.toggleGroupCollapsed(gid) }
            )

            if (addressEditorOpen) {
                AddressInputOverlay(
                    initialText = if (currentRoute == AppRoute.Browser) activeTab?.url.orEmpty() else "",
                    engine = stored.settings.searchEngine,
                    bookmarks = stored.bookmarks,
                    history = stored.history,
                    onSubmit = { raw ->
                        addressEditorOpen = false
                        val isPriv = if (currentRoute == AppRoute.Browser) activeTab?.isPrivate ?: homeIsPrivate else homeIsPrivate
                        val ctxId = if (currentRoute == AppRoute.Browser) activeTab?.contextId else homeContainerId
                        if (currentRoute == AppRoute.Browser && activeTab != null) {
                            tabController.loadInActiveOrNew(raw, stored.settings.searchEngine, isPriv, ctxId)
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
                onCopyUrl = { url ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", url))
                },
                onShareUrl = { url ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, url)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Поделиться ссылкой"))
                },
                onToggleBookmark = {
                    val tab = activeTab ?: return@RufoxMenuBottomSheet
                    scope.launch {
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
                    }
                },
                onToggleDesktopTab = { tabController.toggleDesktopModeForActiveTab() },
                onOpenInContainer = { containerPickerForCurrentTab = true },
                onOpenBookmarks = { navigate(AppRoute.Settings(SettingsDestination.BOOKMARKS)) },
                onOpenHistory = { navigate(AppRoute.Settings(SettingsDestination.HISTORY)) },
                onOpenMinistry = { navigate(AppRoute.Settings(SettingsDestination.MINISTRY)) },
                onOpenSettings = { navigate(AppRoute.Settings(SettingsDestination.HUB)) }
            )
        }

        if (containerPickerForCurrentTab && activeTab != null) {
            AlertDialog(
                onDismissRequest = { containerPickerForCurrentTab = false },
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
                                    containerPickerForCurrentTab = false
                                    openUrlInContext(activeTab.url, isPrivate = false, contextId = container.id)
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    RufoxPillButton(text = "Отмена", primary = false) { containerPickerForCurrentTab = false }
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
                        runCatching {
                            val payload = RufoxBackupCrypto.importFromJson(pendingRawImportJson.orEmpty(), pass)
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
                                subtitle = "Откроется в обычном режиме браузера",
                                shape = RufoxShapes.segmented(0, 2),
                                icon = Icons.Rounded.Public,
                                onClick = {
                                    openUrlInContext(pendingExternalUrl, isPrivate = false, contextId = null)
                                    onClearExternalUrl()
                                }
                            )
                            RufoxSegmentedRow(
                                title = "Инкогнито",
                                subtitle = "Без истории и сохранения cookie",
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
                                        .background(c.copy(alpha = 0.16f))
                                        .border(1.dp, c.copy(alpha = 0.55f), CircleShape)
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
    engine: SearchEngineId,
    bookmarks: List<RufoxBookmark>,
    history: List<org.rufox.next.core.model.RufoxHistoryItem>,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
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
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
            ) {
                items(suggestions, key = { it.second }) { (title, url) ->
                    RufoxSegmentedRow(
                        title = title,
                        subtitle = url,
                        onClick = { onSubmit(url) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) {
                            Text(
                                text = "Поиск в ${engine.displayName} или адрес",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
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
                RufoxPillButton(text = "Отмена", primary = false, onClick = onDismiss)
            }
        }
    }
}
