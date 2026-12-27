package org.rufox.next.feature.home

import android.os.Build
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut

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
    tabCount: Int,
    onOpenUrl: (String) -> Unit,
    onCycleSearchEngine: () -> Unit,
    onOpenAddressInput: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onUpdateScale: (Int) -> Unit,
    onUpdateBookmarkSync: (Boolean) -> Unit,
    onMoveShortcutToFolder: (shortcutId: String, folderId: String?) -> Unit,
    onShiftShortcut: (shortcutId: String, delta: Int) -> Unit,
    onRemoveShortcut: (shortcutId: String) -> Unit,
    onRemoveFolder: (folderId: String) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onAddFolder: (name: String) -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var editingShortcut by remember { mutableStateOf<HomeShortcut?>(null) }
    var editingFolder by remember { mutableStateOf<HomeFolder?>(null) }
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
    val activeEngine = settings.search.activeEngine()

    val blurActive = openFolderId != null
    val contentModifier = if (blurActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.fillMaxSize().blur(18.dp)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(modifier = contentModifier) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Rufox",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.Bottom)
            ) {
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
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = { onOpenUrl(item.shortcut.url) },
                                onLongClick = { editingShortcut = item.shortcut }
                            )
                        }
                        is HomeTileItem.Folder -> {
                            FolderTileView(
                                folder = item.folder,
                                children = item.children,
                                tileSizeDp = tileSizeDp,
                                hapticsEnabled = settings.hapticsEnabled,
                                onClick = { openFolderId = item.folder.id },
                                onLongClick = { editingFolder = item.folder }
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
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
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
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                            .padding(start = 8.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .testTag("home_engine_chip")
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                    onCycleSearchEngine()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeEngine.shortLabel.take(2),
                                style = MaterialTheme.typography.labelMedium,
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
                            .background(MaterialTheme.colorScheme.surfaceContainer)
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
                                text = "Папка пуста. Удерживайте любой ярлык на главной, чтобы перенести его сюда.",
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
                                            hapticsEnabled = settings.hapticsEnabled,
                                            onClick = {
                                                openFolderId = null
                                                onOpenUrl(sc.url)
                                            },
                                            onLongClick = {
                                                openFolderId = null
                                                editingShortcut = sc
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
                            shape = RufoxShapes.segmented(0, 2),
                            icon = Icons.Rounded.Folder,
                            onClick = {
                                onMoveShortcutToFolder(target.id, null)
                                editingShortcut = null
                            }
                        )
                    } else {
                        val total = folders.size + 3
                        folders.forEachIndexed { idx, folder ->
                            RufoxSegmentedRow(
                                title = "В папку «${folder.name}»",
                                shape = RufoxShapes.segmented(idx, total),
                                icon = Icons.Rounded.Folder,
                                onClick = {
                                    onMoveShortcutToFolder(target.id, folder.id)
                                    editingShortcut = null
                                }
                            )
                        }
                        RufoxSegmentedRow(
                            title = "Сдвинуть левее",
                            shape = RufoxShapes.segmented(folders.size, total),
                            onClick = {
                                onShiftShortcut(target.id, -1)
                                editingShortcut = null
                            }
                        )
                        RufoxSegmentedRow(
                            title = "Сдвинуть правее",
                            shape = RufoxShapes.segmented(folders.size + 1, total),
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

    editingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { editingFolder = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(folder.name, style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Удалить папку? Ярлыки внутри неё вернутся на главную страницу.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { editingFolder = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onRemoveFolder(folder.id)
                    editingFolder = null
                }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTileView(
    label: String,
    badgeText: String,
    badgeColor: Color,
    tileSizeDp: Dp,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .rufoxPressScale(interactionSource, pressedScale = 0.94f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onClick()
                },
                onLongClick = {
                    RufoxHaptics.confirm(view, hapticsEnabled)
                    onLongClick()
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(tileSizeDp)
                .clip(RoundedCornerShape(19.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTileView(
    folder: HomeFolder,
    children: List<HomeShortcut>,
    tileSizeDp: Dp,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .rufoxPressScale(interactionSource, pressedScale = 0.94f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onClick()
                },
                onLongClick = {
                    RufoxHaptics.confirm(view, hapticsEnabled)
                    onLongClick()
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(tileSizeDp)
                .clip(RoundedCornerShape(19.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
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
    tileSizeDp: Dp,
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
                .background(MaterialTheme.colorScheme.surfaceContainer),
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
