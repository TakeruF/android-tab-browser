package com.takeruf.nagi

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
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

class ScriptDialogUiTest {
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
    private fun title() = runBlocking { container.workspace.dao.tab(tabId)!!.title }
    private fun awaitTitle(value: String) = compose.waitUntil(10_000) { title() == value }
    private fun inputEquals(value: String) = compose.onNodeWithTag("page-script-input").assert(
        SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText,
            androidx.compose.ui.text.AnnotatedString(value)))
    private fun tap(id: String) {
        js("document.getElementById('$id').scrollIntoView({block:'center'});true")
        val painted = CompletableDeferred<Unit>()
        main { web.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) { painted.complete(Unit) }
        }) }
        runBlocking { withTimeout(5_000) { painted.await() } }
        val point = JSONArray(js("(()=>{const r=document.getElementById('$id').getBoundingClientRect();return [r.x+r.width/2,r.y+r.height/2]})()"))
        main {
            val time = SystemClock.uptimeMillis()
            val x = (point.getDouble(0) * web.scale).toFloat(); val y = (point.getDouble(1) * web.scale).toFloat()
            for ((action, offset) in listOf(MotionEvent.ACTION_DOWN to 0L, MotionEvent.ACTION_UP to 60L)) {
                val event = MotionEvent.obtain(time, time + offset, action, x, y, 0)
                try { web.dispatchTouchEvent(event) } finally { event.recycle() }
            }
        }
    }
    private fun pending() {
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("page-script-dialog").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(server.origin).assertIsDisplayed()
        compose.onNodeWithTag("page-script-confirm").assertIsDisplayed()
    }
    private fun capture(name: String) {
        compose.waitForIdle(); SystemClock.sleep(350)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.getExternalFilesDir(null), "script-dialog-$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
    @Before fun setup() {
        server = FixtureServer(pages = mapOf("/dialogs" to """
            <!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'><title>Script dialogs</title>
            <style>body{padding:20px;font:20px sans-serif;background:#d9ebff}button{display:block;margin:20px 0;min-height:48px}</style>
            <h1>Page dialogs</h1><textarea id='draft'>Keep 日本語 draft</textarea>
            <button id='alert' onclick="alert('Alert message 日本語');document.title='alert:done'">Alert</button>
            <button id='confirm' onclick="document.title='confirm:'+confirm('Confirm message 日本語')">Confirm</button>
            <button id='navigate' onclick="if(confirm('Open the next page?'))location.href='/two'">Confirm navigation</button>
            <button id='prompt' onclick="window.promptResult=prompt('Prompt message 日本語','初期値');window.promptCount=(window.promptCount||0)+1;document.title='prompt:done:'+window.promptCount">Prompt</button>
            <button id='sequential' onclick="alert('First message');window.promptResult=prompt('Second message','second default');document.title='next:done'">Two dialogs</button>
        """.trimIndent(), "/peer" to "<!doctype html><title>Peer</title><h1>Other Split pane</h1>"))
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            container.settings.update { BrowserSettings(automaticSearchRegion = false,
                theme = if (InstrumentationRegistry.getArguments().getString("scriptDark") == "true") ThemeMode.DARK else ThemeMode.LIGHT) }
            container.spaces.create("Script dialog QA ${System.nanoTime()}")
            spaceId = container.settings.settings.first().selectedSpaceId
            tabId = container.tabs.create(spaceId, "${server.origin}/dialogs")
            if (InstrumentationRegistry.getArguments().getString("scriptSplit") == "true") {
                peerId = container.tabs.create(spaceId, "${server.origin}/peer", select = false)
                container.tabs.pair(tabId, peerId!!)
            }
        }
        awaitTitle("Script dialogs")
        compose.waitUntil(10_000) {
            main { views(compose.activity.window.decorView).filterIsInstance<WebView>()
                .firstOrNull { it.url == "${server.origin}/dialogs" }?.let { web = it } }
            ::web.isInitialized && js("document.readyState") == "\"complete\""
        }
    }
    @After fun cleanup() {
        if (compose.onAllNodesWithTag("page-script-cancel").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("page-script-cancel").performClick()
        else if (compose.onAllNodesWithTag("page-script-confirm").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("page-script-confirm").performClick()
        if (::spaceId.isInitialized) runBlocking { container.spaces.delete(spaceId) }
        if (::server.isInitialized) server.close()
    }
    @Test fun alertWaitsForOkAndBackAcknowledgesIt() {
        tap("alert"); pending()
        compose.onNodeWithTag("page-script-cancel").assertDoesNotExist()
        assertEquals("Script dialogs", title())
        capture("alert")
        compose.onNodeWithTag("page-script-confirm").performClick(); awaitTitle("alert:done")
        main { web.evaluateJavascript("document.title='Before Back'", null) }; awaitTitle("Before Back")
        tap("alert"); pending()
        instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        awaitTitle("alert:done")
    }
    @Test fun confirmReturnsFalseForCancelAndNavigatesOnlyAfterOk() {
        tap("confirm"); pending(); capture("confirm")
        assertEquals("Script dialogs", title())
        compose.onNodeWithTag("page-script-cancel").performClick(); awaitTitle("confirm:false")
        tap("navigate"); pending()
        assertEquals(0, server.requests.count { it.path == "/two" })
        compose.onNodeWithTag("page-script-confirm").performClick(); awaitTitle("Fixture Two")
        peerId?.let { id -> assertEquals("${server.origin}/peer", runBlocking { container.workspace.dao.tab(id)!!.url }) }
    }
    @Test fun promptPreservesDefaultAndReturnsUnicodeOnImeDone() {
        tap("prompt"); pending()
        inputEquals("初期値")
        compose.onNodeWithTag("page-script-input").performTextReplacement("  日本語 中文🙂  ")
        capture("prompt")
        compose.onNodeWithTag("page-script-confirm").assertIsDisplayed()
        compose.onNodeWithTag("page-script-input").performImeAction()
        awaitTitle("prompt:done:1")
        // HTML titles collapse whitespace; inspect the actual JS result instead.
        assertEquals("  日本語 中文🙂  ", org.json.JSONTokener(js("window.promptResult")).nextValue())
        assertEquals("\"Keep 日本語 draft\"", js("document.getElementById('draft').value"))
    }
    @Test fun promptEmptyAcceptanceAndCancelReturnDifferentResults() {
        tap("prompt"); pending()
        compose.onNodeWithTag("page-script-input").performTextClearance()
        compose.onNodeWithTag("page-script-confirm").performClick(); awaitTitle("prompt:done:1")
        assertEquals("\"\"", js("window.promptResult"))
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("page-script-dialog").fetchSemanticsNodes().isEmpty() }
        // Native IME dismissal resizes the WebView outside Compose's idle tracking.
        // Wait for that transition before calculating the next DOM touch position.
        capture("empty-confirm-closed")
        tap("prompt"); pending()
        inputEquals("初期値")
        capture("cancel-before-click")
        compose.onNodeWithTag("page-script-cancel").performClick(); awaitTitle("prompt:done:2")
        assertEquals("null", js("window.promptResult"))
    }
    @Test fun sequentialDialogsHaveFreshInputAndEachWaitsForItsResponse() {
        tap("sequential"); pending()
        compose.onNodeWithText("First message").assertIsDisplayed()
        compose.onNodeWithTag("page-script-confirm").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("page-script-input").fetchSemanticsNodes().isNotEmpty() }
        inputEquals("second default")
        assertEquals("Script dialogs", title())
        compose.onNodeWithTag("page-script-input").performTextReplacement("second answer")
        compose.onNodeWithTag("page-script-confirm").performClick(); awaitTitle("next:done")
        assertEquals("\"second answer\"", js("window.promptResult"))
    }
    @Test fun closingTheSourceTabWithdrawsPendingPrompt() {
        tap("prompt"); pending()
        runBlocking { container.tabs.close(tabId) }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("page-script-dialog").fetchSemanticsNodes().isEmpty() }
        assertNotNull(runBlocking { container.workspace.dao.tab(tabId)!!.closedAt })
    }
}
