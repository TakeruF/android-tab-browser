package com.takeruf.nagi.browser.engine

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class PageErrorKind { CONNECTION, TIMEOUT, CERTIFICATE, OTHER }

data class PageState(
    val url: String = "about:blank", val title: String = "New tab", val faviconUrl: String? = null,
    val progress: Int = 100, val isLoading: Boolean = false,
    val canGoBack: Boolean = false, val canGoForward: Boolean = false,
    val desktopMode: Boolean = false, val error: String? = null,
    val findMatches: Int = 0, val activeFindMatch: Int = 0,
    val isSuspended: Boolean = false,
    val blockedRequests: Int = 0,
    // The session-only site exception currently applying to this document.
    val visitBlockingExceptionSite: String? = null,
    val readerArticle: com.takeruf.nagi.browser.reader.ReaderArticle? = null,
    val readerLoading: Boolean = false,
    val translation: com.takeruf.nagi.browser.translation.PageTranslationState = com.takeruf.nagi.browser.translation.PageTranslationState(),
    val humanVerification: HumanVerificationState = HumanVerificationState(),
    val pageZoomPercent: Int = 100,
    val canZoomIn: Boolean = false, val canZoomOut: Boolean = false,
    val errorKind: PageErrorKind = PageErrorKind.OTHER,
    /** A page-created about:blank document is content, rather than Nagi's new-tab screen. */
    val rendersBlankDocument: Boolean = false,
    val awaitingPageLeaveConfirmation: Boolean = false,
    val awaitingScriptDialog: Boolean = false,
)

sealed interface EngineEvent {
    data class Metadata(val page: PageState) : EngineEvent
    data class Visited(val page: PageState) : EngineEvent
    data class OpenTab(val url: String) : EngineEvent
    data class OpenPopup(val request: PendingBrowserPopup) : EngineEvent
    data object CloseWindow : EngineEvent
    /** A native download was accepted while this engine still had no document. */
    data object DownloadHandledWithoutDocument : EngineEvent
}

/** Single-use native window handoff. The session controller persists this child ID before adoption. */
interface PendingBrowserPopup {
    val tabId: String
    fun attach(): BrowserEngine?
    fun cancel()
}

/** Opaque engine-owned state. A Chromium adapter can supply its own snapshot type. */
interface EngineSnapshot

interface BrowserEngine {
    val state: StateFlow<PageState>
    val events: Flow<EngineEvent>
    fun loadUrl(url: String)
    fun reload()
    fun goBack()
    fun goForward()
    fun canGoBack(): Boolean
    fun canGoForward(): Boolean
    /** Whether page/nested content under native surface coordinates can consume a horizontal scroll. */
    fun canScrollHorizontallyAt(x: Float, y: Float, direction: Int, result: (Boolean) -> Unit) { result(true) }
    fun evaluateJavascript(script: String)
    val supportsPageZoom: Boolean get() = false
    fun zoomIn() {}
    fun zoomOut() {}
    fun resetZoom() {}
    fun setDesktopMode(enabled: Boolean)
    fun retryGoogleSignInInMobileMode() {}
    val supportsPasswordAutofill: Boolean get() = false
    fun requestPasswordAutofill() {}
    fun findInPage(query: String)
    fun findNext(forward: Boolean)
    fun clearFind()
    fun setDarkTheme(dark: Boolean) {}
    val supportsPageDarkening: Boolean get() = false
    fun configurePageDarkening(enabled: Boolean, excludedHosts: Set<String>) {}
    fun configureContentBlocking(enabled: Boolean, excludedHosts: Set<String>) {}
    fun configureVisitBlockingExceptions(sites: Set<String>) {}
    fun toggleReader() {}
    fun translatePage(source: String?, target: String, wifiOnly: Boolean = true, alwaysTranslate: Boolean = false) {}
    fun restoreOriginalPage() {}
    fun setVisible(visible: Boolean)
    fun saveState(): EngineSnapshot?
    fun restoreState(snapshot: EngineSnapshot): Boolean
    /** Conservative eligibility check; adapters without a check keep their live page. */
    fun canSuspend(result: (Boolean) -> Unit) { result(false) }
    fun destroy()
}

enum class SitePermission { CAMERA, MICROPHONE, LOCATION }
data class FileSelectionRequest(val mimeTypes: List<String>, val multiple: Boolean, val capture: Boolean = false)
data class GeneratedDownload(val name: String, val mimeType: String, val size: Long, val origin: String)
data class DownloadRequest(val url: String, val userAgent: String, val contentDisposition: String?,
    val mimeType: String?, val cookies: String?, val suggestedName: String)
class DownloadResponse(val name: String, val host: String, val mimeType: String, val size: Long,
    val input: java.io.InputStream) : java.io.Closeable {
    override fun close() {
        try { input.close() } catch (_: java.io.IOException) { /* The connection was already lost. */ }
    }
}
enum class DownloadResult { ACCEPTED, CANCELLED, FAILED }
data class PageContextAction(val label: String, val execute: () -> Unit)
enum class ScriptDialogType { ALERT, CONFIRM, PROMPT }
data class ScriptDialogRequest(val origin: String, val message: String,
    val type: ScriptDialogType, val defaultValue: String = "")

interface BrowserHost {
    /** Null cancels; an empty string is an accepted response, including an empty prompt. */
    fun showScriptDialog(request: ScriptDialogRequest, result: (String?) -> Unit) { result(null) }
    fun cancelScriptDialog(result: (String?) -> Unit) {}
    fun confirmPageLeave(origin: String, result: (Boolean) -> Unit) { result(false) }
    fun cancelPageLeave(result: (Boolean) -> Unit) {}
    fun showContextMenu(title: String, actions: List<PageContextAction>) {}
    fun copyLink(url: String) {}
    fun shareLink(url: String) {}
    fun chooseFiles(request: FileSelectionRequest, result: (List<String>?) -> Unit)
    fun requestPermission(origin: String, permissions: Set<SitePermission>, result: (Set<SitePermission>) -> Unit)
    /** Withdraw only the matching native request when its document cancels or is destroyed. */
    fun cancelPermission(result: (Set<SitePermission>) -> Unit) {}
    fun download(request: DownloadRequest)
    /** Acceptance means the native service queued it; dismissal and failure remain distinct. */
    fun download(request: DownloadRequest, result: (DownloadResult) -> Unit) { download(request); result(DownloadResult.FAILED) }
    /** The host now owns the open response, including closing it on dismissal or disposal. */
    fun downloadResponse(response: DownloadResponse, result: (DownloadResult) -> Unit) {
        response.close()
        result(DownloadResult.FAILED)
    }
    fun confirmGeneratedDownload(request: GeneratedDownload, result: (Boolean) -> Unit) { result(false) }
    fun saveGeneratedDownload(request: GeneratedDownload, file: java.io.File) { file.delete() }
    fun saveGeneratedDownload(request: GeneratedDownload, file: java.io.File, result: (android.net.Uri?) -> Unit) {
        saveGeneratedDownload(request, file); result(null)
    }
    fun trackGeneratedDownload(request: GeneratedDownload): DownloadProgress? = null
    fun openExternal(url: String)
    fun openExternalLink(url: String, reportUnavailable: Boolean = true, fallback: (String) -> Unit): Boolean = false
    fun showMessage(message: String)
}

interface DownloadProgress {
    fun update(bytes: Long)
    /** Non-null only after the destination file has been saved. */
    fun finish(uri: android.net.Uri?)
    fun cancel()
}
