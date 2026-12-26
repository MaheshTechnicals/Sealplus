package com.junkfood.seal.ui.page.tools

import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.VideoInfo
import org.koin.androidx.compose.koinViewModel

/** Reads what YouTube knows about a video, and keeps it. */
@Composable
fun VideoInfoDownloadPage(
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (Int) -> Unit,
    viewModel: VideoInfoDownloadViewModel = koinViewModel(),
) {
    val viewState by viewModel.viewStateFlow.collectAsStateWithLifecycle()
    val savedInfoList by viewModel.savedInfoListFlow.collectAsStateWithLifecycle()
    val savedEntriesState = rememberSavedEntriesState(isEmpty = savedInfoList.isEmpty())

    SealPage(
        title = stringResource(R.string.tool_video_info),
        modifier = Modifier.imePadding(),
        onNavigateBack = onNavigateBack,
    ) {
        item(key = "link") {
            ToolLinkField(
                url = viewState.url,
                onUrlChange = viewModel::updateUrl,
                onGo = { if (!viewState.isLoading) viewModel.fetchInfo() },
            )
        }
        viewState.errorMessage?.let {
            item(key = "error") { ToolError(it, Modifier.animateItem()) }
        }
        item(key = "fetch") {
            FetchButton(
                text = stringResource(R.string.fetch_info),
                loadingText = stringResource(R.string.fetching_info),
                isLoading = viewState.isLoading,
                onFetch = viewModel::fetchInfo,
                onCancel = viewModel::cancelFetch,
            )
        }
        viewState.result?.let { info ->
            item(key = "result") {
                FetchedInfoRow(
                    info = info,
                    isSaved = viewState.isSaved,
                    onDismiss = viewModel::clearResult,
                    modifier = Modifier.animateItem(),
                )
            }
        }

        savedEntries(
            entries = savedInfoList,
            state = savedEntriesState,
            titleId = R.string.saved_video_info,
            emptyTextId = R.string.no_saved_video_info,
            emptyHintId = R.string.no_saved_video_info_desc,
            idOf = { it.id },
            onOpen = onNavigateToDetail,
        ) { info ->
            // Decodes JSON.
            val tagCount = remember(info) { info.tags.size }
            SavedEntry(
                thumbnailUrl = info.thumbnailUrl,
                title = info.title,
                meta =
                    listOfNotNull(info.uploader.ifBlank { null }, tagCountText(tagCount))
                        .joinToString(" · "),
                url = info.videoUrl,
                duration = info.durationString,
            )
        }
    }

    DeleteSavedEntriesDialog(
        state = savedEntriesState,
        titleId = R.string.delete_saved_info,
        textId = R.plurals.delete_saved_info_msg,
        onDelete = viewModel::deleteSavedInfoList,
    )
}

@Composable
private fun tagCountText(count: Int): String? =
    if (count > 0) pluralStringResource(R.plurals.tag_count, count, count) else null

/** What was just read. It is also the first of the saved ones, so it can be closed. */
@Composable
private fun FetchedInfoRow(
    info: VideoInfo,
    isSaved: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VideoRow(
        thumbnailUrl = info.thumbnail,
        title = info.title,
        modifier = modifier,
        duration = info.durationString,
        trailing = { ClearButton(onDismiss) },
    ) {
        val source =
            listOf(info.uploader ?: info.channel.orEmpty()) +
                audienceTexts(info.viewCount ?: -1, info.likeCount ?: -1)
        val sourceText = source.filter { it.isNotBlank() }.joinToString(" · ")
        if (sourceText.isNotEmpty()) MetaLine(sourceText)
        val description =
            stringResource(
                if (info.description.isNullOrBlank()) R.string.no_description_available
                else R.string.description_available
            )
        MetaLine(
            listOfNotNull(description, tagCountText(info.tags?.size ?: 0)).joinToString(" · ")
        )
        if (isSaved) {
            MetaLine(stringResource(R.string.saved), color = MaterialTheme.sealColors.success)
        }
    }
}
