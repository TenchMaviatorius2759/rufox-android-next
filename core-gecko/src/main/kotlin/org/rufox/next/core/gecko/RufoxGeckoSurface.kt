package org.rufox.next.core.gecko

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.SystemClock
import android.view.MenuItem
import android.view.MotionEvent
import android.view.VelocityTracker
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
import org.mozilla.geckoview.PanZoomController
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

private const val ACTION_RUFOX_TRANSLATE = "org.rufox.next.selection.TRANSLATE"

private class RufoxEdgeAwareSelectionDelegate(
    activity: Activity,
    private val onTranslateSelection: () -> ((String) -> Unit)
) : BasicSelectionActionDelegate(activity, true) {
    override fun getAllActions(): Array<String> {
        val base = super.getAllActions()
        val copyIdx = base.indexOf(GeckoSession.SelectionActionDelegate.ACTION_COPY)
        val result = ArrayList<String>(base.size + 1)
        if (copyIdx >= 0) {
            for (i in 0..copyIdx) result.add(base[i])
            result.add(ACTION_RUFOX_TRANSLATE)
            for (i in copyIdx + 1 until base.size) result.add(base[i])
        } else {
            result.addAll(base)
            result.add(ACTION_RUFOX_TRANSLATE)
        }
        return result.toTypedArray()
    }

    override fun isActionAvailable(id: String): Boolean {
        if (id == ACTION_RUFOX_TRANSLATE) {
            val sel = mSelection ?: return false
            return sel.text.orEmpty().trim().isNotEmpty()
        }
        return super.isActionAvailable(id)
    }

    override fun prepareAction(id: String, item: MenuItem) {
        if (id == ACTION_RUFOX_TRANSLATE) {
            item.title = "Перевести"
            return
        }
        super.prepareAction(id, item)
    }

    override fun performAction(id: String, item: MenuItem): Boolean {
        if (id == ACTION_RUFOX_TRANSLATE) {
            val text = mSelection?.text.orEmpty().trim()
            clearSelection()
            if (text.isNotEmpty()) {
                onTranslateSelection().invoke(text)
            }
            return true
        }
        return super.performAction(id, item)
    }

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

class RufoxToolbarClipController {
    @Volatile
    private var attachedView: GeckoView? = null
    private var lastMaxHeight: Int = -1
    private var lastClipping: Int = Int.MIN_VALUE
    private var desiredClipping: Int = 0

    internal fun attach(view: GeckoView?) {
        attachedView = view
        lastMaxHeight = -1
        lastClipping = Int.MIN_VALUE
    }

    private fun snapClipping(clippingPx: Int, maxHeightPx: Int): Int {
        val clamped = clippingPx.coerceIn(-maxHeightPx, 0)
        return when {
            maxHeightPx > 0 && abs(maxHeightPx + clamped) in 0..2 -> -maxHeightPx
            abs(clamped) <= 1 -> 0
            else -> clamped
        }
    }

    fun updateDynamicMaxHeight(maxHeightPx: Int) {
        val view = attachedView ?: return
        val clamped = maxHeightPx.coerceAtLeast(0)
        if (lastMaxHeight != clamped) {
            lastMaxHeight = clamped
            view.setDynamicToolbarMaxHeight(clamped)
            val reapplied = snapClipping(desiredClipping, clamped)
            lastClipping = reapplied
            view.setVerticalClipping(reapplied)
        }
    }

    fun updateVerticalClipping(clippingPx: Int, maxHeightPx: Int) {
        val view = attachedView ?: return
        val clampedMax = maxHeightPx.coerceAtLeast(0)
        val snapped = snapClipping(clippingPx, clampedMax)
        desiredClipping = snapped
        if (lastMaxHeight != clampedMax) {
            lastMaxHeight = clampedMax
            lastClipping = Int.MIN_VALUE
            view.setDynamicToolbarMaxHeight(clampedMax)
        }
        if (lastClipping != snapped) {
            lastClipping = snapped
            view.setVerticalClipping(snapped)
        }
    }

    internal fun syncOnSessionAttach(view: GeckoView, maxHeightPx: Int) {
        val clampedMax = maxHeightPx.coerceAtLeast(0)
        val reapplied = snapClipping(desiredClipping, clampedMax)
        lastMaxHeight = clampedMax
        lastClipping = reapplied
        view.setDynamicToolbarMaxHeight(clampedMax)
        view.setVerticalClipping(reapplied)
    }

    internal fun reapplyCurrent(view: GeckoView, maxHeightPx: Int) {
        val clampedMax = maxHeightPx.coerceAtLeast(0)
        val reapplied = snapClipping(desiredClipping, clampedMax)
        if (lastMaxHeight != clampedMax) {
            lastMaxHeight = clampedMax
            view.setDynamicToolbarMaxHeight(clampedMax)
        }
        lastClipping = reapplied
        view.setVerticalClipping(reapplied)
    }
}

private class RufoxScrollAwareGeckoView(context: Context) : GeckoView(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var draggingVertical = false
    private var startedInEdge = false
    private var netDragY = 0f
    private var lastSignificantDeltaY = 0f
    private var inputResultResolved = false
    private var inputHandledByBrowser = false
    private var canScrollTop = false
    private var canScrollBottom = false
    private var gestureToken = 0L
    private var velocityTracker: VelocityTracker? = null

    var leftEdgePx: Float = 0f
    var rightEdgePx: Float = 0f
    var collapseEnabled: Boolean = false
    var verticalDragDeltaHandler: (Float) -> Unit = {}
    var verticalDragEndHandler: (velocityPxPerSec: Float, netDragPx: Float, lastSignificantDeltaPx: Float) -> Unit = { _, _, _ -> }

    fun releaseTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width
        RufoxEdgeGestureGuard.recordTouch(event, w, leftEdgePx, rightEdgePx)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastY = event.rawY
                draggingVertical = false
                netDragY = 0f
                lastSignificantDeltaY = 0f
                startedInEdge = w > 0 && (downX <= leftEdgePx || downX >= w - rightEdgePx)
                inputResultResolved = false
                inputHandledByBrowser = false
                canScrollTop = false
                canScrollBottom = false
                val token = ++gestureToken
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }

                if (session == null) {
                    return false
                }
                super.onTouchEventForDetailResult(event).accept(
                    { detail ->
                        if (token == gestureToken) {
                            if (detail != null) {
                                val handled = detail.handledResult()
                                val dirs = detail.scrollableDirections()
                                inputHandledByBrowser = handled == PanZoomController.INPUT_RESULT_HANDLED
                                canScrollTop = (dirs and PanZoomController.SCROLLABLE_FLAG_TOP) != 0
                                canScrollBottom = (dirs and PanZoomController.SCROLLABLE_FLAG_BOTTOM) != 0
                            }
                            inputResultResolved = true
                        }
                    },
                    {
                        if (token == gestureToken) {
                            inputResultResolved = true
                            inputHandledByBrowser = false
                        }
                    }
                )
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                val canScrollVertically = inputResultResolved && inputHandledByBrowser && (canScrollTop || canScrollBottom)
                if (collapseEnabled && !startedInEdge && event.pointerCount == 1 && canScrollVertically) {
                    val pinned = shouldPinOnScreen()
                    val totalDx = event.rawX - downX
                    val totalDy = event.rawY - downY
                    if (!draggingVertical && !pinned && abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.25f) {
                        draggingVertical = true
                        lastY = event.rawY
                    }
                    if (draggingVertical) {
                        if (pinned) {
                            draggingVertical = false
                            verticalDragEndHandler(0f, netDragY, lastSignificantDeltaY)
                        } else {
                            val deltaY = lastY - event.rawY
                            lastY = event.rawY
                            val allowCollapse = canScrollBottom || netDragY < -16f
                            val effectiveDelta = if (deltaY > 0f && !allowCollapse) 0f else deltaY
                            if (effectiveDelta != 0f) {
                                netDragY += effectiveDelta
                                if (abs(effectiveDelta) >= 2.5f) {
                                    lastSignificantDeltaY = effectiveDelta
                                }
                                verticalDragDeltaHandler(effectiveDelta)
                            }
                        }
                    } else {
                        lastY = event.rawY
                    }
                } else {
                    if (draggingVertical && (event.pointerCount > 1 || !collapseEnabled)) {
                        draggingVertical = false
                        verticalDragEndHandler(0f, netDragY, lastSignificantDeltaY)
                    }
                    lastY = event.rawY
                }
                return super.onTouchEvent(event)
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (draggingVertical) {
                    draggingVertical = false
                    verticalDragEndHandler(0f, netDragY, lastSignificantDeltaY)
                }
                return super.onTouchEvent(event)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                gestureToken++
                val tracker = velocityTracker
                var scrollVelocity = 0f
                if (tracker != null) {
                    tracker.addMovement(event)
                    tracker.computeCurrentVelocity(1000, 6000f)
                    scrollVelocity = -tracker.yVelocity
                    tracker.recycle()
                    velocityTracker = null
                }
                if (draggingVertical) {
                    draggingVertical = false
                    val finalVelocity = if (event.actionMasked == MotionEvent.ACTION_UP) scrollVelocity else 0f
                    verticalDragEndHandler(finalVelocity, netDragY, lastSignificantDeltaY)
                }
                startedInEdge = false
                inputResultResolved = false
                inputHandledByBrowser = false
                canScrollTop = false
                canScrollBottom = false
                return super.onTouchEvent(event)
            }

            else -> return super.onTouchEvent(event)
        }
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
    toolbarClipController: RufoxToolbarClipController? = null,
    onVerticalDragDelta: (Float) -> Unit = {},
    onVerticalDragEnd: (velocityPxPerSec: Float, netDragPx: Float, lastSignificantDeltaPx: Float) -> Unit = { _, _, _ -> },
    onTranslateSelection: (String) -> Unit = {},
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
    val currentOnTranslateSelection by rememberUpdatedState(onTranslateSelection)
    val hostActivity = remember(context) { context.findHostActivity() }
    val selectionDelegate = remember(hostActivity) {
        hostActivity?.let { RufoxEdgeAwareSelectionDelegate(it) { currentOnTranslateSelection } }
    }

    var lastCoverColor by remember { mutableIntStateOf(0) }
    var lastClearSession by remember { mutableStateOf<GeckoSession?>(null) }
    var lastClearColor by remember { mutableIntStateOf(0) }
    var lastSeenRevision by remember { mutableIntStateOf(sessionRevision) }
    val internalClipController = remember { RufoxToolbarClipController() }
    val clipController = toolbarClipController ?: internalClipController

    val geckoView = remember(context) {
        RufoxScrollAwareGeckoView(context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(surfaceColorArgb)
            coverUntilFirstPaint(surfaceColorArgb)
            verticalDragDeltaHandler = { delta -> currentOnDelta(delta) }
            verticalDragEndHandler = { vel, net, lastSig -> currentOnEnd(vel, net, lastSig) }
        }
    }

    DisposableEffect(geckoView, selectionDelegate, captureHandle, clipController) {
        captureHandle?.attach(geckoView)
        clipController.attach(geckoView)
        onDispose {
            geckoView.releaseTracker()
            captureHandle?.attach(null)
            clipController.attach(null)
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
            view.leftEdgePx = currentLeftEdge
            view.rightEdgePx = currentRightEdge
            view.collapseEnabled = currentCollapse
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
                    clipController.syncOnSessionAttach(view, dynamicToolbarMaxHeightPx)
                    view.post {
                        if (view.isAttachedToWindow && view.session === liveSession && liveSession.isOpen) {
                            liveSession.compositorController.setClearColor(surfaceColorArgb)
                            liveSession.setActive(true)
                            clipController.reapplyCurrent(view, dynamicToolbarMaxHeightPx)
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
            if (toolbarClipController == null) {
                clipController.updateVerticalClipping(verticalClippingPx, dynamicToolbarMaxHeightPx)
            } else {
                clipController.updateDynamicMaxHeight(dynamicToolbarMaxHeightPx)
            }
        },
        modifier = modifier.fillMaxSize()
    )
}
