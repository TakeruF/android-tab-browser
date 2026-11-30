package com.takeruf.nagi.ui.components

import com.takeruf.nagi.ui.theme.NagiShapes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.takeruf.nagi.ui.glass.glassColor
import com.takeruf.nagi.ui.glass.glassMaterial
import com.takeruf.nagi.ui.glass.liquidGlassExperiment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.takeruf.nagi.ui.theme.LocalNagiDarkTheme
import androidx.compose.ui.platform.LocalDensity
import com.takeruf.nagi.ui.glass.GlassPopupScene

/** Nested corners share a center: outer radius = inner radius + inset. */
object NagiOverflowMenuDefaults {
    // Material DropdownMenu supplies the same 8dp inset above and below its content.
    val CardInset get() = if (liquidGlassExperiment) 10.dp else 8.dp
    val ItemRadius get() = if (liquidGlassExperiment) 24.dp else NagiShapes.Radius
    val CardRadius get() = if (liquidGlassExperiment) 32.dp else ItemRadius + CardInset
    val ShadowElevation = 6.dp
    val AnchorGap = 4.dp
}

@Immutable
data class NagiMenuDimensions(
    val minWidth: Dp = 240.dp,
    val maxWidth: Dp = 320.dp,
    val rowHeight: Dp = 48.dp,
    val horizontalPadding: Dp = 12.dp,
    val verticalPadding: Dp = 12.dp,
    val iconSize: Dp = 20.dp,
    val iconTextGap: Dp = 12.dp,
    val dividerPadding: Dp = 4.dp,
)

private val TouchMenuDimensions = NagiMenuDimensions()
private val CompactMenuDimensions = NagiMenuDimensions(
    minWidth = 200.dp, maxWidth = 280.dp, rowHeight = 36.dp,
    horizontalPadding = 8.dp, verticalPadding = 6.dp,
    iconSize = 18.dp, iconTextGap = 8.dp, dividerPadding = 2.dp,
)

/** Also used by custom menu content, such as page zoom and blocking status. */
val LocalNagiMenuDimensions = staticCompositionLocalOf { TouchMenuDimensions }

@Composable
internal fun nagiMenuDimensions(): NagiMenuDimensions {
    val compact = LocalNagiUiDimensions.current.compact
    val base = if (compact) CompactMenuDimensions else TouchMenuDimensions
    // Upstream menu.tsx: W=250, PAD=10, lead=28, icon centre=40, title=64.
    // Android's existing 48/36dp touch/compact targets remain, with growing text rows.
    return if (liquidGlassExperiment) base.copy(minWidth = if (compact) 230.dp else 250.dp,
        maxWidth = if (compact) 230.dp else 250.dp, horizontalPadding = 18.dp,
        verticalPadding = if (compact) 4.dp else 6.dp, iconSize = 24.dp,
        iconTextGap = 12.dp, dividerPadding = 10.dp) else base
}

/** Place inside the trigger's Box. Material retains anchoring, scrolling, focus and animation. */
@Composable
fun NagiOverflowMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dimensions = nagiMenuDimensions()
    GlassPopupScene(enabled = expanded) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.then(if (liquidGlassExperiment) Modifier.shadow(
            NagiOverflowMenuDefaults.ShadowElevation, RoundedCornerShape(NagiOverflowMenuDefaults.CardRadius)) else Modifier)
            .glassMaterial(RoundedCornerShape(NagiOverflowMenuDefaults.CardRadius),
            MaterialTheme.colorScheme.surfaceContainerHigh).widthIn(
            min = dimensions.minWidth,
            max = dimensions.maxWidth,
        ).then(if (liquidGlassExperiment) Modifier.heightIn(max = 520.dp) else Modifier),
        offset = DpOffset(0.dp, NagiOverflowMenuDefaults.AnchorGap),
        shape = RoundedCornerShape(NagiOverflowMenuDefaults.CardRadius),
        containerColor = glassColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        tonalElevation = 0.dp,
        shadowElevation = if (liquidGlassExperiment) 0.dp else NagiOverflowMenuDefaults.ShadowElevation,
    ) {
        CompositionLocalProvider(LocalNagiMenuDimensions provides dimensions,
            LocalMinimumInteractiveComponentSize provides dimensions.rowHeight) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = NagiOverflowMenuDefaults.CardInset,
                    vertical = if (liquidGlassExperiment) 2.dp else 0.dp),
                content = content,
            )
        }
    }
    }
}

@Composable
fun NagiOverflowMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val dimensions = LocalNagiMenuDimensions.current
    val fontScale = LocalDensity.current.fontScale
    val interaction = remember { MutableInteractionSource() }
    val dark = LocalNagiDarkTheme.current
    val foreground = if (liquidGlassExperiment) {
        if (destructive) Color(if (dark) 0xFFFF4245 else 0xFFFF383C)
        else if (dark) Color.White.copy(alpha = 0.96f) else Color.Black.copy(alpha = 0.96f)
    } else if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    CompositionLocalProvider(LocalContentColor provides foreground.copy(alpha = if (enabled) 1f else 0.38f)) {
        ProvideTextStyle(if (liquidGlassExperiment) MaterialTheme.typography.bodyMedium.copy(fontSize = 17.sp,
            lineHeight = (61f / 3).sp) else MaterialTheme.typography.bodyMedium) {
            Row(
                modifier.fillMaxWidth()
                    // A minimum, not a fixed height: large accessibility fonts may grow the row.
                    .heightIn(min = if (liquidGlassExperiment && fontScale > 1f) maxOf(48.dp, dimensions.rowHeight) else dimensions.rowHeight)
                    .clip(RoundedCornerShape(NagiOverflowMenuDefaults.ItemRadius))
                    // The Material indication supplies hover/focus/press layers, all clipped to the same R.
                    .clickable(enabled = enabled, role = Role.Button, interactionSource = interaction,
                        indication = ripple(), onClick = onClick)
                    .padding(horizontal = dimensions.horizontalPadding,
                        vertical = if (liquidGlassExperiment) dimensions.verticalPadding * fontScale.coerceAtLeast(1f)
                            else dimensions.verticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimensions.iconTextGap),
            ) {
                if (leadingIcon != null) Box(Modifier.size(dimensions.iconSize), contentAlignment = Alignment.Center) {
                    if (liquidGlassExperiment) Box(Modifier.size(17.dp), contentAlignment = Alignment.Center) { leadingIcon() }
                    else leadingIcon()
                }
                Box(Modifier.weight(1f)) { text() }
            }
        }
    }
}

@Composable
fun NagiOverflowMenuDivider() {
    val dimensions = LocalNagiMenuDimensions.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = if (liquidGlassExperiment) 14.dp else dimensions.horizontalPadding,
            vertical = dimensions.dividerPadding),
        color = if (liquidGlassExperiment) (if (LocalNagiDarkTheme.current) Color.White else Color.Black).copy(alpha = 0.08f)
            else MaterialTheme.colorScheme.outlineVariant,
    )
}
