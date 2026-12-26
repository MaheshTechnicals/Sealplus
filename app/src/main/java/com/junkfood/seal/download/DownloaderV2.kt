package com.junkfood.seal.download

import android.app.PendingIntent
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.Task.Companion.NOTICE_NO_NETWORK
import com.junkfood.seal.download.Task.Companion.NOTICE_RETRYING
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.Paused
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.Task.RestartableAction.FetchInfo
import com.junkfood.seal.download.Task.TypeInfo
import com.junkfood.seal.download.Task.PauseReason
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.MAX_CONCURRENT_DOWNLOADS
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.YtDlpProcess
import com.yausername.youtubedl_android.YoutubeDL
import kotlin.collections.set
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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

    /** Enqueue a [Task] with an empty [Task.State] */
    fun enqueue(task: Task)

    fun enqueue(task: Task, state: Task.State)

    fun enqueue(taskWithState: TaskFactory.TaskWithState) {
        val (task, state) = taskWithState
        enqueue(task, state)
    }

    /** Stops [task] if it is active, removes it and deletes its partial files. */
    fun remove(task: Task): Boolean

    /** Call this after the settings for the network type or parallel downloads have changed. */
    fun applySettings() {}

    fun cleanup() {}
}

internal object FakeDownloaderV2 : DownloaderV2 {
    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return mutableStateMapOf()
    }

    override fun cancel(task: Task): Boolean {
        return false
    }

    override fun pause(task: Task): Boolean {
        return false
    }

    override fun resume(task: Task): Boolean {
        return false
    }

    override fun restart(task: Task) {}

    override fun enqueue(task: Task) {}

    override fun enqueue(task: Task, state: Task.State) {}

    override fun remove(task: Task): Boolean {
        return true
    }
}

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

private val transientErrors =
    listOf(
        "Unable to connect", "Connection reset", "Connection aborted", "Connection refused",
        "Connection broken", "Broken pipe", "timed out", "HTTP Error 5", "Network is unreachable",
        "nodename nor servname", "No address associated with hostname", "Failed to resolve",
        "Temporary failure in name resolution", "Failed to establish", "RemoteDisconnected",
        "IncompleteRead", "EOF occurred", "SSLError", "TLS connect error", "curl: (",
    )

/** True for errors that often go away by themselves, so the task is worth another try. */
internal fun isTransientError(message: String?): Boolean {
    if (message == null) return false
    // TikTok's bot check refuses some page requests at random. The next one usually works.
    val isTikTokCheck =
        message.contains("[TikTok]") &&
            message.contains("Unable to download webpage: HTTP Error 403")
    return isTikTokCheck || transientErrors.any { message.contains(it, ignoreCase = true) }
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

    private fun acquireDownloadWakeLock() {
        runCatching {
            if (!wakeLock.isHeld) {
                // Safety timeout (2h) in case a task gets stuck in Running without transitioning
                // out — prevents an indefinitely-held wake lock from draining the battery.
                wakeLock.acquire(2 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseDownloadWakeLock() {
        runCatching {
            if (wakeLock.isHeld) wakeLock.release()
        }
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
        private const val PROGRESS_NOTIFICATION_THROTTLE_MS = 750L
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
                .map { map -> map.mapValues { (_, state) -> state.downloadState::class } }
                .distinctUntilChanged()
                .collect {
                    doYourWork()
                    updateForegroundService()
                }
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
                .collect { PreferenceUtil.encodeTaskListBackup(it) }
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
            .mapValues { (_, state) -> state.copy(videoInfo = state.videoInfo?.withoutLists()) }

    private fun VideoInfo.withoutLists(): VideoInfo =
        copy(
            formats = null,
            subtitles = emptyMap(),
            automaticCaptions = emptyMap(),
            comments = null,
            chapters = null,
        )

    private fun enqueueFromBackup() {
        val taskList =
            PreferenceUtil.decodeTaskListBackup()
                .filter { it.value.downloadState !is Completed }
                .mapValues { (_, state) ->
                    val preState = state.downloadState
                    val downloadState =
                        when (preState) {
                            is FetchingInfo -> {
                                // FetchingInfo had a live coroutine job that died with the
                                // process — the job reference is @Transient and not restored,
                                // so this state is invalid. Mark as Canceled so the user can
                                // tap Retry to re-fetch info.
                                Canceled(action = FetchInfo)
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
            state.videoInfo?.let { FileUtil.adoptOldTempDir(task.id, it.id) }
        }
        taskStateMap.putAll(taskList)
        isRestored = true
    }

    private fun Map<Task, Task.State>.countRunning(): Int = count { (_, state) ->
        state.downloadState is Running || state.downloadState is FetchingInfo
    }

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

    override fun remove(task: Task): Boolean {
        val state = taskStateMap[task]?.downloadState ?: return false
        if (state is DownloadState.Cancelable) task.cancelImpl()
        refusedTasks -= task.id
        synchronized(stateLock) { taskStateMap.remove(task) }
        NotificationUtil.cancelNotification(task.notificationId)
        App.applicationScope.launch(Dispatchers.IO) { FileUtil.deleteTempFilesForTask(task.id) }
        return true
    }

    override fun cancel(task: Task): Boolean = task.cancelImpl()

    override fun pause(task: Task): Boolean = task.pauseImpl()

    override fun resume(task: Task): Boolean = task.resumeImpl()

    override fun restart(task: Task) {
        task.restartImpl()
    }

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
        val effectiveLimit = if (maxConcurrency == 0) Int.MAX_VALUE else maxConcurrency
        if (taskStateMap.countRunning() >= effectiveLimit) return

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

    private fun Task.prepare() {
        if (type is TypeInfo.CustomCommand) {
            execute()
        } else {
            fetchInfo()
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

    private fun Task.queuedStateFor(action: Task.RestartableAction): DownloadState =
        queuedState(type = type, hasInfo = info != null, action = action)

    private fun Task.fetchInfo() {
        // The user may have cancelled the task since doYourWork() picked it.
        if (downloadState != Idle) return
        val task = this
        val taskInfo = task.type
        val playlistIndex = if (taskInfo is TypeInfo.Playlist) taskInfo.index else null
        scope
            .launch(ytDlpDispatcher) {
                App.librariesReady.join()
                DownloadUtil.fetchVideoInfoFromUrl(
                        url = url,
                        playlistIndex = playlistIndex,
                        preferences = preferences,
                        taskKey = id,
                    )
                    .onSuccess {
                        retryCountMap.remove(id)
                        val newViewState = Task.ViewState.fromVideoInfo(it)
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
                                        title = preferences.newTitle.ifEmpty { newViewState.title },
                                        // Keep the page thumbnail when the site gives none (direct files).
                                        thumbnailUrl =
                                            newViewState.thumbnailUrl?.takeIf { t -> t.isNotBlank() }
                                                ?: state.viewState.thumbnailUrl,
                                    ),
                            )
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException) {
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
                                    NotificationUtil.updateNotification(
                                        notificationId = notificationId,
                                        title = viewState.title,
                                        text = appContext.getString(R.string.status_paused),
                                    )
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
                        )
                    }
            }
            .also { job -> downloadState = FetchingInfo(job = job, taskId = id) }
    }

    private fun Task.download() {
        if (type is TypeInfo.CustomCommand) {
            execute()
            return
        }
        // The user may have cancelled the task since doYourWork() picked it.
        if (downloadState != ReadyWithInfo) return
        if (info == null) {
            downloadState = Idle
            return
        }
        scope
            .launch(ytDlpDispatcher) {
                // Per-download throttling state for the progress callback below. These are
                // local to this download attempt (a fresh closure is created each time
                // Task.download() runs, e.g. on resume/retry), so no cross-task interference.
                var lastUiUpdateAtMs = 0L
                var lastNotifiedAtMs = 0L
                var lastNotifiedProgress = -1
                App.librariesReady.join()
                val avoidRefusedClient = refusedTasks.remove(id)
                val part = DownloadedPart()
                DownloadUtil.downloadVideo(
                        videoInfo = info,
                        playlistUrl = if (type is TypeInfo.Playlist) url else "",
                        playlistItem = (type as? TypeInfo.Playlist)?.index ?: 0,
                        taskId = id,
                        downloadPreferences = preferences,
                        avoidRefusedClient = avoidRefusedClient,
                        isWanted = { isActive },
                        progressCallback = { progressPercentage, _, text ->
                            part.onLine(text)
                            val progress = progressPercentage / 100f
                            val progressInt = progressPercentage.toInt()
                            // Strip yt-dlp's "[download] " prefix so progressText stored
                            // in the Running state is clean for any UI that displays it.
                            val cleanText = text
                                .removePrefix("[download] ")
                                .removePrefix("[download]")
                                .trim()
                            val now = System.currentTimeMillis()
                            when (downloadState) {
                                is Running -> {
                                    // Throttle Compose state writes so the Home screen's
                                    // active-download list (which lives behind the nav
                                    // drawer) doesn't recompose/re-layout on every single
                                    // yt-dlp progress line — see PROGRESS_UI_UPDATE_THROTTLE_MS
                                    // comment above for why this matters. The final jump to
                                    // 100%/Completed is handled separately in onSuccess below,
                                    // so a throttled last tick here is harmless.
                                    if (now - lastUiUpdateAtMs >= PROGRESS_UI_UPDATE_THROTTLE_MS) {
                                        lastUiUpdateAtMs = now
                                        updateRunning {
                                            it.copy(
                                                progress = progress,
                                                progressText = cleanText,
                                                isSoundPart = part.isSound,
                                            )
                                        }
                                    }
                                    // Throttle notification updates independently (and more
                                    // conservatively, since each is a Binder IPC into
                                    // system_server) and skip redundant calls when the
                                    // integer percentage hasn't actually changed.
                                    if (progressInt != lastNotifiedProgress &&
                                        now - lastNotifiedAtMs >= PROGRESS_NOTIFICATION_THROTTLE_MS
                                    ) {
                                        lastNotifiedAtMs = now
                                        lastNotifiedProgress = progressInt
                                        NotificationUtil.notifyProgress(
                                            notificationId = notificationId,
                                            progress = progressInt,
                                            text = cleanText,
                                            title = viewState.title,
                                            taskId = id,
                                        )
                                    }
                                }
                                else -> {}
                            }
                        },
                    )
                    .onSuccess { pathList ->
                        retryCountMap.remove(id)  // clear retry counter on success
                        // A completed task can leave the queue at any moment.
                        val title = viewState.title
                        val videoInfoSnapshot = info
                        downloadState = Completed(pathList.firstOrNull())

                        val text =
                            appContext.getString(
                                if (pathList.isEmpty()) R.string.status_completed
                                else R.string.download_finish_notification
                            )
                        FileUtil.createIntentForOpeningFile(pathList.firstOrNull()).run {
                            NotificationUtil.finishNotification(
                                notificationId,
                                title = title,
                                text = text,
                                intent =
                                    if (this != null)
                                        PendingIntent.getActivity(
                                            appContext,
                                            0,
                                            this,
                                            PendingIntent.FLAG_IMMUTABLE,
                                        )
                                    else null,
                            )
                        }
                        // Write docs text file if enabled
                        if (preferences.downloadDocs && videoInfoSnapshot != null) {
                            DownloadUtil.writeDocsTextFile(videoInfoSnapshot)
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException) {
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
                                updateRunning { it.copy(progressText = "$NOTICE_NO_NETWORK...") }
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
                                    NotificationUtil.updateNotification(
                                        notificationId = notificationId,
                                        title = viewState.title,
                                        text = appContext.getString(R.string.status_paused),
                                    )
                                }
                                else -> {}
                            }
                        } else if (retries < maxRetries) {
                            val attempt = retries + 1
                            retryCountMap[id] = attempt
                            Log.d(TAG, "Retrying ($attempt/$maxRetries) in ${RETRY_DELAY_MS}ms: ${throwable.message}")
                            // Show retrying status in the running card
                            updateRunning {
                                it.copy(progressText = "$NOTICE_RETRYING ($attempt/$maxRetries)...")
                            }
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
            }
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

    private fun Task.pauseForReason(
        preState: DownloadState.Cancelable,
        reason: PauseReason,
    ): Boolean {
        val res = YtDlpProcess.stop(preState.taskId)
        preState.job.cancel()
        val progress = if (preState is Running) preState.progress else null
        NotificationUtil.updateNotification(
            notificationId = notificationId,
            title = viewState.title,
            text = appContext.getString(R.string.status_paused),
        )
        downloadState =
            DownloadState.Paused(action = preState.action, progress = progress, reason = reason)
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
                val res = YtDlpProcess.stop(preState.taskId)
                preState.job.cancel()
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
        scope
            .launch(ytDlpDispatcher) {
                // Same unthrottled-callback hazard as Task.download() (see
                // PROGRESS_UI_UPDATE_THROTTLE_MS/PROGRESS_NOTIFICATION_THROTTLE_MS comment
                // above): custom-command execution's yt-dlp process emits progress lines just
                // as frequently, so this closure needs its own local throttling state too —
                // otherwise the drawer-unresponsive-during-download bug reappears whenever a
                // Custom Command template task is running instead of a normal download.
                var lastUiUpdateAtMs = 0L
                var lastNotifiedAtMs = 0L
                var lastNotifiedProgress = -1
                App.librariesReady.join()
                DownloadUtil.executeCustomCommandTask(url, id, template, preferences) {
                        progressPercentage,
                        _,
                        text ->
                        val progress = progressPercentage / 100f
                        val progressInt = progressPercentage.toInt()
                        val now = System.currentTimeMillis()
                        when (val preState = downloadState) {
                            is Running -> {
                                if (now - lastUiUpdateAtMs >= PROGRESS_UI_UPDATE_THROTTLE_MS) {
                                    lastUiUpdateAtMs = now
                                    updateRunning { it.copy(progress = progress, progressText = text) }
                                }
                                if (progressInt != lastNotifiedProgress &&
                                    now - lastNotifiedAtMs >= PROGRESS_NOTIFICATION_THROTTLE_MS
                                ) {
                                    lastNotifiedAtMs = now
                                    lastNotifiedProgress = progressInt
                                    NotificationUtil.makeNotificationForCustomCommand(
                                        notificationId = notificationId,
                                        taskId = id,
                                        progress = progressInt,
                                        templateName = template.name,
                                        taskUrl = url,
                                        text = text,
                                    )
                                }
                            }
                            else -> {}
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException) {
                            return@onFailure
                        }
                        downloadState = Error(throwable = throwable, action = Download)
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = throwable.message ?: "Unknown error",
                        )
                    }
                    .onSuccess {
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
            .also { downloadState = Running(job = it, taskId = id) }
    }
}
