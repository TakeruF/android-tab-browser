package com.takeruf.nagi

import android.app.Application
import androidx.room.Room
import com.takeruf.nagi.data.datastore.SettingsStore
import com.takeruf.nagi.data.repository.*
import com.takeruf.nagi.data.room.*
import com.takeruf.nagi.domain.model.*
import com.takeruf.nagi.ui.browser.BrowserUiState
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
class WorkspaceRepositoryTest {
    private lateinit var db: NagiDatabase
    private lateinit var settings: SettingsStore
    private lateinit var workspace: WorkspaceRepository
    private lateinit var tabs: TabRepository
    private lateinit var spaces: SpaceRepository
    @Before fun setup() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, NagiDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(context); settings.update { BrowserSettings() }
        workspace = WorkspaceRepository(db, settings); tabs = TabRepository(workspace, settings)
        spaces = SpaceRepository(workspace, settings, tabs); workspace.initialize()
    }
    @After fun close() { db.close() }

    @Test fun initialFavoritesAreIndependentCopiesWithTheirSavedIconsAndOrder() = runBlocking {
        db.browserDao().putBookmark(Bookmark("normal-saved", "https://saved.test/", "Saved", "/saved/favicon.png",
            isFavorite = true, createdAt = 123).entity())
        db.browserDao().putBookmark(Bookmark("normal-bookmark", "https://bookmark.test/", "Bookmark",
            isFavorite = false).entity())
        val before = db.browserDao().observeBookmarks().first()
        val privateDb = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), NagiDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val privateWorkspace = WorkspaceRepository(privateDb, SettingsStore(RuntimeEnvironment.getApplication(),
                com.takeruf.nagi.browser.privacy.MemoryPreferences()))
            privateWorkspace.initialize(initialFavorites = before.map { it.model() })
            val expected = before.filter { it.isFavorite }.map { it.model().copy(spaceId = null) }
            assertEquals(expected, privateWorkspace.dao.observeBookmarks().first().map { it.model() })
            val library = LibraryRepository(privateWorkspace)
            library.editFavorite("normal-saved", "Private edit", "https://private.test/")
            library.removeBookmark(expected.first().id)
            library.addFavorite("Private only", "https://private-only.test/")
            assertEquals(before, db.browserDao().observeBookmarks().first())
        } finally { privateDb.close() }
    }

    @Test fun emptyInitialFavoritesKeepTheNormalUsersDeletionsInsteadOfReseedingDefaults() = runBlocking {
        val privateDb = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), NagiDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val privateWorkspace = WorkspaceRepository(privateDb, SettingsStore(RuntimeEnvironment.getApplication(),
                com.takeruf.nagi.browser.privacy.MemoryPreferences()))
            privateWorkspace.initialize(initialFavorites = emptyList())
            assertTrue(privateWorkspace.dao.observeBookmarks().first().isEmpty())
            assertTrue(privateWorkspace.dao.spaces().isNotEmpty())
        } finally { privateDb.close() }
    }
    @Test fun backGestureDoesNotCloseItsTabIfThePredictedDestinationWasClosed() = runBlocking {
        val opener = tabs.create("personal", "https://example.com/opener")
        val child = tabs.create("personal", "https://example.com/child", parentTabId = opener)
        tabs.create("personal", "https://example.com/neighbor", select = false)
        tabs.close(opener)
        assertFalse(tabs.closePreviewedTab(child, expectedDestinationId = opener))
        assertNull(db.browserDao().tab(child)!!.closedAt)
        assertEquals(child, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
    }
    @Test fun nativePopupIdentityIsPersistedAndCannotOverwriteAnExistingTab() = runBlocking {
        val parent = tabs.create("personal", "https://example.com/opener")
        val child = tabs.create("personal", parentTabId = parent, id = "native-popup")
        assertEquals("native-popup", child)
        assertEquals(parent, db.browserDao().tab(child)!!.parentTabId)
        val before = db.browserDao().tab(child)
        assertTrue(runCatching { tabs.create("personal", "https://example.com/other", id = child) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(before, db.browserDao().tab(child))
        tabs.close(child)
        assertEquals(parent, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
    }
    @Test fun disabledSpacesRestoreOnlyCurrentTabsAndKeepOtherSpacesIntact() = runBlocking {
        val local = tabs.create("personal", "https://example.com/local")
        val hidden = tabs.create("work", "https://example.com/hidden")
        tabs.close(local)
        tabs.close(hidden)
        val savedSpaces = db.browserDao().spaces()
        settings.update { it.copy(selectedSpaceId = "personal", spacesEnabled = false) }
        assertEquals(local, tabs.restoreClosed())
        assertEquals("personal", settings.settings.first().selectedSpaceId)
        assertNotNull(db.browserDao().tab(hidden)!!.closedAt)
        assertNull(tabs.restoreClosed())
        settings.update { it.copy(spacesEnabled = true) }
        assertEquals(savedSpaces.map { it.id }, db.browserDao().spaces().map { it.id })
        assertEquals(hidden, tabs.restoreClosed())
        assertEquals("work", settings.settings.first().selectedSpaceId)
    }

    @Test fun versionOneDatabaseMigratesWithoutLosingTabs() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "back-migration-${System.nanoTime()}.db"
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val schema = org.json.JSONObject(java.io.File("schemas/com.takeruf.nagi.data.room.NagiDatabase/1.json").readText()).getJSONObject("database")
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: org.json.JSONArray()
                for (j in 0 until indices.length()) old.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val queries = schema.getJSONArray("setupQueries")
            for (i in 0 until queries.length()) old.execSQL(queries.getString(i))
            old.execSQL("INSERT INTO spaces VALUES ('personal', 'Personal', 'P', 0, 0, 'saved')")
            old.execSQL("INSERT INTO tabs VALUES ('saved', 'personal', 'https://example.com', 'Saved', NULL, 0, 0, 1, NULL, NULL)")
            old.execSQL("INSERT INTO history VALUES (9, 'https://earlier.test', 'Earlier visit', NULL, 7)")
            old.version = 1
        }
        val migrated = Room.databaseBuilder(context, NagiDatabase::class.java, name).allowMainThreadQueries().build()
        try {
            val saved = migrated.browserDao().tab("saved")!!
            assertEquals("https://example.com", saved.url)
            assertNull(saved.parentTabId)
            assertEquals("saved", migrated.browserDao().spaces().single().activeTabId)
            val history = migrated.browserDao().observeHistoryForSpace("personal").first().single()
            assertEquals(9L, history.id)
            assertEquals("https://earlier.test", history.url)
            assertEquals(7L, history.visitedAt)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
    @Test fun splitPairsMovePinAndRestoreWithTheirLeftRightIdentity() = runBlocking {
        val a = tabs.create("personal", "https://example.com/a", false)
        val b = tabs.create("personal", "https://example.com/b", false)
        val c = tabs.create("personal", "https://example.com/c", false)
        val d = tabs.create("personal", "https://example.com/d", false)
        tabs.pair(a, b); tabs.pair(c, d)
        tabs.dropPair(c, false, b, after = false)
        val order = db.browserDao().tabs("personal").map { it.id }
        assertEquals(listOf(c, d, a, b), order.filter { it in listOf(a, b, c, d) })
        tabs.dropPair(a, true)
        assertTrue(db.browserDao().tab(a)!!.isPinned)
        assertTrue(db.browserDao().tab(b)!!.isPinned)
        assertEquals(b, db.browserDao().tab(a)!!.model().splitRightTabId)
        tabs.select(b)
        val restored = BrowserUiState(workspace.snapshot.first { it.tabs.any { t -> t.id == a && t.isPinned } }, settings.settings.first())
        assertEquals(b, restored.visibleTabs.first { it.id == a }.splitRightTabId)
        tabs.dropPair(a, false, c, after = true)
        assertEquals(listOf(c, d, a, b), db.browserDao().tabs("personal").filter { it.id in listOf(a,b,c,d) }.map { it.id })
        assertFalse(db.browserDao().tab(b)!!.isPinned)
    }
    @Test fun movingOneMemberDetachesWhileMovingPairToSpacePreservesIt() = runBlocking {
        val a = tabs.create("personal", select = false)
        val b = tabs.create("personal", select = false)
        tabs.pair(a, b)
        tabs.drop(b, true)
        assertNull(db.browserDao().tab(a)!!.splitRightTabId)
        tabs.pair(a, b)
        tabs.movePairToSpace(a, "work")
        assertEquals("work", db.browserDao().tab(a)!!.spaceId)
        assertEquals("work", db.browserDao().tab(b)!!.spaceId)
        assertEquals(b, db.browserDao().tab(a)!!.splitRightTabId)
        tabs.close(b)
        assertNull(db.browserDao().tab(a)!!.splitRightTabId)
    }
    @Test fun replacingOnePairMemberKeepsOtherPairsAndInvalidDropDoesNotDetach() = runBlocking {
        val a = tabs.create("personal", select = false)
        val b = tabs.create("personal", select = false)
        val c = tabs.create("personal", select = false)
        val d = tabs.create("personal", select = false)
        val e = tabs.create("personal", select = false)
        tabs.pair(a, b); tabs.pair(c, d)
        tabs.pair(a, e)
        assertEquals(e, db.browserDao().tab(a)!!.splitRightTabId)
        assertEquals(d, db.browserDao().tab(c)!!.splitRightTabId)
        assertNull(db.browserDao().tab(b)!!.splitRightTabId)
        tabs.drop(e, true, "missing")
        assertEquals(e, db.browserDao().tab(a)!!.splitRightTabId)
        tabs.togglePin(e)
        assertTrue(db.browserDao().tab(a)!!.isPinned)
        assertTrue(db.browserDao().tab(e)!!.isPinned)
    }
    @Test fun themeColorSurvivesIndependentSettingsUpdatesAndStoreRecreation() = runBlocking {
        settings.update { it.copy(themeColor = 0xFF3568C0) }
        settings.update { it.copy(theme = ThemeMode.DARK, sidebarWidth = 310f, sidebarCollapsed = true) }
        val saved = SettingsStore(RuntimeEnvironment.getApplication()).settings.first()
        assertEquals(0xFF3568C0, saved.themeColor)
        assertEquals(310f, saved.sidebarWidth)
        assertTrue(saved.sidebarCollapsed)
        assertEquals(ThemeMode.DARK, saved.theme)
    }
    @Test fun seedsEachSpaceWithOneSelectedTabAndEditableEngines() = runBlocking {
        assertEquals(2, db.browserDao().spaces().size)
        assertEquals("lucide:user-round", db.browserDao().spaces().first { it.id == "personal" }.icon)
        assertEquals("lucide:briefcase", db.browserDao().spaces().first { it.id == "work" }.icon)
        assertEquals(com.takeruf.nagi.browser.search.DefaultSearchEngines.all.size, db.browserDao().engines().size)
        assertEquals(11, db.browserDao().engines().size)
        assertTrue(db.browserDao().engines().none { it.id in setOf("github", "scholar", "wikipedia", "youtube") })
        db.browserDao().spaces().forEach { assertNotNull(db.browserDao().tab(it.activeTabId!!)) }
        val engine = db.browserDao().engines().first()
        db.browserDao().putEngine(engine.copy(name = "Edited"))
        workspace.initialize()
        assertEquals("Edited", db.browserDao().engines().first { it.id == engine.id }.name)
    }
    @Test fun siteSearchCanBeAddedManuallyAndUsedAsDefaultAcrossInitialization() = runBlocking {
        val repository = SearchEngineRepository(workspace, settings)
        val custom = SearchEngine("custom-encyclopedia", "My encyclopedia", "wiki",
            "https://en.wikipedia.org/w/index.php?search={query}")
        repository.save(custom)
        repository.setDefault(custom.id)
        workspace.initialize()
        val saved = db.browserDao().engines().map { it.model() }
        assertEquals(custom, saved.first { it.id == custom.id })
        assertEquals(custom.id, settings.settings.first().defaultSearchEngineId)
        for (query in listOf("日本語 history", "wiki 日本語 history")) {
            val resolved = com.takeruf.nagi.browser.search.InputResolver.resolve(query, saved, custom.id)
                as com.takeruf.nagi.browser.search.ResolvedInput.Search
            assertEquals(custom, resolved.engine)
            assertEquals("日本語 history", resolved.query)
        }
    }
    @Test fun upgradesLegacyDefaultSpaceIconsAndPreservesCustomChoices() = runBlocking {
        val dao = db.browserDao()
        val personal = dao.spaces().first { it.id == "personal" }
        val work = dao.spaces().first { it.id == "work" }
        dao.putSpace(personal.copy(icon = "◉"))
        dao.putSpace(work.copy(icon = "▣"))
        dao.putSpace(Space("custom", "Custom", "◉").entity())
        workspace.initialize()
        assertEquals("lucide:user-round", dao.spaces().first { it.id == "personal" }.icon)
        assertEquals("lucide:briefcase", dao.spaces().first { it.id == "work" }.icon)
        assertEquals("◉", dao.spaces().first { it.id == "custom" }.icon)
        assertEquals(personal.activeTabId, dao.spaces().first { it.id == "personal" }.activeTabId)
        dao.putSpace(dao.spaces().first { it.id == "personal" }.copy(icon = "🏠"))
        dao.putSpace(dao.spaces().first { it.id == "work" }.copy(icon = "lucide:cloud"))
        workspace.initialize()
        assertEquals("🏠", dao.spaces().first { it.id == "personal" }.icon)
        assertEquals("lucide:cloud", dao.spaces().first { it.id == "work" }.icon)
    }
    @Test fun closeLastTabCreatesReplacementAndRestoreKeepsSpace() = runBlocking {
        val id = db.browserDao().spaces().first().activeTabId!!
        tabs.updatePage(id, "https://example.com", "Example", null)
        tabs.close(id)
        assertNotNull(db.browserDao().tab(id)!!.closedAt)
        val replacement = db.browserDao().spaces().first().activeTabId!!
        assertNotEquals(id, replacement)
        assertEquals(id, tabs.restoreClosed())
        assertNull(db.browserDao().tab(id)!!.closedAt)
        assertEquals("https://example.com", db.browserDao().tab(id)!!.url)
    }
    @Test fun closingChildReturnsToParentInsteadOfNearestUnrelatedTab() = runBlocking {
        val parent = db.browserDao().spaces().first { it.id == "personal" }.activeTabId!!
        tabs.create("personal", "https://unrelated.com", select = false)
        val child = tabs.create("personal", "https://child.com")
        assertEquals(parent, db.browserDao().tab(child)!!.parentTabId)
        tabs.close(child)
        assertEquals(parent, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
    }
    @Test fun explicitOpenerOverridesSelectedTabAndNestedChildrenReturnInOrder() = runBlocking {
        val parent = tabs.create("personal", "https://parent.com", select = false)
        val child = tabs.create("personal", "https://child.com", parentTabId = parent)
        val grandchild = tabs.create("personal", "https://grandchild.com", parentTabId = child)
        tabs.close(grandchild, selectNext = true)
        assertEquals(child, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
        tabs.close(child, selectNext = true)
        assertEquals(parent, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
    }
    @Test fun backFromUnselectedSplitTabSelectsItsParent() = runBlocking {
        val parent = db.browserDao().spaces().first { it.id == "personal" }.activeTabId!!
        val child = tabs.create("personal", "https://child.com", select = false, parentTabId = parent)
        tabs.create("personal", "https://selected.com")
        tabs.close(child, selectNext = true)
        assertEquals(parent, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
    }
    @Test fun closedOrMovedParentFallsBackToRemainingTabInSameSpace() = runBlocking {
        val parent = db.browserDao().spaces().first { it.id == "personal" }.activeTabId!!
        val fallback = tabs.create("personal", "https://fallback.com", select = false)
        val child = tabs.create("personal", "https://child.com", parentTabId = parent)
        tabs.close(parent)
        tabs.close(child, selectNext = true)
        assertEquals(fallback, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
        val movedChild = tabs.create("personal", "https://child.com", parentTabId = fallback)
        tabs.moveToSpace(fallback, "work")
        tabs.close(movedChild, selectNext = true)
        val selected = db.browserDao().spaces().first { it.id == "personal" }.activeTabId!!
        assertEquals("personal", db.browserDao().tab(selected)!!.spaceId)
        assertNotEquals(fallback, selected)
    }
    @Test fun reorderAndMoveArePersistentAndRepairOldSpaceSelection() = runBlocking {
        val first = db.browserDao().spaces().first().activeTabId!!
        val second = tabs.create("personal", "https://second.com")
        tabs.reorder(second, first)
        assertEquals(second, db.browserDao().tabs("personal").first { it.closedAt == null }.id)
        tabs.moveToSpace(second, "work")
        assertEquals("work", db.browserDao().tab(second)!!.spaceId)
        assertNotEquals(second, db.browserDao().spaces().first { it.id == "personal" }.activeTabId)
    }
    @Test fun deletingSpaceCascadesButNeverDeletesFinalSpace() = runBlocking {
        val id = db.browserDao().spaces().first().activeTabId!!
        spaces.delete("personal")
        assertNull(db.browserDao().tab(id))
        assertTrue(db.browserDao().observeBookmarks().first().none { it.spaceId == "personal" })
        assertEquals("work", settings.settings.first().selectedSpaceId)
        try { spaces.delete("work"); fail("Expected final-space protection") } catch (_: IllegalArgumentException) { }
    }
    @Test fun launchWithoutRestorePreservesPinnedTabsAndClosesNormalTabs() = runBlocking {
        val pinned = db.browserDao().spaces().first().activeTabId!!
        tabs.togglePin(pinned)
        val normal = tabs.create("personal", "https://normal.com")
        settings.update { it.copy(restoreTabs = false) }
        workspace.initialize()
        assertNull(db.browserDao().tab(pinned)!!.closedAt)
        assertNotNull(db.browserDao().tab(normal)!!.closedAt)
        assertEquals(pinned, db.browserDao().spaces().first().activeTabId)
    }
    @Test fun archiveNeverHidesPinnedOrSelectedTabs() = runBlocking {
        val selected = db.browserDao().spaces().first().activeTabId!!
        val pinned = tabs.create("personal", select = false); tabs.togglePin(pinned)
        val old = tabs.create("personal", select = false)
        listOf(selected, pinned, old).forEach { db.browserDao().putTab(db.browserDao().tab(it)!!.copy(lastAccessedAt = 1)) }
        settings.update { it.copy(archivePeriod = ArchivePeriod.DAY) }; tabs.archiveNow()
        assertNull(db.browserDao().tab(selected)!!.archivedAt); assertNull(db.browserDao().tab(pinned)!!.archivedAt)
        assertNotNull(db.browserDao().tab(old)!!.archivedAt)
        tabs.select(old); assertNull(db.browserDao().tab(old)!!.archivedAt)
    }
    @Test fun deletingDefaultEngineSelectsRemainingEngineAndRejectsDuplicateKeywords() = runBlocking {
        val engines = SearchEngineRepository(workspace, settings)
        engines.delete("google")
        assertNotEquals("google", settings.settings.first().defaultSearchEngineId)
        try { engines.save(SearchEngine("custom", "Test", "ddg", "https://example.com/?q={query}")); fail("Expected uniqueness validation") }
        catch (_: IllegalArgumentException) { }
    }
    @Test fun favoritesAreGlobalAndSeparateFromBookmarks() = runBlocking {
        val library = LibraryRepository(workspace)
        val tab = BrowserTab("sample", "work", "https://example.com", "Example")
        library.addBookmark(tab, true); library.addBookmark(tab, false)
        val saved = db.browserDao().observeBookmarks().first().filter { it.url == tab.url }
        assertEquals(2, saved.size)
        assertNull(saved.first { it.isFavorite }.spaceId)
        assertNull(saved.first { !it.isFavorite }.spaceId)
    }
    @Test fun dropChangesSectionAndUsesExplicitInsertionSide() = runBlocking {
        val a = db.browserDao().spaces().first().activeTabId!!
        val b = tabs.create("personal", "https://b.com", select = false)
        val c = tabs.create("personal", "https://c.com", select = false)
        tabs.drop(a, false, c, after = true)
        assertEquals(listOf(b, c, a), db.browserDao().tabs("personal").filter { it.closedAt == null }.map { it.id })
        tabs.drop(c, true)
        tabs.drop(a, true, c, after = false)
        assertEquals(listOf(a, c), db.browserDao().tabs("personal").filter { it.isPinned }.map { it.id })
        tabs.drop(a, false, b, after = false)
        assertFalse(db.browserDao().tab(a)!!.isPinned)
        assertEquals(listOf(a, b), db.browserDao().tabs("personal").filter { !it.isPinned && it.closedAt == null }.map { it.id })
        val before = db.browserDao().tabs("personal")
        tabs.drop(a, false, "deleted-target")
        assertEquals(before, db.browserDao().tabs("personal"))
    }
    @Test fun favoriteDragRoundTripIsPersistentAndShared() = runBlocking {
        val a = tabs.create("personal", "https://a.com")
        tabs.updatePage(a, "https://a.com", "Alpha", null)
        tabs.moveToFavorite(a)
        assertNotNull(db.browserDao().tab(a)!!.closedAt)
        val favorite = db.browserDao().observeBookmarks().first().first { it.title == "Alpha" }
        assertNull(favorite.spaceId)
        val first = db.browserDao().observeBookmarks().first().first { it.isFavorite }.id
        tabs.reorderFavorite(favorite.id, first, false)
        assertEquals(favorite.id, db.browserDao().observeBookmarks().first().first().id)
        tabs.dropFavorite(favorite.id, "work", true, null, false)
        val restored = db.browserDao().tabs("work").first { it.url == "https://a.com" }
        assertTrue(restored.isPinned); assertEquals("Alpha", restored.title)
        assertTrue(db.browserDao().observeBookmarks().first().none { it.id == favorite.id })
    }
    @Test fun reloadingPinnedTabKeepsIconUntilNewIconArrivesButNavigationClearsIt() = runBlocking {
        val id = tabs.create("personal", "https://example.com")
        tabs.togglePin(id)
        tabs.updatePage(id, "https://example.com", "Example", "/saved/icon.png")
        tabs.updatePage(id, "https://example.com", "Reloading", null)
        assertEquals("/saved/icon.png", db.browserDao().tab(id)!!.faviconUrl)
        tabs.updatePage(id, "https://other.example", "Other", null)
        assertNull(db.browserDao().tab(id)!!.faviconUrl)
    }
    @Test fun lateIconUpdatesExistingFavoritesAndBookmarksWithoutChangingTitles() = runBlocking {
        val library = LibraryRepository(workspace)
        val id = tabs.create("personal", "https://example.com")
        library.addBookmark(BrowserTab(id, "personal", "https://example.com", "Custom title"), true)
        library.addBookmark(BrowserTab(id, "personal", "https://example.com/", "Bookmark title"), false)
        library.addBookmark(BrowserTab(id, "personal", "https://other.example", "Other"), false)
        tabs.updatePage(id, "https://example.com/", "Page title", "/saved/icon.png")
        val saved = db.browserDao().observeBookmarks().first()
        assertEquals("/saved/icon.png", saved.first { it.title == "Custom title" }.faviconUrl)
        assertEquals("/saved/icon.png", saved.first { it.title == "Bookmark title" }.faviconUrl)
        assertNull(saved.first { it.title == "Other" }.faviconUrl)
        tabs.updatePage(id, "https://example.com/", "Reloading", null)
        assertEquals("/saved/icon.png", db.browserDao().observeBookmarks().first().first { it.title == "Custom title" }.faviconUrl)
    }
    @Test fun deletedBaiduIsNotReseededOnLaunch() = runBlocking {
        SearchEngineRepository(workspace, settings).delete("baidu")
        workspace.initialize()
        assertTrue(db.browserDao().engines().none { it.id == "baidu" })
    }

}
