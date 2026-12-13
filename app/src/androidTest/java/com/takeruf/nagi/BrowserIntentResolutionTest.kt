package com.takeruf.nagi

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

/** Query the installed manifest, independently of the device's default browser. */
class BrowserIntentResolutionTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun matches(intent: Intent) = context.packageManager.queryIntentActivities(
        intent.setPackage(context.packageName), PackageManager.MATCH_DEFAULT_ONLY)
        .any { it.activityInfo.name == MainActivity::class.java.name && it.activityInfo.exported }

    @Test fun httpLinksWithAndWithoutWebMimeTypesMatchNagi() {
        for (scheme in listOf("http", "https")) {
            for (type in listOf(null, "text/html", "text/plain", "application/xhtml+xml")) {
                val intent = Intent(Intent.ACTION_VIEW).addCategory(Intent.CATEGORY_BROWSABLE)
                    .setDataAndType(Uri.parse("$scheme://example.com/path?from=qr"), type)
                assertTrue("$scheme / $type should be offered to Nagi", matches(intent))
            }
        }
    }

    @Test fun webMimeTypesDoNotClaimFilesContentOrOtherSchemes() {
        for (url in listOf("file:///sdcard/page.html", "content://fixture/page.html",
            "data:text/html,hello", "javascript:alert(1)", "ftp://example.com/page")) {
            assertFalse(url, matches(Intent(Intent.ACTION_VIEW).addCategory(Intent.CATEGORY_BROWSABLE)
                .setDataAndType(Uri.parse(url), "text/html")))
        }
        assertFalse(matches(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("https://example.com/file"), "application/pdf")))
    }

    @Test fun browserCategoryAndWebSearchStillResolve() {
        assertTrue(matches(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)))
        assertTrue(matches(Intent(Intent.ACTION_WEB_SEARCH)))
    }

    @Test fun sharesheetOffersNagiForTextAndHtml() {
        assertTrue(matches(Intent(Intent.ACTION_SEND).setType("text/plain")))
        assertTrue(matches(Intent(Intent.ACTION_SEND).setType("text/html")))
        assertFalse(matches(Intent(Intent.ACTION_SEND).setType("image/png")))
        assertFalse(matches(Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/plain")))
    }
}
