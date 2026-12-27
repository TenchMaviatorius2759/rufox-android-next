package org.rufox.next.feature.home

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.RufoxContainer
import kotlin.math.hypot

private sealed interface HomeTileItem {
    data class Site(val shortcut: HomeShortcut) : HomeTileItem
    data class Folder(val folder: HomeFolder, val children: List<HomeShortcut>) : HomeTileItem
    data object AddTile : HomeTileItem
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: BrowserSettings,
    folders: List<HomeFolder>,
    shortcuts: List<HomeShortcut>,
    tabCount: Int,
    isPrivate: Boolean = false,
    activeContainer: RufoxContainer? = null,
    containers: List<RufoxContainer> = emptyList(),
    onSelectHomeMode: (isPrivate: Boolean, containerId: String?) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit,
    onSelectSearchEngine: (String) -> Unit,
    onOpenAddressInput: () -> Unit,
    onLongPressAddressBar: () -> Unit = {},
    onOpenTabs: () -> Unit,
    onLongPressTabs: () -> Unit = {},
    onOpenMenu: () -> Unit,
    onUpdateScale: (Int) -> Unit,
    onUpdateBookmarkSync: (Boolean) -> Unit,
    onMoveShortcutToFolder: (shortcutId: String, folderId: String?) -> Unit,
    onReorderShortcut: (draggedId: String, targetId: String, insertAfter: Boolean) -> Unit,
    onUpdateShortcut: (shortcutId: String, title: String, url: String) -> Unit,
    onRemoveShortcut: (shortcutId: String) -> Unit,
    onRenameFolder: (folderId: String, name: String) -> Unit,
    onRemoveFolder: (folderId: String) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onAddFolder: (name: String) -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val dragThresholdPx = with(density) { 12.dp.toPx() }

    var openFolderId by remember { mutableStateOf<String?>(null) }
    var editingShortcut by remember { mutableStateOf<HomeShortcut?>(null) }
    var editingFolder by remember { mutableStateOf<HomeFolder?>(null) }
    var showHomeSettings by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showEngineMenu by remember { mutableStateOf(false) }
    var showModeSheet by remember { mutableStateOf(false) }

    val tileBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggedSiteId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragMovedFar by remember { mutableStateOf(false) }
    var hoverFolderId by remember { mutableStateOf<String?>(null) }
    var hoverInsertSite by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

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
    val enabledEngines = remember(settings.search.engines) {
        settings.search.engines.filter { it.enabled }
    }

    val blurActive = openFolderId != null
    val animatedBlur by animateDpAsState(
        targetValue = if (blurActive) 18.dp else 0.dp,
        animationSpec = RufoxMotion.effectsSpec(180),
        label = "homeFolderBlur"
    )
    val contentModifier = if (animatedBlur > 0.5.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.fillMaxSize().blur(animatedBlur)
    } else {
        Modifier.fillMaxSize()
    }

    fun updateDropHover(sourceId: String, currentCenter: Offset) {
        var matchedFolder: String? = null
        var matchedSite: Pair<String, Boolean>? = null
        for ((key, rect) in tileBounds) {
            if (key.startsWith("folder_")) {
                val fid = key.removePrefix("folder_")
                val insetX = rect.width * 0.16f
                val insetY = rect.height * 0.16f
                val inner = Rect(rect.left + insetX, rect.top + insetY, rect.right - insetX, rect.bottom - insetY)
                if (inner.contains(currentCenter)) {
                    matchedFolder = fid
                    break
                }
            }
        }
        if (matchedFolder == null) {
            for ((key, rect) in tileBounds) {
                if (key.startsWith("site_")) {
                    val sid = key.removePrefix("site_")
                    if (sid != sourceId && rect.contains(currentCenter)) {
                        val after = currentCenter.x >= rect.center.x
                        matchedSite = sid to after
                        break
                    }
                }
            }
        }
        hoverFolderId = matchedFolder
        hoverInsertSite = matchedSite
    }

    fun clearDragState() {
        draggedSiteId = null
        dragOffset = Offset.Zero
        dragMovedFar = false
        hoverFolderId = null
        hoverInsertSite = null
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
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                val modeTint = when {
                    isPrivate -> MaterialTheme.colorScheme.primary
                    activeContainer != null -> Color(activeContainer.colorArgb)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val modeBg = when {
                    isPrivate -> ext.primarySoft
                    activeContainer != null -> Color(activeContainer.colorArgb).copy(alpha = 0.18f)
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }
                val modeLabel = when {
                    isPrivate -> "Инкогнито"
                    activeContainer != null -> activeContainer.name
                    else -> "Обычная"
                }
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(modeBg)
                        .clickable {
                            RufoxHaptics.tap(view, settings.hapticsEnabled)
                            showModeSheet = true
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    when {
                        isPrivate -> Icon(
                            imageVector = RufoxIcons.IncognitoMask,
                            contentDescription = null,
                            tint = modeTint,
                            modifier = Modifier.size(16.dp)
                        )
                        activeContainer != null -> Icon(
                            imageVector = RufoxIcons.containerIcon(activeContainer.iconKey),
                            contentDescription = null,
                            tint = modeTint,
                            modifier = Modifier.size(15.dp)
                        )
                        else -> RufoxTabCountIcon(
                            count = tabCount,
                            tint = modeTint,
                            size = 15.dp
                        )
                    }
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = modeTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Сменить режим вкладки",
                        tint = modeTint,
                        modifier = Modifier.size(15.dp)
                    )
                }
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
                            val key = "site_${item.shortcut.id}"
                            val isDragged = draggedSiteId == item.shortcut.id
                            val insertTarget = hoverInsertSite?.takeIf { it.first == item.shortcut.id }
                            Box(
                                modifier = Modifier
                                    .zIndex(if (isDragged) 10f else 0f)
                                    .onGloballyPositioned { coords ->
                                        if (!isDragged) {
                                            tileBounds[key] = coords.boundsInRoot()
                                        }
                                    }
                                    .graphicsLayer {
                                        if (isDragged) {
                                            translationX = dragOffset.x
                                            translationY = dragOffset.y
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                            alpha = 0.92f
                                        }
                                    }
                                    .pointerInput(item.shortcut.id, rootShortcuts, folders, settings.hapticsEnabled) {
                                        detectHomeTileTapOrDrag(
                                            touchSlop = touchSlop,
                                            onTap = {
                                                RufoxHaptics.tap(view, settings.hapticsEnabled)
                                                onOpenUrl(item.shortcut.url)
                                            },
                                            onLongPressStart = {
                                                RufoxHaptics.longPress(view, settings.hapticsEnabled)
                                                draggedSiteId = item.shortcut.id
                                                dragOffset = Offset.Zero
                                                dragMovedFar = false
                                                hoverFolderId = null
                                                hoverInsertSite = null
                                            },
                                            onDragDelta = { amount ->
                                                dragOffset += amount
                                                if (!dragMovedFar && hypot(dragOffset.x, dragOffset.y) >= dragThresholdPx) {
                                                    dragMovedFar = true
                                                }
                                                val originRect = tileBounds[key]
                                                if (dragMovedFar && originRect != null) {
                                                    updateDropHover(item.shortcut.id, originRect.center + dragOffset)
                                                }
                                            },
                                            onLongPressEnd = { finished ->
                                                val moved = dragMovedFar
                                                val targetFolder = hoverFolderId
                                                val targetSite = hoverInsertSite
                                                clearDragState()
                                                if (!finished) return@detectHomeTileTapOrDrag
                                                if (!moved) {
                                                    editingShortcut = item.shortcut
                                                } else if (targetFolder != null) {
                                                    RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                    onMoveShortcutToFolder(item.shortcut.id, targetFolder)
                                                } else if (targetSite != null) {
                                                    RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                    onReorderShortcut(item.shortcut.id, targetSite.first, targetSite.second)
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                ShortcutTileView(
                                    shortcut = item.shortcut,
                                    tileSizeDp = tileSizeDp
                                )
                                if (insertTarget != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(if (insertTarget.second) Alignment.CenterEnd else Alignment.CenterStart)
                                            .width(3.dp)
                                            .height(tileSizeDp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                        is HomeTileItem.Folder -> {
                            val key = "folder_${item.folder.id}"
                            val isDropHighlighted = hoverFolderId == item.folder.id
                            Box(
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        tileBounds[key] = coords.boundsInRoot()
                                    }
                                    .graphicsLayer {
                                        if (isDropHighlighted) {
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                        }
                                    }
                                    .pointerInput(item.folder.id, settings.hapticsEnabled) {
                                        detectHomeTileTapOrDrag(
                                            touchSlop = touchSlop,
                                            onTap = {
                                                RufoxHaptics.tap(view, settings.hapticsEnabled)
                                                openFolderId = item.folder.id
                                            },
                                            onLongPressStart = {
                                                RufoxHaptics.longPress(view, settings.hapticsEnabled)
                                            },
                                            onDragDelta = {},
                                            onLongPressEnd = { finished ->
                                                if (finished) {
                                                    editingFolder = item.folder
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                FolderTileView(
                                    folder = item.folder,
                                    children = item.children,
                                    tileSizeDp = tileSizeDp,
                                    highlighted = isDropHighlighted
                                )
                            }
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
                            .padding(start = 6.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .testTag("home_engine_chip")
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                    showEngineMenu = true
                                }
                                .padding(start = 6.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            RufoxFaviconIcon(
                                url = activeEngine.searchTemplate.replace("{query}", ""),
                                fallbackText = activeEngine.shortLabel,
                                fallbackColor = MaterialTheme.colorScheme.primary,
                                size = 22.dp,
                                cornerRadius = 11.dp
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Выбрать поисковую систему",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .combinedClickable(
                                    onClick = {
                                        RufoxHaptics.tap(view, settings.hapticsEnabled)
                                        onOpenAddressInput()
                                    },
                                    onLongClick = {
                                        RufoxHaptics.longPress(view, settings.hapticsEnabled)
                                        onLongPressAddressBar()
                                    }
                                ),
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

                    val homeTabsInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .rufoxPressScale(homeTabsInteraction, pressedScale = 0.94f)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .combinedClickable(
                                interactionSource = homeTabsInteraction,
                                indication = null,
                                onClick = {
                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                    onOpenTabs()
                                },
                                onLongClick = {
                                    RufoxHaptics.longPress(view, settings.hapticsEnabled)
                                    onLongPressTabs()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isPrivate -> Icon(
                                imageVector = RufoxIcons.IncognitoMask,
                                contentDescription = "Вкладки Инкогнито",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            activeContainer != null -> Icon(
                                imageVector = RufoxIcons.Container,
                                contentDescription = "Вкладки контейнера",
                                tint = Color(activeContainer.colorArgb),
                                modifier = Modifier.size(21.dp)
                            )
                            else -> RufoxTabCountIcon(
                                count = tabCount,
                                tint = MaterialTheme.colorScheme.onSurface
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
        var cachedFolder by remember { mutableStateOf<HomeFolder?>(null) }
        if (openedFolder != null) {
            cachedFolder = openedFolder
        }

        AnimatedVisibility(
            visible = openedFolder != null,
            enter = fadeIn(RufoxMotion.effectsSpec(150)),
            exit = fadeOut(RufoxMotion.effectsSpec(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { openFolderId = null }
            )
        }

        AnimatedVisibility(
            visible = openedFolder != null,
            enter = RufoxMotion.folderModalEnter(),
            exit = RufoxMotion.folderModalExit()
        ) {
            val shownFolder = openedFolder ?: cachedFolder
            if (shownFolder != null) {
                val folderItems = shortcuts.filter { it.folderId == shownFolder.id }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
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
                                    text = "${shownFolder.name} (${folderItems.size})",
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
                                    text = "Папка пуста. Перетащите любой ярлык на папку, чтобы добавить его сюда.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val rows = folderItems.chunked(4)
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rows.forEach { chunk ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            chunk.forEach { sc ->
                                                val tileInteraction = remember { MutableInteractionSource() }
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .rufoxPressScale(tileInteraction, pressedScale = 0.94f)
                                                        .combinedClickable(
                                                            interactionSource = tileInteraction,
                                                            indication = null,
                                                            onClick = {
                                                                RufoxHaptics.tap(view, settings.hapticsEnabled)
                                                                openFolderId = null
                                                                onOpenUrl(sc.url)
                                                            },
                                                            onLongClick = {
                                                                RufoxHaptics.longPress(view, settings.hapticsEnabled)
                                                                openFolderId = null
                                                                editingShortcut = sc
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    ShortcutTileView(
                                                        shortcut = sc,
                                                        tileSizeDp = 56.dp
                                                    )
                                                }
                                            }
                                            repeat(4 - chunk.size) {
                                                Box(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showModeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showModeSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RufoxShapes.SheetCompact
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Режим новой вкладки",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Обычная вкладка",
                        subtitle = "Стандартный профиль браузера",
                        shape = RufoxShapes.segmented(0, 2),
                        hapticsEnabled = settings.hapticsEnabled,
                        leadingContent = {
                            RufoxTabCountIcon(
                                count = tabCount,
                                tint = if (!isPrivate && activeContainer == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                size = 19.dp
                            )
                        },
                        trailing = if (!isPrivate && activeContainer == null) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                        onClick = {
                            onSelectHomeMode(false, null)
                            showModeSheet = false
                        }
                    )
                    RufoxSegmentedRow(
                        title = "Инкогнито",
                        subtitle = "Без истории и сохранения cookie",
                        shape = RufoxShapes.segmented(1, 2),
                        icon = RufoxIcons.IncognitoMask,
                        iconTint = if (isPrivate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        hapticsEnabled = settings.hapticsEnabled,
                        trailing = if (isPrivate) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                        onClick = {
                            onSelectHomeMode(true, null)
                            showModeSheet = false
                        }
                    )
                }
                if (containers.isNotEmpty()) {
                    RufoxSegmentedGroup {
                        containers.forEachIndexed { idx, container ->
                            val selected = !isPrivate && activeContainer?.id == container.id
                            val c = Color(container.colorArgb)
                            RufoxSegmentedRow(
                                title = container.name,
                                shape = RufoxShapes.segmented(idx, containers.size),
                                icon = RufoxIcons.containerIcon(container.iconKey),
                                iconTint = c,
                                iconBackground = c.copy(alpha = 0.16f),
                                hapticsEnabled = settings.hapticsEnabled,
                                trailing = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = c, modifier = Modifier.size(18.dp)) }
                                } else {
                                    null
                                },
                                onClick = {
                                    onSelectHomeMode(false, container.id)
                                    showModeSheet = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEngineMenu) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEngineMenu = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RufoxShapes.SheetCompact
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Поисковая система",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                RufoxSegmentedGroup {
                    enabledEngines.forEachIndexed { idx, engine ->
                        val selected = engine.id == activeEngine.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RufoxShapes.segmented(idx, enabledEngines.size))
                                .background(if (selected) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
                                .clickable {
                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                    onSelectSearchEngine(engine.id)
                                    showEngineMenu = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RufoxFaviconIcon(
                                url = engine.searchTemplate.replace("{query}", ""),
                                fallbackText = engine.shortLabel,
                                fallbackColor = MaterialTheme.colorScheme.primary,
                                size = 28.dp,
                                cornerRadius = 8.dp
                            )
                            Text(
                                text = engine.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
        }
    }

    editingShortcut?.let { target ->
        var titleInput by remember(target.id) { mutableStateOf(target.title) }
        var urlInput by remember(target.id) { mutableStateOf(target.url) }
        var showFolderPicker by remember(target.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editingShortcut = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Редактировать ярлык", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Адрес (URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (target.folderId != null) {
                        RufoxSegmentedRow(
                            title = "Вынести из папки на главную",
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = {
                                onMoveShortcutToFolder(target.id, null)
                                editingShortcut = null
                            }
                        )
                    } else if (folders.isNotEmpty()) {
                        RufoxSegmentedRow(
                            title = "Переместить в папку…",
                            showChevron = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { showFolderPicker = !showFolderPicker }
                        )
                        if (showFolderPicker) {
                            RufoxSegmentedGroup {
                                folders.forEachIndexed { idx, folder ->
                                    RufoxSegmentedRow(
                                        title = folder.name,
                                        shape = RufoxShapes.segmented(idx, folders.size),
                                        hapticsEnabled = settings.hapticsEnabled,
                                        onClick = {
                                            onMoveShortcutToFolder(target.id, folder.id)
                                            editingShortcut = null
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true, hapticsEnabled = settings.hapticsEnabled) {
                    onRemoveShortcut(target.id)
                    editingShortcut = null
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить", hapticsEnabled = settings.hapticsEnabled) {
                    if (urlInput.isNotBlank()) {
                        onUpdateShortcut(target.id, titleInput.trim().ifEmpty { urlInput.trim() }, urlInput.trim())
                        editingShortcut = null
                    }
                }
            }
        )
    }

    editingFolder?.let { folder ->
        var nameInput by remember(folder.id) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { editingFolder = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Редактировать папку", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Название папки") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onRemoveFolder(folder.id)
                    editingFolder = null
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    if (nameInput.isNotBlank()) {
                        onRenameFolder(folder.id, nameInput.trim())
                        editingFolder = null
                    }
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

private suspend fun PointerInputScope.detectHomeTileTapOrDrag(
    touchSlop: Float,
    onTap: () -> Unit,
    onLongPressStart: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onLongPressEnd: (finished: Boolean) -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed) return@awaitEachGesture
        val downPos = down.position
        var tapped = false
        var aborted = false

        val waitOutcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    aborted = true
                    return@withTimeoutOrNull false
                }
                if (!change.pressed) {
                    if (!change.isConsumed && (change.position - downPos).getDistance() <= touchSlop) {
                        tapped = true
                        change.consume()
                    }
                    return@withTimeoutOrNull false
                }
                if (change.isConsumed || (change.position - downPos).getDistance() > touchSlop) {
                    aborted = true
                    return@withTimeoutOrNull false
                }
            }
        }

        if (tapped) {
            onTap()
            return@awaitEachGesture
        }
        if (aborted || waitOutcome != null) {
            return@awaitEachGesture
        }

        onLongPressStart()
        var completed = false
        try {
            completed = drag(down.id) { change ->
                val delta = change.positionChange()
                change.consume()
                onDragDelta(delta)
            }
        } finally {
            onLongPressEnd(completed)
        }
    }
}

@Composable
private fun ShortcutTileView(
    shortcut: HomeShortcut,
    tileSizeDp: Dp
) {
    Column(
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
            RufoxFaviconIcon(
                url = shortcut.url,
                fallbackText = shortcut.badgeText,
                fallbackColor = Color(shortcut.colorArgb),
                size = 34.dp,
                cornerRadius = 10.dp
            )
        }
        Text(
            text = shortcut.title,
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
    tileSizeDp: Dp,
    highlighted: Boolean
) {
    val borderMod = if (highlighted) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(19.dp))
    } else {
        Modifier
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(tileSizeDp)
                .clip(RoundedCornerShape(19.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .then(borderMod)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0..1) {
                            val idx = row * 2 + col
                            val child = children.getOrNull(idx)
                            if (child != null) {
                                RufoxFaviconIcon(
                                    url = child.url,
                                    fallbackText = child.badgeText,
                                    fallbackColor = Color(child.colorArgb),
                                    size = 18.dp,
                                    cornerRadius = 5.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                )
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
