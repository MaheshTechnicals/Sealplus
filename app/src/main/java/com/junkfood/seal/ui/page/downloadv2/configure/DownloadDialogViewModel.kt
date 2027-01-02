package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.util.CONFIGURE
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.hasSubtitles
import com.junkfood.seal.util.PlaylistResult
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.YoutubeDLInfo
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.YtDlpProcess
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

private const val TAG = "DownloadDialogViewModel"

class DownloadDialogViewModel(private val downloader: DownloaderV2) : ViewModel() {

    sealed interface SelectionState {
        data object Idle : SelectionState

        /** @property type what the user wanted before it turned out to be a playlist */
        data class PlaylistSelection(
            val result: PlaylistResult,
            val type: DownloadType = DownloadType.Video,
        ) : SelectionState

        data class FormatSelection(val info: VideoInfo, val audioOnly: Boolean) : SelectionState

        data class SubtitleSelection(val info: VideoInfo) : SelectionState

        data class SongSelection(
            val info: VideoInfo,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : SelectionState
    }

    sealed interface SheetState {
        /** @property type what the link is for, or null if the user has not said it yet */
        data class InputUrl(val type: DownloadType? = null) : SheetState

        /** @property type the one to start with, or null for the one that was used last */
        data class Configure(val urlList: List<String>, val type: DownloadType? = null) : SheetState

        data class Loading(val taskKey: String, val job: Job) : SheetState

        data class Error(val action: Action, val throwable: Throwable) : SheetState
    }

    sealed interface SheetValue {
        data object Expanded : SheetValue

        data object Hidden : SheetValue
    }

    sealed interface Action {
        data object HideSheet : Action

        data class ShowSheet(
            val urlList: List<String>? = null,
            val type: DownloadType? = null,
        ) : Action

        data class ProceedWithURLs(val urlList: List<String>) : Action

        data object Reset : Action

        data class FetchPlaylist(
            val url: String,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data class FetchFormats(
            val url: String,
            val audioOnly: Boolean,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        /** The preset decides about the format, the user about the names and the cover. */
        data class EditSong(
            val url: String,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data class DownloadWithPreset(
            val urlList: List<String>,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data class RunCommand(
            val url: String,
            val template: CommandTemplate,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data object Cancel : Action

        /** The user looks at the options for this link. It can be read in the meantime. */
        data class ReadEarly(
            val url: String,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action
    }

    private var earlyUrl: String? = null

    /** What the open sheet was opened for. Kept while the user enters the link. */
    private var requestedType: DownloadType? = null

    private val mSelectionStateFlow: MutableStateFlow<SelectionState> =
        MutableStateFlow(SelectionState.Idle)
    private val mSheetStateFlow: MutableStateFlow<SheetState> =
        MutableStateFlow(SheetState.InputUrl())
    private val mSheetValueFlow: MutableStateFlow<SheetValue> = MutableStateFlow(SheetValue.Hidden)
    private val mSharedUrlFlow: MutableStateFlow<String> = MutableStateFlow("")
    private val mBrowserUrlFlow: MutableStateFlow<String> = MutableStateFlow("")

    val selectionStateFlow = mSelectionStateFlow.asStateFlow()
    val sheetStateFlow = mSheetStateFlow.asStateFlow()
    val sheetValueFlow = mSheetValueFlow.asStateFlow()
    val sharedUrlFlow = mSharedUrlFlow.asStateFlow()

    /** A link that the user wants to see in the browser of the app. Empty when there is none. */
    val browserUrlFlow = mBrowserUrlFlow.asStateFlow()

    /**
     * Starts a download for [urlList]. Opens the configure sheet only when the
     * "Configure before download" preference is on; otherwise downloads right away
     * with the saved preferences.
     *
     * @return false if the download was refused. The user has already seen the reason.
     */
    fun startDownload(urlList: List<String>): Boolean {
        if (CONFIGURE.getBoolean()) {
            showDialog(Action.ShowSheet(urlList))
            return true
        }
        return downloadWithPreset(
            urlList = urlList,
            preferences = DownloadUtil.DownloadPreferences.createFromPreferences(),
        )
    }

    fun setSharedUrl(url: String) {
        mSharedUrlFlow.update { url }
    }

    fun consumeSharedUrl() {
        mSharedUrlFlow.update { "" }
    }

    fun openInBrowser(url: String) {
        // An open sheet would bring the app back to Home.
        postAction(Action.HideSheet)
        mBrowserUrlFlow.update { url }
    }

    fun consumeBrowserUrl() {
        mBrowserUrlFlow.update { "" }
    }

    private val sheetState
        get() = sheetStateFlow.value

    fun postAction(action: Action) {
        // The sheet can still be tapped while it slides out. That must not download twice.
        val startsDownload = action is Action.DownloadWithPreset || action is Action.RunCommand
        if (startsDownload && sheetValueFlow.value == SheetValue.Hidden) return
        with(action) {
            when (this) {
                is Action.ProceedWithURLs -> proceedWithUrls(this)
                is Action.FetchFormats -> fetchFormat(this)
                is Action.FetchPlaylist -> fetchPlaylist(this)
                is Action.EditSong -> editSong(this)
                is Action.DownloadWithPreset -> downloadWithPreset(urlList, preferences)
                is Action.RunCommand -> runCommand(url, template, preferences)
                Action.HideSheet -> {
                    stopReadingEarly()
                    hideDialog()
                }
                is Action.ReadEarly -> readEarly(url, preferences)
                is Action.ShowSheet -> showDialog(this)
                Action.Cancel -> cancel()
                Action.Reset -> resetSelectionState()
            }
        }
    }

    private fun readEarly(url: String, preferences: DownloadUtil.DownloadPreferences) {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) return
        earlyUrl = url
        // Not in the scope of this view model: a task can still wait for it when the sheet is gone.
        App.applicationScope.launch(Dispatchers.IO) {
            // Only to save time. An error is shown when the user really wants the video.
            runCatching { DownloadUtil.prefetchVideoInfo(url, preferences) }
        }
    }

    private fun stopReadingEarly() {
        val url = earlyUrl ?: return
        earlyUrl = null
        App.applicationScope.launch(Dispatchers.IO) { DownloadUtil.cancelPrefetch(url) }
    }

    private fun proceedWithUrls(action: Action.ProceedWithURLs) {
        // Check network availability before proceeding
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            val message = PreferenceUtil.getNetworkErrorMessage()
            App.context.makeToast(message)
            return
        }
        mSheetStateFlow.update { SheetState.Configure(action.urlList, requestedType) }
    }

    private fun fetchPlaylist(action: Action.FetchPlaylist) {
        val (url, preferences) = action
        val taskKey = "FetchPlaylist_$url"
        fetch(action, url, preferences, taskKey) {
            DownloadUtil.getPlaylistOrVideoInfo(
                playlistURL = url,
                downloadPreferences = preferences,
                taskKey = taskKey,
            )
        }
    }

    private fun fetchFormat(action: Action.FetchFormats) {
        val (url, audioOnly) = action
        val preferences = action.preferences.copy(extractAudio = audioOnly)
        val taskKey = "FetchFormat_$url"
        fetch(action, url, preferences, taskKey) {
            DownloadUtil.fetchVideoInfoFromUrl(
                url = url,
                preferences = preferences,
                taskKey = taskKey,
            )
        }
    }

    private fun editSong(action: Action.EditSong) {
        val (url, preferences) = action
        val taskKey = "EditSong_$url"
        fetch(action, url, preferences, taskKey) {
            DownloadUtil.fetchVideoInfoFromUrl(url = url, preferences = preferences, taskKey = taskKey)
        }
    }

    /** Shows the loading page while [block] runs, then opens the page for its result. */
    private fun fetch(
        action: Action,
        url: String,
        preferences: DownloadUtil.DownloadPreferences,
        taskKey: String,
        block: () -> Result<YoutubeDLInfo>,
    ) {
        // Check network availability before fetching
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            val message = PreferenceUtil.getNetworkErrorMessage()
            App.context.makeToast(message)
            return
        }

        cancel()
        val job =
            viewModelScope.launch {
                // Interruptible, so that canceling also stops a fetch whose process has not
                // started yet. cancel() cannot find that one by its key.
                val result = runInterruptible(Dispatchers.IO) { block() }
                // The user may have closed the sheet or opened another link by now.
                if ((sheetState as? SheetState.Loading)?.job != coroutineContext[Job]) return@launch
                result
                    .onSuccess { info -> onInfoFetched(action, url, preferences, info) }
                    .onFailure { th ->
                        if (th !is YoutubeDL.CanceledException && th !is CancellationException) {
                            mSheetStateFlow.update { SheetState.Error(action, throwable = th) }
                        }
                    }
            }
        mSheetStateFlow.update { SheetState.Loading(taskKey = taskKey, job = job) }
    }

    private fun onInfoFetched(
        action: Action,
        url: String,
        preferences: DownloadUtil.DownloadPreferences,
        info: YoutubeDLInfo,
    ) {
        val audioOnly = preferences.extractAudio
        val type =
            when {
                preferences.subtitlesOnly -> DownloadType.Subtitles
                audioOnly -> DownloadType.Audio
                else -> DownloadType.Video
            }
        when (info) {
            is PlaylistResult ->
                if (info.entries.isNullOrEmpty()) {
                    val message = App.context.getString(R.string.empty_list)
                    mSheetStateFlow.update {
                        SheetState.Error(Action.FetchPlaylist(url, preferences), Throwable(message))
                    }
                } else {
                    showSelection(SelectionState.PlaylistSelection(info, type))
                }

            is VideoInfo ->
                when {
                    info.type == "playlist" ->
                        fetchPlaylist(Action.FetchPlaylist(url, preferences))

                    action is Action.EditSong ->
                        showSelection(SelectionState.SongSelection(info, preferences))

                    preferences.subtitlesOnly && !info.hasSubtitles ->
                        mSheetStateFlow.update {
                            SheetState.Error(
                                Action.FetchFormats(url, audioOnly = false, preferences),
                                Throwable(App.context.getString(R.string.no_subtitles)),
                            )
                        }

                    preferences.subtitlesOnly -> showSelection(SelectionState.SubtitleSelection(info))

                    !info.formats.isNullOrEmpty() || info.suggestedFormats().isNotEmpty() ->
                        showSelection(SelectionState.FormatSelection(info, audioOnly = audioOnly))

                    // One video in several parts has no formats to choose from.
                    else -> downloadWithPreset(listOf(url), preferences)
                }
        }
    }

    private fun showSelection(state: SelectionState) {
        mSelectionStateFlow.update { state }
        // The sheet keeps its loading page while it slides out.
        mSheetValueFlow.update { SheetValue.Hidden }
    }

    private fun downloadWithPreset(
        urlList: List<String>,
        preferences: DownloadUtil.DownloadPreferences,
    ): Boolean {
        // Check network availability based on user's network type restriction
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            val message = PreferenceUtil.getNetworkErrorMessage()
            App.context.makeToast(message)
            return false
        }
        
        downloader.enqueueUrls(urlList, preferences)
        // The task uses what is being read.
        earlyUrl = null
        hideDialog()
        return true
    }

    private fun runCommand(
        url: String,
        template: CommandTemplate,
        preferences: DownloadUtil.DownloadPreferences,
    ) {
        // Check network availability for custom commands too
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            val message = PreferenceUtil.getNetworkErrorMessage()
            App.context.makeToast(message)
            return
        }
        
        val task =
            Task(
                url = url,
                type = Task.TypeInfo.CustomCommand(template = template),
                preferences = preferences,
            )
        downloader.enqueue(task)
        hideDialog()
    }

    private fun hideDialog() {
        mSheetValueFlow.update { SheetValue.Hidden }
        when (sheetState) {
            is SheetState.Loading -> {
                cancel()
            }

            else -> {}
        }
    }

    private fun showDialog(action: Action.ShowSheet) {
        // A second link can arrive while the first one is still loading.
        cancel()
        requestedType = action.type
        val urlList = action.urlList
        if (earlyUrl != urlList?.singleOrNull()) stopReadingEarly()
        if (!urlList.isNullOrEmpty()) {
            mSheetStateFlow.update { SheetState.Configure(urlList, requestedType) }
        } else {
            mSheetStateFlow.update { SheetState.InputUrl(requestedType) }
        }
        mSheetValueFlow.update { SheetValue.Expanded }
    }

    private fun cancel(): Boolean {
        return when (val state = sheetState) {
            is SheetState.Loading -> {
                val res = YtDlpProcess.stop(state.taskKey)
                state.job.cancel()
                return res
            }
            else -> false
        }
    }

    private fun resetSelectionState() {
        mSelectionStateFlow.update { SelectionState.Idle }
    }
}
