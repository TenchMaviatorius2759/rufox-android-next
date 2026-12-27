package org.rufox.next.feature.browser

import android.graphics.PathMeasure
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.gecko.RufoxGeckoSurface
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxUrlResolver
import kotlin.math.roundToInt

@Composable
fun BrowserScreen(
    activeTab: RufoxTab?,
    activeSession: GeckoSession?,
    containers: List<RufoxContainer>,
    tabCount: Int,
    swipeEnabled: Boolean,
    collapseToolbarOnScroll: Boolean = true,
    activeScrollY: Int = 0,
    surfaceColorArgb: Int = 0xFF15141A.toInt(),
    hapticsEnabled: Boolean,
    isFullscreen: Boolean = false,
    isInPipMode: Boolean = false,
    findBarOpen: Boolean,
    findQuery: String,
    findMatchText: String,
    onFindQueryChange: (String) -> Unit,
    onFindNext: () -> Unit,
    onFindPrev: () -> Unit,
    onCloseFindBar: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenNewTab: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenSideDrawer: () -> Unit,
    onOpenAddressEdit: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onSwipeTab: (Int) -> Unit
) {
    val activeContainer = remember(activeTab?.contextId, containers) {
        containers.firstOrNull { it.id == activeTab?.contextId }
    }

    val hideChrome = isFullscreen || isInPipMode
    var toolbarHeightPx by remember { mutableIntStateOf(0) }
    var targetHiddenPx by remember { mutableFloatStateOf(0f) }
    var isDraggingToolbar by remember { mutableStateOf(false) }
    var prevScrollY by remember { mutableIntStateOf(0) }

    val canCollapse = !hideChrome && collapseToolbarOnScroll && !findBarOpen && toolbarHeightPx > 0

    LaunchedEffect(activeTab?.id, activeTab?.url, findBarOpen, collapseToolbarOnScroll, hideChrome) {
        isDraggingToolbar = false
        targetHiddenPx = 0f
        prevScrollY = activeScrollY
    }

    LaunchedEffect(activeScrollY, canCollapse, isDraggingToolbar, toolbarHeightPx) {
        if (!canCollapse) {
            targetHiddenPx = 0f
            prevScrollY = activeScrollY
            return@LaunchedEffect
        }
        val maxH = toolbarHeightPx.toFloat()
        if (!isDraggingToolbar) {
            val delta = activeScrollY - prevScrollY
            if (activeScrollY <= 8) {
                targetHiddenPx = 0f
            } else if (delta > 48 && activeScrollY > toolbarHeightPx) {
                targetHiddenPx = maxH
            } else if (delta < -64) {
                targetHiddenPx = 0f
            }
        }
        prevScrollY = activeScrollY
    }

    val settledHiddenPx by animateFloatAsState(
        targetValue = if (canCollapse) targetHiddenPx.coerceIn(0f, toolbarHeightPx.toFloat().coerceAtLeast(0f)) else 0f,
        animationSpec = RufoxMotion.fastSpatialSpec(),
        label = "browserToolbarCollapse"
    )
    val effectiveHiddenPx = if (!canCollapse) {
        0f
    } else if (isDraggingToolbar) {
        targetHiddenPx.coerceIn(0f, toolbarHeightPx.toFloat().coerceAtLeast(0f))
    } else {
        settledHiddenPx
    }

    val geckoDynamicMaxHeight = if (hideChrome) 0 else toolbarHeightPx
    val geckoVerticalClipping = if (hideChrome) {
        0
    } else {
        -effectiveHiddenPx.roundToInt().coerceIn(0, toolbarHeightPx)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (hideChrome) Color.Black else MaterialTheme.colorScheme.surface)
    ) {
        if (!hideChrome) {
            Spacer(modifier = Modifier.statusBarsPadding())
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            RufoxGeckoSurface(
                session = activeSession,
                surfaceColorArgb = if (hideChrome) 0xFF000000.toInt() else surfaceColorArgb,
                dynamicToolbarMaxHeightPx = geckoDynamicMaxHeight,
                verticalClippingPx = geckoVerticalClipping,
                collapseOnScroll = canCollapse,
                onVerticalDragDelta = { deltaPx ->
                    if (canCollapse) {
                        val maxH = toolbarHeightPx.toFloat()
                        isDraggingToolbar = true
                        targetHiddenPx = (targetHiddenPx + deltaPx).coerceIn(0f, maxH)
                    }
                },
                onVerticalDragEnd = {
                    if (canCollapse) {
                        isDraggingToolbar = false
                        val maxH = toolbarHeightPx.toFloat()
                        targetHiddenPx = if (targetHiddenPx > maxH * 0.35f && activeScrollY > 16) {
                            maxH
                        } else {
                            0f
                        }
                    } else {
                        isDraggingToolbar = false
                        targetHiddenPx = 0f
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (!hideChrome) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            if (size.height > 0 && !findBarOpen) {
                                toolbarHeightPx = size.height
                            }
                        }
                        .graphicsLayer {
                            translationY = effectiveHiddenPx
                        }
                ) {
                    AnimatedContent(
                        targetState = findBarOpen,
                        transitionSpec = {
                            if (targetState) {
                                (slideInVertically(RufoxMotion.effectsSpec(180)) { it / 2 } + fadeIn(RufoxMotion.effectsSpec(160))) togetherWith
                                    fadeOut(RufoxMotion.effectsSpec(100))
                            } else {
                                fadeIn(RufoxMotion.effectsSpec(160)) togetherWith
                                    (slideOutVertically(RufoxMotion.effectsSpec(130)) { it / 2 } + fadeOut(RufoxMotion.effectsSpec(110)))
                            }.using(SizeTransform(clip = false))
                        },
                        label = "rufoxBrowserFindBar"
                    ) { showFind ->
                        if (showFind) {
                            BrowserFindBar(
                                query = findQuery,
                                matchText = findMatchText,
                                hapticsEnabled = hapticsEnabled,
                                onQueryChange = onFindQueryChange,
                                onPrev = onFindPrev,
                                onNext = onFindNext,
                                onClose = onCloseFindBar
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                UrlCapsuleWithOutlineProgress(
                                    tab = activeTab,
                                    container = activeContainer,
                                    swipeEnabled = swipeEnabled,
                                    hapticsEnabled = hapticsEnabled,
                                    onOpenSideDrawer = onOpenSideDrawer,
                                    onOpenSiteInfo = onOpenSiteInfo,
                                    onOpenAddressEdit = onOpenAddressEdit,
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
                }
            }
        }
    }
}

@Composable
private fun BrowserFindBar(
    query: String,
    matchText: String,
    hapticsEnabled: Boolean,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val view = LocalView.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "Найти на странице",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            if (matchText.isNotEmpty()) {
                Text(
                    text = matchText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onPrev()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Предыдущее", tint = MaterialTheme.colorScheme.onSurface)
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onNext()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Следующее", tint = MaterialTheme.colorScheme.onSurface)
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onClose()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Закрыть поиск", tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun UrlCapsuleWithOutlineProgress(
    tab: RufoxTab?,
    container: RufoxContainer?,
    swipeEnabled: Boolean,
    hapticsEnabled: Boolean,
    onOpenSideDrawer: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onOpenAddressEdit: () -> Unit,
    onReloadOrStop: () -> Unit,
    onSwipeTab: (Int) -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    val containerColor = container?.let { Color(it.colorArgb) }
    val progressColor = containerColor ?: MaterialTheme.colorScheme.primary
    val isActivelyLoading = tab != null && tab.isLoading
    val targetFraction = when {
        isActivelyLoading -> (tab.progress.coerceIn(6, 98)) / 100f
        tab != null && tab.progress >= 100 -> 1f
        else -> 0f
    }
    val smoothFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "urlProgressFraction"
    )
    val progressAlpha by animateFloatAsState(
        targetValue = if (isActivelyLoading) 1f else 0f,
        animationSpec = tween(durationMillis = if (isActivelyLoading) 120 else 320, easing = FastOutSlowInEasing),
        label = "urlProgressAlpha"
    )
    val (prefix, rootDomain) = remember(tab?.url) {
        RufoxUrlResolver.splitTwoToneHost(tab?.url.orEmpty().ifEmpty { "about:blank" })
    }

    val swipeModifier = if (swipeEnabled) {
        Modifier.pointerInput(swipeThresholdPx) {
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
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .drawWithContent {
                drawContent()
                val strokePx = 2.dp.toPx()
                val half = strokePx / 2f
                val radius = (size.height - strokePx) / 2f
                if (containerColor != null && progressAlpha < 0.05f) {
                    val staticPath = android.graphics.Path().apply {
                        addRoundRect(
                            half,
                            half,
                            size.width - half,
                            size.height - half,
                            radius,
                            radius,
                            android.graphics.Path.Direction.CW
                        )
                    }
                    drawPath(
                        path = staticPath.asComposePath(),
                        color = containerColor.copy(alpha = 0.7f),
                        style = Stroke(width = strokePx)
                    )
                }
                if (progressAlpha > 0.01f && smoothFraction > 0.01f) {
                    val fullPath = android.graphics.Path().apply {
                        addRoundRect(
                            half,
                            half,
                            size.width - half,
                            size.height - half,
                            radius,
                            radius,
                            android.graphics.Path.Direction.CW
                        )
                    }
                    val measure = PathMeasure(fullPath, false)
                    val segment = android.graphics.Path()
                    measure.getSegment(0f, measure.length * smoothFraction.coerceIn(0f, 1f), segment, true)
                    drawPath(
                        path = segment.asComposePath(),
                        color = progressColor.copy(alpha = progressAlpha),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
            .then(swipeModifier)
            .padding(horizontal = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        containerColor?.copy(alpha = 0.22f)
                            ?: MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .clickable {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onOpenSideDrawer()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = "Боковая панель вкладок",
                    tint = containerColor ?: MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onOpenSiteInfo()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tab?.isSecure == true) Icons.Rounded.Shield else Icons.Rounded.Lock,
                        contentDescription = "Сведения о сайте",
                        tint = if (tab?.isSecure == true) MaterialTheme.colorScheme.onSurfaceVariant else ext.warn,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onOpenAddressEdit()
                        }
                        .padding(vertical = 8.dp)
                ) {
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
            }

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
                    modifier = Modifier.size(18.dp)
                )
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

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onOpenTabs()
                },
            contentAlignment = Alignment.Center
        ) {
            RufoxTabCountIcon(
                count = tabCount,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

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
