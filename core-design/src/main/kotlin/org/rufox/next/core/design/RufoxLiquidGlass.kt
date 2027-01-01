package org.rufox.next.core.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.rufox.next.core.model.RufoxContainer

enum class RufoxLiquidGlassTier {
    FULL_AGSL,
    FROSTED_BLUR,
    TONAL_FALLBACK
}

enum class RufoxGlassRole {
    FLOATING_BAR,
    POPOVER,
    MODAL_SHEET
}

@Immutable
data class RufoxGlassSpec(
    val blurRadius: Dp,
    val refractionHeight: Dp,
    val dispersion: Dp,
    val vibrancy: Float,
    val shadowElevation: Dp
)

fun RufoxGlassRole.spec(): RufoxGlassSpec = when (this) {
    RufoxGlassRole.FLOATING_BAR -> RufoxGlassSpec(
        blurRadius = 22.dp,
        refractionHeight = 16.dp,
        dispersion = 1.8.dp,
        vibrancy = 1.24f,
        shadowElevation = 10.dp
    )
    RufoxGlassRole.POPOVER -> RufoxGlassSpec(
        blurRadius = 24.dp,
        refractionHeight = 12.dp,
        dispersion = 1.2.dp,
        vibrancy = 1.20f,
        shadowElevation = 12.dp
    )
    RufoxGlassRole.MODAL_SHEET -> RufoxGlassSpec(
        blurRadius = 26.dp,
        refractionHeight = 14.dp,
        dispersion = 1.2.dp,
        vibrancy = 1.18f,
        shadowElevation = 14.dp
    )
}

@Stable
class RufoxLiquidBackdropState(
    val layer: GraphicsLayer,
    val tier: RufoxLiquidGlassTier
) {
    var containerOriginInRoot by mutableStateOf(Offset.Zero)
    @Volatile
    var hasRecorded: Boolean = false
}

private class GlassOffsetHolder {
    var offset by mutableStateOf(Offset.Zero)
}

private class GlassEffectCache {
    var widthPx: Float = -1f
    var heightPx: Float = -1f
    var blurPx: Float = -1f
    var refractionPx: Float = -1f
    var dispersionPx: Float = -1f
    var vibrancy: Float = -1f
    var tl: Float = -1f
    var tr: Float = -1f
    var br: Float = -1f
    var bl: Float = -1f
    var tier: RufoxLiquidGlassTier? = null
    var shader: Any? = null
    var cachedEffect: RenderEffect? = null
}

private class BackdropBlurCache {
    var blurPx: Float = -1f
    var cachedEffect: RenderEffect? = null
}

private const val RUFOX_LIQUID_LENS_AGSL = """
    uniform shader content;
    uniform float2 resolution;
    uniform float4 cornerRadii;
    uniform float refractionPx;
    uniform float dispersionPx;
    uniform float vibrancy;

    float sdRoundedBox4(float2 p, float2 b, float4 r) {
        float2 rPair = (p.x > 0.0) ? float2(r.y, r.z) : float2(r.x, r.w);
        float rad = (p.y > 0.0) ? rPair.y : rPair.x;
        float2 q = abs(p) - b + float2(rad);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = max(resolution * 0.5, float2(1.0));
        float2 p = fragCoord - halfSize;
        float maxR = min(halfSize.x, halfSize.y);
        float4 r = min(cornerRadii, float4(maxR));
        float d = sdRoundedBox4(p, halfSize, r);
        float band = smoothstep(-refractionPx, 0.0, d);
        float curve = band * band;
        float2 grad = float2(
            sdRoundedBox4(p + float2(1.0, 0.0), halfSize, r) - sdRoundedBox4(p - float2(1.0, 0.0), halfSize, r),
            sdRoundedBox4(p + float2(0.0, 1.0), halfSize, r) - sdRoundedBox4(p - float2(0.0, 1.0), halfSize, r)
        );
        float gradLen = max(length(grad), 0.0001);
        float2 n = grad / gradLen;
        float disp = curve * refractionPx * 0.42;
        float2 maxCoord = max(resolution - float2(1.0), float2(0.0));
        float2 baseCoord = clamp(fragCoord - n * disp, float2(0.0), maxCoord);
        float2 rCoord = clamp(baseCoord - n * (curve * dispersionPx), float2(0.0), maxCoord);
        float2 bCoord = clamp(baseCoord + n * (curve * dispersionPx), float2(0.0), maxCoord);
        half4 colR = content.eval(rCoord);
        half4 colG = content.eval(baseCoord);
        half4 colB = content.eval(bCoord);
        half3 rgb = half3(colR.r, colG.g, colB.b);
        half luma = dot(rgb, half3(0.299, 0.587, 0.114));
        rgb = mix(half3(luma), rgb, half(vibrancy));
        return half4(clamp(rgb, half3(0.0), half3(1.0)), colG.a);
    }
"""

private fun resolveLiquidGlassTier(context: Context): RufoxLiquidGlassTier {
    val powerSave = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)
    if (powerSave) return RufoxLiquidGlassTier.TONAL_FALLBACK
    val animScale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    if (animScale <= 0f) return RufoxLiquidGlassTier.TONAL_FALLBACK
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> RufoxLiquidGlassTier.FULL_AGSL
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> RufoxLiquidGlassTier.FROSTED_BLUR
        else -> RufoxLiquidGlassTier.TONAL_FALLBACK
    }
}

@Composable
fun rememberRufoxLiquidBackdropState(): RufoxLiquidBackdropState {
    val context = LocalContext.current
    val tier = remember(context) { resolveLiquidGlassTier(context) }
    val layer = rememberGraphicsLayer()
    return remember(layer, tier) { RufoxLiquidBackdropState(layer, tier) }
}

fun Modifier.rufoxLiquidBackdropSource(state: RufoxLiquidBackdropState): Modifier {
    return this
        .onGloballyPositioned { coords ->
            state.containerOriginInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            if (state.tier != RufoxLiquidGlassTier.TONAL_FALLBACK) {
                state.layer.record {
                    this@drawWithContent.drawContent()
                }
                state.hasRecorded = true
                drawLayer(state.layer)
            } else {
                drawContent()
            }
        }
}

private fun resolveCornerRadiiPx(
    shape: Shape,
    size: Size,
    layoutDirection: LayoutDirection,
    density: androidx.compose.ui.unit.Density
): FloatArray {
    val halfMin = (size.minDimension * 0.5f).coerceAtLeast(1f)
    if (shape is CornerBasedShape) {
        val ts = shape.topStart.toPx(size, density).coerceIn(0f, halfMin)
        val te = shape.topEnd.toPx(size, density).coerceIn(0f, halfMin)
        val be = shape.bottomEnd.toPx(size, density).coerceIn(0f, halfMin)
        val bs = shape.bottomStart.toPx(size, density).coerceIn(0f, halfMin)
        return if (layoutDirection == LayoutDirection.Ltr) {
            floatArrayOf(ts, te, be, bs)
        } else {
            floatArrayOf(te, ts, bs, be)
        }
    }
    return floatArrayOf(halfMin, halfMin, halfMin, halfMin)
}

private fun resolveCachedGlassEffect(
    cache: GlassEffectCache,
    tier: RufoxLiquidGlassTier,
    widthPx: Float,
    heightPx: Float,
    blurPx: Float,
    refractionPx: Float,
    dispersionPx: Float,
    vibrancy: Float,
    radii: FloatArray
): RenderEffect? {
    if (tier == RufoxLiquidGlassTier.TONAL_FALLBACK || widthPx < 2f || heightPx < 2f) {
        return null
    }
    val safeBlur = blurPx.coerceAtLeast(0.5f)
    val safeRefraction = refractionPx.coerceAtLeast(0f)
    val safeDispersion = dispersionPx.coerceAtLeast(0f)
    val tl = radii[0]
    val tr = radii[1]
    val br = radii[2]
    val bl = radii[3]
    val unchanged = cache.tier == tier &&
        cache.widthPx == widthPx &&
        cache.heightPx == heightPx &&
        cache.blurPx == safeBlur &&
        cache.refractionPx == safeRefraction &&
        cache.dispersionPx == safeDispersion &&
        cache.vibrancy == vibrancy &&
        cache.tl == tl &&
        cache.tr == tr &&
        cache.br == br &&
        cache.bl == bl
    if (unchanged) {
        return cache.cachedEffect
    }
    val built: RenderEffect? = when {
        tier == RufoxLiquidGlassTier.FULL_AGSL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            runCatching {
                val blurEffect = AndroidRenderEffect.createBlurEffect(
                    safeBlur,
                    safeBlur,
                    Shader.TileMode.CLAMP
                )
                val shader = (cache.shader as? RuntimeShader) ?: RuntimeShader(RUFOX_LIQUID_LENS_AGSL).also {
                    cache.shader = it
                }
                shader.setFloatUniform("resolution", widthPx, heightPx)
                shader.setFloatUniform("cornerRadii", tl, tr, br, bl)
                shader.setFloatUniform("refractionPx", safeRefraction)
                shader.setFloatUniform("dispersionPx", safeDispersion)
                shader.setFloatUniform("vibrancy", vibrancy)
                val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
                AndroidRenderEffect.createChainEffect(lensEffect, blurEffect).asComposeRenderEffect()
            }.getOrElse {
                runCatching {
                    AndroidRenderEffect.createBlurEffect(
                        safeBlur,
                        safeBlur,
                        Shader.TileMode.CLAMP
                    ).asComposeRenderEffect()
                }.getOrNull()
            }
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            runCatching {
                AndroidRenderEffect.createBlurEffect(
                    safeBlur,
                    safeBlur,
                    Shader.TileMode.CLAMP
                ).asComposeRenderEffect()
            }.getOrNull()
        }
        else -> null
    }
    cache.tier = tier
    cache.widthPx = widthPx
    cache.heightPx = heightPx
    cache.blurPx = safeBlur
    cache.refractionPx = safeRefraction
    cache.dispersionPx = safeDispersion
    cache.vibrancy = vibrancy
    cache.tl = tl
    cache.tr = tr
    cache.br = br
    cache.bl = bl
    cache.cachedEffect = built
    return built
}

private fun Modifier.rufoxOuterGlassShadow(
    shape: Shape,
    elevation: Dp,
    scratchPath: Path
): Modifier {
    if (elevation <= 0.dp) return this
    return drawBehind {
        val elevPx = elevation.toPx()
        if (elevPx <= 0.5f) return@drawBehind
        val outline = shape.createOutline(size, layoutDirection, this)
        scratchPath.reset()
        scratchPath.addOutline(outline)
        clipPath(scratchPath, clipOp = ClipOp.Difference) {
            val steps = 3
            for (i in 1..steps) {
                val spread = elevPx * (i.toFloat() / steps) * 0.65f
                val shadowAlpha = (0.055f / i).coerceAtLeast(0.012f)
                translate(top = elevPx * 0.14f) {
                    drawOutline(
                        outline = outline,
                        color = Color.Black.copy(alpha = shadowAlpha),
                        style = Stroke(width = spread * 2f)
                    )
                }
            }
        }
    }
}

fun computeTopBarLuminance(bitmap: ImageBitmap?): Float? {
    val bmp = bitmap ?: return null
    return runCatching {
        val raw = bmp.asAndroidBitmap()
        if (raw.isRecycled || raw.width <= 0 || raw.height <= 0) return null
        val readable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && raw.config == Bitmap.Config.HARDWARE) {
            raw.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            raw
        }
        val shouldRecycle = readable !== raw
        try {
            val cols = 10
            val rows = 3
            val maxBandY = (readable.height * 0.065f).toInt().coerceIn(1, readable.height - 1)
            var sum = 0f
            var count = 0
            for (r in 0 until rows) {
                val y = ((r + 0.5f) / rows * maxBandY).toInt().coerceIn(0, readable.height - 1)
                for (c in 0 until cols) {
                    val x = ((c + 0.5f) / cols * readable.width).toInt().coerceIn(0, readable.width - 1)
                    val px = readable.getPixel(x, y)
                    val luma = (0.299f * AndroidColor.red(px) + 0.587f * AndroidColor.green(px) + 0.114f * AndroidColor.blue(px)) / 255f
                    sum += luma
                    count++
                }
            }
            if (count > 0) (sum / count).coerceIn(0f, 1f) else null
        } finally {
            if (shouldRecycle) readable.recycle()
        }
    }.getOrNull()
}

@Composable
fun RufoxGlassStatusBarOverlay(
    backdrop: RufoxLiquidBackdropState? = null,
    redrawSignal: () -> Int = { 0 },
    modifier: Modifier = Modifier
) {
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (statusTopDp <= 0.dp) return
    val glass = LocalRufoxColors.current.glass
    val barTint by animateColorAsState(
        targetValue = if (backdrop != null) glass.barTint else glass.adaptiveUrlBarBg,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "statusBarGlassTint"
    )
    val barFallback by animateColorAsState(
        targetValue = glass.barFallback,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "statusBarGlassFallback"
    )
    val specularColor by animateColorAsState(
        targetValue = glass.specularHighlight,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "statusBarGlassSpecular"
    )
    val glowColor by animateColorAsState(
        targetValue = glass.innerGlowColor,
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "statusBarGlassGlow"
    )
    val barMod = modifier
        .fillMaxWidth()
        .height(statusTopDp)

    if (backdrop != null) {
        RufoxLiquidGlassSurface(
            backdrop = backdrop,
            shape = RectangleShape,
            tintColor = barTint,
            fallbackColor = barFallback,
            blurRadius = 22.dp,
            refractionHeight = 6.dp,
            dispersion = 0.8.dp,
            vibrancy = 1.18f,
            specularColor = specularColor,
            specularAlpha = 0f,
            innerGlowColor = glowColor,
            innerGlowAlpha = glass.innerGlowAlpha * 0.7f,
            shadowElevation = 0.dp,
            redrawSignal = redrawSignal,
            modifier = barMod
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.8.dp)
                    .background(specularColor.copy(alpha = glass.specularAlpha * 0.42f))
            )
        }
    } else {
        Box(
            modifier = barMod
                .background(barTint)
                .drawBehind {
                    if (glass.innerGlowAlpha > 0.005f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to glowColor.copy(alpha = glass.innerGlowAlpha * 0.85f),
                                0.7f to Color.Transparent,
                                1f to specularColor.copy(alpha = glass.specularAlpha * 0.14f)
                            )
                        )
                    }
                    val seamH = 0.8.dp.toPx()
                    drawRect(
                        color = specularColor.copy(alpha = glass.specularAlpha * 0.36f),
                        topLeft = Offset(0f, size.height - seamH),
                        size = Size(size.width, seamH)
                    )
                }
        )
    }
}

@Composable
fun RufoxLiquidGlassSurface(
    backdrop: RufoxLiquidBackdropState,
    shape: Shape,
    tintColor: Color,
    fallbackColor: Color,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 20.dp,
    refractionHeight: Dp = 18.dp,
    dispersion: Dp = 2.2.dp,
    vibrancy: Float = 1.24f,
    specularColor: Color = Color.White,
    specularAlpha: Float = 0.36f,
    innerGlowColor: Color = Color.White,
    innerGlowAlpha: Float = 0.12f,
    shadowElevation: Dp = 10.dp,
    redrawSignal: () -> Int = { 0 },
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val widgetOriginHolder = remember { GlassOffsetHolder() }
    val effectCache = remember { GlassEffectCache() }
    val shadowPath = remember { Path() }
    val useBackdrop = backdrop.tier != RufoxLiquidGlassTier.TONAL_FALLBACK
    val currentLayoutDirection = LocalLayoutDirection.current

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                widgetOriginHolder.offset = coords.positionInRoot()
            }
            .rufoxOuterGlassShadow(shape, shadowElevation, shadowPath)
            .graphicsLayer {
                this.shape = shape
                this.clip = true
                this.shadowElevation = 0f
            },
        contentAlignment = contentAlignment
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    val radii = resolveCornerRadiiPx(shape, size, currentLayoutDirection, this)
                    renderEffect = resolveCachedGlassEffect(
                        cache = effectCache,
                        tier = backdrop.tier,
                        widthPx = size.width,
                        heightPx = size.height,
                        blurPx = blurRadius.toPx().coerceAtLeast(0.5f),
                        refractionPx = refractionHeight.toPx().coerceAtLeast(0f),
                        dispersionPx = dispersion.toPx().coerceAtLeast(0f),
                        vibrancy = vibrancy,
                        radii = radii
                    )
                }
                .drawBehind {
                    val tick = redrawSignal()
                    if (tick >= Int.MIN_VALUE && useBackdrop && backdrop.hasRecorded) {
                        val originDiff = widgetOriginHolder.offset - backdrop.containerOriginInRoot
                        translate(left = -originDiff.x, top = -originDiff.y) {
                            drawLayer(backdrop.layer)
                        }
                    } else {
                        drawRect(fallbackColor)
                    }
                }
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    if (useBackdrop && backdrop.hasRecorded) {
                        drawRect(tintColor)
                    }
                    if (innerGlowAlpha > 0.005f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to innerGlowColor.copy(alpha = innerGlowAlpha),
                                0.45f to Color.Transparent,
                                1f to innerGlowColor.copy(alpha = innerGlowAlpha * 0.42f)
                            )
                        )
                    }
                    if (specularAlpha > 0.005f) {
                        val strokePx = 1.25.dp.toPx()
                        val outline = shape.createOutline(size, layoutDirection, this)
                        drawOutline(
                            outline = outline,
                            brush = Brush.linearGradient(
                                0f to specularColor.copy(alpha = specularAlpha),
                                0.42f to specularColor.copy(alpha = specularAlpha * 0.16f),
                                0.78f to specularColor.copy(alpha = specularAlpha * 0.10f),
                                1f to specularColor.copy(alpha = specularAlpha * 0.44f),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            ),
                            style = Stroke(width = strokePx)
                        )
                    }
                }
        )
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
fun RufoxAdaptiveGlassSurface(
    shape: Shape,
    tintColor: Color,
    modifier: Modifier = Modifier,
    specularColor: Color = LocalRufoxColors.current.glass.specularHighlight,
    specularAlpha: Float = LocalRufoxColors.current.glass.specularAlpha,
    innerGlowColor: Color = LocalRufoxColors.current.glass.innerGlowColor,
    innerGlowAlpha: Float = LocalRufoxColors.current.glass.innerGlowAlpha,
    shadowElevation: Dp = 10.dp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val shadowPath = remember { Path() }
    Box(
        modifier = modifier
            .rufoxOuterGlassShadow(shape, shadowElevation, shadowPath)
            .graphicsLayer {
                this.shape = shape
                this.clip = true
                this.shadowElevation = 0f
            }
            .drawBehind {
                drawRect(tintColor)
                if (innerGlowAlpha > 0.005f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to innerGlowColor.copy(alpha = innerGlowAlpha),
                            0.48f to Color.Transparent,
                            1f to innerGlowColor.copy(alpha = innerGlowAlpha * 0.36f)
                        )
                    )
                }
                if (specularAlpha > 0.005f) {
                    val strokePx = 1.2.dp.toPx()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = outline,
                        brush = Brush.linearGradient(
                            0f to specularColor.copy(alpha = specularAlpha),
                            0.40f to specularColor.copy(alpha = specularAlpha * 0.16f),
                            0.78f to specularColor.copy(alpha = specularAlpha * 0.12f),
                            1f to specularColor.copy(alpha = specularAlpha * 0.42f),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        ),
                        style = Stroke(width = strokePx)
                    )
                }
            },
        contentAlignment = contentAlignment
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
fun RufoxBlurredPageBackdrop(
    bitmap: ImageBitmap,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 18.dp,
    alpha: Float = 1f
) {
    val blurCache = remember { BackdropBlurCache() }
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = clampedAlpha
                val blurPx = blurRadius.toPx().coerceAtLeast(0f)
                renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx >= 0.5f) {
                    val rounded = (blurPx * 2f).toInt() / 2f
                    if (blurCache.blurPx != rounded) {
                        blurCache.blurPx = rounded
                        blurCache.cachedEffect = runCatching {
                            AndroidRenderEffect.createBlurEffect(
                                rounded,
                                rounded,
                                Shader.TileMode.CLAMP
                            ).asComposeRenderEffect()
                        }.getOrNull()
                    }
                    blurCache.cachedEffect
                } else {
                    null
                }
            }
    )
}

fun Modifier.rufoxBlurLayer(blurRadius: Dp): Modifier = graphicsLayer {
    val blurPx = blurRadius.toPx().coerceAtLeast(0f)
    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx >= 0.5f) {
        runCatching {
            AndroidRenderEffect.createBlurEffect(
                blurPx,
                blurPx,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }.getOrNull()
    } else {
        null
    }
}

@Composable
fun RufoxNewTabGlassPopover(
    visible: Boolean,
    containers: List<RufoxContainer>,
    hapticsEnabled: Boolean,
    backdrop: RufoxLiquidBackdropState? = null,
    backdropBitmap: ImageBitmap? = null,
    redrawSignal: () -> Int = { 0 },
    containersOnly: Boolean = false,
    canCloseCurrent: Boolean = false,
    alignment: Alignment = Alignment.BottomEnd,
    endPadding: Dp = 14.dp,
    bottomPadding: Dp = 78.dp,
    transformOrigin: TransformOrigin = TransformOrigin(0.75f, 1f),
    renderScrim: Boolean = true,
    onNewNormalTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onNewContainerTab: (String) -> Unit,
    onCloseCurrentTab: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val spec = remember { RufoxGlassRole.POPOVER.spec() }
    val popoverShape = remember { RoundedCornerShape(24.dp) }
    val localBackdrop = rememberRufoxLiquidBackdropState()
    var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    if (visible && backdropBitmap != null) {
        cachedBitmap = backdropBitmap
    }
    LaunchedEffect(visible) {
        if (!visible && cachedBitmap != null) {
            delay(220L)
            cachedBitmap = null
        }
    }

    val activeBitmap = if (visible) (backdropBitmap ?: cachedBitmap) else cachedBitmap
    val useLocalBitmapGlass = backdrop == null && activeBitmap != null

    val renderMenuItems: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .widthIn(min = 182.dp, max = 224.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!containersOnly) {
                RufoxFloatingMenuRow(
                    title = "Обычная",
                    leadingContent = {
                        RufoxNewTabSquareIcon(
                            tint = MaterialTheme.colorScheme.primary,
                            size = 20.dp
                        )
                    },
                    hapticsEnabled = hapticsEnabled,
                    onClick = onNewNormalTab
                )
                RufoxFloatingMenuRow(
                    title = "Инкогнито",
                    icon = RufoxIcons.IncognitoMask,
                    iconTint = MaterialTheme.colorScheme.onSurface,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onNewPrivateTab
                )
                if (containers.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .height(0.8.dp)
                            .background(glass.seamColor)
                    )
                }
            }
            containers.forEach { container ->
                val tint = Color(container.colorArgb)
                RufoxFloatingMenuRow(
                    title = container.name,
                    icon = RufoxIcons.containerIcon(container.iconKey),
                    iconTint = tint,
                    hapticsEnabled = hapticsEnabled,
                    onClick = { onNewContainerTab(container.id) }
                )
            }
            if (canCloseCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .height(0.8.dp)
                        .background(glass.seamColor)
                )
                RufoxFloatingMenuRow(
                    title = "Закрыть вкладку",
                    icon = Icons.Rounded.DeleteOutline,
                    danger = true,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onCloseCurrentTab
                )
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (renderScrim) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(RufoxMotion.effectsSpec(150)),
                exit = fadeOut(RufoxMotion.effectsSpec(115)),
                modifier = Modifier.fillMaxSize()
            ) {
                val scrimLayerMod = if (useLocalBitmapGlass) {
                    Modifier
                        .fillMaxSize()
                        .rufoxLiquidBackdropSource(localBackdrop)
                } else {
                    Modifier.fillMaxSize()
                }
                Box(
                    modifier = scrimLayerMod.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                ) {
                    if (activeBitmap != null) {
                        RufoxBlurredPageBackdrop(
                            bitmap = activeBitmap,
                            blurRadius = 18.dp,
                            alpha = 1f
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ext.scrim.copy(alpha = if (activeBitmap != null) 0.44f else 0.48f))
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(RufoxMotion.effectsSpec(145)) + scaleIn(
                animationSpec = RufoxMotion.fastSpatialSpec(),
                initialScale = 0.88f,
                transformOrigin = transformOrigin
            ),
            exit = fadeOut(RufoxMotion.effectsSpec(105)) + scaleOut(
                animationSpec = RufoxMotion.effectsSpec(110),
                targetScale = 0.92f,
                transformOrigin = transformOrigin
            ),
            modifier = Modifier
                .align(alignment)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(end = endPadding, bottom = bottomPadding)
        ) {
            val effectiveBackdrop = when {
                backdrop != null -> backdrop
                useLocalBitmapGlass -> localBackdrop
                else -> null
            }
            if (effectiveBackdrop != null) {
                RufoxLiquidGlassSurface(
                    backdrop = effectiveBackdrop,
                    shape = popoverShape,
                    tintColor = glass.popoverTint,
                    fallbackColor = glass.popoverFallback,
                    blurRadius = spec.blurRadius,
                    refractionHeight = spec.refractionHeight,
                    dispersion = spec.dispersion,
                    vibrancy = spec.vibrancy,
                    specularColor = glass.specularHighlight,
                    specularAlpha = glass.specularAlpha,
                    innerGlowColor = glass.innerGlowColor,
                    innerGlowAlpha = glass.innerGlowAlpha,
                    shadowElevation = spec.shadowElevation,
                    redrawSignal = { redrawSignal() + (activeBitmap?.hashCode() ?: 0) }
                ) {
                    renderMenuItems()
                }
            } else {
                RufoxAdaptiveGlassSurface(
                    shape = popoverShape,
                    tintColor = glass.popoverTint,
                    specularColor = glass.specularHighlight,
                    specularAlpha = glass.specularAlpha,
                    innerGlowColor = glass.innerGlowColor,
                    innerGlowAlpha = glass.innerGlowAlpha,
                    shadowElevation = spec.shadowElevation
                ) {
                    renderMenuItems()
                }
            }
        }
    }
}

@Composable
fun RufoxGlassDialogOverlay(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    backdrop: RufoxLiquidBackdropState? = null,
    redrawSignal: () -> Int = { 0 },
    modifier: Modifier = Modifier,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val spec = remember { RufoxGlassRole.MODAL_SHEET.spec() }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(RufoxMotion.effectsSpec(160)),
            exit = fadeOut(RufoxMotion.effectsSpec(120)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.scrim.copy(alpha = 0.48f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(RufoxMotion.effectsSpec(160)) + scaleIn(
                animationSpec = RufoxMotion.fastSpatialSpec(),
                initialScale = 0.92f
            ),
            exit = fadeOut(RufoxMotion.effectsSpec(120)) + scaleOut(
                animationSpec = RufoxMotion.effectsSpec(120),
                targetScale = 0.94f
            ),
            modifier = Modifier
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            val dialogMod = Modifier
                .fillMaxWidth()
                .widthIn(min = 280.dp, max = 360.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}

            val renderDialogBody: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = buttons
                    )
                }
            }

            if (backdrop != null) {
                RufoxLiquidGlassSurface(
                    backdrop = backdrop,
                    shape = RufoxShapes.Dialog,
                    tintColor = glass.modalTint,
                    fallbackColor = glass.modalFallback,
                    blurRadius = spec.blurRadius,
                    refractionHeight = spec.refractionHeight,
                    dispersion = spec.dispersion,
                    vibrancy = spec.vibrancy,
                    specularColor = glass.specularHighlight,
                    specularAlpha = glass.specularAlpha,
                    innerGlowColor = glass.innerGlowColor,
                    innerGlowAlpha = glass.innerGlowAlpha,
                    shadowElevation = spec.shadowElevation,
                    redrawSignal = redrawSignal,
                    modifier = dialogMod
                ) {
                    renderDialogBody()
                }
            } else {
                RufoxAdaptiveGlassSurface(
                    shape = RufoxShapes.Dialog,
                    tintColor = glass.modalTint,
                    specularColor = glass.specularHighlight,
                    specularAlpha = glass.specularAlpha,
                    innerGlowColor = glass.innerGlowColor,
                    innerGlowAlpha = glass.innerGlowAlpha,
                    shadowElevation = spec.shadowElevation,
                    modifier = dialogMod
                ) {
                    renderDialogBody()
                }
            }
        }
    }
}
