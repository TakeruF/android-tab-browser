package com.takeruf.nagi

import android.app.Application
import androidx.room.Room
import com.takeruf.nagi.browser.privacy.MemoryPreferences
import com.takeruf.nagi.data.datastore.SettingsStore
import com.takeruf.nagi.data.repository.*
import com.takeruf.nagi.data.room.NagiDatabase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class WindowWorkspaceTest {
    @Test fun independentSelectionSplitAndRestoreWithSharedLibraryAndSafeMerge() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val prefs = MemoryPreferences()
        val db = Room.inMemoryDatabaseBuilder(context, NagiDatabase::class.java).build()
        val first = SettingsStore(context, prefs)
        val second = SettingsStore(context, prefs, 42)
        val primary = WorkspaceRepository(db, first)
        val other = WorkspaceRepository(db, second, 42)
        try {
            primary.initialize()
            second.initializeWindow()
            other.initializeWindow(primary)
            val tabs = TabRepository(primary, first)
            val extra = TabRepository(other, second)
            val original = tabs.create("personal", "https://one.test")
            val left = extra.create("personal", "https://left.test")
            val right = extra.create("personal", "https://right.test")
            extra.pair(left, right)
            extra.select(left)
            extra.close(original)
            tabs.updatePage(left, "https://wrong.test", "wrong", null)
            assertNull(primary.dao.tab(left))
            assertEquals("https://left.test", other.dao.tab(left)!!.url)
            assertNull(primary.dao.tab(original)!!.closedAt)
            assertEquals(original, primary.dao.spaces().first().activeTabId)
            assertEquals(left, other.dao.spaces().first().activeTabId)
            assertTrue(runCatching { extra.create("personal", id = original) }.isFailure)
            val closed = extra.create("work", "https://closed.test")
            extra.close(closed)
            assertNull(tabs.restoreClosed())
            assertEquals(closed, extra.restoreClosed())
            second.update { it.copy(selectedSpaceId = "work", sidebarWidth = 310f, desktopDefault = false) }
            assertEquals("personal", first.settings.first().selectedSpaceId)
            assertNotEquals(310f, first.settings.first().sidebarWidth)
            assertFalse(first.settings.first().desktopDefault)
            val reopened = WorkspaceRepository(db, second, 42)
            reopened.initializeWindow(primary)
            assertEquals(left, reopened.dao.spaces().first().activeTabId)
            assertEquals(right, reopened.dao.tab(left)!!.splitRightTabId)
            val observer = launch(Dispatchers.IO) { primary.observeSpaceChanges() }
            try {
                val spaces = SpaceRepository(other, second, extra)
                spaces.create("Shared")
                val id = second.settings.first().selectedSpaceId
                withTimeout(5_000) { primary.dao.observeTabs().first { rows -> rows.any { it.spaceId == id } } }
                assertNotEquals(other.dao.tabs(id).single().id, primary.dao.tabs(id).single().id)
                spaces.delete(id)
                assertTrue(primary.dao.tabs(id).isEmpty())
            } finally { observer.cancelAndJoin() }
            primary.mergeWindow(42)
            primary.mergeWindow(42)
            assertTrue(other.dao.observeTabs().first().isEmpty())
            assertEquals(original, primary.dao.spaces().first().activeTabId)
            assertEquals(right, primary.dao.tab(left)!!.splitRightTabId)
            assertEquals(1, primary.dao.tabs("personal").count { it.id == left })
            extra.updatePage(left, "https://late.test", "late", null)
            assertEquals("https://left.test", primary.dao.tab(left)!!.url)
        } finally { db.close() }
    }
}
