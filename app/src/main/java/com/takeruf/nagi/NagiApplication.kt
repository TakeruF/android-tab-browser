package com.takeruf.nagi

import android.app.Application
import androidx.room.Room
import com.takeruf.nagi.updates.AppUpdates
import com.takeruf.nagi.browser.privacy.PrivateWorkspaces
import com.takeruf.nagi.browser.privacy.PrivateProfiles
import com.takeruf.nagi.browser.privacy.MemoryPreferences
import com.takeruf.nagi.browser.newtab.NewTabPhotoStore
import com.takeruf.nagi.browser.engine.SiteDisplayModeStore
import com.takeruf.nagi.browser.blocking.AdBlocker
import com.takeruf.nagi.data.datastore.SettingsStore
import com.takeruf.nagi.data.repository.*
import com.takeruf.nagi.data.room.NagiDatabase
import com.takeruf.nagi.data.room.model
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.takeruf.nagi.browser.search.AndroidSearchRegion
import com.takeruf.nagi.browser.search.RegionalSearchDefaults

class NagiApplication : Application() {
    lateinit var container: AppContainer
        private set
    val windows by lazy { BrowserWindows(this) }
    val privateWorkspaces by lazy { PrivateWorkspaces(this) }
    override fun onCreate() {
        super.onCreate()
        PrivateProfiles.removeStaleProfiles()
        container = AppContainer(this)
    }
}

class AppContainer(application: Application, val privateProfileName: String? = null,
    initialSettings: SettingsStore? = null,
    sharedBlocker: AdBlocker? = null,
    privateDefaultsSource: WorkspaceRepository? = null,
    primary: AppContainer? = null, windowId: Int = 0) {
    init {
        require((primary == null && windowId == 0) ||
            (primary != null && !primary.isPrivate && privateProfileName == null && windowId > 0))
    }
    val isPrivate: Boolean get() = privateProfileName != null
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Keep the existing database filename so installed Nagi builds retain their data.
    val database: NagiDatabase = primary?.database ?: if (isPrivate)
        Room.inMemoryDatabaseBuilder(application, NagiDatabase::class.java).build()
    else Room.databaseBuilder(application, NagiDatabase::class.java, "orbit.db").build()
    val settings = if (isPrivate) SettingsStore(application, MemoryPreferences())
        else SettingsStore(application, windowId = windowId)
    // Private folder changes must keep any grant still selected by the normal workspace.
    val normalSettings = if (isPrivate) initialSettings else settings
    val siteDisplayModes: SiteDisplayModeStore = primary?.siteDisplayModes ?: SiteDisplayModeStore(application, inMemory = isPrivate)
    val adBlocker: AdBlocker = primary?.adBlocker ?: sharedBlocker ?: AdBlocker(application, scope)
    val workspace = WorkspaceRepository(database, settings, windowId)
    val tabs = TabRepository(workspace, settings)
    val spaces = SpaceRepository(workspace, settings, tabs)
    val library = LibraryRepository(workspace)
    val engines = SearchEngineRepository(workspace, settings)
    val newTabPhotos = NewTabPhotoStore(application)
    val updates: AppUpdates = primary?.updates ?: AppUpdates(application, scope)
    private val region = AndroidSearchRegion(application)
    val regionalSearch: RegionalSearchDefaults = primary?.regionalSearch ?:
        RegionalSearchDefaults(workspace, settings, region::lookup, region::fallback)
    init {
        scope.launch {
            try {
                if (primary != null) {
                    settings.initializeWindow()
                    workspace.initializeWindow(primary.workspace)
                } else {
                    initializeDefaults(initialSettings, privateDefaultsSource)
                }
                if (!isPrivate) {
                    tabs.archiveNow()
                    if (primary == null) launch { runCatching { regionalSearch.refresh() } }
                    workspace.observeSpaceChanges()
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                workspace.ready.completeExceptionally(error)
            }
        }
    }

    private suspend fun initializeDefaults(initialSettings: SettingsStore?, privateDefaultsSource: WorkspaceRepository?) {
        if (isPrivate && initialSettings != null) {
            val initial = initialSettings.settings.first()
            settings.update { initial.copy(selectedSpaceId = "personal", automaticSearchRegion = false,
                restoreTabs = false, autoVideoPip = false, videoPopups = false) }
        }
        val defaults = privateDefaultsSource?.takeIf { isPrivate }
        defaults?.ready?.await()
        val initialEngines = defaults?.dao?.engines()?.map { it.model() }
        val initialFavorites = defaults?.dao?.observeBookmarks()?.first()
            ?.filter { it.isFavorite }?.map { it.model() }
        workspace.initialize(initialEngines, initialFavorites)
    }

    fun closePrivateWorkspace() {
        check(isPrivate)
        scope.cancel()
        database.close()
    }
}
