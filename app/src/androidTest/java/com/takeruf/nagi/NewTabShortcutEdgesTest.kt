package com.takeruf.nagi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.ParcelFileDescriptor
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.domain.model.*
import com.takeruf.nagi.ui.browser.NewTabPage
import com.takeruf.nagi.ui.theme.NagiTheme
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/** The space surrounding the fixed controls must not mask or fade scrolling content. */
class NewTabShortcutEdgesTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val density get() = context.resources.displayMetrics.density
    private lateinit var originalSize: String
    private var photo: File? = null
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command))
        .bufferedReader().use { it.readText() }

    @Before fun phoneViewport() {
        originalSize = Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1) ?: "reset"
        shell("wm size ${(411 * density).roundToInt()}x${(820 * density).roundToInt()}")
    }
    @After fun restore() { photo?.delete(); shell("wm size $originalSize") }

    @Test fun lightDefaultDoesNotMaskContentAboveSearchOrBesidePalette() = exercise(ThemeMode.LIGHT, NewTabBackground.DEFAULT)
    @Test fun lightGradientDoesNotMaskContentAboveSearchOrBesidePalette() = exercise(ThemeMode.LIGHT, NewTabBackground.GRADIENT)
    @Test fun darkPhotoDoesNotMaskContentAboveSearchOrBesidePalette() = exercise(ThemeMode.DARK, NewTabBackground.PHOTO)

    private fun exercise(theme: ThemeMode, mode: NewTabBackground) {
        if (mode == NewTabBackground.PHOTO) {
            photo = File(context.filesDir, "new-tab-backgrounds/${UUID.randomUUID()}.jpg").apply { parentFile!!.mkdirs() }
            val image = Bitmap.createBitmap(600, 1200, Bitmap.Config.ARGB_8888)
            Canvas(image).apply {
                drawColor(android.graphics.Color.BLUE)
                drawRect(300f, 0f, 600f, 1200f, Paint().apply { color = android.graphics.Color.YELLOW })
            }
            photo!!.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 95, it) }; image.recycle()
        }
        val settings = BrowserSettings(theme = theme, newTabBackground = mode, newTabColor = 0xFFDA7C24,
            newTabPhoto = photo?.name)
        var show by mutableStateOf(false)
        var searches = 0
        var customizations = 0
        // Existing larger collections remain readable even though new additions cap at 12.
        val favorites = List(24) { Bookmark("edge-$it", "about:blank", "Item ${it + 1}", isFavorite = true) }
        val pinned = List(6) { BrowserTab("edge-pin-$it", "edge", title = "Pinned ${it + 1}", isPinned = true) }
        compose.setContent { NagiTheme(theme) { Surface {
            NewTabPage({ searches++ }, compactWindow = show, settings = settings, onCustomize = { customizations++ },
                favorites = if (show) favorites else emptyList(), pinnedTabs = if (show) pinned else emptyList())
        } } }
        val page = compose.onNodeWithTag("new-tab-page")
        if (photo != null) compose.waitUntil(10_000) {
            page.captureToImage().toPixelMap()[8, 8].blue > 0.7f
        }
        val background = page.captureToImage().toPixelMap()
        compose.runOnIdle { show = true }
        compose.onNodeWithTag("phone-pinned-grid").assertDoesNotExist()
        compose.onNodeWithTag("home-add-pin").assertDoesNotExist()
        val scroll = compose.onNode(hasScrollAction() and hasAnyAncestor(hasTestTag("new-tab-page")))
        val viewport = scroll.fetchSemanticsNode().boundsInRoot
        val pageBounds = page.fetchSemanticsNode().boundsInRoot
        assertEquals("The viewport must extend above the fixed search field", pageBounds.top, viewport.top, 1f)
        assertEquals("The viewport must include the space beside the palette", pageBounds.bottom, viewport.bottom, 1f)
        val tile = compose.onNodeWithTag("phone-favorite-edge-0").fetchSemanticsNode().boundsInRoot
        val x = (tile.left + 24 * density - pageBounds.left).roundToInt()
        val initial = page.captureToImage().toPixelMap()
        val reference = initial[x, (tile.top + 40 * density - pageBounds.top).roundToInt()]
        fun scrollBy(amount: Float) = scroll.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, amount) }
        fun distance(a: Color, b: Color) = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue)
        fun checkTile(top: Float, name: String) {
            val image = page.captureToImage()
            val pixels = image.toPixelMap()
            for (inset in listOf(10, 30, 60)) {
                val y = (top + inset * density - pageBounds.top).roundToInt()
                assertTrue("The complete tile must retain its full opacity at $name/$inset",
                    distance(pixels[x, y], reference) < 0.025f)
            }
            val gutterX = 4
            val gutterY = (top + 30 * density - pageBounds.top).roundToInt()
            assertTrue("The surrounding space must reveal its actual background",
                distance(pixels[gutterX, gutterY], background[gutterX, gutterY]) < 0.025f)
            File(context.getExternalFilesDir(null), "shortcut-full-${theme.name}-${mode.name}-$name.png")
                .outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val search = compose.onNodeWithTag("new-tab-search").fetchSemanticsNode().boundsInRoot
        assertEquals("Search starts centered", pageBounds.center.y, search.center.y, 1f)
        val upperTop = search.top - 80 * density
        val upward = tile.top - upperTop
        scrollBy(upward)
        assertEquals("Search rises with the same scroll offset", search.top - upward,
            compose.onNodeWithTag("new-tab-search").fetchSemanticsNode().boundsInRoot.top, 1f)
        checkTile(upperTop, "above-search")
        val laterTop = compose.onNodeWithTag("phone-favorite-edge-12").getUnclippedBoundsInRoot().top.value * density
        val lowerTop = pageBounds.bottom - 64 * density
        scrollBy(laterTop - lowerTop)
        checkTile(lowerTop, "beside-palette")
        scrollBy(-100_000f)
        assertEquals("Search returns to the center at rest", pageBounds.center.y,
            compose.onNodeWithTag("new-tab-search").fetchSemanticsNode().boundsInRoot.center.y, 1f)
        compose.onNodeWithTag("new-tab-search").performClick()
        compose.onNodeWithTag("customize-new-tab").performClick()
        assertEquals(1, searches); assertEquals(1, customizations)
        val edit = compose.onNodeWithTag("home-edit-favorites").performScrollTo()
        scrollBy(edit.fetchSemanticsNode().boundsInRoot.top - pageBounds.center.y)
        val palette = compose.onNodeWithTag("customize-new-tab").fetchSemanticsNode().boundsInRoot
        val bounds = edit.fetchSemanticsNode().boundsInRoot
        assertTrue("The editing control can scroll clear of the palette", bounds.top >= pageBounds.top && bounds.bottom <= palette.top)
        edit.performClick()
        compose.onNodeWithTag("home-shortcut-manager").assertIsDisplayed()
        compose.onNodeWithTag("home-rename-favorite-edge-0").assertIsDisplayed()
    }
}
