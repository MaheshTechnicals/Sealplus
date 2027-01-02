package com.junkfood.seal.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.Task.Companion.PROGRESS_INDETERMINATE
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.Paused
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.Task.PauseReason
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.Task.RestartableAction.FetchInfo
import com.junkfood.seal.download.Task.TypeInfo
import com.junkfood.seal.ui.page.browser.findFileBehind
import com.junkfood.seal.util.COOKIES
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileKind
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.LocalNetwork
import com.junkfood.seal.util.MAX_CONCURRENT_DOWNLOADS
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.SUBTITLE_ERROR
import com.junkfood.seal.util.SiteAccess
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.YtDlpProcess
import com.junkfood.seal.util.fileNameIn
import com.junkfood.seal.util.subtitlesToDownload
import com.junkfood.seal.util.songOf
import com.junkfood.seal.util.withSong
import com.yausername.youtubedl_android.YoutubeDL
import java.util.concurrent.ConcurrentHashMap
import kotlin.collections.set
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent

private const val TAG = "DownloaderV2"

interface DownloaderV2 {
    fun getTaskStateMap(): SnapshotStateMap<Task, Task.State>

    fun cancel(task: Task): Boolean

    fun cancel(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { cancel(it) } ?: false
    }

    fun pause(task: Task): Boolean

    fun pause(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { pause(it) } ?: false
    }

    fun resume(task: Task): Boolean

    fun resume(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { resume(it) } ?: false
    }

    fun restart(task: Task)

    fun restart(taskId: String) {
        getTaskStateMap().keys.find { it.id == taskId }?.let(::restart)
    }

    /** Starts the downloads again that failed because the site of [url] wants an account. */
    fun retryAfterSignIn(url: String) {
        getTaskStateMap()
            .filter { (task, state) -> state.downloadState.needsSignIn(task.url) && SiteAccess.hasSameAccount(task.url, url) }
            .keys
            .forEach { restart(it) }
    }

    /** Enqueue a [Task] with an empty [Task.State] */
    fun enqueue(task: Task)

    fun enqueue(task: Task, state: Task.State)

    /** Adds many tasks at once. One by one would check the network and the service each time. */
    fun enqueueAll(tasks: List<TaskFactory.TaskWithState>) = tasks.forEach(::enqueue)

    /** Several links at once are a batch. */
    fun enqueueUrls(urls: List<String>, preferences: DownloadUtil.DownloadPreferences) {
        val group = DownloadGroup.create(DownloadGroup.Kind.Batch).takeIf { urls.size > 1 }
        enqueueAll(
            urls.map { url ->
                TaskFactory.TaskWithState(
                    task = Task(url = url, preferences = preferences, group = group),
                    state = Task.State(Idle, null, Task.ViewState(url = url, title = url)),
                )
            }
        )
    }

    /** Also those that are still waiting. Otherwise the next one would start for each paused one. */
    fun pauseAll(tasks: List<Task>) = tasks.forEach(::pause)

    fun enqueue(taskWithState: TaskFactory.TaskWithState) {
        val (task, state) = taskWithState
        enqueue(task, state)
    }

    /**
     * Goes on with [task], a file whose link may not work any more, with a new link. What is loaded so
     * far stays.
     */
    fun continueWith(task: Task, url: String, preferences: DownloadUtil.DownloadPreferences)

    /** Stops [task] if it is active, removes it and deletes its partial files. */
    fun remove(task: Task): Boolean

    /** Call this after the settings for the network type or parallel downloads have changed. */
    fun applySettings() {}

    fun cleanup() {}
}

internal fun DownloadState.needsProxy(url: String): Boolean =
    this is DownloadState.Error && SiteAccess.needOf(throwable.message, url)?.isAboutProxy == true

internal fun DownloadState.needsSignIn(url: String): Boolean =
    this is DownloadState.Error && SiteAccess.needOf(throwable.message, url)?.isAboutSignIn == true

/**
 * The queue state that restarts a task at [action].
 *
 * Only a normal download whose info is known can go straight to the download step. Custom commands
 * never have info, and any other task without it has to fetch it again.
 */
internal fun queuedState(
    type: TypeInfo,
    hasInfo: Boolean,
    action: Task.RestartableAction,
): DownloadState =
    if (action == Download && hasInfo && type !is TypeInfo.CustomCommand) ReadyWithInfo else Idle

/** yt-dlp has found no media behind a link, but a document, a picture or something that it does not know. */
internal val VideoInfo.isPlainFile: Boolean
    get() =
        ext == DownloadUtil.UNKNOWN_FILE ||
            extractorKey == "Generic" && ext.isNotEmpty() && FileKind.of(".$ext").let { it != FileKind.Video && it != FileKind.Audio }

/** Nothing is read before these start: the app knows all that it needs. */
internal val TypeInfo.needsNoInfo: Boolean
    get() = this is TypeInfo.CustomCommand || this is TypeInfo.File

private val transientErrors =
    listOf(
        "Unable to connect", "Connection reset", "Connection aborted", "Connection refused",
        "Connection broken", "Broken pipe", "timed out", "HTTP Error 5", "Network is unreachable",
        "nodename nor servname", "No address associated with hostname", "Failed to resolve",
        "Temporary failure in name resolution", "Failed to establish", "RemoteDisconnected",
        "IncompleteRead", "EOF occurred", "SSLError", "TLS connect error", "curl: (",
    )

/** Only keeps the subtitles that a download with these [preferences] takes. */
internal fun VideoInfo.withoutLists(preferences: DownloadUtil.DownloadPreferences): VideoInfo {
    val wanted =
        if (preferences.subtitlesOnly)
            subtitlesToDownload(
                preferences.subtitleLanguage,
                preferences.autoSubtitle,
                preferences.autoTranslatedSubtitles,
            )
        else emptySet()
    return copy(
        formats = null,
        subtitles = subtitles.filterKeys { it in wanted },
        automaticCaptions = automaticCaptions.filterKeys { it in wanted },
        comments = null,
        chapters = null,
    )
}

/**
 * The most downloads at once. Each one is a process of its own that needs 100 MB or more, and
 * Android ends an app that takes too much.
 */
const val MAX_DOWNLOADS = 8

/** True for errors that often go away by themselves, so the task is worth another try. */
internal fun isTransientError(message: String?): Boolean {
    // The app has already tried others. This one has to be repaired or replaced.
    if (message == null || CountryAccess.isProxyError(message)) return false
    // TikTok's bot check refuses some page requests at random. The next one usually works.
    val isTikTokCheck =
        message.contains("[TikTok]") &&
            message.contains("Unable to download webpage: HTTP Error 403")
    // YouTube limits how many subtitles it sends in a short time. Those that are there stay there.
    val isSubtitleLimit = message.contains(SUBTITLE_ERROR)
    return isTikTokCheck || isSubtitleLimit || transientErrors.any { message.contains(it, ignoreCase = true) }
}

/**
 * True when the site gave a link but then refused to send the file. YouTube does that at random. A
 * new run of yt-dlp gets a new link, which often works.
 */
internal fun isDownloadRefused(message: String?): Boolean =
    message != null &&
        (message.contains("unable to download video data: HTTP Error 403") ||
            // aria2c only tells yt-dlp that the answer was not the file.
            message.contains("aria2c exited with code 22") ||
            // ffmpeg downloads the clips.
            message.contains("Server returned 403 Forbidden"))

/**
 * TODO:
 *     - Notification
 *     - Custom commands
 *     - States for ViewModels
 */
@OptIn(FlowPreview::class)
class DownloaderV2Impl(private val appContext: Context) : DownloaderV2, KoinComponent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val taskStateMap = mutableStateMapOf<Task, Task.State>()
    private val resumedProgressMap = java.util.concurrent.ConcurrentHashMap<String, Float>()
    // Tracks how many auto-retries have been attempted for each task (keyed by task ID).
    // Cleared on success or after MAX_AUTO_RETRIES exhausted.
    private val retryCountMap = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** Tasks whose last download was refused. Their next run asks YouTube in another way. */
    private val refusedTasks: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    private val serviceLock = Any()
    private val stateLock = Any()

    /**
     * Every run of yt-dlp keeps its thread until it ends. The Default dispatcher only has one
     * thread per CPU core: a few downloads used them all up, and with them the thread that starts
     * the next task of the queue.
     */
    private val ytDlpDispatcher = Dispatchers.IO.limitedParallelism(64)
    /** True once the queue of the last run is loaded. */
    @Volatile private var isRestored = false
    private val waitingForNetwork = java.util.concurrent.ConcurrentHashMap<String, Task.RestartableAction>()
    @Volatile private var networkPauseJob: Job? = null
    @Volatile private var networkDegradedAtMs: Long = 0L

    // Held only while at least one task is Running/FetchingInfo. Without this, Doze mode can
    // suspend the CPU mid-download even while the foreground service notification is showing —
    // the yt-dlp process gets frozen (not killed) and the download stalls or eventually errors
    // out. Reopening the app wakes the CPU again, which is why "resume" appears to fix it: the
    // real fix is holding the CPU awake for the download's duration in the first place.
    private val wakeLock: PowerManager.WakeLock by lazy {
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SealPlus::DownloadWakeLock")
            .apply { setReferenceCounted(false) }
    }

    /**
     * With the screen off, Android slows down the Wi-Fi to save power. This prevents it up to Android
     * 13. Later versions give this lock another meaning, and only to apps on the screen: quick answers
     * for games, at the expense of the speed.
     */
    private val wifiLock: WifiManager.WifiLock? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return@lazy null
        val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        wifiManager.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "SealPlus::DownloadWifiLock")
            .apply { setReferenceCounted(false) }
    }

    @Volatile private var awakeSince = 0L

    /** A download that still makes progress after two hours needs the wake lock as well. */
    private fun keepAwake() {
        if (SystemClock.elapsedRealtime() - awakeSince > 60 * 60 * 1000L) acquireDownloadWakeLock()
    }

    private fun acquireDownloadWakeLock() {
        awakeSince = SystemClock.elapsedRealtime()
        // Safety timeout (2h) in case a task gets stuck in Running without transitioning out —
        // prevents an indefinitely-held wake lock from draining the battery. Each call starts the
        // time again.
        runCatching { wakeLock.acquire(2 * 60 * 60 * 1000L) }
        runCatching { wifiLock?.run { if (!isHeld) acquire() } }
    }

    private fun releaseDownloadWakeLock() {
        runCatching {
            if (wakeLock.isHeld) wakeLock.release()
        }
        runCatching { wifiLock?.run { if (isHeld) release() } }
    }

    companion object {
        private const val MAX_AUTO_RETRIES = 3
        /** One run with another YouTube client and one more as usual. */
        private const val MAX_REFUSED_RETRIES = 2
        private const val RETRY_DELAY_MS = 5_000L

        // yt-dlp emits a progress line on essentially every stdout flush, which on a fast
        // connection can fire many times per second, with no throttling from this app or the
        // underlying youtubedl-android callback. Writing Compose state (which the Home screen's
        // active-download list observes) and posting a notification (a Binder IPC into
        // system_server) on every single tick can flood the main thread with recomposition/
        // layout/draw work and IPC churn. On some heavily-customized OEM ROMs this is enough to
        // starve touch-input dispatch, making the navigation drawer appear unclickable for as
        // long as a download keeps ticking (see: menu items unresponsive while downloading).
        // Capping both to a bounded cadence keeps the UI/notification smooth while freeing up
        // the main thread to service input in between updates.
        private const val PROGRESS_UI_UPDATE_THROTTLE_MS = 200L
        private const val BACKUP_INTERVAL_MS = 2_000L
        private const val PROGRESS_NOTIFICATION_THROTTLE_MS = 1_000L
    }
    private val snapshotFlow = snapshotFlow { taskStateMap.toMap() }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) =
            onNetwork(App.connectivityManager.getNetworkCapabilities(network))

        override fun onLost(network: Network) = markNetworkDegraded()

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
        ) = onNetwork(networkCapabilities)
    }

    /** Continues, delays or pauses the downloads for the network that the phone uses now. */
    private fun onNetwork(capabilities: NetworkCapabilities?) {
        val hasInternet =
            capabilities != null &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        when {
            !hasInternet -> markNetworkDegraded()
            PreferenceUtil.isNetworkTypeAllowed(capabilities) -> {
                clearNetworkDegraded()
                waitingForNetwork.clear()
                resumeNetworkPausedTasks()
                doYourWork()
            }
            // For example mobile data after the Wi-Fi was lost, with "WiFi only". yt-dlp would
            // just go on over the new network, so this does not wait for the pause delay.
            else -> {
                clearNetworkDegraded()
                pauseRunningTasksForNetwork()
            }
        }
    }

    override fun applySettings() =
        onNetwork(App.connectivityManager.run { getNetworkCapabilities(activeNetwork) })

    init {
        // Re-trigger doYourWork() when suitable network becomes available
        // (e.g. WiFi reconnects after the restriction blocked queued tasks).
        App.connectivityManager.registerDefaultNetworkCallback(networkCallback)

        scope.launch(Dispatchers.Default) {
            // Only trigger doYourWork() when a state TYPE changes (not on every progress tick).
            // Progress updates change Running.progress/progressText every ~200ms — filtering those
            // out prevents hundreds of redundant doYourWork() calls per second.
            snapshotFlow
                .map { map ->
                    map.mapValues { (_, state) ->
                        state.downloadState::class to state.downloadState.isWaitingForSubtitles
                    }
                }
                .distinctUntilChanged()
                .collect {
                    doYourWork()
                    updateForegroundService()
                }
        }

        // The switch for proxies counts for what is in the queue as well.
        scope.launch {
            ProxySwitch.activeFlow
                .map { it?.id }
                .distinctUntilChanged()
                .drop(1)
                .collect { if (it == null) goOnWithoutProxy() else retryWithProxy() }
        }

        // Finished tasks leave the queue once history shows them. Without this, an item deleted
        // from history would come back on Home as a finished task.
        scope.launch {
            combine(
                    snapshotFlow {
                        taskStateMap.toMap().mapNotNull { (task, state) ->
                            (state.downloadState as? Completed)?.filePath?.let { task to it }
                        }
                    },
                    DatabaseUtil.getVisibleDownloadHistoryFlow().map { list ->
                        list.mapTo(HashSet()) { it.videoPath }
                    },
                ) { finished, saved ->
                    finished.filter { (_, path) -> path in saved }
                }
                .collect { finished -> finished.forEach { (task, _) -> taskStateMap.remove(task) } }
        }

        scope.launch(Dispatchers.IO) {
            // don't write before we read
            enqueueFromBackup()

            // Progress changes several times a second. Only write when a task is added, removed or
            // gets another kind of state. The written copy still holds the current progress.
            snapshotFlow
                .map { unfinishedTasks() }
                .distinctUntilChanged { old, new ->
                    old.size == new.size &&
                        old.all { (task, state) ->
                            new[task]?.let { it.downloadState::class == state.downloadState::class } == true
                        }
                }
                .conflate()
                .collect {
                    PreferenceUtil.encodeTaskListBackup(it)
                    // A long queue is a large text, and with small files it changes all the time.
                    delay(BACKUP_INTERVAL_MS)
                }
        }
    }

    /**
     * What is saved for the next start. The lists of all formats and subtitles are left out: they
     * are not needed to continue, but can take 1 MB per task and fill the memory in a long queue.
     */
    private fun unfinishedTasks(): Map<Task, Task.State> =
        taskStateMap
            .toMap()
            .filterValues { it.downloadState !is Completed }
            .mapValues { (task, state) ->
                state.copy(videoInfo = state.videoInfo?.withoutLists(task.preferences))
            }

    private fun enqueueFromBackup() {
        val taskList =
            PreferenceUtil.decodeTaskListBackup()
                .filter { it.value.downloadState !is Completed }
                .mapValues { (_, state) ->
                    val preState = state.downloadState
                    val downloadState =
                        when (preState) {
                            is FetchingInfo -> {
                                // Its job has died with the process. Nothing is lost by reading
                                // the info again, so it goes on like a waiting task.
                                Idle
                            }
                            Idle -> {
                                // Idle = "queued, waiting for a download slot". It has NO
                                // associated coroutine job — it is pure data. Restoring it
                                // as Idle lets doYourWork() automatically pick it up and
                                // continue the queue without requiring any user interaction,
                                // matching the expected "reopen and continue" behavior.
                                // Previously, Idle was co-handled with FetchingInfo in the
                                // same branch and incorrectly converted to Canceled, which
                                // caused queued tasks to show as Failed after force-stop.
                                Idle
                            }
                            is Running -> {
                                // Running had a live download coroutine — the process died
                                // mid-download. Restore as Paused so the user can resume.
                                Paused(action = Download, progress = preState.progress)
                            }

                            ReadyWithInfo -> {
                                // Info was fetched but download had not started yet.
                                // Restore as Paused so user can resume.
                                Paused(action = Download, progress = null)
                            }
                            is Paused -> {
                                // Keep paused state on restart — user explicitly paused this.
                                preState
                            }
                            else -> {
                                // Error, Canceled, etc. — keep as-is.
                                preState
                            }
                        }
                    state.copy(downloadState = downloadState)
                }
        taskList.forEach { (task, state) ->
            // An error here would end the app at every start, because the queue stays the same.
            runCatching { state.videoInfo?.let { FileUtil.adoptOldTempDir(task.id, it.id) } }
                .onFailure { Log.w(TAG, "The old files of ${task.id} are not used: ${it.message}") }
        }
        taskStateMap.putAll(taskList)
        isRestored = true
    }

    private fun Map<Task, Task.State>.countRunning(): Int = count { (_, state) ->
        (state.downloadState is Running && !state.downloadState.isWaitingForSubtitles) ||
            state.downloadState is FetchingInfo
    }

    /** Nothing is loaded then, so another download can take its place. */
    private val DownloadState.isWaitingForSubtitles: Boolean
        get() = this is Running && stage == Stage.WaitingForSubtitles

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return taskStateMap
    }

    /**
     * Keeps the foreground service and the wake lock while there is work, waiting tasks included.
     * Between "info fetched" and "downloading" a task is only waiting. Stopping the service there
     * is not safe: Android 12+ refuses to start it again when the app is in the background.
     *
     * Locked, so a check that saw no work cannot stop the service for a task added meanwhile.
     */
    private fun updateForegroundService() = synchronized(serviceLock) {
        val canStart = PreferenceUtil.isNetworkAvailableForDownload()
        val hasWork =
            taskStateMap.toMap().values.any { (state) ->
                state is Running || state is FetchingInfo ||
                    (canStart && (state == Idle || state == ReadyWithInfo))
            }
        if (hasWork) {
            App.startService(this)
            acquireDownloadWakeLock()
            val states = taskStateMap.toMap().values.map { it.downloadState }
            NotificationUtil.updateSummary(
                running = states.count { it is Running || it is FetchingInfo },
                waiting = states.count { it == Idle || it == ReadyWithInfo },
            )
        } else {
            App.stopService(this)
            releaseDownloadWakeLock()
        }
    }

    override fun enqueue(task: Task) {
        enqueue(
            task,
            Task.State(Idle, null, Task.ViewState(url = task.url, title = task.url)),
        )
    }

    override fun enqueue(task: Task, state: Task.State) {
        taskStateMap += task to state
        // Right now, not in the collector: Quick Download closes its window after this call, and the
        // service may only start while the app is still visible.
        updateForegroundService()
    }

    override fun enqueueAll(tasks: List<TaskFactory.TaskWithState>) {
        taskStateMap.putAll(tasks.map { it.task to it.state })
        updateForegroundService()
    }

    override fun continueWith(task: Task, url: String, preferences: DownloadUtil.DownloadPreferences) {
        val state = task.stateOrNull ?: return
        retryCountMap.remove(task.id)
        when (val downloadState = state.downloadState) {
            is DownloadState.Paused -> downloadState.progress
            is DownloadState.Canceled -> downloadState.progress
            else -> null
        }?.let { resumedProgressMap[task.id] = it }
        // The same id, because the folder with what is there has its name.
        val newTask = task.copy(url = url, preferences = preferences)
        synchronized(stateLock) {
            taskStateMap.remove(task)
            taskStateMap[newTask] = state.copy(downloadState = Idle)
        }
        updateForegroundService()
    }

    override fun remove(task: Task): Boolean {
        val state = taskStateMap[task]?.downloadState ?: return false
        if (state is DownloadState.Cancelable) task.cancelImpl()
        refusedTasks -= task.id
        CommandLogs.clear(task.id)
        synchronized(stateLock) { taskStateMap.remove(task) }
        NotificationUtil.cancelNotification(task.notificationId)
        App.applicationScope.launch(Dispatchers.IO) { FileUtil.deleteTempFilesForTask(task.id) }
        return true
    }

    override fun cancel(task: Task): Boolean = task.cancelImpl()

    override fun pause(task: Task): Boolean = task.pauseImpl()

    // Like doYourWork(), which must not start a task between the two steps.
    @Synchronized
    override fun pauseAll(tasks: List<Task>) {
        tasks.forEach { task ->
            task.updateState { state ->
                when (state.downloadState) {
                    Idle -> state.copy(downloadState = DownloadState.Paused(FetchInfo))
                    ReadyWithInfo -> state.copy(downloadState = DownloadState.Paused(Download))
                    else -> state
                }
            }
        }
        tasks.forEach { it.pauseImpl() }
    }

    override fun resume(task: Task): Boolean = task.resumeImpl()

    override fun restart(task: Task) {
        LocalNetwork.askAgain()
        // Its settings are from before the user signed in, or turned the cookies on.
        if (task.stateOrNull?.downloadState?.needsSignIn(task.url) == true && COOKIES.getBoolean()) {
            SiteAccess.setSignedIn(task.url)
        }
        task.restartImpl()
    }

    private val Task.currentPreferences: DownloadUtil.DownloadPreferences
        get() =
            if (!preferences.cookies && SiteAccess.isSignedIn(url) && COOKIES.getBoolean())
                preferences.copy(cookies = true)
            else preferences

    override fun cleanup() {
        runCatching {
            App.connectivityManager.unregisterNetworkCallback(networkCallback)
        }
        releaseDownloadWakeLock()
        // Stops all in-flight downloads and the backup writer. A cancelled scope never runs again,
        // so call this only when the process is about to end (see App's crash handler).
        scope.cancel()
        // The writer may not have saved the last changes yet. Before the saved queue is loaded there
        // is nothing to save, and an empty list would delete it.
        if (isRestored) PreferenceUtil.encodeTaskListBackup(unfinishedTasks())
    }

    // Safe state getter — returns null if the task has been removed from the map
    // (e.g. user tapped Delete on an active card while a download was in progress).
    // Previously used !! which would crash with NPE on concurrent removal.
    private val Task.stateOrNull: Task.State?
        get() = taskStateMap[this]

    private var Task.state: Task.State
        get() = taskStateMap[this] ?: Task.State(
            downloadState = DownloadState.Canceled(action = Task.RestartableAction.Download),
            videoInfo = null,
            viewState = Task.ViewState(url = url, title = url),
        )
        set(value) {
            updateState { value }
        }

    /**
     * Changes the state of a task. The screens and several downloads do this at the same time, so
     * nothing may happen between reading and writing. Ignores tasks that the user has removed.
     */
    private inline fun Task.updateState(change: (Task.State) -> Task.State) =
        synchronized(stateLock) {
            taskStateMap[this]?.let { taskStateMap[this] = change(it) }
            Unit
        }

    /** For progress. Does nothing when the user has paused or cancelled the task meanwhile. */
    private inline fun Task.updateRunning(change: (Running) -> Running) = updateState { state ->
        val running = state.downloadState
        if (running is Running) state.copy(downloadState = change(running)) else state
    }

    private var Task.downloadState: DownloadState
        get() = stateOrNull?.downloadState ?: DownloadState.Canceled(Task.RestartableAction.Download)
        set(value) {
            updateState { it.copy(downloadState = value) }
        }

    private var Task.info: VideoInfo?
        get() = stateOrNull?.videoInfo
        set(value) {
            updateState { it.copy(videoInfo = value) }
        }

    private var Task.viewState: Task.ViewState
        get() = stateOrNull?.viewState ?: Task.ViewState(url = url, title = url)
        set(value) {
            updateState { it.copy(viewState = value) }
        }

    private val Task.notificationId: Int
        get() = id.hashCode()

    /**
     * Processes pending tasks, prioritizing downloads.
     *
     * Synchronized because the state collector and the network callback call it from different
     * threads, and both could otherwise start the same task.
     */
    @Synchronized
    private fun doYourWork() {
        // Respect WiFi-only / mobile-only restriction set in Network settings.
        if (!PreferenceUtil.isNetworkAvailableForDownload()) return
        val maxConcurrency = MAX_CONCURRENT_DOWNLOADS.getInt()
        // 0 was "unlimited".
        val effectiveLimit = maxConcurrency.takeIf { it in 1..MAX_DOWNLOADS } ?: MAX_DOWNLOADS
        if (taskStateMap.countRunning() >= effectiveLimit) {
            readNextInfo()
            return
        }

        taskStateMap.entries
            // The map has no order. Tasks sort by age and position in their playlist.
            .sortedWith(compareBy({ (_, state) -> state.downloadState }, { (task, _) -> task }))
            .firstOrNull { (_, state) ->
                state.downloadState == ReadyWithInfo || state.downloadState == Idle
            }
            ?.let { (task, state) ->
                // Re-read the task's current state at the point of execution. Between the
                // sortedBy/firstOrNull pass above and this lambda, a concurrent UI action
                // (pause, cancel, delete) may have already changed the state. If the state
                // is no longer Idle/ReadyWithInfo, skip it — doYourWork() will fire again
                // on the next state-change tick and pick the correct next task.
                when (task.stateOrNull?.downloadState ?: return) {
                    Idle -> task.prepare()
                    ReadyWithInfo -> task.download()
                    else -> { /* state changed concurrently — skip, will retry next tick */ }
                }
            }
    }

    /**
     * Reads the next video of the queue while the others are still downloading. It starts at once
     * then when it is its turn. Never more than one, because download links expire.
     */
    private fun readNextInfo() {
        val states = taskStateMap.toMap()
        val isOneReady =
            states.values.any { (state) -> state == ReadyWithInfo || state is FetchingInfo }
        if (isOneReady) return
        states
            .filter { (task, state) ->
                state.downloadState == Idle && !task.type.needsNoInfo
            }
            .keys
            .minOrNull()
            ?.fetchInfo(isEarly = true)
    }

    private fun Task.prepare() {
        when (type) {
            is TypeInfo.CustomCommand -> execute()
            is TypeInfo.File -> download()
            else -> fetchInfo()
        }
    }

    private fun scheduleNetworkPause() {
        networkPauseJob?.cancel()
        val startAt = networkDegradedAtMs
        if (startAt == 0L) return
        val pauseDelayMs = PreferenceUtil.getNetworkPauseDelayMs()
        networkPauseJob =
            scope.launch {
                val elapsed = System.currentTimeMillis() - startAt
                val remaining = (pauseDelayMs - elapsed).coerceAtLeast(0L)
                delay(remaining)
                if (!PreferenceUtil.isNetworkAvailableForDownload() && networkDegradedAtMs == startAt) {
                    pauseRunningTasksForNetwork()
                }
            }
    }

    private fun markNetworkDegraded() {
        if (networkDegradedAtMs == 0L) {
            networkDegradedAtMs = System.currentTimeMillis()
        }
        scheduleNetworkPause()
    }

    private fun ensureNetworkDegradedStart() {
        if (networkDegradedAtMs == 0L) {
            networkDegradedAtMs = System.currentTimeMillis()
            scheduleNetworkPause()
        }
    }

    private fun clearNetworkDegraded() {
        networkDegradedAtMs = 0L
        networkPauseJob?.cancel()
    }

    private fun isWithinNetworkGracePeriod(): Boolean {
        val startAt = networkDegradedAtMs
        if (startAt == 0L) return false
        return System.currentTimeMillis() - startAt < PreferenceUtil.getNetworkPauseDelayMs()
    }

    private fun pauseRunningTasksForNetwork() {
        taskStateMap.entries.forEach { (task, state) ->
            val downloadState = state.downloadState
            if (downloadState is DownloadState.Cancelable) {
                task.pauseForReason(downloadState, PauseReason.Network)
            } else {
                if (downloadState is ReadyWithInfo || downloadState is Idle) {
                    val action =
                        when (downloadState) {
                            is ReadyWithInfo -> Download
                            is Idle -> FetchInfo
                            else -> null
                        }
                    if (action != null) {
                        task.downloadState =
                            Paused(action = action, progress = null, reason = PauseReason.Network)
                    }
                }
            }
        }
    }

    private fun resumeNetworkPausedTasks() {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) return
        taskStateMap.entries.forEach { (task, state) ->
            val downloadState = state.downloadState
            if (downloadState is DownloadState.Paused && downloadState.reason == PauseReason.Network) {
                waitingForNetwork.remove(task.id)
                task.downloadState = task.queuedStateFor(downloadState.action)
            }
        }
    }

    /** What still comes through the proxy stops and goes on from where it was. */
    private fun goOnWithoutProxy() {
        taskStateMap.toMap().forEach { (task, state) ->
            val downloadState = state.downloadState as? DownloadState.Cancelable ?: return@forEach
            // These do not load anything any more, or would end.
            val stage = (downloadState as? Running)?.stage
            if (stage == Stage.Live || stage == Stage.Merging || stage == Stage.Processing) return@forEach
            val info = state.videoInfo
            if (listOf(task.url, info?.originalUrl, info?.webpageUrl).none(CountryAccess::usesProxy)) return@forEach
            if (task.pauseForReason(downloadState, PauseReason.User)) task.resumeImpl()
        }
    }

    private fun retryWithProxy() =
        taskStateMap.toMap().forEach { (task, state) ->
            if (state.downloadState.needsProxy(task.url)) task.restartImpl()
        }

    private fun Task.queuedStateFor(action: Task.RestartableAction): DownloadState =
        queuedState(type = type, hasInfo = info != null, action = action)

    /** @param isEarly the task is not at its turn yet. The user does not need to know about it. */
    private fun Task.fetchInfo(isEarly: Boolean = false) {
        // The user may have cancelled the task since doYourWork() picked it.
        if (downloadState != Idle) return
        val task = this
        val taskInfo = task.type
        val playlistIndex =
            (taskInfo as? TypeInfo.Playlist)?.takeUnless { it.hasOwnLink }?.index
        scope
            .launch(ytDlpDispatcher, CoroutineStart.LAZY) {
                App.librariesReady.join()
                waitForLastRun()
                DownloadUtil.fetchVideoInfoFromUrl(
                        url = url,
                        playlistIndex = playlistIndex,
                        preferences = currentPreferences,
                        taskKey = id,
                    )
                    // A video that was read by its own link does not know its playlist.
                    .map { info ->
                        (taskInfo as? TypeInfo.Playlist)?.playlistTitle?.let {
                            info.copy(playlist = it, playlistIndex = taskInfo.index)
                        } ?: info
                    }
                    .onSuccess {
                        retryCountMap.remove(id)
                        val song = preferences.songOf(it)
                        val newViewState =
                            Task.ViewState.fromVideoInfo(it.withSong(song)).run {
                                if (preferences.subtitlesOnly) withoutMedia() else this
                            }
                        updateState { state ->
                            // The user may have paused or cancelled the task at the last moment.
                            if (state.downloadState !is FetchingInfo) return@updateState state
                            state.copy(
                                downloadState = ReadyWithInfo,
                                videoInfo = it,
                                viewState =
                                    newViewState.copy(
                                        // Keep a caller-supplied name (e.g. the browser page title)
                                        // instead of the URL-derived title from the site, so the card
                                        // shows the real name throughout.
                                        title =
                                            if (song != null) newViewState.title
                                            else preferences.newTitle.ifEmpty { newViewState.title },
                                        // Keep the page thumbnail when the site gives none (direct files).
                                        thumbnailUrl =
                                            newViewState.thumbnailUrl?.takeIf { t -> t.isNotBlank() }
                                                ?: state.viewState.thumbnailUrl,
                                    ),
                            )
                        }
                    }
                    .onFailure { throwable ->
                        // The user has stopped it.
                        if (!isActive) return@onFailure
                        // Left over from an earlier run that was stopped. This one failed by itself,
                        // but the library does not say why.
                        if (throwable is YoutubeDL.CanceledException) {
                            if (downloadState is FetchingInfo) task.downloadState = Idle
                            return@onFailure
                        }
                        val networkUnavailable = !PreferenceUtil.isNetworkAvailableForDownload()
                        if (networkUnavailable) {
                            ensureNetworkDegradedStart()
                            if (isWithinNetworkGracePeriod()) {
                                waitingForNetwork[id] = FetchInfo
                                delay(2_000L)
                                // Requeue even if the network is already back. This job has ended, so
                                // the task would otherwise stay in FetchingInfo and hold its slot.
                                if (downloadState is FetchingInfo) {
                                    task.downloadState = Idle
                                }
                                return@onFailure
                            }
                            when (val preState = downloadState) {
                                is FetchingInfo -> {
                                    downloadState =
                                        Paused(action = FetchInfo, progress = null, reason = PauseReason.Network)
                                    showNotification()
                                }
                                else -> {}
                            }
                            return@onFailure
                        }
                        val retries = retryCountMap.getOrDefault(id, 0)
                        if (retries < MAX_AUTO_RETRIES && isTransientError(throwable.message)) {
                            retryCountMap[id] = retries + 1
                            delay(RETRY_DELAY_MS)
                            if (downloadState is FetchingInfo) task.downloadState = Idle
                            return@onFailure
                        }
                        retryCountMap.remove(id)
                        task.downloadState = Error(throwable = throwable, action = FetchInfo)
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.fetch_info_error_msg,
                            notificationId = notificationId,
                            report = throwable.message ?: "Unknown error",
                            taskId = id,
                        )
                    }
            }
            .also { job ->
                // A link that was read before is done at once. Its result must not come before this.
                downloadState = FetchingInfo(job = job, taskId = id)
                job.start()
                if (!isEarly) showNotification()
            }
    }

    private fun Task.download() {
        if (type is TypeInfo.CustomCommand) {
            execute()
            return
        }
        // The user may have cancelled the task since doYourWork() picked it.
        if (downloadState != ReadyWithInfo && !(type is TypeInfo.File && downloadState == Idle)) return
        if (info == null && type !is TypeInfo.File) {
            downloadState = Idle
            return
        }
        scope
            .launch(ytDlpDispatcher, CoroutineStart.LAZY) {
                App.librariesReady.join()
                waitForLastRun()
                val avoidRefusedClient = refusedTasks.remove(id)
                var lateSubtitles = emptySet<String>()
                val found = findUnknownFile()
                val file = type as? TypeInfo.File ?: found?.second
                val result =
                    if (file != null)
                        DownloadUtil.downloadFile(
                            url = url,
                            firstLink = found?.first ?: url,
                            file = file,
                            taskId = id,
                            preferences = currentPreferences,
                            isWanted = { isActive },
                            progressCallback = outputListener(isAudio = false, isFile = true),
                        )
                    else
                        DownloadUtil.downloadVideo(
                            videoInfo = info,
                            playlistUrl = if (type is TypeInfo.Playlist && !type.hasOwnLink) url else "",
                            playlistItem = (type as? TypeInfo.Playlist)?.index ?: 0,
                            taskId = id,
                            downloadPreferences = currentPreferences,
                            avoidRefusedClient = avoidRefusedClient,
                            isWanted = { isActive },
                            onLateSubtitles = { lateSubtitles = it },
                            group = group,
                            progressCallback = outputListener(isAudio = preferences.extractAudio),
                        )
                result
                    .onSuccess { pathList ->
                        retryCountMap.remove(id)  // clear retry counter on success
                        // A completed task can leave the queue at any moment.
                        val title = viewState.title
                        val videoInfoSnapshot = info
                        downloadState = Completed(pathList.firstOrNull())
                        if (videoInfoSnapshot != null && lateSubtitles.isNotEmpty()) {
                            enqueue(
                                TaskFactory.createForSubtitles(
                                    videoInfo = videoInfoSnapshot,
                                    languages = lateSubtitles.toList(),
                                    newTitle = preferences.newTitle,
                                    preferences = currentPreferences,
                                    group = group,
                                )
                            )
                        }

                        NotificationUtil.showFinished(
                            notificationId = notificationId,
                            title = title,
                            path = pathList.firstOrNull(),
                            thumbnailUrl = viewState.thumbnailUrl,
                        )
                        // Write docs text file if enabled
                        if (preferences.downloadDocs && videoInfoSnapshot != null) {
                            DownloadUtil.writeDocsTextFile(videoInfoSnapshot)
                        }
                    }
                    .onFailure { throwable ->
                        // The user has stopped it.
                        if (!isActive) return@onFailure
                        // Left over from an earlier run that was stopped. This one failed by itself,
                        // but the library does not say why.
                        if (throwable is YoutubeDL.CanceledException) {
                            if (downloadState is Running) downloadState = ReadyWithInfo
                            return@onFailure
                        }
                        val retries = retryCountMap.getOrDefault(id, 0)
                        val isRefused = isDownloadRefused(throwable.message)
                        if (isRefused && !avoidRefusedClient) refusedTasks += id
                        val maxRetries =
                            when {
                                isTransientError(throwable.message) -> MAX_AUTO_RETRIES
                                // The other client may not have the chosen format.
                                isRefused || avoidRefusedClient -> MAX_REFUSED_RETRIES
                                else -> 0
                            }
                        val networkUnavailable = !PreferenceUtil.isNetworkAvailableForDownload()
                        if (networkUnavailable) {
                            ensureNetworkDegradedStart()
                            retryCountMap.remove(id)
                            if (isWithinNetworkGracePeriod()) {
                                waitingForNetwork[id] = Download
                                updateRunning { it.copy(stage = Stage.WaitingForNetwork, detail = null) }
                                showNotification()
                                delay(2_000L)
                                // Requeue even if the network is already back. This job has ended, so
                                // the task would otherwise stay in Running and hold its slot.
                                if (downloadState is Running) {
                                    downloadState = ReadyWithInfo
                                }
                                return@onFailure
                            }
                            when (val preState = downloadState) {
                                is Running -> {
                                    downloadState =
                                        Paused(
                                            action = Download,
                                            progress = preState.progress,
                                            reason = PauseReason.Network,
                                        )
                                    showNotification()
                                }
                                else -> {}
                            }
                        } else if (retries < maxRetries) {
                            val attempt = retries + 1
                            retryCountMap[id] = attempt
                            Log.d(TAG, "Retrying ($attempt/$maxRetries) in ${RETRY_DELAY_MS}ms: ${throwable.message}")
                            // Show retrying status in the running card
                            updateRunning {
                                it.copy(
                                    stage = Stage.Retrying,
                                    attempt = "$attempt/$maxRetries",
                                    part = null,
                                    detail = null,
                                )
                            }
                            showNotification()
                            delay(RETRY_DELAY_MS)
                            // Only retry if still in Running state (user didn't cancel)
                            if (downloadState is Running) {
                                downloadState = ReadyWithInfo
                            }
                        } else {
                            retryCountMap.remove(id)
                            downloadState = Error(throwable = throwable, action = Download)
                            NotificationUtil.notifyError(
                                title = viewState.title,
                                textId = R.string.download_error_msg,
                                notificationId = notificationId,
                                report = throwable.message ?: "Unknown error",
                            )
                        }
                    }
            }
            .also { job -> 
                // Restore progress if this download was resumed from a paused state
                val initialProgress = resumedProgressMap.remove(id) ?: -1f
                downloadState = Running(job = job, taskId = id, progress = initialProgress)
                job.start()
                // yt-dlp prints nothing in its first second.
                showNotification()
            }
    }

    /**
     * For a link that leads to a file that is no video, such as an archive: where the file is, and what
     * it is. Only the site knows its name.
     */
    private suspend fun Task.findUnknownFile(): Pair<String, TypeInfo.File>? {
        val info = info
        if (type != TypeInfo.URL || info?.isPlainFile != true) return null
        // yt-dlp may have been sent on from a page.
        val links = listOfNotNull(url, info.webpageUrl).distinct()
        val found = links.firstNotNullOfOrNull { findFileBehind(it, pageUrl = "", userAgent = "") }
        val name = found?.safeName ?: links.firstNotNullOfOrNull { fileNameIn(it, null) } ?: return null
        updateState { it.copy(viewState = it.viewState.copy(title = name)) }
        return (found?.url ?: links.last()) to TypeInfo.File(name, pageUrl = url, sizeBytes = found?.sizeBytes)
    }

    /**
     * Turns the output of yt-dlp into the state of the task and into its notification.
     *
     * yt-dlp prints up to hundreds of lines per second. Only a new stage is shown at once. Too many
     * updates made the whole app slow, and Android drops notifications that come too fast.
     */
    private fun Task.outputListener(isAudio: Boolean, isFile: Boolean = false): (Float, Long, String) -> Unit {
        val tracker = StageTracker(isAudio, isFile)
        var stage = tracker.stage
        var part = tracker.part
        var detail: DownloadProgress? = null
        var shownAt = 0L
        var notifiedAt = 0L
        return { _, _, line ->
            tracker.onLine(line)
            val isNewStage = tracker.stage != stage || tracker.part != part
            stage = tracker.stage
            part = tracker.part
            if (isNewStage) detail = null
            DownloadProgress.parse(line)?.let { detail = part?.progressOfAll(it) ?: it }
            val now = System.currentTimeMillis()
            if (isNewStage || (detail != null && now - shownAt >= PROGRESS_UI_UPDATE_THROTTLE_MS)) {
                shownAt = now
                keepAwake()
                updateRunning {
                    val progress =
                        when {
                            stage == Stage.Live || stage == Stage.WaitingForSubtitles ->
                                PROGRESS_INDETERMINATE
                            detail != null -> detail!!.percent / 100
                            part != null -> part!!.percentOfAll(null) / 100
                            // After "Resume", what was reached before.
                            stage == Stage.Starting || stage == Stage.ReadingInfo -> it.progress
                            else -> PROGRESS_INDETERMINATE
                        }
                    it.copy(progress = progress, stage = stage, detail = detail, part = part?.toString())
                }
                if (isNewStage || now - notifiedAt >= PROGRESS_NOTIFICATION_THROTTLE_MS) {
                    notifiedAt = now
                    showNotification()
                }
            }
        }
    }

    /** The notification of a task that is running, reading its info or paused. */
    private fun Task.showNotification() {
        val state = stateOrNull ?: return
        NotificationUtil.showTask(notificationId = notificationId, task = this, state = state)
    }

    private fun Task.pauseImpl(): Boolean {
        return when (val preState = downloadState) {
            is DownloadState.Cancelable -> {
                pauseForReason(preState, PauseReason.User)
            }
            else -> {
                false
            }
        }
    }

    /** The runs that are ending. Two runs of one task would write to the same file. */
    private val endingRuns = ConcurrentHashMap<String, Job>()

    private fun Task.stopRun(state: DownloadState.Cancelable) {
        endingRuns[id] = state.job
        // First the job. Otherwise the last words of yt-dlp could still turn the task into an error.
        state.job.cancel()
        if (YtDlpProcess.stop(state.taskId)) return
        // It may be about to start its process.
        scope.launch {
            repeat(10) {
                delay(300)
                if (state.job.isCompleted) return@launch
                YtDlpProcess.stop(state.taskId)
            }
        }
    }

    private suspend fun Task.waitForLastRun() {
        val run = endingRuns.remove(id) ?: return
        withTimeoutOrNull(10_000) { run.join() }
    }

    private fun Task.pauseForReason(
        preState: DownloadState.Cancelable,
        reason: PauseReason,
    ): Boolean {
        // A live stream cannot go on where it was. What is recorded so far becomes the file.
        if ((preState as? Running)?.stage == Stage.Live) return YtDlpProcess.finish(preState.taskId)
        stopRun(preState)
        val progress = if (preState is Running) preState.progress else null
        downloadState =
            DownloadState.Paused(action = preState.action, progress = progress, reason = reason)
        showNotification()
        return true
    }

    private fun Task.resumeImpl(): Boolean {
        when (val preState = downloadState) {
            is DownloadState.Paused -> {
                // Store the paused progress so it can be restored when download resumes
                preState.progress?.let { progress ->
                    resumedProgressMap[id] = progress
                }
                downloadState = queuedStateFor(preState.action)
                return true
            }
            else -> {
                return false
            }
        }
    }

    private fun Task.cancelImpl(): Boolean {
        retryCountMap.remove(id)
        when (val preState = downloadState) {
            is DownloadState.Cancelable -> {
                stopRun(preState)
                val progress = if (preState is Running) preState.progress else null
                NotificationUtil.cancelNotification(notificationId)
                downloadState =
                    DownloadState.Canceled(action = preState.action, progress = progress)
                return true
            }
            Idle -> {
                downloadState = DownloadState.Canceled(action = FetchInfo)
            }
            ReadyWithInfo -> {
                downloadState = DownloadState.Canceled(action = Download)
            }
            is DownloadState.Paused -> {
                NotificationUtil.cancelNotification(notificationId)
                downloadState = DownloadState.Canceled(action = preState.action, progress = preState.progress)
                return true
            }

            else -> {
                return false
            }
        }
        return true
    }

    private fun Task.restartImpl() {
        retryCountMap.remove(id)
        when (val preState = stateOrNull?.downloadState) {
            is DownloadState.Restartable -> {
                downloadState = queuedStateFor(preState.action)
            }
            null -> {
                // Task was removed from the map (e.g. deleted while Retry was tapped).
                // Silently ignore rather than crashing — the task no longer exists.
                Log.w(TAG, "restartImpl: task ${id} not in map, ignoring restart")
            }
            else -> {
                // State is not Restartable (e.g. already Running after a rapid double-tap).
                // Silently ignore — crashing the UI thread here is worse than a no-op.
                Log.w(TAG, "restartImpl: task ${id} is in non-restartable state ${preState::class.simpleName}, ignoring")
            }
        }
    }

    /**
     * Execute a custom command task
     *
     * @see Task.TypeInfo.CustomCommand
     */
    private fun Task.execute() {
        check(type is TypeInfo.CustomCommand)
        // The user may have cancelled the task since doYourWork() picked it.
        if (downloadState != Idle && downloadState != ReadyWithInfo) return
        val template = type.template
        val showProgress = outputListener(isAudio = false)
        scope
            .launch(ytDlpDispatcher, CoroutineStart.LAZY) {
                App.librariesReady.join()
                waitForLastRun()
                CommandLogs.clear(id)
                DownloadUtil.executeCustomCommandTask(
                        url,
                        id,
                        template,
                        preferences,
                    ) { progress, secondsLeft, line ->
                        CommandLogs.add(id, line)
                        showProgress(progress, secondsLeft, line)
                    }
                    .onFailure { throwable ->
                        // The user has stopped it.
                        if (!isActive) return@onFailure
                        // Left over from an earlier run that was stopped. This one failed by itself,
                        // but the library does not say why.
                        if (throwable is YoutubeDL.CanceledException) {
                            if (downloadState is Running) downloadState = Idle
                            return@onFailure
                        }
                        CommandLogs.add(id, throwable.message.orEmpty())
                        downloadState = Error(throwable = throwable, action = Download)
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = throwable.message ?: "Unknown error",
                            taskId = id,
                        )
                    }
                    .onSuccess { response ->
                        CommandLogs.finish(id, response.out + "\n" + response.err)
                        downloadState = Completed(null)
                        // Newer versions of Android find the files by themselves.
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                            preferences.commandDirectory
                                .ifEmpty { null }
                                ?.let(FileUtil::scanDownloadDirectoryToMediaLibrary)
                        }

                        val text = appContext.getString(R.string.status_completed)

                        NotificationUtil.finishNotification(
                            notificationId = notificationId,
                            title = viewState.title,
                            text = text,
                            intent = null,
                        )
                    }
            }
            .also { job ->
                downloadState = Running(job = job, taskId = id)
                job.start()
            }
    }
}
