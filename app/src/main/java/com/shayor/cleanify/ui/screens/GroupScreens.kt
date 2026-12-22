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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.Proposal
import com.shayor.cleanify.data.FileGroup
import com.shayor.cleanify.ui.BAR
import com.shayor.cleanify.ui.FileRow
import com.shayor.cleanify.ui.GridPanel
import com.shayor.cleanify.ui.MediaCell
import com.shayor.cleanify.ui.Placeholder
import com.shayor.cleanify.ui.Summary
import com.shayor.cleanify.ui.ago
import com.shayor.cleanify.ui.bytes
import com.shayor.cleanify.ui.count
import com.shayor.cleanify.ui.kit.*

@Composable
fun DuplicatesScreen(model: CleanViewModel, back: () -> Unit) =
    GroupScreen(model, model.duplicates, "Duplicates", "duplicates", Line.Twins, false, "Every file here is one of a kind.", back)

@Composable
fun SimilarScreen(model: CleanViewModel, back: () -> Unit) =
    GroupScreen(model, model.similar, "Similar photos", "similar", Line.Layers, true, "No photos were taken moments apart that look alike.", back)

/** Sets of files that belong together. One of every set always stays, whatever is tapped. */
@Composable
private fun GroupScreen(
    model: CleanViewModel, groups: List<FileGroup>?, title: String, key: String, icon: String, pictures: Boolean, none: String, back: () -> Unit,
) {
    val intro = rememberIntro()
    val index = model.analysis?.index
    val selection = remember(groups) { Selection() }
    val haptics = LocalHapticFeedback.current
    val extras = remember(groups) { groups.orEmpty().flatMap { it.files.drop(1) }.toIntArray() }
    val spare = remember(groups) { groups?.sumOf { it.spare } ?: 0L }
    val all = extras.isNotEmpty() && selection.hasAll(extras)

    fun toggle(group: FileGroup, file: Int) {
        val on = file !in selection
        if (on && group.files.all { it == file || it in selection }) haptics.performHapticFeedback(HapticFeedbackType.Reject)
        else selection.set(file, on, index!!.sizes[file])
    }

    val list: LazyGridScope.() -> Unit = {
        when {
            groups == null || index == null -> items(5, span = { GridItemSpan(maxLineSpan) }) { Placeholder(Modifier.enter(intro, 4 + it)) }
            groups.isEmpty() -> item("none", span = { GridItemSpan(maxLineSpan) }) { EmptyNote("Nothing to sort out", none, icon = icon) }
            else -> groups.forEachIndexed { g, group ->
                item("group-${group.key}", span = { GridItemSpan(maxLineSpan) }, contentType = "head") {
                    Row(Modifier.animateItem().fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = if (g == 0) 0.dp else 8.dp).height(26.dp).enter(intro, 4 + g), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Label(count(group.files.size, if (pictures) "photo" else "copy", if (pictures) "photos" else "copies"), style = Type.Meta, color = Tone.Muted)
                        Label("${bytes(group.spare)} to spare", style = Type.Meta, color = Tone.GoldText)
                    }
                }
                items(group.files.size, key = { group.files[it] }, contentType = { "file" }) { i ->
                    val file = group.files[i]
                    val modifier = Modifier.animateItem().enter(intro, 5 + g)
                    if (pictures) MediaCell(index, file, selection, modifier, badge = if (i == 0) "Best" else null) { toggle(group, file) }
                    else FileRow(
                        index, file, selection, modifier,
                        note = "${if (i == 0) "Oldest" else ago(index.times[file])}  ·  ${index.shortFolder(index.folderOf[file])}",
                    ) { toggle(group, file) }
                }
            }
        }
    }
    val bar = @Composable { TopBar(title, back, Modifier.enter(intro, 0)) }
    val summary = @Composable {
        Summary(
            icon, key, if (groups == null) "Still looking" else "${bytes(spare)} to spare",
            when {
                groups == null -> "Comparing what is inside your files"
                groups.isEmpty() -> "None found"
                else -> "${count(groups.size, "set")}  ·  One of each always stays"
            },
            Modifier.enter(intro, 1), action = if (extras.isEmpty()) null else if (all) "Clear" else "Select extras",
        ) {
            val clear = all
            selection.clear()
            if (!clear && index != null) selection.setAll(extras, true) { index.sizes[it] }
        }
    }
    val pill = @Composable { Pill(if (pictures) "Best shot first" else "Oldest first") }
    val columns = if (pictures) 3 else 1
    Box(Modifier.fillMaxSize()) {
        if (LocalWide.current) TwoPanes(bar, left = { summary() }, right = {
            GridPanel(Modifier.fillMaxSize().padding(end = 14.dp).enter(intro, 2, 40.dp), pill, columns, BAR, items = list)
        }) else Column(Modifier.fillMaxSize().statusBarsPadding()) {
            bar()
            summary()
            Spacer(Modifier.height(8.dp))
            GridPanel(Modifier.weight(1f).padding(horizontal = 14.dp).enter(intro, 2, 40.dp), pill, columns, BAR, items = list)
        }
        SelectionBar(selection, if (pictures) "photo" else "copy", if (pictures) "photos" else "copies") {
            model.propose(Proposal(title, selection.count, selection.bytes, selection.toArray(), offerBin = true))
        }
    }
}
