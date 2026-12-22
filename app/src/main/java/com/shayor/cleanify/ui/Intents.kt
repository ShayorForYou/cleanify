package com.shayor.cleanify.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import java.io.File

private fun Context.start(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

private fun Context.self() = Uri.fromParts("package", packageName, null)

fun Context.openFile(path: String) {
    val uri = try {
        FileProvider.getUriForFile(this, "$packageName.files", File(path))
    } catch (_: IllegalArgumentException) {
        return // on a volume we do not share from
    }
    val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(path.substringAfterLast('.', "").lowercase()) ?: "*/*"
    start(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

fun Context.appInfo(pkg: String) = start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))

@RequiresApi(30)
fun Context.askForFiles() {
    if (!start(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, self()))) start(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
}

fun Context.askForUsage() {
    // Some phones do not open the page for a single app.
    if (Build.VERSION.SDK_INT < 29 || !start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, self()))) start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
}

fun uninstall(pkg: String) = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null)).putExtra(Intent.EXTRA_RETURN_RESULT, true)

/**
 * The system's own dialog for clearing the caches that apps keep on shared storage. It exists since Android 11, but only
 * Android 12 also tells how much there is.
 */
val canClearCaches get() = Build.VERSION.SDK_INT >= 31

@RequiresApi(30)
fun clearCaches() = Intent(StorageManager.ACTION_CLEAR_APP_CACHE)
