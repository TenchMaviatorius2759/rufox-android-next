package org.rufox.next.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    DARK,
    AMOLED,
    LIGHT
}

@Serializable
enum class TabsViewMode {
    LIST,
    GRID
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
enum class DnsMode {
    OFF,
    AUTO,
    CUSTOM
}

@Serializable
enum class TranslatorProvider {
    LOCAL_GECKO,
    YANDEX,
    GOOGLE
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
    val mode: DnsMode = DnsMode.AUTO,
    val customName: String = "Quad9",
    val customUri: String = "https://dns.quad9.net/dns-query"
)

@Serializable
data class SitePermissionsConfig(
    val alwaysDesktopSite: Boolean = false,
    val autoplay: AutoplayPolicy = AutoplayPolicy.BLOCK_AUDIO,
    val camera: PermissionPolicy = PermissionPolicy.ASK,
    val location: PermissionPolicy = PermissionPolicy.BLOCK,
    val microphone: PermissionPolicy = PermissionPolicy.ASK,
    val notifications: PermissionPolicy = PermissionPolicy.BLOCK,
    val persistentStorage: PermissionPolicy = PermissionPolicy.ASK,
    val crossSiteCookies: PermissionPolicy = PermissionPolicy.ASK,
    val drmContent: PermissionPolicy = PermissionPolicy.ASK,
    val deviceAppsAndServices: PermissionPolicy = PermissionPolicy.ASK,
    val localNetworkDevices: PermissionPolicy = PermissionPolicy.BLOCK,
    val exceptions: List<String> = emptyList()
)

@Serializable
data class TranslatorConfig(
    val provider: TranslatorProvider = TranslatorProvider.LOCAL_GECKO,
    val targetLanguage: String = "Русский"
)

@Serializable
data class DownloadConfig(
    val askBeforeDownload: Boolean = true,
    val externalManager: Boolean = false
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
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val createdAt: Long = 0L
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
data class RufoxBookmark(
    val id: String,
    val title: String,
    val url: String,
    val folderName: String = "",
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
data class MinistryCertConfig(
    val zoneRuEnabled: Boolean = true,
    val zoneRfEnabled: Boolean = true,
    val zoneSuEnabled: Boolean = true,
    val customDomains: List<String> = emptyList()
)

@Serializable
data class BrowserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val darkSitesEnabled: Boolean = true,
    val tabsViewMode: TabsViewMode = TabsViewMode.LIST,
    val search: SearchSettings = SearchSettings(),
    val translator: TranslatorConfig = TranslatorConfig(),
    val homeTileScalePercent: Int = 100,
    val syncHomeWithBookmarks: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val collapseToolbarOnScroll: Boolean = true,
    val swipeToolbarToSwitchTabs: Boolean = true,
    val httpsOnly: Boolean = true,
    val trackingLevel: TrackingProtectionLevel = TrackingProtectionLevel.STANDARD,
    val trackingProtectionExceptions: List<String> = emptyList(),
    val stripTrackingParams: Boolean = true,
    val blockIncognitoScreenshots: Boolean = true,
    val askExternalLinkMode: Boolean = true,
    val dns: DnsConfig = DnsConfig(),
    val sitePermissions: SitePermissionsConfig = SitePermissionsConfig(),
    val downloads: DownloadConfig = DownloadConfig(),
    val ministryCert: MinistryCertConfig = MinistryCertConfig()
)

@Serializable
data class RufoxBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAtMillis: Long,
    val settings: BrowserSettings? = null,
    val containers: List<RufoxContainer> = emptyList(),
    val homeFolders: List<HomeFolder> = emptyList(),
    val homeShortcuts: List<HomeShortcut> = emptyList(),
    val bookmarks: List<RufoxBookmark> = emptyList()
)

data class ImportPreviewStats(
    val newBookmarks: Int,
    val newFolders: Int,
    val newShortcuts: Int,
    val duplicatesSkipped: Int,
    val includesSettings: Boolean
)

data class ContextMenuData(
    val linkUri: String?,
    val srcUri: String?,
    val title: String?,
    val linkText: String?,
    val isImage: Boolean,
    val isVideo: Boolean
)

data class InstalledExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean = true
)

data class PendingExtensionInstallPrompt(
    val id: String,
    val name: String,
    val version: String,
    val permissions: List<String>,
    val onRespond: (allow: Boolean, allowPrivate: Boolean) -> Unit
)
