package com.shayor.cleanify.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.data.FileIndex
import com.shayor.cleanify.data.Kind
import com.shayor.cleanify.ui.kit.*

/** The one list row used across the app: tile, two lines, trailing value. */
@Composable
fun ListRow(
    title: String, note: String, modifier: Modifier = Modifier, value: String? = null, unit: String? = null,
    trailing: (@Composable () -> Unit)? = null, action: String? = null, onClick: () -> Unit, tile: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().pressable(Shapes.Row, action, onClick = onClick).height(62.dp).glass(Shapes.Row, 0.9f)
            .padding(start = 12.dp, end = if (trailing == null) 16.dp else 4.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        tile()
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Label(title)
            Label(note, style = Type.Meta, color = Tone.Muted)
        }
        if (value != null) Column(horizontalAlignment = Alignment.End) {
            Label(value, style = Type.Title)
            if (unit != null) Label(unit, style = Type.Meta, color = Tone.Muted)
        }
        trailing?.invoke()
    }
}

/** A check with a full-size touch target. */
@Composable
fun CheckTarget(on: Boolean, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).pressable(Shapes.Pill, role = Role.Checkbox, depth = 0.85f, onClick = onClick)
            .semantics { contentDescription = description; toggleableState = ToggleableState(on) },
        Alignment.Center,
    ) { Check(on) }
}

/** Tapping the row chooses the file; tapping its picture opens it. */
@Composable
fun FileRow(index: FileIndex, file: Int, selection: Selection, modifier: Modifier = Modifier, note: String? = null, toggle: () -> Unit) {
    val on by selection.watch(file)
    val context = LocalContext.current
    val name = index.names[file]
    Row(
        modifier.fillMaxWidth().pressable(Shapes.Row, role = Role.Checkbox, depth = 0.98f, onClick = toggle).semantics { toggleableState = ToggleableState(on) }
            .height(60.dp).glass(Shapes.Row, 0.9f).padding(start = 10.dp, end = 14.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.pressable(Shapes.Tile, depth = 0.88f) { context.openFile(index.path(file)) }.semantics { contentDescription = "Open $name" }) {
            Thumb(index.path(file), index.kind(file), Modifier.size(40.dp))
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Label(name)
            Label(note ?: "${ago(index.times[file])}  ·  ${index.shortFolder(index.folderOf[file])}", style = Type.Meta, color = Tone.Muted)
        }
        Label(bytes(index.sizes[file]))
        Check(on)
    }
}

/** A picture in a grid. It steps back a little when chosen; holding it opens the file. */
@Composable
fun MediaCell(index: FileIndex, file: Int, selection: Selection, modifier: Modifier = Modifier, badge: String? = null, toggle: () -> Unit) {
    val on by selection.watch(file)
    val context = LocalContext.current
    val shrink = animateFloatAsState(if (on) 0.9f else 1f, Motion.lively(), label = "shrink")
    val name = index.names[file]
    Box(
        modifier.fillMaxWidth().aspectRatio(1f)
            .pressable(Shapes.Row, role = Role.Checkbox, depth = 0.95f, holdLabel = "Open", onHold = { context.openFile(index.path(file)) }, onClick = toggle)
            .semantics(mergeDescendants = true) { toggleableState = ToggleableState(on); contentDescription = "$name, ${bytes(index.sizes[file])}" },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { scaleX = shrink.value; scaleY = shrink.value }) {
            Thumb(index.path(file), index.kind(file), Modifier.fillMaxSize(), Shapes.Row, 288, 24.dp)
            Box(Modifier.align(Alignment.BottomCenter).fillMaxSize().clip(Shapes.Row).background(Shade))
            Row(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                if (index.kind(file) == Kind.Video) Glyph(Line.Video, size = 12.dp, color = Color.White)
                Label(bytes(index.sizes[file]), style = Type.Meta, color = Color.White)
            }
            if (badge != null) GoldChip(badge, Modifier.align(Alignment.TopStart).padding(7.dp))
        }
        Check(on, Modifier.align(Alignment.TopEnd).padding(7.dp), solid = true)
    }
}

private val Shade = Brush.verticalGradient(0.62f to Color.Transparent, 1f to Color(0x8C0B0B0D))

/** What a list is about, how much there is, and one thing to do with all of it. */
@Composable
fun Summary(icon: String, key: String, title: String, note: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 18.dp).height(56.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        IconTile(icon, Modifier.shared(key), 42.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            RollingLabel(title, Type.Title)
            Label(note, style = Type.Meta, color = Tone.Muted)
        }
        if (action != null) Box(Modifier.pressable(Shapes.Pill, depth = 0.93f, onClick = onAction).height(44.dp), Alignment.Center) {
            Box(Modifier.height(34.dp).glass(Shapes.Pill, 1.3f).padding(horizontal = 14.dp), Alignment.Center) { RollingLabel(action, Type.Meta) }
        }
    }
}

/** A list or grid inside a titled panel that runs off the bottom of the screen. */
@Composable
fun GridPanel(
    modifier: Modifier, pill: @Composable () -> Unit, columns: Int = 1, room: Dp = 0.dp,
    state: LazyGridState = rememberLazyGridState(), items: LazyGridScope.() -> Unit,
) = TitledPanel(modifier, pill) {
    val gap = Arrangement.spacedBy(if (columns > 1) 6.dp else 8.dp)
    Box(Modifier.fillMaxSize().padding(top = 15.dp).imePadding().fadeEdges(top = 14.dp)) {
        LazyVerticalGrid(
            GridCells.Fixed(columns), Modifier.fillMaxSize(), state,
            PaddingValues(12.dp, 14.dp, 12.dp, 16.dp + room + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = gap, horizontalArrangement = gap, content = items,
        )
    }
}

/** Space for the selection bar below the last row. */
val BAR = 72.dp

@Composable
fun Placeholder(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(62.dp).glass(Shapes.Row, 0.7f).padding(horizontal = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).glass(Shapes.Tile))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.size(104.dp, 9.dp).pillBackground { Tone.Hair })
            Box(Modifier.size(64.dp, 7.dp).pillBackground { Tone.Hair })
        }
    }
}
