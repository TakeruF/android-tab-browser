package com.takeruf.nagi

import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.browser.engine.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** A delayed app fallback must not reopen a closed page or replace a newer choice. */
class ExternalFallbackNavigationTest {
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var server: FixtureServer
    private lateinit var engine: WebViewBrowserEngine
    private lateinit var view: WebView
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun main(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private val reports = java.util.concurrent.CopyOnWriteArrayList<Boolean>()
    private val externalRequests = java.util.concurrent.CopyOnWriteArrayList<String>()
    private val host = object : BrowserHost, FullscreenHost {
        override fun chooseFiles(request: FileSelectionRequest, result: (List<String>?) -> Unit) = result(null)
        override fun requestPermission(origin: String, permissions: Set<SitePermission>, result: (Set<SitePermission>) -> Unit) = result(emptySet())
        override fun download(request: DownloadRequest) {}
        override fun openExternal(url: String) {}
        override fun openExternalLink(url: String, reportUnavailable: Boolean, fallback: (String) -> Unit): Boolean {
            if (url != "nagiqa://deferred") return false
            reports.add(reportUnavailable)
            externalRequests.add(url)
            fallback(server.origin + "/stale-fallback")
            return true
        }
        override fun showMessage(message: String) {}
        override fun showFullscreen(view: android.view.View, exit: () -> Unit) = exit()
        override fun hideFullscreen() {}
    }

    @Before fun setup() {
        server = FixtureServer(pages = mapOf(
            "/app-link" to """<title>Open app</title><a style="position:fixed;inset:0" href="/app-redirect">Open app</a>""",
            "/app-bridge" to """
                <title>App bridge</title>
                <script>setTimeout(() => {
                    fetch('/app-attempted', {keepalive:true});
                    location.href = 'nagiqa://deferred';
                }, 200);</script>
            """.trimIndent(),
        ), redirects = mapOf("/app-redirect" to "/app-bridge"))
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { activity ->
            engine = WebViewBrowserEngine(activity, host, host, { false }, false)
            view = engine.surface as WebView
            activity.addContentView(view, ViewGroup.LayoutParams(-1, -1))
            engine.loadUrl(server.origin + "/one")
        }
        awaitPage("/one")
    }
    private fun awaitPage(path: String) = runBlocking {
        withTimeout(15_000) { engine.state.first { !it.isLoading && it.url == server.origin + path && it.progress == 100 } }
    }
    @After fun cleanup() {
        if (::engine.isInitialized) main { engine.destroy() }
        if (::scenario.isInitialized) scenario.close()
        if (::server.isInitialized) server.close()
    }
    private fun requestFallback() {
        val request = object : WebResourceRequest {
            override fun getUrl() = Uri.parse("nagiqa://deferred")
            override fun isForMainFrame() = true
            override fun isRedirect() = false
            override fun hasGesture() = true
            override fun getMethod() = "GET"
            override fun getRequestHeaders() = emptyMap<String, String>()
        }
        assertTrue(view.webViewClient.shouldOverrideUrlLoading(view, request))
    }
    @Test fun newerNavigationSupersedesQueuedExternalFallback() {
        main { requestFallback(); engine.loadUrl(server.origin + "/two") }
        awaitPage("/two")
        assertEquals(listOf(true), reports.toList())
        instrumentation.waitForIdleSync()
        assertEquals("Fixture Two", engine.state.value.title)
        assertEquals(0, server.requests.count { it.path == "/stale-fallback" })
    }
    @Test fun destroyedEngineDiscardsQueuedExternalFallback() {
        main { requestFallback(); engine.destroy() }
        instrumentation.waitForIdleSync()
        assertEquals(0, server.requests.count { it.path == "/stale-fallback" })
        assertEquals(server.origin + "/one", engine.state.value.url)
    }

    @Test fun webLinkHandsOffAfterServerAndScriptRedirects() {
        main { engine.loadUrl(server.origin + "/app-link") }
        awaitPage("/app-link")
        val center = IntArray(2)
        main {
            view.getLocationOnScreen(center)
            center[0] += view.width / 2
            center[1] += view.height / 2
        }
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, center[0].toFloat(), center[1].toFloat(), 0)
            try { instrumentation.sendPointerSync(event) } finally { event.recycle() }
        }

        awaitPage("/stale-fallback")
        assertEquals(listOf("nagiqa://deferred"), externalRequests.toList())
        assertEquals(listOf(false), reports.toList())
    }

    @Test fun explicitlyLoadingTheAppBridgeDoesNotHandOff() {
        main { engine.loadUrl(server.origin + "/app-bridge") }
        awaitPage("/app-bridge")
        runBlocking {
            withTimeout(5_000) {
                while (server.requests.none { it.path == "/app-attempted" }) kotlinx.coroutines.delay(25)
            }
        }
        instrumentation.waitForIdleSync()
        assertTrue(externalRequests.isEmpty())
        assertEquals(server.origin + "/app-bridge", engine.state.value.url)
    }
}
