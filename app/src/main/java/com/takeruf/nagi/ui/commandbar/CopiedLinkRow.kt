package com.takeruf.nagi.ui.commandbar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.takeruf.nagi.R
import com.takeruf.nagi.browser.search.CopiedContent
import com.takeruf.nagi.ui.components.AddressActionButton
import com.takeruf.nagi.ui.components.Favicon
import com.takeruf.nagi.ui.components.NagiIcons
import com.takeruf.nagi.ui.localization.rememberNagiStrings
import com.takeruf.nagi.ui.theme.NagiShapes

@Composable
internal fun CopiedLinkRow(content: CopiedContent?, isLink: Boolean, active: Boolean, compact: Boolean, phone: Boolean,
    onOpen: () -> Unit, onToggle: () -> Unit) {
    val strings = rememberNagiStrings()
    val url = content?.url
    val titleColor = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().clip(NagiShapes.Rounded)
        .background(if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
        .testTag("suggestion:clipboard").semantics { selected = active }.clickable(onClick = onOpen)
        .heightIn(min = if (compact) 40.dp else if (phone) 48.dp else 56.dp)
        .padding(start = 12.dp, end = 4.dp, top = if (compact) 2.dp else 4.dp, bottom = if (compact) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            if (url == null) Icon(if (isLink) NagiIcons.Globe else NagiIcons.Search, null, Modifier.size(20.dp), tint = titleColor)
            else Favicon(null, siteUrl = url, iconSize = 20.dp, allowNetwork = false)
        }
        Column(Modifier.weight(1f)) {
            Text(strings(if (isLink) R.string.ui_copied_link else R.string.ui_copied_text), color = titleColor,
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (content != null) Text(url?.removePrefix("https://")?.removePrefix("http://") ?: content.text,
                Modifier.testTag(if (isLink) "clipboard-url" else "clipboard-text"),
                color = if (active) titleColor else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        AddressActionButton(onClick = onToggle, modifier = Modifier.width(if (compact) 36.dp else 48.dp).testTag("clipboard-reveal")) {
            Icon(if (content == null) NagiIcons.Eye else NagiIcons.EyeOff,
                strings(if (isLink) {
                    if (content == null) R.string.ui_show_copied_link else R.string.ui_hide_copied_link
                } else {
                    if (content == null) R.string.ui_show_copied_text else R.string.ui_hide_copied_text
                }),
                Modifier.size(22.dp))
        }
    }
}

@Composable
internal fun CopiedTextUrlRow(url: String, active: Boolean, minHeight: Dp, verticalPadding: Dp,
    modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val strings = rememberNagiStrings()
    val colors = MaterialTheme.colorScheme
    val foreground = if (active) colors.onSecondaryContainer else colors.onSurface
    val detailColor = if (active) foreground else colors.onSurfaceVariant
    val uri = url.toUri()
    val origin = "${uri.scheme}://${uri.encodedAuthority}"
    val detail = url.removePrefix(origin)
    Row(
        modifier.fillMaxWidth().clip(NagiShapes.Rounded)
            .background(if (active) colors.secondaryContainer else Color.Transparent)
            .semantics { selected = active; contentDescription = strings(R.string.ui_open_1_s, url) }
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = minHeight).padding(horizontal = 12.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            Icon(NagiIcons.Link, null, Modifier.size(20.dp), tint = foreground)
        }
        // Keep the path readable even in a Split pane whose address dropdown is narrow.
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Text(strings(R.string.ui_open_1_s, origin), color = foreground,
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            if (detail.isNotEmpty()) Text(detail, color = detailColor, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
        }
    }
}
