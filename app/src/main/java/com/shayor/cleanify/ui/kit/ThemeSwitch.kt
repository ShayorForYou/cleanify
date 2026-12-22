package com.shayor.cleanify.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

enum class ThemeMode(val label: String) {
    Light("Light"), Dark("Dark"), Auto("Auto");

    val next get() = entries[(ordinal + 1) % entries.size]

    fun isDark(system: Boolean) = this == Dark || this == Auto && system

    companion object {
        /** Light until the reader chooses something else. */
        fun of(saved: String?) = entries.find { it.name == saved } ?: Light
    }
}

@Stable
private class ThemeState(val mode: () -> ThemeMode, val choose: (ThemeMode, Offset) -> Unit)

private val LocalTheme = staticCompositionLocalOf { ThemeState({ ThemeMode.Light }) { _, _ -> } }

/**
 * Lets the other theme spread over the app in a growing circle. The old look is kept as a picture on top and cut
 * away, so the screen underneath is the real one from the first frame.
 */
@Composable
fun ThemeHost(mode: () -> ThemeMode, onChange: (ThemeMode) -> Unit, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val spread = remember { Animatable(0f) }
    var recording by remember { mutableStateOf(false) }
    var before by remember { mutableStateOf<ImageBitmap?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val hole = remember { Path() }

    val theme = remember {
        ThemeState(mode) { chosen, at ->
            if (!recording && before == null) scope.launch {
                try {
                    recording = true
                    repeat(2) { withFrameNanos { } } // one frame to notice the flag, one to fill the layer
                    val picture = layer.toImageBitmap()
                    spread.snapTo(0f)
                    origin = at
                    before = picture
                    recording = false
                    val was = Tone.dark
                    onChange(chosen)
                    // Only the system knows whether it is dark right now, and it answers a moment later.
                    if (chosen == ThemeMode.Auto) withTimeoutOrNull(150) { snapshotFlow { Tone.dark }.first { it != was } }
                    if (Tone.dark == was) return@launch // nothing to spread; the button shows the change
                    spread.animateTo(1f, tween(760, easing = Motion.InOut))
                } finally {
                    recording = false
                    before = null
                }
            }
        }
    }
    CompositionLocalProvider(LocalTheme provides theme) {
        Box(
            Modifier.fillMaxSize().drawWithContent {
                if (recording) {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                } else drawContent()
                before?.let { picture ->
                    val reach = hypot(max(origin.x, size.width - origin.x), max(origin.y, size.height - origin.y))
                    hole.reset()
                    hole.addOval(Rect(origin, reach * spread.value))
                    // The button itself is never frozen, so its icon starts moving at once.
                    val side = BUTTON.toPx()
                    val button = Path().apply { addOutline(Shapes.Tile.createOutline(Size(side, side), layoutDirection, this@drawWithContent)) }
                    button.translate(origin - Offset(side, side) / 2f)
                    hole.op(hole, button, PathOperation.Union)
                    clipPath(hole, ClipOp.Difference) { drawImage(picture) }
                }
            },
        ) { content() }
    }
}

private val BUTTON = 44.dp

/** Each tap moves on to the next theme: light, dark, automatic. A ring of light leaves the button as it changes. */
@Composable
fun ThemeButton(modifier: Modifier = Modifier) {
    val theme = LocalTheme.current
    val mode = theme.mode()
    var center by remember { mutableStateOf(Offset.Zero) }
    val ring = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(mode) }
    LaunchedEffect(mode) {
        if (mode == shown) return@LaunchedEffect
        shown = mode
        ring.snapTo(0f)
        ring.animateTo(1f, tween(900, easing = Motion.Out))
    }
    Box(
        modifier.size(BUTTON).onGloballyPositioned { center = it.boundsInRoot().center }.drawWithCache {
            val edge = Path().apply { addOutline(Shapes.Tile.createOutline(size, layoutDirection, this@drawWithCache)) }
            onDrawBehind {
                val t = ring.value
                if (t < 1f) scale(1f + 0.5f * t) { drawPath(edge, Tone.Gold, (1f - t) * 0.9f, Stroke(2.dp.toPx() * (1f - t * 0.6f))) }
            }
        }.pressable(Shapes.Tile, "switch to ${mode.next.label.lowercase()}", depth = 0.9f) { theme.choose(mode.next, center) }
            .glass(Shapes.Tile, 1.2f).semantics { contentDescription = "${mode.label} theme" },
        Alignment.Center,
    ) { ThemeGlyph(mode) }
}

/**
 * A sun whose rays pull in while a shadow slides across it and leaves a crescent. For automatic the sun grows and an A
 * is written inside it.
 */
@Composable
private fun ThemeGlyph(mode: ThemeMode, size: Dp = 20.dp) {
    val night = animateFloatAsState(if (mode == ThemeMode.Dark) 1f else 0f, Motion.soft(), label = "night")
    val automatic = animateFloatAsState(if (mode == ThemeMode.Auto) 1f else 0f, Motion.soft(), label = "automatic")
    // Counts whole turns, so the rays always end where they started.
    val turn = animateFloatAsState(if (mode == ThemeMode.Auto) 2 * Math.PI.toFloat() else 0f, tween(900, easing = Motion.Out), label = "turn")
    val body = remember { Path() }
    val shadow = remember { Path() }
    Canvas(Modifier.size(size)) {
        val color = Tone.Ink
        val u = this.size.width / 24f
        val v = night.value.coerceIn(0f, 1.2f)
        val auto = automatic.value.coerceIn(0f, 1f)
        val stroke = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round)
        val middle = Offset(12 * u, 12 * u)
        val radius = (4f + 3.6f * v + 2.9f * auto) * u
        // The bite comes in from the upper right and stops where the crescent looks best.
        val bite = middle + Offset(12f - 8f * v, -12f + 8f * v) * u
        body.reset(); body.addOval(Rect(middle, radius))
        shadow.reset(); shadow.addOval(Rect(bite, radius * 0.86f))
        clipPath(shadow, ClipOp.Difference) { drawPath(body, color, style = stroke) }
        clipPath(body) { drawPath(shadow, color, style = stroke) }
        // The letter is written like by hand: up the left leg, down the right one, then the bar.
        fun line(from: Offset, to: Offset, start: Float, end: Float) {
            val t = ((auto - start) / (end - start)).coerceIn(0f, 1f)
            if (t > 0f) drawLine(color, middle + from * u, middle + (from + (to - from) * t) * u, stroke.width, StrokeCap.Round)
        }
        line(Offset(-2.7f, 3.2f), Offset(0f, -3.6f), 0.3f, 0.6f)
        line(Offset(0f, -3.6f), Offset(2.7f, 3.2f), 0.6f, 0.85f)
        line(Offset(-1.7f, 1f), Offset(1.7f, 1f), 0.85f, 1f)
        val rays = (1f - v * 1.6f).coerceIn(0f, 1f)
        if (rays > 0f) for (i in 0 until 8) {
            val angle = i * Math.PI.toFloat() / 4 + v - turn.value
            val way = Offset(cos(angle), sin(angle))
            val from = 7f + 2.2f * auto
            drawLine(color, middle + way * (from * u), middle + way * ((from + (2.3f - 0.7f * auto) * rays) * u), stroke.width, StrokeCap.Round, alpha = rays)
        }
    }
}
