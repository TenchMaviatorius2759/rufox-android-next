package org.rufox.next.core.design

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

object RufoxMotion {
    val spatialEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val effectsEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)

    fun <T> effectsSpec(durationMillis: Int = 150) = tween<T>(
        durationMillis = durationMillis,
        easing = effectsEasing
    )

    fun <T> spatialSpec() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> fastSpatialSpec() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun sharedAxisX(forward: Boolean): ContentTransform {
        val enterSlide = slideInHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 220, easing = spatialEasing)
        ) { fullWidth ->
            val shift = (fullWidth * 0.08f).toInt().coerceAtLeast(24)
            if (forward) shift else -shift
        }
        val exitSlide = slideOutHorizontally(
            animationSpec = tween<IntOffset>(durationMillis = 150, easing = effectsEasing)
        ) { fullWidth ->
            val shift = (fullWidth * 0.05f).toInt().coerceAtLeast(16)
            if (forward) -shift else shift
        }
        return (enterSlide + fadeIn(effectsSpec(200))) togetherWith (exitSlide + fadeOut(effectsSpec(130)))
    }

    fun sharedAxisZ(enteringDeeper: Boolean): ContentTransform {
        val enter = fadeIn(effectsSpec(190)) + scaleIn(
            initialScale = if (enteringDeeper) 0.965f else 1.03f,
            animationSpec = tween(durationMillis = 210, easing = spatialEasing)
        )
        val exit = fadeOut(effectsSpec(130)) + scaleOut(
            targetScale = if (enteringDeeper) 1.025f else 0.97f,
            animationSpec = tween(durationMillis = 140, easing = effectsEasing)
        )
        return enter togetherWith exit
    }

    fun fadeThrough(): ContentTransform {
        val enter = fadeIn(tween(durationMillis = 180, delayMillis = 40, easing = effectsEasing)) +
            scaleIn(initialScale = 0.97f, animationSpec = tween(durationMillis = 200, easing = spatialEasing))
        val exit = fadeOut(effectsSpec(110))
        return enter togetherWith exit
    }

    fun overlaySheetEnter(): EnterTransition {
        return fadeIn(effectsSpec(160)) + slideInVertically(
            animationSpec = tween<IntOffset>(durationMillis = 230, easing = spatialEasing)
        ) { (it * 0.14f).toInt().coerceAtLeast(48) }
    }

    fun overlaySheetExit(): ExitTransition {
        return fadeOut(effectsSpec(130)) + slideOutVertically(
            animationSpec = tween<IntOffset>(durationMillis = 160, easing = effectsEasing)
        ) { (it * 0.12f).toInt().coerceAtLeast(36) }
    }

    fun folderModalEnter(): EnterTransition {
        return fadeIn(effectsSpec(170)) + scaleIn(
            initialScale = 0.90f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    fun folderModalExit(): ExitTransition {
        return fadeOut(effectsSpec(120)) + scaleOut(
            targetScale = 0.93f,
            animationSpec = tween(durationMillis = 130, easing = effectsEasing)
        )
    }

    fun expandSectionEnter(): EnterTransition {
        return expandVertically(
            animationSpec = spring<IntSize>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            expandFrom = Alignment.Top
        ) + fadeIn(effectsSpec(170))
    }

    fun expandSectionExit(): ExitTransition {
        return shrinkVertically(
            animationSpec = spring<IntSize>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            shrinkTowards = Alignment.Top
        ) + fadeOut(effectsSpec(120))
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
}

@Composable
fun Modifier.rufoxPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = RufoxMotion.effectsSpec(150),
        label = "rufoxPressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
