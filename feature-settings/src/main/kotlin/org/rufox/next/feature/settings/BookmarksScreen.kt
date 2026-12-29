package org.rufox.next.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.rufox.next.core.design.LocalRufoxColors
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
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxStatusPill
import org.rufox.next.core.design.RufoxTopTitle
import org.rufox.next.core.design.StatusTone
import org.rufox.next.core.design.rufoxTopScrollFade
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.BookmarkSortOrder
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxUrlResolver

private data class FolderTreeRow(
    val folder: BookmarkFolder,
    val depth: Int
)

private data class PendingMovePayload(
    val folderIds: Set<String>,
    val bookmarkIds: Set<String>,
    val initialTargetFolderId: String?
)

private data class PendingDeletePayload(
    val folderIds: Set<String>,
    val bookmarkIds: Set<String>
)

@Composable
fun BookmarksScreen(
    folders: List<BookmarkFolder>,
    bookmarks: List<RufoxBookmark>,
    sortOrder: BookmarkSortOrder,
    statusMessage: String?,
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onOpenUrls: (urls: List<String>, isPrivate: Boolean) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onChangeSortOrder: (BookmarkSortOrder) -> Unit,
    onAddBookmark: (title: String, url: String, folderId: String?) -> Unit,
    onUpdateBookmark: (id: String, title: String, url: String, folderId: String?) -> Unit,
    onAddFolder: (name: String, parentId: String?) -> Unit,
    onRenameFolder: (folderId: String, name: String) -> Unit,
    onCommitOrder: (parentFolderId: String?, orderedEntries: List<Pair<Boolean, String>>) -> Unit,
    onMoveEntries: (folderIds: Set<String>, bookmarkIds: Set<String>, targetFolderId: String?) -> Unit,
    onDeleteEntries: (folderIds: Set<String>, bookmarkIds: Set<String>) -> Unit,
    onExportBookmarksHtml: () -> Unit,
    onImportBookmarksHtml: () -> Unit,
    onBack: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val saveableStateHolder = rememberSaveableStateHolder()

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var folderNavForward by remember { mutableStateOf(true) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showSortDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<RufoxBookmark?>(null) }
    var editingFolder by remember { mutableStateOf<BookmarkFolder?>(null) }
    var pendingMove by remember { mutableStateOf<PendingMovePayload?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDeletePayload?>(null) }

    val foldersById = remember(folders) { folders.associateBy { it.id } }
    val validFolderIds = remember(folders) { folders.map { it.id }.toSet() }
    val activeFolder = activeFolderId?.let { foldersById[it] }
    if (activeFolderId != null && activeFolder == null) {
        activeFolderId = null
    }

    val inSelectionMode = selectedKeys.isNotEmpty()

    fun isDescendantOrSame(candidateId: String?, ancestorId: String): Boolean {
        var cur = candidateId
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

    fun collectSubtreeFolderIds(rootFolderIds: Collection<String>): Set<String> {
        val visited = rootFolderIds.toMutableSet()
        val queue = ArrayDeque<String>()
        rootFolderIds.forEach { queue.addLast(it) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            folders.forEach { child ->
                if (child.parentId == cur && visited.add(child.id)) {
                    queue.addLast(child.id)
                }
            }
        }
        return visited
    }

    fun subtreeCounts(folderId: String): Pair<Int, Int> {
        val allFolders = collectSubtreeFolderIds(listOf(folderId))
        val subCount = (allFolders.size - 1).coerceAtLeast(0)
        val bmCount = bookmarks.count { it.folderId in allFolders }
        return subCount to bmCount
    }

    fun collectUrlsForFolder(folderId: String): List<String> {
        val allFolders = collectSubtreeFolderIds(listOf(folderId))
        return bookmarks
            .filter { it.folderId in allFolders }
            .sortedBy { it.position }
            .map { it.url }
    }

    fun buildEntriesForFolder(folderId: String?, searchQuery: String): List<BookmarkListEntry> {
        val q = searchQuery.trim().lowercase()
        val levelFolders = if (q.isNotEmpty()) {
            folders.filter { it.name.lowercase().contains(q) }
        } else if (folderId == null) {
            folders.filter { it.parentId == null || it.parentId !in validFolderIds }
        } else {
            folders.filter { it.parentId == folderId }
        }
        val levelBookmarks = if (q.isNotEmpty()) {
            bookmarks.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
        } else if (folderId == null) {
            bookmarks.filter { it.folderId == null || it.folderId !in validFolderIds }
        } else {
            bookmarks.filter { it.folderId == folderId }
        }

        val combined = buildList<BookmarkListEntry> {
            levelFolders.forEach { f ->
                val (subCount, bmCount) = subtreeCounts(f.id)
                add(BookmarkListEntry.Folder(f, subCount, bmCount))
            }
            levelBookmarks.forEach { b ->
                add(BookmarkListEntry.Bookmark(b))
            }
        }

        return when (sortOrder) {
            BookmarkSortOrder.POSITIONAL -> combined.sortedWith(
                compareBy<BookmarkListEntry> { it.position }
                    .thenByDescending { it.isFolder }
                    .thenBy { it.createdAt }
            )
            BookmarkSortOrder.NEWEST -> combined.sortedWith(
                compareByDescending<BookmarkListEntry> { it.isFolder }
                    .thenByDescending { it.createdAt }
                    .thenBy { it.title.lowercase() }
            )
            BookmarkSortOrder.OLDEST -> combined.sortedWith(
                compareByDescending<BookmarkListEntry> { it.isFolder }
                    .thenBy { it.createdAt }
                    .thenBy { it.title.lowercase() }
            )
            BookmarkSortOrder.A_TO_Z -> combined.sortedWith(
                compareByDescending<BookmarkListEntry> { it.isFolder }
                    .thenBy { it.title.lowercase() }
            )
            BookmarkSortOrder.Z_TO_A -> combined.sortedWith(
                compareByDescending<BookmarkListEntry> { it.isFolder }
                    .thenByDescending { it.title.lowercase() }
            )
        }
    }

    val currentEntries = remember(folders, bookmarks, activeFolderId, query, sortOrder, validFolderIds) {
        buildEntriesForFolder(activeFolderId, query)
    }

    val visibleKeySet = remember(currentEntries) { currentEntries.map { it.key }.toSet() }
    val validSelectedKeys = remember(selectedKeys, visibleKeySet) {
        selectedKeys.filter { it in visibleKeySet }.toSet()
    }
    if (validSelectedKeys.size != selectedKeys.size) {
        selectedKeys = validSelectedKeys
    }

    fun toggleSelect(entryKey: String) {
        selectedKeys = if (entryKey in selectedKeys) {
            selectedKeys - entryKey
        } else {
            selectedKeys + entryKey
        }
    }

    fun openFolder(folderId: String?) {
        folderNavForward = folderId != activeFolder?.parentId
        selectedKeys = emptySet()
        activeFolderId = folderId
    }

    fun handleBackAction() {
        when {
            inSelectionMode -> selectedKeys = emptySet()
            searchExpanded -> {
                query = ""
                searchExpanded = false
            }
            activeFolder != null -> {
                folderNavForward = false
                selectedKeys = emptySet()
                activeFolderId = activeFolder.parentId
            }
            else -> onBack()
        }
    }

    BackHandler(enabled = inSelectionMode || searchExpanded || activeFolder != null) {
        handleBackAction()
    }

    val activeBreadcrumb = remember(activeFolderId, foldersById) {
        if (activeFolderId == null) null else folderBreadcrumb(activeFolderId)
    }
    val rootSummary = remember(folders, bookmarks, validFolderIds) {
        val fCount = folders.count { it.parentId == null || it.parentId !in validFolderIds }
        val bCount = bookmarks.count { it.folderId == null || it.folderId !in validFolderIds }
        when {
            fCount > 0 && bCount > 0 -> "Папок: $fCount · Закладок: $bCount"
            fCount > 0 -> "Папок: $fCount"
            bCount > 0 -> "Закладок: $bCount"
            else -> "Все закладки"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        RufoxTopTitle(
            title = if (inSelectionMode) {
                "Выбрано: ${selectedKeys.size}"
            } else {
                activeFolder?.name ?: "Закладки"
            },
            subtitle = if (inSelectionMode) {
                activeBreadcrumb ?: "Нажмите на элементы для выбора"
            } else {
                activeBreadcrumb ?: rootSummary
            }
        )

        if (!statusMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                RufoxStatusPill(text = statusMessage, tone = StatusTone.OK)
            }
        }

        AnimatedContent(
            targetState = activeFolderId,
            transitionSpec = {
                RufoxMotion.sharedAxisX(forward = folderNavForward)
            },
            modifier = Modifier.weight(1f),
            label = "rufoxBookmarkFolderTransition"
        ) { folderIdTarget ->
            val entries = remember(folders, bookmarks, folderIdTarget, query, sortOrder, validFolderIds) {
                buildEntriesForFolder(folderIdTarget, query)
            }
            saveableStateHolder.SaveableStateProvider(folderIdTarget ?: "root_bookmarks") {
                val folderListState = if (folderIdTarget == null) listState else rememberLazyListState()
                val dragState = remember(folderListState, folderIdTarget) {
                    BookmarkDragState(folderListState)
                }
                val density = LocalDensity.current
                val halfLinePx = with(density) { 4.dp.roundToPx() }
                val canDrag = !inSelectionMode && query.isBlank()

                val canDropCheck: (String, String) -> Boolean = { sourceKey, targetFolderId ->
                    val entry = entries.firstOrNull { it.key == sourceKey }
                    when (entry) {
                        is BookmarkListEntry.Folder -> !isDescendantOrSame(targetFolderId, entry.id)
                        is BookmarkListEntry.Bookmark -> true
                        null -> false
                    }
                }

                BookmarkDragAutoScroll(
                    dragState = dragState,
                    entries = entries,
                    canDropIntoFolder = canDropCheck
                )

                val dropTarget = dragState.dropTarget
                val isScrolled by remember(folderListState) {
                    derivedStateOf { folderListState.firstVisibleItemIndex > 0 || folderListState.firstVisibleItemScrollOffset > 8 }
                }
                val topFadeAlpha by animateFloatAsState(
                    targetValue = if (isScrolled) 1f else 0f,
                    animationSpec = RufoxMotion.effectsSpec(160),
                    label = "bmTopFade"
                )
                val surfaceColor = MaterialTheme.colorScheme.surface

                LazyColumn(
                    state = folderListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .rufoxTopScrollFade(surfaceColor, topFadeAlpha),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (entries.isEmpty()) {
                        item(key = "bm_empty") {
                            RufoxSegmentedRow(
                                title = when {
                                    query.isNotBlank() -> "Ничего не найдено"
                                    folderIdTarget != null -> "Папка пуста"
                                    else -> "Закладок пока нет"
                                },
                                subtitle = when {
                                    query.isNotBlank() -> "Попробуйте другой запрос"
                                    else -> "Нажмите + чтобы добавить закладку или папку"
                                }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = entries,
                            key = { _, item -> item.key }
                        ) { idx, entry ->
                            val isSelected = entry.key in selectedKeys
                            val isDragged = dragState.draggedKey == entry.key
                            val isDropIntoFolder = entry is BookmarkListEntry.Folder &&
                                dropTarget is BookmarkDropTarget.IntoFolder &&
                                dropTarget.folderId == entry.id
                            val showLineAbove = dropTarget is BookmarkDropTarget.InsertAt &&
                                dropTarget.visualIndex == idx
                            val showLineBelow = idx == entries.lastIndex &&
                                dropTarget is BookmarkDropTarget.InsertAt &&
                                dropTarget.visualIndex == entries.size

                            val rowScale by animateFloatAsState(
                                targetValue = if (isDragged || isDropIntoFolder) 1.025f else 1f,
                                animationSpec = RufoxMotion.fastSpatialSpec(),
                                label = "bmRowScale"
                            )
                            val rowAlpha by animateFloatAsState(
                                targetValue = if (isDragged) 0.92f else 1f,
                                animationSpec = RufoxMotion.effectsSpec(120),
                                label = "bmRowAlpha"
                            )

                            val shape = RufoxShapes.segmented(idx, entries.size)
                            var menuExpanded by remember { mutableStateOf(false) }

                            val subtitleText = when (entry) {
                                is BookmarkListEntry.Folder -> {
                                    val base = when {
                                        entry.subFolderCount > 0 && entry.bookmarkCount > 0 ->
                                            "Папок: ${entry.subFolderCount} · Закладок: ${entry.bookmarkCount}"
                                        entry.subFolderCount > 0 -> "Папок: ${entry.subFolderCount}"
                                        else -> "Закладок: ${entry.bookmarkCount}"
                                    }
                                    if (query.isNotBlank() && entry.folder.parentId != null) {
                                        val path = folderBreadcrumb(entry.folder.parentId)
                                        if (path.isNotEmpty()) "$base · $path" else base
                                    } else {
                                        base
                                    }
                                }
                                is BookmarkListEntry.Bookmark -> {
                                    val host = RufoxUrlResolver.extractHost(entry.bookmark.url).ifEmpty { entry.bookmark.url }
                                    if (query.isNotBlank() && entry.bookmark.folderId != null) {
                                        val path = folderBreadcrumb(entry.bookmark.folderId)
                                        if (path.isNotEmpty()) "$host · $path" else host
                                    } else {
                                        host
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(
                                        when {
                                            isDragged -> 10f
                                            showLineAbove || showLineBelow -> 4f
                                            else -> 0f
                                        }
                                    )
                                    .graphicsLayer {
                                        if (isDragged) {
                                            translationY = dragState.draggedOffsetY
                                        }
                                        scaleX = rowScale
                                        scaleY = rowScale
                                        alpha = rowAlpha
                                    }
                            ) {
                                BookmarkCardRow(
                                    entry = entry,
                                    subtitle = subtitleText,
                                    shape = shape,
                                    isSelected = isSelected,
                                    isDropTarget = isDropIntoFolder,
                                    isDragged = isDragged,
                                    gestureModifier = Modifier.bookmarkRowDragGestures(
                                        entryKey = entry.key,
                                        enabled = canDrag,
                                        hapticsEnabled = hapticsEnabled,
                                        dragState = dragState,
                                        entries = { entries },
                                        canDropIntoFolder = canDropCheck,
                                        onTap = {
                                            if (inSelectionMode) {
                                                toggleSelect(entry.key)
                                            } else {
                                                when (entry) {
                                                    is BookmarkListEntry.Folder -> openFolder(entry.id)
                                                    is BookmarkListEntry.Bookmark -> onOpenUrl(entry.bookmark.url)
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            toggleSelect(entry.key)
                                        },
                                        onReorder = { movedKey, toIndex ->
                                            val fromIndex = entries.indexOfFirst { it.key == movedKey }
                                            if (fromIndex in entries.indices && toIndex in entries.indices && fromIndex != toIndex) {
                                                val reordered = entries.toMutableList().apply {
                                                    val item = removeAt(fromIndex)
                                                    add(toIndex, item)
                                                }.map { it.isFolder to it.id }
                                                onCommitOrder(folderIdTarget, reordered)
                                            }
                                        },
                                        onDropIntoFolder = { movedKey, targetFolderId ->
                                            val moved = entries.firstOrNull { it.key == movedKey } ?: return@bookmarkRowDragGestures
                                            if (moved is BookmarkListEntry.Folder) {
                                                onMoveEntries(setOf(moved.id), emptySet(), targetFolderId)
                                            } else if (moved is BookmarkListEntry.Bookmark) {
                                                onMoveEntries(emptySet(), setOf(moved.id), targetFolderId)
                                            }
                                        }
                                    ),
                                    trailing = {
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
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                BookmarkEntryDropdownMenu(
                                                    expanded = menuExpanded,
                                                    entry = entry,
                                                    onDismiss = { menuExpanded = false },
                                                    onSelect = { toggleSelect(entry.key) },
                                                    onEdit = {
                                                        when (entry) {
                                                            is BookmarkListEntry.Folder -> editingFolder = entry.folder
                                                            is BookmarkListEntry.Bookmark -> editingBookmark = entry.bookmark
                                                        }
                                                    },
                                                    onMove = {
                                                        pendingMove = when (entry) {
                                                            is BookmarkListEntry.Folder -> PendingMovePayload(
                                                                folderIds = setOf(entry.id),
                                                                bookmarkIds = emptySet(),
                                                                initialTargetFolderId = entry.folder.parentId
                                                            )
                                                            is BookmarkListEntry.Bookmark -> PendingMovePayload(
                                                                folderIds = emptySet(),
                                                                bookmarkIds = setOf(entry.id),
                                                                initialTargetFolderId = entry.bookmark.folderId
                                                            )
                                                        }
                                                    },
                                                    onCopyUrl = { url -> onCopyUrl(url) },
                                                    onShareUrl = { url -> onShareUrl(url) },
                                                    onOpenInNewTab = { url -> onOpenUrls(listOf(url), false) },
                                                    onOpenInPrivate = { url -> onOpenUrls(listOf(url), true) },
                                                    onOpenAllInTabs = { fid ->
                                                        val urls = collectUrlsForFolder(fid)
                                                        if (urls.isNotEmpty()) onOpenUrls(urls, false)
                                                    },
                                                    onOpenAllInPrivate = { fid ->
                                                        val urls = collectUrlsForFolder(fid)
                                                        if (urls.isNotEmpty()) onOpenUrls(urls, true)
                                                    },
                                                    onDelete = {
                                                        pendingDelete = when (entry) {
                                                            is BookmarkListEntry.Folder -> PendingDeletePayload(
                                                                folderIds = setOf(entry.id),
                                                                bookmarkIds = emptySet()
                                                            )
                                                            is BookmarkListEntry.Bookmark -> PendingDeletePayload(
                                                                folderIds = emptySet(),
                                                                bookmarkIds = setOf(entry.id)
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                )

                                if (showLineAbove) {
                                    BookmarkInsertionLine(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset { IntOffset(0, -halfLinePx) }
                                            .zIndex(12f)
                                    )
                                }
                                if (showLineBelow) {
                                    BookmarkInsertionLine(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .offset { IntOffset(0, halfLinePx) }
                                            .zIndex(12f)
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
                label = "rufoxBookmarksDockMode"
            ) { selectionActive ->
                if (selectionActive) {
                    val selectedEntries = currentEntries.filter { it.key in selectedKeys }
                    val selectedFolderIds = selectedEntries.filterIsInstance<BookmarkListEntry.Folder>().map { it.id }.toSet()
                    val selectedBookmarkIds = selectedEntries.filterIsInstance<BookmarkListEntry.Bookmark>().map { it.id }.toSet()
                    val allSelected = currentEntries.isNotEmpty() && selectedKeys.size >= currentEntries.size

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
                                selectedKeys = if (allSelected) {
                                    emptySet()
                                } else {
                                    currentEntries.map { it.key }.toSet()
                                }
                            }
                        )
                        Spacer(Modifier.weight(1f))
                        RufoxCircleButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Открыть выбранные",
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                val urls = buildList<String> {
                                    selectedEntries.forEach { entry ->
                                        when (entry) {
                                            is BookmarkListEntry.Bookmark -> add(entry.bookmark.url)
                                            is BookmarkListEntry.Folder -> addAll(collectUrlsForFolder(entry.id))
                                        }
                                    }
                                }.distinct()
                                selectedKeys = emptySet()
                                if (urls.isNotEmpty()) {
                                    onOpenUrls(urls, false)
                                }
                            }
                        )
                        RufoxCircleButton(
                            icon = Icons.Rounded.Folder,
                            contentDescription = "Переместить выбранные",
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                pendingMove = PendingMovePayload(
                                    folderIds = selectedFolderIds,
                                    bookmarkIds = selectedBookmarkIds,
                                    initialTargetFolderId = activeFolderId
                                )
                            }
                        )
                        RufoxCircleButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить выбранные",
                            containerColor = ext.dangerSoft,
                            contentColor = ext.danger,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                pendingDelete = PendingDeletePayload(
                                    folderIds = selectedFolderIds,
                                    bookmarkIds = selectedBookmarkIds
                                )
                            }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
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
                                icon = Icons.Rounded.Tune,
                                contentDescription = "Сортировка",
                                containerColor = if (sortOrder != BookmarkSortOrder.POSITIONAL) {
                                    ext.primarySoft
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                contentColor = if (sortOrder != BookmarkSortOrder.POSITIONAL) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                hapticsEnabled = hapticsEnabled,
                                onClick = { showSortDialog = true }
                            )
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
                                onClick = { showAddDialog = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Сортировка закладок", style = MaterialTheme.typography.titleMedium) },
            text = {
                RufoxSegmentedGroup {
                    val options = BookmarkSortOrder.entries
                    options.forEachIndexed { idx, mode ->
                        val selected = mode == sortOrder
                        RufoxSegmentedRow(
                            title = mode.label,
                            shape = RufoxShapes.segmented(idx, options.size),
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                onChangeSortOrder(mode)
                                showSortDialog = false
                            },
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
            confirmButton = { RufoxPillButton(text = "Закрыть", primary = false) { showSortDialog = false } }
        )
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

    if (showAddDialog) {
        var modeFolder by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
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
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { showAddDialog = false } },
            confirmButton = {
                RufoxPillButton(text = "Добавить") {
                    if (modeFolder) {
                        if (title.isNotBlank()) {
                            onAddFolder(title.trim(), activeFolderId)
                            showAddDialog = false
                        }
                    } else if (url.isNotBlank()) {
                        onAddBookmark(title.trim().ifEmpty { url.trim() }, url.trim(), activeFolderId)
                        showAddDialog = false
                    }
                }
            }
        )
    }

    editingBookmark?.let { target ->
        var titleInput by remember(target.id) { mutableStateOf(target.title) }
        var urlInput by remember(target.id) { mutableStateOf(target.url) }
        var folderChoice by remember(target.id) { mutableStateOf(target.folderId) }
        val treeRows = remember(folders) { buildFolderTreeRows(folders, emptySet()) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Изменить закладку", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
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
                    if (treeRows.isNotEmpty()) {
                        RufoxSectionLabel(text = "Папка", muted = true)
                        BookmarkFolderTreeSelector(
                            rows = treeRows,
                            selectedFolderId = folderChoice,
                            hapticsEnabled = hapticsEnabled,
                            onSelect = { folderChoice = it }
                        )
                    }
                }
            },
            dismissButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    editingBookmark = null
                    pendingDelete = PendingDeletePayload(emptySet(), setOf(target.id))
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    if (urlInput.isNotBlank()) {
                        onUpdateBookmark(
                            target.id,
                            titleInput.trim().ifEmpty { urlInput.trim() },
                            urlInput.trim(),
                            folderChoice
                        )
                        editingBookmark = null
                    }
                }
            }
        )
    }

    editingFolder?.let { folder ->
        var nameInput by remember(folder.id) {
            mutableStateOf(TextFieldValue(folder.name, TextRange(0, folder.name.length)))
        }
        val focusRequester = remember(folder.id) { FocusRequester() }
        LaunchedEffect(folder.id) {
            runCatching { focusRequester.requestFocus() }
        }
        var parentChoice by remember(folder.id) { mutableStateOf(folder.parentId) }
        val excluded = remember(folders, folder.id) { collectSubtreeFolderIds(listOf(folder.id)) }
        val treeRows = remember(folders, excluded) { buildFolderTreeRows(folders, excluded) }
        AlertDialog(
            onDismissRequest = { editingFolder = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Редактировать папку", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Название папки") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                    if (treeRows.isNotEmpty() || folder.parentId != null) {
                        RufoxSectionLabel(text = "Расположение", muted = true)
                        BookmarkFolderTreeSelector(
                            rows = treeRows,
                            selectedFolderId = parentChoice,
                            hapticsEnabled = hapticsEnabled,
                            onSelect = { parentChoice = it }
                        )
                    }
                }
            },
            dismissButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    editingFolder = null
                    pendingDelete = PendingDeletePayload(setOf(folder.id), emptySet())
                }
            },
            confirmButton = {
                RufoxPillButton(text = "Сохранить") {
                    val clean = nameInput.text.trim()
                    if (clean.isNotBlank()) {
                        if (clean != folder.name) {
                            onRenameFolder(folder.id, clean)
                        }
                        if (parentChoice != folder.parentId) {
                            onMoveEntries(setOf(folder.id), emptySet(), parentChoice)
                        }
                        editingFolder = null
                    }
                }
            }
        )
    }

    pendingMove?.let { move ->
        val excluded = remember(folders, move.folderIds) {
            if (move.folderIds.isEmpty()) emptySet() else collectSubtreeFolderIds(move.folderIds)
        }
        val treeRows = remember(folders, excluded) { buildFolderTreeRows(folders, excluded) }
        var targetChoice by remember(move) { mutableStateOf(move.initialTargetFolderId) }
        var creatingNewFolder by remember { mutableStateOf(false) }
        var newFolderName by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { pendingMove = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text("Переместить в папку", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BookmarkFolderTreeSelector(
                        rows = treeRows,
                        selectedFolderId = targetChoice,
                        hapticsEnabled = hapticsEnabled,
                        onSelect = { targetChoice = it }
                    )
                    if (creatingNewFolder) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                label = { Text("Новая подпапка") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            RufoxCircleButton(
                                icon = Icons.Rounded.Check,
                                contentDescription = "Создать папку",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                hapticsEnabled = hapticsEnabled,
                                onClick = {
                                    val clean = newFolderName.trim()
                                    if (clean.isNotBlank()) {
                                        onAddFolder(clean, targetChoice)
                                        newFolderName = ""
                                        creatingNewFolder = false
                                    }
                                }
                            )
                        }
                    } else {
                        RufoxSegmentedRow(
                            title = "Создать папку здесь",
                            shape = RufoxShapes.Card,
                            icon = Icons.Rounded.CreateNewFolder,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { creatingNewFolder = true }
                        )
                    }
                }
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { pendingMove = null } },
            confirmButton = {
                RufoxPillButton(text = "Переместить") {
                    onMoveEntries(move.folderIds, move.bookmarkIds, targetChoice)
                    selectedKeys = emptySet()
                    pendingMove = null
                }
            }
        )
    }

    pendingDelete?.let { del ->
        val allRemovedFolders = remember(folders, del.folderIds) {
            if (del.folderIds.isEmpty()) emptySet() else collectSubtreeFolderIds(del.folderIds)
        }
        val nestedBookmarksCount = remember(bookmarks, allRemovedFolders, del.bookmarkIds) {
            bookmarks.count { bm ->
                val fid = bm.folderId
                bm.id in del.bookmarkIds || (fid != null && fid in allRemovedFolders)
            }
        }
        val titleText = when {
            del.folderIds.size == 1 && del.bookmarkIds.isEmpty() -> {
                val fname = foldersById[del.folderIds.first()]?.name.orEmpty()
                "Удалить папку «$fname»?"
            }
            del.bookmarkIds.size == 1 && del.folderIds.isEmpty() -> "Удалить закладку?"
            else -> "Удалить выбранные (${del.folderIds.size + del.bookmarkIds.size})?"
        }
        val bodyText = when {
            allRemovedFolders.isNotEmpty() -> {
                val extraFolders = (allRemovedFolders.size - del.folderIds.size).coerceAtLeast(0)
                buildString {
                    append("Будут удалены без возможности восстановления: папок — ")
                    append(allRemovedFolders.size)
                    if (extraFolders > 0) append(" (включая вложенные: $extraFolders)")
                    append(", закладок — ")
                    append(nestedBookmarksCount)
                    append(".")
                }
            }
            del.bookmarkIds.size == 1 -> {
                val bTitle = bookmarks.firstOrNull { it.id == del.bookmarkIds.first() }?.title.orEmpty()
                "Закладка «$bTitle» будет удалена без возможности восстановления."
            }
            else -> "Выбранные закладки ($nestedBookmarksCount) будут удалены без возможности восстановления."
        }
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Dialog,
            title = { Text(titleText, style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = { RufoxPillButton(text = "Отмена", primary = false) { pendingDelete = null } },
            confirmButton = {
                RufoxPillButton(text = "Удалить", primary = false, danger = true) {
                    if (activeFolderId != null && activeFolderId in allRemovedFolders) {
                        activeFolderId = null
                    }
                    onDeleteEntries(del.folderIds, del.bookmarkIds)
                    selectedKeys = emptySet()
                    pendingDelete = null
                }
            }
        )
    }
}

@Composable
private fun BookmarkCardRow(
    entry: BookmarkListEntry,
    subtitle: String,
    shape: Shape,
    isSelected: Boolean,
    isDropTarget: Boolean,
    isDragged: Boolean,
    gestureModifier: Modifier,
    trailing: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = LocalRufoxColors.current
    val containerColor by animateColorAsState(
        targetValue = when {
            isDropTarget -> colors.primaryContainer
            isSelected -> colors.secondaryContainer
            isDragged -> colors.surfaceContainerHighest
            else -> colors.surfaceContainer
        },
        animationSpec = RufoxMotion.effectsSpec(140),
        label = "bookmarkCardBg"
    )
    val titleColor = when {
        isDropTarget -> colors.onPrimaryContainer
        isSelected -> colors.onSecondaryContainer
        else -> colors.onSurface
    }
    val subtitleColor = when {
        isDropTarget -> colors.onPrimaryContainer.copy(alpha = 0.78f)
        isSelected -> colors.onSecondaryContainer.copy(alpha = 0.78f)
        else -> colors.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .then(gestureModifier)
            .defaultMinSize(minHeight = 60.dp)
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        isSelected -> colors.primary
                        entry is BookmarkListEntry.Folder -> ext.primarySoft
                        else -> Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                isSelected -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
                entry is BookmarkListEntry.Folder -> Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(21.dp)
                )
                entry is BookmarkListEntry.Bookmark -> RufoxFaviconIcon(
                    url = entry.bookmark.url,
                    fallbackText = entry.bookmark.title.take(2),
                    fallbackColor = colors.surfaceContainerHigh,
                    size = 38.dp,
                    cornerRadius = 12.dp
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        trailing()
    }
}

@Composable
private fun BookmarkEntryDropdownMenu(
    expanded: Boolean,
    entry: BookmarkListEntry,
    onDismiss: () -> Unit,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onMove: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onOpenInPrivate: (String) -> Unit,
    onOpenAllInTabs: (String) -> Unit,
    onOpenAllInPrivate: (String) -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalRufoxColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp)
    ) {
        DropdownMenuItem(
            text = { Text("Выбрать") },
            leadingIcon = { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
                onDismiss()
                onSelect()
            }
        )
        DropdownMenuItem(
            text = { Text("Изменить") },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
                onDismiss()
                onEdit()
            }
        )
        DropdownMenuItem(
            text = { Text("Переместить") },
            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
                onDismiss()
                onMove()
            }
        )
        when (entry) {
            is BookmarkListEntry.Bookmark -> {
                DropdownMenuItem(
                    text = { Text("Копировать ссылку") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        onDismiss()
                        onCopyUrl(entry.bookmark.url)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Поделиться") },
                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        onDismiss()
                        onShareUrl(entry.bookmark.url)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Открыть в новой вкладке") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        onDismiss()
                        onOpenInNewTab(entry.bookmark.url)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Открыть в Инкогнито") },
                    leadingIcon = { Icon(RufoxIcons.IncognitoMask, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        onDismiss()
                        onOpenInPrivate(entry.bookmark.url)
                    }
                )
            }
            is BookmarkListEntry.Folder -> {
                DropdownMenuItem(
                    text = { Text("Открыть все в вкладках") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        onDismiss()
                        onOpenAllInTabs(entry.id)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Открыть все в Инкогнито") },
                    leadingIcon = { Icon(RufoxIcons.IncognitoMask, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        onDismiss()
                        onOpenAllInPrivate(entry.id)
                    }
                )
            }
        }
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
                onDismiss()
                onDelete()
            }
        )
    }
}

@Composable
private fun BookmarkFolderTreeSelector(
    rows: List<FolderTreeRow>,
    selectedFolderId: String?,
    hapticsEnabled: Boolean,
    onSelect: (String?) -> Unit
) {
    val total = rows.size + 1
    RufoxSegmentedGroup {
        RufoxSegmentedRow(
            title = "Закладки (корень)",
            shape = RufoxShapes.segmented(0, total),
            icon = Icons.Rounded.Folder,
            hapticsEnabled = hapticsEnabled,
            onClick = { onSelect(null) },
            trailing = {
                Icon(
                    imageVector = if (selectedFolderId == null) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (selectedFolderId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
        rows.forEachIndexed { idx, row ->
            val selected = selectedFolderId == row.folder.id
            val indentPrefix = if (row.depth > 0) "  ".repeat(row.depth) + "↳ " else ""
            RufoxSegmentedRow(
                title = indentPrefix + row.folder.name,
                shape = RufoxShapes.segmented(idx + 1, total),
                icon = Icons.Rounded.Folder,
                hapticsEnabled = hapticsEnabled,
                onClick = { onSelect(row.folder.id) },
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

private fun buildFolderTreeRows(
    folders: List<BookmarkFolder>,
    excludedIds: Set<String>
): List<FolderTreeRow> {
    val validIds = folders.map { it.id }.toSet()
    val visited = mutableSetOf<String>()
    val result = mutableListOf<FolderTreeRow>()

    fun walk(parentId: String?, depth: Int) {
        val children = if (parentId == null) {
            folders.filter { it.parentId == null || it.parentId !in validIds }
        } else {
            folders.filter { it.parentId == parentId }
        }.sortedWith(compareBy<BookmarkFolder> { it.position }.thenBy { it.name.lowercase() })

        for (child in children) {
            if (child.id in excludedIds || !visited.add(child.id)) continue
            result.add(FolderTreeRow(child, depth))
            if (depth < 16) {
                walk(child.id, depth + 1)
            }
        }
    }

    walk(null, 0)
    return result
}
