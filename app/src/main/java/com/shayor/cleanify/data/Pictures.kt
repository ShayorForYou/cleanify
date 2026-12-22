package com.shayor.cleanify.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.Size
import java.io.File
import java.io.IOException

/** A small version of a picture. From Android 10 on this uses the preview inside the photo when there is one. */
fun pictureOf(path: String, side: Int, signal: CancellationSignal? = null): Bitmap? = if (Build.VERSION.SDK_INT >= 29) try {
    ThumbnailUtils.createImageThumbnail(File(path), Size(side, side), signal)
} catch (_: IOException) {
    null
} else {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, options)
    options.inSampleSize = (minOf(options.outWidth, options.outHeight) / side).coerceAtLeast(1)
    options.inJustDecodeBounds = false
    BitmapFactory.decodeFile(path, options)
}

@Suppress("DEPRECATION")
fun frameOf(path: String, side: Int, signal: CancellationSignal? = null): Bitmap? = if (Build.VERSION.SDK_INT >= 29) try {
    ThumbnailUtils.createVideoThumbnail(File(path), Size(side, side), signal)
} catch (_: IOException) {
    null
} else ThumbnailUtils.createVideoThumbnail(path, MediaStore.Images.Thumbnails.MINI_KIND)
