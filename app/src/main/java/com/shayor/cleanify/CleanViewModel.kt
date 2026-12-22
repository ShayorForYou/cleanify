package com.shayor.cleanify

import android.app.Application
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shayor.cleanify.data.Access
import com.shayor.cleanify.data.Analysis
import com.shayor.cleanify.data.App
import com.shayor.cleanify.data.Bin
import com.shayor.cleanify.data.Binned
import com.shayor.cleanify.data.Cleaner
import com.shayor.cleanify.data.Cleanup
import com.shayor.cleanify.data.Disk
import com.shayor.cleanify.data.Duplicates
import com.shayor.cleanify.data.FileGroup
import com.shayor.cleanify.data.History
import com.shayor.cleanify.data.Installer
import com.shayor.cleanify.data.Look
import com.shayor.cleanify.data.Memo
import com.shayor.cleanify.data.Phone
import com.shayor.cleanify.data.Progress
import com.shayor.cleanify.data.Similar
import com.shayor.cleanify.data.Tally
import com.shayor.cleanify.data.Walker
import com.shayor.cleanify.ui.Navigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.BitSet

/** What is about to be removed, shown for confirmation. [files] and [folders] point into the current index. */
class Proposal(
    val title: String, val count: Int, val bytes: Long,
    val files: IntArray = IntArray(0), val folders: IntArray = IntArray(0),
    /** Files people made themselves can wait in the bin; caches are simply deleted. */
    val offerBin: Boolean = false,
    /** Also asks the system to clear the caches apps keep on shared storage. */
    val caches: Boolean = false,
    /** Set when emptying the bin itself. */
    val binned: List<Binned>? = null,
)

/** A cleanup on screen. The numbers are samples of [progress], taken a few times a second. */
class Cleaning(val toBin: Boolean, internal val progress: Progress) {
    var fraction by mutableFloatStateOf(0f)
    var bytes by mutableLongStateOf(0L)
    var failed by mutableIntStateOf(0)
    var finished by mutableStateOf(false)
}

/**
 * Each part of the state is its own observable, so a counter that ticks during a scan never touches the lists.
 */
class CleanViewModel(app: Application) : AndroidViewModel(app) {
    private val phone = Phone(app)
    private val log = History(File(app.filesDir, "history"))
    private val settings = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val navigator = Navigator()

    var access by mutableStateOf(phone.access())
        private set
    var disk by mutableStateOf(Disk())
        private set
    var scanning by mutableStateOf(false)
        private set
    var filesRead by mutableIntStateOf(0)
        private set
    var analysis by mutableStateOf<Analysis?>(null)
        private set
    /** Null while the search is still going on. */
    var duplicates by mutableStateOf<List<FileGroup>?>(null)
        private set
    var similar by mutableStateOf<List<FileGroup>?>(null)
        private set
    var apps by mutableStateOf<List<App>?>(null)
        private set
    var bin by mutableStateOf<List<Binned>>(emptyList())
        private set
    var history by mutableStateOf<List<Cleanup>>(emptyList())
        private set
    var freed by mutableStateOf(Tally(Tally.endOf(System.currentTimeMillis())))
        private set
    var proposal by mutableStateOf<Proposal?>(null)
        private set
    var cleaning by mutableStateOf<Cleaning?>(null)
        private set
    var useBin by mutableStateOf(settings.getBoolean(USE_BIN, true))
        private set

    /** What Android's own dialog would clear. Caches in private storage are out of reach for every app. */
    val cacheBytes get() = apps?.sumOf { it.sharedCache } ?: 0L

    private var scanJob: Job? = null
    private var groupJob: Job? = null
    private var appJob: Job? = null
    private var scannedAt = 0L
    private var bins = emptyMap<String, Bin>()
    private var gone = BitSet()
    private var goneFolders = BitSet()
    private var installers = emptyMap<Int, Installer>()
    private val memory = Duplicates.Memory()
    private val looks = Memo<Look>()

    /** Called whenever the app comes to the front. */
    fun refresh() {
        val before = access
        access = phone.access()
        if (cleaning != null) return
        val stale = SystemClock.elapsedRealtime() - scannedAt > 15 * 60_000L
        if (access.files && !scanning && (analysis == null || !before.files || stale)) scan()
        else if (access.usage != before.usage || apps == null) loadApps()
    }

    fun rescan() {
        if (!scanning && access.files && cleaning == null) scan()
    }

    private fun scan() {
        groupJob?.cancel()
        scanning = true
        filesRead = 0
        loadApps()
        scanJob = viewModelScope.launch {
            try {
                val roots = withContext(Dispatchers.IO) { phone.roots() }
                bins = roots.associateWith(::Bin)
                launch { disk = withContext(Dispatchers.IO) { phone.disk() } }
                launch { readBin(expire = true) }
                val walker = Walker(roots)
                val counter = launch {
                    while (true) {
                        delay(80)
                        filesRead = walker.files
                    }
                }
                val index = walker.walk()
                counter.cancel()
                filesRead = index.count
                val found = withContext(Dispatchers.IO) { phone.installers(index) }
                val none = BitSet()
                val fresh = withContext(Dispatchers.Default) {
                    Analysis.of(index, none, none, System.currentTimeMillis(), found, phone::isInstalled)
                }
                installers = found
                gone = none
                goneFolders = BitSet()
                duplicates = null
                similar = null
                analysis = fresh
                scannedAt = SystemClock.elapsedRealtime()
                findGroups(fresh)
            } finally {
                scanning = false
            }
        }
    }

    /** Runs after the scan, in the background. Everything else can be used in the meantime. */
    private fun findGroups(analysis: Analysis) {
        groupJob = viewModelScope.launch {
            val same = async(Dispatchers.Default) { Duplicates.find(analysis.index, analysis.gone, memory) }
            val alike = async(Dispatchers.Default) { Similar.find(analysis.index, analysis.gone, looks) { phone.look(it) } }
            // Files may have been removed while we were looking.
            duplicates = same.await().left()
            similar = alike.await().left()
        }
    }

    private fun List<FileGroup>.left(): List<FileGroup> {
        val index = analysis?.index ?: return this
        val gone = gone
        return mapNotNull { group ->
            val files = group.files.filter { !gone[it] }
            when {
                files.size == group.files.size -> group
                files.size > 1 -> FileGroup(files.toIntArray(), index)
                else -> null
            }
        }.sortedByDescending { it.spare }
    }

    fun loadApps() {
        appJob?.cancel()
        appJob = viewModelScope.launch {
            apps = withContext(Dispatchers.IO) { phone.apps(access.usage) }
            disk = withContext(Dispatchers.IO) { phone.disk() }
        }
    }

    fun isInstalled(pkg: String) = phone.isInstalled(pkg)

    fun propose(proposal: Proposal) {
        this.proposal = proposal
    }

    fun dismiss() {
        proposal = null
    }

    fun chooseBin(on: Boolean) {
        useBin = on
        settings.edit { putBoolean(USE_BIN, on) }
    }

    /** [cachesCleared] is true when the system has just cleared the apps' caches. */
    fun confirm(cachesCleared: Boolean) {
        val plan = proposal ?: return
        if (cleaning != null) return
        val toBin = plan.offerBin && useBin
        val total = plan.binned?.size ?: (plan.files.size + plan.folders.size)
        proposal = null
        if (total == 0 && !cachesCleared) return
        val job = Cleaning(toBin, Progress(total))
        cleaning = job
        viewModelScope.launch {
            val sampler = launch {
                while (true) {
                    job.sample()
                    delay(60)
                }
            }
            val began = SystemClock.elapsedRealtime()
            val now = System.currentTimeMillis()
            if (plan.binned != null) emptyBin(plan.binned, job.progress) else removeFiles(plan, toBin, now, job.progress)
            if (cachesCleared) {
                val before = cacheBytes
                val fresh = withContext(Dispatchers.IO) { phone.apps(access.usage) }
                apps = fresh
                job.progress.bytes.addAndGet((before - cacheBytes).coerceAtLeast(0))
            }
            disk = withContext(Dispatchers.IO) { phone.disk() }
            val bytes = job.progress.bytes.get()
            val files = total - job.progress.failed.get()
            if (files > 0 || bytes > 0) {
                val what = if (toBin) "Moved to the bin" else plan.title
                withContext(Dispatchers.IO) { log.add(Cleanup(now, what, files, if (toBin) 0 else bytes)) }
                readHistory()
            }
            readBin()
            delay((MOMENT - (SystemClock.elapsedRealtime() - began)).coerceAtLeast(0)) // long enough to see what happened
            sampler.cancel()
            job.sample()
            job.finished = true
        }
    }

    private fun Cleaning.sample() {
        fraction = progress.fraction
        bytes = progress.bytes.get()
        failed = progress.failed.get()
    }

    private suspend fun removeFiles(plan: Proposal, toBin: Boolean, now: Long, progress: Progress) {
        val current = analysis ?: return
        val index = current.index
        val cleaner = Cleaner(index, bins)
        val files = cleaner.remove(plan.files, toBin, now, progress)
        val folders = withContext(Dispatchers.IO) { cleaner.removeFolders(plan.folders, progress) }
        if (Build.VERSION.SDK_INT < 30 && files.isNotEmpty()) {
            // Newer versions notice by themselves.
            MediaScannerConnection.scanFile(getApplication(), Array(files.size) { index.path(files[it]) }, null, null)
        }
        // Copies, because a background search may be reading the old ones.
        gone = (gone.clone() as BitSet).apply { files.forEach(::set) }
        goneFolders = (goneFolders.clone() as BitSet).apply { folders.forEach(::set) }
        analysis = withContext(Dispatchers.Default) {
            Analysis.of(index, gone, goneFolders, now, installers, phone::isInstalled)
        }
        duplicates = duplicates?.left()
        similar = similar?.left()
    }

    fun closeCleaning() {
        if (cleaning?.finished == true) cleaning = null
    }

    private suspend fun readBin(expire: Boolean = false) {
        bin = withContext(Dispatchers.IO) {
            val limit = System.currentTimeMillis() - Bin.KEEP_DAYS * Analysis.DAY
            bins.values.flatMap { bin ->
                val all = bin.contents()
                val old = if (expire) all.filter { it.at < limit } else emptyList()
                if (old.isNotEmpty()) {
                    val removed = old.filter { it.file.delete() }
                    bin.tidy()
                    if (removed.isNotEmpty()) log.add(Cleanup(System.currentTimeMillis(), "Bin, after ${Bin.KEEP_DAYS} days", removed.size, removed.sumOf { it.size }))
                }
                if (old.isEmpty()) all else bin.contents()
            }.sortedByDescending { it.at }
        }
        if (expire) readHistory()
    }

    private suspend fun emptyBin(items: List<Binned>, progress: Progress) = withContext(Dispatchers.IO) {
        items.forEach {
            if (it.file.delete() || !it.file.exists()) progress.bytes.addAndGet(it.size) else progress.failed.incrementAndGet()
            progress.done.incrementAndGet()
        }
        bins.values.forEach(Bin::tidy)
    }

    /** Puts files back and scans again, so they show up in the lists. [done] receives how many came back. */
    fun restore(items: List<Binned>, done: (Int) -> Unit) {
        viewModelScope.launch {
            val back = withContext(Dispatchers.IO) {
                items.mapNotNull { item -> bins.entries.find { item.file.path.startsWith("${it.key}/") }?.value?.restore(item) }
                    .also { bins.values.forEach(Bin::tidy) }
            }
            if (Build.VERSION.SDK_INT < 30 && back.isNotEmpty()) MediaScannerConnection.scanFile(getApplication(), back.toTypedArray(), null, null)
            readBin()
            done(back.size)
            scanJob?.join()
            rescan()
        }
    }

    private suspend fun readHistory() {
        val (entries, tally) = withContext(Dispatchers.IO) {
            val entries = log.read()
            entries to Tally(Tally.endOf(System.currentTimeMillis())).apply { entries.forEach { add(it.at, it.bytes) } }
        }
        history = entries
        freed = tally
    }

    private companion object {
        const val USE_BIN = "bin"
        const val MOMENT = 1700L
    }
}
