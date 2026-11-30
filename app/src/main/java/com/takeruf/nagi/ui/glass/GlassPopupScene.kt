package com.takeruf.nagi.ui.glass

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** UI-scoped host only; never retained by the ViewModel or browser sessions. */
internal class GlassHost(val window: Window, val view: View)

/**
 * Popup/Dialog windows refract the real Activity underneath them. PixelCopy reads
 * that one Window, so the overlay never captures itself and cannot feed back.
 * Captures exist only in memory while this visible overlay is composed/resumed.
 */
@Composable
internal fun GlassPopupScene(enabled: Boolean = true, content: @Composable () -> Unit) {
    val scene = LocalGlassScene.current
    val owner = LocalLifecycleOwner.current
    val host = scene.host
    val source = remember(host) { GlassSource(null) }
    LaunchedEffect(host, owner, enabled) {
        if (!liquidGlassExperiment || Build.VERSION.SDK_INT < 33 || host == null || !enabled) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val handler = Handler(Looper.getMainLooper())
            try {
                while (true) {
                    val view = host.view
                    if (view.isShown && view.width > 0 && view.height > 0) {
                        val scale = minOf(1f, 768f / maxOf(view.width, view.height))
                        val bitmap = createBitmap((view.width * scale).roundToInt().coerceAtLeast(1),
                            (view.height * scale).roundToInt().coerceAtLeast(1))
                        val copied = suspendCancellableCoroutine { continuation ->
                            try {
                                PixelCopy.request(host.window, bitmap, { result ->
                                    if (continuation.isActive) continuation.resume(result == PixelCopy.SUCCESS)
                                }, handler)
                            } catch (_: IllegalArgumentException) {
                                continuation.resume(false) // Window not drawn/detached: keep the last valid backdrop.
                            }
                        }
                        if (copied) {
                            val location = IntArray(2)
                            view.getLocationOnScreen(location)
                            source.frame = GlassFrame(bitmap, Rect(location[0].toFloat(), location[1].toFloat(),
                                (location[0] + view.width).toFloat(), (location[1] + view.height).toFloat()))
                        }
                    } else source.frame = null
                    delay(100) // Bounded 10 Hz GPU readback, only while a native overlay is present.
                }
            } finally { source.frame = null }
        }
    }
    // Keep the provider structure stable while the first asynchronous copy arrives.
    val backdrop = if (enabled && liquidGlassExperiment && Build.VERSION.SDK_INT >= 33 && host != null) source else scene.page
    CompositionLocalProvider(LocalGlassScene provides scene.copy(page = backdrop), content = content)
}
