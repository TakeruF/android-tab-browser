package com.takeruf.nagi.ui.browser

import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.takeruf.nagi.R
import com.takeruf.nagi.domain.model.Bookmark
import com.takeruf.nagi.domain.model.BrowserTab
import com.takeruf.nagi.ui.components.*
import com.takeruf.nagi.ui.localization.rememberNagiStrings
import com.takeruf.nagi.ui.sidebar.*
import com.takeruf.nagi.ui.theme.NagiShapes
import kotlin.math.roundToInt

/** Repository actions shared by the phone home and the empty Command Bar. */
@Immutable
data class PhoneShortcutActions(
    val openFavorite: (String) -> Unit = {},
    val editFavorite: (String, String, String) -> Unit = { _, _, _ -> },
    val removeFavorite: (String) -> Unit = {},
    val reorderFavorite: (String, String?, Boolean) -> Unit = { _, _, _ -> },
    val unpinTab: (String) -> Unit = {},
    val closeTab: (String) -> Unit = {},
    val favoriteTab: (String) -> Unit = {},
    val addFavorite: (String, String) -> Unit = { _, _ -> },
    val saveTabFavorite: (String) -> Unit = {},
    val pinTab: (String) -> Unit = {},
    val availableTabs: List<BrowserTab> = emptyList(),
)

@Composable
internal fun PhoneShortcuts(favorites: List<Bookmark>, pinned: List<BrowserTab>,
    actions: PhoneShortcutActions, onSelectTab: (String) -> Unit, selectedTabId: String? = null,
    showManagement: Boolean = false, showPinned: Boolean = true) {
    val strings = rememberNagiStrings()
    val haptics = rememberNagiHaptics()
    val dimensions = LocalNagiUiDimensions.current
    val density = LocalDensity.current
    val tileHeight = (if (dimensions.compact) 48.dp else 56.dp) + (16 * density.fontScale).dp
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val drag = remember { SidebarDragState() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var favoriteViewport by remember { mutableStateOf(Rect.Zero) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var menuId by remember { mutableStateOf<String?>(null) }
    var management by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(drag) { onDispose { drag.cancel() } }
    LaunchedEffect(dimensions.compact, density.fontScale) { drag.cancel() }
    fun drop() {
        val item = drag.item ?: return
        if (!favoriteViewport.contains(drag.point)) return
        if ((drag.point - drag.startPoint).getDistance() <= touchSlop) {
            menuId = "favorite-${item.id}"
            return
        }
        val target = drag.destination?.takeIf { it.section == SidebarSection.FAVORITES } ?: return
        drag.commitFavoriteOrder(); drag.finishFavoriteLanding()
        actions.reorderFavorite(item.id, target.id, target.after)
    }
    Box(Modifier.fillMaxWidth().testTag("phone-shortcuts")
        .onGloballyPositioned { origin = it.positionInRoot() }
        .sidebarDragHost(drag, onStart = {}, onDrop = ::drop)) {
        Column(verticalArrangement = Arrangement.spacedBy(if (showManagement) 4.dp else 16.dp)) {
            if (showManagement) ShortcutSectionHeader(pinned = false, canAdd = favorites.size < 12,
                canEdit = favorites.isNotEmpty(), onAdd = { management = "add-favorite" }, onEdit = { management = "favorites" })
            if (favorites.isNotEmpty()) {
                val ids = favorites.map { it.id }
                SideEffect { drag.syncFavorites(ids) }
                val order = drag.favoriteOrder?.takeIf { it.toSet() == ids.toSet() } ?: ids
                BoxWithConstraints(Modifier.fillMaxWidth().testTag("phone-favorites-grid")
                    .onGloballyPositioned { favoriteViewport = it.boundsInRoot() }
                    .semantics { contentDescription = strings(R.string.ui_favorites_section) }) {
                    LaunchedEffect(maxWidth) { drag.cancel() }
                    val gap = 8.dp
                    val width = (maxWidth - gap * 2) / 3
                    fun position(index: Int) = with(density) {
                        IntOffset(((width + gap) * (index % 3)).roundToPx(), ((tileHeight + gap) * (index / 3)).roundToPx())
                    }
                    Box(Modifier.fillMaxWidth().height((tileHeight + gap) * ((favorites.size + 2) / 3) - gap)) {
                        favorites.forEachIndexed { index, favorite ->
                            key("slot-${favorite.id}") {
                                val slot = "phone-favorite-${favorite.id}"
                                DisposableEffect(drag, slot) { onDispose { drag.remove(slot) } }
                                Box(Modifier.offset { position(index) }.width(width).height(tileHeight)
                                    .onGloballyPositioned {
                                        // Offscreen slots still retain their logical row order while the grid scrolls.
                                        drag.bounds(slot, SidebarDestination(SidebarSection.FAVORITES, favorite.id),
                                            Rect(it.positionInRoot(), Size(it.size.width.toFloat(), it.size.height.toFloat())), canSplit = false)
                                    })
                            }
                        }
                        favorites.forEach { favorite ->
                            key(favorite.id) {
                                val offset by animateIntOffsetAsState(position(order.indexOf(favorite.id)), tween(180), label = "phone-favorite-placement")
                                ShortcutTile("favorite-${favorite.id}", favorite.title, favorite.faviconUrl, favorite.url, pinned = false, selected = false,
                                    modifier = Modifier.offset { offset }.width(width).height(tileHeight)
                                        .testTag("phone-favorite-${favorite.id}")
                                        .sidebarDraggable(drag, SidebarDragItem(favorite.id, favorite.title, favorite.faviconUrl,
                                            favorite = true, siteUrl = favorite.url)),
                                    onClick = { actions.openFavorite(favorite.url) }, menuId = menuId,
                                    onMenuChange = { menuId = it }) { close ->
                                    NagiOverflowMenuItem(leadingIcon = { Icon(NagiIcons.Pencil, null) },
                                        text = { Text(strings(R.string.ui_edit_favorite)) }, modifier = Modifier.testTag("edit-favorite-${favorite.id}"),
                                        onClick = { close(); editing = favorite.id })
                                    NagiOverflowMenuItem(destructive = true, leadingIcon = { Icon(NagiIcons.Trash2, null) },
                                        text = { Text(strings(R.string.ui_remove_favorite)) }, onClick = { close(); actions.removeFavorite(favorite.id) })
                                }
                            }
                        }
                    }
                }
            }
            if (showPinned && (pinned.isNotEmpty() || showManagement)) Column(Modifier.padding(top = if (showManagement) 12.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showManagement) ShortcutSectionHeader(pinned = true, canAdd = true, canEdit = pinned.isNotEmpty(),
                    onAdd = { management = "add-pin" }, onEdit = { management = "pins" })
                else Text(strings(R.string.ui_pinned_tabs), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.testTag("phone-pinned-grid"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pinned.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { tab -> key(tab.id) {
                                ShortcutTile("pinned-${tab.id}", strings.tabTitle(tab), tab.faviconUrl, tab.url, pinned = true, selected = tab.id == selectedTabId,
                                    modifier = Modifier.weight(1f).height(tileHeight).testTag("phone-pinned-${tab.id}"),
                                    onClick = { onSelectTab(tab.id) }, menuId = menuId,
                                    onMenuChange = { menuId = it }) { close ->
                                    NagiOverflowMenuItem(leadingIcon = { Icon(NagiIcons.PinOff, null) }, text = { Text(strings(R.string.ui_unpin_tab)) },
                                        modifier = Modifier.hapticToggleInput(haptics),
                                        onClick = { haptics.toggle(false); close(); actions.unpinTab(tab.id) })
                                    if (tab.url != "about:blank") NagiOverflowMenuItem(leadingIcon = { Icon(NagiIcons.Star, null) },
                                        text = { Text(strings(R.string.ui_add_to_favorites)) }, onClick = { close(); actions.favoriteTab(tab.id) })
                                    NagiOverflowMenuItem(destructive = true, leadingIcon = { Icon(NagiIcons.X, null) },
                                        text = { Text(strings(R.string.ui_close_tab)) }, onClick = { close(); actions.closeTab(tab.id) })
                                }
                            } }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        drag.item?.let { item ->
            Column(Modifier.offset { IntOffset((drag.point.x - drag.grabOffset.x - origin.x).roundToInt(),
                (drag.point.y - drag.grabOffset.y - origin.y).roundToInt()) }
                .width(with(density) { drag.sourceSize.x.toDp() }).height(tileHeight).zIndex(1f)
                .testTag("phone-favorite-drag-preview").shadow(8.dp, NagiShapes.Rounded)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, NagiShapes.Rounded).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Favicon(item.favicon, siteUrl = item.siteUrl, iconSize = 24.dp)
                Text(item.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    management?.let { screen ->
        PhoneShortcutManager(screen, favorites, pinned, actions, onDismiss = { management = null },
            onEnterUrl = { management = null; creating = true }, onEdit = { management = null; editing = it })
    }
    if (creating) key("new-favorite") {
        FavoriteEditor(null, favorites, onDismiss = { creating = false },
            onSave = { name, url -> actions.addFavorite(name, url); creating = false })
    }
    editing?.let { id -> favorites.firstOrNull { it.id == id }?.let { favorite ->
        key(id) { FavoriteEditor(favorite, favorites, onDismiss = { editing = null },
            onSave = { name, url -> actions.editFavorite(id, name, url); editing = null }) }
    } }
}

@Composable
private fun ShortcutTile(id: String, title: String, favicon: String?, url: String, pinned: Boolean, selected: Boolean,
    modifier: Modifier, onClick: () -> Unit, menuId: String?, onMenuChange: (String?) -> Unit,
    menuContent: @Composable (() -> Unit) -> Unit) {
    val strings = rememberNagiStrings()
    val openMenu = { onMenuChange(id) }
    Box(modifier.clip(NagiShapes.Rounded)
        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
        .sidebarContextMenu(openMenu)
        .then(if (pinned) Modifier.combinedClickable(onClick = onClick,
            onLongClickLabel = strings(R.string.ui_show_actions), onLongClick = openMenu) else Modifier.clickable(onClick = onClick))
        .semantics {
            this.selected = selected
            contentDescription = if (pinned) strings(R.string.ui_tab_1_s, title) else strings(R.string.ui_favorite_1_s, title)
            customActions = listOf(CustomAccessibilityAction(strings(R.string.ui_show_actions)) { openMenu(); true })
        }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp,
            vertical = if (LocalNagiUiDimensions.current.compact) 6.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
            Favicon(favicon, siteUrl = url, iconSize = 24.dp)
            Text(title, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (pinned) Icon(NagiIcons.Pin, null, Modifier.align(Alignment.TopStart).padding(5.dp).size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.align(Alignment.TopEnd)) {
            NagiOverflowMenu(menuId == id, { onMenuChange(null) }) { menuContent { onMenuChange(null) } }
        }
    }
}
