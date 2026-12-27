package org.rufox.next

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.rufox.next.core.gecko.RufoxGeckoRuntime
import org.rufox.next.core.gecko.RufoxTabController
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.ContextMenuData
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.SitePermissionsConfig
import org.rufox.next.core.storage.RufoxPreferencesRepository
import org.rufox.next.core.storage.StoredBrowserData

class MainActivity : ComponentActivity() {
    private lateinit var repository: RufoxPreferencesRepository
    private lateinit var tabController: RufoxTabController

    @Volatile
    private var currentPermissions: SitePermissionsConfig = SitePermissionsConfig()

    private var pendingExternalUrl by mutableStateOf<String?>(null)
    private var launchAction by mutableStateOf<String?>(null)
    private var pendingContextMenu by mutableStateOf<ContextMenuData?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = RufoxPreferencesRepository(applicationContext)
        val runtime = RufoxGeckoRuntime.getOrCreate(applicationContext, BrowserSettings())
        tabController = RufoxTabController(
            runtime = runtime,
            sitePermissionsProvider = { currentPermissions },
            onHistoryVisit = { url, title, contextId ->
                lifecycleScope.launch {
                    repository.addHistoryEntry(
                        RufoxHistoryItem(
                            url = url,
                            title = title,
                            visitedAt = System.currentTimeMillis(),
                            contextId = contextId
                        )
                    )
                }
            },
            onContextMenu = { data ->
                pendingContextMenu = data
            },
            onPersistSession = { session ->
                lifecycleScope.launch {
                    repository.saveSession(session)
                }
            }
        )

        handleIntent(intent)

        setContent {
            val stored by repository.data.collectAsStateWithLifecycle(initialValue = StoredBrowserData())
            val engineState by tabController.state.collectAsStateWithLifecycle()

            LaunchedEffect(stored.settings) {
                currentPermissions = stored.settings.sitePermissions
                RufoxGeckoRuntime.applyRuntimeSettings(runtime, stored.settings)
            }

            LaunchedEffect(stored.isLoaded) {
                if (stored.isLoaded) {
                    tabController.restorePersistedSession(stored.savedSession)
                }
            }

            RufoxAppRoot(
                runtime = runtime,
                stored = stored,
                engineState = engineState,
                repository = repository,
                tabController = tabController,
                pendingExternalUrl = pendingExternalUrl,
                launchAction = launchAction,
                contextMenuData = pendingContextMenu,
                onClearExternalUrl = { pendingExternalUrl = null },
                onClearLaunchAction = { launchAction = null },
                onClearContextMenu = { pendingContextMenu = null },
                onUpdateSecureScreen = { secure ->
                    if (secure) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            )
        }
    }

    override fun onStop() {
        super.onStop()
        if (::tabController.isInitialized) {
            tabController.persistNow()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        if (isFinishing && ::tabController.isInitialized) {
            tabController.releaseAll()
        }
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.dataString
                if (!uri.isNullOrBlank() && (uri.startsWith("http://") || uri.startsWith("https://"))) {
                    pendingExternalUrl = uri
                }
            }
            ACTION_NEW_TAB, ACTION_NEW_PRIVATE_TAB -> {
                launchAction = intent.action
            }
        }
    }

    companion object {
        const val ACTION_NEW_TAB: String = "org.rufox.next.ACTION_NEW_TAB"
        const val ACTION_NEW_PRIVATE_TAB: String = "org.rufox.next.ACTION_NEW_PRIVATE_TAB"
    }
}
