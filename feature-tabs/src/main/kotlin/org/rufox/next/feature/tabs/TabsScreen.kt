package org.rufox.next.feature.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxTopTitle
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
    onToggleGroupCollapse: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onBackToBrowser: () -> Unit
) {
    val view = LocalView.current
    var expandedMenuGroupId by remember { mutableStateOf<String?>(null) }
    var renamingGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }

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

    val heading = when (activePage) {
        TabsPage.NORMAL -> "Обычные вкладки"
        TabsPage.INCOGNITO -> "Инкогнито"
        TabsPage.CONTAINERS -> "Контейнеры"
    }
    val subtitle = when (activePage) {
        TabsPage.NORMAL -> "${normalTabs.size} вкладок · без учёта контейнеров"
        TabsPage.INCOGNITO -> "${incognitoTabs.size} вкладок · группы только в памяти"
        TabsPage.CONTAINERS -> "${containerTabs.size} вкладок · строгая изоляция contextId"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(title = heading, subtitle = subtitle)

        TabsCollectionList(
            pageTabs = pageTabs,
            pageGroups = pageGroups,
            containers = containers,
            activeTabId = activeTabId,
            viewMode = viewMode,
            expandedMenuGroupId = expandedMenuGroupId,
            compactDrawer = false,
            hapticsEnabled = hapticsEnabled,
            onSelectTab = onSelectTab,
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RufoxPillButton(text = "← К сайту", primary = false, hapticsEnabled = hapticsEnabled, onClick = onBackToBrowser)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RufoxPillButton(
                        text = if (viewMode == TabsViewMode.LIST) "Вид: Список" else "Вид: Сетка",
                        primary = false,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onToggleViewMode
                    )
                    RufoxPillButton(
                        text = "+ Группа",
                        primary = false,
                        hapticsEnabled = hapticsEnabled,
                        onClick = onCreateGroup
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    PageSwitcherSegment(
                        icon = Icons.Rounded.Public,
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
        }
    }

    renamingGroup?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingGroup = null },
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
            dismissButton = {
                RufoxPillButton(text = "Отмена", primary = false) { renamingGroup = null }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    onRenameGroup(target.id, text)
                    renamingGroup = null
                }
            }
        )
    }
}

@Composable
fun SideTabDrawerOverlay(
    visible: Boolean,
    tabs: List<RufoxTab>,
    groups: List<RufoxTabGroup>,
    containers: List<RufoxContainer>,
    activeTabId: String?,
    isPrivate: Boolean,
    contextId: String?,
    viewMode: TabsViewMode,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenAllTabs: () -> Unit,
    onCreateTab: () -> Unit,
    onToggleGroupCollapse: (String) -> Unit
) {
    val ext = LocalRufoxColors.current
    val filteredTabs = remember(tabs, isPrivate, contextId) {
        tabs.filter { it.isPrivate == isPrivate && it.contextId == (if (isPrivate) null else contextId) }
    }
    val filteredGroups = remember(groups, isPrivate, contextId) {
        groups.filter { it.isPrivate == isPrivate && it.contextId == (if (isPrivate) null else contextId) }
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
                    .fillMaxWidth(0.82f)
                    .border(0.5.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = when {
                                isPrivate -> "Инкогнито"
                                contextId != null -> containers.firstOrNull { it.id == contextId }?.name ?: "Контейнер"
                                else -> "Обычные вкладки"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Боковая шторка · ${filteredTabs.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TabsCollectionList(
                        pageTabs = filteredTabs,
                        pageGroups = filteredGroups,
                        containers = containers,
                        activeTabId = activeTabId,
                        viewMode = viewMode,
                        expandedMenuGroupId = null,
                        compactDrawer = true,
                        hapticsEnabled = hapticsEnabled,
                        onSelectTab = { id ->
                            onSelectTab(id)
                            onDismiss()
                        },
                        onCloseTab = onCloseTab,
                        onToggleGroupCollapse = onToggleGroupCollapse,
                        onToggleGroupMenu = {},
                        onRequestRenameGroup = {},
                        onUngroup = {},
                        onDeleteGroup = {},
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RufoxPillButton(
                            text = if (viewMode == TabsViewMode.LIST) "Список" else "Сетка",
                            primary = false,
                            hapticsEnabled = hapticsEnabled,
                            onClick = onToggleViewMode
                        )
                        RufoxPillButton(
                            text = "Все",
                            primary = false,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                onDismiss()
                                onOpenAllTabs()
                            }
                        )
                        Spacer(Modifier.weight(1f))
                        RufoxPillButton(
                            text = "+ Новая",
                            primary = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                onDismiss()
                                onCreateTab()
                            }
                        )
                    }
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
    compactDrawer: Boolean,
    hapticsEnabled: Boolean,
    onSelectTab: (String) -> Unit,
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
        if (pageTabs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.Card)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Нет открытых вкладок",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(pageGroups, key = { "grp_${it.id}" }) { group ->
            val groupTabs = pageTabs.filter { it.groupId == group.id }
            if (groupTabs.isNotEmpty()) {
                TabGroupBlock(
                    group = group,
                    tabs = groupTabs,
                    activeTabId = activeTabId,
                    viewMode = viewMode,
                    menuOpen = !compactDrawer && expandedMenuGroupId == group.id,
                    compactDrawer = compactDrawer,
                    hapticsEnabled = hapticsEnabled,
                    onSelectTab = onSelectTab,
                    onCloseTab = onCloseTab,
                    onToggleCollapse = { onToggleGroupCollapse(group.id) },
                    onToggleMenu = { onToggleGroupMenu(group.id) },
                    onRename = { onRequestRenameGroup(group) },
                    onUngroup = { onUngroup(group.id) },
                    onDelete = { onDeleteGroup(group.id) }
                )
            }
        }

        items(ungrouped, key = { "tab_${it.id}" }) { tab ->
            val containerBadge = containers.firstOrNull { it.id == tab.contextId }?.name
            TabRowItem(
                tab = tab,
                active = tab.id == activeTabId,
                containerLabel = containerBadge,
                shape = RoundedCornerShape(14.dp),
                hapticsEnabled = hapticsEnabled,
                onClick = { onSelectTab(tab.id) },
                onClose = { onCloseTab(tab.id) }
            )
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
    compactDrawer: Boolean,
    hapticsEnabled: Boolean,
    onSelectTab: (String) -> Unit,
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
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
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
                if (!compactDrawer) {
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

@Composable
private fun TabRowItem(
    tab: RufoxTab,
    active: Boolean,
    containerLabel: String?,
    shape: androidx.compose.ui.graphics.Shape,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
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
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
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

@Composable
private fun TabGridCard(
    tab: RufoxTab,
    active: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    val host = RufoxUrlResolver.extractHost(tab.url).ifEmpty { tab.url }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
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
