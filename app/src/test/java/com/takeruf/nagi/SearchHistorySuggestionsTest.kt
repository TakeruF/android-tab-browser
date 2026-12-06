package com.takeruf.nagi

import com.takeruf.nagi.browser.search.*
import com.takeruf.nagi.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class SearchHistorySuggestionsTest {
    private val settings = BrowserSettings(selectedSpaceId = "personal", defaultSearchEngineId = "google")
    private val workspace = WorkspaceSnapshot(spaces = listOf(Space("personal", "Personal"), Space("work", "Work")),
        searchEngines = DefaultSearchEngines.all,
        searchHistory = listOf(SearchHistoryEntry("日本語", "https://google.com/search?q=ja", "personal", 10),
            SearchHistoryEntry("中文", "https://other.test/search?q=zh", "personal", 20),
            SearchHistoryEntry("日本語", "https://new.test/search?q=ja", "personal", 30),
            SearchHistoryEntry("Secret work query", "https://work.test/", "work", 40)))
    @Test fun emptyEntryShowsRecentUniqueQueriesOnlyFromCurrentSpace() {
        val rows = SuggestionProvider.suggestions("", workspace, settings, recentSearchQuery = "").filter { it.recentSearch }
        assertEquals(listOf("日本語", "中文"), rows.map { it.title })
        assertEquals("https://new.test/search?q=ja", (rows.first().action as SuggestionAction.Navigate).url)
        assertTrue(rows.all { it.searchQuery == it.title && it.subtitle.isEmpty() })
    }
    @Test fun currentPageCanOfferUnfilteredHistoryWhileTypedQueriesFilterIt() {
        assertEquals(2, SuggestionProvider.suggestions("https://current.test/", workspace, settings, recentSearchQuery = "").count { it.recentSearch })
        assertEquals(listOf("中文"), SuggestionProvider.suggestions("中", workspace, settings, recentSearchQuery = "中").filter { it.recentSearch }.map { it.title })
    }
    @Test fun disabledHistoryAndPrivateCallerOmissionDoNotExposeQueries() {
        assertFalse(SuggestionProvider.suggestions("", workspace, settings).any { it.recentSearch })
        assertFalse(SuggestionProvider.suggestions("", workspace, settings.copy(commandBar = settings.commandBar.copy(showHistory = false)),
            recentSearchQuery = "").any { it.recentSearch })
        assertFalse(SuggestionProvider.suggestions(">New", workspace, settings, recentSearchQuery = "").any { it.recentSearch })
    }
    @Test fun searchActionsCarrySearchTermsButUrlsAndOrdinaryVisitsDoNot() {
        val searches = SuggestionProvider.suggestions("g 日本語", workspace, settings)
        assertTrue(searches.filter { it.category == SuggestionCategory.SEARCH }.all { it.searchQuery == "日本語" })
        assertNull(SuggestionProvider.suggestions("https://example.test/", workspace, settings).first { it.id == "navigate" }.searchQuery)
        val history = workspace.copy(searchHistory = emptyList(), history = listOf(HistoryEntry(url = "https://example.test/", title = "Old visit", spaceId = "personal")))
        assertFalse(SuggestionProvider.suggestions("", history, settings, recentSearchQuery = "").any { it.recentSearch })
    }
}
