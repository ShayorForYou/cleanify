package com.shayor.cleanify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.Proposal
import com.shayor.cleanify.data.Analysis
import com.shayor.cleanify.data.Bin
import com.shayor.cleanify.data.Binned
import com.shayor.cleanify.data.Kind
import com.shayor.cleanify.ui.BAR
import com.shayor.cleanify.ui.GridPanel
import com.shayor.cleanify.ui.Summary
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*
import kotlinx.coroutines.delay

@Composable
fun BinScreen(model: CleanViewModel, back: () -> Unit) {
    val intro = rememberIntro()
    val items = model.bin
    val selection = remember(items) { Selection() }
    val total = remember(items) { items.sumOf { it.size } }
    var restored by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(restored) {
        if (restored != null) {
            delay(2600)
            restored = null
        }
    }
    val now = remember(items) { System.currentTimeMillis() }
    val list: LazyGridScope.() -> Unit = {
        itemsIndexed(items, key = { _, item -> item.id }) { i, item ->
            BinRow(item, i, now, selection, Modifier.animateItem().enter(intro, 3 + i))
        }
        if (items.isEmpty()) item("empty") {
            EmptyNote("The bin is empty", "Files you delete can wait here for ${Bin.KEEP_DAYS} days in case you change your mind.", icon = Line.Trash)
        }
    }
    val bar = @Composable { TopBar("Bin", back, Modifier.enter(intro, 0)) }
    val summary = @Composable {
        Summary(
            Line.Trash, "bin", restored?.let { "${count(it, "file")} restored" } ?: bytes(total),
            if (items.isEmpty()) "Nothing waiting" else "${count(items.size, "file")}  ·  Still using space",
            Modifier.enter(intro, 1), action = if (items.isEmpty()) null else "Empty bin",
        ) { model.propose(Proposal("Bin", items.size, total, binned = items)) }
    }
    val pill = @Composable { Pill("Kept for ${Bin.KEEP_DAYS} days") }
    Box(Modifier.fillMaxSize()) {
        if (LocalWide.current) TwoPanes(bar, left = { summary() }, right = {
            GridPanel(Modifier.fillMaxSize().padding(end = 14.dp).enter(intro, 2, 40.dp), pill, room = BAR, items = list)
        }) else Column(Modifier.fillMaxSize().statusBarsPadding()) {
            bar()
            summary()
            Spacer(Modifier.height(8.dp))
            GridPanel(Modifier.weight(1f).padding(horizontal = 14.dp).enter(intro, 2, 40.dp), pill, room = BAR, items = list)
        }
        val chosen = { selection.toArray().map { items[it] } }
        SelectionBar(
            selection, "file", action = "Restore", icon = Line.Restore, second = "Delete",
            onSecond = { model.propose(Proposal("Bin", selection.count, selection.bytes, binned = chosen())) },
        ) { model.restore(chosen()) { restored = it } }
    }
}

@Composable
private fun BinRow(item: Binned, id: Int, now: Long, selection: Selection, modifier: Modifier) {
    val on by selection.watch(id)
    val left = (Bin.KEEP_DAYS - (now - item.at) / Analysis.DAY).coerceAtLeast(1).toInt()
    Row(
        modifier.fillMaxWidth().pressable(Shapes.Row, role = Role.Checkbox, depth = 0.98f) { selection.set(id, !on, item.size) }
            .semantics { toggleableState = ToggleableState(on) }.height(60.dp).glass(Shapes.Row, 0.9f).padding(start = 10.dp, end = 14.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Thumb(item.file.path, Kind.of(item.name).takeIf { it != Kind.Installer } ?: Kind.Archive, Modifier.size(40.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Label(item.name)
            Label("${count(left, "day")} left", style = Type.Meta, color = Tone.Muted)
        }
        Label(bytes(item.size))
        Check(on)
    }
}
