package org.rufox.next.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class RufoxNoticeTone {
    NEUTRAL,
    OK,
    WARN,
    ERROR,
    PROGRESS
}

data class RufoxFloatingNotice(
    val id: Long,
    val message: String,
    val tone: RufoxNoticeTone = RufoxNoticeTone.NEUTRAL,
    val icon: ImageVector? = null,
    val actionLabel: String? = null,
    val durationMillis: Long = 3200L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val expiresAtMillis: Long = 0L,
    val onAction: (() -> Unit)? = null
)

@Composable
fun RufoxFloatingToastCapsule(
    visible: Boolean,
    contentKey: Any?,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val glass = LocalRufoxColors.current.glass
    val dismissThresholdXPx = with(density) { 68.dp.toPx() }
    val dismissThresholdYPx = with(density) { 42.dp.toPx() }

    var lastValidKey by remember { mutableStateOf<Any?>(null) }
    if (contentKey != null) {
        lastValidKey = contentKey
    }
    val swipeOffsetX = remember(lastValidKey) { Animatable(0f) }
    val swipeOffsetY = remember(lastValidKey) { Animatable(0f) }
    var crossedDetent by remember(lastValidKey) { mutableStateOf(false) }
    var dismissedBySwipe by remember(lastValidKey) { mutableStateOf(false) }
    val capsuleShape = remember { RoundedCornerShape(24.dp) }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(RufoxMotion.emphasizedSpec(320)) { it } + fadeIn(RufoxMotion.effectsSpec(240)),
        exit = if (dismissedBySwipe) {
            fadeOut(tween(1))
        } else {
            slideOutVertically(RufoxMotion.effectsSpec(220)) { it } + fadeOut(RufoxMotion.effectsSpec(180))
        },
        modifier = modifier
    ) {
        RufoxAdaptiveGlassSurface(
            shape = capsuleShape,
            tintColor = glass.popoverTint,
            specularColor = glass.specularHighlight,
            specularAlpha = glass.specularAlpha,
            innerGlowColor = glass.innerGlowColor,
            innerGlowAlpha = glass.innerGlowAlpha,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val sx = swipeOffsetX.value
                    val sy = swipeOffsetY.value
                    translationX = sx
                    translationY = sy
                    val alphaX = (1f - abs(sx) / (dismissThresholdXPx * 2.4f)).coerceIn(0f, 1f)
                    val alphaY = (1f - sy.coerceAtLeast(0f) / (dismissThresholdYPx * 2.4f)).coerceIn(0f, 1f)
                    alpha = if (dismissedBySwipe) 0f else minOf(alphaX, alphaY)
                }
                .pointerInput(lastValidKey, dismissThresholdXPx, dismissThresholdYPx, hapticsEnabled) {
                    var dragAxis = 0
                    detectDragGestures(
                        onDragStart = { dragAxis = 0 },
                        onDragEnd = {
                            val finalX = swipeOffsetX.value
                            val finalY = swipeOffsetY.value
                            crossedDetent = false
                            when {
                                dragAxis == 1 && abs(finalX) >= dismissThresholdXPx -> {
                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                    scope.launch {
                                        val exitTarget = if (finalX > 0f) dismissThresholdXPx * 4f else -dismissThresholdXPx * 4f
                                        swipeOffsetX.animateTo(exitTarget, RufoxMotion.effectsSpec(170))
                                        dismissedBySwipe = true
                                        onDismiss()
                                    }
                                }
                                dragAxis == 2 && finalY >= dismissThresholdYPx -> {
                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                    scope.launch {
                                        swipeOffsetY.animateTo(dismissThresholdYPx * 3.5f, RufoxMotion.effectsSpec(170))
                                        dismissedBySwipe = true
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
fun RufoxFloatingNoticeBanner(
    notice: RufoxFloatingNotice?,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var cachedNotice by remember { mutableStateOf<RufoxFloatingNotice?>(null) }
    if (notice != null) {
        cachedNotice = notice
    }

    LaunchedEffect(notice?.id, notice?.expiresAtMillis) {
        val active = notice ?: return@LaunchedEffect
        if (active.expiresAtMillis > 0L) {
            val remaining = (active.expiresAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(remaining)
            onDismiss()
        }
    }

    val displayed = notice ?: cachedNotice
    RufoxFloatingToastCapsule(
        visible = notice != null,
        contentKey = notice?.id,
        hapticsEnabled = hapticsEnabled,
        onDismiss = onDismiss,
        modifier = modifier
    ) {
        val current = displayed ?: return@RufoxFloatingToastCapsule
        val (badgeBg, badgeFg, defaultIcon) = when (current.tone) {
            RufoxNoticeTone.OK -> Triple(ext.okSoft, ext.ok, Icons.Rounded.Check)
            RufoxNoticeTone.WARN -> Triple(ext.warnSoft, ext.warn, Icons.Rounded.Warning)
            RufoxNoticeTone.ERROR -> Triple(ext.dangerSoft, ext.danger, Icons.Rounded.ErrorOutline)
            RufoxNoticeTone.PROGRESS -> Triple(ext.primarySoft, MaterialTheme.colorScheme.primary, Icons.Rounded.Info)
            RufoxNoticeTone.NEUTRAL -> Triple(ext.primarySoft, MaterialTheme.colorScheme.primary, Icons.Rounded.Info)
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            if (current.tone == RufoxNoticeTone.PROGRESS) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = badgeFg,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = current.icon ?: defaultIcon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        AnimatedContent(
            targetState = current.message,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            modifier = Modifier.weight(1f),
            label = "rufoxNoticeText"
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val actionLabel = current.actionLabel
        val actionCallback = current.onAction
        if (!actionLabel.isNullOrBlank() && actionCallback != null) {
            val actionInt = remember(current.id) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .rufoxPressScale(actionInt, pressedScale = 0.94f)
                    .clip(CircleShape)
                    .background(ext.primarySoft)
                    .clickable(interactionSource = actionInt, indication = null) {
                        RufoxHaptics.confirm(view, hapticsEnabled)
                        onDismiss()
                        actionCallback()
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}
