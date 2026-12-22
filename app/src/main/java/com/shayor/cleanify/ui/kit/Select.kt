package com.shayor.cleanify.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.ui.bytes
import java.util.BitSet

/** Chosen rows, one bit each. Selecting 100,000 files at once is a single state change. */
@Stable
class Selection {
    private val bits = BitSet()
    private var version by mutableIntStateOf(0)
    var count by mutableIntStateOf(0)
        private set
    var bytes by mutableLongStateOf(0L)
        private set

    operator fun contains(id: Int): Boolean {
        version // subscribes the reader
        return bits[id]
    }

    fun set(id: Int, on: Boolean, size: Long) {
        if (bits[id] == on) return
        bits[id] = on
        count += if (on) 1 else -1
        bytes += if (on) size else -size
        version++
    }

    inline fun setAll(ids: IntArray, on: Boolean, size: (Int) -> Long) {
        for (id in ids) set(id, on, size(id))
    }

    fun hasAll(ids: IntArray): Boolean {
        version
        return ids.isNotEmpty() && ids.all { bits[it] }
    }

    fun clear() {
        if (count == 0) return
        bits.clear()
        count = 0
        bytes = 0
        version++
    }

    fun toArray(): IntArray = bits.stream().toArray()
}

/** Only rows whose own answer changed are composed again. */
@Composable
fun Selection.watch(id: Int): State<Boolean> = remember(this, id) { derivedStateOf { id in this } }

/** A ring that fills with gold while the tick is drawn into it. */
@Composable
fun Check(on: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp, solid: Boolean = false) {
    val amount = animateFloatAsState(if (on) 1f else 0f, spring(0.62f, 520f), label = "check")
    Box(modifier.size(size).drawWithCache {
        val u = this.size.width / 24f
        val whole = Path().apply { moveTo(7.4f * u, 12.4f * u); lineTo(10.6f * u, 15.6f * u); lineTo(16.6f * u, 8.9f * u) }
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path()
        val pen = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val ring = Stroke(1.3.dp.toPx())
        onDrawBehind {
            val t = amount.value
            val middle = Offset(this.size.width / 2, this.size.height / 2)
            val r = 10f * u
            if (solid) drawCircle(Tone.Tile, r, middle, 0.75f)
            if (t < 1f) drawCircle(Tone.Faint, r, middle, 0.65f * (1f - t.coerceIn(0f, 1f)), ring)
            if (t > 0.01f) {
                drawCircle(Tone.Gold, r * t.coerceAtLeast(0f), middle)
                part.reset()
                measure.getSegment(0f, measure.length * ((t - 0.35f) / 0.65f).coerceIn(0f, 1f), part, true)
                drawPath(part, Tone.OnGold, style = pen)
            }
        }
    })
}

/** Solid button for the one thing a screen is about. */
@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, icon: String? = null, enabled: Boolean = true, quiet: Boolean = false, onClick: () -> Unit) {
    val shown = animateFloatAsState(if (enabled) 1f else 0.4f, label = "enabled")
    Row(
        modifier.graphicsLayer { alpha = shown.value }.pressable(Shapes.Pill, enabled = enabled, depth = 0.95f, onClick = onClick).height(48.dp)
            .then(if (quiet) Modifier.glass(Shapes.Pill, 1.2f) else Modifier.pillBackground { Tone.Ink }).padding(horizontal = 22.dp),
        Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, size = 17.dp, color = if (quiet) Tone.Ink else Tone.Gold)
        RollingLabel(text, Type.Body, if (quiet) Tone.Ink else Tone.OnInk)
    }
}

/** Rises from the bottom while something is chosen. */
@Composable
fun BoxScope.SelectionBar(
    selection: Selection, one: String, many: String = one + "s", action: String = "Delete", icon: String = Line.Trash,
    second: String? = null, onSecond: () -> Unit = {}, onAction: () -> Unit,
) {
    val open = selection.count > 0
    val up = animateFloatAsState(if (open) 1f else 0f, if (open) spring(0.74f, 340f) else spring(1f, 600f), label = "bar")
    val present by remember { derivedStateOf { up.value > 0.001f } }
    if (!open && !present) return
    // The last numbers stay readable while the bar leaves.
    val kept = remember { longArrayOf(0, 0) }
    if (open) {
        kept[0] = selection.count.toLong()
        kept[1] = selection.bytes
    }
    Row(
        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp).padding(bottom = 10.dp).widthIn(max = 520.dp).fillMaxWidth()
            .graphicsLayer { translationY = (1f - up.value) * 130.dp.toPx() }
            .height(64.dp).tile(Shapes.Card, Tone.Ink, 18.dp).padding(start = 6.dp, end = 9.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).pressable(Shapes.Pill, depth = 0.85f) { selection.clear() }.semantics { contentDescription = "Clear selection" },
            Alignment.Center,
        ) { Glyph(Line.Close, size = 16.dp, color = Tone.OnInk) }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            RollingLabel(bytes(kept[1]), Type.Title, Tone.OnInk)
            Label("${kept[0]} ${if (kept[0] == 1L) one else many}", style = Type.Meta, color = Tone.OnInk.copy(alpha = 0.66f))
        }
        if (second != null) Box(
            Modifier.pressable(Shapes.Pill, depth = 0.93f, onClick = onSecond).height(46.dp).padding(horizontal = 14.dp), Alignment.Center,
        ) { Label(second, color = Tone.OnInk) }
        Row(
            Modifier.pressable(Shapes.Tile, depth = 0.93f, onClick = onAction).height(46.dp).pillBackground(Shapes.Tile) { Tone.Gold }.padding(horizontal = 18.dp),
            Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
        ) {
            Glyph(icon, size = 16.dp, color = Tone.OnGold)
            Label(action, color = Tone.OnGold)
        }
    }
}

/** A thin bar split into parts that grow from the left. */
@Composable
fun SplitBar(parts: List<Slice>, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val total = parts.sumOf { it.value }.coerceAtLeast(1)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = 2.dp.toPx()
        val present = parts.filter { it.value > 0 }
        val room = size.width - gap * (present.size - 1).coerceAtLeast(0)
        val round = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
        var x = 0f
        present.forEach {
            val w = (room * it.value / total).coerceAtLeast(2f)
            drawRoundRect(it.color, Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height), round)
            x += w + gap
        }
    }
}
