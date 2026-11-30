package com.takeruf.nagi.ui.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.graphics.createBitmap
import com.takeruf.nagi.BuildConfig
import com.takeruf.nagi.browser.engine.AndroidEngineSurface
import com.takeruf.nagi.browser.engine.BrowserEngine
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Debug opt-in only. Release always keeps its existing layout and materials. */
internal val liquidGlassExperiment: Boolean get() = BuildConfig.LIQUID_GLASS_EXPERIMENT

internal data class GlassFrame(val bitmap: Bitmap, val bounds: Rect, val smooth: Boolean = false)

@Stable
internal class GlassSource(val engine: BrowserEngine?) {
    var frame by mutableStateOf<GlassFrame?>(null)
}

internal data class GlassSceneData(val page: GlassSource? = null, val environment: GlassFrame? = null,
    val host: GlassHost? = null)
internal val LocalGlassScene = staticCompositionLocalOf { GlassSceneData() }

/** Popup/Dialog windows must sample the same screen coordinates as the Activity. */
internal fun screenBounds(bounds: Rect, view: android.view.View): Rect {
    val screen = IntArray(2)
    val window = IntArray(2)
    view.getLocationOnScreen(screen)
    view.getLocationInWindow(window)
    return bounds.translate(androidx.compose.ui.geometry.Offset((screen[0] - window[0]).toFloat(),
        (screen[1] - window[1]).toFloat()))
}

/**
 * A bounded, memory-only texture of this visible native surface, never the whole window.
 * Capturing the source alone avoids recursively capturing our own glass/controls.
 * Software WebView drawing can omit video/GL surfaces; this is an experimental renderer.
 */
@Composable
internal fun rememberGlassSource(engine: BrowserEngine?, enabled: Boolean = true): GlassSource? {
    if (!liquidGlassExperiment || Build.VERSION.SDK_INT < 33 || !enabled) return null
    val inherited = LocalGlassScene.current.page
    if (inherited != null && inherited.engine === engine) return inherited
    val view = (engine as? AndroidEngineSurface)?.surface ?: return null
    val owner = LocalLifecycleOwner.current
    val source = remember(view) { GlassSource(engine) }
    LaunchedEffect(view, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                while (true) {
                    if (view.isShown && view.width > 0 && view.height > 0) {
                        val scale = minOf(1f, 512f / maxOf(view.width, view.height))
                        val bitmap = createBitmap((view.width * scale).roundToInt().coerceAtLeast(1),
                            (view.height * scale).roundToInt().coerceAtLeast(1))
                        val canvas = Canvas(bitmap)
                        canvas.scale(bitmap.width.toFloat() / view.width, bitmap.height.toFloat() / view.height)
                        canvas.translate(-view.scrollX.toFloat(), -view.scrollY.toFloat())
                        view.draw(canvas)
                        val location = IntArray(2)
                        view.getLocationOnScreen(location)
                        source.frame = GlassFrame(bitmap, Rect(location[0].toFloat(), location[1].toFloat(),
                            (location[0] + view.width).toFloat(), (location[1] + view.height).toFloat()))
                    } else source.frame = null
                    // 5 Hz, <= 512 px longest edge; no persistent screenshots or hidden-tab work.
                    delay(200)
                }
            } finally { source.frame = null }
        }
    }
    return source
}

@Composable
internal fun rememberGlassFrame(engine: BrowserEngine?, enabled: Boolean = true): GlassFrame? =
    rememberGlassSource(engine, enabled)?.frame

/** Paint behind existing native Compose controls, leaving their input and semantics intact. */
internal fun Modifier.liquidGlass(frame: GlassFrame? = null, radius: Dp = 24.dp,
    shape: Shape? = null, color: Color? = null, holdingTone: Float? = null,
    extendPageEdges: Boolean = false): Modifier = composed {
    if (!liquidGlassExperiment) return@composed this
    val tint = color ?: MaterialTheme.colorScheme.surface
    val tone = holdingTone ?: 0f
    val scene = LocalGlassScene.current
    val view = LocalView.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val renderer = remember {
        if (Build.VERSION.SDK_INT >= 33) GlassRenderer() else null
    }
    onGloballyPositioned { bounds = screenBounds(it.boundsInWindow(), view) }.drawWithCache {
        val corner = minOf(radius.toPx(), size.height / 2f)
        val rounded = (shape?.createOutline(size, layoutDirection, this) as? Outline.Rounded)?.roundRect
        val corners = if (shape == null) floatArrayOf(corner, corner, corner, corner)
            else if (rounded == null) floatArrayOf(0f, 0f, 0f, 0f)
            else floatArrayOf(rounded.topLeftCornerRadius.x, rounded.topRightCornerRadius.x,
                rounded.bottomRightCornerRadius.x, rounded.bottomLeftCornerRadius.x)
        onDrawBehind {
            if (Build.VERSION.SDK_INT >= 33 && renderer != null) {
                drawIntoCanvas { canvas ->
                    renderer.draw(canvas.nativeCanvas, size.width, size.height, corners, density, bounds,
                        frame ?: scene.page?.frame, scene.environment, tint, tone, extendPageEdges)
                }
            } else {
                val outline = shape?.createOutline(size, layoutDirection, this)
                if (outline != null) drawOutline(outline, tint.copy(alpha = 0.96f))
                else drawRoundRect(tint.copy(alpha = 0.96f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner))
            }
        }
    }
}

@RequiresApi(33)
private class GlassRenderer {
    private val shader = RuntimeShader(LIQUID_GLASS_AGSL)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = this@GlassRenderer.shader }
    private val fallback = createBitmap(1, 1)

    fun draw(canvas: Canvas, width: Float, height: Float, corners: FloatArray, density: Float,
        bounds: Rect, frame: GlassFrame?, environment: GlassFrame?, tint: Color, tone: Float, extendEdges: Boolean) {
        if (width <= 0 || height <= 0) return
        fallback.eraseColor(tint.toArgb())
        val bitmap = frame?.bitmap ?: fallback
        shader.setInputShader("source", BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        })
        val backdrop = environment?.bitmap ?: fallback
        shader.setInputShader("environment", BitmapShader(backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        })
        shader.setFloatUniform("extent", width, height)
        shader.setFloatUniform("corners", corners)
        shader.setFloatUniform("pixel", density)
        shader.setColorUniform("tint", tint.toArgb())
        shader.setFloatUniform("holdingTone", tone)
        shader.setFloatUniform("dark", if (tint.luminance() < 0.3f) 1f else 0f)
        shader.setFloatUniform("hasPage", if (frame == null) 0f else 1f)
        shader.setFloatUniform("smoothBackdrop", if (frame == null && environment?.smooth != false) 1f else 0f)
        shader.setFloatUniform("extendEdges", if (extendEdges) 1f else 0f)
        shader.setFloatUniform("sourceExtent", frame?.bounds?.width ?: width, frame?.bounds?.height ?: height)
        shader.setFloatUniform("sourceScale", bitmap.width / (frame?.bounds?.width ?: width),
            bitmap.height / (frame?.bounds?.height ?: height))
        shader.setFloatUniform("sourceOffset", bounds.left - (frame?.bounds?.left ?: bounds.left),
            bounds.top - (frame?.bounds?.top ?: bounds.top))
        shader.setFloatUniform("environmentScale", backdrop.width / (environment?.bounds?.width ?: width),
            backdrop.height / (environment?.bounds?.height ?: height))
        shader.setFloatUniform("environmentOffset", bounds.left - (environment?.bounds?.left ?: bounds.left),
            bounds.top - (environment?.bounds?.top ?: bounds.top))
        canvas.drawRect(0f, 0f, width, height, paint)
    }
}

/*
 * Partial WGSL -> AGSL port of robinWongM/liquid-glass, Apache-2.0.
 * Upstream c87b06546329bc25f71a019664d728731d44813b:
 * src/glass/material/shader.ts (sphereProfile, inner/outer refraction),
 * src/glass/material/highlight.ts (keyFillBand, directional key/fill).
 * IOS26_5 recipe: negative inner refraction, size-dependent heights and blur,
 * neutral face black/white/fill and one-point directional rim.
 * Modified by TakeruF: analytic SDF/normals, bounded Gaussian sampling instead
 * of WebGPU mip levels, Android theme accents and SDR output.
 * This is not the complete upstream renderer or its iOS material calibration.
 */
internal const val LIQUID_GLASS_AGSL = """
uniform shader source;
uniform shader environment;
uniform float2 extent;
uniform float2 sourceScale;
uniform float2 sourceOffset;
uniform float4 corners;
uniform float2 sourceExtent;
uniform float2 environmentScale;
uniform float2 environmentOffset;
uniform float hasPage;
uniform float smoothBackdrop;
uniform float extendEdges;
uniform float holdingTone;
uniform float dark;
uniform float pixel;
layout(color) uniform half4 tint;

float sdf(float2 p) {
    float radius = p.y < extent.y * 0.5 ? (p.x < extent.x * 0.5 ? corners.x : corners.y)
        : (p.x < extent.x * 0.5 ? corners.w : corners.z);
    float2 q = abs(p - extent * 0.5) - (extent * 0.5 - radius);
    return length(max(q, float2(0))) + min(max(q.x, q.y), 0.0) - radius;
}
float sphereProfile(float amount, float inverseHeight, float distance) {
    float t = clamp(inverseHeight * -distance, 0.0, 1.0);
    return amount * (1.0 - clamp(sqrt((2.0 - t) * t), 0.0, 1.0));
}
float keyFillBand(float depth, float width, float aa, float curvature) {
    float t = clamp(depth / width, 0.0, 1.0);
    float hard = t < 1.0 ? 1.0 : 0.0;
    return mix(hard, 1.0 - t, curvature) * clamp(depth / aa + 0.5, 0.0, 1.0)
        * clamp((width - depth) / aa + 0.5, 0.0, 1.0);
}
half4 sampleAt(float2 p) {
    float2 sourcePoint = p + sourceOffset;
    if (hasPage > 0.0 && (extendEdges > 0.0 || (all(greaterThanEqual(sourcePoint, float2(0)))
        && all(lessThanEqual(sourcePoint, sourceExtent))))) return source.eval(sourcePoint * sourceScale);
    return environment.eval((p + environmentOffset) * environmentScale);
}
float gaussianWeight(int i) {
    if (i == 0 || i == 4) return 1.0;
    if (i == 1 || i == 3) return 4.0;
    return 6.0;
}
half4 blurred(float2 p, float r) {
    // The procedural environment is already low-frequency; filtering it 25 times
    // per pixel adds work to full-screen settings/search without visible detail.
    if (smoothBackdrop > 0.0) return sampleAt(p);
    half4 c = half4(0);
    for (int y = 0; y < 5; y++) {
        for (int x = 0; x < 5; x++) {
            c += sampleAt(p + float2(float(x - 2), float(y - 2)) * r)
                * (gaussianWeight(x) * gaussianWeight(y) / 256.0);
        }
    }
    return c;
}
half4 main(float2 p) {
    float d = sdf(p);
    float coverage = clamp(0.5 - d, 0.0, 1.0);
    if (coverage <= 0.0) return half4(0);
    float2 gradient = float2(sdf(p + float2(0.5, 0)) - sdf(p - float2(0.5, 0)),
        sdf(p + float2(0, 0.5)) - sdf(p - float2(0, 0.5)));
    float2 normal = gradient / max(length(gradient), 0.0001);
    float minimum = min(extent.x, extent.y);
    float domain = min(minimum, 2.0 * max(max(corners.x, corners.y), max(corners.z, corners.w)));
    domain = max(domain, 48.0 * pixel);
    float inner = sphereProfile(max(-0.8 * minimum, -60.0 * pixel),
        1.0 / max(min(0.25 * minimum, 20.0 * pixel), 0.001), d);
    float outer = sphereProfile(0.2 * domain, 1.0 / (0.125 * domain), d);
    float baseBlur = mix(4.0 / 3.0, 4.0, clamp((domain / pixel - 48.0) / 112.0, 0.0, 1.0)) * 1.6 * pixel;
    float blur = baseBlur * mix(1.0, 0.5, clamp((d + minimum * 0.5) / max(minimum * 0.5 - pixel, pixel), 0.0, 1.0));
    half4 refracted = blurred(p + normal * inner, blur);
    if (d > -pixel) refracted = mix(refracted, blurred(p + normal * outer, blur * 0.5),
        clamp(d + pixel, 0.0, 1.0) * 0.3);
    half3 rgb = refracted.rgb / max(refracted.a, 0.0001);
    // IOS26_5 face colour matrix, followed by its 40% neutral fill.
    half luminance = dot(rgb, half3(0.2125, 0.7154, 0.0721));
    half black = mix(0.5, 0.2, dark);
    half white = mix(1.03, 0.6, dark);
    rgb += black + (white - black) * luminance - luminance;
    rgb = mix(rgb, half3(1.0 - dark), 0.4) * 0.97;
    float chroma = max(max(tint.r, tint.g), tint.b) - min(min(tint.r, tint.g), tint.b);
    rgb = mix(rgb, tint.rgb, min(chroma * 0.8, 0.18));
    rgb = mix(rgb, tint.rgb, holdingTone);
    float band = keyFillBand(-d, 1.0 * pixel, 1.0, 0.7);
    float key = band * clamp((dot(normal, float2(-0.7071, -0.7071)) - 0.1) / 0.9, 0.0, 1.0);
    float fill = band * clamp((dot(normal, float2(0.7071, 0.7071)) - 0.1) / 0.9, 0.0, 1.0);
    rgb = mix(rgb, half3(1), (key * 0.5 + fill * 0.22) * mix(1.0, 0.32, dark));
    return half4(clamp(rgb, half3(0), half3(1)) * coverage, coverage);
}
"""
