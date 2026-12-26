package com.junkfood.seal.ui.page.videolist

import android.content.Context
import android.net.Uri
import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.junkfood.seal.R
import com.junkfood.seal.database.backup.BackupUtil
import com.junkfood.seal.database.backup.BackupUtil.decodeToBackup
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil.getFileSize
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "VideoListViewModel"

class VideoListViewModel : ViewModel() {

    private val mutableStateFlow = MutableStateFlow(VideoListViewState())
    val stateFlow = mutableStateFlow.asStateFlow()
    private val viewState
        get() = stateFlow.value

    private val _mediaInfoFlow = DatabaseUtil.getVisibleDownloadHistoryFlow()

    val videoListFlow: Flow<List<DownloadedVideoInfo>> =
        _mediaInfoFlow.map { it.reversed().sortedBy { info -> info.filterByType() } }

    val searchedVideoListFlow =
        videoListFlow.combine(stateFlow) { list, state ->
            if (!state.isSearching || state.searchText.isBlank()) list
            else
                list.filter {
                    state.searchText.let { text ->
                        with(it) {
                            videoTitle.contains(text, ignoreCase = true) ||
                                videoAuthor.contains(text, ignoreCase = true) ||
                                extractor.contains(text, ignoreCase = true) ||
                                videoPath.contains(text, ignoreCase = true)
                        }
                    }
                }
        }

    // From the whole list, so the site chips stay the same while the user types a search.
    val filterSetFlow =
        videoListFlow.map { infoList ->
            mutableSetOf<String>().apply { infoList.forEach { this.add(it.extractor) } }
        }

    val fileSizeMapFlow =
        videoListFlow
            // Skip filesystem reads when only non-path fields changed (e.g. title edits).
            .distinctUntilChanged { old, new ->
                old.size == new.size && old.zip(new).all { (o, n) -> o.id == n.id && o.videoPath == n.videoPath }
            }
            .map { list -> list.associate { it.id to it.videoPath.getFileSize() } }
            .flowOn(Dispatchers.IO)  // applies to both the upstream DB query and the map above

    fun clickVideoFilter() {
        if (mutableStateFlow.value.videoFilter)
            mutableStateFlow.update { it.copy(videoFilter = false) }
        else mutableStateFlow.update { it.copy(videoFilter = true, audioFilter = false) }
    }

    fun clickAudioFilter() {
        if (mutableStateFlow.value.audioFilter)
            mutableStateFlow.update { it.copy(audioFilter = false) }
        else mutableStateFlow.update { it.copy(audioFilter = true, videoFilter = false) }
    }

    fun clickExtractorFilter(extractor: String) {
        mutableStateFlow.update {
            it.copy(activeExtractor = if (it.activeExtractor == extractor) null else extractor)
        }
    }

    fun toggleSearch(isSearching: Boolean = !viewState.isSearching) {
        mutableStateFlow.update { it.copy(isSearching = isSearching, searchText = "") }
    }

    /** The next visit shows everything again. */
    fun clearFilters() {
        mutableStateFlow.value = VideoListViewState()
    }

    fun updateSearchText(text: String) {
        mutableStateFlow.update { it.copy(searchText = text) }
    }

    fun deleteDownloadHistory(infoList: List<DownloadedVideoInfo>, deleteFile: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            DatabaseUtil.deleteInfoList(infoList = infoList, deleteFile = deleteFile)
        }
    }

    fun hideItem(info: DownloadedVideoInfo) {
        viewModelScope.launch(Dispatchers.IO) {
            DatabaseUtil.hideItem(info)
        }
    }

    /** Writes the history items with these [ids] to [uri]. Shows a message when that fails. */
    fun exportBackupToUri(
        context: Context,
        uri: Uri,
        ids: IntArray,
        type: BackupUtil.BackupType,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                    val idSet = ids.toSet()
                    val text = videoListFlow.first().filter { it.id in idSet }.backupToString(type)
                    checkNotNull(context.contentResolver.openOutputStream(uri)).use {
                        it.write(text.toByteArray())
                    }
                }
                .onFailure { context.makeToast(R.string.export_failed) }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri, onComplete: suspend (Int) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            var res = 0
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText().let {
                    res = importBackupFromText(it)
                }
            }
            withContext(Dispatchers.Main) { onComplete(res) }
        }
    }

    fun importBackupFromText(string: String, onComplete: suspend (Int) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = importBackupFromText(string)
            withContext(Dispatchers.Main) { onComplete(res) }
        }
    }

    private suspend fun importBackupFromText(string: String): Int {
        string.decodeToBackup().onSuccess {
            return DatabaseUtil.importBackup(
                backup = it,
                types = setOf(BackupUtil.BackupType.DownloadHistory),
            )
        }
        return 0
    }

    fun showImportedSnackbar(hostState: SnackbarHostState, context: Context, importedCount: Int) {
        viewModelScope.launch(Dispatchers.Main) {
            hostState.showSnackbar(
                message =
                    context
                        .getString(R.string.download_history_imported)
                        .format(
                            context.resources
                                .getQuantityString(R.plurals.item_count, importedCount)
                                .format(importedCount)
                        )
            )
        }
    }

    data class VideoListViewState(
        val activeExtractor: String? = null,
        val videoFilter: Boolean = false,
        val audioFilter: Boolean = false,
        val isSearching: Boolean = false,
        val searchText: String = "",
    )
}
