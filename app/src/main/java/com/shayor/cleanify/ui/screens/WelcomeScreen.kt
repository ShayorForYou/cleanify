package com.shayor.cleanify.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.CleanViewModel
import com.shayor.cleanify.ui.appInfo
import com.shayor.cleanify.ui.askForFiles
import com.shayor.cleanify.ui.askForUsage
import com.shayor.cleanify.ui.kit.*

/** Shown until there is access to files. Says what is asked for, why, and what happens with it. */
@Composable
fun WelcomeScreen(model: CleanViewModel) {
    val intro = rememberIntro()
    val context = LocalContext.current
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        // Once refused for good the dialog no longer appears; the settings page always works.
        refused = granted.values.any { !it }
        model.refresh()
    }
    val allow = {
        when {
            Build.VERSION.SDK_INT >= 30 -> context.askForFiles()
            refused -> context.appInfo(context.packageName)
            else -> ask.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
        Unit
    }
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Mark(true, Modifier.enter(intro, 0), 76.dp)
            Label("Room for what matters", Modifier.padding(top = 22.dp).enter(intro, 1).semantics { heading() }, Type.Headline, align = TextAlign.Center, maxLines = 2)
            Label(
                "Cleanify finds what fills your phone and lets you decide what goes. Everything happens on this phone.",
                Modifier.padding(top = 8.dp).padding(horizontal = 28.dp).enter(intro, 2), color = Tone.Muted, align = TextAlign.Center, maxLines = 4,
            )
            Spacer(Modifier.height(30.dp))
            TitledPanel(Modifier.enter(intro, 3, 34.dp), pill = { Pill("What it needs") }) {
                Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                    Need(Line.Folder, "Access to files", "To find and remove files you choose", model.access.files, Modifier.enter(intro, 5), allow)
                    Need(Line.Clock, "Usage access", "Optional. Shows app sizes and unused apps", model.access.usage, Modifier.enter(intro, 6)) { context.askForUsage() }
                    MainButton("Allow access to files", Modifier.fillMaxWidth().padding(top = 6.dp).enter(intro, 7), Line.Shield, onClick = allow)
                }
            }
        }
    }
}

@Composable
private fun Need(icon: String, title: String, note: String, given: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().pressable(Shapes.Row, enabled = !given, onClick = onClick).height(66.dp).glass(Shapes.Row, 0.9f).padding(start = 12.dp, end = 16.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        IconTile(icon)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Label(title)
            Label(note, style = Type.Meta, color = Tone.Muted, maxLines = 2)
        }
        Check(given)
    }
}
