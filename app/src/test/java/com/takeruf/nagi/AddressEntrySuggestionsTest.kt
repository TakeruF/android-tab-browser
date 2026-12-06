package com.takeruf.nagi

import com.takeruf.nagi.browser.search.*
import com.takeruf.nagi.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class AddressEntrySuggestionsTest {
    private val url = "https://chatgpt.com/c/current"
    private val settings = BrowserSettings(selectedSpaceId = "personal")
    private val workspace = WorkspaceSnapshot(
        spaces = listOf(Space("personal", "Personal"), Space("work", "Work")),
        tabs = listOf(BrowserTab("current", "personal", url, "Current tab")),
        searchEngines = DefaultSearchEngines.all,
        history = listOf(
            HistoryEntry(1, "https://chatgpt.com/?mode=voice", "Older visit", visitedAt = 10, spaceId = "personal"),
            HistoryEntry(2, url, "Current page visit", visitedAt = 30, spaceId = "personal"),
            HistoryEntry(3, url, "Duplicate older visit", visitedAt = 20, spaceId = "personal"),
            HistoryEntry(4, "https://unrelated.test/", "Unrelated", visitedAt = 50, spaceId = "personal"),
            HistoryEntry(5, "https://chatgpt.com/work", "Work visit", visitedAt = 60, spaceId = "work")),
        searchHistory = listOf(SearchHistoryEntry("ああ", "https://google.com/search?q=aa", "personal", 100)))

    private fun rows(state: WorkspaceSnapshot = workspace, choices: BrowserSettings = settings,
        history: Boolean = true) = SuggestionProvider.suggestions(url, state, choices,
        recentSearchQuery = "", currentPageUrl = url, allowHistory = history)

    @Test fun untouchedAddressShowsCurrentUrlThenRelatedVisitsThenRecentSearches() {
        val result = rows()
        assertEquals(listOf("navigate", "history:2", "history:1", "recent-search:ああ"), result.map { it.id })
        assertEquals(url, (result.first().action as SuggestionAction.Navigate).url)
        assertTrue(result.take(3).all { it.searchQuery == null })
    }

    @Test fun pageActionsSurviveHiddenSearchWhileHistoryPreferencesAndPrivacyAreRespected() {
        val hiddenSearch = settings.copy(commandBar = settings.commandBar.copy(showSearch = false))
        assertEquals(rows(), rows(choices = hiddenSearch))
        assertEquals(listOf("navigate"), rows(choices = hiddenSearch.copy(commandBar = hiddenSearch.commandBar.copy(showHistory = false))).map { it.id })
        assertEquals(listOf("navigate"), rows(choices = hiddenSearch, history = false).map { it.id })
    }

    @Test fun relatedVisitsUseNormalizedOriginAndCurrentSpaceEvenWhenSpacesAreHidden() {
        val boundaries = listOf(
            "https://CHATGPT.com:443/another" to true,
            "https://chatgpt.com.evil.test/" to false,
            "https://evil.test/https://chatgpt.com/" to false,
            "https://chatgpt.com:8443/" to false,
            "http://chatgpt.com/" to false,
            "https://chatgpt.com@evil.test/" to false)
        for ((candidate, expected) in boundaries) {
            val state = workspace.copy(history = listOf(HistoryEntry(9, candidate, "Visit", spaceId = "personal")))
            assertEquals(candidate, expected, rows(state).any { it.id == "history:9" })
        }
        assertFalse(rows(choices = settings.copy(spacesEnabled = false)).any { it.id == "history:5" })
        val unowned = workspace.copy(spaces = emptyList(), history = listOf(HistoryEntry(8, url, "Legacy unowned visit")))
        assertEquals(listOf("navigate"), rows(unowned).map { it.id })
    }

    @Test fun relatedVisitsRemainBoundedWithoutDroppingRecentSearches() {
        val state = workspace.copy(history = (1L..12L).map {
            HistoryEntry(it, "https://chatgpt.com/c/$it", "Visit $it", visitedAt = it, spaceId = "personal")
        })
        assertEquals(listOf("navigate", "history:12", "history:11", "history:10", "history:9", "recent-search:ああ"), rows(state).map { it.id })
    }

    @Test fun typedInputDoesNotReuseTheUntouchedPageContext() {
        val typed = SuggestionProvider.suggestions("different query", workspace, settings, recentSearchQuery = "different query", currentPageUrl = url)
        assertFalse(typed.any { it.id == "navigate" || it.id == "history:1" || it.id == "history:2" })
        assertTrue(typed.any { it.searchQuery == "different query" })
        val noContext = SuggestionProvider.suggestions(url, workspace, settings.copy(commandBar = settings.commandBar.copy(showSearch = false)))
        assertFalse(noContext.any { it.id == "navigate" })
    }
}
