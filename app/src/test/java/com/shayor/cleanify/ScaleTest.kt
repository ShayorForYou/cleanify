package com.shayor.cleanify

import com.shayor.cleanify.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.management.ManagementFactory
import java.util.BitSet

/** 300,000 files in 15,000 folders. CPU time is measured, so a busy computer does not matter. */
class ScaleTest {
    @Test fun threeHundredThousandFiles() {
        val ext = listOf("jpg", "mp4", "pdf", "txt", "tmp", "mp3", "zip", "dat")
        val reader = FolderReader { path, into ->
            val depth = path.count { it == '/' }
            if (depth < 4) repeat(if (depth == 1) 15 else if (depth == 2) 32 else 31) { into.folder("folder$it") }
            else repeat(20) { into.file("IMG_2026_$it.${ext[it % 8]}", 20_000L + it * 7919L, 1_700_000_000_000L + it * 86_400_000L) }
        }
        val index = runBlocking { Walker(listOf("/r"), reader).walk() }
        assertEquals(15 * 32 * 31 * 20, index.count)
        val cpu = ManagementFactory.getThreadMXBean()
        fun time(name: String, work: () -> Unit) {
            repeat(4) { work() }
            val best = (1..6).minOf { val t = cpu.currentThreadCpuTime; work(); (cpu.currentThreadCpuTime - t) / 1e6 }
            println("SCALE $name: %.1f ms".format(best))
        }
        val none = BitSet()
        lateinit var a: Analysis
        time("analysis of ${index.count} files") { a = Analysis.of(index, none, none, 1_790_000_000_000L, emptyMap()) { true } }
        time("search by name") { a.shelf(Shelf.All).count { index.names[it].contains("2026_19", true) } }
        time("sort by date") { a.shelf(Shelf.All).sortedByKey(true) { index.times[it] / 1000 } }
    }
}
