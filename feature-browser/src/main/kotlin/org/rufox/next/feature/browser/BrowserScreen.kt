package org.rufox.next.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.mozilla.geckoview.GeckoSession
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.gecko.RufoxGeckoSurface
import org.rufox.next.core.model.BarLayout
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.TabPartitionLogic

@Composable
fun BrowserScreen(
    activeTab: RufoxTab?,
    activeSession: GeckoSession?,
    allTabs: List<RufoxTab>,
    groups: List<RufoxTabGroup>,
    containers: List<RufoxContainer>,
    barLayout: BarLayout,
    tabCount: Int,
    hapticsEnabled: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenNewTab: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenSideDrawer: () -> Unit,
    onOpenAddressEdit: () -> Unit,
    onOpenContainersSettings: () -> Unit,
    onSelectTab: (String) -> Unit,
    onSwipeTab: (Int) -> Unit,
    onResetDesktopMode: () -> Unit
) {
    val activeContainer = remember(activeTab?.contextId, containers) {
        containers.firstOrNull { it.id == activeTab?.contextId }
    }
    val partitionTabs = remember(allTabs, activeTab) {
        if (activeTab == null) emptyList()
        else TabPartitionLogic.tabsInPartition(allTabs, activeTab.isPrivate, activeTab.contextId)
    }
    val partitionGroups = remember(groups, activeTab) {
        if (activeTab == null) emptyList()
        else groups.filter { it.isPrivate == activeTab.isPrivate && it.contextId == activeTab.contextId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        if (barLayout == BarLayout.EDGE_SPLIT) {
            Surface(
                color = LocalRufoxColors.current.chromeBackdrop,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    UrlCapsule(
                        tab = activeTab,
                        container = activeContainer,
                        hapticsEnabled = hapticsEnabled,
                        onOpenAddressEdit = onOpenAddressEdit,
                        onOpenContainersSettings = onOpenContainersSettings,
                        onReloadOrStop = onReloadOrStop,
                        onSwipeTab = onSwipeTab
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.statusBarsPadding())
        }

        if (activeTab != null && activeTab.isLoading) {
            LinearProgressIndicator(
                progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = activeContainer?.let { Color(it.colorArgb) } ?: MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            RufoxGeckoSurface(session = activeSession)
        }

        ContextTabStrip(
            activeTab = activeTab,
            partitionTabs = partitionTabs,
            partitionGroups = partitionGroups,
            hapticsEnabled = hapticsEnabled,
            onOpenSideDrawer = onOpenSideDrawer,
            onSelectTab = onSelectTab,
            onResetDesktopMode = onResetDesktopMode
        )

        when (barLayout) {
            BarLayout.DUAL_BOTTOM -> {
                Surface(
                    color = LocalRufoxColors.current.chromeBackdrop,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UrlCapsule(
                            tab = activeTab,
                            container = activeContainer,
                            hapticsEnabled = hapticsEnabled,
                            onOpenAddressEdit = onOpenAddressEdit,
                            onOpenContainersSettings = onOpenContainersSettings,
                            onReloadOrStop = onReloadOrStop,
                            onSwipeTab = onSwipeTab
                        )
                        BrowserNavRow(
                            canGoBack = activeTab?.canGoBack ?: false,
                            canGoForward = activeTab?.canGoForward ?: false,
                            tabCount = tabCount,
                            hapticsEnabled = hapticsEnabled,
                            onGoBack = onGoBack,
                            onGoForward = onGoForward,
                            onOpenNewTab = onOpenNewTab,
                            onOpenTabs = onOpenTabs,
                            onOpenMenu = onOpenMenu
                        )
                    }
                }
            }

            BarLayout.EDGE_SPLIT -> {
                Surface(
                    color = LocalRufoxColors.current.chromeBackdrop,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        BrowserNavRow(
                            canGoBack = activeTab?.canGoBack ?: false,
                            canGoForward = activeTab?.canGoForward ?: false,
                            tabCount = tabCount,
                            hapticsEnabled = hapticsEnabled,
                            onGoBack = onGoBack,
                            onGoForward = onGoForward,
                            onOpenNewTab = onOpenNewTab,
                            onOpenTabs = onOpenTabs,
                            onOpenMenu = onOpenMenu
                        )
                    }
                }
            }

            BarLayout.FLOATING_M3E -> {
                val view = LocalView.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(CircleShape)
                            .background(LocalRufoxColors.current.chromeBackdrop)
                            .border(
                                width = 1.5.dp,
                                color = activeContainer?.let { Color(it.colorArgb).copy(alpha = 0.65f) }
                                    ?: MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            UrlCapsule(
                                tab = activeTab,
                                container = activeContainer,
                                hapticsEnabled = hapticsEnabled,
                                compact = true,
                                onOpenAddressEdit = onOpenAddressEdit,
                                onOpenContainersSettings = onOpenContainersSettings,
                                onReloadOrStop = onReloadOrStop,
                                onSwipeTab = onSwipeTab
                            )
                        }
                        TabCountBadgeButton(
                            count = tabCount,
                            hapticsEnabled = hapticsEnabled,
                            onClick = onOpenTabs
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    onOpenMenu()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Меню",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable {
                                RufoxHaptics.confirm(view, hapticsEnabled)
                                onOpenNewTab()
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
    }
}

@Composable
private fun ContextTabStrip(
    activeTab: RufoxTab?,
    partitionTabs: List<RufoxTab>,
    partitionGroups: List<RufoxTabGroup>,
    hapticsEnabled: Boolean,
    onOpenSideDrawer: () -> Unit,
    onSelectTab: (String) -> Unit,
    onResetDesktopMode: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val ungrouped = partitionTabs.filter { it.groupId == null }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onOpenSideDrawer()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ViewSidebar,
                contentDescription = "Боковая шторка вкладок",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
        }

        if (activeTab?.isDesktopMode == true) {
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(ext.primarySoft)
                    .clickable {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onResetDesktopMode()
                    }
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ПК ×",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        partitionGroups.forEach { group ->
            val groupTabs = partitionTabs.filter { it.groupId == group.id }
            if (groupTabs.isNotEmpty()) {
                val grpColor = Color(group.colorArgb)
                Row(
                    modifier = Modifier
                        .drawBehind {
                            val stroke = 2.dp.toPx()
                            drawLine(
                                color = grpColor,
                                start = Offset(0f, size.height - stroke / 2f),
                                end = Offset(size.width, size.height - stroke / 2f),
                                strokeWidth = stroke
                            )
                        }
                        .padding(bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(start = 2.dp, end = 4.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(grpColor)
                    )
                    groupTabs.forEach { tab ->
                        StripTabChip(
                            title = tab.title,
                            active = tab.id == activeTab?.id,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { onSelectTab(tab.id) }
                        )
                    }
                }
            }
        }

        ungrouped.forEach { tab ->
            StripTabChip(
                title = tab.title,
                active = tab.id == activeTab?.id,
                hapticsEnabled = hapticsEnabled,
                onClick = { onSelectTab(tab.id) }
            )
        }
    }
}

@Composable
private fun StripTabChip(
    title: String,
    active: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.take(14),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UrlCapsule(
    tab: RufoxTab?,
    container: RufoxContainer?,
    hapticsEnabled: Boolean,
    compact: Boolean = false,
    onOpenAddressEdit: () -> Unit,
    onOpenContainersSettings: () -> Unit,
    onReloadOrStop: () -> Unit,
    onSwipeTab: (Int) -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    val containerColor = container?.let { Color(it.colorArgb) }
    val (prefix, rootDomain) = remember(tab?.url) {
        RufoxUrlResolver.splitTwoToneHost(tab?.url.orEmpty().ifEmpty { "about:blank" })
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(if (compact) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                width = if (compact) 0.dp else 1.5.dp,
                color = containerColor?.copy(alpha = 0.6f) ?: MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .drawBehind {
                if (containerColor != null && !compact) {
                    val h = 2.dp.toPx()
                    val inset = 22.dp.toPx()
                    drawLine(
                        color = containerColor,
                        start = Offset(inset, h / 2f),
                        end = Offset(size.width - inset, h / 2f),
                        strokeWidth = h
                    )
                }
            }
            .pointerInput(swipeThresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulated = 0f },
                    onDragEnd = {
                        if (dragAccumulated > swipeThresholdPx) {
                            onSwipeTab(-1)
                        } else if (dragAccumulated < -swipeThresholdPx) {
                            onSwipeTab(1)
                        }
                        dragAccumulated = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulated += dragAmount
                    }
                )
            }
            .padding(horizontal = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (container != null && containerColor != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(containerColor.copy(alpha = 0.18f))
                        .clickable {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onOpenContainersSettings()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = container.name.take(1).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = containerColor
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onOpenAddressEdit()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (compact) Arrangement.Start else Arrangement.Center
            ) {
                if (container == null) {
                    Icon(
                        imageVector = if (tab?.isSecure == true) Icons.Rounded.Shield else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = buildAnnotatedString {
                        if (prefix.isNotEmpty()) {
                            withStyle(SpanStyle(color = ext.urlMuted, fontWeight = FontWeight.Normal)) {
                                append(prefix)
                            }
                        }
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)) {
                            append(rootDomain)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!compact) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onReloadOrStop()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = if (tab?.isLoading == true) "Остановить" else "Обновить",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowserNavRow(
    canGoBack: Boolean,
    canGoForward: Boolean,
    tabCount: Int,
    hapticsEnabled: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onOpenNewTab: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    Row(
        modifier = Modifier.fillMaxWidth().height(42.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = canGoBack) {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onGoBack()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Назад",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canGoBack) 1f else 0.34f),
                modifier = Modifier.size(21.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = canGoForward) {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onGoForward()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Вперёд",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canGoForward) 1f else 0.34f),
                modifier = Modifier.size(21.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 36.dp)
                .clip(CircleShape)
                .background(ext.primarySoft)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onOpenNewTab()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Новая вкладка",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        TabCountBadgeButton(
            count = tabCount,
            hapticsEnabled = hapticsEnabled,
            onClick = onOpenTabs
        )

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onOpenMenu()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "Меню",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun TabCountBadgeButton(
    count: Int,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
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
                text = count.coerceAtMost(99).toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
