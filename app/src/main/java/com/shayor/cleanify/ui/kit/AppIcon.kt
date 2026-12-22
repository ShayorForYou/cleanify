package com.shayor.cleanify.ui.kit

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ICON_PX = 168
private val icons = LruCache<String, ImageBitmap>(160)
private val iconLoader = Dispatchers.IO.limitedParallelism(2)

/** Renders adaptive icons without the launcher's mask, so every icon can wear the same squircle. */
private fun render(pm: PackageManager, pkg: String): ImageBitmap? {
    val drawable = try {
        pm.getApplicationIcon(pkg)
    } catch (_: PackageManager.NameNotFoundException) {
        return null
    }
    return draw(drawable)
}

internal fun draw(drawable: Drawable): ImageBitmap {
    val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    if (drawable is AdaptiveIconDrawable) {
        val bleed = ICON_PX / 4 // layers are 108dp with the middle 72dp visible
        listOfNotNull(drawable.background, drawable.foreground).forEach {
            it.setBounds(-bleed, -bleed, ICON_PX + bleed, ICON_PX + bleed)
            it.draw(canvas)
        }
    } else {
        drawable.setBounds(0, 0, ICON_PX, ICON_PX)
        drawable.draw(canvas)
    }
    return bitmap.onGpu().asImageBitmap()
}

/** Sends the picture to the graphics memory now, on this thread, instead of during the first frame that shows it. */
internal fun Bitmap.onGpu(): Bitmap = copy(Bitmap.Config.HARDWARE, false) ?: this

@Composable
fun AppIcon(pkg: String, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    val pm = LocalContext.current.packageManager
    var icon by remember(pkg) { mutableStateOf(icons[pkg]) }
    val shown = remember(pkg) { Animatable(if (icon == null) 0f else 1f) }
    LaunchedEffect(pkg) {
        if (icon == null) {
            icon = withContext(iconLoader) { render(pm, pkg) }?.also { icons.put(pkg, it) }
            shown.animateTo(1f, tween(280))
        }
    }
    val shape = if (size > 60.dp) Shapes.Card else Shapes.Tile
    Box(modifier.size(size).tile(shape, lift = 8.dp)) {
        icon?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.clip(shape)) }
    }
}
