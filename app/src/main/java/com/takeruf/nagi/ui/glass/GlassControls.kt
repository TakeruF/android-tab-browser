package com.takeruf.nagi.ui.glass

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import com.takeruf.nagi.ui.theme.LocalNagiDarkTheme

/** Upstream toggle.tsx: 63x28 track, 37x24 pill, 2-point inset; Android hit area stays 64x48. */
@Composable
internal fun GlassSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (!liquidGlassExperiment) { Switch(checked = checked, onCheckedChange = onCheckedChange,
        modifier = modifier, enabled = enabled); return }
    val dark = LocalNagiDarkTheme.current
    val x by animateDpAsState(if (checked) 24.dp else 2.dp,
        spring(dampingRatio = 1f, stiffness = 438.649f), label = "glass-toggle")
    val off = (if (dark) Color(0xFFEBEBF5) else Color(0xFF3C3C43)).copy(alpha = 76f / 255)
    Box(modifier.size(64.dp, 48.dp).alpha(if (enabled) 1f else 0.5f)
        .then(if (onCheckedChange != null) Modifier.toggleable(checked, enabled = enabled,
            role = Role.Switch, onValueChange = onCheckedChange) else Modifier), contentAlignment = Alignment.Center) {
        Box(Modifier.size(63.dp, 28.dp).background(if (checked) MaterialTheme.colorScheme.primary else off, RoundedCornerShape(50))) {
            Box(Modifier.offset { IntOffset(x.roundToPx(), 2.dp.roundToPx()) }.size(37.dp, 24.dp)
                .shadow(2.dp, RoundedCornerShape(50)).background(Color.White, RoundedCornerShape(50)))
        }
    }
}

@Composable
private fun glassFieldColors(): TextFieldColors {
    val dark = LocalNagiDarkTheme.current
    val fill = if (dark) Color.White.copy(alpha = 0.065f) else Color.Black.copy(alpha = 0.045f)
    return TextFieldDefaults.colors(focusedContainerColor = fill, unfocusedContainerColor = fill,
        errorContainerColor = fill, disabledContainerColor = fill.copy(alpha = fill.alpha * 0.5f),
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f))
}

/** Native text editing/IME stays intact; the experimental field shares the alert capsule treatment. */
@Composable
internal fun GlassTextField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, readOnly: Boolean = false, label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null, leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null, supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false, singleLine: Boolean = false, keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default, shape: Shape = OutlinedTextFieldDefaults.shape) {
    if (!liquidGlassExperiment) {
        OutlinedTextField(value, onValueChange, modifier, enabled, readOnly, label = label,
            placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
            supportingText = supportingText, isError = isError, singleLine = singleLine,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, shape = shape)
        return
    }
    TextField(value, onValueChange, modifier, enabled, readOnly,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 20.sp),
        label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
        supportingText = supportingText, isError = isError, singleLine = singleLine,
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        shape = RoundedCornerShape(24.dp), colors = glassFieldColors())
}

@Composable
internal fun GlassTextField(state: TextFieldState, modifier: Modifier = Modifier, enabled: Boolean = true,
    readOnly: Boolean = false, label: (@Composable TextFieldLabelScope.() -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null, isError: Boolean = false,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, onKeyboardAction: KeyboardActionHandler? = null,
    shape: Shape = OutlinedTextFieldDefaults.shape) {
    if (!liquidGlassExperiment) {
        OutlinedTextField(state = state, modifier = modifier, enabled = enabled, readOnly = readOnly,
            label = label, placeholder = placeholder, supportingText = supportingText, isError = isError,
            lineLimits = lineLimits, keyboardOptions = keyboardOptions, onKeyboardAction = onKeyboardAction, shape = shape)
        return
    }
    TextField(state = state, modifier = modifier, enabled = enabled, readOnly = readOnly,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 20.sp),
        label = label, placeholder = placeholder, supportingText = supportingText, isError = isError,
        lineLimits = lineLimits, keyboardOptions = keyboardOptions, onKeyboardAction = onKeyboardAction,
        shape = RoundedCornerShape(24.dp), colors = glassFieldColors())
}
