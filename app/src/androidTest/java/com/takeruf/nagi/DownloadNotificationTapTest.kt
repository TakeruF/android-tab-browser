package com.takeruf.nagi

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.browser.downloads.DownloadNotifications
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Real notification taps on the dedicated 411x914dp phone, with test-APK-only viewers. */
class DownloadNotificationTapTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val automation get() = instrumentation.uiAutomation
    private val fixturePackage get() = instrumentation.context.packageName
    private val output get() = File(context.getExternalFilesDir(null), "notification-tap-evidence").apply { mkdirs() }

    private fun shell(command: String): String = automation.executeShellCommand(command)
        .use { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().readText() }

    private fun configureViewers(a: Boolean, b: Boolean, reset: Boolean = false) {
        shell("cmd statusbar collapse")
        context.startActivity(Intent().setComponent(ComponentName(fixturePackage, NotificationFixtures.Control::class.java.name))
            .putExtra("a", a).putExtra("b", b).putExtra("reset", reset).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        waitFor("QA viewers configured")
        shell("input keyevent KEYCODE_BACK")
    }

    private fun waitFor(text: String): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            (listOfNotNull(automation.rootInActiveWindow) + automation.windows.mapNotNull { it.root }).forEach { root ->
                root.findAccessibilityNodeInfosByText(text).firstOrNull()?.let { return it }
            }
            SystemClock.sleep(100)
        }
        capture("failure")
        File(output, "failure-notifications.txt").writeText(shell("dumpsys notification --noredact"))
        throw AssertionError("Missing UI text: $text")
    }

    private fun click(text: String) {
        var node: AccessibilityNodeInfo? = waitFor(text)
        while (node != null && !node.isClickable) node = node.parent
        assertTrue("Could not click $text", node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true)
    }

    private fun capture(name: String) {
        automation.takeScreenshot().let { bitmap ->
            File(output, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    @Test fun completeNotificationFollowsAllFourHandlerStates() {
        automation.serviceInfo = automation.serviceInfo.apply {
            packageNames = null
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
        }
        shell("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "notification-fixture.nagiqa")
            .apply { writeText("download notification fixture") }
        val manager = context.getSystemService(NotificationManager::class.java)
        var sequence = 0
        fun tapNotice() {
            val name = "Nagi notification QA ${++sequence}"
            DownloadNotifications(context).folderResult(name, Uri.fromFile(file), "", "application/x-nagi-notification-qa")
            val deadline = SystemClock.uptimeMillis() + 5_000
            while (manager.activeNotifications.none { it.notification.extras.getString("android.title") == name } &&
                SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
            assertTrue("Completion notification missing; enabled=${manager.areNotificationsEnabled()}",
                manager.activeNotifications.any { it.notification.extras.getString("android.title") == name })
            shell("cmd statusbar expand-notifications")
            SystemClock.sleep(600)
            automation.windows.mapNotNull { it.root }.forEach { root ->
                root.findAccessibilityNodeInfosByViewId("android:id/expand_button").forEach { expand ->
                    if (expand.contentDescription?.toString()?.contains("Expand", ignoreCase = true) == true)
                        expand.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
            }
            SystemClock.sleep(600) // Wait for notification expansion/repositioning before touching it.
            // SystemUI withholds notification text from these accessibility queries.
            // This fixture's newest silent notification is the first card in the shade.
            val display = android.graphics.Point().also {
                context.getSystemService(android.view.WindowManager::class.java).defaultDisplay.getRealSize(it)
            }
            repeat(3) {
                if (manager.activeNotifications.any { it.notification.extras.getString("android.title") == name }) {
                    shell("input tap ${display.x / 2} ${display.y * 36 / 100}")
                    SystemClock.sleep(500)
                }
            }
            assertFalse("Notification tap was not consumed", manager.activeNotifications.any {
                it.notification.extras.getString("android.title") == name
            })
        }
        try {
            configureViewers(false, false, reset = true)
            // A missing viewer shows Nagi's localized error instead of an empty resolver.
            val event = automation.executeAndWaitForEvent({ tapNotice() }, {
                it.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED &&
                    it.text.any { text -> text.toString() == context.getString(R.string.ui_cannot_open_download) }
            }, 10_000)
            assertNotNull(event)
            SystemClock.sleep(400)
            capture("no-viewer")

            configureViewers(true, false)
            tapNotice()
            waitFor("A: download notification fixture")
            capture("single-viewer")
            shell("input keyevent KEYCODE_BACK")

            configureViewers(true, true)
            tapNotice()
            waitFor("Nagi viewer A")
            waitFor("Nagi viewer B")
            capture("multiple-viewers")
            click("Nagi viewer A")
            click("Always")
            waitFor("A: download notification fixture")
            shell("input keyevent KEYCODE_BACK")

            // Both viewers remain enabled; Android must now go straight to the chosen default.
            tapNotice()
            waitFor("A: download notification fixture")
            capture("default-viewer")
            shell("input keyevent KEYCODE_BACK")
        } finally {
            manager.activeNotifications.filter { it.notification.extras.getString("android.title")?.startsWith("Nagi notification QA") == true }
                .forEach { manager.cancel(it.tag, it.id) }
            configureViewers(true, true, reset = true)
            file.delete()
        }
    }
}
