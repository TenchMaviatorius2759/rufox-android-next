package org.rufox.next.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.RufoxBookmark
import kotlin.math.abs

internal sealed interface BookmarkListEntry {
    val key: String
    val id: String
    val isFolder: Boolean
    val title: String
    val position: Int
    val createdAt: Long

    data class Folder(
        val folder: BookmarkFolder,
        val subFolderCount: Int,
        val bookmarkCount: Int
    ) : BookmarkListEntry {
        override val key: String get() = "bmf_${folder.id}"
        override val id: String get() = folder.id
        override val isFolder: Boolean get() = true
        override val title: String get() = folder.name
        override val position: Int get() = folder.position
        override val createdAt: Long get() = folder.createdAt
    }

    data class Bookmark(
        val bookmark: RufoxBookmark
    ) : BookmarkListEntry {
        override val key: String get() = "bmb_${bookmark.id}"
        override val id: String get() = bookmark.id
        override val isFolder: Boolean get() = false
        override val title: String get() = bookmark.title
        override val position: Int get() = bookmark.position
        override val createdAt: Long get() = bookmark.createdAt
    }
}

internal sealed interface BookmarkDropTarget {
    data class InsertAt(val visualIndex: Int) : BookmarkDropTarget
    data class IntoFolder(val folderId: String) : BookmarkDropTarget
}

internal class BookmarkDragState(val listState: LazyListState) {
    var draggedKey by mutableStateOf<String?>(null)
        private set

    var draggedOffsetY by mutableFloatStateOf(0f)
        private set

    var pointerYInViewport by mutableFloatStateOf(Float.NaN)
        private set

    var dropTarget by mutableStateOf<BookmarkDropTarget?>(null)
        private set

    private var initialItemTop = 0f

    fun start(entryKey: String, pointerOffsetInItemY: Float, initialOffsetY: Float = 0f) {
        val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == entryKey }
        initialItemTop = itemInfo?.offset?.toFloat() ?: 0f
        draggedKey = entryKey
        draggedOffsetY = initialOffsetY
        pointerYInViewport = initialItemTop + pointerOffsetInItemY
        dropTarget = null
    }

    fun updateBy(
        deltaY: Float,
        entries: List<BookmarkListEntry>,
        canDropIntoFolder: (sourceKey: String, targetFolderId: String) -> Boolean
    ): Boolean {
        val activeKey = draggedKey ?: return false
        draggedOffsetY += deltaY
        pointerYInViewport += deltaY
        val nextTarget = computeTarget(activeKey, pointerYInViewport, entries, canDropIntoFolder)
        val changed = nextTarget != dropTarget
        dropTarget = nextTarget
        return changed
    }

    fun updateAfterScroll(
        scrolledBy: Float,
        entries: List<BookmarkListEntry>,
        canDropIntoFolder: (sourceKey: String, targetFolderId: String) -> Boolean
    ) {
        val activeKey = draggedKey ?: return
        draggedOffsetY += scrolledBy
        dropTarget = computeTarget(activeKey, pointerYInViewport, entries, canDropIntoFolder)
    }

    fun finish(): BookmarkDropTarget? {
        val result = dropTarget
        draggedKey = null
        draggedOffsetY = 0f
        pointerYInViewport = Float.NaN
        dropTarget = null
        return result
    }

    private fun computeTarget(
        activeKey: String,
        y: Float,
        entries: List<BookmarkListEntry>,
        canDropIntoFolder: (sourceKey: String, targetFolderId: String) -> Boolean
    ): BookmarkDropTarget? {
        if (entries.isEmpty() || y.isNaN()) return null
        val indexByKey = entries.withIndex().associate { (index, item) -> item.key to index }
        val fromIndex = indexByKey[activeKey] ?: return null
        val visibleEntries = listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
            val key = info.key as? String ?: return@mapNotNull null
            val entryIndex = indexByKey[key] ?: return@mapNotNull null
            Triple(info, entryIndex, entries[entryIndex])
        }
        if (visibleEntries.isEmpty()) return null

        fun nonNoOpInsert(visualIndex: Int): BookmarkDropTarget? =
            if (visualIndex == fromIndex || visualIndex == fromIndex + 1) {
                null
            } else {
                BookmarkDropTarget.InsertAt(visualIndex)
            }

        val first = visibleEntries.first()
        if (y < first.first.offset) {
            return nonNoOpInsert(first.second)
        }

        val last = visibleEntries.last()
        if (y > last.first.offset + last.first.size) {
            return nonNoOpInsert(last.second + 1)
        }

        val hovered = visibleEntries.firstOrNull { (info, _, _) ->
            y >= info.offset && y <= info.offset + info.size
        } ?: visibleEntries.minByOrNull { (info, _, _) ->
            abs(y - (info.offset + info.size / 2f))
        } ?: return null

        val (info, entryIndex, item) = hovered
        val height = info.size.coerceAtLeast(1).toFloat()
        val fraction = ((y - info.offset) / height).coerceIn(0f, 1f)

        return if (item is BookmarkListEntry.Folder && item.key != activeKey && canDropIntoFolder(activeKey, item.id)) {
            when {
                fraction < FOLDER_EDGE_ZONE -> nonNoOpInsert(entryIndex)
                fraction > 1f - FOLDER_EDGE_ZONE -> nonNoOpInsert(entryIndex + 1)
                else -> BookmarkDropTarget.IntoFolder(item.id)
            }
        } else {
            if (fraction < 0.5f) {
                nonNoOpInsert(entryIndex)
            } else {
                nonNoOpInsert(entryIndex + 1)
            }
        }
    }

    private companion object {
        const val FOLDER_EDGE_ZONE = 0.25f
    }
}

@Composable
internal fun BookmarkDragAutoScroll(
    dragState: BookmarkDragState,
    entries: List<BookmarkListEntry>,
    canDropIntoFolder: (sourceKey: String, targetFolderId: String) -> Boolean
) {
    val edgePx = with(LocalDensity.current) { AUTO_SCROLL_EDGE_DP.dp.toPx() }
    val maxSpeedPx = with(LocalDensity.current) { AUTO_SCROLL_STEP_DP.dp.toPx() }
    val currentEntries by rememberUpdatedState(entries)
    val currentCanDrop by rememberUpdatedState(canDropIntoFolder)

    LaunchedEffect(dragState.draggedKey) {
        while (dragState.draggedKey != null) {
            val y = dragState.pointerYInViewport
            val layoutInfo = dragState.listState.layoutInfo
            val start = layoutInfo.viewportStartOffset.toFloat()
            val end = layoutInfo.viewportEndOffset.toFloat()
            val scrollDelta = when {
                y.isNaN() -> 0f
                y < start + edgePx -> {
                    val factor = ((start + edgePx - y) / edgePx).coerceIn(0f, 1f)
                    -maxSpeedPx * factor
                }
                y > end - edgePx -> {
                    val factor = ((y - (end - edgePx)) / edgePx).coerceIn(0f, 1f)
                    maxSpeedPx * factor
                }
                else -> 0f
            }
            if (scrollDelta != 0f) {
                val consumed = dragState.listState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    dragState.updateAfterScroll(consumed, currentEntries, currentCanDrop)
                }
            }
            delay(16L)
        }
    }
}

@Composable
internal fun Modifier.bookmarkRowDragGestures(
    entryKey: String,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    dragState: BookmarkDragState,
    entries: () -> List<BookmarkListEntry>,
    canDropIntoFolder: (sourceKey: String, targetFolderId: String) -> Boolean,
    onTap: () -> Unit,
    onLongClick: () -> Unit,
    onReorder: (entryKey: String, toIndex: Int) -> Unit,
    onDropIntoFolder: (entryKey: String, folderId: String) -> Unit
): Modifier {
    val view = LocalView.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val currentEnabled by rememberUpdatedState(enabled)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentEntries by rememberUpdatedState(entries)
    val currentCanDrop by rememberUpdatedState(canDropIntoFolder)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnDropIntoFolder by rememberUpdatedState(onDropIntoFolder)

    return semantics {
        onClick {
            currentOnTap()
            true
        }
        onLongClick {
            currentOnLongClick()
            true
        }
    }.pointerInput(entryKey) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.isConsumed) return@awaitEachGesture
            val downPos = down.position
            var tapped = false
            var aborted = false
            var lastKnownPos = downPos

            val waitOutcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) {
                        aborted = true
                        return@withTimeoutOrNull false
                    }
                    lastKnownPos = change.position
                    if (!change.pressed) {
                        if (!change.isConsumed && (change.position - downPos).getDistance() <= touchSlop) {
                            tapped = true
                            change.consume()
                        }
                        return@withTimeoutOrNull false
                    }
                    if (change.isConsumed || (change.position - downPos).getDistance() > touchSlop) {
                        aborted = true
                        return@withTimeoutOrNull false
                    }
                }
            }

            if (tapped) {
                RufoxHaptics.tap(view, currentHaptics)
                currentOnTap()
                return@awaitEachGesture
            }
            if (aborted || waitOutcome != null) {
                return@awaitEachGesture
            }

            RufoxHaptics.longPress(view, currentHaptics)
            if (!currentEnabled) {
                currentOnLongClick()
                return@awaitEachGesture
            }

            var startedDrag = false
            var travelled = 0f
            var totalDy = 0f
            val dragThreshold = touchSlop * 0.45f
            try {
                val finished = drag(down.id) { change ->
                    val delta = change.positionChange()
                    change.consume()
                    travelled += delta.getDistance()
                    totalDy += delta.y
                    if (!startedDrag && travelled >= dragThreshold) {
                        startedDrag = true
                        dragState.start(
                            entryKey = entryKey,
                            pointerOffsetInItemY = lastKnownPos.y + totalDy,
                            initialOffsetY = totalDy
                        )
                        if (dragState.updateBy(0f, currentEntries(), currentCanDrop)) {
                            RufoxHaptics.tap(view, currentHaptics)
                        }
                    } else if (startedDrag) {
                        if (dragState.updateBy(delta.y, currentEntries(), currentCanDrop)) {
                            RufoxHaptics.tap(view, currentHaptics)
                        }
                    }
                }

                if (!startedDrag) {
                    if (finished) {
                        currentOnLongClick()
                    }
                } else {
                    val target = dragState.finish()
                    if (finished && target != null) {
                        val list = currentEntries()
                        val fromIndex = list.indexOfFirst { it.key == entryKey }
                        when (target) {
                            is BookmarkDropTarget.IntoFolder -> {
                                if (currentCanDrop(entryKey, target.folderId)) {
                                    RufoxHaptics.confirm(view, currentHaptics)
                                    currentOnDropIntoFolder(entryKey, target.folderId)
                                }
                            }
                            is BookmarkDropTarget.InsertAt -> {
                                if (fromIndex >= 0) {
                                    val adjusted = if (target.visualIndex > fromIndex) {
                                        (target.visualIndex - 1).coerceIn(0, list.lastIndex)
                                    } else {
                                        target.visualIndex.coerceIn(0, list.lastIndex)
                                    }
                                    if (adjusted != fromIndex) {
                                        RufoxHaptics.confirm(view, currentHaptics)
                                        currentOnReorder(entryKey, adjusted)
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                if (startedDrag && dragState.draggedKey == entryKey) {
                    dragState.finish()
                }
            }
        }
    }
}

@Composable
internal fun BookmarkInsertionLine(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(INSERTION_LINE_CONTAINER_HEIGHT),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(INSERTION_DOT_SIZE)
                .clip(CircleShape)
                .background(accent)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(INSERTION_BAR_HEIGHT)
                .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                .background(accent)
        )
    }
}

private const val AUTO_SCROLL_EDGE_DP = 56
private const val AUTO_SCROLL_STEP_DP = 14
private val INSERTION_LINE_CONTAINER_HEIGHT = 8.dp
private val INSERTION_DOT_SIZE = 8.dp
private val INSERTION_BAR_HEIGHT = 3.dp
