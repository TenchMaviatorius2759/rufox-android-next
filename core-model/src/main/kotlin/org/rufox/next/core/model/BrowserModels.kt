package org.rufox.next.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    DARK,
    AMOLED,
    LIGHT
}

enum class TabSwipeOutcome {
    SWITCHED,
    REACHED_BOUNDARY,
    AT_BOUNDARY,
    NONE
}

@Serializable
enum class OpenLinksInAppsMode(val label: String) {
    ASK("Спрашивать перед открытием"),
    ALWAYS("Всегда"),
    NEVER("Никогда")
}

@Serializable
enum class StartupDestination(val label: String, val description: String) {
    LAST_TAB("Последняя вкладка", "Открывать вкладку, на которой вы остановились перед выходом"),
    HOME("Домашняя страница", "Всегда открывать домашнюю страницу, сохраняя открытые вкладки")
}

@Serializable
enum class TabsPage {
    NORMAL,
    INCOGNITO,
    CONTAINERS
}

@Serializable
enum class TrackingProtectionLevel {
    OFF,
    STANDARD,
    STRICT,
    CUSTOM
}

@Serializable
data class CustomTrackingConfig(
    val blockAds: Boolean = false,
    val blockAnalytics: Boolean = true,
    val blockSocial: Boolean = true,
    val blockContent: Boolean = false,
    val blockCryptominers: Boolean = true,
    val blockFingerprinters: Boolean = true
)

@Serializable
enum class DnsMode {
    OFF,
    AUTO,
    CUSTOM
}

@Serializable
enum class TranslatorProvider(
    val shortLabel: String,
    val title: String,
    val description: String,
    val maxTexts: Int,
    val maxChars: Int
) {
    GOOGLE(
        shortLabel = "Google",
        title = "Google Переводчик",
        description = "Прямой перевод текста страницы на месте без переходов",
        maxTexts = 25,
        maxChars = 3000
    ),
    YANDEX(
        shortLabel = "Яндекс",
        title = "Яндекс Переводчик",
        description = "Быстрый встроенный перевод страницы на месте",
        maxTexts = 20,
        maxChars = 4000
    )
}

enum class TranslationPhase {
    IDLE,
    TRANSLATING,
    TRANSLATED,
    ERROR
}

data class PageTranslationState(
    val url: String = "",
    val phase: TranslationPhase = TranslationPhase.IDLE,
    val provider: TranslatorProvider = TranslatorProvider.GOOGLE,
    val sourceLanguage: String? = null,
    val targetLanguage: String = "ru",
    val error: String? = null
)

data class SnippetTranslationState(
    val originalText: String = "",
    val translatedText: String = "",
    val provider: TranslatorProvider = TranslatorProvider.GOOGLE,
    val targetLanguage: String = "ru",
    val isLoading: Boolean = false,
    val error: String? = null
)

enum class DownloadFileCategory(val label: String) {
    ALL("Все"),
    IMAGES("Изображения"),
    VIDEO("Видео"),
    AUDIO("Аудио"),
    DOCUMENTS("Документы"),
    APK("Установочные"),
    ARCHIVES("Архивы"),
    OTHER("Другое")
}

@Serializable
enum class PermissionPolicy(val label: String) {
    ASK("Спрашивать"),
    ALLOW("Разрешить"),
    BLOCK("Запретить")
}

@Serializable
enum class AutoplayPolicy(val label: String) {
    BLOCK_AUDIO("Блокировать звук"),
    BLOCK_ALL("Блокировать всё"),
    ALLOW("Разрешить")
}

@Serializable
enum class DownloadStatus {
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
enum class DownloadDeletePolicy(val label: String) {
    ASK("Спрашивать при удалении"),
    HISTORY_ONLY("Только из истории загрузок"),
    HISTORY_AND_FILE("Из истории и с устройства")
}

@Serializable
enum class HistoryClearRange(val label: String) {
    LAST_HOUR("Последний час"),
    TODAY("Сегодня"),
    LAST_7_DAYS("Последние 7 дней"),
    ALL_TIME("За всё время");

    fun cutoffMillis(nowMillis: Long): Long {
        return when (this) {
            LAST_HOUR -> nowMillis - 3_600_000L
            TODAY -> nowMillis - 86_400_000L
            LAST_7_DAYS -> nowMillis - 7L * 86_400_000L
            ALL_TIME -> 0L
        }
    }
}

@Serializable
data class SearchEngineConfig(
    val id: String,
    val name: String,
    val shortLabel: String,
    val searchTemplate: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false
)

@Serializable
data class SearchSettings(
    val defaultEngineId: String = "ddg_noai",
    val engines: List<SearchEngineConfig> = RufoxDefaults.searchEngines,
    val searchBookmarks: Boolean = true,
    val searchHistory: Boolean = true
) {
    fun activeEngine(): SearchEngineConfig {
        return engines.firstOrNull { it.id == defaultEngineId && it.enabled }
            ?: engines.firstOrNull { it.enabled }
            ?: RufoxDefaults.searchEngines.first()
    }
}

@Serializable
data class DnsConfig(
    val mode: DnsMode = DnsMode.OFF,
    val customName: String = "Quad9",
    val customUri: String = "https://dns.quad9.net/dns-query"
)

@Serializable
data class SiteHostPermissions(
    val autoplay: AutoplayPolicy? = null,
    val camera: PermissionPolicy? = null,
    val location: PermissionPolicy? = null,
    val microphone: PermissionPolicy? = null,
    val notifications: PermissionPolicy? = null,
    val persistentStorage: PermissionPolicy? = null,
    val crossSiteCookies: PermissionPolicy? = null,
    val drmContent: PermissionPolicy? = null,
    val deviceAppsAndServices: PermissionPolicy? = null,
    val localNetworkDevices: PermissionPolicy? = null
) {
    fun overrideCount(): Int {
        return listOf(
            autoplay,
            camera,
            location,
            microphone,
            notifications,
            persistentStorage,
            crossSiteCookies,
            drmContent,
            deviceAppsAndServices,
            localNetworkDevices
        ).count { it != null }
    }
}

@Serializable
data class SitePermissionsConfig(
    val alwaysDesktopSite: Boolean = false,
    val autoplay: AutoplayPolicy = AutoplayPolicy.BLOCK_AUDIO,
    val camera: PermissionPolicy = PermissionPolicy.ASK,
    val location: PermissionPolicy = PermissionPolicy.BLOCK,
    val microphone: PermissionPolicy = PermissionPolicy.ASK,
    val notifications: PermissionPolicy = PermissionPolicy.ASK,
    val persistentStorage: PermissionPolicy = PermissionPolicy.ASK,
    val crossSiteCookies: PermissionPolicy = PermissionPolicy.ASK,
    val drmContent: PermissionPolicy = PermissionPolicy.ASK,
    val deviceAppsAndServices: PermissionPolicy = PermissionPolicy.ASK,
    val localNetworkDevices: PermissionPolicy = PermissionPolicy.BLOCK,
    val exceptions: List<String> = emptyList(),
    val hostOverrides: Map<String, SiteHostPermissions> = emptyMap()
)

@Serializable
data class TranslatorConfig(
    val provider: TranslatorProvider = TranslatorProvider.GOOGLE,
    val targetLanguage: String = "",
    val neverTranslateHosts: List<String> = emptyList(),
    val neverTranslateLanguages: List<String> = emptyList()
)

@Serializable
data class DownloadConfig(
    val askBeforeDownload: Boolean = true,
    val externalManager: Boolean = false,
    val downloadFolderUri: String? = null,
    val downloadFolderPath: String = "/storage/emulated/0/Download",
    val deletePolicy: DownloadDeletePolicy = DownloadDeletePolicy.ASK
)

@Serializable
data class RufoxContainer(
    val id: String,
    val name: String,
    val colorArgb: Long,
    val iconKey: String,
    val autoDomains: List<String> = emptyList()
)

@Serializable
data class RufoxTab(
    val id: String,
    val url: String,
    val title: String,
    val isPrivate: Boolean = false,
    val contextId: String? = null,
    val groupId: String? = null,
    val isDesktopMode: Boolean = false,
    val isPinned: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val isPlayingMedia: Boolean = false,
    val isAudioMuted: Boolean = false,
    val createdAt: Long = 0L
)

data class TabCertificateInfo(
    val host: String,
    val isSecure: Boolean,
    val isException: Boolean = false,
    val isMinistryCa: Boolean = false,
    val subjectCn: String = "",
    val subjectOrg: String = "",
    val issuerCn: String = "",
    val issuerOrg: String = "",
    val validFromMillis: Long = 0L,
    val validToMillis: Long = 0L,
    val sha256Fingerprint: String = "",
    val signatureAlgorithm: String = ""
)

data class ExternalAppRequest(
    val uri: String,
    val scheme: String,
    val sourceUrl: String = "",
    val triggerHost: String = "",
    val fallbackUrl: String? = null,
    val appName: String = "",
    val packageName: String = "",
    val hasInstalledApp: Boolean = true,
    val isHttpAppLink: Boolean = false,
    val isUserGesture: Boolean = true,
    val isManualPrompt: Boolean = false,
    val autoLaunch: Boolean = false,
    val tabId: String? = null
)

data class TabHistoryEntry(
    val index: Int,
    val title: String,
    val url: String,
    val isCurrent: Boolean
)

@Serializable
data class RufoxTabGroup(
    val id: String,
    val title: String,
    val colorArgb: Long,
    val isPrivate: Boolean = false,
    val contextId: String? = null,
    val isCollapsed: Boolean = false
)

@Serializable
data class PersistedSessionState(
    val tabs: List<RufoxTab> = emptyList(),
    val groups: List<RufoxTabGroup> = emptyList(),
    val activeTabId: String? = null
)

@Serializable
data class HomeShortcut(
    val id: String,
    val title: String,
    val url: String,
    val badgeText: String,
    val colorArgb: Long,
    val folderId: String? = null
)

@Serializable
data class HomeFolder(
    val id: String,
    val name: String
)

@Serializable
enum class BookmarkSortOrder(val label: String) {
    POSITIONAL("Свой порядок"),
    NEWEST("Сначала новые"),
    OLDEST("Сначала старые"),
    A_TO_Z("От А до Я"),
    Z_TO_A("От Я до А")
}

@Serializable
data class BookmarkFolder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val position: Int = 0,
    val createdAt: Long = 0L
)

@Serializable
data class RufoxBookmark(
    val id: String,
    val title: String,
    val url: String,
    val folderId: String? = null,
    val folderName: String = "",
    val position: Int = 0,
    val createdAt: Long = 0L
)

@Serializable
data class RufoxHistoryItem(
    val url: String,
    val title: String,
    val visitedAt: Long,
    val contextId: String? = null
)

@Serializable
data class RufoxDownloadItem(
    val id: String,
    val fileName: String,
    val url: String,
    val mimeType: String = "application/octet-stream",
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.IN_PROGRESS,
    val contentUri: String? = null,
    val createdAt: Long = 0L,
    val eTag: String? = null,
    val supportsResume: Boolean = true
)

@Serializable
data class ExtensionMetaRecord(
    val id: String,
    val installSource: String = "addons.mozilla.org",
    val installedAtMillis: Long = 0L
)

@Serializable
data class MinistryCertConfig(
    val zoneRuEnabled: Boolean = true,
    val zoneRfEnabled: Boolean = true,
    val zoneSuEnabled: Boolean = true,
    val customDomains: List<String> = emptyList()
)

@Serializable
data class ExitClearConfig(
    val enabled: Boolean = false,
    val clearOpenTabs: Boolean = false,
    val clearHistory: Boolean = false,
    val clearCookiesAndSiteData: Boolean = false,
    val clearCache: Boolean = true,
    val clearDownloadsList: Boolean = false
)

@Serializable
data class BrowserSettings(
    val settingsSchemaVersion: Int = 6,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val darkSitesEnabled: Boolean = true,
    val backgroundMediaPlayback: Boolean = true,
    val pictureInPictureEnabled: Boolean = true,
    val startupDestination: StartupDestination = StartupDestination.LAST_TAB,
    val bookmarkSortOrder: BookmarkSortOrder = BookmarkSortOrder.POSITIONAL,
    val search: SearchSettings = SearchSettings(),
    val translator: TranslatorConfig = TranslatorConfig(),
    val homeTileScalePercent: Int = 100,
    val homeTileOrder: List<String> = emptyList(),
    val forceZoomEnabled: Boolean = false,
    val fontSizePercent: Int = 100,
    val syncHomeWithBookmarks: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val collapseToolbarOnScroll: Boolean = true,
    val swipeToolbarToSwitchTabs: Boolean = true,
    val httpsOnly: Boolean = true,
    val trackingLevel: TrackingProtectionLevel = TrackingProtectionLevel.STANDARD,
    val customTracking: CustomTrackingConfig = CustomTrackingConfig(),
    val trackingProtectionExceptions: List<String> = emptyList(),
    val stripTrackingParams: Boolean = true,
    val blockIncognitoScreenshots: Boolean = true,
    val askExternalLinkMode: Boolean = true,
    val openLinksInApps: OpenLinksInAppsMode = OpenLinksInAppsMode.ASK,
    val cookieAutoDelete: Boolean = false,
    val keptCookieSites: List<String> = emptyList(),
    val dns: DnsConfig = DnsConfig(),
    val sitePermissions: SitePermissionsConfig = SitePermissionsConfig(),
    val downloads: DownloadConfig = DownloadConfig(),
    val ministryCert: MinistryCertConfig = MinistryCertConfig(),
    val exitClear: ExitClearConfig = ExitClearConfig()
)

@Serializable
data class ExportedGeckoPref(
    val key: String,
    val boolValue: Boolean? = null,
    val intValue: Int? = null,
    val stringValue: String? = null
)

@Serializable
data class BackupExportSelection(
    val includeCookies: Boolean = true,
    val includeSettings: Boolean = true,
    val includeContainers: Boolean = true,
    val includeHome: Boolean = true,
    val includeBookmarks: Boolean = true,
    val includeHistory: Boolean = false
)

@Serializable
data class RufoxBackupPayload(
    val schemaVersion: Int = 4,
    val exportedAtMillis: Long,
    val settings: BrowserSettings? = null,
    val cookies: List<RufoxCookieItem> = emptyList(),
    val geckoPrefs: List<ExportedGeckoPref> = emptyList(),
    val containers: List<RufoxContainer> = emptyList(),
    val homeFolders: List<HomeFolder> = emptyList(),
    val homeShortcuts: List<HomeShortcut> = emptyList(),
    val bookmarkFolders: List<BookmarkFolder> = emptyList(),
    val bookmarks: List<RufoxBookmark> = emptyList(),
    val history: List<RufoxHistoryItem> = emptyList()
)

data class ImportPreviewStats(
    val cookiesCount: Int = 0,
    val containerCookiesCount: Int = 0,
    val geckoPrefsCount: Int = 0,
    val newBookmarks: Int,
    val newBookmarkFolders: Int = 0,
    val newFolders: Int,
    val newShortcuts: Int,
    val newContainers: Int = 0,
    val newHistory: Int = 0,
    val duplicatesSkipped: Int,
    val includesSettings: Boolean
)

data class ClosedTabSnapshot(
    val tab: RufoxTab,
    val group: RufoxTabGroup?,
    val closedAtMillis: Long,
    val expiresAtMillis: Long = closedAtMillis + ClosedTabQueueLogic.UNDO_TIMEOUT_MS
)

object ClosedTabQueueLogic {
    const val UNDO_TIMEOUT_MS: Long = 3500L
    private const val MAX_QUEUE_SIZE: Int = 24

    fun pruneExpired(queue: List<ClosedTabSnapshot>, nowMillis: Long): List<ClosedTabSnapshot> {
        if (queue.isEmpty()) return emptyList()
        return queue.filter { it.expiresAtMillis > nowMillis }
    }

    fun push(
        queue: List<ClosedTabSnapshot>,
        snapshot: ClosedTabSnapshot,
        nowMillis: Long
    ): List<ClosedTabSnapshot> {
        val active = pruneExpired(queue, nowMillis)
        val combined = active + snapshot
        return if (combined.size > MAX_QUEUE_SIZE) combined.takeLast(MAX_QUEUE_SIZE) else combined
    }

    fun popLatestValid(
        queue: List<ClosedTabSnapshot>,
        nowMillis: Long
    ): Pair<ClosedTabSnapshot?, List<ClosedTabSnapshot>> {
        val active = pruneExpired(queue, nowMillis)
        if (active.isEmpty()) return null to emptyList()
        return active.last() to active.dropLast(1)
    }

    fun dismissLatest(
        queue: List<ClosedTabSnapshot>,
        nowMillis: Long
    ): List<ClosedTabSnapshot> {
        val active = pruneExpired(queue, nowMillis)
        if (active.isEmpty()) return emptyList()
        return active.dropLast(1)
    }
}

enum class UndoTabActionKind {
    TAB_CLOSED,
    GROUP_DELETED,
    GROUP_UNGROUPED,
    GROUPS_MERGED
}

data class UndoTabAction(
    val id: String,
    val kind: UndoTabActionKind,
    val closedTab: ClosedTabSnapshot? = null,
    val group: RufoxTabGroup? = null,
    val tabs: List<RufoxTab> = emptyList(),
    val tabIds: List<String> = emptyList(),
    val secondaryTitle: String = "",
    val createdAtMillis: Long,
    val expiresAtMillis: Long = createdAtMillis + ClosedTabQueueLogic.UNDO_TIMEOUT_MS
) {
    val bannerTitle: String
        get() = when (kind) {
            UndoTabActionKind.TAB_CLOSED -> closedTab?.tab?.title?.ifBlank { "Вкладка закрыта" } ?: "Вкладка закрыта"
            UndoTabActionKind.GROUP_DELETED -> {
                val name = group?.title?.ifBlank { "Группа" } ?: "Группа"
                if (tabs.isNotEmpty()) "Группа «$name» удалена (${tabs.size})" else "Группа «$name» удалена"
            }
            UndoTabActionKind.GROUP_UNGROUPED -> {
                val name = group?.title?.ifBlank { "Группа" } ?: "Группа"
                "Группа «$name» расформирована"
            }
            UndoTabActionKind.GROUPS_MERGED -> {
                val targetName = secondaryTitle.ifBlank { "группу" }
                "Группы объединены в «$targetName»"
            }
        }
}

object UndoTabActionQueueLogic {
    private const val MAX_QUEUE_SIZE: Int = 24

    fun pruneExpired(queue: List<UndoTabAction>, nowMillis: Long): List<UndoTabAction> {
        if (queue.isEmpty()) return emptyList()
        return queue.filter { it.expiresAtMillis > nowMillis }
    }

    fun push(
        queue: List<UndoTabAction>,
        action: UndoTabAction,
        nowMillis: Long
    ): List<UndoTabAction> {
        val active = pruneExpired(queue, nowMillis)
        val combined = active + action
        return if (combined.size > MAX_QUEUE_SIZE) combined.takeLast(MAX_QUEUE_SIZE) else combined
    }

    fun popLatestValid(
        queue: List<UndoTabAction>,
        nowMillis: Long
    ): Pair<UndoTabAction?, List<UndoTabAction>> {
        val active = pruneExpired(queue, nowMillis)
        if (active.isEmpty()) return null to emptyList()
        return active.last() to active.dropLast(1)
    }

    fun dismissLatest(
        queue: List<UndoTabAction>,
        nowMillis: Long
    ): List<UndoTabAction> {
        val active = pruneExpired(queue, nowMillis)
        if (active.isEmpty()) return emptyList()
        return active.dropLast(1)
    }
}

data class ContextMenuData(
    val linkUri: String?,
    val srcUri: String?,
    val title: String?,
    val linkText: String?,
    val isImage: Boolean,
    val isVideo: Boolean,
    val screenX: Int = -1,
    val screenY: Int = -1
)

data class InstalledExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean = true,
    val description: String = "",
    val creatorName: String = "",
    val creatorUrl: String? = null,
    val homepageUrl: String? = null,
    val optionsPageUrl: String? = null,
    val downloadUrl: String? = null,
    val updateDate: String? = null,
    val permissions: List<String> = emptyList(),
    val origins: List<String> = emptyList(),
    val allowedInPrivateBrowsing: Boolean = false,
    val installSource: String = "",
    val installedAtMillis: Long = 0L,
    val badgeText: String? = null,
    val hasAction: Boolean = false
)

data class PendingExtensionInstallPrompt(
    val id: String,
    val name: String,
    val version: String,
    val permissions: List<String>,
    val downloadUrl: String? = null,
    val isOptional: Boolean = false,
    val onRespond: (allow: Boolean, allowPrivate: Boolean) -> Unit
)

@Serializable
data class RufoxCookieItem(
    val name: String,
    val value: String,
    val domain: String,
    val path: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val sameSite: String,
    val session: Boolean,
    val expirationDate: Double,
    val storeId: String,
    val firstPartyDomain: String = "",
    val partitionTopLevelSite: String = ""
) {
    val host: String
        get() = domain.removePrefix(".")
}

data class DomainCookieGroup(
    val host: String,
    val cookies: List<RufoxCookieItem>
)

data class ContainerSiteSummary(
    val host: String,
    val tabCount: Int
)

data class ContainerTabDetails(
    val tabCount: Int = 0,
    val sites: List<ContainerSiteSummary> = emptyList()
)

enum class GeckoPrefKind {
    BOOL,
    INT_CHOICE
}

data class GeckoPrefChoice(
    val value: Int,
    val label: String
)

data class GeckoPrefSpec(
    val key: String,
    val section: String,
    val title: String,
    val summary: String,
    val kind: GeckoPrefKind,
    val defaultBool: Boolean = false,
    val defaultInt: Int = 0,
    val choices: List<GeckoPrefChoice> = emptyList()
)

data class GeckoPrefState(
    val spec: GeckoPrefSpec,
    val boolValue: Boolean = spec.defaultBool,
    val intValue: Int = spec.defaultInt,
    val isModified: Boolean = false
)

data class MediaPlaybackState(
    val tabId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkRevision: Int = 0,
    val isPlaying: Boolean = false,
    val isActive: Boolean = false,
    val isMediaFullscreen: Boolean = false,
    val videoWidth: Long = 0L,
    val videoHeight: Long = 0L,
    val hasVideo: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val playbackRate: Float = 1f,
    val canSeek: Boolean = false,
    val canNextTrack: Boolean = false,
    val canPreviousTrack: Boolean = false,
    val audioSessionType: String = "auto"
) {
    val isPortraitVideo: Boolean?
        get() = if (videoWidth > 0L && videoHeight > 0L) videoHeight > videoWidth else null
}

data class WebChoiceOption(
    val id: String,
    val label: String,
    val selected: Boolean,
    val disabled: Boolean = false
)

sealed interface WebPromptRequest {
    data class Alert(
        val title: String,
        val message: String,
        val onDismiss: () -> Unit
    ) : WebPromptRequest

    data class Confirm(
        val title: String,
        val message: String,
        val confirmLabel: String = "ОК",
        val dismissLabel: String = "Отмена",
        val onResult: (accepted: Boolean) -> Unit
    ) : WebPromptRequest

    data class TextInput(
        val title: String,
        val message: String,
        val defaultValue: String,
        val onResult: (value: String?) -> Unit
    ) : WebPromptRequest

    data class Choice(
        val title: String,
        val message: String,
        val isMultiple: Boolean,
        val options: List<WebChoiceOption>,
        val onResult: (selectedIds: List<String>?) -> Unit
    ) : WebPromptRequest

    data class FilePicker(
        val title: String,
        val allowMultiple: Boolean,
        val mimeTypes: List<String>,
        val onResult: (uriStrings: List<String>?) -> Unit
    ) : WebPromptRequest
}
