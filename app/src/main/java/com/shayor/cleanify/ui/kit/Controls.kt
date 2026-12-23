package com.shayor.cleanify.ui.kit

import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.FirstBaseline
import com.shayor.cleanify.R
import com.shayor.cleanify.ui.bytes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun IconButton(icon: String, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).pressable(Shapes.Tile, depth = 0.9f, onClick = onClick).glass(Shapes.Tile, 1.2f)
            .semantics { contentDescription = description },
        Alignment.Center,
    ) { Glyph(icon, size = 19.dp) }
}

/** The Cleanify mark: an open ring with a star in the gap. While [busy] the ring sweeps round and the star twinkles. */
@Composable
fun Mark(busy: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(busy) {
        while (busy) {
            turn.snapTo(0f)
            turn.animateTo(1f, tween(1500, easing = Motion.InOut))
        }
        if (turn.value > 0f) turn.animateTo(1f, tween(500, easing = Motion.Out))
        turn.snapTo(0f)
    }
    val star = remember { starPath() }
    Canvas(modifier.size(size).tile(Shapes.Tile, Tone.Ink)) {
        val u = this.size.width / 44f
        val r = 9f * u
        val c = Offset(21.4f * u, 22.6f * u)
        drawArc(
            Tone.OnInk, 4f + 360f * turn.value, 262f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2),
            style = Stroke(2.5f * u, cap = StrokeCap.Round),
        )
        val beat = kotlin.math.sin(turn.value * 2 * Math.PI).toFloat()
        val k = 4.6f * u * (1f + 0.22f * beat)
        withTransform({
            translate(29f * u, 15f * u)
            rotate(turn.value * 90f, Offset.Zero)
            scale(k, k, Offset.Zero)
        }) { drawPath(star, Tone.Gold) }
    }
}

/** The app's signature at the top of the home screen: the mark and the name, straight on the backdrop. */
@Composable
fun Brand(busy: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(60.dp).padding(horizontal = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Mark(busy, size = 38.dp)
        Label(stringResource(R.string.app_name), Modifier.semantics { heading() }, Type.Headline)
    }
}

/** A four-pointed star of radius 1 around the origin. */
fun starPath() = Path().apply {
    moveTo(0f, -1f)
    cubicTo(0.12f, -0.32f, 0.32f, -0.12f, 1f, 0f)
    cubicTo(0.32f, 0.12f, 0.12f, 0.32f, 0f, 1f)
    cubicTo(-0.12f, 0.32f, -0.32f, 0.12f, -1f, 0f)
    cubicTo(-0.32f, -0.12f, -0.12f, -0.32f, 0f, -1f)
    close()
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(60.dp).padding(horizontal = 18.dp)) {
        IconButton(Line.Back, "Back", Modifier.align(Alignment.CenterStart), onBack)
        Label(
            title, Modifier.align(Alignment.Center).padding(horizontal = 60.dp).semantics { heading() },
            Type.Title,
        )
    }
}

/** Search field. On focus the glass lifts off the page; the hint rolls through suggestions while empty. */
@Composable
fun SearchBar(field: TextFieldState, hints: List<String>, autoFocus: Boolean, modifier: Modifier = Modifier) {
    val query = field.text
    var focused by remember { mutableStateOf(false) }
    var hint by remember { mutableIntStateOf(0) }
    val requester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val lift = animateFloatAsState(if (focused) 1f else 0f, Motion.soft(), label = "lift")
    val iconInk by animateColorAsState(if (focused) Tone.Ink else Tone.Muted, tween(260), label = "iconInk")
    LaunchedEffect(Unit) {
        if (autoFocus) {
            delay(320) // let the screen settle before the keyboard pushes in
            requester.requestFocus()
        }
    }
    LaunchedEffect(query.isEmpty()) {
        while (query.isEmpty()) {
            delay(2800)
            hint = (hint + 1) % hints.size
        }
    }
    Box(
        modifier.fillMaxWidth().height(46.dp).graphicsLayer {
            scaleX = 1f + 0.014f * lift.value
            scaleY = scaleX
        },
    ) {
        Box(Modifier.fillMaxSize().outerShadow(Shapes.Pill, lift))
        Row(
            Modifier.fillMaxSize().glass(Shapes.Pill, 1.3f).padding(start = 16.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val nudge by animateFloatAsState(if (focused) 1f else 0f, Motion.lively(), label = "nudge")
            Glyph(Line.Search, Modifier.graphicsLayer { rotationZ = nudge * -12f; scaleX = 1f + nudge * 0.06f; scaleY = scaleX }, 17.dp, iconInk)
            Box(Modifier.weight(1f).padding(horizontal = 11.dp), Alignment.CenterStart) {
                if (query.isEmpty()) {
                    AnimatedContent(hint, transitionSpec = {
                        (slideInVertically(tween(420, easing = Motion.Out)) { it } + fadeIn(tween(300))) togetherWith
                            (slideOutVertically(tween(320, easing = Motion.InOut)) { -it } + fadeOut(tween(200)))
                    }, label = "hint", modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }) { Label(hints[it], color = Tone.Faint) }
                }
                BasicTextField(
                    field,
                    Modifier.fillMaxWidth().focusRequester(requester).onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = hints.first() },
                    lineLimits = TextFieldLineLimits.SingleLine, textStyle = Type.Body.copy(color = Tone.Ink), cursorBrush = SolidColor(Tone.Ink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                    onKeyboardAction = { focus.clearFocus() },
                )
            }
            AnimatedVisibility(query.isNotEmpty(), enter = scaleIn(Motion.lively()) + fadeIn(), exit = scaleOut(tween(140)) + fadeOut(tween(140))) {
                Box(Modifier.size(36.dp).pressable(Shapes.Pill, depth = 0.85f) { field.clearText() }.semantics { contentDescription = "Clear search" }, Alignment.Center) {
                    Box(Modifier.size(24.dp).tile(Shapes.Pill, lift = 6.dp), Alignment.Center) { Glyph(Line.Close, size = 13.dp) }
                }
            }
        }
    }
}

@Composable
fun FilterChip(text: String, count: Int?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fill by animateColorAsState(if (selected) Tone.Ink else Tone.Chip, tween(260), label = "fill")
    val ink by animateColorAsState(if (selected) Tone.OnInk else Tone.Ink, tween(260), label = "ink")
    val sub by animateColorAsState(if (selected) (if (Tone.dark) Tone.OnInk else Tone.Gold) else Tone.Muted, tween(260), label = "sub")
    // The visible chip is 32dp; the touch target is the full 44dp.
    Box(modifier.pressable(Shapes.Pill, role = Role.Tab, depth = 0.94f, onClick = onClick).semantics { this.selected = selected }.height(44.dp), Alignment.Center) {
        Row(
            Modifier.height(32.dp).pillBackground { fill }.padding(horizontal = 13.dp),
            Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
        ) {
            Label(text, style = Type.Body.copy(fontSize = Type.Meta.fontSize * 1.1f), color = ink)
            if (count != null) Label("$count", style = Type.Meta, color = sub)
        }
    }
}

/** Three-way switch with a thumb that stretches in the direction it travels. */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    BoxWithConstraints(modifier.height(44.dp).glass(Shapes.Pill, 1.1f).padding(4.dp)) {
        val cell = maxWidth / options.size
        val lead by animateFloatAsState(selected.toFloat(), spring(0.8f, 520f), label = "lead")
        val trail by animateFloatAsState(selected.toFloat(), spring(0.9f, 230f), label = "trail")
        Box(
            Modifier.layout { measurable, constraints ->
                val c = cell.toPx()
                val from = minOf(lead, trail)
                val to = maxOf(lead, trail) + 1f
                val p = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(((to - from) * c).roundToInt(), constraints.maxHeight))
                layout(constraints.maxWidth, constraints.maxHeight) { p.place((from * c).roundToInt(), 0) }
            }.tile(Shapes.Pill, lift = 8.dp),
        )
        Row {
            options.forEachIndexed { i, option ->
                val ink by animateColorAsState(if (i == selected) Tone.Ink else Tone.Muted, label = "ink")
                Box(
                    Modifier.width(cell).fillMaxHeight().pressable(Shapes.Pill, role = Role.Tab, depth = 0.95f) { onSelect(i) }
                        .semantics { this.selected = i == selected },
                    Alignment.Center,
                ) { Label(option, style = Type.Meta.copy(fontSize = Type.Body.fontSize * 0.9f), color = ink) }
            }
        }
    }
}

/** Glass panel with a pill sitting across its top edge. */
@Composable
fun TitledPanel(modifier: Modifier = Modifier, pill: @Composable () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(modifier) {
        Box(Modifier.padding(top = PILL / 2).fillMaxWidth().glass(Shapes.Panel), content = content)
        Box(Modifier.align(Alignment.TopCenter)) { pill() }
    }
}

val PILL = 30.dp

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, strong: String? = null) {
    Row(
        modifier.semantics(mergeDescendants = true) { heading() }.height(PILL).tile(Shapes.Pill).padding(horizontal = 16.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        Label(text, style = Type.Meta, color = if (strong == null) Tone.Ink else Tone.Muted)
        if (strong != null) Label(strong, style = Type.Meta)
    }
}

/** Pill whose label rolls to the next option when tapped. */
@Composable
fun CyclePill(text: String, description: String, onClick: () -> Unit) {
    Row(
        Modifier.pressable(Shapes.Pill, description, onClick = onClick).height(PILL).tile(Shapes.Pill).padding(start = 16.dp, end = 11.dp),
        Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
    ) {
        RollingLabel(text, Type.Meta)
        Glyph(Line.Down, size = 13.dp, color = Tone.Muted)
    }
}

@Composable
fun RollingLabel(text: String, style: TextStyle, color: Color = Tone.Ink, modifier: Modifier = Modifier) {
    AnimatedContent(text, modifier, transitionSpec = {
        (slideInVertically(tween(380, easing = Motion.Out)) { it / 2 } + fadeIn(tween(260, 60))) togetherWith
            (slideOutVertically(tween(220)) { -it / 2 } + fadeOut(tween(140)))
    }, contentAlignment = Alignment.Center, label = "rolling") { Label(it, style = style, color = color) }
}

@Composable
fun GoldChip(text: String, modifier: Modifier = Modifier) {
    Box(modifier.height(24.dp).pillBackground(Shapes.Chip) { Tone.Gold }.padding(horizontal = 9.dp), Alignment.Center) {
        RollingLabel(text, Type.Body.copy(fontSize = Type.Meta.fontSize * 1.1f), Tone.OnGold)
    }
}

/** Text whose digits spin like a counter. Widths follow the digits, so spacing stays natural mid-spin. */
@Composable
fun RollingText(text: String, modifier: Modifier = Modifier, style: TextStyle = Type.Hero) {
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        val point = text.indexOf('.').let { if (it < 0) text.length else it }
        text.forEachIndexed { i, c ->
            val place = point - i // keyed from the decimal point so units stay units when a digit is added
            key(place, c.isDigit()) {
                if (c.isDigit()) Digit(c - '0', abs(place), style) else Label("$c", style = style)
            }
        }
    }
}

/** A size in large digits with its unit beside it. */
@Composable
fun RollingBytes(value: Long, modifier: Modifier = Modifier, style: TextStyle = Type.Hero, unit: TextStyle = Type.Large) {
    val (number, name) = bytes(value).split(' ')
    // A label in motion reports a baseline that moves with it, so the line it should sit on is measured separately.
    val measurer = rememberTextMeasurer(1)
    val line = remember(unit, measurer) { measurer.measure("MB", unit).firstBaseline.roundToInt() }
    Row(modifier.clearAndSetSemantics { contentDescription = "$number $name" }, Arrangement.spacedBy(5.dp)) {
        RollingText(number, Modifier.alignByBaseline(), style)
        RollingLabel(name, unit, Tone.Muted, Modifier.alignByBaseline().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height, mapOf(FirstBaseline to line)) { placeable.place(0, 0) }
        })
    }
}

@Composable
private fun Digit(digit: Int, place: Int, style: TextStyle) {
    val measurer = rememberTextMeasurer(10)
    val glyphs = remember(style, measurer) { List(10) { measurer.measure("$it", style, softWrap = false) } }
    val spin = remember { Animatable(0f) }
    LaunchedEffect(digit) { spin.animateTo(digit.toFloat(), spring(0.82f, 70f + place * 18f)) }
    val height = glyphs[0].size.height
    Canvas(
        Modifier.clipToBounds().layout { measurable, _ ->
            val v = spin.value.coerceIn(0f, 9f)
            val w = lerp(glyphs[floor(v).toInt()].size.width.toFloat(), glyphs[ceil(v).toInt()].size.width.toFloat(), v - floor(v))
            val p = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w.roundToInt(), height))
            layout(p.width, p.height, mapOf(FirstBaseline to glyphs[0].firstBaseline.roundToInt())) { p.place(0, 0) }
        },
    ) {
        val v = spin.value
        for (i in glyphs.indices) {
            val away = i - v
            if (abs(away) < 1f) drawText(
                glyphs[i], Tone.Ink, topLeft = Offset((size.width - glyphs[i].size.width) / 2, away * height * 0.8f),
                alpha = (1f - abs(away) * 1.15f).coerceIn(0f, 1f),
            )
        }
    }
}

@Composable
fun EmptyNote(title: String, note: String, modifier: Modifier = Modifier, icon: String = Line.Search) {
    Column(modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 32.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Glyph(icon, Modifier.padding(bottom = 8.dp), 22.dp, Tone.Faint)
        Label(title, style = Type.Title)
        Label(note, style = Type.Meta, color = Tone.Muted, maxLines = 3, align = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
