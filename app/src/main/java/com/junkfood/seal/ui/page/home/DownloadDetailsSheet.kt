package com.junkfood.seal.ui.page.home

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.junkfood.seal.R
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.shortSizeText
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything that is known about a finished download. */
data class DownloadDetails(
    val title: String,
    val thumbnailUrl: String?,
    val path: String?,
    val url: String,
    val creator: String,
    val site: String,
)

fun Task.toDetails(state: Task.State) =
    DownloadDetails(
        title = state.viewState.title,
        thumbnailUrl = state.viewState.thumbnailUrl ?: state.videoInfo?.thumbnail,
        path = (state.downloadState as? Task.DownloadState.Completed)?.filePath,
        url = state.viewState.url,
        creator = state.viewState.uploader,
        site = state.viewState.extractorKey,
    )

/** What is known about a download that has just finished. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDetailsSheet(details: DownloadDetails, onDismiss: () -> Unit) {
    SealModalBottomSheet(onDismissRequest = onDismiss, contentPadding = PaddingValues()) {
        DetailsPage(details)
    }
}

@Composable
private fun DetailsPage(details: DownloadDetails) {
    val context = LocalContext.current
    val facts by
        produceState<FileFacts?>(initialValue = null, details.path) {
            value =
                withContext(Dispatchers.IO) { details.path?.let { readFileFacts(context, it) } }
                    ?.takeIf { it != FileFacts.Missing }
        }
    val resolution by
        produceState<String?>(initialValue = null, details.path) {
            value = withContext(Dispatchers.IO) { details.path?.let { readResolution(context, it) } }
        }
    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        item {
            Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                if (!details.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = details.thumbnailUrl,
                        contentDescription = null,
                        modifier =
                            Modifier.fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentScale = ContentScale.Crop,
                    )
                }
                Text(
                    text = details.title,
                    modifier = Modifier.padding(top = 16.dp),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val source =
                    listOf(details.creator, details.site).filter { it.isNotBlank() && it != "null" }
                if (source.isNotEmpty()) {
                    Text(
                        text = source.joinToString(" · "),
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        val rows =
            listOfNotNull(
                details.path?.let(::fileTypeOf)?.let { R.string.file_format to it },
                resolution?.let { R.string.resolution to it },
                facts?.let { R.string.file_size to shortSizeText(context, it.sizeBytes) },
                facts?.let { R.string.download_date to dateText(it.lastModified) },
            )
        items(rows.size) { DetailRow(stringResource(rows[it].first), rows[it].second) }
        details.path?.let { path -> item { DetailRow(stringResource(R.string.file_path), path, canCopy = true) } }
        item { DetailRow(stringResource(R.string.source_url), details.url, canCopy = true) }
    }
}

/** One fact about a file. A tap copies [value] when [canCopy] is set. */
@Composable
internal fun DetailRow(label: String, value: String, canCopy: Boolean = false) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = PageMargin),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(
                    if (!canCopy) Modifier
                    else
                        Modifier.clickable {
                            clipboard.setText(AnnotatedString(value))
                            context.makeToast(R.string.copied)
                        }
                )
                .heightIn(min = 44.dp)
                .padding(horizontal = PageMargin, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.width(124.dp).padding(end = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (canCopy) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.copy),
                modifier = Modifier.padding(start = 12.dp).size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun dateText(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** "1920 × 1080", or null for a file without a picture. Call off the main thread. */
private fun readResolution(context: Context, path: String): String? {
    val retriever = MediaMetadataRetriever()
    return try {
        if (path.startsWith("content://")) retriever.setDataSource(context, Uri.parse(path))
        else retriever.setDataSource(path)
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        if (width != null && height != null) "$width × $height" else null
    } catch (e: Exception) {
        null
    } finally {
        // Older phones do not have close().
        retriever.release()
    }
}
