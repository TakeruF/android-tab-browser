package com.takeruf.nagi

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.takeruf.nagi.data.room.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SearchHistoryMigrationTest {
    @Test fun versionFourUpgradePreservesWorkspaceAndPersistsNewSearchesAfterReopen() = verifyUpgrade(4)
    @Test fun versionFiveKeepsExistingTabsInPrimaryWindow() = verifyUpgrade(5)

    private fun verifyUpgrade(version: Int) = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val name = "search-history-migration-${System.nanoTime()}.db"
        val file = context.getDatabasePath(name)
        file.parentFile!!.mkdirs()
        val schema = JSONObject(File("schemas/com.takeruf.nagi.data.room.NagiDatabase/$version.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val tables = schema.getJSONArray("entities")
            for (i in 0 until tables.length()) {
                val entity = tables.getJSONObject(i)
                val table = entity.getString("tableName")
                old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: JSONArray()
                for (j in 0 until indices.length()) old.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) old.execSQL(setup.getString(i))
            old.execSQL("INSERT INTO spaces VALUES ('personal','My space','lucide:user-round',123,0,'kept-tab')")
            old.execSQL("INSERT INTO tabs (id,spaceId,url,title,isPinned,position,lastAccessedAt) VALUES ('kept-tab','personal','https://kept.test/','Keep this tab',1,0,12)")
            old.execSQL("INSERT INTO history VALUES (42,'https://kept.test/','Keep this visit',NULL,1234,'personal')")
            old.execSQL("INSERT INTO bookmarks VALUES ('kept-favorite','https://favorite.test/','Keep favorite',NULL,NULL,1,10)")
            old.execSQL("INSERT INTO search_engines VALUES ('custom','Custom','custom','https://search.test/?q={query}',NULL)")
            old.version = version
        }
        var db = Room.databaseBuilder(context, NagiDatabase::class.java, name).build()
        try {
            val dao = db.browserDao()
            assertEquals("Keep this visit", dao.observeHistory().first().single().title)
            assertEquals(42L, dao.observeHistory().first().single().id)
            assertEquals("kept-tab", dao.spaces().single().activeTabId)
            assertTrue(dao.tab("kept-tab")!!.isPinned)
            assertEquals("Keep favorite", dao.observeBookmarks().first().single().title)
            assertEquals("custom", dao.engines().single().id)
            assertTrue(dao.observeSearchHistoryForSpace("personal").first().isEmpty())
            assertEquals(6, db.openHelper.readableDatabase.version)
            assertEquals(0, dao.tab("kept-tab")!!.windowId)
            assertNull(dao.tab("kept-tab", windowId = 7))
            dao.putSearchHistory(SearchHistoryEntity("日本語", "https://search.test/?q=ja", "personal", 2000))
            db.close()
            db = Room.databaseBuilder(context, NagiDatabase::class.java, name).build()
            assertEquals("日本語", db.browserDao().observeSearchHistoryForSpace("personal").first().single().query)
            assertEquals("Keep this visit", db.browserDao().observeHistory().first().single().title)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
