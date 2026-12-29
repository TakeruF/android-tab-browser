package com.takeruf.nagi

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.KeyEvent
import android.webkit.WebView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.takeruf.nagi.browser.privacy.PrivateProfiles
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class MultiWindowUiTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun main(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private suspend fun awaitWindow(match: (MainActivity) -> Boolean): MainActivity = withTimeout(20_000) {
        var result: MainActivity? = null
        while (result == null) {
            main {
                result = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<MainActivity>().firstOrNull { !it.isFinishing && !it.isDestroyed && match(it) }
            }
            if (result == null) delay(100)
        }
        requireNotNull(result)
    }

    private fun MainActivity.loaded(url: String) =
        findViewById<WebView>(R.id.browser_web_view)?.let { it.url == url && it.progress == 100 } == true

    @Test fun twoRealTasksKeepPagesAndPrivateSessionsIndependentAcrossRecreationAndClose() = runBlocking {
        FixtureServer().use { server ->
            val original = instrumentation.startActivitySync(Intent(instrumentation.targetContext,
                MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            val app = original.application as NagiApplication
            val manifest = app.packageManager.getActivityInfo(original.componentName, 0)
            assertEquals(if (Build.VERSION.SDK_INT >= 31) ActivityInfo.LAUNCH_SINGLE_INSTANCE_PER_TASK
                else ActivityInfo.LAUNCH_SINGLE_TASK, manifest.launchMode)
            val first = original.browserContainer
            val firstUrl = server.origin + "/privacy?window-one"
            val secondUrl = server.origin + "/privacy?window-two"
            val firstId = first.tabs.create("personal", firstUrl)
            first.spaces.select("personal")
            var second: MainActivity? = null
            try {
                awaitWindow { it === original && it.loaded(firstUrl) }
                main {
                    assertTrue(original.window.callback.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN,
                        KeyEvent.KEYCODE_N, 0, KeyEvent.META_CTRL_ON)))
                }
                val extra = awaitWindow { it.taskId != original.taskId && !it.isPrivateBrowsing }
                second = extra
                val taskId = extra.taskId
                val other = extra.browserContainer
                assertTrue(app.liveTaskIds().containsAll(listOf(original.taskId, taskId)))
                assertNotSame(first, other)
                assertSame(first.database, other.database)
                other.workspace.ready.await()
                assertNull(other.workspace.dao.tab(firstId))
                other.spaces.select("work")
                val secondId = other.tabs.create("work", secondUrl)
                awaitWindow { it === extra && it.loaded(secondUrl) }
                assertEquals("personal", first.settings.settings.first().selectedSpaceId)
                assertNull(first.workspace.dao.tab(secondId))
                main { extra.recreate() }
                val recreated = awaitWindow { it !== extra && it.taskId == taskId && it.loaded(secondUrl) }
                second = recreated
                assertSame(other, recreated.browserContainer)
                if (PrivateProfiles.supported()) main {
                    val a = app.privateWorkspaces.acquire(original.taskId)
                    val b = app.privateWorkspaces.acquire(taskId)
                    assertNotEquals(a.privateProfileName, b.privateProfileName)
                    app.privateWorkspaces.close(taskId)
                    assertSame(a, app.privateWorkspaces.acquire(original.taskId))
                    app.privateWorkspaces.close(original.taskId)
                }
                main { recreated.finishAndRemoveTask() }
                second = null
                awaitWindow { it === original && it.loaded(firstUrl) }
                withTimeout(15_000) {
                    app.container.workspace.dao.observeTabs().first { rows -> rows.any { it.id == secondId } }
                }
                assertEquals(firstId, first.workspace.dao.spaces().first { it.id == "personal" }.activeTabId)
                app.container.tabs.close(secondId)
            } finally {
                first.tabs.close(firstId)
                main { second?.finishAndRemoveTask(); original.finishAndRemoveTask() }
            }
        }
    }
}
