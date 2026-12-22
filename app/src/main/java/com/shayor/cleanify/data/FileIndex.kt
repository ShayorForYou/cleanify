package com.shayor.cleanify.data

import java.util.BitSet

enum class Kind(val label: String) {
    Image("Images"), Video("Videos"), Audio("Audio"), Document("Documents"), Archive("Archives"), Installer("Installers"),
    Other("Other"), Temporary("Temporary"), Log("Logs");

    companion object {
        val all = entries.toTypedArray()

        /** Finds the kind from a file name without allocating anything; this runs once for every file on the phone. */
        fun of(name: String): Kind {
            val dot = name.lastIndexOf('.')
            if (dot < 0 || dot == name.length - 1) return Other
            val at = keys.binarySearch(pack(name, dot + 1))
            return if (at >= 0) all[values[at].toInt()] else Other
        }

        /** Up to ten letters or digits at six bits each. Anything else cannot be a known extension and becomes -1. */
        private fun pack(text: String, from: Int): Long {
            if (text.length - from > 10) return -1
            var packed = 0L
            for (i in from until text.length) {
                val code = when (val c = text[i]) {
                    in 'a'..'z' -> c - 'a' + 1
                    in 'A'..'Z' -> c - 'A' + 1
                    in '0'..'9' -> c - '0' + 27
                    else -> return -1
                }
                packed = packed shl 6 or code.toLong()
            }
            return packed
        }

        private val extensions = mapOf(
            Image to "jpg jpeg png webp gif heic heif avif bmp dng raw cr2 nef arw svg tif tiff",
            Video to "mp4 mkv webm mov avi 3gp m4v ts flv wmv mpg mpeg",
            Audio to "mp3 m4a aac ogg opus wav flac amr mid midi wma aif aiff",
            Document to "pdf doc docx xls xlsx ppt pptx txt rtf odt ods odp csv epub mobi md html htm json xml vcf ics",
            Archive to "zip rar 7z tar gz bz2 xz tgz zst iso",
            Installer to "apk apks xapk apkm",
            Temporary to "tmp temp crdownload partial part download",
            Log to "log dmp trace",
        ).flatMap { (kind, list) -> list.split(' ').map { pack(it, 0) to kind.ordinal.toByte() } }.sortedBy { it.first }
        private val keys = LongArray(extensions.size) { extensions[it].first }
        private val values = ByteArray(extensions.size) { extensions[it].second }
    }
}

/** What a folder's place in the tree says about the files in it. Inherited downwards, so it is worked out once per folder. */
object Place {
    const val ANDROID = 1
    const val THUMBNAILS = 2
    const val DOWNLOADS = 4
    const val SCREENSHOTS = 8
    const val CHATS = 16
    const val CACHE = 32

    private val chats = listOf("whatsapp", "telegram", "viber", "com.facebook.orca", "messenger", "signal", "com.imo.", "snapchat", "wechat", "tencent.mm")

    fun of(parent: Int, depth: Int, name: String): Int {
        var place = parent
        if (depth == 1 && name == "Android") place = place or ANDROID
        if (depth == 1 && (name == "Download" || name == "Downloads")) place = place or DOWNLOADS
        if (name == ".thumbnails") place = place or THUMBNAILS
        if (name.equals("Screenshots", true)) place = place or SCREENSHOTS
        // Android/data/<package>/cache, which only older Android versions let us see.
        if (depth == 4 && parent and ANDROID != 0 && name == "cache") place = place or CACHE
        if (depth <= 3 && place and CHATS == 0 && chats.any { name.contains(it, true) }) place = place or CHATS
        return place
    }
}

/**
 * Every file in shared storage, kept as columns instead of objects. A phone with 300,000 files needs a few flat arrays and
 * their names, and going through all of them reads memory in order. A file is known by its position.
 */
class FileIndex(
    val roots: List<String>,
    val folders: Array<String>,
    /** Position of the folder a folder sits in, or -1 for a storage root. */
    val parents: IntArray,
    val depths: IntArray,
    val places: IntArray,
    /** Folders that could not be read completely, so they must never be called empty. */
    val unsure: BitSet,
    val names: Array<String>,
    val folderOf: IntArray,
    val sizes: LongArray,
    val times: LongArray,
    val kinds: ByteArray,
) {
    val count get() = names.size

    fun path(file: Int) = folders[folderOf[file]] + "/" + names[file]
    fun place(file: Int) = places[folderOf[file]]
    fun kind(file: Int) = Kind.all[kinds[file].toInt()]
    fun rootOf(path: String) = roots.find { path.startsWith("$it/") }

    /** The folder as people know it: without the root, and "Internal storage" for the root itself. */
    fun shortFolder(folder: Int): String {
        val path = folders[folder]
        val root = roots.find { path == it || path.startsWith("$it/") } ?: return path
        return path.removePrefix(root).removePrefix("/").ifEmpty { "Internal storage" }
    }
}

/** A growing list of ints without boxing. */
class IntList(capacity: Int = 16) {
    private var items = IntArray(capacity)
    var size = 0
        private set

    operator fun plusAssign(value: Int) {
        if (size == items.size) items = items.copyOf(size * 2)
        items[size++] = value
    }

    fun toArray(): IntArray = items.copyOf(size)
}

private const val POSITION_BITS = 23

/** Sorts by a number of up to 40 bits. Key and position share one long, so a primitive sort does all the work. */
inline fun IntArray.sortedByKey(descending: Boolean, key: (Int) -> Long): IntArray {
    val packed = LongArray(size) { pack(key(this[it]), it) }
    packed.sort()
    return IntArray(size) { this[unpack(packed[if (descending) size - 1 - it else it])] }
}

@PublishedApi internal fun pack(key: Long, position: Int) = key.coerceIn(0, (1L shl 40) - 1) shl POSITION_BITS or position.toLong()
@PublishedApi internal fun unpack(packed: Long) = (packed and ((1L shl POSITION_BITS) - 1)).toInt()
