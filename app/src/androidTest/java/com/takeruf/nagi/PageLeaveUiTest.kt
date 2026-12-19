package com.takeruf.nagi

import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.BackEventCompat
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.domain.model.ThemeMode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.junit.*
import org.junit.Assert.*
import java.io.File

@OptIn(ExperimentalTestApi::class)
class PageLeaveUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var server: FixtureServer
    private lateinit var container: AppContainer
    private lateinit var spaceId: String
    private lateinit var tabId: String
    private lateinit var web: WebView
    private var peerId: String? = null
    private fun main(block: () -> Unit) = instrumentation.runOnMainSync(block)
    private fun views(view: View): List<View> = listOf(view) + if (view is ViewGroup)
        (0 until view.childCount).flatMap { views(view.getChildAt(it)) } else emptyList()
    private fun js(script: String): String {
        val reply = CompletableDeferred<String>()
        main { web.evaluateJavascript(script) { reply.complete(it) } }
        return runBlocking { withTimeout(5_000) { reply.await() } }
    }
    private fun tab() = runBlocking { container.workspace.dao.tab(tabId)!! }
    private fun ready(path: String) {
        compose.waitUntil(15_000) { tab().url == server.origin + path && tab().title == if (path == "/leave") "Leave source" else "Origin" }
        compose.waitUntil(10_000) {
            main { views(compose.activity.window.decorView).filterIsInstance<WebView>()
                .firstOrNull { it.url == server.origin + path }?.let { web = it } }
            ::web.isInitialized && js("document.readyState") == "\"complete\""
        }
        val painted = CompletableDeferred<Unit>()
        main { web.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) { painted.complete(Unit) }
        }) }
        runBlocking { withTimeout(5_000) { painted.await() } }
        SystemClock.sleep(120)
    }
    private fun tap(id: String) {
        val rect = JSONArray(js("(()=>{const r=document.getElementById('$id').getBoundingClientRect();return [r.x+r.width/2,r.y+r.height/2]})()"))
        main {
            val x = (rect.getDouble(0) * web.scale).toFloat(); val y = (rect.getDouble(1) * web.scale).toFloat()
            val time = SystemClock.uptimeMillis()
            for ((action, offset) in listOf(MotionEvent.ACTION_DOWN to 0L, MotionEvent.ACTION_UP to 60L)) {
                val event = MotionEvent.obtain(time, time + offset, action, x, y, 0)
                try { web.dispatchTouchEvent(event) } finally { event.recycle() }
            }
        }
    }
    @Before fun setup() {
        server = FixtureServer(pages = mapOf(
            "/origin" to "<!doctype html><title>Origin</title><meta name='viewport' content='width=device-width,initial-scale=1'><a id='source' href='/leave'>Edit page</a>",
            "/peer" to "<!doctype html><title>Peer</title><h1>Other Split pane</h1>",
            "/leave" to """<!doctype html><title>Leave source</title><meta name='viewport' content='width=device-width,initial-scale=1'>
                <body style='background:#d9ebff;font:22px sans-serif;padding:20px'>
                <h1>Draft source</h1><textarea id='draft' style='width:90%;height:100px'></textarea>
                <button id='arm' onclick="document.getElementById('draft').value='Unsent 日本語 draft';window.draftToken='live';window.onbeforeunload=e=>{e.preventDefault();e.returnValue=''};document.title='Armed'">Edit draft</button>
                <a id='next' href='/two'>Leave</a></body>""".trimIndent()))
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            container.settings.update { BrowserSettings(automaticSearchRegion = false,
                theme = if (InstrumentationRegistry.getArguments().getString("leaveDark") == "true") ThemeMode.DARK else ThemeMode.LIGHT) }
            container.spaces.create("Page leave QA ${System.nanoTime()}")
            spaceId = container.settings.settings.first().selectedSpaceId
            tabId = container.tabs.create(spaceId, "${server.origin}/origin")
            if (InstrumentationRegistry.getArguments().getString("leaveSplit") == "true") {
                peerId = container.tabs.create(spaceId, "${server.origin}/peer", select = false)
                container.tabs.pair(tabId, peerId!!)
            }
        }
        ready("/origin")
        tap("source"); ready("/leave"); tap("arm")
        compose.waitUntil(5_000) { tab().title == "Armed" }
    }
    @After fun cleanup() {
        compose.onAllNodesWithTag("page-leave-stay").fetchSemanticsNodes().firstOrNull()?.let {
            compose.onNodeWithTag("page-leave-stay").performClick()
        }
        if (::spaceId.isInitialized) runBlocking { container.spaces.delete(spaceId) }
        if (::server.isInitialized) server.close()
    }
    private fun pending(name: String) {
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("page-leave-dialog").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("page-leave-stay").assertIsDisplayed()
        compose.onNodeWithTag("page-leave-confirm").assertIsDisplayed()
        compose.onNodeWithText(server.origin).assertIsDisplayed()
        SystemClock.sleep(300)
        // Both getUrl() and the history index can expose a pending native target.
        // Assert the displayed surface/Room URL and verify the actual DOM after Stay.
        main { assertTrue(web.isShown); assertEquals(0f, web.translationX, 0.1f) }
        assertEquals("${server.origin}/leave", tab().url)
        assertEquals(0, server.requests.count { it.path == "/two" })
        peerId?.let { id -> assertEquals(id, tab().splitRightTabId) }
        compose.onNodeWithTag("history-back-preview").assertDoesNotExist()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.getExternalFilesDir(null), "page-leave-$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
    private fun preserved() {
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("page-leave-dialog").fetchSemanticsNodes().isEmpty() }
        assertEquals("\"Unsent 日本語 draft\"", js("document.getElementById('draft').value"))
        assertEquals("\"live\"", js("window.draftToken"))
        assertEquals("\"${server.origin}/leave\"", js("location.href"))
        assertEquals("${server.origin}/leave", tab().url)
        peerId?.let { id -> assertEquals("${server.origin}/peer", runBlocking { container.workspace.dao.tab(id)!!.url }) }
    }
    @Test fun pageLinkWaitsForExplicitChoiceAndCancellationKeepsDraft() {
        tap("next"); pending("link")
        compose.onNodeWithTag("page-leave-stay").performClick(); preserved()
        tap("next"); pending("link-confirm")
        compose.onNodeWithTag("page-leave-confirm").performClick()
        compose.waitUntil(15_000) { tab().url == "${server.origin}/two" && tab().title == "Fixture Two" }
    }
    @Test fun addressNavigationDoesNotPersistTargetBeforeConfirmation() {
        compose.onNodeWithTag("url-drop-$tabId").performClick()
        compose.onNodeWithTag("command-input").performTextReplacement("${server.origin}/two")
        compose.onNodeWithTag("command-input").performImeAction()
        pending("address")
        compose.onNodeWithTag("page-leave-stay").performClick(); preserved()
    }
    @Test fun homeShortcutsRespectStayAndLeave() {
        fun press(code: Int, modifiers: Int) {
            val now = SystemClock.uptimeMillis()
            for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                instrumentation.sendKeySync(KeyEvent(now, now, action, code, 0, modifiers))
            }
        }
        press(KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_ALT_ON)
        pending("alt-home")
        compose.onNodeWithTag("page-leave-stay").performClick()
        preserved()
        compose.waitUntil(5_000) { compose.activity.hasWindowFocus() }
        press(KeyEvent.KEYCODE_H, KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON)
        pending("ctrl-shift-h")
        compose.onNodeWithTag("page-leave-confirm").performClick()
        compose.waitUntil(10_000) { tab().url == "about:blank" }
    }

    @Test fun homeDoesNotHideThePageBeforeConfirmation() {
        compose.onNodeWithTag("compact-home-button").performClick()
        pending("home")
        compose.onNodeWithTag("new-tab-page").assertDoesNotExist()
        compose.onNodeWithTag("page-leave-stay").performClick(); preserved()
        compose.onNodeWithTag("compact-home-button").performClick(); pending("home-confirm")
        compose.onNodeWithTag("page-leave-confirm").performClick()
        compose.waitUntil(10_000) { tab().url == "about:blank" }
    }
    @Test fun predictiveBackRemovesDestinationPreviewWhileWaitingAndBackMeansStay() {
        main {
            compose.activity.onBackPressedDispatcher.dispatchOnBackStarted(BackEventCompat(0f, 500f, 0f, BackEventCompat.EDGE_LEFT))
            compose.activity.onBackPressedDispatcher.dispatchOnBackProgressed(BackEventCompat(200f, 500f, 0.8f, BackEventCompat.EDGE_LEFT))
        }
        compose.waitForIdle()
        main { compose.activity.onBackPressedDispatcher.onBackPressed() }
        pending("back")
        instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        preserved()
    }
    @Test fun trackpadBackRestoresNativeSurfaceWhileConfirmationWaits() {
        main {
            val point = IntArray(2); web.getLocationOnScreen(point)
            val root = IntArray(2); compose.activity.window.decorView.getLocationOnScreen(root)
            val properties = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER }
            val coordinates = MotionEvent.PointerCoords().apply {
                x = point[0] - root[0] + web.width * 0.5f
                y = point[1] - root[1] + web.height * 0.65f
                setAxisValue(MotionEvent.AXIS_HSCROLL, 4f)
            }
            repeat(6) {
                val time = SystemClock.uptimeMillis()
                val event = MotionEvent.obtain(time, time, MotionEvent.ACTION_SCROLL, 1, arrayOf(properties), arrayOf(coordinates),
                    0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHPAD, 0)
                try { compose.activity.window.callback.dispatchGenericMotionEvent(event) } finally { event.recycle() }
            }
        }
        pending("trackpad")
        compose.onNodeWithTag("page-leave-stay").performClick(); preserved()
    }
    @Test fun reloadWaitsAndCancellationKeepsTheLiveDocument() {
        fun reload() = main {
            compose.activity.window.callback.dispatchKeyEvent(android.view.KeyEvent(0, 0,
                android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_R, 0, android.view.KeyEvent.META_CTRL_ON))
        }
        val requests = server.requests.count { it.path == "/leave" }
        reload(); pending("reload")
        assertEquals(requests, server.requests.count { it.path == "/leave" })
        compose.onNodeWithTag("page-leave-stay").performClick(); preserved()
        reload(); pending("reload-confirm")
        compose.onNodeWithTag("page-leave-confirm").performClick()
        ready("/leave")
        assertEquals(requests + 1, server.requests.count { it.path == "/leave" })
        assertEquals("\"\"", js("document.getElementById('draft').value"))
    }
}
