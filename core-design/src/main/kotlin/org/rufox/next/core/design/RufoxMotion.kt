package org.rufox.next.core.design

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.PathEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

object RufoxMotion {
    private const val PROGRESS_THRESHOLD = 0.35f
    const val DEFAULT_DURATION_MS = 300

    val emphasizedEasing: Easing = PathEasing(
        Path().apply {
            moveTo(0f, 0f)
            cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
            cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
        }
    )
    val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val emphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val spatialEasing = emphasizedDecelerate
    val effectsEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)

    private fun outgoingDuration(totalMillis: Int): Int {
        return (totalMillis * PROGRESS_THRESHOLD).toInt().coerceAtLeast(60)
    }

    private fun incomingDuration(totalMillis: Int): Int {
        return (totalMillis - outgoingDuration(totalMillis)).coerceAtLeast(90)
    }

    fun <T> effectsSpec(durationMillis: Int = 150) = tween<T>(
        durationMillis = durationMillis,
        easing = effectsEasing
    )

    fun <T> emphasizedSpec(durationMillis: Int = DEFAULT_DURATION_MS) = tween<T>(
        durationMillis = durationMillis,
        easing = emphasizedEasing
    )

    fun <T> spatialSpec() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> fastSpatialSpec() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun sharedAxisX(
        forward: Boolean,
        durationMillis: Int = DEFAULT_DURATION_MS
    ): ContentTransform {
        val outMs = outgoingDuration(durationMillis)
        val inMs = incomingDuration(durationMillis)
        val enterSlide = slideInHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = durationMillis, easing = emphasizedEasing)
        ) { fullWidth ->
            val shift = (fullWidth * 0.15f).toInt().coerceIn(32, 120)
            if (forward) shift else -shift
        }
        val exitSlide = slideOutHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = durationMillis, easing = emphasizedEasing)
        ) { fullWidth ->
            val shift = (fullWidth * 0.10f).toInt().coerceIn(22, 84)
            if (forward) -shift else shift
        }
        val enterFade = fadeIn(
            tween(durationMillis = inMs, delayMillis = outMs, easing = LinearOutSlowInEasing)
        )
        val exitFade = fadeOut(
            tween(durationMillis = outMs, easing = FastOutLinearInEasing)
        )
        return (enterSlide + enterFade) togetherWith (exitSlide + exitFade)
    }

    fun sharedAxisY(
        forward: Boolean,
        durationMillis: Int = DEFAULT_DURATION_MS
    ): ContentTransform {
        val outMs = outgoingDuration(durationMillis)
        val inMs = incomingDuration(durationMillis)
        val enterSlide = slideInVertically(
            animationSpec = tween<IntOffset>(durationMillis = durationMillis, easing = emphasizedEasing)
        ) { fullHeight ->
            val shift = (fullHeight * 0.08f).toInt().coerceIn(28, 72)
            if (forward) shift else -shift
        }
        val exitSlide = slideOutVertically(
            animationSpec = tween<IntOffset>(durationMillis = durationMillis, easing = emphasizedEasing)
        ) { fullHeight ->
            val shift = (fullHeight * 0.05f).toInt().coerceIn(18, 48)
            if (forward) -shift else shift
        }
        val enterFade = fadeIn(
            tween(durationMillis = inMs, delayMillis = outMs, easing = emphasizedDecelerate)
        )
        val exitFade = fadeOut(
            tween(durationMillis = outMs, easing = emphasizedAccelerate)
        )
        return (enterSlide + enterFade) togetherWith (exitSlide + exitFade)
    }

    fun sharedAxisZ(
        enteringDeeper: Boolean,
        durationMillis: Int = 260
    ): ContentTransform {
        val outMs = outgoingDuration(durationMillis)
        val inMs = incomingDuration(durationMillis)
        val enter = fadeIn(
            tween(durationMillis = inMs, delayMillis = outMs, easing = LinearOutSlowInEasing)
        ) + scaleIn(
            initialScale = if (enteringDeeper) 0.94f else 1.05f,
            animationSpec = tween(durationMillis = durationMillis, easing = emphasizedEasing)
        )
        val exit = fadeOut(
            tween(durationMillis = outMs, easing = FastOutLinearInEasing)
        ) + scaleOut(
            targetScale = if (enteringDeeper) 1.04f else 0.95f,
            animationSpec = tween(durationMillis = durationMillis, easing = emphasizedEasing)
        )
        return enter togetherWith exit
    }

    fun fadeThrough(durationMillis: Int = 250): ContentTransform {
        val outMs = outgoingDuration(durationMillis)
        val inMs = incomingDuration(durationMillis)
        val enter = fadeIn(
            tween(durationMillis = inMs, delayMillis = outMs, easing = LinearOutSlowInEasing)
        ) + scaleIn(
            initialScale = 0.92f,
            animationSpec = tween(durationMillis = inMs, delayMillis = outMs, easing = LinearOutSlowInEasing)
        )
        val exit = fadeOut(
            tween(durationMillis = outMs, easing = FastOutLinearInEasing)
        )
        return enter togetherWith exit
    }

    fun elevationScaleEnter(durationMillis: Int = 240): EnterTransition {
        return fadeIn(
            tween(durationMillis = durationMillis, easing = emphasizedDecelerate)
        ) + scaleIn(
            initialScale = 0.92f,
            animationSpec = tween(durationMillis = durationMillis, easing = emphasizedEasing)
        )
    }

    fun elevationScaleExit(durationMillis: Int = 180): ExitTransition {
        return fadeOut(
            tween(durationMillis = durationMillis, easing = emphasizedAccelerate)
        ) + scaleOut(
            targetScale = 0.92f,
            animationSpec = tween(durationMillis = durationMillis, easing = emphasizedAccelerate)
        )
    }

    fun overlaySheetEnter(): EnterTransition {
        return fadeIn(
            tween(durationMillis = 190, easing = emphasizedDecelerate)
        ) + slideInVertically(
            animationSpec = tween<IntOffset>(durationMillis = 260, easing = emphasizedEasing)
        ) { (it * 0.14f).toInt().coerceAtLeast(48) }
    }

    fun overlaySheetExit(): ExitTransition {
        return fadeOut(
            tween(durationMillis = 140, easing = emphasizedAccelerate)
        ) + slideOutVertically(
            animationSpec = tween<IntOffset>(durationMillis = 180, easing = emphasizedAccelerate)
        ) { (it * 0.12f).toInt().coerceAtLeast(36) }
    }

    fun folderModalEnter(): EnterTransition {
        return fadeIn(
            tween(durationMillis = 180, easing = emphasizedDecelerate)
        ) + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    fun folderModalExit(): ExitTransition {
        return fadeOut(
            tween(durationMillis = 120, easing = emphasizedAccelerate)
        ) + scaleOut(
            targetScale = 0.92f,
            animationSpec = tween(durationMillis = 140, easing = emphasizedAccelerate)
        )
    }

    fun expandSectionEnter(): EnterTransition {
        return expandVertically(
            animationSpec = spring<IntSize>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            expandFrom = Alignment.Top
        ) + fadeIn(tween(durationMillis = 180, easing = emphasizedDecelerate))
    }

    fun expandSectionExit(): ExitTransition {
        return shrinkVertically(
            animationSpec = spring<IntSize>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            shrinkTowards = Alignment.Top
        ) + fadeOut(tween(durationMillis = 120, easing = emphasizedAccelerate))
    }
}

object RufoxHaptics {
    fun tap(view: View, enabled: Boolean) {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: View, enabled: Boolean) {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun longPress(view: View, enabled: Boolean) {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

@Composable
fun Modifier.rufoxPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = RufoxMotion.effectsSpec(140),
        label = "rufoxPressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
