package com.takeruf.nagi.domain.model

data class Space(
    val id: String,
    val name: String,
    val icon: String = "◉",
    val color: Long = 0xFF426B5A,
    val position: Int = 0,
    val activeTabId: String? = null,
)

data class BrowserTab(
    val id: String,
    val spaceId: String,
    val url: String = "about:blank",
    val title: String = "New tab",
    val faviconUrl: String? = null,
    val isPinned: Boolean = false,
    val position: Int = 0,
    val lastAccessedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val archivedAt: Long? = null,
    val parentTabId: String? = null,
    val splitRightTabId: String? = null,
)

data class SearchEngine(
    val id: String,
    val name: String,
    val keyword: String,
    val urlTemplate: String,
    val iconUrl: String? = null,
)

data class HistoryEntry(val id: Long = 0, val url: String, val title: String,
    val faviconUrl: String? = null, val visitedAt: Long = System.currentTimeMillis(),
    val spaceId: String? = null)

data class SearchHistoryEntry(val query: String, val url: String, val spaceId: String,
    val searchedAt: Long = System.currentTimeMillis())

data class Bookmark(val id: String, val url: String, val title: String,
    val faviconUrl: String? = null, val spaceId: String? = null,
    val isFavorite: Boolean = false, val createdAt: Long = System.currentTimeMillis())

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class CommandBarLayout { ANCHORED, CENTERED }
enum class CompactUiMode {
    OFF, AUTO, ON;

    fun enabled(hardwareKeyboardAvailable: Boolean): Boolean = when (this) {
        OFF -> false
        AUTO -> hardwareKeyboardAvailable
        ON -> true
    }
}
enum class NewTabBackground { DEFAULT, SOLID, GRADIENT, PHOTO }
enum class ArchivePeriod(val days: Int?) { NEVER(null), DAY(1), WEEK(7), MONTH(30) }

data class CommandBarSettings(
    val showSearch: Boolean = true,
    val showTabs: Boolean = true,
    val showHistory: Boolean = true,
    val showSpaces: Boolean = true,
    val showCommands: Boolean = true,
)

data class BrowserSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val sidebarWidth: Float = 264f,
    val sidebarCollapsed: Boolean = false,
    val defaultSearchEngineId: String = "google",
    val selectedSpaceId: String = "personal",
    val restoreTabs: Boolean = true,
    val desktopDefault: Boolean = true,
    val openLinksInNewTab: Boolean = false,
    val archivePeriod: ArchivePeriod = ArchivePeriod.NEVER,
    val automaticSearchRegion: Boolean = true,
    val searchRegionCountry: String? = null,
    val searchRegionSource: String? = null,
    val searchRegionCheckedAt: Long = 0,
    val themeColor: Long = 0xFF426B5A,
    // null uses both defaults until the user chooses a set.
    val commonSearchEngineIds: Set<String>? = null,
    // null follows the regional AI default until explicitly selected.
    val defaultAiEngineId: String? = null,
    val nativePageDrag: Boolean = true,
    val blockExternalApps: Boolean = false,
    val autoVideoPip: Boolean = true,
    val videoPopups: Boolean = true,
    val adBlockingEnabled: Boolean = true,
    val adBlockExcludedHosts: Set<String> = emptySet(),
    val newTabBackground: NewTabBackground = NewTabBackground.DEFAULT,
    val newTabColor: Long = 0xFF426B5A,
    val newTabPhoto: String? = null,
    // null follows the app language until a translation target is explicitly chosen.
    val translationTargetLanguage: String? = null,
    val alwaysTranslateLanguages: Map<String, String> = emptyMap(),
    val bottomSearchBar: Boolean = false,
    /** SAF tree URI chosen in Settings; null keeps the system Downloads folder. */
    val downloadFolder: String? = null,
    val avoidCameraOverlap: Boolean = false,
    val cameraSideMargin: Int = 32,
    // Display rotation at which the user registered the camera on the left.
    val cameraLeftRotation: Int? = null,
    val spacesEnabled: Boolean = true,
    val commandBar: CommandBarSettings = CommandBarSettings(),
    val adaptiveDarkMode: Boolean = false,
    val darkModeExcludedHosts: Set<String> = emptySet(),
    val compactUiMode: CompactUiMode = CompactUiMode.AUTO,
    val commandBarLayout: CommandBarLayout = CommandBarLayout.ANCHORED,
    val commandBarLayoutNoticeDismissed: Boolean = false,
    val allowedExternalApps: Set<AllowedExternalApp> = emptySet(),
)

/** Scheme used to route later implicit links to a package the user picked. */
data class AllowedExternalApp(val packageName: String, val scheme: String)

data class WorkspaceSnapshot(
    val spaces: List<Space> = emptyList(), val tabs: List<BrowserTab> = emptyList(),
    val searchEngines: List<SearchEngine> = emptyList(),
    val history: List<HistoryEntry> = emptyList(), val bookmarks: List<Bookmark> = emptyList(),
    val searchHistory: List<SearchHistoryEntry> = emptyList(),
)
