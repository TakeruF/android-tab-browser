package com.takeruf.nagi

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.data.room.BookmarkEntity
import com.takeruf.nagi.data.room.entity
import com.takeruf.nagi.domain.model.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*
import java.io.File

/** The real phone home, Command Bar, repository actions and retained WebViews. */
class PhoneShortcutsUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var container: AppContainer
    private lateinit var server: FixtureServer
    private lateinit var originalSettings: BrowserSettings
    private lateinit var originalSize: String
    private var originalFavorites = emptyList<BookmarkEntity>()
    private var favoritesBackedUp = false
    private lateinit var space: String
    private lateinit var otherSpace: String
    private lateinit var home: String
    private lateinit var pin: String
    private lateinit var otherPin: String
    private lateinit var pinView: WebView
    private val ids = listOf("phone-qa-gmail", "phone-qa-chatgpt", "phone-qa-github")

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }
    private fun favorites() = runBlocking { container.workspace.dao.observeBookmarks().first().filter { it.isFavorite } }
    private fun node(tag: String, search: Boolean = false) = compose.onNode(hasTestTag(tag) and
        hasAnyAncestor(hasTestTag(if (search) "command-panel" else "new-tab-page")))
    private fun shown(tag: String, search: Boolean = false) = compose.onAllNodes(hasTestTag(tag) and
        hasAnyAncestor(hasTestTag(if (search) "command-panel" else "new-tab-page"))).fetchSemanticsNodes().isNotEmpty()
    private fun view(url: String): WebView? {
        fun find(value: View): List<WebView> = when (value) {
            is WebView -> listOf(value)
            is ViewGroup -> (0 until value.childCount).flatMap { find(value.getChildAt(it)) }
            else -> emptyList()
        }
        var result: WebView? = null
        compose.runOnIdle { result = find(compose.activity.window.decorView).firstOrNull { it.isShown && it.url == url && it.progress == 100 } }
        return result
    }
    private fun js(web: WebView, script: String): String {
        val result = CompletableDeferred<String>()
        compose.runOnIdle { web.evaluateJavascript(script) { result.complete(it) } }
        return runBlocking { withTimeout(10_000) { result.await() } }
    }
    private fun capture(name: String) {
        compose.waitForIdle(); instrumentation.waitForIdleSync(); android.os.SystemClock.sleep(300)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(compose.activity.getExternalFilesDir(null), "phone-shortcuts-$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Before fun setup() {
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
        val density = compose.activity.resources.displayMetrics.density
        shell("wm size ${(411 * density).toInt()}x${(820 * density).toInt()}")
        server = FixtureServer()
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            originalSettings = container.settings.settings.first()
            originalFavorites = favorites()
            favoritesBackedUp = true
            originalFavorites.forEach { container.library.removeBookmark(it.id) }
            ids.zip(listOf("Gmail", "ChatGPT", "GitHub")).forEachIndexed { index, (id, title) ->
                container.workspace.dao.putBookmark(Bookmark(id, "${server.origin}/ua-shortcut-$index", title,
                    isFavorite = true, createdAt = index.toLong()).entity())
            }
            container.settings.update { BrowserSettings(automaticSearchRegion = false, theme = ThemeMode.LIGHT,
                commandBarLayoutNoticeDismissed = true) }
            container.spaces.create("Phone shortcuts other ${System.nanoTime()}")
            otherSpace = container.settings.settings.first().selectedSpaceId
            otherPin = container.tabs.create(otherSpace, "about:blank", select = false)
            container.tabs.togglePin(otherPin)
            container.spaces.create("Phone shortcuts QA ${System.nanoTime()}")
            space = container.settings.settings.first().selectedSpaceId
            home = container.workspace.dao.spaces().first { it.id == space }.activeTabId!!
            pin = container.tabs.create(space, "${server.origin}/ua-retained-pin")
            container.tabs.togglePin(pin)
        }
        compose.waitUntil(20_000) { view("${server.origin}/ua-retained-pin") != null }
        pinView = view("${server.origin}/ua-retained-pin")!!
        js(pinView, "window.shortcutToken='retained';document.getElementById('draft').value='保持する日本語';true")
        runBlocking { container.tabs.select(home) }
        compose.waitUntil(10_000) { shown("phone-favorites-grid") }
    }

    @After fun cleanup() {
        runBlocking {
            if (::container.isInitialized) {
                if (favoritesBackedUp) {
                    favorites().filter { it.id !in originalFavorites.map { item -> item.id } }.forEach { container.library.removeBookmark(it.id) }
                    originalFavorites.forEach { container.workspace.dao.putBookmark(it) }
                }
                if (::space.isInitialized) container.spaces.delete(space)
                if (::otherSpace.isInitialized) container.spaces.delete(otherSpace)
                if (::originalSettings.isInitialized) container.settings.update { originalSettings }
            }
        }
        if (::server.isInitialized) server.close()
        if (::originalSize.isInitialized) shell("wm size $originalSize")
    }

    private fun assertThreeColumns(search: Boolean) {
        val field = compose.onNodeWithTag(if (search) "command-input-row" else "new-tab-search").fetchSemanticsNode().boundsInRoot
        val tiles = ids.map { node("phone-favorite-$it", search).assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        assertTrue("Shortcuts sit below search", tiles.first().top >= field.bottom)
        assertEquals(tiles[0].top, tiles[1].top, 1f); assertEquals(tiles[0].top, tiles[2].top, 1f)
        assertTrue(tiles[0].right < tiles[1].left && tiles[1].right < tiles[2].left)
        assertEquals(tiles[0].width, tiles[2].width, 1f)
        assertTrue("Phone shortcuts have a shorter vertical footprint", tiles[0].height <= 72 * compose.activity.resources.displayMetrics.density + 1)
        if (!search) {
            assertEquals("The search field itself starts centered",
                compose.onNodeWithTag("new-tab-page").fetchSemanticsNode().boundsInRoot.center.y, field.center.y, 1f)
            val heading = compose.onNodeWithTag("home-add-favorite").fetchSemanticsNode().boundsInRoot
            assertTrue("No spacer below phone search", heading.top - field.bottom <= 8 * compose.activity.resources.displayMetrics.density)
            compose.onNodeWithTag("home-add-pin").assertDoesNotExist()
            compose.onNodeWithTag("home-edit-pins").assertDoesNotExist()
        }
        node("phone-shortcut-actions-favorite-${ids[0]}", search).assertDoesNotExist()
        if (search) node("phone-pinned-$pin", true).assertIsDisplayed() else node("phone-pinned-$pin").assertDoesNotExist()
        node("phone-pinned-$otherPin", search).assertDoesNotExist()
    }

    @Test fun phoneLightHomeAndSearchShowThreeColumnsAndKeepLivePinnedPages() = exercise(false, ThemeMode.LIGHT)
    @Test fun phoneDarkBottomSearchKeepsShortcutsAndTypingAcrossLayouts() = exercise(true, ThemeMode.DARK)

    private fun exercise(bottom: Boolean, theme: ThemeMode) {
        runBlocking { container.settings.update { it.copy(bottomSearchBar = bottom, theme = theme) } }
        assertThreeColumns(search = false)
        capture(if (bottom) "dark-home" else "light-home")
        compose.onNodeWithTag("new-tab-search").performClick()
        compose.waitUntil(10_000) { shown("phone-favorites-grid", search = true) }
        assertThreeColumns(search = true)
        capture(if (bottom) "dark-search" else "light-search")
        val input = compose.onNodeWithTag("command-input")
        input.performTextReplacement("下書き 中文")
        node("phone-shortcuts", search = true).assertDoesNotExist()
        runBlocking { container.settings.update { it.copy(commandBarLayout = CommandBarLayout.CENTERED,
            theme = if (theme == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT) } }
        input.assertTextEquals("下書き 中文").assertIsFocused()
        input.performTextReplacement("")
        compose.waitUntil(10_000) { shown("phone-favorites-grid", search = true) }
        node("phone-favorites-grid", search = true).assertIsDisplayed()
        runBlocking { container.settings.update { it.copy(commandBar = it.commandBar.copy(showSearch = false)) } }
        compose.waitUntil(10_000) { !shown("phone-favorites-grid", search = true) }
        node("phone-pinned-$pin", search = true).assertIsDisplayed()
        runBlocking { container.settings.update { it.copy(commandBar = it.commandBar.copy(showTabs = false)) } }
        compose.waitUntil(10_000) { !shown("phone-shortcuts", search = true) }
        runBlocking { container.settings.update { it.copy(commandBar = CommandBarSettings(), commandBarLayout = CommandBarLayout.ANCHORED) } }
        compose.waitUntil(10_000) { shown("phone-pinned-$pin", search = true) }
        node("phone-pinned-$pin", search = true).performClick()
        compose.waitUntil(15_000) { view("${server.origin}/ua-retained-pin") != null }
        assertSame(pinView, view("${server.origin}/ua-retained-pin"))
        assertEquals("\"保持する日本語\"", js(pinView, "document.getElementById('draft').value"))
        assertEquals("\"retained\"", js(pinView, "window.shortcutToken"))
        assertEquals(1, server.requests.count { it.path == "/ua-retained-pin" })
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("compact-tabs-button").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("compact-tabs-button").performClick()
        compose.onNodeWithTag("sidebar-tab-$pin").assertIsDisplayed()
        compose.onNodeWithTag("tab-pinned-$pin", useUnmergedTree = true).assertIsDisplayed()
        assertTrue("Pinned pages lead the phone tab list",
            compose.onNodeWithTag("sidebar-tab-$pin").fetchSemanticsNode().boundsInRoot.top <
                compose.onNodeWithTag("sidebar-tab-$home").fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithTag("favorites-grid").assertDoesNotExist()
        compose.onNodeWithTag("sidebar-pinned-drop").assertDoesNotExist()
        capture(if (bottom) "dark-tabs" else "light-tabs")
        compose.onNodeWithContentDescription("Space actions").performClick()
        compose.onNodeWithText("Edit Space").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.ui_close_1_s,
            compose.activity.getString(R.string.ui_tabs))).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("compact-tab-sheet").fetchSemanticsNodes().isEmpty() }
        runBlocking { container.tabs.select(home) }
        compose.waitUntil(10_000) { shown("phone-favorite-${ids[0]}") }
        val before = favorites().map { Triple(it.id, it.title, it.url) }
        node("phone-favorite-${ids[0]}").performClick()
        compose.waitUntil(15_000) { server.requests.any { it.path == "/ua-shortcut-0" } }
        assertEquals(before, favorites().map { Triple(it.id, it.title, it.url) })
        runBlocking { container.tabs.select(home) }
        compose.waitUntil(10_000) { shown("phone-favorites-grid") }
        compose.onNodeWithTag("compact-tabs-button").performClick()
        compose.onNodeWithTag("tab-actions-$pin").performClick()
        compose.onNodeWithTag("tab-toggle-pin-$pin").performClick()
        compose.waitUntil(10_000) { runBlocking { container.workspace.dao.tab(pin)?.isPinned == false } }
        compose.onNodeWithTag("tab-pinned-$pin", useUnmergedTree = true).assertDoesNotExist()
        assertNull(runBlocking { container.workspace.dao.tab(pin)!!.closedAt })
        closeTabSheet()
        node("phone-pinned-$pin").assertDoesNotExist()
    }

    @Test fun phoneLightHomeCanAddEditRemoveAndPinWithoutLongPress() = manageHome(ThemeMode.LIGHT)
    @Test fun phoneDarkHomeCanAddEditRemoveAndPinWithoutLongPress() = manageHome(ThemeMode.DARK)

    private fun homeControl(tag: String): SemanticsNodeInteraction = compose.onNodeWithTag(tag).performScrollTo().also {
        val bounds = it.fetchSemanticsNode().boundsInRoot
        val palette = compose.onNodeWithTag("customize-new-tab").fetchSemanticsNode().boundsInRoot
        if (bounds.right > palette.left && bounds.bottom > palette.top) {
            compose.onNodeWithTag("new-tab-shortcuts-scroll").performSemanticsAction(SemanticsActions.ScrollBy) { scroll ->
                scroll(0f, bounds.bottom - palette.top + 8 * compose.activity.resources.displayMetrics.density)
            }
        }
    }

    private fun closeTabSheet() {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.ui_close_1_s,
            compose.activity.getString(R.string.ui_tabs))).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("compact-tab-sheet").fetchSemanticsNodes().isEmpty() }
    }

    private fun manageHome(theme: ThemeMode) {
        runBlocking { container.settings.update { it.copy(theme = theme) } }
        val tabsBefore = runBlocking { container.workspace.dao.tabs(space).map { it.id }.toSet() }
        compose.onNodeWithTag("home-add-favorite").assertIsDisplayed().performClick()
        compose.onNodeWithTag("home-enter-favorite-url").performClick()
        compose.onNodeWithTag("save-favorite").assertIsNotEnabled()
        compose.onNodeWithTag("favorite-name").performTextReplacement("Added 日本語")
        compose.onNodeWithTag("favorite-url").performTextReplacement("javascript:alert(1)")
        compose.onNodeWithTag("save-favorite").assertIsNotEnabled()
        compose.onNodeWithTag("favorite-url").performTextReplacement("${server.origin}/ua-shortcut-0")
        compose.onNodeWithTag("save-favorite").assertIsNotEnabled()
        val url = "${server.origin}/ua-added-from-home"
        compose.onNodeWithTag("favorite-url").performTextReplacement(url)
        capture("${theme.name.lowercase()}-add-editor")
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("favorite-editor").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithTag("favorite-name").assertTextContains("Added 日本語")
        compose.onNodeWithTag("favorite-url").assertTextContains(url)
        compose.onNodeWithTag("save-favorite").performClick()
        compose.waitUntil(10_000) { favorites().any { it.url == url } }
        val added = favorites().single { it.url == url }
        homeControl("home-edit-favorites").performClick()
        compose.onNodeWithTag("home-rename-favorite-${added.id}").performScrollTo().performClick()
        compose.onNodeWithTag("favorite-name").performTextReplacement("Renamed favorite")
        compose.onNodeWithTag("save-favorite").performClick()
        compose.waitUntil(10_000) { favorites().any { it.id == added.id && it.title == "Renamed favorite" } }
        assertEquals(tabsBefore, runBlocking { container.workspace.dao.tabs(space).map { it.id }.toSet() })

        // Saving an open page creates a shortcut without converting/closing its live tab.
        runBlocking { container.tabs.select(pin) }
        compose.waitUntil(15_000) { view("${server.origin}/ua-retained-pin") != null }
        val live = view("${server.origin}/ua-retained-pin")!!
        js(live, "window.managementToken='live';document.getElementById('draft').value='保持する入力';true")
        runBlocking { container.tabs.select(home) }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("home-add-favorite").fetchSemanticsNodes().isNotEmpty() }
        homeControl("home-add-favorite").performClick()
        compose.onNodeWithTag("home-add-tab-$pin").performScrollTo().performClick()
        compose.waitUntil(10_000) { favorites().any { it.url == "${server.origin}/ua-retained-pin" } }
        assertNull(runBlocking { container.workspace.dao.tab(pin)!!.closedAt })
        assertEquals(home, runBlocking { container.workspace.dao.spaces().first { it.id == space }.activeTabId })
        runBlocking { container.tabs.select(pin) }
        compose.waitUntil(15_000) { view("${server.origin}/ua-retained-pin") != null }
        assertSame(live, view("${server.origin}/ua-retained-pin"))
        assertEquals("\"live\"", js(live, "window.managementToken"))
        assertEquals("\"保持する入力\"", js(live, "document.getElementById('draft').value"))
        runBlocking { container.tabs.select(home) }
        compose.waitUntil(10_000) { shown("phone-favorites-grid") }
        compose.onNodeWithTag("home-add-pin").assertDoesNotExist()
        compose.onNodeWithTag("home-edit-pins").assertDoesNotExist()

        val newPin = runBlocking { container.tabs.create(space, "${server.origin}/ua-home-pin", select = false) }
        compose.onNodeWithTag("compact-tabs-button").performClick()
        val pinActions = compose.onNodeWithTag("tab-actions-$newPin")
        assertTrue("Phone tab actions keep a full touch target", pinActions.fetchSemanticsNode().boundsInRoot.width >=
            48 * compose.activity.resources.displayMetrics.density)
        pinActions.performClick()
        compose.onNodeWithTag("tab-toggle-pin-$newPin").performClick()
        compose.waitUntil(10_000) { runBlocking { container.workspace.dao.tab(newPin)?.isPinned == true } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("tab-pinned-$newPin", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("Pinned pages stay above the selected ordinary home tab",
            compose.onNodeWithTag("sidebar-tab-$newPin").fetchSemanticsNode().boundsInRoot.top <
                compose.onNodeWithTag("sidebar-tab-$home").fetchSemanticsNode().boundsInRoot.top)
        assertEquals(home, runBlocking { container.workspace.dao.spaces().first { it.id == space }.activeTabId })
        capture("${theme.name.lowercase()}-sheet-pins")
        compose.onNodeWithTag("tab-actions-$newPin").performClick()
        compose.onNodeWithTag("tab-toggle-pin-$newPin").performClick()
        compose.waitUntil(10_000) { runBlocking { container.workspace.dao.tab(newPin)?.isPinned == false } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("tab-pinned-$newPin", useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
        closeTabSheet()
        assertNull(runBlocking { container.workspace.dao.tab(newPin)!!.closedAt })
        homeControl("home-edit-favorites").performClick()
        compose.onNodeWithTag("home-remove-favorite-${added.id}").performScrollTo().performClick()
        compose.waitUntil(10_000) { favorites().none { it.id == added.id } }
        compose.onNodeWithText("Done").performClick()
        capture("${theme.name.lowercase()}-home-management")

        runBlocking { favorites().forEach { container.library.removeBookmark(it.id) } }
        compose.waitUntil(10_000) { favorites().isEmpty() }
        homeControl("home-add-favorite").assertIsEnabled()
        compose.onNodeWithTag("home-edit-favorites").assertIsNotEnabled()
        compose.onNodeWithTag("home-add-favorite").performClick()
        compose.onNodeWithTag("home-enter-favorite-url").performClick()
        compose.onNodeWithTag("favorite-name").performTextReplacement("Recovered empty home")
        compose.onNodeWithTag("favorite-url").performTextReplacement("${server.origin}/ua-empty-recovery")
        compose.onNodeWithTag("save-favorite").performClick()
        compose.waitUntil(10_000) { favorites().any { it.title == "Recovered empty home" } }
        compose.onNodeWithTag("new-tab-shortcuts-scroll").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -100_000f) }
        assertEquals("Home search returns to the center at rest",
            compose.onNodeWithTag("new-tab-page").fetchSemanticsNode().boundsInRoot.center.y,
            compose.onNodeWithTag("new-tab-search").fetchSemanticsNode().boundsInRoot.center.y, 1f)
    }

    @Test fun favoriteDragReordersAcrossColumnsAndCancelKeepsTheOrder() {
        val source = node("phone-favorite-${ids[0]}")
        val first = source.fetchSemanticsNode().boundsInRoot
        val last = node("phone-favorite-${ids[2]}").fetchSemanticsNode().boundsInRoot
        val start = Offset(first.width / 2, first.height / 2)
        val end = start + (last.center - first.center)
        source.performTouchInput { down(start); advanceEventTime(650); moveTo(end, delayMillis = 120) }
        node("phone-favorite-drag-preview").assertIsDisplayed()
        source.performTouchInput { cancel() }
        assertEquals(ids, favorites().map { it.id })
        source.performTouchInput { down(start); advanceEventTime(650); moveTo(end, delayMillis = 120); up() }
        compose.waitUntil(10_000) { favorites().map { it.id } == listOf(ids[1], ids[2], ids[0]) }
        assertEquals(setOf("Gmail", "ChatGPT", "GitHub"), favorites().map { it.title }.toSet())
        runBlocking { container.workspace.dao.putBookmark(Bookmark("phone-qa-fourth", "${server.origin}/fourth", "Fourth favorite",
            isFavorite = true, createdAt = System.currentTimeMillis()).entity()) }
        compose.waitUntil(10_000) { shown("phone-favorite-phone-qa-fourth") }
        val fourth = node("phone-favorite-phone-qa-fourth").fetchSemanticsNode().boundsInRoot
        assertTrue("The fourth favorite wraps to a second row", fourth.top > node("phone-favorite-${ids[1]}").fetchSemanticsNode().boundsInRoot.bottom)
        assertEquals("Extra shortcuts do not move the search field",
            compose.onNodeWithTag("new-tab-page").fetchSemanticsNode().boundsInRoot.center.y,
            compose.onNodeWithTag("new-tab-search").fetchSemanticsNode().boundsInRoot.center.y, 1f)
        capture("four-favorites")
    }

    @androidx.test.filters.SdkSuppress(minSdkVersion = 28)
    @Test fun copiedLinkAndFavoriteTilesShareEmptySearchWithoutAutomaticNavigation() {
        val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
        var original: android.content.ClipData? = null
        compose.runOnIdle {
            original = clipboard.primaryClip
            clipboard.setPrimaryClip(android.content.ClipData.newRawUri("QA link",
                android.net.Uri.parse("${server.origin}/ua-copied-with-tiles")))
        }
        try {
            compose.onNodeWithTag("new-tab-search").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("suggestion:clipboard").fetchSemanticsNodes().isNotEmpty() }
            node("phone-favorites-grid", search = true).assertIsDisplayed()
            assertTrue("Favorites lead the copied-link candidate",
                node("phone-favorites-grid", search = true).fetchSemanticsNode().boundsInRoot.bottom <=
                    compose.onNodeWithTag("suggestion:clipboard").fetchSemanticsNode().boundsInRoot.top)
            compose.onNodeWithTag("command-input").performImeAction()
            compose.runOnIdle { assertFalse(server.requests.any { it.path == "/ua-copied-with-tiles" }) }
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_DPAD_DOWN)
            compose.onNodeWithTag("suggestion:clipboard").assertIsSelected()
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_ENTER)
            compose.waitUntil(15_000) { server.requests.any { it.path == "/ua-copied-with-tiles" } }
            assertEquals(home, runBlocking { container.workspace.dao.spaces().first { it.id == space }.activeTabId })
        } finally {
            compose.runOnIdle { original?.let(clipboard::setPrimaryClip) ?: clipboard.clearPrimaryClip() }
        }
    }

    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    @Test fun openingFavoriteActionsWithACopiedLinkKeepsTheScrolledTileInPlace() {
        val last = "phone-qa-scroll-24"
        runBlocking { (1..24).forEach { index ->
            container.workspace.dao.putBookmark(Bookmark("phone-qa-scroll-$index", "${server.origin}/scroll-$index",
                "Scroll favorite $index", isFavorite = true, createdAt = (index + 10).toLong()).entity())
        } }
        val clipboard = compose.activity.getSystemService(android.content.ClipboardManager::class.java)
        var original: android.content.ClipData? = null
        compose.runOnIdle {
            original = clipboard.primaryClip
            clipboard.setPrimaryClip(android.content.ClipData.newRawUri("QA link", android.net.Uri.parse("${server.origin}/copied-for-menu")))
        }
        try {
            compose.onNodeWithTag("new-tab-search").performClick()
            // The copied-link row follows this legacy collection and starts offscreen.
            compose.onNodeWithTag("command-suggestions").performScrollToNode(hasTestTag("suggestion:clipboard"))
            compose.onNodeWithTag("suggestion:clipboard").assertIsDisplayed()
            // Cold IME binding can outlast synthetic long-press time. Compare positions
            // in the same keyboard viewport rather than before/after its first appearance.
            compose.waitUntil(10_000) {
                var ready = false
                var keyboardTop = 0f
                compose.runOnIdle {
                    val window = android.view.inspector.WindowInspector.getGlobalWindowViews().firstOrNull { it.hasWindowFocus() }
                    val ime = window?.let { androidx.core.view.ViewCompat.getRootWindowInsets(it) }
                    ready = ime?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true &&
                        ime.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom > 100 * compose.activity.resources.displayMetrics.density
                    if (ready) keyboardTop = window!!.height - ime!!.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom.toFloat()
                }
                ready && compose.onNodeWithTag("command-panel").fetchSemanticsNode().boundsInRoot.bottom <= keyboardTop + 2
            }
            // Scrolling back from the copied-link row can align the last row at the
            // viewport's top. Keep its earlier drag destination visible as well.
            val previousTile = node("phone-favorite-phone-qa-scroll-21", search = true).performScrollTo().assertIsDisplayed()
            val tile = node("phone-favorite-$last", search = true).performScrollTo().assertIsDisplayed()
            val before = tile.fetchSemanticsNode().boundsInRoot
            tile.performTouchInput { down(center); advanceEventTime(650); up() }
            compose.onNodeWithTag("edit-favorite-$last").assertIsDisplayed()
            compose.waitForIdle(); instrumentation.waitForIdleSync(); android.os.SystemClock.sleep(300)
            capture("scrolled-after-menu")
            tile.assertIsDisplayed()
            assertEquals("Opening actions retains the tile's scroll position", before.top, tile.fetchSemanticsNode().boundsInRoot.top, 2f)
            capture("scrolled-favorite-menu")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("edit-favorite-$last").fetchSemanticsNodes().isEmpty() }
            compose.waitForIdle(); instrumentation.waitForIdleSync(); android.os.SystemClock.sleep(300)
            capture("scrolled-menu-closed")
            assertEquals("Closing actions retains the tile's scroll position", before.top, tile.fetchSemanticsNode().boundsInRoot.top, 2f)
            val previous = previousTile.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val source = tile.fetchSemanticsNode().boundsInRoot
            val start = Offset(source.width / 2, source.height / 2)
            tile.performTouchInput { down(start); advanceEventTime(650); moveTo(start + previous.center - source.center, delayMillis = 120); up() }
            compose.waitUntil(10_000) {
                val order = favorites().map { it.id }
                order.indexOf(last) == order.indexOf("phone-qa-scroll-21") - 1
            }
        } finally {
            compose.runOnIdle { original?.let(clipboard::setPrimaryClip) ?: clipboard.clearPrimaryClip() }
        }
    }
}
