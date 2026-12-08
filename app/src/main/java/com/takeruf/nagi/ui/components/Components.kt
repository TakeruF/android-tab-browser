package com.takeruf.nagi.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import android.content.ContextWrapper
import com.takeruf.nagi.browser.favicon.FaviconStore
import com.takeruf.nagi.browser.favicon.FaviconVariants
import com.takeruf.nagi.browser.favicon.faviconOrigin
import coil3.compose.AsyncImage
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import java.io.File
import java.net.URI

internal fun faviconSource(path: String?, siteUrl: String?): Any? {
    if (!path.isNullOrBlank()) {
        if (!path.startsWith('/')) return path
        File(path).takeIf { it.isFile }?.let { return it }
    }
    return runCatching {
        val uri = URI(siteUrl ?: return null)
        if (uri.scheme !in setOf("https", "http") || uri.host == null) return null
        URI(uri.scheme, null, uri.host, uri.port, "/favicon.ico", null, null).toString()
    }.getOrNull()
}

/**
 * True while a physical keyboard is attached. Shortcut hints such as "Ctrl L" only make sense
 * then; LocalConfiguration updates when a keyboard is connected or removed.
 */
@Composable
fun hardwareKeyboardConnected(): Boolean {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    return configuration.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS &&
        configuration.hardKeyboardHidden == android.content.res.Configuration.HARDKEYBOARDHIDDEN_NO
}

@Composable
fun AddressActionButton(modifier: Modifier = Modifier, enabled: Boolean = true,
    onClick: () -> Unit, content: @Composable () -> Unit) {
    // Keep paired actions compact in both address bars: a 32dp-wide action whose
    // pressed/hover feedback is a full 32dp circle, not a stretched pill.
    val color = LocalContentColor.current
    Box(modifier.width(32.dp).height(LocalNagiUiDimensions.current.controlSize)
        .clickable(enabled = enabled, role = Role.Button, interactionSource = null,
            indication = ripple(bounded = false, radius = 16.dp), onClick = onClick),
        contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) color else color.copy(alpha = 0.38f), content = content)
    }
}

@Composable
fun ToolButton(icon: ImageVector, label: String, enabled: Boolean = true,
    iconSize: androidx.compose.ui.unit.Dp = 21.dp, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(LocalNagiUiDimensions.current.controlSize)) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun Favicon(path: String?, modifier: Modifier = Modifier, siteUrl: String? = null,
    iconSize: androidx.compose.ui.unit.Dp = 18.dp, allowNetwork: Boolean = true) {
    val context = LocalContext.current
    // Dialogs wrap the Activity context; preserve private-mode isolation there too.
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<com.takeruf.nagi.MainActivity>().firstOrNull()
    }
    val privateMode = activity?.isPrivateBrowsing == true || com.takeruf.nagi.ui.theme.LocalNagiPrivateBrowsing.current
    val store = remember(context.applicationContext) { FaviconStore.get(context) }
    val shared by store.icons.collectAsState()
    val clears by store.clears.collectAsState()
    val dark = com.takeruf.nagi.ui.theme.LocalNagiDarkTheme.current
    val origin = remember(siteUrl) { faviconOrigin(siteUrl) }
    var privateVariants by remember(origin) { mutableStateOf(FaviconVariants()) }
    LaunchedEffect(privateMode, path, siteUrl, allowNetwork, if (privateMode) shared[origin] else null, if (privateMode) clears else 0L) {
        if (privateMode) privateVariants = store.readOnly(siteUrl)
        else if (allowNetwork) store.resolve(siteUrl, path) else store.cached(siteUrl)
    }
    // Theme changes only select a local variant; they never restart network recovery.
    val variants = if (privateMode) privateVariants else shared[origin]
    val sharedPath = variants?.select(dark)
    val source = remember(privateMode, path, sharedPath, variants) {
        if (privateMode) sharedPath ?: variants?.any()
        else faviconSource(if (variants != null) sharedPath else path?.takeIf { !it.startsWith('/') }, null)
    }
    // A saved light-only icon can still be reused on the private dark surface.
    // Keep the bitmap intact and provide contrast instead of fetching/inverting it.
    val oppositeTheme = privateMode && sharedPath == null && source != null
    val globe = rememberVectorPainter(NagiIcons.Globe)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val placeholder = remember(globe, tint) { object : Painter() {
        override val intrinsicSize: Size get() = globe.intrinsicSize
        override fun DrawScope.onDraw() { with(globe) { draw(size, colorFilter = ColorFilter.tint(tint)) } }
    } }
    // Retain a decoded image only within the same origin/theme and while a source exists.
    // Coil can draw a memory hit in its first frame even when its state is still Empty;
    // a separate globe overlay would cover that image until another composition.
    var previous by remember(origin, dark, source != null) { mutableStateOf<Painter?>(null) }
    // Chrome-style: the favicon sits directly on its row or tile, without a backing plate.
    Box(modifier.size(maxOf(24.dp, iconSize + 6.dp)),
        contentAlignment = androidx.compose.ui.Alignment.Center) {
        AsyncImage(model = source, contentDescription = null, modifier = Modifier.size(iconSize)
            .then(if (oppositeTheme) Modifier.background(if (dark) androidx.compose.ui.graphics.Color(0xFFF1F3F4)
                else androidx.compose.ui.graphics.Color(0xFF292A2F), CircleShape) else Modifier),
            placeholder = previous ?: placeholder, error = placeholder, fallback = placeholder,
            onSuccess = { previous = it.painter })
    }
}
