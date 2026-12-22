package com.shayor.cleanify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.data.Kind
import com.shayor.cleanify.data.Shelf
import com.shayor.cleanify.ui.ListRow
import com.shayor.cleanify.ui.Screen
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*
import com.shayor.cleanify.ui.shared

private class Part(val name: String, val note: String, val icon: String, val key: String?, val bytes: Long, val color: Color, val screen: Screen?)

/** Where the space went. */
@Composable
fun StorageScreen(model: CleanViewModel, open: (Screen) -> Unit, back: () -> Unit) {
    val intro = rememberIntro()
    val analysis = model.analysis
    val apps = model.apps
    val disk = model.disk
    val dark = Tone.dark
    val parts = remember(analysis, apps, disk, dark) {
        fun shelf(shelf: Shelf, color: Color) = Part(
            shelf.title, count(analysis?.shelf(shelf)?.size ?: 0, "file"), Line.of(shelf), "shelf-$shelf", analysis?.bytesOf(shelf) ?: 0, color, Screen.Files(shelf),
        )
        val appBytes = apps.orEmpty().sumOf { it.size }
        val known = listOf(
            Part("Apps", count(apps.orEmpty().size, "app"), Line.Grid, "apps", appBytes, Tone.Ink, Screen.Apps()),
            shelf(Shelf.Images, Tone.Blue), shelf(Shelf.Videos, Tone.GoldLine), shelf(Shelf.Audio, Color(0xFF9DBFE6)),
            shelf(Shelf.Documents, Tone.Gold), shelf(Shelf.Archives, Tone.GoldText),
        )
        val listed = listOf(Shelf.Images, Shelf.Videos, Shelf.Audio, Shelf.Documents, Shelf.Archives).sumOf { analysis?.bytesOf(it) ?: 0 }
        val other = (analysis?.bytes ?: 0) - listed
        val binned = model.bin.sumOf { it.size }
        val system = (disk.used - appBytes - (analysis?.bytes ?: 0) - binned).coerceAtLeast(0)
        (known + listOf(
            Part("Other files", "Everything without a known type", Line.of(Kind.Other), null, other, Tone.Mist, Screen.Files(Shelf.All)),
            Part("Bin", count(model.bin.size, "file"), Line.Trash, "bin", binned, Tone.Muted, Screen.Bin),
            Part("System", "Android and what we cannot see", Line.Shield, null, system, Tone.Faint, null),
        )).filter { it.bytes > 0 }.sortedByDescending { it.bytes }
    }
    var focus by remember { mutableStateOf<Int?>(null) }
    val slices = remember(parts, disk, dark) { parts.map { Slice(it.name, it.bytes, it.color) } + Slice("Free", disk.free, Tone.Track) }
    val shown = focus?.let(slices::getOrNull)

    val ring = @Composable {
        Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp).enter(intro, 1), Alignment.Center) {
            PartsRing(slices, focus, side = 210.dp) {
                Column(Modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
                    RollingBytes(shown?.value ?: disk.used, style = Type.Display)
                    RollingLabel(shown?.label ?: "of ${bytes(disk.total)} used", Type.Meta, Tone.Muted)
                    GoldChip(if (shown == null) "${disk.percent}% full" else "${(shown.value * 100 / disk.total.coerceAtLeast(1))}% of it", Modifier.padding(top = 6.dp))
                }
            }
        }
    }
    val list = @Composable {
        TitledPanel(Modifier.enter(intro, 3, 34.dp), pill = { Pill("What takes up space") }) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                parts.forEachIndexed { i, part ->
                    ListRow(
                        part.name, part.note, Modifier.enter(intro, 4 + i), value = bytes(part.bytes),
                        // Tapping highlights a part that has no page of its own.
                        onClick = { part.screen?.let(open) ?: run { focus = if (focus == i) null else i } },
                    ) {
                        Box(Modifier.pressable(Shapes.Tile, "Highlight in the ring", depth = 0.88f) { focus = if (focus == i) null else i }) {
                            IconTile(part.icon, if (part.key == null) Modifier else Modifier.shared(part.key))
                            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(7.dp).pillBackground { part.color })
                        }
                    }
                }
            }
        }
    }
    val bar = @Composable { TopBar("Storage", back, Modifier.enter(intro, 0)) }
    if (LocalWide.current) TwoPanes(bar, left = { ring() }, right = {
        Column(Modifier.fillMaxSize().fadeEdges(top = 8.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 8.dp, bottom = 16.dp, end = 14.dp)) { list() }
    }) else Column(Modifier.fillMaxSize().statusBarsPadding()) {
        bar()
        Column(Modifier.fillMaxSize().fadeEdges(top = 10.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 14.dp).padding(bottom = 20.dp)) {
            ring()
            list()
        }
    }
}
