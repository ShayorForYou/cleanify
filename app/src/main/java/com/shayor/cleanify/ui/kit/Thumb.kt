package com.shayor.cleanify.ui.kit

import android.content.pm.PackageManager
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cleanify.data.Kind
import com.shayor.cleanify.data.frameOf
import com.shayor.cleanify.data.pictureOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Up to an eighth of the memory the app may use, counted in kilobytes. */
private val pictures = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8 shr 10).toInt()) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024 + 1
}
private val loader = Dispatchers.IO.limitedParallelism(4)

/** Decoding stops as soon as the row is scrolled away. */
private suspend fun load(path: String, kind: Kind, side: Int, packages: PackageManager): ImageBitmap? = withContext(loader) {
    suspendCancellableCoroutine { waiting ->
        val signal = CancellationSignal()
        waiting.invokeOnCancellation { signal.cancel() }
        val picture = try {
            when (kind) {
                Kind.Image -> pictureOf(path, side, signal)?.onGpu()?.asImageBitmap()
                Kind.Video -> frameOf(path, side, signal)?.onGpu()?.asImageBitmap()
                Kind.Installer -> packages.getPackageArchiveInfo(path, 0)?.applicationInfo?.let {
                    it.sourceDir = path
                    it.publicSourceDir = path
                    draw(it.loadIcon(packages))
                }
                else -> null
            }
        } catch (_: OperationCanceledException) {
            null
        } catch (_: RuntimeException) {
            null // damaged files can upset the system's decoders
        }
        waiting.resume(picture)
    }
}

/** A small look inside a file; files without one show the icon of their kind. */
@Composable
fun Thumb(path: String, kind: Kind, modifier: Modifier = Modifier, shape: Shape = Shapes.Tile, side: Int = 144, icon: Dp = 18.dp) {
    val visual = kind == Kind.Image || kind == Kind.Video || kind == Kind.Installer
    val key = "$side$path"
    var picture by remember(key) { mutableStateOf(if (visual) pictures[key] else null) }
    val shown = remember(key) { Animatable(if (picture == null) 0f else 1f) }
    val packages = LocalContext.current.packageManager
    if (visual) LaunchedEffect(key) {
        if (picture != null) return@LaunchedEffect
        delay(40) // rows that fly past in a fling never start decoding
        try {
            picture = load(path, kind, side, packages)?.also { pictures.put(key, it) }
            shown.animateTo(1f, tween(260))
        } catch (e: CancellationException) {
            throw e
        }
    }
    Box(modifier.pillBackground(shape) { Tone.Tile }, Alignment.Center) {
        if (picture == null) Glyph(Line.of(kind), size = icon, color = Tone.Muted)
        picture?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.clip(shape), contentScale = ContentScale.Crop) }
    }
}
