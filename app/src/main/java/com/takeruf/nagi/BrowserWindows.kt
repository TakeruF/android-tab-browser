package com.takeruf.nagi

import android.app.ActivityManager
import android.content.Context
import androidx.core.content.edit
import com.takeruf.nagi.data.datastore.SettingsStore
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// persistentId survives process death, including tasks that are currently only in Recents.
@Suppress("DEPRECATION")
internal fun Context.liveTaskIds(): Set<Int> =
    getSystemService(ActivityManager::class.java).appTasks.map { it.taskInfo.persistentId }.toSet()

/** Main-thread task registry. Slot zero always owns the pre-multi-window workspace. */
class BrowserWindows(private val app: NagiApplication) {
    private val prefs = app.getSharedPreferences("browser_windows", Context.MODE_PRIVATE)
    private val tasks = prefs.all.mapKeys { it.key.toInt() }.mapValues { it.value as Int }.toMutableMap()
    private val secondary = mutableMapOf<Int, AppContainer>()

    fun acquire(taskId: Int): AppContainer {
        prune(taskId)
        val slot = tasks.getOrPut(taskId) {
            val id = if (0 in tasks.values) taskId else 0
            prefs.edit { putInt(taskId.toString(), id) }
            id
        }
        if (slot == 0) return app.container
        return secondary.getOrPut(slot) { AppContainer(app, primary = app.container, windowId = slot) }
    }

    fun prune(current: Int? = null) {
        val live = app.liveTaskIds() + listOfNotNull(current)
        (tasks.keys - live).forEach { close(it) }
        app.privateWorkspaces.prune(live)
    }

    fun close(taskId: Int) {
        app.privateWorkspaces.close(taskId)
        val slot = tasks.remove(taskId) ?: return
        if (slot == 0) {
            prefs.edit { remove(taskId.toString()) }
            return
        }
        secondary.remove(slot)?.scope?.cancel()
        // Leave the mapping until commit so process death can retry the merge.
        app.container.scope.launch {
            app.container.workspace.mergeWindow(slot)
            SettingsStore(app, windowId = slot).clearWindow()
            prefs.edit { remove(taskId.toString()) }
        }
    }
}
