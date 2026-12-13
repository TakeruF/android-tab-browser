package com.takeruf.nagi.ui.browser

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.takeruf.nagi.R
import com.takeruf.nagi.ui.components.NagiDialog
import com.takeruf.nagi.ui.components.NagiConfirmButton
import com.takeruf.nagi.ui.components.NagiDismissButton
import com.takeruf.nagi.browser.engine.ScriptDialogPrompt
import com.takeruf.nagi.browser.engine.ScriptDialogType
import com.takeruf.nagi.ui.localization.rememberNagiStrings
import com.takeruf.nagi.ui.theme.NagiShapes

@Composable
fun PageScriptDialog(prompt: ScriptDialogPrompt, onResult: (String?) -> Unit) {
    val strings = rememberNagiStrings()
    val request = prompt.request
    val alert = request.type == ScriptDialogType.ALERT
    val input = rememberTextFieldState(request.defaultValue, TextRange(0, request.defaultValue.length))
    val focus = remember { FocusRequester() }
    val title = strings(when (request.type) {
        ScriptDialogType.ALERT -> R.string.ui_page_script_message
        ScriptDialogType.CONFIRM -> R.string.ui_page_script_confirmation
        ScriptDialogType.PROMPT -> R.string.ui_page_script_input
    })
    val dismiss = { onResult(if (alert) "" else null) }
    val accept = { onResult(if (request.type == ScriptDialogType.PROMPT) input.text.toString() else "") }
    NagiDialog(onDismissRequest = dismiss, modifier = Modifier.testTag("page-script-dialog"),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(request.origin, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface)
                Text(request.message)
                if (request.type == ScriptDialogType.PROMPT) {
                    OutlinedTextField(state = input, label = { Text(strings(R.string.ui_page_script_value)) },
                        shape = NagiShapes.Rounded, lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = { if (input.composition == null) accept() },
                        modifier = Modifier.fillMaxWidth().testTag("page-script-input").focusRequester(focus))
                    LaunchedEffect(prompt) { focus.requestFocus() }
                }
            }
        },
        dismissButton = if (alert) null else {
            { NagiDismissButton(onClick = dismiss, modifier = Modifier.testTag("page-script-cancel")) {
                Text(strings(R.string.ui_cancel))
            } }
        },
        confirmButton = {
            NagiConfirmButton(onClick = accept, modifier = Modifier.testTag("page-script-confirm")) {
                Text(strings(R.string.ui_page_script_ok))
            }
        })
}
