package com.takeruf.nagi

import com.takeruf.nagi.browser.search.*
import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.ui.commandbar.CopiedLinkState
import org.junit.Assert.*
import org.junit.Test

class CopiedLinkTest {
    private class Clipboard : CopiedLinkClipboard {
        var description: CopiedLinkMetadata? = CopiedLinkMetadata(1, text = true, uri = false)
        var contents: CopiedLinkContent? = CopiedLinkContent(1, "https://example.test/one")
        var reads = 0
        override fun metadata() = description
        override fun read() = contents.also { reads++ }
        override fun subscribe(onChange: () -> Unit): () -> Unit = {}
    }

    @Test fun copiedProseKeepsItsSearchTextAndListsUniqueLinksInOrder() {
        val first = "https://example.test/wiki/Thing_(film)"
        val fragment = "https://example.test/article#:~:text=%E6%97%A5%E6%9C%AC%E8%AA%9E,summary"
        val text = "$first\n参考：($first)、引用「$fragment」。"
        val content = requireNotNull(CopiedLinkPolicy.content(text))
        assertEquals(text, content.text)
        assertNull(content.url)
        assertEquals(listOf(first, fragment), content.embeddedUrls)
        assertTrue(requireNotNull(CopiedLinkPolicy.content(fragment)).embeddedUrls.isEmpty())
    }

    @Test fun anEmbeddedLinkActionRejectsAReplacementEvenWithTheSameTimestamp() {
        val clipboard = Clipboard()
        val first = "https://example.test/one"
        clipboard.description = CopiedLinkMetadata(1, text = true, uri = false, classifiedUrl = true)
        clipboard.contents = CopiedLinkContent(1, "Open: $first")
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertEquals(listOf(first), state.embeddedUrls)
        assertNull(state.revealedContent)
        assertFalse(state.isLink)
        assertEquals(first, state.readEmbeddedLink(first))
        clipboard.contents = CopiedLinkContent(1, "A different copy: $first")
        assertNull(state.readEmbeddedLink(first))
        assertNull(state.revealedContent)
    }

    @Test fun metadataCanOfferAUriWithoutReadingItsContents() {
        val clipboard = Clipboard().apply { description = CopiedLinkMetadata(1, text = false, uri = true) }
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertTrue(state.available)
        assertNull(state.revealedContent?.url)
        assertEquals(0, clipboard.reads)
    }

    @Test fun metadataOffersBothTextAndLinksButExcludesSensitiveAndNonTextClips() {
        assertTrue(CopiedLinkPolicy.mayOffer(true, false, false))
        assertFalse(CopiedLinkPolicy.mayOffer(true, true, true))
        assertFalse(CopiedLinkPolicy.mayOffer(false, false, false))
        assertTrue(CopiedLinkPolicy.mayOffer(true, false, false))
        assertTrue(CopiedLinkPolicy.mayOffer(false, true, false))
    }

    @Test fun clipboardLinksUseTheTypedAddressPolicyWithoutSearchFallback() {
        assertEquals("https://example.com/a?q=one%20two#part", CopiedLinkPolicy.url("  HTTPS://EXAMPLE.COM/a?q=one%20two#part \n"))
        assertEquals("https://xn--r8jz45g.xn--zckzah/path", CopiedLinkPolicy.url("https://例え.テスト/path"))
        assertEquals("https://example.com/path", CopiedLinkPolicy.url("example.com/path"))
        for (value in listOf(null, "", "ordinary copied text", "https://example.com\nhttps://other.test", "javascript:alert(1)",
            "data:text/html,test", "file:///tmp/example", "content://provider/item", "intent://example", "ftp://example.com", "https://user:pass@example.com"))
            assertNull(value, CopiedLinkPolicy.url(value))
    }

    @Test fun revealReadsOnceAndHidingDoesNotReadOrWriteClipboard() {
        val clipboard = Clipboard()
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertTrue(state.toggleReveal())
        assertEquals("https://example.test/one", state.revealedContent?.url)
        assertEquals(2, clipboard.reads)
        assertTrue(state.toggleReveal())
        assertNull(state.revealedContent?.url)
        state.refresh()
        assertTrue(state.available)
        assertEquals(2, clipboard.reads)
    }

    @Test fun aNewClipboardItemHidesPreviousDetails() {
        val clipboard = Clipboard()
        val state = CopiedLinkState(clipboard)
        state.refresh(); state.toggleReveal()
        val revision = state.revision
        clipboard.description = CopiedLinkMetadata(2, true, false)
        clipboard.contents = CopiedLinkContent(2, "https://example.test/two")
        state.refresh()
        assertTrue(state.available)
        assertNull(state.revealedContent?.url)
        assertTrue(state.revision > revision)
        assertEquals(3, clipboard.reads)
    }

    @Test fun openingReadsTheCurrentClipboardRatherThanTheOldPreview() {
        val clipboard = Clipboard()
        val state = CopiedLinkState(clipboard)
        state.refresh(); state.toggleReveal()
        clipboard.contents = CopiedLinkContent(2, "https://example.test/newest")
        assertEquals("https://example.test/newest", state.readContent()?.url)
        assertNull(state.revealedContent?.url)
    }

    @Test fun aClipboardChangeWithTheSameTimestampStillHidesDetails() {
        val clipboard = Clipboard()
        val state = CopiedLinkState(clipboard)
        state.refresh(); state.toggleReveal()
        clipboard.contents = CopiedLinkContent(1, "New: https://example.test/replaced")
        state.refresh(contentChanged = true)
        assertNull(state.revealedContent?.url)
        assertEquals(3, clipboard.reads)
        assertEquals(listOf("https://example.test/replaced"), state.embeddedUrls)
    }

    @Test fun anEmptyItemStaysRejectedUntilTheClipboardChanges() {
        val clipboard = Clipboard().apply { contents = CopiedLinkContent(1, " \n ") }
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertFalse(state.toggleReveal())
        state.refresh()
        assertFalse(state.available)
        clipboard.description = CopiedLinkMetadata(2, true, false)
        clipboard.contents = CopiedLinkContent(2, "https://example.test/two")
        state.refresh()
        assertTrue(state.available)
    }

    @Test fun clearingOrBackgroundingDropsAllRevealedUiState() {
        val clipboard = Clipboard().apply { contents = CopiedLinkContent(1, "See https://example.test/one") }
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertEquals(listOf("https://example.test/one"), state.embeddedUrls)
        state.toggleReveal(); state.clear()
        assertFalse(state.available)
        assertNull(state.revealedContent?.url)
        assertTrue(state.embeddedUrls.isEmpty())
        clipboard.description = null; clipboard.contents = null
        state.refresh()
        assertFalse(state.available)
        assertNull(state.readContent()?.url)
    }

    @Test fun aSensitiveReplacementCannotBeRevealedOrOpenedFromAnOldRow() {
        val clipboard = Clipboard()
        val state = CopiedLinkState(clipboard)
        state.refresh()
        clipboard.contents = CopiedLinkContent(2, "https://example.test/private", sensitive = true)
        assertNull(state.readContent()?.url)
        assertFalse(state.available)
        assertNull(state.revealedContent?.url)
    }

    @Test fun classifiedPlainTextIsScannedOnceAndItsBodyStaysHidden() {
        val clipboard = Clipboard().apply {
            description = CopiedLinkMetadata(1, true, false, classifiedUrl = false)
            contents = CopiedLinkContent(1, "asa 日本語 & 中文\n次の行")
        }
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertTrue(state.available)
        assertFalse(state.isLink)
        assertNull(state.revealedContent)
        assertTrue(state.embeddedUrls.isEmpty())
        assertEquals(1, clipboard.reads)
        assertTrue(state.toggleReveal())
        assertEquals("asa 日本語 & 中文\n次の行", state.revealedContent?.text)
        assertFalse(state.isLink)
        assertTrue(state.toggleReveal())
        assertNull(state.revealedContent)
        assertEquals(2, clipboard.reads)
    }

    @Test fun sensitiveMetadataClearsAutomaticLinksWithoutReadingTheReplacement() {
        val clipboard = Clipboard().apply { contents = CopiedLinkContent(1, "See https://example.test/one") }
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertEquals(listOf("https://example.test/one"), state.embeddedUrls)
        clipboard.description = CopiedLinkMetadata(1, text = true, uri = false, sensitive = true)
        state.refresh(contentChanged = true)
        assertEquals(1, clipboard.reads)
        assertTrue(state.embeddedUrls.isEmpty())
        assertFalse(state.available)
    }

    @Test fun copiedTextSearchesTheConfiguredDefaultLiterallyWithoutCommandOrKeywordDispatch() {
        val settings = BrowserSettings(defaultSearchEngineId = "baidu")
        val engine = DefaultSearchEngines.all.first { it.id == "baidu" }
        for (query in listOf("asa", ">New tab", "chatgpt 日本語 & 中文\n한국어")) {
            val content = requireNotNull(CopiedLinkPolicy.content("  $query  "))
            assertNull(content.url)
            assertEquals(InputResolver.search(engine, query).url,
                CopiedLinkPolicy.destination(content, DefaultSearchEngines.all, settings))
            assertNull(CopiedLinkPolicy.destination(content, emptyList(), settings))
        }
        val link = requireNotNull(CopiedLinkPolicy.content("example.com/page"))
        assertEquals("https://example.com/page", CopiedLinkPolicy.destination(link, emptyList(), settings))
    }

    @Test fun replacingARevealedLinkWithTextOrTextWithALinkUsesTheLatestKindAndContent() {
        val clipboard = Clipboard()
        val state = CopiedLinkState(clipboard)
        state.refresh(); state.toggleReveal()
        assertTrue(state.isLink)
        clipboard.contents = CopiedLinkContent(2, "newest text")
        assertEquals(CopiedContent("newest text", null, emptyList()), state.readContent())
        assertNull(state.revealedContent)
        assertFalse(state.isLink)
        assertTrue(state.toggleReveal())
        clipboard.contents = CopiedLinkContent(3, "https://example.test/three")
        assertEquals("https://example.test/three", state.readContent()?.url)
        assertTrue(state.isLink)
        assertNull(state.revealedContent)
    }

    @Test fun emptyUnsupportedOrSensitiveTextCannotBeOpenedOrRevealed() {
        for (text in listOf("  \n ", "ftp://example.test/file", "javascript:alert(1)", "content://provider/item"))
            assertNull(CopiedLinkPolicy.content(text))
        val clipboard = Clipboard().apply { contents = CopiedLinkContent(1, "sensitive text", sensitive = true) }
        val state = CopiedLinkState(clipboard)
        state.refresh()
        assertFalse(state.toggleReveal())
        assertFalse(state.available)
        assertNull(state.revealedContent)
    }
}
