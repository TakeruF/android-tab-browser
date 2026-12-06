package com.takeruf.nagi.ui.components

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback

/** Brief platform effects for deliberate touch actions, never a custom vibration pattern. */
internal class NagiHaptics(
    private val feedback: HapticFeedback,
    private val uptime: () -> Long = SystemClock::uptimeMillis,
) {
    private var touchClick = false
    private var lastPulse: Long? = null

    fun touchClick(accepted: Boolean) { touchClick = accepted }

    fun toggle(enabled: Boolean) {
        val touched = touchClick
        touchClick = false
        if (touched) pulse(if (enabled) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
    }

    fun lift(pointer: PointerType) {
        if (pointer == PointerType.Touch || pointer == PointerType.Stylus) pulse(HapticFeedbackType.LongPress)
    }

    private fun pulse(type: HapticFeedbackType) {
        val now = uptime()
        if (lastPulse?.let { now - it < 150L } == true) return
        lastPulse = now
        feedback.performHapticFeedback(type)
    }
}

@Composable
internal fun rememberNagiHaptics(): NagiHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { NagiHaptics(feedback) }
}

/** Observe without consuming input; keyboard, accessibility and mouse activation stay quiet. */
internal fun Modifier.hapticToggleInput(haptics: NagiHaptics): Modifier =
    onPreviewKeyEvent { haptics.touchClick(false); false }.pointerInput(haptics) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            haptics.touchClick(false)
            val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
            haptics.touchClick(up != null && (down.type == PointerType.Touch || down.type == PointerType.Stylus))
        }
    }
