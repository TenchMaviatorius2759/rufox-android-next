package org.rufox.next.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    DARK,
    AMOLED,
    LIGHT
}

@Serializable
enum class BarLayout {
    DUAL_BOTTOM,
    FLOATING_M3E,
    EDGE_SPLIT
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
enum class SearchEngineId(
    val shortLabel: String,
    val displayName: String,
    val searchTemplate: String
) {
    DDG_NO_AI("DDG", "DuckDuckGo (No AI)", "https://noai.duckduckgo.com/?q={query}"),
    GOOGLE_NO_AI("Google", "Google (No AI)", "https://www.google.com/search?udm=14&q={query}"),
    YANDEX("Яндекс", "Яндекс", "https://ya.ru/search/?text={query}"),
    STARTPAGE("SP", "Startpage", "https://www.startpage.com/sp/search?query={query}")
}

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
    val barLayout: BarLayout = BarLayout.DUAL_BOTTOM,
    val tabsViewMode: TabsViewMode = TabsViewMode.LIST,
    val searchEngine: SearchEngineId = SearchEngineId.DDG_NO_AI,
    val homeTileScalePercent: Int = 100,
    val syncHomeWithBookmarks: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val collapseToolbarOnScroll: Boolean = true,
    val httpsOnly: Boolean = true,
    val strictTrackingProtection: Boolean = true,
    val blockIncognitoScreenshots: Boolean = true,
    val askExternalLinkMode: Boolean = true,
    val ministryCert: MinistryCertConfig = MinistryCertConfig()
)

@Serializable
data class RufoxBackupPayload(
    val schemaVersion: Int = 1,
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
