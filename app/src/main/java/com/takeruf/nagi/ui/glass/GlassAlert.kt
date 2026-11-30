package com.takeruf.nagi.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.takeruf.nagi.ui.theme.LocalNagiDarkTheme
import kotlinx.coroutines.launch

private val LocalGlassAction = staticCompositionLocalOf { false }

/*
 * Android adaptation of robinWongM/liquid-glass src/glass/alert.tsx,
 * c87b06546329bc25f71a019664d728731d44813b, Apache-2.0.
 * Preserve its 320/34/30/16/8/48 geometry, action ordering, capsule treatment,
 * 17/15 typography, light/dark dim and critically damped 1.2 -> 1 entrance.
 * Native controls retain their existing callbacks, editing and keyboard policy.
 */
@Composable
internal fun LibraryGlassAlert(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit,
    modifier: Modifier, dismissButton: (@Composable () -> Unit)?, icon: (@Composable () -> Unit)?,
    title: (@Composable () -> Unit)?, text: (@Composable () -> Unit)?, shape: Shape,
    containerColor: Color, properties: DialogProperties, destructiveConfirm: Boolean, confirmEnabled: Boolean,
    bodyScrollable: Boolean) {
    val dark = LocalNagiDarkTheme.current
    val ink = if (dark) Color.White.copy(alpha = 0.95f) else Color.Black
    val message = if (dark) Color.White.copy(alpha = 0.6f) else Color.Black.copy(alpha = 0.55f)
    Dialog(onDismissRequest, properties = DialogProperties(
        dismissOnBackPress = properties.dismissOnBackPress, dismissOnClickOutside = false,
        securePolicy = properties.securePolicy, usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false)) {
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.apply {
            setDimAmount(if (dark) 0.48f else 0.2f)
            setWindowAnimations(0)
        } }
        val scale = remember { Animatable(1.2f) }
        val opacity = remember { Animatable(0f) }
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            val fade = launch { opacity.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522.3503f)) }
            scale.animateTo(1f, spring(dampingRatio = 1f, stiffness = 522.3503f))
            fade.join()
            entered = true
        }
        GlassPopupScene {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),
            contentAlignment = Alignment.Center) {
            GlassSurface(modifier = modifier.widthIn(max = 320.dp).fillMaxWidth()
                .then(if (entered) Modifier else Modifier.graphicsLayer {
                    scaleX = scale.value; scaleY = scale.value; alpha = opacity.value
                }),
                shape = shape, color = containerColor, contentColor = ink,
                shadowElevation = 16.dp) {
                Column(Modifier.fillMaxWidth().testTag("glass-alert")) {
                    Column(Modifier.weight(1f, fill = false)
                        .then(if (bodyScrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(start = 30.dp, end = 30.dp, top = 22.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = if (text == null) Alignment.CenterHorizontally else Alignment.Start) {
                        icon?.invoke()
                        if (title != null) CompositionLocalProvider(LocalContentColor provides ink) {
                            ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp,
                                lineHeight = (61f / 3).sp, fontWeight = if (text == null) FontWeight.Normal else FontWeight.SemiBold), title)
                        }
                        if (text != null) CompositionLocalProvider(LocalContentColor provides message) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 19.sp), text)
                        }
                    }
                    GlassAlertActions(confirmButton, dismissButton, modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        destructive = destructiveConfirm, confirmEnabled = confirmEnabled)
                }
            }
        }
        }
    }
}

/** Two actions sit Cancel/Confirm; long labels stack Confirm/Cancel, without recreating them. */
@Composable
internal fun GlassAlertActions(confirm: @Composable () -> Unit, cancel: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier, destructive: Boolean = false, confirmEnabled: Boolean = true) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(destructive, cancel != null) { if (destructive && cancel != null) cancelFocus.requestFocus() }
    Layout(content = {
        GlassAlertAction(preferred = cancel != null && !destructive && confirmEnabled, destructive = destructive, content = confirm)
        if (cancel != null) GlassAlertAction(modifier = Modifier.focusRequester(cancelFocus), content = cancel)
    }, modifier = modifier.testTag("glass-alert-actions")) { children, constraints ->
        val width = constraints.maxWidth
        val gap = 8.dp.roundToPx()
        val half = ((width - gap) / 2).coerceAtLeast(0)
        val horizontal = children.size == 2 && children.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        val measured = children.map { it.measure(Constraints(minWidth = if (horizontal) half else width,
            maxWidth = if (horizontal) half else width, maxHeight = constraints.maxHeight)) }
        val height = if (horizontal) measured.maxOf { it.height } else measured.sumOf { it.height } + gap * (measured.size - 1)
        layout(width, height.coerceAtMost(constraints.maxHeight)) {
            if (horizontal) {
                measured[1].placeRelative(0, 0)
                measured[0].placeRelative(width - measured[0].width, 0)
            } else {
                var top = 0
                measured.forEach { it.placeRelative(0, top); top += it.height + gap }
            }
        }
    }
}

@Composable
internal fun GlassAlertAction(modifier: Modifier = Modifier, preferred: Boolean = false, destructive: Boolean = false,
    content: @Composable () -> Unit) {
    val dark = LocalNagiDarkTheme.current
    val fill = if (preferred) Color(if (dark) 0xFF0091FF else 0xFF0088FF)
        else if (dark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.12f)
    val ink = if (preferred) Color.White else if (destructive) Color(if (dark) 0xFFFF4245 else 0xFFFF383C)
        else if (dark) Color.White else Color.Black
    val type = MaterialTheme.typography.copy(labelLarge = MaterialTheme.typography.labelLarge.copy(
        fontSize = 17.sp, lineHeight = (61f / 3).sp, fontWeight = if (preferred) FontWeight.SemiBold else FontWeight.Medium))
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = ink), typography = type) {
        CompositionLocalProvider(LocalGlassAction provides true) {
        Box(modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).background(fill),
            propagateMinConstraints = true, contentAlignment = Alignment.Center) { content() }
        }
    }
}

/** Apply the upstream capsule geometry to the existing buttons only inside an alert action. */
@Composable
internal fun GlassTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape, colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null, border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null, content: @Composable RowScope.() -> Unit) {
    val action = LocalGlassAction.current
    TextButton(onClick = onClick, modifier = modifier, enabled = enabled,
        shape = if (action) RoundedCornerShape(50) else shape, colors = colors, elevation = elevation,
        border = border, contentPadding = if (action) PaddingValues(horizontal = 8.dp, vertical = 8.dp) else contentPadding,
        interactionSource = interactionSource, content = content)
}
