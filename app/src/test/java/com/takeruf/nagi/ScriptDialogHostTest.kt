package com.takeruf.nagi

import android.app.Application
import androidx.activity.ComponentActivity
import com.takeruf.nagi.browser.engine.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScriptDialogHostTest {
    @Test fun queuePreservesRequestAndDistinguishesEmptyInputFromCancellation() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val host = NativeBrowserHost(activity.get())
        try {
            val replies = mutableListOf<String?>()
            val request = ScriptDialogRequest("https://frame.example", "日本語のメッセージ", ScriptDialogType.PROMPT, "初期値")
            host.showScriptDialog(request, replies::add)
            host.showScriptDialog(request.copy(type = ScriptDialogType.CONFIRM), replies::add)
            val (first, second) = host.scriptDialogPrompts.value
            assertEquals(request, first.request)
            assertTrue(replies.isEmpty())
            host.resolveScriptDialog(first, "")
            host.resolveScriptDialog(first, "stale")
            assertEquals(listOf(second), host.scriptDialogPrompts.value)
            host.resolveScriptDialog(second, null)
            assertEquals(listOf("", null), replies)
        } finally { host.dispose(); activity.destroy() }
    }
    @Test fun withdrawalAndDisposalMakeStaleResponsesInert() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val host = NativeBrowserHost(activity.get())
        try {
            val replies = mutableListOf<String?>()
            val reply: (String?) -> Unit = replies::add
            val request = ScriptDialogRequest("https://example.com", "Message", ScriptDialogType.ALERT)
            host.showScriptDialog(request, reply)
            val withdrawn = host.scriptDialogPrompts.value.single()
            host.cancelScriptDialog(reply)
            host.resolveScriptDialog(withdrawn, "")
            assertTrue(replies.isEmpty())
            host.showScriptDialog(request, replies::add)
            val disposed = host.scriptDialogPrompts.value.single()
            host.dispose(); host.dispose()
            host.resolveScriptDialog(disposed, "")
            host.showScriptDialog(request, replies::add)
            assertEquals(listOf<String?>(null, null), replies)
            assertTrue(host.scriptDialogPrompts.value.isEmpty())
        } finally { host.dispose(); activity.destroy() }
    }
}
