package com.takeruf.nagi.browser.downloads

import java.io.InputStream

/** A replayed attachment request can return a 200 login page with the original filename and MIME. */
internal object DocumentDownload {
    private val extensions = setOf("docx", "xlsx", "pptx", "odt", "ods", "odp", "pdf")
    private val html = Regex("""^(?:<!doctype\s+html|<html|<head|<body)(?=[\s>])""", RegexOption.IGNORE_CASE)

    fun requiresCheck(name: String) = name.substringAfterLast('.', "").lowercase() in extensions

    /** Identify an HTML response, without requiring a specific office format or parsing the document. */
    fun isHtml(input: InputStream): Boolean {
        val prefix = ByteArray(1024)
        var size = 0
        while (size < prefix.size) {
            val count = input.read(prefix, size, prefix.size - size)
            if (count <= 0) break
            size += count
        }
        val text = String(prefix, 0, size, Charsets.UTF_8).trimStart { it == '\uFEFF' || it.isWhitespace() }
        return html.containsMatchIn(text)
    }
}
