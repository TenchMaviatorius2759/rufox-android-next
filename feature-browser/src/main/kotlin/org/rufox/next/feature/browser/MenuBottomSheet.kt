package org.rufox.next.feature.browser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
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
    isBookmarked: Boolean,
    activeExtensions: List<InstalledExtensionInfo>,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopTab: () -> Unit,
    onTranslatePage: () -> Unit,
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
            if (activeTab != null) {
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
                        Text(
                            text = activeTab.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = "Копировать",
                            active = false,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onCopyUrl(activeTab.url)
                                onDismiss()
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
                    active = false,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onTranslatePage()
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
                        val badge = extInfo.badgeText
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    onDismiss()
                                    onOpenExtensionAction(extInfo)
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = extInfo.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!badge.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(ext.primarySoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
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
                    title = "Загрузки",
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
                showChevron = true,
                hapticsEnabled = hapticsEnabled,
                onClick = {
                    onDismiss()
                    onOpenSettings()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RufoxContextMenuSheet(
    data: ContextMenuData,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpenNewTab: (String) -> Unit,
    onOpenPrivateTab: (String) -> Unit,
    onOpenInContainer: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val primaryUrl = data.linkUri ?: data.srcUri ?: return
    val headerTitle = data.linkText?.takeIf { it.isNotBlank() } ?: data.title?.takeIf { it.isNotBlank() } ?: RufoxUrlResolver.extractHost(primaryUrl)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RufoxShapes.SheetCompact
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RufoxShapes.Card)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = primaryUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val linkUri = data.linkUri
            val srcUri = data.srcUri
            val rows = buildList<Triple<String, ImageVector, () -> Unit>> {
                if (linkUri != null) {
                    add(Triple("Открыть в новой вкладке", Icons.AutoMirrored.Rounded.OpenInNew) { onOpenNewTab(linkUri) })
                    add(Triple("Открыть в Инкогнито", RufoxIcons.IncognitoMask) { onOpenPrivateTab(linkUri) })
                    add(Triple("Открыть в контейнере", RufoxIcons.Container) { onOpenInContainer(linkUri) })
                }
                if (srcUri != null && data.isImage) {
                    add(Triple("Открыть изображение", Icons.Rounded.Image) { onOpenNewTab(srcUri) })
                }
                add(Triple("Копировать адрес", Icons.Rounded.ContentCopy) { onCopyUrl(primaryUrl) })
                add(Triple("Поделиться", Icons.Rounded.Share) { onShareUrl(primaryUrl) })
            }

            RufoxSegmentedGroup {
                rows.forEachIndexed { idx, (label, icon, action) ->
                    RufoxSegmentedRow(
                        title = label,
                        icon = icon,
                        shape = RufoxShapes.segmented(idx, rows.size),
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

private data class SitePermRow(
    val label: String,
    val valueText: String,
    val isOverridden: Boolean,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RufoxSiteInfoSheet(
    tab: RufoxTab,
    trackingLabel: String,
    trackingEnabledOnSite: Boolean,
    sitePermissions: SitePermissionsConfig,
    ministryConfig: MinistryCertConfig,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onToggleTrackingForSite: (Boolean) -> Unit,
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

    val coveringMinistry = remember(host, ministryConfig) {
        if (validHost) MinistryCertPolicy.coveringRules(host, ministryConfig) else emptyList()
    }
    val isCustomMinistryHost = remember(host, ministryConfig) {
        validHost && ministryConfig.customDomains.any { MinistryCertPolicy.normalizeInput(it) == host }
    }
    val ministryActiveForHost = coveringMinistry.isNotEmpty() || isCustomMinistryHost

    fun nextPolicy(current: PermissionPolicy?): PermissionPolicy? {
        return when (current) {
            null -> PermissionPolicy.ALLOW
            PermissionPolicy.ALLOW -> PermissionPolicy.BLOCK
            PermissionPolicy.BLOCK -> PermissionPolicy.ASK
            PermissionPolicy.ASK -> null
        }
    }

    fun nextAutoplay(current: AutoplayPolicy?): AutoplayPolicy? {
        return when (current) {
            null -> AutoplayPolicy.ALLOW
            AutoplayPolicy.ALLOW -> AutoplayPolicy.BLOCK_AUDIO
            AutoplayPolicy.BLOCK_AUDIO -> AutoplayPolicy.BLOCK_ALL
            AutoplayPolicy.BLOCK_ALL -> null
        }
    }

    fun policyStatusText(override: PermissionPolicy?, fallback: PermissionPolicy): String {
        return if (override == null) "По умолчанию (${fallback.label})" else override.label
    }

    fun applyHostChange(updated: SiteHostPermissions) {
        if (!validHost) return
        onUpdateHostPermissions(host, if (updated.overrideCount() == 0) null else updated)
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
                val forward = targetState > initialState
                val enter = slideInHorizontally(RufoxMotion.effectsSpec(180)) { if (forward) it / 8 else -it / 8 } +
                    fadeIn(RufoxMotion.effectsSpec(150))
                val exit = slideOutHorizontally(RufoxMotion.effectsSpec(140)) { if (forward) -it / 10 else it / 10 } +
                    fadeOut(RufoxMotion.effectsSpec(110))
                (enter togetherWith exit).using(SizeTransform(clip = false))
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

                    RufoxSegmentedGroup {
                        RufoxSwitchRow(
                            title = "Защита от отслеживания на сайте",
                            subtitle = if (trackingEnabledOnSite) trackingLabel else "Отключена для $host",
                            checked = trackingEnabledOnSite,
                            shape = RufoxShapes.segmented(0, 3),
                            hapticsEnabled = hapticsEnabled,
                            onCheckedChange = { enabled ->
                                onToggleTrackingForSite(enabled)
                                onDismiss()
                            }
                        )
                        RufoxSegmentedRow(
                            title = "Разрешения для сайта",
                            subtitle = if (overrideCount > 0) "Изменено правил: $overrideCount" else "По умолчанию для $host",
                            shape = RufoxShapes.segmented(1, 3),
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
                            shape = RufoxShapes.segmented(2, 3),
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
                                text = "$host · нажмите для смены",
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
                        SitePermRow("Автовоспроизведение", autoplayText, autoplayOverride != null) {
                            applyHostChange(hostPerms.copy(autoplay = nextAutoplay(autoplayOverride)))
                        },
                        SitePermRow("Камера", policyStatusText(hostPerms.camera, sitePermissions.camera), hostPerms.camera != null) {
                            applyHostChange(hostPerms.copy(camera = nextPolicy(hostPerms.camera)))
                        },
                        SitePermRow("Местоположение", policyStatusText(hostPerms.location, sitePermissions.location), hostPerms.location != null) {
                            applyHostChange(hostPerms.copy(location = nextPolicy(hostPerms.location)))
                        },
                        SitePermRow("Микрофон", policyStatusText(hostPerms.microphone, sitePermissions.microphone), hostPerms.microphone != null) {
                            applyHostChange(hostPerms.copy(microphone = nextPolicy(hostPerms.microphone)))
                        },
                        SitePermRow("Уведомления", policyStatusText(hostPerms.notifications, sitePermissions.notifications), hostPerms.notifications != null) {
                            applyHostChange(hostPerms.copy(notifications = nextPolicy(hostPerms.notifications)))
                        },
                        SitePermRow("Постоянное хранилище", policyStatusText(hostPerms.persistentStorage, sitePermissions.persistentStorage), hostPerms.persistentStorage != null) {
                            applyHostChange(hostPerms.copy(persistentStorage = nextPolicy(hostPerms.persistentStorage)))
                        },
                        SitePermRow("Межсайтовые куки", policyStatusText(hostPerms.crossSiteCookies, sitePermissions.crossSiteCookies), hostPerms.crossSiteCookies != null) {
                            applyHostChange(hostPerms.copy(crossSiteCookies = nextPolicy(hostPerms.crossSiteCookies)))
                        },
                        SitePermRow("Защищённое содержимое (DRM)", policyStatusText(hostPerms.drmContent, sitePermissions.drmContent), hostPerms.drmContent != null) {
                            applyHostChange(hostPerms.copy(drmContent = nextPolicy(hostPerms.drmContent)))
                        },
                        SitePermRow("Приложения и службы", policyStatusText(hostPerms.deviceAppsAndServices, sitePermissions.deviceAppsAndServices), hostPerms.deviceAppsAndServices != null) {
                            applyHostChange(hostPerms.copy(deviceAppsAndServices = nextPolicy(hostPerms.deviceAppsAndServices)))
                        },
                        SitePermRow("Устройства локальной сети", policyStatusText(hostPerms.localNetworkDevices, sitePermissions.localNetworkDevices), hostPerms.localNetworkDevices != null) {
                            applyHostChange(hostPerms.copy(localNetworkDevices = nextPolicy(hostPerms.localNetworkDevices)))
                        }
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        RufoxSegmentedGroup {
                            siteRows.forEachIndexed { idx, row ->
                                RufoxSegmentedRow(
                                    title = row.label,
                                    subtitle = row.valueText,
                                    shape = RufoxShapes.segmented(idx, siteRows.size),
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = row.onClick,
                                    trailing = if (row.isOverridden) {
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun MenuToolIconTile(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RufoxShapes.Tile)
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick),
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(64.dp)
            .clip(RufoxShapes.Tile)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
