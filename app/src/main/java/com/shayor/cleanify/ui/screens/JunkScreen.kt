package com.shayor.cleanify.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.Proposal
import com.shayor.cleanify.data.JunkGroup
import com.shayor.cleanify.data.JunkItem
import com.shayor.cleanify.data.JunkType
import com.shayor.cleanify.ui.AppsAbout
import com.shayor.cleanify.ui.BAR
import com.shayor.cleanify.ui.CheckTarget
import com.shayor.cleanify.ui.GridPanel
import com.shayor.cleanify.ui.ListRow
import com.shayor.cleanify.ui.Placeholder
import com.shayor.cleanify.ui.Screen
import com.shayor.cleanify.ui.askForUsage
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.canClearCaches
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*
import com.shayor.cleanify.ui.shared

/** The review: what was found, grouped, with everything that is certainly safe already ticked. */
@Composable
fun JunkScreen(model: CleanViewModel, open: (Screen) -> Unit, back: () -> Unit) {
    val intro = rememberIntro()
    val analysis = model.analysis
    val selection = remember(analysis) { Selection().apply { analysis?.junkItems?.forEach { if (it.safe) set(it.id, true, it.size) } } }
    var caches by rememberSaveable { mutableStateOf(true) }
    var opened by rememberSaveable { mutableStateOf<JunkType?>(null) }
    val cacheBytes = remember(model.apps) { model.cacheBytes }
    val privateBytes = remember(model.apps) { model.apps.orEmpty().sumOf { it.cache - it.sharedCache } }
    val withCaches = caches && canClearCaches && cacheBytes > 0
    val total = selection.bytes + if (withCaches) cacheBytes else 0L

    val clean = {
        val items = analysis?.junkItems.orEmpty()
        val chosen = selection.toArray().map { items[it] }
        val files = chosen.flatMap { it.files.asIterable() }.toIntArray()
        val folders = chosen.flatMap { it.folders.asIterable() }.toIntArray()
        model.propose(
            Proposal(
                if (chosen.isEmpty()) "App caches" else "Junk", files.size + folders.size, total, files, folders,
                // Installers, logs and leftovers may matter to someone, so those can be brought back.
                offerBin = chosen.any { !it.safe }, caches = withCaches,
            ),
        )
    }
    val head = @Composable {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 16.dp).enter(intro, 1), horizontalAlignment = Alignment.CenterHorizontally) {
            RollingBytes(total)
            GoldChip(if (selection.count == 0 && !withCaches) "Nothing chosen" else "Chosen for cleaning")
        }
    }
    val list: LazyGridScope.() -> Unit = {
        if (canClearCaches && cacheBytes > 0) item("caches") {
            SharedCaches(model, cacheBytes, withCaches, Modifier.animateItem(fadeOutSpec = null).enter(intro, 4)) { caches = !caches }
        }
        if (analysis == null) items(3) { Placeholder(Modifier.enter(intro, 5 + it)) }
        analysis?.junk?.forEachIndexed { i, group ->
            item(group.type, contentType = "group") {
                GroupRow(group, selection, opened == group.type, Modifier.animateItem(fadeOutSpec = null).enter(intro, 5 + i)) {
                    opened = if (opened == group.type) null else group.type
                }
            }
            if (opened == group.type) items(group.items, key = { it.id }, contentType = { "item" }) {
                ItemRow(it, selection, Modifier.animateItem())
            }
        }
        item("private") { PrivateCaches(model, privateBytes, Modifier.animateItem(fadeOutSpec = null).enter(intro, 9), open) }
        if (analysis != null && analysis.junk.isEmpty()) item("clean") { EmptyNote("No junk in your files", "There is nothing here that should go.", icon = Line.Sparkle) }
    }
    val bar = @Composable { TopBar("Clean", back, Modifier.enter(intro, 0)) { Mark(model.scanning) } }
    val pill = @Composable { Pill("Found on your phone") }
    Box(Modifier.fillMaxSize()) {
        if (LocalWide.current) TwoPanes(bar, left = { head() }, right = {
            GridPanel(Modifier.fillMaxSize().padding(end = 14.dp).enter(intro, 3, 40.dp), pill, room = BAR, items = list)
        }) else Column(Modifier.fillMaxSize().statusBarsPadding()) {
            bar()
            head()
            GridPanel(Modifier.weight(1f).padding(horizontal = 14.dp).enter(intro, 3, 40.dp), pill, room = BAR, items = list)
        }
        MainButton(
            if (total > 0) "Clean ${bytes(total)}" else "Clean",
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 26.dp).padding(bottom = 14.dp).widthIn(max = 420.dp).fillMaxWidth().enter(intro, 7),
            Line.Sparkle, enabled = selection.count > 0 || withCaches, onClick = clean,
        )
    }
}

/** Caches on shared storage; Android clears these for all apps in one go. */
@Composable
private fun SharedCaches(model: CleanViewModel, size: Long, on: Boolean, modifier: Modifier, toggle: () -> Unit) {
    val holders = remember(model.apps) { model.apps.orEmpty().count { it.sharedCache > 0 } }
    ListRow(
        "Shared app caches", "${count(holders, "app")}  ·  Rebuilt as needed", modifier, value = bytes(size),
        trailing = { CheckTarget(on, "Shared app caches", onClick = toggle) }, onClick = toggle,
    ) { IconTile(Line.Layers) }
}

/** Android lets nobody clear these but the owner of the phone, so this leads to the list instead of promising anything. */
@Composable
private fun PrivateCaches(model: CleanViewModel, size: Long, modifier: Modifier, open: (Screen) -> Unit) {
    val context = LocalContext.current
    val usage = model.access.usage
    ListRow(
        "Private app caches", if (usage) "Cleared by you, app by app" else "Tap to allow showing their size", modifier, value = if (usage) bytes(size) else null,
        trailing = { Box(Modifier.size(44.dp), Alignment.Center) { Glyph(Line.Down, Modifier.graphicsLayer { rotationZ = -90f }, 14.dp, Tone.Muted) } },
        onClick = { if (usage) open(Screen.Apps(AppsAbout.Cache)) else context.askForUsage() },
    ) { IconTile(Line.Shield, Modifier.shared("caches")) }
}

@Composable
private fun GroupRow(group: JunkGroup, selection: Selection, open: Boolean, modifier: Modifier, toggle: () -> Unit) {
    val ids = remember(group) { IntArray(group.items.size) { group.items[it].id } }
    val sizes = remember(group) { group.items.associate { it.id to it.size } }
    val all = selection.hasAll(ids)
    val turn = animateFloatAsState(if (open) 180f else 0f, Motion.soft(), label = "turn")
    ListRow(
        group.type.title, if (open) group.type.note else "${count(group.items.size, "item")}  ·  ${group.type.note}",
        modifier.semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
        value = if (group.size > 0) bytes(group.size) else null, action = if (open) "Close" else "Show items",
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(Line.Down, Modifier.graphicsLayer { rotationZ = turn.value }, 14.dp, Tone.Muted)
                CheckTarget(all, group.type.title) { selection.setAll(ids, !all) { sizes.getValue(it) } }
            }
        },
        onClick = toggle,
    ) { IconTile(Line.of(group.type)) }
}

@Composable
private fun ItemRow(item: JunkItem, selection: Selection, modifier: Modifier) {
    val on by selection.watch(item.id)
    Row(
        modifier.fillMaxWidth().padding(start = 14.dp).pressable(Shapes.Tile, role = Role.Checkbox, depth = 0.98f) { selection.set(item.id, item.id !in selection, item.size) }
            .semantics { toggleableState = ToggleableState(on) }.height(50.dp).glass(Shapes.Tile, 0.7f).padding(start = 14.dp, end = 15.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Label(item.title)
            Label(item.note, style = Type.Meta, color = Tone.Muted)
        }
        if (item.size > 0) Label(bytes(item.size), style = Type.Meta)
        Check(on, size = 20.dp)
    }
}
