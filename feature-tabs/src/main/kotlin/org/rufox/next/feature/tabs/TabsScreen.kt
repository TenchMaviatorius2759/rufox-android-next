package org.rufox.next.feature.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.TabsViewMode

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
    onCreateTab: () -> Unit,
    onCreateGroup: () -> Unit,
    onCreateGroupForTab: (String) -> Unit,
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onMoveTabOrder: (tabId: String, delta: Int) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    val view = LocalView.current
    var expandedMenuGroupId by remember { mutableStateOf<String?>(null) }
    var renamingGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var managingTab by remember { mutableStateOf<RufoxTab?>(null) }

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
        TabsCollectionList(
            pageTabs = pageTabs,
            pageGroups = pageGroups,
            containers = containers,
            activeTabId = activeTabId,
            viewMode = viewMode,
            expandedMenuGroupId = expandedMenuGroupId,
            hapticsEnabled = hapticsEnabled,
            onSelectTab = onSelectTab,
            onLongClickTab = { managingTab = it },
            onCloseTab = onCloseTab,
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
                        .clickable {
                            RufoxHaptics.confirm(view, hapticsEnabled)
                            onCreateTab()
                        },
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
                    .height(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                PageSwitcherSegment(
                    icon = Icons.Rounded.Language,
                    count = normalTabs.size,
                    label = "Обычные",
                    selected = activePage == TabsPage.NORMAL,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onSelectPage(TabsPage.NORMAL)
                    },
                    modifier = Modifier.weight(1f)
                )
                PageSwitcherSegment(
                    icon = Icons.Rounded.Security,
                    count = incognitoTabs.size,
                    label = "Инкогнито",
                    selected = activePage == TabsPage.INCOGNITO,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onSelectPage(TabsPage.INCOGNITO)
                    },
                    modifier = Modifier.weight(1f)
                )
                PageSwitcherSegment(
                    icon = Icons.Rounded.GridView,
                    count = containerTabs.size,
                    label = "Контейнеры",
                    selected = activePage == TabsPage.CONTAINERS,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onSelectPage(TabsPage.CONTAINERS)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    TabManagementDialogs(
        renamingGroup = renamingGroup,
        managingTab = managingTab,
        availableGroups = pageGroups,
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
        onMoveTabOrder = { tid, delta ->
            onMoveTabOrder(tid, delta)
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
    onMoveTabOrder: (tabId: String, delta: Int) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    val ext = LocalRufoxColors.current
    var drawerPage by remember { mutableStateOf(TabsPage.NORMAL) }
    var expandedMenuGroupId by remember { mutableStateOf<String?>(null) }
    var renamingGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var managingTab by remember { mutableStateOf<RufoxTab?>(null) }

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
                        onLongClickTab = { managingTab = it },
                        onCloseTab = onCloseTab,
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
                                RufoxCircleButton(
                                    icon = Icons.Rounded.Add,
                                    contentDescription = "Новая вкладка",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        onDismiss()
                                        onCreateTab(
                                            drawerPage == TabsPage.INCOGNITO,
                                            if (drawerPage == TabsPage.CONTAINERS) containers.firstOrNull()?.id else null
                                        )
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                listOf(
                                    TabsPage.NORMAL to Icons.Rounded.Language,
                                    TabsPage.INCOGNITO to Icons.Rounded.Security,
                                    TabsPage.CONTAINERS to Icons.Rounded.GridView
                                ).forEach { (page, icon) ->
                                    val selected = drawerPage == page
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                            .clickable { drawerPage = page },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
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

    TabManagementDialogs(
        renamingGroup = renamingGroup,
        managingTab = managingTab,
        availableGroups = pageGroups,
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
        onMoveTabOrder = { tid, delta ->
            onMoveTabOrder(tid, delta)
            managingTab = null
        },
        onCloseTab = { tid ->
            onCloseTab(tid)
            managingTab = null
        }
    )
}

@Composable
private fun TabManagementDialogs(
    renamingGroup: RufoxTabGroup?,
    managingTab: RufoxTab?,
    availableGroups: List<RufoxTabGroup>,
    onDismissRename: () -> Unit,
    onConfirmRename: (String, String) -> Unit,
    onDismissTab: () -> Unit,
    onCreateGroupForTab: (String) -> Unit,
    onMoveTabToGroup: (String, String?) -> Unit,
    onMoveTabOrder: (String, Int) -> Unit,
    onCloseTab: (String) -> Unit
) {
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
        val otherGroups = availableGroups.filter { it.id != tab.groupId }
        val actions = buildList<Pair<String, () -> Unit>> {
            if (tab.groupId == null) {
                add("Создать новую группу" to { onCreateGroupForTab(tab.id) })
            } else {
                add("Убрать из группы" to { onMoveTabToGroup(tab.id, null) })
            }
            otherGroups.forEach { grp ->
                add("В группу «${grp.title}»" to { onMoveTabToGroup(tab.id, grp.id) })
            }
            add("Переместить выше" to { onMoveTabOrder(tab.id, -1) })
            add("Переместить ниже" to { onMoveTabOrder(tab.id, 1) })
            add("Закрыть вкладку" to { onCloseTab(tab.id) })
        }
        AlertDialog(
            onDismissRequest = onDismissTab,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    actions.forEachIndexed { idx, (label, fn) ->
                        RufoxSegmentedRow(
                            title = label,
                            shape = RufoxShapes.segmented(idx, actions.size),
                            onClick = fn
                        )
                    }
                }
            },
            confirmButton = { RufoxPillButton(text = "Готово", primary = false, onClick = onDismissTab) }
        )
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
    onLongClickTab: (RufoxTab) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onToggleGroupMenu: (String) -> Unit,
    onRequestRenameGroup: (RufoxTabGroup) -> Unit,
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ungrouped = remember(pageTabs) { pageTabs.filter { it.groupId == null } }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)
    ) {
        items(pageGroups, key = { "grp_${it.id}" }) { group ->
            val groupTabs = pageTabs.filter { it.groupId == group.id }
            if (groupTabs.isNotEmpty()) {
                TabGroupBlock(
                    group = group,
                    tabs = groupTabs,
                    activeTabId = activeTabId,
                    viewMode = viewMode,
                    menuOpen = expandedMenuGroupId == group.id,
                    hapticsEnabled = hapticsEnabled,
                    onSelectTab = onSelectTab,
                    onLongClickTab = onLongClickTab,
                    onCloseTab = onCloseTab,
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
                TabRowItem(
                    tab = tab,
                    active = tab.id == activeTabId,
                    containerLabel = containerBadge,
                    shape = RoundedCornerShape(14.dp),
                    hapticsEnabled = hapticsEnabled,
                    onClick = { onSelectTab(tab.id) },
                    onLongClick = { onLongClickTab(tab) },
                    onClose = { onCloseTab(tab.id) }
                )
            }
        } else {
            val gridRows = ungrouped.chunked(2)
            items(gridRows, key = { pair -> "grid_${pair.joinToString("_") { it.id }}" }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { tab ->
                        TabGridCard(
                            tab = tab,
                            active = tab.id == activeTabId,
                            onClick = { onSelectTab(tab.id) },
                            onLongClick = { onLongClickTab(tab) },
                            onClose = { onCloseTab(tab.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TabGroupBlock(
    group: RufoxTabGroup,
    tabs: List<RufoxTab>,
    activeTabId: String?,
    viewMode: TabsViewMode,
    menuOpen: Boolean,
    hapticsEnabled: Boolean,
    onSelectTab: (String) -> Unit,
    onLongClickTab: (RufoxTab) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleCollapse: () -> Unit,
    onToggleMenu: () -> Unit,
    onRename: () -> Unit,
    onUngroup: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = if (group.isCollapsed) -90f else 0f }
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

        if (menuOpen) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RufoxPillButton(text = "Имя", primary = false, hapticsEnabled = hapticsEnabled, onClick = onRename)
                RufoxPillButton(text = "Расформировать", primary = false, hapticsEnabled = hapticsEnabled, onClick = onUngroup)
                RufoxPillButton(text = "Удалить", primary = false, danger = true, hapticsEnabled = hapticsEnabled, onClick = onDelete)
            }
        }

        if (!group.isCollapsed) {
            if (viewMode == TabsViewMode.LIST) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    tabs.forEachIndexed { idx, tab ->
                        TabRowItem(
                            tab = tab,
                            active = tab.id == activeTabId,
                            containerLabel = null,
                            shape = RufoxShapes.segmented(idx, tabs.size),
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onSelectTab(tab.id) },
                            onLongClick = { onLongClickTab(tab) },
                            onClose = { onCloseTab(tab.id) }
                        )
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
                                TabGridCard(
                                    tab = tab,
                                    active = tab.id == activeTabId,
                                    onClick = { onSelectTab(tab.id) },
                                    onLongClick = { onLongClickTab(tab) },
                                    onClose = { onCloseTab(tab.id) },
                                    modifier = Modifier.weight(1f)
                                )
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabRowItem(
    tab: RufoxTab,
    active: Boolean,
    containerLabel: String?,
    shape: Shape,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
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
            .combinedClickable(
                onClick = {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onClick()
                },
                onLongClick = {
                    RufoxHaptics.confirm(view, hapticsEnabled)
                    onLongClick()
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tab.title.take(2).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabGridCard(
    tab: RufoxTab,
    active: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    val host = RufoxUrlResolver.extractHost(tab.url).ifEmpty { tab.url }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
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
private fun PageSwitcherSegment(
    icon: ImageVector,
    count: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
