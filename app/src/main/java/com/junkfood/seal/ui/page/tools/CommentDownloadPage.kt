package com.junkfood.seal.ui.page.tools

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SegmentedChoice
import com.junkfood.seal.ui.component.SingleSelectChip
import com.junkfood.seal.ui.theme.sealColors
import org.koin.androidx.compose.koinViewModel

/** How many of the new comments the page shows. The rest is on the page of the saved entry. */
private const val COMMENT_PREVIEW_LIMIT = 10

/** Reads the comments of a YouTube video, and keeps them. */
@Composable
fun CommentDownloadPage(
    onNavigateBack: () -> Unit,
    onNavigateToDetail: (Int) -> Unit,
    viewModel: CommentDownloadViewModel = koinViewModel(),
) {
    val state by viewModel.viewStateFlow.collectAsStateWithLifecycle()
    val savedCommentSets by viewModel.savedCommentSetsFlow.collectAsStateWithLifecycle()
    val savedEntriesState = rememberSavedEntriesState(isEmpty = savedCommentSets.isEmpty())

    // These go through all comments, so not again for every letter of the link.
    val topLevelCount = remember(state.comments) { state.topLevelCount }
    val replyCount = remember(state.comments) { state.replyCount }
    val shownComments =
        remember(state.comments, state.showRepliesOnly) { state.filteredComments }

    SealPage(
        title = stringResource(R.string.tool_comments),
        modifier = Modifier.imePadding(),
        onNavigateBack = onNavigateBack,
    ) {
        item(key = "link") {
            ToolLinkField(
                url = state.url,
                onUrlChange = viewModel::updateUrl,
                onGo = { if (!state.isLoading) viewModel.fetchComments() },
            )
        }
        state.errorMessage?.let {
            item(key = "error") { ToolError(it, Modifier.animateItem()) }
        }
        item(key = "limit") {
            ToolOption(stringResource(R.string.fetch_limit)) {
                SegmentedChoice(
                    options = CommentFetchLimit.entries,
                    selected = state.fetchLimit,
                    label = {
                        if (it == CommentFetchLimit.ALL) stringResource(R.string.all)
                        else it.count.toString()
                    },
                    onSelect = viewModel::updateFetchLimit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item(key = "order") {
            ToolOption(stringResource(R.string.comment_order)) {
                SegmentedChoice(
                    options = listOf(true, false),
                    selected = state.sortByTop,
                    label = { isTop ->
                        stringResource(if (isTop) R.string.sort_by_top else R.string.sort_by_newest)
                    },
                    onSelect = viewModel::updateSortByTop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item(key = "fetch") {
            FetchButton(
                text = stringResource(R.string.fetch_comments),
                loadingText = stringResource(R.string.fetching_comments),
                isLoading = state.isLoading,
                onFetch = viewModel::fetchComments,
                onCancel = viewModel::cancelFetch,
            )
        }

        if (state.hasResult) {
            item(key = "result") {
                VideoRow(
                    thumbnailUrl = state.thumbnailUrl,
                    title = state.videoTitle.orEmpty(),
                    modifier = Modifier.animateItem(),
                    trailing = { ClearButton(viewModel::clearResult) },
                ) {
                    state.uploader?.takeIf { it.isNotBlank() }?.let { MetaLine(it) }
                    MetaLine(
                        commentCountText(topLevelCount) +
                            " · " +
                            pluralStringResource(R.plurals.reply_count, replyCount, replyCount)
                    )
                    if (state.isSaved) {
                        MetaLine(
                            stringResource(R.string.saved),
                            color = MaterialTheme.sealColors.success,
                        )
                    }
                }
            }
            if (replyCount > 0) {
                item(key = "replies only") {
                    SingleSelectChip(
                        selected = state.showRepliesOnly,
                        onClick = viewModel::toggleShowRepliesOnly,
                        label = { Text(stringResource(R.string.show_replies_only)) },
                        modifier = Modifier.animateItem().padding(horizontal = PageMargin),
                    )
                }
            }
            if (shownComments.isEmpty()) {
                item(key = "no comments") {
                    ResultNote(stringResource(R.string.no_comments_available))
                }
            }
            items(shownComments.take(COMMENT_PREVIEW_LIMIT)) { CommentRow(it) }
            val hiddenCount = shownComments.size - COMMENT_PREVIEW_LIMIT
            if (hiddenCount > 0) {
                item(key = "more comments") {
                    ResultNote(stringResource(R.string.more_comments_export_hint, hiddenCount))
                }
            }
        }

        savedEntries(
            entries = savedCommentSets,
            state = savedEntriesState,
            titleId = R.string.saved_comment_sets,
            emptyTextId = R.string.no_saved_comments,
            emptyHintId = R.string.no_saved_comments_desc,
            idOf = { it.id },
            onOpen = onNavigateToDetail,
        ) { commentSet ->
            SavedEntry(
                thumbnailUrl = commentSet.thumbnailUrl,
                title = commentSet.videoTitle,
                meta =
                    listOf(commentSet.uploader, commentCountText(commentSet.commentCount))
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                url = commentSet.videoUrl,
            )
        }
    }

    DeleteSavedEntriesDialog(
        state = savedEntriesState,
        titleId = R.string.delete_saved_comments,
        textId = R.plurals.delete_saved_comments_msg,
        onDelete = viewModel::deleteSavedCommentSets,
    )
}

@Composable
private fun commentCountText(count: Int): String =
    pluralStringResource(R.plurals.comment_count, count, count)

@Composable
private fun ResultNote(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
