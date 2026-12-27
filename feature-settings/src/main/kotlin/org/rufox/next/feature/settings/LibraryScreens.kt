package org.rufox.next.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExpandableSearchBar
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSectionLabel
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxTopTitle
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.DomainCookieGroup
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.HistoryClearRange
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxCookieItem
import org.rufox.next.core.model.RufoxDownloadItem
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.RufoxUrlResolver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun BookmarksScreen(
    folders: List<BookmarkFolder>,
    bookmarks: List<RufoxBookmark>,
    statusMessage: String?,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (title: String, url: String, folderId: String?) -> Unit,
    onUpdateBookmark: (id: String, title: String, url: String, folderId: String?) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onMoveBookmarkToFolder: (bookmarkId: String, folderId: String?) -> Unit,
    onReorderBookmark: (draggedId: String, targetId: String, insertAfter: Boolean) -> Unit,
    onAddFolder: (name: String) -> Unit,
    onRenameFolder: (folderId: String, name: String) -> Unit,
    onDeleteFolder: (folderId: String) -> Unit,
    onExportBookmarksHtml: () -> Unit,
    onImportBookmarksHtml: () -> Unit,
    onBack: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val dragThresholdPx = with(density) { 12.dp.toPx() }

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showAddMenu by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<RufoxBookmark?>(null) }
    var editingFolder by remember { mutableStateOf<BookmarkFolder?>(null) }

    val rowBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggedBmId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragMovedFar by remember { mutableStateOf(false) }
    var hoverFolderId by remember { mutableStateOf<String?>(null) }
    var hoverBmInsert by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val activeFolder = folders.firstOrNull { it.id == activeFolderId }
    val q = query.trim().lowercase()
    val visibleFolders = remember(folders, activeFolderId, q) {
        if (activeFolderId != null) {
            emptyList()
        } else if (q.isEmpty()) {
            folders
        } else {
            folders.filter { it.name.lowercase().contains(q) }
        }
    }
    val visibleBookmarks = remember(bookmarks, activeFolderId, q) {
        val scoped = if (q.isNotEmpty()) {
            bookmarks.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
        } else {
            bookmarks.filter { it.folderId == activeFolderId }
        }
        scoped
    }

    fun updateHover(sourceId: String, centerY: Float) {
        var matchedFolder: String? = null
        var matchedBm: Pair<String, Boolean>? = null
        for ((key, rect) in rowBounds) {
            if (key.startsWith("bmf_") && centerY in rect.top..rect.bottom) {
                matchedFolder = key.removePrefix("bmf_")
                break
            }
        }
        if (matchedFolder == null) {
            for ((key, rect) in rowBounds) {
                if (key.startsWith("bm_")) {
                    val bid = key.removePrefix("bm_")
                    if (bid != sourceId && centerY in rect.top..rect.bottom) {
                        matchedBm = bid to (centerY >= rect.center.y)
                        break
                    }
                }
            }
        }
        hoverFolderId = matchedFolder
        hoverBmInsert = matchedBm
    }

    fun clearDrag() {
        draggedBmId = null
        dragOffsetY = 0f
        dragMovedFar = false
        hoverFolderId = null
        hoverBmInsert = null
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = activeFolder?.name ?: "Закладки",
            subtitle = if (activeFolder != null) "Папка закладок · ${visibleBookmarks.size}" else null
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!statusMessage.isNullOrBlank()) {
                item(key = "bm_status") {
                    RufoxStatusPill(text = statusMessage, tone = StatusTone.OK)
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (visibleFolders.isNotEmpty()) {
                itemsIndexed(visibleFolders, key = { _, f -> "bmf_${f.id}" }) { idx, folder ->
                    val count = bookmarks.count { it.folderId == folder.id }
                    val highlighted = hoverFolderId == folder.id
                    val shape = RufoxShapes.segmented(idx, visibleFolders.size)
                    val borderMod = if (highlighted) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                    } else {
                        Modifier
                    }
                    Box(
                        modifier = Modifier
                            .onGloballyPositioned { rowBounds["bmf_${folder.id}"] = it.boundsInRoot() }
                            .then(borderMod)
                            .pointerInput(folder.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { RufoxHaptics.confirm(view, hapticsEnabled) },
                                    onDrag = { change, _ -> change.consume() },
                                    onDragEnd = { editingFolder = folder },
                                    onDragCancel = {}
                                )
                            }
                    ) {
                        RufoxSegmentedRow(
                            title = folder.name,
                            subtitle = "$count",
                            shape = shape,
                            icon = Icons.Rounded.Folder,
                            showChevron = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { activeFolderId = folder.id }
                        )
                    }
                }
                item(key = "bm_spacer") {
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (visibleBookmarks.isEmpty() && visibleFolders.isEmpty()) {
                item {
                    RufoxSegmentedRow(
                        title = if (activeFolder != null) "Папка пуста" else "Закладок пока нет",
                        subtitle = "Нажмите + чтобы добавить закладку или папку"
                    )
                }
            } else {
                itemsIndexed(visibleBookmarks, key = { _, b -> "bm_${b.id}" }) { idx, bm ->
                    val isDragged = draggedBmId == bm.id
                    val insertTarget = hoverBmInsert?.takeIf { it.first == bm.id }
                    val host = RufoxUrlResolver.extractHost(bm.url).ifEmpty { bm.url }
                    Box(
                        modifier = Modifier
                            .zIndex(if (isDragged) 10f else 0f)
                            .onGloballyPositioned { coords ->
                                if (!isDragged) rowBounds["bm_${bm.id}"] = coords.boundsInRoot()
                            }
                            .graphicsLayer {
                                if (isDragged) {
                                    translationY = dragOffsetY
                                    scaleX = 1.03f
                                    scaleY = 1.03f
                                    alpha = 0.94f
                                }
                            }
                            .pointerInput(bm.id, visibleBookmarks, visibleFolders) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        draggedBmId = bm.id
                                        dragOffsetY = 0f
                                        dragMovedFar = false
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffsetY += amount.y
                                        if (!dragMovedFar && abs(dragOffsetY) >= dragThresholdPx) {
                                            dragMovedFar = true
                                        }
                                        val origin = rowBounds["bm_${bm.id}"]
                                        if (dragMovedFar && origin != null) {
                                            updateHover(bm.id, origin.center.y + dragOffsetY)
                                        }
                                    },
                                    onDragEnd = {
                                        val moved = dragMovedFar
                                        val targetFolder = hoverFolderId
                                        val targetBm = hoverBmInsert
                                        clearDrag()
                                        if (!moved) {
                                            editingBookmark = bm
                                        } else if (targetFolder != null) {
                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                            onMoveBookmarkToFolder(bm.id, targetFolder)
                                        } else if (targetBm != null) {
                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                            onReorderBookmark(bm.id, targetBm.first, targetBm.second)
                                        }
                                    },
                                    onDragCancel = { clearDrag() }
                                )
                            }
                    ) {
                        Column {
                            if (insertTarget != null && !insertTarget.second) {
                                BookmarkInsertLine()
                            }
                            RufoxSegmentedRow(
                                title = bm.title,
                                subtitle = host,
                                shape = RufoxShapes.segmented(idx, visibleBookmarks.size),
                                iconBackground = Color.Transparent,
                                leadingContent = {
                                    RufoxFaviconIcon(
                                        url = bm.url,
                                        fallbackText = bm.title.take(2),
                                        fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        size = 34.dp,
                                        cornerRadius = 10.dp
                                    )
                                },
                                hapticsEnabled = hapticsEnabled,
                                onClick = { onOpenUrl(bm.url) },
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { onDeleteBookmark(bm.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Удалить",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                            if (insertTarget != null && insertTarget.second) {
                                BookmarkInsertLine()
                            }
                        }
                    }
                }
            }
        }

        RufoxBottomDock(
            onBack = {
                if (activeFolderId != null) {
                    activeFolderId = null
                } else {
                    onBack()
                }
            },
            hideBackButton = searchExpanded,
            hapticsEnabled = hapticsEnabled
        ) {
            if (searchExpanded) {
                RufoxExpandableSearchBar(
                    expanded = true,
                    query = query,
                    placeholder = "Поиск по закладкам",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
                RufoxCircleButton(
                    icon = Icons.Rounded.SwapVert,
                    contentDescription = "Импорт и экспорт закладок",
                    hapticsEnabled = hapticsEnabled,
                    onClick = { showTransferDialog = true }
                )
                RufoxExpandableSearchBar(
                    expanded = false,
                    query = query,
                    placeholder = "Поиск по закладкам",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it }
                )
                RufoxCircleButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Добавить закладку или папку",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    hapticsEnabled = hapticsEnabled,
                    onClick = { showAddMenu = true }
                )
            }
        }
    }

    if (showTransferDialog) {
        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Импорт и экспорт закладок", style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    RufoxSegmentedRow(
                        title = "Экспортировать закладки (HTML)",
                        subtitle = "${bookmarks.size} закладок · ${folders.size} папок · формат Firefox/Chrome",
                        shape = RufoxShapes.segmented(0, 2),
                        icon = Icons.Rounded.Upload,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            showTransferDialog = false
                            onExportBookmarksHtml()
                        }
                    )
                    RufoxSegmentedRow(
                        title = "Импортировать закладки (HTML)",
                        subtitle = "Поддержка файлов bookmarks.html из Chrome, Firefox и Rufox",
                        shape = RufoxShapes.segmented(1, 2),
                        icon = Icons.Rounded.Download,
                        hapticsEnabled = hapticsEnabled,
                        onClick = {
                            showTransferDialog = false
                            onImportBookmarksHtml()
                        }
                    )
                }
            },
            confirmButton = { RufoxPillButton(text = "Закрыть", primary = false) { showTransferDialog = false } }
        )
    }

    if (showAddMenu) {
        var modeFolder by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMenu = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(if (modeFolder) "Новая папка" else "Новая закладка", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeFolderId == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RufoxPillButton(text = "Закладка", primary = !modeFolder) { modeFolder = false }
                            RufoxPillButton(text = "Папка", primary = modeFolder) { modeFolder = true }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!modeFolder) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("Адрес (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showAddMenu = false } },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    if (modeFolder) {
                        if (title.isNotBlank()) {
                            onAddFolder(title.trim())
                            showAddMenu = false
                        }
                    } else if (url.isNotBlank()) {
                        onAddBookmark(title.trim().ifEmpty { url.trim() }, url.trim(), activeFolderId)
                        showAddMenu = false
                    }
                }
            }
        )
    }

    editingBookmark?.let { target ->
        var titleInput by remember(target.id) { mutableStateOf(target.title) }
        var urlInput by remember(target.id) { mutableStateOf(target.url) }
        var folderChoice by remember(target.id) { mutableStateOf(target.folderId) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Изменить закладку", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Адрес") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (folders.isNotEmpty()) {
                        RufoxSectionLabel(text = "Папка", muted = true)
                        RufoxSegmentedGroup {
                            val total = folders.size + 1
                            RufoxSegmentedRow(
                                title = "Корень (без папки)",
                                shape = RufoxShapes.segmented(0, total),
                                onClick = { folderChoice = null },
                                trailing = {
                                    Icon(
                                        imageVector = if (folderChoice == null) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (folderChoice == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                            folders.forEachIndexed { idx, f ->
                                val selected = folderChoice == f.id
                                RufoxSegmentedRow(
                                    title = f.name,
                                    shape = RufoxShapes.segmented(idx + 1, total),
                                    onClick = { folderChoice = f.id },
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
                    }
                }
            },
            dismissButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onDeleteBookmark(target.id)
                    editingBookmark = null
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    if (urlInput.isNotBlank()) {
                        onUpdateBookmark(target.id, titleInput.trim().ifEmpty { urlInput.trim() }, urlInput.trim(), folderChoice)
                        editingBookmark = null
                    }
                }
            }
        )
    }

    editingFolder?.let { folder ->
        var nameInput by remember(folder.id) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { editingFolder = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Редактировать папку", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Название папки") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onDeleteFolder(folder.id)
                    if (activeFolderId == folder.id) activeFolderId = null
                    editingFolder = null
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    if (nameInput.isNotBlank()) {
                        onRenameFolder(folder.id, nameInput.trim())
                        editingFolder = null
                    }
                }
            }
        )
    }
}

@Composable
private fun BookmarkInsertLine() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp, horizontal = 8.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
    )
}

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
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenDownload: (RufoxDownloadItem) -> Unit,
    onRetryDownload: (RufoxDownloadItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownload: (RufoxDownloadItem) -> Unit,
    onClearFinished: () -> Unit,
    onOpenDownloadSettings: () -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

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
                                            else -> ext.primarySoft
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = when (item.status) {
                                        DownloadStatus.COMPLETED -> ext.ok
                                        DownloadStatus.FAILED -> ext.danger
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
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable { onCancelDownload(item.id) },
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
                                                .clickable { onDeleteDownload(item) },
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
                                                .clickable { onDeleteDownload(item) },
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
                        if (item.status == DownloadStatus.IN_PROGRESS) {
                            if (item.totalBytes > 0L) {
                                val progress = (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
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
            if (downloads.any { it.status != DownloadStatus.IN_PROGRESS }) {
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

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Очистить список загрузок", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Убрать завершённые загрузки из списка? Файлы в папке Downloads/Rufox останутся на устройстве.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showClearDialog = false } },
            confirmButton = {
                RufoxPillButton(text = "Очистить", primary = false, danger = true) {
                    onClearFinished()
                    showClearDialog = false
                }
            }
        )
    }
}

@Composable
fun CookiesScreen(
    cookieGroups: List<DomainCookieGroup>,
    fallbackDomains: List<String>,
    containers: List<RufoxContainer>,
    isLoading: Boolean,
    statusMessage: String?,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onRefresh: () -> Unit,
    onRemoveSingleCookie: (RufoxCookieItem) -> Unit,
    onClearDomainCookies: (String, List<RufoxCookieItem>) -> Unit,
    onClearSiteData: (String) -> Unit,
    onClearAllCookies: () -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalRufoxColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var inspectedGroup by remember { mutableStateOf<DomainCookieGroup?>(null) }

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
    val filtered = remember(mergedGroups, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) mergedGroups else mergedGroups.filter { grp ->
            grp.host.lowercase().contains(q) || grp.cookies.any { it.name.lowercase().contains(q) }
        }
    }
    val totalCookies = remember(cookieGroups) { cookieGroups.sumOf { it.cookies.size } }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = "Cookie менеджер",
            subtitle = if (isLoading) "Загрузка cookie…" else "${cookieGroups.size} доменов · $totalCookies cookie"
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                if (!statusMessage.isNullOrBlank()) {
                    RufoxStatusPill(text = statusMessage, tone = StatusTone.OK)
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (filtered.isEmpty()) {
                item {
                    RufoxSegmentedRow(title = "Cookie пока не обнаружены")
                }
            } else {
                itemsIndexed(filtered, key = { _, g -> g.host }) { idx, group ->
                    val storeLabels = group.cookies
                        .map { storeDisplayName(it.storeId, containerNames) }
                        .distinct()
                    val secureCount = group.cookies.count { it.secure }
                    val httpOnlyCount = group.cookies.count { it.httpOnly }
                    val subtitle = if (group.cookies.isEmpty()) {
                        "Кэш / данные сайта"
                    } else {
                        val storesText = storeLabels.joinToString(", ")
                        "${group.cookies.size} cookie · Secure: $secureCount · HttpOnly: $httpOnlyCount · $storesText"
                    }
                    RufoxSegmentedRow(
                        title = group.host,
                        subtitle = subtitle,
                        shape = RufoxShapes.segmented(idx, filtered.size),
                        iconBackground = Color.Transparent,
                        leadingContent = {
                            RufoxFaviconIcon(
                                url = "https://${group.host}",
                                fallbackText = group.host.take(2),
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                size = 34.dp,
                                cornerRadius = 10.dp
                            )
                        },
                        hapticsEnabled = hapticsEnabled,
                        onClick = { inspectedGroup = group },
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { onClearDomainCookies(group.host, group.cookies) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить cookie домена",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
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
                    placeholder = "Поиск домена или имени cookie",
                    hapticsEnabled = hapticsEnabled,
                    onExpandedChange = { searchExpanded = it },
                    onQueryChange = { query = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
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

    inspectedGroup?.let { current ->
        val liveGroup = mergedGroups.firstOrNull { it.host == current.host } ?: current
        AlertDialog(
            onDismissRequest = { inspectedGroup = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = {
                Text(
                    text = "${liveGroup.host} (${liveGroup.cookies.size})",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (liveGroup.cookies.isEmpty()) {
                        Text(
                            text = "Нет активных cookie. Можно очистить кэш и локальное хранилище сайта.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        liveGroup.cookies.forEach { c ->
                            val storeName = storeDisplayName(c.storeId, containerNames)
                            val flags = buildList<String> {
                                if (c.secure) add("Secure")
                                if (c.httpOnly) add("HttpOnly")
                                if (c.sameSite.isNotBlank() && c.sameSite != "unspecified") add("SameSite=${c.sameSite}")
                                if (c.session) add("Сессионная")
                                else if (c.expirationDate > 0.0) add("до ${formatUnixSeconds(c.expirationDate.toLong())}")
                            }.joinToString(" · ")
                            val previewVal = if (c.value.length > 36) "${c.value.take(36)}…" else c.value
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RufoxShapes.Tile)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = c.name,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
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
                                Text(
                                    text = "$storeName · ${c.domain}${c.path}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (flags.isNotEmpty()) {
                                    Text(
                                        text = flags,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (previewVal.isNotEmpty()) {
                                    Text(
                                        text = previewVal,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RufoxPillButton(text = "Удалить cookie", primary = false, danger = true) {
                            onClearDomainCookies(liveGroup.host, liveGroup.cookies)
                            inspectedGroup = null
                        }
                        RufoxPillButton(text = "Все данные сайта", primary = false) {
                            onClearSiteData(liveGroup.host)
                            inspectedGroup = null
                        }
                    }
                }
            },
            confirmButton = { RufoxPillButton(text = "Закрыть", primary = false) { inspectedGroup = null } }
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
