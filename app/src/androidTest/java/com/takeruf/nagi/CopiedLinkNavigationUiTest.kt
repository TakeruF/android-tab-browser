package com.takeruf.nagi

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.Lifecycle
import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.domain.model.ThemeMode
import com.takeruf.nagi.domain.model.SearchEngine
import com.takeruf.nagi.data.room.entity
import com.takeruf.nagi.browser.search.InputResolver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*

/** Real Android clipboard -> actual Command Bar -> the chosen live WebView. */
@SdkSuppress(minSdkVersion = 28)
class CopiedLinkNavigationUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var container: AppContainer
    private lateinit var originalSettings: BrowserSettings
    private lateinit var originalSize: String
    private lateinit var clipboard: ClipboardManager
    private var originalClip: ClipData? = null
    private lateinit var pages: FixtureServer
    private lateinit var copied: FixtureServer
    private lateinit var space: String
    private lateinit var left: String
    private lateinit var right: String
    private lateinit var initialTabIds: Set<String>
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    private fun views(): List<WebView> {
        fun find(view: View): List<WebView> = when (view) {
            is WebView -> listOf(view)
            is ViewGroup -> (0 until view.childCount).flatMap { find(view.getChildAt(it)) }
            else -> emptyList()
        }
        var found = emptyList<WebView>()
        compose.runOnIdle { found = find(compose.activity.window.decorView).filter { it.isShown && it.width > 0 } }
        return found
    }

    private fun js(view: WebView, expression: String): String {
        val result = CompletableDeferred<String>()
        compose.runOnIdle { view.evaluateJavascript(expression) { result.complete(it) } }
        return runBlocking { withTimeout(10_000) { result.await() } }
    }

    private fun copy(url: String) { compose.runOnIdle { clipboard.setPrimaryClip(ClipData.newRawUri("QA link", Uri.parse(url))) } }

    @Before fun setup() {
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
        val density = compose.activity.resources.displayMetrics.density
        shell("wm size ${(1000 * density).toInt()}x${(820 * density).toInt()}")
        pages = FixtureServer(); copied = FixtureServer()
        clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
        compose.runOnIdle { originalClip = clipboard.primaryClip }
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            originalSettings = container.settings.settings.first()
            container.settings.update { BrowserSettings(automaticSearchRegion = false, theme = ThemeMode.DARK) }
            container.spaces.create("Copied link QA ${System.nanoTime()}")
            space = container.settings.settings.first().selectedSpaceId
            left = container.tabs.create(space, "${pages.origin}/ua-clipboard-left")
            right = container.tabs.create(space, "${pages.origin}/ua-clipboard-right", select = false)
            container.tabs.pair(left, right)
            initialTabIds = container.workspace.dao.tabs(space).filter { it.closedAt == null }.map { it.id }.toSet()
        }
        compose.waitUntil(20_000) {
            val web = views()
            var ready = false
            compose.runOnIdle { ready = web.size == 2 && web.all { it.progress == 100 } &&
                web.map { it.url }.toSet() == setOf("${pages.origin}/ua-clipboard-left", "${pages.origin}/ua-clipboard-right") }
            ready
        }
    }

    @After fun cleanup() {
        if (::clipboard.isInitialized) compose.runOnIdle {
            originalClip?.let(clipboard::setPrimaryClip) ?: clipboard.clearPrimaryClip()
        }
        runBlocking {
            if (::space.isInitialized) container.spaces.delete(space)
            if (::originalSettings.isInitialized) container.settings.update { originalSettings }
            if (::container.isInitialized) container.workspace.dao.deleteEngine("clipboard-fixture")
        }
        if (::pages.isInitialized) pages.close()
        if (::copied.isInitialized) copied.close()
        if (::originalSize.isInitialized) shell("wm size $originalSize")
    }

    @Test fun revealDoesNotFetchAndOpeningUsesTheLatestLinkInTheChosenSplitPane() {
        val web = views()
        val leftView = web.first { js(it, "location.pathname") == "\"/ua-clipboard-left\"" }
        val rightView = web.first { it !== leftView }
        js(leftView, "window.clipboardToken='live';document.getElementById('draft').value='保持する日本語';true")
        val first = "${copied.origin}/ua-copied-first"
        val newest = "${copied.origin}/ua-copied-newest"
        copy(first)
        compose.onNodeWithTag("url-drop-$right").performClick()
        compose.onNodeWithTag("command-input").performTextReplacement("")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("suggestion:clipboard").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertTextContains("ua-copied-first", substring = true)
        android.os.SystemClock.sleep(1000)
        assertTrue("Revealing a copied URL must not fetch its page or favicon", copied.requests.isEmpty())
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertDoesNotExist()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("suggestion:clipboard").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertTextContains("ua-copied-first", substring = true)
        copy(newest)
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("clipboard-url", useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("suggestion:clipboard").performClick()
        compose.waitUntil(20_000) {
            var arrived = false
            compose.runOnIdle { arrived = rightView.url == newest && rightView.progress == 100 }
            arrived
        }
        assertSame(leftView, views().first { it === leftView })
        assertEquals("\"live\"", js(leftView, "window.clipboardToken"))
        assertEquals("\"保持する日本語\"", js(leftView, "document.getElementById('draft').value"))
        assertEquals(0, copied.requests.count { it.path == "/ua-copied-first" })
        assertEquals(1, copied.requests.count { it.path == "/ua-copied-newest" })
        assertEquals(initialTabIds, runBlocking { container.workspace.dao.tabs(space).filter { it.closedAt == null }.map { it.id }.toSet() })
    }

    @Test fun automaticEmbeddedLinksOpenTheChosenUrlInTheTargetSplitPane() {
        val web = views()
        val leftView = web.first { js(it, "location.pathname") == "\"/ua-clipboard-left\"" }
        val rightView = web.first { it !== leftView }
        js(leftView, "document.getElementById('draft').value='保持する日本語';true")
        val first = "${copied.origin}/ua-first-link"
        val chosen = "${copied.origin}/ua-second-link"
        val text = "参考：$first。次：($chosen)"
        compose.runOnIdle { clipboard.setPrimaryClip(ClipData.newPlainText("QA text", text)) }
        compose.onNodeWithTag("url-drop-$right").performClick()
        compose.onNodeWithTag("command-input").performTextReplacement("")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("suggestion:clipboard-url:0").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("suggestion:clipboard").assertTextContains(
            instrumentation.targetContext.getString(R.string.ui_copied_text))
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        fun openLabel(url: String) = instrumentation.targetContext.getString(R.string.ui_open_1_s, url)
        compose.onNodeWithTag("suggestion:clipboard-url:0").assertContentDescriptionEquals(openLabel(first))
        val target = compose.onNodeWithTag("suggestion:clipboard-url:1")
        target.assertContentDescriptionEquals(openLabel(chosen))
        val screenshot = instrumentation.uiAutomation.takeScreenshot()
        try {
            java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "copied-link-split-automatic-links.png")
                .outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            screenshot.recycle()
        }
        assertTrue(copied.requests.isEmpty())
        target.performClick()
        compose.waitUntil(20_000) {
            var loaded = false
            compose.runOnIdle { loaded = rightView.url == chosen && rightView.progress == 100 }
            loaded
        }
        assertEquals(1, copied.requests.count { it.path == "/ua-second-link" })
        assertEquals(0, copied.requests.count { it.path == "/ua-first-link" })
        assertEquals("\"保持する日本語\"", js(leftView, "document.getElementById('draft').value"))
        assertEquals(initialTabIds, runBlocking { container.workspace.dao.tabs(space).filter { it.closedAt == null }.map { it.id }.toSet() })
    }

    @Test fun realCopiedTextRevealMakesNoRequestAndTapSearchesInTheChosenPaneWithItsPartnerRetained() {
        val engine = SearchEngine("clipboard-fixture", "Clipboard Fixture", "clipboardfixture", "${copied.origin}/ua-search?q={query}")
        runBlocking {
            container.workspace.dao.putEngine(engine.entity())
            container.settings.update { it.copy(defaultSearchEngineId = engine.id, automaticSearchRegion = false) }
        }
        val web = views()
        val leftView = web.first { js(it, "location.pathname") == "\"/ua-clipboard-left\"" }
        val rightView = web.first { it !== leftView }
        js(leftView, "window.clipboardToken='text-live';document.getElementById('draft').value='保持する日本語';true")
        compose.runOnIdle { clipboard.setPrimaryClip(ClipData.newPlainText("QA text", "asa")) }
        compose.onNodeWithTag("url-drop-$right").performClick()
        compose.onNodeWithTag("command-input").performTextReplacement("")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("suggestion:clipboard").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertTextEquals("asa")
        compose.onNodeWithTag("command-input").assertIsFocused()
        android.os.SystemClock.sleep(500)
        assertTrue("Text reveal must not fetch search results or a favicon", copied.requests.isEmpty())
        val latest = "chatgpt 日本語 & 中文\n한국어"
        compose.runOnIdle { clipboard.setPrimaryClip(ClipData.newPlainText("QA replacement", latest)) }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("clipboard-text", useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag("suggestion:clipboard").performClick()
        val expected = InputResolver.search(engine, latest).url
        compose.waitUntil(20_000) {
            var arrived = false
            compose.runOnIdle { arrived = rightView.url == expected && rightView.progress == 100 }
            arrived
        }
        assertEquals(1, copied.requests.count { it.path == expected.removePrefix(copied.origin) })
        assertEquals(0, copied.requests.count { it.path.contains("asa") })
        assertSame(leftView, views().first { it === leftView })
        assertEquals("\"text-live\"", js(leftView, "window.clipboardToken"))
        assertEquals("\"保持する日本語\"", js(leftView, "document.getElementById('draft').value"))
        assertEquals(initialTabIds, runBlocking { container.workspace.dao.tabs(space).filter { it.closedAt == null }.map { it.id }.toSet() })
    }
}
