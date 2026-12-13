package com.takeruf.nagi

import android.app.Application
import androidx.activity.ComponentActivity
import com.takeruf.nagi.browser.engine.NativeBrowserHost
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PageLeaveHostTest {
    @Test fun queuedChoicesResolveOnceAndStaleChoicesDoNothing() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val host = NativeBrowserHost(activity.get())
        try {
            val replies = mutableListOf<String>()
            host.confirmPageLeave("https://one.example") { replies += "one:$it" }
            host.confirmPageLeave("https://two.example") { replies += "two:$it" }
            val (one, two) = host.pageLeavePrompts.value
            assertTrue(replies.isEmpty())
            host.resolvePageLeave(one, false)
            host.resolvePageLeave(one, true)
            assertEquals(listOf(two), host.pageLeavePrompts.value)
            host.resolvePageLeave(two, true)
            assertEquals(listOf("one:false", "two:true"), replies)
        } finally { host.dispose(); activity.destroy() }
    }

    @Test fun withdrawnRequestsCannotBeConfirmedAndDisposalStaysOnPage() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val host = NativeBrowserHost(activity.get())
        try {
            val replies = mutableListOf<Boolean>()
            val withdrawn: (Boolean) -> Unit = replies::add
            host.confirmPageLeave("https://one.example", withdrawn)
            val stale = host.pageLeavePrompts.value.single()
            host.cancelPageLeave(withdrawn)
            host.resolvePageLeave(stale, true)
            assertTrue(replies.isEmpty())
            host.confirmPageLeave("https://two.example", replies::add)
            host.dispose()
            host.dispose()
            host.confirmPageLeave("https://three.example", replies::add)
            assertEquals(listOf(false, false), replies)
            assertTrue(host.pageLeavePrompts.value.isEmpty())
        } finally { host.dispose(); activity.destroy() }
    }
}
