package com.takeruf.nagi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.domain.model.ThemeMode
import com.takeruf.nagi.ui.glass.*
import com.takeruf.nagi.ui.theme.NagiTheme
import com.takeruf.nagi.ui.theme.NagiSystemBars
import org.junit.*
import org.junit.Assert.*

class GlassAlertUiTest {
    @get:Rule val compose = createComposeRule()
    private var shown by mutableStateOf(true)
    private var accepted = 0

    @Before fun requireExperiment() { Assume.assumeTrue(BuildConfig.LIQUID_GLASS_EXPERIMENT) }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        android.os.SystemClock.sleep(300)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "glass-alert-$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test fun destructiveConfirmationUsesSourceWidthCapsulesAndCancelOrdering() {
        compose.setContent {
            NagiTheme(ThemeMode.LIGHT) {
                GlassScene(null) {
                    Box(Modifier.fillMaxSize())
                    if (shown) GlassAlertDialog(onDismissRequest = { shown = false }, destructiveConfirm = true,
                        title = { NagiSystemBars(); Text("Clear browsing history?") }, text = { Text("Saved visits will be removed from this device.") },
                        confirmButton = { GlassTextButton(onClick = { accepted++; shown = false }) { Text("Clear") } },
                        dismissButton = { GlassTextButton(onClick = { shown = false }) { Text("Cancel") } })
                }
            }
        }
        compose.onNodeWithTag("glass-alert").assertWidthIsEqualTo(320.dp)
        val cancel = compose.onNodeWithText("Cancel").assertHeightIsEqualTo(48.dp).assertWidthIsEqualTo(140.dp)
            .fetchSemanticsNode().boundsInRoot
        val clear = compose.onNodeWithText("Clear").assertHeightIsEqualTo(48.dp).assertWidthIsEqualTo(140.dp)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(cancel.right < clear.left)
        assertEquals(cancel.top, clear.top, 1f)
        screenshot("light-confirmation")
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("glass-alert").assertDoesNotExist()
        assertEquals(0, accepted)
    }

    @Test fun longDisabledActionsStackAndStayReachableWithLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                NagiTheme(ThemeMode.DARK) {
                    GlassScene(null) {
                        Box(Modifier.fillMaxSize())
                        if (shown) GlassAlertDialog(onDismissRequest = { shown = false }, confirmEnabled = false,
                            title = { NagiSystemBars(); Text("Save these changes?") }, text = { Text("Check the name before continuing.") },
                            confirmButton = { GlassTextButton(onClick = { accepted++ }, enabled = false) { Text("Save this configuration permanently") } },
                            dismissButton = { GlassTextButton(onClick = { shown = false }) { Text("Cancel this configuration change") } })
                    }
                }
            }
        }
        val save = compose.onNodeWithText("Save this configuration permanently").assertIsNotEnabled().assertIsDisplayed()
        val cancel = compose.onNodeWithText("Cancel this configuration change").assertIsDisplayed()
        assertTrue(cancel.fetchSemanticsNode().boundsInRoot.top >= save.fetchSemanticsNode().boundsInRoot.bottom)
        save.performClick()
        assertEquals(0, accepted)
        screenshot("dark-large-text")
        cancel.performClick()
        compose.onNodeWithTag("glass-alert").assertDoesNotExist()
    }

    @Test fun nativeAlertRefractsTheActualWindowAndFollowsItsChanges() {
        var backdrop by mutableStateOf(Color(0xFFFF2D55))
        compose.setContent {
            NagiTheme(ThemeMode.LIGHT) {
                GlassScene(null) {
                    Box(Modifier.fillMaxSize().background(backdrop))
                    GlassAlertDialog(onDismissRequest = {}, title = { Text("Native backdrop") },
                        text = { Text("This panel samples the Activity behind its separate Dialog window.") },
                        confirmButton = { GlassTextButton(onClick = {}) { Text("Done") } })
                }
            }
        }
        fun redMinusBlue(): Float {
            val pixels = compose.onNodeWithTag("glass-alert").captureToImage().toPixelMap()
            val color = pixels[(pixels.width * 0.95f).toInt(), (pixels.height * 0.55f).toInt()]
            return color.red - color.blue
        }
        compose.waitUntil(10_000) { redMinusBlue() > 0.05f }
        screenshot("native-backdrop-red")
        compose.runOnIdle { backdrop = Color(0xFF007AFF) }
        compose.waitUntil(10_000) { redMinusBlue() < -0.05f }
        screenshot("native-backdrop-blue")
    }
}
