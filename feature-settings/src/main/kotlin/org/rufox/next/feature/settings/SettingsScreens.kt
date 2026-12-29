package org.rufox.next.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExpandableSearchBar
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSectionLabel
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxSwitch
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.RufoxTopTitle
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.model.AutoplayPolicy
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.ContainerTabDetails
import org.rufox.next.core.model.DarkSitesMode
import org.rufox.next.core.model.DnsMode
import org.rufox.next.core.model.DownloadDeletePolicy
import org.rufox.next.core.model.MinistryCertConfig
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.PermissionPolicy
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxContainerSpec
import org.rufox.next.core.model.RufoxTranslationLanguages
import org.rufox.next.core.model.SearchEngineConfig
import org.rufox.next.core.model.StartupDestination
import org.rufox.next.core.model.ThemeMode
import org.rufox.next.core.model.TrackingProtectionLevel
import org.rufox.next.core.model.TranslationModelInfo
import org.rufox.next.core.model.TranslatorProvider
import java.util.Locale
import java.util.UUID

enum class SettingsDestination {
    HUB,
    APPEARANCE_SECTION,
    PRIVACY_SECTION,
    DATA_SECTION,
    THEME_AND_SITES,
    SEARCH,
    TRANSLATOR,
    MINISTRY,
    SITE_PERMISSIONS,
    TRACKING_PROTECTION,
    DNS,
    COOKIES,
    CONTAINERS,
    DOWNLOADS_LIST,
    DOWNLOADS,
    BACKUP,
    ABOUT_CONFIG,
    EXTENSIONS,
    EXTENSION_DETAIL,
    ABOUT,
    BOOKMARKS,
    HISTORY
}

private data class SearchableSettingEntry(
    val title: String,
    val section: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun SettingsHubScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onNavigate: (SettingsDestination) -> Unit,
    onBack: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val primaryCategories = listOf(
        Triple("Внешний вид", Icons.Rounded.Palette) { onNavigate(SettingsDestination.APPEARANCE_SECTION) },
        Triple("Конфиденциальность", Icons.Rounded.Shield) { onNavigate(SettingsDestination.PRIVACY_SECTION) },
        Triple("Данные и память", Icons.Rounded.Storage) { onNavigate(SettingsDestination.DATA_SECTION) },
        Triple("Расширения", Icons.Rounded.Extension) { onNavigate(SettingsDestination.EXTENSIONS) }
    )

    val allSearchable = listOf(
        SearchableSettingEntry("Внешний вид", "Разделы", Icons.Rounded.Palette) { onNavigate(SettingsDestination.APPEARANCE_SECTION) },
        SearchableSettingEntry("Оформление браузера и сайтов", "Внешний вид", Icons.Rounded.Palette) { onNavigate(SettingsDestination.THEME_AND_SITES) },
        SearchableSettingEntry("Масштабирование на всех сайтах", "Оформление", Icons.Rounded.Tune) { onNavigate(SettingsDestination.THEME_AND_SITES) },
        SearchableSettingEntry("Размер шрифта", "Оформление", Icons.Rounded.Tune) { onNavigate(SettingsDestination.THEME_AND_SITES) },
        SearchableSettingEntry("Поиск", "Внешний вид", Icons.Rounded.Search) { onNavigate(SettingsDestination.SEARCH) },
        SearchableSettingEntry("Языки и переводчик", "Внешний вид", Icons.Rounded.Translate) { onNavigate(SettingsDestination.TRANSLATOR) },
        SearchableSettingEntry("Начальный экран", "Внешний вид", Icons.Rounded.Home) { onNavigate(SettingsDestination.APPEARANCE_SECTION) },
        SearchableSettingEntry("Тактильная отдача", "Внешний вид", Icons.Rounded.Tune) { onNavigate(SettingsDestination.APPEARANCE_SECTION) },
        SearchableSettingEntry("Сворачивать панель при прокрутке", "Внешний вид", Icons.Rounded.Tune) { onNavigate(SettingsDestination.APPEARANCE_SECTION) },
        SearchableSettingEntry("Провести в сторону по панели", "Внешний вид", Icons.Rounded.Tune) { onNavigate(SettingsDestination.APPEARANCE_SECTION) },
        SearchableSettingEntry("Конфиденциальность", "Разделы", Icons.Rounded.Shield) { onNavigate(SettingsDestination.PRIVACY_SECTION) },
        SearchableSettingEntry("Сертификаты Минцифры", "Конфиденциальность", Icons.Rounded.Shield) { onNavigate(SettingsDestination.MINISTRY) },
        SearchableSettingEntry("Разрешения сайтов", "Конфиденциальность", Icons.Rounded.Tune) { onNavigate(SettingsDestination.SITE_PERMISSIONS) },
        SearchableSettingEntry("Параметры защиты от отслеживания", "Конфиденциальность", Icons.Rounded.Security) { onNavigate(SettingsDestination.TRACKING_PROTECTION) },
        SearchableSettingEntry("Настройка DNS", "Конфиденциальность", Icons.Rounded.Dns) { onNavigate(SettingsDestination.DNS) },
        SearchableSettingEntry("Группы уведомлений", "Конфиденциальность", Icons.Rounded.Notifications) { onNavigate(SettingsDestination.PRIVACY_SECTION) },
        SearchableSettingEntry("Только HTTPS", "Конфиденциальность", Icons.Rounded.Security) { onNavigate(SettingsDestination.PRIVACY_SECTION) },
        SearchableSettingEntry("Режим открытия ссылок", "Конфиденциальность", Icons.Rounded.Language) { onNavigate(SettingsDestination.PRIVACY_SECTION) },
        SearchableSettingEntry("Снимки экрана в приватном просмотре", "Конфиденциальность", RufoxIcons.IncognitoMask) { onNavigate(SettingsDestination.PRIVACY_SECTION) },
        SearchableSettingEntry("Данные и память", "Разделы", Icons.Rounded.Storage) { onNavigate(SettingsDestination.DATA_SECTION) },
        SearchableSettingEntry("Cookie менеджер", "Данные и память", Icons.Rounded.Storage) { onNavigate(SettingsDestination.COOKIES) },
        SearchableSettingEntry("Контейнеры", "Данные и память", RufoxIcons.Container) { onNavigate(SettingsDestination.CONTAINERS) },
        SearchableSettingEntry("Загрузки (список файлов)", "Библиотека", Icons.Rounded.Download) { onNavigate(SettingsDestination.DOWNLOADS_LIST) },
        SearchableSettingEntry("Параметры загрузки", "Данные и память", Icons.Rounded.Tune) { onNavigate(SettingsDestination.DOWNLOADS) },
        SearchableSettingEntry("Импорт и экспорт данных", "Данные и память", Icons.Rounded.Upload) { onNavigate(SettingsDestination.BACKUP) },
        SearchableSettingEntry("about:config", "Данные и память", Icons.Rounded.Code) { onNavigate(SettingsDestination.ABOUT_CONFIG) },
        SearchableSettingEntry("Расширения", "Разделы", Icons.Rounded.Extension) { onNavigate(SettingsDestination.EXTENSIONS) },
        SearchableSettingEntry("О приложении", "Разделы", Icons.Rounded.Info) { onNavigate(SettingsDestination.ABOUT) }
    )

    val q = searchQuery.trim().lowercase()
    val filteredSearch = remember(q) {
        if (q.isEmpty()) emptyList() else allSearchable.filter {
            it.title.lowercase().contains(q) || it.section.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = "Настройки")

        AnimatedContent(
            targetState = q.isNotEmpty(),
            transitionSpec = { RufoxMotion.fadeThrough(210) },
            modifier = Modifier.weight(1f),
            label = "rufoxSettingsHubSearch"
        ) { searching ->
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) {
                if (searching) {
                    if (filteredSearch.isEmpty()) {
                        item {
                            RufoxSegmentedRow(title = "Ничего не найдено")
                        }
                    } else {
                        item {
                            RufoxSegmentedGroup {
                                filteredSearch.forEachIndexed { idx, entry ->
                                    RufoxSegmentedRow(
                                        title = entry.title,
                                        subtitle = entry.section,
                                        shape = RufoxShapes.segmented(idx, filteredSearch.size),
                                        icon = entry.icon,
                                        hapticsEnabled = settings.hapticsEnabled,
                                        onClick = entry.onClick
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        RufoxSegmentedGroup {
                            primaryCategories.forEachIndexed { idx, (title, icon, action) ->
                                RufoxSegmentedRow(
                                    title = title,
                                    shape = RufoxShapes.segmented(idx, primaryCategories.size),
                                    icon = icon,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    onClick = action
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        RufoxSegmentedRow(
                            title = "О приложении",
                            shape = RufoxShapes.Card,
                            icon = Icons.Rounded.Info,
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { onNavigate(SettingsDestination.ABOUT) }
                        )
                    }
                }
            }
        }

        RufoxBottomDock(
            onBack = onBack,
            hideBackButton = searchExpanded,
            hapticsEnabled = settings.hapticsEnabled
        ) {
            if (searchExpanded) {
                RufoxExpandableSearchBar(
                    expanded = true,
                    query = searchQuery,
                    placeholder = "Поиск по настройкам",
                    hapticsEnabled = settings.hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { searchQuery = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
                RufoxExpandableSearchBar(
                    expanded = false,
                    query = searchQuery,
                    placeholder = "Поиск по настройкам",
                    hapticsEnabled = settings.hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { searchQuery = it }
                )
            }
        }
    }
}

@Composable
fun AppearanceSectionScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onNavigate: (SettingsDestination) -> Unit,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    var showStartupDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Внешний вид")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            item {
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Оформление браузера и сайтов",
                        shape = RufoxShapes.segmented(0, 4),
                        icon = Icons.Rounded.Palette,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.THEME_AND_SITES) }
                    )
                    RufoxSegmentedRow(
                        title = "Поиск",
                        shape = RufoxShapes.segmented(1, 4),
                        icon = Icons.Rounded.Search,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.SEARCH) }
                    )
                    RufoxSegmentedRow(
                        title = "Языки и переводчик",
                        shape = RufoxShapes.segmented(2, 4),
                        icon = Icons.Rounded.Translate,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.TRANSLATOR) }
                    )
                    RufoxSegmentedRow(
                        title = "Начальный экран",
                        subtitle = settings.startupDestination.label,
                        shape = RufoxShapes.segmented(3, 4),
                        icon = Icons.Rounded.Home,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { showStartupDialog = true }
                    )
                }

                Spacer(Modifier.height(14.dp))

                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Тактильная отдача",
                        checked = settings.hapticsEnabled,
                        shape = RufoxShapes.segmented(0, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(hapticsEnabled = v) } }
                    )
                    RufoxSwitchRow(
                        title = "Сворачивать панель при прокрутке",
                        checked = settings.collapseToolbarOnScroll,
                        shape = RufoxShapes.segmented(1, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(collapseToolbarOnScroll = v) } }
                    )
                    RufoxSwitchRow(
                        title = "Провести в сторону по панели для переключения вкладки",
                        checked = settings.swipeToolbarToSwitchTabs,
                        shape = RufoxShapes.segmented(2, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(swipeToolbarToSwitchTabs = v) } }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }

    if (showStartupDialog) {
        AlertDialog(
            onDismissRequest = { showStartupDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Начальный экран", style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    val options = StartupDestination.entries
                    options.forEachIndexed { idx, option ->
                        val selected = settings.startupDestination == option
                        RufoxSegmentedRow(
                            title = option.label,
                            subtitle = option.description,
                            shape = RufoxShapes.segmented(idx, options.size),
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = {
                                onUpdateSettings { it.copy(startupDestination = option) }
                                showStartupDialog = false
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
            },
            confirmButton = {
                RufoxPillButton(text = "Закрыть", primary = false) { showStartupDialog = false }
            }
        )
    }
}

@Composable
fun PrivacySectionScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onNavigate: (SettingsDestination) -> Unit,
    onOpenSystemNotifications: () -> Unit,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Конфиденциальность")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            item {
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Сертификаты Минцифры",
                        shape = RufoxShapes.segmented(0, 5),
                        icon = Icons.Rounded.Shield,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.MINISTRY) }
                    )
                    RufoxSegmentedRow(
                        title = "Разрешения сайтов",
                        shape = RufoxShapes.segmented(1, 5),
                        icon = Icons.Rounded.Tune,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.SITE_PERMISSIONS) }
                    )
                    RufoxSegmentedRow(
                        title = "Параметры защиты от отслеживания",
                        shape = RufoxShapes.segmented(2, 5),
                        icon = Icons.Rounded.Security,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.TRACKING_PROTECTION) }
                    )
                    RufoxSegmentedRow(
                        title = "Настройка DNS",
                        shape = RufoxShapes.segmented(3, 5),
                        icon = Icons.Rounded.Dns,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.DNS) }
                    )
                    RufoxSegmentedRow(
                        title = "Группы уведомлений",
                        shape = RufoxShapes.segmented(4, 5),
                        icon = Icons.Rounded.Notifications,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = onOpenSystemNotifications
                    )
                }

                Spacer(Modifier.height(14.dp))

                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Только HTTPS",
                        checked = settings.httpsOnly,
                        shape = RufoxShapes.segmented(0, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(httpsOnly = v) } }
                    )
                    RufoxSwitchRow(
                        title = "Режим открытия ссылок",
                        checked = settings.askExternalLinkMode,
                        shape = RufoxShapes.segmented(1, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(askExternalLinkMode = v) } }
                    )
                    RufoxSwitchRow(
                        title = "Снимки экрана в приватном просмотре",
                        checked = !settings.blockIncognitoScreenshots,
                        shape = RufoxShapes.segmented(2, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { allow -> onUpdateSettings { it.copy(blockIncognitoScreenshots = !allow) } }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }
}

@Composable
fun DataSectionScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onNavigate: (SettingsDestination) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Данные и память")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            item {
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Cookie менеджер",
                        shape = RufoxShapes.segmented(0, 5),
                        icon = Icons.Rounded.Storage,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.COOKIES) }
                    )
                    RufoxSegmentedRow(
                        title = "Контейнеры",
                        shape = RufoxShapes.segmented(1, 5),
                        icon = RufoxIcons.Container,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.CONTAINERS) }
                    )
                    RufoxSegmentedRow(
                        title = "Параметры загрузки",
                        shape = RufoxShapes.segmented(2, 5),
                        icon = Icons.Rounded.Tune,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.DOWNLOADS) }
                    )
                    RufoxSegmentedRow(
                        title = "Импорт и экспорт данных",
                        shape = RufoxShapes.segmented(3, 5),
                        icon = Icons.Rounded.Upload,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.BACKUP) }
                    )
                    RufoxSegmentedRow(
                        title = "about:config",
                        shape = RufoxShapes.segmented(4, 5),
                        icon = Icons.Rounded.Code,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onNavigate(SettingsDestination.ABOUT_CONFIG) }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }
}

@Composable
fun ThemeAndSitesScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onClearAutoDarkCache: () -> Unit = {},
    onBack: () -> Unit
) {
    var showAddException by remember { mutableStateOf(false) }
    var autoCacheCleared by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Оформление браузера и сайтов")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Тема браузера")
                val themes = listOf(
                    ThemeMode.DARK to "Тёмная",
                    ThemeMode.AMOLED to "AMOLED",
                    ThemeMode.LIGHT to "Светлая"
                )
                RufoxSegmentedGroup {
                    themes.forEachIndexed { idx, (mode, label) ->
                        val selected = settings.themeMode == mode
                        RufoxSegmentedRow(
                            title = label,
                            shape = RufoxShapes.segmented(idx, themes.size),
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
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

                Spacer(Modifier.height(14.dp))

                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Тёмный режим для сайтов",
                        subtitle = "Автоматическое затемнение светлых сайтов с сохранением нативных тёмных тем",
                        checked = settings.darkSitesEnabled,
                        shape = RufoxShapes.Card,
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(darkSitesEnabled = enabled) } }
                    )
                }

                if (settings.darkSitesEnabled) {
                    RufoxSectionLabel(text = "Алгоритм затемнения", muted = true)
                    val darkModes = listOf(
                        Triple(
                            DarkSitesMode.ULTIMA_DARK,
                            "UltimaDark (рекомендуется)",
                            "Перехват HTML/CSS до отрисовки без вспышек, AMOLED и быстрый рендер"
                        ),
                        Triple(
                            DarkSitesMode.DARK_READER,
                            "Dark Reader",
                            "Пересборка CSS-таблиц на стороне страницы"
                        ),
                        Triple(
                            DarkSitesMode.CHROME_LAB,
                            "Argon / Chrome (CIELAB)",
                            "Перцептивная инверсия светлоты по алгоритму CIELAB"
                        )
                    )
                    RufoxSegmentedGroup {
                        darkModes.forEachIndexed { idx, (mode, label, desc) ->
                            val selected = settings.darkSitesMode == mode
                            RufoxSegmentedRow(
                                title = label,
                                subtitle = desc,
                                shape = RufoxShapes.segmented(idx, darkModes.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = { onUpdateSettings { it.copy(darkSitesMode = mode) } },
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

                    if (settings.darkSitesMode == DarkSitesMode.ULTIMA_DARK) {
                        Spacer(Modifier.height(10.dp))
                        RufoxSegmentedGroup {
                            RufoxSwitchRow(
                                title = "Не затемнять сайты со своей тёмной темой",
                                subtitle = "Автопроверка HTML/CSS и видимого экрана с сохранением результата",
                                checked = settings.darkSitesAutoDetect,
                                shape = RufoxShapes.segmented(0, 2),
                                hapticsEnabled = settings.hapticsEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(darkSitesAutoDetect = enabled) }
                                }
                            )
                            RufoxSegmentedRow(
                                title = if (autoCacheCleared) "Кеш автоопределения очищен" else "Сбросить кеш распознавания тем",
                                subtitle = "Повторно проверить сайты при следующем открытии",
                                shape = RufoxShapes.segmented(1, 2),
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = {
                                    onClearAutoDarkCache()
                                    autoCacheCleared = true
                                }
                            )
                        }
                    }

                    RufoxSectionLabel(
                        text = "Исключения тёмного режима (${settings.darkSitesExceptions.size})",
                        muted = true
                    )
                    if (settings.darkSitesExceptions.isEmpty()) {
                        RufoxSegmentedRow(
                            title = "Добавить сайт-исключение",
                            subtitle = "Не перекрашивать выбранный домен",
                            icon = Icons.Rounded.Add,
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { showAddException = true }
                        )
                    } else {
                        RufoxSegmentedGroup {
                            val total = settings.darkSitesExceptions.size + 1
                            settings.darkSitesExceptions.forEachIndexed { idx, host ->
                                RufoxSegmentedRow(
                                    title = host,
                                    shape = RufoxShapes.segmented(idx, total),
                                    hapticsEnabled = settings.hapticsEnabled,
                                    trailing = {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    onUpdateSettings { cur ->
                                                        cur.copy(darkSitesExceptions = cur.darkSitesExceptions.filterNot { it == host })
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Удалить",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                )
                            }
                            RufoxSegmentedRow(
                                title = "Добавить сайт-исключение",
                                shape = RufoxShapes.segmented(total - 1, total),
                                icon = Icons.Rounded.Add,
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = { showAddException = true }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                RufoxSectionLabel(text = "Текст и масштаб страниц", muted = true)
                val currentFontPct = settings.fontSizePercent.coerceIn(50, 200)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.segmented(0, 2))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Размер шрифта",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (currentFontPct == 100) "100% · как в системе" else "$currentFontPct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (currentFontPct != 100) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable {
                                        onUpdateSettings { it.copy(fontSizePercent = 100) }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Сбросить",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Slider(
                        value = currentFontPct.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(50, 200)
                            if (snapped != settings.fontSizePercent) {
                                onUpdateSettings { it.copy(fontSizePercent = snapped) }
                            }
                        },
                        valueRange = 50f..200f,
                        steps = 29,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Пример отображения текста на веб-странице",
                        fontSize = (14f * (currentFontPct / 100f)).coerceIn(9f, 26f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                RufoxSwitchRow(
                    title = "Масштабирование на всех сайтах",
                    subtitle = "Разрешать увеличение жестом щипка даже при запрете на сайте",
                    checked = settings.forceZoomEnabled,
                    shape = RufoxShapes.segmented(1, 2),
                    hapticsEnabled = settings.hapticsEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(forceZoomEnabled = enabled) } }
                )

                Spacer(Modifier.height(14.dp))
                RufoxSectionLabel(text = "Домашняя страница", muted = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.segmented(0, 2))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Масштаб плиток",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(75, 100, 125, 150).forEach { pct ->
                            val selected = settings.homeTileScalePercent == pct
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable {
                                        onUpdateSettings { it.copy(homeTileScalePercent = pct) }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                RufoxSwitchRow(
                    title = "Синхронизация с закладками",
                    checked = settings.syncHomeWithBookmarks,
                    shape = RufoxShapes.segmented(1, 2),
                    hapticsEnabled = settings.hapticsEnabled,
                    onCheckedChange = { sync -> onUpdateSettings { it.copy(syncHomeWithBookmarks = sync) } }
                )
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }

    if (showAddException) {
        var hostInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddException = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Исключение тёмного режима", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text("Домен, например example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showAddException = false } },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    val clean = MinistryCertPolicy.normalizeInput(hostInput)
                    if (clean.contains('.') && clean !in settings.darkSitesExceptions) {
                        onUpdateSettings { it.copy(darkSitesExceptions = it.darkSitesExceptions + clean) }
                        showAddException = false
                    }
                }
            }
        )
    }
}

@Composable
fun SearchSettingsScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    var editingEngine by remember { mutableStateOf<SearchEngineConfig?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val search = settings.search
    val enabledCount = search.engines.count { it.enabled }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Поиск")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Поисковые системы")
                RufoxSegmentedGroup {
                    search.engines.forEachIndexed { idx, engine ->
                        val isDefault = search.defaultEngineId == engine.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RufoxShapes.segmented(idx, search.engines.size))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable {
                                    if (engine.enabled) {
                                        onUpdateSettings { it.copy(search = it.search.copy(defaultEngineId = engine.id)) }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RufoxFaviconIcon(
                                url = engine.searchTemplate.replace("{query}", ""),
                                fallbackText = engine.shortLabel,
                                fallbackColor = MaterialTheme.colorScheme.primary,
                                size = 30.dp,
                                cornerRadius = 9.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = engine.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = engine.searchTemplate,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (isDefault) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "По умолчанию",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { editingEngine = engine },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Изменить",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            RufoxSwitch(
                                checked = engine.enabled,
                                onCheckedChange = { nextEnabled ->
                                    if (!nextEnabled && enabledCount <= 1) return@RufoxSwitch
                                    onUpdateSettings { cur ->
                                        val updated = cur.search.engines.map {
                                            if (it.id == engine.id) it.copy(enabled = nextEnabled) else it
                                        }
                                        val nextDefault = if (!nextEnabled && cur.search.defaultEngineId == engine.id) {
                                            updated.firstOrNull { it.enabled }?.id ?: cur.search.defaultEngineId
                                        } else {
                                            cur.search.defaultEngineId
                                        }
                                        cur.copy(search = cur.search.copy(engines = updated, defaultEngineId = nextDefault))
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                RufoxSectionLabel(text = "Подсказки в адресной строке", muted = true)
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Поиск по закладкам",
                        checked = search.searchBookmarks,
                        shape = RufoxShapes.segmented(0, 2),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(search = it.search.copy(searchBookmarks = v)) } }
                    )
                    RufoxSwitchRow(
                        title = "Поиск по истории",
                        checked = search.searchHistory,
                        shape = RufoxShapes.segmented(1, 2),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(search = it.search.copy(searchHistory = v)) } }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled) {
            Spacer(Modifier.weight(1f))
            RufoxCircleButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Добавить поисковую систему",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                hapticsEnabled = settings.hapticsEnabled,
                onClick = { showAddDialog = true }
            )
        }
    }

    if (showAddDialog || editingEngine != null) {
        val target = editingEngine
        var name by remember(target?.id) { mutableStateOf(target?.name.orEmpty()) }
        var shortLabel by remember(target?.id) { mutableStateOf(target?.shortLabel.orEmpty()) }
        var template by remember(target?.id) { mutableStateOf(target?.searchTemplate ?: "https://example.com/search?q={query}") }
        var error by remember(target?.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingEngine = null
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = {
                Text(
                    text = if (target == null) "Новая поисковая система" else "Изменить поисковик",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shortLabel,
                        onValueChange = { shortLabel = it.take(2); error = null },
                        label = { Text("Краткий знак (1–2 символа)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = template,
                        onValueChange = { template = it; error = null },
                        label = { Text("URL с {query}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                if (target != null && !target.isBuiltIn) {
                    RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                        onUpdateSettings { cur ->
                            val remaining = cur.search.engines.filterNot { it.id == target.id }
                            val nextDefault = if (cur.search.defaultEngineId == target.id) {
                                remaining.firstOrNull { it.enabled }?.id ?: cur.search.defaultEngineId
                            } else {
                                cur.search.defaultEngineId
                            }
                            cur.copy(search = cur.search.copy(engines = remaining, defaultEngineId = nextDefault))
                        }
                        editingEngine = null
                    }
                } else {
                    RufoxPillButton(text = "Отмена", primary = false) {
                        showAddDialog = false
                        editingEngine = null
                    }
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    val cleanName = name.trim()
                    val cleanTemplate = template.trim()
                    if (cleanName.isEmpty()) {
                        error = "Укажите название"
                        return@RufoxPillButton
                    }
                    if (!cleanTemplate.startsWith("https://") || !cleanTemplate.contains("{query}")) {
                        error = "URL должен начинаться с https:// и содержать {query}"
                        return@RufoxPillButton
                    }
                    val cleanShort = shortLabel.trim().ifEmpty { cleanName.take(1).uppercase() }
                    onUpdateSettings { cur ->
                        val nextList = if (target == null) {
                            cur.search.engines + SearchEngineConfig(
                                id = "custom_${UUID.randomUUID().toString().take(8)}",
                                name = cleanName,
                                shortLabel = cleanShort,
                                searchTemplate = cleanTemplate,
                                enabled = true,
                                isBuiltIn = false
                            )
                        } else {
                            cur.search.engines.map {
                                if (it.id == target.id) {
                                    it.copy(name = cleanName, shortLabel = cleanShort, searchTemplate = cleanTemplate)
                                } else {
                                    it
                                }
                            }
                        }
                        cur.copy(search = cur.search.copy(engines = nextList))
                    }
                    showAddDialog = false
                    editingEngine = null
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslatorSettingsScreen(
    settings: BrowserSettings,
    supportedLocalCodes: List<String> = emptyList(),
    localModels: List<TranslationModelInfo> = emptyList(),
    localModelsLoading: Boolean = false,
    localModelsError: String? = null,
    onRefreshLocalModels: () -> Unit = {},
    onDownloadLocalModel: (String) -> Unit = {},
    onDeleteLocalModel: (String) -> Unit = {},
    onDeleteAllLocalModels: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    val cfg = settings.translator
    val currentLangPref = remember(cfg.targetLanguage) {
        RufoxTranslationLanguages.normalizeCode(cfg.targetLanguage).orEmpty()
    }
    val effectiveLangCode = RufoxTranslationLanguages.effectiveTargetCode(currentLangPref)
    val effectiveLangLabel = if (currentLangPref.isEmpty()) {
        "Авто (${RufoxTranslationLanguages.displayName(effectiveLangCode)})"
    } else {
        RufoxTranslationLanguages.displayName(effectiveLangCode)
    }

    var showTargetLanguagePicker by remember { mutableStateOf(false) }
    var showLocalModelsSheet by remember { mutableStateOf(false) }
    var showAddNeverHost by remember { mutableStateOf(false) }
    var showAddNeverLanguage by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (localModels.isEmpty() && !localModelsLoading) {
            onRefreshLocalModels()
        }
    }

    val downloadedModels = remember(localModels) { localModels.filter { it.isDownloaded } }
    val downloadedBytes = remember(downloadedModels) { downloadedModels.sumOf { it.sizeBytes } }
    val modelsSubtitle = when {
        localModelsLoading && localModels.isEmpty() -> "Загрузка списка моделей…"
        downloadedModels.isNotEmpty() -> {
            val mb = String.format(Locale.US, "%.1f МБ", downloadedBytes / (1024.0 * 1024.0))
            "Скачано: ${downloadedModels.size} · $mb"
        }
        localModels.isNotEmpty() -> "Доступно моделей: ${localModels.size}"
        else -> "Скачать языки для офлайн-перевода"
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Языки и переводчик")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Провайдер перевода")
                RufoxSegmentedGroup {
                    TranslatorProvider.entries.forEachIndexed { idx, provider ->
                        val selected = cfg.provider == provider
                        RufoxSegmentedRow(
                            title = provider.title,
                            subtitle = provider.description,
                            shape = RufoxShapes.segmented(idx, TranslatorProvider.entries.size),
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = {
                                onUpdateSettings { it.copy(translator = it.translator.copy(provider = provider)) }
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

                RufoxSectionLabel(text = "Целевой язык и модели")
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = effectiveLangLabel,
                        subtitle = if (currentLangPref.isEmpty()) "Используется язык системы" else "Целевой язык перевода",
                        shape = RufoxShapes.segmented(0, 2),
                        icon = Icons.Rounded.Language,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { showTargetLanguagePicker = true }
                    )
                    RufoxSegmentedRow(
                        title = "Языковые модели Firefox",
                        subtitle = modelsSubtitle,
                        shape = RufoxShapes.segmented(1, 2),
                        icon = Icons.Rounded.Download,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = {
                            onRefreshLocalModels()
                            showLocalModelsSheet = true
                        }
                    )
                }

                RufoxSectionLabel(
                    text = "Не переводить сайты (${cfg.neverTranslateHosts.size})",
                    muted = true,
                    trailing = {
                        RufoxPillButton(
                            text = "Добавить",
                            primary = false,
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { showAddNeverHost = true }
                        )
                    }
                )
                if (cfg.neverTranslateHosts.isEmpty()) {
                    RufoxSegmentedRow(title = "Исключений для сайтов нет")
                } else {
                    RufoxSegmentedGroup {
                        cfg.neverTranslateHosts.forEachIndexed { idx, host ->
                            RufoxSegmentedRow(
                                title = host,
                                shape = RufoxShapes.segmented(idx, cfg.neverTranslateHosts.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                onUpdateSettings { cur ->
                                                    cur.copy(
                                                        translator = cur.translator.copy(
                                                            neverTranslateHosts = cur.translator.neverTranslateHosts.filterNot { it == host }
                                                        )
                                                    )
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Удалить",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                RufoxSectionLabel(
                    text = "Не переводить языки (${cfg.neverTranslateLanguages.size})",
                    muted = true,
                    trailing = {
                        RufoxPillButton(
                            text = "Добавить",
                            primary = false,
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { showAddNeverLanguage = true }
                        )
                    }
                )
                if (cfg.neverTranslateLanguages.isEmpty()) {
                    RufoxSegmentedRow(title = "Исключений для языков нет")
                } else {
                    RufoxSegmentedGroup {
                        cfg.neverTranslateLanguages.forEachIndexed { idx, code ->
                            RufoxSegmentedRow(
                                title = RufoxTranslationLanguages.displayName(code),
                                subtitle = code.uppercase(),
                                shape = RufoxShapes.segmented(idx, cfg.neverTranslateLanguages.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                onUpdateSettings { cur ->
                                                    cur.copy(
                                                        translator = cur.translator.copy(
                                                            neverTranslateLanguages = cur.translator.neverTranslateLanguages.filterNot { it == code }
                                                        )
                                                    )
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Удалить",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }

    if (showLocalModelsSheet) {
        val ext = LocalRufoxColors.current
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var modelQuery by remember { mutableStateOf("") }
        val q = modelQuery.trim().lowercase()
        val filteredModels = remember(localModels, q) {
            if (q.isEmpty()) {
                localModels
            } else {
                localModels.filter { m ->
                    m.languageCode.contains(q) ||
                        m.displayName.lowercase().contains(q) ||
                        m.nativeName.lowercase().contains(q)
                }
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showLocalModelsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RufoxShapes.SheetCompact
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Языковые модели Firefox",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = modelsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (downloadedModels.isNotEmpty()) {
                            RufoxCircleButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить все модели",
                                containerColor = ext.dangerSoft,
                                contentColor = MaterialTheme.colorScheme.error,
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = onDeleteAllLocalModels
                            )
                        }
                        RufoxCircleButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Обновить список",
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = onRefreshLocalModels
                        )
                    }
                }

                if (!localModelsError.isNullOrBlank()) {
                    RufoxStatusPill(text = localModelsError, tone = StatusTone.WARN)
                }

                OutlinedTextField(
                    value = modelQuery,
                    onValueChange = { modelQuery = it },
                    label = { Text("Поиск языка") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (localModelsLoading && localModels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (filteredModels.isEmpty()) {
                    RufoxSegmentedRow(title = "Модели не найдены")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(filteredModels, key = { _, m -> "mdl_${m.languageCode}" }) { idx, model ->
                            val sizeLabel = if (model.sizeBytes > 0L) {
                                String.format(Locale.US, "%.1f МБ", model.sizeBytes / (1024.0 * 1024.0))
                            } else {
                                model.languageCode.uppercase()
                            }
                            val sub = if (model.isDownloaded) {
                                "Скачана · $sizeLabel"
                            } else {
                                sizeLabel
                            }
                            RufoxSegmentedRow(
                                title = model.displayName,
                                subtitle = sub,
                                shape = RufoxShapes.segmented(idx, filteredModels.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = {
                                    if (!model.isBusy) {
                                        if (model.isDownloaded) {
                                            onDeleteLocalModel(model.languageCode)
                                        } else {
                                            onDownloadLocalModel(model.languageCode)
                                        }
                                    }
                                },
                                trailing = {
                                    when {
                                        model.isBusy -> CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        model.isDownloaded -> Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(ext.dangerSoft),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Удалить модель",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        else -> Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(ext.primarySoft),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = "Скачать модель",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTargetLanguagePicker) {
        val codes = remember(cfg.provider, supportedLocalCodes) {
            if (cfg.provider == TranslatorProvider.LOCAL_GECKO) {
                RufoxTranslationLanguages.allAvailableCodes(supportedLocalCodes)
            } else {
                RufoxTranslationLanguages.allAvailableCodes()
            }
        }
        var search by remember { mutableStateOf("") }
        val q = search.trim().lowercase()
        val filtered = remember(codes, q) {
            if (q.isEmpty()) codes else codes.filter { c ->
                c.contains(q) ||
                    RufoxTranslationLanguages.displayName(c).lowercase().contains(q) ||
                    RufoxTranslationLanguages.nativeName(c).lowercase().contains(q)
            }
        }
        val sysName = RufoxTranslationLanguages.displayName(RufoxTranslationLanguages.effectiveTargetCode(""))
        AlertDialog(
            onDismissRequest = { showTargetLanguagePicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Целевой язык", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Поиск языка") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (q.isEmpty()) {
                            item(key = "target_auto") {
                                RufoxSegmentedRow(
                                    title = "Авто ($sysName)",
                                    subtitle = "Язык системы",
                                    shape = RufoxShapes.Card,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    trailing = if (currentLangPref.isEmpty()) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        onUpdateSettings { it.copy(translator = it.translator.copy(targetLanguage = "")) }
                                        showTargetLanguagePicker = false
                                    }
                                )
                            }
                        }
                        itemsIndexed(filtered, key = { _, c -> "t_$c" }) { idx, code ->
                            val disp = RufoxTranslationLanguages.displayName(code)
                            val nat = RufoxTranslationLanguages.nativeName(code)
                            RufoxSegmentedRow(
                                title = disp,
                                subtitle = if (nat.equals(disp, ignoreCase = true)) code.uppercase() else "$nat · ${code.uppercase()}",
                                shape = RufoxShapes.segmented(idx, filtered.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                trailing = if (currentLangPref == code) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else {
                                    null
                                },
                                onClick = {
                                    onUpdateSettings { it.copy(translator = it.translator.copy(targetLanguage = code)) }
                                    showTargetLanguagePicker = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Закрыть", primary = false) { showTargetLanguagePicker = false }
            }
        )
    }

    if (showAddNeverHost) {
        var hostInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddNeverHost = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Не переводить сайт", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text("Домен (например, github.com)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showAddNeverHost = false } },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    val clean = MinistryCertPolicy.normalizeInput(hostInput).removePrefix("www.")
                    if (clean.contains('.')) {
                        onUpdateSettings { cur ->
                            cur.copy(
                                translator = cur.translator.copy(
                                    neverTranslateHosts = (cur.translator.neverTranslateHosts + clean).distinct()
                                )
                            )
                        }
                        showAddNeverHost = false
                    }
                }
            }
        )
    }

    if (showAddNeverLanguage) {
        val codes = remember(cfg.neverTranslateLanguages) {
            RufoxTranslationLanguages.allAvailableCodes()
                .filterNot { it in cfg.neverTranslateLanguages }
        }
        var search by remember { mutableStateOf("") }
        val q = search.trim().lowercase()
        val filtered = remember(codes, q) {
            if (q.isEmpty()) codes else codes.filter { c ->
                c.contains(q) || RufoxTranslationLanguages.displayName(c).lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showAddNeverLanguage = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Не переводить язык", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Поиск языка") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, c -> "nl_$c" }) { idx, code ->
                            RufoxSegmentedRow(
                                title = RufoxTranslationLanguages.displayName(code),
                                subtitle = code.uppercase(),
                                shape = RufoxShapes.segmented(idx, filtered.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = {
                                    onUpdateSettings { cur ->
                                        cur.copy(
                                            translator = cur.translator.copy(
                                                neverTranslateLanguages = (cur.translator.neverTranslateLanguages + code).distinct()
                                            )
                                        )
                                    }
                                    showAddNeverLanguage = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Закрыть", primary = false) { showAddNeverLanguage = false }
            }
        )
    }
}

@Composable
fun MinistryCertScreen(
    config: MinistryCertConfig,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onUpdateConfig: (MinistryCertConfig) -> Unit,
    onInstallSystemRootCa: () -> Unit = {},
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var showCertInfo by remember { mutableStateOf(false) }
    var showAddDomain by remember { mutableStateOf(false) }
    var overlapDetail by remember { mutableStateOf<Pair<String, List<String>>?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Сертификаты Минцифры")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Зоны доверия", muted = true)
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Зона .ru",
                        checked = config.zoneRuEnabled,
                        shape = RufoxShapes.segmented(0, 3),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(zoneRuEnabled = it)) }
                    )
                    RufoxSwitchRow(
                        title = "Зона .рф",
                        checked = config.zoneRfEnabled,
                        shape = RufoxShapes.segmented(1, 3),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(zoneRfEnabled = it)) }
                    )
                    RufoxSwitchRow(
                        title = "Зона .su",
                        checked = config.zoneSuEnabled,
                        shape = RufoxShapes.segmented(2, 3),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(zoneSuEnabled = it)) }
                    )
                }

                RufoxSectionLabel(
                    text = "Отдельные домены (${config.customDomains.size}/${MinistryCertPolicy.MAX_CUSTOM_DOMAINS})",
                    muted = true
                )
                if (config.customDomains.isEmpty()) {
                    RufoxSegmentedRow(
                        title = "Список доменов пуст",
                        subtitle = "Добавьте домены вне .ru / .рф / .su"
                    )
                } else {
                    RufoxSegmentedGroup {
                        config.customDomains.forEachIndexed { idx, domain ->
                            val overlaps = MinistryCertPolicy.coveringRules(domain, config)
                            RufoxSegmentedRow(
                                title = domain,
                                shape = RufoxShapes.segmented(idx, config.customDomains.size),
                                hapticsEnabled = hapticsEnabled,
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (overlaps.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(ext.warnSoft)
                                                    .clickable { overlapDetail = domain to overlaps },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.WarningAmber,
                                                    contentDescription = "Пересечение правил",
                                                    tint = ext.warn,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    onUpdateConfig(
                                                        config.copy(customDomains = config.customDomains.filterNot { it == domain })
                                                    )
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Удалить домен",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Установить корень в Android",
                        subtitle = "Сохранит .cer в Загрузки и откроет Настройки → Сертификат ЦС",
                        icon = Icons.Rounded.Security,
                        shape = RufoxShapes.segmented(0, 2),
                        hapticsEnabled = hapticsEnabled,
                        onClick = onInstallSystemRootCa
                    )
                    RufoxSegmentedRow(
                        title = "Сведения о закреплённой цепочке",
                        icon = Icons.Rounded.Info,
                        shape = RufoxShapes.segmented(1, 2),
                        hapticsEnabled = hapticsEnabled,
                        onClick = { showCertInfo = true }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled) {
            Spacer(Modifier.weight(1f))
            RufoxCircleButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Добавить домен",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                hapticsEnabled = hapticsEnabled,
                onClick = { showAddDomain = true }
            )
        }
    }

    if (showCertInfo) {
        AlertDialog(
            onDismissRequest = { showCertInfo = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Закреплённые сертификаты Минцифры", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Цепочка ровно 3 звена: Конечный → Sub CA → Root CA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("• ${MinistryCertPolicy.ROOT_CA_NAME}\n  до ${MinistryCertPolicy.ROOT_CA_EXPIRY}\n  SHA-256: ${MinistryCertPolicy.ROOT_CA_SHA256}", style = MaterialTheme.typography.bodySmall)
                    Text("• ${MinistryCertPolicy.SUB_CA_2024_NAME}\n  до ${MinistryCertPolicy.SUB_CA_2024_EXPIRY}", style = MaterialTheme.typography.bodySmall)
                    Text("• ${MinistryCertPolicy.SUB_CA_2022_NAME}\n  до ${MinistryCertPolicy.SUB_CA_2022_EXPIRY}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { RufoxPillButton(text = "Понятно") { showCertInfo = false } }
        )
    }

    overlapDetail?.let { (domain, rules) ->
        AlertDialog(
            onDismissRequest = { overlapDetail = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Пересечение правил", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Домен $domain уже покрыт правилами: ${rules.joinToString(", ")}.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { RufoxPillButton(text = "Понятно") { overlapDetail = null } }
        )
    }

    if (showAddDomain) {
        var input by remember { mutableStateOf("") }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddDomain = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Добавить домен", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it; errorText = null },
                        label = { Text("Например tochka.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorText != null) {
                        Text(errorText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showAddDomain = false } },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    when (val res = MinistryCertPolicy.validateNewDomain(input, config)) {
                        is MinistryCertPolicy.DomainValidation.Valid -> {
                            onUpdateConfig(config.copy(customDomains = config.customDomains + res.normalized))
                            showAddDomain = false
                        }
                        is MinistryCertPolicy.DomainValidation.Invalid -> errorText = res.reason
                    }
                }
            }
        )
    }
}

@Composable
fun SitePermissionsScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    val perms = settings.sitePermissions
    var pickingTitle by remember { mutableStateOf<String?>(null) }
    var pickingCurrent by remember { mutableStateOf(PermissionPolicy.ASK) }
    var pickingOnSelect by remember { mutableStateOf<((PermissionPolicy) -> Unit)?>(null) }
    var showAutoplayPicker by remember { mutableStateOf(false) }
    var showExceptionsDialog by remember { mutableStateOf(false) }

    fun openPolicyDialog(title: String, current: PermissionPolicy, apply: (PermissionPolicy) -> Unit) {
        pickingTitle = title
        pickingCurrent = current
        pickingOnSelect = apply
    }

    val policyItems = listOf(
        Triple("Камера", perms.camera) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(camera = p)) }
        },
        Triple("Местоположение", perms.location) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(location = p)) }
        },
        Triple("Микрофон", perms.microphone) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(microphone = p)) }
        },
        Triple("Уведомления", perms.notifications) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(notifications = p)) }
        },
        Triple("Постоянное хранилище", perms.persistentStorage) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(persistentStorage = p)) }
        },
        Triple("Межсайтовые куки", perms.crossSiteCookies) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(crossSiteCookies = p)) }
        },
        Triple("Защищённое авторским правом содержимое", perms.drmContent) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(drmContent = p)) }
        },
        Triple("Приложения и службы устройства", perms.deviceAppsAndServices) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(deviceAppsAndServices = p)) }
        },
        Triple("Устройства локальной сети", perms.localNetworkDevices) { p: PermissionPolicy ->
            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(localNetworkDevices = p)) }
        }
    )

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Разрешения сайтов")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            item {
                val navTotal = 1 + policyItems.size + 1
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Автовоспроизведение",
                        subtitle = perms.autoplay.label,
                        shape = RufoxShapes.segmented(0, navTotal),
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { showAutoplayPicker = true }
                    )
                    policyItems.forEachIndexed { idx, (title, current, apply) ->
                        RufoxSegmentedRow(
                            title = title,
                            subtitle = current.label,
                            shape = RufoxShapes.segmented(idx + 1, navTotal),
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { openPolicyDialog(title, current, apply) }
                        )
                    }
                    RufoxSegmentedRow(
                        title = "Исключения",
                        subtitle = if (perms.exceptions.isEmpty()) "Нет сайтов" else "${perms.exceptions.size}",
                        shape = RufoxShapes.segmented(navTotal - 1, navTotal),
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { showExceptionsDialog = true }
                    )
                }

                Spacer(Modifier.height(14.dp))

                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Всегда запрашивать версию для ПК",
                        checked = perms.alwaysDesktopSite,
                        shape = RufoxShapes.segmented(0, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v ->
                            onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(alwaysDesktopSite = v)) }
                        }
                    )
                    RufoxSwitchRow(
                        title = "Фоновое воспроизведение видео и аудио",
                        checked = settings.backgroundMediaPlayback,
                        shape = RufoxShapes.segmented(1, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v ->
                            onUpdateSettings { it.copy(backgroundMediaPlayback = v) }
                        }
                    )
                    RufoxSwitchRow(
                        title = "Картинка в картинке (PiP)",
                        checked = settings.pictureInPictureEnabled,
                        shape = RufoxShapes.segmented(2, 3),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v ->
                            onUpdateSettings { it.copy(pictureInPictureEnabled = v) }
                        }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }

    val activePickingTitle = pickingTitle
    val activePickingSelect = pickingOnSelect
    if (activePickingTitle != null && activePickingSelect != null) {
        AlertDialog(
            onDismissRequest = { pickingTitle = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(activePickingTitle, style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    PermissionPolicy.entries.forEachIndexed { idx, policy ->
                        val selected = pickingCurrent == policy
                        RufoxSegmentedRow(
                            title = policy.label,
                            shape = RufoxShapes.segmented(idx, PermissionPolicy.entries.size),
                            onClick = {
                                activePickingSelect(policy)
                                pickingTitle = null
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
            },
            confirmButton = { RufoxPillButton(text = "Отмена", primary = false) { pickingTitle = null } }
        )
    }

    if (showAutoplayPicker) {
        AlertDialog(
            onDismissRequest = { showAutoplayPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Автовоспроизведение", style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    AutoplayPolicy.entries.forEachIndexed { idx, policy ->
                        val selected = perms.autoplay == policy
                        RufoxSegmentedRow(
                            title = policy.label,
                            shape = RufoxShapes.segmented(idx, AutoplayPolicy.entries.size),
                            onClick = {
                                onUpdateSettings { it.copy(sitePermissions = it.sitePermissions.copy(autoplay = policy)) }
                                showAutoplayPicker = false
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
            },
            confirmButton = { RufoxPillButton(text = "Отмена", primary = false) { showAutoplayPicker = false } }
        )
    }

    if (showExceptionsDialog) {
        var newDomain by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExceptionsDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Исключения сайтов", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newDomain,
                        onValueChange = { newDomain = it },
                        label = { Text("Домен, например site.ru") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (perms.exceptions.isNotEmpty()) {
                        RufoxSegmentedGroup {
                            perms.exceptions.forEachIndexed { idx, domain ->
                                RufoxSegmentedRow(
                                    title = domain,
                                    shape = RufoxShapes.segmented(idx, perms.exceptions.size),
                                    trailing = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Удалить",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable {
                                                    onUpdateSettings { cur ->
                                                        cur.copy(
                                                            sitePermissions = cur.sitePermissions.copy(
                                                                exceptions = cur.sitePermissions.exceptions.filterNot { it == domain }
                                                            )
                                                        )
                                                    }
                                                }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Закрыть", primary = false) { showExceptionsDialog = false } },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    val clean = MinistryCertPolicy.normalizeInput(newDomain)
                    if (clean.contains('.') && clean !in perms.exceptions) {
                        onUpdateSettings { cur ->
                            cur.copy(sitePermissions = cur.sitePermissions.copy(exceptions = cur.sitePermissions.exceptions + clean))
                        }
                        newDomain = ""
                    }
                }
            }
        )
    }
}

@Composable
fun TrackingProtectionScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    val levels = listOf(
        Triple(TrackingProtectionLevel.OFF, "Отключена", "Максимальная совместимость с сайтами"),
        Triple(TrackingProtectionLevel.STANDARD, "Стандартная", "Изоляция cookie и защита от майнеров/отпечатков без ложных блокировок"),
        Triple(TrackingProtectionLevel.STRICT, "Строгая", "Блокирует трекеры и рекламу; часть сайтов может просить отключить блокировщик"),
        Triple(TrackingProtectionLevel.CUSTOM, "Персональная", "Ручной выбор категорий блокировки")
    )
    val custom = settings.customTracking

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Защита от отслеживания")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Уровень ETP")
                RufoxSegmentedGroup {
                    levels.forEachIndexed { idx, (level, label, desc) ->
                        val selected = settings.trackingLevel == level
                        RufoxSegmentedRow(
                            title = label,
                            subtitle = desc,
                            shape = RufoxShapes.segmented(idx, levels.size),
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { onUpdateSettings { it.copy(trackingLevel = level) } },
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

                if (settings.trackingLevel == TrackingProtectionLevel.CUSTOM) {
                    Spacer(Modifier.height(10.dp))
                    RufoxSectionLabel(text = "Категории блокировки", muted = true)
                    RufoxSegmentedGroup {
                        RufoxSwitchRow(
                            title = "Рекламные трекеры",
                            subtitle = "Может вызывать уведомления о блокировщике на части сайтов",
                            checked = custom.blockAds,
                            shape = RufoxShapes.segmented(0, 6),
                            hapticsEnabled = settings.hapticsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(customTracking = it.customTracking.copy(blockAds = v)) } }
                        )
                        RufoxSwitchRow(
                            title = "Скрипты аналитики",
                            checked = custom.blockAnalytics,
                            shape = RufoxShapes.segmented(1, 6),
                            hapticsEnabled = settings.hapticsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(customTracking = it.customTracking.copy(blockAnalytics = v)) } }
                        )
                        RufoxSwitchRow(
                            title = "Социальные трекеры",
                            checked = custom.blockSocial,
                            shape = RufoxShapes.segmented(2, 6),
                            hapticsEnabled = settings.hapticsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(customTracking = it.customTracking.copy(blockSocial = v)) } }
                        )
                        RufoxSwitchRow(
                            title = "Отслеживаемое содержимое",
                            subtitle = "Строгое отсечение встроенных виджетов",
                            checked = custom.blockContent,
                            shape = RufoxShapes.segmented(3, 6),
                            hapticsEnabled = settings.hapticsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(customTracking = it.customTracking.copy(blockContent = v)) } }
                        )
                        RufoxSwitchRow(
                            title = "Криптомайнеры",
                            checked = custom.blockCryptominers,
                            shape = RufoxShapes.segmented(4, 6),
                            hapticsEnabled = settings.hapticsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(customTracking = it.customTracking.copy(blockCryptominers = v)) } }
                        )
                        RufoxSwitchRow(
                            title = "Сборщики цифровых отпечатков",
                            checked = custom.blockFingerprinters,
                            shape = RufoxShapes.segmented(5, 6),
                            hapticsEnabled = settings.hapticsEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(customTracking = it.customTracking.copy(blockFingerprinters = v)) } }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Очищать UTM и параметры слежки в URL",
                        checked = settings.stripTrackingParams,
                        shape = RufoxShapes.Card,
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(stripTrackingParams = v) } }
                    )
                }

                if (settings.trackingProtectionExceptions.isNotEmpty()) {
                    RufoxSectionLabel(text = "Исключения сайтов (${settings.trackingProtectionExceptions.size})", muted = true)
                    RufoxSegmentedGroup {
                        settings.trackingProtectionExceptions.forEachIndexed { idx, domain ->
                            RufoxSegmentedRow(
                                title = domain,
                                shape = RufoxShapes.segmented(idx, settings.trackingProtectionExceptions.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                onUpdateSettings { cur ->
                                                    cur.copy(
                                                        trackingProtectionExceptions = cur.trackingProtectionExceptions.filterNot { it == domain }
                                                    )
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Удалить исключение",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }
}

@Composable
fun DnsSettingsScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onBack: () -> Unit
) {
    var showEditCustom by remember { mutableStateOf(false) }
    val dns = settings.dns
    val modes = listOf(
        Triple(DnsMode.OFF, "Системный DNS", "Быстрая загрузка без задержек мобильной сети"),
        Triple(DnsMode.AUTO, "Автоматически (DoH)", "Приоритет DNS over HTTPS с откатом на системный"),
        Triple(DnsMode.CUSTOM, "Свой DNS-сервер", "Только указанный ниже DoH-адрес")
    )

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Настройка DNS")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Режим DNS over HTTPS")
                RufoxSegmentedGroup {
                    modes.forEachIndexed { idx, (mode, label, desc) ->
                        val selected = dns.mode == mode
                        RufoxSegmentedRow(
                            title = label,
                            subtitle = desc,
                            shape = RufoxShapes.segmented(idx, modes.size),
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { onUpdateSettings { it.copy(dns = it.dns.copy(mode = mode)) } },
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

                RufoxSectionLabel(text = "Пользовательский DoH")
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = dns.customName.ifBlank { "Свой сервер" },
                        subtitle = dns.customUri,
                        shape = RufoxShapes.Card,
                        icon = Icons.Rounded.Edit,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { showEditCustom = true }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }

    if (showEditCustom) {
        var name by remember { mutableStateOf(dns.customName) }
        var uri by remember { mutableStateOf(dns.customUri) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditCustom = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Настройка своего DNS", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = uri,
                        onValueChange = { uri = it; error = null },
                        label = { Text("DoH URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Quad9" to "https://dns.quad9.net/dns-query",
                            "AdGuard" to "https://dns.adguard-dns.com/dns-query"
                        ).forEach { (presetName, presetUrl) ->
                            RufoxPillButton(text = presetName, primary = false) {
                                name = presetName
                                uri = presetUrl
                                error = null
                            }
                        }
                    }
                    if (error != null) {
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showEditCustom = false } },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    val cleanUri = uri.trim()
                    if (!cleanUri.startsWith("https://")) {
                        error = "Адрес DoH должен начинаться с https://"
                        return@RufoxPillButton
                    }
                    onUpdateSettings {
                        it.copy(
                            dns = it.dns.copy(
                                mode = DnsMode.CUSTOM,
                                customName = name.trim().ifEmpty { "Свой DNS" },
                                customUri = cleanUri
                            )
                        )
                    }
                    showEditCustom = false
                }
            }
        )
    }
}

private data class ContainerEditDraft(
    val id: String?,
    val name: String,
    val colorKey: String,
    val iconKey: String,
    val autoDomainsText: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContainersScreen(
    containers: List<RufoxContainer>,
    tabDetailsByContainer: Map<String, ContainerTabDetails>,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenNewTabInContainer: (container: RufoxContainer, rawInput: String) -> Unit,
    onSaveContainer: (id: String?, name: String, colorArgb: Long, iconKey: String, autoDomains: List<String>) -> Unit,
    onCloseContainerTabs: (containerId: String) -> Unit,
    onClearContainerData: (containerId: String) -> Unit,
    onDeleteContainer: (containerId: String) -> Unit,
    onRestoreDefaults: () -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var expandedId by remember { mutableStateOf<String?>(null) }
    var newTabTarget by remember { mutableStateOf<RufoxContainer?>(null) }
    var clearTarget by remember { mutableStateOf<RufoxContainer?>(null) }
    var deleteTarget by remember { mutableStateOf<RufoxContainer?>(null) }
    var editDraft by remember { mutableStateOf<ContainerEditDraft?>(null) }
    var showAllSitesFor by remember { mutableStateOf<Set<String>>(emptySet()) }

    val builtInPresentCount = remember(containers) {
        containers.count { RufoxContainerSpec.isBuiltIn(it.id) }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = "Контейнеры",
            subtitle = "Изолированные cookie, сессии и хранилище для каждого профиля"
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(containers, key = { _, c -> c.id }) { idx, container ->
                val details = tabDetailsByContainer[container.id] ?: ContainerTabDetails()
                val isExpanded = expandedId == container.id
                val color = Color(container.colorArgb)
                val icon = RufoxIcons.containerIcon(container.iconKey)
                val topRadius by animateDpAsState(
                    targetValue = if (idx == 0 || isExpanded) 22.dp else 6.dp,
                    animationSpec = RufoxMotion.spatialSpec(),
                    label = "containerTopRadius"
                )
                val bottomRadius by animateDpAsState(
                    targetValue = if (idx == containers.lastIndex || isExpanded) 22.dp else 6.dp,
                    animationSpec = RufoxMotion.spatialSpec(),
                    label = "containerBottomRadius"
                )
                val cardColor by animateColorAsState(
                    targetValue = if (isExpanded) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                    animationSpec = RufoxMotion.effectsSpec(160),
                    label = "containerCardColor"
                )
                val chevronAngle by animateFloatAsState(
                    targetValue = if (isExpanded) 180f else 0f,
                    animationSpec = RufoxMotion.spatialSpec(),
                    label = "containerChevron"
                )
                val extraPad by animateDpAsState(
                    targetValue = if (isExpanded) 6.dp else 0.dp,
                    animationSpec = RufoxMotion.effectsSpec(150),
                    label = "containerPad"
                )

                Surface(
                    shape = RoundedCornerShape(
                        topStart = topRadius,
                        topEnd = topRadius,
                        bottomStart = bottomRadius,
                        bottomEnd = bottomRadius
                    ),
                    color = cardColor,
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .padding(vertical = extraPad.coerceAtLeast(0.dp))
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedId = if (isExpanded) null else container.id
                                }
                                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = color,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = container.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = buildString {
                                    append(if (details.tabCount > 0) "Вкладок: ${details.tabCount}" else "Нет открытых вкладок")
                                    if (container.autoDomains.isNotEmpty()) {
                                        append(" · ")
                                        append(container.autoDomains.joinToString(", "))
                                    }
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronAngle)
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = 0.18f))
                                    .clickable { newTabTarget = container },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Открыть вкладку в контейнере",
                                    tint = color,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = RufoxMotion.expandSectionEnter(),
                            exit = RufoxMotion.expandSectionExit()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RufoxShapes.Tile)
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (RufoxContainerSpec.isBuiltIn(container.id)) "Встроенный профиль · ${container.id}" else "Пользовательский профиль · ${container.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (details.sites.isEmpty()) {
                                        Text(
                                            text = "Открытых сайтов в этом контейнере нет",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        val expandedSites = container.id in showAllSitesFor
                                        val shownSites = if (expandedSites) details.sites else details.sites.take(6)
                                        shownSites.forEach { site ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = site.host,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "${site.tabCount}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = color
                                                )
                                            }
                                        }
                                        if (details.sites.size > 6) {
                                            Text(
                                                text = if (expandedSites) "Свернуть список" else "Показать все (${details.sites.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.clickable {
                                                    showAllSitesFor = if (expandedSites) {
                                                        showAllSitesFor - container.id
                                                    } else {
                                                        showAllSitesFor + container.id
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RufoxPillButton(
                                        text = "Изменить",
                                        primary = false,
                                        hapticsEnabled = hapticsEnabled
                                    ) {
                                        editDraft = ContainerEditDraft(
                                            id = container.id,
                                            name = container.name,
                                            colorKey = RufoxContainerSpec.colorKeyForArgb(container.colorArgb),
                                            iconKey = RufoxContainerSpec.normalizeIconKey(container.iconKey),
                                            autoDomainsText = container.autoDomains.joinToString(", ")
                                        )
                                    }
                                    if (details.tabCount > 0) {
                                        RufoxPillButton(
                                            text = "Закрыть вкладки",
                                            primary = false,
                                            hapticsEnabled = hapticsEnabled
                                        ) {
                                            onCloseContainerTabs(container.id)
                                        }
                                    }
                                    RufoxPillButton(
                                        text = "Очистить данные",
                                        primary = false,
                                        hapticsEnabled = hapticsEnabled
                                    ) {
                                        clearTarget = container
                                    }
                                    if (containers.size > 1) {
                                        RufoxPillButton(
                                            text = "Удалить",
                                            primary = false,
                                            danger = true,
                                            hapticsEnabled = hapticsEnabled
                                        ) {
                                            deleteTarget = container
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (builtInPresentCount < 4) {
                item(key = "restore_defaults") {
                    Spacer(Modifier.height(10.dp))
                    RufoxSegmentedRow(
                        title = "Восстановить стандартные контейнеры",
                        subtitle = "Вернуть Личное, Работа, Банки и Покупки",
                        shape = RufoxShapes.Card,
                        icon = RufoxIcons.Container,
                        iconTint = MaterialTheme.colorScheme.primary,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onRestoreDefaults
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled) {
            Spacer(Modifier.weight(1f))
            if (containers.size < RufoxContainerSpec.MAX_CONTAINERS) {
                RufoxCircleButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Новый контейнер",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        val nextColor = RufoxContainerSpec.colors[containers.size % RufoxContainerSpec.colors.size].first
                        editDraft = ContainerEditDraft(
                            id = null,
                            name = "",
                            colorKey = nextColor,
                            iconKey = RufoxContainerSpec.iconKeys.first(),
                            autoDomainsText = ""
                        )
                    }
                )
            }
        }
    }

    newTabTarget?.let { target ->
        var input by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newTabTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Открыть в «${target.name}»", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Адрес сайта или поисковый запрос") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (input.isNotBlank()) {
                            onOpenNewTabInContainer(target, input.trim())
                            newTabTarget = null
                        }
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { newTabTarget = null } },
            confirmButton = {
                RufoxPillButton(text = "Открыть") {
                    if (input.isNotBlank()) {
                        onOpenNewTabInContainer(target, input.trim())
                        newTabTarget = null
                    }
                }
            }
        )
    }

    clearTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { clearTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Очистить «${target.name}»?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Все cookie, кэш и локальные данные сайтов внутри этого контейнера будут удалены.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { clearTarget = null } },
            confirmButton = {
                RufoxPillButton(text = "Очистить", primary = false, danger = true) {
                    onClearContainerData(target.id)
                    clearTarget = null
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Удалить «${target.name}»?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Все вкладки этого контейнера закроются, а его cookie и данные сайтов будут полностью удалены.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { deleteTarget = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    if (expandedId == target.id) expandedId = null
                    onDeleteContainer(target.id)
                    deleteTarget = null
                }
            }
        )
    }

    editDraft?.let { initial ->
        var name by remember(initial) { mutableStateOf(initial.name) }
        var colorKey by remember(initial) { mutableStateOf(initial.colorKey) }
        var iconKey by remember(initial) { mutableStateOf(initial.iconKey) }
        var domainsText by remember(initial) { mutableStateOf(initial.autoDomainsText) }
        val previewColor = Color(RufoxContainerSpec.colorArgbForKey(colorKey))
        val previewIcon = RufoxIcons.containerIcon(iconKey)

        AlertDialog(
            onDismissRequest = { editDraft = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(previewColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = previewIcon,
                            contentDescription = null,
                            tint = previewColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (initial.id == null) "Новый контейнер" else "Изменить контейнер",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(RufoxContainerSpec.MAX_NAME_LENGTH) },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = domainsText,
                        onValueChange = { domainsText = it },
                        label = { Text("Автодомены через запятую") },
                        placeholder = { Text("sberbank.ru, gosuslugi.ru") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Цвет",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RufoxContainerSpec.colors.forEach { (key, argb) ->
                            val selected = key == colorKey
                            val c = Color(argb)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                                    .clickable { colorKey = key }
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                        }
                    }
                    Text(
                        text = "Иконка",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RufoxContainerSpec.iconKeys.forEach { key ->
                            val selected = key == iconKey
                            val corner by animateDpAsState(
                                targetValue = if (selected) 12.dp else 20.dp,
                                animationSpec = RufoxMotion.fastSpatialSpec(),
                                label = "iconCorner"
                            )
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(corner))
                                    .background(
                                        if (selected) previewColor.copy(alpha = 0.24f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .clickable { iconKey = key },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = RufoxIcons.containerIcon(key),
                                    contentDescription = key,
                                    tint = if (selected) previewColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { editDraft = null } },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    val clean = RufoxContainerSpec.cleanName(name)
                    if (clean.isNotEmpty()) {
                        val parsedDomains = domainsText
                            .split(',', '\n', ';', ' ')
                            .map { MinistryCertPolicy.normalizeInput(it) }
                            .filter { it.isNotEmpty() && it.contains('.') }
                            .distinct()
                        onSaveContainer(
                            initial.id,
                            clean,
                            RufoxContainerSpec.colorArgbForKey(colorKey),
                            iconKey,
                            parsedDomains
                        )
                        editDraft = null
                    }
                }
            }
        )
    }
}

@Composable
fun DownloadsSettingsScreen(
    settings: BrowserSettings,
    listState: LazyListState = rememberLazyListState(),
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onPickDownloadFolder: () -> Unit,
    onBack: () -> Unit
) {
    var showFolderDialog by remember { mutableStateOf(false) }
    val currentPath = settings.downloads.downloadFolderPath.ifBlank { "/storage/emulated/0/Download" }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Параметры загрузки")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Папка сохранения")
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Путь для сохранения загрузок",
                        subtitle = currentPath,
                        shape = RufoxShapes.Card,
                        icon = Icons.Rounded.Folder,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { showFolderDialog = true }
                    )
                }

                Spacer(Modifier.height(14.dp))

                RufoxSectionLabel(text = "Удаление загрузок", muted = true)
                val deletePolicies = listOf(
                    Triple(
                        DownloadDeletePolicy.ASK,
                        "Спрашивать при удалении",
                        "Выбирать каждый раз: убрать из списка или удалить файл"
                    ),
                    Triple(
                        DownloadDeletePolicy.HISTORY_ONLY,
                        "Удалять только из истории загрузок",
                        "Скачанные файлы остаются в памяти устройства"
                    ),
                    Triple(
                        DownloadDeletePolicy.HISTORY_AND_FILE,
                        "Удалять из истории и с устройства",
                        "Удалять запись вместе с файлом в хранилище"
                    )
                )
                RufoxSegmentedGroup {
                    deletePolicies.forEachIndexed { idx, (policy, label, desc) ->
                        val selected = settings.downloads.deletePolicy == policy
                        RufoxSegmentedRow(
                            title = label,
                            subtitle = desc,
                            shape = RufoxShapes.segmented(idx, deletePolicies.size),
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = {
                                onUpdateSettings { it.copy(downloads = it.downloads.copy(deletePolicy = policy)) }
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

                Spacer(Modifier.height(14.dp))

                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Спрашивать перед сохранением файла",
                        checked = settings.downloads.askBeforeDownload,
                        shape = RufoxShapes.segmented(0, 2),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(downloads = it.downloads.copy(askBeforeDownload = v)) } }
                    )
                    RufoxSwitchRow(
                        title = "Передавать ссылки внешнему менеджеру загрузок",
                        checked = settings.downloads.externalManager,
                        shape = RufoxShapes.segmented(1, 2),
                        hapticsEnabled = settings.hapticsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(downloads = it.downloads.copy(externalManager = v)) } }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = settings.hapticsEnabled)
    }

    if (showFolderDialog) {
        val isCustom = !settings.downloads.downloadFolderUri.isNullOrBlank()
        val presets = listOf(
            "/storage/emulated/0/Download" to "Общая папка загрузок системы",
            "/storage/emulated/0/Download/Rufox" to "Отдельная подпапка Rufox"
        )
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Папка для загрузок", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RufoxSegmentedGroup {
                        presets.forEachIndexed { idx, (path, desc) ->
                            val selected = !isCustom && currentPath == path
                            RufoxSegmentedRow(
                                title = path,
                                subtitle = desc,
                                shape = RufoxShapes.segmented(idx, presets.size),
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            downloads = it.downloads.copy(
                                                downloadFolderUri = null,
                                                downloadFolderPath = path
                                            )
                                        )
                                    }
                                    showFolderDialog = false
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
                    RufoxSegmentedRow(
                        title = "Выбрать другую папку…",
                        subtitle = if (isCustom) currentPath else "Любая папка на устройстве или SD-карте",
                        icon = Icons.Rounded.Folder,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = {
                            showFolderDialog = false
                            onPickDownloadFolder()
                        }
                    )
                }
            },
            confirmButton = { RufoxPillButton(text = "Закрыть", primary = false) { showFolderDialog = false } }
        )
    }
}

@Composable
fun AboutScreen(
    versionName: String,
    versionCode: Int = 0,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    val versionLine = if (versionCode > 0) "Версия $versionName ($versionCode)" else "Версия $versionName"

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "О приложении")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RufoxShapes.Card,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ext.primarySoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Rufox Next",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = versionLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Модульный приватный браузер на базе GeckoView и Material 3 Expressive",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                RufoxSectionLabel(text = "Платформа и движок")
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Движок рендеринга",
                        subtitle = "Mozilla GeckoView 162 (arm64-v8a, Fission)",
                        shape = RufoxShapes.segmented(0, 3),
                        icon = Icons.Rounded.Code
                    )
                    RufoxSegmentedRow(
                        title = "Приватность и безопасность",
                        subtitle = "0 телеметрии, без Firefox Sync, Glean и рекламы Mozilla · AES-256-GCM",
                        shape = RufoxShapes.segmented(1, 3),
                        icon = Icons.Rounded.Security
                    )
                    RufoxSegmentedRow(
                        title = "Ключевые возможности",
                        subtitle = "WebExtensions, контейнеры, группы вкладок, Argon CIELAB + AMOLED, сертификаты Минцифры, локальный переводчик",
                        shape = RufoxShapes.segmented(2, 3),
                        icon = Icons.Rounded.Tune
                    )
                }
            }

            item {
                RufoxSectionLabel(text = "Исходный код и лицензия", muted = true)
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Репозиторий GitHub",
                        subtitle = "github.com/TenchMaviatorius2759/rufox-android-next",
                        shape = RufoxShapes.segmented(0, 2),
                        icon = Icons.Rounded.Language,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onOpenUrl("https://github.com/TenchMaviatorius2759/rufox-android-next") }
                    )
                    RufoxSegmentedRow(
                        title = "Лицензия",
                        subtitle = "Mozilla Public License 2.0 (MPL-2.0)",
                        shape = RufoxShapes.segmented(1, 2),
                        icon = Icons.Rounded.Info
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled)
    }
}
