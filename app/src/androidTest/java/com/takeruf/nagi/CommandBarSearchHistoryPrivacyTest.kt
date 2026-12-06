package com.takeruf.nagi

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.takeruf.nagi.browser.search.DefaultSearchEngines
import com.takeruf.nagi.domain.model.*
import com.takeruf.nagi.ui.commandbar.CommandBar
import com.takeruf.nagi.ui.theme.NagiTheme
import org.junit.*
import org.junit.Assert.*

class CommandBarSearchHistoryPrivacyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun privateCallerNeitherDisplaysNorRecordsNormalSearchTerms() {
        val recorded = mutableListOf<String>()
        val navigated = mutableListOf<String>()
        compose.setContent { NagiTheme(ThemeMode.LIGHT) {
            CommandBar("", WorkspaceSnapshot(spaces = listOf(Space("personal", "Personal")),
                searchEngines = DefaultSearchEngines.all,
                searchHistory = listOf(SearchHistoryEntry("Normal secret query", "https://example.test/", "personal"))),
                BrowserSettings(), onDismiss = {}, onExecute = { navigated += it.toString() },
                allowSearchHistory = false, onSearchSubmitted = { query, _ -> recorded += query })
        } }
        compose.onNodeWithText("Normal secret query").assertDoesNotExist()
        compose.onNodeWithTag("command-input").performTextReplacement("private query")
        compose.onNodeWithTag("command-input").performImeAction()
        compose.runOnIdle { assertTrue(recorded.isEmpty()); assertEquals(1, navigated.size) }
    }
}
