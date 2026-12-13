package com.takeruf.nagi

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import com.takeruf.nagi.browser.downloads.OpenDownloadActivity
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], application = Application::class)
class OpenDownloadActivityTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val uri = Uri.parse("content://downloads/42")

    @Test fun tapUsesAndroidDefaultResolutionAndOnlyGrantsReadAccess() {
        val pending = OpenDownloadActivity.pendingIntent(context, uri, "export.pdf", "application/pdf")
        val controller = Robolectric.buildActivity(OpenDownloadActivity::class.java, shadowOf(pending).savedIntent).create()
        try {
            val activity = controller.get()
            val open = shadowOf(activity).nextStartedActivity
            assertEquals(Intent.ACTION_VIEW, open.action)
            assertEquals(uri, open.data)
            assertEquals("application/pdf", open.type)
            // No forced chooser, package or component: Android honors the current default,
            // opens a sole handler, or supplies its resolver for multiple handlers.
            assertNull(open.component)
            assertNull(open.`package`)
            assertEquals(uri, open.clipData!!.getItemAt(0).uri)
            assertTrue(open.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertEquals(0, open.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            assertTrue(activity.isFinishing)
        } finally { controller.destroy() }
    }

    class NoViewerActivity : OpenDownloadActivity() {
        override fun startActivity(intent: Intent) { throw ActivityNotFoundException() }
    }

    class InaccessibleFileActivity : OpenDownloadActivity() {
        override fun startActivity(intent: Intent) { throw SecurityException() }
    }

    @Test fun noViewerShowsTheLocalizedCannotOpenMessage() {
        assertCannotOpen(NoViewerActivity::class.java)
    }

    @Test fun revokedFileAccessShowsTheSameMessageWithoutCrashing() {
        assertCannotOpen(InaccessibleFileActivity::class.java)
    }

    private fun <T : OpenDownloadActivity> assertCannotOpen(type: Class<T>) {
        val controller = Robolectric.buildActivity(type,
            Intent(context, type).setDataAndType(uri, "application/pdf")).create()
        try {
            assertEquals(context.getString(R.string.ui_cannot_open_download), ShadowToast.getTextOfLatestToast())
            assertTrue(controller.get().isFinishing)
        } finally { controller.destroy() }
    }

    @Test fun missingMimeFallsBackToFilenameAndOlderFilesUseAScopedContentUri() {
        val directory = requireNotNull(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS))
        val file = File(directory, "report.pdf").apply { writeText("fixture") }
        try {
            val open = shadowOf(OpenDownloadActivity.pendingIntent(context, Uri.fromFile(file), file.name, null)).savedIntent
            assertEquals("content", open.data!!.scheme)
            assertEquals("${context.packageName}.downloads", open.data!!.authority)
            assertEquals("application/pdf", open.type)
            context.contentResolver.openInputStream(open.data!!)!!.use { assertEquals("fixture", it.reader().readText()) }
        } finally { file.delete() }
    }
}
