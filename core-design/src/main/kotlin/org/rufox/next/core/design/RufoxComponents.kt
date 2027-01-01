package org.rufox.next.core.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

object RufoxShapes {
    val Card = RoundedCornerShape(20.dp)
    val Tile = RoundedCornerShape(16.dp)
    val Dialog = RoundedCornerShape(28.dp)
    val SheetCompact = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Pill = CircleShape

    fun segmented(index: Int, count: Int): RoundedCornerShape {
        val outer = 20.dp
        val inner = 6.dp
        return when {
            count <= 1 -> RoundedCornerShape(outer)
            index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
            index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
            else -> RoundedCornerShape(inner)
        }
    }
}

private class ExpressiveMorphShape(
    private val base: CornerBasedShape,
    private val morphFraction: Float,
    private val targetRadiusDp: Dp = 14.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        if (morphFraction <= 0.001f) {
            return base.createOutline(size, layoutDirection, density)
        }
        val targetPx = with(density) { targetRadiusDp.toPx() }.coerceAtMost(size.minDimension / 2f)
        val ts = base.topStart.toPx(size, density)
        val te = base.topEnd.toPx(size, density)
        val be = base.bottomEnd.toPx(size, density)
        val bs = base.bottomStart.toPx(size, density)
        val mts = ts + (targetPx - ts) * morphFraction
        val mte = te + (targetPx - te) * morphFraction
        val mbe = be + (targetPx - be) * morphFraction
        val mbs = bs + (targetPx - bs) * morphFraction
        val tl = if (layoutDirection == LayoutDirection.Ltr) mts else mte
        val tr = if (layoutDirection == LayoutDirection.Ltr) mte else mts
        val br = if (layoutDirection == LayoutDirection.Ltr) mbe else mbs
        val bl = if (layoutDirection == LayoutDirection.Ltr) mbs else mbe
        return Outline.Rounded(
            RoundRect(
                rect = size.toRect(),
                topLeft = CornerRadius(tl, tl),
                topRight = CornerRadius(tr, tr),
                bottomRight = CornerRadius(br, br),
                bottomLeft = CornerRadius(bl, bl)
            )
        )
    }
}

@Composable
fun RufoxTopTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RufoxSectionLabel(
    text: String,
    muted: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun RufoxSegmentedGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
fun RufoxSegmentedRow(
    title: String,
    subtitle: String? = null,
    shape: Shape = RufoxShapes.Card,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBackground: Color = LocalRufoxColors.current.primarySoft,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = false,
    hapticsEnabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val morphFraction by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 1f else 0f,
        animationSpec = RufoxMotion.effectsSpec(130),
        label = "rufoxRowCornerMorph"
    )
    val animatedBg by animateColorAsState(
        targetValue = if (pressed && onClick != null) {
            lerp(containerColor, MaterialTheme.colorScheme.surfaceContainerHighest, 0.45f)
        } else {
            containerColor
        },
        animationSpec = RufoxMotion.effectsSpec(130),
        label = "rufoxRowSurfaceMorph"
    )
    val effectiveShape = if (shape is CornerBasedShape && morphFraction > 0.001f) {
        ExpressiveMorphShape(shape, morphFraction)
    } else {
        shape
    }
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            RufoxHaptics.tap(view, hapticsEnabled)
            onClick()
        }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .rufoxPressScale(interactionSource, pressedScale = 0.988f)
            .clip(effectiveShape)
            .background(animatedBg)
            .then(clickableModifier)
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingContent != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBackground),
                contentAlignment = Alignment.Center
            ) {
                leadingContent()
            }
        } else if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun RufoxSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            uncheckedBorderColor = Color.Transparent
        )
    )
}

@Composable
fun RufoxSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    shape: Shape = RufoxShapes.Card,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    hapticsEnabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    RufoxSegmentedRow(
        title = title,
        subtitle = subtitle,
        shape = shape,
        icon = icon,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        iconBackground = MaterialTheme.colorScheme.surfaceContainerHigh,
        containerColor = containerColor,
        hapticsEnabled = hapticsEnabled,
        onClick = { onCheckedChange(!checked) },
        trailing = {
            RufoxSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    )
}

@Composable
fun RufoxStatusPill(
    text: String,
    tone: StatusTone = StatusTone.PRIMARY,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    val (bg, fg) = when (tone) {
        StatusTone.OK -> ext.okSoft to ext.ok
        StatusTone.WARN -> ext.warnSoft to ext.warn
        StatusTone.DANGER -> ext.dangerSoft to ext.danger
        StatusTone.PRIMARY -> ext.primarySoft to MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1
        )
    }
}

enum class StatusTone {
    PRIMARY,
    OK,
    WARN,
    DANGER
}

@Composable
fun RufoxBottomDock(
    onBack: () -> Unit,
    hideBackButton: Boolean = false,
    hapticsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    topContent: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit = {}
) {
    val view = LocalView.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (topContent != null) {
                topContent()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hideBackButton) {
                    RufoxCircleButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onBack()
                        }
                    )
                }
                content()
            }
        }
    }
}

@Composable
fun RufoxExpandableSearchBar(
    expanded: Boolean,
    query: String,
    placeholder: String,
    hapticsEnabled: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    middleAction: (@Composable () -> Unit)? = null
) {
    AnimatedContent(
        targetState = expanded,
        transitionSpec = {
            if (targetState) {
                (fadeIn(RufoxMotion.effectsSpec(160)) + expandHorizontally(
                    animationSpec = RufoxMotion.spatialSpec(),
                    expandFrom = Alignment.End
                )) togetherWith fadeOut(RufoxMotion.effectsSpec(100))
            } else {
                fadeIn(RufoxMotion.effectsSpec(140)) togetherWith (fadeOut(RufoxMotion.effectsSpec(110)) + shrinkHorizontally(
                    animationSpec = RufoxMotion.fastSpatialSpec(),
                    shrinkTowards = Alignment.End
                ))
            }.using(SizeTransform(clip = false))
        },
        modifier = modifier,
        label = "rufoxExpandableSearch"
    ) { isOpen ->
        if (!isOpen) {
            RufoxCircleButton(
                icon = Icons.Rounded.Search,
                contentDescription = "Поиск",
                hapticsEnabled = hapticsEnabled,
                onClick = { onExpandedChange(true) }
            )
        } else {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                }
                if (middleAction != null) {
                    middleAction()
                }
                RufoxCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Закрыть поиск",
                    hapticsEnabled = hapticsEnabled,
                    onClick = {
                        onQueryChange("")
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

@Composable
fun RufoxCircleButton(
    icon: ImageVector,
    contentDescription: String,
    hapticsEnabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .rufoxPressScale(interactionSource)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
fun RufoxPillButton(
    text: String,
    primary: Boolean = true,
    danger: Boolean = false,
    hapticsEnabled: Boolean = true,
    containerColor: Color? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val bg = when {
        containerColor != null -> containerColor
        danger -> ext.dangerSoft
        primary -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        danger -> ext.danger
        primary -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .rufoxPressScale(interactionSource)
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RufoxFloatingMenuOverlay(
    visible: Boolean,
    alignment: Alignment = Alignment.BottomCenter,
    bottomPadding: Dp = 84.dp,
    horizontalPadding: Dp = 16.dp,
    maxWidth: Dp = 312.dp,
    backdrop: RufoxLiquidBackdropState? = null,
    redrawSignal: () -> Int = { 0 },
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val spec = remember { RufoxGlassRole.POPOVER.spec() }
    val shape = remember { RoundedCornerShape(24.dp) }
    val origin = remember(alignment) {
        when (alignment) {
            Alignment.BottomStart -> TransformOrigin(0.15f, 1f)
            Alignment.BottomEnd -> TransformOrigin(0.85f, 1f)
            Alignment.BottomCenter -> TransformOrigin(0.5f, 1f)
            Alignment.TopStart -> TransformOrigin(0.15f, 0f)
            Alignment.TopEnd -> TransformOrigin(0.85f, 0f)
            Alignment.TopCenter -> TransformOrigin(0.5f, 0f)
            else -> TransformOrigin.Center
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(RufoxMotion.effectsSpec(140)),
            exit = fadeOut(RufoxMotion.effectsSpec(110))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.scrim.copy(alpha = 0.44f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(RufoxMotion.effectsSpec(140)) + scaleIn(
                animationSpec = RufoxMotion.fastSpatialSpec(),
                initialScale = 0.88f,
                transformOrigin = origin
            ),
            exit = fadeOut(RufoxMotion.effectsSpec(105)) + scaleOut(
                animationSpec = RufoxMotion.effectsSpec(110),
                targetScale = 0.92f,
                transformOrigin = origin
            ),
            modifier = Modifier
                .align(alignment)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 16.dp,
                    bottom = bottomPadding
                )
        ) {
            val cardMod = Modifier
                .widthIn(min = 224.dp, max = maxWidth)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
            val renderMenuBody: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    content = content
                )
            }
            if (backdrop != null) {
                RufoxLiquidGlassSurface(
                    backdrop = backdrop,
                    shape = shape,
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
                    redrawSignal = redrawSignal,
                    modifier = cardMod
                ) {
                    renderMenuBody()
                }
            } else {
                RufoxAdaptiveGlassSurface(
                    shape = shape,
                    tintColor = glass.popoverTint,
                    specularColor = glass.specularHighlight,
                    specularAlpha = glass.specularAlpha,
                    innerGlowColor = glass.innerGlowColor,
                    innerGlowAlpha = glass.innerGlowAlpha,
                    shadowElevation = spec.shadowElevation,
                    modifier = cardMod
                ) {
                    renderMenuBody()
                }
            }
        }
    }
}

@Composable
fun RufoxFloatingMenuRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    iconTint: Color? = null,
    danger: Boolean = false,
    hapticsEnabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val fg = if (danger) ext.danger else MaterialTheme.colorScheme.onSurface
    val resolvedTint = iconTint ?: if (danger) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .rufoxPressScale(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leadingContent != null) {
            Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                leadingContent()
            }
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}
