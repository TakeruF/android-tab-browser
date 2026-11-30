package com.takeruf.nagi.ui.glass

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import com.takeruf.nagi.ui.theme.LocalNagiDarkTheme
import kotlin.math.roundToInt

/** A shared theme-colored environment for native panels outside the webpage bounds. */
@Composable
internal fun GlassScene(page: GlassSource?, content: @Composable () -> Unit) {
    if (!liquidGlassExperiment) { content(); return }
    val colors = MaterialTheme.colorScheme
    val window = LocalWindowInfo.current.containerSize
    val view = LocalView.current
    val dark = LocalNagiDarkTheme.current
    // Glass needs a quiet backing plane; tint belongs to controls and selection.
    val background = (if (dark) Color(0xFF131416) else Color(0xFFF4F4F7)).toArgb()
    val accent = colors.primary.copy(alpha = if (dark) 0.09f else 0.055f).toArgb()
    val secondary = colors.tertiary.copy(alpha = if (dark) 0.06f else 0.035f).toArgb()
    val host = remember(view) {
        generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()?.window?.let { GlassHost(it, it.decorView) }
    }
    val environment = remember(window, background, accent, secondary) {
        val width = window.width.coerceAtLeast(1)
        val height = window.height.coerceAtLeast(1)
        val scale = minOf(1f, 512f / maxOf(width, height))
        val bitmap = createBitmap((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
        val canvas = Canvas(bitmap)
        canvas.drawColor(background)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun glow(x: Float, y: Float, radius: Float, color: Int) {
            paint.shader = RadialGradient(x * bitmap.width, y * bitmap.height, radius * maxOf(bitmap.width, bitmap.height),
                intArrayOf(color, color and 0x00ffffff), null, Shader.TileMode.CLAMP)
            canvas.drawPaint(paint)
        }
        glow(0.06f, 0.1f, 0.75f, accent)
        glow(0.95f, 0.55f, 0.6f, secondary)
        glow(0.25f, 1.05f, 0.7f, accent)
        GlassFrame(bitmap, screenBounds(Rect(0f, 0f, width.toFloat(), height.toFloat()), view), smooth = true)
    }
    val scene = remember(page, environment, host) { GlassSceneData(page, environment, host) }
    CompositionLocalProvider(LocalGlassScene provides scene) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().glassEnvironment())
            content()
        }
    }
}

/** Paint the identical shared image, with screen alignment, beneath translucent panels. */
internal fun Modifier.glassEnvironment(): Modifier = composed {
    if (!liquidGlassExperiment) return@composed this
    val frame = LocalGlassScene.current.environment ?: return@composed this
    val view = LocalView.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    onGloballyPositioned { bounds = screenBounds(it.boundsInWindow(), view) }.drawBehind {
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.withClip(0f, 0f, size.width, size.height) {
                drawBitmap(frame.bitmap, null, RectF(frame.bounds.left - bounds.left, frame.bounds.top - bounds.top,
                    frame.bounds.right - bounds.left, frame.bounds.bottom - bounds.top), paint)
            }
        }
    }
}
