package org.rufox.next.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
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
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.model.RufoxTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RufoxMenuBottomSheet(
    activeTab: RufoxTab?,
    isBookmarked: Boolean,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopTab: () -> Unit,
    onOpenInContainer: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenMinistry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var urlExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeTab != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RufoxShapes.Card)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RufoxShapes.Card)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SiteInlineChip(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Копировать",
                            active = false,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onCopyUrl(activeTab.url)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SiteInlineChip(
                            icon = Icons.Rounded.Share,
                            label = "Поделиться",
                            active = false,
                            onClick = {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                onShareUrl(activeTab.url)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SiteInlineChip(
                            icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            label = if (isBookmarked) "В закладках" else "В закладки",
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
                MenuToolTile(
                    icon = Icons.Rounded.DesktopWindows,
                    label = "Версия ПК",
                    active = activeTab?.isDesktopMode == true,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onToggleDesktopTab()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                MenuToolTile(
                    icon = Icons.Rounded.GridView,
                    label = "В контейнер",
                    active = activeTab?.contextId != null,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onOpenInContainer()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                MenuToolTile(
                    icon = Icons.Rounded.Shield,
                    label = "Минцифра",
                    active = false,
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onOpenMinistry()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryCard(
                    icon = Icons.Rounded.Bookmark,
                    title = "Закладки",
                    subtitle = "Папки и ссылки",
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
                    subtitle = "Недавние сайты",
                    onClick = {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onDismiss()
                        onOpenHistory()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            RufoxSegmentedRow(
                title = "Настройки",
                subtitle = "Внешний вид, контейнеры, бэкап, Минцифра",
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

@Composable
private fun SiteInlineChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MenuToolTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalRufoxColors.current
    Column(
        modifier = modifier
            .height(68.dp)
            .clip(RufoxShapes.Tile)
            .background(if (active) ext.primarySoft else MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 1.dp,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RufoxShapes.Tile
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RufoxShapes.Tile)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RufoxShapes.Tile)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
