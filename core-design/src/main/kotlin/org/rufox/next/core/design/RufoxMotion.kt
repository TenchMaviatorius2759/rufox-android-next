package org.rufox.next.core.design

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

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
