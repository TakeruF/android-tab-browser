package com.takeruf.nagi

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import androidx.core.graphics.ColorUtils
import com.takeruf.nagi.domain.model.ThemeMode
import com.takeruf.nagi.domain.model.Bookmark
import com.takeruf.nagi.ui.browser.PhoneShortcutActions
import com.takeruf.nagi.ui.browser.PrivateNewTabPage
import com.takeruf.nagi.ui.theme.NagiTheme
import java.io.File
import java.util.Locale
import org.junit.*
import org.junit.Assert.*

/** Empty composable previews only: never relax FLAG_SECURE on a real private window. */
class PrivateStartPageUiTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var originalSize: String
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    @Before fun setup() {
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
        val dpi = Regex("(?:Override|Physical) density: (\\d+)").findAll(shell("wm density")).last().groupValues[1].toInt()
        shell("wm size ${1100 * dpi / 160}x${1100 * dpi / 160}")
    }
    @After fun cleanup() { shell("wm size $originalSize") }

    @Test fun privateStartAdaptsToPhoneWideSplitAndLargeLocalizedText() {
        var width by mutableIntStateOf(1000)
        var language by mutableStateOf("ja")
        var scale by mutableFloatStateOf(1f)
        var mode by mutableStateOf(ThemeMode.LIGHT)
        var searches = 0
        var openedFavorite: String? = null
        val favorite = Bookmark("private-copy", "https://saved.example/", "Saved favorite", isFavorite = true)
        compose.setContent {
            val base = LocalContext.current
            val systemConfig = LocalConfiguration.current
            val config = remember(language, systemConfig) { Configuration(systemConfig).apply { setLocale(Locale.forLanguageTag(language)) } }
            val context = remember(config) { base.createConfigurationContext(config) }
            val density = LocalDensity.current
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config,
                LocalDensity provides Density(density.density, scale)) {
                NagiTheme(mode, privateBrowsing = true) {
                    // Match NagiApp's Surface, including its inherited foreground color.
                    Surface(Modifier.requiredSize(width.dp, 820.dp).testTag("private-preview-frame"),
                        color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onBackground) {
                        PrivateNewTabPage({ searches++ }, true, {}, favorites = if (width < 600) listOf(favorite) else emptyList(),
                            shortcutActions = PhoneShortcutActions(openFavorite = { openedFavorite = it }))
                    }
                }
            }
        }
        fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        fun capture(name: String) {
            compose.waitForIdle()
            val bitmap = compose.onNodeWithTag("private-preview-frame").captureToImage().asAndroidBitmap()
            File(instrumentation.targetContext.getExternalFilesDir(null), "private-design-$name.png")
                .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun assertReadableTitle() {
            val title = compose.onNodeWithTag("private-start-title").captureToImage().asAndroidBitmap()
            var lightPixels = 0
            for (y in 0 until title.height) for (x in 0 until title.width) {
                val pixel = title.getPixel(x, y)
                if (android.graphics.Color.red(pixel) > 160 && android.graphics.Color.green(pixel) > 160 &&
                    android.graphics.Color.blue(pixel) > 160) lightPixels++
            }
            assertTrue("The title must render readable light glyphs against the charcoal surface", lightPixels > 20)
        }
        fun assertReadableFavorite() {
            val bitmap = compose.onNodeWithText(favorite.title, useUnmergedTree = true).captureToImage().asAndroidBitmap()
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val background = pixels.asIterable().groupingBy { it }.eachCount().maxBy { it.value }.key
            val contrast = pixels.map { ColorUtils.calculateContrast(it, background) }.sortedDescending()
            assertTrue("Favorite labels must remain readable on the private tile", contrast[minOf(9, contrast.lastIndex)] >= 4.5)
            bitmap.recycle()
        }
        compose.onNodeWithTag("private-start-title").assertIsDisplayed()
        assertReadableTitle()
        assertTrue(bounds("private-not-kept").right < bounds("private-visible-to").left)
        assertEquals(bounds("private-not-kept").top, bounds("private-visible-to").top, 1f)
        capture("wide-ja")

        compose.runOnIdle { width = 360; mode = ThemeMode.DARK }
        compose.onNodeWithTag("private-start-title").assertIsDisplayed()
        assertReadableTitle()
        assertTrue(bounds("private-not-kept").bottom <= bounds("private-visible-to").top)
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            compose.runOnIdle { mode = theme }
            assertReadableFavorite()
        }
        capture("phone-ja")
        compose.onNodeWithTag("phone-favorite-${favorite.id}").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(favorite.url, openedFavorite) }
        compose.onNodeWithTag("private-session-note").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("new-tab-search").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, searches) }
        compose.onNodeWithTag("private-browsing-bar").assertDoesNotExist()

        compose.runOnIdle { width = 480; language = "zh" }
        compose.onNodeWithTag("private-start-title").performScrollTo()
        assertTrue(bounds("private-not-kept").bottom <= bounds("private-visible-to").top)
        capture("split-zh")

        for (locale in listOf("en", "es", "fr", "ja", "ko", "zh")) {
            compose.runOnIdle { width = 360; language = locale; scale = 1.5f }
            compose.onNodeWithTag("new-tab-search").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("private-session-note").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("customize-new-tab").assertDoesNotExist()
        }
        capture("large-zh-scrolled")
    }
}
