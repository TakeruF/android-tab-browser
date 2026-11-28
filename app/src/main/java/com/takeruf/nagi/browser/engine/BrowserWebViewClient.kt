package com.takeruf.nagi.browser.engine

import android.view.KeyEvent
import android.webkit.WebView
import android.webkit.WebViewClient

/** Keeps a page's unhandled Escape from becoming Android Back on some keyboard maps. */
internal open class BrowserWebViewClient : WebViewClient() {
    override fun onUnhandledKeyEvent(view: WebView, event: KeyEvent) {
        // WebView reports unhandled keys asynchronously, bypassing Window.Callback.
        // The page has already received this event; do not enqueue a fallback key.
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE && KeyEvent.metaStateHasNoModifiers(event.metaState)) return
        super.onUnhandledKeyEvent(view, event)
    }
}
