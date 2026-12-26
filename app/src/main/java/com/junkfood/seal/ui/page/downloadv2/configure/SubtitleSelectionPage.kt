package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.ui.component.FormatVideoPreview
import com.junkfood.seal.ui.component.SealSearchBar
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.util.AUTO_SUBTITLE
import com.junkfood.seal.util.CONVERT_ASS
import com.junkfood.seal.util.CONVERT_LRC
import com.junkfood.seal.util.CONVERT_SRT
import com.junkfood.seal.util.CONVERT_SUBTITLE
import com.junkfood.seal.util.CONVERT_VTT
import com.junkfood.seal.util.LIVE_CHAT
import com.junkfood.seal.util.NOT_CONVERT
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.SUBTITLE_LANGUAGE
import com.junkfood.seal.util.SubtitleFormat
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.subtitleName
import com.junkfood.seal.util.subtitlesToDownload
import com.junkfood.seal.util.toHttpsUrl
import kotlin.math.roundToInt
import org.koin.compose.koinInject

private val fileTypes = listOf(NOT_CONVERT, CONVERT_SRT, CONVERT_VTT, CONVERT_ASS, CONVERT_LRC)

/** Lists every language that [videoInfo] has, for a download of the subtitles without the video. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleSelectionPage(
    videoInfo: VideoInfo,
    downloader: DownloaderV2 = koinInject(),
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    val suggested =
        remember(videoInfo) {
            videoInfo.subtitlesToDownload(SUBTITLE_LANGUAGE.getString(), AUTO_SUBTITLE.getBoolean())
        }
    val selected = remember { mutableStateListOf<String>().apply { addAll(suggested) } }
    // What is already ticked comes first, so that nobody has to look for it.
    val written =
        remember(videoInfo) {
            (videoInfo.subtitles - LIVE_CHAT)
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<SubtitleFormat>>> { it.key in suggested }
                        .thenBy { subtitleName(it.key, it.value) }
                )
                .associate { it.toPair() }
        }
    // Then the language of the video, before its many translations.
    val captions =
        remember(videoInfo) {
            (videoInfo.automaticCaptions - LIVE_CHAT - written.keys)
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<SubtitleFormat>>> { it.key in suggested }
                        .thenByDescending { it.key.endsWith("-orig") }
                )
                .associate { it.toPair() }
        }
    var fileType by remember { mutableStateOf(CONVERT_SUBTITLE.getInt()) }
    var searchText by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }
    var isRenaming by remember { mutableStateOf(false) }
    // The page can still be tapped while it slides out.
    var isEnqueued by remember { mutableStateOf(false) }

    fun toggle(code: String) {
        if (!selected.remove(code)) selected.add(code)
    }

    fun download() {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            context.makeToast(PreferenceUtil.getNetworkErrorMessage())
            return
        }
        if (isEnqueued || selected.isEmpty()) return
        isEnqueued = true
        downloader.enqueue(TaskFactory.createForSubtitles(videoInfo, selected.toList(), newTitle))
        onNavigateBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.subtitle),
                        style =
                            MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.close))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
            )
        },
        floatingActionButton = {
            GradientExtendedFab(
                modifier = Modifier.padding(12.dp),
                expanded = true,
                enabled = selected.isNotEmpty(),
                onClick = ::download,
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                },
                text = {
                    val text = stringResource(R.string.start_download)
                    Text(if (selected.size > 1) "$text (${selected.size})" else text)
                },
            )
        },
        floatingActionButtonPosition = FabPosition.End,
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.padding(paddingValues),
            // The last language can be scrolled above the download button.
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
        ) {
            item {
                FormatVideoPreview(
                    title = newTitle.ifEmpty { videoInfo.title },
                    author = videoInfo.run { uploader ?: channel ?: uploaderId.toString() },
                    thumbnailUrl = videoInfo.thumbnail.toHttpsUrl(),
                    duration = (videoInfo.duration ?: .0).roundToInt(),
                    isSplittingVideo = false,
                    isClippingVideo = false,
                    onRename = { isRenaming = true },
                    onOpenThumbnail = {
                        videoInfo.thumbnail
                            .toHttpsUrl()
                            .takeIf { it.isNotBlank() }
                            ?.let { uriHandler.openUri(it) }
                    },
                )
            }
            item {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    FormatSectionHeader(text = stringResource(R.string.subtitles_file_type))
                    Row(
                        modifier =
                            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        fileTypes.forEach { type ->
                            VideoFilterChip(
                                selected = fileType == type,
                                onClick = {
                                    fileType = type
                                    CONVERT_SUBTITLE.updateInt(type)
                                },
                                label = PreferenceStrings.getSubtitleFileType(type),
                            )
                        }
                    }
                    if (written.size + captions.size > 8) {
                        SealSearchBar(
                            text = searchText,
                            placeholderText = stringResource(R.string.search_in_subtitles),
                            autoFocus = false,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            searchText = it
                        }
                    }
                }
            }
            languages(R.string.subtitle, written.filterWithSearchText(searchText), selected, ::toggle)
            languages(R.string.auto_subtitle, captions.filterWithSearchText(searchText), selected, ::toggle)
        }
    }
    if (isRenaming) {
        RenameDialog(
            initialValue = newTitle.ifEmpty { videoInfo.title },
            onDismissRequest = { isRenaming = false },
        ) {
            newTitle = it
        }
    }
}

private fun LazyListScope.languages(
    title: Int,
    subtitles: Map<String, List<SubtitleFormat>>,
    selected: List<String>,
    onToggle: (String) -> Unit,
) {
    if (subtitles.isEmpty()) return
    item(key = title) { FormatSectionHeader(text = stringResource(title), count = subtitles.size) }
    items(subtitles.entries.toList(), key = { it.key }) { (code, formats) ->
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .toggleable(value = code in selected, role = Role.Checkbox) { onToggle(code) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = code in selected, onCheckedChange = null)
            Text(
                text = subtitleName(code, formats),
                modifier = Modifier.weight(1f, fill = false).padding(start = 14.dp, end = 10.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // Next to the name: the download button covers the other end.
            Text(
                text = code,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
