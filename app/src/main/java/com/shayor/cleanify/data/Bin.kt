package com.shayor.cleanify.data

import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/** A file waiting in the bin. */
class Binned(val file: File, val original: String, val at: Long, val size: Long) {
    val id: String get() = file.name
    val name get() = original.substringAfterLast('/')
}

/**
 * A folder on the same storage as the files it takes in, so throwing away and restoring only renames them. Next to them lies
 * a list of where each one came from; it survives clearing the app's data or uninstalling it.
 */
class Bin(root: String) {
    private val folder = File(root, FOLDER)
    private val list = File(folder, "list")
    private val serial = AtomicInteger()

    /** Books a place for each file. Written down before anything moves, so a crash can never orphan a file. */
    @Synchronized
    fun reserve(originals: List<String>, now: Long): List<File> {
        folder.mkdirs()
        File(folder, ".nomedia").createNewFile()
        val places = originals.map { File(folder, "${now.toString(36)}-${serial.getAndIncrement().toString(36)}") }
        list.appendText(buildString {
            places.forEachIndexed { i, place -> append(place.name).append('\t').append(now).append('\t').append(escape(originals[i])).append('\n') }
        })
        return places
    }

    fun contents(): List<Binned> {
        val lines = try {
            if (list.exists()) list.readLines() else return emptyList()
        } catch (_: IOException) {
            return emptyList()
        }
        return lines.mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 3) return@mapNotNull null
            val file = File(folder, parts[0])
            if (file.isFile) Binned(file, unescape(parts[2]), parts[1].toLongOrNull() ?: 0, file.length()) else null
        }
    }

    /** Puts a file back where it was, beside whatever has taken its name since. Returns the new path, or null. */
    fun restore(item: Binned): String? {
        val original = File(item.original)
        original.parentFile?.mkdirs()
        var target = original
        var n = 1
        while (target.exists()) {
            val dot = original.name.lastIndexOf('.').takeIf { it > 0 } ?: original.name.length
            target = File(original.parentFile, "${original.name.substring(0, dot)} (${n++})${original.name.substring(dot)}")
        }
        return if (item.file.renameTo(target)) target.path else null
    }

    /** Drops lines whose file is no longer here. */
    @Synchronized
    fun tidy() {
        if (!list.exists()) return
        val left = contents()
        if (left.isEmpty()) {
            list.delete()
            File(folder, ".nomedia").delete()
            folder.delete() // succeeds only when nothing else is inside
        } else {
            val fresh = File(folder, "list.new")
            fresh.writeText(left.joinToString("") { "${it.id}\t${it.at}\t${escape(it.original)}\n" })
            fresh.renameTo(list)
        }
    }

    companion object {
        const val FOLDER = ".cleanify"
        const val KEEP_DAYS = 30

        private fun escape(path: String) = path.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

        private fun unescape(text: String) = buildString {
            var i = 0
            while (i < text.length) {
                val c = text[i++]
                if (c != '\\' || i == text.length) append(c) else append(
                    when (val next = text[i++]) {
                        't' -> '\t'
                        'n' -> '\n'
                        else -> next
                    },
                )
            }
        }
    }
}
