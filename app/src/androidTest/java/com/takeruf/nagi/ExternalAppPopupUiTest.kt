package com.takeruf.nagi

import android.net.Uri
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Native target=_blank input must survive an external-app web fallback. */
class ExternalAppPopupUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var server: FixtureServer
    private lateinit var container: AppContainer
    private lateinit var originalSettings: BrowserSettings
    private lateinit var spaceId: String
    private lateinit var openerId: String
    private lateinit var opener: WebView
    private val playUrl = "https://play.google.com/store/apps/details?id=com.takeruf.nagi"

    private fun main(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private fun views(view: View): List<WebView> = when (view) {
        is WebView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { views(view.getChildAt(it)) }
        else -> emptyList()
    }
    private fun js(view: WebView, script: String): String {
        val answer = CompletableDeferred<String>()
        main { view.evaluateJavascript(script) { answer.complete(it) } }
        return runBlocking { withTimeout(5_000) { answer.await() } }
    }

    @Before fun setup() {
        server = FixtureServer(pages = mapOf("/external-popup" to """
            <!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>External popup opener</title>
            <a id="play" href="$playUrl" target="_blank" rel="noopener noreferrer"
               style="display:block;margin:40px;width:180px;height:80px">Google Play</a>
            <textarea id="draft">Unsent 日本語</textarea>
            <script>window.openerToken='same live document';</script>
        """.trimIndent(), "/external-fallback" to """
            <!doctype html><title>External fallback loaded</title><h1>Local fallback</h1>
        """.trimIndent()))
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            originalSettings = container.settings.settings.first()
            container.settings.update { BrowserSettings(automaticSearchRegion = false,
                blockExternalApps = true, openLinksInNewTab = false, theme = ThemeMode.LIGHT) }
            container.spaces.create("External popup QA ${System.nanoTime()}")
            spaceId = container.settings.settings.first().selectedSpaceId
            openerId = container.tabs.create(spaceId, server.origin + "/external-popup")
        }
        compose.waitUntil(15_000) {
            main { views(compose.activity.window.decorView).firstOrNull {
                it.isShown && it.url == server.origin + "/external-popup" && it.progress == 100
            }?.let { opener = it } }
            ::opener.isInitialized
        }
    }

    @After fun cleanup() {
        if (::container.isInitialized) runBlocking {
            if (::spaceId.isInitialized) container.spaces.delete(spaceId)
            if (::originalSettings.isInitialized) container.settings.update { originalSettings }
        }
        if (::server.isInitialized) server.close()
    }

    private fun tapLink(element: String = "document.getElementById('play')") {
        compose.waitForIdle()
        // A prior app-block notice can cover the fixture's top-of-page link on
        // phones. Dismiss it explicitly rather than tapping through an overlay.
        val notices = compose.onAllNodesWithTag("external-app-notice").fetchSemanticsNodes()
        if (notices.isNotEmpty()) {
            android.util.Log.i("NagiPopupInput", "Dismissing prior notice at ${notices.single().boundsInRoot}")
            compose.onNodeWithContentDescription(compose.activity.getString(R.string.ui_dismiss_external_app_notice)).performClick()
            compose.waitForIdle()
        }
        val painted = CompletableDeferred<Unit>()
        main { opener.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) { painted.complete(Unit) }
        }) }
        runBlocking { withTimeout(5_000) { painted.await() } }
        val point = JSONArray(js(opener, """(()=>{const r=($element).getBoundingClientRect();
            return [r.x+r.width/2,r.y+r.height/2,innerWidth]})()"""))
        main {
            val location = IntArray(2).also(opener::getLocationOnScreen)
            val decor = IntArray(2).also(compose.activity.window.decorView::getLocationOnScreen)
            val scale = opener.width / point.getDouble(2)
            val x = (location[0] - decor[0] + point.getDouble(0) * scale).toFloat()
            val y = (location[1] - decor[1] + point.getDouble(1) * scale).toFloat()
            val now = SystemClock.uptimeMillis()
            for ((action, offset) in listOf(MotionEvent.ACTION_DOWN to 0L, MotionEvent.ACTION_UP to 60L)) {
                val event = MotionEvent.obtain(now, now + offset, action, x, y, 0)
                try { compose.activity.window.callback.dispatchTouchEvent(event) } finally { event.recycle() }
            }
        }
    }

    private fun assertPopupUrl(url: String) {
        compose.waitUntil(15_000) { runBlocking {
            container.workspace.dao.tabs(spaceId).any { it.id != openerId && it.url == url && it.closedAt == null }
        } }
        assertEquals(1, runBlocking { container.workspace.dao.tabs(spaceId).count {
            it.id != openerId && it.url == url && it.closedAt == null
        } })
        assertFalse(compose.activity.isFinishing)
        assertEquals("\"same live document\"", js(opener, "window.openerToken"))
        assertEquals("\"Unsent 日本語\"", js(opener, "document.getElementById('draft').value"))
    }

    @Test fun blockedPlayStorePopupKeepsOpenerAndLoadsWebFallback() {
        tapLink()
        // Assert the native fallback request, without depending on a public response.
        assertPopupUrl(playUrl)
    }

    private fun localFallback(blocked: Boolean, popup: Boolean) {
        val fallback = server.origin + "/external-fallback"
        // A deliberately absent package makes the unblocked launch fail locally.
        val intent = "intent://details?id=com.example#Intent;scheme=market;" +
            "package=com.takeruf.nagi.nonexistentfixture;S.browser_fallback_url=${Uri.encode(fallback)};end"
        runBlocking { container.settings.update { it.copy(blockExternalApps = blocked, theme = ThemeMode.DARK) } }
        compose.waitForIdle()
        js(opener, "document.getElementById('play').href=${JSONObject.quote(intent)};" +
            "document.getElementById('play').target=${JSONObject.quote(if (popup) "_blank" else "_self")}; true")
        tapLink()
        compose.waitUntil(15_000) { server.requests.any { it.path == "/external-fallback" } }
        compose.waitUntil(15_000) { runBlocking {
            container.workspace.dao.tabs(spaceId).any { it.url == fallback && it.title == "External fallback loaded" && it.closedAt == null }
        } }
        assertEquals("Fallback must load exactly once", 1, server.requests.count { it.path == "/external-fallback" })
        if (popup) assertPopupUrl(fallback)
        else {
            assertEquals(fallback, js(opener, "location.href").trim('"'))
            assertEquals(1, runBlocking { container.workspace.dao.tabs(spaceId).count { it.url == fallback && it.id == openerId } })
            assertFalse(runBlocking { container.workspace.dao.tabs(spaceId).any { it.parentTabId == openerId && it.closedAt == null } })
        }
    }

    @Test fun blockedIntentPopupLoadsLocalFallbackAndRetainsDraft() = localFallback(blocked = true, popup = true)
    @Test fun unavailableExternalAppPopupLoadsLocalFallbackAndRetainsDraft() = localFallback(blocked = false, popup = true)
    @Test fun blockedSameTabIntentKeepsTabAndLoadsLocalFallback() = localFallback(blocked = true, popup = false)

    private fun selectOpener() {
        runBlocking { container.tabs.select(openerId) }
        compose.waitUntil(10_000) {
            var shown = false
            main { shown = opener.isShown }
            shown
        }
        compose.waitForIdle()
    }

    private fun openAnotherPopup(url: String, element: String = "document.getElementById('play')"): String {
        val before = runBlocking { container.workspace.dao.tabs(spaceId).filter { it.closedAt == null }.map { it.id }.toSet() }
        tapLink(element)
        try {
            compose.waitUntil(10_000) { runBlocking {
                container.workspace.dao.tabs(spaceId).any { it.id !in before && it.closedAt == null && it.url == url }
            } }
        } catch (failure: Throwable) {
            throw AssertionError("No new popup for $url; existing open tabs=${before.size}", failure)
        }
        val added = runBlocking { container.workspace.dao.tabs(spaceId).filter { it.id !in before && it.closedAt == null } }
        assertEquals(1, added.size)
        return added.single().id
    }

    @Test fun repeatedExternalPopupsKeepEarlierTabsAndOpenBeyondTwoChildren() {
        val fallback = server.origin + "/external-fallback"
        val intent = "intent://details?id=com.example#Intent;scheme=market;" +
            "package=com.takeruf.nagi.nonexistentfixture;S.browser_fallback_url=${Uri.encode(fallback)};end"
        js(opener, "document.getElementById('play').href=${JSONObject.quote(intent)}; true")
        val children = mutableSetOf<String>()
        repeat(5) {
            selectOpener()
            children += openAnotherPopup(fallback)
            assertEquals(it + 1, children.size)
            assertTrue(runBlocking { container.workspace.dao.tabs(spaceId).filter { row -> row.closedAt == null }
                .map { row -> row.id }.containsAll(children) })
            assertEquals("\"same live document\"", js(opener, "window.openerToken"))
            assertEquals("\"Unsent 日本語\"", js(opener, "document.getElementById('draft').value"))
        }
    }

    /** Actual public HTML and native taps; never enabled by the normal fixture suite. */
    @Test fun liveTakerufGooglePlayLinksOpenInSequenceWithEarlierTabsStillOpen() {
        assumeTrue("Explicit live-site opt-in required",
            InstrumentationRegistry.getArguments().getString("nagiLivePortfolio") == "true")
        val url = "https://takeruf.com/zh"
        openerId = runBlocking { container.tabs.create(spaceId, url) }
        compose.waitUntil(30_000) {
            var ready = false
            main { views(compose.activity.window.decorView).firstOrNull { it.isShown && it.url == url && it.progress == 100 }
                ?.let { opener = it; ready = true } }
            ready
        }
        val links = "Array.from(document.querySelectorAll('a[href]')).filter(a=>new URL(a.href).hostname==='play.google.com'&&a.target==='_blank')"
        val urls = JSONArray(js(opener, "($links).map(a=>a.href)"))
        assertTrue("The actual portfolio must provide at least three Play links", urls.length() >= 3)
        js(opener, "window.externalPopupToken='retained public document'; true")
        val opened = JSONArray()
        val directory = java.io.File(compose.activity.getExternalFilesDir(null), "repeated-play-links").apply { mkdirs() }
        java.io.File(directory, "opened.json").writeText(opened.toString(2))
        repeat(2) { round ->
            for (index in 0 until urls.length()) {
                selectOpener()
                val element = "($links)[$index]"
                js(opener, "($element).scrollIntoView({block:'center',behavior:'instant'}); true")
                val painted = CompletableDeferred<Unit>()
                main { opener.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) { painted.complete(Unit) }
                }) }
                runBlocking { withTimeout(5_000) { painted.await() } }
                val target = urls.getString(index)
                val child = openAnotherPopup(target, element)
                var childView: WebView? = null
                compose.waitUntil(30_000) {
                    main { childView = views(compose.activity.window.decorView).firstOrNull {
                        it.isShown && it.url == target && it.progress == 100
                    } }
                    childView != null
                }
                val title = js(childView!!, "document.title")
                opened.put(JSONObject().put("round", round + 1).put("link", index + 1).put("url", target)
                    .put("tabId", child).put("documentTitle", title))
                java.io.File(directory, "opened.json").writeText(opened.toString(2))
                assertEquals("\"retained public document\"", js(opener, "window.externalPopupToken"))
                val image = instrumentation.uiAutomation.takeScreenshot()
                java.io.File(directory, "opened-${round + 1}-${index + 1}.png").outputStream().use {
                    image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                image.recycle()
            }
        }
        val ids = (0 until opened.length()).map { opened.getJSONObject(it).getString("tabId") }.toSet()
        assertEquals(urls.length() * 2, ids.size)
        assertTrue(runBlocking { container.workspace.dao.tabs(spaceId).filter { it.closedAt == null }.map { it.id }.containsAll(ids) })
    }
}
