package com.takeruf.nagi.ui.browser

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.takeruf.nagi.R
import com.takeruf.nagi.browser.engine.PageLeavePrompt
import com.takeruf.nagi.ui.localization.rememberNagiStrings
import com.takeruf.nagi.ui.theme.NagiShapes
import com.takeruf.nagi.ui.theme.NagiSystemBars

@Composable
fun PageLeaveDialog(prompt: PageLeavePrompt, onStay: () -> Unit, onLeave: () -> Unit) {
    val strings = rememberNagiStrings()
    val maxHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } - 48.dp
    Dialog(onDismissRequest = onStay, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NagiSystemBars()
        BrowserNoticeCard(strings(R.string.ui_leave_page_title), strings(R.string.ui_stay_on_page), onStay,
            modifier = Modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth()
                .heightIn(max = maxHeight.coerceAtLeast(160.dp)).testTag("page-leave-dialog"),
            header = { Text(strings(R.string.ui_leave_page_title), Modifier.padding(16.dp),
                style = MaterialTheme.typography.titleSmall) }) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(prompt.origin, style = MaterialTheme.typography.labelMedium)
                Text(strings(R.string.ui_leave_page_message), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onStay, shape = NagiShapes.Rounded,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("page-leave-stay"),
                    contentPadding = PaddingValues(horizontal = 8.dp)) { Text(strings(R.string.ui_stay_on_page)) }
                Button(onClick = onLeave, shape = NagiShapes.Rounded,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("page-leave-confirm"),
                    contentPadding = PaddingValues(horizontal = 8.dp)) { Text(strings(R.string.ui_leave_page)) }
            }
        }
    }
}
