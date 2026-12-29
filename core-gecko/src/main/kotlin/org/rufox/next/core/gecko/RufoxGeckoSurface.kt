package org.rufox.next.core.gecko

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.BasicSelectionActionDelegate
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import kotlin.math.abs

object RufoxEdgeGestureGuard {
    @Volatile
    private var lastEdgeTouchMs: Long = 0L

    @Volatile
    private var lastCancelMs: Long = 0L

    @Volatile
    private var backGestureActive: Boolean = false

    @Volatile
    private var lastBackGestureEndMs: Long = 0L

    @Volatile
    private var edgeDownActive: Boolean = false

    @Volatile
    private var lastViewWidthPx: Int = 0

    @Volatile
    private var lastLeftEdgePx: Float = 0f

    @Volatile
    private var lastRightEdgePx: Float = 0f

    fun recordTouch(
        event: MotionEvent,
        viewWidthPx: Int,
        leftEdgePx: Float,
        rightEdgePx: Float
    ) {
        if (viewWidthPx > 0) {
            lastViewWidthPx = viewWidthPx
            lastLeftEdgePx = leftEdgePx
            lastRightEdgePx = rightEdgePx
        }
        val now = SystemClock.uptimeMillis()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.rawX
                val inEdge = viewWidthPx > 0 && (x <= leftEdgePx || x >= viewWidthPx - rightEdgePx)
                edgeDownActive = inEdge
                if (inEdge) {
                    lastEdgeTouchMs = now
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                lastCancelMs = now
                if (edgeDownActive) {
                    lastEdgeTouchMs = now
                }
                edgeDownActive = false
            }
            MotionEvent.ACTION_UP -> {
                if (edgeDownActive) {
                    lastEdgeTouchMs = now
                }
                edgeDownActive = false
            }
        }
    }

    fun markBackGestureActive(active: Boolean) {
        val now = SystemClock.uptimeMillis()
        backGestureActive = active
        lastCancelMs = now
        if (!active) {
            lastBackGestureEndMs = now
        }
    }

    fun recordBackGestureEvent() {
        val now = SystemClock.uptimeMillis()
        backGestureActive = true
        lastCancelMs = now
        lastEdgeTouchMs = now
    }

    fun shouldBlockTouchNow(): Boolean {
        if (backGestureActive) return true
        return SystemClock.uptimeMillis() - lastBackGestureEndMs < 220L
    }

    fun shouldSuppressContextMenu(screenX: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        if (edgeDownActive || backGestureActive) return true
        if (now - lastEdgeTouchMs < 950L) return true
        if (now - lastCancelMs < 950L) return true
        if (now - lastBackGestureEndMs < 950L) return true
        val width = lastViewWidthPx
        if (width > 0 && screenX > 0) {
            if (screenX <= lastLeftEdgePx || screenX >= width - lastRightEdgePx) {
                return true
            }
        }
        return false
    }

    fun shouldSuppressSelection(screenRect: RectF?): Boolean {
        val now = SystemClock.uptimeMillis()
        if (edgeDownActive || backGestureActive) return true
        if (now - lastEdgeTouchMs < 950L) return true
        if (now - lastCancelMs < 950L) return true
        if (now - lastBackGestureEndMs < 1100L) return true
        val width = lastViewWidthPx
        if (width > 0 && screenRect != null) {
            val cx = screenRect.centerX()
            if (cx <= lastLeftEdgePx * 0.75f || cx >= width - lastRightEdgePx * 0.75f) {
                if (now - lastEdgeTouchMs < 1500L) return true
            }
        }
        return false
    }
}

private class RufoxEdgeAwareSelectionDelegate(
    activity: Activity
) : BasicSelectionActionDelegate(activity, true) {
    override fun onShowActionRequest(
        session: GeckoSession,
        selection: GeckoSession.SelectionActionDelegate.Selection
    ) {
        if (RufoxEdgeGestureGuard.shouldSuppressSelection(selection.screenRect)) {
            when {
                selection.isActionAvailable(GeckoSession.SelectionActionDelegate.ACTION_UNSELECT) -> {
                    selection.unselect()
                }
                selection.isActionAvailable(GeckoSession.SelectionActionDelegate.ACTION_COLLAPSE_TO_END) -> {
                    selection.collapseToEnd()
                }
                selection.isActionAvailable(GeckoSession.SelectionActionDelegate.ACTION_HIDE) -> {
                    selection.hide()
                }
            }
            return
        }
        super.onShowActionRequest(session, selection)
    }
}

private tailrec fun Context.findHostActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findHostActivity()
        else -> null
    }
}

class RufoxGeckoCaptureHandle {
    @Volatile
    private var attachedView: GeckoView? = null

    internal fun attach(view: GeckoView?) {
        attachedView = view
    }

    fun capturePixels(onResult: (Bitmap?) -> Unit) {
        val view = attachedView
        if (view == null || !view.isAttachedToWindow || view.session == null) {
            onResult(null)
            return
        }
        runCatching {
            view.capturePixels().accept(
                { raw ->
                    if (raw == null || raw.isRecycled) {
                        onResult(null)
                    } else if (raw.config == Bitmap.Config.HARDWARE) {
                        onResult(raw.copy(Bitmap.Config.ARGB_8888, false) ?: raw)
                    } else {
                        onResult(raw)
                    }
                },
                { onResult(null) }
            )
        }.onFailure { onResult(null) }
    }
}

@Composable
fun RufoxGeckoSurface(
    session: GeckoSession?,
    sessionRevision: Int = 0,
    surfaceColorArgb: Int = 0xFF15141A.toInt(),
    dynamicToolbarMaxHeightPx: Int = 0,
    verticalClippingPx: Int = 0,
    collapseOnScroll: Boolean = false,
    captureHandle: RufoxGeckoCaptureHandle? = null,
    onVerticalDragDelta: (Float) -> Unit = {},
    onVerticalDragEnd: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val minEdgePx = with(density) { 32.dp.toPx() }
    val gestureLeftPx = WindowInsets.systemGestures.getLeft(density, layoutDirection).toFloat().coerceAtLeast(minEdgePx)
    val gestureRightPx = WindowInsets.systemGestures.getRight(density, layoutDirection).toFloat().coerceAtLeast(minEdgePx)

    val currentLeftEdge by rememberUpdatedState(gestureLeftPx)
    val currentRightEdge by rememberUpdatedState(gestureRightPx)
    val currentCollapse by rememberUpdatedState(collapseOnScroll)
    val currentOnDelta by rememberUpdatedState(onVerticalDragDelta)
    val currentOnEnd by rememberUpdatedState(onVerticalDragEnd)
    val hostActivity = remember(context) { context.findHostActivity() }
    val selectionDelegate = remember(hostActivity) {
        hostActivity?.let { RufoxEdgeAwareSelectionDelegate(it) }
    }

    var lastMaxToolbarHeight by remember { mutableIntStateOf(-1) }
    var lastVerticalClipping by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var lastCoverColor by remember { mutableIntStateOf(0) }
    var lastClearSession by remember { mutableStateOf<GeckoSession?>(null) }
    var lastClearColor by remember { mutableIntStateOf(0) }
    var lastSeenRevision by remember { mutableIntStateOf(sessionRevision) }

    val geckoView = remember(context) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        var downX = 0f
        var downY = 0f
        var lastY = 0f
        var lastDeltaY = 0f
        var draggingVertical = false
        var startedInEdge = false

        GeckoView(context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(surfaceColorArgb)
            coverUntilFirstPaint(surfaceColorArgb)
            setOnTouchListener { v, event ->
                val w = v.width
                val leftEdge = currentLeftEdge
                val rightEdge = currentRightEdge
                RufoxEdgeGestureGuard.recordTouch(event, w, leftEdge, rightEdge)

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        lastY = event.rawY
                        lastDeltaY = 0f
                        draggingVertical = false
                        startedInEdge = w > 0 && (downX <= leftEdge || downX >= w - rightEdge)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (currentCollapse && !startedInEdge && event.pointerCount == 1) {
                            val totalDx = event.rawX - downX
                            val totalDy = event.rawY - downY
                            if (!draggingVertical && abs(totalDy) > touchSlop * 1.35f && abs(totalDy) > abs(totalDx) * 1.4f) {
                                draggingVertical = true
                                lastY = event.rawY
                            }
                            if (draggingVertical) {
                                val deltaY = lastY - event.rawY
                                if (abs(deltaY) > 1.0f) {
                                    lastDeltaY = deltaY
                                    currentOnDelta(deltaY)
                                }
                            }
                            lastY = event.rawY
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (draggingVertical) {
                            draggingVertical = false
                            currentOnEnd(lastDeltaY)
                        }
                        lastDeltaY = 0f
                        startedInEdge = false
                    }
                }
                false
            }
        }
    }

    DisposableEffect(geckoView, selectionDelegate, captureHandle) {
        captureHandle?.attach(geckoView)
        onDispose {
            captureHandle?.attach(null)
            val current = geckoView.session
            if (current != null && selectionDelegate != null && current.selectionActionDelegate === selectionDelegate) {
                current.selectionActionDelegate = null
            }
            geckoView.releaseSession()
        }
    }

    AndroidView(
        factory = { geckoView },
        update = { view ->
            val currentRevision = sessionRevision
            val revisionChanged = lastSeenRevision != currentRevision
            lastSeenRevision = currentRevision
            if (lastCoverColor != surfaceColorArgb) {
                lastCoverColor = surfaceColorArgb
                view.setBackgroundColor(surfaceColorArgb)
            }
            val liveSession = session?.takeIf { it.isOpen }
            if (view.session !== liveSession) {
                val previous = view.session
                if (previous != null) {
                    if (selectionDelegate != null && previous.selectionActionDelegate === selectionDelegate) {
                        previous.selectionActionDelegate = null
                    }
                    view.releaseSession()
                }
                if (liveSession != null) {
                    if (selectionDelegate != null && liveSession.selectionActionDelegate !== selectionDelegate) {
                        liveSession.selectionActionDelegate = selectionDelegate
                    }
                    liveSession.compositorController.setClearColor(surfaceColorArgb)
                    lastClearSession = liveSession
                    lastClearColor = surfaceColorArgb
                    view.coverUntilFirstPaint(surfaceColorArgb)
                    view.setSession(liveSession)
                    liveSession.setActive(true)
                    lastMaxToolbarHeight = dynamicToolbarMaxHeightPx
                    lastVerticalClipping = 0
                    view.setDynamicToolbarMaxHeight(dynamicToolbarMaxHeightPx)
                    view.setVerticalClipping(0)
                    view.post {
                        if (view.isAttachedToWindow && view.session === liveSession && liveSession.isOpen) {
                            liveSession.compositorController.setClearColor(surfaceColorArgb)
                            liveSession.setActive(true)
                            view.setDynamicToolbarMaxHeight(lastMaxToolbarHeight)
                            view.setVerticalClipping(lastVerticalClipping)
                            view.invalidate()
                        }
                    }
                    return@AndroidView
                }
            } else if (liveSession != null) {
                if (selectionDelegate != null && liveSession.selectionActionDelegate !== selectionDelegate) {
                    liveSession.selectionActionDelegate = selectionDelegate
                }
                if (lastClearSession !== liveSession || lastClearColor != surfaceColorArgb) {
                    liveSession.compositorController.setClearColor(surfaceColorArgb)
                    lastClearSession = liveSession
                    lastClearColor = surfaceColorArgb
                }
                if (revisionChanged) {
                    liveSession.setActive(true)
                    view.requestNewSurface()
                }
            }
            if (lastMaxToolbarHeight != dynamicToolbarMaxHeightPx) {
                lastMaxToolbarHeight = dynamicToolbarMaxHeightPx
                view.setDynamicToolbarMaxHeight(dynamicToolbarMaxHeightPx)
                lastVerticalClipping = Int.MIN_VALUE
            }
            val snappedClip = if (
                dynamicToolbarMaxHeightPx > 0 &&
                abs(dynamicToolbarMaxHeightPx + verticalClippingPx) in 0..2
            ) {
                -dynamicToolbarMaxHeightPx
            } else {
                verticalClippingPx
            }
            if (lastVerticalClipping != snappedClip) {
                lastVerticalClipping = snappedClip
                view.setVerticalClipping(snappedClip)
            }
        },
        modifier = modifier.fillMaxSize()
    )
}
