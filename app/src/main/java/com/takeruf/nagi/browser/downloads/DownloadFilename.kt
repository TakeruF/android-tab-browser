package com.takeruf.nagi.browser.downloads

import java.net.URLDecoder

object DownloadFilename {
    private val parameter = Regex("(?:^|;)\\s*(filename\\*?)\\s*=\\s*(\"(?:\\\\.|[^\"\\\\])*\"|[^;]*)", RegexOption.IGNORE_CASE)
    private val unsafe = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    private val extension = Regex("\\.[A-Za-z0-9]{1,16}")

    fun sanitize(name: String): String {
        val clean = name.replace(unsafe, "_").trim()
        if (clean.isBlank() || clean == "." || clean == "..") return "download"
        val compound = listOf(".tar.gz", ".tar.bz2", ".tar.xz", ".tar.zst").firstOrNull { clean.endsWith(it, true) }
        val suffix = compound?.let { clean.takeLast(it.length) } ?: clean.substring(clean.lastIndexOf('.').coerceAtLeast(0))
            .takeIf { clean.lastIndexOf('.') > 0 && extension.matches(it) }.orEmpty()
        val stem = clean.dropLast(suffix.length)
        // Leave room for the staging timestamp and provider collision suffixes
        // below Android's 255-byte filename limit. Do not split UTF-8/code points.
        val budget = 224 - suffix.toByteArray(Charsets.UTF_8).size
        val output = StringBuilder()
        var offset = 0
        var bytes = 0
        while (offset < stem.length) {
            val original = Character.codePointAt(stem, offset)
            val point = if (original in 0xD800..0xDFFF) '_'.code else original
            val size = when { point < 0x80 -> 1; point < 0x800 -> 2; point < 0x10000 -> 3; else -> 4 }
            if (bytes + size > budget || output.length + Character.charCount(point) + suffix.length > 160) break
            output.appendCodePoint(point)
            bytes += size
            offset += Character.charCount(original)
        }
        return (output.toString() + suffix).ifBlank { "download" }
    }
    fun fromDisposition(value: String?): String? {
        if (value == null) return null
        val parameters = parameter.findAll(value).map { match ->
            match.groupValues[1].lowercase() to match.groupValues[2].trim().let {
                if (it.startsWith('"') && it.endsWith('"')) it.substring(1, it.length - 1).replace(Regex("\\\\(.)"), "$1") else it
            }
        }.toList()
        parameters.firstOrNull { it.first == "filename*" }?.second?.let { encoded ->
            val fields = encoded.split('\'', limit = 3)
            if (fields.size == 3 && fields[0].uppercase() in setOf("UTF-8", "ISO-8859-1")) {
                runCatching { URLDecoder.decode(fields[2].replace("+", "%2B"), fields[0]) }.getOrNull()
                    ?.takeIf { it.isNotBlank() && '\uFFFD' !in it }?.let { return it }
            }
        }
        return parameters.firstOrNull { it.first == "filename" }?.second?.takeIf(String::isNotBlank)
    }

    /** Prefer intact header metadata; lost header characters can be recovered from URL metadata. */
    fun preferred(url: String, disposition: String?, suggestedName: String? = null): String? {
        val header = fromDisposition(disposition)
        return header?.takeUnless { '?' in it || '\uFFFD' in it }
            ?: suggestedName?.takeIf(String::isNotBlank)
            ?: HttpDownloadIntent.filenameHint(url)
            ?: header
    }
}
