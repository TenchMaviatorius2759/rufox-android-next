package org.rufox.next.core.design

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.RoundedCorner
import android.view.View
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

object RufoxMotion {
    private const val PROGRESS_THRESHOLD = 0.35f
    const val DEFAULT_DURATION_MS = 300
    const val SETTINGS_PUSH_DURATION_MS = 320
    const val SETTINGS_POP_DURATION_MS = 360
    const val SETTINGS_PARALLAX_FRACTION = 0.30f
    const val SETTINGS_PREDICTIVE_PARALLAX = 0.25f
    const val SETTINGS_MAX_SCRIM_ALPHA = 0.50f

    val settingsPushEasing = CubicBezierEasing(0.3f, 0.7f, 0.5f, 1f)
    val settingsPopEasing = CubicBezierEasing(0.3f, 0.3f, 0.3f, 1f)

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

    fun <T> expressiveSpatialSpec() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = 760f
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

    fun settingsTransition(
        forward: Boolean,
        instant: Boolean = false
    ): ContentTransform {
        if (instant) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        return if (forward) {
            val slideSpec = tween<IntOffset>(
                durationMillis = SETTINGS_PUSH_DURATION_MS,
                easing = settingsPushEasing
            )
            val enter = slideInHorizontally(animationSpec = slideSpec) { fullWidth -> fullWidth }
            val exit = slideOutHorizontally(animationSpec = slideSpec) { fullWidth ->
                -(fullWidth * SETTINGS_PARALLAX_FRACTION).toInt()
            } + fadeOut(
                animationSpec = tween(durationMillis = SETTINGS_PUSH_DURATION_MS, easing = LinearEasing),
                targetAlpha = 0.52f
            )
            (enter togetherWith exit).apply {
                targetContentZIndex = 1f
            }
        } else {
            val slideSpec = tween<IntOffset>(
                durationMillis = SETTINGS_POP_DURATION_MS,
                easing = settingsPopEasing
            )
            val enter = slideInHorizontally(animationSpec = slideSpec) { fullWidth ->
                -(fullWidth * SETTINGS_PARALLAX_FRACTION).toInt()
            } + fadeIn(
                animationSpec = tween(durationMillis = SETTINGS_POP_DURATION_MS, easing = LinearEasing),
                initialAlpha = 0.52f
            )
            val exit = slideOutHorizontally(animationSpec = slideSpec) { fullWidth -> fullWidth }
            (enter togetherWith exit).apply {
                targetContentZIndex = -1f
            }
        }
    }

    fun folderModalEnter(origin: TransformOrigin = TransformOrigin.Center): EnterTransition {
        return fadeIn(
            tween(durationMillis = 150, easing = emphasizedDecelerate)
        ) + scaleIn(
            initialScale = 0.36f,
            transformOrigin = origin,
            animationSpec = spring(
                dampingRatio = 0.86f,
                stiffness = 520f
            )
        )
    }

    fun folderModalExit(origin: TransformOrigin = TransformOrigin.Center): ExitTransition {
        return fadeOut(
            tween(durationMillis = 140, easing = emphasizedAccelerate)
        ) + scaleOut(
            targetScale = 0.38f,
            transformOrigin = origin,
            animationSpec = tween(durationMillis = 175, easing = emphasizedAccelerate)
        )
    }

    fun tabCollapseExit(): ExitTransition {
        return shrinkVertically(
            animationSpec = tween(durationMillis = 210, easing = emphasizedAccelerate),
            shrinkTowards = Alignment.CenterVertically
        ) + scaleOut(
            targetScale = 0.90f,
            animationSpec = tween(durationMillis = 180, easing = emphasizedAccelerate)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 150, easing = emphasizedAccelerate)
        )
    }

    fun tabSwipeContentTransition(direction: Int): ContentTransform {
        val dir = if (direction >= 0) 1 else -1
        val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 210, easing = emphasizedDecelerate)
        ) { fullWidth -> (fullWidth * 0.36f * dir).toInt() } + fadeIn(
            tween(durationMillis = 160, easing = emphasizedDecelerate)
        )
        val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 160, easing = emphasizedAccelerate)
        ) { fullWidth -> -(fullWidth * 0.32f * dir).toInt() } + fadeOut(
            tween(durationMillis = 120, easing = emphasizedAccelerate)
        )
        return enter togetherWith exit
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

@Composable
fun rememberDisplayCornerShape(): Shape {
    val view = LocalView.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return RoundedCornerShape(28.dp)
    }
    val insets = view.rootWindowInsets ?: return RoundedCornerShape(28.dp)
    return remember(insets) {
        fun radius(position: Int): Float = insets.getRoundedCorner(position)?.radius?.toFloat() ?: 0f
        val tl = radius(RoundedCorner.POSITION_TOP_LEFT)
        val tr = radius(RoundedCorner.POSITION_TOP_RIGHT)
        val br = radius(RoundedCorner.POSITION_BOTTOM_RIGHT)
        val bl = radius(RoundedCorner.POSITION_BOTTOM_LEFT)
        if (tl + tr + br + bl == 0f) {
            RoundedCornerShape(28.dp)
        } else {
            AbsoluteRoundedCornerShape(
                topLeft = tl,
                topRight = tr,
                bottomRight = br,
                bottomLeft = bl
            )
        }
    }
}

object RufoxHaptics {
    @Volatile
    private var lastEmitUptimeMs: Long = 0L

    fun tap(view: View, enabled: Boolean) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastEmitUptimeMs < 24L) return
        lastEmitUptimeMs = now
        if (!emitPredefined(view.context, VibrationEffect.EFFECT_TICK)) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun confirm(view: View, enabled: Boolean) {
        if (!enabled) return
        lastEmitUptimeMs = SystemClock.uptimeMillis()
        if (!emitPredefined(view.context, VibrationEffect.EFFECT_CLICK)) {
            val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
            view.performHapticFeedback(fallback)
        }
    }

    fun longPress(view: View, enabled: Boolean) {
        if (!enabled) return
        lastEmitUptimeMs = SystemClock.uptimeMillis()
        if (!emitPredefined(view.context, VibrationEffect.EFFECT_CLICK)) {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    fun contextMenu(view: View, enabled: Boolean) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastEmitUptimeMs < 40L) return
        lastEmitUptimeMs = now
        if (!emitContextMenuComposition(view.context)) {
            if (!emitPredefined(view.context, VibrationEffect.EFFECT_TICK)) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            }
        }
    }

    private fun emitContextMenuComposition(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = resolveVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val effect = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                )
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.36f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.58f, 22)
                    .compose()
            } else if (
                vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.38f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.52f, 20)
                    .compose()
            } else {
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .build()
                )
            }
            true
        }.getOrDefault(false)
    }

    fun boundary(view: View, enabled: Boolean) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastEmitUptimeMs < 55L) return
        lastEmitUptimeMs = now
        if (!emitBoundaryComposition(view.context)) {
            if (!emitPredefined(view.context, VibrationEffect.EFFECT_DOUBLE_CLICK)) {
                val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
                view.performHapticFeedback(fallback)
            }
        }
    }

    private fun emitBoundaryComposition(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = resolveVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val effect = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    VibrationEffect.Composition.PRIMITIVE_THUD
                )
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.90f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.75f, 34)
                    .compose()
            } else if (
                vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.72f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.58f, 36)
                    .compose()
            } else {
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .build()
                )
            }
            true
        }.getOrDefault(false)
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        val app = context.applicationContext
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun emitPredefined(context: Context, effectId: Int): Boolean {
        return runCatching {
            val vibrator = resolveVibrator(context) ?: return false
            if (!vibrator.hasVibrator()) return false
            val effect = VibrationEffect.createPredefined(effectId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .build()
                )
            }
            true
        }.getOrDefault(false)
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

fun Modifier.rufoxFadeAbove(
    color: Color,
    height: Dp = 24.dp,
    alpha: Float = 0.85f
): Modifier = drawBehind {
    if (alpha <= 0.01f) return@drawBehind
    val bandHeight = height.toPx()
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, color.copy(alpha = alpha)),
            startY = -bandHeight,
            endY = 0f
        ),
        topLeft = Offset(0f, -bandHeight),
        size = Size(size.width, bandHeight)
    )
}

fun Modifier.rufoxTopScrollFade(
    color: Color,
    alpha: Float,
    height: Dp = 18.dp
): Modifier = drawWithContent {
    drawContent()
    if (alpha <= 0.01f) return@drawWithContent
    val bandHeight = height.toPx()
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                color.copy(alpha = alpha * 0.92f),
                color.copy(alpha = alpha * 0.45f),
                Color.Transparent
            ),
            startY = 0f,
            endY = bandHeight
        ),
        topLeft = Offset.Zero,
        size = Size(size.width, bandHeight)
    )
}
