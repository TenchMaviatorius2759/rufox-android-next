package org.rufox.next.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxFloatingMenuOverlay
import org.rufox.next.core.design.RufoxFloatingMenuRow
import org.rufox.next.core.design.RufoxGlassDialogOverlay
import org.rufox.next.core.design.RufoxGlassRole
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxLiquidGlassSurface
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.design.rememberRufoxLiquidBackdropState
import org.rufox.next.core.design.rufoxBlurLayer
import org.rufox.next.core.design.rufoxLiquidBackdropSource
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.design.spec
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.GridDragSlotLogic
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeFolderLogic
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.RufoxContainer
import kotlin.math.hypot
import kotlin.math.roundToInt

private class HomeBoundsHolder(var rect: Rect = Rect.Zero)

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
    privateTabCount: Int = 0,
    hasUndoBanner: Boolean = false,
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
    onMoveShortcutToFolder: (shortcutId: String, folderId: String?) -> Unit,
    onDropShortcutFromFolder: (shortcutId: String, targetFolderId: String?, reorderTargetId: String?, insertAfter: Boolean) -> Unit = { id, fid, _, _ ->
        onMoveShortcutToFolder(id, fid)
    },
    onCreateFolderFromShortcuts: (draggedId: String, targetId: String, folderName: String) -> Unit = { _, _, _ -> },
    onReorderShortcut: (draggedId: String, targetId: String, insertAfter: Boolean) -> Unit,
    onReorderHomeTile: (draggedKey: String, targetKey: String, insertAfter: Boolean) -> Unit = { _, _, _ -> },
    onUpdateShortcut: (shortcutId: String, title: String, url: String) -> Unit,
    onRemoveShortcut: (shortcutId: String) -> Unit,
    onRenameFolder: (folderId: String, name: String) -> Unit,
    onRemoveFolder: (folderId: String) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onAddFolder: (name: String) -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val modalSpec = remember { RufoxGlassRole.MODAL_SHEET.spec() }
    val homeBackdrop = rememberRufoxLiquidBackdropState()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val dragThresholdPx = with(density) { 12.dp.toPx() }
    val folderEscapeMarginPx = with(density) { 14.dp.toPx() }

    var openFolderId by remember { mutableStateOf<String?>(null) }
    var folderOrigin by remember { mutableStateOf(TransformOrigin.Center) }
    var editingShortcut by remember { mutableStateOf<HomeShortcut?>(null) }
    var editingFolder by remember { mutableStateOf<HomeFolder?>(null) }
    var pendingCreateFolder by remember { mutableStateOf<Pair<HomeShortcut, HomeShortcut>?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showEngineMenu by remember { mutableStateOf(false) }
    var showModeSheet by remember { mutableStateOf(false) }

    val rootBoundsHolder = remember { HomeBoundsHolder() }
    val tileBounds = remember { HashMap<String, Rect>() }
    var draggedSiteId by remember { mutableStateOf<String?>(null) }
    var draggedFolderId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragMovedFar by remember { mutableStateOf(false) }
    var hoverFolderId by remember { mutableStateOf<String?>(null) }
    var hoverMergeSiteId by remember { mutableStateOf<String?>(null) }
    var hoverInsertTile by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val folderCardBoundsHolder = remember { HomeBoundsHolder() }
    val folderTileBounds = remember { HashMap<String, Rect>() }
    var folderDragSite by remember { mutableStateOf<HomeShortcut?>(null) }
    var folderDragOriginRect by remember { mutableStateOf<Rect?>(null) }
    var folderDragOffset by remember { mutableStateOf(Offset.Zero) }
    var folderDragMovedFar by remember { mutableStateOf(false) }
    var folderDragEscaped by remember { mutableStateOf(false) }
    var hoverInFolderInsert by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val rootShortcuts = remember(shortcuts) { shortcuts.filter { it.folderId == null } }
    val orderedTileKeys = remember(rootShortcuts, folders, shortcuts, settings.homeTileOrder) {
        HomeFolderLogic.orderedRootKeys(folders, shortcuts, settings.homeTileOrder)
    }
    val gridItems = remember(rootShortcuts, folders, shortcuts, orderedTileKeys) {
        val siteByKey = rootShortcuts.associateBy { HomeFolderLogic.siteKey(it.id) }
        val folderByKey = folders.associateBy { HomeFolderLogic.folderKey(it.id) }
        buildList<HomeTileItem> {
            orderedTileKeys.forEach { key ->
                siteByKey[key]?.let { add(HomeTileItem.Site(it)) }
                folderByKey[key]?.let { folder ->
                    add(HomeTileItem.Folder(folder, shortcuts.filter { it.folderId == folder.id }))
                }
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

    val anyDialogOpen = pendingCreateFolder != null || editingShortcut != null || editingFolder != null || showAddDialog
    val blurActive = (openFolderId != null && !folderDragEscaped) || anyDialogOpen
    val animatedBlur by animateDpAsState(
        targetValue = if (blurActive) 18.dp else 0.dp,
        animationSpec = RufoxMotion.effectsSpec(180),
        label = "homeFolderBlur"
    )
    val contentModifier = Modifier
        .fillMaxSize()
        .rufoxBlurLayer(animatedBlur)
        .rufoxLiquidBackdropSource(homeBackdrop)

    val homeGlassRedraw: () -> Int = {
        shortcuts.size * 31 + folders.size * 17 +
            (if (blurActive) 1 else 0) +
            (if (showEngineMenu) 3 else 0) +
            (if (showModeSheet) 5 else 0) +
            (if (openFolderId != null) 7 else 0) +
            (if (anyDialogOpen) 11 else 0)
    }

    BackHandler(
        enabled = openFolderId != null || showEngineMenu || showModeSheet || anyDialogOpen
    ) {
        when {
            pendingCreateFolder != null -> pendingCreateFolder = null
            editingShortcut != null -> editingShortcut = null
            editingFolder != null -> editingFolder = null
            showAddDialog -> showAddDialog = false
            showEngineMenu -> showEngineMenu = false
            showModeSheet -> showModeSheet = false
            openFolderId != null -> openFolderId = null
        }
    }

    fun resolveCanonicalHomeInsert(sourceKey: String, targetKey: String, pointerAfterCenter: Boolean): Pair<String, Boolean>? {
        val fromIdx = orderedTileKeys.indexOf(sourceKey)
        val toIdx = orderedTileKeys.indexOf(targetKey)
        val canonical = GridDragSlotLogic.resolveCanonicalDrop(
            fromIndex = fromIdx,
            targetIndex = toIdx,
            pointerAfterCenter = pointerAfterCenter,
            itemCount = orderedTileKeys.size,
            columns = 4
        ) ?: return null
        val anchorKey = orderedTileKeys.getOrNull(canonical.targetIndex) ?: return null
        return anchorKey to canonical.insertAfter
    }

    fun updateDropHover(sourceId: String, currentCenter: Offset, excludeFolderId: String? = null) {
        var matchedFolder: String? = null
        var matchedMergeSite: String? = null
        var matchedTile: Pair<String, Boolean>? = null
        val sourceKey = HomeFolderLogic.siteKey(sourceId)
        for ((key, rect) in tileBounds) {
            if (key == sourceKey || !rect.contains(currentCenter)) continue
            if (key.startsWith("folder_")) {
                val fid = key.removePrefix("folder_")
                if (fid == excludeFolderId) continue
                val insetX = rect.width * 0.22f
                val insetY = rect.height * 0.14f
                val inner = Rect(rect.left + insetX, rect.top + insetY, rect.right - insetX, rect.bottom - insetY)
                if (inner.contains(currentCenter)) {
                    matchedFolder = fid
                } else {
                    matchedTile = resolveCanonicalHomeInsert(sourceKey, key, currentCenter.x >= rect.center.x)
                }
                break
            } else if (key.startsWith("site_")) {
                val sid = key.removePrefix("site_")
                val edgeX = rect.width * 0.26f
                val edgeY = rect.height * 0.14f
                val centerBox = Rect(
                    rect.left + edgeX,
                    rect.top + edgeY,
                    rect.right - edgeX,
                    rect.bottom - edgeY
                )
                if (centerBox.contains(currentCenter)) {
                    matchedMergeSite = sid
                } else {
                    matchedTile = resolveCanonicalHomeInsert(sourceKey, key, currentCenter.x >= rect.center.x)
                }
                break
            }
        }
        val prevMergeKey = hoverFolderId ?: hoverMergeSiteId
        val nextMergeKey = matchedFolder ?: matchedMergeSite
        if (nextMergeKey != null && nextMergeKey != prevMergeKey) {
            RufoxHaptics.tap(view, settings.hapticsEnabled)
        } else if (matchedTile != null && matchedTile != hoverInsertTile) {
            RufoxHaptics.tap(view, settings.hapticsEnabled)
        }
        hoverFolderId = matchedFolder
        hoverMergeSiteId = matchedMergeSite
        hoverInsertTile = matchedTile
    }

    fun updateFolderReorderHover(sourceFolderId: String, currentCenter: Offset) {
        val sourceKey = HomeFolderLogic.folderKey(sourceFolderId)
        var matchedTile: Pair<String, Boolean>? = null
        for ((key, rect) in tileBounds) {
            if (key == sourceKey || !rect.contains(currentCenter)) continue
            if (key.startsWith("site_") || key.startsWith("folder_")) {
                matchedTile = resolveCanonicalHomeInsert(sourceKey, key, currentCenter.x >= rect.center.x)
                break
            }
        }
        if (matchedTile != null && matchedTile != hoverInsertTile) {
            RufoxHaptics.tap(view, settings.hapticsEnabled)
        }
        hoverFolderId = null
        hoverMergeSiteId = null
        hoverInsertTile = matchedTile
    }

    fun updateInFolderHover(sourceId: String, folderId: String, currentCenter: Offset) {
        val folderItems = shortcuts.filter { it.folderId == folderId }
        val fromIdx = folderItems.indexOfFirst { it.id == sourceId }
        var matched: Pair<String, Boolean>? = null
        for ((sid, rect) in folderTileBounds) {
            if (sid != sourceId && rect.contains(currentCenter)) {
                val toIdx = folderItems.indexOfFirst { it.id == sid }
                val canonical = GridDragSlotLogic.resolveCanonicalDrop(
                    fromIndex = fromIdx,
                    targetIndex = toIdx,
                    pointerAfterCenter = currentCenter.x >= rect.center.x,
                    itemCount = folderItems.size,
                    columns = 4
                )
                matched = canonical?.let { c ->
                    folderItems.getOrNull(c.targetIndex)?.id?.let { it to c.insertAfter }
                }
                break
            }
        }
        if (matched != null && matched != hoverInFolderInsert) {
            RufoxHaptics.tap(view, settings.hapticsEnabled)
        }
        hoverInFolderInsert = matched
    }

    fun clearDragState() {
        draggedSiteId = null
        draggedFolderId = null
        dragOffset = Offset.Zero
        dragMovedFar = false
        hoverFolderId = null
        hoverMergeSiteId = null
        hoverInsertTile = null
    }

    fun clearFolderDragState() {
        folderDragSite = null
        folderDragOriginRect = null
        folderDragOffset = Offset.Zero
        folderDragMovedFar = false
        folderDragEscaped = false
        hoverInFolderInsert = null
        hoverFolderId = null
        hoverMergeSiteId = null
        hoverInsertTile = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .onGloballyPositioned { rootBoundsHolder.rect = it.boundsInRoot() }
    ) {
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
                if (isPrivate || activeContainer != null) {
                    val modeTint = if (isPrivate) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color(activeContainer?.colorArgb ?: 0xFF8AB4F8L)
                    }
                    val modeBg = if (isPrivate) {
                        ext.primarySoft
                    } else {
                        modeTint.copy(alpha = 0.18f)
                    }
                    val modeLabel = if (isPrivate) "Инкогнито" else activeContainer?.name.orEmpty()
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
                        if (isPrivate) {
                            Icon(
                                imageVector = RufoxIcons.IncognitoMask,
                                contentDescription = null,
                                tint = modeTint,
                                modifier = Modifier.size(16.dp)
                            )
                        } else if (activeContainer != null) {
                            Icon(
                                imageVector = RufoxIcons.containerIcon(activeContainer.iconKey),
                                contentDescription = null,
                                tint = modeTint,
                                modifier = Modifier.size(15.dp)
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
            }

            val gridBottomPad by animateDpAsState(
                targetValue = if (hasUndoBanner) 72.dp else 12.dp,
                animationSpec = RufoxMotion.effectsSpec(220),
                label = "homeUndoGap"
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = gridBottomPad),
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
                            val key = HomeFolderLogic.siteKey(item.shortcut.id)
                            val isDragged = draggedSiteId == item.shortcut.id
                            val isMergeTarget = hoverMergeSiteId == item.shortcut.id
                            val insertTarget = hoverInsertTile?.takeIf { it.first == key }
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
                                        } else if (isMergeTarget) {
                                            scaleX = 1.08f
                                            scaleY = 1.08f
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
                                                draggedFolderId = null
                                                dragOffset = Offset.Zero
                                                dragMovedFar = false
                                                hoverFolderId = null
                                                hoverMergeSiteId = null
                                                hoverInsertTile = null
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
                                                val targetMerge = hoverMergeSiteId
                                                val targetTile = hoverInsertTile
                                                clearDragState()
                                                if (!finished) return@detectHomeTileTapOrDrag
                                                if (!moved) {
                                                    editingShortcut = item.shortcut
                                                } else if (targetFolder != null) {
                                                    RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                    onMoveShortcutToFolder(item.shortcut.id, targetFolder)
                                                } else if (targetMerge != null) {
                                                    val targetSc = rootShortcuts.firstOrNull { it.id == targetMerge }
                                                    if (targetSc != null) {
                                                        RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                        pendingCreateFolder = item.shortcut to targetSc
                                                    }
                                                } else if (targetTile != null) {
                                                    RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                    onReorderHomeTile(key, targetTile.first, targetTile.second)
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                ShortcutTileView(
                                    shortcut = item.shortcut,
                                    tileSizeDp = tileSizeDp,
                                    mergeHighlighted = isMergeTarget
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
                            val key = HomeFolderLogic.folderKey(item.folder.id)
                            val isDragged = draggedFolderId == item.folder.id
                            val isDropHighlighted = hoverFolderId == item.folder.id
                            val insertTarget = hoverInsertTile?.takeIf { it.first == key }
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
                                        } else if (isDropHighlighted) {
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                        }
                                    }
                                    .pointerInput(item.folder.id, rootShortcuts, folders, settings.hapticsEnabled) {
                                        detectHomeTileTapOrDrag(
                                            touchSlop = touchSlop,
                                            onTap = {
                                                RufoxHaptics.tap(view, settings.hapticsEnabled)
                                                val tileRect = tileBounds[key]
                                                val rootRect = rootBoundsHolder.rect
                                                folderOrigin = if (tileRect != null && rootRect.width > 1f && rootRect.height > 1f) {
                                                    val fx = ((tileRect.center.x - rootRect.left) / rootRect.width).coerceIn(0.08f, 0.92f)
                                                    val fy = ((tileRect.center.y - rootRect.top) / rootRect.height).coerceIn(0.08f, 0.92f)
                                                    TransformOrigin(fx, fy)
                                                } else {
                                                    TransformOrigin.Center
                                                }
                                                openFolderId = item.folder.id
                                            },
                                            onLongPressStart = {
                                                RufoxHaptics.longPress(view, settings.hapticsEnabled)
                                                draggedFolderId = item.folder.id
                                                draggedSiteId = null
                                                dragOffset = Offset.Zero
                                                dragMovedFar = false
                                                hoverFolderId = null
                                                hoverMergeSiteId = null
                                                hoverInsertTile = null
                                            },
                                            onDragDelta = { amount ->
                                                dragOffset += amount
                                                if (!dragMovedFar && hypot(dragOffset.x, dragOffset.y) >= dragThresholdPx) {
                                                    dragMovedFar = true
                                                }
                                                val originRect = tileBounds[key]
                                                if (dragMovedFar && originRect != null) {
                                                    updateFolderReorderHover(item.folder.id, originRect.center + dragOffset)
                                                }
                                            },
                                            onLongPressEnd = { finished ->
                                                val moved = dragMovedFar
                                                val targetTile = hoverInsertTile
                                                clearDragState()
                                                if (!finished) return@detectHomeTileTapOrDrag
                                                if (!moved) {
                                                    editingFolder = item.folder
                                                } else if (targetTile != null) {
                                                    RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                    onReorderHomeTile(key, targetTile.first, targetTile.second)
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

            Surface(
                color = MaterialTheme.colorScheme.surface,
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
                            isPrivate -> RufoxTabCountIcon(
                                count = privateTabCount,
                                tint = MaterialTheme.colorScheme.onSurface,
                                showPrivateBadge = true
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
        val folderOverlayVisible = openedFolder != null
        val folderCardAlpha by animateFloatAsState(
            targetValue = if (folderDragEscaped) 0f else 1f,
            animationSpec = RufoxMotion.effectsSpec(150),
            label = "homeFolderEscapeAlpha"
        )
        val folderCardScale by animateFloatAsState(
            targetValue = if (folderDragEscaped) 0.90f else 1f,
            animationSpec = RufoxMotion.fastSpatialSpec(),
            label = "homeFolderEscapeScale"
        )

        AnimatedVisibility(
            visible = folderOverlayVisible,
            enter = fadeIn(RufoxMotion.effectsSpec(150)),
            exit = fadeOut(RufoxMotion.effectsSpec(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = folderCardAlpha }
                    .background(ext.scrim)
                    .clickable(
                        enabled = !folderDragEscaped,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { openFolderId = null }
            )
        }

        AnimatedVisibility(
            visible = folderOverlayVisible,
            enter = RufoxMotion.folderModalEnter(folderOrigin),
            exit = RufoxMotion.folderModalExit(folderOrigin)
        ) {
            val shownFolder = openedFolder ?: cachedFolder
            if (shownFolder != null) {
                val folderItems = shortcuts.filter { it.folderId == shownFolder.id }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            enabled = !folderDragEscaped,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { openFolderId = null },
                    contentAlignment = Alignment.Center
                ) {
                    RufoxLiquidGlassSurface(
                        backdrop = homeBackdrop,
                        shape = RufoxShapes.Dialog,
                        tintColor = glass.modalTint,
                        fallbackColor = glass.modalFallback,
                        blurRadius = modalSpec.blurRadius,
                        refractionHeight = modalSpec.refractionHeight,
                        dispersion = modalSpec.dispersion,
                        vibrancy = modalSpec.vibrancy,
                        specularColor = glass.specularHighlight,
                        specularAlpha = glass.specularAlpha,
                        innerGlowColor = glass.innerGlowColor,
                        innerGlowAlpha = glass.innerGlowAlpha,
                        shadowElevation = modalSpec.shadowElevation,
                        redrawSignal = homeGlassRedraw,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .graphicsLayer {
                                alpha = folderCardAlpha
                                scaleX = folderCardScale
                                scaleY = folderCardScale
                            }
                            .onGloballyPositioned { coords ->
                                if (!folderDragEscaped) {
                                    folderCardBoundsHolder.rect = coords.boundsInRoot()
                                }
                            }
                            .clickable(
                                enabled = !folderDragEscaped,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = shownFolder.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.clickable(enabled = !folderDragEscaped) {
                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                    openFolderId = null
                                    editingFolder = shownFolder
                                }
                            )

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
                                                val isDraggedInFolder = folderDragSite?.id == sc.id
                                                val inFolderInsert = hoverInFolderInsert?.takeIf { it.first == sc.id }
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .zIndex(if (isDraggedInFolder) 12f else 0f)
                                                        .onGloballyPositioned { coords ->
                                                            if (!isDraggedInFolder) {
                                                                folderTileBounds[sc.id] = coords.boundsInRoot()
                                                            }
                                                        }
                                                        .graphicsLayer {
                                                            if (isDraggedInFolder) {
                                                                if (folderDragEscaped) {
                                                                    alpha = 0f
                                                                } else {
                                                                    translationX = folderDragOffset.x
                                                                    translationY = folderDragOffset.y
                                                                    scaleX = 1.08f
                                                                    scaleY = 1.08f
                                                                    alpha = 0.94f
                                                                }
                                                            }
                                                        }
                                                        .pointerInput(sc.id, shownFolder.id, folderItems, rootShortcuts, folders, settings.hapticsEnabled) {
                                                            detectHomeTileTapOrDrag(
                                                                touchSlop = touchSlop,
                                                                onTap = {
                                                                    RufoxHaptics.tap(view, settings.hapticsEnabled)
                                                                    openFolderId = null
                                                                    onOpenUrl(sc.url)
                                                                },
                                                                onLongPressStart = {
                                                                    RufoxHaptics.longPress(view, settings.hapticsEnabled)
                                                                    folderDragSite = sc
                                                                    folderDragOriginRect = folderTileBounds[sc.id]
                                                                    folderDragOffset = Offset.Zero
                                                                    folderDragMovedFar = false
                                                                    folderDragEscaped = false
                                                                    hoverInFolderInsert = null
                                                                    hoverFolderId = null
                                                                    hoverMergeSiteId = null
                                                                    hoverInsertTile = null
                                                                },
                                                                onDragDelta = { amount ->
                                                                    folderDragOffset += amount
                                                                    if (!folderDragMovedFar && hypot(folderDragOffset.x, folderDragOffset.y) >= dragThresholdPx) {
                                                                        folderDragMovedFar = true
                                                                    }
                                                                    val origin = folderDragOriginRect
                                                                    if (folderDragMovedFar && origin != null) {
                                                                        val centerNow = origin.center + folderDragOffset
                                                                        if (!folderDragEscaped) {
                                                                            val card = folderCardBoundsHolder.rect
                                                                            val escapeBounds = Rect(
                                                                                card.left - folderEscapeMarginPx,
                                                                                card.top - folderEscapeMarginPx,
                                                                                card.right + folderEscapeMarginPx,
                                                                                card.bottom + folderEscapeMarginPx
                                                                            )
                                                                            if (card.width > 1f && !escapeBounds.contains(centerNow)) {
                                                                                folderDragEscaped = true
                                                                                hoverInFolderInsert = null
                                                                                RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                                                updateDropHover(sc.id, centerNow, excludeFolderId = shownFolder.id)
                                                                            } else {
                                                                                updateInFolderHover(sc.id, shownFolder.id, centerNow)
                                                                            }
                                                                        } else {
                                                                            updateDropHover(sc.id, centerNow, excludeFolderId = shownFolder.id)
                                                                        }
                                                                    }
                                                                },
                                                                onLongPressEnd = { finished ->
                                                                    val moved = folderDragMovedFar
                                                                    val escaped = folderDragEscaped
                                                                    val inFolderTarget = hoverInFolderInsert
                                                                    val targetFolder = hoverFolderId
                                                                    val targetMerge = hoverMergeSiteId
                                                                    val targetTile = hoverInsertTile
                                                                    clearFolderDragState()
                                                                    if (!finished) return@detectHomeTileTapOrDrag
                                                                    if (!moved) {
                                                                        openFolderId = null
                                                                        editingShortcut = sc
                                                                    } else if (!escaped) {
                                                                        if (inFolderTarget != null) {
                                                                            RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                                            onReorderShortcut(sc.id, inFolderTarget.first, inFolderTarget.second)
                                                                        }
                                                                    } else {
                                                                        openFolderId = null
                                                                        if (targetFolder != null) {
                                                                            RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                                            onDropShortcutFromFolder(sc.id, targetFolder, null, false)
                                                                        } else if (targetMerge != null) {
                                                                            val mergeSc = rootShortcuts.firstOrNull { it.id == targetMerge }
                                                                            if (mergeSc != null) {
                                                                                RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                                                pendingCreateFolder = sc to mergeSc
                                                                            } else {
                                                                                onDropShortcutFromFolder(sc.id, null, null, false)
                                                                            }
                                                                        } else if (targetTile != null) {
                                                                            RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                                            onDropShortcutFromFolder(sc.id, null, targetTile.first, targetTile.second)
                                                                        } else {
                                                                            RufoxHaptics.confirm(view, settings.hapticsEnabled)
                                                                            onDropShortcutFromFolder(sc.id, null, null, false)
                                                                        }
                                                                    }
                                                                }
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    ShortcutTileView(
                                                        shortcut = sc,
                                                        tileSizeDp = 56.dp,
                                                        tileBg = glass.modalInnerCard
                                                    )
                                                    if (inFolderInsert != null && !folderDragEscaped) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(if (inFolderInsert.second) Alignment.CenterEnd else Alignment.CenterStart)
                                                                .width(3.dp)
                                                                .height(56.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.primary)
                                                        )
                                                    }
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

        val escapedGhost = folderDragSite
        val escapedOrigin = folderDragOriginRect
        if (escapedGhost != null && escapedOrigin != null && folderDragEscaped) {
            val rootRect = rootBoundsHolder.rect
            val ghostX = (escapedOrigin.left - rootRect.left + folderDragOffset.x).roundToInt()
            val ghostY = (escapedOrigin.top - rootRect.top + folderDragOffset.y).roundToInt()
            Box(
                modifier = Modifier
                    .zIndex(50f)
                    .offset { IntOffset(ghostX, ghostY) }
                    .graphicsLayer {
                        scaleX = 1.08f
                        scaleY = 1.08f
                        alpha = 0.94f
                    }
            ) {
                ShortcutTileView(
                    shortcut = escapedGhost,
                    tileSizeDp = tileSizeDp
                )
            }
        }

        RufoxFloatingMenuOverlay(
            visible = showModeSheet,
            alignment = Alignment.TopEnd,
            bottomPadding = 16.dp,
            backdrop = homeBackdrop,
            redrawSignal = homeGlassRedraw,
            modifier = Modifier.zIndex(45f),
            onDismiss = { showModeSheet = false }
        ) {
            Text(
                text = "Режим новой вкладки",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            RufoxFloatingMenuRow(
                title = "Обычная вкладка",
                leadingContent = {
                    RufoxTabCountIcon(
                        count = tabCount,
                        tint = if (!isPrivate && activeContainer == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        size = 18.dp
                    )
                },
                hapticsEnabled = settings.hapticsEnabled,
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
            RufoxFloatingMenuRow(
                title = "Инкогнито",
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
            containers.forEach { container ->
                val selected = !isPrivate && activeContainer?.id == container.id
                val c = Color(container.colorArgb)
                RufoxFloatingMenuRow(
                    title = container.name,
                    icon = RufoxIcons.containerIcon(container.iconKey),
                    iconTint = c,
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

        RufoxFloatingMenuOverlay(
            visible = showEngineMenu,
            alignment = Alignment.BottomStart,
            bottomPadding = 74.dp,
            backdrop = homeBackdrop,
            redrawSignal = homeGlassRedraw,
            modifier = Modifier.zIndex(45f),
            onDismiss = { showEngineMenu = false }
        ) {
            Text(
                text = "Поисковая система",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            enabledEngines.forEach { engine ->
                val selected = engine.id == activeEngine.id
                RufoxFloatingMenuRow(
                    title = engine.name,
                    leadingContent = {
                        RufoxFaviconIcon(
                            url = engine.searchTemplate.replace("{query}", ""),
                            fallbackText = engine.shortLabel,
                            fallbackColor = MaterialTheme.colorScheme.primary,
                            size = 22.dp,
                            cornerRadius = 6.dp
                        )
                    },
                    hapticsEnabled = settings.hapticsEnabled,
                    trailing = if (selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                    onClick = {
                        onSelectSearchEngine(engine.id)
                        showEngineMenu = false
                    }
                )
            }
        }

        val activeCreatePair = pendingCreateFolder
        var cachedCreatePair by remember { mutableStateOf<Pair<HomeShortcut, HomeShortcut>?>(null) }
        if (activeCreatePair != null) {
            cachedCreatePair = activeCreatePair
        }
        val shownCreatePair = activeCreatePair ?: cachedCreatePair
        val suggestedFolderName = remember(folders, activeCreatePair) { HomeFolderLogic.suggestFolderName(folders) }
        var createFolderNameField by remember(shownCreatePair?.first?.id, shownCreatePair?.second?.id, activeCreatePair != null) {
            mutableStateOf(
                TextFieldValue(
                    text = suggestedFolderName,
                    selection = TextRange(0, suggestedFolderName.length)
                )
            )
        }
        val createFolderFocus = remember { FocusRequester() }
        LaunchedEffect(activeCreatePair) {
            if (activeCreatePair != null) {
                runCatching { createFolderFocus.requestFocus() }
            }
        }
        RufoxGlassDialogOverlay(
            visible = activeCreatePair != null,
            title = "Новая папка",
            backdrop = homeBackdrop,
            redrawSignal = homeGlassRedraw,
            modifier = Modifier.zIndex(60f),
            onDismiss = { pendingCreateFolder = null },
            buttons = {
                RufoxPillButton(
                    text = "Отмена",
                    primary = false,
                    containerColor = glass.modalInnerCardElevated,
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    pendingCreateFolder = null
                }
                RufoxPillButton(
                    text = "Создать",
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    val pair = shownCreatePair
                    if (pair != null) {
                        val chosen = createFolderNameField.text.trim().ifEmpty { suggestedFolderName }
                        onCreateFolderFromShortcuts(pair.first.id, pair.second.id, chosen)
                    }
                    pendingCreateFolder = null
                }
            }
        ) {
            val pair = shownCreatePair
            if (pair != null) {
                val (draggedSc, targetSc) = pair
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RufoxFaviconIcon(
                        url = targetSc.url,
                        fallbackText = targetSc.badgeText,
                        fallbackColor = Color(targetSc.colorArgb),
                        size = 32.dp,
                        cornerRadius = 9.dp
                    )
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    RufoxFaviconIcon(
                        url = draggedSc.url,
                        fallbackText = draggedSc.badgeText,
                        fallbackColor = Color(draggedSc.colorArgb),
                        size = 32.dp,
                        cornerRadius = 9.dp
                    )
                    Text(
                        text = "${targetSc.title}, ${draggedSc.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            OutlinedTextField(
                value = createFolderNameField,
                onValueChange = { createFolderNameField = it },
                label = { Text("Название папки") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(createFolderFocus)
            )
        }

        val activeEditShortcut = editingShortcut
        var cachedEditShortcut by remember { mutableStateOf<HomeShortcut?>(null) }
        if (activeEditShortcut != null) {
            cachedEditShortcut = activeEditShortcut
        }
        val shownEditShortcut = activeEditShortcut ?: cachedEditShortcut
        var editShortcutTitle by remember(shownEditShortcut?.id, activeEditShortcut != null) {
            mutableStateOf(shownEditShortcut?.title.orEmpty())
        }
        var editShortcutUrl by remember(shownEditShortcut?.id, activeEditShortcut != null) {
            mutableStateOf(shownEditShortcut?.url.orEmpty())
        }
        var editShortcutFolderPicker by remember(shownEditShortcut?.id, activeEditShortcut != null) {
            mutableStateOf(false)
        }
        RufoxGlassDialogOverlay(
            visible = activeEditShortcut != null,
            title = "Редактировать ярлык",
            backdrop = homeBackdrop,
            redrawSignal = homeGlassRedraw,
            modifier = Modifier.zIndex(60f),
            onDismiss = { editingShortcut = null },
            buttons = {
                RufoxPillButton(
                    text = "Удалить",
                    primary = false,
                    danger = true,
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    shownEditShortcut?.let { onRemoveShortcut(it.id) }
                    editingShortcut = null
                }
                RufoxPillButton(
                    text = "Сохранить",
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    val target = shownEditShortcut
                    if (target != null && editShortcutUrl.isNotBlank()) {
                        onUpdateShortcut(target.id, editShortcutTitle.trim().ifEmpty { editShortcutUrl.trim() }, editShortcutUrl.trim())
                        editingShortcut = null
                    }
                }
            }
        ) {
            val target = shownEditShortcut
            OutlinedTextField(
                value = editShortcutTitle,
                onValueChange = { editShortcutTitle = it },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = editShortcutUrl,
                onValueChange = { editShortcutUrl = it },
                label = { Text("Адрес (URL)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (target != null && target.folderId != null) {
                RufoxSegmentedRow(
                    title = "Вынести из папки на главную",
                    containerColor = glass.modalInnerCard,
                    hapticsEnabled = settings.hapticsEnabled,
                    onClick = {
                        onMoveShortcutToFolder(target.id, null)
                        editingShortcut = null
                    }
                )
            } else if (target != null && folders.isNotEmpty()) {
                RufoxSegmentedRow(
                    title = "Переместить в папку…",
                    containerColor = glass.modalInnerCard,
                    showChevron = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    onClick = { editShortcutFolderPicker = !editShortcutFolderPicker }
                )
                if (editShortcutFolderPicker) {
                    RufoxSegmentedGroup {
                        folders.forEachIndexed { idx, folder ->
                            RufoxSegmentedRow(
                                title = folder.name,
                                shape = RufoxShapes.segmented(idx, folders.size),
                                containerColor = glass.modalInnerCard,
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

        val activeEditFolder = editingFolder
        var cachedEditFolder by remember { mutableStateOf<HomeFolder?>(null) }
        if (activeEditFolder != null) {
            cachedEditFolder = activeEditFolder
        }
        val shownEditFolder = activeEditFolder ?: cachedEditFolder
        var editFolderName by remember(shownEditFolder?.id, activeEditFolder != null) {
            val init = shownEditFolder?.name.orEmpty()
            mutableStateOf(TextFieldValue(init, TextRange(0, init.length)))
        }
        val editFolderFocus = remember { FocusRequester() }
        LaunchedEffect(activeEditFolder?.id) {
            if (activeEditFolder != null) {
                runCatching { editFolderFocus.requestFocus() }
            }
        }
        RufoxGlassDialogOverlay(
            visible = activeEditFolder != null,
            title = "Редактировать папку",
            backdrop = homeBackdrop,
            redrawSignal = homeGlassRedraw,
            modifier = Modifier.zIndex(60f),
            onDismiss = { editingFolder = null },
            buttons = {
                RufoxPillButton(
                    text = "Удалить",
                    primary = false,
                    danger = true,
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    shownEditFolder?.let { onRemoveFolder(it.id) }
                    editingFolder = null
                }
                RufoxPillButton(
                    text = "Сохранить",
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    val folder = shownEditFolder
                    if (folder != null && editFolderName.text.isNotBlank()) {
                        onRenameFolder(folder.id, editFolderName.text.trim())
                        editingFolder = null
                    }
                }
            }
        ) {
            OutlinedTextField(
                value = editFolderName,
                onValueChange = { editFolderName = it },
                label = { Text("Название папки") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(editFolderFocus)
            )
        }

        var addNameInput by remember(showAddDialog) { mutableStateOf("") }
        var addUrlInput by remember(showAddDialog) { mutableStateOf("") }
        var addIsFolderTab by remember(showAddDialog) { mutableStateOf(false) }
        RufoxGlassDialogOverlay(
            visible = showAddDialog,
            title = if (addIsFolderTab) "Новая папка" else "Новый ярлык",
            backdrop = homeBackdrop,
            redrawSignal = homeGlassRedraw,
            modifier = Modifier.zIndex(60f),
            onDismiss = { showAddDialog = false },
            buttons = {
                RufoxPillButton(
                    text = "Отмена",
                    primary = false,
                    containerColor = glass.modalInnerCardElevated,
                    hapticsEnabled = settings.hapticsEnabled
                ) { showAddDialog = false }
                RufoxPillButton(
                    text = "Добавить",
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    if (addIsFolderTab && addNameInput.isNotBlank()) {
                        onAddFolder(addNameInput.trim())
                        showAddDialog = false
                    } else if (!addIsFolderTab && addUrlInput.isNotBlank()) {
                        onAddShortcut(addNameInput.trim().ifEmpty { addUrlInput.trim() }, addUrlInput.trim())
                        showAddDialog = false
                    }
                }
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(glass.modalInnerCard)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "Сайт", true to "Папка").forEach { (flag, label) ->
                    val selected = addIsFolderTab == flag
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { addIsFolderTab = flag }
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
                value = addNameInput,
                onValueChange = { addNameInput = it },
                label = { Text(if (addIsFolderTab) "Название папки" else "Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (!addIsFolderTab) {
                OutlinedTextField(
                    value = addUrlInput,
                    onValueChange = { addUrlInput = it },
                    label = { Text("Адрес (например habr.com)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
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
    tileSizeDp: Dp,
    mergeHighlighted: Boolean = false,
    tileBg: Color? = null
) {
    val ext = LocalRufoxColors.current
    val resolvedBg = when {
        mergeHighlighted -> ext.primarySoft
        tileBg != null -> tileBg
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val borderMod = if (mergeHighlighted) {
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
                .background(resolvedBg)
                .then(borderMod),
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
