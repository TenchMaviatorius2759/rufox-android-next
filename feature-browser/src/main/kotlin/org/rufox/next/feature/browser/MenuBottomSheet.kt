package org.rufox.next.feature.browser

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxAnimatedDownloadIcon
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExtensionIcon
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxFloatingMenuRow
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.design.rufoxPressScale
import kotlin.math.roundToInt
import org.rufox.next.core.model.AutoplayPolicy
import org.rufox.next.core.model.ContextMenuData
import org.rufox.next.core.model.InstalledExtensionInfo
import org.rufox.next.core.model.MinistryCertConfig
import org.rufox.next.core.model.MinistryCertPolicy
import org.rufox.next.core.model.PermissionPolicy
import org.rufox.next.core.model.RufoxTab
import org.rufox.next.core.model.RufoxUrlResolver
import org.rufox.next.core.model.SiteHostPermissions
import org.rufox.next.core.model.SitePermissionsConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RufoxMenuBottomSheet(
    activeTab: RufoxTab?,
    isHomeScreen: Boolean = false,
    isBookmarked: Boolean,
    isPageTranslated: Boolean = false,
    activeExtensions: List<InstalledExtensionInfo>,
    activeDownloadCount: Int = 0,
    activeDownloadProgress: Float? = null,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onGoBack: () -> Unit = {},
    onLongPressBack: () -> Unit = {},
    onGoForward: () -> Unit = {},
    onLongPressForward: () -> Unit = {},
    onReloadOrStop: () -> Unit = {},
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopTab: () -> Unit,
    onTranslatePage: () -> Unit,
    onLongPressTranslate: () -> Unit = onTranslatePage,
    onFindInPage: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenExtensionAction: (InstalledExtensionInfo) -> Unit,
    onOpenSettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var urlExpanded by remember { mutableStateOf(false) }
    var urlCopied by remember(activeTab?.url) { mutableStateOf(false) }

    LaunchedEffect(urlCopied) {
        if (urlCopied) {
            delay(750L)
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RufoxShapes.SheetCompact,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isHomeScreen && activeTab != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.Card)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { urlExpanded = !urlExpanded },
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = activeTab.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedVisibility(
                                visible = urlCopied,
                                enter = fadeIn(tween(180)) + scaleIn(
                                    initialScale = 0.85f,
                                    animationSpec = tween(220, easing = RufoxMotion.emphasizedDecelerate)
                                ),
                                exit = fadeOut(tween(120))
                            ) {
                                RufoxStatusPill(text = "Скопировано", tone = StatusTone.OK)
                            }
                        }
                        Text(
                            text = activeTab.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (urlExpanded) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (urlExpanded) 5 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SiteInlineIconChip(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            active = false,
                            enabled = activeTab.canGoBack,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onDismiss()
                                onGoBack()
                            },
                            onLongClick = {
                                RufoxHaptics.longPress(view, hapticsEnabled)
                                onDismiss()
                                onLongPressBack()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SiteInlineIconChip(
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Вперёд",
                            active = false,
                            enabled = activeTab.canGoForward,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onDismiss()
                                onGoForward()
                            },
                            onLongClick = {
                                RufoxHaptics.longPress(view, hapticsEnabled)
                                onDismiss()
                                onLongPressForward()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SiteInlineIconChip(
                            icon = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = if (activeTab.isLoading) "Остановить" else "Обновить",
                            active = activeTab.isLoading,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onDismiss()
                                onReloadOrStop()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SiteInlineIconChip(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = if (urlCopied) "Скопировано" else "Копировать",
                            active = false,
                            confirmed = urlCopied,
                            onClick = {
                                RufoxHaptics.confirm(view, hapticsEnabled)
                                onCopyUrl(activeTab.url)
                                urlCopied = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SiteInlineIconChip(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Поделиться",
                            active = false,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onShareUrl(activeTab.url)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SiteInlineIconChip(
                            icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Удалить из закладок" else "В закладки",
                            active = isBookmarked,
                            onClick = {
                                RufoxHaptics.confirm(view, hapticsEnabled)
                                onToggleBookmark()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!isHomeScreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MenuToolIconTile(
                    icon = Icons.Rounded.DesktopWindows,
                    contentDescription = "Версия ПК",
                    active = activeTab?.isDesktopMode == true,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onToggleDesktopTab()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                MenuToolIconTile(
                    icon = Icons.Rounded.Translate,
                    contentDescription = "Перевести",
                    active = isPageTranslated,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onTranslatePage()
                    },
                    onLongClick = {
                        RufoxHaptics.longPress(view, hapticsEnabled)
                        onDismiss()
                        onLongPressTranslate()
                    },
                    modifier = Modifier.weight(1f)
                )
                MenuToolIconTile(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Найти на странице",
                    active = false,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onFindInPage()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            val enabledExts = remember(activeExtensions) { activeExtensions.filter { it.enabled } }
            if (enabledExts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    enabledExts.forEach { extInfo ->
                        val badge = extInfo.badgeText?.trim()?.takeIf { it.isNotEmpty() }
                        val extInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .widthIn(min = 44.dp)
                                .rufoxPressScale(extInteraction, pressedScale = 0.94f)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .semantics {
                                    contentDescription = if (badge != null) "${extInfo.name}: $badge" else extInfo.name
                                }
                                .clickable(interactionSource = extInteraction, indication = null) {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    onDismiss()
                                    onOpenExtensionAction(extInfo)
                                }
                                .padding(horizontal = if (badge != null) 11.dp else 0.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            RufoxExtensionIcon(
                                extensionId = extInfo.id,
                                tabId = activeTab?.id,
                                size = 21.dp,
                                cornerRadius = 6.dp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            if (badge != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(ext.primarySoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryCard(
                    icon = Icons.Rounded.Bookmark,
                    title = "Закладки",
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onOpenBookmarks()
                    },
                    modifier = Modifier.weight(1f)
                )
                LibraryCard(
                    icon = Icons.Rounded.History,
                    title = "История",
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onOpenHistory()
                    },
                    modifier = Modifier.weight(1f)
                )
                LibraryCard(
                    icon = Icons.Rounded.Download,
                    title = if (activeDownloadCount > 0) "Загрузки ($activeDownloadCount)" else "Загрузки",
                    customIcon = if (activeDownloadCount > 0) {
                        {
                            RufoxAnimatedDownloadIcon(
                                progress = activeDownloadProgress,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 22.dp
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onOpenDownloads()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            RufoxSegmentedRow(
                title = "Настройки",
                icon = Icons.Rounded.Settings,
                iconTint = MaterialTheme.colorScheme.primary,
                iconBackground = ext.primarySoft,
                showChevron = false,
                hapticsEnabled = hapticsEnabled,
                onClick = {
                    onDismiss()
                    onOpenSettings()
                }
            )
        }
    }
}

@Composable
fun RufoxContextMenuSheet(
    data: ContextMenuData,
    hapticsEnabled: Boolean,
    backdropBitmap: ImageBitmap? = null,
    onDismiss: () -> Unit,
    onOpenNewTab: (String) -> Unit,
    onOpenBackgroundTab: (String) -> Unit = onOpenNewTab,
    onOpenInGroup: ((String) -> Unit)? = null,
    onOpenPrivateTab: (String) -> Unit,
    onOpenInContainer: (String) -> Unit,
    onDownloadUrl: (String) -> Unit = {},
    onCopyText: (String) -> Unit = {},
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val density = LocalDensity.current
    val primaryUrl = data.linkUri ?: data.srcUri ?: return
    val linkUri = data.linkUri
    val srcUri = data.srcUri
    val cleanLinkText = data.linkText?.trim()?.takeIf { it.isNotBlank() }
    val headerTitle = cleanLinkText
        ?: data.title?.trim()?.takeIf { it.isNotBlank() }
        ?: RufoxUrlResolver.extractHost(primaryUrl).ifBlank { primaryUrl }
    val typeLabel = when {
        data.isVideo -> "Видео"
        data.isImage -> "Изображение"
        else -> "Ссылка"
    }
    var urlExpanded by remember(primaryUrl) { mutableStateOf(false) }
    var urlCopied by remember(primaryUrl) { mutableStateOf(false) }
    val enterAnim = remember(primaryUrl) { Animatable(0f) }

    LaunchedEffect(primaryUrl) {
        RufoxHaptics.contextMenu(view, hapticsEnabled)
        enterAnim.animateTo(1f, RufoxMotion.fastSpatialSpec())
    }

    LaunchedEffect(urlCopied) {
        if (urlCopied) {
            delay(550L)
            onDismiss()
        }
    }

    val rows = remember(linkUri, srcUri, data.isImage, data.isVideo, cleanLinkText, primaryUrl, onOpenInGroup) {
        buildList<Triple<String, ImageVector, () -> Unit>> {
            if (linkUri != null) {
                add(Triple("Открыть в новой вкладке", Icons.AutoMirrored.Rounded.OpenInNew) { onOpenNewTab(linkUri) })
                add(Triple("Открыть в фоновой вкладке", Icons.Rounded.Layers) { onOpenBackgroundTab(linkUri) })
                if (onOpenInGroup != null) {
                    add(Triple("Открыть в группе", Icons.Rounded.CreateNewFolder) { onOpenInGroup(linkUri) })
                }
                add(Triple("Открыть в Инкогнито", RufoxIcons.IncognitoMask) { onOpenPrivateTab(linkUri) })
                add(Triple("Открыть в контейнере", RufoxIcons.Container) { onOpenInContainer(linkUri) })
            }
            if (srcUri != null && (data.isImage || data.isVideo)) {
                val mediaOpenLabel = if (data.isVideo) "Открыть видео в новой вкладке" else "Открыть изображение"
                add(Triple(mediaOpenLabel, if (data.isVideo) Icons.Rounded.PlayArrow else Icons.Rounded.Image) { onOpenNewTab(srcUri) })
            }
            if (cleanLinkText != null && cleanLinkText != primaryUrl) {
                add(Triple("Копировать текст ссылки", Icons.Rounded.ContentCopy) { onCopyText(cleanLinkText) })
            }
        }
    }

    val progress = enterAnim.value
    Box(modifier = Modifier.fillMaxSize()) {
        if (backdropBitmap != null) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.fillMaxSize().blur((16f * progress).dp)
            } else {
                Modifier.fillMaxSize()
            }
            Image(
                bitmap = backdropBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = blurMod.graphicsLayer { alpha = progress }
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ext.scrim.copy(alpha = (if (backdropBitmap != null) 0.36f else 0.50f) * progress))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()
        val cardWidthPx = with(density) { 304.dp.toPx() }.coerceAtMost(maxW - with(density) { 32.dp.toPx() })
        val estHeightPx = with(density) { (142 + rows.size * 48).dp.toPx() }
        val padPx = with(density) { 16.dp.toPx() }
        val hasTouch = data.screenX > 0 && data.screenY > 0
        val anchorX = if (hasTouch) data.screenX.toFloat() else maxW * 0.5f
        val anchorY = if (hasTouch) data.screenY.toFloat() else maxH * 0.52f
        val leftPx = (anchorX - cardWidthPx * 0.5f).coerceIn(padPx, (maxW - cardWidthPx - padPx).coerceAtLeast(padPx))
        val preferAbove = anchorY > maxH * 0.55f
        val rawTop = if (preferAbove) anchorY - estHeightPx - with(density) { 12.dp.toPx() } else anchorY + with(density) { 12.dp.toPx() }
        val topPx = rawTop.coerceIn(padPx, (maxH - estHeightPx - padPx).coerceAtLeast(padPx))
        val originX = ((anchorX - leftPx) / cardWidthPx.coerceAtLeast(1f)).coerceIn(0.15f, 0.85f)
        val originY = if (preferAbove) 0.92f else 0.08f

        Column(
            modifier = Modifier
                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                .widthIn(max = 304.dp)
                .graphicsLayer {
                    val s = 0.88f + 0.12f * progress
                    scaleX = s
                    scaleY = s
                    alpha = progress
                    transformOrigin = TransformOrigin(originX, originY)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {},
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 12.dp,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { urlExpanded = !urlExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (data.isImage || data.isVideo) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.primarySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (data.isVideo) Icons.Rounded.PlayArrow else Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            RufoxFaviconIcon(
                                url = primaryUrl,
                                fallbackText = headerTitle.take(2),
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainer,
                                size = 36.dp,
                                cornerRadius = 10.dp
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                RufoxStatusPill(
                                    text = if (urlCopied) "Скопировано" else typeLabel,
                                    tone = if (urlCopied) StatusTone.OK else StatusTone.PRIMARY
                                )
                            }
                            Text(
                                text = primaryUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (urlExpanded) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (urlExpanded) 5 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SiteInlineIconChip(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = if (urlCopied) "Скопировано" else "Копировать адрес",
                            active = false,
                            confirmed = urlCopied,
                            onClick = {
                                RufoxHaptics.confirm(view, hapticsEnabled)
                                onCopyUrl(primaryUrl)
                                urlCopied = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SiteInlineIconChip(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Поделиться",
                            active = false,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onShareUrl(primaryUrl)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        val downloadTarget = srcUri ?: linkUri
                        if (downloadTarget != null) {
                            SiteInlineIconChip(
                                icon = Icons.Rounded.Download,
                                contentDescription = "Скачать",
                                active = false,
                                onClick = {
                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                    onDownloadUrl(downloadTarget)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (rows.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 12.dp,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rows.forEach { (label, icon, action) ->
                            RufoxFloatingMenuRow(
                                title = label,
                                icon = icon,
                                hapticsEnabled = hapticsEnabled,
                                onClick = {
                                    onDismiss()
                                    action()
                                }
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

private data class SitePermChoice(
    val label: String,
    val selected: Boolean,
    val onSelect: () -> Unit
)

private data class SitePermPickerState(
    val title: String,
    val choices: List<SitePermChoice>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RufoxSiteInfoSheet(
    tab: RufoxTab,
    trackingLabel: String,
    trackingEnabledOnSite: Boolean,
    darkSitesGlobalEnabled: Boolean = false,
    darkModeEnabledOnSite: Boolean = true,
    sitePermissions: SitePermissionsConfig,
    ministryConfig: MinistryCertConfig,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onToggleTrackingForSite: (Boolean) -> Unit,
    onToggleDarkModeForSite: (host: String, enable: Boolean) -> Unit = { _, _ -> },
    onUpdateHostPermissions: (host: String, updated: SiteHostPermissions?) -> Unit,
    onToggleMinistryHost: (host: String, enable: Boolean) -> Unit,
    onOpenGlobalPermissions: () -> Unit,
    onOpenGlobalMinistry: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val host = RufoxUrlResolver.extractHost(tab.url).ifEmpty { tab.url }
    val validHost = host.contains('.') && !host.startsWith("about:")
    val hostPerms = sitePermissions.hostOverrides[host] ?: SiteHostPermissions()
    val overrideCount = hostPerms.overrideCount()
    var page by remember(tab.id) { mutableStateOf(0) }
    var activePicker by remember(tab.id) { mutableStateOf<SitePermPickerState?>(null) }

    val coveringMinistry = remember(host, ministryConfig) {
        if (validHost) MinistryCertPolicy.coveringRules(host, ministryConfig) else emptyList()
    }
    val isCustomMinistryHost = remember(host, ministryConfig) {
        validHost && ministryConfig.customDomains.any { MinistryCertPolicy.normalizeInput(it) == host }
    }
    val ministryActiveForHost = coveringMinistry.isNotEmpty() || isCustomMinistryHost

    fun policyStatusText(override: PermissionPolicy?, fallback: PermissionPolicy): String {
        return if (override == null) "По умолчанию (${fallback.label})" else override.label
    }

    fun applyHostChange(updated: SiteHostPermissions) {
        if (!validHost) return
        onUpdateHostPermissions(host, if (updated.overrideCount() == 0) null else updated)
    }

    fun openPolicyPicker(
        title: String,
        current: PermissionPolicy?,
        fallback: PermissionPolicy,
        onPick: (PermissionPolicy?) -> Unit
    ) {
        val options = buildList<SitePermChoice> {
            add(
                SitePermChoice(
                    label = "По умолчанию (${fallback.label})",
                    selected = current == null,
                    onSelect = {
                        onPick(null)
                        page = 1
                        activePicker = null
                    }
                )
            )
            PermissionPolicy.entries.forEach { policy ->
                add(
                    SitePermChoice(
                        label = policy.label,
                        selected = current == policy,
                        onSelect = {
                            onPick(policy)
                            page = 1
                            activePicker = null
                        }
                    )
                )
            }
        }
        activePicker = SitePermPickerState(title = title, choices = options)
        page = 3
    }

    fun openAutoplayPicker(current: AutoplayPolicy?) {
        val options = buildList<SitePermChoice> {
            add(
                SitePermChoice(
                    label = "По умолчанию (${sitePermissions.autoplay.label})",
                    selected = current == null,
                    onSelect = {
                        applyHostChange(hostPerms.copy(autoplay = null))
                        page = 1
                        activePicker = null
                    }
                )
            )
            AutoplayPolicy.entries.forEach { policy ->
                add(
                    SitePermChoice(
                        label = policy.label,
                        selected = current == policy,
                        onSelect = {
                            applyHostChange(hostPerms.copy(autoplay = policy))
                            page = 1
                            activePicker = null
                        }
                    )
                )
            }
        }
        activePicker = SitePermPickerState(title = "Автовоспроизведение", choices = options)
        page = 3
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RufoxShapes.SheetCompact
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                RufoxMotion.sharedAxisX(forward = targetState > initialState, durationMillis = 360)
                    .using(SizeTransform(clip = false))
            },
            label = "rufoxShieldPageTransition"
        ) { activePage ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activePage) {
                    0 -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RufoxShapes.Card)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(host, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (tab.isSecure) "Защищённое HTTPS-соединение" else "Незащищённое соединение",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RufoxStatusPill(
                                text = if (tab.isSecure) "HTTPS" else "HTTP",
                                tone = if (tab.isSecure) StatusTone.OK else StatusTone.WARN
                            )
                        }

                        val showDarkToggle = darkSitesGlobalEnabled && validHost
                        val totalMainRows = if (showDarkToggle) 4 else 3
                        var rowIdx = 0
                        RufoxSegmentedGroup {
                            RufoxSwitchRow(
                                title = "Защита от отслеживания на сайте",
                                subtitle = if (trackingEnabledOnSite) trackingLabel else "Отключена для $host",
                                checked = trackingEnabledOnSite,
                                shape = RufoxShapes.segmented(rowIdx++, totalMainRows),
                                hapticsEnabled = hapticsEnabled,
                                onCheckedChange = { enabled ->
                                    onToggleTrackingForSite(enabled)
                                    onDismiss()
                                }
                            )
                            if (showDarkToggle) {
                                RufoxSwitchRow(
                                    title = "Тёмный режим на этом сайте",
                                    subtitle = if (darkModeEnabledOnSite) "Включён для $host" else "В списке исключений",
                                    checked = darkModeEnabledOnSite,
                                    shape = RufoxShapes.segmented(rowIdx++, totalMainRows),
                                    hapticsEnabled = hapticsEnabled,
                                    onCheckedChange = { enabled ->
                                        onToggleDarkModeForSite(host, enabled)
                                        onDismiss()
                                    }
                                )
                            }
                            RufoxSegmentedRow(
                                title = "Разрешения для сайта",
                                subtitle = if (overrideCount > 0) "Изменено правил: $overrideCount" else "По умолчанию для $host",
                                shape = RufoxShapes.segmented(rowIdx++, totalMainRows),
                                showChevron = true,
                                hapticsEnabled = hapticsEnabled,
                                onClick = {
                                    if (validHost) {
                                        page = 1
                                    } else {
                                        onDismiss()
                                        onOpenGlobalPermissions()
                                    }
                                }
                            )
                            RufoxSegmentedRow(
                                title = "Сертификаты Минцифры",
                                subtitle = when {
                                    coveringMinistry.isNotEmpty() -> "Активно (${coveringMinistry.first()})"
                                    isCustomMinistryHost -> "Активно (добавлен домен)"
                                    else -> MinistryCertPolicy.summary(ministryConfig)
                                },
                                shape = RufoxShapes.segmented(rowIdx, totalMainRows),
                                showChevron = true,
                                hapticsEnabled = hapticsEnabled,
                                onClick = {
                                    if (validHost) {
                                        page = 2
                                    } else {
                                        onDismiss()
                                        onOpenGlobalMinistry()
                                    }
                                }
                            )
                        }
                    }

                    1 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RufoxCircleButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                hapticsEnabled = hapticsEnabled,
                                onClick = { page = 0 }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Разрешения сайта",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$host · выберите разрешение",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val autoplayOverride = hostPerms.autoplay
                        val autoplayText = if (autoplayOverride == null) {
                            "По умолчанию (${sitePermissions.autoplay.label})"
                        } else {
                            autoplayOverride.label
                        }
                        val siteRows = listOf(
                            Triple("Автовоспроизведение", autoplayText, autoplayOverride != null) to {
                                openAutoplayPicker(autoplayOverride)
                            },
                            Triple("Камера", policyStatusText(hostPerms.camera, sitePermissions.camera), hostPerms.camera != null) to {
                                openPolicyPicker("Камера", hostPerms.camera, sitePermissions.camera) {
                                    applyHostChange(hostPerms.copy(camera = it))
                                }
                            },
                            Triple("Местоположение", policyStatusText(hostPerms.location, sitePermissions.location), hostPerms.location != null) to {
                                openPolicyPicker("Местоположение", hostPerms.location, sitePermissions.location) {
                                    applyHostChange(hostPerms.copy(location = it))
                                }
                            },
                            Triple("Микрофон", policyStatusText(hostPerms.microphone, sitePermissions.microphone), hostPerms.microphone != null) to {
                                openPolicyPicker("Микрофон", hostPerms.microphone, sitePermissions.microphone) {
                                    applyHostChange(hostPerms.copy(microphone = it))
                                }
                            },
                            Triple("Уведомления", policyStatusText(hostPerms.notifications, sitePermissions.notifications), hostPerms.notifications != null) to {
                                openPolicyPicker("Уведомления", hostPerms.notifications, sitePermissions.notifications) {
                                    applyHostChange(hostPerms.copy(notifications = it))
                                }
                            },
                            Triple("Постоянное хранилище", policyStatusText(hostPerms.persistentStorage, sitePermissions.persistentStorage), hostPerms.persistentStorage != null) to {
                                openPolicyPicker("Постоянное хранилище", hostPerms.persistentStorage, sitePermissions.persistentStorage) {
                                    applyHostChange(hostPerms.copy(persistentStorage = it))
                                }
                            },
                            Triple("Межсайтовые куки", policyStatusText(hostPerms.crossSiteCookies, sitePermissions.crossSiteCookies), hostPerms.crossSiteCookies != null) to {
                                openPolicyPicker("Межсайтовые куки", hostPerms.crossSiteCookies, sitePermissions.crossSiteCookies) {
                                    applyHostChange(hostPerms.copy(crossSiteCookies = it))
                                }
                            },
                            Triple("Защищённое содержимое (DRM)", policyStatusText(hostPerms.drmContent, sitePermissions.drmContent), hostPerms.drmContent != null) to {
                                openPolicyPicker("Защищённое содержимое (DRM)", hostPerms.drmContent, sitePermissions.drmContent) {
                                    applyHostChange(hostPerms.copy(drmContent = it))
                                }
                            },
                            Triple("Приложения и службы", policyStatusText(hostPerms.deviceAppsAndServices, sitePermissions.deviceAppsAndServices), hostPerms.deviceAppsAndServices != null) to {
                                openPolicyPicker("Приложения и службы", hostPerms.deviceAppsAndServices, sitePermissions.deviceAppsAndServices) {
                                    applyHostChange(hostPerms.copy(deviceAppsAndServices = it))
                                }
                            },
                            Triple("Устройства локальной сети", policyStatusText(hostPerms.localNetworkDevices, sitePermissions.localNetworkDevices), hostPerms.localNetworkDevices != null) to {
                                openPolicyPicker("Устройства локальной сети", hostPerms.localNetworkDevices, sitePermissions.localNetworkDevices) {
                                    applyHostChange(hostPerms.copy(localNetworkDevices = it))
                                }
                            }
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            RufoxSegmentedGroup {
                                siteRows.forEachIndexed { idx, (meta, onRowClick) ->
                                    val (label, valueText, isOverridden) = meta
                                    RufoxSegmentedRow(
                                        title = label,
                                        subtitle = valueText,
                                        shape = RufoxShapes.segmented(idx, siteRows.size),
                                        hapticsEnabled = hapticsEnabled,
                                        onClick = onRowClick,
                                        trailing = if (isOverridden) {
                                            {
                                                RufoxStatusPill(text = "Своё", tone = StatusTone.PRIMARY)
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (overrideCount > 0) {
                                RufoxPillButton(
                                    text = "Сбросить для сайта",
                                    primary = false,
                                    danger = true,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = { onUpdateHostPermissions(host, null) }
                                )
                            }
                            RufoxPillButton(
                                text = "Общие настройки",
                                primary = false,
                                hapticsEnabled = hapticsEnabled,
                                onClick = {
                                    onDismiss()
                                    onOpenGlobalPermissions()
                                }
                            )
                        }
                    }

                    2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RufoxCircleButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                hapticsEnabled = hapticsEnabled,
                                onClick = { page = 0 }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Сертификаты Минцифры",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = host,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RufoxShapes.Card)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RufoxStatusPill(
                                text = if (ministryActiveForHost) "Доверие активно для $host" else "Не применяется для $host",
                                tone = if (ministryActiveForHost) StatusTone.OK else StatusTone.PRIMARY
                            )
                            Text(
                                text = when {
                                    coveringMinistry.isNotEmpty() -> "Покрывается правилом: ${coveringMinistry.joinToString(", ")}."
                                    isCustomMinistryHost -> "Домен добавлен в персональный список доверия Минцифры."
                                    else -> "Домен вне включённых зон (.ru/.рф/.su). Можно добавить его точечно ниже."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (coveringMinistry.isEmpty()) {
                            RufoxSwitchRow(
                                title = "Доверять Минцифре для $host",
                                checked = isCustomMinistryHost,
                                shape = RufoxShapes.Card,
                                hapticsEnabled = hapticsEnabled,
                                onCheckedChange = { enable -> onToggleMinistryHost(host, enable) }
                            )
                        }

                        RufoxPillButton(
                            text = "Все настройки Минцифры",
                            primary = false,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                onDismiss()
                                onOpenGlobalMinistry()
                            }
                        )
                    }

                    3 -> {
                        val picker = activePicker
                        if (picker != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RufoxCircleButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Назад",
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        page = 1
                                        activePicker = null
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = picker.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = host,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            RufoxSegmentedGroup {
                                picker.choices.forEachIndexed { idx, choice ->
                                    RufoxSegmentedRow(
                                        title = choice.label,
                                        shape = RufoxShapes.segmented(idx, picker.choices.size),
                                        hapticsEnabled = hapticsEnabled,
                                        onClick = choice.onSelect,
                                        trailing = {
                                            Icon(
                                                imageVector = if (choice.selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (choice.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteInlineIconChip(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    enabled: Boolean = true,
    confirmed: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = when {
            confirmed -> ext.okSoft
            active && enabled -> ext.primarySoft
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(durationMillis = 220, easing = RufoxMotion.emphasizedDecelerate),
        label = "siteChipBg"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
            confirmed -> ext.ok
            active -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 220, easing = RufoxMotion.emphasizedDecelerate),
        label = "siteChipTint"
    )
    val confirmScale by animateFloatAsState(
        targetValue = if (confirmed) 1.04f else 1f,
        animationSpec = RufoxMotion.expressiveSpatialSpec(),
        label = "siteChipConfirmScale"
    )
    val clickMod = when {
        !enabled -> Modifier
        onLongClick != null -> Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick
        )
        else -> Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = confirmScale
                scaleY = confirmScale
            }
            .then(if (enabled) Modifier.rufoxPressScale(interactionSource, pressedScale = 0.95f) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .then(clickMod),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = confirmed,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.6f,
                    animationSpec = tween(220, easing = RufoxMotion.emphasizedDecelerate)
                )) togetherWith (fadeOut(tween(110)) + scaleOut(
                    targetScale = 0.7f,
                    animationSpec = tween(110)
                ))
            },
            label = "siteChipIconMorph"
        ) { isConfirmed ->
            Icon(
                imageVector = if (isConfirmed) Icons.Rounded.Check else icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MenuToolIconTile(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    }
    Box(
        modifier = modifier
            .height(54.dp)
            .rufoxPressScale(interactionSource, pressedScale = 0.95f)
            .clip(RufoxShapes.Tile)
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
            .then(clickMod),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun LibraryCard(
    icon: ImageVector,
    title: String,
    customIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(64.dp)
            .rufoxPressScale(interactionSource, pressedScale = 0.95f)
            .clip(RufoxShapes.Tile)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        if (customIcon != null) {
            customIcon()
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
