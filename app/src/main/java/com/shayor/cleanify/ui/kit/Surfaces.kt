package com.shayor.cleanify.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Where the three light sources sit, as fractions of the screen. Each screen has its own arrangement. */
data class Mood(val blue: Offset, val gold: Offset, val white: Offset)

object Moods {
    val Home = Mood(Offset(0.05f, 0.34f), Offset(1.05f, 0.60f), Offset(0.55f, 0.78f))
    val Browse = Mood(Offset(0.95f, 0.08f), Offset(-0.05f, 0.72f), Offset(0.6f, 0.45f))
    val Storage = Mood(Offset(0.55f, 0.02f), Offset(1.08f, 0.56f), Offset(0.3f, 0.3f))
    val Activity = Mood(Offset(0.02f, 0.14f), Offset(1.02f, 0.30f), Offset(0.5f, 0.7f))
    val Cleaning = Mood(Offset(0.25f, 0.30f), Offset(0.78f, 0.62f), Offset(0.5f, 0.46f))
}

/**
 * The light behind every screen. It lives outside navigation, so moving between screens slides the light
 * instead of replacing it. While [active] it also breathes; at rest it is still and costs nothing.
 */
@Composable
fun Backdrop(mood: Mood, active: Boolean, modifier: Modifier = Modifier) {
    val spec = spring<Float>(dampingRatio = 1f, stiffness = 22f)
    val bx = animateFloatAsState(mood.blue.x, spec, label = "bx")
    val by = animateFloatAsState(mood.blue.y, spec, label = "by")
    val gx = animateFloatAsState(mood.gold.x, spec, label = "gx")
    val gy = animateFloatAsState(mood.gold.y, spec, label = "gy")
    val wx = animateFloatAsState(mood.white.x, spec, label = "wx")
    val wy = animateFloatAsState(mood.white.y, spec, label = "wy")
    val sway = if (active) {
        rememberInfiniteTransition(label = "sway")
            .animateFloat(-1f, 1f, infiniteRepeatable(tween(4200, easing = Motion.InOut), RepeatMode.Reverse), label = "sway")
    } else null
    val swayAmount = animateFloatAsState(if (active) 1f else 0f, tween(1200), label = "swayAmount")
    val restSway = remember { mutableStateOf(0f) }
    LaunchedEffect(sway) { if (sway != null) androidx.compose.runtime.snapshotFlow { sway.value }.collect { restSway.value = it } }

    Box(modifier.fillMaxSize().drawWithCache {
        val base = Brush.verticalGradient(Tone.Base)
        val reach = size.maxDimension
        fun glow(color: Color, radius: Float) = Brush.radialGradient(
            0f to color, 0.45f to color.copy(alpha = color.alpha * 0.5f), 1f to color.copy(alpha = 0f),
            center = Offset.Zero, radius = radius,
        )
        val blue = glow(Tone.GlowBlue, reach * 0.52f)
        val gold = glow(Tone.GlowGold, reach * 0.36f)
        val white = glow(Tone.GlowWhite, reach * 0.38f)
        onDrawBehind {
            drawRect(base)
            val s = restSway.value * swayAmount.value * 0.07f
            light(blue, reach * 0.52f, bx.value + s, by.value + s * 0.6f)
            light(white, reach * 0.38f, wx.value - s, wy.value)
            light(gold, reach * 0.36f, gx.value - s, gy.value - s)
        }
    })
}

private fun DrawScope.light(brush: Brush, radius: Float, x: Float, y: Float) =
    translate(x * size.width, y * size.height) { drawCircle(brush, radius, Offset.Zero) }

/** Frosted panel: a translucent sheen with a bright rim that fades towards the lower right. */
fun Modifier.glass(shape: Shape, sheen: Float = 1f): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val end = Offset(size.width, size.height)
    val fill = glassFill(sheen, end)
    val rim = glassRim(end)
    val width = 1.dp.toPx()
    onDrawBehind {
        drawPath(path, fill)
        drawPath(path, rim, style = Stroke(width))
    }
}

internal fun glassFill(sheen: Float, end: Offset) = Brush.linearGradient(
    0f to Color.White.copy(alpha = Tone.Glass[0] * sheen),
    0.5f to Color.White.copy(alpha = Tone.Glass[1] * sheen),
    1f to Color.White.copy(alpha = Tone.Glass[2] * sheen),
    start = Offset.Zero, end = end,
)

internal fun glassRim(end: Offset) = Brush.linearGradient(
    0f to Color.White.copy(alpha = Tone.Rim[0]),
    0.5f to Color.White.copy(alpha = Tone.Rim[1]),
    1f to Color.White.copy(alpha = Tone.Rim[2]),
    start = Offset.Zero, end = end,
)

/** Solid tile that sits above the glass. */
fun Modifier.tile(shape: Shape, color: Color = Tone.Tile, lift: Dp = 10.dp): Modifier = this
    .dropShadow(shape, Shadow(radius = lift, color = Tone.Shade.copy(alpha = Tone.TileShadow), offset = DpOffset(0.dp, 3.dp)))
    .drawWithCache {
        val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        onDrawBehind { drawPath(outline, color) }
    }

/** Soft shadow that grows with [amount]. It is cut out under the shape, so see-through glass above keeps its colour. */
fun Modifier.outerShadow(shape: Shape, amount: State<Float>): Modifier = this
    .drawWithCache {
        val hole = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        onDrawWithContent { clipPath(hole, ClipOp.Difference) { this@onDrawWithContent.drawContent() } }
    }
    .dropShadow(shape) {
        val t = amount.value.coerceIn(0f, 1f)
        radius = 22.dp.toPx() * t
        offset = Offset(0f, 7.dp.toPx() * t)
        color = Tone.Shade
        alpha = Tone.LiftShadow * t
    }

/** Flat fill whose colour is read while drawing, so colour animations skip recomposition. */
fun Modifier.pillBackground(shape: Shape = Shapes.Pill, color: () -> Color): Modifier = drawWithCache {
    val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    onDrawBehind { drawPath(path, color()) }
}

/** Press sinks the element slightly; keyboard focus draws a ring. Replaces ripples everywhere. */
fun Modifier.pressable(
    shape: Shape,
    label: String? = null,
    role: Role = Role.Button,
    enabled: Boolean = true,
    depth: Float = 0.965f,
    holdLabel: String? = null,
    onHold: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val indication = PressIndication(shape, depth)
    return if (onHold == null) clickable(interactionSource = null, indication = indication, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
    else combinedClickable(
        interactionSource = null, indication = indication, enabled = enabled, onClickLabel = label, role = role,
        onLongClickLabel = holdLabel, onLongClick = onHold, onClick = onClick,
    )
}

/** The node is created on the first touch, so a row that is only scrolled past pays nothing for it. */
private class PressIndication(private val shape: Shape, private val depth: Float) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource, shape, depth)
    override fun equals(other: Any?) = other is PressIndication && other.shape == shape && other.depth == depth
    override fun hashCode() = shape.hashCode() * 31 + depth.hashCode()
}

private class PressNode(private val source: InteractionSource, private val shape: Shape, private val depth: Float) : Modifier.Node(), DrawModifierNode {
    private val sink = Animatable(1f)
    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            var down: Job? = null
            source.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> down = launch { sink.animateTo(depth, tween(90)) }
                    is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                        down?.join() // a quick tap still shows the whole movement
                        sink.animateTo(1f, Motion.lively())
                    }
                    is FocusInteraction.Focus -> focus(true)
                    is FocusInteraction.Unfocus -> focus(false)
                }
            }
        }
    }

    private fun focus(on: Boolean) {
        focused = on
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        scale(sink.value) { this@draw.drawContent() }
        if (focused) drawPath(Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@draw)) }, Tone.Ink, style = Stroke(1.5.dp.toPx()))
    }
}

/** Dissolves content at the top and bottom edge instead of cutting it off. */
fun Modifier.fadeEdges(top: Dp = 0.dp, bottom: Dp = 0.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (top > 0.dp) {
            val h = top.toPx()
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, h), size = Size(size.width, h), blendMode = BlendMode.DstIn)
        }
        if (bottom > 0.dp) {
            val h = bottom.toPx()
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - h, size.height),
                Offset(0f, size.height - h), Size(size.width, h), blendMode = BlendMode.DstIn,
            )
        }
    }

/** Traces [progress] around the outline in gold, starting from the top centre. */
fun Modifier.tracedBy(progress: State<Float>, alpha: State<Float>, shape: Shape): Modifier = drawWithCache {
    val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val measure = PathMeasure().apply { setPath(outline, true) }
    val segment = Path()
    val style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
    onDrawWithContent {
        drawContent()
        if (alpha.value > 0f) {
            val length = measure.length
            val start = size.width / 2 - 45.dp.toPx() // the path begins at the top-left corner's end
            val stop = start + length * progress.value.coerceIn(0f, 1f)
            segment.reset()
            measure.getSegment(start, stop.coerceAtMost(length), segment, true)
            if (stop > length) measure.getSegment(0f, stop - length, segment, true)
            drawPath(segment, Tone.GoldLine, alpha.value, style)
        }
    }
}

/** One clock per screen drives the staggered entrance of all its parts, and runs only the first time. */
@Stable
class Intro(played: Boolean) {
    internal val clock = Animatable(if (played) 1f else 0f)
    val finished get() = clock.value == 1f

    internal fun at(index: Int, length: Float = 520f): Float {
        if (finished) return 1f
        val t = (clock.value * TOTAL - index * STEP) / length
        return Motion.Out.transform(t.coerceIn(0f, 1f))
    }

    internal companion object {
        const val TOTAL = 1100f
        const val STEP = 48f
    }
}

@Composable
fun rememberIntro(): Intro {
    var played by rememberSaveable { mutableStateOf(false) }
    val intro = remember { Intro(played) }
    LaunchedEffect(intro) {
        intro.clock.animateTo(1f, tween(Intro.TOTAL.toInt(), easing = LinearEasing))
        played = true
    }
    return intro
}

/** Rises and fades in as part of the screen's [intro]. Only the draw phase is touched. */
fun Modifier.enter(intro: Intro, index: Int, rise: Dp = 18.dp): Modifier = graphicsLayer {
    val t = intro.at(index.coerceAtMost(11))
    alpha = t
    translationY = (1f - t) * rise.toPx()
}

/**
 * Opens [content] downwards. The height is animated in the layout itself: `AnimatedVisibility` would report its final
 * height at once inside a shared transition layout, and everything below would jump there ahead of it.
 */
@Composable
fun Unfold(open: Boolean, content: @Composable Unfolding.() -> Unit) {
    val progress = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) {
        if (open) progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 260f))
        else progress.animateTo(0f, tween(260, easing = Motion.InOut))
    }
    val present by remember { derivedStateOf { progress.value > 0f || progress.targetValue > 0f } }
    if (!open && !present) return
    val unfolding = remember { Unfolding(progress.asState()) }
    Box(
        Modifier.clipToBounds().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, (placeable.height * progress.value.coerceAtLeast(0f)).roundToInt()) { placeable.place(0, 0) }
        },
    ) { unfolding.content() }
}

@Stable
class Unfolding(private val progress: State<Float>) {
    /** Lets a part of the content rise into place, each [step] a moment after the one before. */
    fun Modifier.arrive(step: Int): Modifier = graphicsLayer {
        val t = ((progress.value - 0.25f - step * 0.18f) / 0.4f).coerceIn(0f, 1f)
        alpha = t
        translationY = (1f - t) * 14.dp.toPx()
    }
}
