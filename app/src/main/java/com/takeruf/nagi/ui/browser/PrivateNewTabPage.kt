package com.takeruf.nagi.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.takeruf.nagi.R
import com.takeruf.nagi.domain.model.Bookmark
import com.takeruf.nagi.ui.components.NagiIcons
import com.takeruf.nagi.ui.components.LocalNagiUiDimensions
import com.takeruf.nagi.ui.components.NagiOverflowMenu
import com.takeruf.nagi.ui.components.NagiOverflowMenuItem
import com.takeruf.nagi.ui.localization.rememberNagiStrings
import com.takeruf.nagi.ui.theme.NagiShapes

/** Session identity in the existing sidebar header or rail; no extra browser row. */
@Composable
internal fun PrivateBrowsingControl(onClose: () -> Unit) {
    val strings = rememberNagiStrings()
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(LocalNagiUiDimensions.current.controlSize)
            .testTag("private-mode-control")) {
            Icon(NagiIcons.Incognito, strings(R.string.ui_private_mode), Modifier.size(21.dp))
        }
        NagiOverflowMenu(expanded, { expanded = false }) {
            NagiOverflowMenuItem(leadingIcon = { Icon(NagiIcons.X, null) },
                text = { Text(strings(R.string.ui_close_private_mode)) }, modifier = Modifier.testTag("close-private-mode"),
                onClick = { expanded = false; onClose() })
        }
    }
}

/** Favorites are session-owned copies; normal tabs and saved background artwork stay separate. */
@Composable
internal fun PrivateNewTabPage(onSearch: () -> Unit, requestInitialFocus: Boolean,
    onSearchBounds: (Rect) -> Unit, favorites: List<Bookmark> = emptyList(),
    shortcutActions: PhoneShortcutActions = PhoneShortcutActions()) {
    val strings = rememberNagiStrings()
    val focus = remember { FocusRequester() }
    var pageFocused by remember { mutableStateOf(false) }
    LaunchedEffect(requestInitialFocus) { if (requestInitialFocus) focus.requestFocus() }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
        .testTag("new-tab-page").focusRequester(focus).onFocusChanged { pageFocused = it.isFocused }
        .onKeyEvent { pageFocused && it.key in setOf(Key.Enter, Key.NumPadEnter) }.focusable()) {
        val wide = maxWidth >= 600.dp
        val verticalPadding = if (wide) 48.dp else 32.dp
        val minimumHeight = (maxHeight - verticalPadding * 2).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 48.dp else 24.dp)
            .padding(vertical = verticalPadding).testTag("private-start-scroll"),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().heightIn(min = minimumHeight),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface, modifier = Modifier.size(if (wide) 96.dp else 80.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(NagiIcons.Incognito, null, Modifier.size(if (wide) 48.dp else 40.dp))
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(strings(R.string.ui_private_welcome), Modifier.semantics { heading() }.testTag("private-start-title"),
                    style = if (wide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(strings(R.string.ui_private_intro), Modifier.widthIn(max = 540.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center)
                Spacer(Modifier.height(28.dp))
                Surface(onClick = onSearch, shape = NagiShapes.Pill, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().testTag("new-tab-search")
                        .onGloballyPositioned { onSearchBounds(it.boundsInWindow()) }) {
                    Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(NagiIcons.Search, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(strings(R.string.ui_search_or_enter_url), style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (favorites.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.widthIn(max = 440.dp).fillMaxWidth().testTag("private-home-favorites")) {
                        PhoneShortcuts(favorites, emptyList(), shortcutActions, {}, showPinned = false)
                    }
                }
                Spacer(Modifier.height(36.dp))
                if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    PrivateInformationGroup(strings(R.string.ui_private_not_kept), strings(R.string.ui_private_not_kept_details),
                        Modifier.weight(1f).testTag("private-not-kept"))
                    PrivateInformationGroup(strings(R.string.ui_private_visible_to), strings(R.string.ui_private_visible_details),
                        Modifier.weight(1f).testTag("private-visible-to"))
                } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    PrivateInformationGroup(strings(R.string.ui_private_not_kept), strings(R.string.ui_private_not_kept_details),
                        Modifier.testTag("private-not-kept"))
                    PrivateInformationGroup(strings(R.string.ui_private_visible_to), strings(R.string.ui_private_visible_details),
                        Modifier.testTag("private-visible-to"))
                }
                Spacer(Modifier.height(28.dp))
                Surface(shape = NagiShapes.Rounded, color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().testTag("private-session-note")) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(NagiIcons.Lock, null, Modifier.size(20.dp))
                            Text(strings(R.string.ui_private_session_title), style = MaterialTheme.typography.titleSmall)
                        }
                        Text(strings(R.string.ui_private_session_details), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(NagiIcons.ShieldCheck, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(strings(R.string.ui_private_cookie_protection), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PrivateInformationGroup(title: String, details: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface)
        details.lines().forEach { detail ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
