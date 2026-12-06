package com.takeruf.nagi.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.takeruf.nagi.R
import com.takeruf.nagi.browser.search.InputResolver
import com.takeruf.nagi.domain.model.Bookmark
import com.takeruf.nagi.domain.model.BrowserTab
import com.takeruf.nagi.ui.components.Favicon
import com.takeruf.nagi.ui.components.NagiIcons
import com.takeruf.nagi.ui.components.hapticToggleInput
import com.takeruf.nagi.ui.components.rememberNagiHaptics
import com.takeruf.nagi.ui.localization.rememberNagiStrings
import com.takeruf.nagi.ui.theme.NagiSystemBars

@Composable
internal fun ShortcutSectionHeader(pinned: Boolean, canAdd: Boolean, canEdit: Boolean,
    onAdd: () -> Unit, onEdit: () -> Unit) {
    val strings = rememberNagiStrings()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(strings(if (pinned) R.string.ui_pinned_tabs else R.string.ui_favorites_section),
            Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = onAdd, enabled = canAdd, contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.testTag(if (pinned) "home-add-pin" else "home-add-favorite").semantics {
                contentDescription = strings(if (pinned) R.string.ui_pin_tab else R.string.ui_add_favorite)
            }) {
            Icon(NagiIcons.Plus, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings(R.string.ui_add_shortcut))
        }
        TextButton(onClick = onEdit, enabled = canEdit, contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.testTag(if (pinned) "home-edit-pins" else "home-edit-favorites").semantics {
                contentDescription = strings(if (pinned) R.string.ui_manage_pinned_tabs else R.string.ui_manage_favorites)
            }) { Text(strings(R.string.ui_edit_shortcuts)) }
    }
}

@Composable
internal fun PhoneShortcutManager(screen: String, favorites: List<Bookmark>, pinned: List<BrowserTab>,
    actions: PhoneShortcutActions, onDismiss: () -> Unit, onEnterUrl: () -> Unit, onEdit: (String) -> Unit) {
    val strings = rememberNagiStrings()
    val haptics = rememberNagiHaptics()
    val addingFavorite = screen == "add-favorite"
    val addingPin = screen == "add-pin"
    val candidates = actions.availableTabs.filter { tab ->
        tab.closedAt == null && tab.archivedAt == null && InputResolver.normalizeUrl(tab.url) != null &&
            if (addingPin) !tab.isPinned else favorites.none { InputResolver.normalizeUrl(it.url) == InputResolver.normalizeUrl(tab.url) }
    }
    val title = when (screen) {
        "add-favorite" -> R.string.ui_add_favorite
        "add-pin" -> R.string.ui_pin_tab
        "favorites" -> R.string.ui_manage_favorites
        else -> R.string.ui_manage_pinned_tabs
    }
    AlertDialog(onDismissRequest = onDismiss, modifier = Modifier.testTag("home-shortcut-manager"),
        title = { NagiSystemBars(); Text(strings(title)) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (addingFavorite) TextButton(onClick = onEnterUrl, modifier = Modifier.testTag("home-enter-favorite-url")) {
                    Icon(NagiIcons.Plus, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings(R.string.ui_enter_favorite_url))
                }
                if (addingFavorite || addingPin) {
                    Text(strings(R.string.ui_open_tabs), style = MaterialTheme.typography.labelLarge)
                    if (candidates.isEmpty()) Text(strings(R.string.ui_no_shortcut_tabs),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    candidates.forEach { tab ->
                        ShortcutManagementRow(strings.tabTitle(tab), tab.url, tab.faviconUrl,
                            Modifier.testTag("home-add-tab-${tab.id}").hapticToggleInput(haptics), onClick = {
                                if (addingPin) actions.pinTab(tab.id) else actions.saveTabFavorite(tab.id)
                                if (addingPin) haptics.toggle(true)
                                onDismiss()
                            }) { Icon(if (addingPin) NagiIcons.Pin else NagiIcons.Plus, null, Modifier.size(20.dp)) }
                    }
                } else if (screen == "favorites") {
                    favorites.forEach { favorite ->
                        ShortcutManagementRow(favorite.title, favorite.url, favorite.faviconUrl,
                            Modifier.testTag("home-manage-favorite-${favorite.id}"), onClick = { onEdit(favorite.id) }) {
                            IconButton(onClick = { onEdit(favorite.id) }, modifier = Modifier.testTag("home-rename-favorite-${favorite.id}")) {
                                Icon(NagiIcons.Pencil, strings(R.string.ui_edit_1_s, favorite.title), Modifier.size(20.dp))
                            }
                            IconButton(onClick = { actions.removeFavorite(favorite.id) }, modifier = Modifier.testTag("home-remove-favorite-${favorite.id}")) {
                                Icon(NagiIcons.Trash2, strings(R.string.ui_remove_1_s, favorite.title), Modifier.size(20.dp))
                            }
                        }
                    }
                } else {
                    pinned.forEach { tab ->
                        ShortcutManagementRow(strings.tabTitle(tab), tab.url, tab.faviconUrl,
                            Modifier.testTag("home-manage-pin-${tab.id}")) {
                            IconButton(onClick = { actions.unpinTab(tab.id); haptics.toggle(false) },
                                modifier = Modifier.testTag("home-unpin-${tab.id}").hapticToggleInput(haptics)) {
                                Icon(NagiIcons.PinOff, strings(R.string.ui_unpin_tab), Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings(R.string.ui_new_tab_done)) } })
}

@Composable
private fun ShortcutManagementRow(title: String, url: String, icon: String?, modifier: Modifier,
    onClick: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
        .heightIn(min = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Favicon(icon, siteUrl = url)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}
