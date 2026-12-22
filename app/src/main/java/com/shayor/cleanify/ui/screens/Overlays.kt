package com.shayor.cleanify.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.Cleaning
import com.shayor.cleanify.Proposal
import com.shayor.cleanify.data.Bin
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.canClearCaches
import com.shayor.cleanify.ui.clearCaches
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The last question before anything is removed. Drag it down, tap beside it or go back to say no. */
@Composable
fun ConfirmSheet(model: CleanViewModel) {
    val current = model.proposal
    var plan by remember { mutableStateOf<Proposal?>(null) }
    if (current != null) plan = current
    val up = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var height by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(current) {
        if (current != null) up.animateTo(1f, androidx.compose.animation.core.spring(0.82f, 330f))
        else {
            up.animateTo(0f, tween(240, easing = Motion.InOut))
            plan = null
        }
    }
    val shown = plan ?: return
    val open = current != null
    // Only the system may clear other apps' caches, and it asks for itself. "Cancel" there means no to all of it.
    val system = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) model.confirm(cachesCleared = true)
    }

    BackHandler(open, model::dismiss)
    Box(
        Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFF0B0B0D), alpha = 0.34f * up.value.coerceIn(0f, 1f)) }
            .pointerInput(open) { if (open) detectTapGestures { model.dismiss() } },
        Alignment.BottomCenter,
    ) {
        Column(
            Modifier.navigationBarsPadding().padding(10.dp).widthIn(max = 480.dp).fillMaxWidth().onSizeChanged { height = it.height.toFloat() }
                .graphicsLayer { translationY = (1f - up.value) * (height + 80.dp.toPx()) }
                .draggable(
                    rememberDraggableState { by -> scope.launch { up.snapTo((up.value - by / height).coerceAtMost(1.02f)) } }, Orientation.Vertical, enabled = open,
                    onDragStopped = { speed -> if (up.value < 0.7f || speed > 1400f) model.dismiss() else up.animateTo(1f, Motion.soft()) },
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { paneTitle = "Confirm" }
                .sheet().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(34.dp, 4.dp).pillBackground { Tone.Hair })
            Question(shown)
            val bin = shown.offerBin && model.useBin
            if (shown.offerBin) BinSwitch(model.useBin, Modifier.padding(top = 18.dp)) { model.chooseBin(!model.useBin) }
            Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(8.dp)) {
                MainButton("Keep", Modifier.weight(0.7f), quiet = true, enabled = open, onClick = model::dismiss)
                MainButton(if (bin) "Move to bin" else if (shown.offerBin || shown.binned != null) "Delete for good" else "Clean", Modifier.weight(1f), Line.Sparkle, enabled = open) {
                    if (shown.caches && canClearCaches) system.launch(clearCaches()) else model.confirm(cachesCleared = false)
                }
            }
        }
    }
}

@Composable
private fun Question(plan: Proposal) {
    Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(5.dp)) {
        val (number, unit) = bytes(plan.bytes).split(' ')
        Label(number, Modifier.alignByBaseline().semantics { heading() }, Type.Display)
        Label(unit, Modifier.alignByBaseline(), Type.Large, Tone.Muted)
    }
    val what = if (plan.count == 0) "from app caches" else "in ${count(plan.count, "item")}" + if (plan.caches) " and app caches" else ""
    Label(what, Modifier.padding(top = 2.dp), color = Tone.Muted)
    val note = when {
        plan.binned != null -> "Files leave the bin for good and cannot be restored."
        plan.caches -> "Android will ask once more before it clears the caches."
        plan.offerBin -> null
        else -> "These files are rebuilt when needed or no longer used."
    }
    if (note != null) Label(note, Modifier.padding(top = 10.dp).padding(horizontal = 20.dp), Type.Meta, Tone.Muted, TextAlign.Center, 2)
}

@Composable
private fun BinSwitch(on: Boolean, modifier: Modifier, toggle: () -> Unit) {
    val slide = animateFloatAsState(if (on) 1f else 0f, Motion.lively(), label = "slide")
    Row(
        modifier.fillMaxWidth().pressable(Shapes.Row, role = Role.Switch, depth = 0.98f, onClick = toggle).semantics { toggleableState = ToggleableState(on) }
            .height(62.dp).pillBackground(Shapes.Row) { Tone.Hair }.padding(start = 14.dp, end = 14.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Glyph(Line.Restore, size = 18.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Label("Keep in the bin")
            Label(if (on) "Frees space in ${Bin.KEEP_DAYS} days, or when emptied" else "Frees space now. There is no undo", style = Type.Meta, color = Tone.Muted)
        }
        Canvas(Modifier.size(42.dp, 26.dp)) {
            val t = slide.value
            val r = size.height / 2
            drawRoundRect(androidx.compose.ui.graphics.lerp(Tone.Mist, Tone.Gold, t.coerceIn(0f, 1f)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
            drawCircle(Color.White, r - 3.dp.toPx(), Offset(r + (size.width - 2 * r) * t, r))
        }
    }
}

/** The glass look, but dense enough to read over anything. */
private fun Modifier.sheet() = drawWithCache {
    val path = Path().apply { addOutline(Shapes.Panel.createOutline(size, layoutDirection, this@drawWithCache)) }
    val end = Offset(size.width, size.height)
    val sheen = glassFill(1f, end)
    val rim = glassRim(end)
    onDrawBehind {
        drawPath(path, Tone.Base[1])
        drawPath(path, sheen)
        drawPath(path, rim, style = Stroke(1.dp.toPx()))
    }
}

/** Covers the app while it cleans: dust drifts into the ring until it closes, and then a tick is drawn. */
@Composable
fun CleaningScene(model: CleanViewModel) {
    val current = model.cleaning
    var scene by remember { mutableStateOf<Cleaning?>(null) }
    if (current != null) scene = current
    val cover = remember { Animatable(0f) }
    LaunchedEffect(current) {
        if (current != null) cover.animateTo(1f, tween(420, easing = Motion.Out))
        else {
            cover.animateTo(0f, tween(320, easing = Motion.InOut))
            scene = null
        }
    }
    val cleaning = scene ?: return
    val haptics = LocalHapticFeedback.current
    BackHandler(current != null) { model.closeCleaning() }
    LaunchedEffect(cleaning.finished) { if (cleaning.finished) haptics.performHapticFeedback(HapticFeedbackType.Confirm) }

    Box(Modifier.fillMaxSize().graphicsLayer { alpha = cover.value }.pointerInput(Unit) { detectTapGestures { } }, Alignment.Center) {
        Backdrop(Moods.Cleaning, !cleaning.finished)
        Column(
            Modifier.fillMaxWidth().graphicsLayer { val s = 0.92f + 0.08f * cover.value; scaleX = s; scaleY = s },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DustRing(cleaning)
            Column(Modifier.padding(top = 26.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
                RollingBytes(cleaning.bytes)
                RollingLabel(
                    when {
                        !cleaning.finished -> if (cleaning.toBin) "Moving to the bin" else "Cleaning"
                        cleaning.toBin -> "waiting in the bin"
                        else -> "freed"
                    },
                    Type.Body, Tone.Muted,
                )
            }
            AnimatedContent(cleaning.finished, Modifier.padding(top = 30.dp).height(116.dp), transitionSpec = {
                (fadeIn(tween(360, 260)) + scaleIn(tween(520, 260, Motion.Out), 0.9f)) togetherWith fadeOut(tween(120))
            }, contentAlignment = Alignment.TopCenter, label = "result") { done ->
                if (done) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GoldChip("${bytes(model.disk.free)} free")
                    if (cleaning.failed > 0) Label("${count(cleaning.failed, "file")} changed or could not be removed", Modifier.padding(top = 8.dp), Type.Meta, Tone.Muted)
                    MainButton("Done", Modifier.padding(top = 16.dp).widthIn(min = 170.dp), onClick = model::closeCleaning)
                }
            }
        }
    }
}

private const val DUST = 84

/** Where each speck starts and how it moves. Made once; drawing it allocates nothing. */
private class Dust {
    private val random = Random(7)
    val angle = FloatArray(DUST) { random.nextFloat() * 2 * PI.toFloat() }
    val phase = FloatArray(DUST) { random.nextFloat() }
    val speed = FloatArray(DUST) { 0.32f + random.nextFloat() * 0.42f }
    val size = FloatArray(DUST) { 0.8f + random.nextFloat() * 1.9f }
}

@Composable
private fun DustRing(cleaning: Cleaning) {
    val dust = remember { Dust() }
    val star = remember { starPath() }
    var time by remember { mutableFloatStateOf(0f) }
    val burst = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    val progress = animateFloatAsState(cleaning.fraction, tween(700, easing = Motion.Out), label = "progress")
    val resting by remember { derivedStateOf { burst.value >= 1f } }
    // The clock stops with the animation, so the finished screen draws no frames.
    LaunchedEffect(resting) {
        if (resting) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - start) / 1e9f }
    }
    LaunchedEffect(cleaning.finished) {
        if (!cleaning.finished) return@LaunchedEffect
        launch { tick.animateTo(1f, tween(620, 180, Motion.InOut)) }
        burst.animateTo(1f, tween(1250, easing = Motion.Out))
    }
    Canvas(Modifier.size(250.dp).drawWithCache {
        val r = 72.dp.toPx()
        val c = Offset(size.width / 2, size.height / 2)
        val u = r / 12f
        val whole = Path().apply { moveTo(c.x - 4.6f * u, c.y + 0.4f * u); lineTo(c.x - 1.4f * u, c.y + 3.6f * u); lineTo(c.x + 4.8f * u, c.y - 3.2f * u) }
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path()
        val track = Stroke(7.dp.toPx())
        val arc = Stroke(7.dp.toPx(), cap = StrokeCap.Round)
        val pen = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        onDrawBehind {
            drawCircle(Tone.Track, r, c, style = track)
            drawArc(Tone.GoldLine, -90f, 360f * min(progress.value, 1f), false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = arc)
            if (burst.value < 1f) specks(dust, time, burst.value, r, c)
            if (tick.value > 0f) {
                part.reset()
                measure.getSegment(0f, measure.length * tick.value, part, true)
                drawPath(part, Tone.Ink, style = pen)
            }
            if (burst.value in 0.001f..0.999f) sparks(star, burst.value, r, c)
        }
    }) { }
}

private fun DrawScope.specks(dust: Dust, time: Float, burst: Float, r: Float, c: Offset) {
    val dot = 1.dp.toPx()
    for (i in 0 until DUST) {
        val t = (dust.phase[i] + time * dust.speed[i]) % 1f
        val pull = t * t
        val away = r * (1.7f - 1.55f * pull)
        val turn = dust.angle[i] + pull * 1.9f
        val alpha = sin(t * PI.toFloat()) * (1f - burst)
        if (alpha <= 0.02f) continue
        drawCircle(
            if (i % 3 == 0) Tone.GoldLine else Tone.Ink, dust.size[i] * dot * (1f - 0.55f * pull),
            Offset(c.x + cos(turn) * away, c.y + sin(turn) * away), alpha * if (i % 3 == 0) 0.9f else 0.5f,
        )
    }
}

private fun DrawScope.sparks(star: Path, burst: Float, r: Float, c: Offset) {
    for (i in 0 until 10) {
        val turn = i * 2 * PI.toFloat() / 10 + 0.3f
        val away = r * (1.05f + (0.35f + 0.22f * (i % 3)) * burst)
        val k = (3f + 2.4f * (i % 3)).dp.toPx() * sin(burst * PI.toFloat())
        withTransform({
            translate(c.x + cos(turn) * away, c.y + sin(turn) * away)
            rotate(burst * 70f, Offset.Zero)
            scale(k, k, Offset.Zero)
        }) { drawPath(star, if (i % 2 == 0) Tone.Gold else Tone.Blue) }
    }
}
