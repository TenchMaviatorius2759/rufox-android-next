package org.rufox.next.feature.browser

import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxAnimatedDownloadIcon
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxTabCountIcon
import org.rufox.next.core.design.rufoxFadeAbove
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.gecko.RufoxGeckoCaptureHandle
import org.rufox.next.core.gecko.RufoxGeckoSurface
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
    activeGroup: RufoxTabGroup? = null,
    activeGroupTabs: List<RufoxTab> = emptyList(),
    containers: List<RufoxContainer>,
    tabCount: Int,
    swipeEnabled: Boolean,
    canSwipePrevTab: Boolean = false,
    canSwipeNextTab: Boolean = false,
    collapseToolbarOnScroll: Boolean = true,
    activeScrollY: Int = 0,
    isActiveBrowserRoute: Boolean = true,
    settledImeBottomPx: Int = 0,
    surfaceColorArgb: Int = 0xFF15141A.toInt(),
    activeDownloadCount: Int = 0,
    activeDownloadProgress: Float? = null,
    hapticsEnabled: Boolean,
    isFullscreen: Boolean = false,
    isInPipMode: Boolean = false,
    darkSitesActive: Boolean = false,
    awaitingFirstPaint: Boolean = false,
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
    onGoBack: () -> Unit,
    onLongPressBack: () -> Unit = {},
    onGoForward: () -> Unit,
    onLongPressForward: () -> Unit = {},
    onReloadOrStop: () -> Unit,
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
    val hiddenAnim = remember { Animatable(0f) }
    var isDraggingToolbar by remember { mutableStateOf(false) }
    var prevScrollY by remember { mutableIntStateOf(0) }

    val canCollapse = dynamicOverlayMode && !findBarOpen && toolbarHeightPx > 0

    LaunchedEffect(activeTab?.id, activeTab?.isPrivate, dynamicOverlayMode) {
        isDraggingToolbar = false
        prevScrollY = 0
        if (hiddenAnim.value != 0f) {
            hiddenAnim.snapTo(0f)
        }
    }

    LaunchedEffect(activeTab?.url, findBarOpen, collapseToolbarOnScroll, hideChrome, isExtensionOrInternalPage, hideBottomToolbarForIme) {
        isDraggingToolbar = false
        prevScrollY = activeScrollY
        if (hiddenAnim.value != 0f) {
            hiddenAnim.animateTo(0f, tween(durationMillis = 280, easing = RufoxMotion.emphasizedDecelerate))
        }
    }

    LaunchedEffect(toolbarHeightPx) {
        if (!isDraggingToolbar && toolbarHeightPx > 0 && hiddenAnim.value > toolbarHeightPx.toFloat()) {
            hiddenAnim.snapTo(0f)
        }
    }

    LaunchedEffect(activeScrollY, canCollapse, isDraggingToolbar) {
        if (!canCollapse) {
            prevScrollY = activeScrollY
            if (hiddenAnim.value != 0f) {
                hiddenAnim.snapTo(0f)
            }
            return@LaunchedEffect
        }
        if (!isDraggingToolbar && prevScrollY > 24 && activeScrollY <= 4 && hiddenAnim.targetValue != 0f) {
            hiddenAnim.animateTo(0f, tween(durationMillis = 300, easing = RufoxMotion.emphasizedDecelerate))
        }
        prevScrollY = activeScrollY
    }

    val effectiveHiddenPx = if (canCollapse) {
        hiddenAnim.value.coerceIn(0f, toolbarHeightPx.toFloat().coerceAtLeast(0f))
    } else {
        0f
    }

    val visibleFraction = if (canCollapse && toolbarHeightPx > 0) {
        (1f - effectiveHiddenPx / toolbarHeightPx.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }
    val geckoDynamicMaxHeight = if (dynamicOverlayMode && toolbarHeightPx > 0) toolbarHeightPx else 0
    val geckoVerticalClipping = if (dynamicOverlayMode && toolbarHeightPx > 0) {
        -effectiveHiddenPx.roundToInt().coerceIn(0, toolbarHeightPx)
    } else {
        0
    }
    val toolbarSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest

    val renderToolbarContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                canGoBack = activeTab?.canGoBack ?: false,
                tabCount = tabCount,
                swipeEnabled = swipeEnabled,
                canSwipePrevTab = canSwipePrevTab,
                canSwipeNextTab = canSwipeNextTab,
                activeDownloadCount = activeDownloadCount,
                activeDownloadProgress = activeDownloadProgress,
                hapticsEnabled = hapticsEnabled,
                onGoBack = onGoBack,
                onLongPressBack = onLongPressBack,
                onOpenNewTab = onOpenNewTab,
                onLongPressNewTab = onLongPressNewTab,
                onOpenSiteInfo = onOpenSiteInfo,
                onOpenAddressEdit = onOpenAddressEdit,
                onLongPressAddressBar = onLongPressAddressBar,
                onOpenDownloads = onOpenDownloads,
                onReloadOrStop = onReloadOrStop,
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
            Spacer(modifier = Modifier.statusBarsPadding())
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
        ) {
            RufoxGeckoSurface(
                session = activeSession,
                surfaceColorArgb = if (hideChrome) 0xFF000000.toInt() else surfaceColorArgb,
                dynamicToolbarMaxHeightPx = geckoDynamicMaxHeight,
                verticalClippingPx = geckoVerticalClipping,
                collapseOnScroll = canCollapse,
                captureHandle = captureHandle,
                onVerticalDragDelta = { deltaPx ->
                    if (canCollapse) {
                        val maxH = toolbarHeightPx.toFloat()
                        isDraggingToolbar = true
                        val next = (hiddenAnim.value + deltaPx).coerceIn(0f, maxH)
                        scope.launch { hiddenAnim.snapTo(next) }
                    }
                },
                onVerticalDragEnd = { lastDeltaY ->
                    if (canCollapse) {
                        isDraggingToolbar = false
                        val maxH = toolbarHeightPx.toFloat()
                        val cur = hiddenAnim.value
                        val snapTarget = when {
                            lastDeltaY > 2.5f && cur > maxH * 0.22f -> maxH
                            lastDeltaY < -2.5f && cur < maxH * 0.78f -> 0f
                            cur >= maxH * 0.5f -> maxH
                            else -> 0f
                        }
                        scope.launch {
                            hiddenAnim.animateTo(
                                snapTarget,
                                tween(durationMillis = 300, easing = RufoxMotion.emphasizedDecelerate)
                            )
                        }
                    } else {
                        isDraggingToolbar = false
                        scope.launch {
                            hiddenAnim.animateTo(0f, tween(durationMillis = 280, easing = RufoxMotion.emphasizedDecelerate))
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = darkSitesActive && awaitingFirstPaint && !hideChrome && !isExtensionOrInternalPage,
                enter = EnterTransition.None,
                exit = fadeOut(RufoxMotion.effectsSpec(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(surfaceColorArgb))
                )
            }

            if (dynamicOverlayMode) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = effectiveHiddenPx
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
                    Surface(
                        color = toolbarSurfaceColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                if (size.height > 0) {
                                    toolbarHeightPx = size.height
                                }
                            }
                            .rufoxFadeAbove(
                                color = toolbarSurfaceColor,
                                height = 20.dp,
                                alpha = 0.72f * visibleFraction
                            )
                    ) {
                        renderToolbarContent()
                    }
                }
            }

            BrowserFindBarOverlay(
                visible = !hideChrome && findBarOpen,
                surfaceColor = toolbarSurfaceColor,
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
                color = toolbarSurfaceColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                renderToolbarContent()
            }
        }
    }
}

@Composable
private fun BrowserFindBarOverlay(
    visible: Boolean,
    surfaceColor: Color,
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
        Surface(
            color = surfaceColor,
            modifier = Modifier.fillMaxWidth()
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
    val ext = LocalRufoxColors.current
    val visible = group != null && groupTabs.isNotEmpty()
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(RufoxMotion.fastSpatialSpec()) + fadeIn(RufoxMotion.effectsSpec(140)),
        exit = shrinkVertically(RufoxMotion.effectsSpec(130)) + fadeOut(RufoxMotion.effectsSpec(100))
    ) {
        val currentGroup = group ?: return@AnimatedVisibility
        val groupColor = Color(currentGroup.colorArgb)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val groupChipInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .rufoxPressScale(groupChipInteraction, pressedScale = 0.94f)
                    .clip(CircleShape)
                    .background(groupColor.copy(alpha = 0.18f))
                    .clickable(interactionSource = groupChipInteraction, indication = null) {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onOpenGroupMenu()
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(groupColor)
                )
                Text(
                    text = currentGroup.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 96.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                groupTabs.forEach { tab ->
                    val isSelected = tab.id == activeTabId
                    val pillInteraction = remember { MutableInteractionSource() }
                    val hostLabel = remember(tab.url, tab.title) {
                        tab.title.takeIf { it.isNotBlank() && it != "Новая вкладка" }
                            ?: RufoxUrlResolver.extractHost(tab.url).removePrefix("www.").ifBlank { "Вкладка" }
                    }
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .rufoxPressScale(pillInteraction, pressedScale = 0.94f)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .clickable(interactionSource = pillInteraction, indication = null) {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                if (!isSelected) {
                                    onSelectTab(tab.id)
                                }
                            }
                            .padding(horizontal = if (isSelected) 8.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RufoxFaviconIcon(
                            url = tab.url,
                            fallbackText = hostLabel.take(2),
                            fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            size = 20.dp,
                            cornerRadius = 6.dp
                        )
                        if (isSelected) {
                            Text(
                                text = hostLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 88.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        onCloseTab(tab.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрыть вкладку",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            val addInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .rufoxPressScale(addInteraction, pressedScale = 0.92f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(interactionSource = addInteraction, indication = null) {
                        RufoxHaptics.confirm(view, hapticsEnabled)
                        onAddTabInGroup()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Новая вкладка в группе",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun BrowserSingleRowRibbon(
    activeTab: RufoxTab?,
    activeContainer: RufoxContainer?,
    canGoBack: Boolean,
    tabCount: Int,
    swipeEnabled: Boolean,
    canSwipePrevTab: Boolean,
    canSwipeNextTab: Boolean,
    activeDownloadCount: Int,
    activeDownloadProgress: Float?,
    hapticsEnabled: Boolean,
    onGoBack: () -> Unit,
    onLongPressBack: () -> Unit,
    onOpenNewTab: () -> Unit,
    onLongPressNewTab: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onOpenAddressEdit: () -> Unit,
    onLongPressAddressBar: () -> Unit,
    onOpenDownloads: () -> Unit,
    onReloadOrStop: () -> Unit,
    onSwipeTab: (Int) -> TabSwipeOutcome,
    onOpenTabs: () -> Unit,
    onLongPressTabs: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val backInt = remember { MutableInteractionSource() }
    val addInt = remember { MutableInteractionSource() }
    val tabsInt = remember { MutableInteractionSource() }
    val menuInt = remember { MutableInteractionSource() }
    val leftShape = RoundedCornerShape(topStart = 23.dp, bottomStart = 23.dp, topEnd = 12.dp, bottomEnd = 12.dp)
    val rightShape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 23.dp, bottomEnd = 23.dp)
    val urlLeadingRadius by animateDpAsState(
        targetValue = if (canGoBack) 12.dp else 23.dp,
        animationSpec = tween(durationMillis = 220, easing = RufoxMotion.emphasizedDecelerate),
        label = "urlLeadingRadius"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = canGoBack,
            enter = expandHorizontally(RufoxMotion.fastSpatialSpec()) + fadeIn(RufoxMotion.effectsSpec(160)),
            exit = shrinkHorizontally(RufoxMotion.effectsSpec(160)) + fadeOut(RufoxMotion.effectsSpec(120))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 46.dp)
                        .rufoxPressScale(backInt, pressedScale = 0.94f)
                        .clip(leftShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .combinedClickable(
                            interactionSource = backInt,
                            indication = null,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onGoBack()
                            },
                            onLongClick = {
                                RufoxHaptics.longPress(view, hapticsEnabled)
                                onLongPressBack()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
        }

        UrlCapsuleWithOutlineProgress(
            tab = activeTab,
            container = activeContainer,
            leadingCornerRadius = urlLeadingRadius,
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
            onReloadOrStop = onReloadOrStop,
            onSwipeTab = onSwipeTab,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(4.dp))

        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 46.dp)
                .rufoxPressScale(addInt, pressedScale = 0.94f)
                .clip(RoundedCornerShape(12.dp))
                .background(ext.primarySoft)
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
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Новая вкладка",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        Row(
            modifier = Modifier
                .height(46.dp)
                .clip(rightShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 2.dp),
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
                    activeTab?.isPrivate == true -> Icon(
                        imageVector = RufoxIcons.IncognitoMask,
                        contentDescription = "Вкладки Инкогнито",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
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

@Composable
private fun UrlCapsuleWithOutlineProgress(
    tab: RufoxTab?,
    container: RufoxContainer?,
    leadingCornerRadius: Dp = 12.dp,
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
    onReloadOrStop: () -> Unit,
    onSwipeTab: (Int) -> TabSwipeOutcome,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    val boundaryDetentPx = with(density) { 28.dp.toPx() }
    val maxSwipeVisualPx = with(density) { 64.dp.toPx() }
    val maxBoundaryVisualPx = with(density) { 22.dp.toPx() }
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
                        val damped = (dragAccumulated * 0.18f).coerceIn(-maxBoundaryVisualPx, maxBoundaryVisualPx)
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
                        val damped = (dragAccumulated * 0.42f).coerceIn(-maxSwipeVisualPx, maxSwipeVisualPx)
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

    val capsuleShape = RoundedCornerShape(
        topStart = leadingCornerRadius,
        bottomStart = leadingCornerRadius,
        topEnd = 12.dp,
        bottomEnd = 12.dp
    )
    Box(
        modifier = modifier
            .height(46.dp)
            .graphicsLayer {
                translationX = shiftPx
            }
            .clip(capsuleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .drawWithContent {
                drawContent()
                val strokePx = 2.dp.toPx()
                val half = strokePx / 2f
                val leftR = (leadingCornerRadius.toPx() - half).coerceAtLeast(2f)
                val rightR = (12.dp.toPx() - half).coerceAtLeast(2f)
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
            .padding(start = if (leadingCornerRadius > 16.dp) 7.dp else 5.dp, end = 5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val shieldInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .rufoxPressScale(shieldInteraction, pressedScale = 0.94f)
                    .clip(if (leadingCornerRadius > 16.dp) CircleShape else RoundedCornerShape(10.dp))
                    .background(
                        containerColor?.copy(alpha = 0.22f)
                            ?: MaterialTheme.colorScheme.surfaceContainerHigh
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

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                AnimatedContent(
                    targetState = Triple(tab?.id.orEmpty(), prefix, rootDomain),
                    contentKey = { it.first },
                    transitionSpec = { RufoxMotion.tabSwipeContentTransition(lastSwipeDirection) },
                    label = "rufoxUrlSwipeText"
                ) { (_, pfx, dom) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (swipeHintAlpha > 0.1f && shiftPx > 0f) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = swipeHintAlpha),
                                modifier = Modifier.size(14.dp)
                            )
                        }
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
                        if (swipeHintAlpha > 0.1f && shiftPx < 0f) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = swipeHintAlpha),
                                modifier = Modifier.size(14.dp)
                            )
                        }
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
            } else {
                val reloadInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .rufoxPressScale(reloadInteraction, pressedScale = 0.94f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(interactionSource = reloadInteraction, indication = null) {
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
}
