package com.takeruf.nagi

import com.takeruf.nagi.browser.engine.ExternalAppNavigation
import org.junit.Assert.*
import org.junit.Test

class ExternalAppNavigationTest {
    private var time = 100L
    private val navigation = ExternalAppNavigation { time }
    private val source = "https://source.example/"
    private val first = "https://first.example/"
    private val second = "https://second.example/"

    @Test fun gestureCanBeConsumedOnceAfterServerAndScriptRedirects() {
        navigation.followWebRequest(first, source, hasGesture = true, isRedirect = false)
        navigation.followWebRequest(second, source, hasGesture = false, isRedirect = true)
        navigation.documentStarted(second)
        navigation.followWebRequest(first, second, hasGesture = false, isRedirect = false)
        navigation.documentStarted(first)

        assertTrue(navigation.consume(first, isRedirect = false))
        assertFalse(navigation.consume(first, isRedirect = false))
    }

    @Test fun additionalHopsDoNotExtendTheOriginalGesture() {
        navigation.followWebRequest(first, source, hasGesture = true, isRedirect = false)
        time += 4_999
        navigation.followWebRequest(second, first, hasGesture = false, isRedirect = false)
        time++

        assertFalse(navigation.consume(second, isRedirect = true))
    }

    @Test fun unrelatedCurrentDocumentCannotUseGesture() {
        navigation.followWebRequest(first, source, hasGesture = true, isRedirect = false)

        assertFalse(navigation.consume(source, isRedirect = false))
    }

    @Test fun unexpectedDocumentStartInvalidatesGesture() {
        navigation.followWebRequest(first, source, hasGesture = true, isRedirect = false)
        navigation.documentStarted(second)

        assertFalse(navigation.consume(second, isRedirect = true))
    }

    @Test fun aNewNavigationWithoutAGestureStartsWithoutPermission() {
        navigation.followWebRequest(first, source, hasGesture = true, isRedirect = false)
        navigation.clear()
        navigation.followWebRequest(second, first, hasGesture = false, isRedirect = false)

        assertFalse(navigation.consume(second, isRedirect = false))
    }
}
