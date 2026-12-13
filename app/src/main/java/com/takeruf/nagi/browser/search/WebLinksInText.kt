package com.takeruf.nagi.browser.search

/** Finds explicit web links in prose, including Android's link-to-text shares. */
internal object WebLinksInText {
    private val candidate = Regex(
        """(?<![A-Za-z0-9_/@])(?<!(?:blob|view-source|javascript|data|file|content|intent|ftp):)https?://[^\s\p{Z}\p{Cc}<>"\u0060“”‘’「」『』《》〈〉【】，。！？、；：]+""",
        RegexOption.IGNORE_CASE,
    )
    private val brackets = mapOf(')' to '(', ']' to '[', '}' to '{')

    fun exact(value: String): String? = value.takeIf {
        it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
    }?.let(InputResolver::normalizeUrl)

    fun extract(text: String): Sequence<String> = candidate.findAll(text).mapNotNull { match ->
        val value = if (text.getOrNull(match.range.first - 1) == '\'') match.value.trimEnd('\'') else match.value
        exact(trimProsePunctuation(value))
    }

    private fun trimProsePunctuation(value: String): String {
        val excessClosing = brackets.mapValues { (closing, opening) ->
            value.count { it == closing } - value.count { it == opening }
        }.toMutableMap()
        var end = value.length
        while (end > 0) {
            val last = value[end - 1]
            val excess = excessClosing[last] ?: 0
            when {
                last in ".,;!?" -> end--
                excess > 0 -> { end--; excessClosing[last] = excess - 1 }
                else -> break
            }
        }
        return value.substring(0, end)
    }
}
