package com.takeruf.nagi.browser.privacy

import com.takeruf.nagi.liveTaskIds
import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.takeruf.nagi.AppContainer
import com.takeruf.nagi.NagiApplication

/** Task-owned memory, independent of PrivateActivity's ViewModel/Back lifetime. Main thread only. */
class PrivateWorkspaces(private val application: NagiApplication) {
    private val workspaces = mutableMapOf<Int, AppContainer>()
    private val activities = java.util.WeakHashMap<com.takeruf.nagi.PrivateActivity, Int>()

    private val retiring = mutableMapOf<AppContainer, MutableSet<com.takeruf.nagi.PrivateActivity>>()

    fun attach(activity: com.takeruf.nagi.PrivateActivity) { activities[activity] = activity.taskId }
    fun detach(activity: com.takeruf.nagi.PrivateActivity) {
        activities.remove(activity)
        retiring.toMap().forEach { (container, owners) ->
            owners.remove(activity)
            if (owners.isEmpty()) {
                retiring.remove(container)
                dispose(container)
            }
        }
    }

    private fun dispose(container: AppContainer) {
        container.closePrivateWorkspace()
        PrivateProfiles.clear(container.privateProfileName!!)
    }

    fun acquire(taskId: Int): AppContainer {
        prune(application.liveTaskIds() + taskId)
        val normal = application.container
        val workspace = workspaces.getOrPut(taskId) {
            AppContainer(application, PrivateProfiles.create(), normal.settings, normal.adBlocker, normal.workspace)
        }
        application.startService(Intent(application, PrivateTaskService::class.java))
        return workspace
    }

    fun prune(live: Set<Int>) = (workspaces.keys - live).forEach { close(it) }
    fun close() = prune(emptySet())

    fun close(taskId: Int) {
        val old = workspaces.remove(taskId) ?: return
        val owners = activities.filterValues { it == taskId }.keys.toMutableSet()
        if (owners.isNotEmpty()) retiring[old] = owners
        owners.toList().forEach {
            it.disposeSessions?.invoke()
            it.disposeSessions = null
            it.finish()
        }
        owners.forEach { activities.remove(it) }
        if (workspaces.isEmpty()) application.stopService(Intent(application, PrivateTaskService::class.java))
        // Active observers must be gone before Room closes; WebViews are disposed above.
        if (owners.isEmpty()) dispose(old)
    }
}

/** No foreground notification or process keepalive; observes removal from Recents. */
class PrivateTaskService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_NOT_STICKY
    override fun onTaskRemoved(rootIntent: Intent?) {
        (application as NagiApplication).windows.prune()
    }
}
