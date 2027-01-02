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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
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
import org.rufox.next.core.design.RufoxBookmarkEditorOverlay
import org.rufox.next.core.design.RufoxBookmarkFolderPickerOverlay
import org.rufox.next.core.design.RufoxBottomDock
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxExpandableSearchBar
import org.rufox.next.core.design.RufoxFaviconIcon
import org.rufox.next.core.design.RufoxGlassDialogOverlay
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxIcons
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxTopTitle
import org.rufox.next.core.design.rufoxTopScrollFade
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.BookmarkFolderLogic
import org.rufox.next.core.model.BookmarkSortOrder
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.UUID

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
    listState: LazyListState = rememberLazyListState(),
    hapticsEnabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onOpenUrls: (urls: List<String>, isPrivate: Boolean) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onChangeSortOrder: (BookmarkSortOrder) -> Unit,
    onAddBookmark: (title: String, url: String, folderId: String?) -> Unit,
    onUpdateBookmark: (id: String, title: String, url: String, folderId: String?) -> Unit,
    onAddFolder: (id: String, name: String, parentId: String?) -> Unit,
    onRenameFolder: (folderId: String, name: String) -> Unit,
    onCommitOrder: (parentFolderId: String?, orderedEntries: List<Pair<Boolean, String>>) -> Unit,
    onMoveEntries: (folderIds: Set<String>, bookmarkIds: Set<String>, targetFolderId: String?) -> Unit,
    onDeleteEntries: (folderIds: Set<String>, bookmarkIds: Set<String>) -> Unit,
    onDeleteBookmarkQuick: (RufoxBookmark) -> Unit = { onDeleteEntries(emptySet(), setOf(it.id)) },
    onExportBookmarksHtml: () -> Unit,
    onImportBookmarksHtml: () -> Unit,
    onBack: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val glass = ext.glass
    val saveableStateHolder = rememberSaveableStateHolder()

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var folderNavForward by remember { mutableStateOf(true) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showSortDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var creatingBookmark by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<RufoxBookmark?>(null) }
    var editingFolder by remember { mutableStateOf<BookmarkFolder?>(null) }
    var pendingMove by remember { mutableStateOf<PendingMovePayload?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDeletePayload?>(null) }

    val foldersById = remember(folders) { folders.associateBy { it.id } }
    val validFolderIds = remember(folders) { BookmarkFolderLogic.validFolderIds(folders) }
    val activeFolder = activeFolderId?.let { foldersById[it] }
    if (activeFolderId != null && activeFolder == null) {
        activeFolderId = null
    }

    val inSelectionMode = selectedKeys.isNotEmpty()

    fun subtreeCounts(folderId: String): Pair<Int, Int> {
        val allFolders = BookmarkFolderLogic.collectSubtreeFolderIds(folders, listOf(folderId))
        val subCount = (allFolders.size - 1).coerceAtLeast(0)
        val bmCount = bookmarks.count { it.folderId in allFolders }
        return subCount to bmCount
    }

    fun collectUrlsForFolder(folderId: String): List<String> {
        val allFolders = BookmarkFolderLogic.collectSubtreeFolderIds(folders, listOf(folderId))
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

    val activeBreadcrumb = remember(activeFolderId, folders) {
        if (activeFolderId == null) null else BookmarkFolderLogic.folderBreadcrumb(folders, activeFolderId)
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

    Box(modifier = Modifier.fillMaxSize()) {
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
                        is BookmarkListEntry.Folder -> !BookmarkFolderLogic.isDescendantOrSame(folders, targetFolderId, entry.id)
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
                                        val path = BookmarkFolderLogic.folderBreadcrumb(folders, entry.folder.parentId)
                                        if (path.isNotEmpty()) "$base · $path" else base
                                    } else {
                                        base
                                    }
                                }
                                is BookmarkListEntry.Bookmark -> {
                                    val host = RufoxUrlResolver.extractHost(entry.bookmark.url).ifEmpty { entry.bookmark.url }
                                    if (query.isNotBlank() && entry.bookmark.folderId != null) {
                                        val path = BookmarkFolderLogic.folderBreadcrumb(folders, entry.bookmark.folderId)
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
                            Box {
                                RufoxCircleButton(
                                    icon = Icons.Rounded.Add,
                                    contentDescription = "Добавить закладку или папку",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = { showAddMenu = true }
                                )
                                DropdownMenu(
                                    expanded = showAddMenu,
                                    onDismissRequest = { showAddMenu = false },
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Добавить закладку") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        onClick = {
                                            showAddMenu = false
                                            creatingBookmark = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Новая папка") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        onClick = {
                                            showAddMenu = false
                                            showCreateFolderDialog = true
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

    RufoxBookmarkEditorOverlay(
        visible = creatingBookmark || editingBookmark != null,
        editingBookmark = editingBookmark,
        initialFolderId = activeFolderId,
        folders = folders,
        bookmarks = bookmarks,
        hapticsEnabled = hapticsEnabled,
        onSave = { id, title, rawUrl, folderId ->
            if (id == null) {
                onAddBookmark(title, rawUrl, folderId)
            } else {
                onUpdateBookmark(id, title, rawUrl, folderId)
            }
        },
        onDelete = { bm -> onDeleteBookmarkQuick(bm) },
        onCreateFolder = onAddFolder,
        onDismiss = {
            creatingBookmark = false
            editingBookmark = null
        }
    )

    val moveRequest = pendingMove
    val moveExcluded = remember(folders, moveRequest?.folderIds) {
        val fids = moveRequest?.folderIds.orEmpty()
        if (fids.isEmpty()) emptySet() else BookmarkFolderLogic.collectSubtreeFolderIds(folders, fids)
    }
    RufoxBookmarkFolderPickerOverlay(
        visible = moveRequest != null,
        folders = folders,
        bookmarks = bookmarks,
        initialFolderId = moveRequest?.initialTargetFolderId,
        excludedFolderIds = moveExcluded,
        hapticsEnabled = hapticsEnabled,
        onCreateFolder = onAddFolder,
        onSelectFolder = { targetId ->
            if (moveRequest != null) {
                onMoveEntries(moveRequest.folderIds, moveRequest.bookmarkIds, targetId)
            }
            selectedKeys = emptySet()
            pendingMove = null
        },
        onDismiss = { pendingMove = null }
    )

    if (showCreateFolderDialog) {
        var folderTitle by remember { mutableStateOf(TextFieldValue("")) }
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
        BackHandler(enabled = true) { showCreateFolderDialog = false }
        RufoxGlassDialogOverlay(
            visible = true,
            title = "Новая папка",
            onDismiss = { showCreateFolderDialog = false },
            buttons = {
                RufoxPillButton(
                    text = "Отмена",
                    primary = false,
                    containerColor = glass.modalInnerCardElevated,
                    hapticsEnabled = hapticsEnabled
                ) { showCreateFolderDialog = false }
                RufoxPillButton(
                    text = "Создать",
                    hapticsEnabled = hapticsEnabled
                ) {
                    val clean = folderTitle.text.trim()
                    if (clean.isNotBlank()) {
                        onAddFolder(UUID.randomUUID().toString(), clean, activeFolderId)
                        showCreateFolderDialog = false
                    }
                }
            }
        ) {
            OutlinedTextField(
                value = folderTitle,
                onValueChange = { folderTitle = it },
                label = { Text("Название папки") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }
    }

    editingFolder?.let { folder ->
        var nameInput by remember(folder.id) {
            mutableStateOf(TextFieldValue(folder.name, TextRange(0, folder.name.length)))
        }
        val focusRequester = remember(folder.id) { FocusRequester() }
        LaunchedEffect(folder.id) {
            runCatching { focusRequester.requestFocus() }
        }
        BackHandler(enabled = true) { editingFolder = null }
        RufoxGlassDialogOverlay(
            visible = true,
            title = "Переименовать папку",
            onDismiss = { editingFolder = null },
            buttons = {
                RufoxPillButton(
                    text = "Отмена",
                    primary = false,
                    containerColor = glass.modalInnerCardElevated,
                    hapticsEnabled = hapticsEnabled
                ) { editingFolder = null }
                RufoxPillButton(
                    text = "Сохранить",
                    hapticsEnabled = hapticsEnabled
                ) {
                    val clean = nameInput.text.trim()
                    if (clean.isNotBlank()) {
                        if (clean != folder.name) {
                            onRenameFolder(folder.id, clean)
                        }
                        editingFolder = null
                    }
                }
            }
        ) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Название папки") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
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

    pendingDelete?.let { del ->
        val allRemovedFolders = remember(folders, del.folderIds) {
            if (del.folderIds.isEmpty()) emptySet() else BookmarkFolderLogic.collectSubtreeFolderIds(folders, del.folderIds)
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
