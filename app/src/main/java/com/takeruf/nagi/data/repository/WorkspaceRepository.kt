package com.takeruf.nagi.data.repository

import androidx.room.withTransaction
import com.takeruf.nagi.browser.search.DefaultSearchEngines
import com.takeruf.nagi.browser.search.SearchEngineOrder
import com.takeruf.nagi.data.datastore.SettingsStore
import com.takeruf.nagi.data.room.*
import com.takeruf.nagi.domain.model.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.*
import java.util.UUID

class WorkspaceRepository(val database: NagiDatabase, private val settings: SettingsStore,
    val windowId: Int = 0) {
    val dao = WindowDao(database.browserDao(), windowId)
    val ready = CompletableDeferred<Unit>()
    private val historySpace = combine(dao.observeSpaces(), settings.settings) { spaces, prefs ->
        spaces.firstOrNull { it.id == prefs.selectedSpaceId }?.id ?: spaces.firstOrNull()?.id
    }.distinctUntilChanged()
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val currentHistory = historySpace.flatMapLatest { spaceId ->
        if (spaceId == null) flowOf(emptyList()) else dao.observeHistoryForSpace(spaceId)
    }
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val currentSearchHistory = historySpace.flatMapLatest { spaceId ->
        if (spaceId == null) flowOf(emptyList()) else dao.observeSearchHistoryForSpace(spaceId)
    }
    val snapshot = combine(dao.observeSpaces(), dao.observeTabs(), dao.observeEngines(),
        currentHistory, dao.observeBookmarks()) { spaces, tabs, engines, history, bookmarks ->
        WorkspaceSnapshot(spaces.map { it.model() }, tabs.map { it.model() },
            SearchEngineOrder.sorted(engines.map { it.model() }) { it.id }, history.map { it.model() }, bookmarks.map { it.model() })
    }.combine(currentSearchHistory) { workspace, searches -> workspace.copy(searchHistory = searches.map { it.model() }) }

    suspend fun initialize(initialEngines: List<SearchEngine>? = null, initialFavorites: List<Bookmark>? = null) {
        try {
            database.withTransaction {
                if (dao.spaces().isEmpty()) {
                    dao.putSpace(Space("personal", "Personal", "lucide:user-round").entity())
                    dao.putSpace(Space("work", "Work", "lucide:briefcase", 0xFF6C6193, 1).entity())
                    DefaultSearchEngines.all.forEach { dao.putEngine(it.entity()) }
                    listOf("Gmail" to "https://mail.google.com", "ChatGPT" to "https://chatgpt.com",
                        "GitHub" to "https://github.com").forEach { (name, url) ->
                        dao.putBookmark(Bookmark(UUID.randomUUID().toString(), url, name,
                            spaceId = null, isFavorite = true).entity())
                    }
                }
                // Upgrade only the legacy built-in defaults; preserve customized icons.
                dao.spaces().forEach { space ->
                    val icon = when {
                        space.id == "personal" && space.icon == "◉" -> "lucide:user-round"
                        space.id == "work" && space.icon == "▣" -> "lucide:briefcase"
                        else -> space.icon
                    }
                    if (icon != space.icon) dao.putSpace(space.copy(icon = icon))
                }
                // A one-time additive seed; later deletion remains respected.
                if (!settings.regionalEngineSeeded() && dao.engines().none { it.id == "baidu" || it.keyword == "bd" }) {
                    dao.putEngine(DefaultSearchEngines.all.first { it.id == "baidu" }.entity())
                }
                if (!settings.additionalEnginesSeeded()) {
                    DefaultSearchEngines.all.filter { it.id in DefaultSearchEngines.additionalIds }.forEach { engine ->
                        if (dao.engines().none { it.id == engine.id || it.keyword == engine.keyword }) dao.putEngine(engine.entity())
                    }
                }
                if (!settings.aiEnginesSeeded()) {
                    DefaultSearchEngines.all.filter { it.id in DefaultSearchEngines.aiIds }.forEach { engine ->
                        if (dao.engines().none { it.id == engine.id || it.keyword == engine.keyword }) dao.putEngine(engine.entity())
                    }
                }
                dao.observeBookmarks().first().filter { it.isFavorite && it.spaceId != null }.forEach {
                    dao.putBookmark(it.copy(spaceId = null))
                }
                // Engine deletion/editing is never undone by seeding on a later launch.
                val prefs = settings.settings.first()
                // A legacy database without any Spaces is seeded above. Preserve any visits
                // whose migration could not yet select an owner, without copying them across Spaces.
                val legacyOwner = dao.spaces().firstOrNull { it.id == "personal" } ?: dao.spaces().first()
                dao.assignUnownedHistory(legacyOwner.id)
                restoreWindow(prefs.restoreTabs)
                if (initialEngines != null) {
                    dao.engines().forEach { dao.deleteEngine(it.id) }
                    initialEngines.forEach { dao.putEngine(it.entity()) }
                }
                // A private workspace owns its copy, including an intentionally empty list.
                // No repository operation is routed back to the normal database.
                if (initialFavorites != null) {
                    dao.observeBookmarks().first().filter { it.isFavorite }.forEach { dao.deleteBookmark(it.id) }
                    initialFavorites.filter { it.isFavorite }.forEach { dao.putBookmark(it.copy(spaceId = null).entity()) }
                }
            }
            settings.markAiEnginesSeeded()
            settings.markAdditionalEnginesSeeded()
            settings.markRegionalEngineSeeded()
            val spaces = dao.spaces()
            settings.update { if (spaces.none { s -> s.id == it.selectedSpaceId })
                it.copy(selectedSpaceId = spaces.first().id) else it }
            ready.complete(Unit)
        } catch (error: Throwable) { ready.completeExceptionally(error); throw error }
    }

    suspend fun initializeWindow(primary: WorkspaceRepository) {
        try {
            primary.ready.await()
            database.withTransaction { restoreWindow(settings.settings.first().restoreTabs) }
            ready.complete(Unit)
        } catch (error: Throwable) { ready.completeExceptionally(error); throw error }
    }

    // Spaces are shared. A Space created elsewhere needs a first tab here too.
    suspend fun observeSpaceChanges() {
        dao.observeSpaces().map { spaces -> spaces.map { it.id } }.distinctUntilChanged().collect {
            database.withTransaction { restoreWindow(true) }
            val spaces = dao.spaces()
            val selected = settings.settings.first().selectedSpaceId
            if (spaces.isNotEmpty() && spaces.none { it.id == selected }) {
                settings.update { prefs -> if (spaces.any { it.id == prefs.selectedSpaceId }) prefs
                    else prefs.copy(selectedSpaceId = spaces.first().id) }
            }
        }
    }

    private suspend fun restoreWindow(restoreTabs: Boolean) {
        dao.spaces().forEach { space ->
            if (!restoreTabs) {
                dao.tabs(space.id).filter { it.closedAt == null && !it.isPinned }.forEach {
                    dao.putTab(it.copy(closedAt = System.currentTimeMillis()))
                }
            }
            val live = dao.tabs(space.id).filter { it.closedAt == null && it.archivedAt == null }
            val active = live.firstOrNull { it.id == space.activeTabId } ?: live.firstOrNull()
            if (active == null) {
                val tab = BrowserTab(UUID.randomUUID().toString(), space.id)
                dao.putTab(tab.entity()); dao.putSpace(space.copy(activeTabId = tab.id))
            } else if (space.activeTabId != active.id) dao.putSpace(space.copy(activeTabId = active.id))
        }
        dao.trimClosedTabs()
    }

    /** Keep useful tabs when a secondary task disappears, without stealing focus. */
    suspend fun mergeWindow(id: Int) {
        require(windowId == 0 && id > 0)
        ready.await()
        val raw = database.browserDao()
        database.withTransaction {
            dao.spaces().forEach { space ->
                val tabs = raw.tabs(space.id, id)
                val referenced = tabs.flatMap { listOfNotNull(it.splitRightTabId, it.parentTabId) }.toSet()
                var position = (dao.tabs(space.id).maxOfOrNull { it.position } ?: -1) + 1
                tabs.filter { it.url != "about:blank" || it.isPinned || it.splitRightTabId != null ||
                    it.id in referenced }.forEach { dao.putTab(it.copy(position = position++)) }
            }
            raw.deleteWindowTabs(id)
            raw.deleteWindowSpaces(id)
            dao.trimClosedTabs()
        }
    }
}
