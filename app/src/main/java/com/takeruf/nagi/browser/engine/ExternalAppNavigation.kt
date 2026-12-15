package com.takeruf.nagi.browser.engine

/** A visible WebView may finish one app handoff from a recent user-initiated web navigation. */
internal class ExternalAppNavigation(private val now: () -> Long) {
    private data class Chain(val url: String, val expiresAt: Long)
    private var chain: Chain? = null

    fun followWebRequest(url: String, currentUrl: String?, hasGesture: Boolean, isRedirect: Boolean) {
        chain = if (hasGesture) Chain(documentUrl(url), now() + 5_000)
        else continuation(currentUrl, isRedirect)?.copy(url = documentUrl(url))
    }

    fun documentStarted(url: String) {
        if (documentUrl(url) != chain?.url) clear()
    }

    fun consume(currentUrl: String?, isRedirect: Boolean): Boolean {
        val allowed = continuation(currentUrl, isRedirect) != null
        clear()
        return allowed
    }

    fun clear() { chain = null }

    private fun continuation(currentUrl: String?, isRedirect: Boolean): Chain? = chain?.takeIf {
        now() < it.expiresAt && (isRedirect || currentUrl?.let(::documentUrl) == it.url)
    }

    private fun documentUrl(url: String): String = url.substringBefore('#')
}
