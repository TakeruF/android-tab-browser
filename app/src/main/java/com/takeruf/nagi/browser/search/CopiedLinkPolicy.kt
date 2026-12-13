package com.takeruf.nagi.browser.search

import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.domain.model.SearchEngine

/** Clipboard metadata can offer a hidden candidate without reading its contents. */
internal object CopiedLinkPolicy {
    fun mayOffer(text: Boolean, uri: Boolean, sensitive: Boolean): Boolean = !sensitive && (uri || text)

    /** Same HTTP(S) policy as typed addresses. */
    fun url(text: CharSequence?): String? = text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        ?.let(InputResolver::normalizeUrl)

    fun content(value: CharSequence?): CopiedContent? {
        val text = value?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val url = url(text)
        val embeddedUrls = if (url == null) WebLinksInText.extract(text).distinct().toList() else emptyList()
        // Preserve the typed-address policy for unsupported URL schemes.
        if (url == null && embeddedUrls.isEmpty() && (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(text) ||
                Regex("^(javascript|data|file|content|intent):", RegexOption.IGNORE_CASE).containsMatchIn(text))) return null
        return CopiedContent(text, url, embeddedUrls)
    }

    fun destination(content: CopiedContent, engines: List<SearchEngine>, settings: BrowserSettings): String? {
        content.url?.let { return it }
        val common = engines.filter { it.id in CommonSearchEngines.ids(settings) }
        val engine = common.firstOrNull { it.id == settings.defaultSearchEngineId } ?: common.firstOrNull() ?: return null
        // Search copied text literally; engine keywords and commands remain part of the query.
        return InputResolver.search(engine, content.text).url
    }
}

internal data class CopiedContent(val text: String, val url: String?, val embeddedUrls: List<String>)
internal data class CopiedLinkMetadata(val timestamp: Long, val text: Boolean, val uri: Boolean,
    val classifiedUrl: Boolean? = null, val sensitive: Boolean = false)
internal data class CopiedLinkContent(val timestamp: Long, val text: CharSequence?, val sensitive: Boolean = false)

internal interface CopiedLinkClipboard {
    fun metadata(): CopiedLinkMetadata?
    fun read(): CopiedLinkContent?
    fun subscribe(onChange: () -> Unit): () -> Unit
}
