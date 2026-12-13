package com.takeruf.nagi.ui.commandbar

import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.view.textclassifier.TextClassifier
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.takeruf.nagi.browser.search.*
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest

/** UI-owned, ephemeral state: clipboard text is never put in the ViewModel or saved state. */
@Stable
internal class CopiedLinkState(private val clipboard: CopiedLinkClipboard) {
    var available by mutableStateOf(false)
        private set
    var revealedContent by mutableStateOf<CopiedContent?>(null)
        private set
    private var embeddedContent by mutableStateOf<CopiedContent?>(null)
    val embeddedUrls: List<String> get() = embeddedContent?.embeddedUrls.orEmpty()
    var isLink by mutableStateOf(false)
        private set
    var revision by mutableIntStateOf(0)
        private set
    private var timestamp: Long? = null
    private var rejected: Long? = null
    private var validated: Long? = null
    private var checkedForEmbeddedLinks = false

    private fun clearPreviews() {
        revealedContent = null
        embeddedContent = null
        checkedForEmbeddedLinks = false
    }

    private fun version(next: Long?) {
        if (timestamp != next) {
            timestamp = next; rejected = null; validated = null
            clearPreviews(); revision++
        }
    }

    fun refresh(contentChanged: Boolean = false) {
        // Two replacements may share a millisecond timestamp; the change event still hides details.
        if (contentChanged) { rejected = null; validated = null; clearPreviews(); revision++ }
        val description = clipboard.metadata()
        version(description?.timestamp)
        available = description != null && !description.sensitive && rejected != timestamp &&
            (validated == timestamp || CopiedLinkPolicy.mayOffer(
                text = description.text, uri = description.uri, sensitive = false))
        if (!available) {
            clearPreviews()
        } else if (description?.text == true && !checkedForEmbeddedLinks) {
            // Only the empty, focused editor calls refresh. Keep the prose behind the eye.
            val clip = clipboard.read()?.takeIf { it.timestamp == description.timestamp && !it.sensitive }
            checkedForEmbeddedLinks = clip != null
            embeddedContent = CopiedLinkPolicy.content(clip?.text)?.takeIf { it.embeddedUrls.isNotEmpty() }
        }
        if (validated == null) {
            isLink = embeddedContent == null && description?.let { it.uri || it.classifiedUrl == true } == true
        }
    }

    /** Re-read the clipboard on an explicit reveal, search or navigation. */
    fun readContent(): CopiedContent? {
        val clip = clipboard.read()
        version(clip?.timestamp)
        val content = CopiedLinkPolicy.content(clip?.takeUnless { it.sensitive }?.text)
        checkedForEmbeddedLinks = content != null
        embeddedContent = content?.takeIf { it.embeddedUrls.isNotEmpty() }
        if (content == null) {
            rejected = timestamp; available = false; revealedContent = null
        } else {
            validated = timestamp; available = true; isLink = content.url != null
        }
        return content
    }

    fun toggleReveal(): Boolean {
        if (revealedContent != null) { revealedContent = null; return true }
        revealedContent = readContent()
        return revealedContent != null
    }

    fun readEmbeddedLink(url: String): String? {
        val displayed = embeddedContent ?: return null
        if (url !in displayed.embeddedUrls) return null
        val displayedTimestamp = timestamp
        if (readContent() == displayed && timestamp == displayedTimestamp) return url
        revealedContent = null
        return null
    }

    fun clear() {
        available = false; isLink = false
        version(null)
        clearPreviews()
    }

    fun subscribe(onChange: () -> Unit): () -> Unit = clipboard.subscribe(onChange)
}

private class AndroidCopiedLinkClipboard(private val clipboard: ClipboardManager?) : CopiedLinkClipboard {
    private fun sensitive(description: ClipDescription) =
        description.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true

    override fun metadata(): CopiedLinkMetadata? {
        val description = try { clipboard?.primaryClipDescription } catch (_: SecurityException) { null } ?: return null
        return CopiedLinkMetadata(description.timestamp,
            text = description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN),
            uri = description.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST),
            classifiedUrl = if (Build.VERSION.SDK_INT >= 31 &&
                description.classificationStatus == ClipDescription.CLASSIFICATION_COMPLETE)
                description.getConfidenceScore(TextClassifier.TYPE_URL) > 0f else null,
            sensitive = sensitive(description))
    }

    override fun read(): CopiedLinkContent? {
        val clip = try { clipboard?.primaryClip } catch (_: SecurityException) { null } ?: return null
        if (!clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) &&
            !clip.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST)) return null
        val item = clip.takeIf { it.itemCount > 0 }?.getItemAt(0)
        // Do not coerce content URIs or intents: that can access a provider or synthesize text.
        return CopiedLinkContent(clip.description.timestamp, item?.text ?: item?.uri?.toString(), sensitive(clip.description))
    }

    override fun subscribe(onChange: () -> Unit): () -> Unit {
        val listener = ClipboardManager.OnPrimaryClipChangedListener(onChange)
        clipboard?.addPrimaryClipChangedListener(listener)
        return { clipboard?.removePrimaryClipChangedListener(listener) }
    }
}

internal val LocalCopiedLinkClipboard = staticCompositionLocalOf<CopiedLinkClipboard?> { null }

@Composable
internal fun rememberCopiedLinkState(): CopiedLinkState {
    val context = LocalContext.current.applicationContext
    val supplied = LocalCopiedLinkClipboard.current
    return remember(context, supplied) { CopiedLinkState(supplied ?: AndroidCopiedLinkClipboard(context.getSystemService(ClipboardManager::class.java))) }
}

/** Observe clipboard changes only while this editor's own Dialog window is resumed and focused. */
@Composable
internal fun ObserveCopiedLink(state: CopiedLinkState, enabled: Boolean) {
    val owner = LocalLifecycleOwner.current
    val window = LocalWindowInfo.current
    LaunchedEffect(state, enabled, owner, window) {
        if (!enabled) { state.clear(); return@LaunchedEffect }
        try {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    snapshotFlow { window.isWindowFocused }.collectLatest { focused ->
                        if (!focused) { state.clear(); return@collectLatest }
                        val unsubscribe = state.subscribe { state.refresh(contentChanged = true) }
                        try { state.refresh(); awaitCancellation() } finally { unsubscribe() }
                    }
                } finally { state.clear() }
            }
        } finally { state.clear() }
    }
}
