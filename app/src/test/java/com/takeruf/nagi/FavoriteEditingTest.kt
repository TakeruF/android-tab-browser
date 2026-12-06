package com.takeruf.nagi

import android.app.Application
import androidx.room.Room
import com.takeruf.nagi.data.datastore.SettingsStore
import com.takeruf.nagi.data.repository.*
import com.takeruf.nagi.data.room.*
import com.takeruf.nagi.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class FavoriteEditingTest {
    private lateinit var db: NagiDatabase
    private lateinit var library: LibraryRepository
    private lateinit var tabs: TabRepository
    private val original = Bookmark("edit-a", "https://example.com/a", "Original", "/icon.png", isFavorite = true, createdAt = 100)
    private val other = Bookmark("edit-b", "https://example.com/b", "Other", isFavorite = true, createdAt = 200)
    private val ordinary = Bookmark("edit-ordinary", "https://example.com/bookmark", "Bookmark", createdAt = 300)

    @Before fun setup() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, NagiDatabase::class.java).build()
        val settings = SettingsStore(context)
        val workspace = WorkspaceRepository(db, settings)
        workspace.initialize()
        library = LibraryRepository(workspace)
        tabs = TabRepository(workspace, settings)
        listOf(original, other, ordinary).forEach { db.browserDao().putBookmark(it.entity()) }
    }
    @After fun close() { db.close() }
    private suspend fun rows() = db.browserDao().observeBookmarks().first()

    @Test fun titleEditPreservesIdentityOrderingIconAndOtherEntries() = runBlocking {
        val before = rows()
        library.editFavorite(original.id, "  日本語の名前  ", original.url)
        assertEquals(before.map { if (it.id == original.id) it.copy(title = "日本語の名前") else it }, rows())
    }

    @Test fun changedUrlIsNormalizedAndItsOldIconIsDiscarded() = runBlocking {
        val before = rows()
        library.editFavorite(original.id, "Edited", " EXAMPLE.org/new?q=1#part ")
        assertEquals(before.map {
            if (it.id == original.id) it.copy(title = "Edited", url = "https://example.org/new?q=1#part", faviconUrl = null) else it
        }, rows())
    }

    @Test fun invalidNamesAndAddressesLeaveAllRowsUntouched() = runBlocking {
        val before = rows()
        for ((name, url) in listOf(" " to original.url, "Name" to "not a url", "Name" to "javascript:alert(1)",
            "Name" to "https://user:password@example.com")) {
            try {
                library.editFavorite(original.id, name, url)
                fail("Invalid edit should be rejected")
            } catch (_: IllegalArgumentException) { }
            assertEquals(before, rows())
        }
    }

    @Test fun editingCannotCreateADuplicateFavoriteUrl() = runBlocking {
        val before = rows()
        try {
            library.editFavorite(original.id, "Duplicate", "HTTPS://EXAMPLE.COM/b")
            fail("Duplicate favorite URL should be rejected")
        } catch (_: IllegalArgumentException) { }
        assertEquals(before, rows())
        library.editFavorite(original.id, original.title, original.url)
        assertEquals(before, rows())
    }

    @Test fun staleEditorCannotResurrectDeletedFavoritesOrChangeOrdinaryBookmarks() = runBlocking {
        library.removeBookmark(original.id)
        val before = rows()
        library.editFavorite(original.id, "Resurrected", "https://example.org/new")
        library.editFavorite(ordinary.id, "Changed", "https://example.org/ordinary")
        assertEquals(before, rows())
    }

    @Test fun concurrentReorderingAndEditingRetainBothChanges() = runBlocking {
        coroutineScope {
            launch(Dispatchers.IO) { tabs.reorderFavorite(original.id, other.id, after = true) }
            launch(Dispatchers.IO) { library.editFavorite(original.id, "Edited", "https://example.org/new") }
        }
        val rows = rows()
        assertTrue(rows.indexOfFirst { it.id == other.id } < rows.indexOfFirst { it.id == original.id })
        assertEquals("Edited", rows.first { it.id == original.id }.title)
        assertEquals("https://example.org/new", rows.first { it.id == original.id }.url)
        assertEquals(ordinary.entity(), rows.first { it.id == ordinary.id })
    }

    @Test fun manualAdditionNormalizesFieldsAndAppendsWithoutChangingExistingFavorites() = runBlocking {
        val before = rows()
        library.addFavorite("  Added 日本語  ", " EXAMPLE.ORG/new ")
        val after = rows()
        val added = after.single { it.id !in before.map { row -> row.id } }
        assertEquals("Added 日本語", added.title)
        assertEquals("https://example.org/new", added.url)
        assertTrue(added.isFavorite)
        assertNull(added.spaceId)
        assertEquals(before, after.filter { it.id != added.id })
        assertEquals(added.id, after.filter { it.isFavorite }.last().id)
    }

    @Test fun invalidOrDuplicateManualAdditionsCannotChangeTheLibrary() = runBlocking {
        val before = rows()
        for ((name, url) in listOf(" " to "example.org", "Name" to "javascript:alert(1)",
                "Name" to "HTTPS://EXAMPLE.COM/a")) {
            try { library.addFavorite(name, url); fail("Invalid or duplicate addition must fail") }
            catch (_: IllegalArgumentException) { }
            assertEquals(before, rows())
        }
        val results = coroutineScope { List(2) { async(Dispatchers.IO) {
            runCatching { library.addFavorite("Concurrent", "example.org/concurrent") }.isSuccess
        } }.awaitAll() }
        assertEquals(1, results.count { it })
        assertEquals(1, rows().count { it.url == "https://example.org/concurrent" && it.isFavorite })
    }

    @Test fun manualAdditionRetainsTheExistingFavoriteLimit() = runBlocking {
        var count = rows().count { it.isFavorite }
        while (count < 12) { library.addFavorite("Limit $count", "https://limit.test/$count"); count++ }
        val before = rows()
        try { library.addFavorite("Too many", "https://limit.test/extra"); fail("Keep the existing limit") }
        catch (_: IllegalArgumentException) { }
        assertEquals(before, rows())
    }

    @Test fun savingFromALiveTabKeepsItsPageAndSavedSplitPair() = runBlocking {
        val space = db.browserDao().spaces().first().id
        val left = tabs.create(space, "https://tab.test/left")
        val right = tabs.create(space, "https://tab.test/right", select = false)
        tabs.updatePage(left, "https://tab.test/left", "Live page", "/cached-tab.png")
        tabs.pair(left, right)
        val before = db.browserDao().tabs(space)
        library.addFavoriteFromTab(left)
        assertEquals(before, db.browserDao().tabs(space))
        val saved = rows().single { it.url == "https://tab.test/left" && it.isFavorite }
        assertEquals("Live page", saved.title)
        assertEquals("/cached-tab.png", saved.faviconUrl)
        val existing = rows()
        tabs.close(right)
        library.addFavoriteFromTab(right)
        assertEquals(existing, rows())
    }

    @Test fun pinningFromTheHomePickerIsIdempotentAndRetainsTheSplit() = runBlocking {
        val space = db.browserDao().spaces().first().id
        val left = tabs.create(space, "https://pin.test/left")
        val right = tabs.create(space, "https://pin.test/right", select = false)
        tabs.pair(left, right)
        tabs.pin(left)
        val before = db.browserDao().tabs(space)
        assertTrue(before.first { it.id == left }.isPinned)
        assertTrue(before.first { it.id == right }.isPinned)
        assertEquals(right, before.first { it.id == left }.splitRightTabId)
        tabs.pin(left)
        assertEquals(before, db.browserDao().tabs(space))
    }
}
