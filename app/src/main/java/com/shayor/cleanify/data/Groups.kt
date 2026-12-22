package com.shayor.cleanify.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.BitSet
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/** Files that are the same, or nearly so. The first one is the one worth keeping. */
class FileGroup(val files: IntArray, index: FileIndex) {
    val key = files[0]
    val bytes = files.sumOf { index.sizes[it] }
    val spare = bytes - index.sizes[files[0]]
}

/** Remembers fingerprints while the app is open, so scanning again reads only files that are new or changed. */
class Memo<T : Any> {
    private data class Key(val path: String, val size: Long, val time: Long)
    private val known = ConcurrentHashMap<Key, T>()

    suspend fun get(index: FileIndex, file: Int, make: suspend (String) -> T?): T? {
        val key = Key(index.path(file), index.sizes[file], index.times[file])
        return known[key] ?: make(key.path)?.also { known[key] = it }
    }
}

object Duplicates {
    const val SMALLEST = 16L shl 10
    private const val BLOCK = 4096
    private val workers = Dispatchers.IO.limitedParallelism(4)

    class Memory {
        internal val samples = Memo<Long>()
        internal val digests = Memo<String>()
    }

    /**
     * Files with identical content. Three sieves, each far cheaper than the next: the same size, the same bytes at three
     * places, and finally the same SHA-256 of everything.
     */
    suspend fun find(index: FileIndex, gone: BitSet, memory: Memory = Memory()): List<FileGroup> {
        val candidates = IntList()
        for (i in 0 until index.count) {
            if (!gone[i] && index.sizes[i] >= SMALLEST && index.place(i) and (Place.THUMBNAILS or Place.CACHE) == 0) candidates += i
        }
        val sized = candidates.toArray().sortedByKey(descending = true) { index.sizes[it] }.runs { a, b -> index.sizes[a] == index.sizes[b] }
        val sampled = sized.refine { i -> memory.samples.get(index, i) { sample(it, index.sizes[i]) } }
        val same = sampled.refine { i -> memory.digests.get(index, i, ::digest) }
        return same.map { files -> FileGroup(files.sortedByKey(descending = false) { index.times[it] / 1000 }, index) }.sortedByDescending { it.spare }
    }

    /** Neighbours that belong together; loners are dropped. */
    private inline fun IntArray.runs(same: (Int, Int) -> Boolean): List<IntArray> {
        val runs = ArrayList<IntArray>()
        var start = 0
        for (i in 1..size) if (i == size || !same(this[start], this[i])) {
            if (i - start > 1) runs += copyOfRange(start, i)
            start = i
        }
        return runs
    }

    private suspend fun <K : Any> List<IntArray>.refine(key: suspend (Int) -> K?): List<IntArray> = coroutineScope {
        map { group -> group.map { file -> async(workers) { key(file)?.let { it to file } } } }.flatMap { pending ->
            pending.awaitAll().filterNotNull().groupBy({ it.first }, { it.second }).values.filter { it.size > 1 }.map { it.toIntArray() }
        }
    }

    /** A quick fingerprint of the start, the middle and the end. */
    private fun sample(path: String, size: Long): Long? = try {
        RandomAccessFile(path, "r").use { file ->
            val buffer = ByteArray(BLOCK)
            var hash = -3750763034362895579L
            for (at in longArrayOf(0, (size - BLOCK) / 2, size - BLOCK)) {
                file.seek(at)
                file.readFully(buffer)
                for (b in buffer) hash = (hash xor b.toLong()) * 1099511628211L
            }
            hash
        }
    } catch (_: IOException) {
        null // unreadable files are never called duplicates
    }

    private suspend fun digest(path: String): String? = try {
        RandomAccessFile(path, "r").use { file ->
            val sha = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(256 shl 10)
            while (true) {
                coroutineContext.ensureActive()
                val n = file.read(buffer)
                if (n < 0) break
                sha.update(buffer, 0, n)
            }
            String(sha.digest(), Charsets.ISO_8859_1)
        }
    } catch (_: IOException) {
        null
    }
}

/** A picture boiled down to 64 brightness steps and its average colour. */
data class Look(val steps: Long, val red: Int, val green: Int, val blue: Int, val flat: Boolean) {
    fun resembles(other: Look): Boolean {
        if (flat || other.flat) return false // a plain picture resembles every other plain picture
        val shade = maxOf(kotlin.math.abs(red - other.red), kotlin.math.abs(green - other.green), kotlin.math.abs(blue - other.blue))
        return shade <= 22 && java.lang.Long.bitCount(steps xor other.steps) <= 9
    }

    companion object {
        const val WIDTH = 9
        const val HEIGHT = 8

        /** Reads a 9x8 picture of ARGB pixels. */
        fun of(pixels: IntArray): Look {
            val light = IntArray(pixels.size) {
                val p = pixels[it]
                ((p shr 16 and 255) * 299 + (p shr 8 and 255) * 587 + (p and 255) * 114) / 1000
            }
            var steps = 0L
            for (y in 0 until HEIGHT) for (x in 0 until WIDTH - 1) {
                steps = steps shl 1
                if (light[y * WIDTH + x] > light[y * WIDTH + x + 1]) steps = steps or 1
            }
            fun mean(shift: Int) = pixels.sumOf { it shr shift and 255 } / pixels.size
            return Look(steps, mean(16), mean(8), mean(0), light.max() - light.min() < 24)
        }
    }
}

object Similar {
    private const val REACH = 6
    private const val APART = 90_000L
    private val workers = Dispatchers.Default.limitedParallelism(3)

    /** Photos taken within moments of each other that look alike. Only photos with a neighbour in time are ever opened. */
    suspend fun find(index: FileIndex, gone: BitSet, memory: Memo<Look>, look: suspend (String) -> Look?): List<FileGroup> {
        val photos = IntList()
        for (i in 0 until index.count) {
            val skip = Place.THUMBNAILS or Place.CACHE or Place.SCREENSHOTS
            if (!gone[i] && index.kind(i) == Kind.Image && index.sizes[i] >= Duplicates.SMALLEST && index.place(i) and skip == 0) photos += i
        }
        val order = photos.toArray().sortedByKey(descending = false) { index.times[it] / 1000 }
        fun near(a: Int, b: Int) = index.times[order[b]] - index.times[order[a]] <= APART
        val looks = coroutineScope {
            order.indices.map { i ->
                if (i > 0 && near(i - 1, i) || i < order.lastIndex && near(i, i + 1)) async(workers) { memory.get(index, order[i], look) } else null
            }.map { it?.await() }
        }
        val group = IntArray(order.size) { it }
        fun top(i: Int): Int {
            var at = i
            while (group[at] != at) at = group[at]
            return at
        }
        for (a in order.indices) {
            val look = looks[a] ?: continue
            for (b in a + 1..minOf(a + REACH, order.lastIndex)) {
                if (!near(a, b)) break
                if (looks[b]?.resembles(look) == true) group[top(b)] = top(a)
            }
        }
        return order.indices.groupBy(::top).values.filter { it.size > 1 }
            // The largest file usually has the most detail.
            .map { list -> FileGroup(IntArray(list.size) { order[list[it]] }.sortedByKey(descending = true) { index.sizes[it] }, index) }
            .sortedByDescending { it.spare }
    }
}
