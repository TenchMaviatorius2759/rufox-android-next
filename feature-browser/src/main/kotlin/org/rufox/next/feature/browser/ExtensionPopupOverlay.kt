package org.rufox.next.feature.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxAdaptiveGlassSurface
import org.rufox.next.core.design.RufoxBlurredPageBackdrop
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExtensionIcon
import org.rufox.next.core.design.RufoxGlassRole
import org.rufox.next.core.design.RufoxLiquidGlassSurface
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.rememberRufoxLiquidBackdropState
import org.rufox.next.core.design.rufoxLiquidBackdropSource
import org.rufox.next.core.design.spec
import org.rufox.next.core.gecko.ActiveExtensionPopup
import org.rufox.next.core.gecko.RufoxGeckoSurface

@Composable
fun RufoxExtensionPopupOverlay(
    popup: ActiveExtensionPopup?,
    hapticsEnabled: Boolean,
    backdropBitmap: ImageBitmap? = null,
    onOpenOptionsPage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val modalSpec = remember { RufoxGlassRole.MODAL_SHEET.spec() }
    val localBackdrop = rememberRufoxLiquidBackdropState()
    var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    val visible = popup != null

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
    val useBitmapGlass = activeBitmap != null

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(RufoxMotion.effectsSpec(160)),
            exit = fadeOut(RufoxMotion.effectsSpec(120)),
            modifier = Modifier.fillMaxSize()
        ) {
            val scrimMod = if (useBitmapGlass) {
                Modifier
                    .fillMaxSize()
                    .rufoxLiquidBackdropSource(localBackdrop)
            } else {
                Modifier.fillMaxSize()
            }
            Box(
                modifier = scrimMod.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
            ) {
                if (activeBitmap != null) {
                    RufoxBlurredPageBackdrop(
                        bitmap = activeBitmap,
                        blurRadius = 20.dp,
                        alpha = 1f
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ext.scrim.copy(alpha = if (activeBitmap != null) 0.42f else 0.56f))
                )
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = RufoxMotion.overlaySheetEnter(),
            exit = RufoxMotion.overlaySheetExit(),
            modifier = Modifier.fillMaxSize()
        ) {
            if (popup != null) {
                val optionsUrl = popup.optionsPageUrl
                val sheetModifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}

                val renderContent: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 40.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(glass.modalInnerCardElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                RufoxExtensionIcon(
                                    extensionId = popup.extensionId,
                                    size = 20.dp,
                                    cornerRadius = 5.dp,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = popup.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!optionsUrl.isNullOrBlank()) {
                                RufoxCircleButton(
                                    icon = Icons.Rounded.Settings,
                                    contentDescription = "Настройки расширения",
                                    containerColor = glass.modalInnerCardElevated,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = { onOpenOptionsPage(optionsUrl) }
                                )
                            }
                            RufoxCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Закрыть панель",
                                containerColor = glass.modalInnerCardElevated,
                                hapticsEnabled = hapticsEnabled,
                                onClick = onDismiss
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(0.8.dp)
                                .background(glass.seamColor)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(top = 8.dp, start = 6.dp, end = 6.dp, bottom = 6.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            RufoxGeckoSurface(session = popup.session)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 20.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (useBitmapGlass) {
                        RufoxLiquidGlassSurface(
                            backdrop = localBackdrop,
                            shape = RufoxShapes.SheetCompact,
                            tintColor = glass.modalTint,
                            fallbackColor = glass.modalFallback,
                            blurRadius = modalSpec.blurRadius,
                            refractionHeight = modalSpec.refractionHeight,
                            dispersion = modalSpec.dispersion,
                            vibrancy = modalSpec.vibrancy,
                            specularColor = glass.specularHighlight,
                            specularAlpha = glass.specularAlpha,
                            innerGlowColor = glass.innerGlowColor,
                            innerGlowAlpha = glass.innerGlowAlpha,
                            shadowElevation = modalSpec.shadowElevation,
                            redrawSignal = { activeBitmap?.hashCode() ?: 0 },
                            contentAlignment = Alignment.TopCenter,
                            modifier = sheetModifier
                        ) {
                            renderContent()
                        }
                    } else {
                        RufoxAdaptiveGlassSurface(
                            shape = RufoxShapes.SheetCompact,
                            tintColor = glass.modalTint,
                            specularColor = glass.specularHighlight,
                            specularAlpha = glass.specularAlpha,
                            innerGlowColor = glass.innerGlowColor,
                            innerGlowAlpha = glass.innerGlowAlpha,
                            shadowElevation = modalSpec.shadowElevation,
                            contentAlignment = Alignment.TopCenter,
                            modifier = sheetModifier
                        ) {
                            renderContent()
                        }
                    }
                }
            }
        }
    }
}
