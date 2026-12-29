package com.takeruf.nagi.data.room

/** Bind every tab operation to one workspace, including callbacks from old WebViews. */
class WindowDao(private val raw: BrowserDao, private val windowId: Int) : SharedBrowserDao by raw {
    fun observeSpaces() = raw.observeSpaces(windowId)
    fun observeTabs() = raw.observeTabs(windowId)
    suspend fun deleteSpace(id: String) = raw.deleteSpace(id)
    suspend fun spaces() = raw.spaces(windowId)
    suspend fun tab(id: String) = raw.tab(id, windowId)
    suspend fun hasTab(id: String) = raw.hasTab(id)
    suspend fun tabs(spaceId: String) = raw.tabs(spaceId, windowId)
    suspend fun lastClosed() = raw.lastClosed(windowId)
    suspend fun putTab(tab: TabEntity) = raw.putTab(tab.copy(windowId = windowId))
    suspend fun touchTab(id: String, now: Long) = raw.touchTab(id, now, windowId)
    suspend fun updatePage(id: String, url: String, title: String, favicon: String?) =
        raw.updatePage(id, url, title, favicon, windowId)
    suspend fun trimClosedTabs() = raw.trimClosedTabs(windowId)
    suspend fun archiveInactive(before: Long, now: Long, protectedIds: List<String> = emptyList()) =
        raw.archiveInactive(before, now, protectedIds, windowId)

    // Repository callers perform read-modify-write in a Room transaction.
    suspend fun putSpace(space: SpaceEntity) {
        if (windowId == 0) return raw.putSpace(space)
        val primary = raw.spaces().firstOrNull { it.id == space.id }
        val shared = space.copy(activeTabId = primary?.activeTabId)
        if (primary != shared) raw.putSpace(shared)
        raw.putWindowSpace(WindowSpaceEntity(windowId, space.id, space.activeTabId))
    }
}
