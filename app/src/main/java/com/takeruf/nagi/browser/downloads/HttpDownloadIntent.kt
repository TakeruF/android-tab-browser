package com.takeruf.nagi.browser.downloads

import java.net.URI
import java.net.URLDecoder

/** Download intent available before a GET. Ordinary pages and media stay in WebView. */
object HttpDownloadIntent {
    private val filenameKeys = setOf("filename", "downloadfilename", "zipfilename")
    private val attachmentKeys = setOf("response-content-disposition", "rscd")
    private val flagKeys = setOf("download", "forcedownload", "attachment", "export")
    private val trueValues = setOf("", "1", "true", "yes")
    private val binaryExtensions = setOf("zip", "7z", "rar", "tar", "gz", "bz2", "xz", "zst",
        "apk", "aab", "dmg", "exe", "msi", "deb", "rpm", "doc", "docx", "xls", "xlsx",
        "ppt", "pptx", "odt", "ods", "odp", "epub")
    private val versionedContent = Regex("/content/[0-9]+/")
    private val downloadSegment = Regex("(?:^|[_-])(?:download|export)(?:$|[_-])", RegexOption.IGNORE_CASE)
    private data class Target(val uri: URI, val query: List<Pair<String, String>>)

    private fun target(url: String): Target? = runCatching {
        if (url.length > 32_768) return null
        val uri = URI(url)
        if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.host.isNullOrBlank() || uri.rawUserInfo != null) return null
        val query = uri.rawQuery.orEmpty().split('&').filter(String::isNotBlank).map {
            val key = URLDecoder.decode(it.substringBefore('='), "UTF-8").lowercase()
            // Do not decode unrelated signed-query values.
            key to if (key.replace("_", "").replace("-", "") in filenameKeys ||
                key in attachmentKeys || key in flagKeys)
                URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") else ""
        }
        Target(uri, query)
    }.getOrNull()

    private fun queryName(target: Target): String? {
        val names = target.query.filter { (key, _) -> key.replace("_", "").replace("-", "") in filenameKeys }
            .map { it.second }.filter { it.isNotBlank() && it.length <= 1024 && '\uFFFD' !in it && it.none(Char::isISOControl) }.distinct()
        // Conflicting query metadata is not a trustworthy filename hint.
        return names.singleOrNull()
    }
    private fun attachmentName(target: Target): String? = target.query
        .filter { it.first in attachmentKeys && it.second.substringBefore(';').trim().equals("attachment", true) }
        .mapNotNull { DownloadFilename.fromDisposition(it.second) }.distinct().singleOrNull()

    fun filenameHint(url: String): String? = target(url)?.let { attachmentName(it) ?: queryName(it) }
    fun isHttpTarget(url: String): Boolean = target(url) != null

    internal data class Candidate(val name: String, val needsCookies: Boolean)

    /** A versioned file or forced attachment can be identified after a resource redirect.
     * Do not replace ordinary viewers, unforced inline PDFs, or cookie-free browser navigation. */
    internal fun candidate(url: String): Candidate? {
        val target = target(url) ?: return null
        navigationName(target)?.let { return Candidate(it, false) }
        val path = target.uri.path.orEmpty()
        val name = path.substringAfterLast('/')
        val forced = target.query.filter { it.first == "forcedownload" }
        if (forced.isNotEmpty()) {
            if (forced.any { it.second.lowercase() !in trueValues } || !name.contains('.')) return null
        } else if (!versionedContent.containsMatchIn(path) || name.substringAfterLast('.', "").lowercase() !in binaryExtensions) {
            return null
        }
        return Candidate(name, true)
    }

    /** WebView can omit shouldOverrideUrlLoading for an HTTP subframe navigation. */
    fun isFrameNavigation(headers: Map<String, String>): Boolean {
        fun header(name: String) = headers.entries.firstOrNull { it.key.equals(name, true) }?.value.orEmpty()
        if (header("Sec-Fetch-Dest").lowercase() in setOf("document", "iframe", "frame")) return true
        return header("Upgrade-Insecure-Requests") == "1" && header("Accept").split(',').any {
            it.substringBefore(';').trim().lowercase() in setOf("text/html", "application/xhtml+xml")
        }
    }

    fun navigationName(url: String): String? = target(url)?.let(::navigationName)

    private fun navigationName(target: Target): String? {
        attachmentName(target)?.let { return it }
        val basename = target.uri.path.orEmpty().substringAfterLast('/')
        if (target.query.any { it.first in attachmentKeys && it.second.substringBefore(';').trim().equals("attachment", true) })
            return queryName(target) ?: basename.takeIf(String::isNotBlank) ?: "download"
        val explicitFlag = target.query.any { (key, value) ->
            key in setOf("download", "attachment") && value.lowercase() in trueValues ||
                key == "export" && value.equals("download", true)
        }
        val downloadPath = target.uri.path.orEmpty().split('/').any { downloadSegment.containsMatchIn(it) }
        queryName(target)?.takeIf { explicitFlag || downloadPath }?.let { return it }
        return basename.takeIf { it.isNotBlank() && (downloadPath && it.substringAfterLast('.', "").lowercase() in binaryExtensions ||
            explicitFlag && it.contains('.') && it != "." && it != "..") }
    }
}
