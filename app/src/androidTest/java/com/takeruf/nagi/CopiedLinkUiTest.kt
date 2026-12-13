package com.takeruf.nagi

import android.os.ParcelFileDescriptor
import androidx.compose.runtime.*
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.browser.search.*
import com.takeruf.nagi.domain.model.*
import com.takeruf.nagi.ui.commandbar.CommandBar
import com.takeruf.nagi.ui.commandbar.LocalCopiedLinkClipboard
import com.takeruf.nagi.ui.theme.NagiTheme
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalTestApi::class)
class CopiedLinkUiTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var originalSize: String
    private val actions = mutableListOf<SuggestionAction>()
    private var shown by mutableStateOf(true)
    private var theme by mutableStateOf(ThemeMode.LIGHT)
    private var favorites by mutableStateOf(emptyList<Bookmark>())
    private var settings by mutableStateOf(BrowserSettings(commandBar = CommandBarSettings(true, false, false, false, false)))
    private val clipboard = object : CopiedLinkClipboard {
        var stamp = 1L
        var url = "https://example.test/one"
        var textClip = false
        var reads = 0
        val listeners = mutableSetOf<() -> Unit>()
        override fun metadata() = CopiedLinkMetadata(stamp, text = textClip, uri = !textClip,
            classifiedUrl = if (textClip) false else true)
        override fun read() = CopiedLinkContent(stamp, url).also { reads++ }
        override fun subscribe(onChange: () -> Unit): () -> Unit {
            listeners += onChange
            return { listeners -= onChange }
        }
        fun replace(value: String, text: Boolean = false) {
            stamp++; url = value; textClip = text; listeners.toList().forEach { it() }
        }
    }

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    @Before fun saveSize() {
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
    }

    @After fun restoreSize() { shell("wm size $originalSize") }

    private fun start(width: Int, dark: Boolean = false) {
        val density = instrumentation.targetContext.resources.displayMetrics.density
        shell("wm size ${(width * density).toInt()}x${(820 * density).toInt()}")
        instrumentation.waitForIdleSync()
        theme = if (dark) ThemeMode.DARK else ThemeMode.LIGHT
        compose.setContent {
            NagiTheme(theme) {
                CompositionLocalProvider(LocalCopiedLinkClipboard provides clipboard) {
                    if (shown) CommandBar("", WorkspaceSnapshot(searchEngines = DefaultSearchEngines.all, bookmarks = favorites), settings,
                        onDismiss = { shown = false }, onExecute = { actions += it }, animateEntrance = false)
                }
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("suggestion:clipboard").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle(); instrumentation.waitForIdleSync(); android.os.SystemClock.sleep(300)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "copied-link-$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test fun phoneFavoritesLeadCopiedLinkAndArrowsReachItBelowALargeGrid() = favoritesFirst(text = false)
    @Test fun phoneDarkFavoritesLeadCopiedTextAndArrowsReachItBelowALargeGrid() = favoritesFirst(text = true)

    private fun favoritesFirst(text: Boolean) {
        FixtureServer().use { server ->
            fun items(count: Int) = List(count) { Bookmark("copied-order-$it", "${server.origin}/favorite-$it",
                listOf("Gmail", "ChatGPT", "GitHub")[it % 3], isFavorite = true) }
            clipboard.textClip = text
            if (text) clipboard.url = "asa"
            favorites = items(3)
            start(411, dark = text)
            val automaticReads = if (text) 1 else 0
            val input = compose.onNodeWithTag("command-input")
            val tiles = compose.onNodeWithTag("phone-favorites-grid").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val copied = compose.onNodeWithTag("suggestion:clipboard").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("Favorites appear above copied text and links", tiles.bottom <= copied.top)
            compose.onNodeWithTag("suggestion:clipboard").assertIsNotSelected()
            input.performImeAction()
            compose.runOnIdle { assertEquals(automaticReads, clipboard.reads); assertTrue(actions.isEmpty()) }
            screenshot(if (text) "favorites-first-dark-text" else "favorites-first-light-link")
            // Legacy collections can be larger than today's new-Favorite limit.
            compose.runOnIdle { favorites = items(48) }
            compose.onNodeWithTag("suggestion:clipboard").assertIsNotDisplayed()
            input.performKeyInput { pressKey(Key.DirectionDown) }
            compose.onNodeWithTag("suggestion:clipboard").assertIsSelected().assertIsDisplayed()
            input.assertIsFocused()
            compose.runOnIdle { assertEquals(automaticReads, clipboard.reads); assertTrue(actions.isEmpty()) }
            input.performKeyInput { pressKey(Key.Enter) }
            compose.runOnIdle { assertEquals(automaticReads + 1, clipboard.reads); assertEquals(1, actions.size) }
            assertEquals("", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
            compose.runOnIdle { settings = settings.copy(commandBar = settings.commandBar.copy(showSearch = false)) }
            compose.onNodeWithTag("phone-favorites-grid").assertDoesNotExist()
            compose.onNodeWithTag("suggestion:clipboard").assertDoesNotExist()
            compose.runOnIdle { settings = settings.copy(commandBar = settings.commandBar.copy(showSearch = true)) }
            compose.onNodeWithTag("phone-favorite-copied-order-0").assertIsDisplayed()
            val expectedReads = automaticReads * 2 + 1
            if (text) compose.waitUntil(10_000) { compose.runOnIdle { clipboard.reads } >= expectedReads }
            compose.runOnIdle { assertEquals(expectedReads, clipboard.reads); assertEquals(1, actions.size) }
        }
    }

    @Test fun phoneHiddenRevealHideAndReplacementNeverPasteOrOpenAutomatically() {
        start(411)
        val input = compose.onNodeWithTag("command-input")
        compose.onNodeWithTag("suggestion:clipboard").assertIsNotSelected()
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertDoesNotExist()
        input.performImeAction()
        compose.runOnIdle { assertEquals(0, clipboard.reads); assertTrue(actions.isEmpty()) }
        screenshot("phone-light-hidden")
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertTextEquals("example.test/one")
        input.assertIsFocused()
        compose.runOnIdle { assertEquals(1, clipboard.reads); assertTrue(actions.isEmpty()) }
        screenshot("phone-light-revealed")
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, clipboard.reads) }
        input.performTextReplacement("draft 日本語")
        compose.onNodeWithTag("suggestion:clipboard").assertDoesNotExist()
        input.assertTextEquals("draft 日本語")
        input.performTextReplacement("")
        compose.onNodeWithTag("suggestion:clipboard").assertIsDisplayed()
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.runOnIdle { clipboard.replace("https://example.test/newest") }
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("suggestion:clipboard").performClick()
        compose.runOnIdle { assertEquals(listOf(SuggestionAction.Navigate("https://example.test/newest")), actions) }
        assertEquals("", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test fun wideDarkAndCenteredKeepTheEditorAndRespectSearchVisibility() {
        start(1000, dark = true)
        compose.onNodeWithTag("clipboard-reveal").performClick()
        screenshot("wide-dark-revealed")
        compose.runOnIdle { settings = settings.copy(commandBarLayout = CommandBarLayout.CENTERED) }
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertTextEquals("example.test/one")
        screenshot("centered-dark-revealed")
        val input = compose.onNodeWithTag("command-input")
        input.performTextReplacement("draft 中文")
        compose.runOnIdle { theme = ThemeMode.LIGHT; settings = settings.copy(commandBarLayout = CommandBarLayout.ANCHORED) }
        input.assertTextEquals("draft 中文").assertIsFocused()
        compose.onNodeWithTag("suggestion:clipboard").assertDoesNotExist()
        input.performTextReplacement("")
        compose.onNodeWithTag("clipboard-url", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { settings = settings.copy(commandBar = settings.commandBar.copy(showSearch = false)) }
        compose.onNodeWithTag("suggestion:clipboard").assertDoesNotExist()
        compose.onNodeWithTag("command-suggestions").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, clipboard.reads); assertTrue(actions.isEmpty()) }
    }

    @Test fun arrowsSelectTheHiddenLinkAndUnsupportedClipboardContentDoesNotNavigate() {
        start(411)
        val input = compose.onNodeWithTag("command-input")
        input.performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("suggestion:clipboard").assertIsSelected()
        input.performKeyInput { pressKey(Key.Enter) }
        compose.runOnIdle { assertEquals(listOf(SuggestionAction.Navigate("https://example.test/one")), actions); actions.clear() }
        compose.runOnIdle { clipboard.replace("ftp://example.test/file") }
        compose.onNodeWithTag("suggestion:clipboard").performClick()
        compose.onNodeWithTag("suggestion:clipboard").assertDoesNotExist()
        compose.runOnIdle { assertTrue(actions.isEmpty()) }
    }

    @Test fun phoneDarkCopiedTextStaysHiddenUntilRevealedAndSearchesTheLatestTextOnExplicitSelection() {
        clipboard.textClip = true
        clipboard.url = "asa"
        settings = settings.copy(defaultSearchEngineId = "baidu", bottomSearchBar = true)
        start(411, dark = true)
        val input = compose.onNodeWithTag("command-input")
        compose.onNodeWithTag("suggestion:clipboard").assertTextContains(instrumentation.targetContext.getString(R.string.ui_copied_text))
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        input.performImeAction()
        compose.runOnIdle { assertEquals(1, clipboard.reads); assertTrue(actions.isEmpty()) }
        screenshot("phone-dark-text-hidden")
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertTextEquals("asa")
        input.assertIsFocused()
        screenshot("phone-dark-text-revealed")
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, clipboard.reads); assertTrue(actions.isEmpty()) }
        compose.onNodeWithTag("clipboard-reveal").performClick()
        val latest = "chatgpt 日本語 & 中文\n한국어"
        compose.runOnIdle { clipboard.replace(latest, text = true) }
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        input.performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.Enter) }
        compose.runOnIdle {
            val engine = DefaultSearchEngines.all.first { it.id == "baidu" }
            assertEquals(listOf(SuggestionAction.Navigate(InputResolver.search(engine, latest).url)), actions)
        }
        assertEquals("", input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test fun phoneShowsEmbeddedLinksWithoutRevealingTextAndArrowsCanOpenOne() {
        val first = "https://example.test/one"
        val second = "https://example.test/two"
        clipboard.textClip = true
        clipboard.url = "See $first and $second."
        settings = settings.copy(defaultSearchEngineId = "google")
        start(411, dark = true)
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        val search = compose.onNodeWithTag("suggestion:clipboard")
        val url = compose.onNodeWithTag("suggestion:clipboard-url:0")
        assertTrue(search.fetchSemanticsNode().boundsInRoot.bottom <= url.fetchSemanticsNode().boundsInRoot.top)
        screenshot("phone-dark-automatic-links")
        search.performClick()
        val engine = DefaultSearchEngines.all.first { it.id == "google" }
        compose.runOnIdle {
            assertEquals(listOf(SuggestionAction.Navigate(InputResolver.search(engine, clipboard.url).url)), actions)
            actions.clear()
        }
        val input = compose.onNodeWithTag("command-input")
        input.performKeyInput { repeat(3) { pressKey(Key.DirectionDown) } }
        compose.onNodeWithTag("suggestion:clipboard-url:1").assertIsSelected()
        input.performKeyInput { pressKey(Key.Enter) }
        compose.runOnIdle { assertEquals(listOf(SuggestionAction.Navigate(second)), actions) }
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("clipboard-reveal").performClick()
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { theme = ThemeMode.LIGHT }
        compose.onNodeWithTag("suggestion:clipboard-url:1").assertIsDisplayed()
        screenshot("phone-light-automatic-links")
        val replacement = "https://example.test/next"
        compose.runOnIdle { clipboard.replace("Next: $replacement", text = true) }
        val label = instrumentation.targetContext.getString(R.string.ui_open_1_s, replacement)
        compose.onNodeWithTag("suggestion:clipboard-url:0").assertContentDescriptionEquals(label)
        compose.onNodeWithTag("suggestion:clipboard-url:1").assertDoesNotExist()
    }

    @Test fun wideCopiedTextKeepsRevealAndQueryRulesAcrossLayoutsAndDensities() {
        clipboard.textClip = true
        clipboard.url = "日本語 & 中文\n次の行"
        start(1000)
        compose.onNodeWithTag("clipboard-reveal").performClick()
        val input = compose.onNodeWithTag("command-input")
        for (layout in CommandBarLayout.entries) for (compact in listOf(CompactUiMode.ON, CompactUiMode.OFF)) {
            compose.runOnIdle { settings = settings.copy(commandBarLayout = layout, compactUiMode = compact) }
            compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertTextEquals(clipboard.url)
            input.assertIsFocused()
        }
        screenshot("wide-light-text-revealed")
        input.performTextReplacement("保持する入力")
        compose.onNodeWithTag("suggestion:clipboard").assertDoesNotExist()
        input.assertTextEquals("保持する入力")
        input.performTextReplacement("")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("suggestion:clipboard").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("clipboard-text", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { settings = settings.copy(commandBar = settings.commandBar.copy(showSearch = false)) }
        compose.onNodeWithTag("suggestion:clipboard").assertDoesNotExist()
        compose.runOnIdle { assertEquals(3, clipboard.reads); assertTrue(actions.isEmpty()) }
    }
}
