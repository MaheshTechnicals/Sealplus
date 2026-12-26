package com.junkfood.seal.ui.page.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.SavedCommentSet
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.util.Comment
import com.junkfood.seal.util.CommentExportUtil
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Android refuses clipboard text of about 1 MB, and each character takes two bytes there. */
private const val MAX_COPY_LENGTH = 200_000

/** The saved comments of one video, to read, to copy and to export. */
@Composable
fun CommentDetailPage(commentSetId: Int, onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val export = rememberFileExport()

    var commentSet by remember { mutableStateOf<SavedCommentSet?>(null) }
    // SavedCommentSet.comments decodes the whole JSON on every call, so the result is kept here.
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(commentSetId) {
        isLoading = true
        val loaded = DatabaseUtil.getSavedCommentSetById(commentSetId)
        comments = withContext(Dispatchers.Default) { loaded?.comments.orEmpty() }
        commentSet = loaded
        isLoading = false
    }

    fun copyComments() {
        val replyMark = context.getString(R.string.comment_reply_mark)
        scope.launch {
            val allText =
                withContext(Dispatchers.Default) {
                    comments.joinToString("\n\n") { comment ->
                        val author =
                            if (comment.isReply) "${comment.author} $replyMark" else comment.author
                        "$author: ${comment.text}"
                    }
                }
            val isCopied =
                allText.length <= MAX_COPY_LENGTH &&
                    runCatching { clipboardManager.setText(AnnotatedString(allText)) }.isSuccess
            context.makeToast(
                if (isCopied) R.string.comments_copied else R.string.comments_too_long_to_copy
            )
        }
    }

    SealPage(
        title = stringResource(R.string.tool_comments),
        onNavigateBack = onNavigateBack,
        actions = {
            commentSet?.videoUrl?.takeIf { it.isNotBlank() }?.let { ShareLinkButton(it) }
        },
    ) {
        val current = commentSet
        if (current == null) {
            if (!isLoading) {
                item {
                    EmptyState(
                        text = stringResource(R.string.no_saved_comments),
                        modifier = Modifier.padding(top = 40.dp),
                    )
                }
            }
            return@SealPage
        }

        item {
            VideoHeader(
                thumbnailUrl = current.thumbnailUrl,
                title = current.videoTitle,
                meta = current.uploader,
            )
        }

        // Above the comments: there can be thousands of them.
        item {
            ExportSection(
                export = export,
                types =
                    listOf(
                        ExportType("TXT", R.string.export_as_txt) {
                            CommentExportUtil.exportAsTxt(current)
                        },
                        ExportType("CSV", R.string.export_as_csv) {
                            CommentExportUtil.exportAsCsv(current)
                        },
                        ExportType("JSON", R.string.export_as_json) {
                            CommentExportUtil.exportAsJson(current)
                        },
                    ),
            )
        }

        item {
            SectionHeader(
                text = stringResource(R.string.tool_comments),
                modifier = Modifier.padding(top = 16.dp),
                count = current.commentCount,
            ) {
                if (comments.isNotEmpty()) {
                    CopyButton(stringResource(R.string.copy)) { copyComments() }
                }
            }
            if (comments.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_comments_available),
                    modifier = Modifier.padding(horizontal = PageMargin),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(comments) { CommentRow(it) }
    }
}

/** What somebody wrote below a video. A reply starts further inside. */
@Composable
internal fun CommentRow(comment: Comment, modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    start = if (comment.isReply) PageMargin + 20.dp else PageMargin,
                    end = PageMargin,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = comment.author,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (comment.authorIsVerified) {
                Icon(
                    imageVector = Icons.Outlined.Verified,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp).size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (comment.authorIsUploader) {
                Text(
                    text = " · " + stringResource(R.string.creator_badge),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
        Text(text = comment.text, style = MaterialTheme.typography.bodyMedium)
        comment.likeCount?.takeIf { it > 0 }?.let { likes ->
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ThumbUp,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp).size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MetaLine(likes.toString())
            }
        }
    }
}
