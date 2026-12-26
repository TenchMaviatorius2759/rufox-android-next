package org.rufox.next.feature.home

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSectionLabel
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.ThemeMode

private sealed interface HomeTileItem {
    data class Site(val shortcut: HomeShortcut) : HomeTileItem
    data class Folder(val folder: HomeFolder, val children: List<HomeShortcut>) : HomeTileItem
    data object AddTile : HomeTileItem
}

@Composable
fun HomeScreen(
    settings: BrowserSettings,
    folders: List<HomeFolder>,
    shortcuts: List<HomeShortcut>,
    modeLabel: String,
    modeDotColor: Color,
    tabCount: Int,
    onOpenUrl: (String) -> Unit,
    onCycleMode: () -> Unit,
    onCycleSearchEngine: () -> Unit,
    onOpenAddressInput: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenMinistrySettings: () -> Unit,
    onUpdateScale: (Int) -> Unit,
    onUpdateBookmarkSync: (Boolean) -> Unit,
    onMoveShortcutToFolder: (shortcutId: String, folderId: String?) -> Unit,
    onShiftShortcut: (shortcutId: String, delta: Int) -> Unit,
    onRemoveShortcut: (shortcutId: String) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onAddFolder: (name: String) -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var editMode by remember { mutableStateOf(false) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var editingShortcut by remember { mutableStateOf<HomeShortcut?>(null) }
    var showHomeSettings by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val rootShortcuts = remember(shortcuts) { shortcuts.filter { it.folderId == null } }
    val gridItems = remember(rootShortcuts, folders, shortcuts) {
        buildList<HomeTileItem> {
            rootShortcuts.forEach { add(HomeTileItem.Site(it)) }
            folders.forEach { folder ->
                add(HomeTileItem.Folder(folder, shortcuts.filter { it.folderId == folder.id }))
            }
            add(HomeTileItem.AddTile)
        }
    }

    val tileScale = (settings.homeTileScalePercent.coerceIn(50, 200)) / 100f
    val tileSizeDp = (60f * tileScale).coerceIn(46f, 78f).dp
    val ministryActive = MinistryCertPolicy.isEnabled(settings.ministryCert)
    val ministrySummary = MinistryCertPolicy.summary(settings.ministryCert)

    val blurActive = openFolderId != null
    val contentModifier = if (blurActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.fillMaxSize().blur(18.dp)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(modifier = contentModifier) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(span = { GridItemSpan(4) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ext.primarySoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Rufox",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (settings.themeMode == ThemeMode.AMOLED) "GeckoView · AMOLED" else "GeckoView · Compose M3E",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (editMode) {
                    item(span = { GridItemSpan(4) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ext.primarySoft)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Нажмите на ярлык, чтобы перенести в папку или сдвинуть",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(4) }) {
                    RufoxSectionLabel(
                        text = if (settings.syncHomeWithBookmarks) "Избранное (из Закладок)" else "Ярлыки и папки",
                        muted = true,
                        trailing = {
                            Text(
                                text = "${settings.homeTileScalePercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }

                itemsIndexed(gridItems, key = { idx, item ->
                    when (item) {
                        is HomeTileItem.Site -> "site_${item.shortcut.id}"
                        is HomeTileItem.Folder -> "folder_${item.folder.id}"
                        HomeTileItem.AddTile -> "add_$idx"
                    }
                }) { _, item ->
                    when (item) {
                        is HomeTileItem.Site -> {
                            ShortcutTileView(
                                label = item.shortcut.title,
                                badgeText = item.shortcut.badgeText,
                                badgeColor = Color(item.shortcut.colorArgb),
                                tileSizeDp = tileSizeDp,
                                editMode = editMode,
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = {
                                    if (editMode) {
                                        editingShortcut = item.shortcut
                                    } else {
                                        onOpenUrl(item.shortcut.url)
                                    }
                                }
                            )
                        }
                        is HomeTileItem.Folder -> {
                            FolderTileView(
                                folder = item.folder,
                                children = item.children,
                                tileSizeDp = tileSizeDp,
                                editMode = editMode,
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = { openFolderId = item.folder.id }
                            )
                        }
                        HomeTileItem.AddTile -> {
                            AddTileView(
                                tileSizeDp = tileSizeDp,
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = { showAddDialog = true }
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(4) }) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RufoxShapes.Card)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RufoxShapes.Card)
                            .clickable {
                                RufoxHaptics.tap(view, settings.hapticsEnabled)
                                onOpenMinistrySettings()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Защита без телеметрии",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Минцифра: $ministrySummary",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RufoxStatusPill(
                            text = if (ministryActive) "Активно" else "Выкл",
                            tone = if (ministryActive) StatusTone.OK else StatusTone.WARN
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModeChipButton(
                    label = modeLabel,
                    dotColor = modeDotColor,
                    active = false,
                    hapticsEnabled = settings.hapticsEnabled,
                    onClick = onCycleMode
                )
                ModeChipButton(
                    label = if (editMode) "Готово" else "Изменить",
                    dotColor = null,
                    active = editMode,
                    hapticsEnabled = settings.hapticsEnabled,
                    onClick = { editMode = !editMode }
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable {
                            RufoxHaptics.tap(view, settings.hapticsEnabled)
                            showHomeSettings = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Настроить главную",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        .navigationBarsPadding()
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
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .padding(start = 8.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .testTag("home_engine_chip")
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable {
                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                    onCycleSearchEngine()
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = settings.searchEngine.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clickable {
                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                    onOpenAddressInput()
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "Поиск или адрес сайта",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                RufoxHaptics.tap(view, settings.hapticsEnabled)
                                onOpenTabs()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(1.8.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabCount.coerceAtMost(99).toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    RufoxCircleButton(
                        icon = Icons.Rounded.Menu,
                        contentDescription = "Меню",
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = onOpenMenu
                    )
                }
            }
        }

        val openedFolder = folders.firstOrNull { it.id == openFolderId }
        if (openedFolder != null) {
            val folderItems = shortcuts.filter { it.folderId == openedFolder.id }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { openFolderId = null },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RufoxShapes.Dialog,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RufoxShapes.Dialog)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${openedFolder.name} (${folderItems.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { openFolderId = null },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрыть",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (folderItems.isEmpty()) {
                            Text(
                                text = "Папка пуста. Включите «Изменить» на главной и перенесите сюда ярлык.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                folderItems.take(4).forEach { sc ->
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        ShortcutTileView(
                                            label = sc.title,
                                            badgeText = sc.badgeText,
                                            badgeColor = Color(sc.colorArgb),
                                            tileSizeDp = 58.dp,
                                            editMode = editMode,
                                            hapticsEnabled = settings.hapticsEnabled,
                                            onClick = {
                                                openFolderId = null
                                                if (editMode) {
                                                    editingShortcut = sc
                                                } else {
                                                    onOpenUrl(sc.url)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingShortcut?.let { target ->
        AlertDialog(
            onDismissRequest = { editingShortcut = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(target.title, style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    if (target.folderId != null) {
                        RufoxSegmentedRow(
                            title = "Вынести на главную",
                            subtitle = "Убрать из папки в общий список",
                            shape = RufoxShapes.segmented(0, 2),
                            icon = Icons.Rounded.Folder,
                            onClick = {
                                onMoveShortcutToFolder(target.id, null)
                                editingShortcut = null
                            }
                        )
                    } else {
                        folders.forEachIndexed { idx, folder ->
                            RufoxSegmentedRow(
                                title = "В папку «${folder.name}»",
                                subtitle = "Точный перенос без промахов",
                                shape = RufoxShapes.segmented(idx, folders.size + 3),
                                icon = Icons.Rounded.Folder,
                                onClick = {
                                    onMoveShortcutToFolder(target.id, folder.id)
                                    editingShortcut = null
                                }
                            )
                        }
                        RufoxSegmentedRow(
                            title = "Сдвинуть левее",
                            shape = RufoxShapes.segmented(folders.size, folders.size + 3),
                            onClick = {
                                onShiftShortcut(target.id, -1)
                                editingShortcut = null
                            }
                        )
                        RufoxSegmentedRow(
                            title = "Сдвинуть правее",
                            shape = RufoxShapes.segmented(folders.size + 1, folders.size + 3),
                            onClick = {
                                onShiftShortcut(target.id, 1)
                                editingShortcut = null
                            }
                        )
                    }
                    RufoxSegmentedRow(
                        title = "Удалить ярлык",
                        shape = RufoxShapes.segmented(1, 2),
                        onClick = {
                            onRemoveShortcut(target.id)
                            editingShortcut = null
                        }
                    )
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Готово", primary = false) { editingShortcut = null }
            }
        )
    }

    if (showHomeSettings) {
        AlertDialog(
            onDismissRequest = { showHomeSettings = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Настройка главной", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Масштаб плиток (50–200%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
                                    .clickable { onUpdateScale(pct) }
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
                    RufoxSwitchRow(
                        title = "Синхронизация с Закладками",
                        subtitle = "Единый источник вместо второй базы",
                        checked = settings.syncHomeWithBookmarks,
                        onCheckedChange = onUpdateBookmarkSync
                    )
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Готово") { showHomeSettings = false }
            }
        )
    }

    if (showAddDialog) {
        var nameInput by remember { mutableStateOf("") }
        var urlInput by remember { mutableStateOf("") }
        var isFolderTab by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(if (isFolderTab) "Новая папка" else "Новый ярлык", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(false to "Сайт", true to "Папка").forEach { (flag, label) ->
                            val selected = isFolderTab == flag
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { isFolderTab = flag }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(if (isFolderTab) "Название папки" else "Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!isFolderTab) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Адрес (например habr.com)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            dismissButton = {
                RufoxPillButton(text = "Отмена", primary = false) { showAddDialog = false }
            },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    if (isFolderTab && nameInput.isNotBlank()) {
                        onAddFolder(nameInput.trim())
                        showAddDialog = false
                    } else if (!isFolderTab && urlInput.isNotBlank()) {
                        onAddShortcut(nameInput.trim().ifEmpty { urlInput.trim() }, urlInput.trim())
                        showAddDialog = false
                    }
                }
            }
        )
    }
}

@Composable
private fun ModeChipButton(
    label: String,
    dotColor: Color?,
    active: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .rufoxPressScale(interactionSource)
            .clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = if (active) 0.dp else 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun ShortcutTileView(
    label: String,
    badgeText: String,
    badgeColor: Color,
    tileSizeDp: androidx.compose.ui.unit.Dp,
    editMode: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .rufoxPressScale(interactionSource, pressedScale = 0.94f)
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(tileSizeDp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        width = if (editMode) 1.5.dp else 1.dp,
                        color = if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(19.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText.take(2),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            if (editMode) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FolderTileView(
    folder: HomeFolder,
    children: List<HomeShortcut>,
    tileSizeDp: androidx.compose.ui.unit.Dp,
    editMode: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .rufoxPressScale(interactionSource, pressedScale = 0.94f)
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(tileSizeDp)
                .clip(RoundedCornerShape(19.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = if (editMode) 1.5.dp else 1.dp,
                    color = if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(19.dp)
                )
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0..1) {
                            val idx = row * 2 + col
                            val child = children.getOrNull(idx)
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(
                                        child?.let { Color(it.colorArgb) }
                                            ?: MaterialTheme.colorScheme.surfaceContainerHighest
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (child != null) {
                                    Text(
                                        text = child.badgeText.take(2),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(
            text = folder.name,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AddTileView(
    tileSizeDp: androidx.compose.ui.unit.Dp,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .rufoxPressScale(interactionSource, pressedScale = 0.94f)
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(tileSizeDp)
                .clip(RoundedCornerShape(19.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(19.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Добавить",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = "Добавить",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
