package com.takeruf.nagi

import android.app.SearchManager
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.URLSpan
import com.takeruf.nagi.browser.search.BrowserLaunchRequest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class BrowserLaunchRequestTest {
    @Test fun webSearchPreservesLiteralTextIncludingUrlsAndEngineKeywords() {
        for (query in listOf("公路交通新法", "https://example.com/a?x=1&y=2", "bd Kotlin + Compose")) {
            assertEquals(BrowserLaunchRequest.WebSearch(query), BrowserLaunchRequest.fromIntent(
                Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, "  $query  ")))
        }
    }
    @Test fun emptySearchAndUnsupportedUrisDoNotOpenTabs() {
        assertNull(BrowserLaunchRequest.fromIntent(Intent(Intent.ACTION_WEB_SEARCH)))
        assertNull(BrowserLaunchRequest.fromIntent(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, "  ")))
        assertNull(BrowserLaunchRequest.fromIntent(Intent(Intent.ACTION_VIEW, Uri.parse("file:///tmp/test"))))
    }
    @Test fun ordinaryWebLinksStillNavigate() {
        val url = "https://example.com/path?q=hello"
        assertEquals(BrowserLaunchRequest.Navigate(url), BrowserLaunchRequest.fromIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url))))
    }

    @Test fun sharedQuoteKeepsItsTextFragmentAndMultipleLinksPreferTheLastHttpsUrl() {
        val quotedLink = "https://example.test/story#:~:text=%E6%97%A5%E6%9C%AC%E8%AA%9E,more"
        fun share(text: String) = BrowserLaunchRequest.fromIntent(Intent(Intent.ACTION_SEND)
            .setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))
        assertEquals(BrowserLaunchRequest.Navigate(quotedLink), share("“日本語”\n$quotedLink"))
        assertEquals(BrowserLaunchRequest.Navigate(quotedLink),
            share("https://example.test/previous\n“日本語”\n($quotedLink), http://example.test/later"))
        assertEquals(BrowserLaunchRequest.Navigate("http://example.test/two"),
            share("http://example.test/one http://example.test/two."))
    }

    @Test fun sharedRichTextCanLinkUsingASpanOrHtml() {
        val url = "https://example.test/from-share"
        val label = SpannableString("Read article").apply {
            setSpan(URLSpan(url), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        assertEquals(BrowserLaunchRequest.Navigate(url), BrowserLaunchRequest.fromIntent(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, label)))
        assertEquals(BrowserLaunchRequest.Navigate(url), BrowserLaunchRequest.fromIntent(
            Intent(Intent.ACTION_SEND).setType("text/html").putExtra(Intent.EXTRA_TEXT, "Read article")
                .putExtra(Intent.EXTRA_HTML_TEXT, "<a href='$url'>Read article</a>")))
    }

    @Test fun sharesWithoutWebLinksAndFileSharesDoNotLaunchNavigation() {
        for (text in listOf("Read this later", "file:///tmp/share", "blob:https://example.test/blob", "https://")) {
            assertNull(BrowserLaunchRequest.fromIntent(Intent(Intent.ACTION_SEND)
                .setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)))
        }
        assertNull(BrowserLaunchRequest.fromIntent(Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_TEXT, "https://example.test/ignored")))
    }
}
