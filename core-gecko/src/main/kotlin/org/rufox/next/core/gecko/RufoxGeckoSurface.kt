package org.rufox.next.core.gecko

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

@Composable
fun RufoxGeckoSurface(
    session: GeckoSession?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val geckoView = remember(context) {
        GeckoView(context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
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
            if (view.session !== session) {
                if (view.session != null) {
                    view.releaseSession()
                }
                if (session != null) {
                    view.setSession(session)
                }
            }
        },
        modifier = modifier.fillMaxSize()
    )
}
