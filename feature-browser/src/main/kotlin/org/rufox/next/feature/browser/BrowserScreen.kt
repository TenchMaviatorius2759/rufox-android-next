package org.rufox.next.feature.browser

import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxAdaptiveGlassSurface
import org.rufox.next.core.design.RufoxAnimatedDownloadIcon
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxGlassStatusBarOverlay
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.gecko.RufoxGeckoCaptureHandle
import org.rufox.next.core.gecko.RufoxGeckoSurface
import org.rufox.next.core.gecko.RufoxToolbarClipController
import org.rufox.next.core.model.DynamicToolbarSnapLogic
import org.rufox.next.core.model.PageTranslationState
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxTabGroup
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.TabSwipeOutcome
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BrowserScreen(
    activeTab: RufoxTab?,
    activeSession: GeckoSession?,
    sessionRevision: Int = 0,
    activeGroup: RufoxTabGroup? = null,
    activeGroupTabs: List<RufoxTab> = emptyList(),
    containers: List<RufoxContainer>,
    tabCount: Int,
    privateTabCount: Int = 0,
    swipeEnabled: Boolean,
    canSwipePrevTab: Boolean = false,
    canSwipeNextTab: Boolean = false,
    collapseToolbarOnScroll: Boolean = true,
    activeScrollYFlow: StateFlow<Int>? = null,
    isActiveBrowserRoute: Boolean = true,
    settledImeBottomPx: Int = 0,
    surfaceColorArgb: Int = 0xFF15141A.toInt(),
    activeDownloadCount: Int = 0,
    activeDownloadProgress: Float? = null,
    hapticsEnabled: Boolean,
    newTabMenuOpen: Boolean = false,
    isFullscreen: Boolean = false,
    isInPipMode: Boolean = false,
    captureHandle: RufoxGeckoCaptureHandle? = null,
    translationState: PageTranslationState? = null,
    findBarOpen: Boolean,
    findQuery: String,
    findMatchText: String,
    onFindQueryChange: (String) -> Unit,
    onFindNext: () -> Unit,
    onFindPrev: () -> Unit,
    onCloseFindBar: () -> Unit,
    onRestoreTranslation: () -> Unit = {},
    onRetryTranslation: () -> Unit = {},
    onOpenTranslateSheet: () -> Unit = {},
    onDismissTranslationBanner: () -> Unit = {},
    onOpenNewTab: () -> Unit,
    onLongPressNewTab: () -> Unit = {},
    onOpenTabs: () -> Unit,
    onLongPressTabs: () -> Unit = {},
    onOpenMenu: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onSelectGroupTab: (String) -> Unit = {},
    onCloseGroupTab: (String) -> Unit = {},
    onAddTabToActiveGroup: () -> Unit = {},
    onOpenActiveGroupMenu: () -> Unit = {},
    onOpenAddressEdit: () -> Unit,
    onLongPressAddressBar: () -> Unit = {},
    onOpenSiteInfo: () -> Unit,
    onTranslateSelection: (String) -> Unit = {},
    onVisibleToolbarHeightChanged: (Int) -> Unit = {},
    onSwipeTab: (Int) -> TabSwipeOutcome
) {
    val activeContainer = remember(activeTab?.contextId, containers) {
        containers.firstOrNull { it.id == activeTab?.contextId }
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val isCompactPipWindow = LocalConfiguration.current.screenHeightDp < 340
    val hideChrome = isFullscreen || isInPipMode || isCompactPipWindow
    val isExtensionOrInternalPage = activeTab?.url?.let {
        it.startsWith("moz-extension://", ignoreCase = true) || it.startsWith("about:", ignoreCase = true)
    } == true
    val effectiveImeBottomPx = if (isActiveBrowserRoute && !hideChrome && !findBarOpen) {
        settledImeBottomPx.coerceAtLeast(0)
    } else {
        0
    }
    val hideBottomToolbarForIme = effectiveImeBottomPx > 0
    val dynamicOverlayMode = !hideChrome && collapseToolbarOnScroll && !isExtensionOrInternalPage && !hideBottomToolbarForIme && !findBarOpen
    var toolbarHeightPx by remember { mutableIntStateOf(0) }
    val hiddenOffsetState = remember { mutableFloatStateOf(0f) }
    val toolbarClipController = remember { RufoxToolbarClipController() }
    var toolbarSnapJob by remember { mutableStateOf<Job?>(null) }
    var isDraggingToolbar by remember { mutableStateOf(false) }
    var lastObservedUrl by remember { mutableStateOf<String?>(null) }

    val canCollapse = dynamicOverlayMode && !findBarOpen && toolbarHeightPx > 0
    val geckoDynamicMaxHeight = if (dynamicOverlayMode && toolbarHeightPx > 0) toolbarHeightPx else 0
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)

    fun emitVisibleToolbarHeight(offsetPx: Float = hiddenOffsetState.floatValue) {
        val visibleAboveNav = when {
            hideChrome || hideBottomToolbarForIme -> 0
            dynamicOverlayMode -> {
                val maxH = toolbarHeightPx.toFloat().coerceAtLeast(0f)
                val vis = if (canCollapse) (maxH - offsetPx.coerceIn(0f, maxH)) else maxH
                (vis - navBottomPx).roundToInt().coerceAtLeast(0)
            }
            else -> (toolbarHeightPx - navBottomPx).coerceAtLeast(0)
        }
        onVisibleToolbarHeightChanged(visibleAboveNav)
    }

    fun applyToolbarOffset(rawPx: Float) {
        val maxH = if (canCollapse) toolbarHeightPx.toFloat().coerceAtLeast(0f) else 0f
        val clamped = rawPx.coerceIn(0f, maxH)
        hiddenOffsetState.floatValue = clamped
        val clip = if (canCollapse && toolbarHeightPx > 0) -clamped.roundToInt().coerceIn(0, toolbarHeightPx) else 0
        toolbarClipController.updateVerticalClipping(clip, geckoDynamicMaxHeight)
        emitVisibleToolbarHeight(clamped)
    }

    fun animateToolbarTo(targetPx: Float, initialVelocityPx: Float = 0f) {
        val maxH = if (canCollapse) toolbarHeightPx.toFloat().coerceAtLeast(0f) else 0f
        val clampedTarget = targetPx.coerceIn(0f, maxH)
        toolbarSnapJob?.cancel()
        val start = hiddenOffsetState.floatValue.coerceIn(0f, maxH)
        if (abs(start - clampedTarget) < 0.5f) {
            applyToolbarOffset(clampedTarget)
            return
        }
        toolbarSnapJob = scope.launch {
            val anim = Animatable(start)
            anim.animateTo(
                targetValue = clampedTarget,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 700f,
                    visibilityThreshold = 0.5f
                ),
                initialVelocity = initialVelocityPx.coerceIn(-4500f, 4500f)
            ) {
                applyToolbarOffset(value)
            }
            applyToolbarOffset(clampedTarget)
        }
    }

    LaunchedEffect(activeTab?.id, activeTab?.isPrivate, dynamicOverlayMode) {
        toolbarSnapJob?.cancel()
        toolbarSnapJob = null
        isDraggingToolbar = false
        lastObservedUrl = activeTab?.url
        applyToolbarOffset(0f)
    }

    LaunchedEffect(findBarOpen, collapseToolbarOnScroll, hideChrome, isExtensionOrInternalPage, hideBottomToolbarForIme) {
        isDraggingToolbar = false
        if (hiddenOffsetState.floatValue > 0.5f) {
            animateToolbarTo(0f)
        } else {
            applyToolbarOffset(0f)
        }
    }

    LaunchedEffect(activeTab?.url) {
        val nextUrl = activeTab?.url
        val shouldExpand = DynamicToolbarSnapLogic.shouldExpandOnUrlChange(lastObservedUrl, nextUrl)
        lastObservedUrl = nextUrl
        if (shouldExpand && !isDraggingToolbar && hiddenOffsetState.floatValue > 0.5f) {
            animateToolbarTo(0f)
        }
    }

    LaunchedEffect(toolbarHeightPx, geckoDynamicMaxHeight, hideChrome, hideBottomToolbarForIme, dynamicOverlayMode, navBottomPx) {
        toolbarClipController.updateDynamicMaxHeight(geckoDynamicMaxHeight)
        if (!isDraggingToolbar && toolbarHeightPx > 0 && hiddenOffsetState.floatValue > toolbarHeightPx.toFloat()) {
            applyToolbarOffset(toolbarHeightPx.toFloat())
        } else {
            emitVisibleToolbarHeight()
        }
    }

    LaunchedEffect(activeScrollYFlow, canCollapse) {
        if (!canCollapse) {
            if (hiddenOffsetState.floatValue > 0f) {
                toolbarSnapJob?.cancel()
                applyToolbarOffset(0f)
            }
            return@LaunchedEffect
        }
        val flow = activeScrollYFlow ?: return@LaunchedEffect
        var prevY = flow.value
        flow.collect { scrollY ->
            if (!isDraggingToolbar && scrollY <= 4 && prevY > 4 && hiddenOffsetState.floatValue > 0.5f) {
                animateToolbarTo(0f)
            }
            prevY = scrollY
        }
    }

    val toolbarFallbackSurfaceColor = MaterialTheme.colorScheme.surface

    val renderToolbarContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrowserTabGroupStrip(
                group = activeGroup,
                groupTabs = activeGroupTabs,
                activeTabId = activeTab?.id,
                hapticsEnabled = hapticsEnabled,
                onOpenGroupMenu = onOpenActiveGroupMenu,
                onSelectTab = onSelectGroupTab,
                onCloseTab = onCloseGroupTab,
                onAddTabInGroup = onAddTabToActiveGroup
            )
            BrowserSingleRowRibbon(
                activeTab = activeTab,
                activeContainer = activeContainer,
                tabCount = tabCount,
                privateTabCount = privateTabCount,
                swipeEnabled = swipeEnabled,
                canSwipePrevTab = canSwipePrevTab,
                canSwipeNextTab = canSwipeNextTab,
                activeDownloadCount = activeDownloadCount,
                activeDownloadProgress = activeDownloadProgress,
                newTabMenuOpen = newTabMenuOpen,
                hapticsEnabled = hapticsEnabled,
                onOpenNewTab = onOpenNewTab,
                onLongPressNewTab = onLongPressNewTab,
                onOpenSiteInfo = onOpenSiteInfo,
                onOpenAddressEdit = onOpenAddressEdit,
                onLongPressAddressBar = onLongPressAddressBar,
                onOpenDownloads = onOpenDownloads,
                onSwipeTab = onSwipeTab,
                onOpenTabs = onOpenTabs,
                onLongPressTabs = onLongPressTabs,
                onOpenMenu = onOpenMenu
            )
        }
    }

    val settledImePaddingDp = with(density) { effectiveImeBottomPx.toDp() }
    val rootImeMod = if (effectiveImeBottomPx > 0) {
        Modifier.padding(bottom = settledImePaddingDp)
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (hideChrome) Color.Black else MaterialTheme.colorScheme.surface)
            .then(rootImeMod)
    ) {
        if (!hideChrome) {
            RufoxGlassStatusBarOverlay()
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
        ) {
            RufoxGeckoSurface(
                session = activeSession,
                sessionRevision = sessionRevision,
                surfaceColorArgb = if (hideChrome) 0xFF000000.toInt() else surfaceColorArgb,
                dynamicToolbarMaxHeightPx = geckoDynamicMaxHeight,
                collapseOnScroll = canCollapse,
                captureHandle = captureHandle,
                toolbarClipController = toolbarClipController,
                onVerticalDragDelta = { deltaPx ->
                    if (canCollapse) {
                        toolbarSnapJob?.cancel()
                        toolbarSnapJob = null
                        isDraggingToolbar = true
                        applyToolbarOffset(hiddenOffsetState.floatValue + deltaPx)
                    }
                },
                onVerticalDragEnd = { velocityPxPerSec, netDragPx, lastSigDeltaPx ->
                    if (canCollapse) {
                        isDraggingToolbar = false
                        val maxH = toolbarHeightPx.toFloat()
                        val snapTarget = DynamicToolbarSnapLogic.resolveSnapTarget(
                            currentOffsetPx = hiddenOffsetState.floatValue,
                            maxHeightPx = maxH,
                            velocityPxPerSec = velocityPxPerSec,
                            netDragPx = netDragPx,
                            lastSignificantDeltaPx = lastSigDeltaPx
                        )
                        animateToolbarTo(snapTarget, initialVelocityPx = velocityPxPerSec)
                    } else {
                        isDraggingToolbar = false
                        animateToolbarTo(0f)
                    }
                },
                onTranslateSelection = onTranslateSelection,
                modifier = Modifier.fillMaxSize()
            )

            if (dynamicOverlayMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .offset {
                            val maxH = toolbarHeightPx.toFloat().coerceAtLeast(0f)
                            val visibleToolbarH = if (canCollapse) {
                                (maxH - hiddenOffsetState.floatValue.coerceIn(0f, maxH)).coerceAtLeast(navBottomPx.toFloat())
                            } else {
                                maxH
                            }
                            IntOffset(0, -visibleToolbarH.roundToInt())
                        }
                ) {
                    RufoxTranslationBanner(
                        state = translationState,
                        visible = !findBarOpen,
                        hapticsEnabled = hapticsEnabled,
                        onOpenSheet = onOpenTranslateSheet,
                        onRestore = onRestoreTranslation,
                        onRetry = onRetryTranslation,
                        onDismiss = onDismissTranslationBanner
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .offset {
                            val maxH = toolbarHeightPx.toFloat().coerceAtLeast(0f)
                            val visual = DynamicToolbarSnapLogic.computeVisualState(
                                offsetPx = hiddenOffsetState.floatValue,
                                maxHeightPx = maxH,
                                canCollapse = canCollapse
                            )
                            IntOffset(0, visual.offsetPx.roundToInt())
                        }
                        .graphicsLayer {
                            val maxH = toolbarHeightPx.toFloat().coerceAtLeast(0f)
                            val visual = DynamicToolbarSnapLogic.computeVisualState(
                                offsetPx = hiddenOffsetState.floatValue,
                                maxHeightPx = maxH,
                                canCollapse = canCollapse
                            )
                            alpha = visual.alpha
                        }
                        .background(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.22f to toolbarFallbackSurfaceColor.copy(alpha = 0.56f),
                                0.72f to toolbarFallbackSurfaceColor.copy(alpha = 0.78f),
                                1f to toolbarFallbackSurfaceColor.copy(alpha = 0.88f)
                            )
                        )
                        .onSizeChanged { size ->
                            if (size.height > 0 && size.height != toolbarHeightPx) {
                                val prevH = toolbarHeightPx
                                val wasCollapsed = prevH > 0 && hiddenOffsetState.floatValue >= prevH - 2f
                                toolbarHeightPx = size.height
                                if (wasCollapsed) {
                                    applyToolbarOffset(size.height.toFloat())
                                } else if (hiddenOffsetState.floatValue > size.height.toFloat()) {
                                    applyToolbarOffset(size.height.toFloat())
                                }
                            }
                        }
                ) {
                    renderToolbarContent()
                }
            }

            BrowserFindBarOverlay(
                visible = !hideChrome && findBarOpen,
                query = findQuery,
                matchText = findMatchText,
                hapticsEnabled = hapticsEnabled,
                onQueryChange = onFindQueryChange,
                onPrev = onFindPrev,
                onNext = onFindNext,
                onClose = onCloseFindBar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            )
        }

        if (!hideChrome && !dynamicOverlayMode && !hideBottomToolbarForIme && !findBarOpen) {
            RufoxTranslationBanner(
                state = translationState,
                visible = !findBarOpen,
                hapticsEnabled = hapticsEnabled,
                onOpenSheet = onOpenTranslateSheet,
                onRestore = onRestoreTranslation,
                onRetry = onRetryTranslation,
                onDismiss = onDismissTranslationBanner
            )
            Surface(
                color = toolbarFallbackSurfaceColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        if (size.height > 0 && size.height != toolbarHeightPx) {
                            toolbarHeightPx = size.height
                            emitVisibleToolbarHeight(0f)
                        }
                    }
            ) {
                renderToolbarContent()
            }
        }
    }
}

@Composable
private fun BrowserFindBarOverlay(
    visible: Boolean,
    query: String,
    matchText: String,
    hapticsEnabled: Boolean,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(RufoxMotion.emphasizedSpec(220)) { it / 2 } + fadeIn(RufoxMotion.effectsSpec(160)),
        exit = slideOutVertically(RufoxMotion.effectsSpec(140)) { it / 2 } + fadeOut(RufoxMotion.effectsSpec(110)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            BrowserFindBar(
                query = query,
                matchText = matchText,
                hapticsEnabled = hapticsEnabled,
                onQueryChange = onQueryChange,
                onPrev = onPrev,
                onNext = onNext,
                onClose = onClose
            )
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
    val glass = LocalRufoxColors.current.glass
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RufoxAdaptiveGlassSurface(
            shape = CircleShape,
            tintColor = glass.adaptiveUrlBarBg,
            shadowElevation = 10.dp,
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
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
        }
        RufoxAdaptiveGlassSurface(
            shape = CircleShape,
            tintColor = glass.adaptiveUrlBarBg,
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(42.dp)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onPrev()
                }
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Предыдущее", tint = MaterialTheme.colorScheme.onSurface)
        }
        RufoxAdaptiveGlassSurface(
            shape = CircleShape,
            tintColor = glass.adaptiveUrlBarBg,
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(42.dp)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onNext()
                }
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Следующее", tint = MaterialTheme.colorScheme.onSurface)
        }
        RufoxAdaptiveGlassSurface(
            shape = CircleShape,
            tintColor = glass.adaptiveUrlBarBg,
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(42.dp)
                .clickable {
                    RufoxHaptics.tap(view, hapticsEnabled)
                    onClose()
                }
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Закрыть поиск", tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun BrowserTabGroupStrip(
    group: RufoxTabGroup?,
    groupTabs: List<RufoxTab>,
    activeTabId: String?,
    hapticsEnabled: Boolean,
    onOpenGroupMenu: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddTabInGroup: () -> Unit
) {
    val view = LocalView.current
    val glass = LocalRufoxColors.current.glass
    val stripBg by animateColorAsState(
        targetValue = glass.adaptiveUrlBarBg,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "groupStripGlassBg"
    )
    val specularColor by animateColorAsState(
        targetValue = glass.specularHighlight,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "groupStripGlassSpecular"
    )
    val glowColor by animateColorAsState(
        targetValue = glass.innerGlowColor,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "groupStripGlassGlow"
    )
    val visible = group != null && groupTabs.isNotEmpty()
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(RufoxMotion.fastSpatialSpec()) + fadeIn(RufoxMotion.effectsSpec(140)),
        exit = shrinkVertically(RufoxMotion.effectsSpec(130)) + fadeOut(RufoxMotion.effectsSpec(100))
    ) {
        val currentGroup = group ?: return@AnimatedVisibility
        val groupRingColor = MaterialTheme.colorScheme.primary
        val activeBadgeBg = MaterialTheme.colorScheme.primary
        val activeBadgeFg = MaterialTheme.colorScheme.onPrimary
        RufoxAdaptiveGlassSurface(
            shape = CircleShape,
            tintColor = stripBg,
            specularColor = specularColor,
            specularAlpha = glass.specularAlpha,
            innerGlowColor = glowColor,
            innerGlowAlpha = glass.innerGlowAlpha,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val openFolderInt = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .rufoxPressScale(openFolderInt, pressedScale = 0.9f)
                        .clip(CircleShape)
                        .clickable(interactionSource = openFolderInt, indication = null) {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onOpenGroupMenu()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = currentGroup.title,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupTabs.forEach { tab ->
                        key(tab.id) {
                            val isSelected = tab.id == activeTabId
                            val pillInteraction = remember { MutableInteractionSource() }
                            var stableUrl by remember(tab.id) { mutableStateOf(tab.url) }
                            if (tab.url.isNotBlank() && tab.url != "about:blank") {
                                stableUrl = tab.url
                            }
                            val fallbackChars = remember(stableUrl, tab.title) {
                                val host = RufoxUrlResolver.extractHost(stableUrl).removePrefix("www.")
                                val cleanTitle = tab.title.takeUnless {
                                    it.isBlank() || it.equals("about:blank", ignoreCase = true)
                                }.orEmpty()
                                (host.ifBlank { cleanTitle }).take(2)
                            }
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .rufoxPressScale(pillInteraction, pressedScale = 0.92f),
                                contentAlignment = Alignment.Center
                            ) {
                                val baseCircle = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(glass.adaptiveUrlBarChipBg)
                                val circleMod = if (isSelected) {
                                    baseCircle.border(2.dp, groupRingColor, CircleShape)
                                } else {
                                    baseCircle
                                }
                                Box(
                                    modifier = circleMod.clickable(
                                        interactionSource = pillInteraction,
                                        indication = null
                                    ) {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        if (!isSelected) {
                                            onSelectTab(tab.id)
                                        }
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    RufoxFaviconIcon(
                                        url = stableUrl,
                                        fallbackText = fallbackChars,
                                        fallbackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        size = 22.dp,
                                        cornerRadius = 11.dp
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(activeBadgeBg)
                                            .clickable {
                                                RufoxHaptics.confirm(view, hapticsEnabled)
                                                onCloseTab(tab.id)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Закрыть вкладку",
                                            tint = activeBadgeFg,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val addInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .rufoxPressScale(addInteraction, pressedScale = 0.92f)
                        .clip(CircleShape)
                        .background(glass.adaptiveAddBg)
                        .clickable(interactionSource = addInteraction, indication = null) {
                            RufoxHaptics.confirm(view, hapticsEnabled)
                            onAddTabInGroup()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Новая вкладка в группе",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowserSingleRowRibbon(
    activeTab: RufoxTab?,
    activeContainer: RufoxContainer?,
    tabCount: Int,
    privateTabCount: Int,
    swipeEnabled: Boolean,
    canSwipePrevTab: Boolean,
    canSwipeNextTab: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float?,
    newTabMenuOpen: Boolean,
    hapticsEnabled: Boolean,
    onOpenNewTab: () -> Unit,
    onLongPressNewTab: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onOpenAddressEdit: () -> Unit,
    onLongPressAddressBar: () -> Unit,
    onOpenDownloads: () -> Unit,
    onSwipeTab: (Int) -> TabSwipeOutcome,
    onOpenTabs: () -> Unit,
    onLongPressTabs: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val view = LocalView.current
    val glass = LocalRufoxColors.current.glass
    val addInt = remember { MutableInteractionSource() }
    val tabsInt = remember { MutableInteractionSource() }
    val menuInt = remember { MutableInteractionSource() }
    val rightShape = remember {
        RoundedCornerShape(topStart = 15.dp, bottomStart = 15.dp, topEnd = 23.dp, bottomEnd = 23.dp)
    }
    val addShape = remember { RoundedCornerShape(15.dp) }

    val capsuleBg by animateColorAsState(
        targetValue = glass.adaptiveUrlBarBg,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "browserCapsuleBg"
    )
    val addBg by animateColorAsState(
        targetValue = if (newTabMenuOpen) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)
        } else {
            glass.adaptiveAddBg
        },
        animationSpec = RufoxMotion.effectsSpec(180),
        label = "browserAddBg"
    )
    val addFg by animateColorAsState(
        targetValue = if (newTabMenuOpen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
        animationSpec = RufoxMotion.effectsSpec(180),
        label = "browserAddFg"
    )
    val specularColor by animateColorAsState(
        targetValue = glass.specularHighlight,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "browserSpecular"
    )
    val glowColor by animateColorAsState(
        targetValue = glass.innerGlowColor,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "browserGlow"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UrlCapsuleWithOutlineProgress(
            tab = activeTab,
            container = activeContainer,
            capsuleBg = capsuleBg,
            specularColor = specularColor,
            glowColor = glowColor,
            swipeEnabled = swipeEnabled,
            canSwipePrevTab = canSwipePrevTab,
            canSwipeNextTab = canSwipeNextTab,
            activeDownloadCount = activeDownloadCount,
            activeDownloadProgress = activeDownloadProgress,
            hapticsEnabled = hapticsEnabled,
            onOpenSiteInfo = onOpenSiteInfo,
            onOpenAddressEdit = onOpenAddressEdit,
            onLongPressAddressBar = onLongPressAddressBar,
            onOpenDownloads = onOpenDownloads,
            onSwipeTab = onSwipeTab,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(6.dp))

        RufoxAdaptiveGlassSurface(
            shape = addShape,
            tintColor = addBg,
            specularColor = specularColor,
            specularAlpha = if (newTabMenuOpen) 0.54f else glass.specularAlpha,
            innerGlowColor = glowColor,
            innerGlowAlpha = if (newTabMenuOpen) 0.24f else glass.innerGlowAlpha,
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(width = 44.dp, height = 46.dp)
                .rufoxPressScale(addInt, pressedScale = 0.94f)
                .combinedClickable(
                    interactionSource = addInt,
                    indication = null,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onOpenNewTab()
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
                tint = addFg,
                modifier = Modifier.size(21.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        RufoxAdaptiveGlassSurface(
            shape = rightShape,
            tintColor = capsuleBg,
            specularColor = specularColor,
            specularAlpha = glass.specularAlpha,
            innerGlowColor = glowColor,
            innerGlowAlpha = glass.innerGlowAlpha,
            shadowElevation = 10.dp,
            modifier = Modifier.height(46.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 46.dp)
                        .rufoxPressScale(tabsInt, pressedScale = 0.93f)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            interactionSource = tabsInt,
                            indication = null,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onOpenTabs()
                            },
                            onLongClick = {
                                RufoxHaptics.longPress(view, hapticsEnabled)
                                onLongPressTabs()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        activeTab?.isPrivate == true -> RufoxTabCountIcon(
                            count = privateTabCount,
                            tint = MaterialTheme.colorScheme.onSurface,
                            showPrivateBadge = true
                        )
                        activeContainer != null -> Icon(
                            imageVector = RufoxIcons.Container,
                            contentDescription = "Вкладки контейнера",
                            tint = Color(activeContainer.colorArgb),
                            modifier = Modifier.size(20.dp)
                        )
                        else -> RufoxTabCountIcon(
                            count = tabCount,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 46.dp)
                        .rufoxPressScale(menuInt, pressedScale = 0.93f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(interactionSource = menuInt, indication = null) {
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
        }
    }
}

@Composable
private fun UrlCapsuleWithOutlineProgress(
    tab: RufoxTab?,
    container: RufoxContainer?,
    capsuleBg: Color,
    specularColor: Color,
    glowColor: Color,
    swipeEnabled: Boolean,
    canSwipePrevTab: Boolean,
    canSwipeNextTab: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float?,
    hapticsEnabled: Boolean,
    onOpenSiteInfo: () -> Unit,
    onOpenAddressEdit: () -> Unit,
    onLongPressAddressBar: () -> Unit,
    onOpenDownloads: () -> Unit,
    onSwipeTab: (Int) -> TabSwipeOutcome,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    val boundaryDetentPx = with(density) { 28.dp.toPx() }
    val maxSwipeVisualPx = with(density) { 26.dp.toPx() }
    val maxBoundaryVisualPx = with(density) { 8.dp.toPx() }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    var crossedDetent by remember { mutableStateOf(false) }
    var crossedBoundaryWall by remember { mutableStateOf(false) }
    var lastSwipeDirection by remember { mutableIntStateOf(1) }
    val capsuleShiftAnim = remember { Animatable(0f) }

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

    val currentCanPrev by rememberUpdatedState(canSwipePrevTab)
    val currentCanNext by rememberUpdatedState(canSwipeNextTab)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnSwipe by rememberUpdatedState(onSwipeTab)

    val swipeModifier = if (swipeEnabled) {
        Modifier.pointerInput(swipeEnabled, swipeThresholdPx, boundaryDetentPx) {
            detectHorizontalDragGestures(
                onDragStart = {
                    dragAccumulated = 0f
                    crossedDetent = false
                    crossedBoundaryWall = false
                },
                onDragEnd = {
                    val delta = when {
                        dragAccumulated > swipeThresholdPx -> -1
                        dragAccumulated < -swipeThresholdPx -> 1
                        else -> 0
                    }
                    val blockedEnd = (dragAccumulated > boundaryDetentPx && !currentCanPrev) ||
                        (dragAccumulated < -boundaryDetentPx && !currentCanNext)
                    val alreadyWallBuzzed = crossedBoundaryWall
                    dragAccumulated = 0f
                    crossedDetent = false
                    crossedBoundaryWall = false
                    if (blockedEnd) {
                        if (!alreadyWallBuzzed) {
                            RufoxHaptics.boundary(view, currentHaptics)
                        }
                    } else if (delta != 0) {
                        lastSwipeDirection = delta
                        when (currentOnSwipe(delta)) {
                            TabSwipeOutcome.REACHED_BOUNDARY,
                            TabSwipeOutcome.AT_BOUNDARY -> RufoxHaptics.boundary(view, currentHaptics)
                            TabSwipeOutcome.SWITCHED -> RufoxHaptics.confirm(view, currentHaptics)
                            TabSwipeOutcome.NONE -> Unit
                        }
                    }
                    scope.launch {
                        capsuleShiftAnim.animateTo(0f, RufoxMotion.fastSpatialSpec())
                    }
                },
                onDragCancel = {
                    dragAccumulated = 0f
                    crossedDetent = false
                    crossedBoundaryWall = false
                    scope.launch {
                        capsuleShiftAnim.animateTo(0f, RufoxMotion.fastSpatialSpec())
                    }
                },
                onHorizontalDrag = { _, dragAmount ->
                    dragAccumulated += dragAmount
                    val blockedDir = (dragAccumulated > 0f && !currentCanPrev) ||
                        (dragAccumulated < 0f && !currentCanNext)
                    if (blockedDir) {
                        crossedDetent = false
                        val nowWall = abs(dragAccumulated) >= boundaryDetentPx
                        if (nowWall && !crossedBoundaryWall) {
                            crossedBoundaryWall = true
                            RufoxHaptics.boundary(view, currentHaptics)
                        } else if (!nowWall && crossedBoundaryWall) {
                            crossedBoundaryWall = false
                        }
                        val damped = (dragAccumulated * 0.10f).coerceIn(-maxBoundaryVisualPx, maxBoundaryVisualPx)
                        scope.launch { capsuleShiftAnim.snapTo(damped) }
                    } else {
                        crossedBoundaryWall = false
                        val nowCrossed = abs(dragAccumulated) >= swipeThresholdPx
                        if (nowCrossed && !crossedDetent) {
                            crossedDetent = true
                            RufoxHaptics.tap(view, currentHaptics)
                        } else if (!nowCrossed && crossedDetent) {
                            crossedDetent = false
                        }
                        val damped = (dragAccumulated * 0.28f).coerceIn(-maxSwipeVisualPx, maxSwipeVisualPx)
                        scope.launch { capsuleShiftAnim.snapTo(damped) }
                    }
                }
            )
        }
    } else {
        Modifier
    }

    val shiftPx = capsuleShiftAnim.value
    val showPrevHint = shiftPx > 0f && canSwipePrevTab
    val showNextHint = shiftPx < 0f && canSwipeNextTab
    val swipeHintAlpha = if (showPrevHint || showNextHint) {
        (abs(shiftPx) / (maxSwipeVisualPx * 0.65f)).coerceIn(0f, 1f)
    } else {
        0f
    }

    val capsuleShape = remember {
        RoundedCornerShape(
            topStart = 23.dp,
            bottomStart = 23.dp,
            topEnd = 15.dp,
            bottomEnd = 15.dp
        )
    }
    RufoxAdaptiveGlassSurface(
        shape = capsuleShape,
        tintColor = capsuleBg,
        specularColor = specularColor,
        specularAlpha = ext.glass.specularAlpha,
        innerGlowColor = glowColor,
        innerGlowAlpha = ext.glass.innerGlowAlpha,
        shadowElevation = 10.dp,
        modifier = modifier.height(46.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    val strokePx = 2.dp.toPx()
                    val half = strokePx / 2f
                    val leftR = (23.dp.toPx() - half).coerceAtLeast(2f)
                    val rightR = (15.dp.toPx() - half).coerceAtLeast(2f)
                    val radii = floatArrayOf(leftR, leftR, rightR, rightR, rightR, rightR, leftR, leftR)
                    val rect = RectF(half, half, size.width - half, size.height - half)
                    if (containerColor != null && progressAlpha < 0.05f) {
                        val staticPath = android.graphics.Path().apply {
                            addRoundRect(rect, radii, android.graphics.Path.Direction.CW)
                        }
                        drawPath(
                            path = staticPath.asComposePath(),
                            color = containerColor.copy(alpha = 0.72f),
                            style = Stroke(width = strokePx)
                        )
                    }
                    if (progressAlpha > 0.01f && smoothFraction > 0.01f) {
                        val fullPath = android.graphics.Path().apply {
                            addRoundRect(rect, radii, android.graphics.Path.Direction.CW)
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
                .padding(start = 7.dp, end = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val shieldInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .rufoxPressScale(shieldInteraction, pressedScale = 0.94f)
                        .clip(CircleShape)
                        .background(
                            containerColor?.copy(alpha = 0.22f)
                                ?: ext.glass.adaptiveUrlBarChipBg
                        )
                        .clickable(interactionSource = shieldInteraction, indication = null) {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onOpenSiteInfo()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (tab?.isSecure == true) Icons.Rounded.Shield else Icons.Rounded.Lock,
                        contentDescription = "Сведения о сайте",
                        tint = when {
                            tab?.isSecure == false -> ext.warn
                            containerColor != null -> containerColor
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clipToBounds()
                        .combinedClickable(
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onOpenAddressEdit()
                            },
                            onLongClick = {
                                RufoxHaptics.longPress(view, hapticsEnabled)
                                onLongPressAddressBar()
                            }
                        )
                        .padding(horizontal = 3.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    AnimatedContent(
                        targetState = Triple(tab?.id.orEmpty(), prefix, rootDomain),
                        contentKey = { it.first },
                        transitionSpec = { RufoxMotion.tabSwipeContentTransition(lastSwipeDirection) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationX = shiftPx
                            },
                        label = "rufoxUrlSwipeText"
                    ) { (_, pfx, dom) ->
                        Text(
                            text = buildAnnotatedString {
                                if (pfx.isNotEmpty()) {
                                    withStyle(SpanStyle(color = ext.urlMuted, fontWeight = FontWeight.Normal)) {
                                        append(pfx)
                                    }
                                }
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)) {
                                    append(dom)
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (swipeHintAlpha > 0.05f && showPrevHint) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(22.dp)
                                .graphicsLayer {
                                    alpha = swipeHintAlpha
                                    scaleX = 0.8f + 0.2f * swipeHintAlpha
                                    scaleY = 0.8f + 0.2f * swipeHintAlpha
                                }
                                .clip(CircleShape)
                                .background(if (crossedDetent) ext.primarySoft else capsuleBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = if (crossedDetent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    if (swipeHintAlpha > 0.05f && showNextHint) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(22.dp)
                                .graphicsLayer {
                                    alpha = swipeHintAlpha
                                    scaleX = 0.8f + 0.2f * swipeHintAlpha
                                    scaleY = 0.8f + 0.2f * swipeHintAlpha
                                }
                                .clip(CircleShape)
                                .background(if (crossedDetent) ext.primarySoft else capsuleBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = if (crossedDetent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                if (activeDownloadCount > 0) {
                    val dlInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .rufoxPressScale(dlInteraction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.primarySoft)
                            .clickable(interactionSource = dlInteraction, indication = null) {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onOpenDownloads()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        RufoxAnimatedDownloadIcon(
                            progress = activeDownloadProgress,
                            tint = MaterialTheme.colorScheme.primary,
                            size = 18.dp
                        )
                    }
                }
            }
        }
    }
}
