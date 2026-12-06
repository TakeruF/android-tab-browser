package com.takeruf.nagi

import android.app.Application
import androidx.room.Room
import com.takeruf.nagi.data.datastore.SettingsStore
import com.takeruf.nagi.data.repository.LibraryRepository
import com.takeruf.nagi.data.repository.WorkspaceRepository
import com.takeruf.nagi.data.room.NagiDatabase
import com.takeruf.nagi.domain.model.BrowserSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SearchHistoryRepositoryTest {
    private lateinit var db: NagiDatabase
    private lateinit var workspace: WorkspaceRepository
    private lateinit var library: LibraryRepository
    private lateinit var settings: SettingsStore
    @Before fun setup() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, NagiDatabase::class.java).build()
        settings = SettingsStore(context)
        settings.update { BrowserSettings(selectedSpaceId = "personal") }
        workspace = WorkspaceRepository(db, settings)
        workspace.initialize()
        library = LibraryRepository(workspace)
    }
    @After fun close() = db.close()
    private fun searches(space: String = "personal") = runBlocking { db.browserDao().observeSearchHistoryForSpace(space).first() }

    @Test fun repeatedQueryMovesToFrontAndRetainsItsLastChosenDestination() = runBlocking {
        library.recordSearch(" 日本語の検索 ", "https://first.test/?q=one", "personal")
        library.recordSearch("中文搜索", "https://second.test/?q=two", "personal")
        library.recordSearch("日本語の検索", "https://ai.test/?q=one", "personal")
        assertEquals(listOf("日本語の検索", "中文搜索"), searches().map { it.query })
        assertEquals("https://ai.test/?q=one", searches().first().url)
        assertTrue(searches().first().searchedAt > searches().last().searchedAt)
    }

    @Test fun spacesSwitchIndependentlyAndDeletingASpaceCascadesOnlyItsSearches() = runBlocking {
        library.recordSearch("Personal query", "https://search.test/?q=p", "personal")
        library.recordSearch("Work query", "https://search.test/?q=w", "work")
        settings.update { it.copy(selectedSpaceId = "work") }
        assertEquals(listOf("Work query"), workspace.snapshot.first { it.searchHistory.singleOrNull()?.spaceId == "work" }.searchHistory.map { it.query })
        db.browserDao().deleteSpace("personal")
        assertTrue(searches().isEmpty())
        assertEquals(listOf("Work query"), searches("work").map { it.query })
    }

    @Test fun historyIsBoundedAndInvalidOrOversizedEntriesDoNotReplaceGoodQueries() = runBlocking {
        repeat(205) { library.recordSearch("Query $it", "https://search.test/?q=$it", "personal") }
        assertEquals(200, searches().size)
        assertEquals("Query 204", searches().first().query)
        assertEquals("Query 5", searches().last().query)
        for ((query, url, space) in listOf(Triple(" ", "https://search.test/", "personal"),
            Triple("x".repeat(2001), "https://search.test/", "personal"),
            Triple("bad\u0000query", "https://search.test/", "personal"),
            Triple("Unsafe URL", "javascript:alert(1)", "personal"),
            Triple("Scheme-less", "search.test/query", "personal"),
            Triple("Deleted Space", "https://search.test/", "missing"))) library.recordSearch(query, url, space)
        assertEquals(200, searches().size)
        assertEquals("Query 204", searches().first().query)
    }

    @Test fun removalAndHistoryClearingRespectScope() = runBlocking {
        library.recordSearch("same", "https://search.test/?q=p", "personal")
        library.recordSearch("same", "https://search.test/?q=w", "work")
        library.removeSearch("same", "personal")
        assertTrue(searches().isEmpty())
        assertEquals(1, searches("work").size)
        library.recordSearch("new personal", "https://search.test/?q=n", "personal")
        library.clearHistoryForSpace("personal")
        assertTrue(searches().isEmpty())
        assertEquals(1, searches("work").size)
        library.clearHistory()
        assertTrue(searches("work").isEmpty())
    }
}
