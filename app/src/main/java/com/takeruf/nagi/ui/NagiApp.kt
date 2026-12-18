package com.takeruf.nagi.ui

import com.takeruf.nagi.ui.theme.NagiShapes
import com.takeruf.nagi.R
import com.takeruf.nagi.ui.components.NagiDialog
import com.takeruf.nagi.ui.components.NagiDismissButton
import com.takeruf.nagi.browser.search.BrowserLaunchRequest
import com.takeruf.nagi.ui.localization.rememberNagiStrings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.takeruf.nagi.*
import com.takeruf.nagi.browser.engine.*
import com.takeruf.nagi.browser.search.*
import com.takeruf.nagi.browser.tabs.BrowserSessionController
import com.takeruf.nagi.domain.model.*
import com.takeruf.nagi.ui.browser.*
import com.takeruf.nagi.ui.commandbar.CommandBar
import com.takeruf.nagi.ui.library.LibraryScreen
import com.takeruf.nagi.ui.settings.SettingsScreen
import com.takeruf.nagi.ui.sidebar.*
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.RectangleShape
import com.takeruf.nagi.ui.theme.NagiTheme
import com.takeruf.nagi.ui.components.LocalNagiUiDimensions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

@Composable
fun NagiApp(activity: MainActivity, host: NativeBrowserHost, container: AppContainer, incomingRequests: Flow<BrowserLaunchRequest>) {
    BoxWithConstraints(Modifier.fillMaxSize().then(if (container.isPrivate) Modifier.testTag("private-browser") else Modifier)) {
        NagiAppContent(activity, host, container, incomingRequests, maxWidth.value)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NagiAppContent(activity: MainActivity, host: NativeBrowserHost, container: AppContainer,
    incomingRequests: Flow<BrowserLaunchRequest>, windowWidthDp: Float) {
    val strings = rememberNagiStrings()
    val closePrivateBrowsing: (() -> Unit)? = if (container.isPrivate)
        ({ (activity as PrivateActivity).closePrivateBrowsing() }) else null
    val vm: BrowserViewModel = viewModel(factory = BrowserViewModel.Factory(container))
    val state by vm.state.collectAsStateWithLifecycle()
    val pageMenuState = remember { BrowserPageMenuState() }
    val systemPip by host.video.systemPip.collectAsState()
    var savedSidebarAdaptation by rememberSaveable(stateSaver = AdaptiveSidebarState.Saver) {
        mutableStateOf(AdaptiveSidebarState())
    }
    // A video PiP window is not a change to the browser's phone/tablet layout.
    val sidebarAdaptation = if (systemPip) savedSidebarAdaptation else savedSidebarAdaptation.forWidth(windowWidthDp)
    SideEffect { savedSidebarAdaptation = sidebarAdaptation }
    val sidebarCollapsed = sidebarAdaptation.isCollapsed(state.settings.sidebarCollapsed)
    fun setSidebarCollapsed(collapsed: Boolean) {
        if (sidebarAdaptation.compact) {
            savedSidebarAdaptation = sidebarAdaptation.copy(compactCollapsed = collapsed)
        } else vm.updateSettings { it.copy(sidebarCollapsed = collapsed) }
    }
    val siteDarkTheme = state.settings.theme == com.takeruf.nagi.domain.model.ThemeMode.DARK ||
        state.settings.theme == com.takeruf.nagi.domain.model.ThemeMode.SYSTEM && androidx.compose.foundation.isSystemInDarkTheme()
    val currentStrings by rememberUpdatedState(strings)
    val currentSettings by rememberUpdatedState(state.settings)
    // A landscape phone can have a wide browser UI and still request phone sites.
    // Keep the preceding default while the system video PiP window is active.
    var savedDesktopDefault by rememberSaveable { mutableStateOf(false) }
    val smallestWidthDp = LocalConfiguration.current.smallestScreenWidthDp
    val desktopDefault = if (systemPip) savedDesktopDefault else
        !sidebarAdaptation.compact && smallestWidthDp >= 600 && state.settings.desktopDefault
    SideEffect { savedDesktopDefault = desktopDefault }
    val currentDesktopDefault by rememberUpdatedState(desktopDefault)
    SideEffect {
        host.blockExternalApps = { currentSettings.blockExternalApps }
        host.allowedExternalApps = { currentSettings.allowedExternalApps }
    }
    val sessions = remember(host) { BrowserSessionController(container) { tabId, desktop ->
        WebViewBrowserEngine(activity, host, host, { currentSettings.openLinksInNewTab }, desktop,
            nativePageDrag = { currentSettings.nativePageDrag }, siteDisplayModes = container.siteDisplayModes,
            defaultDesktopMode = { currentDesktopDefault }, tabId = tabId,
            adBlocker = container.adBlocker, privateProfileName = container.privateProfileName,
            alwaysTranslateRules = { currentSettings.alwaysTranslateLanguages },
            rememberAlwaysTranslate = { source, target -> container.scope.launch {
                container.settings.update { it.copy(alwaysTranslateLanguages = it.alwaysTranslateLanguages + (source to target)) }
            } })
    } }
    val blockedExternalApp by host.blockedExternalApps.collectAsStateWithLifecycle()
    val downloadConfirmations by host.downloadConfirmations.collectAsStateWithLifecycle()
    val sitePermissionPrompt by host.sitePermissionPrompts.collectAsStateWithLifecycle()
    val pageLeavePrompts by host.pageLeavePrompts.collectAsStateWithLifecycle()
    val scriptDialogPrompts by host.scriptDialogPrompts.collectAsStateWithLifecycle()
    val browserActionPrompt by host.browserActionPrompts.collectAsStateWithLifecycle()
    val pages by sessions.pages.collectAsStateWithLifecycle()
    val video by host.video.presentation.collectAsState()
    val fullscreen = video?.takeUnless { it.popup }?.view
    SideEffect {
        host.video.autoPipEnabled = state.settings.autoVideoPip
        host.video.popupEnabled = state.settings.videoPopups
        sessions.pool.setDarkTheme(siteDarkTheme)
        sessions.pool.configurePageDarkening(state.settings.adaptiveDarkMode, state.settings.darkModeExcludedHosts)
        sessions.pool.configureContentBlocking(state.settings.adBlockingEnabled, state.settings.adBlockExcludedHosts)
    }
    DisposableEffect(sessions) {
        activity.disposeSessions = sessions::dispose
        onDispose { sessions.dispose(); activity.disposeSessions = null }
    }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "browser"
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val updateState by container.updates.state.collectAsStateWithLifecycle()
    var updateDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(container.updates) { if (!container.isPrivate && com.takeruf.nagi.BuildConfig.APK_UPDATES_ENABLED && container.updates.state.value.status == com.takeruf.nagi.updates.UpdateStatus.IDLE) container.updates.check() }
    var omniboxOpen by rememberSaveable { mutableStateOf(false) }
    var omniboxInitial by rememberSaveable { mutableStateOf("") }
    var omniboxSelectInitial by rememberSaveable { mutableStateOf(true) }
    var omniboxTabId by rememberSaveable { mutableStateOf<String?>(null) }
    var omniboxPageActions by rememberSaveable { mutableStateOf(false) }
    var omniboxEntryBounds by remember { mutableStateOf<Rect?>(null) }
    var omniboxAnimateEntrance by remember { mutableStateOf(false) }
    val addressBarBounds = remember { mutableStateMapOf<String, Rect>() }
    LaunchedEffect(state.visibleTabs.map { it.id }) {
        addressBarBounds.keys.retainAll(state.visibleTabs.map { it.id }.toSet())
    }
    var pendingNewTabId by remember { mutableStateOf<String?>(null) }
    var translationRequest by remember { mutableStateOf<PageTranslationRequest?>(null) }
    val savedPair = state.visibleTabs.firstOrNull { tab ->
        tab.splitRightTabId != null && state.visibleTabs.any { it.id == tab.splitRightTabId } &&
            state.activeTab?.id in listOf(tab.id, tab.splitRightTabId)
    }
    val leftTabId = savedPair?.id
    val rightTabId = savedPair?.splitRightTabId
    var previousSpaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var rightFocused by rememberSaveable { mutableStateOf(false) }
    val sidebarDrag = remember { SidebarDragState() }
    LaunchedEffect(sidebarAdaptation.compact, sidebarCollapsed) { sidebarDrag.cancel() }
    var splitRatio by rememberSaveable { mutableFloatStateOf(0.5f) }
    var showFind by rememberSaveable { mutableStateOf(false) }
    // A split belongs to its two tabs, independently of the selected standalone tab.
    val splitLeft = state.visibleTabs.firstOrNull { it.id == leftTabId }
    val splitRight = state.visibleTabs.firstOrNull { it.id == rightTabId && it.id != leftTabId }
    val splitVisible = !sidebarAdaptation.compact && splitLeft != null && splitRight != null &&
        (state.activeTab?.id == leftTabId || state.activeTab?.id == rightTabId)
    val left = if (splitVisible) splitLeft else state.activeTab
    val right = splitRight.takeIf { splitVisible }
    fun currentPaneTab() = if (rightFocused && right != null) right else left
    val focusedTab = currentPaneTab()
    val focusedEngine = focusedTab?.let { sessions.pool.peek(it.id) }
    val openVideoTabIds = state.workspace.tabs.filter { it.closedAt == null && it.archivedAt == null }.map { it.id }.toSet()
    SideEffect {
        host.video.setTabContext(openVideoTabIds, if (route == "browser") setOfNotNull(left?.id, right?.id) else emptySet())
    }
    LaunchedEffect(translationRequest, route, left?.id, right?.id, pages[translationRequest?.tabId]?.url, blockedExternalApp) {
        translationRequest?.let { request ->
            if (route != "browser" || request.tabId !in setOfNotNull(left?.id, right?.id) ||
                sessions.pool.peek(request.tabId) !== request.engine || request.engine.state.value.url != request.url ||
                blockedExternalApp != null) translationRequest = null
        }
    }
    SideEffect {
        // Keep the saved partner live while compact mode temporarily displays one member.
        val protectedIds = setOfNotNull(left?.id, right?.id, splitLeft?.id, splitRight?.id, host.video.presentation.value?.tabId)
        container.tabs.protectFromArchive(protectedIds)
        sessions.pool.protect(protectedIds)
    }
    DisposableEffect(container) { onDispose { container.tabs.protectFromArchive(emptySet()) } }
    fun navigate(destination: String) {
        if (sidebarAdaptation.compact) setSidebarCollapsed(true)
        if (destination == "browser") nav.popBackStack("browser", inclusive = false)
        else nav.navigate(destination) { launchSingleTop = true; popUpTo("browser") }
    }
    fun openOmnibox(preselectUrl: Boolean = true, tab: BrowserTab? = focusedTab,
        entryBounds: Rect? = null, animate: Boolean = true, pageActions: Boolean = false,
        droppedUrl: String? = null) {
        if (sidebarAdaptation.compact) setSidebarCollapsed(true)
        omniboxTabId = tab?.id
        omniboxEntryBounds = entryBounds
        omniboxAnimateEntrance = animate
        omniboxSelectInitial = droppedUrl == null
        omniboxInitial = droppedUrl ?: if (preselectUrl) (tab?.let { sessions.pool.peek(it.id)?.state?.value?.url } ?: tab?.url)
            ?.takeUnless { it == "about:blank" }.orEmpty() else ""
        omniboxPageActions = pageActions && preselectUrl &&
            (omniboxInitial.startsWith("https://", true) || omniboxInitial.startsWith("http://", true)) &&
            InputResolver.normalizeUrl(omniboxInitial) != null
        omniboxOpen = true
    }
    fun newTab() {
        if (sidebarAdaptation.compact) setSidebarCollapsed(true)
        scope.launch { pendingNewTabId = vm.createTab() }
    }
    fun openLinkInNewTab(url: String) {
        omniboxOpen = false
        rightFocused = false
        vm.newTab(url)
        navigate("browser")
    }
    // Wait for the selected tab to reach the UI before accepting search input.
    LaunchedEffect(pendingNewTabId, state.activeTab?.id) {
        if (pendingNewTabId != null && state.activeTab?.id == pendingNewTabId) {
            pendingNewTabId = null
            rightFocused = false
            navigate("browser")
            openOmnibox(false)
        }
    }
    fun openUrl(url: String) {
        navigate("browser")
        val tab = focusedTab
        if (tab != null) sessions.navigate(tab, url, desktopDefault) else vm.newTab(url)
    }
    val phoneShortcutActions = PhoneShortcutActions(
        openFavorite = { url -> omniboxOpen = false; rightFocused = false; vm.newTab(url); navigate("browser") },
        editFavorite = vm::editFavorite, removeFavorite = vm::removeBookmark,
        reorderFavorite = vm::reorderFavorite, unpinTab = vm::togglePin,
        closeTab = vm::closeTab, favoriteTab = { vm.favoriteTab(it) },
        addFavorite = vm::addFavorite, saveTabFavorite = vm::saveTabFavorite, pinTab = vm::pinTab,
        availableTabs = state.workspace.tabs.filter { it.spaceId == state.currentSpace?.id && it.closedAt == null && it.archivedAt == null })
    fun dropFavoriteIntoPane(favoriteId: String, destination: SidebarDestination) {
        if (sidebarAdaptation.compact) return
        val toRight = destination.section == SidebarSection.SPLIT_RIGHT
        val paneId = (if (toRight) right ?: left else left)?.id ?: return
        val targetId = destination.id ?: paneId
        if (targetId != paneId) return
        scope.launch {
            val result = vm.prepareFavoritePaneDrop(favoriteId, targetId,
                splitToRight = if (destination.openInPane) null else toRight) ?: return@launch
            if (currentSettings.selectedSpaceId != result.tab.spaceId) return@launch
            if (destination.openInPane) sessions.navigate(result.tab, result.url, desktopDefault)
            else sessions.acquire(result.tab, desktopDefault)
            rightFocused = if (destination.openInPane) result.tab.id == right?.id else toRight
            navigate("browser")
        }
    }
    val canCloseTabOnBack = focusedTab != null && !focusedTab.isPinned && state.visibleTabs.size > 1
    fun goHome(engine: BrowserEngine?) {
        showFind = false
        engine?.loadUrl("about:blank")
    }
    fun back() {
        if (pages[focusedTab?.id]?.readerArticle != null) focusedEngine?.toggleReader()
        else if (focusedEngine?.canGoBack() == true) focusedEngine.goBack()
        else if (canCloseTabOnBack) focusedTab?.let { tab ->
            vm.closeTabOnBack(tab.id)
            rightFocused = false
            showFind = false
        }
    }
    fun split() {
        if (sidebarAdaptation.compact) return
        val leftId = state.activeTab?.id ?: return
        val candidate = state.visibleTabs.firstOrNull { tab ->
            tab.id != leftId && tab.splitRightTabId == null && state.visibleTabs.none { it.splitRightTabId == tab.id }
        }
        if (candidate != null) vm.pairTabs(leftId, candidate.id)
        else scope.launch { vm.createTab(select = false)?.let { vm.pairTabs(leftId, it) } }
        rightFocused = false; navigate("browser")
    }
    fun closeSplit() { if (!sidebarAdaptation.compact) { leftTabId?.let(vm::detachSplit); rightFocused = false } }
    fun command(value: BrowserCommand) { when (value) {
        BrowserCommand.NEW_TAB -> newTab()
        BrowserCommand.SPLIT -> split()
        BrowserCommand.CLOSE_SPLIT -> closeSplit()
        BrowserCommand.RESTORE_TAB -> vm.restoreClosed()
        BrowserCommand.TOGGLE_SIDEBAR -> setSidebarCollapsed(!sidebarCollapsed)
        BrowserCommand.FIND -> { showFind = true; navigate("browser") }
        BrowserCommand.SETTINGS -> navigate("settings")
        BrowserCommand.HISTORY -> navigate("history")
        BrowserCommand.DESKTOP -> focusedEngine?.let { it.setDesktopMode(!it.state.value.desktopMode) }
    } }
    val shortcutHandler by rememberUpdatedState<(Shortcut) -> Boolean>({ shortcut ->
        // A pane tap can precede the next composition. Resolve its engine at key dispatch.
        val pageEngine = currentPaneTab()?.let { sessions.pool.peek(it.id) }
        val escapeHandled = fullscreen != null || omniboxOpen || showFind || (sidebarAdaptation.compact && !sidebarCollapsed)
        val pageShortcutAllowed = state.ready && route == "browser" && !omniboxOpen && !showFind && fullscreen == null &&
            blockedExternalApp == null && translationRequest == null &&
            (!sidebarAdaptation.compact || sidebarCollapsed) && pageEngine?.state?.value?.readerArticle == null
        val requiresPage = when (shortcut) {
            Shortcut.HOME, Shortcut.ZOOM_IN, Shortcut.ZOOM_OUT, Shortcut.RESET_ZOOM -> true
            else -> false
        }
        val navigationShortcut = when (shortcut) {
            Shortcut.HISTORY, Shortcut.SETTINGS, Shortcut.PRIVATE_BROWSING -> true
            else -> false
        }
        val pageHistoryShortcut = shortcut == Shortcut.HISTORY_BACK || shortcut == Shortcut.HISTORY_FORWARD
        if ((requiresPage && (!pageShortcutAllowed || pageEngine == null)) ||
            (pageHistoryShortcut && !pageShortcutAllowed) || (navigationShortcut && !state.ready)) false else {
            when (shortcut) {
                Shortcut.OMNIBOX -> openOmnibox(animate = false)
                Shortcut.NEW_TAB -> command(BrowserCommand.NEW_TAB)
                Shortcut.CLOSE_TAB -> focusedTab?.let { if (right != null && rightFocused) rightFocused = false; vm.closeTab(it.id) }
                Shortcut.RESTORE_TAB -> command(BrowserCommand.RESTORE_TAB)
                Shortcut.NEXT_TAB -> { rightFocused = vm.cycleTab(true) == rightTabId }
                Shortcut.PREVIOUS_TAB -> { rightFocused = vm.cycleTab(false) == rightTabId }
                Shortcut.TAB_1, Shortcut.TAB_2, Shortcut.TAB_3, Shortcut.TAB_4,
                Shortcut.TAB_5, Shortcut.TAB_6, Shortcut.TAB_7, Shortcut.TAB_8, Shortcut.TAB_9 -> {
                    if (vm.selectNumberedTab(requireNotNull(shortcut.tabNumber))) {
                        rightFocused = (state.numberedTabTarget(requireNotNull(shortcut.tabNumber)) as? NumberedTabTarget.Tab)?.id == rightTabId && rightTabId != null
                        omniboxOpen = false
                        showFind = false
                        fullscreen?.let { host.hideFullscreen() }
                        navigate("browser")
                    }
                }
                Shortcut.RELOAD -> pageEngine?.reload()
                Shortcut.HOME -> goHome(pageEngine)
                Shortcut.BACK -> back()
                Shortcut.FORWARD -> pageEngine?.goForward()
                Shortcut.HISTORY_BACK -> pageEngine?.goBack()
                Shortcut.HISTORY_FORWARD -> pageEngine?.goForward()
                Shortcut.FIND -> { showFind = true; navigate("browser") }
                Shortcut.ZOOM_IN -> pageEngine?.zoomIn()
                Shortcut.ZOOM_OUT -> pageEngine?.zoomOut()
                Shortcut.RESET_ZOOM -> pageEngine?.resetZoom()
                Shortcut.HISTORY -> { omniboxOpen = false; showFind = false; command(BrowserCommand.HISTORY) }
                Shortcut.SETTINGS -> { omniboxOpen = false; showFind = false; command(BrowserCommand.SETTINGS) }
                Shortcut.PRIVATE_BROWSING -> activity.openPrivateBrowsing()
                Shortcut.ESCAPE -> when {
                    fullscreen != null -> host.hideFullscreen()
                    omniboxOpen -> omniboxOpen = false
                    showFind -> showFind = false
                    sidebarAdaptation.compact && !sidebarCollapsed -> setSidebarCollapsed(true)
                    else -> Unit
                }
            }
            shortcut != Shortcut.ESCAPE || escapeHandled
        }
    })
    DisposableEffect(activity) {
        activity.shortcutHandler = { shortcutHandler(it) }
        onDispose { activity.shortcutHandler = null }
    }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(currentStrings.translate(it)) } }
    LaunchedEffect(incomingRequests) { incomingRequests.collect { request ->
        vm.state.first { it.ready }
        when (request) {
            is BrowserLaunchRequest.Navigate -> openLinkInNewTab(request.url)
            is BrowserLaunchRequest.WebSearch -> {
                vm.newSearchTab(request.query)
                navigate("browser")
            }
        }
    } }
    LaunchedEffect(state.currentSpace?.id) {
        state.currentSpace?.id?.let { id ->
            if (previousSpaceId != null && previousSpaceId != id) { rightFocused = false }
            previousSpaceId = id
        }
    }
    LaunchedEffect(state.activeTab?.id, rightTabId, sidebarAdaptation.compact) { rightFocused = rightTabId != null && state.activeTab?.id == rightTabId }
    LaunchedEffect(state.workspace.tabs) {
        val retained = state.workspace.tabs.filter { it.closedAt == null && it.archivedAt == null }.map { it.id }.toSet()
        video?.tabId?.takeUnless { it in retained }?.let { host.video.close(it, pause = true) }
        sessions.pool.retainTabIds(retained, state.workspace.tabs.filter { it.id in retained }.associate { it.id to it.url })
        if (rightTabId != null && splitRight == null) rightFocused = false
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val visibleIds by rememberUpdatedState(
        (if (route == "browser") setOfNotNull(left?.id, right?.id) else emptySet()) + setOfNotNull(video?.tabId))
    SideEffect {
        sessions.pool.setVisible(if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || systemPip)
            visibleIds + setOfNotNull(host.video.presentation.value?.tabId) else emptySet())
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> when (event) {
            Lifecycle.Event.ON_STOP -> sessions.pool.setVisible(emptySet())
            Lifecycle.Event.ON_START -> { sessions.pool.setVisible(visibleIds); if (!container.isPrivate) container.scope.launch { container.regionalSearch.refresh() } }
            else -> Unit
        } }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = fullscreen != null) { host.hideFullscreen() }
    val historyBackPreview = remember { HistoryBackPreviewState() }
    val latestFocusedEngine by rememberUpdatedState(focusedEngine)
    val latestRoute by rememberUpdatedState(route)
    LaunchedEffect(focusedEngine, route) { historyBackPreview.reset() }
    PredictiveBackHandler(enabled = fullscreen == null && route == "browser" && (pages[focusedTab?.id]?.readerArticle != null || pages[focusedTab?.id]?.canGoBack == true || canCloseTabOnBack)) { events ->
        val target = focusedEngine
        // Keep the action selected at gesture start. A history gesture must never
        // fall through to closing a tab if history/focus changes while settling.
        val exitReader = target?.state?.value?.readerArticle != null
        val traverseHistory = target?.canGoBack() == true
        val closeOnBackId = focusedTab?.id?.takeIf { canCloseTabOnBack }
        val closeDestination = if (!exitReader && !traverseHistory && closeOnBackId != null)
            focusedTab?.let { TabCloseDestination.next(it, state.visibleTabs) } else null
        val closePreview = closeDestination?.let { destination ->
            (sessions.pool.peek(destination.id) as? AndroidEngineSurface)?.currentPagePreview()
                ?: HistoryPagePreview(destination.url, null)
        }
        val owner = historyBackPreview.begin()
        try {
            events.collect { event ->
                if (target != null && target === latestFocusedEngine && latestRoute == "browser") {
                    if (closePreview != null) historyBackPreview.updateClosingTab(owner, target, closePreview, event)
                    else historyBackPreview.update(owner, target, event)
                }
            }
            if (target === latestFocusedEngine && latestRoute == "browser") historyBackPreview.complete(owner) {
                if (target === latestFocusedEngine && latestRoute == "browser") {
                    if (exitReader) target?.toggleReader()
                    else if (traverseHistory) target?.goBack()
                    else closeOnBackId?.let {
                        if (closeDestination != null) vm.closePreviewedTab(it, closeDestination.id)
                        else vm.closeTabOnBack(it)
                        rightFocused = false; showFind = false
                    }
                }
            }
            else historyBackPreview.reset()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { historyBackPreview.cancel(owner) }
            throw cancelled
        }
    }
    NagiTheme(state.settings.theme, com.takeruf.nagi.ui.theme.themeSeedColor(state.currentSpace?.color, state.settings.themeColor),
        compactUiMode = state.settings.compactUiMode, privateBrowsing = container.isPrivate) {
        val uiDimensions = LocalNagiUiDimensions.current
        val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val displayRotation = rememberDisplayRotation()
        // The browser shell stays behind the keyboard. A page editor resizes only
        // BrowserScreen; the Command Bar handles IME insets in its own Dialog window.
        val safeInsets = if (route == "browser" || omniboxOpen)
            WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .union(WindowInsets.navigationBarsIgnoringVisibility)
        else WindowInsets.safeDrawing
        val contentInsets = cameraContentInsets(state.settings, landscape, displayRotation,
            safeInsets, WindowInsets.systemBars, WindowInsets.ime)
        val compactNavigation = sidebarAdaptation.compact && route == "browser"
        val settingsOpen = route == "settings"
        val windowColor = if (settingsOpen) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.background
        val navigationInsets = WindowInsets.navigationBars
        val navigationDensity = LocalDensity.current
        val navigationColor = MaterialTheme.colorScheme.surfaceContainerLow
        val matchNavigationContrast = compactNavigation && fullscreen == null && !systemPip
        DisposableEffect(activity.window, matchNavigationContrast) {
            if (android.os.Build.VERSION.SDK_INT >= 29 && matchNavigationContrast) {
                val previous = activity.window.isNavigationBarContrastEnforced
                activity.window.isNavigationBarContrastEnforced = false
                onDispose { activity.window.isNavigationBarContrastEnforced = previous }
            } else if (matchNavigationContrast) {
                @Suppress("DEPRECATION")
                val previous = activity.window.navigationBarColor
                onDispose {
                    @Suppress("DEPRECATION")
                    activity.window.navigationBarColor = previous
                }
            } else onDispose {}
        }
        SideEffect {
            if (android.os.Build.VERSION.SDK_INT < 29 && matchNavigationContrast) {
                @Suppress("DEPRECATION")
                activity.window.navigationBarColor = navigationColor.toArgb()
            }
        }
        Surface(color = windowColor,
            contentColor = MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxSize()) {
            if (systemPip) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black))
            else if (!state.ready) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (state.startupError != null) Text(strings(R.string.ui_workspace_could_not_be_opened_1_s, strings.translate(state.startupError.orEmpty()))) else CircularProgressIndicator()
            } else Box(Modifier.fillMaxSize().drawBehind {
                // Paint behind the system navigation area before consuming the safe insets.
                // Reading its size during drawing also follows live inset/IME changes.
                if (compactNavigation) {
                    val height = navigationInsets.getBottom(navigationDensity).toFloat().coerceIn(0f, size.height)
                    drawRect(navigationColor, topLeft = Offset(0f, size.height - height), size = Size(size.width, height))
                }
            }.windowInsetsPadding(contentInsets)) {
                val density = LocalDensity.current
                var resizingWidth by remember { mutableStateOf<Float?>(null) }
                var resizingCollapsed by remember { mutableStateOf<Boolean?>(null) }
                val previewCollapsed = resizingCollapsed ?: sidebarCollapsed
                val previewState = state.copy(settings = state.settings.copy(sidebarCollapsed = previewCollapsed))
                val width = if (previewCollapsed) LocalNagiUiDimensions.current.collapsedSidebarWidth
                    else (resizingWidth ?: state.settings.sidebarWidth).dp
                @Composable
                fun SidebarContent(sidebarState: BrowserUiState) {
                    Sidebar(sidebarState, vm, pages.filterValues { it.isLoading }.keys,
                        onClosePrivateBrowsing = closePrivateBrowsing,
                        suspendedIds = pages.filterValues { it.isSuspended }.keys,
                        pageUrl = pages[focusedTab?.id]?.url ?: focusedTab?.url.orEmpty(),
                        pageTitle = pages[focusedTab?.id]?.title ?: focusedTab?.title.orEmpty(),
                        onNavigate = ::navigate, onNewTab = ::newTab, onOmnibox = { openOmnibox(false) },
                        onOpenUrl = { vm.newTab(it); rightFocused = false; navigate("browser") }, onSplitTab = { id ->
                            if (id == state.activeTab?.id) split() else { state.activeTab?.id?.let { vm.pairTabs(it, id) }; rightFocused = true; navigate("browser") }
                        }, splitLeftTabId = splitLeft?.id, splitRightTabId = splitRight?.id, splitRightFocused = rightFocused,
                        onDetachSplit = { id ->
                            vm.detachSplit(id)
                            rightFocused = false
                            vm.selectTab(id)
                            navigate("browser")
                        }, onFocusSplit = { rightFocused = it; (if (it) splitRight else splitLeft)?.let { tab -> vm.selectTab(tab.id) } }, drag = sidebarDrag, onSplitDrop = { id, toRight ->
                            val targetId = sidebarDrag.destination?.id
                            val targetLeft = state.visibleTabs.firstOrNull { it.id == targetId && it.splitRightTabId != null || it.splitRightTabId == targetId && targetId != null }
                            val dropLeft = targetLeft ?: left
                            val dropRight = targetLeft?.splitRightTabId?.let { rightId -> state.visibleTabs.firstOrNull { it.id == rightId } } ?: right
                            val leftId = dropLeft?.id
                            if (leftId != null && state.visibleTabs.any { it.id == id }) {
                                val pairLeft = if (toRight) leftId.takeUnless { it == id } ?: dropRight?.id else id
                                val pairRight = if (toRight) id else dropRight?.id?.takeUnless { it == id } ?: leftId
                                if (pairLeft != null && pairLeft != pairRight) vm.pairTabs(pairLeft, pairRight)
                                rightFocused = toRight
                                vm.selectTab(id)
                                navigate("browser")
                            }
                        }, onFavoritePaneDrop = ::dropFavoriteIntoPane, onSplitPair = { targetId, draggedId ->
                            if (targetId != draggedId && state.visibleTabs.any { it.id == targetId } &&
                                state.visibleTabs.any { it.id == draggedId }) {
                                vm.pairTabs(targetId, draggedId)
                                rightFocused = true
                                vm.selectTab(draggedId)
                                navigate("browser")
                            }
                        }, onToggleSidebar = { setSidebarCollapsed(!sidebarCollapsed) }, overlay = sidebarAdaptation.compact,
                        backgroundExtension = if (cameraIsOnLeft(state.settings, landscape, displayRotation) && !sidebarAdaptation.compact)
                            with(density) { contentInsets.getLeft(this, androidx.compose.ui.platform.LocalLayoutDirection.current).toDp() }
                        else 0.dp)
                }
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        if (!sidebarAdaptation.compact && route != "settings") {
                            Box(Modifier.width(width).fillMaxHeight().padding(vertical = 8.dp).testTag("sidebar")) {
                                SidebarContent(previewState)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        val flatBrowser = sidebarAdaptation.compact && route == "browser"
                        Surface(shape = if (flatBrowser) RectangleShape else NagiShapes.Rounded, modifier = Modifier.weight(1f).fillMaxHeight()
                            .padding(if (sidebarAdaptation.compact) PaddingValues(0.dp) else PaddingValues(top = 8.dp, end = 8.dp, bottom = 8.dp)),
                            color = if (settingsOpen) windowColor else MaterialTheme.colorScheme.surface,
                            shadowElevation = if (flatBrowser || settingsOpen) 0.dp else 1.dp) {
                            Box(Modifier.fillMaxSize()) {
                                NavHost(navController = nav, startDestination = "browser") {
                                    composable("browser") { BrowserScreen(state, vm, sessions, right?.id, rightFocused,
                                        onFocusRight = { rightFocused = it }, splitRatio, onSplitRatio = { splitRatio = it },
                                        showFind, onFind = { showFind = it }, onOmnibox = { openOmnibox(tab = it, pageActions = true) }, onOpenUrl = ::openUrl,
                                        onSplit = ::split, onCloseSplit = ::closeSplit,
                                        onSwap = { right?.let { other -> left?.let { vm.pairTabs(other.id, it.id); vm.selectTab(other.id) } } },
                                        leftTabId = left?.id, compactWindow = sidebarAdaptation.compact, desktopDefault = desktopDefault,
                                        resizeForIme = !omniboxOpen,
                                        historyBackPreview = historyBackPreview,
                                        onAddressBarBounds = { id, bounds -> addressBarBounds[id] = bounds },
                                        onNewTabSearch = { tab, bounds -> openOmnibox(tab = tab, entryBounds = bounds) },
                                        onDropUrl = { tab, url, bounds ->
                                            openOmnibox(tab = tab, entryBounds = bounds, animate = false, droppedUrl = url)
                                        },
                                        onNewTab = ::newTab, onTabs = { setSidebarCollapsed(false) },
                                        onNewTabUrl = ::openLinkInNewTab,
                                        pageMenuState = pageMenuState,
                                        phoneShortcutActions = phoneShortcutActions,
                                        onClosePrivateBrowsing = closePrivateBrowsing,
                                        onHistory = { navigate("history") }, onSettings = { navigate("settings") },
                                        onTranslationOptions = { tab, engine ->
                                            translationRequest = PageTranslationRequest(tab.id, engine, engine.state.value.url)
                                        }) }
                                    composable("settings") { SettingsScreen(state, vm, displayRotation = displayRotation,
                                        onSuspendTabs = sessions::suspendBackground,
                                        onClearSiteData = { scope.launch {
                                            sessions.reset()
                                            if (container.isPrivate) com.takeruf.nagi.browser.privacy.PrivateProfiles.clearAwait(container.privateProfileName!!)
                                            else BrowserDataCleaner.clear(activity)
                                            sessions.reset()
                                            snackbar.showSnackbar(strings(R.string.ui_site_data_cleared))
                                        } },
                                        updateSection = { if (!container.isPrivate) com.takeruf.nagi.updates.AppUpdateSection(container.updates, activity.updateInstaller::install, showVersion = false) }) { navigate("browser") } }
                                    composable("history") { LibraryScreen(state, vm, { navigate("browser") }, { vm.newTab(it); navigate("browser") }) }
                                }
                                if (!sidebarAdaptation.compact && route == "browser" && state.activeTab != null) {
                                    BoxWithConstraints(Modifier.fillMaxSize()) {
                                        val availableWidth = (maxWidth - 24.dp).coerceAtLeast(1.dp)
                                        val minimumRatio = maxOf(0.25f, (180.dp / availableWidth).coerceAtMost(0.5f))
                                        val ratio = splitRatio.coerceIn(minimumRatio, 1f - minimumRatio)
                                        Row(Modifier.fillMaxSize()) {
                                            val favoriteDrag = sidebarDrag.item?.favorite == true
                                            val openInPane = favoriteDrag && right != null
                                            val areas = listOf(SidebarSection.SPLIT_LEFT to if (right == null) 1f else ratio,
                                                SidebarSection.SPLIT_RIGHT to if (right == null) 1f else 1f - ratio)
                                            areas.forEach { (side, weight) ->
                                                // A tab cannot be split with itself: when the dragged tab is already the one
                                                // shown in this pane (or the only page), offer no drop target there.
                                                val paneTab = if (right == null || side == SidebarSection.SPLIT_LEFT) left else right
                                                val draggedTab = sidebarDrag.item?.takeIf { !it.favorite && it.pairRight == null }?.id
                                                val selfDrop = draggedTab != null && draggedTab == paneTab?.id
                                                val destination = SidebarDestination(side, if (favoriteDrag) paneTab?.id else null,
                                                    openInPane = openInPane)
                                                val highlighted = !selfDrop && sidebarDrag.item?.pairRight == null &&
                                                    sidebarDrag.destination?.let { it.section == side && it.id == destination.id &&
                                                        it.openInPane == openInPane } == true
                                                if (right != null && side == SidebarSection.SPLIT_RIGHT) Spacer(Modifier.width(24.dp))
                                                val targetTag = if (side == SidebarSection.SPLIT_LEFT) "split-drop-left" else "split-drop-right"
                                                Box(Modifier.weight(weight).fillMaxHeight().testTag(targetTag)
                                                    .then(if (selfDrop) Modifier else Modifier.sidebarTarget(sidebarDrag,
                                                        side.name, destination))) {
                                                    if (highlighted) Box(Modifier.fillMaxSize().padding(12.dp)
                                                        .clip(NagiShapes.Rounded)
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                                        .border(2.dp, MaterialTheme.colorScheme.primary, NagiShapes.Rounded))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (sidebarAdaptation.compact && route == "browser" && !state.settings.bottomSearchBar && !WindowInsets.isImeVisible) {
                        val focusedPage = pages[focusedTab?.id]
                        CompactBrowserBar(state.visibleTabs.size,
                            canGoBack = focusedPage?.readerArticle != null || focusedPage?.canGoBack == true || canCloseTabOnBack,
                            onBack = ::back, onNewTab = ::newTab,
                            onNewTabUrl = ::openLinkInNewTab,
                            onHome = { goHome(focusedEngine) },
                            onSearch = if (state.settings.bottomSearchBar) null else { { openOmnibox() } },
                            onTabs = { setSidebarCollapsed(false) },
                            onPageMenu = { pageMenuState.toggle(focusedTab?.id) }, pageMenuTag = "page-menu-${focusedTab?.id}",
                            onBarBounds = { pageMenuState.bottomBarBounds = it })
                    }
                }
                if (!sidebarAdaptation.compact && route != "settings") {
                    // Widen the hit area without widening the gap or moving neighboring controls.
                    SidebarResizeHandle(state.settings.copy(sidebarCollapsed = sidebarCollapsed),
                        onPreview = { value, collapsed -> resizingWidth = value; resizingCollapsed = collapsed },
                        onCommit = { value, collapsed ->
                            setSidebarCollapsed(collapsed)
                            vm.updateSettings { it.copy(sidebarWidth = value) }
                        },
                        modifier = Modifier.offset(x = width - 8.dp).width(24.dp).fillMaxHeight())
                }
                if (sidebarAdaptation.compact && !sidebarCollapsed) {
                    DisposableEffect(sidebarDrag) {
                        onDispose { sidebarDrag.cancel(); sidebarDrag.finishFavoriteLanding() }
                    }
                    ModalBottomSheet(onDismissRequest = { setSidebarCollapsed(true); sidebarDrag.cancel() },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        sheetMaxWidth = 600.dp, dragHandle = null) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val density = LocalDensity.current
                            var idleHeight by remember(maxWidth, maxHeight) { mutableIntStateOf(0) }
                            val dragging = sidebarDrag.item != null || sidebarDrag.favoriteLanding != null
                            LaunchedEffect(maxWidth, maxHeight) {
                                sidebarDrag.cancel(); sidebarDrag.finishFavoriteLanding()
                            }
                            // Expanding drop sections must not move the sheet, its gesture origin
                            // or the source row while a pointer is holding a tab.
                            val heldHeight = if (dragging && idleHeight > 0)
                                Modifier.height(with(density) { idleHeight.toDp() }) else Modifier
                            Box(Modifier.fillMaxWidth().heightIn(max = maxHeight * 0.85f).then(heldHeight)
                                .onSizeChanged { if (!dragging) idleHeight = it.height }.testTag("compact-tab-sheet")) {
                                SidebarContent(state.copy(settings = state.settings.copy(sidebarCollapsed = false)))
                                if (dragging) SidebarDragPreview(sidebarDrag, Modifier.matchParentSize())
                            }
                        }
                    }
                }
                if (route == "browser") blockedExternalApp?.let { request ->
                    ExternalAppNotice(request,
                        onAllowOnce = { host.allowBlockedExternalApp(request) },
                        onAllowAlways = {
                            host.allowBlockedExternalApp(request) { permission ->
                                container.scope.launch {
                                    container.settings.update {
                                        it.copy(allowedExternalApps = it.allowedExternalApps + permission)
                                    }
                                }
                            }
                        },
                        onDismiss = { host.dismissBlockedExternalApp(request) },
                        modifier = browserNoticePlacement((windowWidthDp - (if (sidebarAdaptation.compact) 0f else width.value)).dp,
                            bottomBar = sidebarAdaptation.compact && state.settings.bottomSearchBar))
                }
                if (route == "browser" && blockedExternalApp == null) translationRequest?.let { request ->
                    val page by request.engine.state.collectAsStateWithLifecycle()
                    key(request) {
                        PageTranslationNotice(page.translation, onDismiss = { translationRequest = null },
                            modifier = browserNoticePlacement((windowWidthDp - (if (sidebarAdaptation.compact) 0f else width.value)).dp,
                                bottomBar = sidebarAdaptation.compact && state.settings.bottomSearchBar),
                            enabled = !page.isLoading && !page.readerLoading && page.error == null,
                            targetLanguage = state.settings.translationTargetLanguage,
                            alwaysTranslateLanguages = state.settings.alwaysTranslateLanguages,
                            onAlwaysTranslationChange = { source, target ->
                                vm.updateSettings { prefs -> prefs.copy(alwaysTranslateLanguages =
                                    if (target == null) prefs.alwaysTranslateLanguages - source
                                    else prefs.alwaysTranslateLanguages + (source to target)) }
                            },
                            onTargetLanguageChange = { language ->
                                vm.updateSettings { it.copy(translationTargetLanguage = language) }
                            },
                            onTranslate = { source, target, wifiOnly, always ->
                                translationRequest = null
                                request.engine.translatePage(source, target, wifiOnly, always)
                            })
                    }
                }
                if (!sidebarAdaptation.compact && (sidebarDrag.item != null || sidebarDrag.favoriteLanding != null)) SidebarDragPreview(sidebarDrag)
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = if (sidebarAdaptation.compact && route == "browser") uiDimensions.toolbarHeight else 0.dp))
                if (!container.isPrivate && com.takeruf.nagi.BuildConfig.APK_UPDATES_ENABLED && updateState.release != null && updateState.status in setOf(com.takeruf.nagi.updates.UpdateStatus.AVAILABLE, com.takeruf.nagi.updates.UpdateStatus.READY)) {
                    TextButton(onClick = { updateDialog = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (sidebarAdaptation.compact && route == "browser") uiDimensions.toolbarHeight + 16.dp else 16.dp)) {
                        Text(strings(R.string.ui_update_banner, updateState.release!!.versionName))
                    }
                }
                if (!container.isPrivate && com.takeruf.nagi.BuildConfig.APK_UPDATES_ENABLED && updateDialog) NagiDialog(onDismissRequest = { updateDialog = false },
                    title = { Text(strings(R.string.ui_app_updates)) },
                    text = { com.takeruf.nagi.updates.AppUpdateSection(container.updates, activity.updateInstaller::install) },
                    confirmButton = { NagiDismissButton(onClick = { updateDialog = false }) { Text(strings(R.string.ui_cancel)) } })
                pageLeavePrompts.firstOrNull()?.let { prompt ->
                    PageLeaveDialog(prompt, onStay = { host.resolvePageLeave(prompt, false) },
                        onLeave = { host.resolvePageLeave(prompt, true) })
                }
                if (pageLeavePrompts.isEmpty()) scriptDialogPrompts.firstOrNull()?.let { prompt ->
                    key(prompt) {
                        PageScriptDialog(prompt, onResult = { host.resolveScriptDialog(prompt, it) })
                    }
                }
                sitePermissionPrompt?.let { prompt ->
                    SitePermissionDialog(prompt, onAllow = { host.allowSitePermission(prompt) },
                        onBlock = { host.dismissSitePermission(prompt) })
                }
                browserActionPrompt?.let { prompt ->
                    BrowserActionsDialog(prompt, onChoose = { host.chooseBrowserAction(prompt, it) },
                        onDismiss = { host.dismissBrowserActions(prompt) })
                }
                downloadConfirmations.firstOrNull()?.let { request ->
                    key(request) {
                        DownloadConfirmationDialog(request, onConfirm = { host.confirmDownload(request) },
                            onDismiss = { host.dismissDownload(request) })
                    }
                }
                if (omniboxOpen) CommandBar(omniboxInitial, state.workspace, state.settings, onDismiss = { omniboxOpen = false },
                    selectInitialValue = omniboxSelectInitial,
                    onLayoutChange = { layout -> vm.updateSettings { it.copy(commandBarLayout = layout, commandBarLayoutNoticeDismissed = true) } },
                    onDismissLayoutNotice = { vm.updateSettings { it.copy(commandBarLayoutNoticeDismissed = true) } },
                    anchorBounds = (omniboxTabId ?: focusedTab?.id)?.let { addressBarBounds[it] }.takeIf { route == "browser" },
                    phoneEntryBounds = omniboxEntryBounds, animateEntrance = omniboxAnimateEntrance,
                    splitEnabled = !sidebarAdaptation.compact,
                    phoneShortcutActions = phoneShortcutActions,
                    currentPageUrl = omniboxInitial.takeIf { omniboxPageActions },
                    onCopyPageLink = host::copyLink, onSharePageLink = host::shareLink,
                    allowSearchHistory = !container.isPrivate,
                    onSearchSubmitted = { query, url ->
                        val spaceId = state.workspace.tabs.firstOrNull { it.id == omniboxTabId }?.spaceId ?: state.currentSpace?.id
                        if (spaceId != null) vm.recordSearch(query, url, spaceId)
                    },
                    onRemoveSearchHistory = { query -> state.currentSpace?.id?.let { vm.removeSearch(query, it) } },
                    onShortcut = { shortcutHandler(it) }, onExecute = { action ->
                    omniboxOpen = false
                    when (action) {
                        is SuggestionAction.Navigate -> openUrl(action.url)
                        is SuggestionAction.SelectTab -> { rightFocused = action.id == rightTabId && rightTabId != null; vm.selectTab(action.id); navigate("browser") }
                        is SuggestionAction.SelectSpace -> { vm.selectSpace(action.id); navigate("browser") }
                        is SuggestionAction.Command -> command(action.command)
                    }
                })
            }
            video?.let { presentation -> VideoOverlay(presentation, host.video, systemPip) { id ->
                state.workspace.tabs.firstOrNull { it.id == id }?.let {
                    vm.selectTab(id)
                    navigate("browser")
                }
            } }
        }
    }
}
