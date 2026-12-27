package org.rufox.next.core.gecko

import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import kotlin.math.abs

@Composable
fun RufoxGeckoSurface(
    session: GeckoSession?,
    surfaceColorArgb: Int = 0xFF15141A.toInt(),
    dynamicToolbarMaxHeightPx: Int = 0,
    verticalClippingPx: Int = 0,
    collapseOnScroll: Boolean = false,
    onVerticalDragDelta: (Float) -> Unit = {},
    onVerticalDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentCollapse by rememberUpdatedState(collapseOnScroll)
    val currentOnDelta by rememberUpdatedState(onVerticalDragDelta)
    val currentOnEnd by rememberUpdatedState(onVerticalDragEnd)
    var lastMaxToolbarHeight by remember { mutableIntStateOf(-1) }
    var lastCoverColor by remember { mutableIntStateOf(0) }

    val geckoView = remember(context) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        var downX = 0f
        var downY = 0f
        var lastY = 0f
        var draggingVertical = false

        GeckoView(context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(surfaceColorArgb)
            coverUntilFirstPaint(surfaceColorArgb)
            setOnTouchListener { _, event ->
                if (!currentCollapse) {
                    draggingVertical = false
                    return@setOnTouchListener false
                }
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        lastY = event.rawY
                        draggingVertical = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (event.pointerCount == 1) {
                            val totalDx = event.rawX - downX
                            val totalDy = event.rawY - downY
                            if (!draggingVertical && abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.2f) {
                                draggingVertical = true
                            }
                            if (draggingVertical) {
                                val deltaY = lastY - event.rawY
                                if (abs(deltaY) > 0.5f) {
                                    currentOnDelta(deltaY)
                                }
                            }
                            lastY = event.rawY
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (draggingVertical) {
                            draggingVertical = false
                            currentOnEnd()
                        }
                    }
                }
                false
            }
        }
    }

    DisposableEffect(geckoView) {
        onDispose {
            geckoView.releaseSession()
        }
    }

    AndroidView(
        factory = { geckoView },
        update = { view ->
            if (lastCoverColor != surfaceColorArgb) {
                lastCoverColor = surfaceColorArgb
                view.setBackgroundColor(surfaceColorArgb)
                view.coverUntilFirstPaint(surfaceColorArgb)
            }
            if (view.session !== session) {
                if (view.session != null) {
                    view.releaseSession()
                }
                if (session != null) {
                    session.compositorController.setClearColor(surfaceColorArgb)
                    view.coverUntilFirstPaint(surfaceColorArgb)
                    view.setSession(session)
                    lastMaxToolbarHeight = -1
                }
            } else if (session != null) {
                session.compositorController.setClearColor(surfaceColorArgb)
            }
            if (lastMaxToolbarHeight != dynamicToolbarMaxHeightPx) {
                lastMaxToolbarHeight = dynamicToolbarMaxHeightPx
                view.setDynamicToolbarMaxHeight(dynamicToolbarMaxHeightPx)
            }
            view.setVerticalClipping(verticalClippingPx)
        },
        modifier = modifier.fillMaxSize()
    )
}
