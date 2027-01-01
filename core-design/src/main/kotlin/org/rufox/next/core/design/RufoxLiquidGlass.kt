package org.rufox.next.core.design

import android.content.Context
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class RufoxLiquidGlassTier {
    FULL_AGSL,
    FROSTED_BLUR,
    TONAL_FALLBACK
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

@Composable
fun RufoxLiquidGlassSurface(
    backdrop: RufoxLiquidBackdropState,
    shape: Shape,
    tintColor: Color,
    fallbackColor: Color,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 18.dp,
    refractionHeight: Dp = 18.dp,
    dispersion: Dp = 2.2.dp,
    vibrancy: Float = 1.24f,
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
    val useBackdrop = backdrop.tier != RufoxLiquidGlassTier.TONAL_FALLBACK
    val currentLayoutDirection = LocalLayoutDirection.current

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                widgetOriginHolder.offset = coords.positionInRoot()
            }
            .graphicsLayer {
                this.shape = shape
                this.clip = true
                this.shadowElevation = shadowElevation.toPx()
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
                                0f to Color.White.copy(alpha = specularAlpha),
                                0.42f to Color.White.copy(alpha = specularAlpha * 0.16f),
                                0.78f to Color.White.copy(alpha = specularAlpha * 0.10f),
                                1f to Color.White.copy(alpha = specularAlpha * 0.44f),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            ),
                            style = Stroke(width = strokePx)
                        )
                    }
                }
        )
        content()
    }
}
