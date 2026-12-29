package com.takeruf.nagi.browser.engine

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/** Provider capability; unavailable providers retain the site's original appearance. */
object PageDarkening {
    val supported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)

    /** Keeps Google editors' color-hidden title input hidden once darkening changes its color. */
    internal fun installSiteCorrections(view: WebView) {
        if (!supported || !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val script = view.context.assets.open("browser/docs-title-darkening.js").bufferedReader().use { it.readText() }
        WebViewCompat.addDocumentStartJavaScript(view, script, setOf("https://docs.google.com"))
    }
}
