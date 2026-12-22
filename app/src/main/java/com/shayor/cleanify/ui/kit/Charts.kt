package com.shayor.cleanify.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.data.Bucket
import com.shayor.cleanify.ui.bytes
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Interpolates a fixed-length list of values, picking up from wherever the last change had got to. */
private class Morph(initial: FloatArray) {
    private var from = initial
    private var to = initial
    val progress = Animatable(1f)

    operator fun get(i: Int) = from[i] + (to[i] - from[i]) * progress.value

    suspend fun moveTo(target: FloatArray) {
        if (target.contentEquals(to)) return
        val now = FloatArray(target.size) { get(it) }
        progress.snapTo(0f)
        from = now
        to = target
        progress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 130f))
    }
}

/** Everything the timeline draws, scaled 0..1 on one shared axis for the lines and one for the slot bars. */
private fun List<Bucket>.scaled(): FloatArray {
    val peak = max(1L, maxOf { max(it.added, it.freed) }).toFloat()
    val slotPeak = max(1L, maxOf { b -> b.slots.max() }).toFloat()
    val slots = flatMap { it.slots }
    return FloatArray(size * 2 + slots.size) { i ->
        when {
            i < size -> this[i].added / peak
            i < size * 2 -> this[i - size].freed / peak
            else -> slots[i - size * 2] / slotPeak
        }
    }
}

@Composable
private fun rememberMorph(buckets: List<Bucket>): Morph {
    val morph = remember { Morph(buckets.scaled()) }
    LaunchedEffect(buckets) { morph.moveTo(buckets.scaled()) }
    return morph
}

@Composable
private fun rememberReveal(delay: Int): Animatable<Float, *> {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(1300, delay, Motion.InOut)) }
    return reveal
}

private fun DrawScope.trend(morph: Morph, offset: Int, count: Int, top: Float, bottom: Float, color: Color, width: Dp, reveal: Float) {
    val cell = size.width / count
    fun y(i: Int) = bottom - (bottom - top) * morph[offset + i]
    val path = Path().apply {
        moveTo(0f, y(0))
        for (i in 0 until count) lineTo((i + 0.5f) * cell, y(i))
        lineTo(size.width, y(count - 1))
    }
    clipRect(right = size.width * reveal) {
        drawPath(path, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.cornerPathEffect(10.dp.toPx())))
    }
}

/** Two bare lines for a card. The full chart behind it carries the axis and values. */
@Composable
fun MiniTrend(buckets: List<Bucket>, modifier: Modifier = Modifier) {
    val morph = rememberMorph(buckets)
    val reveal = rememberReveal(420)
    Canvas(modifier) {
        val pad = 3.dp.toPx()
        trend(morph, 0, buckets.size, pad, size.height - pad, Tone.Blue, 1.6.dp, reveal.value)
        trend(morph, buckets.size, buckets.size, pad, size.height - pad, Tone.GoldLine, 1.6.dp, reveal.value)
    }
}

/**
 * Space over time. Pale bars show when inside each step files arrived; the lines compare what was added with what
 * was freed. Drag or tap to move the marker; the labels below are selectable too.
 */
@Composable
fun TrendChart(buckets: List<Bucket>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val morph = rememberMorph(buckets)
    val reveal = rememberReveal(180)
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val marker = animateFloatAsState(selected + 0.5f, spring(0.72f, 320f), label = "marker")
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState<(Int) -> Unit> {
        if (it != current) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onSelect(it)
        }
    }
    val bucket = buckets[selected]
    val tip = remember(bucket) { measurer.measure(bytes(bucket.added), Type.Meta) }

    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(176.dp)
                .pointerInput(buckets.size) {
                    fun at(x: Float) = (x / size.width * buckets.size).toInt().coerceIn(0, buckets.size - 1)
                    detectHorizontalDragGestures(onDragStart = { select(at(it.x)) }) { change, _ ->
                        change.consume()
                        select(at(change.position.x))
                    }
                }
                .pointerInput(buckets.size) {
                    detectTapGestures { select((it.x / size.width * buckets.size).toInt().coerceIn(0, buckets.size - 1)) }
                },
        ) {
            val count = buckets.size
            val bottom = size.height - 2.dp.toPx()
            val lineTop = 52.dp.toPx()
            val barTop = 34.dp.toPx()
            val slots = count * buckets[0].slots.size
            val step = size.width / slots
            val bar = 1.5.dp.toPx()
            for (i in 0 until slots) {
                // Bars grow outwards from the left as the reveal passes them.
                val grown = Motion.Out.transform(((reveal.value * 1.5f - i.toFloat() / slots) / 0.5f).coerceIn(0f, 1f))
                val h = (5.dp.toPx() + (bottom - barTop - 5.dp.toPx()) * morph[count * 2 + i].coerceAtLeast(0f)) * grown
                drawRoundRect(Tone.Bar, Offset((i + 0.5f) * step - bar / 2, bottom - h), Size(bar, h), CornerRadius(bar / 2))
            }
            val lineBottom = bottom - 8.dp.toPx()
            trend(morph, 0, count, lineTop, lineBottom, Tone.Blue, 2.dp, reveal.value)
            trend(morph, count, count, lineTop, lineBottom, Tone.GoldLine, 2.dp, reveal.value)

            // Marker, riding along the higher of the two lines.
            val show = ((reveal.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
            if (show > 0f) {
                val pos = marker.value
                val x = pos * size.width / count
                val at = (pos - 0.5f).coerceIn(0f, count - 1f)
                val a = at.toInt()
                val b = (a + 1).coerceAtMost(count - 1)
                fun value(offset: Int) = morph[offset + a] + (morph[offset + b] - morph[offset + a]) * (at - a)
                val high = lineBottom - (lineBottom - lineTop) * max(value(0), value(count))
                drawLine(Tone.Ink, Offset(x, bottom), Offset(x, bottom - (bottom - high) * show), 1.5.dp.toPx(), StrokeCap.Round)
                drawCircle(Tone.OnInk, 5.dp.toPx() * show, Offset(x, high))
                drawCircle(Tone.Ink, 3.5.dp.toPx() * show, Offset(x, high))

                val w = tip.size.width + 20.dp.toPx()
                val h = 25.dp.toPx()
                val left = (x - w / 2).coerceIn(8.dp.toPx(), size.width - w - 8.dp.toPx())
                val top = high - h - 12.dp.toPx()
                drawRoundRect(Tone.Ink, Offset(left, top), Size(w, h), CornerRadius(8.dp.toPx()), alpha = show)
                drawText(tip, Tone.OnInk, topLeft = Offset(left + 10.dp.toPx(), top + (h - tip.size.height) / 2), alpha = show)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            buckets.forEachIndexed { i, b ->
                val on by animateFloatAsState(if (i == selected) 1f else 0f, tween(220), label = "on")
                val ink = androidx.compose.ui.graphics.lerp(Tone.Faint, Tone.Ink, on)
                Column(
                    Modifier.weight(1f).height(44.dp).pressable(Shapes.Tile, role = Role.Tab, depth = 0.9f) { select(i) }.semantics(mergeDescendants = true) {
                        this.selected = i == selected
                        contentDescription = "${b.top} ${b.bottom}: ${bytes(b.added)} added, ${bytes(b.freed)} freed"
                    },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Label(b.top, style = Type.Body, color = ink)
                    Label(b.bottom, style = Type.Meta, color = ink)
                }
            }
        }
    }
}

data class Slice(val label: String, val value: Long, val color: Color)

/** Ring of parts around [content]. The arcs sweep out from the top; the [focus]ed one swells. */
@Composable
fun PartsRing(slices: List<Slice>, focus: Int?, modifier: Modifier = Modifier, side: Dp = 168.dp, content: @Composable () -> Unit) {
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(1250, 160, Motion.InOut)) }
    val swell = slices.indices.map { animateFloatAsState(if (focus == it) 1f else 0f, Motion.lively(), label = "swell") }
    Box(modifier.size(side), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val total = slices.sumOf { it.value }.toFloat()
            val inset = 9.dp.toPx()
            val box = Size(size.width - inset * 2, size.height - inset * 2)
            drawCircle(Tone.Track, box.width / 2, style = Stroke(1.dp.toPx()))
            if (total <= 0f) return@Canvas
            val present = slices.indices.filter { slices[it].value > 0 }
            val base = 6.dp.toPx()
            // Round caps stick out by half the stroke on both sides, so the gap has to include them.
            val gap = if (present.size > 1) Math.toDegrees(((base + 4.dp.toPx()) / (box.width / 2)).toDouble()).toFloat() else 0f
            val free = 360f - gap * present.size
            var angle = -90f + gap / 2
            present.forEach { i ->
                val arc = free * slices[i].value / total * sweep.value
                val width = base + 5.dp.toPx() * swell[i].value.coerceAtLeast(0f)
                drawArc(slices[i].color, angle, max(arc, 0.1f), false, Offset(inset, inset), box, style = Stroke(width, cap = StrokeCap.Round))
                angle += arc + gap * sweep.value
            }
        }
        content()
    }
}

