package com.takeruf.nagi

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.domain.model.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*

/** Exercises the real window boundary and WebView; Escape must never be left for an OEM Back fallback. */
class NavigationKeysUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var container: AppContainer
    private lateinit var originalSettings: BrowserSettings
    private lateinit var originalSize: String
    private lateinit var server: FixtureServer
    private lateinit var spaceId: String
    private val density get() = compose.activity.resources.displayMetrics.density
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    @Before fun setup() {
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
        val page = """<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>Navigation keys</title><textarea id="draft">Unsent 日本語</textarea>
            <script>window.escapeEvents=[];['keydown','keyup'].forEach(type=>addEventListener(type,e=>{
              if(e.key==='Escape')window.escapeEvents.push(type);
            }));window.liveToken='retained';</script>"""
        server = FixtureServer(pages = mapOf("/keys-one" to page, "/keys-two" to page, "/keys-peer" to page))
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            originalSettings = container.settings.settings.first()
            container.settings.update { BrowserSettings(automaticSearchRegion = false, desktopDefault = false) }
            container.spaces.create("Navigation keys QA ${System.nanoTime()}")
            spaceId = container.settings.settings.first().selectedSpaceId
        }
    }

    @After fun cleanup() {
        runBlocking {
            if (::spaceId.isInitialized) container.spaces.delete(spaceId)
            if (::server.isInitialized) container.workspace.dao.observeHistory().first()
                .filter { it.url.startsWith(server.origin) }.forEach { container.library.deleteHistory(it.id) }
            if (::originalSettings.isInitialized) container.settings.update { originalSettings }
        }
        if (::originalSize.isInitialized) shell("wm size $originalSize")
        if (::server.isInitialized) server.close()
    }

    private fun configure(width: Int, theme: ThemeMode) {
        shell("wm size ${(width * density).toInt()}x${(820 * density).toInt()}")
        compose.waitUntil(10_000) { kotlin.math.abs(compose.activity.resources.configuration.screenWidthDp - width) < 10 }
        runBlocking { container.settings.update { it.copy(theme = theme) } }
    }
    private fun views(): List<WebView> {
        fun find(view: View): List<WebView> = when (view) {
            is WebView -> listOf(view)
            is ViewGroup -> (0 until view.childCount).flatMap { find(view.getChildAt(it)) }
            else -> emptyList()
        }
        var result = emptyList<WebView>()
        compose.runOnIdle { result = find(compose.activity.window.decorView).filter { it.isShown } }
        return result
    }
    private fun js(web: WebView, script: String): String {
        val result = CompletableDeferred<String>()
        compose.runOnIdle { web.evaluateJavascript(script) { result.complete(it) } }
        return runBlocking { withTimeout(5_000) { result.await() } }
    }
    private fun ready(web: WebView, path: String): Boolean {
        var ready = false
        compose.runOnIdle { ready = web.url == server.origin + path && web.progress == 100 }
        return ready && js(web, "document.readyState") == "\"complete\""
    }
    private fun awaitPage(path: String): WebView {
        compose.waitUntil(15_000) { views().any { ready(it, path) } }
        return views().single { ready(it, path) }
    }
    private fun key(code: Int, modifiers: Int = 0) {
        val now = SystemClock.uptimeMillis()
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            instrumentation.sendKeySync(KeyEvent(now, now, action, code, 0, modifiers,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD))
        }
        instrumentation.waitForIdleSync()
        compose.waitForIdle()
    }
    private fun activeId() = runBlocking { container.workspace.dao.spaces().first { it.id == spaceId }.activeTabId }
    private fun openIds() = runBlocking { container.workspace.dao.tabs(spaceId).filter { it.closedAt == null }.map { it.id }.toSet() }

    @Test fun phoneBlankPageConsumesEscapeDownRepeatAndUpWithoutClosingTabs() = blankEscape(411, ThemeMode.LIGHT)
    @Test fun tabletBlankPageConsumesEscapeDownRepeatAndUpWithoutClosingTabs() = blankEscape(1000, ThemeMode.DARK)
    private fun blankEscape(width: Int, theme: ThemeMode) {
        configure(width, theme)
        val target = runBlocking { container.tabs.create(spaceId) }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("browser-pane-left-$target").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("new-tab-page").assertIsFocused()
        val before = openIds()
        val now = SystemClock.uptimeMillis()
        for ((action, repeat) in listOf(KeyEvent.ACTION_DOWN to 0, KeyEvent.ACTION_DOWN to 1, KeyEvent.ACTION_UP to 0)) {
            var handled = false
            compose.runOnIdle {
                handled = compose.activity.window.callback.dispatchKeyEvent(KeyEvent(now, now, action,
                    KeyEvent.KEYCODE_ESCAPE, repeat, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD))
            }
            assertTrue("Escape action=$action repeat=$repeat must not reach system fallback", handled)
        }
        key(KeyEvent.KEYCODE_ESCAPE)
        assertEquals(before, openIds())
        assertEquals(target, activeId())
    }

    @Test fun escapeReachesPageAndDismissesOmniboxWithoutClosingOrNavigating() {
        configure(411, ThemeMode.LIGHT)
        val target = runBlocking { container.tabs.create(spaceId, server.origin + "/keys-one") }
        val web = awaitPage("/keys-one")
        compose.runOnIdle { web.requestFocus() }
        val before = openIds()
        key(KeyEvent.KEYCODE_ESCAPE)
        compose.waitUntil(5_000) { js(web, "window.escapeEvents.join(',')") == "\"keydown,keyup\"" }
        assertEquals(before, openIds())
        assertEquals(target, activeId())
        key(KeyEvent.KEYCODE_L, KeyEvent.META_CTRL_ON)
        compose.onNodeWithTag("command-input").performTextReplacement("Unsent query")
        key(KeyEvent.KEYCODE_ESCAPE)
        compose.waitUntil(10_000) { compose.activity.hasWindowFocus() && compose.onAllNodesWithTag("command-input").fetchSemanticsNodes().isEmpty() }
        key(KeyEvent.KEYCODE_ESCAPE)
        assertEquals(before, openIds())
        assertEquals(target, activeId())
        assertEquals("\"Unsent 日本語\"", js(web, "document.getElementById('draft').value"))
        assertEquals("\"retained\"", js(web, "window.liveToken"))
        assertEquals(1, server.requests.count { it.path == "/keys-one" })
    }

    private fun awaitHome(tabId: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("new-tab-page").fetchSemanticsNodes().isNotEmpty() &&
                runBlocking { container.workspace.dao.tab(tabId)?.url == "about:blank" }
        }
    }

    @Test fun controlShiftHUsesTheCurrentPhoneTabAndLeavesTheOmniboxAlone() {
        configure(411, ThemeMode.LIGHT)
        val target = runBlocking { container.tabs.create(spaceId, server.origin + "/keys-one") }
        val web = awaitPage("/keys-one")
        val before = openIds()
        val ctrlShift = KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON
        key(KeyEvent.KEYCODE_L, KeyEvent.META_CTRL_ON)
        compose.onNodeWithTag("command-input").performTextReplacement("Unsent query")
        key(KeyEvent.KEYCODE_H, ctrlShift)
        compose.onNodeWithTag("command-input").assertTextEquals("Unsent query")
        assertTrue(ready(web, "/keys-one"))
        key(KeyEvent.KEYCODE_ESCAPE)
        compose.waitUntil(10_000) { compose.activity.hasWindowFocus() && compose.onAllNodesWithTag("command-input").fetchSemanticsNodes().isEmpty() }
        key(KeyEvent.KEYCODE_H, ctrlShift)
        awaitHome(target)
        assertEquals(before, openIds())
        assertEquals(target, activeId())
    }

    @Test fun altHomeNavigatesOnlyTheFocusedSplitPane() {
        configure(1000, ThemeMode.DARK)
        val left = runBlocking { container.tabs.create(spaceId, server.origin + "/keys-peer") }
        val right = runBlocking { container.tabs.create(spaceId, server.origin + "/keys-one", select = false) }
        runBlocking { container.tabs.pair(left, right) }
        val peer = awaitPage("/keys-peer")
        awaitPage("/keys-one")
        val before = openIds()
        compose.onNodeWithTag("browser-pane-right-$right").performTouchInput { click(center.copy(y = height * .65f)) }
        key(KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_ALT_ON)
        awaitHome(right)
        assertEquals(before, openIds())
        assertEquals(right, runBlocking { container.workspace.dao.tab(left)?.splitRightTabId })
        assertTrue(ready(peer, "/keys-peer"))
        assertEquals("\"Unsent 日本語\"", js(peer, "document.getElementById('draft').value"))
        assertEquals(1, server.requests.count { it.path == "/keys-peer" })
    }

    @Test fun controlArrowsTraverseFocusedSplitHistoryWithoutClosingAtBoundaries() {
        configure(1000, ThemeMode.DARK)
        val left = runBlocking { container.tabs.create(spaceId, server.origin + "/keys-peer") }
        val right = runBlocking { container.tabs.create(spaceId, server.origin + "/keys-one", select = false) }
        runBlocking { container.tabs.pair(left, right) }
        val peer = awaitPage("/keys-peer")
        val web = awaitPage("/keys-one")
        // A real pane click sets both browser targeting and native keyboard focus.
        compose.onNodeWithTag("browser-pane-right-$right").performTouchInput { click(center.copy(y = height * .65f)) }
        compose.runOnIdle { web.requestFocus(); web.loadUrl(server.origin + "/keys-two") }
        awaitPage("/keys-two")
        val before = openIds()
        key(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_CTRL_ON)
        compose.waitUntil(10_000) { ready(web, "/keys-one") }
        assertTrue(ready(peer, "/keys-peer"))
        key(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.META_CTRL_ON)
        compose.waitUntil(10_000) { ready(web, "/keys-two") }
        key(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.META_CTRL_ON)
        assertTrue(ready(web, "/keys-two"))
        key(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_CTRL_ON)
        compose.waitUntil(10_000) { ready(web, "/keys-one") }
        key(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_CTRL_ON)
        assertTrue(ready(web, "/keys-one"))
        key(KeyEvent.KEYCODE_ESCAPE)
        assertEquals(before, openIds())
        assertTrue(ready(web, "/keys-one"))
        assertTrue(ready(peer, "/keys-peer"))
        assertEquals("\"Unsent 日本語\"", js(peer, "document.getElementById('draft').value"))
        assertEquals(1, server.requests.count { it.path == "/keys-peer" })
    }

    @Test fun controlArrowsKeepWordEditingInWebAndCommandBarInputs() {
        configure(411, ThemeMode.LIGHT)
        val target = runBlocking { container.tabs.create(spaceId, server.origin + "/keys-one") }
        val web = awaitPage("/keys-one")
        compose.runOnIdle { web.loadUrl(server.origin + "/keys-two") }
        awaitPage("/keys-two")
        js(web, "let e=document.getElementById('draft');e.value='first second third';e.focus();e.setSelectionRange(18,18);true")
        compose.runOnIdle { web.requestFocus() }
        compose.waitUntil(5_000) {
            var editing = false
            compose.runOnIdle { editing = compose.activity.currentFocus?.onCheckIsTextEditor() == true }
            editing
        }
        key(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_CTRL_ON)
        compose.waitUntil(5_000) { js(web, "document.getElementById('draft').selectionStart") == "13" }
        key(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.META_CTRL_ON)
        compose.waitUntil(5_000) { js(web, "document.getElementById('draft').selectionStart") == "18" }
        assertTrue(ready(web, "/keys-two"))
        assertEquals(target, activeId())
        key(KeyEvent.KEYCODE_L, KeyEvent.META_CTRL_ON)
        compose.onNodeWithTag("command-input").performTextReplacement("first second third")
        key(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_CTRL_ON)
        key(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.META_CTRL_ON)
        compose.onNodeWithTag("command-input").assertTextEquals("first second third").assertIsFocused()
        assertTrue(ready(web, "/keys-two"))
        assertEquals(target, activeId())
    }
}
