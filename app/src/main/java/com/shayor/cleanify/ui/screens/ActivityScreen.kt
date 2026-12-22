package com.shayor.cleanify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.data.Bucket
import com.shayor.cleanify.data.Span
import com.shayor.cleanify.data.Timeline
import com.shayor.cleanify.ui.ago
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*

private fun List<Bucket>.lastBusy() = indexOfLast { it.total > 0 }.takeIf { it >= 0 } ?: lastIndex

/** How space filled up and how it was won back. */
@Composable
fun ActivityScreen(model: CleanViewModel, back: () -> Unit) {
    val intro = rememberIntro()
    var span by rememberSaveable { mutableStateOf(Span.Days) }
    val added = model.analysis?.added ?: model.freed
    val freed = model.freed
    val buckets = remember(added, freed, span) { Timeline.of(added, freed, span) }
    var selected by rememberSaveable { mutableIntStateOf(buckets.lastBusy()) }
    val saved = buckets.sumOf { it.freed }

    val chart: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(top = if (LocalWide.current) 0.dp else 14.dp).enter(intro, 1).semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
            RollingBytes(buckets.sumOf { it.added })
            GoldChip(if (saved == 0L) "Nothing freed yet" else "${bytes(saved)} freed")
        }
        TrendChart(buckets, selected, { selected = it }, Modifier.padding(top = 6.dp).enter(intro, 2))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).enter(intro, 3), Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
            Key("Added", buckets[selected].added, Tone.Blue)
            Key("Freed", buckets[selected].freed, Tone.GoldLine)
        }
        Segmented(Span.entries.map { it.label }, span.ordinal, Modifier.padding(horizontal = 48.dp).padding(top = 18.dp).fillMaxWidth().enter(intro, 4)) {
            span = Span.entries[it]
            selected = Timeline.of(added, freed, span).lastBusy()
        }
    }
    val panel: @Composable ColumnScope.() -> Unit = { Cleanups(model, intro) }
    val bar = @Composable { TopBar("New files", back, Modifier.enter(intro, 0)) }
    if (LocalWide.current) TwoPanes(bar, chart) {
        Column(
            Modifier.fillMaxSize().fadeEdges(top = 8.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 8.dp, bottom = 16.dp, end = 14.dp),
            content = panel,
        )
    } else Column(Modifier.fillMaxSize().statusBarsPadding()) {
        bar()
        Column(Modifier.fillMaxSize().fadeEdges(top = 10.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 20.dp)) {
            chart()
            Column(Modifier.padding(horizontal = 14.dp).padding(top = 24.dp), content = panel)
        }
    }
}

private const val PAGE = 10

@Composable
private fun Cleanups(model: CleanViewModel, intro: Intro) {
    val history = model.history
    var shown by rememberSaveable { mutableIntStateOf(PAGE) }
    TitledPanel(Modifier.enter(intro, 5), pill = { Pill("Cleanups", strong = if (history.isEmpty()) null else "${history.size}") }) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            if (history.isEmpty()) Label(
                "Every time you clean, what was removed is listed here.",
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Type.Meta, Tone.Muted, TextAlign.Center, 3,
            )
            history.take(shown).forEachIndexed { i, entry ->
                Row(
                    Modifier.fillMaxWidth().enter(intro, 6 + i).height(58.dp).glass(Shapes.Row, 0.9f).padding(start = 12.dp, end = 16.dp).semantics(mergeDescendants = true) { },
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    IconTile(if (entry.bytes == 0L) Line.Trash else Line.Sparkle, size = 36.dp)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                        Label(entry.what)
                        Label(if (entry.files == 0) ago(entry.at) else "${ago(entry.at)}  ·  ${count(entry.files, "item")}", style = Type.Meta, color = Tone.Muted)
                    }
                    if (entry.bytes > 0) Label(bytes(entry.bytes), style = Type.Title)
                }
            }
            if (history.size > shown) Box(Modifier.fillMaxWidth().pressable(Shapes.Row) { shown += PAGE }.height(44.dp), Alignment.Center) {
                Label("Show more", style = Type.Meta, color = Tone.BlueText)
            }
        }
    }
}

@Composable
private fun Key(text: String, value: Long, color: Color) {
    Row(Modifier.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Box(Modifier.size(10.dp, 3.dp).pillBackground { color })
        Label(text, style = Type.Meta, color = Tone.Muted)
        RollingLabel(bytes(value), Type.Meta)
    }
}
