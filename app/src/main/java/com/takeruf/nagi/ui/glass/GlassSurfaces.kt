package com.takeruf.nagi.ui.glass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** Material still owns hit targets, focus, selected state, indication and accessibility. */
@Composable
internal fun GlassSurface(modifier: Modifier = Modifier, shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface, contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp, shadowElevation: Dp = 0.dp, border: BorderStroke? = null,
    content: @Composable () -> Unit) {
    Surface(modifier.glassSurface(shape, color, shadowElevation), shape, glassColor(color), contentColor,
        tonalElevation, if (liquidGlassExperiment) 0.dp else shadowElevation, border, content)
}

@Composable
internal fun GlassSurface(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = RectangleShape, color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color), tonalElevation: Dp = 0.dp, shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null, interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit) {
    Surface(onClick, modifier.glassSurface(shape, color, shadowElevation), enabled, shape, glassColor(color), contentColor,
        tonalElevation, if (liquidGlassExperiment) 0.dp else shadowElevation, border, interactionSource, content)
}

@Composable
internal fun GlassSurface(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, shape: Shape = RectangleShape, color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color), tonalElevation: Dp = 0.dp, shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null, interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit) {
    Surface(selected, onClick, modifier.glassSurface(shape, color, shadowElevation), enabled, shape, glassColor(color), contentColor,
        tonalElevation, if (liquidGlassExperiment) 0.dp else shadowElevation, border, interactionSource, content)
}

// Surface appends its own shadow after the caller modifier. With transparent native
// fill that shadow would cover our shader and expose its rectangular inner cutout.
// Put the shadow outside the glass so the material covers the shadow's interior.
private fun Modifier.glassSurface(shape: Shape, color: Color, elevation: Dp): Modifier =
    if (liquidGlassExperiment) shadow(elevation, shape, clip = false).glassMaterial(shape, color) else this

internal fun glassColor(color: Color): Color = if (liquidGlassExperiment) Color.Transparent else color

/** Transparent surfaces remain transparent; selection and accent colors keep their own tint. */
internal fun Modifier.glassMaterial(shape: Shape, color: Color): Modifier =
    if (liquidGlassExperiment && color.alpha > 0f) liquidGlass(shape = shape, color = color) else this

internal fun Modifier.glassBackground(color: Color, shape: Shape = RectangleShape): Modifier =
    if (liquidGlassExperiment) glassMaterial(shape, color) else background(color, shape)

@Composable
internal fun GlassAlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null, title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null, shape: Shape = if (liquidGlassExperiment) RoundedCornerShape(34.dp) else AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(), destructiveConfirm: Boolean = false, confirmEnabled: Boolean = true,
    bodyScrollable: Boolean = true) {
    if (liquidGlassExperiment) LibraryGlassAlert(onDismissRequest, confirmButton, modifier, dismissButton,
        icon, title, text, shape, containerColor, properties, destructiveConfirm, confirmEnabled, bodyScrollable)
    else AlertDialog(onDismissRequest, confirmButton, modifier, dismissButton,
        icon, title, text, shape, containerColor, iconContentColor, titleContentColor,
        textContentColor, tonalElevation, properties)
}
