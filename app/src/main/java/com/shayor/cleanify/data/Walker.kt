package com.shayor.cleanify.data

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.util.BitSet
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Receives the entries of one folder. */
interface Entries {
    fun file(name: String, size: Long, time: Long)
    fun folder(name: String)
    /** Something is there that we cannot describe. */
    fun unknown()
}

fun interface FolderReader {
    fun read(path: String, into: Entries)
}

/** One lstat per entry answers type, size and date together; java.io.File would ask the file system three times. */
object SystemReader : FolderReader {
    override fun read(path: String, into: Entries) {
        val names = File(path).list() ?: return into.unknown()
        for (name in names) {
            val stat = try {
                Os.lstat("$path/$name")
            } catch (_: ErrnoException) {
                into.unknown()
                continue
            }
            when {
                OsConstants.S_ISDIR(stat.st_mode) -> into.folder(name)
                OsConstants.S_ISREG(stat.st_mode) -> into.file(name, stat.st_size, stat.st_mtime * 1000)
                else -> into.unknown()
            }
        }
    }
}

/** Reads the whole tree with several workers, one small task per folder. */
class Walker(private val roots: List<String>, private val reader: FolderReader = SystemReader) {
    private val fileCount = AtomicInteger()
    private val byteCount = AtomicLong()
    val files get() = fileCount.get()
    val bytes get() = byteCount.get()

    private val workers = Dispatchers.IO.limitedParallelism((Runtime.getRuntime().availableProcessors()).coerceIn(4, 8))

    /** The entries of one folder. Written by one worker only and read after all are done. */
    private class Listing(val path: String, val parent: Listing?, val depth: Int, val place: Int) : Entries {
        var names = arrayOfNulls<String>(8)
        var sizes = LongArray(8)
        var times = LongArray(8)
        var count = 0
        var bytes = 0L
        var unsure = false
        var folders: ArrayList<String>? = null
        var position = 0

        override fun file(name: String, size: Long, time: Long) {
            if (count == sizes.size) {
                names = names.copyOf(count * 2)
                sizes = sizes.copyOf(count * 2)
                times = times.copyOf(count * 2)
            }
            names[count] = name
            sizes[count] = size
            times[count] = time
            count++
            bytes += size
        }

        override fun folder(name: String) {
            (folders ?: ArrayList<String>().also { folders = it }) += name
        }

        override fun unknown() {
            unsure = true
        }
    }

    suspend fun walk(): FileIndex {
        val done = ArrayList<Listing>()
        coroutineScope { roots.forEach { visit(Listing(it, null, 0, 0), done) } }
        return flatten(done)
    }

    private fun CoroutineScope.visit(listing: Listing, done: ArrayList<Listing>) {
        launch(workers) {
            reader.read(listing.path, listing)
            fileCount.addAndGet(listing.count)
            byteCount.addAndGet(listing.bytes)
            synchronized(done) { done += listing }
            listing.folders?.forEach { name ->
                if (listing.depth == 0 && name == Bin.FOLDER) return@forEach
                visit(Listing("${listing.path}/$name", listing, listing.depth + 1, Place.of(listing.place, listing.depth + 1, name)), done)
            }
        }
    }

    private fun flatten(listings: List<Listing>): FileIndex {
        listings.forEachIndexed { i, it -> it.position = i }
        val total = listings.sumOf { it.count }
        val names = arrayOfNulls<String>(total)
        val folderOf = IntArray(total)
        val sizes = LongArray(total)
        val times = LongArray(total)
        val kinds = ByteArray(total)
        val unsure = BitSet()
        var at = 0
        listings.forEach { listing ->
            if (listing.unsure) unsure.set(listing.position)
            val n = listing.count
            System.arraycopy(listing.names, 0, names, at, n)
            System.arraycopy(listing.sizes, 0, sizes, at, n)
            System.arraycopy(listing.times, 0, times, at, n)
            folderOf.fill(listing.position, at, at + n)
            for (i in at until at + n) kinds[i] = Kind.of(names[i]!!).ordinal.toByte()
            at += n
        }
        @Suppress("UNCHECKED_CAST")
        return FileIndex(
            roots, Array(listings.size) { listings[it].path }, IntArray(listings.size) { listings[it].parent?.position ?: -1 },
            IntArray(listings.size) { listings[it].depth }, IntArray(listings.size) { listings[it].place }, unsure,
            names as Array<String>, folderOf, sizes, times, kinds,
        )
    }
}
