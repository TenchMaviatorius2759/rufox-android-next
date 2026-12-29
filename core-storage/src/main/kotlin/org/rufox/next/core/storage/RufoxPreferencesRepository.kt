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
import org.rufox.next.core.model.BackupExportSelection
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.BookmarkSortOrder
import org.rufox.next.core.model.BrowserSettings
import org.rufox.next.core.model.DnsMode
import org.rufox.next.core.model.DownloadStatus
import org.rufox.next.core.model.ExtensionMetaRecord
import org.rufox.next.core.model.HomeFolder
import org.rufox.next.core.model.HomeShortcut
import org.rufox.next.core.model.PersistedSessionState
import org.rufox.next.core.model.RufoxBackupPayload
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxContainer
import org.rufox.next.core.model.RufoxContainerSpec
import org.rufox.next.core.model.RufoxDefaults
import org.rufox.next.core.model.RufoxDownloadItem
import org.rufox.next.core.model.RufoxHistoryItem
import org.rufox.next.core.model.TrackingProtectionLevel
import java.util.UUID

private val Context.rufoxDataStore by preferencesDataStore(name = "rufox_next_store")

data class StoredBrowserData(
    val settings: BrowserSettings = BrowserSettings(),
    val containers: List<RufoxContainer> = RufoxDefaults.containers,
    val homeFolders: List<HomeFolder> = RufoxDefaults.homeFolders,
    val homeShortcuts: List<HomeShortcut> = RufoxDefaults.homeShortcuts,
    val bookmarkFolders: List<BookmarkFolder> = emptyList(),
    val bookmarks: List<RufoxBookmark> = emptyList(),
    val history: List<RufoxHistoryItem> = emptyList(),
    val downloads: List<RufoxDownloadItem> = emptyList(),
    val extensionMeta: List<ExtensionMetaRecord> = emptyList(),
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
    private val keyBookmarkFolders = stringPreferencesKey("bookmark_folders_json")
    private val keyBookmarks = stringPreferencesKey("bookmarks_json")
    private val keyHistory = stringPreferencesKey("history_json")
    private val keyDownloads = stringPreferencesKey("downloads_json")
    private val keyExtensionMeta = stringPreferencesKey("extension_meta_json")
    private val keySession = stringPreferencesKey("session_json")

    val data: Flow<StoredBrowserData> = context.rufoxDataStore.data.map { prefs ->
        val rawSettings = decodeSettingsOrDefault(prefs)
        val migrated = migrateSettings(rawSettings)
        StoredBrowserData(
            settings = migrated,
            containers = decodeOrDefault<List<RufoxContainer>>(prefs, keyContainers, RufoxDefaults.containers),
            homeFolders = decodeOrDefault<List<HomeFolder>>(prefs, keyFolders, RufoxDefaults.homeFolders),
            homeShortcuts = decodeOrDefault<List<HomeShortcut>>(prefs, keyShortcuts, RufoxDefaults.homeShortcuts),
            bookmarkFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList()),
            bookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList()),
            history = decodeOrDefault<List<RufoxHistoryItem>>(prefs, keyHistory, emptyList()),
            downloads = decodeOrDefault<List<RufoxDownloadItem>>(prefs, keyDownloads, emptyList()),
            extensionMeta = decodeOrDefault<List<ExtensionMetaRecord>>(prefs, keyExtensionMeta, emptyList()),
            savedSession = decodeOrDefault<PersistedSessionState>(prefs, keySession, PersistedSessionState()),
            isLoaded = true
        )
    }

    suspend fun ensureSchemaMigrated() {
        context.rufoxDataStore.edit { prefs ->
            val raw = prefs[keySettings] ?: return@edit
            val sanitized = sanitizeLegacySettingsJson(raw)
            val decoded = runCatching { json.decodeFromString<BrowserSettings>(sanitized) }.getOrNull() ?: return@edit
            if (decoded.settingsSchemaVersion < 6 || sanitized != raw) {
                prefs[keySettings] = json.encodeToString(migrateSettings(decoded))
            }
        }
    }

    private fun sanitizeLegacySettingsJson(raw: String): String {
        return raw.replace("\"LOCAL_GECKO\"", "\"GOOGLE\"")
    }

    private fun decodeSettingsOrDefault(prefs: Preferences): BrowserSettings {
        val raw = prefs[keySettings] ?: return BrowserSettings()
        val sanitized = sanitizeLegacySettingsJson(raw)
        return runCatching { json.decodeFromString<BrowserSettings>(sanitized) }.getOrDefault(BrowserSettings())
    }

    private fun migrateSettings(settings: BrowserSettings): BrowserSettings {
        if (settings.settingsSchemaVersion >= 6) return settings
        var current = settings
        if (current.settingsSchemaVersion < 2) {
            val fixedDns = if (current.dns.mode == DnsMode.AUTO) {
                current.dns.copy(mode = DnsMode.OFF)
            } else {
                current.dns
            }
            val fixedTracking = if (current.trackingLevel == TrackingProtectionLevel.STRICT) {
                TrackingProtectionLevel.STANDARD
            } else {
                current.trackingLevel
            }
            current = current.copy(
                dns = fixedDns,
                trackingLevel = fixedTracking
            )
        }
        if (current.settingsSchemaVersion < 6) {
            val perplexity = RufoxDefaults.searchEngines.firstOrNull { it.id == "perplexity" }
            if (perplexity != null && current.search.engines.none { it.id == perplexity.id }) {
                current = current.copy(
                    search = current.search.copy(engines = current.search.engines + perplexity)
                )
            }
        }
        return current.copy(settingsSchemaVersion = 6)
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
            val current = migrateSettings(decodeSettingsOrDefault(prefs))
            prefs[keySettings] = json.encodeToString(transform(current).copy(settingsSchemaVersion = 6))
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

    suspend fun updateHomeAtomic(
        transform: (List<HomeFolder>, List<HomeShortcut>) -> Pair<List<HomeFolder>, List<HomeShortcut>>
    ) {
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<HomeFolder>>(prefs, keyFolders, RufoxDefaults.homeFolders)
            val curShortcuts = decodeOrDefault<List<HomeShortcut>>(prefs, keyShortcuts, RufoxDefaults.homeShortcuts)
            val (nextFolders, nextShortcuts) = transform(curFolders, curShortcuts)
            prefs[keyFolders] = json.encodeToString(nextFolders)
            prefs[keyShortcuts] = json.encodeToString(nextShortcuts)
        }
    }

    suspend fun updateHomeWithOrder(
        transform: (List<HomeFolder>, List<HomeShortcut>, List<String>) -> Triple<List<HomeFolder>, List<HomeShortcut>, List<String>>
    ) {
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<HomeFolder>>(prefs, keyFolders, RufoxDefaults.homeFolders)
            val curShortcuts = decodeOrDefault<List<HomeShortcut>>(prefs, keyShortcuts, RufoxDefaults.homeShortcuts)
            val curSettings = migrateSettings(decodeOrDefault<BrowserSettings>(prefs, keySettings, BrowserSettings()))
            val (nextFolders, nextShortcuts, nextOrder) = transform(curFolders, curShortcuts, curSettings.homeTileOrder)
            prefs[keyFolders] = json.encodeToString(nextFolders)
            prefs[keyShortcuts] = json.encodeToString(nextShortcuts)
            prefs[keySettings] = json.encodeToString(
                curSettings.copy(homeTileOrder = nextOrder, settingsSchemaVersion = 6)
            )
        }
    }

    suspend fun updateBookmarks(transform: (List<RufoxBookmark>) -> List<RufoxBookmark>) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            prefs[keyBookmarks] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateBookmarksAndFolders(
        transformFolders: (List<BookmarkFolder>) -> List<BookmarkFolder>,
        transformBookmarks: (List<RufoxBookmark>) -> List<RufoxBookmark>
    ) {
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
            val curBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            prefs[keyBookmarkFolders] = json.encodeToString(transformFolders(curFolders))
            prefs[keyBookmarks] = json.encodeToString(transformBookmarks(curBookmarks))
        }
    }

    suspend fun addBookmarkEntry(title: String, url: String, folderId: String?) {
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
            val curBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            val nextPos = nextChildPosition(curFolders, curBookmarks, folderId)
            val entry = RufoxBookmark(
                id = UUID.randomUUID().toString(),
                title = title,
                url = url,
                folderId = folderId,
                position = nextPos,
                createdAt = System.currentTimeMillis()
            )
            prefs[keyBookmarks] = json.encodeToString(curBookmarks + entry)
        }
    }

    suspend fun addBookmarkFolderEntry(name: String, parentId: String?) {
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
            val curBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            val nextPos = nextChildPosition(curFolders, curBookmarks, parentId)
            val entry = BookmarkFolder(
                id = UUID.randomUUID().toString(),
                name = name,
                parentId = parentId,
                position = nextPos,
                createdAt = System.currentTimeMillis()
            )
            prefs[keyBookmarkFolders] = json.encodeToString(curFolders + entry)
        }
    }

    suspend fun commitBookmarkOrder(
        parentFolderId: String?,
        orderedEntries: List<Pair<Boolean, String>>
    ) {
        if (orderedEntries.isEmpty()) return
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
            val curBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())

            val folderPos = mutableMapOf<String, Int>()
            val bookmarkPos = mutableMapOf<String, Int>()
            orderedEntries.forEachIndexed { idx, (isFolder, id) ->
                if (isFolder) {
                    folderPos[id] = idx
                } else {
                    bookmarkPos[id] = idx
                }
            }

            val nextFolders = curFolders.map { f ->
                val newPos = folderPos[f.id]
                if (newPos != null) f.copy(parentId = parentFolderId, position = newPos) else f
            }
            val nextBookmarks = curBookmarks.map { b ->
                val newPos = bookmarkPos[b.id]
                if (newPos != null) b.copy(folderId = parentFolderId, position = newPos) else b
            }

            prefs[keyBookmarkFolders] = json.encodeToString(nextFolders)
            prefs[keyBookmarks] = json.encodeToString(nextBookmarks)

            val curSettings = migrateSettings(decodeOrDefault<BrowserSettings>(prefs, keySettings, BrowserSettings()))
            if (curSettings.bookmarkSortOrder != BookmarkSortOrder.POSITIONAL) {
                prefs[keySettings] = json.encodeToString(
                    curSettings.copy(bookmarkSortOrder = BookmarkSortOrder.POSITIONAL)
                )
            }
        }
    }

    suspend fun moveBookmarkEntries(
        folderIds: Set<String>,
        bookmarkIds: Set<String>,
        targetFolderId: String?
    ) {
        if (folderIds.isEmpty() && bookmarkIds.isEmpty()) return
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
            val curBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            val byId = curFolders.associateBy { it.id }

            fun isDescendantOrSame(candidate: String?, ancestor: String): Boolean {
                var cur = candidate
                var guard = 0
                while (cur != null && guard < 64) {
                    if (cur == ancestor) return true
                    cur = byId[cur]?.parentId
                    guard += 1
                }
                return false
            }

            val validMoveFolders = folderIds.filterNot { fid ->
                isDescendantOrSame(targetFolderId, fid)
            }.toSet()

            var nextPos = nextChildPosition(
                curFolders.filterNot { it.id in validMoveFolders },
                curBookmarks.filterNot { it.id in bookmarkIds },
                targetFolderId
            )

            val nextFolders = curFolders.map { f ->
                if (f.id in validMoveFolders && f.parentId != targetFolderId) {
                    f.copy(parentId = targetFolderId, position = nextPos++)
                } else {
                    f
                }
            }
            val nextBookmarks = curBookmarks.map { b ->
                if (b.id in bookmarkIds && b.folderId != targetFolderId) {
                    b.copy(folderId = targetFolderId, position = nextPos++)
                } else {
                    b
                }
            }
            prefs[keyBookmarkFolders] = json.encodeToString(nextFolders)
            prefs[keyBookmarks] = json.encodeToString(nextBookmarks)
        }
    }

    suspend fun deleteBookmarkEntries(
        folderIds: Set<String>,
        bookmarkIds: Set<String>
    ) {
        if (folderIds.isEmpty() && bookmarkIds.isEmpty()) return
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
            val curBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())

            val removedFolders = folderIds.toMutableSet()
            val queue = ArrayDeque<String>()
            folderIds.forEach { queue.addLast(it) }
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                curFolders.forEach { child ->
                    if (child.parentId == cur && removedFolders.add(child.id)) {
                        queue.addLast(child.id)
                    }
                }
            }

            val nextFolders = curFolders.filterNot { it.id in removedFolders }
            val nextBookmarks = curBookmarks.filterNot {
                it.id in bookmarkIds || (it.folderId != null && it.folderId in removedFolders)
            }
            prefs[keyBookmarkFolders] = json.encodeToString(nextFolders)
            prefs[keyBookmarks] = json.encodeToString(nextBookmarks)
        }
    }

    private fun nextChildPosition(
        folders: List<BookmarkFolder>,
        bookmarks: List<RufoxBookmark>,
        parentId: String?
    ): Int {
        val validIds = folders.map { it.id }.toSet()
        fun matches(pid: String?): Boolean {
            return if (parentId == null) pid == null || pid !in validIds else pid == parentId
        }
        val maxF = folders.filter { matches(it.parentId) }.maxOfOrNull { it.position } ?: -1
        val maxB = bookmarks.filter { matches(it.folderId) }.maxOfOrNull { it.position } ?: -1
        val count = folders.count { matches(it.parentId) } + bookmarks.count { matches(it.folderId) }
        return maxOf(maxOf(maxF, maxB) + 1, count)
    }

    suspend fun mergeImportedBookmarks(
        importedFolders: List<BookmarkFolder>,
        importedBookmarks: List<RufoxBookmark>
    ): Pair<Int, Int> {
        var addedFolders = 0
        var addedBookmarks = 0
        context.rufoxDataStore.edit { prefs ->
            val curFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
            val curBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
            val merged = RufoxBookmarkHtmlCodec.mergeImportedTree(
                existingFolders = curFolders,
                existingBookmarks = curBookmarks,
                importedFolders = importedFolders,
                importedBookmarks = importedBookmarks
            )
            addedFolders = merged.addedFolders
            addedBookmarks = merged.addedBookmarks
            prefs[keyBookmarkFolders] = json.encodeToString(merged.folders)
            prefs[keyBookmarks] = json.encodeToString(merged.bookmarks)
        }
        return addedFolders to addedBookmarks
    }

    suspend fun deleteBookmarkFolder(folderId: String) {
        deleteBookmarkEntries(setOf(folderId), emptySet())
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

    suspend fun removeHistoryEntries(keys: Set<Pair<String, Long>>) {
        if (keys.isEmpty()) return
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxHistoryItem>>(prefs, keyHistory, emptyList())
            val remaining = current.filterNot { (it.url to it.visitedAt) in keys }
            prefs[keyHistory] = json.encodeToString(remaining)
        }
    }

    suspend fun upsertDownload(item: RufoxDownloadItem) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxDownloadItem>>(prefs, keyDownloads, emptyList())
            val filtered = current.filterNot { it.id == item.id }
            val updated = (listOf(item) + filtered).take(200)
            prefs[keyDownloads] = json.encodeToString(updated)
        }
    }

    suspend fun removeDownload(id: String) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxDownloadItem>>(prefs, keyDownloads, emptyList())
            prefs[keyDownloads] = json.encodeToString(current.filterNot { it.id == id })
        }
    }

    suspend fun removeDownloads(ids: Set<String>) {
        if (ids.isEmpty()) return
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxDownloadItem>>(prefs, keyDownloads, emptyList())
            prefs[keyDownloads] = json.encodeToString(current.filterNot { it.id in ids })
        }
    }

    suspend fun clearFinishedDownloads() {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<RufoxDownloadItem>>(prefs, keyDownloads, emptyList())
            prefs[keyDownloads] = json.encodeToString(
                current.filter { it.status == DownloadStatus.IN_PROGRESS || it.status == DownloadStatus.PAUSED }
            )
        }
    }

    suspend fun recordExtensionMeta(record: ExtensionMetaRecord) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<ExtensionMetaRecord>>(prefs, keyExtensionMeta, emptyList())
            val updated = listOf(record) + current.filterNot { it.id == record.id }
            prefs[keyExtensionMeta] = json.encodeToString(updated)
        }
    }

    suspend fun removeExtensionMeta(extensionId: String) {
        context.rufoxDataStore.edit { prefs ->
            val current = decodeOrDefault<List<ExtensionMetaRecord>>(prefs, keyExtensionMeta, emptyList())
            prefs[keyExtensionMeta] = json.encodeToString(current.filterNot { it.id == extensionId })
        }
    }

    suspend fun applyBackupImport(
        payload: RufoxBackupPayload,
        selection: BackupExportSelection = BackupExportSelection(includeHistory = payload.history.isNotEmpty())
    ) {
        context.rufoxDataStore.edit { prefs ->
            if (selection.includeSettings) {
                payload.settings?.let { incoming ->
                    prefs[keySettings] = json.encodeToString(migrateSettings(incoming).copy(settingsSchemaVersion = 6))
                }
            }
            if (selection.includeContainers && payload.containers.isNotEmpty()) {
                val existingContainers = decodeOrDefault<List<RufoxContainer>>(prefs, keyContainers, RufoxDefaults.containers)
                val incomingById = payload.containers
                    .filter { RufoxContainerSpec.isValidContextId(it.id) }
                    .associateBy { it.id }
                val updatedExisting = existingContainers.map { cur ->
                    val inc = incomingById[cur.id]
                    if (inc != null) {
                        cur.copy(
                            name = inc.name,
                            colorArgb = inc.colorArgb,
                            iconKey = inc.iconKey,
                            autoDomains = (cur.autoDomains + inc.autoDomains).distinct()
                        )
                    } else {
                        cur
                    }
                }
                val existingIds = updatedExisting.map { it.id }.toSet()
                val addedNew = payload.containers.filter {
                    RufoxContainerSpec.isValidContextId(it.id) && it.id !in existingIds
                }
                val mergedContainers = (updatedExisting + addedNew).take(RufoxContainerSpec.MAX_CONTAINERS)
                prefs[keyContainers] = json.encodeToString(mergedContainers)
            }
            if (selection.includeHome) {
                val existingFolders = decodeOrDefault<List<HomeFolder>>(prefs, keyFolders, RufoxDefaults.homeFolders)
                val existingFolderByLowerName = existingFolders.associateBy { it.name.lowercase() }
                val folderIdRemap = mutableMapOf<String, String>()
                val mergedFolders = existingFolders.toMutableList()
                val usedLowerNames = existingFolderByLowerName.keys.toMutableSet()
                for (incomingFolder in payload.homeFolders) {
                    val lower = incomingFolder.name.lowercase()
                    val existing = existingFolderByLowerName[lower]
                    if (existing != null) {
                        folderIdRemap[incomingFolder.id] = existing.id
                    } else if (usedLowerNames.add(lower)) {
                        mergedFolders.add(incomingFolder)
                        folderIdRemap[incomingFolder.id] = incomingFolder.id
                    }
                }
                prefs[keyFolders] = json.encodeToString(mergedFolders)

                val existingShortcuts = decodeOrDefault<List<HomeShortcut>>(prefs, keyShortcuts, RufoxDefaults.homeShortcuts)
                val shortcutUrls = existingShortcuts.map { it.url }.toMutableSet()
                val validFolderIds = mergedFolders.map { it.id }.toSet()
                val addedShortcuts = payload.homeShortcuts
                    .filter { shortcutUrls.add(it.url) }
                    .map { sc ->
                        val remappedFolder = sc.folderId?.let { fid -> folderIdRemap[fid] ?: fid }
                            ?.takeIf { it in validFolderIds }
                        sc.copy(folderId = remappedFolder)
                    }
                prefs[keyShortcuts] = json.encodeToString(existingShortcuts + addedShortcuts)
            }
            if (selection.includeBookmarks) {
                val existingBmFolders = decodeOrDefault<List<BookmarkFolder>>(prefs, keyBookmarkFolders, emptyList())
                val existingBookmarks = decodeOrDefault<List<RufoxBookmark>>(prefs, keyBookmarks, emptyList())
                val merged = RufoxBookmarkHtmlCodec.mergeImportedTree(
                    existingFolders = existingBmFolders,
                    existingBookmarks = existingBookmarks,
                    importedFolders = payload.bookmarkFolders,
                    importedBookmarks = payload.bookmarks
                )
                prefs[keyBookmarkFolders] = json.encodeToString(merged.folders)
                prefs[keyBookmarks] = json.encodeToString(merged.bookmarks)
            }
            if (selection.includeHistory && payload.history.isNotEmpty()) {
                val existingHistory = decodeOrDefault<List<RufoxHistoryItem>>(prefs, keyHistory, emptyList())
                val seen = existingHistory.map { it.url to it.contextId }.toMutableSet()
                val mergedHistory = (existingHistory + payload.history.filter { seen.add(it.url to it.contextId) })
                    .sortedByDescending { it.visitedAt }
                    .take(500)
                prefs[keyHistory] = json.encodeToString(mergedHistory)
            }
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
