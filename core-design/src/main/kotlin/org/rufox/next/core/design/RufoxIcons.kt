package org.rufox.next.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object RufoxIcons {
    val Container: ImageVector = Icons.Rounded.Fingerprint

    fun containerIcon(iconKey: String): ImageVector {
        return when (iconKey) {
            "briefcase" -> Icons.Rounded.Work
            "dollar", "bank" -> Icons.Rounded.AccountBalance
            "cart" -> Icons.Rounded.ShoppingCart
            "gift" -> Icons.Rounded.CardGiftcard
            "food" -> Icons.Rounded.Restaurant
            "tree" -> Icons.Rounded.Park
            "pet" -> Icons.Rounded.Pets
            "circle" -> Icons.Rounded.Circle
            else -> Icons.Rounded.Fingerprint
        }
    }

    val IncognitoMask: ImageVector by lazy {
        ImageVector.Builder(
            name = "RufoxIncognitoMask",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(3.5f, 8.6f)
                curveTo(6.0f, 6.8f, 9.2f, 7.2f, 12.0f, 8.5f)
                curveTo(14.8f, 7.2f, 18.0f, 6.8f, 20.5f, 8.6f)
                curveTo(21.9f, 9.6f, 22.4f, 11.4f, 21.8f, 13.4f)
                curveTo(21.1f, 15.8f, 19.1f, 17.3f, 16.5f, 17.3f)
                curveTo(14.4f, 17.3f, 13.1f, 15.9f, 12.0f, 14.7f)
                curveTo(10.9f, 15.9f, 9.6f, 17.3f, 7.5f, 17.3f)
                curveTo(4.9f, 17.3f, 2.9f, 15.8f, 2.2f, 13.4f)
                curveTo(1.6f, 11.4f, 2.1f, 9.6f, 3.5f, 8.6f)
                close()

                moveTo(5.3f, 12.2f)
                arcTo(2.35f, 1.75f, 0f, isMoreThanHalf = true, isPositiveArc = false, 10.0f, 12.2f)
                arcTo(2.35f, 1.75f, 0f, isMoreThanHalf = true, isPositiveArc = false, 5.3f, 12.2f)
                close()

                moveTo(14.0f, 12.2f)
                arcTo(2.35f, 1.75f, 0f, isMoreThanHalf = true, isPositiveArc = false, 18.7f, 12.2f)
                arcTo(2.35f, 1.75f, 0f, isMoreThanHalf = true, isPositiveArc = false, 14.0f, 12.2f)
                close()
            }
        }.build()
    }
}

@Composable
fun RufoxAnimatedDownloadIcon(
    progress: Float?,
    tint: Color,
    trackColor: Color = tint.copy(alpha = 0.22f),
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "rufoxDownloadAnim")
    val arrowPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = RufoxMotion.emphasizedEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rufoxDownloadArrowPhase"
    )
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rufoxDownloadSpin"
    )
    val smoothProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = RufoxMotion.effectsSpec(220),
        label = "rufoxDownloadProgress"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokePx = (w * 0.095f).coerceAtLeast(1.8.dp.toPx())
        val inset = strokePx / 2f
        val arcSize = Size(w - strokePx, h - strokePx)

        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        if (progress != null && progress > 0.01f) {
            drawArc(
                color = tint,
                startAngle = -90f,
                sweepAngle = (smoothProgress * 360f).coerceAtLeast(18f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        } else {
            drawArc(
                color = tint,
                startAngle = spinAngle - 90f,
                sweepAngle = 105f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        val cx = w / 2f
        val travel = h * 0.22f
        val shiftY = (arrowPhase - 0.5f) * travel
        val arrowAlpha = when {
            arrowPhase < 0.2f -> (arrowPhase / 0.2f).coerceIn(0f, 1f)
            arrowPhase > 0.8f -> ((1f - arrowPhase) / 0.2f).coerceIn(0f, 1f)
            else -> 1f
        }
        val arrowStroke = (w * 0.085f).coerceAtLeast(1.6.dp.toPx())
        val stemTop = h * 0.27f + shiftY
        val stemBottom = h * 0.65f + shiftY
        val wing = w * 0.16f
        val chevronPath = Path().apply {
            moveTo(cx - wing, stemBottom - wing)
            lineTo(cx, stemBottom)
            lineTo(cx + wing, stemBottom - wing)
        }
        val layerPaint = Paint().apply {
            alpha = arrowAlpha
        }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
            drawLine(
                color = tint,
                start = Offset(cx, stemTop),
                end = Offset(cx, stemBottom - arrowStroke * 0.35f),
                strokeWidth = arrowStroke,
                cap = StrokeCap.Round
            )
            drawPath(
                path = chevronPath,
                color = tint,
                style = Stroke(
                    width = arrowStroke,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
            canvas.restore()
        }
    }
}

@Composable
fun RufoxTabCountIcon(
    count: Int,
    tint: Color,
    size: Dp = 22.dp,
    showPrivateBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val safeCount = count.coerceAtLeast(0)
    val label = if (safeCount >= 100) "∞" else safeCount.toString()
    val scaleFactor = size.value / 22f
    val fontSize = when {
        safeCount >= 100 -> (12.5f * scaleFactor).sp
        safeCount >= 10 -> (9.2f * scaleFactor).sp
        else -> (11.2f * scaleFactor).sp
    }
    val letterSpacing = if (safeCount in 10..99) (-0.5f * scaleFactor).sp else 0.sp

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = (1.8f * scaleFactor).dp.toPx()
            val inset = strokePx / 2f
            val corner = (5.5f * scaleFactor).dp.toPx()
            drawRoundRect(
                color = tint,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - strokePx, this.size.height - strokePx),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokePx)
            )
        }
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                (slideInVertically(RufoxMotion.effectsSpec(160)) { it / 2 } + fadeIn(RufoxMotion.effectsSpec(140))) togetherWith
                    (slideOutVertically(RufoxMotion.effectsSpec(120)) { -it / 2 } + fadeOut(RufoxMotion.effectsSpec(100)))
            },
            label = "rufoxTabCountRoll"
        ) { animatedLabel ->
            Text(
                text = animatedLabel,
                color = tint,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = letterSpacing
                )
            )
        }
        if (showPrivateBadge) {
            val badgeSize = (13.5f * scaleFactor).dp
            val badgeOffset = (5f * scaleFactor).dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = badgeOffset, y = -badgeOffset)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = RufoxIcons.IncognitoMask,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size((9.5f * scaleFactor).dp)
                )
            }
        }
    }
}

@Composable
fun RufoxNewTabSquareIcon(
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val scaleFactor = size.value / 22f
    Canvas(modifier = modifier.size(size)) {
        val strokePx = (1.8f * scaleFactor).dp.toPx()
        val inset = strokePx / 2f
        val corner = (5.5f * scaleFactor).dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(this.size.width - strokePx, this.size.height - strokePx),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = strokePx)
        )
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val arm = this.size.minDimension * 0.21f
        drawLine(
            color = tint,
            start = Offset(cx - arm, cy),
            end = Offset(cx + arm, cy),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(cx, cy - arm),
            end = Offset(cx, cy + arm),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
    }
}
