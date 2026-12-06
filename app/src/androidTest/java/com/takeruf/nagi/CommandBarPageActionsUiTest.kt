package com.takeruf.nagi

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.KeyEvent as AndroidKeyEvent
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextRange
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.browser.search.InputResolver
import com.takeruf.nagi.data.room.entity
import com.takeruf.nagi.domain.model.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/** Native address-entry provenance, clipboard/chooser and local search history. */
class CommandBarPageActionsUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var container: AppContainer
    private lateinit var server: FixtureServer
    private lateinit var originalSettings: BrowserSettings
    private lateinit var originalSize: String
    private var originalClip: ClipData? = null
    private lateinit var spaceId: String
    private var otherSpaceId: String? = null
    private lateinit var tabId: String
    private lateinit var sourceUrl: String
    private lateinit var web: WebView
    private lateinit var engine: SearchEngine
    private var ime: TestIme? = null
    private val input get() = compose.onNodeWithTag("command-input")
    private val copy get() = compose.onNodeWithTag("command-copy-page-link")
    private val share get() = compose.onNodeWithTag("command-share-page-link")
    private val clipboard get() = compose.activity.getSystemService(ClipboardManager::class.java)
    private fun main(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }
    private fun waitFor(predicate: () -> Boolean) = compose.waitUntil(20_000, predicate)
    private fun resize(width: Int) {
        val dpi = Regex("(?:Override|Physical) density: (\\d+)").findAll(shell("wm density")).last().groupValues[1].toInt()
        shell("wm size ${width * dpi / 160}x${820 * dpi / 160}")
        waitFor { kotlin.math.abs(compose.activity.resources.configuration.screenWidthDp - width) < 15 }
    }
    private fun webViews(): List<WebView> {
        fun find(v: View): List<WebView> = when (v) {
            is WebView -> listOf(v)
            is ViewGroup -> (0 until v.childCount).flatMap { find(v.getChildAt(it)) }
            else -> emptyList()
        }
        var result = emptyList<WebView>()
        main { result = find(compose.activity.window.decorView).filter { it.isShown } }
        return result
    }
    private fun readyPage(url: String): WebView? {
        val candidates = webViews()
        var result: WebView? = null
        main { result = candidates.firstOrNull { it.url == url && it.progress == 100 } }
        return result
    }
    private fun js(view: WebView = web, script: String): String {
        val value = CompletableDeferred<String>()
        main { view.evaluateJavascript(script) { value.complete(it) } }
        return runBlocking { withTimeout(5_000) { value.await() } }
    }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun openAddress(id: String = tabId) {
        compose.onNodeWithTag("url-drop-$id").performClick()
        waitFor { has("command-copy-page-link") }
    }
    private fun closeEditor() {
        if (has("command-close")) compose.onNodeWithTag("command-close").performClick()
        waitFor { !has("command-close") }
    }
    private fun assertSource() {
        assertEquals(sourceUrl, js(script = "location.href").let { org.json.JSONTokener(it).nextValue() })
        assertEquals("\"same-live-source\"", js(script = "window.sourceToken"))
        assertEquals("\"Unsent 日本語 draft\"", js(script = "document.getElementById('draft').value"))
    }
    private fun capture(name: String) {
        SystemClock.sleep(250)
        val image = instrumentation.uiAutomation.takeScreenshot()
        File(compose.activity.getExternalFilesDir(null), "command-page-$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }
    private fun savedSearches() = runBlocking { container.workspace.dao.observeSearchHistoryForSpace(spaceId).first() }
    private fun homeSearch() {
        runBlocking { container.tabs.create(spaceId) }
        waitFor { has("new-tab-search") }
        compose.onNodeWithTag("new-tab-search").performClick()
        waitFor { has("command-input") }
    }

    @Before fun setup() {
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
        main { originalClip = clipboard.primaryClip }
        resize(360)
        server = FixtureServer(pages = mapOf("/page?source=original" to """
            <!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><title>Page actions fixture</title>
            <input id="draft"><script>window.sourceToken='same-live-source';</script><h1>Source page</h1>
        """.trimIndent()))
        sourceUrl = server.origin + "/page?source=original#keep"
        engine = SearchEngine("command-history-fixture", "Fixture Search", "fixture", server.origin + "/search?q={query}")
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            originalSettings = container.settings.settings.first()
            container.workspace.dao.putEngine(engine.entity())
            container.settings.update { BrowserSettings(automaticSearchRegion = false, theme = ThemeMode.LIGHT,
                compactUiMode = CompactUiMode.OFF, defaultSearchEngineId = engine.id, commandBarLayoutNoticeDismissed = true) }
            container.spaces.create("Command page QA ${System.nanoTime()}")
            spaceId = container.settings.settings.first().selectedSpaceId
            tabId = container.tabs.create(spaceId, sourceUrl)
        }
        waitFor {
            readyPage(sourceUrl)?.let { web = it }
            ::web.isInitialized
        }
        js(script = "document.getElementById('draft').value='Unsent 日本語 draft';true")
    }
    @After fun cleanup() {
        ime?.close()
        if (::container.isInitialized) {
            closeEditor()
            runBlocking {
                otherSpaceId?.let { container.spaces.delete(it) }
                if (::spaceId.isInitialized) container.spaces.delete(spaceId)
                if (::engine.isInitialized) container.engines.delete(engine.id)
                if (::originalSettings.isInitialized) container.settings.update { originalSettings }
            }
        }
        main { originalClip?.let(clipboard::setPrimaryClip) ?: clipboard.clearPrimaryClip() }
        if (::server.isInitialized) server.close()
        if (::originalSize.isInitialized) shell("wm size $originalSize")
    }

    @Test fun phoneAddressActionsCopyShareAndPreserveLivePage() {
        openAddress()
        input.assertTextEquals(sourceUrl)
        capture("phone-top-light")
        input.performTextInputSelection(TextRange(8, 15))
        copy.performClick()
        var copied: String? = null
        main { copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString() }
        assertEquals(sourceUrl, copied)
        input.assertTextEquals(sourceUrl)
        assertEquals(TextRange(8, 15), input.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.TextSelectionRange])
        val chooser = AtomicReference<Intent?>()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_CHOOSER) return null
                chooser.set(intent)
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            share.performClick()
            waitFor { chooser.get() != null }
            @Suppress("DEPRECATION") val send = chooser.get()!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
            assertEquals(Intent.ACTION_SEND, send.action)
            assertEquals("text/plain", send.type)
            assertEquals(sourceUrl, send.getStringExtra(Intent.EXTRA_TEXT))
        } finally { instrumentation.removeMonitor(monitor) }
        assertTrue(has("command-input")); assertSource()
        capture("phone-top-copied")
    }
    @Test fun editingHidesActionsUntilAddressIsReopenedAcrossLayoutChanges() {
        openAddress()
        input.performTextReplacement("https://typed.example/path")
        waitFor { !has("command-copy-page-link") }
        input.performTextReplacement(sourceUrl)
        copy.assertDoesNotExist(); share.assertDoesNotExist()
        runBlocking { container.settings.update { it.copy(theme = ThemeMode.DARK, commandBarLayout = CommandBarLayout.CENTERED) } }
        input.assertTextEquals(sourceUrl); copy.assertDoesNotExist()
        closeEditor(); openAddress(); copy.assertIsDisplayed(); share.assertIsDisplayed()
        assertSource()
    }
    @Test fun searchShortcutKeyboardEntryAndHomeDoNotOfferPageActions() {
        compose.onNodeWithTag("compact-search-button").performClick()
        waitFor { has("command-input") }
        input.assertTextEquals(sourceUrl); copy.assertDoesNotExist()
        closeEditor()
        main { compose.activity.window.callback.dispatchKeyEvent(AndroidKeyEvent(0, 0, AndroidKeyEvent.ACTION_DOWN,
            AndroidKeyEvent.KEYCODE_L, 0, AndroidKeyEvent.META_CTRL_ON)) }
        waitFor { has("command-input") }; copy.assertDoesNotExist(); closeEditor()
        homeSearch()
        assertEquals("", input.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
        copy.assertDoesNotExist()
        input.performTextReplacement(sourceUrl)
        copy.assertDoesNotExist(); share.assertDoesNotExist()
    }
    @Test fun bottomAddressUsesSameActionsOnDarkPhone() {
        runBlocking { container.settings.update { it.copy(theme = ThemeMode.DARK, bottomSearchBar = true) } }
        openAddress(); copy.assertIsDisplayed(); share.assertIsDisplayed()
        capture("phone-bottom-dark")
        assertSource()
    }
    @Test fun splitRightAddressCopiesThatPaneInWideDarkWindow() {
        resize(1000)
        val rightUrl = server.origin + "/two#right"
        val right = runBlocking {
            container.settings.update { it.copy(theme = ThemeMode.DARK, compactUiMode = CompactUiMode.ON) }
            container.tabs.create(spaceId, rightUrl, select = false).also { container.tabs.pair(tabId, it) }
        }
        waitFor { webViews().size == 2 && readyPage(rightUrl) != null }
        openAddress(right); input.assertTextEquals(rightUrl); copy.performClick()
        var copied: String? = null
        main { copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString() }
        assertEquals(rightUrl, copied)
        capture("split-right-dark")
        assertSource()
        assertEquals(right, runBlocking { container.workspace.dao.tab(tabId)!!.splitRightTabId })
    }
    @Test fun composingHidesActionsWithoutExecutingThePageCandidate() {
        ime = TestIme()
        val previous = ime!!.inputStartSequence
        openAddress()
        val ic = ime!!.connection(action = EditorInfo.IME_ACTION_GO, afterStart = previous)
        main { ic.setComposingText("にほん", 1) }
        waitFor { input.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text == "にほん" }
        copy.assertDoesNotExist(); share.assertDoesNotExist()
        main { ic.performEditorAction(EditorInfo.IME_ACTION_GO) }
        assertSource()
        main { ic.commitText(sourceUrl, 1); ic.finishComposingText() }
        waitFor { input.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text == sourceUrl }
        copy.assertDoesNotExist(); assertSource()
    }
    @Test fun phoneAddressOrdersPageActionsSiteVisitsAndSearchHistoryWithSearchHidden() = addressContextOrder(false)
    @Test fun splitAddressOrdersHistoryForTheTappedOriginInDarkTheme() = addressContextOrder(true)

    private fun addressContextOrder(wide: Boolean) {
        val second = FixtureServer()
        try {
            val activeUrl = if (wide) second.origin + "/two#right" else sourceUrl
            val origin = if (wide) second.origin else server.origin
            val target = if (wide) {
                resize(1000)
                runBlocking {
                    container.settings.update { it.copy(theme = ThemeMode.DARK) }
                    container.tabs.create(spaceId, activeUrl, select = false).also { container.tabs.pair(tabId, it) }
                }.also { waitFor { readyPage(activeUrl) != null } }
            } else tabId
            val term = "ああ"
            val now = System.currentTimeMillis() + 10_000
            var newer = 0L
            var older = 0L
            var unrelated = 0L
            runBlocking {
                newer = container.workspace.dao.addHistory(HistoryEntry(url = "$origin/related/newer", title = "Newer site visit", visitedAt = now + 1, spaceId = spaceId).entity())
                older = container.workspace.dao.addHistory(HistoryEntry(url = "$origin/related/older", title = "Older site visit", visitedAt = now, spaceId = spaceId).entity())
                val otherOrigin = if (wide) server.origin else second.origin
                unrelated = container.workspace.dao.addHistory(HistoryEntry(url = "$otherOrigin/unrelated", title = "Other origin visit", visitedAt = now + 2, spaceId = spaceId).entity())
                container.library.recordSearch(term, InputResolver.search(engine, term).url, spaceId)
                container.settings.update { it.copy(commandBar = it.commandBar.copy(showSearch = false)) }
            }
            openAddress(target)
            waitFor { has("suggestion:history:$newer") && has("suggestion:recent-search:$term") }
            val tags = listOf("suggestion:navigate", "suggestion:history:$newer", "suggestion:history:$older", "suggestion:recent-search:$term")
            val nodes = tags.map { compose.onNodeWithTag(it).assertIsDisplayed().fetchSemanticsNode() }
            val frame = compose.runOnIdle { nodes.map { it.boundsInWindow } }
            val tops = frame.map { it.top }
            assertTrue("Page URL, related visits and search terms keep their order", tops.zipWithNext().all { (first, next) -> first < next })
            frame.forEach {
                assertEquals("All suggestion rows keep the same height", frame.first().height, it.height, 1f)
                assertEquals("All suggestion rows keep the same width", frame.first().width, it.width, 1f)
            }
            compose.onNodeWithTag("suggestion:history:$unrelated").assertDoesNotExist()
            compose.onNodeWithTag("suggestion:tab:$target").assertDoesNotExist()
            share.assertIsDisplayed(); copy.performClick()
            var copied: String? = null
            main { copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString() }
            assertEquals(activeUrl, copied)
            capture(if (wide) "ordered-split-dark" else "ordered-phone-light")
            assertSource()
            closeEditor()
            runBlocking { container.settings.update { it.copy(commandBar = it.commandBar.copy(showHistory = false)) } }
            openAddress(target)
            copy.assertIsDisplayed()
            compose.onNodeWithTag("suggestion:history:$newer").assertDoesNotExist()
            compose.onNodeWithTag("suggestion:recent-search:$term").assertDoesNotExist()
            closeEditor()
        } finally { second.close() }
    }
    @Test fun homeAndAddressShowHistoryAndArrowEditsWithoutSearching() {
        val term = "京都の天気"
        runBlocking {
            container.library.recordSearch(term, InputResolver.search(engine, term).url, spaceId)
            container.spaces.create("Other query QA ${System.nanoTime()}")
            otherSpaceId = container.settings.settings.first().selectedSpaceId
            container.library.recordSearch("Other Space private query", InputResolver.search(engine, "other").url, otherSpaceId!!)
            container.spaces.select(spaceId)
        }
        waitFor { has("url-drop-$tabId") }
        openAddress()
        compose.onNodeWithTag("suggestion:recent-search:$term").assertIsDisplayed()
        compose.onNodeWithText("Other Space private query").assertDoesNotExist()
        closeEditor(); homeSearch()
        compose.onNodeWithTag("suggestion:recent-search:$term").assertIsDisplayed()
        val before = savedSearches().single().searchedAt
        capture("home-history-light")
        compose.onNodeWithTag("edit-recent-search:$term").performClick()
        input.assertTextEquals(term).assertIsFocused()
        assertEquals(before, savedSearches().single().searchedAt)
        assertEquals("about:blank", runBlocking { container.workspace.dao.tabs(spaceId).first { it.id == container.workspace.dao.spaces().first { it.id == spaceId }.activeTabId }.url })
        input.performTextReplacement("")
        compose.onNodeWithTag("suggestion:recent-search:$term").performTouchInput { longClick() }
        compose.onNodeWithTag("remove-recent-search:$term").performClick()
        waitFor { savedSearches().isEmpty() }
    }
    @Test fun executedSearchIsSavedAndHistoryTapRepeatsItWithoutDuplicates() {
        val term = "日本語 & 中文"
        openAddress(); input.performTextReplacement(term); input.performImeAction()
        waitFor { savedSearches().singleOrNull()?.query == term }
        val destination = InputResolver.search(engine, term).url
        waitFor { readyPage(destination) != null }
        homeSearch()
        input.performImeAction()
        assertTrue(has("command-input"))
        val before = savedSearches().single().searchedAt
        compose.onNodeWithTag("suggestion:recent-search:$term").performClick()
        waitFor { !has("command-input") && savedSearches().single().searchedAt > before }
        waitFor { readyPage(destination) != null }
        assertEquals(1, savedSearches().size)
    }
}
