package com.shayor.cleanify.data

import java.io.File
import java.io.IOException

/** [bytes] is space that really became free; files moved to the bin count once the bin is emptied. */
data class Cleanup(val at: Long, val what: String, val files: Int, val bytes: Long)

class History(private val file: File) {
    /** Newest first. */
    fun read(): List<Cleanup> = try {
        if (!file.exists()) emptyList() else file.readLines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size == 4) Cleanup(parts[0].toLongOrNull() ?: return@mapNotNull null, parts[1], parts[2].toIntOrNull() ?: 0, parts[3].toLongOrNull() ?: 0)
            else null
        }.asReversed()
    } catch (_: IOException) {
        emptyList()
    }

    fun add(entry: Cleanup) {
        try {
            file.appendText("${entry.at}\t${entry.what}\t${entry.files}\t${entry.bytes}\n")
        } catch (_: IOException) {
            // Losing a line of history must not turn a finished cleanup into a failed one.
        }
    }
}
