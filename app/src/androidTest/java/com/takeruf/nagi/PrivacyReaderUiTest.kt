package com.takeruf.nagi

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import java.io.File
import kotlinx.coroutines.flow.first

class PrivacyReaderUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private lateinit var server: FixtureServer
    @Before fun setup() { server = FixtureServer() }
    @After fun cleanup() { server.close() }
    private fun pageMenu() {
        compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.ui_page_menu)).onFirst().performClick()
    }
    private fun loadArticle(path: String = "/article") {
        val container = (compose.activity.application as NagiApplication).container
        kotlinx.coroutines.runBlocking {
            container.workspace.ready.await()
            container.settings.update { it.copy(selectedSpaceId = "personal", adBlockingEnabled = true, adBlockExcludedHosts = emptySet()) }
            container.tabs.create("personal", server.origin + path)
        }
        compose.waitUntil(20_000) { server.requests.any { it.path == path } }
        compose.waitForIdle()
    }
    @Test fun readerMenuFontControlsAndOriginalPage() {
        loadArticle()
        pageMenu()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("reader-mode").fetchSemanticsNodes().firstOrNull()?.config
                ?.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == false
        }
        compose.onNodeWithTag("reader-mode").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("reader-pane").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("reader-font-larger").performClick()
        compose.onNodeWithTag("reader-font-smaller").performClick()
        val screenshot = compose.onRoot().captureToImage()
        val bitmap = screenshot.asAndroidBitmap()
        val file = File(compose.activity.getExternalFilesDir(null), "reader-mode.png")
        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        compose.onNodeWithTag("exit-reader").performClick()
        compose.onNodeWithTag("reader-pane").assertDoesNotExist()
    }
    @Test fun privateModeOpensWithSecureWindowAndClosesBackToNormal() {
        loadArticle()
        val normal = (compose.activity.application as NagiApplication).container
        val normalTab = kotlinx.coroutines.runBlocking { normal.workspace.snapshot.first().tabs.first { it.url == server.origin + "/article" } }
        val normalAddressTop = compose.onNodeWithTag("url-drop-${normalTab.id}").fetchSemanticsNode().boundsInWindow.top
        pageMenu()
        compose.onNodeWithTag("open-private-mode").performScrollTo().performClick()
        // Cross-Activity transitions can briefly have no registered Compose root.
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("private-browser")
                .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        var secured = false
        var privateActivity: PrivateActivity? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val lifecycle = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
            privateActivity = lifecycle.getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                .filterIsInstance<PrivateActivity>().firstOrNull()
            secured = privateActivity!!.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0
        }
        assertTrue(secured)
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("private-start-title").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("private-browsing-bar").assertDoesNotExist()
        compose.onNode(hasTestTag("sidebar-brand") and hasAnyAncestor(hasTestTag("private-browser"))).assertDoesNotExist()
        lateinit var privateContainer: AppContainer
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            privateContainer = (compose.activity.application as NagiApplication).privateWorkspaces.acquire(privateActivity!!.taskId)
        }
        val privateTab = kotlinx.coroutines.runBlocking {
            val snapshot = privateContainer.workspace.snapshot.first()
            val selectedSpace = privateContainer.settings.settings.first().selectedSpaceId
            val activeId = snapshot.spaces.first { it.id == selectedSpace }.activeTabId
            snapshot.tabs.first { it.id == activeId }
        }
        assertEquals("Private browsing must use the same toolbar position without a separate header",
            normalAddressTop, compose.onNodeWithTag("url-drop-${privateTab.id}").fetchSemanticsNode().boundsInWindow.top, 1f)
        compose.onNodeWithTag("new-tab-search").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("command-input").fetchSemanticsNodes().isNotEmpty() }
        val privateInput = compose.onNodeWithTag("command-input").assertIsFocused()
        assertEquals("", privateInput.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("command-close").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("command-input").fetchSemanticsNodes().isEmpty() }
        if (compose.onAllNodesWithTag("private-mode-control").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("private-mode-control").performClick()
        else pageMenu()
        compose.onNodeWithTag("close-private-mode").performScrollTo().performClick()
        val pageMenu = compose.activity.getString(R.string.ui_page_menu)
        var normalResumed = false
        compose.waitUntil(15_000) {
            val ready = compose.onAllNodesWithTag("private-browser").fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty() &&
                compose.onAllNodesWithContentDescription(pageMenu).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            if (ready) InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val lifecycle = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                normalResumed = lifecycle.getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                    .filterIsInstance<MainActivity>().any { it !is PrivateActivity &&
                        it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE == 0 }
            }
            ready && normalResumed
        }
        compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.ui_page_menu)).onFirst().assertExists()
        assertTrue("Normal browsing must resume without the private window flag", normalResumed)
    }
    private fun shield() { compose.onAllNodesWithTag("ad-blocking-shield").onFirst().performClick() }
    @Test fun shieldPausesVisitAndResumesWithoutSavingException() {
        loadArticle("/article?local-ad&shield-visit")
        shield()
        compose.onNodeWithTag("blocking-visit-toggle").assertTextContains("Pause blocking for this visit", substring = true)
        val bitmap = compose.onNodeWithTag("ad-blocking-popup").captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir(null), "shield-menu.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithTag("blocking-visit-toggle").performClick()
        compose.waitUntil(20_000) { server.requests.any { it.path == "/ads/custom_ads.js" } }
        val container = (compose.activity.application as NagiApplication).container
        assertTrue(kotlinx.coroutines.runBlocking { container.settings.settings.first() }.adBlockExcludedHosts.isEmpty())
        shield()
        compose.onNodeWithText("Paused for this visit").assertExists()
        compose.onNodeWithTag("blocking-visit-toggle").assertTextContains("Resume blocking", substring = true).performClick()
        shield()
        compose.onNodeWithText("Blocking ads and trackers").assertExists()
        compose.onNodeWithTag("blocking-visit-toggle").assertTextContains("Pause blocking for this visit", substring = true)
    }
    @Test fun shieldCanSaveAndRemoveSiteExceptionWithAutomaticReload() {
        loadArticle("/article?local-ad&shield-site")
        shield()
        compose.onNodeWithTag("blocking-site-toggle").performClick()
        compose.waitUntil(20_000) { server.requests.any { it.path == "/ads/custom_ads.js" } }
        shield()
        compose.onNodeWithText("Allowed on this site").assertExists()
        compose.onNodeWithTag("blocking-site-toggle").assertTextContains("Enable blocking on this site", substring = true).performClick()
        val container = (compose.activity.application as NagiApplication).container
        compose.waitUntil(10_000) { kotlinx.coroutines.runBlocking {
            "127.0.0.1" !in container.settings.settings.first().adBlockExcludedHosts
        } }
        compose.waitForIdle()
        shield()
        compose.onNodeWithText("Blocking ads and trackers").assertExists()
        compose.onNodeWithTag("blocking-visit-toggle").assertExists()
    }
    @Test fun visibleShieldKeepsSiteToggleOutOfPageMenu() {
        loadArticle()
        pageMenu()
        compose.onNodeWithTag("site-ad-blocking").assertDoesNotExist()
        android.os.ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("input keyevent 4")).use { it.readBytes() }
        compose.waitForIdle()
        shield()
        compose.onNodeWithTag("blocking-site-toggle").performClick()
        shield()
        compose.onNodeWithTag("blocking-site-toggle").assertTextContains("Enable blocking", substring = true).performClick()
        pageMenu()
        compose.onNodeWithTag("site-ad-blocking").assertDoesNotExist()
    }
}
