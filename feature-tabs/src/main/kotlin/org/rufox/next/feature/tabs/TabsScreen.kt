package org.rufox.next.feature.tabs

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxAdaptiveGlassSurface
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxFloatingMenuOverlay
import org.rufox.next.core.design.RufoxFloatingMenuRow
import org.rufox.next.core.design.RufoxFloatingToastCapsule
import org.rufox.next.core.design.RufoxGlassDialogOverlay
import org.rufox.next.core.design.RufoxGlassRole
import org.rufox.next.core.design.RufoxGlassStatusBarOverlay
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxLiquidBackdropState
import org.rufox.next.core.design.RufoxLiquidGlassSurface
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxNewTabGlassPopover
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.design.RufoxTabThumbnailCache
import org.rufox.next.core.design.rememberRufoxLiquidBackdropState
import org.rufox.next.core.design.rufoxLiquidBackdropSource
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.design.spec
import org.rufox.next.core.model.ClosedTabSnapshot
import org.rufox.next.core.model.GridDragSlotLogic
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.TabsFocusLogic
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.UndoTabAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private sealed interface ChromeGridItem {
    val key: String
    data class GroupCard(val group: RufoxTabGroup, val tabs: List<RufoxTab>) : ChromeGridItem {
        override val key: String = "grp_${group.id}"
    }
    data class TabCard(val tab: RufoxTab) : ChromeGridItem {
        override val key: String = "tab_${tab.id}"
    }
}

private fun pageVisualIndex(page: TabsPage): Int = when (page) {
    TabsPage.INCOGNITO -> 0
    TabsPage.NORMAL -> 1
    TabsPage.CONTAINERS -> 2
}

private fun slotIndexToPage(index: Int): TabsPage = when (index) {
    0 -> TabsPage.INCOGNITO
    2 -> TabsPage.CONTAINERS
    else -> TabsPage.NORMAL
}

private class ActiveGridStateRef {
    var state by mutableStateOf<LazyGridState?>(null)
}

@Composable
fun TabsScreen(
    tabs: List<RufoxTab>,
    groups: List<RufoxTabGroup>,
    containers: List<RufoxContainer>,
    activeTabId: String?,
    activePage: TabsPage,
    hapticsEnabled: Boolean,
    hasUndoBanner: Boolean = false,
    recentlyClosedTabs: List<ClosedTabSnapshot> = emptyList(),
    onSelectPage: (TabsPage) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseTabs: (Set<String>) -> Unit = { ids -> ids.forEach(onCloseTab) },
    onCloseAllTabsOnPage: (TabsPage) -> Unit = {},
    onCreateTab: (isPrivate: Boolean, contextId: String?) -> Unit,
    onCreateTabInGroup: (groupId: String) -> Unit = {},
    onCreateGroupForTab: (String) -> Unit,
    onCreateGroupFromTabs: (draggedTabId: String, targetTabId: String) -> Unit = { _, _ -> },
    onCreateGroupFromSelection: (Set<String>) -> Unit = {},
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onRemoveTabsFromGroup: (Set<String>) -> Unit = { ids -> ids.forEach { onMoveTabToGroup(it, null) } },
    onReorderTab: (draggedTabId: String, targetTabId: String, insertAfter: Boolean) -> Unit,
    onMoveGridItem: (draggedId: String, draggedIsGroup: Boolean, targetId: String, targetIsGroup: Boolean, insertAfter: Boolean) -> Unit = { dragId, dragIsGrp, targetId, targetIsGrp, after ->
        if (!dragIsGrp && !targetIsGrp) {
            onReorderTab(dragId, targetId, after)
        }
    },
    onMergeGroups: (sourceGroupId: String, targetGroupId: String) -> Unit = { _, _ -> },
    onRenameGroup: (String, String) -> Unit,
    onRecolorGroup: (groupId: String, colorArgb: Long) -> Unit = { _, _ -> },
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onRestoreRecentlyClosedTab: (ClosedTabSnapshot) -> Unit = {},
    onClearRecentlyClosedTabs: () -> Unit = {},
    onTogglePinTab: (String) -> Unit = {},
    onToggleTabMute: (String) -> Unit = {},
    onCopyTabUrl: (String) -> Unit = {},
    onShareTabUrl: (String) -> Unit = {}
) {
    val view = LocalView.current
    val liquidBackdrop = rememberRufoxLiquidBackdropState()
    val activeGridRef = remember { ActiveGridStateRef() }
    val thumbRev by RufoxTabThumbnailCache.revision.collectAsState()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var openedGroupId by remember { mutableStateOf<String?>(null) }
    var menuGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var renamingGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var managingTab by remember { mutableStateOf<RufoxTab?>(null) }
    var showContainerPicker by remember { mutableStateOf(false) }
    var showModePicker by remember { mutableStateOf(false) }
    var overflowMenuOpen by remember { mutableStateOf(false) }
    var showRecentlyClosedSheet by remember { mutableStateOf(false) }
    var confirmCloseAllPage by remember { mutableStateOf<TabsPage?>(null) }
    var gridSelectionMode by remember { mutableStateOf(false) }
    var selectedGridTabIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val normalTabs = remember(tabs) { tabs.filter { !it.isPrivate && it.contextId == null } }
    val incognitoTabs = remember(tabs) { tabs.filter { it.isPrivate } }
    val containerTabs = remember(tabs) { tabs.filter { !it.isPrivate && it.contextId != null } }

    val activePageTabs = when (activePage) {
        TabsPage.NORMAL -> normalTabs
        TabsPage.INCOGNITO -> incognitoTabs
        TabsPage.CONTAINERS -> containerTabs
    }
    val pageGroups = remember(groups, activePage) {
        groups.filter { group ->
            when (activePage) {
                TabsPage.NORMAL -> !group.isPrivate && group.contextId == null
                TabsPage.INCOGNITO -> group.isPrivate
                TabsPage.CONTAINERS -> !group.isPrivate && group.contextId != null
            }
        }
    }

    LaunchedEffect(activePage) {
        gridSelectionMode = false
        selectedGridTabIds = emptySet()
        overflowMenuOpen = false
    }

    val validPageTabIds = remember(activePageTabs) { activePageTabs.map { it.id }.toSet() }
    val cleanedSelectedGridIds = remember(selectedGridTabIds, validPageTabIds) {
        selectedGridTabIds.filter { it in validPageTabIds }.toSet()
    }
    if (cleanedSelectedGridIds.size != selectedGridTabIds.size) {
        selectedGridTabIds = cleanedSelectedGridIds
    }
    if (gridSelectionMode && activePageTabs.isEmpty()) {
        gridSelectionMode = false
    }

    val openedGroup = openedGroupId?.let { gid -> groups.firstOrNull { it.id == gid } }
    LaunchedEffect(openedGroup) {
        if (openedGroupId != null && openedGroup == null) {
            openedGroupId = null
        }
    }

    BackHandler(
        enabled = overflowMenuOpen || gridSelectionMode || openedGroupId != null ||
            menuGroup != null || managingTab != null || showContainerPicker || showModePicker ||
            renamingGroup != null || confirmCloseAllPage != null
    ) {
        when {
            renamingGroup != null -> renamingGroup = null
            confirmCloseAllPage != null -> confirmCloseAllPage = null
            overflowMenuOpen -> overflowMenuOpen = false
            showContainerPicker || showModePicker -> {
                showContainerPicker = false
                showModePicker = false
            }
            menuGroup != null -> menuGroup = null
            managingTab != null -> managingTab = null
            openedGroupId != null -> openedGroupId = null
            gridSelectionMode -> {
                gridSelectionMode = false
                selectedGridTabIds = emptySet()
            }
        }
    }

    val glassRedrawSignal: () -> Int = {
        val gs = activeGridRef.state
        val scrollVal = if (gs != null) {
            gs.firstVisibleItemIndex * 4096 + gs.firstVisibleItemScrollOffset
        } else {
            0
        }
        scrollVal + thumbRev * 31 + activePage.ordinal * 17 + tabs.size * 7
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .rufoxLiquidBackdropSource(liquidBackdrop)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            AnimatedContent(
                targetState = activePage,
                transitionSpec = {
                    RufoxMotion.sharedAxisX(forward = pageVisualIndex(targetState) > pageVisualIndex(initialState))
                },
                modifier = Modifier.fillMaxSize(),
                label = "rufoxTabsPageTransition"
            ) { page ->
                val currentTabs = when (page) {
                    TabsPage.NORMAL -> normalTabs
                    TabsPage.INCOGNITO -> incognitoTabs
                    TabsPage.CONTAINERS -> containerTabs
                }
                val currentGroups = groups.filter { g ->
                    when (page) {
                        TabsPage.NORMAL -> !g.isPrivate && g.contextId == null
                        TabsPage.INCOGNITO -> g.isPrivate
                        TabsPage.CONTAINERS -> !g.isPrivate && g.contextId != null
                    }
                }
                ChromeTabsGrid(
                    pageKey = page,
                    pageTabs = currentTabs,
                    pageGroups = currentGroups,
                    containers = containers,
                    activeTabId = activeTabId,
                    hapticsEnabled = hapticsEnabled,
                    hasUndoBanner = hasUndoBanner,
                    selectionMode = gridSelectionMode && page == activePage,
                    selectedTabIds = selectedGridTabIds,
                    onToggleSelectTab = { tid ->
                        selectedGridTabIds = if (tid in selectedGridTabIds) {
                            selectedGridTabIds - tid
                        } else {
                            selectedGridTabIds + tid
                        }
                    },
                    onToggleSelectGroup = { grpTabs ->
                        val ids = grpTabs.map { it.id }.toSet()
                        val allIn = ids.isNotEmpty() && ids.all { it in selectedGridTabIds }
                        selectedGridTabIds = if (allIn) {
                            selectedGridTabIds - ids
                        } else {
                            selectedGridTabIds + ids
                        }
                    },
                    onBindGridState = { gs ->
                        if (page == activePage) {
                            activeGridRef.state = gs
                        }
                    },
                    onSelectTab = onSelectTab,
                    onOpenTabMenu = { managingTab = it },
                    onCloseTab = onCloseTab,
                    onToggleTabMute = onToggleTabMute,
                    onOpenGroupFolder = { grp -> openedGroupId = grp.id },
                    onOpenGroupMenu = { grp -> menuGroup = grp },
                    onDeleteGroup = onDeleteGroup,
                    onCreateGroupFromTabs = onCreateGroupFromTabs,
                    onMoveTabToGroup = onMoveTabToGroup,
                    onMoveGridItem = onMoveGridItem,
                    onMergeGroups = onMergeGroups,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        RufoxGlassStatusBarOverlay(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(15f)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(navBottomDp + 76.dp)
                .zIndex(14f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        )

        if (gridSelectionMode) {
            TabsSelectionGlassDock(
                backdrop = liquidBackdrop,
                selectedCount = selectedGridTabIds.size,
                totalCount = activePageTabs.size,
                canGroup = selectedGridTabIds.size >= 2,
                hapticsEnabled = hapticsEnabled,
                redrawSignal = glassRedrawSignal,
                onCancel = {
                    gridSelectionMode = false
                    selectedGridTabIds = emptySet()
                },
                onToggleSelectAll = {
                    selectedGridTabIds = if (selectedGridTabIds.size >= activePageTabs.size) {
                        emptySet()
                    } else {
                        activePageTabs.map { it.id }.toSet()
                    }
                },
                onGroupSelected = {
                    if (selectedGridTabIds.size >= 2) {
                        onCreateGroupFromSelection(selectedGridTabIds)
                        gridSelectionMode = false
                        selectedGridTabIds = emptySet()
                    }
                },
                onCloseSelected = {
                    if (selectedGridTabIds.isNotEmpty()) {
                        val closing = selectedGridTabIds
                        gridSelectionMode = false
                        selectedGridTabIds = emptySet()
                        onCloseTabs(closing)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .zIndex(15f)
            )
        } else {
            val addMenuOpen = showContainerPicker || showModePicker
            val isIncognitoPage = activePage == TabsPage.INCOGNITO
            val showOverflowButton = activePageTabs.isNotEmpty() || (!isIncognitoPage && recentlyClosedTabs.isNotEmpty())
            LaunchedEffect(showOverflowButton) {
                if (!showOverflowButton && overflowMenuOpen) {
                    overflowMenuOpen = false
                }
            }
            TabsBottomGlassSwitcher(
                backdrop = liquidBackdrop,
                activePage = activePage,
                normalCount = normalTabs.size,
                hapticsEnabled = hapticsEnabled,
                redrawSignal = glassRedrawSignal,
                onSelectPage = onSelectPage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .zIndex(15f)
            )

            AnimatedVisibility(
                visible = overflowMenuOpen || addMenuOpen,
                enter = fadeIn(RufoxMotion.effectsSpec(150)),
                exit = fadeOut(RufoxMotion.effectsSpec(120)),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(20f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LocalRufoxColors.current.scrim.copy(alpha = 0.50f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            overflowMenuOpen = false
                            showContainerPicker = false
                            showModePicker = false
                        }
                )
            }

            TabsSplitGlassFab(
                backdrop = liquidBackdrop,
                showOverflowButton = showOverflowButton,
                menuExpanded = overflowMenuOpen,
                addMenuExpanded = addMenuOpen,
                hapticsEnabled = hapticsEnabled,
                redrawSignal = glassRedrawSignal,
                onToggleMenu = {
                    showContainerPicker = false
                    showModePicker = false
                    overflowMenuOpen = !overflowMenuOpen
                },
                onCreateNewTab = {
                    overflowMenuOpen = false
                    when (activePage) {
                        TabsPage.NORMAL -> onCreateTab(false, null)
                        TabsPage.INCOGNITO -> onCreateTab(true, null)
                        TabsPage.CONTAINERS -> {
                            if (containers.size > 1) {
                                showContainerPicker = true
                            } else {
                                onCreateTab(false, containers.firstOrNull()?.id)
                            }
                        }
                    }
                },
                onLongPressNewTab = {
                    overflowMenuOpen = false
                    showContainerPicker = false
                    showModePicker = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 14.dp, bottom = 78.dp)
                    .zIndex(25f)
            )

            TabsOverflowPopupCard(
                visible = overflowMenuOpen && showOverflowButton,
                backdrop = liquidBackdrop,
                redrawSignal = glassRedrawSignal,
                hasTabsOnPage = activePageTabs.isNotEmpty(),
                showRecentlyClosed = !isIncognitoPage,
                recentlyClosedCount = recentlyClosedTabs.size,
                hapticsEnabled = hapticsEnabled,
                onSelectTabs = {
                    overflowMenuOpen = false
                    gridSelectionMode = true
                    selectedGridTabIds = emptySet()
                },
                onSelectAll = {
                    overflowMenuOpen = false
                    gridSelectionMode = true
                    selectedGridTabIds = activePageTabs.map { it.id }.toSet()
                },
                onOpenRecentlyClosed = {
                    overflowMenuOpen = false
                    showRecentlyClosedSheet = true
                },
                onCloseAllTabs = {
                    overflowMenuOpen = false
                    if (activePageTabs.size <= 1) {
                        onCloseAllTabsOnPage(activePage)
                    } else {
                        confirmCloseAllPage = activePage
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 14.dp, bottom = 146.dp)
                    .zIndex(30f)
            )

            RufoxNewTabGlassPopover(
                visible = addMenuOpen,
                containers = containers,
                hapticsEnabled = hapticsEnabled,
                backdrop = liquidBackdrop,
                redrawSignal = glassRedrawSignal,
                containersOnly = showContainerPicker && !showModePicker,
                alignment = Alignment.BottomEnd,
                endPadding = 14.dp,
                bottomPadding = 146.dp,
                transformOrigin = TransformOrigin(0.86f, 1f),
                renderScrim = false,
                onNewNormalTab = {
                    showContainerPicker = false
                    showModePicker = false
                    onCreateTab(false, null)
                },
                onNewPrivateTab = {
                    showContainerPicker = false
                    showModePicker = false
                    onCreateTab(true, null)
                },
                onNewContainerTab = { cid ->
                    showContainerPicker = false
                    showModePicker = false
                    onCreateTab(false, cid)
                },
                onDismiss = {
                    showContainerPicker = false
                    showModePicker = false
                },
                modifier = Modifier.zIndex(30f)
            )
        }

        val currentOpenedGroup = openedGroup
        val openedGroupTabs = remember(currentOpenedGroup, tabs) {
            if (currentOpenedGroup == null) emptyList()
            else tabs.filter {
                it.groupId == currentOpenedGroup.id &&
                    it.isPrivate == currentOpenedGroup.isPrivate &&
                    it.contextId == currentOpenedGroup.contextId
            }
        }
        RufoxTabGroupDialog(
            visible = currentOpenedGroup != null && openedGroupTabs.isNotEmpty(),
            group = currentOpenedGroup,
            groupTabs = openedGroupTabs,
            activeTabId = activeTabId,
            hapticsEnabled = hapticsEnabled,
            backdrop = liquidBackdrop,
            redrawSignal = glassRedrawSignal,
            onDismiss = { openedGroupId = null },
            onSelectTab = { tid ->
                openedGroupId = null
                onSelectTab(tid)
            },
            onCloseTab = onCloseTab,
            onCloseTabs = onCloseTabs,
            onAddTabInGroup = { gid ->
                openedGroupId = null
                onCreateTabInGroup(gid)
            },
            onReorderTab = onReorderTab,
            onRemoveTabFromGroup = { tid -> onMoveTabToGroup(tid, null) },
            onRemoveTabsFromGroup = onRemoveTabsFromGroup,
            onRenameGroup = onRenameGroup,
            onRecolorGroup = onRecolorGroup,
            onUngroup = { gid ->
                openedGroupId = null
                onUngroup(gid)
            },
            onDeleteGroup = { gid ->
                openedGroupId = null
                onDeleteGroup(gid)
            }
        )

        val glass = LocalRufoxColors.current.glass
        val liveMenuGroup = menuGroup?.let { target -> groups.firstOrNull { it.id == target.id } }
        var cachedMenuGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
        if (liveMenuGroup != null) {
            cachedMenuGroup = liveMenuGroup
        }
        val shownMenuGroup = liveMenuGroup ?: cachedMenuGroup
        var showGroupMenuPalette by remember(shownMenuGroup?.id, liveMenuGroup != null) { mutableStateOf(false) }
        RufoxFloatingMenuOverlay(
            visible = liveMenuGroup != null,
            alignment = Alignment.Center,
            bottomPadding = 24.dp,
            backdrop = liquidBackdrop,
            redrawSignal = glassRedrawSignal,
            modifier = Modifier.zIndex(45f),
            onDismiss = { menuGroup = null }
        ) {
            if (shownMenuGroup != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(shownMenuGroup.colorArgb))
                            .clickable {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                showGroupMenuPalette = !showGroupMenuPalette
                            }
                    )
                    Text(
                        text = shownMenuGroup.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                menuGroup = null
                                renamingGroup = shownMenuGroup
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
                AnimatedVisibility(
                    visible = showGroupMenuPalette,
                    enter = expandVertically(RufoxMotion.fastSpatialSpec()) + fadeIn(RufoxMotion.effectsSpec(130)),
                    exit = shrinkVertically(RufoxMotion.effectsSpec(120)) + fadeOut(RufoxMotion.effectsSpec(100))
                ) {
                    GroupColorSwatchRow(
                        selectedColorArgb = shownMenuGroup.colorArgb,
                        containerColor = glass.modalInnerCard,
                        hapticsEnabled = hapticsEnabled,
                        onSelectColor = { swatchArgb ->
                            onRecolorGroup(shownMenuGroup.id, swatchArgb)
                            showGroupMenuPalette = false
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                RufoxFloatingMenuRow(
                    title = "Новая вкладка в группе",
                    icon = Icons.Rounded.Add,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        menuGroup = null
                        onCreateTabInGroup(shownMenuGroup.id)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Расформировать группу",
                    icon = Icons.Rounded.FolderOff,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        menuGroup = null
                        onUngroup(shownMenuGroup.id)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Удалить группу",
                    icon = Icons.Rounded.DeleteOutline,
                    danger = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        menuGroup = null
                        onDeleteGroup(shownMenuGroup.id)
                    }
                )
            }
        }

        val currentManagingTab = managingTab
        var cachedManagingTab by remember { mutableStateOf<RufoxTab?>(null) }
        if (currentManagingTab != null) {
            cachedManagingTab = currentManagingTab
        }
        val shownManagingTab = currentManagingTab ?: cachedManagingTab
        RufoxFloatingMenuOverlay(
            visible = currentManagingTab != null,
            alignment = Alignment.Center,
            bottomPadding = 24.dp,
            backdrop = liquidBackdrop,
            redrawSignal = glassRedrawSignal,
            modifier = Modifier.zIndex(45f),
            onDismiss = { managingTab = null }
        ) {
            if (shownManagingTab != null) {
                val host = RufoxUrlResolver.extractHost(shownManagingTab.url).ifEmpty { shownManagingTab.url }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RufoxFaviconIcon(
                        url = shownManagingTab.url,
                        fallbackText = shownManagingTab.title.take(2),
                        fallbackColor = glass.modalInnerCard,
                        size = 28.dp,
                        cornerRadius = 8.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shownManagingTab.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = host,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .height(0.8.dp)
                        .background(glass.seamColor)
                )
                if (shownManagingTab.isPlayingMedia || shownManagingTab.isAudioMuted) {
                    RufoxFloatingMenuRow(
                        title = if (shownManagingTab.isAudioMuted) "Включить звук" else "Выключить звук",
                        icon = if (shownManagingTab.isAudioMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            managingTab = null
                            onToggleTabMute(shownManagingTab.id)
                        }
                    )
                }
                RufoxFloatingMenuRow(
                    title = if (shownManagingTab.isPinned) "Открепить вкладку" else "Закрепить вкладку",
                    icon = Icons.Rounded.PushPin,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        managingTab = null
                        onTogglePinTab(shownManagingTab.id)
                    }
                )
                if (!shownManagingTab.isPinned) {
                    if (shownManagingTab.groupId == null) {
                        RufoxFloatingMenuRow(
                            title = "Создать новую группу",
                            icon = Icons.Rounded.CreateNewFolder,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                managingTab = null
                                onCreateGroupForTab(shownManagingTab.id)
                            }
                        )
                    } else {
                        RufoxFloatingMenuRow(
                            title = "Убрать из группы",
                            icon = Icons.Rounded.FolderOff,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                managingTab = null
                                onMoveTabToGroup(shownManagingTab.id, null)
                            }
                        )
                    }
                }
                RufoxFloatingMenuRow(
                    title = "Копировать ссылку",
                    icon = Icons.Rounded.ContentCopy,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        managingTab = null
                        onCopyTabUrl(shownManagingTab.url)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Поделиться",
                    icon = Icons.Rounded.Share,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        managingTab = null
                        onShareTabUrl(shownManagingTab.url)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Закрыть вкладку",
                    icon = Icons.Rounded.DeleteOutline,
                    danger = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        managingTab = null
                        onCloseTab(shownManagingTab.id)
                    }
                )
            }
        }

        val activeRenameTarget = renamingGroup
        var cachedRenameTarget by remember { mutableStateOf<RufoxTabGroup?>(null) }
        if (activeRenameTarget != null) {
            cachedRenameTarget = activeRenameTarget
        }
        val shownRenameTarget = activeRenameTarget ?: cachedRenameTarget
        var renameTextValue by remember(shownRenameTarget?.id, activeRenameTarget != null) {
            val init = shownRenameTarget?.title.orEmpty()
            mutableStateOf(TextFieldValue(init, TextRange(0, init.length)))
        }
        var renameColorArgb by remember(shownRenameTarget?.id, activeRenameTarget != null) {
            mutableStateOf(shownRenameTarget?.colorArgb ?: RufoxDefaults.groupPalette.first())
        }
        val renameFocusRequester = remember { FocusRequester() }
        LaunchedEffect(activeRenameTarget?.id) {
            if (activeRenameTarget != null) {
                runCatching { renameFocusRequester.requestFocus() }
            }
        }
        RufoxGlassDialogOverlay(
            visible = activeRenameTarget != null,
            title = "Настройка группы",
            backdrop = liquidBackdrop,
            redrawSignal = glassRedrawSignal,
            modifier = Modifier.zIndex(55f),
            onDismiss = { renamingGroup = null },
            buttons = {
                RufoxPillButton(
                    text = "Отмена",
                    primary = false,
                    containerColor = glass.modalInnerCardElevated,
                    hapticsEnabled = hapticsEnabled
                ) { renamingGroup = null }
                RufoxPillButton(
                    text = "Сохранить",
                    hapticsEnabled = hapticsEnabled
                ) {
                    val target = shownRenameTarget
                    if (target != null) {
                        onRenameGroup(target.id, renameTextValue.text)
                        if (renameColorArgb != target.colorArgb) {
                            onRecolorGroup(target.id, renameColorArgb)
                        }
                    }
                    renamingGroup = null
                }
            }
        ) {
            OutlinedTextField(
                value = renameTextValue,
                onValueChange = { renameTextValue = it },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(renameFocusRequester)
            )
            Spacer(Modifier.height(10.dp))
            GroupColorSwatchRow(
                selectedColorArgb = renameColorArgb,
                containerColor = glass.modalInnerCard,
                hapticsEnabled = hapticsEnabled,
                onSelectColor = { renameColorArgb = it }
            )
        }

        val activeCloseAllPage = confirmCloseAllPage
        var cachedCloseAllPage by remember { mutableStateOf(TabsPage.NORMAL) }
        if (activeCloseAllPage != null) {
            cachedCloseAllPage = activeCloseAllPage
        }
        val closeAllTargetPage = activeCloseAllPage ?: cachedCloseAllPage
        val closeAllCount = when (closeAllTargetPage) {
            TabsPage.NORMAL -> normalTabs.size
            TabsPage.INCOGNITO -> incognitoTabs.size
            TabsPage.CONTAINERS -> containerTabs.size
        }
        val closeAllTitle = when (closeAllTargetPage) {
            TabsPage.NORMAL -> "Закрыть все обычные вкладки?"
            TabsPage.INCOGNITO -> "Закрыть все вкладки Инкогнито?"
            TabsPage.CONTAINERS -> "Закрыть все вкладки контейнеров?"
        }
        val closeAllBody = when (closeAllTargetPage) {
            TabsPage.INCOGNITO -> "Будут закрыты $closeAllCount приватных вкладок без сохранения в недавно закрытых."
            else -> "Будут закрыты $closeAllCount вкладок. Их можно вернуть через «Недавно закрытые вкладки»."
        }
        RufoxGlassDialogOverlay(
            visible = activeCloseAllPage != null,
            title = closeAllTitle,
            backdrop = liquidBackdrop,
            redrawSignal = glassRedrawSignal,
            modifier = Modifier.zIndex(55f),
            onDismiss = { confirmCloseAllPage = null },
            buttons = {
                RufoxPillButton(
                    text = "Отмена",
                    primary = false,
                    containerColor = glass.modalInnerCardElevated,
                    hapticsEnabled = hapticsEnabled
                ) { confirmCloseAllPage = null }
                RufoxPillButton(
                    text = "Закрыть все",
                    primary = false,
                    danger = true,
                    hapticsEnabled = hapticsEnabled
                ) {
                    confirmCloseAllPage = null
                    onCloseAllTabsOnPage(closeAllTargetPage)
                }
            }
        ) {
            Text(
                text = closeAllBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showRecentlyClosedSheet) {
        RecentlyClosedTabsSheet(
            items = recentlyClosedTabs,
            hapticsEnabled = hapticsEnabled,
            onRestore = { snap ->
                showRecentlyClosedSheet = false
                onRestoreRecentlyClosedTab(snap)
            },
            onClearAll = {
                onClearRecentlyClosedTabs()
                showRecentlyClosedSheet = false
            },
            onDismiss = { showRecentlyClosedSheet = false }
        )
    }
}

@Composable
fun RufoxTabGroupDialog(
    visible: Boolean,
    group: RufoxTabGroup?,
    groupTabs: List<RufoxTab>,
    activeTabId: String?,
    hapticsEnabled: Boolean,
    backdrop: RufoxLiquidBackdropState? = null,
    redrawSignal: () -> Int = { 0 },
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseTabs: (Set<String>) -> Unit = { ids -> ids.forEach(onCloseTab) },
    onToggleTabMute: (String) -> Unit = {},
    onAddTabInGroup: (groupId: String) -> Unit,
    onReorderTab: (draggedTabId: String, targetTabId: String, insertAfter: Boolean) -> Unit,
    onRemoveTabFromGroup: (tabId: String) -> Unit,
    onRemoveTabsFromGroup: (Set<String>) -> Unit = { ids -> ids.forEach(onRemoveTabFromGroup) },
    onRenameGroup: (groupId: String, newTitle: String) -> Unit,
    onRecolorGroup: (groupId: String, colorArgb: Long) -> Unit,
    onUngroup: (groupId: String) -> Unit,
    onDeleteGroup: (groupId: String) -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val modalSpec = remember { RufoxGlassRole.MODAL_SHEET.spec() }
    val dialogShape = remember { RoundedCornerShape(28.dp) }
    val thumbRev by RufoxTabThumbnailCache.revision.collectAsState()

    var editingTitle by remember(group?.id, visible) { mutableStateOf(false) }
    var titleDraft by remember(group?.id, group?.title) {
        val initial = group?.title.orEmpty()
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    var showColorPicker by remember(group?.id, visible) { mutableStateOf(false) }
    var overflowOpen by remember(group?.id, visible) { mutableStateOf(false) }
    var selectionMode by remember(group?.id, visible) { mutableStateOf(false) }
    var selectedTabIds by remember(group?.id, visible) { mutableStateOf<Set<String>>(emptySet()) }

    var draggingTabId by remember(group?.id, visible) { mutableStateOf<String?>(null) }
    var dragFingerRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredTargetTabId by remember { mutableStateOf<String?>(null) }
    var hoverInsertAfter by remember { mutableStateOf(false) }
    var hoveringUngroupZone by remember { mutableStateOf(false) }

    val cardBounds = remember { mutableStateMapOf<String, Rect>() }
    var dialogCardBounds by remember { mutableStateOf<Rect?>(null) }
    var ungroupZoneBounds by remember { mutableStateOf<Rect?>(null) }
    val titleFocusRequester = remember { FocusRequester() }

    LaunchedEffect(editingTitle) {
        if (editingTitle) {
            val curText = group?.title.orEmpty()
            titleDraft = TextFieldValue(curText, TextRange(0, curText.length))
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    val validTabIds = remember(groupTabs) { groupTabs.map { it.id }.toSet() }
    val cleanedSelected = remember(selectedTabIds, validTabIds) {
        selectedTabIds.filter { it in validTabIds }.toSet()
    }
    if (cleanedSelected.size != selectedTabIds.size) {
        selectedTabIds = cleanedSelected
    }

    AnimatedVisibility(
        visible = visible && group != null,
        enter = fadeIn(RufoxMotion.effectsSpec(180)) + scaleIn(RufoxMotion.fastSpatialSpec(), initialScale = 0.92f),
        exit = fadeOut(RufoxMotion.effectsSpec(150)) + scaleOut(RufoxMotion.effectsSpec(150), targetScale = 0.94f),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
    ) {
        val currentGroup = group ?: return@AnimatedVisibility
        val groupColor = Color(currentGroup.colorArgb)
        val draggedTab = draggingTabId?.let { id -> groupTabs.firstOrNull { it.id == id } }

        fun commitTitle() {
            val cleaned = titleDraft.text.trim()
            if (cleaned.isNotEmpty() && cleaned != currentGroup.title) {
                onRenameGroup(currentGroup.id, cleaned)
            } else {
                titleDraft = TextFieldValue(currentGroup.title, TextRange(0, currentGroup.title.length))
            }
            editingTitle = false
            showColorPicker = false
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = (maxHeight * 0.78f).coerceAtLeast(360.dp)
            val rowCount = ((groupTabs.size + 1) / 2).coerceAtLeast(1)
            val cardWidthApprox = ((maxWidth * 0.92f) - 42.dp).coerceAtLeast(120.dp) / 2f
            val rowHeightApprox = (cardWidthApprox / 0.84f) + 10.dp
            val extraChrome = 104.dp +
                (if (showColorPicker && !selectionMode) 68.dp else 0.dp) +
                (if (draggingTabId != null) 56.dp else 0.dp)
            val adaptiveDialogHeight by animateDpAsState(
                targetValue = (extraChrome + rowHeightApprox * rowCount).coerceIn(316.dp, maxDialogHeight),
                animationSpec = RufoxMotion.fastSpatialSpec(),
                label = "rufoxGroupDialogHeight"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.scrim.copy(alpha = 0.54f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (editingTitle) {
                            commitTitle()
                        } else if (overflowOpen) {
                            overflowOpen = false
                        } else {
                            onDismiss()
                        }
                    }
            )

            val dialogModifier = Modifier
                .fillMaxWidth(0.92f)
                .height(adaptiveDialogHeight)
                .onGloballyPositioned { dialogCardBounds = it.boundsInRoot() }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (overflowOpen) overflowOpen = false
                }

            val dialogContentBackdrop = rememberRufoxLiquidBackdropState()
            val popoverSpec = remember { RufoxGlassRole.POPOVER.spec() }
            val renderDialogContent: @Composable () -> Unit = {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .rufoxLiquidBackdropSource(dialogContentBackdrop)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        when {
                                            selectionMode -> {
                                                selectionMode = false
                                                selectedTabIds = emptySet()
                                            }
                                            editingTitle -> commitTitle()
                                            else -> onDismiss()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Назад",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            if (selectionMode) {
                                Text(
                                    text = "Выбрано: ${selectedTabIds.size}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = selectedTabIds.isNotEmpty()) {
                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                            onRemoveTabsFromGroup(selectedTabIds)
                                            selectionMode = false
                                            selectedTabIds = emptySet()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOff,
                                        contentDescription = "Убрать из группы",
                                        tint = if (selectedTabIds.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = selectedTabIds.isNotEmpty()) {
                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                            onCloseTabs(selectedTabIds)
                                            selectionMode = false
                                            selectedTabIds = emptySet()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Закрыть выбранные",
                                        tint = if (selectedTabIds.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(groupColor)
                                        .clickable {
                                            RufoxHaptics.tap(view, hapticsEnabled)
                                            showColorPicker = !showColorPicker
                                            overflowOpen = false
                                        }
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            RufoxHaptics.tap(view, hapticsEnabled)
                                            editingTitle = true
                                            showColorPicker = true
                                            overflowOpen = false
                                        }
                                ) {
                                    if (editingTitle) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            BasicTextField(
                                                value = titleDraft,
                                                onValueChange = { titleDraft = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                keyboardActions = KeyboardActions(onDone = { commitTitle() }),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(titleFocusRequester)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(1.5.dp)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = currentGroup.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (editingTitle) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                RufoxHaptics.confirm(view, hapticsEnabled)
                                                commitTitle()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Сохранить название",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                RufoxHaptics.confirm(view, hapticsEnabled)
                                                onAddTabInGroup(currentGroup.id)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Новая вкладка в группе",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                RufoxHaptics.tap(view, hapticsEnabled)
                                                overflowOpen = !overflowOpen
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Меню группы",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = showColorPicker && !selectionMode,
                            enter = expandVertically(RufoxMotion.fastSpatialSpec()) + fadeIn(RufoxMotion.effectsSpec(130)),
                            exit = shrinkVertically(RufoxMotion.effectsSpec(120)) + fadeOut(RufoxMotion.effectsSpec(100))
                        ) {
                            GroupColorSwatchRow(
                                selectedColorArgb = currentGroup.colorArgb,
                                containerColor = glass.modalInnerCard,
                                hapticsEnabled = hapticsEnabled,
                                onSelectColor = { swatchArgb ->
                                    onRecolorGroup(currentGroup.id, swatchArgb)
                                    showColorPicker = false
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }

                        val activeIndexInGroup = remember(groupTabs, activeTabId) {
                            if (activeTabId == null) -1 else groupTabs.indexOfFirst { it.id == activeTabId }
                        }
                        val groupGridState = rememberLazyGridState(
                            initialFirstVisibleItemIndex = if (activeIndexInGroup >= 0) (activeIndexInGroup - 2).coerceAtLeast(0) else 0
                        )
                        LaunchedEffect(currentGroup.id, visible) {
                            if (visible && activeIndexInGroup in groupTabs.indices) {
                                withFrameNanos { }
                                val info = groupGridState.layoutInfo
                                val vpH = info.viewportSize.height
                                if (vpH > 0) {
                                    val itemH = info.visibleItemsInfo.firstOrNull()?.size?.height ?: (vpH / 2)
                                    val topOff = ((vpH - itemH) / 2).coerceAtLeast(0)
                                    groupGridState.scrollToItem(activeIndexInGroup, -topOff)
                                } else {
                                    groupGridState.scrollToItem(activeIndexInGroup)
                                }
                            }
                        }

                        LazyVerticalGrid(
                            state = groupGridState,
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 14.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(groupTabs, key = { it.id }) { tab ->
                                val isBeingDragged = draggingTabId == tab.id
                                val isHoverTarget = hoveredTargetTabId == tab.id && draggingTabId != null && draggingTabId != tab.id
                                val isSelectedInMulti = tab.id in selectedTabIds
                                val thumb = remember(tab.id, thumbRev) { RufoxTabThumbnailCache.get(tab.id) }
                                val swipeX = remember(tab.id) { Animatable(0f) }
                                val closeThresholdPx = with(density) { 88.dp.toPx() }
                                val touchSlop = LocalViewConfiguration.current.touchSlop
                                Box(
                                    modifier = Modifier
                                        .animateItem()
                                        .onGloballyPositioned { coords ->
                                            cardBounds[tab.id] = coords.boundsInRoot()
                                        }
                                        .graphicsLayer {
                                            translationX = swipeX.value
                                            val swipeAlpha = (1f - abs(swipeX.value) / (closeThresholdPx * 2.2f)).coerceIn(0.25f, 1f)
                                            alpha = if (isBeingDragged) 0.25f else swipeAlpha
                                        }
                                        .pointerInput(tab.id, selectionMode, hapticsEnabled) {
                                            if (selectionMode) return@pointerInput
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                var dx = 0f
                                                var dy = 0f
                                                var horizontalLocked = false
                                                var aborted = false
                                                drag(down.id) { change ->
                                                    val delta = change.positionChange()
                                                    dx += delta.x
                                                    dy += delta.y
                                                    if (!horizontalLocked && !aborted) {
                                                        if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.4f) {
                                                            horizontalLocked = true
                                                        } else if (abs(dy) > touchSlop) {
                                                            aborted = true
                                                        }
                                                    }
                                                    if (horizontalLocked && draggingTabId == null) {
                                                        change.consume()
                                                        scope.launch { swipeX.snapTo(swipeX.value + delta.x) }
                                                    }
                                                }
                                                if (horizontalLocked && draggingTabId == null) {
                                                    val finalX = swipeX.value
                                                    if (abs(finalX) >= closeThresholdPx) {
                                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                                        scope.launch {
                                                            swipeX.animateTo(
                                                                if (finalX > 0f) closeThresholdPx * 3.2f else -closeThresholdPx * 3.2f,
                                                                RufoxMotion.effectsSpec(180)
                                                            )
                                                            onCloseTab(tab.id)
                                                        }
                                                    } else {
                                                        scope.launch { swipeX.animateTo(0f, RufoxMotion.fastSpatialSpec()) }
                                                    }
                                                }
                                            }
                                        }
                                        .pointerInput(tab.id, groupTabs, selectionMode, hapticsEnabled) {
                                            if (selectionMode) return@pointerInput
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { localOffset ->
                                                    RufoxHaptics.longPress(view, hapticsEnabled)
                                                    val b = cardBounds[tab.id]
                                                    dragFingerRoot = if (b != null) Offset(b.left + localOffset.x, b.top + localOffset.y) else localOffset
                                                    draggingTabId = tab.id
                                                    hoveredTargetTabId = null
                                                    hoveringUngroupZone = false
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragFingerRoot += dragAmount
                                                    val uz = ungroupZoneBounds
                                                    val dlg = dialogCardBounds
                                                    val outsideDialog = dlg != null && !dlg.contains(dragFingerRoot)
                                                    val inUngroupBar = uz != null && uz.contains(dragFingerRoot)
                                                    val nowUngroup = outsideDialog || inUngroupBar
                                                    if (nowUngroup != hoveringUngroupZone && nowUngroup) {
                                                        RufoxHaptics.tap(view, hapticsEnabled)
                                                    }
                                                    hoveringUngroupZone = nowUngroup
                                                    if (nowUngroup) {
                                                        hoveredTargetTabId = null
                                                    } else {
                                                        val hit = cardBounds.entries.firstOrNull { (cid, rect) ->
                                                            cid != tab.id && groupTabs.any { it.id == cid } && rect.contains(dragFingerRoot)
                                                        }
                                                        if (hit != null) {
                                                            val fromIdx = groupTabs.indexOfFirst { it.id == tab.id }
                                                            val toIdx = groupTabs.indexOfFirst { it.id == hit.key }
                                                            val canonical = GridDragSlotLogic.resolveCanonicalDrop(
                                                                fromIndex = fromIdx,
                                                                targetIndex = toIdx,
                                                                pointerAfterCenter = dragFingerRoot.x > hit.value.center.x,
                                                                itemCount = groupTabs.size,
                                                                columns = 2
                                                            )
                                                            val nextTargetId = canonical?.let { groupTabs.getOrNull(it.targetIndex)?.id }
                                                            val nextAfter = canonical?.insertAfter ?: false
                                                            if (nextTargetId != null && (hoveredTargetTabId != nextTargetId || hoverInsertAfter != nextAfter)) {
                                                                RufoxHaptics.tap(view, hapticsEnabled)
                                                            }
                                                            hoveredTargetTabId = nextTargetId
                                                            hoverInsertAfter = nextAfter
                                                        } else {
                                                            hoveredTargetTabId = null
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    val dragId = draggingTabId
                                                    val targetId = hoveredTargetTabId
                                                    val shouldUngroup = hoveringUngroupZone
                                                    val after = hoverInsertAfter
                                                    draggingTabId = null
                                                    hoveredTargetTabId = null
                                                    hoveringUngroupZone = false
                                                    if (dragId != null) {
                                                        when {
                                                            shouldUngroup -> {
                                                                RufoxHaptics.confirm(view, hapticsEnabled)
                                                                onRemoveTabFromGroup(dragId)
                                                            }
                                                            targetId != null -> {
                                                                RufoxHaptics.confirm(view, hapticsEnabled)
                                                                onReorderTab(dragId, targetId, after)
                                                            }
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    draggingTabId = null
                                                    hoveredTargetTabId = null
                                                    hoveringUngroupZone = false
                                                }
                                            )
                                        }
                                ) {
                                    ChromeTabCardSurface(
                                        tab = tab,
                                        thumbnail = thumb,
                                        isActive = tab.id == activeTabId,
                                        isDropHighlighted = false,
                                        selectionMode = selectionMode,
                                        isSelected = isSelectedInMulti,
                                        hapticsEnabled = hapticsEnabled,
                                        onClick = {
                                            if (selectionMode) {
                                                selectedTabIds = if (isSelectedInMulti) selectedTabIds - tab.id else selectedTabIds + tab.id
                                            } else {
                                                if (editingTitle) commitTitle()
                                                onSelectTab(tab.id)
                                            }
                                        },
                                        onToggleMute = { onToggleTabMute(tab.id) },
                                        onClose = { onCloseTab(tab.id) }
                                    )
                                    if (isHoverTarget) {
                                        DragInsertIndicatorBar(insertAfter = hoverInsertAfter)
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = draggingTabId != null,
                            enter = slideInVertically(RufoxMotion.fastSpatialSpec()) { it } + fadeIn(RufoxMotion.effectsSpec(120)),
                            exit = slideOutVertically(RufoxMotion.effectsSpec(120)) { it } + fadeOut(RufoxMotion.effectsSpec(100))
                        ) {
                            val dropBg by animateColorAsState(
                                targetValue = if (hoveringUngroupZone) ext.dangerSoft else MaterialTheme.colorScheme.surfaceContainerHigh,
                                animationSpec = RufoxMotion.effectsSpec(120),
                                label = "ungroupDropBg"
                            )
                            val dropFg by animateColorAsState(
                                targetValue = if (hoveringUngroupZone) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = RufoxMotion.effectsSpec(120),
                                label = "ungroupDropFg"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp)
                                    .height(48.dp)
                                    .onGloballyPositioned { ungroupZoneBounds = it.boundsInRoot() }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(dropBg)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOff,
                                    contentDescription = null,
                                    tint = dropFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (hoveringUngroupZone) "Отпустите, чтобы убрать из группы" else "Перетащите сюда, чтобы убрать из группы",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = dropFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = overflowOpen,
                        enter = fadeIn(RufoxMotion.effectsSpec(140)),
                        exit = fadeOut(RufoxMotion.effectsSpec(110)),
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(9f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ext.scrim.copy(alpha = 0.44f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { overflowOpen = false }
                        )
                    }

                    AnimatedVisibility(
                        visible = overflowOpen,
                        enter = fadeIn(RufoxMotion.effectsSpec(140)) + scaleIn(
                            animationSpec = RufoxMotion.fastSpatialSpec(),
                            initialScale = 0.90f,
                            transformOrigin = TransformOrigin(0.90f, 0f)
                        ),
                        exit = fadeOut(RufoxMotion.effectsSpec(110)) + scaleOut(
                            animationSpec = RufoxMotion.effectsSpec(110),
                            targetScale = 0.94f,
                            transformOrigin = TransformOrigin(0.90f, 0f)
                        ),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 54.dp, end = 12.dp)
                            .zIndex(10f)
                    ) {
                        RufoxLiquidGlassSurface(
                            backdrop = dialogContentBackdrop,
                            shape = RoundedCornerShape(22.dp),
                            tintColor = glass.popoverTint,
                            fallbackColor = glass.popoverFallback,
                            blurRadius = popoverSpec.blurRadius,
                            refractionHeight = popoverSpec.refractionHeight,
                            dispersion = popoverSpec.dispersion,
                            vibrancy = popoverSpec.vibrancy,
                            specularColor = glass.specularHighlight,
                            specularAlpha = (glass.specularAlpha * 1.25f).coerceAtMost(0.86f),
                            innerGlowColor = glass.innerGlowColor,
                            innerGlowAlpha = glass.innerGlowAlpha,
                            shadowElevation = 14.dp,
                            redrawSignal = { thumbRev + groupTabs.size + (if (overflowOpen) 1 else 0) },
                            modifier = Modifier
                                .widthIn(min = 264.dp, max = 300.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {}
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                RufoxFloatingMenuRow(
                                    title = "Выбрать вкладки",
                                    icon = Icons.Rounded.CheckBox,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        overflowOpen = false
                                        selectionMode = true
                                        selectedTabIds = emptySet()
                                    }
                                )
                                RufoxFloatingMenuRow(
                                    title = "Расформировать группу",
                                    icon = Icons.Rounded.FolderOff,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        overflowOpen = false
                                        onUngroup(currentGroup.id)
                                    }
                                )
                                RufoxFloatingMenuRow(
                                    title = "Удалить группу",
                                    icon = Icons.Rounded.DeleteOutline,
                                    danger = true,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        overflowOpen = false
                                        onDeleteGroup(currentGroup.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (backdrop != null) {
                RufoxLiquidGlassSurface(
                    backdrop = backdrop,
                    shape = dialogShape,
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
                    redrawSignal = { redrawSignal() + groupTabs.size },
                    modifier = dialogModifier
                ) {
                    renderDialogContent()
                }
            } else {
                RufoxAdaptiveGlassSurface(
                    shape = dialogShape,
                    tintColor = glass.modalTint,
                    specularColor = glass.specularHighlight,
                    specularAlpha = glass.specularAlpha,
                    innerGlowColor = glass.innerGlowColor,
                    innerGlowAlpha = glass.innerGlowAlpha,
                    shadowElevation = modalSpec.shadowElevation,
                    modifier = dialogModifier
                ) {
                    renderDialogContent()
                }
            }

            if (draggedTab != null) {
                val cardW = with(density) { 148.dp.toPx() }
                val cardH = with(density) { 172.dp.toPx() }
                val thumb = remember(draggedTab.id, thumbRev) { RufoxTabThumbnailCache.get(draggedTab.id) }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            IntOffset(
                                (dragFingerRoot.x - cardW / 2f).roundToInt(),
                                (dragFingerRoot.y - cardH / 2f).roundToInt()
                            )
                        }
                        .width(148.dp)
                        .graphicsLayer {
                            scaleX = 1.04f
                            scaleY = 1.04f
                            alpha = 0.92f
                        }
                        .zIndex(80f)
                ) {
                    ChromeTabCardSurface(
                        tab = draggedTab,
                        thumbnail = thumb,
                        isActive = draggedTab.id == activeTabId,
                        isDropHighlighted = true,
                        selectionMode = false,
                        isSelected = false,
                        hapticsEnabled = false,
                        onClick = {},
                        onClose = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun ChromeTabsGrid(
    pageKey: TabsPage,
    pageTabs: List<RufoxTab>,
    pageGroups: List<RufoxTabGroup>,
    containers: List<RufoxContainer>,
    activeTabId: String?,
    hapticsEnabled: Boolean,
    hasUndoBanner: Boolean,
    selectionMode: Boolean,
    selectedTabIds: Set<String>,
    onToggleSelectTab: (String) -> Unit,
    onToggleSelectGroup: (List<RufoxTab>) -> Unit,
    onBindGridState: (LazyGridState) -> Unit,
    onSelectTab: (String) -> Unit,
    onOpenTabMenu: (RufoxTab) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleTabMute: (String) -> Unit,
    onOpenGroupFolder: (RufoxTabGroup) -> Unit,
    onOpenGroupMenu: (RufoxTabGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onCreateGroupFromTabs: (draggedTabId: String, targetTabId: String) -> Unit,
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onMoveGridItem: (draggedId: String, draggedIsGroup: Boolean, targetId: String, targetIsGroup: Boolean, insertAfter: Boolean) -> Unit,
    onMergeGroups: (sourceGroupId: String, targetGroupId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val thumbRev by RufoxTabThumbnailCache.revision.collectAsState()
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dockReserveDp = if (hasUndoBanner) 216.dp else 156.dp
    val dockReservePx = with(density) { (navBottomDp + dockReserveDp).roundToPx() }

    val pinnedTabs = remember(pageTabs) { pageTabs.filter { it.isPinned } }
    val gridItems = remember(pageTabs, pageGroups) {
        val unpinned = pageTabs.filterNot { it.isPinned }
        val groupedById = unpinned.filter { it.groupId != null }.groupBy { it.groupId }
        val groupsById = pageGroups.associateBy { it.id }
        val emittedGroups = HashSet<String>()
        buildList<ChromeGridItem> {
            unpinned.forEach { tab ->
                val gid = tab.groupId
                val grp = if (gid != null) groupsById[gid] else null
                if (gid != null && grp != null) {
                    if (emittedGroups.add(gid)) {
                        val members = groupedById[gid].orEmpty()
                        if (members.isNotEmpty()) {
                            add(ChromeGridItem.GroupCard(grp, members))
                        }
                    }
                } else {
                    add(ChromeGridItem.TabCard(tab))
                }
            }
        }
    }

    val activeItemIndex = remember(gridItems, activeTabId) {
        val itemIds = gridItems.map { item ->
            when (item) {
                is ChromeGridItem.GroupCard -> item.tabs.map { it.id }
                is ChromeGridItem.TabCard -> listOf(item.tab.id)
            }
        }
        TabsFocusLogic.resolveMixedGridIndex(itemIds, activeTabId)
    }

    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = if (activeItemIndex >= 0) (activeItemIndex - 2).coerceAtLeast(0) else 0
    )

    LaunchedEffect(gridState, pageKey) {
        onBindGridState(gridState)
    }

    LaunchedEffect(pageKey) {
        if (activeItemIndex in gridItems.indices) {
            withFrameNanos { }
            val info = gridState.layoutInfo
            val viewportH = info.viewportSize.height
            if (viewportH > 0) {
                val sampleItemH = info.visibleItemsInfo.firstOrNull()?.size?.height ?: (viewportH / 3)
                val usableH = (viewportH - dockReservePx).coerceAtLeast(sampleItemH)
                val topOffset = ((usableH - sampleItemH) / 2).coerceAtLeast(0)
                gridState.scrollToItem(index = activeItemIndex, scrollOffset = -topOffset)
            } else {
                gridState.scrollToItem(index = activeItemIndex)
            }
        }
    }

    var draggingTabId by remember { mutableStateOf<String?>(null) }
    var draggingGroupId by remember { mutableStateOf<String?>(null) }
    var dragFingerRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredTabId by remember { mutableStateOf<String?>(null) }
    var hoveredTabMergeCenter by remember { mutableStateOf(false) }
    var hoveredTabInsertAfter by remember { mutableStateOf(false) }
    var hoveredGroupId by remember { mutableStateOf<String?>(null) }
    var hoveredGroupMergeCenter by remember { mutableStateOf(false) }
    var hoveredGroupInsertAfter by remember { mutableStateOf(false) }

    val tabBounds = remember { mutableStateMapOf<String, Rect>() }
    val groupBounds = remember { mutableStateMapOf<String, Rect>() }
    val visibleGroupItems = remember(gridItems) { gridItems.filterIsInstance<ChromeGridItem.GroupCard>() }
    val visibleTabItems = remember(gridItems) { gridItems.filterIsInstance<ChromeGridItem.TabCard>() }
    val draggedTab = draggingTabId?.let { id -> pageTabs.firstOrNull { it.id == id } }
    val draggedGroupItem = draggingGroupId?.let { gid -> visibleGroupItems.firstOrNull { it.group.id == gid } }

    Box(modifier = modifier) {
        if (gridItems.isEmpty() && pinnedTabs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = navBottomDp + 120.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Нет открытых вкладок",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = statusTopDp + 10.dp,
                    bottom = navBottomDp + dockReserveDp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (pinnedTabs.isNotEmpty()) {
                    item(key = "pinned_tabs_strip", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            pinnedTabs.forEach { pTab ->
                                val isPinnedActive = pTab.id == activeTabId
                                val pHost = remember(pTab.url) {
                                    RufoxUrlResolver.extractHost(pTab.url).removePrefix("www.").ifBlank { pTab.url }
                                }
                                Row(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isPinnedActive) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .then(
                                            if (isPinnedActive) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            else Modifier
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                RufoxHaptics.tap(view, hapticsEnabled)
                                                onSelectTab(pTab.id)
                                            },
                                            onLongClick = {
                                                RufoxHaptics.longPress(view, hapticsEnabled)
                                                onOpenTabMenu(pTab)
                                            }
                                        )
                                        .padding(start = 8.dp, end = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RufoxFaviconIcon(
                                        url = pTab.url,
                                        fallbackText = pHost.take(2),
                                        fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                        size = 20.dp,
                                        cornerRadius = 6.dp
                                    )
                                    Text(
                                        text = pTab.title.ifBlank { pHost },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = if (isPinnedActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 108.dp)
                                    )
                                    if (pTab.isPlayingMedia || pTab.isAudioMuted) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(LocalRufoxColors.current.primarySoft)
                                                .clickable {
                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                    onToggleTabMute(pTab.id)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (pTab.isAudioMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = if (pTab.isAudioMuted) "Включить звук" else "Выключить звук",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = "Закреплена",
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                items(gridItems, key = { it.key }) { item ->
                    when (item) {
                        is ChromeGridItem.GroupCard -> {
                            val isBeingDraggedGroup = draggingGroupId == item.group.id
                            val isTabHoverGroup = hoveredGroupId == item.group.id && draggingTabId != null
                            val isTabDropMerge = isTabHoverGroup && hoveredGroupMergeCenter
                            val isGroupHoverTarget = hoveredGroupId == item.group.id &&
                                draggingGroupId != null &&
                                draggingGroupId != item.group.id
                            val isGroupMergeTarget = isGroupHoverTarget && hoveredGroupMergeCenter
                            val isGroupReorderTarget = (isGroupHoverTarget || isTabHoverGroup) && !hoveredGroupMergeCenter
                            val groupDropLabel = when {
                                isTabDropMerge -> "В группу"
                                isGroupMergeTarget -> "Объединить"
                                else -> null
                            }
                            val containsActive = item.tabs.any { it.id == activeTabId }
                            val groupAllSelected = selectionMode && item.tabs.isNotEmpty() && item.tabs.all { it.id in selectedTabIds }
                            val scope = rememberCoroutineScope()
                            val swipeX = remember(item.group.id) { Animatable(0f) }
                            val closeThresholdPx = with(density) { 96.dp.toPx() }
                            val touchSlop = LocalViewConfiguration.current.touchSlop
                            Box(
                                modifier = Modifier
                                    .animateItem()
                                    .onGloballyPositioned { groupBounds[item.group.id] = it.boundsInRoot() }
                                    .graphicsLayer {
                                        translationX = swipeX.value
                                        val swipeAlpha = (1f - abs(swipeX.value) / (closeThresholdPx * 2.2f)).coerceIn(0.25f, 1f)
                                        alpha = if (isBeingDraggedGroup) 0.25f else swipeAlpha
                                    }
                                    .pointerInput(item.group.id, selectionMode, hapticsEnabled) {
                                        if (selectionMode) return@pointerInput
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var dx = 0f
                                            var dy = 0f
                                            var horizontalLocked = false
                                            var aborted = false
                                            drag(down.id) { change ->
                                                val delta = change.positionChange()
                                                dx += delta.x
                                                dy += delta.y
                                                if (!horizontalLocked && !aborted) {
                                                    if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.4f) {
                                                        horizontalLocked = true
                                                    } else if (abs(dy) > touchSlop) {
                                                        aborted = true
                                                    }
                                                }
                                                if (horizontalLocked && draggingTabId == null && draggingGroupId == null) {
                                                    change.consume()
                                                    scope.launch { swipeX.snapTo(swipeX.value + delta.x) }
                                                }
                                            }
                                            if (horizontalLocked && draggingTabId == null && draggingGroupId == null) {
                                                val finalX = swipeX.value
                                                if (abs(finalX) >= closeThresholdPx) {
                                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                                    scope.launch {
                                                        swipeX.animateTo(
                                                            if (finalX > 0f) closeThresholdPx * 3.2f else -closeThresholdPx * 3.2f,
                                                            RufoxMotion.effectsSpec(180)
                                                        )
                                                        onDeleteGroup(item.group.id)
                                                    }
                                                } else {
                                                    scope.launch { swipeX.animateTo(0f, RufoxMotion.fastSpatialSpec()) }
                                                }
                                            }
                                        }
                                    }
                                    .pointerInput(item.group.id, gridItems, selectionMode, hapticsEnabled) {
                                        if (selectionMode) return@pointerInput
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { localOffset ->
                                                RufoxHaptics.longPress(view, hapticsEnabled)
                                                val b = groupBounds[item.group.id]
                                                dragFingerRoot = if (b != null) Offset(b.left + localOffset.x, b.top + localOffset.y) else localOffset
                                                draggingGroupId = item.group.id
                                                hoveredGroupId = null
                                                hoveredGroupMergeCenter = false
                                                hoveredTabId = null
                                                hoveredTabMergeCenter = false
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragFingerRoot += dragAmount
                                                val fromIdx = gridItems.indexOfFirst { it.key == item.key }
                                                val grpHit = groupBounds.entries.firstOrNull { (gid, rect) ->
                                                    gid != item.group.id && visibleGroupItems.any { it.group.id == gid } && rect.contains(dragFingerRoot)
                                                }
                                                if (grpHit != null) {
                                                    val rect = grpHit.value
                                                    val centerZone = Rect(
                                                        left = rect.left + rect.width * 0.28f,
                                                        top = rect.top + rect.height * 0.20f,
                                                        right = rect.right - rect.width * 0.28f,
                                                        bottom = rect.bottom - rect.height * 0.20f
                                                    )
                                                    val isMerge = centerZone.contains(dragFingerRoot)
                                                    if (isMerge) {
                                                        if (hoveredGroupId != grpHit.key || !hoveredGroupMergeCenter) {
                                                            RufoxHaptics.tap(view, hapticsEnabled)
                                                        }
                                                        hoveredGroupId = grpHit.key
                                                        hoveredGroupMergeCenter = true
                                                        hoveredTabId = null
                                                        hoveredTabMergeCenter = false
                                                    } else {
                                                        val toIdx = gridItems.indexOfFirst { it is ChromeGridItem.GroupCard && it.group.id == grpHit.key }
                                                        val canonical = GridDragSlotLogic.resolveCanonicalDrop(
                                                            fromIndex = fromIdx,
                                                            targetIndex = toIdx,
                                                            pointerAfterCenter = dragFingerRoot.x > rect.center.x,
                                                            itemCount = gridItems.size,
                                                            columns = 2
                                                        )
                                                        val targetItem = canonical?.let { gridItems.getOrNull(it.targetIndex) }
                                                        val nextAfter = canonical?.insertAfter ?: false
                                                        when (targetItem) {
                                                            is ChromeGridItem.GroupCard -> {
                                                                if (hoveredGroupId != targetItem.group.id || hoveredGroupMergeCenter || hoveredGroupInsertAfter != nextAfter) {
                                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                                }
                                                                hoveredGroupId = targetItem.group.id
                                                                hoveredGroupMergeCenter = false
                                                                hoveredGroupInsertAfter = nextAfter
                                                                hoveredTabId = null
                                                                hoveredTabMergeCenter = false
                                                            }
                                                            is ChromeGridItem.TabCard -> {
                                                                if (hoveredTabId != targetItem.tab.id || hoveredTabInsertAfter != nextAfter) {
                                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                                }
                                                                hoveredTabId = targetItem.tab.id
                                                                hoveredTabMergeCenter = false
                                                                hoveredTabInsertAfter = nextAfter
                                                                hoveredGroupId = null
                                                                hoveredGroupMergeCenter = false
                                                            }
                                                            null -> {
                                                                hoveredGroupId = null
                                                                hoveredGroupMergeCenter = false
                                                                hoveredTabId = null
                                                                hoveredTabMergeCenter = false
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    val tabHit = tabBounds.entries.firstOrNull { (tid, rect) ->
                                                        visibleTabItems.any { it.tab.id == tid } && rect.contains(dragFingerRoot)
                                                    }
                                                    if (tabHit != null) {
                                                        val rect = tabHit.value
                                                        val toIdx = gridItems.indexOfFirst { it is ChromeGridItem.TabCard && it.tab.id == tabHit.key }
                                                        val canonical = GridDragSlotLogic.resolveCanonicalDrop(
                                                            fromIndex = fromIdx,
                                                            targetIndex = toIdx,
                                                            pointerAfterCenter = dragFingerRoot.x > rect.center.x,
                                                            itemCount = gridItems.size,
                                                            columns = 2
                                                        )
                                                        val targetItem = canonical?.let { gridItems.getOrNull(it.targetIndex) }
                                                        val nextAfter = canonical?.insertAfter ?: false
                                                        when (targetItem) {
                                                            is ChromeGridItem.GroupCard -> {
                                                                if (hoveredGroupId != targetItem.group.id || hoveredGroupMergeCenter || hoveredGroupInsertAfter != nextAfter) {
                                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                                }
                                                                hoveredGroupId = targetItem.group.id
                                                                hoveredGroupMergeCenter = false
                                                                hoveredGroupInsertAfter = nextAfter
                                                                hoveredTabId = null
                                                                hoveredTabMergeCenter = false
                                                            }
                                                            is ChromeGridItem.TabCard -> {
                                                                if (hoveredTabId != targetItem.tab.id || hoveredTabInsertAfter != nextAfter) {
                                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                                }
                                                                hoveredTabId = targetItem.tab.id
                                                                hoveredTabMergeCenter = false
                                                                hoveredTabInsertAfter = nextAfter
                                                                hoveredGroupId = null
                                                                hoveredGroupMergeCenter = false
                                                            }
                                                            null -> {
                                                                hoveredGroupId = null
                                                                hoveredGroupMergeCenter = false
                                                                hoveredTabId = null
                                                                hoveredTabMergeCenter = false
                                                            }
                                                        }
                                                    } else {
                                                        hoveredGroupId = null
                                                        hoveredGroupMergeCenter = false
                                                        hoveredTabId = null
                                                        hoveredTabMergeCenter = false
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                val dragGid = draggingGroupId
                                                val targetGid = hoveredGroupId
                                                val targetTid = hoveredTabId
                                                val mergeCenter = hoveredGroupMergeCenter
                                                val afterGrp = hoveredGroupInsertAfter
                                                val afterTab = hoveredTabInsertAfter
                                                draggingGroupId = null
                                                hoveredGroupId = null
                                                hoveredGroupMergeCenter = false
                                                hoveredTabId = null
                                                hoveredTabMergeCenter = false
                                                if (dragGid != null) {
                                                    when {
                                                        targetGid != null && dragGid != targetGid && mergeCenter -> {
                                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                                            onMergeGroups(dragGid, targetGid)
                                                        }
                                                        targetGid != null && dragGid != targetGid -> {
                                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                                            onMoveGridItem(dragGid, true, targetGid, true, afterGrp)
                                                        }
                                                        targetTid != null -> {
                                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                                            onMoveGridItem(dragGid, true, targetTid, false, afterTab)
                                                        }
                                                    }
                                                }
                                            },
                                            onDragCancel = {
                                                draggingGroupId = null
                                                hoveredGroupId = null
                                                hoveredGroupMergeCenter = false
                                                hoveredTabId = null
                                                hoveredTabMergeCenter = false
                                            }
                                        )
                                    }
                            ) {
                                ChromeGroupFolderCard(
                                    group = item.group,
                                    tabs = item.tabs,
                                    thumbRev = thumbRev,
                                    containsActive = containsActive,
                                    isDropTarget = isTabDropMerge || isGroupMergeTarget,
                                    dropLabel = groupDropLabel,
                                    selectionMode = selectionMode,
                                    isSelected = groupAllSelected,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        if (selectionMode) {
                                            onToggleSelectGroup(item.tabs)
                                        } else {
                                            onOpenGroupFolder(item.group)
                                        }
                                    },
                                    onOpenMenu = { onOpenGroupMenu(item.group) }
                                )
                                if (isGroupReorderTarget) {
                                    DragInsertIndicatorBar(insertAfter = hoveredGroupInsertAfter)
                                }
                            }
                        }

                        is ChromeGridItem.TabCard -> {
                            val tab = item.tab
                            val isBeingDragged = draggingTabId == tab.id
                            val isTabDropHighlight = hoveredTabId == tab.id && draggingTabId != null && draggingTabId != tab.id
                            val isGroupHoveringTab = hoveredTabId == tab.id && draggingGroupId != null
                            val isTabMergeHighlight = isTabDropHighlight && hoveredTabMergeCenter
                            val isTabReorderHighlight = (isTabDropHighlight && !hoveredTabMergeCenter) || isGroupHoveringTab
                            val isSelectedInMulti = tab.id in selectedTabIds
                            val container = remember(tab.contextId, containers) {
                                containers.firstOrNull { it.id == tab.contextId }
                            }
                            val thumb = remember(tab.id, thumbRev) { RufoxTabThumbnailCache.get(tab.id) }
                            val scope = rememberCoroutineScope()
                            val swipeX = remember(tab.id) { Animatable(0f) }
                            val closeThresholdPx = with(density) { 96.dp.toPx() }
                            val touchSlop = LocalViewConfiguration.current.touchSlop

                            Box(
                                modifier = Modifier
                                    .animateItem()
                                    .onGloballyPositioned { tabBounds[tab.id] = it.boundsInRoot() }
                                    .graphicsLayer {
                                        translationX = swipeX.value
                                        val swipeAlpha = (1f - abs(swipeX.value) / (closeThresholdPx * 2.2f)).coerceIn(0.25f, 1f)
                                        alpha = if (isBeingDragged) 0.25f else swipeAlpha
                                    }
                                    .pointerInput(tab.id, selectionMode, hapticsEnabled) {
                                        if (selectionMode) return@pointerInput
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var dx = 0f
                                            var dy = 0f
                                            var horizontalLocked = false
                                            var aborted = false
                                            drag(down.id) { change ->
                                                val delta = change.positionChange()
                                                dx += delta.x
                                                dy += delta.y
                                                if (!horizontalLocked && !aborted) {
                                                    if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.4f) {
                                                        horizontalLocked = true
                                                    } else if (abs(dy) > touchSlop) {
                                                        aborted = true
                                                    }
                                                }
                                                if (horizontalLocked && draggingTabId == null && draggingGroupId == null) {
                                                    change.consume()
                                                    scope.launch { swipeX.snapTo(swipeX.value + delta.x) }
                                                }
                                            }
                                            if (horizontalLocked && draggingTabId == null && draggingGroupId == null) {
                                                val finalX = swipeX.value
                                                if (abs(finalX) >= closeThresholdPx) {
                                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                                    scope.launch {
                                                        swipeX.animateTo(if (finalX > 0f) closeThresholdPx * 3.2f else -closeThresholdPx * 3.2f, RufoxMotion.effectsSpec(180))
                                                        onCloseTab(tab.id)
                                                    }
                                                } else {
                                                    scope.launch { swipeX.animateTo(0f, RufoxMotion.fastSpatialSpec()) }
                                                }
                                            }
                                        }
                                    }
                                    .pointerInput(tab.id, gridItems, selectionMode, hapticsEnabled) {
                                        if (selectionMode) return@pointerInput
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { localOffset ->
                                                RufoxHaptics.longPress(view, hapticsEnabled)
                                                val b = tabBounds[tab.id]
                                                dragFingerRoot = if (b != null) Offset(b.left + localOffset.x, b.top + localOffset.y) else localOffset
                                                draggingTabId = tab.id
                                                hoveredTabId = null
                                                hoveredTabMergeCenter = false
                                                hoveredGroupId = null
                                                hoveredGroupMergeCenter = false
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragFingerRoot += dragAmount
                                                val fromIdx = gridItems.indexOfFirst { it.key == item.key }
                                                val grpHit = groupBounds.entries.firstOrNull { (gid, rect) ->
                                                    visibleGroupItems.any { it.group.id == gid } && rect.contains(dragFingerRoot)
                                                }
                                                if (grpHit != null) {
                                                    val rect = grpHit.value
                                                    val centerZone = Rect(
                                                        left = rect.left + rect.width * 0.28f,
                                                        top = rect.top + rect.height * 0.20f,
                                                        right = rect.right - rect.width * 0.28f,
                                                        bottom = rect.bottom - rect.height * 0.20f
                                                    )
                                                    val isMerge = centerZone.contains(dragFingerRoot)
                                                    if (isMerge) {
                                                        if (hoveredGroupId != grpHit.key || !hoveredGroupMergeCenter) {
                                                            RufoxHaptics.tap(view, hapticsEnabled)
                                                        }
                                                        hoveredGroupId = grpHit.key
                                                        hoveredGroupMergeCenter = true
                                                        hoveredTabId = null
                                                        hoveredTabMergeCenter = false
                                                    } else {
                                                        val toIdx = gridItems.indexOfFirst { it is ChromeGridItem.GroupCard && it.group.id == grpHit.key }
                                                        val canonical = GridDragSlotLogic.resolveCanonicalDrop(
                                                            fromIndex = fromIdx,
                                                            targetIndex = toIdx,
                                                            pointerAfterCenter = dragFingerRoot.x > rect.center.x,
                                                            itemCount = gridItems.size,
                                                            columns = 2
                                                        )
                                                        val targetItem = canonical?.let { gridItems.getOrNull(it.targetIndex) }
                                                        val nextAfter = canonical?.insertAfter ?: false
                                                        when (targetItem) {
                                                            is ChromeGridItem.GroupCard -> {
                                                                if (hoveredGroupId != targetItem.group.id || hoveredGroupMergeCenter || hoveredGroupInsertAfter != nextAfter) {
                                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                                }
                                                                hoveredGroupId = targetItem.group.id
                                                                hoveredGroupMergeCenter = false
                                                                hoveredGroupInsertAfter = nextAfter
                                                                hoveredTabId = null
                                                                hoveredTabMergeCenter = false
                                                            }
                                                            is ChromeGridItem.TabCard -> {
                                                                if (hoveredTabId != targetItem.tab.id || hoveredTabMergeCenter || hoveredTabInsertAfter != nextAfter) {
                                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                                }
                                                                hoveredTabId = targetItem.tab.id
                                                                hoveredTabMergeCenter = false
                                                                hoveredTabInsertAfter = nextAfter
                                                                hoveredGroupId = null
                                                                hoveredGroupMergeCenter = false
                                                            }
                                                            null -> {
                                                                hoveredGroupId = null
                                                                hoveredGroupMergeCenter = false
                                                                hoveredTabId = null
                                                                hoveredTabMergeCenter = false
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    val tabHit = tabBounds.entries.firstOrNull { (tid, rect) ->
                                                        tid != tab.id && visibleTabItems.any { it.tab.id == tid } && rect.contains(dragFingerRoot)
                                                    }
                                                    if (tabHit != null) {
                                                        val rect = tabHit.value
                                                        val centerZone = Rect(
                                                            left = rect.left + rect.width * 0.28f,
                                                            top = rect.top + rect.height * 0.20f,
                                                            right = rect.right - rect.width * 0.28f,
                                                            bottom = rect.bottom - rect.height * 0.20f
                                                        )
                                                        val isMerge = centerZone.contains(dragFingerRoot)
                                                        if (isMerge) {
                                                            if (hoveredTabId != tabHit.key || !hoveredTabMergeCenter) {
                                                                RufoxHaptics.tap(view, hapticsEnabled)
                                                            }
                                                            hoveredTabId = tabHit.key
                                                            hoveredTabMergeCenter = true
                                                            hoveredGroupId = null
                                                            hoveredGroupMergeCenter = false
                                                        } else {
                                                            val toIdx = gridItems.indexOfFirst { it is ChromeGridItem.TabCard && it.tab.id == tabHit.key }
                                                            val canonical = GridDragSlotLogic.resolveCanonicalDrop(
                                                                fromIndex = fromIdx,
                                                                targetIndex = toIdx,
                                                                pointerAfterCenter = dragFingerRoot.x > rect.center.x,
                                                                itemCount = gridItems.size,
                                                                columns = 2
                                                            )
                                                            val targetItem = canonical?.let { gridItems.getOrNull(it.targetIndex) }
                                                            val nextAfter = canonical?.insertAfter ?: false
                                                            when (targetItem) {
                                                                is ChromeGridItem.GroupCard -> {
                                                                    if (hoveredGroupId != targetItem.group.id || hoveredGroupMergeCenter || hoveredGroupInsertAfter != nextAfter) {
                                                                        RufoxHaptics.tap(view, hapticsEnabled)
                                                                    }
                                                                    hoveredGroupId = targetItem.group.id
                                                                    hoveredGroupMergeCenter = false
                                                                    hoveredGroupInsertAfter = nextAfter
                                                                    hoveredTabId = null
                                                                    hoveredTabMergeCenter = false
                                                                }
                                                                is ChromeGridItem.TabCard -> {
                                                                    if (hoveredTabId != targetItem.tab.id || hoveredTabMergeCenter || hoveredTabInsertAfter != nextAfter) {
                                                                        RufoxHaptics.tap(view, hapticsEnabled)
                                                                    }
                                                                    hoveredTabId = targetItem.tab.id
                                                                    hoveredTabMergeCenter = false
                                                                    hoveredTabInsertAfter = nextAfter
                                                                    hoveredGroupId = null
                                                                    hoveredGroupMergeCenter = false
                                                                }
                                                                null -> {
                                                                    hoveredGroupId = null
                                                                    hoveredGroupMergeCenter = false
                                                                    hoveredTabId = null
                                                                    hoveredTabMergeCenter = false
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        hoveredGroupId = null
                                                        hoveredGroupMergeCenter = false
                                                        hoveredTabId = null
                                                        hoveredTabMergeCenter = false
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                val dragId = draggingTabId
                                                val targetGrp = hoveredGroupId
                                                val targetGrpMerge = hoveredGroupMergeCenter
                                                val afterGrp = hoveredGroupInsertAfter
                                                val targetTab = hoveredTabId
                                                val mergeCenter = hoveredTabMergeCenter
                                                val afterTab = hoveredTabInsertAfter
                                                draggingTabId = null
                                                hoveredGroupId = null
                                                hoveredGroupMergeCenter = false
                                                hoveredTabId = null
                                                hoveredTabMergeCenter = false
                                                if (dragId != null) {
                                                    when {
                                                        targetGrp != null && targetGrpMerge -> {
                                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                                            onMoveTabToGroup(dragId, targetGrp)
                                                        }
                                                        targetGrp != null -> {
                                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                                            onMoveGridItem(dragId, false, targetGrp, true, afterGrp)
                                                        }
                                                        targetTab != null && mergeCenter -> {
                                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                                            onCreateGroupFromTabs(dragId, targetTab)
                                                        }
                                                        targetTab != null -> {
                                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                                            onMoveGridItem(dragId, false, targetTab, false, afterTab)
                                                        }
                                                    }
                                                }
                                            },
                                            onDragCancel = {
                                                draggingTabId = null
                                                hoveredGroupId = null
                                                hoveredGroupMergeCenter = false
                                                hoveredTabId = null
                                                hoveredTabMergeCenter = false
                                            }
                                        )
                                    }
                            ) {
                                ChromeTabCardSurface(
                                    tab = tab,
                                    thumbnail = thumb,
                                    isActive = tab.id == activeTabId,
                                    isDropHighlighted = isTabMergeHighlight,
                                    dropLabel = if (isTabMergeHighlight) "В группу" else null,
                                    containerColorTint = container?.let { Color(it.colorArgb) },
                                    selectionMode = selectionMode,
                                    isSelected = isSelectedInMulti,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        if (selectionMode) {
                                            onToggleSelectTab(tab.id)
                                        } else {
                                            onSelectTab(tab.id)
                                        }
                                    },
                                    onLongClickMenu = { onOpenTabMenu(tab) },
                                    onToggleMute = { onToggleTabMute(tab.id) },
                                    onClose = { onCloseTab(tab.id) }
                                )
                                if (isTabReorderHighlight) {
                                    DragInsertIndicatorBar(insertAfter = hoveredTabInsertAfter)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (draggedGroupItem != null) {
            val cardW = with(density) { 156.dp.toPx() }
            val cardH = with(density) { 184.dp.toPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            (dragFingerRoot.x - cardW / 2f).roundToInt(),
                            (dragFingerRoot.y - cardH / 2f).roundToInt()
                        )
                    }
                    .width(156.dp)
                    .graphicsLayer {
                        scaleX = 1.04f
                        scaleY = 1.04f
                        alpha = 0.92f
                    }
                    .zIndex(40f)
            ) {
                ChromeGroupFolderCard(
                    group = draggedGroupItem.group,
                    tabs = draggedGroupItem.tabs,
                    thumbRev = thumbRev,
                    containsActive = draggedGroupItem.tabs.any { it.id == activeTabId },
                    isDropTarget = true,
                    selectionMode = false,
                    isSelected = false,
                    hapticsEnabled = false,
                    onClick = {},
                    onOpenMenu = {}
                )
            }
        }

        if (draggedTab != null) {
            val density = LocalDensity.current
            val cardW = with(density) { 156.dp.toPx() }
            val cardH = with(density) { 184.dp.toPx() }
            val thumb = remember(draggedTab.id, thumbRev) { RufoxTabThumbnailCache.get(draggedTab.id) }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            (dragFingerRoot.x - cardW / 2f).roundToInt(),
                            (dragFingerRoot.y - cardH / 2f).roundToInt()
                        )
                    }
                    .width(156.dp)
                    .graphicsLayer {
                        scaleX = 1.04f
                        scaleY = 1.04f
                        alpha = 0.92f
                    }
                    .zIndex(40f)
            ) {
                ChromeTabCardSurface(
                    tab = draggedTab,
                    thumbnail = thumb,
                    isActive = draggedTab.id == activeTabId,
                    isDropHighlighted = true,
                    selectionMode = false,
                    isSelected = false,
                    hapticsEnabled = false,
                    onClick = {},
                    onClose = {}
                )
            }
        }
    }
}

@Composable
private fun ChromeGroupFolderCard(
    group: RufoxTabGroup,
    tabs: List<RufoxTab>,
    thumbRev: Int,
    containsActive: Boolean,
    isDropTarget: Boolean,
    dropLabel: String? = null,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val view = LocalView.current
    val groupColor = Color(group.colorArgb)
    val cardShape = RoundedCornerShape(18.dp)
    val borderMod = when {
        isSelected -> Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, cardShape)
        isDropTarget -> Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, cardShape)
        containsActive -> Modifier.border(2.dp, groupColor, cardShape)
        else -> Modifier
    }
    val headerBg = when {
        isSelected -> MaterialTheme.colorScheme.primary
        containsActive -> groupColor.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val headerFg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.84f)
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(borderMod)
            .clickable {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(headerBg)
                    .padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else groupColor)
                )
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = headerFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!selectionMode && tabs.any { it.isPlayingMedia }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Воспроизводится звук",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                if (selectionMode) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.Transparent)
                            .border(1.5.dp, headerFg, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onOpenMenu()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Меню группы",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val overflowCount = (tabs.size - 3).coerceAtLeast(0)
                val showOverflowBadge = tabs.size > 4
                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (colIdx in 0..1) {
                            val slot = rowIdx * 2 + colIdx
                            val isOverflowSlot = slot == 3 && showOverflowBadge
                            val slotTab = tabs.getOrNull(slot)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isOverflowSlot -> {
                                        Text(
                                            text = "+$overflowCount",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    slotTab != null -> {
                                        val slotThumb = remember(slotTab.id, thumbRev) {
                                            RufoxTabThumbnailCache.get(slotTab.id)
                                        }
                                        if (slotThumb != null) {
                                            Image(
                                                bitmap = slotThumb,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                alignment = Alignment.TopCenter,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            RufoxFaviconIcon(
                                                url = slotTab.url,
                                                fallbackText = slotTab.title.take(2),
                                                fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                size = 24.dp,
                                                cornerRadius = 7.dp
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
        if (!dropLabel.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = dropLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChromeTabCardSurface(
    tab: RufoxTab,
    thumbnail: androidx.compose.ui.graphics.ImageBitmap?,
    isActive: Boolean,
    isDropHighlighted: Boolean,
    dropLabel: String? = null,
    containerColorTint: Color? = null,
    selectionMode: Boolean,
    isSelected: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    onLongClickMenu: (() -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val view = LocalView.current
    val cardShape = RoundedCornerShape(18.dp)
    val accentBorder = when {
        isDropHighlighted -> MaterialTheme.colorScheme.primary
        isSelected -> MaterialTheme.colorScheme.primary
        isActive -> MaterialTheme.colorScheme.primary
        containerColorTint != null -> containerColorTint.copy(alpha = 0.72f)
        else -> null
    }
    val headerBg = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isActive -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val headerFg = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isActive -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val host = remember(tab.url) {
        RufoxUrlResolver.extractHost(tab.url).removePrefix("www.").ifBlank { tab.url }
    }
    val cardMod = Modifier
        .fillMaxWidth()
        .aspectRatio(0.84f)
        .clip(cardShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .let { m -> if (accentBorder != null) m.border(2.dp, accentBorder, cardShape) else m }

    Column(
        modifier = cardMod.clickable {
            RufoxHaptics.tap(view, hapticsEnabled)
            onClick()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(headerBg)
                .padding(start = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RufoxFaviconIcon(
                url = tab.url,
                fallbackText = host.take(2),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                size = 18.dp,
                cornerRadius = 5.dp
            )
            Text(
                text = tab.title.ifBlank { host },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = headerFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.Transparent)
                        .border(1.5.dp, headerFg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                if ((tab.isPlayingMedia || tab.isAudioMuted) && onToggleMute != null) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                if (tab.isAudioMuted) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
                                else LocalRufoxColors.current.primarySoft
                            )
                            .clickable {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onToggleMute()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (tab.isAudioMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (tab.isAudioMuted) "Включить звук" else "Выключить звук",
                            tint = if (tab.isAudioMuted) headerFg.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onClose()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = headerFg.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RufoxFaviconIcon(
                        url = tab.url,
                        fallbackText = host.take(2),
                        fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        size = 38.dp,
                        cornerRadius = 12.dp
                    )
                    Text(
                        text = host,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onLongClickMenu != null && !selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f))
                        .clickable {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onLongClickMenu()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Действия",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (!dropLabel.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = dropLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabsBottomGlassSwitcher(
    backdrop: RufoxLiquidBackdropState,
    activePage: TabsPage,
    normalCount: Int,
    hapticsEnabled: Boolean,
    redrawSignal: () -> Int,
    onSelectPage: (TabsPage) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val scope = rememberCoroutineScope()
    val glass = LocalRufoxColors.current.glass
    val spec = remember { RufoxGlassRole.FLOATING_BAR.spec() }
    val currentActivePage by rememberUpdatedState(activePage)
    val currentOnSelectPage by rememberUpdatedState(onSelectPage)
    val pillPosition = remember { Animatable(pageVisualIndex(activePage).toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(activePage) {
        if (!isDragging) {
            pillPosition.animateTo(
                targetValue = pageVisualIndex(activePage).toFloat(),
                animationSpec = RufoxMotion.fastSpatialSpec()
            )
        }
    }

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.05f else 1f,
        animationSpec = RufoxMotion.fastSpatialSpec(),
        label = "tabsPillDragScale"
    )
    val dragLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = RufoxMotion.effectsSpec(150),
        label = "tabsPillDragLift"
    )
    val outerTint by animateColorAsState(
        targetValue = glass.barTint,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "tabsBarTint"
    )
    val outerFallback by animateColorAsState(
        targetValue = glass.barFallback,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "tabsBarFallback"
    )
    val specularColor by animateColorAsState(
        targetValue = glass.specularHighlight,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "tabsBarSpecular"
    )
    val innerGlowColor by animateColorAsState(
        targetValue = glass.innerGlowColor,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "tabsBarGlow"
    )
    val activePillBase by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primary,
        animationSpec = RufoxMotion.effectsSpec(200),
        label = "tabsPillBaseColor"
    )
    val activeFg by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.onPrimary,
        animationSpec = RufoxMotion.effectsSpec(200),
        label = "tabsPillActiveFg"
    )
    val inactiveFg = MaterialTheme.colorScheme.onSurfaceVariant

    RufoxLiquidGlassSurface(
        backdrop = backdrop,
        shape = CircleShape,
        tintColor = outerTint,
        fallbackColor = outerFallback,
        blurRadius = spec.blurRadius,
        refractionHeight = spec.refractionHeight,
        dispersion = spec.dispersion,
        vibrancy = spec.vibrancy,
        specularColor = specularColor,
        specularAlpha = glass.specularAlpha,
        innerGlowColor = innerGlowColor,
        innerGlowAlpha = glass.innerGlowAlpha,
        shadowElevation = 12.dp,
        redrawSignal = redrawSignal,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val pillWidth = maxWidth / 3f
            val slotWidthPx = with(density) { maxWidth.toPx() } / 3f
            val currentPos = pillPosition.value

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(slotWidthPx, hapticsEnabled) {
                        if (slotWidthPx <= 1f) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downSlot = (down.position.x / slotWidthPx).toInt().coerceIn(0, 2)
                            val currentSlot = pillPosition.value.roundToInt().coerceIn(0, 2)
                            val grabbedActivePill = downSlot == currentSlot
                            val anchorOffset = if (grabbedActivePill) {
                                down.position.x - (pillPosition.value + 0.5f) * slotWidthPx
                            } else {
                                0f
                            }
                            val startX = down.position.x
                            var movedEnough = false
                            var lastCrossedSlot = currentSlot
                            var cancelled = false
                            isDragging = true
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        if (change == null || (change.isConsumed && !movedEnough)) {
                                            cancelled = true
                                        }
                                        break
                                    }
                                    val posX = change.position.x
                                    if (!movedEnough && abs(posX - startX) > touchSlop * 0.45f) {
                                        movedEnough = true
                                    }
                                    if (movedEnough) {
                                        change.consume()
                                        val effectiveX = if (grabbedActivePill) posX - anchorOffset else posX
                                        val targetFrac = ((effectiveX / slotWidthPx) - 0.5f).coerceIn(0f, 2f)
                                        scope.launch { pillPosition.snapTo(targetFrac) }
                                        val nearest = targetFrac.roundToInt().coerceIn(0, 2)
                                        if (nearest != lastCrossedSlot) {
                                            lastCrossedSlot = nearest
                                            RufoxHaptics.tap(view, hapticsEnabled)
                                        }
                                    }
                                }
                            } finally {
                                isDragging = false
                            }
                            if (cancelled) {
                                scope.launch {
                                    pillPosition.animateTo(
                                        targetValue = pageVisualIndex(currentActivePage).toFloat(),
                                        animationSpec = RufoxMotion.fastSpatialSpec()
                                    )
                                }
                            } else {
                                val finalSlot = if (movedEnough) {
                                    pillPosition.value.roundToInt().coerceIn(0, 2)
                                } else {
                                    downSlot
                                }
                                val targetPage = slotIndexToPage(finalSlot)
                                if (!movedEnough) {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                }
                                if (targetPage != currentActivePage) {
                                    currentOnSelectPage(targetPage)
                                }
                                scope.launch {
                                    pillPosition.animateTo(
                                        targetValue = finalSlot.toFloat(),
                                        animationSpec = RufoxMotion.fastSpatialSpec()
                                    )
                                }
                            }
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = pillPosition.value * slotWidthPx
                            scaleX = dragScale
                            scaleY = dragScale
                        }
                        .clip(CircleShape)
                        .background(activePillBase.copy(alpha = 0.84f + 0.08f * dragLift))
                        .drawBehind {
                            val topSpec = (0.28f + 0.14f * dragLift).coerceAtMost(0.50f)
                            val botSpec = (0.12f + 0.08f * dragLift).coerceAtMost(0.28f)
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to specularColor.copy(alpha = topSpec),
                                    0.46f to Color.Transparent,
                                    1f to specularColor.copy(alpha = botSpec)
                                )
                            )
                            val strokePx = 1.1.dp.toPx()
                            val outline = CircleShape.createOutline(size, layoutDirection, this)
                            drawOutline(
                                outline = outline,
                                brush = Brush.linearGradient(
                                    0f to specularColor.copy(alpha = (0.56f + 0.18f * dragLift).coerceAtMost(0.84f)),
                                    0.5f to specularColor.copy(alpha = 0.16f + 0.10f * dragLift),
                                    1f to specularColor.copy(alpha = (0.38f + 0.16f * dragLift).coerceAtMost(0.68f)),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                ),
                                style = Stroke(width = strokePx)
                            )
                        }
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val incProx = (1f - abs(currentPos - 0f)).coerceIn(0f, 1f)
                    val incFg = lerp(inactiveFg, activeFg, incProx)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val s = 1f + 0.05f * incProx
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = RufoxIcons.IncognitoMask,
                            contentDescription = "Инкогнито",
                            tint = incFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    val normProx = (1f - abs(currentPos - 1f)).coerceIn(0f, 1f)
                    val normFg = lerp(inactiveFg, activeFg, normProx)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val s = 1f + 0.05f * normProx
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        RufoxTabCountIcon(count = normalCount, tint = normFg, size = 21.dp)
                    }

                    val contProx = (1f - abs(currentPos - 2f)).coerceIn(0f, 1f)
                    val contFg = lerp(inactiveFg, activeFg, contProx)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val s = 1f + 0.05f * contProx
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = RufoxIcons.Container,
                            contentDescription = "Контейнеры",
                            tint = contFg,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupColorSwatchRow(
    selectedColorArgb: Long,
    containerColor: Color,
    hapticsEnabled: Boolean,
    onSelectColor: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        RufoxDefaults.groupPalette.forEach { swatchArgb ->
            val selected = selectedColorArgb == swatchArgb
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(swatchArgb))
                    .clickable {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onSelectColor(swatchArgb)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.DragInsertIndicatorBar(insertAfter: Boolean) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .padding(vertical = 12.dp)
            .zIndex(5f)
    ) {
        Box(
            modifier = Modifier
                .align(if (insertAfter) Alignment.CenterEnd else Alignment.CenterStart)
                .width(4.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun TabsSplitGlassFab(
    backdrop: RufoxLiquidBackdropState,
    showOverflowButton: Boolean,
    menuExpanded: Boolean,
    addMenuExpanded: Boolean,
    hapticsEnabled: Boolean,
    redrawSignal: () -> Int,
    onToggleMenu: () -> Unit,
    onCreateNewTab: () -> Unit,
    onLongPressNewTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val glass = LocalRufoxColors.current.glass
    val spec = remember { RufoxGlassRole.FLOATING_BAR.spec() }
    val menuInteraction = remember { MutableInteractionSource() }
    val addInteraction = remember { MutableInteractionSource() }

    val leftShape = remember {
        RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 4.dp, bottomEnd = 4.dp)
    }
    val addStartCorner by animateDpAsState(
        targetValue = if (showOverflowButton) 4.dp else 18.dp,
        animationSpec = RufoxMotion.fastSpatialSpec(),
        label = "addFabStartCorner"
    )
    val rightShape = RoundedCornerShape(
        topStart = addStartCorner,
        bottomStart = addStartCorner,
        topEnd = 18.dp,
        bottomEnd = 18.dp
    )

    val specularColor by animateColorAsState(
        targetValue = glass.specularHighlight,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "splitSpecular"
    )
    val innerGlowColor by animateColorAsState(
        targetValue = glass.innerGlowColor,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "splitGlow"
    )

    val leftTint by animateColorAsState(
        targetValue = when {
            menuExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
            addMenuExpanded -> glass.barTint
            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        },
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "splitMenuTint"
    )
    val leftFallback by animateColorAsState(
        targetValue = when {
            menuExpanded -> MaterialTheme.colorScheme.primary
            addMenuExpanded -> glass.barFallback
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "splitMenuFallback"
    )
    val leftFg by animateColorAsState(
        targetValue = when {
            menuExpanded -> MaterialTheme.colorScheme.onPrimary
            addMenuExpanded -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "splitMenuFg"
    )

    val rightTint by animateColorAsState(
        targetValue = when {
            menuExpanded -> glass.barTint
            addMenuExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.84f)
        },
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "splitAddTint"
    )
    val rightFallback by animateColorAsState(
        targetValue = when {
            menuExpanded -> glass.barFallback
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "splitAddFallback"
    )
    val rightFg by animateColorAsState(
        targetValue = when {
            menuExpanded -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "splitAddFg"
    )

    Row(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {},
        horizontalArrangement = Arrangement.spacedBy(if (showOverflowButton) 2.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = showOverflowButton,
            enter = fadeIn(RufoxMotion.effectsSpec(160)) + expandHorizontally(RufoxMotion.fastSpatialSpec()),
            exit = fadeOut(RufoxMotion.effectsSpec(120)) + shrinkHorizontally(RufoxMotion.effectsSpec(140))
        ) {
            RufoxLiquidGlassSurface(
                backdrop = backdrop,
                shape = leftShape,
                tintColor = leftTint,
                fallbackColor = leftFallback,
                blurRadius = spec.blurRadius,
                refractionHeight = spec.refractionHeight,
                dispersion = spec.dispersion,
                vibrancy = spec.vibrancy,
                specularColor = specularColor,
                specularAlpha = if (menuExpanded) 0.52f else glass.specularAlpha,
                innerGlowColor = innerGlowColor,
                innerGlowAlpha = if (menuExpanded) 0.22f else glass.innerGlowAlpha,
                shadowElevation = spec.shadowElevation,
                redrawSignal = redrawSignal,
                modifier = Modifier
                    .size(width = 46.dp, height = 56.dp)
                    .rufoxPressScale(menuInteraction, pressedScale = 0.94f)
                    .clickable(interactionSource = menuInteraction, indication = null) {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onToggleMenu()
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Меню вкладок",
                    tint = leftFg,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        RufoxLiquidGlassSurface(
            backdrop = backdrop,
            shape = rightShape,
            tintColor = rightTint,
            fallbackColor = rightFallback,
            blurRadius = spec.blurRadius,
            refractionHeight = spec.refractionHeight,
            dispersion = spec.dispersion,
            vibrancy = spec.vibrancy,
            specularColor = specularColor,
            specularAlpha = if (menuExpanded) glass.specularAlpha * 0.8f else 0.52f,
            innerGlowColor = innerGlowColor,
            innerGlowAlpha = if (menuExpanded) glass.innerGlowAlpha * 0.8f else 0.24f,
            shadowElevation = spec.shadowElevation,
            redrawSignal = redrawSignal,
            modifier = Modifier
                .size(width = 56.dp, height = 56.dp)
                .rufoxPressScale(addInteraction, pressedScale = 0.94f)
                .combinedClickable(
                    interactionSource = addInteraction,
                    indication = null,
                    onClick = {
                        RufoxHaptics.confirm(view, hapticsEnabled)
                        onCreateNewTab()
                    },
                    onLongClick = {
                        RufoxHaptics.longPress(view, hapticsEnabled)
                        onLongPressNewTab()
                    }
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Новая вкладка",
                tint = rightFg,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun TabsOverflowPopupCard(
    visible: Boolean,
    backdrop: RufoxLiquidBackdropState,
    redrawSignal: () -> Int,
    hasTabsOnPage: Boolean,
    showRecentlyClosed: Boolean,
    recentlyClosedCount: Int,
    hapticsEnabled: Boolean,
    onSelectTabs: () -> Unit,
    onSelectAll: () -> Unit,
    onOpenRecentlyClosed: () -> Unit,
    onCloseAllTabs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalRufoxColors.current.glass
    val spec = remember { RufoxGlassRole.POPOVER.spec() }
    val shape = remember { RoundedCornerShape(24.dp) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(RufoxMotion.effectsSpec(145)) + scaleIn(
            animationSpec = RufoxMotion.fastSpatialSpec(),
            initialScale = 0.88f,
            transformOrigin = TransformOrigin(0.86f, 1f)
        ),
        exit = fadeOut(RufoxMotion.effectsSpec(105)) + scaleOut(
            animationSpec = RufoxMotion.effectsSpec(110),
            targetScale = 0.92f,
            transformOrigin = TransformOrigin(0.86f, 1f)
        ),
        modifier = modifier
    ) {
        RufoxLiquidGlassSurface(
            backdrop = backdrop,
            shape = shape,
            tintColor = glass.popoverTint,
            fallbackColor = glass.popoverFallback,
            blurRadius = spec.blurRadius,
            refractionHeight = spec.refractionHeight,
            dispersion = spec.dispersion,
            vibrancy = spec.vibrancy,
            specularColor = glass.specularHighlight,
            specularAlpha = glass.specularAlpha,
            innerGlowColor = glass.innerGlowColor,
            innerGlowAlpha = glass.innerGlowAlpha,
            shadowElevation = spec.shadowElevation,
            redrawSignal = redrawSignal,
            modifier = Modifier
                .widthIn(min = 248.dp, max = 286.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (hasTabsOnPage) {
                    RufoxFloatingMenuRow(
                        title = "Выбрать вкладки",
                        icon = Icons.Rounded.Check,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onSelectTabs
                    )
                    RufoxFloatingMenuRow(
                        title = "Выделить всё",
                        icon = Icons.Rounded.DoneAll,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onSelectAll
                    )
                }
                if (showRecentlyClosed) {
                    RufoxFloatingMenuRow(
                        title = "Недавно закрытые вкладки",
                        subtitle = if (recentlyClosedCount > 0) "Доступно: $recentlyClosedCount" else null,
                        icon = Icons.Rounded.Schedule,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onOpenRecentlyClosed
                    )
                }
                if (hasTabsOnPage) {
                    RufoxFloatingMenuRow(
                        title = "Закрыть все вкладки",
                        icon = Icons.Rounded.DeleteOutline,
                        danger = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onCloseAllTabs
                    )
                }
            }
        }
    }
}

@Composable
private fun TabsSelectionGlassDock(
    backdrop: RufoxLiquidBackdropState,
    selectedCount: Int,
    totalCount: Int,
    canGroup: Boolean,
    hapticsEnabled: Boolean,
    redrawSignal: () -> Int,
    onCancel: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onGroupSelected: () -> Unit,
    onCloseSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val spec = remember { RufoxGlassRole.FLOATING_BAR.spec() }
    val allSelected = totalCount > 0 && selectedCount >= totalCount
    val outerTint by animateColorAsState(
        targetValue = glass.barTint,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "selectionBarTint"
    )
    val outerFallback by animateColorAsState(
        targetValue = glass.barFallback,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "selectionBarFallback"
    )

    RufoxLiquidGlassSurface(
        backdrop = backdrop,
        shape = CircleShape,
        tintColor = outerTint,
        fallbackColor = outerFallback,
        blurRadius = spec.blurRadius,
        refractionHeight = spec.refractionHeight,
        dispersion = spec.dispersion,
        vibrancy = spec.vibrancy,
        specularColor = glass.specularHighlight,
        specularAlpha = glass.specularAlpha,
        innerGlowColor = glass.innerGlowColor,
        innerGlowAlpha = glass.innerGlowAlpha,
        shadowElevation = 12.dp,
        redrawSignal = redrawSignal,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onCancel()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Отменить выбор",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "Выбрано: $selectedCount",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (allSelected) ext.primarySoft else Color.Transparent)
                    .clickable {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onToggleSelectAll()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoneAll,
                    contentDescription = if (allSelected) "Снять выделение" else "Выделить всё",
                    tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (canGroup) ext.primarySoft else Color.Transparent)
                    .clickable(enabled = canGroup) {
                        RufoxHaptics.confirm(view, hapticsEnabled)
                        onGroupSelected()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = "Сгруппировать",
                    tint = if (canGroup) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (selectedCount > 0) ext.dangerSoft else Color.Transparent)
                    .clickable(enabled = selectedCount > 0) {
                        RufoxHaptics.confirm(view, hapticsEnabled)
                        onCloseSelected()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Закрыть выбранные",
                    tint = if (selectedCount > 0) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentlyClosedTabsSheet(
    items: List<ClosedTabSnapshot>,
    hapticsEnabled: Boolean,
    onRestore: (ClosedTabSnapshot) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                Text(
                    text = "Недавно закрытые вкладки",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (items.isNotEmpty()) {
                    RufoxPillButton(
                        text = "Очистить",
                        primary = false,
                        danger = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onClearAll
                    )
                }
            }

            if (items.isEmpty()) {
                RufoxSegmentedRow(
                    title = "Список пуст",
                    subtitle = "Недавно закрытые обычные вкладки появятся здесь",
                    shape = RufoxShapes.Card,
                    icon = Icons.Rounded.Schedule,
                    hapticsEnabled = hapticsEnabled
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(items, key = { idx, s -> "${s.tab.id}_${s.closedAtMillis}_$idx" }) { idx, snap ->
                        val host = RufoxUrlResolver.extractHost(snap.tab.url).ifBlank { snap.tab.url }
                        val timeStr = timeFormatter.format(Date(snap.closedAtMillis))
                        val groupLabel = snap.group?.title
                        val sub = if (!groupLabel.isNullOrBlank()) {
                            "$host · $groupLabel · $timeStr"
                        } else {
                            "$host · $timeStr"
                        }
                        RufoxSegmentedRow(
                            title = snap.tab.title.ifBlank { host },
                            subtitle = sub,
                            shape = RufoxShapes.segmented(idx, items.size),
                            leadingContent = {
                                RufoxFaviconIcon(
                                    url = snap.tab.url,
                                    fallbackText = host.take(2),
                                    fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    size = 24.dp,
                                    cornerRadius = 7.dp
                                )
                            },
                            iconBackground = Color.Transparent,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onRestore(snap) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun RufoxUndoClosedTabBanner(
    action: UndoTabAction?,
    hapticsEnabled: Boolean,
    timeoutMillis: Int = 3500,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val actionKey = action?.id
    var cachedAction by remember { mutableStateOf<UndoTabAction?>(null) }
    if (action != null) {
        cachedAction = action
    }
    val countdownProgress = remember { Animatable(1f) }

    LaunchedEffect(actionKey, action?.expiresAtMillis) {
        if (action != null) {
            val remainingMs = (action.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            val totalMs = timeoutMillis.coerceAtLeast(1).toFloat()
            val startFraction = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)
            countdownProgress.snapTo(startFraction)
            if (remainingMs > 0L) {
                countdownProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = remainingMs.toInt(), easing = LinearEasing)
                )
            }
        }
    }

    val displayed = action ?: cachedAction
    RufoxFloatingToastCapsule(
        visible = action != null,
        contentKey = actionKey,
        hapticsEnabled = hapticsEnabled,
        onDismiss = onDismiss,
        modifier = modifier
    ) {
        val current = displayed ?: return@RufoxFloatingToastCapsule
        val ringTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        val ringProgressColor = MaterialTheme.colorScheme.primary
        AnimatedContent(
            targetState = current.bannerTitle,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            },
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            label = "undoBannerTitle"
        ) { titleText ->
            Text(
                text = titleText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(ext.primarySoft)
                .clickable {
                    RufoxHaptics.confirm(view, hapticsEnabled)
                    onUndo()
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 2.2.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                drawArc(
                    color = ringTrackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringProgressColor,
                    startAngle = -90f,
                    sweepAngle = 360f * countdownProgress.value.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
            Icon(
                imageVector = Icons.Rounded.Undo,
                contentDescription = "Отменить",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
