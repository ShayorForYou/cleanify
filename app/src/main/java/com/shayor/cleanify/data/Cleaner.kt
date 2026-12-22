package com.shayor.cleanify.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Shared with the screen, which looks at it a few times a second instead of being told about every file. */
class Progress(val total: Int) {
    val done = AtomicInteger()
    val bytes = AtomicLong()
    val failed = AtomicInteger()
    val fraction get() = if (total == 0) 1f else done.get().toFloat() / total
}

/** The only code in the app that removes files. */
class Cleaner(private val index: FileIndex, private val bins: Map<String, Bin>) {
    private val workers = Dispatchers.IO.limitedParallelism(4)

    /**
     * Removes [files], or moves them to the bin. A file that changed since it was scanned is no longer the file that was
     * reviewed, so it stays. Returns the positions that are gone.
     */
    suspend fun remove(files: IntArray, toBin: Boolean, now: Long, progress: Progress): IntArray {
        val gone = IntList()
        suspend fun each(ids: List<Int>, act: (Int, File, Int) -> Boolean) = coroutineScope {
            ids.withIndex().chunked(CHUNK).forEach { part ->
                launch(workers) {
                    for ((n, id) in part) {
                        val file = File(index.path(id))
                        // Already gone counts as done; that is what was asked for.
                        val ok = !file.exists() || unchanged(file, id) && act(id, file, n)
                        if (ok) {
                            progress.bytes.addAndGet(index.sizes[id])
                            synchronized(gone) { gone += id }
                        } else progress.failed.incrementAndGet()
                        progress.done.incrementAndGet()
                    }
                }
            }
        }
        for ((root, ids) in files.groupBy { index.rootOf(index.path(it)) }) {
            val bin = bins[root]
            if (root == null || toBin && bin == null) {
                progress.failed.addAndGet(ids.size)
                progress.done.addAndGet(ids.size)
            } else if (toBin) {
                val places = try {
                    bin!!.reserve(ids.map(index::path), now)
                } catch (_: IOException) {
                    progress.failed.addAndGet(ids.size)
                    progress.done.addAndGet(ids.size)
                    continue
                }
                each(ids) { _, file, n -> file.renameTo(places[n]) }
            } else each(ids) { _, file, _ -> file.delete() }
        }
        return gone.toArray()
    }

    /** Folders must come deepest first. The system refuses to delete one that has anything in it, so nothing can be lost. */
    fun removeFolders(folders: IntArray, progress: Progress): IntArray {
        val gone = IntList()
        for (folder in folders) {
            val file = File(index.folders[folder])
            if (index.depths[folder] > 1 && (file.delete() || !file.exists())) gone += folder
            progress.done.incrementAndGet()
        }
        return gone.toArray()
    }

    private fun unchanged(file: File, id: Int) =
        file.length() == index.sizes[id] && file.lastModified() / 1000 == index.times[id] / 1000

    private companion object {
        const val CHUNK = 32
    }
}
