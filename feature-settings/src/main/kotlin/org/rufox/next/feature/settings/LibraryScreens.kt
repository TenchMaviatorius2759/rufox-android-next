package org.rufox.next.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExpandableSearchBar
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxHaptics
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
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.DomainCookieGroup
import org.rufox.next.core.model.DownloadDeletePolicy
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
    onAddFolder: (name: String, parentId: String?) -> Unit,
    onRenameFolder: (folderId: String, name: String) -> Unit,
    onMoveFolderToParent: (folderId: String, parentId: String?) -> Unit,
    onReorderFolder: (draggedId: String, targetId: String, insertAfter: Boolean) -> Unit,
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
    var confirmingDeleteBookmark by remember { mutableStateOf<RufoxBookmark?>(null) }
    var confirmingDeleteFolder by remember { mutableStateOf<BookmarkFolder?>(null) }

    val rowBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggedIsFolder by remember { mutableStateOf(false) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragMovedFar by remember { mutableStateOf(false) }
    var hoverDropFolderId by remember { mutableStateOf<String?>(null) }
    var hoverFolderInsert by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var hoverBmInsert by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val foldersById = remember(folders) { folders.associateBy { it.id } }
    val activeFolder = activeFolderId?.let { foldersById[it] }
    if (activeFolderId != null && activeFolder == null) {
        activeFolderId = null
    }

    fun isDescendantOf(candidateId: String, ancestorId: String): Boolean {
        var cur: String? = candidateId
        var guard = 0
        while (cur != null && guard < 64) {
            if (cur == ancestorId) return true
            cur = foldersById[cur]?.parentId
            guard += 1
        }
        return false
    }

    fun folderBreadcrumb(folderId: String?): String {
        val parts = mutableListOf<String>()
        var cur = folderId
        var guard = 0
        while (cur != null && guard < 32) {
            val f = foldersById[cur] ?: break
            parts.add(f.name)
            cur = f.parentId
            guard += 1
        }
        return parts.asReversed().joinToString(" / ")
    }

    fun subtreeCounts(folderId: String): Pair<Int, Int> {
        val queue = ArrayDeque<String>()
        val visited = mutableSetOf(folderId)
        queue.add(folderId)
        var subFolders = 0
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            folders.forEach { child ->
                if (child.parentId == cur && visited.add(child.id)) {
                    subFolders += 1
                    queue.add(child.id)
                }
            }
        }
        val bmCount = bookmarks.count { it.folderId in visited }
        return subFolders to bmCount
    }

    fun folderSubtitle(folderId: String): String {
        val (subCount, bmCount) = subtreeCounts(folderId)
        return when {
            subCount > 0 && bmCount > 0 -> "Папок: $subCount · Закладок: $bmCount"
            subCount > 0 -> "Папок: $subCount"
            else -> "$bmCount"
        }
    }

    val validFolderIds = remember(folders) { folders.map { it.id }.toSet() }
    val q = query.trim().lowercase()
    val visibleFolders = remember(folders, activeFolderId, q, validFolderIds) {
        if (q.isNotEmpty()) {
            folders.filter { it.name.lowercase().contains(q) }
        } else if (activeFolderId == null) {
            folders.filter { it.parentId == null || it.parentId !in validFolderIds }
        } else {
            folders.filter { it.parentId == activeFolderId }
        }
    }
    val visibleBookmarks = remember(bookmarks, activeFolderId, q, validFolderIds) {
        if (q.isNotEmpty()) {
            bookmarks.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
        } else if (activeFolderId == null) {
            bookmarks.filter { it.folderId == null || it.folderId !in validFolderIds }
        } else {
            bookmarks.filter { it.folderId == activeFolderId }
        }
    }

    LaunchedEffect(activeFolderId, q, visibleFolders, visibleBookmarks) {
        rowBounds.clear()
    }

    fun updateHover(isFolder: Boolean, sourceId: String, centerY: Float) {
        var matchedDropFolder: String? = null
        var matchedFolderInsert: Pair<String, Boolean>? = null
        var matchedBmInsert: Pair<String, Boolean>? = null

        for (folder in visibleFolders) {
            if (isFolder && folder.id == sourceId) continue
            if (isFolder && isDescendantOf(folder.id, sourceId)) continue
            val rect = rowBounds["bmf_${folder.id}"] ?: continue
            if (centerY in rect.top..rect.bottom) {
                val edge = (rect.height * 0.24f).coerceAtLeast(10f)
                if (isFolder && centerY < rect.top + edge) {
                    matchedFolderInsert = folder.id to false
                } else if (isFolder && centerY > rect.bottom - edge) {
                    matchedFolderInsert = folder.id to true
                } else {
                    matchedDropFolder = folder.id
                }
                break
            }
        }

        if (matchedDropFolder == null && matchedFolderInsert == null && !isFolder) {
            for (bm in visibleBookmarks) {
                if (bm.id == sourceId) continue
                val rect = rowBounds["bm_${bm.id}"] ?: continue
                if (centerY in rect.top..rect.bottom) {
                    matchedBmInsert = bm.id to (centerY >= rect.center.y)
                    break
                }
            }
        }

        hoverDropFolderId = matchedDropFolder
        hoverFolderInsert = matchedFolderInsert
        hoverBmInsert = matchedBmInsert
    }

    fun clearDrag() {
        draggedId = null
        draggedIsFolder = false
        dragOffsetY = 0f
        dragMovedFar = false
        hoverDropFolderId = null
        hoverFolderInsert = null
        hoverBmInsert = null
    }

    val activeBreadcrumb = remember(activeFolderId, foldersById) {
        if (activeFolderId == null) null else folderBreadcrumb(activeFolderId)
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        RufoxTopTitle(
            title = activeFolder?.name ?: "Закладки",
            subtitle = activeBreadcrumb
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
                    val isDragged = draggedIsFolder && draggedId == folder.id
                    val highlighted = hoverDropFolderId == folder.id
                    val insertTarget = hoverFolderInsert?.takeIf { it.first == folder.id }
                    val shape = RufoxShapes.segmented(idx, visibleFolders.size)
                    val borderMod = if (highlighted) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                    } else {
                        Modifier
                    }
                    Box(
                        modifier = Modifier
                            .zIndex(if (isDragged) 10f else 0f)
                            .onGloballyPositioned { coords ->
                                if (!isDragged) rowBounds["bmf_${folder.id}"] = coords.boundsInRoot()
                            }
                            .graphicsLayer {
                                if (isDragged) {
                                    translationY = dragOffsetY
                                    scaleX = 1.03f
                                    scaleY = 1.03f
                                    alpha = 0.94f
                                }
                            }
                            .pointerInput(folder.id, visibleFolders, visibleBookmarks) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        draggedIsFolder = true
                                        draggedId = folder.id
                                        dragOffsetY = 0f
                                        dragMovedFar = false
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffsetY += amount.y
                                        if (!dragMovedFar && abs(dragOffsetY) >= dragThresholdPx) {
                                            dragMovedFar = true
                                        }
                                        val origin = rowBounds["bmf_${folder.id}"]
                                        if (dragMovedFar && origin != null) {
                                            updateHover(true, folder.id, origin.center.y + dragOffsetY)
                                        }
                                    },
                                    onDragEnd = {
                                        val moved = dragMovedFar
                                        val dropFolder = hoverDropFolderId
                                        val insertFolder = hoverFolderInsert
                                        clearDrag()
                                        if (!moved) {
                                            editingFolder = folder
                                        } else if (dropFolder != null && !isDescendantOf(dropFolder, folder.id)) {
                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                            onMoveFolderToParent(folder.id, dropFolder)
                                        } else if (insertFolder != null) {
                                            RufoxHaptics.confirm(view, hapticsEnabled)
                                            onReorderFolder(folder.id, insertFolder.first, insertFolder.second)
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
                            Box(modifier = borderMod) {
                                RufoxSegmentedRow(
                                    title = folder.name,
                                    subtitle = folderSubtitle(folder.id),
                                    shape = shape,
                                    icon = Icons.Rounded.Folder,
                                    showChevron = true,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = { activeFolderId = folder.id }
                                )
                            }
                            if (insertTarget != null && insertTarget.second) {
                                BookmarkInsertLine()
                            }
                        }
                    }
                }
                if (visibleBookmarks.isNotEmpty()) {
                    item(key = "bm_spacer") {
                        Spacer(Modifier.height(10.dp))
                    }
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
                    val isDragged = !draggedIsFolder && draggedId == bm.id
                    val insertTarget = hoverBmInsert?.takeIf { it.first == bm.id }
                    val host = RufoxUrlResolver.extractHost(bm.url).ifEmpty { bm.url }
                    val subtitleText = if (q.isNotEmpty() && bm.folderId != null) {
                        val path = folderBreadcrumb(bm.folderId)
                        if (path.isNotEmpty()) "$host · $path" else host
                    } else {
                        host
                    }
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
                                        draggedIsFolder = false
                                        draggedId = bm.id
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
                                            updateHover(false, bm.id, origin.center.y + dragOffsetY)
                                        }
                                    },
                                    onDragEnd = {
                                        val moved = dragMovedFar
                                        val targetFolder = hoverDropFolderId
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
                                subtitle = subtitleText,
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
                                onClick = { onOpenUrl(bm.url) }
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
                if (activeFolder != null) {
                    activeFolderId = activeFolder.parentId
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RufoxPillButton(text = "Закладка", primary = !modeFolder) { modeFolder = false }
                        RufoxPillButton(text = "Папка", primary = modeFolder) { modeFolder = true }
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
                            onAddFolder(title.trim(), activeFolderId)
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
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                    title = folderBreadcrumb(f.id),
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
                    editingBookmark = null
                    confirmingDeleteBookmark = target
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
        var parentChoice by remember(folder.id) { mutableStateOf(folder.parentId) }
        val allowedParents = remember(folders, folder.id) {
            folders.filter { it.id != folder.id && !isDescendantOf(it.id, folder.id) }
        }
        AlertDialog(
            onDismissRequest = { editingFolder = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Редактировать папку", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Название папки") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (allowedParents.isNotEmpty() || folder.parentId != null) {
                        RufoxSectionLabel(text = "Расположение", muted = true)
                        RufoxSegmentedGroup {
                            val total = allowedParents.size + 1
                            RufoxSegmentedRow(
                                title = "Корень (верхний уровень)",
                                shape = RufoxShapes.segmented(0, total),
                                onClick = { parentChoice = null },
                                trailing = {
                                    Icon(
                                        imageVector = if (parentChoice == null) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (parentChoice == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                            allowedParents.forEachIndexed { idx, candidate ->
                                val selected = parentChoice == candidate.id
                                RufoxSegmentedRow(
                                    title = folderBreadcrumb(candidate.id),
                                    shape = RufoxShapes.segmented(idx + 1, total),
                                    onClick = { parentChoice = candidate.id },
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
                    editingFolder = null
                    confirmingDeleteFolder = folder
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    val clean = nameInput.trim()
                    if (clean.isNotBlank()) {
                        if (clean != folder.name) {
                            onRenameFolder(folder.id, clean)
                        }
                        if (parentChoice != folder.parentId) {
                            onMoveFolderToParent(folder.id, parentChoice)
                        }
                        editingFolder = null
                    }
                }
            }
        )
    }

    confirmingDeleteBookmark?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmingDeleteBookmark = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Удалить закладку?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Закладка «${target.title}» будет удалена без возможности восстановления.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { confirmingDeleteBookmark = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    onDeleteBookmark(target.id)
                    confirmingDeleteBookmark = null
                }
            }
        )
    }

    confirmingDeleteFolder?.let { folder ->
        val (subCount, bmCount) = subtreeCounts(folder.id)
        AlertDialog(
            onDismissRequest = { confirmingDeleteFolder = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Удалить папку «${folder.name}»?", style = MaterialTheme.typography.titleMedium) },
            text = {
                val extra = if (subCount > 0 || bmCount > 0) {
                    "Вложенные элементы (папок: $subCount, закладок: $bmCount) будут перенесены на уровень выше."
                } else {
                    "Папка пуста и будет удалена."
                }
                Text(
                    text = extra,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { confirmingDeleteFolder = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    if (activeFolderId == folder.id) activeFolderId = folder.parentId
                    onDeleteFolder(folder.id)
                    confirmingDeleteFolder = null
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
