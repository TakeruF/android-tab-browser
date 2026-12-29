package com.takeruf.nagi.ui.browser

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import com.takeruf.nagi.domain.model.BrowserTab
import com.takeruf.nagi.browser.tabs.BrowserSessionController
import com.takeruf.nagi.ui.splitview.SplitLayout

@Composable
fun BrowserScreen(state: BrowserUiState, vm: BrowserViewModel, sessions: BrowserSessionController,
    rightTabId: String?, rightFocused: Boolean, onFocusRight: (Boolean) -> Unit,
    splitRatio: Float, onSplitRatio: (Float) -> Unit, showFind: Boolean, onFind: (Boolean) -> Unit,
    onOmnibox: (BrowserTab) -> Unit, onOpenUrl: (String) -> Unit, onSplit: () -> Unit,
    onCloseSplit: () -> Unit, onSwap: () -> Unit,
    leftTabId: String? = null, compactWindow: Boolean = false, desktopDefault: Boolean = state.settings.desktopDefault,
    resizeForIme: Boolean = true,
    historyBackPreview: HistoryBackPreviewState? = null,
    onAddressBarBounds: (String, Rect) -> Unit = { _, _ -> },
    onNewTabSearch: (BrowserTab, Rect?) -> Unit = { tab, _ -> onOmnibox(tab) },
    onDropUrl: (BrowserTab, String, Rect?) -> Unit = { tab, _, _ -> onOmnibox(tab) },
    onNewTab: () -> Unit = {}, onTabs: () -> Unit = {},
    onNewTabUrl: (String) -> Unit = {},
    onHistory: () -> Unit = {}, onSettings: () -> Unit = {},
    pageMenuState: BrowserPageMenuState = remember { BrowserPageMenuState() },
    onTranslationOptions: (com.takeruf.nagi.domain.model.BrowserTab, com.takeruf.nagi.browser.engine.BrowserEngine) -> Unit = { _, _ -> },
    phoneShortcutActions: PhoneShortcutActions = PhoneShortcutActions(),
    onClosePrivateBrowsing: (() -> Unit)? = null) {
    var customizingNewTab by remember { mutableStateOf(false) }
    if (customizingNewTab) NewTabAppearanceDialog(state.settings, vm) { customizingNewTab = false }
    val left = state.visibleTabs.firstOrNull { it.id == leftTabId } ?: state.activeTab ?: return
    val right = state.visibleTabs.firstOrNull { it.id == rightTabId && it.id != left.id }
    val generation by sessions.generation.collectAsState()
    val pair = remember(left.id, right?.id, sessions, generation) {
        sessions.acquire(left, desktopDefault) to right?.let { sessions.acquire(it, desktopDefault) }
    }
    @Composable
    fun Pane(isRight: Boolean) {
        val tab = if (isRight) right!! else left
        val engine = if (isRight) pair.second!! else pair.first
        Box(Modifier.fillMaxSize().testTag(if (isRight) "browser-pane-right-${tab.id}" else "browser-pane-left-${tab.id}")) {
            BrowserPane(tab, engine, state, focused = right == null || rightFocused == isRight,
                split = right != null, showFind = showFind, onCloseFind = { onFind(false) }, onFind = { onFind(true) },
                onFocus = { onFocusRight(isRight); vm.selectTab(tab.id) }, onOmnibox = { onOmnibox(tab) }, onOpen = onOpenUrl,
                onAddressBarBounds = { onAddressBarBounds(tab.id, it) },
                onNewTabSearch = { onNewTabSearch(tab, it) },
                onDropUrl = { url, bounds -> onDropUrl(tab, url, bounds) },
                phoneShortcutActions = phoneShortcutActions,
                onClosePrivateBrowsing = onClosePrivateBrowsing,
                historyBackPreview = historyBackPreview,
                onCustomizeNewTab = { customizingNewTab = true },
                onResumeTab = { id -> onFocusRight(false); vm.selectTab(id) },
                onTranslationOptions = { onTranslationOptions(tab, engine) },
                onSplit = onSplit, onCloseSplit = onCloseSplit, onSwap = onSwap, compactWindow = compactWindow,
                onNewTab = onNewTab, onNewTabUrl = onNewTabUrl, onTabs = onTabs,
                pageMenuState = pageMenuState,
                onHistory = onHistory, onSettings = onSettings,
                onSiteDarkModeChange = vm::setSiteDarkMode,
                onAdBlockingChange = { host, enabled -> vm.setSiteContentBlocking(host, enabled) { prefs ->
                    engine.configureContentBlocking(prefs.adBlockingEnabled, prefs.adBlockExcludedHosts)
                    if (com.takeruf.nagi.browser.engine.SiteDisplayModeStore.siteHost(engine.state.value.url) == host) {
                        sessions.pool.setVisitBlockingPaused(engine.state.value.url, false)
                        engine.reload()
                    }
                } },
                onVisitBlockingChange = { paused -> sessions.pool.setVisitBlockingPaused(engine.state.value.url, paused) },
                onCloseTab = {
                    val remaining = if (isRight) left else right
                    if (remaining != null) vm.closeSplitTab(tab.id, remaining.id, onCloseSplit)
                })
        }
    }
    val keyboardInsets = when {
        !resizeForIme -> Modifier.consumeWindowInsets(WindowInsets.ime)
        compactWindow -> Modifier // BrowserPane applies the inset above the fixed bottom toolbar.
        else -> Modifier.imePadding()
    }
    Box(Modifier.fillMaxSize().then(keyboardInsets)) {
        if (right == null) Pane(false)
        else SplitLayout(splitRatio, onSplitRatio, left = { Pane(false) }, right = { Pane(true) })
    }
}
