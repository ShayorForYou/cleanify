package com.shayor.cleanify

import com.shayor.cleanify.data.Analysis
import com.shayor.cleanify.data.Bin
import com.shayor.cleanify.data.Cleaner
import com.shayor.cleanify.data.Cleanup
import com.shayor.cleanify.data.Duplicates
import com.shayor.cleanify.data.FileIndex
import com.shayor.cleanify.data.FolderReader
import com.shayor.cleanify.data.History
import com.shayor.cleanify.data.JunkType
import com.shayor.cleanify.data.Kind
import com.shayor.cleanify.data.Look
import com.shayor.cleanify.data.Memo
import com.shayor.cleanify.data.Progress
import com.shayor.cleanify.data.Shelf
import com.shayor.cleanify.data.Similar
import com.shayor.cleanify.data.Span
import com.shayor.cleanify.data.Tally
import com.shayor.cleanify.data.Timeline
import com.shayor.cleanify.data.Walker
import com.shayor.cleanify.data.sortedByKey
import com.shayor.cleanify.ui.bytes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.BitSet

class DataTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var root: File
    private val now = System.currentTimeMillis()
    private val old = now - 60 * Analysis.DAY

    /** What SystemReader does, with plain Java. */
    private val reader = FolderReader { path, into ->
        val list = File(path).listFiles()
        if (list == null) into.unknown()
        list?.forEach { if (it.isDirectory) into.folder(it.name) else into.file(it.name, it.length(), it.lastModified()) }
    }

    @Before fun setUp() {
        root = folder.newFolder("0")
    }

    private fun file(path: String, text: ByteArray = ByteArray(10), time: Long = old) = File(root, path).apply {
        parentFile!!.mkdirs()
        writeBytes(text)
        setLastModified(time)
    }

    private fun content(size: Int, seed: Int) = java.util.Random(seed.toLong()).let { r -> ByteArray(size).also(r::nextBytes) }
    private fun walk(): FileIndex = runBlocking { Walker(listOf(root.path), reader).walk() }
    private fun analyse(index: FileIndex, gone: BitSet = BitSet(), installed: Set<String> = emptySet()) =
        Analysis.of(index, gone, BitSet(), now, emptyMap()) { it in installed }
    private fun Analysis.titles(type: JunkType) = junk.find { it.type == type }?.items.orEmpty().map { it.title }
    private fun FileIndex.find(name: String) = names.indexOf(name)

    @Test fun kinds() {
        assertEquals(Kind.Image, Kind.of("a.JPG"))
        assertEquals(Kind.Video, Kind.of("a.b.mp4"))
        assertEquals(Kind.Temporary, Kind.of("film.mkv.crdownload"))
        assertEquals(Kind.Archive, Kind.of("a.7z"))
        listOf("jpg", "a.", "a.jp-g", "a.averylongextension", "", "a.aab").forEach { assertEquals(it, Kind.Other, Kind.of(it)) }
    }

    @Test fun sortsByKeyAndKeepsPositions() {
        val sizes = longArrayOf(5, 1L shl 38, 0, 5)
        assertArrayEquals(intArrayOf(1, 3, 0, 2), intArrayOf(0, 1, 2, 3).sortedByKey(true) { sizes[it] })
        assertEquals(0, IntArray(0).sortedByKey(true) { 0 }.size)
    }

    @Test fun walksEverythingButTheBin() {
        repeat(300) { file("DCIM/a${it % 20}/b/$it.jpg") }
        file("${Bin.FOLDER}/x")
        val index = walk()
        assertEquals(300, index.count)
        assertTrue(index.names.indices.all { File(index.path(it)).exists() })
        assertEquals("DCIM/a0/b", index.shortFolder(index.folderOf[index.find("0.jpg")]))
    }

    @Test fun findsJunkAndLeavesTheRestAlone() {
        file("Download/film.crdownload")
        file("Download/running.crdownload", time = now)
        file("DCIM/.thumbnails/1.jpg")
        file("DCIM/.thumbnails/.database_uuid")
        file("DCIM/Camera/photo.jpg")
        file("Documents/notes.txt")
        file("Android/media/com.gone.app/sent.jpg")
        file("Android/media/com.here.app/sent.jpg")
        val a = analyse(walk(), installed = setOf("com.here.app"))
        assertEquals(listOf("film.crdownload"), a.titles(JunkType.Temporary))
        assertEquals(listOf("DCIM/.thumbnails"), a.titles(JunkType.Thumbnails))
        assertEquals(1, a.junk.single { it.type == JunkType.Thumbnails }.items.single().files.size)
        assertEquals(listOf("com.gone.app"), a.titles(JunkType.Leftovers))
        assertTrue(a.junkItems.filter { it.type == JunkType.Leftovers }.none { it.safe })
        val junk = a.junkItems.flatMap { it.files.asIterable() }.map { a.index.names[it] }
        assertFalse("photo.jpg" in junk || "notes.txt" in junk || "running.crdownload" in junk)
        assertEquals((0 until a.junkItems.size).toList(), a.junkItems.map { it.id })
    }

    @Test fun emptyFoldersComeWithTheirSubfoldersDeepestFirst() {
        File(root, "Stuff/empty/a/b").mkdirs()
        File(root, "Movies").mkdirs() // top level stays
        File(root, "Android/media/com.here.app/cache2").mkdirs()
        file("Stuff/used/deep/file.txt")
        val a = analyse(walk(), installed = setOf("com.here.app"))
        val item = a.junk.single { it.type == JunkType.Folders }.items.single()
        assertEquals("empty", item.title)
        assertEquals(listOf("b", "a", "empty"), item.folders.map { a.index.folders[it].substringAfterLast('/') })
    }

    @Test fun shelves() {
        file("Download/old.pdf")
        file("Download/new.pdf", time = now)
        file("Pictures/Screenshots/s.png")
        file("WhatsApp/Media/v.mp4")
        val a = analyse(walk())
        fun names(shelf: Shelf) = a.shelf(shelf).map { a.index.names[it] }
        assertEquals(listOf("old.pdf"), names(Shelf.Downloads))
        assertEquals(listOf("s.png"), names(Shelf.Screenshots))
        assertEquals(listOf("v.mp4"), names(Shelf.Chats))
        assertEquals(4, names(Shelf.All).size)
        val gone = BitSet().apply { set(a.index.find("old.pdf")) }
        assertEquals(0, analyse(a.index, gone).shelf(Shelf.Downloads).size)
    }

    @Test fun duplicatesAreExact() {
        val same = content(50_000, 1)
        file("a/one.bin", same, old)
        file("b/two.bin", same, old - 100_000)
        // Same size and same samples, but one byte differs in between.
        file("c/almost.bin", same.clone().also { it[10_000] = (it[10_000] + 1).toByte() })
        file("d/other.bin", content(50_000, 2))
        file("e/small1.bin", ByteArray(100)); file("e/small2.bin", ByteArray(100))
        val index = walk()
        val group = runBlocking { Duplicates.find(index, BitSet()) }.single()
        assertEquals(listOf("two.bin", "one.bin"), group.files.map { index.names[it] })
        assertEquals(50_000L, group.spare)
    }

    @Test fun similarPhotosNeedTimeAndLooks() {
        val size = Duplicates.SMALLEST.toInt()
        listOf("a" to 0L, "b" to 2_000L, "c" to 4_000L, "far" to 9_000_000L).forEach { (name, t) -> file("DCIM/$name.jpg", content(size, t.toInt()), old + t) }
        val scene = Look(0b1010_1010L, 100, 100, 100, false)
        val looks = mapOf("a" to scene, "b" to scene.copy(steps = 0b1010_1011L), "c" to scene.copy(steps = -1L), "far" to scene)
        val index = walk()
        val opened = java.util.Collections.synchronizedList(mutableListOf<String>())
        val groups = runBlocking {
            Similar.find(index, BitSet(), Memo()) { path -> File(path).nameWithoutExtension.also { opened += it }.let(looks::get) }
        }
        assertEquals(setOf("a", "b"), groups.single().files.map { index.names[it].substringBefore('.') }.toSet())
        assertFalse("far" in opened)
        assertFalse(Look.of(IntArray(72) { -1 }).resembles(Look.of(IntArray(72) { -1 }))) // plain pictures never match
    }

    @Test fun deletesOnlyWhatWasReviewed() {
        val a = file("x/a.txt"); val b = file("x/b.txt"); val c = file("x/c.txt")
        val index = walk()
        b.writeText("changed since the scan")
        val progress = Progress(2)
        val gone = runBlocking {
            Cleaner(index, mapOf(root.path to Bin(root.path))).remove(intArrayOf(index.find("a.txt"), index.find("b.txt")), false, now, progress)
        }
        assertEquals(listOf("a.txt"), gone.map { index.names[it] })
        assertFalse(a.exists()); assertTrue(b.exists()); assertTrue(c.exists())
        assertEquals(1, progress.failed.get()); assertEquals(2, progress.done.get()); assertEquals(10L, progress.bytes.get())
    }

    @Test fun neverRemovesAFolderWithSomethingInIt() {
        File(root, "Stuff/empty").mkdirs()
        val index = walk()
        val late = file("Stuff/empty/late.txt")
        val at = index.folders.indexOfFirst { it.endsWith("empty") }
        assertEquals(0, Cleaner(index, emptyMap()).removeFolders(intArrayOf(at), Progress(1)).size)
        assertTrue(late.exists())
    }

    @Test fun binGivesBackWhatItTook() {
        val names = listOf("one.txt", "tab\there.txt", "back\\slash.txt") + List(100) { "n$it.txt" }
        names.forEachIndexed { i, it -> file("docs/$it", "text $i".toByteArray()) }
        val index = walk()
        val bin = Bin(root.path)
        val all = IntArray(index.count) { it }
        val gone = runBlocking { Cleaner(index, mapOf(root.path to bin)).remove(all, true, now, Progress(all.size)) }
        assertEquals(names.size, gone.size)
        assertEquals(0, File(root, "docs").list()!!.size)
        val kept = bin.contents()
        assertEquals(names.toSet(), kept.map { it.name }.toSet())

        file("docs/one.txt", "newer".toByteArray()) // took the name in the meantime
        kept.forEach { bin.restore(it) }
        bin.tidy()
        assertEquals("newer", File(root, "docs/one.txt").readText())
        assertEquals("text 0", File(root, "docs/one (1).txt").readText())
        names.drop(1).forEachIndexed { i, it -> assertEquals("text ${i + 1}", File(root, "docs/$it").readText()) }
        assertFalse(File(root, Bin.FOLDER).exists())
    }

    @Test fun timelineAndHistory() {
        val end = Tally.endOf(now)
        val added = Tally(end).apply { add(end - 1, 5); add(end - Analysis.DAY - 1, 7); add(end - 400 * Analysis.DAY, 99) }
        val days = Timeline.of(added, Tally(end), Span.Days)
        assertEquals(listOf(7L, 5L), days.takeLast(2).map { it.added })
        assertEquals(12L, Timeline.of(added, Tally(end), Span.Weeks).last().added)
        val history = History(File(root, "history"))
        history.add(Cleanup(1, "Junk", 2, 3)); history.add(Cleanup(4, "Bin", 5, 6))
        assertEquals(listOf(Cleanup(4, "Bin", 5, 6), Cleanup(1, "Junk", 2, 3)), history.read())
    }

    @Test fun sizesAlwaysHaveAUnit() {
        assertEquals("0 KB", bytes(0)); assertEquals("1 KB", bytes(12)); assertEquals("1.5 MB", bytes(3L shl 19)); assertEquals("1.0 GB", bytes(1023L shl 20))
    }
}
