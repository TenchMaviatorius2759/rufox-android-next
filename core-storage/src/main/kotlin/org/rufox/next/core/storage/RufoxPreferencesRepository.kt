package org.rufox.next.core.storage

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.PersistedSessionState
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxHistoryItem

private val Context.rufoxDataStore by preferencesDataStore(name = "rufox_next_store")

data class StoredBrowserData(
    val settings: BrowserSettings = BrowserSettings(),
    val containers: List<RufoxContainer> = RufoxDefaults.containers,
    val homeFolders: List<HomeFolder> = RufoxDefaults.homeFolders,
    val homeShortcuts: List<HomeShortcut> = RufoxDefaults.homeShortcuts,
    val bookmarks: List<RufoxBookmark> = emptyList(),
    val history: List<RufoxHistoryItem> = emptyList(),
    val savedSession: PersistedSessionState = PersistedSessionState(),
    val isLoaded: Boolean = false
)

class RufoxPreferencesRepository(private val context: Context) {
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val keySettings = stringPreferencesKey("settings_json")
    private val keyContainers = stringPreferencesKey("containers_json")
    private val keyFolders = stringPreferencesKey("home_folders_json")
    private val keyShortcuts = stringPreferencesKey("home_shortcuts_json")
    private val keyBookmarks = stringPreferencesKey("bookmarks_json")
    private val keyHistory = stringPreferencesKey("history_json")
    private val keySession = stringPreferencesKey("session_json")

    val data: Flow<StoredBrowserData> = context.rufoxDataStore.data.map { prefs ->
        StoredBrowserData(
            settings = decodeOrDefault<BrowserSettings>(prefs, keySettings, BrowserSettings()),
            containers = decodeOrDefault<List<RufoxContainer>>(prefs, keyContainers, RufoxDefaults.containers),
            homeFolders = decodeOrDefault<List<HomeFolder>>(prefs, keyFolders, RufoxDefaults.homeFolders),
            homeShortcuts = decodeOrDefault<List<HomeShortcut>>(prefs, keyShortcuts, RufoxDefaults.homeShortcuts),
            bookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList()),
            history = decodeOrDefault<List<RufoxHistoryItem>>(prefs, keyHistory, emptyList()),
            savedSession = decodeOrDefault<PersistedSessionState>(prefs, keySession, PersistedSessionState()),
            isLoaded = true
        )
    }

    suspend fun saveSession(session: PersistedSessionState) {
        val publicTabs = session.tabs.filterNot { it.isPrivate }.map {
            it.copy(isLoading = false, progress = 0, canGoBack = false, canGoForward = false)
        }
        val publicGroups = session.groups.filterNot { it.isPrivate }
        val activeId = session.activeTabId?.takeIf { id -> publicTabs.any { it.id == id } }
        val safe = PersistedSessionState(
            tabs = publicTabs,
            groups = publicGroups,
            activeTabId = activeId
        )
        context.rufoxDataStore.edit { prefs ->
            prefs[keySession] = json.encodeToString(safe)
        }
    }

    suspend fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<BrowserSettings>(prefs, keySettings, BrowserSettings())
            prefs[keySettings] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateContainers(transform: (List<RufoxContainer>) -> List<RufoxContainer>) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxContainer>>(prefs, keyContainers, RufoxDefaults.containers)
            prefs[keyContainers] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateHome(
        transformFolders: (List<HomeFolder>) -> List<HomeFolder>,
        transformShortcuts: (List<HomeShortcut>) -> List<HomeShortcut>
    ) {
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<HomeFolder>>(prefs, keyFolders, RufoxDefaults.homeFolders)
            val curShortcuts = decodeOrDefault<List<HomeShortcut>>(prefs, keyShortcuts, RufoxDefaults.homeShortcuts)
            prefs[keyFolders] = json.encodeToString(transformFolders(curFolders))
            prefs[keyShortcuts] = json.encodeToString(transformShortcuts(curShortcuts))
        }
    }

    suspend fun updateBookmarks(transform: (List<RufoxBookmark>) -> List<RufoxBookmark>) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            prefs[keyBookmarks] = json.encodeToString(transform(current))
        }
    }

    suspend fun addHistoryEntry(item: RufoxHistoryItem) {
        if (item.url.isBlank() || item.url.startsWith("about:")) return
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxHistoryItem>>(prefs, keyHistory, emptyList())
            val filtered = current.filterNot { it.url == item.url && it.contextId == item.contextId }
            val updated = (listOf(item) + filtered).take(500)
            prefs[keyHistory] = json.encodeToString(updated)
        }
    }

    suspend fun clearHistorySince(cutoffMillis: Long) {
        context.rufoxDataStore.edit { prefs ->
            if (cutoffMillis <= 0L) {
                prefs[keyHistory] = json.encodeToString(emptyList<RufoxHistoryItem>())
            } else {
                val current = decodeOrDefault<List<RufoxHistoryItem>>(prefs, keyHistory, emptyList())
                val remaining = current.filter { it.visitedAt < cutoffMillis }
                prefs[keyHistory] = json.encodeToString(remaining)
            }
        }
    }

    suspend fun applyBackupImport(payload: RufoxBackupPayload) {
        context.rufoxDataStore.edit { prefs ->
            payload.settings?.let { prefs[keySettings] = json.encodeToString(it) }
            if (payload.containers.isNotEmpty()) {
                prefs[keyContainers] = json.encodeToString(payload.containers)
            }
            val existingFolders = decodeOrDefault<List<HomeFolder>>(prefs, keyFolders, RufoxDefaults.homeFolders)
            val folderNames = existingFolders.map { it.name.lowercase() }.toMutableSet()
            val mergedFolders = existingFolders + payload.homeFolders.filter { folderNames.add(it.name.lowercase()) }
            prefs[keyFolders] = json.encodeToString(mergedFolders)

            val existingShortcuts = decodeOrDefault<List<HomeShortcut>>(prefs, keyShortcuts, RufoxDefaults.homeShortcuts)
            val shortcutUrls = existingShortcuts.map { it.url }.toMutableSet()
            val mergedShortcuts = existingShortcuts + payload.homeShortcuts.filter { shortcutUrls.add(it.url) }
            prefs[keyShortcuts] = json.encodeToString(mergedShortcuts)

            val existingBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            val bookmarkUrls = existingBookmarks.map { it.url }.toMutableSet()
            val mergedBookmarks = existingBookmarks + payload.bookmarks.filter { bookmarkUrls.add(it.url) }
            prefs[keyBookmarks] = json.encodeToString(mergedBookmarks)
        }
    }

    private inline fun <reified T> decodeOrDefault(
        prefs: Preferences,
        key: Preferences.Key<String>,
        fallback: T
    ): T {
        val raw = prefs[key] ?: return fallback
        return runCatching { json.decodeFromString<T>(raw) }.getOrDefault(fallback)
    }
}
