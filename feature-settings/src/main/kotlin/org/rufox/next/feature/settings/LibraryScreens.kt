package org.rufox.next.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxAnimatedDownloadIcon
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExpandableSearchBar
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSectionLabel
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxTopTitle
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.design.rufoxPressScale
import org.rufox.next.core.design.rufoxTopScrollFade
import org.rufox.next.core.model.DomainCookieGroup
import org.rufox.next.core.model.DownloadDeletePolicy
import org.rufox.next.core.model.DownloadFileCategory
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.HistoryClearRange
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxCookieItem
import org.rufox.next.core.model.RufoxDownloadClassifier
import org.rufox.next.core.model.RufoxDownloadItem
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxUrlResolver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun historyEntryKey(item: RufoxHistoryItem): String = "${item.url}::${item.visitedAt}"

private fun libraryDayKey(epochMs: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = epochMs
    return cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
}

private fun formatLibraryDayHeader(epochMs: Long): String {
    return SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("ru")).format(Date(epochMs))
}

private fun formatLibraryDateChip(epochMs: Long): String {
    return SimpleDateFormat("d MMM", Locale.forLanguageTag("ru")).format(Date(epochMs))
}

@Composable
private fun LibraryFilterChip(
    label: String,
    selected: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = RufoxMotion.effectsSpec(140),
        label = "libChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = RufoxMotion.effectsSpec(140),
        label = "libChipFg"
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1
        )
    }
}

private fun formatLibraryTime(epochMs: Long): String {
    return SimpleDateFormat("HH:mm", Locale.forLanguageTag("ru")).format(Date(epochMs))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    history: List<RufoxHistoryItem>,
    statusMessage: String? = null,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onOpenUrls: (urls: List<String>, isPrivate: Boolean) -> Unit = { urls, _ -> urls.lastOrNull()?.let(onOpenUrl) },
    onCopyUrl: (String) -> Unit = {},
    onShareUrl: (String) -> Unit = {},
    onBookmarkItem: (title: String, url: String) -> Unit = { _, _ -> },
    onDeleteItems: (Set<Pair<String, Long>>) -> Unit = {},
    onClearHistoryRange: (HistoryClearRange) -> Unit,
    onBack: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedRange by remember { mutableStateOf(HistoryClearRange.ALL_TIME) }
    var selectedDayKey by remember { mutableStateOf<Long?>(null) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteBatch by remember { mutableStateOf<List<RufoxHistoryItem>?>(null) }

    val availableDays = remember(history) {
        val seen = LinkedHashMap<Long, String>()
        history.forEach { item ->
            val key = libraryDayKey(item.visitedAt)
            if (!seen.containsKey(key)) {
                seen[key] = formatLibraryDateChip(item.visitedAt)
            }
        }
        seen.entries.map { it.key to it.value }
    }
    if (selectedDayKey != null && availableDays.none { it.first == selectedDayKey }) {
        selectedDayKey = null
    }

    val filtered = remember(history, query, selectedDayKey) {
        val q = query.trim().lowercase()
        history.filter { item ->
            val matchesDay = selectedDayKey == null || libraryDayKey(item.visitedAt) == selectedDayKey
            val matchesQuery = q.isEmpty() || item.title.lowercase().contains(q) || item.url.lowercase().contains(q)
            matchesDay && matchesQuery
        }
    }
    val groupedHistory = remember(filtered) {
        val buckets = LinkedHashMap<Long, MutableList<RufoxHistoryItem>>()
        filtered.forEach { item ->
            val key = libraryDayKey(item.visitedAt)
            buckets.getOrPut(key) { mutableListOf() }.add(item)
        }
        buckets.entries.map { (dayKey, items) ->
            Triple(dayKey, formatLibraryDayHeader(items.first().visitedAt), items.toList())
        }
    }
    val visibleKeySet = remember(filtered) { filtered.map(::historyEntryKey).toSet() }
    val validSelected = remember(selectedKeys, visibleKeySet) {
        selectedKeys.filter { it in visibleKeySet }.toSet()
    }
    if (validSelected.size != selectedKeys.size) {
        selectedKeys = validSelected
    }
    val inSelectionMode = selectedKeys.isNotEmpty()

    val isScrolled by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8 }
    }
    val topFadeAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "historyTopFade"
    )

    fun toggleSelect(key: String) {
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
    }

    fun handleBackAction() {
        when {
            inSelectionMode -> selectedKeys = emptySet()
            searchExpanded -> {
                query = ""
                searchExpanded = false
            }
            else -> onBack()
        }
    }

    BackHandler(enabled = inSelectionMode || searchExpanded) {
        handleBackAction()
    }

    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = Modifier.fillMaxSize().background(surfaceColor)) {
        RufoxTopTitle(
            title = if (inSelectionMode) "Выбрано: ${selectedKeys.size}" else "История",
            subtitle = if (inSelectionMode) "Нажмите на записи для выбора" else null
        )

        if (!statusMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                RufoxStatusPill(text = statusMessage, tone = StatusTone.OK)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .rufoxTopScrollFade(surfaceColor, topFadeAlpha),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filtered.isEmpty()) {
                item(key = "history_empty") {
                    RufoxSegmentedRow(
                        title = if (query.isNotBlank() || selectedDayKey != null) "Ничего не найдено" else "История пуста"
                    )
                }
            } else {
                groupedHistory.forEachIndexed { groupIdx, (dayKey, dayLabel, dayItems) ->
                    item(key = "history_day_$dayKey") {
                        Box(modifier = Modifier.padding(top = if (groupIdx == 0) 2.dp else 10.dp, bottom = 2.dp)) {
                            RufoxSectionLabel(text = dayLabel)
                        }
                    }
                    itemsIndexed(dayItems, key = { idx, item -> "${historyEntryKey(item)}_${dayKey}_$idx" }) { idx, item ->
                        val entryKey = historyEntryKey(item)
                        val isSelected = entryKey in selectedKeys
                        val shape = RufoxShapes.segmented(idx, dayItems.size)
                        val colors = MaterialTheme.colorScheme
                        val interactionSource = remember { MutableInteractionSource() }
                        var menuExpanded by remember { mutableStateOf(false) }
                        val timeLabel = remember(item.visitedAt) { formatLibraryTime(item.visitedAt) }

                        val bg by animateColorAsState(
                            targetValue = if (isSelected) colors.secondaryContainer else colors.surfaceContainer,
                            animationSpec = RufoxMotion.effectsSpec(140),
                            label = "historyRowBg"
                        )
                        val titleColor = if (isSelected) colors.onSecondaryContainer else colors.onSurface
                        val subColor = if (isSelected) colors.onSecondaryContainer.copy(alpha = 0.78f) else colors.onSurfaceVariant

                        Row(
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .rufoxPressScale(interactionSource, pressedScale = 0.988f)
                                .clip(shape)
                                .background(bg)
                                .combinedClickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        if (inSelectionMode) {
                                            toggleSelect(entryKey)
                                        } else {
                                            onOpenUrl(item.url)
                                        }
                                    },
                                    onLongClick = {
                                        RufoxHaptics.longPress(view, hapticsEnabled)
                                        toggleSelect(entryKey)
                                    }
                                )
                                .defaultMinSize(minHeight = 58.dp)
                                .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (isSelected) colors.primary else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.onPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                } else {
                                    RufoxFaviconIcon(
                                        url = item.url,
                                        fallbackText = item.title.take(2),
                                        fallbackColor = colors.surfaceContainerHigh,
                                        size = 36.dp,
                                        cornerRadius = 11.dp
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = titleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${RufoxUrlResolver.extractHost(item.url).ifEmpty { item.url }} · $timeLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!inSelectionMode) {
                                Box {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                RufoxHaptics.tap(view, hapticsEnabled)
                                                menuExpanded = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Действия",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false },
                                        containerColor = colors.surfaceContainerHigh,
                                        shape = RoundedCornerShape(18.dp)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Выбрать") },
                                            leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                menuExpanded = false
                                                toggleSelect(entryKey)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Открыть в новой вкладке") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                menuExpanded = false
                                                onOpenUrls(listOf(item.url), false)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Открыть в Инкогнито") },
                                            leadingIcon = { Icon(RufoxIcons.IncognitoMask, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                menuExpanded = false
                                                onOpenUrls(listOf(item.url), true)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("В закладки") },
                                            leadingIcon = { Icon(Icons.Rounded.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                menuExpanded = false
                                                onBookmarkItem(item.title, item.url)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Копировать ссылку") },
                                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                menuExpanded = false
                                                onCopyUrl(item.url)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Поделиться") },
                                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            onClick = {
                                                menuExpanded = false
                                                onShareUrl(item.url)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Удалить", color = ext.danger) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = ext.danger,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                pendingDeleteBatch = listOf(item)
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

        RufoxBottomDock(
            onBack = { handleBackAction() },
            hideBackButton = searchExpanded || inSelectionMode,
            hapticsEnabled = hapticsEnabled
        ) {
            AnimatedContent(
                targetState = inSelectionMode,
                transitionSpec = { RufoxMotion.fadeThrough(200) },
                modifier = Modifier.weight(1f),
                label = "historyDockMode"
            ) { selectionActive ->
                if (selectionActive) {
                    val selectedItems = filtered.filter { historyEntryKey(it) in selectedKeys }
                    val allSelected = filtered.isNotEmpty() && selectedKeys.size >= filtered.size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RufoxCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Снять выделение",
                            hapticsEnabled = hapticsEnabled,
                            onClick = { selectedKeys = emptySet() }
                        )
                        RufoxCircleButton(
                            icon = Icons.Rounded.Check,
                            contentDescription = if (allSelected) "Снять все" else "Выбрать все",
                            containerColor = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                selectedKeys = if (allSelected) emptySet() else filtered.map(::historyEntryKey).toSet()
                            }
                        )
                        Spacer(Modifier.weight(1f))
                        RufoxCircleButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Открыть выбранные",
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                val urls = selectedItems.map { it.url }.distinct()
                                selectedKeys = emptySet()
                                if (urls.isNotEmpty()) onOpenUrls(urls, false)
                            }
                        )
                        RufoxCircleButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить выбранные",
                            containerColor = ext.dangerSoft,
                            contentColor = ext.danger,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { pendingDeleteBatch = selectedItems }
                        )
                    }
                } else {
                    val hasHistoryFilter = selectedDayKey != null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (searchExpanded) {
                            RufoxExpandableSearchBar(
                                expanded = true,
                                query = query,
                                placeholder = "Поиск в истории",
                                hapticsEnabled = hapticsEnabled,
                                onExpandedChange = { searchExpanded = it },
                                onQueryChange = { query = it },
                                middleAction = {
                                    RufoxCircleButton(
                                        icon = Icons.Rounded.Tune,
                                        contentDescription = "Фильтр по дате",
                                        containerColor = if (hasHistoryFilter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = if (hasHistoryFilter) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        hapticsEnabled = hapticsEnabled,
                                        onClick = { showFilterSheet = true }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                            if (availableDays.size > 1 || hasHistoryFilter) {
                                RufoxCircleButton(
                                    icon = Icons.Rounded.Tune,
                                    contentDescription = "Фильтр по дате",
                                    containerColor = if (hasHistoryFilter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = if (hasHistoryFilter) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = { showFilterSheet = true }
                                )
                            }
                            RufoxExpandableSearchBar(
                                expanded = false,
                                query = query,
                                placeholder = "Поиск в истории",
                                hapticsEnabled = hapticsEnabled,
                                onExpandedChange = { searchExpanded = it },
                                onQueryChange = { query = it }
                            )
                            if (history.isNotEmpty()) {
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
                }
            }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RufoxShapes.SheetCompact
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Фильтр истории",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (selectedDayKey != null) {
                        RufoxPillButton(text = "Сбросить", primary = false) {
                            selectedDayKey = null
                            showFilterSheet = false
                        }
                    }
                }
                RufoxSectionLabel(text = "Дата", muted = true)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibraryFilterChip(
                        label = "Все даты",
                        selected = selectedDayKey == null,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            selectedDayKey = null
                            showFilterSheet = false
                        }
                    )
                    availableDays.forEach { (dayKey, label) ->
                        LibraryFilterChip(
                            label = label,
                            selected = selectedDayKey == dayKey,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                selectedDayKey = if (selectedDayKey == dayKey) null else dayKey
                                showFilterSheet = false
                            }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    pendingDeleteBatch?.let { batch ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBatch = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = {
                Text(
                    text = if (batch.size == 1) "Удалить запись?" else "Удалить записи (${batch.size})?",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = if (batch.size == 1) {
                        "Запись «${batch.first().title}» будет удалена из истории."
                    } else {
                        "Выбранные записи (${batch.size}) будут удалены из истории посещений."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { pendingDeleteBatch = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onDeleteItems(batch.map { it.url to it.visitedAt }.toSet())
                    selectedKeys = emptySet()
                    pendingDeleteBatch = null
                }
            }
        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    downloads: List<RufoxDownloadItem>,
    downloadFolderPath: String,
    deletePolicy: DownloadDeletePolicy,
    statusMessage: String? = null,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenDownload: (RufoxDownloadItem) -> Unit,
    onShareDownload: (RufoxDownloadItem) -> Unit = {},
    onCopyUrl: (String) -> Unit = {},
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (RufoxDownloadItem) -> Unit,
    onRetryDownload: (RufoxDownloadItem) -> Unit,
    onCancelDownload: (RufoxDownloadItem) -> Unit,
    onDeleteDownloads: (List<RufoxDownloadItem>, deleteFiles: Boolean) -> Unit,
    onClearFinished: (deleteFiles: Boolean) -> Unit,
    onOpenDownloadSettings: () -> Unit,
    onBack: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(DownloadFileCategory.ALL) }
    var selectedDayKey by remember { mutableStateOf<Long?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteBatch by remember { mutableStateOf<List<RufoxDownloadItem>?>(null) }

    val availableDays = remember(downloads) {
        val seen = LinkedHashMap<Long, String>()
        downloads.forEach { item ->
            val key = libraryDayKey(item.createdAt)
            if (!seen.containsKey(key)) {
                seen[key] = formatLibraryDateChip(item.createdAt)
            }
        }
        seen.entries.map { it.key to it.value }
    }
    if (selectedDayKey != null && availableDays.none { it.first == selectedDayKey }) {
        selectedDayKey = null
    }

    val categoryCounts = remember(downloads) {
        downloads.groupingBy { RufoxDownloadClassifier.classify(it.fileName, it.mimeType) }.eachCount()
    }

    val filtered = remember(downloads, query, selectedCategory, selectedDayKey) {
        val q = query.trim().lowercase()
        downloads.filter { item ->
            val matchesCat = selectedCategory == DownloadFileCategory.ALL ||
                RufoxDownloadClassifier.classify(item.fileName, item.mimeType) == selectedCategory
            val matchesDay = selectedDayKey == null || libraryDayKey(item.createdAt) == selectedDayKey
            val matchesQuery = q.isEmpty() || item.fileName.lowercase().contains(q) || item.url.lowercase().contains(q)
            matchesCat && matchesDay && matchesQuery
        }
    }
    val groupedDownloads = remember(filtered) {
        val buckets = LinkedHashMap<Long, MutableList<RufoxDownloadItem>>()
        filtered.forEach { item ->
            val key = libraryDayKey(item.createdAt)
            buckets.getOrPut(key) { mutableListOf() }.add(item)
        }
        buckets.entries.map { (dayKey, items) ->
            Triple(dayKey, formatLibraryDayHeader(items.first().createdAt), items.toList())
        }
    }
    val visibleIdSet = remember(filtered) { filtered.map { it.id }.toSet() }
    val validSelected = remember(selectedIds, visibleIdSet) {
        selectedIds.filter { it in visibleIdSet }.toSet()
    }
    if (validSelected.size != selectedIds.size) {
        selectedIds = validSelected
    }
    val inSelectionMode = selectedIds.isNotEmpty()

    val isScrolled by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8 }
    }
    val topFadeAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = RufoxMotion.effectsSpec(160),
        label = "downloadsTopFade"
    )

    fun toggleSelect(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun handleBackAction() {
        when {
            inSelectionMode -> selectedIds = emptySet()
            searchExpanded -> {
                query = ""
                searchExpanded = false
            }
            else -> onBack()
        }
    }

    BackHandler(enabled = inSelectionMode || searchExpanded) {
        handleBackAction()
    }

    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = Modifier.fillMaxSize().background(surfaceColor)) {
        RufoxTopTitle(
            title = if (inSelectionMode) "Выбрано: ${selectedIds.size}" else "Загрузки",
            subtitle = if (inSelectionMode) "Нажмите на загрузки для выбора" else downloadFolderPath
        )

        if (!statusMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                RufoxStatusPill(text = statusMessage, tone = StatusTone.OK)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .rufoxTopScrollFade(surfaceColor, topFadeAlpha),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filtered.isEmpty()) {
                item(key = "downloads_empty") {
                    val hasFilter = query.isNotBlank() || selectedCategory != DownloadFileCategory.ALL || selectedDayKey != null
                    RufoxSegmentedRow(
                        title = if (hasFilter) "Ничего не найдено" else "Загрузок пока нет",
                        subtitle = if (hasFilter) "Попробуйте изменить фильтр или запрос" else "Папка сохранения: $downloadFolderPath"
                    )
                }
            } else {
                groupedDownloads.forEachIndexed { groupIdx, (dayKey, dayLabel, dayItems) ->
                    item(key = "downloads_day_$dayKey") {
                        Box(modifier = Modifier.padding(top = if (groupIdx == 0) 2.dp else 10.dp, bottom = 2.dp)) {
                            RufoxSectionLabel(text = dayLabel)
                        }
                    }
                    itemsIndexed(dayItems, key = { _, d -> d.id }) { idx, item ->
                        val isSelected = item.id in selectedIds
                        val shape = RufoxShapes.segmented(idx, dayItems.size)
                        val colors = MaterialTheme.colorScheme
                        val interactionSource = remember { MutableInteractionSource() }
                        var menuExpanded by remember { mutableStateOf(false) }
                        val timeLabel = remember(item.createdAt) { formatLibraryTime(item.createdAt) }

                        val bg by animateColorAsState(
                            targetValue = if (isSelected) colors.secondaryContainer else colors.surfaceContainer,
                            animationSpec = RufoxMotion.effectsSpec(140),
                            label = "dlRowBg"
                        )
                        val titleColor = if (isSelected) colors.onSecondaryContainer else colors.onSurface
                        val subColor = if (isSelected) colors.onSecondaryContainer.copy(alpha = 0.78f) else colors.onSurfaceVariant

                        val host = RufoxUrlResolver.extractHost(item.url)
                        val progressFraction = if (item.totalBytes > 0L) {
                            (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        val sizeLabel = when {
                            item.status == DownloadStatus.IN_PROGRESS && item.totalBytes > 0L ->
                                "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)} · $timeLabel"
                            item.status == DownloadStatus.IN_PROGRESS ->
                                "Загрузка: ${formatBytes(item.downloadedBytes)} · $timeLabel"
                            item.status == DownloadStatus.PAUSED && item.totalBytes > 0L ->
                                "На паузе · ${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)} · $timeLabel"
                            item.status == DownloadStatus.PAUSED ->
                                "На паузе · ${formatBytes(item.downloadedBytes)} · $timeLabel"
                            item.status == DownloadStatus.COMPLETED ->
                                "${formatBytes(item.downloadedBytes)} · $host · $timeLabel"
                            item.status == DownloadStatus.FAILED ->
                                "Ошибка загрузки · $host · $timeLabel"
                            else -> "Отменено · $host · $timeLabel"
                        }

                    Column(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .rufoxPressScale(interactionSource, pressedScale = 0.988f)
                            .clip(shape)
                            .background(bg)
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    if (inSelectionMode) {
                                        toggleSelect(item.id)
                                    } else if (item.status == DownloadStatus.COMPLETED) {
                                        onOpenDownload(item)
                                    } else if (item.status == DownloadStatus.PAUSED) {
                                        onResumeDownload(item)
                                    } else if (item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED) {
                                        onRetryDownload(item)
                                    }
                                },
                                onLongClick = {
                                    RufoxHaptics.longPress(view, hapticsEnabled)
                                    toggleSelect(item.id)
                                }
                            )
                            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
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
                                        when {
                                            isSelected -> colors.primary
                                            item.status == DownloadStatus.COMPLETED -> ext.okSoft
                                            item.status == DownloadStatus.FAILED -> ext.dangerSoft
                                            item.status == DownloadStatus.PAUSED -> ext.warnSoft
                                            else -> ext.primarySoft
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isSelected -> Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.onPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    item.status == DownloadStatus.IN_PROGRESS -> RufoxAnimatedDownloadIcon(
                                        progress = progressFraction,
                                        tint = colors.primary,
                                        size = 21.dp
                                    )
                                    else -> Icon(
                                        imageVector = if (item.status == DownloadStatus.PAUSED) Icons.Rounded.Pause else Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = when (item.status) {
                                            DownloadStatus.COMPLETED -> ext.ok
                                            DownloadStatus.FAILED -> ext.danger
                                            DownloadStatus.PAUSED -> ext.warn
                                            else -> colors.primary
                                        },
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.fileName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = titleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sizeLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!inSelectionMode) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (item.status) {
                                        DownloadStatus.IN_PROGRESS -> {
                                            if (item.supportsResume) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            RufoxHaptics.tap(view, hapticsEnabled)
                                                            onPauseDownload(item.id)
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Pause,
                                                        contentDescription = "Пауза",
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        RufoxHaptics.tap(view, hapticsEnabled)
                                                        onCancelDownload(item)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Отменить",
                                                    tint = colors.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        DownloadStatus.PAUSED -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        RufoxHaptics.tap(view, hapticsEnabled)
                                                        onResumeDownload(item)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "Продолжить",
                                                    tint = colors.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        else -> Unit
                                    }

                                    Box {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    RufoxHaptics.tap(view, hapticsEnabled)
                                                    menuExpanded = true
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "Действия",
                                                tint = colors.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false },
                                            containerColor = colors.surfaceContainerHigh,
                                            shape = RoundedCornerShape(18.dp)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Выбрать") },
                                                leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                onClick = {
                                                    menuExpanded = false
                                                    toggleSelect(item.id)
                                                }
                                            )
                                            if (item.status == DownloadStatus.COMPLETED) {
                                                DropdownMenuItem(
                                                    text = { Text("Открыть файл") },
                                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        onOpenDownload(item)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Поделиться файлом") },
                                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        onShareDownload(item)
                                                    }
                                                )
                                            }
                                            if (item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED) {
                                                DropdownMenuItem(
                                                    text = { Text("Повторить загрузку") },
                                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        onRetryDownload(item)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Копировать ссылку") },
                                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onCopyUrl(item.url)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Удалить", color = ext.danger) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = ext.danger,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    pendingDeleteBatch = listOf(item)
                                                }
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
                                colors.primary
                            }
                            if (progressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                    color = barColor,
                                    trackColor = colors.surfaceContainerHighest
                                )
                            } else if (item.status == DownloadStatus.IN_PROGRESS) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                    color = barColor,
                                    trackColor = colors.surfaceContainerHighest
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        RufoxBottomDock(
            onBack = { handleBackAction() },
            hideBackButton = searchExpanded || inSelectionMode,
            hapticsEnabled = hapticsEnabled
        ) {
            AnimatedContent(
                targetState = inSelectionMode,
                transitionSpec = { RufoxMotion.fadeThrough(200) },
                modifier = Modifier.weight(1f),
                label = "downloadsDockMode"
            ) { selectionActive ->
                if (selectionActive) {
                    val selectedItems = filtered.filter { it.id in selectedIds }
                    val allSelected = filtered.isNotEmpty() && selectedIds.size >= filtered.size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RufoxCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Снять выделение",
                            hapticsEnabled = hapticsEnabled,
                            onClick = { selectedIds = emptySet() }
                        )
                        RufoxCircleButton(
                            icon = Icons.Rounded.Check,
                            contentDescription = if (allSelected) "Снять все" else "Выбрать все",
                            containerColor = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (allSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else filtered.map { it.id }.toSet()
                            }
                        )
                        Spacer(Modifier.weight(1f))
                        RufoxCircleButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить выбранные",
                            containerColor = ext.dangerSoft,
                            contentColor = ext.danger,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { pendingDeleteBatch = selectedItems }
                        )
                    }
                } else {
                    val hasDownloadsFilter = selectedCategory != DownloadFileCategory.ALL || selectedDayKey != null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (searchExpanded) {
                            RufoxExpandableSearchBar(
                                expanded = true,
                                query = query,
                                placeholder = "Поиск загрузок",
                                hapticsEnabled = hapticsEnabled,
                                onExpandedChange = { searchExpanded = it },
                                onQueryChange = { query = it },
                                middleAction = {
                                    RufoxCircleButton(
                                        icon = Icons.Rounded.Tune,
                                        contentDescription = "Фильтры загрузок",
                                        containerColor = if (hasDownloadsFilter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = if (hasDownloadsFilter) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        hapticsEnabled = hapticsEnabled,
                                        onClick = { showFilterSheet = true }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                            if (downloads.isNotEmpty() || hasDownloadsFilter) {
                                RufoxCircleButton(
                                    icon = Icons.Rounded.Tune,
                                    contentDescription = "Фильтры загрузок",
                                    containerColor = if (hasDownloadsFilter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = if (hasDownloadsFilter) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = { showFilterSheet = true }
                                )
                            }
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
                }
            }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val hasAnyFilter = selectedCategory != DownloadFileCategory.ALL || selectedDayKey != null
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RufoxShapes.SheetCompact
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Фильтр загрузок",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (hasAnyFilter) {
                        RufoxPillButton(text = "Сбросить", primary = false) {
                            selectedCategory = DownloadFileCategory.ALL
                            selectedDayKey = null
                            showFilterSheet = false
                        }
                    }
                }
                RufoxSectionLabel(text = "Тип файлов", muted = true)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DownloadFileCategory.entries.forEach { cat ->
                        val count = if (cat == DownloadFileCategory.ALL) downloads.size else (categoryCounts[cat] ?: 0)
                        val label = if (cat == DownloadFileCategory.ALL || count == 0) cat.label else "${cat.label} · $count"
                        LibraryFilterChip(
                            label = label,
                            selected = selectedCategory == cat,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { selectedCategory = cat }
                        )
                    }
                }
                if (availableDays.size > 1) {
                    RufoxSectionLabel(text = "Дата", muted = true)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LibraryFilterChip(
                            label = "Все даты",
                            selected = selectedDayKey == null,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { selectedDayKey = null }
                        )
                        availableDays.forEach { (dayKey, label) ->
                            LibraryFilterChip(
                                label = label,
                                selected = selectedDayKey == dayKey,
                                hapticsEnabled = hapticsEnabled,
                                onClick = { selectedDayKey = if (selectedDayKey == dayKey) null else dayKey }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    pendingDeleteBatch?.let { batch ->
        val hasCompletedFiles = batch.any { it.status == DownloadStatus.COMPLETED && !it.contentUri.isNullOrBlank() }
        var alsoDeleteFile by remember(batch, deletePolicy) {
            mutableStateOf(deletePolicy == DownloadDeletePolicy.HISTORY_AND_FILE)
        }
        val titleText = if (batch.size == 1) "Удалить загрузку?" else "Удалить загрузки (${batch.size})?"
        AlertDialog(
            onDismissRequest = { pendingDeleteBatch = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(titleText, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val info = when {
                        !hasCompletedFiles && batch.size == 1 -> "Запись «${batch.first().fileName}» будет удалена."
                        !hasCompletedFiles -> "Выбранные записи (${batch.size}) будут удалены."
                        deletePolicy == DownloadDeletePolicy.HISTORY_ONLY ->
                            "Убрать из истории загрузок? Файлы останутся на устройстве."
                        deletePolicy == DownloadDeletePolicy.HISTORY_AND_FILE ->
                            "Удалить из истории загрузок и из памяти устройства?"
                        batch.size == 1 -> "Выберите, нужно ли удалить файл «${batch.first().fileName}» с устройства."
                        else -> "Выберите, нужно ли удалить выбранные файлы (${batch.size}) с устройства."
                    }
                    Text(
                        text = info,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasCompletedFiles && deletePolicy == DownloadDeletePolicy.ASK) {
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
                                text = if (batch.size == 1) {
                                    "Также удалить файл из памяти устройства"
                                } else {
                                    "Также удалить файлы из памяти устройства"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { pendingDeleteBatch = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    val removeDiskFiles = when {
                        !hasCompletedFiles -> true
                        deletePolicy == DownloadDeletePolicy.HISTORY_ONLY -> false
                        deletePolicy == DownloadDeletePolicy.HISTORY_AND_FILE -> true
                        else -> alsoDeleteFile
                    }
                    onDeleteDownloads(batch, removeDiskFiles)
                    selectedIds = emptySet()
                    pendingDeleteBatch = null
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
