package org.rufox.next.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExpandableSearchBar
import org.rufox.next.core.design.RufoxExtensionIcon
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
import org.rufox.next.core.model.BackupExportSelection
import org.rufox.next.core.model.GeckoPrefKind
import org.rufox.next.core.model.GeckoPrefState
import org.rufox.next.core.model.ImportPreviewStats
import org.rufox.next.core.model.InstalledExtensionInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExtensionsScreen(
    extensions: List<InstalledExtensionInfo>,
    statusMessage: String?,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenAmoCatalog: () -> Unit,
    onPickXpiFile: () -> Unit,
    onInstallFromUrl: (String) -> Unit,
    onOpenExtensionDetail: (InstalledExtensionInfo) -> Unit,
    onToggleExtension: (extensionId: String, enabled: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var showUrlDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "Расширения")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Установка расширений (WebExtensions)")
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Каталог addons.mozilla.org",
                        shape = RufoxShapes.segmented(0, 3),
                        icon = Icons.Rounded.Language,
                        showChevron = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onOpenAmoCatalog
                    )
                    RufoxSegmentedRow(
                        title = "Установить из файла .xpi",
                        shape = RufoxShapes.segmented(1, 3),
                        icon = Icons.Rounded.Upload,
                        showChevron = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onPickXpiFile
                    )
                    RufoxSegmentedRow(
                        title = "Установить по прямой ссылке .xpi",
                        shape = RufoxShapes.segmented(2, 3),
                        icon = Icons.Rounded.Download,
                        showChevron = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { showUrlDialog = true }
                    )
                }

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    RufoxStatusPill(text = statusMessage, tone = StatusTone.PRIMARY)
                }

                RufoxSectionLabel(text = "Установленные (${extensions.size})", muted = true)
            }

            if (extensions.isEmpty()) {
                item {
                    RufoxSegmentedRow(title = "Расширения пока не установлены")
                }
            } else {
                itemsIndexed(extensions, key = { _, e -> e.id }) { idx, extInfo ->
                    val badge = extInfo.badgeText
                    val sub = buildList<String> {
                        add("v${extInfo.version}")
                        if (extInfo.creatorName.isNotBlank()) add(extInfo.creatorName)
                        if (extInfo.enabled) add("Активно") else add("Выкл")
                    }.joinToString(" · ")
                    RufoxSegmentedRow(
                        title = extInfo.name,
                        subtitle = sub,
                        shape = RufoxShapes.segmented(idx, extensions.size),
                        hapticsEnabled = hapticsEnabled,
                        leadingContent = {
                            RufoxExtensionIcon(
                                extensionId = extInfo.id,
                                size = 22.dp,
                                cornerRadius = 6.dp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = { onOpenExtensionDetail(extInfo) },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!badge.isNullOrBlank() && extInfo.enabled) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(ext.primarySoft)
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                RufoxSwitch(
                                    checked = extInfo.enabled,
                                    onCheckedChange = { next -> onToggleExtension(extInfo.id, next) }
                                )
                            }
                        }
                    )
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled)
    }

    if (showUrlDialog) {
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Ссылка на .xpi", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("https://.../addon.xpi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showUrlDialog = false } },
            confirmButton = {
                RufoxPillButton(text = "Установить") {
                    if (url.trim().startsWith("https://")) {
                        onInstallFromUrl(url.trim())
                        showUrlDialog = false
                    }
                }
            }
        )
    }
}

@Composable
fun ExtensionDetailScreen(
    extension: InstalledExtensionInfo,
    statusMessage: String? = null,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePrivateBrowsing: (Boolean) -> Unit,
    onOpenOptionsPage: (String) -> Unit,
    onOpenPopupPanel: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onOpenHomepage: (String) -> Unit,
    onUninstall: () -> Unit,
    onBack: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val optionsUrl = extension.optionsPageUrl
    val homeUrl = extension.homepageUrl
    val badge = extension.badgeText
    val updateDate = extension.updateDate
    val dateLabel = remember(extension.installedAtMillis, updateDate) {
        when {
            extension.installedAtMillis > 0L -> formatDateTime(extension.installedAtMillis)
            !updateDate.isNullOrBlank() -> updateDate
            else -> "Не указана"
        }
    }
    val allPerms = remember(extension.permissions, extension.origins) {
        (extension.permissions + extension.origins).distinct()
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = extension.name,
            subtitle = "Версия ${extension.version}"
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.Card)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(LocalRufoxColors.current.primarySoft),
                            contentAlignment = Alignment.Center
                        ) {
                            RufoxExtensionIcon(
                                extensionId = extension.id,
                                size = 26.dp,
                                cornerRadius = 7.dp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RufoxStatusPill(
                                text = if (extension.enabled) "Работает" else "Отключено",
                                tone = if (extension.enabled) StatusTone.OK else StatusTone.WARN
                            )
                            if (!badge.isNullOrBlank()) {
                                RufoxStatusPill(text = "Счётчик: $badge", tone = StatusTone.PRIMARY)
                            }
                        }
                    }
                    if (extension.description.isNotBlank()) {
                        Text(
                            text = extension.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val actionButtons = buildList<Pair<String, () -> Unit>> {
                        if (!optionsUrl.isNullOrBlank()) {
                            add("Настройки расширения" to { onOpenOptionsPage(optionsUrl) })
                        }
                        if (extension.hasAction) {
                            add("Открыть панель" to onOpenPopupPanel)
                        }
                    }
                    if (actionButtons.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            actionButtons.forEachIndexed { idx, (label, fn) ->
                                RufoxPillButton(
                                    text = label,
                                    primary = idx == 0,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = fn
                                )
                            }
                        }
                    }
                    if (!statusMessage.isNullOrBlank()) {
                        RufoxStatusPill(text = statusMessage, tone = StatusTone.PRIMARY)
                    }
                }
            }

            item {
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Включено",
                        checked = extension.enabled,
                        shape = RufoxShapes.segmented(0, 3),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = onToggleEnabled
                    )
                    RufoxSwitchRow(
                        title = "Разрешить в режиме Инкогнито",
                        checked = extension.allowedInPrivateBrowsing,
                        shape = RufoxShapes.segmented(1, 3),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = onTogglePrivateBrowsing
                    )
                    RufoxSegmentedRow(
                        title = "Проверить обновление",
                        subtitle = "Текущая версия: ${extension.version}",
                        shape = RufoxShapes.segmented(2, 3),
                        icon = Icons.Rounded.Download,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onCheckUpdate
                    )
                }
            }

            item {
                RufoxSectionLabel(text = "Сведения", muted = true)
                val detailRows = buildList<Triple<String, String, (() -> Unit)?>> {
                    add(Triple("Разработчик", extension.creatorName.ifBlank { "Не указан" }, null))
                    add(Triple("Версия", extension.version, null))
                    add(Triple("Источник установки", extension.installSource.ifBlank { "addons.mozilla.org" }, null))
                    add(Triple("Дата установки", dateLabel, null))
                    if (!homeUrl.isNullOrBlank()) {
                        add(Triple("Страница расширения", homeUrl) { onOpenHomepage(homeUrl) })
                    }
                }
                RufoxSegmentedGroup {
                    detailRows.forEachIndexed { idx, (label, value, click) ->
                        RufoxSegmentedRow(
                            title = label,
                            subtitle = value,
                            shape = RufoxShapes.segmented(idx, detailRows.size),
                            showChevron = click != null,
                            hapticsEnabled = hapticsEnabled,
                            onClick = click
                        )
                    }
                }
            }

            item {
                RufoxSectionLabel(text = "Разрешения (${allPerms.size})", muted = true)
                if (allPerms.isEmpty()) {
                    RufoxSegmentedRow(title = "Специальные разрешения не требуются")
                } else {
                    RufoxSegmentedGroup {
                        allPerms.forEachIndexed { idx, perm ->
                            RufoxSegmentedRow(
                                title = perm,
                                shape = RufoxShapes.segmented(idx, allPerms.size)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                RufoxPillButton(
                    text = "Удалить расширение",
                    primary = false,
                    danger = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = { confirmDelete = true }
                )
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Удалить ${extension.name}?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Расширение и его локальные настройки будут удалены из браузера.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { confirmDelete = false } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    confirmDelete = false
                    onUninstall()
                }
            }
        )
    }
}

@Composable
fun AboutConfigScreen(
    prefs: List<GeckoPrefState>,
    telemetryClean: Boolean,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onToggleBoolPref: (key: String, value: Boolean) -> Unit,
    onSelectIntPref: (key: String, value: Int) -> Unit,
    onResetPref: (key: String) -> Unit,
    onOpenFullAboutConfig: () -> Unit,
    onBack: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pickingChoicePref by remember { mutableStateOf<GeckoPrefState?>(null) }

    val q = query.trim().lowercase()
    val filtered = remember(prefs, q) {
        if (q.isEmpty()) prefs else prefs.filter { p ->
            p.spec.title.lowercase().contains(q) ||
                p.spec.key.lowercase().contains(q) ||
                p.spec.section.lowercase().contains(q)
        }
    }
    val sections = remember(filtered) {
        filtered.groupBy { it.spec.section }.entries.toList()
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "about:config")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                RufoxSegmentedRow(
                    title = "Открыть полный about:config",
                    subtitle = "Все параметры движка GeckoView во вкладке",
                    icon = Icons.Rounded.Code,
                    showChevron = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onOpenFullAboutConfig
                )
                Spacer(Modifier.height(6.dp))
                RufoxStatusPill(
                    text = if (telemetryClean) "Телеметрия Mozilla отключена" else "Обнаружен активный флаг телеметрии",
                    tone = if (telemetryClean) StatusTone.OK else StatusTone.WARN
                )
            }

            sections.forEach { (sectionName, itemsInSection) ->
                item(key = "sec_$sectionName") {
                    RufoxSectionLabel(text = sectionName)
                    RufoxSegmentedGroup {
                        itemsInSection.forEachIndexed { idx, prefState ->
                            val shape = RufoxShapes.segmented(idx, itemsInSection.size)
                            when (prefState.spec.kind) {
                                GeckoPrefKind.BOOL -> {
                                    RufoxSwitchRow(
                                        title = prefState.spec.title,
                                        subtitle = "${prefState.spec.summary}\n${prefState.spec.key}",
                                        checked = prefState.boolValue,
                                        shape = shape,
                                        hapticsEnabled = hapticsEnabled,
                                        onCheckedChange = { next -> onToggleBoolPref(prefState.spec.key, next) }
                                    )
                                }
                                GeckoPrefKind.INT_CHOICE -> {
                                    val chosenLabel = prefState.spec.choices
                                        .firstOrNull { it.value == prefState.intValue }
                                        ?.label
                                        ?: prefState.intValue.toString()
                                    RufoxSegmentedRow(
                                        title = prefState.spec.title,
                                        subtitle = "$chosenLabel · ${prefState.spec.key}",
                                        shape = shape,
                                        showChevron = true,
                                        hapticsEnabled = hapticsEnabled,
                                        onClick = { pickingChoicePref = prefState },
                                        trailing = if (prefState.isModified) {
                                            {
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .clickable { onResetPref(prefState.spec.key) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = "Сбросить",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        RufoxBottomDock(
            onBack = onBack,
            hideBackButton = searchExpanded,
            hapticsEnabled = hapticsEnabled
        ) {
            if (searchExpanded) {
                RufoxExpandableSearchBar(
                    expanded = true,
                    query = query,
                    placeholder = "Поиск параметра",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
                RufoxExpandableSearchBar(
                    expanded = false,
                    query = query,
                    placeholder = "Поиск параметра",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it }
                )
                RufoxCircleButton(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Открыть полный about:config",
                    hapticsEnabled = hapticsEnabled,
                    onClick = onOpenFullAboutConfig
                )
            }
        }
    }

    pickingChoicePref?.let { prefState ->
        AlertDialog(
            onDismissRequest = { pickingChoicePref = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(prefState.spec.title, style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    prefState.spec.choices.forEachIndexed { idx, choice ->
                        val selected = prefState.intValue == choice.value
                        RufoxSegmentedRow(
                            title = choice.label,
                            shape = RufoxShapes.segmented(idx, prefState.spec.choices.size),
                            onClick = {
                                onSelectIntPref(prefState.spec.key, choice.value)
                                pickingChoicePref = null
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
            dismissButton = {
                if (prefState.isModified) {
                    RufoxPillButton(text = "Сбросить", primary = false) {
                        onResetPref(prefState.spec.key)
                        pickingChoicePref = null
                    }
                }
            },
            confirmButton = { RufoxPillButton(text = "Отмена", primary = false) { pickingChoicePref = null } }
        )
    }
}

@Composable
fun BackupScreen(
    cookiesCount: Int,
    containerCookiesCount: Int,
    containersCount: Int,
    homeFoldersCount: Int,
    homeShortcutsCount: Int,
    bookmarkFoldersCount: Int,
    bookmarksCount: Int,
    historyCount: Int,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    previewStats: ImportPreviewStats?,
    statusMessage: String?,
    onRequestExport: (selection: BackupExportSelection, password: String?) -> Unit,
    onRequestPickImport: () -> Unit,
    onConfirmImport: (selection: BackupExportSelection) -> Unit,
    onCancelImportPreview: () -> Unit,
    onBack: () -> Unit
) {
    var exportSelection by remember { mutableStateOf(BackupExportSelection()) }
    var encrypt by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var repeatPassword by remember { mutableStateOf("") }

    var importSelection by remember(previewStats) {
        mutableStateOf(
            BackupExportSelection(
                includeCookies = (previewStats?.cookiesCount ?: 0) > 0,
                includeSettings = previewStats?.includesSettings ?: true,
                includeContainers = (previewStats?.newContainers ?: 0) > 0,
                includeHome = (previewStats?.newFolders ?: 0) > 0 || (previewStats?.newShortcuts ?: 0) > 0,
                includeBookmarks = (previewStats?.newBookmarks ?: 0) > 0 || (previewStats?.newBookmarkFolders ?: 0) > 0,
                includeHistory = (previewStats?.newHistory ?: 0) > 0
            )
        )
    }

    val anyExportSelected = exportSelection.includeCookies ||
        exportSelection.includeSettings ||
        exportSelection.includeContainers ||
        exportSelection.includeHome ||
        exportSelection.includeBookmarks ||
        exportSelection.includeHistory
    val passwordTooShort = encrypt && password.length < 8
    val passwordMismatch = encrypt && password != repeatPassword
    val canExport = anyExportSelected && (!encrypt || (!passwordTooShort && !passwordMismatch))

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = "Импорт и экспорт данных",
            subtitle = "Поддерживает архивы Rufox, файлы cookie и bookmarks.html"
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                RufoxSectionLabel(text = "Данные для экспорта")
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Cookie-файлы",
                        subtitle = "$cookiesCount cookie · $containerCookiesCount в контейнерах",
                        checked = exportSelection.includeCookies,
                        shape = RufoxShapes.segmented(0, 6),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { enabled ->
                            exportSelection = exportSelection.copy(includeCookies = enabled)
                            if (enabled) encrypt = true
                        }
                    )
                    RufoxSwitchRow(
                        title = "Настройки браузера и about:config",
                        subtitle = "Тема, поиск, DNS, защита от отслеживания, Минцифра",
                        checked = exportSelection.includeSettings,
                        shape = RufoxShapes.segmented(1, 6),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { exportSelection = exportSelection.copy(includeSettings = it) }
                    )
                    RufoxSwitchRow(
                        title = "Контейнеры",
                        subtitle = "$containersCount контейнеров и автодомены",
                        checked = exportSelection.includeContainers,
                        shape = RufoxShapes.segmented(2, 6),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { exportSelection = exportSelection.copy(includeContainers = it) }
                    )
                    RufoxSwitchRow(
                        title = "Домашняя страница",
                        subtitle = "$homeShortcutsCount ярлыков · $homeFoldersCount папок",
                        checked = exportSelection.includeHome,
                        shape = RufoxShapes.segmented(3, 6),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { exportSelection = exportSelection.copy(includeHome = it) }
                    )
                    RufoxSwitchRow(
                        title = "Закладки",
                        subtitle = "$bookmarksCount закладок · $bookmarkFoldersCount папок",
                        checked = exportSelection.includeBookmarks,
                        shape = RufoxShapes.segmented(4, 6),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { exportSelection = exportSelection.copy(includeBookmarks = it) }
                    )
                    RufoxSwitchRow(
                        title = "История посещений",
                        subtitle = "$historyCount записей",
                        checked = exportSelection.includeHistory,
                        shape = RufoxShapes.segmented(5, 6),
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { exportSelection = exportSelection.copy(includeHistory = it) }
                    )
                }

                Spacer(Modifier.height(10.dp))
                RufoxSectionLabel(text = "Шифрование (AES-256-GCM)", muted = true)
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Шифровать файл паролем",
                        subtitle = if (exportSelection.includeCookies && !encrypt) "Без пароля cookie будут в открытом виде" else "PBKDF2-HMAC-SHA256 · 310 000 итераций",
                        checked = encrypt,
                        shape = RufoxShapes.Card,
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = { encrypt = it }
                    )
                }
                AnimatedVisibility(
                    visible = encrypt,
                    enter = RufoxMotion.expandSectionEnter(),
                    exit = RufoxMotion.expandSectionExit()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.height(2.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Пароль (минимум 8 символов)") },
                            singleLine = true,
                            isError = password.isNotEmpty() && passwordTooShort,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = repeatPassword,
                            onValueChange = { repeatPassword = it },
                            label = { Text("Повторите пароль") },
                            singleLine = true,
                            isError = repeatPassword.isNotEmpty() && passwordMismatch,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RufoxPillButton(
                        text = "Экспортировать",
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            if (canExport) {
                                onRequestExport(
                                    exportSelection,
                                    if (encrypt) password else null
                                )
                            }
                        }
                    )
                    RufoxPillButton(
                        text = "Импортировать",
                        primary = false,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onRequestPickImport
                    )
                }

                AnimatedVisibility(
                    visible = !statusMessage.isNullOrBlank(),
                    enter = RufoxMotion.expandSectionEnter(),
                    exit = RufoxMotion.expandSectionExit()
                ) {
                    if (!statusMessage.isNullOrBlank()) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            RufoxStatusPill(text = statusMessage, tone = StatusTone.OK)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = previewStats != null,
                    enter = RufoxMotion.expandSectionEnter(),
                    exit = RufoxMotion.expandSectionExit()
                ) {
                    if (previewStats != null) {
                        Column {
                            Spacer(Modifier.height(12.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RufoxShapes.Card)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Содержимое файла резервной копии",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Дубликатов будет пропущено: ${previewStats.duplicatesSkipped}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                RufoxSegmentedGroup {
                                    RufoxSwitchRow(
                                        title = "Cookie-файлы",
                                        subtitle = if (previewStats.cookiesCount > 0) {
                                            "+${previewStats.cookiesCount} cookie · ${previewStats.containerCookiesCount} в контейнерах"
                                        } else {
                                            "Отсутствуют"
                                        },
                                        checked = importSelection.includeCookies && previewStats.cookiesCount > 0,
                                        shape = RufoxShapes.segmented(0, 6),
                                        hapticsEnabled = hapticsEnabled,
                                        onCheckedChange = {
                                            if (previewStats.cookiesCount > 0) {
                                                importSelection = importSelection.copy(includeCookies = it)
                                            }
                                        }
                                    )
                                    RufoxSwitchRow(
                                        title = "Настройки",
                                        subtitle = when {
                                            previewStats.includesSettings && previewStats.geckoPrefsCount > 0 ->
                                                "Есть в файле · about:config: ${previewStats.geckoPrefsCount}"
                                            previewStats.includesSettings -> "Есть в файле"
                                            else -> "Отсутствуют"
                                        },
                                        checked = importSelection.includeSettings && previewStats.includesSettings,
                                        shape = RufoxShapes.segmented(1, 6),
                                        hapticsEnabled = hapticsEnabled,
                                        onCheckedChange = {
                                            if (previewStats.includesSettings) {
                                                importSelection = importSelection.copy(includeSettings = it)
                                            }
                                        }
                                    )
                                    RufoxSwitchRow(
                                        title = "Контейнеры",
                                        subtitle = "+${previewStats.newContainers} новых",
                                        checked = importSelection.includeContainers,
                                        shape = RufoxShapes.segmented(2, 6),
                                        hapticsEnabled = hapticsEnabled,
                                        onCheckedChange = { importSelection = importSelection.copy(includeContainers = it) }
                                    )
                                    RufoxSwitchRow(
                                        title = "Домашняя страница",
                                        subtitle = "+${previewStats.newShortcuts} ярлыков · +${previewStats.newFolders} папок",
                                        checked = importSelection.includeHome,
                                        shape = RufoxShapes.segmented(3, 6),
                                        hapticsEnabled = hapticsEnabled,
                                        onCheckedChange = { importSelection = importSelection.copy(includeHome = it) }
                                    )
                                    RufoxSwitchRow(
                                        title = "Закладки",
                                        subtitle = "+${previewStats.newBookmarks} закладок · +${previewStats.newBookmarkFolders} папок",
                                        checked = importSelection.includeBookmarks,
                                        shape = RufoxShapes.segmented(4, 6),
                                        hapticsEnabled = hapticsEnabled,
                                        onCheckedChange = { importSelection = importSelection.copy(includeBookmarks = it) }
                                    )
                                    RufoxSwitchRow(
                                        title = "История",
                                        subtitle = "+${previewStats.newHistory} записей",
                                        checked = importSelection.includeHistory,
                                        shape = RufoxShapes.segmented(5, 6),
                                        hapticsEnabled = hapticsEnabled,
                                        onCheckedChange = { importSelection = importSelection.copy(includeHistory = it) }
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    RufoxPillButton(text = "Применить") { onConfirmImport(importSelection) }
                                    RufoxPillButton(text = "Отмена", primary = false, onClick = onCancelImportPreview)
                                }
                            }
                        }
                    }
                }
            }
        }

        RufoxBottomDock(onBack = onBack, hapticsEnabled = hapticsEnabled)
    }
}

private fun formatDateTime(millis: Long): String {
    return runCatching {
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(millis))
    }.getOrDefault("")
}
