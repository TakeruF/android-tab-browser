package com.takeruf.nagi.browser.search

import android.app.SearchManager
import android.content.Intent
import android.text.Spanned
import android.text.style.URLSpan
import org.jsoup.Jsoup

sealed interface BrowserLaunchRequest {
    data class Navigate(val url: String) : BrowserLaunchRequest
    data class WebSearch(val query: String) : BrowserLaunchRequest

    companion object {
        internal fun isTextShare(intent: Intent): Boolean = intent.action == Intent.ACTION_SEND &&
            (intent.type == "text/plain" || intent.type == "text/html")

        fun fromIntent(intent: Intent): BrowserLaunchRequest? {
            if (intent.action == Intent.ACTION_SEND) {
                return if (isTextShare(intent)) sharedUrl(intent)?.let(::Navigate) else null
            }
            if (intent.action == Intent.ACTION_WEB_SEARCH) {
                return intent.getStringExtra(SearchManager.QUERY)?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let(::WebSearch)
            }
            return intent.dataString?.takeIf {
                it.startsWith("https://", true) || it.startsWith("http://", true)
            }?.let(::Navigate)
        }

        private fun sharedUrl(intent: Intent): String? {
            val (text, html) = runCatching {
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT) to intent.getStringExtra(Intent.EXTRA_HTML_TEXT)
            }.getOrNull() ?: return null
            val plainText = text?.toString()?.trim().orEmpty()
            WebLinksInText.exact(plainText)?.let { return it }
            val urls = WebLinksInText.extract(plainText).toList().ifEmpty {
                val spans = (text as? Spanned)?.let { richText ->
                    richText.getSpans(0, richText.length, URLSpan::class.java)
                        .sortedBy(richText::getSpanStart).mapNotNull { WebLinksInText.exact(it.url) }
                }.orEmpty()
                spans.ifEmpty {
                    html?.let { Jsoup.parse(it).select("a[href]").mapNotNull { anchor ->
                        WebLinksInText.exact(anchor.attr("href").trim())
                    } }.orEmpty()
                }
            }
            // Follow Chromium's single-link share path: the last HTTPS URL wins, then the last HTTP URL.
            return urls.lastOrNull { it.startsWith("https://") } ?: urls.lastOrNull()
        }
    }
}
