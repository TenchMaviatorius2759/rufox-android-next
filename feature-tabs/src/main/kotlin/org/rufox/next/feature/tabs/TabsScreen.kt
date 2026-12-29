package org.rufox.next.feature.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxFloatingMenuOverlay
import org.rufox.next.core.design.RufoxFloatingMenuRow
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.model.ClosedTabSnapshot
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.TabsPage
import org.rufox.next.core.model.TabsViewMode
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
    hasUndoBanner: Boolean = false,
    onSelectPage: (TabsPage) -> Unit,
    onToggleViewMode: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: (isPrivate: Boolean, contextId: String?) -> Unit,
    onCreateTabInGroup: (groupId: String) -> Unit = {},
    onCreateGroup: () -> Unit,
    onCreateGroupForTab: (String) -> Unit,
    onCreateGroupFromTabs: (draggedTabId: String, targetTabId: String) -> Unit = { _, _ -> },
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onReorderTab: (draggedTabId: String, targetTabId: String, insertAfter: Boolean) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onRecolorGroup: (groupId: String, colorArgb: Long) -> Unit = { _, _ -> },
    onUngroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onCopyTabUrl: (String) -> Unit = {},
    onShareTabUrl: (String) -> Unit = {}
) {
    val view = LocalView.current
    var menuGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var renamingGroup by remember { mutableStateOf<RufoxTabGroup?>(null) }
    var managingTab by remember { mutableStateOf<RufoxTab?>(null) }
    var showContainerPicker by remember { mutableStateOf(false) }
    var showModePicker by remember { mutableStateOf(false) }

    val normalTabs = remember(tabs) { tabs.filter { !it.isPrivate && it.contextId == null } }
    val incognitoTabs = remember(tabs) { tabs.filter { it.isPrivate } }
    val containerTabs = remember(tabs) { tabs.filter { !it.isPrivate && it.contextId != null } }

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
        if (activePage != TabsPage.NORMAL) {
            renamingGroup = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    hapticsEnabled = hapticsEnabled,
                    hasUndoBanner = hasUndoBanner,
                    onSelectTab = onSelectTab,
                    onOpenTabMenu = { managingTab = it },
                    onCloseTab = onCloseTab,
                    onReorderTab = onReorderTab,
                    onMoveTabToGroup = onMoveTabToGroup,
                    onCreateGroupFromTabs = onCreateGroupFromTabs,
                    onCreateTabInGroup = onCreateTabInGroup,
                    onToggleGroupCollapse = onToggleGroupCollapse,
                    onOpenGroupMenu = { grp -> menuGroup = grp },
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

        val liveMenuGroup = menuGroup?.let { target -> groups.firstOrNull { it.id == target.id } }
        RufoxFloatingMenuOverlay(
            visible = liveMenuGroup != null,
            alignment = Alignment.Center,
            bottomPadding = 24.dp,
            onDismiss = { menuGroup = null }
        ) {
            if (liveMenuGroup != null) {
                Text(
                    text = liveMenuGroup.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RufoxDefaults.groupPalette.forEach { swatchArgb ->
                        val selected = liveMenuGroup.colorArgb == swatchArgb
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatchArgb))
                                .clickable {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    onRecolorGroup(liveMenuGroup.id, swatchArgb)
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
                RufoxFloatingMenuRow(
                    title = "Новая вкладка в группе",
                    icon = Icons.Rounded.Add,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        menuGroup = null
                        onCreateTabInGroup(liveMenuGroup.id)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Переименовать",
                    icon = Icons.Rounded.Edit,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        menuGroup = null
                        renamingGroup = liveMenuGroup
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Расформировать группу",
                    icon = Icons.Rounded.FolderOff,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        menuGroup = null
                        onUngroup(liveMenuGroup.id)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Удалить группу и вкладки",
                    icon = Icons.Rounded.DeleteOutline,
                    danger = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        menuGroup = null
                        onDeleteGroup(liveMenuGroup.id)
                    }
                )
            }
        }

        RufoxFloatingMenuOverlay(
            visible = showContainerPicker || showModePicker,
            alignment = Alignment.BottomEnd,
            bottomPadding = 136.dp,
            onDismiss = {
                showContainerPicker = false
                showModePicker = false
            }
        ) {
            val containersOnly = showContainerPicker && !showModePicker
            Text(
                text = if (containersOnly) "Открыть в контейнере" else "Новая вкладка",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            if (!containersOnly) {
                RufoxFloatingMenuRow(
                    title = "Обычная вкладка",
                    leadingContent = {
                        RufoxTabCountIcon(
                            count = normalTabs.size,
                            tint = MaterialTheme.colorScheme.primary,
                            size = 18.dp
                        )
                    },
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        showContainerPicker = false
                        showModePicker = false
                        onCreateTab(false, null)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Инкогнито",
                    icon = RufoxIcons.IncognitoMask,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        showContainerPicker = false
                        showModePicker = false
                        onCreateTab(true, null)
                    }
                )
            }
            containers.forEach { container ->
                val c = Color(container.colorArgb)
                val count = tabs.count { !it.isPrivate && it.contextId == container.id }
                RufoxFloatingMenuRow(
                    title = container.name,
                    subtitle = if (count > 0) "Открыто: $count" else null,
                    icon = RufoxIcons.containerIcon(container.iconKey),
                    iconTint = c,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        showContainerPicker = false
                        showModePicker = false
                        onCreateTab(false, container.id)
                    }
                )
            }
        }

        val currentManagingTab = managingTab
        RufoxFloatingMenuOverlay(
            visible = currentManagingTab != null,
            alignment = Alignment.Center,
            bottomPadding = 24.dp,
            onDismiss = { managingTab = null }
        ) {
            if (currentManagingTab != null) {
                val otherGroups = pageGroups.filter {
                    it.id != currentManagingTab.groupId &&
                        it.isPrivate == currentManagingTab.isPrivate &&
                        it.contextId == currentManagingTab.contextId
                }
                val host = RufoxUrlResolver.extractHost(currentManagingTab.url).ifEmpty { currentManagingTab.url }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RufoxFaviconIcon(
                        url = currentManagingTab.url,
                        fallbackText = currentManagingTab.title.take(2),
                        fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                        size = 28.dp,
                        cornerRadius = 8.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentManagingTab.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
                if (currentManagingTab.groupId == null) {
                    RufoxFloatingMenuRow(
                        title = "Создать новую группу",
                        icon = Icons.Rounded.CreateNewFolder,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            managingTab = null
                            onCreateGroupForTab(currentManagingTab.id)
                        }
                    )
                } else {
                    RufoxFloatingMenuRow(
                        title = "Убрать из группы",
                        icon = Icons.Rounded.FolderOff,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            managingTab = null
                            onMoveTabToGroup(currentManagingTab.id, null)
                        }
                    )
                }
                otherGroups.forEach { grp ->
                    RufoxFloatingMenuRow(
                        title = "В группу «${grp.title}»",
                        icon = Icons.Rounded.Folder,
                        iconTint = Color(grp.colorArgb),
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            managingTab = null
                            onMoveTabToGroup(currentManagingTab.id, grp.id)
                        }
                    )
                }
                RufoxFloatingMenuRow(
                    title = "Копировать ссылку",
                    icon = Icons.Rounded.ContentCopy,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        managingTab = null
                        onCopyTabUrl(currentManagingTab.url)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Поделиться",
                    icon = Icons.Rounded.Share,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        managingTab = null
                        onShareTabUrl(currentManagingTab.url)
                    }
                )
                RufoxFloatingMenuRow(
                    title = "Закрыть вкладку",
                    icon = Icons.Rounded.DeleteOutline,
                    danger = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        managingTab = null
                        onCloseTab(currentManagingTab.id)
                    }
                )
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
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { renamingGroup = null } },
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
fun RufoxUndoClosedTabBanner(
    snapshot: ClosedTabSnapshot?,
    hapticsEnabled: Boolean,
    timeoutMillis: Int = 3500,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdXPx = with(density) { 68.dp.toPx() }
    val dismissThresholdYPx = with(density) { 42.dp.toPx() }
    val snapshotKey = snapshot?.let { "${it.tab.id}:${it.closedAtMillis}" }
    val swipeOffsetX = remember(snapshotKey) { Animatable(0f) }
    val swipeOffsetY = remember(snapshotKey) { Animatable(0f) }
    val countdownProgress = remember { Animatable(1f) }
    var crossedDetent by remember(snapshotKey) { mutableStateOf(false) }

    LaunchedEffect(snapshotKey, snapshot?.expiresAtMillis) {
        if (snapshot != null) {
            val remainingMs = (snapshot.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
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

    AnimatedVisibility(
        visible = snapshot != null,
        enter = slideInVertically(RufoxMotion.emphasizedSpec(320)) { it } + fadeIn(RufoxMotion.effectsSpec(240)),
        exit = slideOutVertically(RufoxMotion.effectsSpec(220)) { it } + fadeOut(RufoxMotion.effectsSpec(180)),
        modifier = modifier
    ) {
        val current = snapshot ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = 4.dp,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val sx = swipeOffsetX.value
                    val sy = swipeOffsetY.value
                    translationX = sx
                    translationY = sy
                    val alphaX = (1f - abs(sx) / (dismissThresholdXPx * 2.1f)).coerceIn(0.22f, 1f)
                    val alphaY = (1f - sy.coerceAtLeast(0f) / (dismissThresholdYPx * 2.1f)).coerceIn(0.22f, 1f)
                    alpha = minOf(alphaX, alphaY)
                }
                .pointerInput(snapshotKey, dismissThresholdXPx, dismissThresholdYPx, hapticsEnabled) {
                    var dragAxis = 0
                    detectDragGestures(
                        onDragStart = {
                            dragAxis = 0
                        },
                        onDragEnd = {
                            val finalX = swipeOffsetX.value
                            val finalY = swipeOffsetY.value
                            crossedDetent = false
                            when {
                                dragAxis == 1 && abs(finalX) >= dismissThresholdXPx -> {
                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                    scope.launch {
                                        val exitTarget = if (finalX > 0f) dismissThresholdXPx * 4f else -dismissThresholdXPx * 4f
                                        swipeOffsetX.animateTo(exitTarget, RufoxMotion.effectsSpec(200))
                                        onDismiss()
                                    }
                                }
                                dragAxis == 2 && finalY >= dismissThresholdYPx -> {
                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                    scope.launch {
                                        swipeOffsetY.animateTo(dismissThresholdYPx * 3.5f, RufoxMotion.effectsSpec(200))
                                        onDismiss()
                                    }
                                }
                                else -> {
                                    scope.launch {
                                        launch { swipeOffsetX.animateTo(0f, RufoxMotion.fastSpatialSpec()) }
                                        launch { swipeOffsetY.animateTo(0f, RufoxMotion.fastSpatialSpec()) }
                                    }
                                }
                            }
                            dragAxis = 0
                        },
                        onDragCancel = {
                            crossedDetent = false
                            dragAxis = 0
                            scope.launch {
                                launch { swipeOffsetX.animateTo(0f, RufoxMotion.fastSpatialSpec()) }
                                launch { swipeOffsetY.animateTo(0f, RufoxMotion.fastSpatialSpec()) }
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (dragAxis == 0) {
                                dragAxis = if (abs(dragAmount.x) >= abs(dragAmount.y)) 1 else 2
                            }
                            if (dragAxis == 1) {
                                val nextX = swipeOffsetX.value + dragAmount.x
                                val crossed = abs(nextX) >= dismissThresholdXPx
                                if (crossed && !crossedDetent) {
                                    crossedDetent = true
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                } else if (!crossed && crossedDetent) {
                                    crossedDetent = false
                                }
                                scope.launch { swipeOffsetX.snapTo(nextX) }
                            } else {
                                val nextY = (swipeOffsetY.value + dragAmount.y).coerceAtLeast(0f)
                                val crossed = nextY >= dismissThresholdYPx
                                if (crossed && !crossedDetent) {
                                    crossedDetent = true
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                } else if (!crossed && crossedDetent) {
                                    crossedDetent = false
                                }
                                scope.launch { swipeOffsetY.snapTo(nextY) }
                            }
                        }
                    )
                }
        ) {
            val ringTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            val ringProgressColor = MaterialTheme.colorScheme.primary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedContent(
                    targetState = current.tab.title.ifBlank { "Вкладка закрыта" },
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "undoTabTitleCrossfade",
                    modifier = Modifier.weight(1f)
                ) { titleText ->
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        val strokePx = 2.4.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(inset, inset)
                        drawArc(
                            color = ringTrackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        val sweep = 360f * countdownProgress.value.coerceIn(0f, 1f)
                        if (sweep > 0.5f) {
                            drawArc(
                                color = ringProgressColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.Undo,
                        contentDescription = "Вернуть вкладку",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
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
    hapticsEnabled: Boolean,
    hasUndoBanner: Boolean,
    onSelectTab: (String) -> Unit,
    onOpenTabMenu: (RufoxTab) -> Unit,
    onCloseTab: (String) -> Unit,
    onReorderTab: (draggedTabId: String, targetTabId: String, insertAfter: Boolean) -> Unit,
    onMoveTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onCreateGroupFromTabs: (draggedTabId: String, targetTabId: String) -> Unit,
    onCreateTabInGroup: (groupId: String) -> Unit,
    onToggleGroupCollapse: (String) -> Unit,
    onOpenGroupMenu: (RufoxTabGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val dragThresholdPx = with(density) { 12.dp.toPx() }
    val swipeCloseThresholdPx = with(density) { 92.dp.toPx() }
    val ungrouped = remember(pageTabs) { pageTabs.filter { it.groupId == null } }
    val groupedTabIds = remember(pageTabs) { pageTabs.filter { it.groupId != null }.map { it.id }.toSet() }

    var closingTabIds by remember { mutableStateOf(setOf<String>()) }
    fun requestCloseTabAnimated(tabId: String) {
        if (tabId in closingTabIds) return
        closingTabIds = closingTabIds + tabId
        scope.launch {
            delay(200L)
            onCloseTab(tabId)
            closingTabIds = closingTabIds - tabId
        }
    }

    val itemBounds = remember { HashMap<String, Rect>() }
    var draggedTabId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragMovedFar by remember { mutableStateOf(false) }
    var hoverGroupId by remember { mutableStateOf<String?>(null) }
    var hoverMergeTabId by remember { mutableStateOf<String?>(null) }
    var hoverTabInsert by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    fun updateTabHover(sourceTabId: String, centerY: Float) {
        var matchedGroup: String? = null
        var matchedMergeTab: String? = null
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
                        val isTargetUngrouped = tid !in groupedTabIds
                        val edgeY = rect.height * 0.26f
                        val inCenterZone = centerY in (rect.top + edgeY)..(rect.bottom - edgeY)
                        if (isTargetUngrouped && inCenterZone) {
                            matchedMergeTab = tid
                        } else {
                            matchedTab = tid to (centerY >= rect.center.y)
                        }
                        break
                    }
                }
            }
        }
        val prevMerge = hoverGroupId ?: hoverMergeTabId
        val nextMerge = matchedGroup ?: matchedMergeTab
        if (nextMerge != null && nextMerge != prevMerge) {
            RufoxHaptics.tap(view, hapticsEnabled)
        }
        hoverGroupId = matchedGroup
        hoverMergeTabId = matchedMergeTab
        hoverTabInsert = matchedTab
    }

    fun clearDrag() {
        draggedTabId = null
        dragOffsetY = 0f
        dragMovedFar = false
        hoverGroupId = null
        hoverMergeTabId = null
        hoverTabInsert = null
    }

    val listBottomPadding by animateDpAsState(
        targetValue = if (hasUndoBanner) 72.dp else 10.dp,
        animationSpec = RufoxMotion.emphasizedSpec(300),
        label = "rufoxTabsListUndoGap"
    )

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = listBottomPadding),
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
                    highlighted = isGroupDropTarget,
                    draggedTabId = draggedTabId,
                    dragOffsetY = dragOffsetY,
                    hoverTabInsert = hoverTabInsert,
                    closingTabIds = closingTabIds,
                    swipeCloseThresholdPx = swipeCloseThresholdPx,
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
                        val mergeTarget = hoverMergeTabId
                        val tabTarget = hoverTabInsert
                        clearDrag()
                        if (!finished) return@TabGroupBlock
                        if (!moved) {
                            onOpenTabMenu(tab)
                        } else if (grpTarget != null) {
                            RufoxHaptics.confirm(view, hapticsEnabled)
                            onMoveTabToGroup(tab.id, grpTarget)
                        } else if (mergeTarget != null) {
                            RufoxHaptics.confirm(view, hapticsEnabled)
                            onCreateGroupFromTabs(tab.id, mergeTarget)
                        } else if (tabTarget != null) {
                            RufoxHaptics.confirm(view, hapticsEnabled)
                            onReorderTab(tab.id, tabTarget.first, tabTarget.second)
                        }
                    },
                    onOpenTabMenu = onOpenTabMenu,
                    onSelectTab = onSelectTab,
                    onCloseTab = { requestCloseTabAnimated(it) },
                    onAddTabInGroup = { onCreateTabInGroup(group.id) },
                    onToggleCollapse = { onToggleGroupCollapse(group.id) },
                    onOpenGroupMenu = { onOpenGroupMenu(group) }
                )
            }
        }

        if (viewMode == TabsViewMode.LIST) {
            items(ungrouped, key = { "tab_${it.id}" }) { tab ->
                val containerBadge = containers.firstOrNull { it.id == tab.contextId }?.name
                val isDragged = draggedTabId == tab.id
                val isMergeTarget = hoverMergeTabId == tab.id
                val insertTarget = hoverTabInsert?.takeIf { it.first == tab.id }
                val swipeOffsetX = remember(tab.id) { Animatable(0f) }
                var swipeDetentCrossed by remember(tab.id) { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .animateItem()
                        .zIndex(if (isDragged) 10f else 0f)
                        .onGloballyPositioned { coords ->
                            if (!isDragged) itemBounds["tab_${tab.id}"] = coords.boundsInRoot()
                        }
                        .graphicsLayer {
                            val sx = swipeOffsetX.value
                            if (isDragged) {
                                translationY = dragOffsetY
                                scaleX = 1.03f
                                scaleY = 1.03f
                                alpha = 0.94f
                            } else if (isMergeTarget) {
                                scaleX = 1.03f
                                scaleY = 1.03f
                            } else if (abs(sx) > 0.5f) {
                                translationX = sx
                                alpha = (1f - abs(sx) / (swipeCloseThresholdPx * 2.2f)).coerceIn(0.35f, 1f)
                            }
                        }
                        .pointerInput(tab.id, pageTabs, pageGroups, hapticsEnabled) {
                            detectTabRowGesture(
                                touchSlop = touchSlop,
                                onTap = {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    onSelectTab(tab.id)
                                },
                                onHorizontalSwipeDelta = { dx ->
                                    val next = swipeOffsetX.value + dx
                                    val crossed = abs(next) >= swipeCloseThresholdPx
                                    if (crossed && !swipeDetentCrossed) {
                                        swipeDetentCrossed = true
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                    } else if (!crossed && swipeDetentCrossed) {
                                        swipeDetentCrossed = false
                                    }
                                    scope.launch { swipeOffsetX.snapTo(next) }
                                },
                                onHorizontalSwipeEnd = {
                                    val finalX = swipeOffsetX.value
                                    swipeDetentCrossed = false
                                    if (abs(finalX) >= swipeCloseThresholdPx) {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        scope.launch {
                                            val exitTarget = if (finalX > 0f) swipeCloseThresholdPx * 3.2f else -swipeCloseThresholdPx * 3.2f
                                            swipeOffsetX.animateTo(exitTarget, RufoxMotion.effectsSpec(140))
                                            requestCloseTabAnimated(tab.id)
                                        }
                                    } else {
                                        scope.launch {
                                            swipeOffsetX.animateTo(0f, RufoxMotion.fastSpatialSpec())
                                        }
                                    }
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
                                    val mergeTarget = hoverMergeTabId
                                    val tabTarget = hoverTabInsert
                                    clearDrag()
                                    if (!finished) return@detectTabRowGesture
                                    if (!moved) {
                                        onOpenTabMenu(tab)
                                    } else if (grpTarget != null) {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        onMoveTabToGroup(tab.id, grpTarget)
                                    } else if (mergeTarget != null) {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        onCreateGroupFromTabs(tab.id, mergeTarget)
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
                        CollapsingTabSlot(visible = tab.id !in closingTabIds) {
                            TabRowItem(
                                tab = tab,
                                active = tab.id == activeTabId,
                                mergeHighlighted = isMergeTarget,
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
                            CollapsingTabSlot(visible = tab.id !in closingTabIds) {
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

@Composable
private fun CollapsingTabSlot(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        exit = RufoxMotion.tabCollapseExit()
    ) {
        content()
    }
}

private suspend fun PointerInputScope.detectTabRowGesture(
    touchSlop: Float,
    onTap: () -> Unit,
    onHorizontalSwipeDelta: (Float) -> Unit,
    onHorizontalSwipeEnd: () -> Unit,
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
        var horizontalSwiping = false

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
                val dx = change.position.x - downPos.x
                val dy = change.position.y - downPos.y
                if (change.isConsumed) {
                    aborted = true
                    return@withTimeoutOrNull false
                }
                if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.35f) {
                    horizontalSwiping = true
                    change.consume()
                    onHorizontalSwipeDelta(dx)
                    return@withTimeoutOrNull false
                }
                if (abs(dy) > touchSlop) {
                    aborted = true
                    return@withTimeoutOrNull false
                }
            }
        }

        if (tapped) {
            onTap()
            return@awaitEachGesture
        }
        if (horizontalSwiping) {
            try {
                drag(down.id) { change ->
                    val dx = change.positionChange().x
                    change.consume()
                    onHorizontalSwipeDelta(dx)
                }
            } finally {
                onHorizontalSwipeEnd()
            }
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
    highlighted: Boolean,
    draggedTabId: String?,
    dragOffsetY: Float,
    hoverTabInsert: Pair<String, Boolean>?,
    closingTabIds: Set<String>,
    swipeCloseThresholdPx: Float,
    hapticsEnabled: Boolean,
    onHeaderPositioned: (Rect) -> Unit,
    onTabPositioned: (String, Rect) -> Unit,
    onTabDragStart: (String) -> Unit,
    onTabDrag: (String, Float) -> Unit,
    onTabDragEnd: (RufoxTab, Boolean) -> Unit,
    onOpenTabMenu: (RufoxTab) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTabInGroup: () -> Unit,
    onToggleCollapse: () -> Unit,
    onOpenGroupMenu: () -> Unit
) {
    val groupScope = rememberCoroutineScope()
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
                        .size(9.dp)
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onAddTabInGroup),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Новая вкладка в группе",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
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
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenGroupMenu),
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
                        val swipeOffsetX = remember(tab.id) { Animatable(0f) }
                        var swipeDetentCrossed by remember(tab.id) { mutableStateOf(false) }

                        Box(
                            modifier = Modifier
                                .zIndex(if (isDragged) 10f else 0f)
                                .onGloballyPositioned { onTabPositioned(tab.id, it.boundsInRoot()) }
                                .graphicsLayer {
                                    val sx = swipeOffsetX.value
                                    if (isDragged) {
                                        translationY = dragOffsetY
                                        scaleX = 1.03f
                                        scaleY = 1.03f
                                        alpha = 0.94f
                                    } else if (abs(sx) > 0.5f) {
                                        translationX = sx
                                        alpha = (1f - abs(sx) / (swipeCloseThresholdPx * 2.2f)).coerceIn(0.35f, 1f)
                                    }
                                }
                                .pointerInput(tab.id, tabs, hapticsEnabled) {
                                    detectTabRowGesture(
                                        touchSlop = groupTouchSlop,
                                        onTap = {
                                            RufoxHaptics.tap(groupView, hapticsEnabled)
                                            onSelectTab(tab.id)
                                        },
                                        onHorizontalSwipeDelta = { dx ->
                                            val next = swipeOffsetX.value + dx
                                            val crossed = abs(next) >= swipeCloseThresholdPx
                                            if (crossed && !swipeDetentCrossed) {
                                                swipeDetentCrossed = true
                                                RufoxHaptics.tap(groupView, hapticsEnabled)
                                            } else if (!crossed && swipeDetentCrossed) {
                                                swipeDetentCrossed = false
                                            }
                                            groupScope.launch { swipeOffsetX.snapTo(next) }
                                        },
                                        onHorizontalSwipeEnd = {
                                            val finalX = swipeOffsetX.value
                                            swipeDetentCrossed = false
                                            if (abs(finalX) >= swipeCloseThresholdPx) {
                                                RufoxHaptics.confirm(groupView, hapticsEnabled)
                                                groupScope.launch {
                                                    val exitTarget = if (finalX > 0f) swipeCloseThresholdPx * 3.2f else -swipeCloseThresholdPx * 3.2f
                                                    swipeOffsetX.animateTo(exitTarget, RufoxMotion.effectsSpec(140))
                                                    onCloseTab(tab.id)
                                                }
                                            } else {
                                                groupScope.launch {
                                                    swipeOffsetX.animateTo(0f, RufoxMotion.fastSpatialSpec())
                                                }
                                            }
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
                                CollapsingTabSlot(visible = tab.id !in closingTabIds) {
                                    TabRowItem(
                                        tab = tab,
                                        active = tab.id == activeTabId,
                                        mergeHighlighted = false,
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
                                    CollapsingTabSlot(visible = tab.id !in closingTabIds) {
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
    mergeHighlighted: Boolean,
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
    val borderMod = if (mergeHighlighted) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active || mergeHighlighted) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
            .then(borderMod)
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
                color = if (active || mergeHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (mergeHighlighted) "Отпустите, чтобы создать группу" else "$host$desktopTag$ctxTag",
                style = MaterialTheme.typography.labelSmall,
                color = if (mergeHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
            .clip(RoundedCornerShape(16.dp))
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
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RufoxFaviconIcon(
                url = tab.url,
                fallbackText = tab.title.take(2),
                fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                size = 22.dp,
                cornerRadius = 6.dp
            )
            Text(
                text = tab.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
