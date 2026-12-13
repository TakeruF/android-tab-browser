package com.takeruf.nagi.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.takeruf.nagi.ui.browser.BrowserNoticeCard
import com.takeruf.nagi.ui.theme.NagiShapes
import com.takeruf.nagi.ui.theme.NagiSystemBars

/** Shared app dialog: scroll the body while keeping its actions reachable above the IME. */
@Composable
fun NagiDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit, text: @Composable () -> Unit) {
    val maxHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } - 48.dp
    Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NagiSystemBars()
        BrowserNoticeCard("", "", onDismissRequest,
            modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth()
                .heightIn(max = maxHeight.coerceAtLeast(160.dp)),
            header = {
                ProvideTextStyle(MaterialTheme.typography.titleSmall) {
                    Box(Modifier.fillMaxWidth().padding(16.dp)) { title() }
                }
            }) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                    Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                        .fillMaxWidth().padding(horizontal = 16.dp)) { text() }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dismissButton != null) Box(Modifier.weight(1f)) { dismissButton() }
                Box(Modifier.weight(1f)) { confirmButton() }
            }
        }
    }
}

@Composable
fun NagiConfirmButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = NagiShapes.Rounded, content: @Composable RowScope.() -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled, shape = shape,
        contentPadding = PaddingValues(horizontal = 8.dp), content = content)
}

@Composable
fun NagiDismissButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = NagiShapes.Rounded, content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled, shape = shape,
        contentPadding = PaddingValues(horizontal = 8.dp), content = content)
}
