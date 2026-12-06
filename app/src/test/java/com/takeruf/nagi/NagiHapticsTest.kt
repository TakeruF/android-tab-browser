package com.takeruf.nagi

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import com.takeruf.nagi.ui.components.NagiHaptics
import org.junit.Assert.assertEquals
import org.junit.Test

class NagiHapticsTest {
    private val pulses = mutableListOf<HapticFeedbackType>()
    private var now = 0L
    private val haptics = NagiHaptics(object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { pulses += hapticFeedbackType }
    }) { now }

    @Test fun rapidActionsAreLimitedWithoutDelayingLaterFeedback() {
        haptics.lift(PointerType.Touch)
        now = 149
        haptics.lift(PointerType.Stylus)
        assertEquals(listOf(HapticFeedbackType.LongPress), pulses)
        now = 150
        haptics.lift(PointerType.Touch)
        assertEquals(2, pulses.size)
    }

    @Test fun togglesRequireAndConsumeOneTouchActivation() {
        haptics.toggle(true)
        assertEquals(emptyList<HapticFeedbackType>(), pulses)
        haptics.touchClick(true)
        haptics.toggle(true)
        now = 200
        haptics.toggle(false)
        assertEquals(listOf(HapticFeedbackType.ToggleOn), pulses)
        haptics.touchClick(true)
        haptics.toggle(false)
        assertEquals(listOf(HapticFeedbackType.ToggleOn, HapticFeedbackType.ToggleOff), pulses)
    }

    @Test fun mouseAndCanceledInputStayQuiet() {
        haptics.lift(PointerType.Mouse)
        haptics.touchClick(true)
        haptics.touchClick(false)
        haptics.toggle(false)
        assertEquals(emptyList<HapticFeedbackType>(), pulses)
    }
}
