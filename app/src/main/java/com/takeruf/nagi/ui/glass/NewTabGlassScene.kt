package com.takeruf.nagi.ui.glass

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.createBitmap
import com.takeruf.nagi.browser.newtab.NewTabPhotoStore
import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.domain.model.NewTabBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Sample only the saved background, excluding search/shortcut controls to avoid feedback. */
@Composable
internal fun NewTabGlassScene(settings: BrowserSettings, bounds: Rect, content: @Composable () -> Unit) {
    if (!liquidGlassExperiment) { content(); return }
    val inherited = LocalGlassScene.current
    val context = LocalContext.current.applicationContext
    val filename = settings.newTabPhoto.takeIf { settings.newTabBackground == NewTabBackground.PHOTO }
    val photo by produceState<Bitmap?>(null, filename) {
        value = null
        value = withContext(Dispatchers.IO) {
            NewTabPhotoStore.file(context, filename)?.takeIf { it.isFile }?.let { file ->
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, size)
                var sample = 1
                while (maxOf(size.outWidth, size.outHeight) / sample > 512) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
    }
    val base = MaterialTheme.colorScheme.surface.toArgb()
    val frame = remember(settings.newTabBackground, settings.newTabColor, bounds, photo, inherited.environment, base) {
        if (bounds.width <= 0f || bounds.height <= 0f) return@remember inherited.environment
        val scale = minOf(1f, 512f / maxOf(bounds.width, bounds.height))
        val bitmap = createBitmap((bounds.width * scale).roundToInt().coerceAtLeast(1),
            (bounds.height * scale).roundToInt().coerceAtLeast(1))
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawColor(base)
        val color = Color(settings.newTabColor or 0xFF000000).toArgb()
        when (settings.newTabBackground) {
            NewTabBackground.DEFAULT -> inherited.environment?.let { environment ->
                canvas.drawBitmap(environment.bitmap, null, RectF((environment.bounds.left - bounds.left) * scale,
                    (environment.bounds.top - bounds.top) * scale, (environment.bounds.right - bounds.left) * scale,
                    (environment.bounds.bottom - bounds.top) * scale), paint)
            }
            NewTabBackground.SOLID -> canvas.drawColor(color)
            NewTabBackground.GRADIENT -> {
                paint.shader = LinearGradient(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(),
                    color, 0xFF172C3A.toInt(), Shader.TileMode.CLAMP)
                canvas.drawPaint(paint)
            }
            NewTabBackground.PHOTO -> {
                photo?.let { image ->
                    val crop = maxOf(bitmap.width.toFloat() / image.width, bitmap.height.toFloat() / image.height)
                    val left = (bitmap.width - image.width * crop) / 2
                    val top = (bitmap.height - image.height * crop) / 2
                    canvas.drawBitmap(image, null, RectF(left, top, left + image.width * crop, top + image.height * crop), paint)
                }
                canvas.drawColor(0x1F000000)
            }
        }
        GlassFrame(bitmap, bounds, smooth = settings.newTabBackground != NewTabBackground.PHOTO)
    }
    CompositionLocalProvider(LocalGlassScene provides inherited.copy(page = null, environment = frame), content = content)
}
