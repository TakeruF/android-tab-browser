package com.takeruf.nagi

import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.domain.model.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*

/** Real native-page texture, GPU shader execution, and retained document coverage. */
@SdkSuppress(minSdkVersion = 33)
class LiquidGlassUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var server: FixtureServer
    private lateinit var container: AppContainer
    private lateinit var originalSize: String

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    ).bufferedReader().use { it.readText() }

    private fun resize(width: Int) {
        val scale = compose.activity.resources.displayMetrics.density
        shell("wm size ${(width * scale).toInt()}x${(820 * scale).toInt()}")
        compose.waitUntil(10_000) { kotlin.math.abs(compose.activity.resources.configuration.screenWidthDp - width) < 20 }
        compose.waitForIdle()
    }

    private fun webViews(): List<WebView> {
        fun find(view: View): List<WebView> = when (view) {
            is WebView -> listOf(view)
            is ViewGroup -> (0 until view.childCount).flatMap { find(view.getChildAt(it)) }
            else -> emptyList()
        }
        var views = emptyList<WebView>()
        compose.runOnIdle { views = find(compose.activity.window.decorView).filter { it.isShown && it.width > 0 } }
        return views
    }

    private fun js(view: WebView, expression: String): String {
        val result = CompletableDeferred<String>()
        compose.runOnIdle { view.evaluateJavascript(expression) { result.complete(it) } }
        return runBlocking { withTimeout(10_000) { result.await() } }
    }

    private fun pagesReady(count: Int): Boolean {
        val views = webViews()
        var ready = false
        compose.runOnIdle { ready = views.size == count && views.all { it.title == "Glass fixture" && it.progress == 100 } }
        return ready
    }

    @Before fun setup() {
        Assume.assumeTrue(BuildConfig.LIQUID_GLASS_EXPERIMENT)
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
        server = FixtureServer(pages = mapOf("/glass" to """
            <!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>Glass fixture</title><style>
            html,body { margin:0; min-height:100%; background:#ff2d55; }
            main { padding:100px 24px; min-height:150vh; color:white; font:20px sans-serif; }
            input { font-size:18px; padding:12px; width:80%; }
            </style><main><h1>Liquid Glass</h1><p>Native page texture</p>
            <input id="draft" value="入力中のデータ"><p>Scroll to inspect the glass.</p></main>
        """.trimIndent()))
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            container.settings.update { BrowserSettings(automaticSearchRegion = false, theme = ThemeMode.LIGHT) }
            container.spaces.create("Glass QA ${System.nanoTime()}")
        }
        resize(411)
    }

    @After fun cleanup() {
        if (::originalSize.isInitialized) shell("wm size $originalSize")
        if (::server.isInitialized) server.close()
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        android.os.SystemClock.sleep(350)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        java.io.File(compose.activity.getExternalFilesDir(null), "glass-$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    // Away from text/icons and the rim; a red-to-blue source must change the actual field.
    private fun redMinusBlue(tabId: String): Float {
        val image = compose.onNodeWithTag("url-drop-$tabId").captureToImage().toPixelMap()
        val pixel = image[(image.width * 0.72f).toInt(), (image.height * 0.68f).toInt()]
        return pixel.red - pixel.blue
    }

    private fun menuRedMinusBlue(): Float {
        val image = compose.onNodeWithTag("compact-page-menu").captureToImage().toPixelMap()
        val pixel = image[(image.width * 0.9f).toInt(), (image.height * 0.4f).toInt()]
        return pixel.red - pixel.blue
    }

    @Test fun pageMenuSettingsDialogsSidebarAndSearchUseGlassWithoutLosingThePage() {
        val space = runBlocking { container.settings.settings.first().selectedSpaceId }
        val tab = runBlocking { container.tabs.create(space, "${server.origin}/glass") }
        compose.waitUntil(15_000) { pagesReady(1) }
        val page = webViews().single()
        js(page, "window.glassToken='all surfaces';document.getElementById('draft').value='設定から戻る文章'")
        compose.onNodeWithContentDescription("Page menu").performClick()
        compose.waitUntil(10_000) { menuRedMinusBlue() > 0.04f }
        js(page, "document.documentElement.style.background='#007aff';document.body.style.background='#007aff'")
        // The popup owns focus; the visible page source must keep updating at the correct screen offset.
        compose.waitUntil(10_000) { menuRedMinusBlue() < -0.04f }
        screenshot("phone-page-menu-light")
        compose.onNodeWithText("Settings").performScrollTo().performClick()
        compose.onNodeWithTag("settings-categories").assertIsDisplayed()
        screenshot("phone-settings-light")
        compose.selectSettingsCategory("appearance")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("settings-theme-select"))
        compose.onNodeWithTag("settings-theme-select").performClick()
        screenshot("phone-theme-menu-light")
        compose.onNodeWithTag("settings-theme-dark").performClick()
        compose.waitUntil(5_000) { runBlocking { container.settings.settings.first().theme == ThemeMode.DARK } }
        screenshot("phone-appearance-dark")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("settings-new-tab-background"))
        compose.onNodeWithTag("settings-new-tab-background").performClick()
        compose.onNodeWithTag("new-tab-appearance-dialog").assertIsDisplayed()
        screenshot("phone-background-dialog-dark")
        compose.onNodeWithText(compose.activity.getString(R.string.ui_new_tab_done)).performClick()
        compose.returnToBrowserFromSettings()
        compose.waitUntil(10_000) { webViews().singleOrNull() === page }
        resize(1000)
        compose.onNodeWithTag("sidebar").assertIsDisplayed()
        screenshot("tablet-sidebar-page-dark")
        compose.onNodeWithTag("new-tab-button").performClick()
        compose.onNodeWithTag("new-tab-search").assertIsDisplayed()
        screenshot("tablet-home-dark")
        compose.onNodeWithTag("new-tab-search").performClick()
        compose.onNodeWithTag("command-input").performTextReplacement("glass")
        compose.onNodeWithTag("command-input").assertTextEquals("glass")
        screenshot("tablet-command-dark")
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.ui_close_1_s,
            compose.activity.getString(R.string.ui_search))).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("command-input").fetchSemanticsNodes().isEmpty() }
        runBlocking { container.tabs.select(tab) }
        compose.waitUntil(10_000) { webViews().singleOrNull() === page }
        assertEquals("\"all surfaces\"", js(page, "window.glassToken"))
        assertEquals("\"設定から戻る文章\"", js(page, "document.getElementById('draft').value"))
        assertEquals(1, server.requests.count { it.path == "/glass" })
    }

    @Test fun livePageTextureAndNativeControlsRetainDocumentsAcrossLayouts() {
        val space = runBlocking { container.settings.settings.first().selectedSpaceId }
        val first = runBlocking { container.tabs.create(space, "${server.origin}/glass") }
        compose.waitUntil(15_000) { pagesReady(1) }
        val left = webViews().single()
        js(left, "window.glassToken='same document'; document.getElementById('draft').value='編集中の文章';")
        compose.waitUntil(10_000) { redMinusBlue(first) > 0.08f }
        screenshot("phone-top-light")
        js(left, "document.documentElement.style.background='#007aff'; document.body.style.background='#007aff'")
        compose.waitUntil(10_000) { redMinusBlue(first) < -0.08f }
        // A transparent/fake static shader would not pass both source-color checks above.
        runBlocking { container.settings.update { it.copy(bottomSearchBar = true, theme = ThemeMode.DARK) } }
        compose.waitUntil(10_000) { redMinusBlue(first) < -0.08f }
        compose.onNodeWithTag("compact-home-button").assertIsDisplayed()
        screenshot("phone-bottom-dark")
        resize(1000)
        val second = runBlocking { container.tabs.create(space, "${server.origin}/glass") }
        runBlocking { container.tabs.pair(first, second); container.tabs.select(second) }
        compose.waitUntil(15_000) { pagesReady(2) }
        assertTrue(webViews().contains(left))
        compose.waitUntil(10_000) { redMinusBlue(first) < -0.08f && redMinusBlue(second) > 0.08f }
        compose.onNodeWithTag("split-title-$first").assertIsDisplayed()
        compose.onNodeWithTag("split-title-$second").assertIsDisplayed()
        assertEquals("\"same document\"", js(left, "window.glassToken"))
        assertEquals("\"編集中の文章\"", js(left, "document.getElementById('draft').value"))
        screenshot("tablet-split-dark")
        assertEquals(2, server.requests.count { it.path == "/glass" })
    }
}
