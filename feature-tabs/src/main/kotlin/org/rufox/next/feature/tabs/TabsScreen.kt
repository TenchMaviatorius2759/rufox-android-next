package org.rufox.next.feature.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewAgenda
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.TabsViewMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun TabsScreen(
    tabs: List<RufoxTab>,
    groups: List<RufoxTabGroup>,
    containers: List<RufoxContainer>,
    activeTabId: String?,
    activePage: TabsPage,
    viewMode: TabsViewMode,
    hapticsEnabled: Boolean,
    onSelectPage: (TabsPage) -> Unit,
    onToggleViewMode: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: (isPrivate: Boolean, contextId: String?) -> Unit,
    onCreateGroup: () -> Unit,
    onCreateGroupForTab: (String) -> Unit,
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onReorderTab: (draggedTabId: String, targetTabId: String, insertAfter: Boolean) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onCopyTabUrl: (String) -> Unit = {},
    onShareTabUrl: (String) -> Unit = {}
) {
    val view = LocalView.current
    var expandedMenuGroupId by remember { mutableStateOf<String?>(null) }
    var renamingGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var managingTab by remember { mutableStateOf<RufoxTab?>(null) }
    var showContainerPicker by remember { mutableStateOf(false) }
    var showModePicker by remember { mutableStateOf(false) }

    val normalTabs = remember(tabs) { tabs.filter { !it.isPrivate && it.contextId == null } }
    val incognitoTabs = remember(tabs) { tabs.filter { it.isPrivate } }
    val containerTabs = remember(tabs) { tabs.filter { !it.isPrivate && it.contextId != null } }

    val pageTabs = when (activePage) {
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        AnimatedContent(
            targetState = activePage to viewMode,
            transitionSpec = {
                val (prevPage, _) = initialState
                val (nextPage, _) = targetState
                if (prevPage != nextPage) {
                    RufoxMotion.sharedAxisX(forward = nextPage.ordinal > prevPage.ordinal)
                } else {
                    RufoxMotion.fadeThrough()
                }
            },
            modifier = Modifier.weight(1f),
            label = "rufoxTabsPageTransition"
        ) { (page, mode) ->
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
            TabsCollectionList(
                pageTabs = currentTabs,
                pageGroups = currentGroups,
                containers = containers,
                activeTabId = activeTabId,
                viewMode = mode,
                expandedMenuGroupId = expandedMenuGroupId,
                hapticsEnabled = hapticsEnabled,
                onSelectTab = onSelectTab,
                onOpenTabMenu = { managingTab = it },
                onCloseTab = onCloseTab,
                onReorderTab = onReorderTab,
                onMoveTabToGroup = onMoveTabToGroup,
                onToggleGroupCollapse = onToggleGroupCollapse,
                onToggleGroupMenu = { gid ->
                    expandedMenuGroupId = if (expandedMenuGroupId == gid) null else gid
                },
                onRequestRenameGroup = { g ->
                    expandedMenuGroupId = null
                    renamingGroup = g
                },
                onUngroup = { gid ->
                    expandedMenuGroupId = null
                    onUngroup(gid)
                },
                onDeleteGroup = { gid ->
                    expandedMenuGroupId = null
                    onDeleteGroup(gid)
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RufoxCircleButton(
                    icon = if (viewMode == TabsViewMode.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                    contentDescription = "Переключить вид",
                    hapticsEnabled = hapticsEnabled,
                    onClick = onToggleViewMode
                )
                RufoxCircleButton(
                    icon = Icons.Rounded.CreateNewFolder,
                    contentDescription = "Создать группу",
                    hapticsEnabled = hapticsEnabled,
                    onClick = onCreateGroup
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .combinedClickable(
                            onClick = {
                                RufoxHaptics.confirm(view, hapticsEnabled)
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
                            onLongClick = {
                                RufoxHaptics.longPress(view, hapticsEnabled)
                                showModePicker = true
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Новая вкладка",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                PageSwitcherPill(
                    selected = activePage == TabsPage.NORMAL,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onSelectPage(TabsPage.NORMAL)
                    },
                    modifier = Modifier.weight(1f)
                ) { fg ->
                    RufoxTabCountIcon(count = normalTabs.size, tint = fg, size = 21.dp)
                }
                PageSwitcherPill(
                    selected = activePage == TabsPage.INCOGNITO,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onSelectPage(TabsPage.INCOGNITO)
                    },
                    modifier = Modifier.weight(1f)
                ) { fg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = RufoxIcons.IncognitoMask,
                            contentDescription = "Инкогнито",
                            tint = fg,
                            modifier = Modifier.size(22.dp)
                        )
                        if (incognitoTabs.isNotEmpty()) {
                            Text(
                                text = incognitoTabs.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = fg
                            )
                        }
                    }
                }
                PageSwitcherPill(
                    selected = activePage == TabsPage.CONTAINERS,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onSelectPage(TabsPage.CONTAINERS)
                    },
                    modifier = Modifier.weight(1f)
                ) { fg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = RufoxIcons.Container,
                            contentDescription = "Контейнеры",
                            tint = fg,
                            modifier = Modifier.size(21.dp)
                        )
                        if (containerTabs.isNotEmpty()) {
                            Text(
                                text = containerTabs.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = fg
                            )
                        }
                    }
                }
            }
        }
    }

    if (showContainerPicker || showModePicker) {
        TabNewModePickerSheet(
            containersOnly = showContainerPicker && !showModePicker,
            normalTabCount = normalTabs.size,
            tabs = tabs,
            containers = containers,
            hapticsEnabled = hapticsEnabled,
            onDismiss = {
                showContainerPicker = false
                showModePicker = false
            },
            onSelectMode = { isPriv, ctxId ->
                showContainerPicker = false
                showModePicker = false
                onCreateTab(isPriv, ctxId)
            }
        )
    }

    TabManagementDialogs(
        renamingGroup = renamingGroup,
        managingTab = managingTab,
        availableGroups = pageGroups,
        hapticsEnabled = hapticsEnabled,
        onDismissRename = { renamingGroup = null },
        onConfirmRename = { id, title ->
            onRenameGroup(id, title)
            renamingGroup = null
        },
        onDismissTab = { managingTab = null },
        onCreateGroupForTab = { tid ->
            onCreateGroupForTab(tid)
            managingTab = null
        },
        onMoveTabToGroup = { tid, gid ->
            onMoveTabToGroup(tid, gid)
            managingTab = null
        },
        onCopyTabUrl = { url ->
            onCopyTabUrl(url)
            managingTab = null
        },
        onShareTabUrl = { url ->
            onShareTabUrl(url)
            managingTab = null
        },
        onCloseTab = { tid ->
            onCloseTab(tid)
            managingTab = null
        }
    )
}

@Composable
fun SideTabDrawerOverlay(
    visible: Boolean,
    tabs: List<RufoxTab>,
    groups: List<RufoxTabGroup>,
    containers: List<RufoxContainer>,
    activeTabId: String?,
    viewMode: TabsViewMode,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleViewMode: () -> Unit,
    onCreateTab: (isPrivate: Boolean, contextId: String?) -> Unit,
    onCreateGroup: (isPrivate: Boolean, contextId: String?) -> Unit,
    onCreateGroupForTab: (String) -> Unit,
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onReorderTab: (draggedTabId: String, targetTabId: String, insertAfter: Boolean) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onCopyTabUrl: (String) -> Unit = {},
    onShareTabUrl: (String) -> Unit = {}
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var drawerPage by remember { mutableStateOf(TabsPage.NORMAL) }
    var expandedMenuGroupId by remember { mutableStateOf<String?>(null) }
    var renamingGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var managingTab by remember { mutableStateOf<RufoxTab?>(null) }
    var showContainerPicker by remember { mutableStateOf(false) }
    var showModePicker by remember { mutableStateOf(false) }

    LaunchedEffect(visible, activeTabId) {
        if (visible) {
            val current = tabs.firstOrNull { it.id == activeTabId }
            drawerPage = when {
                current?.isPrivate == true -> TabsPage.INCOGNITO
                current?.contextId != null -> TabsPage.CONTAINERS
                else -> TabsPage.NORMAL
            }
        }
    }

    val pageTabs = remember(tabs, drawerPage) {
        when (drawerPage) {
            TabsPage.NORMAL -> tabs.filter { !it.isPrivate && it.contextId == null }
            TabsPage.INCOGNITO -> tabs.filter { it.isPrivate }
            TabsPage.CONTAINERS -> tabs.filter { !it.isPrivate && it.contextId != null }
        }
    }
    val pageGroups = remember(groups, drawerPage) {
        groups.filter { group ->
            when (drawerPage) {
                TabsPage.NORMAL -> !group.isPrivate && group.contextId == null
                TabsPage.INCOGNITO -> group.isPrivate
                TabsPage.CONTAINERS -> !group.isPrivate && group.contextId != null
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(RufoxMotion.effectsSpec(180)),
            exit = fadeOut(RufoxMotion.effectsSpec(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(RufoxMotion.spatialSpec()) { -it },
            exit = slideOutHorizontally(RufoxMotion.effectsSpec(180)) { -it }
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.84f)
            ) {
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                    TabsCollectionList(
                        pageTabs = pageTabs,
                        pageGroups = pageGroups,
                        containers = containers,
                        activeTabId = activeTabId,
                        viewMode = viewMode,
                        expandedMenuGroupId = expandedMenuGroupId,
                        hapticsEnabled = hapticsEnabled,
                        onSelectTab = { id ->
                            onSelectTab(id)
                            onDismiss()
                        },
                        onOpenTabMenu = { managingTab = it },
                        onCloseTab = onCloseTab,
                        onReorderTab = onReorderTab,
                        onMoveTabToGroup = onMoveTabToGroup,
                        onToggleGroupCollapse = onToggleGroupCollapse,
                        onToggleGroupMenu = { gid ->
                            expandedMenuGroupId = if (expandedMenuGroupId == gid) null else gid
                        },
                        onRequestRenameGroup = { g ->
                            expandedMenuGroupId = null
                            renamingGroup = g
                        },
                        onUngroup = { gid ->
                            expandedMenuGroupId = null
                            onUngroup(gid)
                        },
                        onDeleteGroup = { gid ->
                            expandedMenuGroupId = null
                            onDeleteGroup(gid)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RufoxCircleButton(
                                    icon = if (viewMode == TabsViewMode.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                                    contentDescription = "Вид",
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = onToggleViewMode
                                )
                                RufoxCircleButton(
                                    icon = Icons.Rounded.CreateNewFolder,
                                    contentDescription = "Группа",
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        val isPriv = drawerPage == TabsPage.INCOGNITO
                                        val ctx = if (drawerPage == TabsPage.CONTAINERS) pageTabs.firstOrNull()?.contextId else null
                                        onCreateGroup(isPriv, ctx)
                                    }
                                )
                                Spacer(Modifier.weight(1f))
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .combinedClickable(
                                            onClick = {
                                                RufoxHaptics.confirm(view, hapticsEnabled)
                                                if (drawerPage == TabsPage.CONTAINERS && containers.size > 1) {
                                                    showContainerPicker = true
                                                } else {
                                                    onDismiss()
                                                    onCreateTab(
                                                        drawerPage == TabsPage.INCOGNITO,
                                                        if (drawerPage == TabsPage.CONTAINERS) containers.firstOrNull()?.id else null
                                                    )
                                                }
                                            },
                                            onLongClick = {
                                                RufoxHaptics.longPress(view, hapticsEnabled)
                                                showModePicker = true
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Новая вкладка",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            val normalCount = remember(tabs) { tabs.count { !it.isPrivate && it.contextId == null } }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                PageSwitcherPill(
                                    selected = drawerPage == TabsPage.NORMAL,
                                    onClick = {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        drawerPage = TabsPage.NORMAL
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { fg ->
                                    RufoxTabCountIcon(count = normalCount, tint = fg, size = 19.dp)
                                }
                                PageSwitcherPill(
                                    selected = drawerPage == TabsPage.INCOGNITO,
                                    onClick = {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        drawerPage = TabsPage.INCOGNITO
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { fg ->
                                    Icon(
                                        imageVector = RufoxIcons.IncognitoMask,
                                        contentDescription = "Инкогнито",
                                        tint = fg,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                PageSwitcherPill(
                                    selected = drawerPage == TabsPage.CONTAINERS,
                                    onClick = {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        drawerPage = TabsPage.CONTAINERS
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { fg ->
                                    Icon(
                                        imageVector = RufoxIcons.Container,
                                        contentDescription = "Контейнеры",
                                        tint = fg,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showContainerPicker || showModePicker) {
        val drawerNormalCount = remember(tabs) { tabs.count { !it.isPrivate && it.contextId == null } }
        TabNewModePickerSheet(
            containersOnly = showContainerPicker && !showModePicker,
            normalTabCount = drawerNormalCount,
            tabs = tabs,
            containers = containers,
            hapticsEnabled = hapticsEnabled,
            onDismiss = {
                showContainerPicker = false
                showModePicker = false
            },
            onSelectMode = { isPriv, ctxId ->
                showContainerPicker = false
                showModePicker = false
                onDismiss()
                onCreateTab(isPriv, ctxId)
            }
        )
    }

    TabManagementDialogs(
        renamingGroup = renamingGroup,
        managingTab = managingTab,
        availableGroups = pageGroups,
        hapticsEnabled = hapticsEnabled,
        onDismissRename = { renamingGroup = null },
        onConfirmRename = { id, title ->
            onRenameGroup(id, title)
            renamingGroup = null
        },
        onDismissTab = { managingTab = null },
        onCreateGroupForTab = { tid ->
            onCreateGroupForTab(tid)
            managingTab = null
        },
        onMoveTabToGroup = { tid, gid ->
            onMoveTabToGroup(tid, gid)
            managingTab = null
        },
        onCopyTabUrl = { url ->
            onCopyTabUrl(url)
            managingTab = null
        },
        onShareTabUrl = { url ->
            onShareTabUrl(url)
            managingTab = null
        },
        onCloseTab = { tid ->
            onCloseTab(tid)
            managingTab = null
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabNewModePickerSheet(
    containersOnly: Boolean,
    normalTabCount: Int,
    tabs: List<RufoxTab>,
    containers: List<RufoxContainer>,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onSelectMode: (isPrivate: Boolean, contextId: String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (containersOnly) "Открыть в контейнере" else "Новая вкладка",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            if (!containersOnly) {
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Обычная вкладка",
                        subtitle = "Стандартный профиль браузера",
                        shape = RufoxShapes.segmented(0, 2),
                        hapticsEnabled = hapticsEnabled,
                        leadingContent = {
                            RufoxTabCountIcon(
                                count = normalTabCount,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 19.dp
                            )
                        },
                        onClick = { onSelectMode(false, null) }
                    )
                    RufoxSegmentedRow(
                        title = "Инкогнито",
                        subtitle = "Без истории и сохранения cookie",
                        shape = RufoxShapes.segmented(1, 2),
                        icon = RufoxIcons.IncognitoMask,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onSelectMode(true, null) }
                    )
                }
            }
            if (containers.isNotEmpty()) {
                RufoxSegmentedGroup {
                    containers.forEachIndexed { idx, container ->
                        val c = Color(container.colorArgb)
                        val count = tabs.count { !it.isPrivate && it.contextId == container.id }
                        RufoxSegmentedRow(
                            title = container.name,
                            subtitle = if (count > 0) "Открыто вкладок: $count" else null,
                            shape = RufoxShapes.segmented(idx, containers.size),
                            icon = RufoxIcons.containerIcon(container.iconKey),
                            iconTint = c,
                            iconBackground = c.copy(alpha = 0.16f),
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onSelectMode(false, container.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabManagementDialogs(
    renamingGroup: RufoxTabGroup?,
    managingTab: RufoxTab?,
    availableGroups: List<RufoxTabGroup>,
    hapticsEnabled: Boolean,
    onDismissRename: () -> Unit,
    onConfirmRename: (String, String) -> Unit,
    onDismissTab: () -> Unit,
    onCreateGroupForTab: (String) -> Unit,
    onMoveTabToGroup: (String, String?) -> Unit,
    onCopyTabUrl: (String) -> Unit,
    onShareTabUrl: (String) -> Unit,
    onCloseTab: (String) -> Unit
) {
    val ext = LocalRufoxColors.current
    renamingGroup?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = onDismissRename,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Переименовать группу", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false, onClick = onDismissRename) },
            confirmButton = { RufoxPillButton(text = "Сохранить") { onConfirmRename(target.id, text) } }
        )
    }

    managingTab?.let { tab ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val otherGroups = availableGroups.filter { it.id != tab.groupId }
        val host = RufoxUrlResolver.extractHost(tab.url).ifEmpty { tab.url }
        val groupActions = buildList<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>> {
            if (tab.groupId == null) {
                add(Triple("Создать новую группу", Icons.Rounded.CreateNewFolder) { onCreateGroupForTab(tab.id) })
            } else {
                add(Triple("Убрать из группы", Icons.Rounded.FolderOff) { onMoveTabToGroup(tab.id, null) })
            }
            otherGroups.forEach { grp ->
                add(Triple("В группу «${grp.title}»", Icons.Rounded.Folder) { onMoveTabToGroup(tab.id, grp.id) })
            }
        }
        ModalBottomSheet(
            onDismissRequest = onDismissTab,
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RufoxFaviconIcon(
                        url = tab.url,
                        fallbackText = tab.title.take(2),
                        fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        size = 30.dp,
                        cornerRadius = 8.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
                if (groupActions.isNotEmpty()) {
                    RufoxSegmentedGroup {
                        groupActions.forEachIndexed { idx, (label, icon, fn) ->
                            RufoxSegmentedRow(
                                title = label,
                                icon = icon,
                                shape = RufoxShapes.segmented(idx, groupActions.size),
                                hapticsEnabled = hapticsEnabled,
                                onClick = fn
                            )
                        }
                    }
                }
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Копировать ссылку",
                        icon = Icons.Rounded.ContentCopy,
                        shape = RufoxShapes.segmented(0, 3),
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onCopyTabUrl(tab.url) }
                    )
                    RufoxSegmentedRow(
                        title = "Поделиться",
                        icon = Icons.Rounded.Share,
                        shape = RufoxShapes.segmented(1, 3),
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onShareTabUrl(tab.url) }
                    )
                    RufoxSegmentedRow(
                        title = "Закрыть вкладку",
                        icon = Icons.Rounded.DeleteOutline,
                        iconTint = MaterialTheme.colorScheme.error,
                        iconBackground = ext.dangerSoft,
                        shape = RufoxShapes.segmented(2, 3),
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onCloseTab(tab.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabsCollectionList(
    pageTabs: List<RufoxTab>,
    pageGroups: List<RufoxTabGroup>,
    containers: List<RufoxContainer>,
    activeTabId: String?,
    viewMode: TabsViewMode,
    expandedMenuGroupId: String?,
    hapticsEnabled: Boolean,
    onSelectTab: (String) -> Unit,
    onOpenTabMenu: (RufoxTab) -> Unit,
    onCloseTab: (String) -> Unit,
    onReorderTab: (draggedTabId: String, targetTabId: String, insertAfter: Boolean) -> Unit,
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onToggleGroupMenu: (String) -> Unit,
    onRequestRenameGroup: (RufoxTabGroup) -> Unit,
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val dragThresholdPx = with(density) { 12.dp.toPx() }
    val ungrouped = remember(pageTabs) { pageTabs.filter { it.groupId == null } }

    var closingTabIds by remember { mutableStateOf(setOf<String>()) }
    fun requestCloseTabAnimated(tabId: String) {
        if (tabId in closingTabIds) return
        closingTabIds = closingTabIds + tabId
        scope.launch {
            delay(210L)
            onCloseTab(tabId)
            closingTabIds = closingTabIds - tabId
        }
    }

    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggedTabId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragMovedFar by remember { mutableStateOf(false) }
    var hoverGroupId by remember { mutableStateOf<String?>(null) }
    var hoverTabInsert by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    fun updateTabHover(sourceTabId: String, centerY: Float) {
        var matchedGroup: String? = null
        var matchedTab: Pair<String, Boolean>? = null
        for ((key, rect) in itemBounds) {
            if (key.startsWith("grphead_") && centerY in rect.top..rect.bottom) {
                matchedGroup = key.removePrefix("grphead_")
                break
            }
        }
        if (matchedGroup == null) {
            for ((key, rect) in itemBounds) {
                if (key.startsWith("tab_")) {
                    val tid = key.removePrefix("tab_")
                    if (tid != sourceTabId && centerY in rect.top..rect.bottom) {
                        matchedTab = tid to (centerY >= rect.center.y)
                        break
                    }
                }
            }
        }
        hoverGroupId = matchedGroup
        hoverTabInsert = matchedTab
    }

    fun clearDrag() {
        draggedTabId = null
        dragOffsetY = 0f
        dragMovedFar = false
        hoverGroupId = null
        hoverTabInsert = null
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)
    ) {
        items(pageGroups, key = { "grp_${it.id}" }) { group ->
            val groupTabs = pageTabs.filter { it.groupId == group.id }
            if (groupTabs.isNotEmpty()) {
                val isGroupDropTarget = hoverGroupId == group.id
                TabGroupBlock(
                    group = group,
                    tabs = groupTabs,
                    activeTabId = activeTabId,
                    viewMode = viewMode,
                    menuOpen = expandedMenuGroupId == group.id,
                    highlighted = isGroupDropTarget,
                    draggedTabId = draggedTabId,
                    dragOffsetY = dragOffsetY,
                    hoverTabInsert = hoverTabInsert,
                    closingTabIds = closingTabIds,
                    hapticsEnabled = hapticsEnabled,
                    onHeaderPositioned = { rect -> itemBounds["grphead_${group.id}"] = rect },
                    onTabPositioned = { tid, rect ->
                        if (draggedTabId != tid) itemBounds["tab_$tid"] = rect
                    },
                    onTabDragStart = { tid ->
                        RufoxHaptics.longPress(view, hapticsEnabled)
                        draggedTabId = tid
                        dragOffsetY = 0f
                        dragMovedFar = false
                    },
                    onTabDrag = { tid, dy ->
                        dragOffsetY += dy
                        if (!dragMovedFar && abs(dragOffsetY) >= dragThresholdPx) {
                            dragMovedFar = true
                        }
                        val origin = itemBounds["tab_$tid"]
                        if (dragMovedFar && origin != null) {
                            updateTabHover(tid, origin.center.y + dragOffsetY)
                        }
                    },
                    onTabDragEnd = { tab, finished ->
                        val moved = dragMovedFar
                        val grpTarget = hoverGroupId
                        val tabTarget = hoverTabInsert
                        clearDrag()
                        if (!finished) {
                            return@TabGroupBlock
                        }
                        if (!moved) {
                            onOpenTabMenu(tab)
                        } else if (grpTarget != null) {
                            RufoxHaptics.confirm(view, hapticsEnabled)
                            onMoveTabToGroup(tab.id, grpTarget)
                        } else if (tabTarget != null) {
                            RufoxHaptics.confirm(view, hapticsEnabled)
                            onReorderTab(tab.id, tabTarget.first, tabTarget.second)
                        }
                    },
                    onOpenTabMenu = onOpenTabMenu,
                    onSelectTab = onSelectTab,
                    onCloseTab = { requestCloseTabAnimated(it) },
                    onToggleCollapse = { onToggleGroupCollapse(group.id) },
                    onToggleMenu = { onToggleGroupMenu(group.id) },
                    onRename = { onRequestRenameGroup(group) },
                    onUngroup = { onUngroup(group.id) },
                    onDelete = { onDeleteGroup(group.id) }
                )
            }
        }

        if (viewMode == TabsViewMode.LIST) {
            items(ungrouped, key = { "tab_${it.id}" }) { tab ->
                val containerBadge = containers.firstOrNull { it.id == tab.contextId }?.name
                val isDragged = draggedTabId == tab.id
                val insertTarget = hoverTabInsert?.takeIf { it.first == tab.id }
                Box(
                    modifier = Modifier
                        .animateItem()
                        .zIndex(if (isDragged) 10f else 0f)
                        .onGloballyPositioned { coords ->
                            if (!isDragged) itemBounds["tab_${tab.id}"] = coords.boundsInRoot()
                        }
                        .graphicsLayer {
                            if (isDragged) {
                                translationY = dragOffsetY
                                scaleX = 1.03f
                                scaleY = 1.03f
                                alpha = 0.94f
                            }
                        }
                        .pointerInput(tab.id, pageTabs, pageGroups, hapticsEnabled) {
                            detectTabRowTapOrDrag(
                                touchSlop = touchSlop,
                                onTap = {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    onSelectTab(tab.id)
                                },
                                onLongPressStart = {
                                    RufoxHaptics.longPress(view, hapticsEnabled)
                                    draggedTabId = tab.id
                                    dragOffsetY = 0f
                                    dragMovedFar = false
                                },
                                onDragDeltaY = { dy ->
                                    dragOffsetY += dy
                                    if (!dragMovedFar && abs(dragOffsetY) >= dragThresholdPx) {
                                        dragMovedFar = true
                                    }
                                    val origin = itemBounds["tab_${tab.id}"]
                                    if (dragMovedFar && origin != null) {
                                        updateTabHover(tab.id, origin.center.y + dragOffsetY)
                                    }
                                },
                                onLongPressEnd = { finished ->
                                    val moved = dragMovedFar
                                    val grpTarget = hoverGroupId
                                    val tabTarget = hoverTabInsert
                                    clearDrag()
                                    if (!finished) return@detectTabRowTapOrDrag
                                    if (!moved) {
                                        onOpenTabMenu(tab)
                                    } else if (grpTarget != null) {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        onMoveTabToGroup(tab.id, grpTarget)
                                    } else if (tabTarget != null) {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        onReorderTab(tab.id, tabTarget.first, tabTarget.second)
                                    }
                                }
                            )
                        }
                ) {
                    Column {
                        if (insertTarget != null && !insertTarget.second) {
                            InsertIndicatorBar()
                        }
                        AnimatedVisibility(
                            visible = tab.id !in closingTabIds,
                            exit = RufoxMotion.tabCollapseExit()
                        ) {
                            TabRowItem(
                                tab = tab,
                                active = tab.id == activeTabId,
                                containerLabel = containerBadge,
                                shape = RoundedCornerShape(14.dp),
                                hapticsEnabled = hapticsEnabled,
                                onClose = { requestCloseTabAnimated(tab.id) }
                            )
                        }
                        if (insertTarget != null && insertTarget.second) {
                            InsertIndicatorBar()
                        }
                    }
                }
            }
        } else {
            val gridRows = ungrouped.chunked(2)
            items(gridRows, key = { pair -> "grid_${pair.joinToString("_") { it.id }}" }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { tab ->
                        Box(modifier = Modifier.weight(1f)) {
                            AnimatedVisibility(
                                visible = tab.id !in closingTabIds,
                                exit = RufoxMotion.tabCollapseExit()
                            ) {
                                TabGridCard(
                                    tab = tab,
                                    active = tab.id == activeTabId,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = { onSelectTab(tab.id) },
                                    onLongClick = { onOpenTabMenu(tab) },
                                    onClose = { requestCloseTabAnimated(tab.id) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private suspend fun PointerInputScope.detectTabRowTapOrDrag(
    touchSlop: Float,
    onTap: () -> Unit,
    onLongPressStart: () -> Unit,
    onDragDeltaY: (Float) -> Unit,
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
                val dy = change.positionChange().y
                change.consume()
                onDragDeltaY(dy)
            }
        } finally {
            onLongPressEnd(completed)
        }
    }
}

@Composable
private fun InsertIndicatorBar() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp, horizontal = 8.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
    )
}

@Composable
private fun TabGroupBlock(
    group: RufoxTabGroup,
    tabs: List<RufoxTab>,
    activeTabId: String?,
    viewMode: TabsViewMode,
    menuOpen: Boolean,
    highlighted: Boolean,
    draggedTabId: String?,
    dragOffsetY: Float,
    hoverTabInsert: Pair<String, Boolean>?,
    closingTabIds: Set<String>,
    hapticsEnabled: Boolean,
    onHeaderPositioned: (Rect) -> Unit,
    onTabPositioned: (String, Rect) -> Unit,
    onTabDragStart: (String) -> Unit,
    onTabDrag: (String, Float) -> Unit,
    onTabDragEnd: (RufoxTab, Boolean) -> Unit,
    onOpenTabMenu: (RufoxTab) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleCollapse: () -> Unit,
    onToggleMenu: () -> Unit,
    onRename: () -> Unit,
    onUngroup: () -> Unit,
    onDelete: () -> Unit
) {
    val borderMod = if (highlighted) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .then(borderMod)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { onHeaderPositioned(it.boundsInRoot()) }
                .clickable(onClick = onToggleCollapse)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(group.colorArgb))
                )
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tabs.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val chevronAngle by animateFloatAsState(
                targetValue = if (group.isCollapsed) -90f else 0f,
                animationSpec = RufoxMotion.spatialSpec(),
                label = "groupChevronAngle"
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronAngle }
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Действия группы",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = menuOpen,
            enter = expandVertically(RufoxMotion.spatialSpec()) + fadeIn(RufoxMotion.effectsSpec(140)),
            exit = shrinkVertically(RufoxMotion.effectsSpec(150)) + fadeOut(RufoxMotion.effectsSpec(110))
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RufoxPillButton(text = "Имя", primary = false, hapticsEnabled = hapticsEnabled, onClick = onRename)
                RufoxPillButton(text = "Расформировать", primary = false, hapticsEnabled = hapticsEnabled, onClick = onUngroup)
                RufoxPillButton(text = "Удалить", primary = false, danger = true, hapticsEnabled = hapticsEnabled, onClick = onDelete)
            }
        }

        AnimatedVisibility(
            visible = !group.isCollapsed,
            enter = expandVertically(RufoxMotion.spatialSpec()) + fadeIn(RufoxMotion.effectsSpec(150)),
            exit = shrinkVertically(RufoxMotion.effectsSpec(160)) + fadeOut(RufoxMotion.effectsSpec(120))
        ) {
            val groupView = LocalView.current
            val groupTouchSlop = LocalViewConfiguration.current.touchSlop
            if (viewMode == TabsViewMode.LIST) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    tabs.forEachIndexed { idx, tab ->
                        val isDragged = draggedTabId == tab.id
                        val insertTarget = hoverTabInsert?.takeIf { it.first == tab.id }
                        Box(
                            modifier = Modifier
                                .zIndex(if (isDragged) 10f else 0f)
                                .onGloballyPositioned { onTabPositioned(tab.id, it.boundsInRoot()) }
                                .graphicsLayer {
                                    if (isDragged) {
                                        translationY = dragOffsetY
                                        scaleX = 1.03f
                                        scaleY = 1.03f
                                        alpha = 0.94f
                                    }
                                }
                                .pointerInput(tab.id, tabs, hapticsEnabled) {
                                    detectTabRowTapOrDrag(
                                        touchSlop = groupTouchSlop,
                                        onTap = {
                                            RufoxHaptics.tap(groupView, hapticsEnabled)
                                            onSelectTab(tab.id)
                                        },
                                        onLongPressStart = { onTabDragStart(tab.id) },
                                        onDragDeltaY = { dy -> onTabDrag(tab.id, dy) },
                                        onLongPressEnd = { finished -> onTabDragEnd(tab, finished) }
                                    )
                                }
                        ) {
                            Column {
                                if (insertTarget != null && !insertTarget.second) {
                                    InsertIndicatorBar()
                                }
                                AnimatedVisibility(
                                    visible = tab.id !in closingTabIds,
                                    exit = RufoxMotion.tabCollapseExit()
                                ) {
                                    TabRowItem(
                                        tab = tab,
                                        active = tab.id == activeTabId,
                                        containerLabel = null,
                                        shape = RufoxShapes.segmented(idx, tabs.size),
                                        hapticsEnabled = hapticsEnabled,
                                        onClose = { onCloseTab(tab.id) }
                                    )
                                }
                                if (insertTarget != null && insertTarget.second) {
                                    InsertIndicatorBar()
                                }
                            }
                        }
                    }
                }
            } else {
                val rows = tabs.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { tab ->
                                Box(modifier = Modifier.weight(1f)) {
                                    AnimatedVisibility(
                                        visible = tab.id !in closingTabIds,
                                        exit = RufoxMotion.tabCollapseExit()
                                    ) {
                                        TabGridCard(
                                            tab = tab,
                                            active = tab.id == activeTabId,
                                            hapticsEnabled = hapticsEnabled,
                                            onClick = { onSelectTab(tab.id) },
                                            onLongClick = { onOpenTabMenu(tab) },
                                            onClose = { onCloseTab(tab.id) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabRowItem(
    tab: RufoxTab,
    active: Boolean,
    containerLabel: String?,
    shape: Shape,
    hapticsEnabled: Boolean,
    onClose: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val host = RufoxUrlResolver.extractHost(tab.url).ifEmpty { tab.url }
    val desktopTag = if (tab.isDesktopMode) " · ПК" else ""
    val ctxTag = if (!containerLabel.isNullOrBlank()) " · $containerLabel" else ""

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RufoxFaviconIcon(
            url = tab.url,
            fallbackText = tab.title.take(2),
            fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            size = 28.dp,
            cornerRadius = 8.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$host$desktopTag$ctxTag",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onClose()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Закрыть вкладку",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TabGridCard(
    tab: RufoxTab,
    active: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val host = RufoxUrlResolver.extractHost(tab.url).ifEmpty { tab.url }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
            .combinedClickable(
                onClick = {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onClick()
                },
                onLongClick = {
                    RufoxHaptics.longPress(view, hapticsEnabled)
                    onLongClick()
                }
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tab.title,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Закрыть",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .clickable(onClick = onClose)
            )
        }
        Text(
            text = host,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PageSwitcherPill(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (tint: Color) -> Unit
) {
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content(fg)
    }
}
