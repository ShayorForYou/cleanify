package com.shayor.cleanify.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.Proposal
import com.shayor.cleanify.data.Analysis
import com.shayor.cleanify.data.FileIndex
import com.shayor.cleanify.data.Kind
import com.shayor.cleanify.data.Shelf
import com.shayor.cleanify.data.sortedByKey
import com.shayor.cleanify.ui.BAR
import com.shayor.cleanify.ui.FileRow
import com.shayor.cleanify.ui.GridPanel
import com.shayor.cleanify.ui.MediaCell
import com.shayor.cleanify.ui.Placeholder
import com.shayor.cleanify.ui.Summary
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext

enum class FileOrder(val label: String) {
    Largest("Largest first"), Newest("Newest first"), Oldest("Oldest first"), Name("By name");

    val next get() = entries[(ordinal + 1) % entries.size]

    fun sort(index: FileIndex, files: IntArray) = when (this) {
        Largest -> files // shelves come in this order
        Newest -> files.sortedByKey(descending = true) { index.times[it] / 1000 }
        Oldest -> files.sortedByKey(descending = false) { index.times[it] / 1000 }
        Name -> files.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { index.names[it] }).toIntArray()
    }
}

/** What the list shows, together with the index the positions belong to. */
private class Shown(val index: FileIndex, val files: IntArray, val counts: List<Pair<Kind, Int>>, val bytes: Long)

private data class Request(val analysis: Analysis?, val query: String, val kind: Kind?, val order: FileOrder)

private fun answer(analysis: Analysis, shelf: Shelf, request: Request): Shown {
    val index = analysis.index
    val query = request.query.trim()
    val counts = IntArray(Kind.all.size)
    val matching = analysis.shelf(shelf).filterTo(ArrayList()) { i ->
        if (query.isNotEmpty() && !index.names[i].contains(query, true)) return@filterTo false
        counts[index.kinds[i].toInt()]++
        request.kind == null || index.kinds[i].toInt() == request.kind.ordinal
    }.toIntArray()
    return Shown(
        index, request.order.sort(index, matching), Kind.all.filter { counts[it.ordinal] > 0 }.map { it to counts[it.ordinal] },
        matching.sumOf { index.sizes[it] },
    )
}

@Composable
fun FilesScreen(model: CleanViewModel, shelf: Shelf, focusSearch: Boolean, back: () -> Unit) {
    val field = rememberTextFieldState()
    var kind by rememberSaveable { mutableStateOf<Kind?>(null) }
    var order by rememberSaveable { mutableStateOf(if (shelf == Shelf.Downloads) FileOrder.Oldest else FileOrder.Largest) }
    var shown by remember { mutableStateOf<Shown?>(null) }
    val intro = rememberIntro()
    val selection = remember(model.analysis) { Selection() }

    // Filtering and sorting stay off the main thread, and a new letter drops the search for the old one.
    LaunchedEffect(Unit) {
        snapshotFlow { Request(model.analysis, field.text.toString(), kind, order) }.collectLatest { request ->
            val analysis = request.analysis ?: return@collectLatest
            shown = withContext(Dispatchers.Default) { answer(analysis, shelf, request) }
        }
    }

    val now = shown
    val toggle: (Int) -> Unit = { file -> now?.let { selection.set(file, file !in selection, it.index.sizes[file]) } }
    val all = now != null && selection.count > 0 && selection.hasAll(now.files)
    Box(Modifier.fillMaxSize()) {
        Browse(
            title = shelf.title, back = back, intro = intro, field = field, focusSearch = focusSearch,
            hints = if (shelf == Shelf.All) listOf("Search files", "Try invoice or holiday", "Try .pdf or .zip") else listOf("Search ${shelf.title.lowercase()}"),
            resetKey = Triple(field.text.toString(), kind, order), columns = if (shelf.media) 3 else 1,
            chips = {
                val counts = now?.counts.orEmpty()
                if (counts.size > 1 || kind != null) {
                    FilterChip("All", counts.sumOf { it.second }, kind == null) { kind = null }
                    counts.forEach { (it, n) -> FilterChip(it.label, n, kind == it) { kind = if (kind == it) null else it } }
                }
            },
            summary = {
                Summary(
                    Line.of(shelf), "shelf-$shelf", if (now == null) "Looking" else count(now.files.size, "file"),
                    if (now == null) shelf.note else if (shelf.media) "${bytes(now.bytes)}  ·  Hold one to open it" else "${bytes(now.bytes)}  ·  Tap an icon to open it",
                    it, action = if (now == null || now.files.isEmpty()) null else if (all) "Clear" else "Select all",
                ) { if (all) selection.clear() else now?.let { s -> selection.setAll(s.files, true) { s.index.sizes[it] } } }
            },
            pill = { CyclePill(order.label, "Change order") { order = order.next } },
        ) {
            if (now == null) items(5, span = { GridItemSpan(maxLineSpan) }) { Placeholder(Modifier.enter(intro, 4 + it)) }
            else {
                items(now.files.size, key = { now.files[it] }, contentType = { 0 }) { i ->
                    val file = now.files[i]
                    val modifier = Modifier.animateItem().enter(intro, if (shelf.media) 5 + i / 3 else 5 + i)
                    if (shelf.media) MediaCell(now.index, file, selection, modifier) { toggle(file) }
                    else FileRow(now.index, file, selection, modifier) { toggle(file) }
                }
                if (now.files.isEmpty()) item("empty", span = { GridItemSpan(maxLineSpan) }) {
                    if (field.text.isEmpty()) EmptyNote("Nothing here", "No files belong in this list.", icon = Line.of(shelf))
                    else EmptyNote("Nothing matches", "No file has this in its name.")
                }
            }
        }
        SelectionBar(selection, "file") {
            model.propose(Proposal(shelf.title, selection.count, selection.bytes, selection.toArray(), offerBin = true))
        }
    }
}

/** Shared frame: bar, search and chips stay put while the list scrolls inside a panel that runs off the screen. */
@Composable
internal fun Browse(
    title: String, back: () -> Unit, intro: Intro, field: TextFieldState, hints: List<String>, focusSearch: Boolean,
    resetKey: Any, columns: Int = 1, chips: @Composable () -> Unit, summary: @Composable (Modifier) -> Unit, pill: @Composable () -> Unit,
    items: LazyGridScope.() -> Unit,
) {
    val list = rememberLazyGridState()
    val focus = LocalFocusManager.current
    val key by rememberUpdatedState(resetKey)
    // Only a real change scrolls to the top; returning to the screen keeps its position.
    LaunchedEffect(list) { snapshotFlow { key }.drop(1).collect { list.scrollToItem(0) } }
    LaunchedEffect(list) { snapshotFlow { list.isScrollInProgress }.collect { if (it) focus.clearFocus() } }
    // Focus once, not again when coming back from another screen.
    var focusPending by rememberSaveable { mutableStateOf(focusSearch) }
    val autoFocus = remember { focusPending }
    LaunchedEffect(Unit) { focusPending = false }

    val bar = @Composable { TopBar(title, back, Modifier.enter(intro, 0)) }
    val search = @Composable { SearchBar(field, hints, autoFocus, Modifier.padding(horizontal = 18.dp).padding(top = 6.dp).enter(intro, 1)) }
    if (LocalWide.current) TwoPanes(
        bar,
        left = {
            search()
            summary(Modifier.padding(top = 8.dp).enter(intro, 2))
            FlowRow(Modifier.enter(intro, 3).fillMaxWidth().padding(horizontal = 18.dp).padding(top = 4.dp), Arrangement.spacedBy(6.dp)) { chips() }
        },
        right = { GridPanel(Modifier.fillMaxSize().padding(end = 14.dp).enter(intro, 3, 40.dp), pill, columns, BAR, list, items) },
    ) else Column(Modifier.fillMaxSize().statusBarsPadding()) {
        bar()
        search()
        Row(
            Modifier.enter(intro, 2).padding(top = 6.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            Arrangement.spacedBy(6.dp),
        ) { chips() }
        summary(Modifier.enter(intro, 3))
        Spacer(Modifier.height(6.dp))
        GridPanel(Modifier.weight(1f).padding(horizontal = 14.dp).enter(intro, 4, 40.dp), pill, columns, BAR, list, items)
    }
}
