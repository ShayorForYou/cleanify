package com.shayor.cleanify.data

import java.util.BitSet

/** A collection of files worth looking through. */
enum class Shelf(val title: String, val note: String, val media: Boolean = false) {
    All("All files", "Everything in shared storage"),
    Large("Large files", "Over 25 MB each"),
    Screenshots("Screenshots", "Often needed only once", true),
    Downloads("Old downloads", "Untouched for 30 days"),
    Chats("Chat media", "Sent and received in chats", true),
    Images("Images", "Photos and pictures", true),
    Videos("Videos", "Recordings and films", true),
    Audio("Audio", "Music and voice notes"),
    Documents("Documents", "PDFs, texts and tables"),
    Archives("Archives", "Zip files and installers"),
}

enum class JunkType(val title: String, val note: String) {
    Temporary("Temporary files", "Unfinished downloads"),
    Thumbnails("Thumbnail cache", "Rebuilt when needed"),
    AppCache("App files", "Cached outside the app"),
    Folders("Empty folders", "Nothing inside at all"),
    Logs("Log files", "Notes apps keep"),
    Installers("App installers", "APK files"),
    Leftovers("App leftovers", "From removed apps"),
}

/** One line in the review. [id] is its position among all junk; [files] and [folders] point into the index. */
class JunkItem(
    val id: Int, val type: JunkType, val title: String, val note: String, val size: Long,
    val files: IntArray, val folders: IntArray, val safe: Boolean,
)

class JunkGroup(val type: JunkType, val items: List<JunkItem>) {
    val size = items.sumOf { it.size }
}

class Installer(val pkg: String, val label: String, val version: String, val code: Long, val installedCode: Long?)

/** Everything the app shows about files, worked out in one pass. [gone] marks files removed since the index was made. */
class Analysis(
    val index: FileIndex, val gone: BitSet,
    val kindBytes: LongArray, val kindCounts: IntArray,
    private val shelves: Array<IntArray>, private val shelfBytes: LongArray,
    val junk: List<JunkGroup>, val added: Tally,
) {
    val junkItems: List<JunkItem> = junk.flatMap { it.items }
    val safeBytes = junkItems.sumOf { if (it.safe) it.size else 0 }
    val files = kindCounts.sum()
    val bytes = kindBytes.sum()

    /** Largest first. */
    fun shelf(shelf: Shelf) = shelves[shelf.ordinal]
    fun bytesOf(shelf: Shelf) = shelfBytes[shelf.ordinal]

    companion object {
        const val LARGE = 25L shl 20
        const val DAY = 86_400_000L

        fun of(
            index: FileIndex, gone: BitSet, goneFolders: BitSet, now: Long,
            installers: Map<Int, Installer>, isInstalled: (String) -> Boolean,
        ): Analysis {
            val kindBytes = LongArray(Kind.all.size)
            val kindCounts = IntArray(Kind.all.size)
            val shelves = Array(Shelf.entries.size) { IntList() }
            val shelfBytes = LongArray(Shelf.entries.size)
            val junk = Array(JunkType.entries.size) { IntList() }
            val added = Tally(Tally.endOf(now))
            val monthAgo = now - 30 * DAY
            val dayAgo = now - DAY
            val leftovers = leftoverFolders(index, isInstalled)

            for (i in 0 until index.count) {
                if (gone[i]) continue
                val size = index.sizes[i]
                val time = index.times[i]
                val place = index.place(i)
                val kind = index.kind(i)
                fun put(shelf: Shelf) {
                    shelves[shelf.ordinal] += i
                    shelfBytes[shelf.ordinal] += size
                }
                kindBytes[kind.ordinal] += size
                kindCounts[kind.ordinal]++
                put(Shelf.All)
                added.add(time, size)
                val junkType = when {
                    leftovers[index.folderOf[i]] >= 0 -> JunkType.Leftovers
                    // The system keeps small dot files here to tell its folders apart, and would write them again at once.
                    place and Place.THUMBNAILS != 0 -> if (index.names[i].startsWith('.')) null else JunkType.Thumbnails
                    place and Place.CACHE != 0 -> JunkType.AppCache
                    // A file touched today may still be downloading.
                    kind == Kind.Temporary && time < dayAgo -> JunkType.Temporary
                    kind == Kind.Log -> JunkType.Logs
                    kind == Kind.Installer -> JunkType.Installers
                    else -> null
                }
                if (junkType != null) junk[junkType.ordinal] += i
                if (place and (Place.THUMBNAILS or Place.CACHE) != 0) continue
                if (size >= LARGE) put(Shelf.Large)
                if (place and Place.SCREENSHOTS != 0 || kind == Kind.Image && index.names[i].startsWith("Screenshot")) put(Shelf.Screenshots)
                if (place and Place.DOWNLOADS != 0 && time < monthAgo) put(Shelf.Downloads)
                if (place and Place.CHATS != 0 && kind <= Kind.Document) put(Shelf.Chats)
                when (kind) {
                    Kind.Image -> put(Shelf.Images)
                    Kind.Video -> put(Shelf.Videos)
                    Kind.Audio -> put(Shelf.Audio)
                    Kind.Document -> put(Shelf.Documents)
                    Kind.Archive, Kind.Installer -> put(Shelf.Archives)
                    else -> {}
                }
            }
            return Analysis(
                index, gone, kindBytes, kindCounts,
                Array(shelves.size) { s -> shelves[s].toArray().sortedByKey(descending = true) { index.sizes[it] } }, shelfBytes,
                review(index, gone, goneFolders, junk.map { it.toArray() }, leftovers, installers), added,
            )
        }

        /** For every folder the position of the abandoned app folder it belongs to, or -1. */
        private fun leftoverFolders(index: FileIndex, isInstalled: (String) -> Boolean): IntArray {
            val owner = IntArray(index.folders.size) { -1 }
            for (i in owner.indices) {
                // Android/media/<package>: three levels down.
                var at = i
                while (at >= 0 && index.depths[at] > 3) at = index.parents[at]
                if (at < 0 || index.depths[at] != 3 || index.places[at] and Place.ANDROID == 0) continue
                owner[i] = at
            }
            val verdicts = HashMap<Int, Boolean>()
            for (i in owner.indices) {
                val at = owner[i]
                if (at < 0) continue
                val left = verdicts.getOrPut(at) {
                    val pkg = index.folders[at].substringAfterLast('/')
                    // Anything that isn't shaped like a package name is not an app's folder.
                    '.' in pkg && !pkg.startsWith('.') && !isInstalled(pkg)
                }
                if (!left) owner[i] = -1
            }
            return owner
        }

        private fun review(
            index: FileIndex, gone: BitSet, goneFolders: BitSet, found: List<IntArray>, leftovers: IntArray, installers: Map<Int, Installer>,
        ): List<JunkGroup> {
            var next = 0
            val none = IntArray(0)
            fun sum(files: IntArray) = files.sumOf { index.sizes[it] }
            fun single(type: JunkType, i: Int, title: String = index.names[i], note: String = index.shortFolder(index.folderOf[i]), safe: Boolean) =
                JunkItem(next++, type, title, note, index.sizes[i], intArrayOf(i), none, safe)

            /** One line for all files that share an owner folder. */
            fun together(type: JunkType, files: IntArray, safe: Boolean, title: (Int) -> String, owner: (Int) -> Int) =
                files.groupBy(owner).map { (folder, list) ->
                    val ids = list.toIntArray()
                    JunkItem(next++, type, title(folder), "${ids.size} ${if (ids.size == 1) "file" else "files"}", sum(ids), ids, none, safe)
                }.sortedByDescending { it.size }

            return JunkType.entries.mapNotNull { type ->
                val files = found[type.ordinal]
                val bySize = files.sortedByKey(descending = true) { index.sizes[it] }
                val items = when (type) {
                    JunkType.Temporary -> bySize.map { single(type, it, safe = true) }
                    JunkType.Logs -> bySize.map { single(type, it, safe = false) }
                    JunkType.Thumbnails -> together(type, files, true, { index.shortFolder(it) }) { up(index, it) { f -> index.folders[f].endsWith("/.thumbnails") } }
                    JunkType.AppCache -> together(type, files, true, { index.folders[index.parents[it]].substringAfterLast('/') }) { up(index, it) { f -> index.depths[f] == 4 } }
                    JunkType.Installers -> bySize.map { i ->
                        val info = installers[i]
                        val installed = info?.installedCode
                        single(
                            type, i, info?.label ?: index.names[i],
                            when {
                                info == null -> index.shortFolder(index.folderOf[i])
                                installed == null -> "${info.version}  ·  Not installed"
                                installed >= info.code -> "${info.version}  ·  Already installed"
                                else -> "${info.version}  ·  Newer than installed"
                            },
                            safe = false,
                        )
                    }
                    JunkType.Leftovers -> {
                        val folders = leftovers.indices.filter { leftovers[it] >= 0 && !goneFolders[it] }.groupBy { leftovers[it] }
                        val inside = files.groupBy { leftovers[index.folderOf[it]] }
                        folders.map { (owner, list) ->
                            val ids = inside[owner].orEmpty().toIntArray()
                            JunkItem(
                                next++, type, index.folders[owner].substringAfterLast('/'), "${ids.size} ${if (ids.size == 1) "file" else "files"}",
                                sum(ids), ids, deepestFirst(index, list), safe = false,
                            )
                        }.sortedByDescending { it.size }
                    }
                    JunkType.Folders -> emptyFolders(index, gone, goneFolders).map { (top, all) ->
                        JunkItem(next++, type, index.folders[top].substringAfterLast('/'), index.shortFolder(index.parents[top]), 0, none, all, safe = true)
                    }
                }
                if (items.isEmpty()) null else JunkGroup(type, items)
            }
        }

        private inline fun up(index: FileIndex, file: Int, found: (Int) -> Boolean): Int {
            var at = index.folderOf[file]
            while (index.parents[at] >= 0 && !found(at)) at = index.parents[at]
            return at
        }

        private fun deepestFirst(index: FileIndex, folders: List<Int>) = folders.sortedByDescending { index.depths[it] }.toIntArray()

        /** Folders with no file anywhere below, each with its subfolders. Top-level folders and app folders are left alone. */
        internal fun emptyFolders(index: FileIndex, gone: BitSet, goneFolders: BitSet): List<Pair<Int, IntArray>> {
            val used = BitSet(index.folders.size)
            fun use(folder: Int) {
                var at = folder
                while (at >= 0 && !used[at]) {
                    used.set(at)
                    at = index.parents[at]
                }
            }
            for (i in 0 until index.count) if (!gone[i]) use(index.folderOf[i])
            var i = index.unsure.nextSetBit(0)
            while (i >= 0) {
                use(i)
                i = index.unsure.nextSetBit(i + 1)
            }
            fun empty(f: Int) = !used[f] && !goneFolders[f] && index.depths[f] > 1 && index.places[f] and (Place.ANDROID or Place.THUMBNAILS) == 0
            val groups = LinkedHashMap<Int, MutableList<Int>>()
            for (f in index.folders.indices) if (empty(f)) {
                var top = f
                while (empty(index.parents[top])) top = index.parents[top]
                groups.getOrPut(top) { mutableListOf() } += f
            }
            return groups.map { (top, all) -> top to deepestFirst(index, all) }.sortedBy { index.folders[it.first] }
        }
    }
}
