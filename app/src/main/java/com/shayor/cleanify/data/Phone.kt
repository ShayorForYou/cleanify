package com.shayor.cleanify.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.File
import java.io.IOException

data class Access(val files: Boolean = false, val usage: Boolean = false)

data class Disk(val total: Long = 0, val free: Long = 0) {
    val used get() = total - free
    val percent get() = if (total == 0L) 0 else (used * 100 / total).toInt()
}

data class App(
    val pkg: String, val label: String, val system: Boolean, val installed: Long,
    /** Zero when the system does not tell us, see [Access.usage]. */
    val code: Long, val data: Long, val cache: Long,
    /** The part of [cache] on shared storage. Only this part can be cleared for all apps at once. */
    val sharedCache: Long,
    /** Zero when it was not opened within the past year. */
    val used: Long,
) {
    val size get() = code + data + cache

    fun unused(now: Long) = !system && now - maxOf(used, installed) > 30 * Analysis.DAY
}

/** Everything we ask the system about. */
class Phone(private val context: Context) {
    private val packages = context.packageManager
    private val stats = context.getSystemService(StorageStatsManager::class.java)
    private val workers = Dispatchers.IO.limitedParallelism(4)

    fun access() = Access(
        files = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED,
        usage = context.getSystemService(AppOpsManager::class.java).let {
            @Suppress("DEPRECATION")
            it.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
        },
    )

    /** Internal storage first, then memory cards. */
    @Suppress("DEPRECATION")
    fun roots(): List<String> {
        val main = Environment.getExternalStorageDirectory().path
        if (Build.VERSION.SDK_INT < 30) return listOf(main)
        val cards = context.getSystemService(StorageManager::class.java).storageVolumes
            .filter { it.state == Environment.MEDIA_MOUNTED }.mapNotNull { it.directory?.path }
        return (listOf(main) + cards).distinct()
    }

    fun disk(): Disk = try {
        Disk(stats.getTotalBytes(StorageManager.UUID_DEFAULT), stats.getFreeBytes(StorageManager.UUID_DEFAULT))
    } catch (_: IOException) {
        StatFs(Environment.getDataDirectory().path).let { Disk(it.totalBytes, it.availableBytes) }
    }

    suspend fun apps(usage: Boolean): List<App> = coroutineScope {
        val now = System.currentTimeMillis()
        val used = if (usage) context.getSystemService(UsageStatsManager::class.java).queryAndAggregateUsageStats(now - 365 * Analysis.DAY, now) else emptyMap()
        packages.getInstalledPackages(0).map { info ->
            async(workers) { read(info, usage, used[info.packageName]?.lastTimeUsed ?: 0) }
        }.awaitAll().filterNotNull()
    }

    private fun read(info: PackageInfo, usage: Boolean, used: Long): App? {
        val app = info.applicationInfo ?: return null
        var code = File(app.sourceDir ?: return null).length()
        var data = 0L
        var cache = 0L
        var shared = 0L
        if (usage) try {
            val sizes = stats.queryStatsForPackage(app.storageUuid, info.packageName, Process.myUserHandle())
            code = sizes.appBytes
            cache = sizes.cacheBytes
            if (Build.VERSION.SDK_INT >= 31) shared = sizes.externalCacheBytes.takeIf { it >= 64 shl 10 } ?: 0 // empty folders count for a few kilobytes
            data = (sizes.dataBytes - cache).coerceAtLeast(0)
        } catch (_: PackageManager.NameNotFoundException) {
            return null // uninstalled while we were reading
        } catch (_: IOException) {
        }
        return App(
            info.packageName, app.loadLabel(packages).toString(), app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            info.firstInstallTime, code, data, cache, shared, used,
        )
    }

    fun isInstalled(pkg: String) = versionOf(pkg) != null

    @Suppress("DEPRECATION")
    private fun versionOf(pkg: String): Long? = try {
        code(packages.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES).takeIf { it.applicationInfo != null } ?: return null)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /** Reads what each APK file would install. */
    suspend fun installers(index: FileIndex): Map<Int, Installer> = coroutineScope {
        (0 until index.count).filter { index.kinds[it].toInt() == Kind.Installer.ordinal && index.names[it].endsWith(".apk", true) }.take(400).map { i ->
            async(workers) {
                val path = index.path(i)
                val info = packages.getPackageArchiveInfo(path, 0) ?: return@async null
                val app = info.applicationInfo ?: return@async null
                app.sourceDir = path
                app.publicSourceDir = path
                val label = app.loadLabel(packages).toString().takeIf { it != info.packageName } ?: index.names[i]
                i to Installer(info.packageName, label, info.versionName.orEmpty().ifEmpty { "No version" }, code(info), versionOf(info.packageName))
            }
        }.awaitAll().filterNotNull().toMap()
    }

    @Suppress("DEPRECATION")
    private fun code(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    fun look(path: String): Look? {
        val picture = pictureOf(path, 96) ?: return null
        val small = Bitmap.createScaledBitmap(picture, Look.WIDTH, Look.HEIGHT, true)
        val pixels = IntArray(Look.WIDTH * Look.HEIGHT)
        small.getPixels(pixels, 0, Look.WIDTH, 0, 0, Look.WIDTH, Look.HEIGHT)
        return Look.of(pixels)
    }
}
