package com.takeruf.nagi

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.takeruf.nagi.domain.model.Bookmark
import com.takeruf.nagi.domain.model.BrowserTab
import com.takeruf.nagi.domain.model.ThemeMode
import com.takeruf.nagi.ui.browser.PhoneShortcutActions
import com.takeruf.nagi.ui.browser.PhoneShortcuts
import com.takeruf.nagi.ui.settings.SettingToggle
import com.takeruf.nagi.ui.theme.NagiTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Records requests to the native haptic adapter; emulator output is not physical feel. */
@OptIn(ExperimentalTestApi::class)
class HapticsUiTest {
    @get:Rule val compose = createComposeRule()
    private val pulses = mutableListOf<HapticFeedbackType>()
    private val feedback = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { pulses += hapticFeedbackType }
    }

    private fun start(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            NagiTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalHapticFeedback provides feedback) { content() }
            }
        }
    }

    @Test fun favoriteTapIsQuietAndOneTouchLiftCoversMovementAndCancel() {
        var opened = 0
        start {
            PhoneShortcuts(listOf(Bookmark("one", "about:blank", "One", isFavorite = true)), emptyList(),
                PhoneShortcutActions(openFavorite = { opened++ }), onSelectTab = {})
        }
        val tile = compose.onNodeWithTag("phone-favorite-one")
        tile.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, opened); assertTrue(pulses.isEmpty()) }
        tile.performTouchInput { down(center); advanceEventTime(650); moveBy(Offset(20f, 0f)) }
        compose.onNodeWithTag("phone-favorite-drag-preview").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(HapticFeedbackType.LongPress), pulses) }
        tile.performTouchInput { moveBy(Offset(20f, 0f)); cancel() }
        compose.onNodeWithTag("phone-favorite-drag-preview").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, pulses.size); assertEquals(1, opened) }
        tile.performMouseInput { moveTo(center); press(); moveBy(Offset(30f, 0f)); release() }
        compose.runOnIdle { assertEquals("Mouse dragging stays quiet", 1, pulses.size) }
    }

    @Test fun pinnedMenuUsesOneStandardLongPressAndOneUnpinPulse() {
        var tabs by mutableStateOf(listOf(BrowserTab("pin", "space", "about:blank", "Pinned", isPinned = true)))
        start(dark = true) {
            PhoneShortcuts(emptyList(), tabs,
                PhoneShortcutActions(unpinTab = { tabs = emptyList() }), onSelectTab = {})
        }
        compose.onNodeWithTag("phone-pinned-pin").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(listOf(HapticFeedbackType.LongPress), pulses) }
        compose.onNodeWithText("Unpin tab").performTouchInput { click() }
        compose.onNodeWithTag("phone-pinned-pin").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(HapticFeedbackType.LongPress, HapticFeedbackType.ToggleOff), pulses) }
    }

    @Test fun settingsTouchTogglesPulseButMouseKeyboardDisabledAndStateUpdatesDoNot() {
        var value by mutableStateOf(false)
        var enabled by mutableStateOf(true)
        var changes = 0
        lateinit var inputMode: InputModeManager
        start {
            inputMode = LocalInputModeManager.current
            Column(Modifier.fillMaxWidth()) {
                SettingToggle("Feedback fixture", null, value, Modifier.testTag("toggle"), enabled) {
                    value = it; changes++
                }
            }
        }
        val row = compose.onNodeWithTag("toggle")
        row.performTouchInput { click() }
        compose.runOnIdle { assertTrue(value); assertEquals(listOf(HapticFeedbackType.ToggleOn), pulses) }
        android.os.SystemClock.sleep(175)
        row.performTouchInput { click() }
        compose.runOnIdle { assertFalse(value); assertEquals(HapticFeedbackType.ToggleOff, pulses.last()); assertEquals(2, pulses.size) }
        row.performMouseInput { moveTo(center); click() }
        compose.runOnIdle { assertTrue(value); assertEquals(2, pulses.size) }
        // Synthetic Compose key injection does not change Android's touch mode.
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
        row.performSemanticsAction(SemanticsActions.RequestFocus) { it() }
        row.assertIsFocused()
        row.performKeyInput { pressKey(Key.Spacebar) }
        compose.runOnIdle { assertFalse(value); assertEquals(2, pulses.size); enabled = false }
        row.performTouchInput { click() }
        compose.runOnIdle { assertEquals(4, changes); assertEquals(2, pulses.size); value = true }
        compose.runOnIdle { assertEquals("A state emission never vibrates", 2, pulses.size); enabled = true }
        row.performTouchInput { down(center); moveBy(Offset(0f, 150f)); cancel() }
        compose.runOnIdle { assertEquals(4, changes); assertEquals(2, pulses.size) }
    }
}
