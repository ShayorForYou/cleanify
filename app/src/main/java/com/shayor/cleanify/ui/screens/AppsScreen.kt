package com.shayor.cleanify.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.data.App
import com.shayor.cleanify.ui.AppsAbout
import com.shayor.cleanify.ui.CheckTarget
import com.shayor.cleanify.ui.Placeholder
import com.shayor.cleanify.ui.Summary
import com.shayor.cleanify.ui.ago
import com.shayor.cleanify.ui.appInfo
import com.shayor.cleanify.ui.askForUsage
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*
import com.shayor.cleanify.ui.uninstall

private enum class AppOrder(val label: String) {
    Size("Largest first"), Cache("Most cache"), Unused("Longest unused"), Name("By name");

    val next get() = entries[(ordinal + 1) % entries.size]

    companion object {
        fun of(about: AppsAbout) = when (about) {
            AppsAbout.Size -> Size
            AppsAbout.Unused -> Unused
            AppsAbout.Cache -> Cache
        }
    }

    fun sort(apps: List<App>) = when (this) {
        Size -> apps.sortedByDescending { it.size }
        Cache -> apps.sortedByDescending { it.cache }
        Unused -> apps.sortedBy { maxOf(it.used, it.installed) }
        Name -> apps.sortedBy { it.label.lowercase() }
    }
}

private enum class AppFilter(val label: String) { Yours("Yours"), Unused("Unused"), System("System") }

@Composable
fun AppsScreen(model: CleanViewModel, about: AppsAbout, back: () -> Unit) {
    val context = LocalContext.current
    val field = rememberTextFieldState()
    val query = field.text.toString()
    val apps = model.apps
    val usage = model.access.usage
    var filter by rememberSaveable { mutableStateOf(if (about == AppsAbout.Unused) AppFilter.Unused else AppFilter.Yours) }
    var order by rememberSaveable { mutableStateOf(AppOrder.of(about)) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val intro = rememberIntro()
    val now = remember { System.currentTimeMillis() }
    val groups = remember(apps) {
        mapOf(
            AppFilter.Yours to apps.orEmpty().filter { !it.system },
            AppFilter.Unused to apps.orEmpty().filter { it.unused(now) },
            AppFilter.System to apps.orEmpty().filter { it.system },
        )
    }
    val shown = remember(groups, query, filter, order) {
        val q = query.trim()
        order.sort(groups.getValue(filter).filter { q.isEmpty() || it.label.contains(q, true) || it.pkg.contains(q, true) })
    }
    val ids = remember(apps) { apps.orEmpty().withIndex().associate { it.value.pkg to it.index } }
    val selection = remember(apps) { Selection() }

    // The system asks about one app at a time; the next question follows as soon as one is answered.
    var queue by remember { mutableStateOf<List<String>>(emptyList()) }
    val remover = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        queue = queue.drop(1)
        if (queue.isEmpty()) model.loadApps()
    }
    LaunchedEffect(queue) { queue.firstOrNull()?.let { remover.launch(uninstall(it)) } }

    Box(Modifier.fillMaxSize()) {
        Browse(
            title = "Apps", back = back, intro = intro, field = field, hints = listOf("Search apps", "Try a package name"), focusSearch = false,
            resetKey = Triple(query, filter, order),
            chips = {
                AppFilter.entries.forEach {
                    if (it != AppFilter.Unused || usage) FilterChip(it.label, groups.getValue(it).size, filter == it) { filter = it }
                }
            },
            summary = {
                Summary(
                    if (about == AppsAbout.Unused) Line.Clock else if (about == AppsAbout.Cache) Line.Layers else Line.Grid, if (about == AppsAbout.Unused) "unused" else if (about == AppsAbout.Cache) "caches" else "apps", bytes(shown.sumOf { it.size }),
                    if (usage) "${count(shown.size, "app")}  ·  ${bytes(shown.sumOf { it.cache })} of cache" else "Data and cache are not included",
                    it, action = if (usage) null else "Show all sizes",
                ) { context.askForUsage() }
            },
            pill = { CyclePill(order.label, "Change order") { order = order.next } },
        ) {
            if (apps == null) items(6) { Placeholder(Modifier.enter(intro, 4 + it)) }
            itemsIndexed(shown, key = { _, app -> app.pkg }, contentType = { _, _ -> 0 }) { i, app ->
                val id = ids.getValue(app.pkg)
                AppRow(
                    app, usage, id, selection, opened == app.pkg, if (order == AppOrder.Cache) app.cache else app.size,
                    // Rows below an opening one are pushed by its height, so they need no placement animation of their own.
                    Modifier.animateItem(placementSpec = null).enter(intro, 5 + i),
                    toggle = { opened = if (opened == app.pkg) null else app.pkg },
                    info = { context.appInfo(app.pkg) },
                    remove = { queue = listOf(app.pkg) },
                )
            }
            if (apps != null && shown.isEmpty()) item("empty") {
                if (query.isEmpty()) EmptyNote("Nothing here", if (filter == AppFilter.Unused) "You have opened all of your apps lately." else "No apps to show.", icon = Line.Grid)
                else EmptyNote("Nothing matches", "No app has this name.")
            }
        }
        SelectionBar(selection, "app", action = "Uninstall") {
            val chosen = selection.toArray().map { apps!![it].pkg }
            selection.clear()
            queue = chosen
        }
    }
}

@Composable
private fun AppRow(
    app: App, usage: Boolean, id: Int, selection: Selection, open: Boolean, value: Long, modifier: Modifier,
    toggle: () -> Unit, info: () -> Unit, remove: () -> Unit,
) {
    val on by selection.watch(id)
    val turn = animateFloatAsState(if (open) 180f else 0f, Motion.soft(), label = "turn")
    Column(modifier.fillMaxWidth().glass(Shapes.Row, 0.9f)) {
        Row(
            Modifier.fillMaxWidth().pressable(Shapes.Row, if (open) "Close" else "Show details", depth = 0.98f, onClick = toggle)
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }.height(62.dp).padding(start = 12.dp, end = 4.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            AppIcon(app.pkg)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Label(app.label)
                Label(
                    when {
                        !usage -> "Installed ${ago(app.installed).lowercaseFirst()}"
                        app.used == 0L -> "Not opened in a year"
                        else -> "Opened ${ago(app.used).lowercaseFirst()}"
                    },
                    style = Type.Meta, color = Tone.Muted,
                )
            }
            Label(bytes(value), style = Type.Title)
            // System apps cannot be removed, so there is nothing to choose.
            if (app.system) Box(Modifier.size(44.dp), Alignment.Center) { Glyph(Line.Down, Modifier.graphicsLayer { rotationZ = turn.value }, 14.dp, Tone.Muted) }
            else CheckTarget(on, "Choose ${app.label}") { selection.set(id, !on, app.size) }
        }
        Unfold(open) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp), Arrangement.spacedBy(10.dp)) {
                val parts = listOf(Slice("App", app.code, Tone.Blue), Slice("Data", app.data, Tone.GoldLine), Slice("Cache", app.cache, Tone.Mist))
                if (usage) {
                    SplitBar(parts, Modifier.arrive(0))
                    Row(Modifier.arrive(0).fillMaxWidth(), Arrangement.SpaceBetween) {
                        parts.forEach {
                            Row(Modifier.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                                Box(Modifier.size(6.dp).pillBackground { it.color })
                                Label(it.label, style = Type.Meta, color = Tone.Muted)
                                Label(bytes(it.value), style = Type.Meta)
                            }
                        }
                    }
                }
                Row(Modifier.arrive(1), Arrangement.spacedBy(8.dp)) {
                    Small(if (app.cache > 0) "Clear data or cache" else "App info", Line.Open, Modifier.weight(1f), info)
                    if (!app.system) Small("Uninstall", Line.Trash, Modifier.weight(0.8f), remove)
                }
            }
        }
    }
}

private fun String.lowercaseFirst() = replaceFirstChar(Char::lowercase)

@Composable
private fun Small(text: String, icon: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.pressable(Shapes.Pill, depth = 0.94f, onClick = onClick).height(44.dp), Alignment.Center) {
        Row(
            Modifier.fillMaxWidth().height(36.dp).tile(Shapes.Pill, lift = 6.dp).padding(horizontal = 12.dp),
            Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
        ) {
            Glyph(icon, size = 14.dp)
            Label(text, style = Type.Meta)
        }
    }
}
