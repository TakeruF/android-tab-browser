package com.takeruf.nagi.browser.downloads

import com.takeruf.nagi.browser.engine.DownloadResponse
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Own the attachment GET before WebView consumes it. No HEAD, retry, or second GET on acceptance. */
internal object AuthenticatedDownload {
    private val client by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private fun HttpUrl.sameOrigin(other: HttpUrl) =
        scheme == other.scheme && host == other.host && port == other.port

    class UnexpectedPage : IOException()

    /** Called on IO. Cookie access is bound to the initiating WebView profile, never a global jar. */
    fun open(url: String, source: String, userAgent: String, suggested: String?, referer: String?,
        cookieFor: (String) -> String?, storeCookie: (String, String) -> Unit): DownloadResponse {
        val origin = source.toHttpUrl()
        var target = url.toHttpUrl()
        require(origin.sameOrigin(target))
        val visited = mutableSetOf<HttpUrl>()
        var firstParty = true
        repeat(10) {
            target = target.newBuilder().fragment(null).build()
            if (target.username.isNotEmpty() || target.password.isNotEmpty() || !visited.add(target)) throw IOException()
            val request = Request.Builder().url(target).header("User-Agent", userAgent)
            if (firstParty) {
                cookieFor(target.toString())?.takeIf { it.isNotEmpty() }?.let { request.header("Cookie", it) }
                // Forward only a same-origin referrer already supplied by WebView.
                if (referer != null && origin.sameOrigin(referer.toHttpUrl())) request.header("Referer", referer)
            }
            val response = client.newCall(request.build()).execute()
            var handedOff = false
            try {
                if (firstParty) response.headers("Set-Cookie").forEach { storeCookie(target.toString(), it) }
                if (response.isRedirect) {
                    val next = response.header("Location")?.let(target::resolve) ?: throw IOException()
                    if (target.isHttps && !next.isHttps) throw IOException()
                    // A signed CDN URL may work anonymously. Never restore credentials after leaving the origin.
                    firstParty = firstParty && origin.sameOrigin(next)
                    target = next
                    return@repeat
                }
                if (response.code != 200) throw IOException()
                val body = response.body ?: throw IOException()
                val disposition = response.header("Content-Disposition")
                val mime = body.contentType()?.let { "${it.type}/${it.subtype}" } ?: "application/octet-stream"
                val name = safeDownloadName(DownloadFilename.preferred(target.toString(), disposition, suggested)
                    ?: target.pathSegments.last().ifBlank { "download" })
                if (mime == "text/html" || mime == "application/xhtml+xml") {
                    if (DocumentDownload.requiresCheck(name) || !disposition.orEmpty().startsWith("attachment", true))
                        throw UnexpectedPage()
                }
                if (DocumentDownload.requiresCheck(name) &&
                    response.peekBody(1024).byteStream().use(DocumentDownload::isHtml)) throw UnexpectedPage()
                val result = DownloadResponse(name, target.host, mime, body.contentLength(), body.byteStream())
                handedOff = true
                return result
            } finally {
                if (!handedOff) response.close()
            }
        }
        throw IOException()
    }
}
