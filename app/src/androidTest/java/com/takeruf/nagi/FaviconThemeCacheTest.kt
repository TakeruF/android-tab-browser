package com.takeruf.nagi

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.takeruf.nagi.browser.favicon.*
import com.takeruf.nagi.domain.model.ThemeMode
import com.takeruf.nagi.ui.components.Favicon
import com.takeruf.nagi.ui.theme.NagiTheme
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class FaviconThemeCacheTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun bitmap(color: Int) = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
    private fun pixelsContain(color: Int): Boolean {
        val image = compose.onNodeWithTag("icon").captureToImage().asAndroidBitmap()
        return (0 until image.height).any { y -> (0 until image.width).any { x -> image.getPixel(x, y) == color } }
    }

    @Test fun privateIconsReuseSavedVariantsWithoutFetchingPublishingOrTouchingNormalFiles() {
        FixtureServer().use { saved -> FixtureServer().use { missing ->
            val store = FaviconStore.get(context)
            val light = bitmap(android.graphics.Color.MAGENTA)
            runBlocking { store.save(saved.origin, light, false) }
            light.recycle()
            val directory = File(context.filesDir, "favicons")
            fun files() = directory.listFiles().orEmpty().associate {
                it.name to (java.security.MessageDigest.getInstance("SHA-256").digest(it.readBytes()).toList() to it.lastModified())
            }
            var siteUrl by mutableStateOf(saved.origin + "/private?not-recorded")
            val before = files()
            val published = store.icons.value
            compose.setContent { NagiTheme(ThemeMode.DARK, privateBrowsing = true) {
                Favicon(missing.origin + "/must-not-fetch.png", Modifier.testTag("icon"), siteUrl)
            } }
            compose.waitUntil(5_000) { pixelsContain(android.graphics.Color.MAGENTA) }
            assertEquals("Private display must not touch the normal cache", before, files())
            assertEquals(published, store.icons.value)

            val dark = bitmap(android.graphics.Color.YELLOW)
            runBlocking { store.save(saved.origin, dark, true) }
            dark.recycle()
            val updated = files()
            val updatedPublished = store.icons.value
            compose.waitUntil(5_000) { pixelsContain(android.graphics.Color.YELLOW) }
            compose.runOnIdle { siteUrl = missing.origin + "/private-only?secret" }
            compose.waitUntil(5_000) { !pixelsContain(android.graphics.Color.YELLOW) && !pixelsContain(android.graphics.Color.MAGENTA) }
            assertEquals(updated, files())
            assertEquals("A private-only origin must never be published into the normal index", updatedPublished, store.icons.value)
            assertTrue("Private icon display must not contact either origin", saved.requests.isEmpty() && missing.requests.isEmpty())
        } }
    }

    @Test fun warmIconDoesNotAcquireAGlobeOverlayWhenTheComposableIsRecreated() {
        FixtureServer().use { server ->
            val icon = bitmap(android.graphics.Color.MAGENTA)
            val path = runBlocking { FaviconStore.get(context).save(server.origin, icon, false) }
            icon.recycle()
            var instance by mutableIntStateOf(0)
            compose.setContent { NagiTheme(ThemeMode.LIGHT) {
                key(instance) { Favicon(path, Modifier.testTag("icon"), server.origin) }
            } }
            compose.waitUntil(5_000) { pixelsContain(android.graphics.Color.MAGENTA) }
            fun centerPixels(): List<Int> {
                val image = compose.onNodeWithTag("icon").captureToImage().asAndroidBitmap()
                return (-4..4).flatMap { y -> (-4..4).map { x -> image.getPixel(image.width / 2 + x, image.height / 2 + y) } }
            }
            val warm = centerPixels()
            assertTrue(warm.all { it == android.graphics.Color.MAGENTA })
            compose.mainClock.autoAdvance = false
            try {
                compose.runOnIdle { instance++ }
                compose.mainClock.advanceTimeByFrame()
                assertEquals("A cached image must remain visible in the first frame, without a globe drawn over it", warm, centerPixels())
            } finally { compose.mainClock.autoAdvance = true }
            assertTrue("Recreating a cached icon must not fetch its site", server.requests.isEmpty())
        }
    }

    @Test fun sameOriginIconRefreshKeepsThePreviousImageWhileTheNewFileLoads() {
        FixtureServer().use { server ->
            val oldColor = android.graphics.Color.rgb(38, 193, 88)
            val newColor = android.graphics.Color.rgb(179, 42, 131)
            val store = FaviconStore.get(context)
            val old = bitmap(oldColor)
            val path = runBlocking { store.save(server.origin, old, false) }
            old.recycle()
            compose.setContent { NagiTheme(ThemeMode.LIGHT) {
                Favicon(path, Modifier.testTag("icon"), server.origin)
            } }
            compose.waitUntil(5_000) { pixelsContain(oldColor) }
            compose.mainClock.autoAdvance = false
            try {
                val updated = bitmap(newColor)
                runBlocking { store.save(server.origin, updated, false) }
                updated.recycle()
                compose.mainClock.advanceTimeByFrame()
                val image = compose.onNodeWithTag("icon").captureToImage().asAndroidBitmap()
                val center = (-4..4).flatMap { y -> (-4..4).map { x -> image.getPixel(image.width / 2 + x, image.height / 2 + y) } }
                assertTrue("The icon refresh frame must contain an old/new icon, never a globe overlay",
                    center.all { it == oldColor } || center.all { it == newColor })
            } finally { compose.mainClock.autoAdvance = true }
            compose.waitUntil(5_000) { pixelsContain(newColor) }
            assertTrue("Refreshing cached PNGs must not fetch a website", server.requests.isEmpty())
        }
    }

    @Test fun periodicNativeIconUpdatesNeverCoverThePreviousImageWithAGlobe() {
        FixtureServer().use { server ->
            val store = FaviconStore.get(context)
            var previousColor = android.graphics.Color.rgb(22, 181, 76)
            val original = bitmap(previousColor)
            val path = runBlocking { store.save(server.origin, original, false) }
            original.recycle()
            compose.setContent { NagiTheme(ThemeMode.LIGHT) {
                Favicon(path, Modifier.testTag("icon"), server.origin)
            } }
            compose.waitUntil(5_000) { pixelsContain(previousColor) }
            // The supplied recording flashes once per update. Inspect each
            // replacement's first rendered frame, including cold decoded files.
            repeat(14) { index ->
                val nextColor = android.graphics.Color.rgb(30 + index * 11, 190 - index * 7, 80 + index * 9)
                compose.mainClock.autoAdvance = false
                try {
                    val next = bitmap(nextColor)
                    runBlocking { store.save(server.origin, next, false) }
                    next.recycle()
                    compose.mainClock.advanceTimeByFrame()
                    val image = compose.onNodeWithTag("icon").captureToImage().asAndroidBitmap()
                    val center = (-4..4).flatMap { y -> (-4..4).map { x -> image.getPixel(image.width / 2 + x, image.height / 2 + y) } }
                    assertTrue("Update $index must show the previous or replacement icon, without a globe overlay",
                        center.all { it == previousColor } || center.all { it == nextColor })
                } finally { compose.mainClock.autoAdvance = true }
                compose.waitUntil(5_000) { pixelsContain(nextColor) }
                previousColor = nextColor
            }
            assertTrue("Native icon updates must not trigger website recovery", server.requests.isEmpty())
        }
    }

    @Test fun retainedPainterIsDroppedWhenTheOriginThemeOrSourceDisappears() {
        FixtureServer().use { server ->
            FixtureServer().use { other ->
                val color = android.graphics.Color.rgb(39, 85, 199)
                val icon = bitmap(color)
                val path = runBlocking { FaviconStore.get(context).save(server.origin, icon, false) }!!
                icon.recycle()
                var siteUrl: String? by mutableStateOf(server.origin)
                var source: String? by mutableStateOf(path)
                var theme by mutableStateOf(ThemeMode.LIGHT)
                compose.setContent { NagiTheme(theme) {
                    Favicon(source, Modifier.testTag("icon"), siteUrl, allowNetwork = false)
                } }
                compose.waitUntil(5_000) { pixelsContain(color) }
                compose.runOnIdle { siteUrl = other.origin }
                compose.waitForIdle()
                assertFalse("A previous origin's icon must not label a new origin", pixelsContain(color))
                compose.runOnIdle { siteUrl = server.origin }
                compose.waitUntil(5_000) { pixelsContain(color) }
                compose.runOnIdle { theme = ThemeMode.DARK }
                compose.waitForIdle()
                assertFalse("An unknown theme must not reuse the opposite theme", pixelsContain(color))
                // A direct local source has no origin cache; removing it must
                // also remove the retained painter within that same identity.
                compose.runOnIdle { theme = ThemeMode.LIGHT; siteUrl = null; source = File(path).toURI().toString() }
                compose.waitUntil(5_000) { pixelsContain(color) }
                compose.runOnIdle { source = null }
                compose.waitForIdle()
                assertFalse("Removing a source must not retain its old painter", pixelsContain(color))
                assertTrue(server.requests.isEmpty())
                assertTrue(other.requests.isEmpty())
            }
        }
    }

    @Test fun unvisitedIconsSwitchUsingOnlyCacheAndMissingThemeUsesPlaceholder() {
        FixtureServer().use { server ->
            val store = FaviconStore.get(context)
            val white = bitmap(android.graphics.Color.WHITE)
            val black = bitmap(android.graphics.Color.BLACK)
            var theme by mutableStateOf(ThemeMode.LIGHT)
            try {
                val oldPath = runBlocking { store.save(server.origin, white, true) }
                compose.setContent { NagiTheme(theme) {
                    Favicon(oldPath, Modifier.testTag("icon").background(androidx.compose.ui.graphics.Color.Gray), server.origin)
                } }
                compose.waitForIdle()
                assertFalse("Opposite-only icon must not be rendered", pixelsContain(android.graphics.Color.WHITE))
                runBlocking { store.save(server.origin, black, false) }
                compose.waitUntil(5000) { pixelsContain(android.graphics.Color.BLACK) }
                compose.runOnIdle { theme = ThemeMode.DARK }
                compose.waitUntil(5000) { pixelsContain(android.graphics.Color.WHITE) }
                compose.runOnIdle { theme = ThemeMode.LIGHT }
                compose.waitUntil(5000) { pixelsContain(android.graphics.Color.BLACK) }
                assertTrue("Cache selection requested a website", server.requests.isEmpty())
                val before = store.icons.value[faviconOrigin(server.origin)]!!
                runBlocking { FaviconStore(context).resolve(server.origin) }
                assertEquals(before, store.icons.value[faviconOrigin(server.origin)])
                assertTrue(server.requests.isEmpty())
                assertEquals(64, BitmapFactory.decodeFile(before.light).width)
            } finally { white.recycle(); black.recycle() }
        }
    }

    @Test fun nativeObservationWinsAnInflightFetchAndClearInvalidatesPendingWrites() = runBlocking {
        val directory = File.createTempFile("favicon-cache-test", "", context.cacheDir).apply { delete(); mkdirs() }
        val isolated = object : ContextWrapper(context) { override fun getFilesDir() = directory }
        val store = FaviconStore(isolated)
        val white = bitmap(android.graphics.Color.WHITE)
        try {
            FixtureServer(icons = mapOf("/slow.png" to android.graphics.Color.GREEN), iconDelaysMs = mapOf("/slow.png" to 750L)).use { server ->
                suspend fun startFetch(): Deferred<String?> {
                    val count = server.requests.count { it.path == "/slow.png" }
                    val pending = async(Dispatchers.Default) { store.resolve(server.origin, declared = listOf("${server.origin}/slow.png"), dark = true) }
                    withTimeout(5000) { while (server.requests.count { it.path == "/slow.png" } == count) delay(20) }
                    return pending
                }
                val pending = startFetch()
                val native = store.save(server.origin, white, true)
                assertEquals(native, pending.await())
                assertEquals(native, store.icons.value[faviconOrigin(server.origin)]?.dark)
                val next = startFetch()
                store.clear()
                assertNull(next.await())
                assertTrue(store.icons.value.isEmpty())
                assertTrue(File(directory, "favicons").listFiles().orEmpty().isEmpty())
            }
        } finally { white.recycle(); directory.deleteRecursively() }
    }
}
