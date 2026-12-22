package com.shayor.cleanify.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.data.JunkType
import com.shayor.cleanify.data.Kind
import com.shayor.cleanify.data.Shelf
import kotlin.math.abs

/** Hand-drawn line icons on a 24x24 grid. */
object Line {
    const val Back = "M14 6.5L8.5 12L14 17.5"
    const val Search = "M11 4.5a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13M15.8 15.8L20 20"
    const val Close = "M7.5 7.5L16.5 16.5M16.5 7.5L7.5 16.5"
    const val Frame = "M4.500 9V8a3.500 3.500 0 0 1 3.500-3.500H9M15 4.500H16a3.500 3.500 0 0 1 3.500 3.500V9M19.500 15V16a3.500 3.500 0 0 1-3.500 3.500H15M9 19.500H8a3.500 3.500 0 0 1-3.500-3.500V15"
    const val Grid = "M7 4.5h1.5a2 2 0 0 1 2 2V8a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6.500a2 2 0 0 1 2-2zM15.500 4.500H17a2 2 0 0 1 2 2V8a2 2 0 0 1-2 2h-1.500a2 2 0 0 1-2-2V6.500a2 2 0 0 1 2-2zM7 13.500h1.500a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-1.500a2 2 0 0 1 2-2zM15.500 13.500H17a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-1.500a2 2 0 0 1-2-2v-1.500a2 2 0 0 1 2-2z"
    const val Layers = "M12 4L20 8.250L12 12.500L4 8.250ZM4.500 12.250L12 16.250L19.500 12.250M4.500 16L12 20L19.500 16"
    const val Open = "M13.500 4.500H19.500V10.500M19.500 4.500L11.500 12.500M10.500 5.500H8.500a4 4 0 0 0-4 4v6a4 4 0 0 0 4 4h6a4 4 0 0 0 4-4V13.500"
    const val Info = "M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0-16M12 11.250V15.500M12 8.250V8.350"
    const val Share = "M12 14.500V4.500M8 8.250L12 4.250L16 8.250M5 13v3a4 4 0 0 0 4 4h6a4 4 0 0 0 4-4V13"
    const val Box = "M12 4L19 8V16L12 20L5 16V8ZM5 8L12 12L19 8M12 12V20"
    const val Down = "M7.500 10L12 14.500L16.500 10"
    const val Copy = "M10.500 8.500h6a2.500 2.500 0 0 1 2.500 2.500v6a2.500 2.500 0 0 1-2.500 2.500h-6a2.500 2.500 0 0 1-2.500-2.500v-6a2.500 2.500 0 0 1 2.500-2.500M5 14.500V7.500A3 3 0 0 1 8 4.500H15"
    const val Check = "M5.500 12.500L10 17L18.500 7.500"
    const val Plus = "M12 6V18M6 12H18"
    const val Minus = "M6 12H18"
    const val Up = "M12 18V6.500M7 11L12 6L17 11"
    const val DownArrow = "M12 6V17.500M7 13L12 18L17 13"
    const val Compare = "M9.500 5H7.500A3 3 0 0 0 4.500 8V16A3 3 0 0 0 7.500 19H9.500M14.500 5H16.500A3 3 0 0 1 19.500 8V16A3 3 0 0 1 16.500 19H14.500M12 3.500V20.500"
    const val File = "M13 4.500H8.500A2.500 2.500 0 0 0 6 7V17A2.500 2.500 0 0 0 8.500 19.500H15.500A2.500 2.500 0 0 0 18 17V9.500ZM13 4.500V9.500H18"
    const val Export = "M12 5V15M8 11.250L12 15.250L16 11.250M5 15.500V16.500A3 3 0 0 0 8 19.500H16A3 3 0 0 0 19 16.500V15.500"

    const val Sparkle = "M10.500 5C11.100 9.800 13.200 11.900 18 12.500C13.200 13.100 11.100 15.200 10.500 20C9.900 15.200 7.800 13.100 3 12.500C7.800 11.900 9.900 9.800 10.500 5ZM18 3.500C18.200 5.300 18.700 5.800 20.500 6C18.700 6.200 18.200 6.700 18 8.500C17.800 6.700 17.300 6.200 15.500 6C17.300 5.800 17.800 5.300 18 3.500Z"
    const val Trash = "M5 7.500H19M9.500 7.500V6a1.500 1.500 0 0 1 1.500-1.500h2a1.500 1.500 0 0 1 1.500 1.500V7.500M7 7.500L7.800 17.700A2 2 0 0 0 9.800 19.500H14.200A2 2 0 0 0 16.200 17.700L17 7.500M10.500 11V16M13.500 11V16"
    const val Clock = "M12 4.500a7.500 7.500 0 1 0 0 15a7.500 7.500 0 1 0 0-15M12 8V12L14.500 14"
    const val Image = "M8.500 5h7a3.500 3.500 0 0 1 3.500 3.500v7a3.500 3.500 0 0 1-3.500 3.500h-7a3.500 3.500 0 0 1-3.500-3.500v-7a3.500 3.500 0 0 1 3.500-3.500M5.500 16.500L10 12L16.500 18.500M14.500 9v.1"
    const val Video = "M7 6.500h7a2.500 2.500 0 0 1 2.500 2.500v6a2.500 2.500 0 0 1-2.500 2.500H7A2.500 2.500 0 0 1 4.500 15V9A2.500 2.500 0 0 1 7 6.500M16.500 10.500L20 8.500V15.500L16.500 13.500"
    const val Music = "M9 17.500V6.500L18.500 4.500V15.500M9 17.500a2.250 2.250 0 1 1-4.500 0a2.250 2.250 0 0 1 4.500 0M18.500 15.500a2.250 2.250 0 1 1-4.500 0a2.250 2.250 0 0 1 4.500 0"
    const val Text = "M13 4.500H8.500A2.500 2.500 0 0 0 6 7V17A2.500 2.500 0 0 0 8.500 19.500H15.500A2.500 2.500 0 0 0 18 17V9.500ZM13 4.500V9.500H18M9 13H15M9 16H13"
    const val Lines = "M7 5H17M5 9.500H19M5 14H19M8 18.500H16"
    const val Chat = "M8 5h8a3.500 3.500 0 0 1 3.500 3.500v5A3.500 3.500 0 0 1 16 17h-4.500L7.500 20V17A3.500 3.500 0 0 1 4.500 13.500v-5A3.500 3.500 0 0 1 8 5"
    const val Screenshot = "M9.500 4.500h5a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-5a2 2 0 0 1-2-2v-11a2 2 0 0 1 2-2M11 17H13"
    const val Folder = "M4.500 8.500V7A2 2 0 0 1 6.500 5H9.500L11.500 7.500H17.500A2 2 0 0 1 19.500 9.500V16.500A2.500 2.500 0 0 1 17 19H7A2.500 2.500 0 0 1 4.500 16.500Z"
    const val Restore = "M5 5.500V9.500H9M5.500 9.500A7.250 7.250 0 1 1 5 14"
    const val Shield = "M12 4L18.500 6.500V11.500C18.500 15.500 16 18.500 12 20C8 18.500 5.500 15.500 5.500 11.500V6.500ZM9 12L11.200 14.200L15 10"
    const val Large = "M9.500 4.500H4.500V9.500M14.500 19.500H19.500V14.500M4.500 4.500L10 10M19.500 19.500L14 14"
    const val Disk = "M5 7c0-3.300 14-3.300 14 0s-14 3.300-14 0V17c0 3.300 14 3.300 14 0V7M5 12c0 3.300 14 3.300 14 0"
    const val Twins = "M10 6h7.500a2 2 0 0 1 2 2v7.500M6.500 9h7.500a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6.500a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2"
    const val Broken = "M12 4L19 8V12M12 20L5 16V8L12 4M5 8L12 12L19 8M12 12V20M15.500 15.500L20 20M20 15.500L15.500 20"

    fun of(kind: Kind) = when (kind) {
        Kind.Image -> Image
        Kind.Video -> Video
        Kind.Audio -> Music
        Kind.Document -> Text
        Kind.Archive, Kind.Installer -> Box
        Kind.Other, Kind.Temporary -> File
        Kind.Log -> Lines
    }

    fun of(shelf: Shelf) = when (shelf) {
        Shelf.All -> Folder
        Shelf.Large -> Large
        Shelf.Screenshots -> Screenshot
        Shelf.Downloads -> Export
        Shelf.Chats -> Chat
        Shelf.Images -> Image
        Shelf.Videos -> Video
        Shelf.Audio -> Music
        Shelf.Documents -> Text
        Shelf.Archives -> Box
    }

    fun of(junk: JunkType) = when (junk) {
        JunkType.Temporary -> File
        JunkType.Thumbnails -> Image
        JunkType.AppCache -> Layers
        JunkType.Folders -> Folder
        JunkType.Logs -> Lines
        JunkType.Installers -> Box
        JunkType.Leftovers -> Broken
    }
}

private val parsed = HashMap<String, Path>()

/** Composition runs on the main thread, so a plain map is enough. */
private fun pathOf(data: String): Path = parsed.getOrPut(data) { PathParser().parsePathString(data).toPath() }

/** Draws a 24-grid path, stroked for line icons or filled for brand marks. */
@Composable
fun Glyph(data: String, modifier: Modifier = Modifier, size: Dp = 18.dp, color: Color = Tone.Ink, filled: Boolean = false, weight: Dp = 1.25.dp) {
    val path = remember(data) { pathOf(data) }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(s, Offset.Zero) {
            drawPath(path, color, style = if (filled) Fill else Stroke(weight.toPx() / s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Viewfinder corners around a line. While [active] the line sweeps and the corners breathe with it; then it glides back to centre. */
@Composable
fun ScanGlyph(active: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val frame = remember { pathOf(Line.Frame) }
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(active) {
        while (active) {
            sweep.animateTo(-1f, tween(620, easing = Motion.InOut))
            sweep.animateTo(1f, tween(620, easing = Motion.InOut))
        }
        sweep.animateTo(0f, Motion.soft())
    }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val away = abs(sweep.value).coerceAtMost(1f)
        val stroke = 1.35.dp.toPx() / s
        scale(s, Offset.Zero) {
            scale(1f + 0.07f * away, Offset(12f, 12f)) {
                drawPath(frame, Tone.Ink, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            val y = 12f + 4.5f * sweep.value
            val reach = 5.5f - 1.2f * away // shorter near the edges, where the corners curve in
            drawLine(Tone.Ink, Offset(12f - reach, y), Offset(12f + reach, y), stroke, StrokeCap.Round)
        }
    }
}

/** A white tile with an icon in it. */
@Composable
fun IconTile(icon: String, modifier: Modifier = Modifier, size: Dp = 38.dp, color: Color = Tone.Tile, ink: Color = Tone.Ink) {
    Box(modifier.size(size).tile(if (size > 60.dp) Shapes.Card else Shapes.Tile, color, lift = 8.dp), Alignment.Center) {
        Glyph(icon, size = size * 0.46f, color = ink)
    }
}
