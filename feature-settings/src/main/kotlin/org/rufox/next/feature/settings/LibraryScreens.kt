package org.rufox.next.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExpandableSearchBar
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxTopTitle
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.model.DomainCookieGroup
import org.rufox.next.core.model.DownloadDeletePolicy
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.HistoryClearRange
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxCookieItem
import org.rufox.next.core.model.RufoxDownloadItem
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxUrlResolver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    history: List<RufoxHistoryItem>,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onClearHistoryRange: (HistoryClearRange) -> Unit,
    onBack: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var selectedRange by remember { mutableStateOf(HistoryClearRange.ALL_TIME) }

    val filtered = remember(history, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) history else history.filter {
            it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(title = "История")

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    RufoxSegmentedRow(title = "История пуста")
                }
            } else {
                itemsIndexed(filtered, key = { idx, item -> "${item.url}_${item.visitedAt}_$idx" }) { idx, item ->
                    RufoxSegmentedRow(
                        title = item.title,
                        subtitle = RufoxUrlResolver.extractHost(item.url).ifEmpty { item.url },
                        shape = RufoxShapes.segmented(idx, filtered.size),
                        iconBackground = Color.Transparent,
                        leadingContent = {
                            RufoxFaviconIcon(
                                url = item.url,
                                fallbackText = item.title.take(2),
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                size = 34.dp,
                                cornerRadius = 10.dp
                            )
                        },
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onOpenUrl(item.url) }
                    )
                }
            }
        }

        RufoxBottomDock(
            onBack = onBack,
            hideBackButton = searchExpanded,
            hapticsEnabled = hapticsEnabled
        ) {
            if (searchExpanded) {
                RufoxExpandableSearchBar(
                    expanded = true,
                    query = query,
                    placeholder = "Поиск в истории",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
                RufoxExpandableSearchBar(
                    expanded = false,
                    query = query,
                    placeholder = "Поиск в истории",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it }
                )
            }
            if (history.isNotEmpty()) {
                val ext = LocalRufoxColors.current
                RufoxCircleButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Очистить историю",
                    containerColor = ext.dangerSoft,
                    contentColor = ext.danger,
                    hapticsEnabled = hapticsEnabled,
                    onClick = { showClearDialog = true }
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Очистить историю", style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    HistoryClearRange.entries.forEachIndexed { idx, range ->
                        val selected = selectedRange == range
                        RufoxSegmentedRow(
                            title = range.label,
                            shape = RufoxShapes.segmented(idx, HistoryClearRange.entries.size),
                            hapticsEnabled = hapticsEnabled,
                            onClick = { selectedRange = range },
                            trailing = {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                }
            },
            dismissButton = {
                RufoxPillButton(text = "Отмена", primary = false) { showClearDialog = false }
            },
            confirmButton = {
                RufoxPillButton(text = "Очистить", primary = false, danger = true) {
                    onClearHistoryRange(selectedRange)
                    showClearDialog = false
                }
            }
        )
    }
}

@Composable
fun DownloadsScreen(
    downloads: List<RufoxDownloadItem>,
    downloadFolderPath: String,
    deletePolicy: DownloadDeletePolicy,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenDownload: (RufoxDownloadItem) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (RufoxDownloadItem) -> Unit,
    onRetryDownload: (RufoxDownloadItem) -> Unit,
    onCancelDownload: (RufoxDownloadItem) -> Unit,
    onDeleteDownload: (RufoxDownloadItem, deleteFile: Boolean) -> Unit,
    onClearFinished: (deleteFiles: Boolean) -> Unit,
    onOpenDownloadSettings: () -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<RufoxDownloadItem?>(null) }

    val filtered = remember(downloads, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) downloads else downloads.filter {
            it.fileName.lowercase().contains(q) || it.url.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = "Загрузки",
            subtitle = downloadFolderPath
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    RufoxSegmentedRow(
                        title = "Загрузок пока нет",
                        subtitle = "Папка сохранения: $downloadFolderPath"
                    )
                }
            } else {
                itemsIndexed(filtered, key = { _, d -> d.id }) { idx, item ->
                    val shape = RufoxShapes.segmented(idx, filtered.size)
                    val host = RufoxUrlResolver.extractHost(item.url)
                    val sizeLabel = when {
                        item.status == DownloadStatus.IN_PROGRESS && item.totalBytes > 0L ->
                            "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}"
                        item.status == DownloadStatus.IN_PROGRESS ->
                            "Загрузка: ${formatBytes(item.downloadedBytes)}"
                        item.status == DownloadStatus.PAUSED && item.totalBytes > 0L ->
                            "На паузе · ${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}"
                        item.status == DownloadStatus.PAUSED ->
                            "На паузе · ${formatBytes(item.downloadedBytes)}"
                        item.status == DownloadStatus.COMPLETED ->
                            "${formatBytes(item.downloadedBytes)} · $host"
                        item.status == DownloadStatus.FAILED ->
                            "Ошибка загрузки · $host"
                        else -> "Отменено · $host"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable(enabled = item.status == DownloadStatus.COMPLETED) {
                                onOpenDownload(item)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when (item.status) {
                                            DownloadStatus.COMPLETED -> ext.okSoft
                                            DownloadStatus.FAILED -> ext.dangerSoft
                                            DownloadStatus.PAUSED -> ext.warnSoft
                                            else -> ext.primarySoft
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (item.status == DownloadStatus.PAUSED) Icons.Rounded.Pause else Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = when (item.status) {
                                        DownloadStatus.COMPLETED -> ext.ok
                                        DownloadStatus.FAILED -> ext.danger
                                        DownloadStatus.PAUSED -> ext.warn
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.fileName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sizeLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                when (item.status) {
                                    DownloadStatus.IN_PROGRESS -> {
                                        if (item.supportsResume) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onPauseDownload(item.id) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Pause,
                                                    contentDescription = "Пауза",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { onCancelDownload(item) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Отменить",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    DownloadStatus.PAUSED -> {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { onResumeDownload(item) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Продолжить",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { pendingDeleteItem = item },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Удалить",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    DownloadStatus.COMPLETED -> {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { onOpenDownload(item) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = "Открыть файл",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { pendingDeleteItem = item },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Удалить",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { onRetryDownload(item) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Повторить",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { pendingDeleteItem = item },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Удалить",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (item.status == DownloadStatus.IN_PROGRESS || item.status == DownloadStatus.PAUSED) {
                            val barColor = if (item.status == DownloadStatus.PAUSED) {
                                ext.warn
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                            if (item.totalBytes > 0L) {
                                val progress = (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            } else if (item.status == DownloadStatus.IN_PROGRESS) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            }
                        }
                    }
                }
            }
        }

        RufoxBottomDock(
            onBack = onBack,
            hideBackButton = searchExpanded,
            hapticsEnabled = hapticsEnabled
        ) {
            if (searchExpanded) {
                RufoxExpandableSearchBar(
                    expanded = true,
                    query = query,
                    placeholder = "Поиск загрузок",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
                RufoxExpandableSearchBar(
                    expanded = false,
                    query = query,
                    placeholder = "Поиск загрузок",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it }
                )
                RufoxCircleButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Параметры загрузки",
                    hapticsEnabled = hapticsEnabled,
                    onClick = onOpenDownloadSettings
                )
            }
            if (downloads.any { it.status != DownloadStatus.IN_PROGRESS && it.status != DownloadStatus.PAUSED }) {
                RufoxCircleButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Очистить список загрузок",
                    containerColor = ext.dangerSoft,
                    contentColor = ext.danger,
                    hapticsEnabled = hapticsEnabled,
                    onClick = { showClearDialog = true }
                )
            }
        }
    }

    pendingDeleteItem?.let { item ->
        val isCompletedWithFile = item.status == DownloadStatus.COMPLETED && !item.contentUri.isNullOrBlank()
        var alsoDeleteFile by remember(item.id, deletePolicy) {
            mutableStateOf(deletePolicy == DownloadDeletePolicy.HISTORY_AND_FILE)
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Удалить загрузку?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val info = when {
                        !isCompletedWithFile -> "Запись «${item.fileName}» будет удалена."
                        deletePolicy == DownloadDeletePolicy.HISTORY_ONLY ->
                            "Убрать «${item.fileName}» из истории загрузок? Файл останется на устройстве."
                        deletePolicy == DownloadDeletePolicy.HISTORY_AND_FILE ->
                            "Удалить «${item.fileName}» из истории загрузок и из памяти устройства?"
                        else -> "Выберите, нужно ли удалить файл «${item.fileName}» с устройства."
                    }
                    Text(
                        text = info,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isCompletedWithFile && deletePolicy == DownloadDeletePolicy.ASK) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { alsoDeleteFile = !alsoDeleteFile }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = alsoDeleteFile,
                                onCheckedChange = { alsoDeleteFile = it }
                            )
                            Text(
                                text = "Также удалить файл из памяти устройства",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { pendingDeleteItem = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    val removeDiskFile = when {
                        !isCompletedWithFile -> true
                        deletePolicy == DownloadDeletePolicy.HISTORY_ONLY -> false
                        deletePolicy == DownloadDeletePolicy.HISTORY_AND_FILE -> true
                        else -> alsoDeleteFile
                    }
                    onDeleteDownload(item, removeDiskFile)
                    pendingDeleteItem = null
                }
            }
        )
    }

    if (showClearDialog) {
        var alsoDeleteFiles by remember(deletePolicy) {
            mutableStateOf(deletePolicy == DownloadDeletePolicy.HISTORY_AND_FILE)
        }
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Очистить список загрузок", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when (deletePolicy) {
                            DownloadDeletePolicy.HISTORY_ONLY ->
                                "Убрать завершённые загрузки из истории? Файлы останутся на устройстве."
                            DownloadDeletePolicy.HISTORY_AND_FILE ->
                                "Удалить завершённые загрузки из истории и из памяти устройства?"
                            DownloadDeletePolicy.ASK ->
                                "Убрать завершённые загрузки из списка?"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (deletePolicy == DownloadDeletePolicy.ASK) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { alsoDeleteFiles = !alsoDeleteFiles }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = alsoDeleteFiles,
                                onCheckedChange = { alsoDeleteFiles = it }
                            )
                            Text(
                                text = "Также удалить файлы с устройства",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showClearDialog = false } },
            confirmButton = {
                RufoxPillButton(text = "Очистить", primary = false, danger = true) {
                    val removeFiles = when (deletePolicy) {
                        DownloadDeletePolicy.HISTORY_ONLY -> false
                        DownloadDeletePolicy.HISTORY_AND_FILE -> true
                        DownloadDeletePolicy.ASK -> alsoDeleteFiles
                    }
                    onClearFinished(removeFiles)
                    showClearDialog = false
                }
            }
        )
    }
}

private sealed interface CookieExportRequest {
    data class Bulk(val cookies: List<RufoxCookieItem>, val filtered: Boolean) : CookieExportRequest
    data class Site(val baseDomain: String) : CookieExportRequest
}

@Composable
fun CookiesScreen(
    cookieGroups: List<DomainCookieGroup>,
    fallbackDomains: List<String>,
    containers: List<RufoxContainer>,
    cookieAutoDelete: Boolean,
    keptSites: Set<String>,
    isLoading: Boolean,
    statusMessage: String?,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onToggleAutoDelete: (Boolean) -> Unit,
    onToggleKeepSite: (baseDomain: String, keep: Boolean) -> Unit,
    onRefresh: () -> Unit,
    onRemoveSingleCookie: (RufoxCookieItem) -> Unit,
    onClearSite: (baseDomain: String, everything: Boolean) -> Unit,
    onClearAllCookies: () -> Unit,
    onExportCookies: (cookies: List<RufoxCookieItem>, password: String?) -> Unit,
    onExportSiteCookies: (baseDomain: String, password: String) -> Unit,
    onImportCookies: () -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var expandedDomains by remember { mutableStateOf<Set<String>>(emptySet()) }
    var inspectedCookie by remember { mutableStateOf<RufoxCookieItem?>(null) }
    var deleteSiteTarget by remember { mutableStateOf<DomainCookieGroup?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showTransferMenu by remember { mutableStateOf(false) }
    var exportRequest by remember { mutableStateOf<CookieExportRequest?>(null) }

    val containerNames = remember(containers) { containers.associate { it.id to it.name } }
    val mergedGroups = remember(cookieGroups, fallbackDomains) {
        val byHost = LinkedHashMap<String, DomainCookieGroup>()
        cookieGroups.forEach { byHost[it.host] = it }
        fallbackDomains.forEach { host ->
            if (!byHost.containsKey(host)) {
                byHost[host] = DomainCookieGroup(host = host, cookies = emptyList())
            }
        }
        byHost.values.toList()
    }
    val needle = query.trim().lowercase()
    val filtered = remember(mergedGroups, needle) {
        if (needle.isEmpty()) {
            mergedGroups
        } else {
            mergedGroups.mapNotNull { grp ->
                if (grp.host.lowercase().contains(needle)) {
                    grp
                } else {
                    val matched = grp.cookies.filter {
                        it.host.lowercase().contains(needle) || it.name.lowercase().contains(needle)
                    }
                    matched.takeIf { it.isNotEmpty() }?.let { grp.copy(cookies = it) }
                }
            }
        }
    }
    val totalCookies = remember(cookieGroups) { cookieGroups.sumOf { it.cookies.size } }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = "Cookie менеджер",
            subtitle = if (isLoading) "Загрузка cookie…" else "${cookieGroups.size} сайтов · $totalCookies cookie"
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "autodelete") {
                RufoxSegmentedGroup {
                    RufoxSwitchRow(
                        title = "Автоочистка cookie закрытых сайтов",
                        subtitle = "Очищать cookie, кэш и хранилище после закрытия вкладок (кроме закреплённых)",
                        checked = cookieAutoDelete,
                        shape = RufoxShapes.Card,
                        hapticsEnabled = hapticsEnabled,
                        onCheckedChange = onToggleAutoDelete
                    )
                }
                Spacer(Modifier.height(8.dp))
                AnimatedVisibility(
                    visible = !statusMessage.isNullOrBlank(),
                    enter = RufoxMotion.expandSectionEnter(),
                    exit = RufoxMotion.expandSectionExit()
                ) {
                    if (!statusMessage.isNullOrBlank()) {
                        Column {
                            RufoxStatusPill(text = statusMessage, tone = StatusTone.OK)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    RufoxSegmentedRow(title = "Cookie пока не обнаружены")
                }
            } else {
                itemsIndexed(filtered, key = { _, g -> g.host }) { idx, group ->
                    val isOpen = needle.isNotEmpty() || group.host in expandedDomains
                    val isKept = group.host in keptSites
                    val chevronAngle by animateFloatAsState(
                        targetValue = if (isOpen) 180f else 0f,
                        animationSpec = RufoxMotion.spatialSpec(),
                        label = "cookieChevron"
                    )
                    val storeLabels = group.cookies
                        .map { storeDisplayName(it.storeId, containerNames) }
                        .distinct()
                    val subtitle = buildString {
                        if (group.cookies.isEmpty()) {
                            append("Кэш / данные сайта")
                        } else {
                            append("${group.cookies.size} cookie")
                            if (storeLabels.isNotEmpty()) {
                                append(" · ")
                                append(storeLabels.joinToString(", "))
                            }
                        }
                        if (isKept) append(" · Закреплён")
                    }

                    Column(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .clip(RufoxShapes.segmented(idx, filtered.size))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedDomains = if (group.host in expandedDomains) {
                                        expandedDomains - group.host
                                    } else {
                                        expandedDomains + group.host
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(chevronAngle)
                            )
                            RufoxFaviconIcon(
                                url = "https://${group.host}",
                                fallbackText = group.host.take(2),
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                size = 32.dp,
                                cornerRadius = 10.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = group.host,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isKept) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isKept) ext.primarySoft else Color.Transparent)
                                    .clickable { onToggleKeepSite(group.host, !isKept) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = if (isKept) "Снять защиту от автоочистки" else "Защитить от автоочистки",
                                    tint = if (isKept) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { deleteSiteTarget = group },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить данные сайта",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isOpen,
                            enter = RufoxMotion.expandSectionEnter(),
                            exit = RufoxMotion.expandSectionExit()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (group.cookies.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RufoxPillButton(
                                            text = "Экспорт cookie сайта",
                                            primary = false,
                                            hapticsEnabled = hapticsEnabled
                                        ) {
                                            exportRequest = CookieExportRequest.Site(group.host)
                                        }
                                    }
                                    group.cookies.forEach { c ->
                                        val storeName = storeDisplayName(c.storeId, containerNames)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RufoxShapes.Tile)
                                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                                .clickable { inspectedCookie = c }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = c.name.ifEmpty { "—" },
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${c.host}${c.path} · $storeName · ${formatCookieExpiry(c)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onRemoveSingleCookie(c) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Удалить cookie",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Активных cookie нет. Нажмите корзину, чтобы очистить кэш и хранилище сайта.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        RufoxBottomDock(
            onBack = onBack,
            hideBackButton = searchExpanded,
            hapticsEnabled = hapticsEnabled
        ) {
            if (searchExpanded) {
                RufoxExpandableSearchBar(
                    expanded = true,
                    query = query,
                    placeholder = "Поиск домена или имени cookie",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
                RufoxCircleButton(
                    icon = Icons.Rounded.SwapVert,
                    contentDescription = "Импорт и экспорт cookie",
                    hapticsEnabled = hapticsEnabled,
                    onClick = { showTransferMenu = true }
                )
                RufoxCircleButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Обновить",
                    hapticsEnabled = hapticsEnabled,
                    onClick = onRefresh
                )
                RufoxExpandableSearchBar(
                    expanded = false,
                    query = query,
                    placeholder = "Поиск домена или имени cookie",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it }
                )
            }
            RufoxCircleButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = "Очистить все cookie",
                containerColor = ext.dangerSoft,
                contentColor = ext.danger,
                hapticsEnabled = hapticsEnabled,
                onClick = { showClearAllDialog = true }
            )
        }
    }

    inspectedCookie?.let { c ->
        val storeName = storeDisplayName(c.storeId, containerNames)
        val flags = buildList<String> {
            if (c.secure) add("Secure")
            if (c.httpOnly) add("HttpOnly")
            if (c.sameSite.isNotBlank()) add("SameSite=${c.sameSite}")
        }.joinToString(" · ")
        AlertDialog(
            onDismissRequest = { inspectedCookie = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = {
                Text(
                    text = c.name.ifEmpty { "—" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CookieDetailField(label = "Значение", value = c.value.ifEmpty { "—" }, monospace = true)
                        CookieDetailField(label = "Домен", value = c.domain)
                        CookieDetailField(label = "Путь", value = c.path)
                        CookieDetailField(label = "Хранилище", value = storeName)
                        CookieDetailField(label = "Срок действия", value = formatCookieExpiry(c))
                        if (c.partitionTopLevelSite.isNotEmpty()) {
                            CookieDetailField(label = "Изоляция (Partition)", value = c.partitionTopLevelSite)
                        }
                        if (c.firstPartyDomain.isNotEmpty()) {
                            CookieDetailField(label = "First-Party домен", value = c.firstPartyDomain)
                        }
                        if (flags.isNotEmpty()) {
                            CookieDetailField(label = "Флаги", value = flags)
                        }
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Закрыть", primary = false) { inspectedCookie = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onRemoveSingleCookie(c)
                    inspectedCookie = null
                }
            }
        )
    }

    deleteSiteTarget?.let { target ->
        var everything by remember(target.host) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { deleteSiteTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Удалить данные ${target.host}?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Все cookie сайта будут удалены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { everything = !everything },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = everything, onCheckedChange = { everything = it })
                        Text(
                            text = "Удалить также кэш, DOM-хранилище и сессии",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { deleteSiteTarget = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onClearSite(target.host, everything)
                    deleteSiteTarget = null
                }
            }
        )
    }

    if (showTransferMenu) {
        val visibleCookies = filtered.flatMap { it.cookies }
        AlertDialog(
            onDismissRequest = { showTransferMenu = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Перенос cookie", style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = if (needle.isNotEmpty()) "Экспортировать найденные (${visibleCookies.size})" else "Экспортировать все (${visibleCookies.size})",
                        subtitle = "AES-256-GCM или JSON",
                        shape = RufoxShapes.segmented(0, 2),
                        icon = Icons.Rounded.Upload,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            showTransferMenu = false
                            if (visibleCookies.isNotEmpty()) {
                                exportRequest = CookieExportRequest.Bulk(visibleCookies, needle.isNotEmpty())
                            }
                        }
                    )
                    RufoxSegmentedRow(
                        title = "Импортировать из файла",
                        subtitle = "Rufox JSON, обычный JSON или Netscape cookies.txt",
                        shape = RufoxShapes.segmented(1, 2),
                        icon = Icons.Rounded.Download,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            showTransferMenu = false
                            onImportCookies()
                        }
                    )
                }
            },
            confirmButton = { RufoxPillButton(text = "Закрыть", primary = false) { showTransferMenu = false } }
        )
    }

    exportRequest?.let { req ->
        var password by remember(req) { mutableStateOf("") }
        var repeat by remember(req) { mutableStateOf("") }
        var noPassword by remember(req) { mutableStateOf(false) }
        val allowNoPassword = req is CookieExportRequest.Bulk
        val withoutPassword = allowNoPassword && noPassword
        val tooShort = password.length < 8
        val mismatch = password != repeat
        val canSave = withoutPassword || (!tooShort && !mismatch)

        AlertDialog(
            onDismissRequest = { exportRequest = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Экспорт cookie", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when (req) {
                            is CookieExportRequest.Bulk -> if (req.filtered) {
                                "Будет сохранено найденных cookie: ${req.cookies.size}"
                            } else {
                                "Будет сохранено cookie: ${req.cookies.size}"
                            }
                            is CookieExportRequest.Site -> "Будут экспортированы cookie сайта ${req.baseDomain} (без сторонних разделённых cookie)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Файл cookie содержит активные сессии входа. Рекомендуется защитить его паролем (от 8 символов).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!withoutPassword) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Пароль (минимум 8 символов)") },
                            singleLine = true,
                            isError = password.isNotEmpty() && tooShort,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = repeat,
                            onValueChange = { repeat = it },
                            label = { Text("Повторите пароль") },
                            singleLine = true,
                            isError = repeat.isNotEmpty() && mismatch,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (allowNoPassword) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { noPassword = !noPassword },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = noPassword, onCheckedChange = { noPassword = it })
                            Text(
                                text = "Сохранить без пароля (открытый JSON)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (withoutPassword) {
                            Text(
                                text = "Внимание: любой, кто получит файл, сможет войти в ваши аккаунты.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { exportRequest = null } },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    if (canSave) {
                        when (req) {
                            is CookieExportRequest.Bulk -> onExportCookies(req.cookies, if (withoutPassword) null else password)
                            is CookieExportRequest.Site -> onExportSiteCookies(req.baseDomain, password)
                        }
                        exportRequest = null
                    }
                }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Очистить все cookie", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Удалить все cookie и локальные хранилища сайтов? Вы выйдете из аккаунтов на сайтах.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showClearAllDialog = false } },
            confirmButton = {
                RufoxPillButton(text = "Очистить", primary = false, danger = true) {
                    onClearAllCookies()
                    showClearAllDialog = false
                }
            }
        )
    }
}

@Composable
private fun CookieDetailField(label: String, value: String, monospace: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatCookieExpiry(c: RufoxCookieItem): String {
    if (c.session || c.expirationDate <= 0.0) return "Сессионная"
    val formatted = formatUnixSeconds(c.expirationDate.toLong())
    return if (formatted.isNotEmpty()) "до $formatted" else "Сессионная"
}

private fun storeDisplayName(storeId: String, containerNames: Map<String, String>): String {
    if (storeId == "firefox-default" || storeId.isBlank()) return "Обычный"
    val prefix = "geckoview-context-"
    if (storeId.startsWith(prefix)) {
        val cid = storeId.removePrefix(prefix)
        return containerNames[cid] ?: cid
    }
    return storeId
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 0L) return "—"
    if (bytes < 1024L) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f КБ", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f МБ", mb)
    return String.format(Locale.US, "%.2f ГБ", mb / 1024.0)
}

private fun formatUnixSeconds(epochSeconds: Long): String {
    return runCatching {
        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(epochSeconds * 1000L))
    }.getOrDefault("")
}
