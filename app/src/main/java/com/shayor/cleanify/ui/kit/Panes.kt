package com.shayor.cleanify.ui.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Whether there is room for two columns: tablets, unfolded phones and phones on their side. */
val LocalWide = compositionLocalOf { false }

fun isWide(width: Dp, height: Dp) = width >= 600.dp && (width >= 840.dp || width > height)

/** The wide layout of every screen: what it is about on the left, the list on the right. Each side scrolls alone. */
@Composable
fun TwoPanes(bar: @Composable () -> Unit = {}, left: @Composable ColumnScope.() -> Unit, right: @Composable BoxScope.() -> Unit) {
    Row(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.weight(0.45f).fillMaxHeight()) {
            bar()
            Column(
                Modifier.fillMaxSize().fadeEdges(top = 8.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 8.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, content = left,
            )
        }
        Box(Modifier.weight(0.55f).fillMaxHeight().padding(top = 8.dp), content = right)
    }
}
