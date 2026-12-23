package com.shayor.cleanify.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.data.Analysis
import com.shayor.cleanify.data.FileGroup
import com.shayor.cleanify.data.Shelf
import com.shayor.cleanify.data.Span
import com.shayor.cleanify.data.Timeline
import com.shayor.cleanify.ui.ListRow
import com.shayor.cleanify.ui.Placeholder
import com.shayor.cleanify.ui.AppsAbout
import com.shayor.cleanify.ui.Screen
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.canClearCaches
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*
import com.shayor.cleanify.ui.number
import com.shayor.cleanify.ui.shared

@Composable
fun HomeScreen(model: CleanViewModel, open: (Screen) -> Unit) {
    val intro = rememberIntro()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (LocalWide.current) return TwoPanes(
        bar = { Brand(model.scanning, Modifier.enter(intro, 0)) },
        left = {
            Column(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(16.dp)) {
                Hero(model, open, Modifier.enter(intro, 1))
                Actions(model, open, Modifier.enter(intro, 2))
                Tools(model, open, Modifier.enter(intro, 3))
            }
        },
        right = {
            Column(Modifier.fillMaxSize().fadeEdges(top = 8.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 8.dp, bottom = 16.dp, end = 14.dp)) {
                YourStorage(model, intro, open)
            }
        },
    )
    Column(
        Modifier.fillMaxSize().fadeEdges(top = statusBar + 4.dp).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(bottom = 20.dp),
    ) {
        Brand(model.scanning, Modifier.enter(intro, 0))
        Column(Modifier.padding(horizontal = 14.dp).padding(top = 6.dp)) {
            Hero(model, open, Modifier.enter(intro, 1))
            Spacer(Modifier.height(16.dp))
            Actions(model, open, Modifier.enter(intro, 2))
            Spacer(Modifier.height(16.dp))
            YourStorage(model, intro, open)
            Spacer(Modifier.height(16.dp))
            Tools(model, open, Modifier.enter(intro, 11))
        }
    }
}

/** Junk that is safe to remove, plus the caches Android can clear at once. The review screen adds up the same way. */
private fun CleanViewModel.ready() = (analysis?.safeBytes ?: 0L) + if (canClearCaches) cacheBytes else 0L

@Composable
private fun Hero(model: CleanViewModel, open: (Screen) -> Unit, modifier: Modifier) {
    // The number of files is unknown until the end, so a light runs around the panel instead of filling it.
    val lap = remember { Animatable(0f) }
    LaunchedEffect(model.scanning) {
        while (model.scanning) {
            lap.snapTo(0f)
            lap.animateTo(1f, tween(1600, easing = Motion.InOut))
        }
    }
    val trace = animateFloatAsState(if (model.scanning) 1f else 0f, tween(500), label = "trace")
    Box(modifier) {
        Column(
            Modifier.padding(bottom = PILL / 2).fillMaxWidth().glass(Shapes.Panel).tracedBy(lap.asState(), trace, Shapes.Panel).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                val greeting = remember(Tone.dark) {
                    buildAnnotatedString {
                        append("Room\n")
                        withStyle(SpanStyle(color = Tone.Muted)) { append("for what matters") }
                    }
                }
                BasicText(greeting, Modifier.weight(1f).padding(start = 2.dp), style = Type.Body.copy(color = Tone.Ink))
                IconButton(Line.Search, "Search files") { open(Screen.Files(Shelf.All, focusSearch = true)) }
                ThemeButton()
            }
            Spacer(Modifier.height(20.dp))
            HeroChip(model)
            Spacer(Modifier.height(4.dp))
            Column(Modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
                RollingBytes(model.ready())
                RollingLabel(if (model.analysis == null) "Adding up" else if (model.ready() == 0L) "All clean" else "ready to clean", Type.Meta, Tone.Muted)
            }
            Spacer(Modifier.height(24.dp))
        }
        Box(Modifier.align(Alignment.BottomCenter).pressable(Shapes.Pill, "Show storage") { open(Screen.Storage) }) {
            Pill("Free space", strong = bytes(model.disk.free))
        }
    }
}

/** On its own, so the running counter recomposes one chip and nothing else. */
@Composable
private fun HeroChip(model: CleanViewModel) {
    if (model.scanning) Box(Modifier.height(24.dp).pillBackground(Shapes.Chip) { Tone.Gold }.padding(horizontal = 9.dp), Alignment.Center) {
        Label("${number(model.filesRead)} files read", style = Type.Meta, color = Tone.OnGold)
    } else GoldChip("${model.disk.percent}% full")
}

@Composable
private fun Actions(model: CleanViewModel, open: (Screen) -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Action(Line.Sparkle, "Clean", Modifier.weight(1f)) { open(Screen.Junk) }
        Box(
            Modifier.size(66.dp).pressable(Shapes.Card, enabled = !model.scanning, depth = 0.9f, onClick = model::rescan).tile(Shapes.Card)
                .semantics { contentDescription = if (model.scanning) "Scanning" else "Scan again" },
            Alignment.Center,
        ) { ScanGlyph(model.scanning) }
        Action(Line.Grid, "Apps", Modifier.weight(1f)) { open(Screen.Apps()) }
    }
}

@Composable
private fun Action(icon: String, text: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.pressable(Shapes.Card, onClick = onClick).height(66.dp).glass(Shapes.Card),
        Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Glyph(icon, size = 17.dp)
        Label(text)
    }
}

@Composable
private fun Tools(model: CleanViewModel, open: (Screen) -> Unit, modifier: Modifier) {
    val binned = remember(model.bin) { model.bin.sumOf { it.size } }
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Tool("Storage", Line.Disk, Modifier.weight(1f)) { open(Screen.Storage) }
        Tool(if (binned == 0L) "Bin is empty" else "Bin  ${bytes(binned)}", Line.Trash, Modifier.weight(1f)) { open(Screen.Bin) }
    }
}

@Composable
private fun Tool(text: String, icon: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.pressable(Shapes.Pill, onClick = onClick).height(46.dp).glass(Shapes.Pill),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Glyph(icon, size = 15.dp)
        RollingLabel(text, Type.Body)
    }
}

@Composable
private fun YourStorage(model: CleanViewModel, intro: Intro, open: (Screen) -> Unit) {
    TitledPanel(Modifier.enter(intro, 4), pill = { Pill("Your storage") }) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            Overview(model, intro, open)
            Spacer(Modifier.height(2.dp))
            val analysis = model.analysis
            if (analysis == null) repeat(5) { Placeholder(Modifier.enter(intro, 7 + it)) }
            else Collections(model, analysis, intro, open)
        }
    }
}

@Composable
private fun Collections(model: CleanViewModel, analysis: Analysis, intro: Intro, open: (Screen) -> Unit) {
    @Composable
    fun shelf(shelf: Shelf, at: Int) {
        val files = analysis.shelf(shelf).size
        if (files > 0) Collection(Line.of(shelf), "shelf-$shelf", shelf.title, "${count(files, "file")}  ·  ${shelf.note}", analysis.bytesOf(shelf), Modifier.enter(intro, at)) {
            open(Screen.Files(shelf))
        }
    }
    shelf(Shelf.Large, 7)
    Groups(Line.Twins, "duplicates", "Duplicates", model.duplicates, "Exact copies", Modifier.enter(intro, 8)) { open(Screen.Duplicates) }
    Groups(Line.Layers, "similar", "Similar photos", model.similar, "Taken moments apart", Modifier.enter(intro, 9)) { open(Screen.Similar) }
    shelf(Shelf.Screenshots, 10)
    shelf(Shelf.Downloads, 11)
    shelf(Shelf.Chats, 11)
    val unused = remember(model.apps) { System.currentTimeMillis().let { now -> model.apps.orEmpty().filter { it.unused(now) } } }
    if (model.access.usage && unused.isNotEmpty()) {
        Collection(Line.Clock, "unused", "Unused apps", "${count(unused.size, "app")}  ·  Not opened for 30 days", unused.sumOf { it.size }, Modifier.enter(intro, 11)) {
            open(Screen.Apps(AppsAbout.Unused))
        }
    }
}

@Composable
private fun Groups(icon: String, key: String, title: String, groups: List<FileGroup>?, note: String, modifier: Modifier, onClick: () -> Unit) {
    val spare = remember(groups) { groups?.sumOf { it.spare } ?: 0L }
    val text = when {
        groups == null -> "Still looking"
        groups.isEmpty() -> "None found"
        else -> "${count(groups.size, "set")}  ·  $note"
    }
    Collection(icon, key, title, text, spare, modifier, onClick)
}

@Composable
private fun Collection(icon: String, key: String, title: String, note: String, size: Long, modifier: Modifier, onClick: () -> Unit) =
    ListRow(title, note, modifier, value = if (size == 0L) null else bytes(size), onClick = onClick) { IconTile(icon, Modifier.shared(key)) }

private val tiles = listOf(Shelf.Images, Shelf.Videos, Shelf.Audio, Shelf.Documents)

@Composable
private fun Overview(model: CleanViewModel, intro: Intro, open: (Screen) -> Unit) {
    val analysis = model.analysis
    val freed = model.freed
    val buckets = remember(analysis, freed) { Timeline.of(analysis?.added ?: freed, freed, Span.Days) }
    Row(Modifier.fillMaxWidth().height(116.dp), Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (column in 0..1) {
                    val i = row * 2 + column
                    val shelf = tiles[i]
                    Box(
                        Modifier.enter(intro, 5 + i).pressable(Shapes.Tile, depth = 0.9f) { open(Screen.Files(shelf)) }
                            .semantics { contentDescription = shelf.title },
                    ) { IconTile(Line.of(shelf), Modifier.shared("shelf-$shelf"), 54.dp) }
                }
            }
        }
        Column(
            Modifier.weight(1f).enter(intro, 6).pressable(Shapes.Row, "Open activity") { open(Screen.Activity) }.fillMaxSize().glass(Shapes.Row, 1.5f)
                .padding(vertical = 12.dp),
        ) {
            Label("New files", Modifier.padding(horizontal = 14.dp), Type.Meta, Tone.Muted)
            MiniTrend(buckets, Modifier.fillMaxWidth().weight(1f).padding(vertical = 5.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                RollingBytes(if (analysis == null) 0 else buckets.sumOf { it.added }, style = Type.Large, unit = Type.Body)
                GoldChip("7 days")
            }
        }
    }
}
