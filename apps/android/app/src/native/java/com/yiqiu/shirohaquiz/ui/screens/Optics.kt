package com.yiqiu.shirohaquiz.ui.screens

import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val LocalDockInset = compositionLocalOf { 0.dp }
internal val LocalOptics = staticCompositionLocalOf<LiveLens?> { null }

// Only the dock-sized child has an offscreen effect. The source is a display list,
// not a bitmap. Replaying it preserves scrolling and independently animated layers.
internal interface LiveLens {
    fun record(): Modifier
    fun sample(floating: Boolean, depth: Int): Modifier
    fun release()
}

@Composable
internal fun rememberOptics(enabled: Boolean): LiveLens? {
    val view = LocalView.current
    val supported = enabled && Build.VERSION.SDK_INT >= 33 && view.isHardwareAccelerated
    val lens = remember(view, supported) {
        if (supported && Build.VERSION.SDK_INT >= 33) {
            runCatching { DisplayLens() }.onFailure {
                android.util.Log.w("GlassDock", "Runtime shader unavailable", it)
            }.getOrNull()
        } else null
    }
    DisposableEffect(lens) { onDispose { lens?.release() } }
    return lens
}

// The cap has a flat center and a rounded rim. Snell's law converts the
// surface angle into a lateral displacement at the backing plane.
internal const val DOCK_SHADER = """
uniform shader scene;
uniform float2 extent;
uniform float radius;
uniform float strength;
half4 main(float2 xy) {
    float2 halfSize = extent * 0.5;
    float2 q = xy - halfSize;
    float2 interior = max(halfSize - radius, float2(0.0));
    float2 v = q - clamp(q, -interior, interior);
    float len = length(v);
    float2 normal = v / max(len, 0.001);
    float rim = smoothstep(0.12, 1.0, len / radius);
    float s = 0.94 * rim;
    float c = sqrt(1.0 - s*s);
    float transmitted = s / 1.48;
    float ct = sqrt(1.0 - transmitted*transmitted);
    float slope = (s*ct - c*transmitted) / (c*ct + s*transmitted);
    float2 p = xy - normal * (radius * strength * slope);
    float blur = 0.036 * radius;
    float2 d = float2(blur, blur);
    half4 color = scene.eval(p) * 0.40;
    color += (scene.eval(p+d) + scene.eval(p-d) + scene.eval(p+float2(d.x,-d.y))
           + scene.eval(p+float2(-d.x,d.y))) * 0.15;
    float light = max(0.0, dot(normal, float2(-0.6,-0.8)));
    color.rgb += half3(0.18 * light * rim * rim) * color.a;
    return color;
}
"""

@RequiresApi(33)
private class DisplayLens : LiveLens {
    private val shader = RuntimeShader(DOCK_SHADER)
    private val source = RenderNode("LearningOS.Scene")
    private val lens = RenderNode("LearningOS.RefractedDock")
    private var sourceOrigin = Offset.Zero
    private var delta by mutableStateOf(Offset.Zero)
    private var lastDelta = Offset.Unspecified
    private var lastDepth = -1
    private var lastScale = Offset.Zero
    private var lastRadius = -1f
    private var failed = false

    override fun record() = Modifier.onGloballyPositioned { sourceOrigin = it.positionInRoot() }
        .drawWithContent {
            val original = drawContext.canvas
            val target = original.nativeCanvas
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (!target.isHardwareAccelerated || failed || w <= 0 || h <= 0) {
                drawContent()
            } else {
                source.setPosition(0, 0, w, h)
                val recording = source.beginRecording()
                try {
                    drawContext.canvas = Canvas(recording)
                    drawContent()
                } finally {
                    drawContext.canvas = original
                    source.endRecording()
                }
                target.drawRenderNode(source)
            }
        }

    override fun sample(floating: Boolean, depth: Int) = Modifier
        .onGloballyPositioned { delta = it.positionInRoot() - sourceOrigin }
        .drawWithContent {
            val target = drawContext.canvas.nativeCanvas
            // Filter only the refracted image at reduced resolution. The foreground
            // and the original page always remain at the device's physical resolution.
            val ratio = if (depth == 1) .5f else .67f
            val w = (size.width * ratio).roundToInt()
            val h = (size.height * ratio).roundToInt()
            if (target.isHardwareAccelerated && !failed && w > 1 && h > 1) {
                val factor = Offset(w / size.width, h / size.height)
                val radius = minOf(w, h) * (if (floating) .5f else .34f)
                try {
                    if (lens.width != w || lens.height != h || radius != lastRadius || lastDepth != depth) {
                        shader.setFloatUniform("extent", w.toFloat(), h.toFloat())
                        shader.setFloatUniform("radius", radius)
                        shader.setFloatUniform("strength", if (depth == 2) .72f else .42f)
                        lens.setPosition(0, 0, w, h)
                        lens.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "scene"))
                        lastRadius = radius
                        lastDepth = depth
                    }
                    if (!lens.hasDisplayList() || delta != lastDelta || factor != lastScale) {
                        val canvas = lens.beginRecording()
                        try {
                            canvas.scale(factor.x, factor.y)
                            canvas.translate(-delta.x, -delta.y)
                            canvas.drawRenderNode(source)
                        } finally {
                            lens.endRecording()
                        }
                        lastDelta = delta
                        lastScale = factor
                    }
                    target.save()
                    try {
                        target.scale(1f / factor.x, 1f / factor.y)
                        target.drawRenderNode(lens)
                    } finally {
                        target.restore()
                    }
                } catch (e: RuntimeException) {
                    failed = true
                    android.util.Log.w("GlassDock", "Using translucent fallback", e)
                }
            }
            drawContent()
        }

    override fun release() {
        lens.discardDisplayList()
        source.discardDisplayList()
    }
}
