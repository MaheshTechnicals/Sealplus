package com.junkfood.seal.ui.page.tools

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.rememberStoragePermissionRequester
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.makeToast
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The picture of a video, its title, and a line with the rest that is known about it. */
@Composable
internal fun VideoHeader(
    thumbnailUrl: String,
    title: String,
    meta: String,
    onCopyTitle: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        if (thumbnailUrl.isNotBlank()) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                modifier =
                    Modifier.padding(horizontal = PageMargin)
                        .padding(bottom = 6.dp)
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentScale = ContentScale.Crop,
            )
        }
        Row(
            modifier =
                Modifier.padding(
                    start = PageMargin,
                    end = if (onCopyTitle != null) 8.dp else PageMargin,
                )
        ) {
            Column(
                // The first line is next to the middle of the button.
                modifier = Modifier.weight(1f).padding(top = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onCopyTitle != null) {
                CopyButton(stringResource(R.string.copy_title), onCopyTitle)
            }
        }
    }
}

@Composable
internal fun CopyButton(description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = Icons.Outlined.ContentCopy,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Shares the link of the video, not what was saved about it. */
@Composable
internal fun ShareLinkButton(url: String) {
    val context = LocalContext.current
    IconButton(
        onClick = {
            val intent =
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)))
        }
    ) {
        Icon(
            imageVector = Icons.Outlined.Share,
            contentDescription = stringResource(R.string.share),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** A kind of file, what a screen reader says for it, and how to write one. */
internal class ExportType(
    val name: String,
    val descriptionId: Int,
    val write: () -> Result<String>,
)

@Composable
internal fun ExportSection(export: FileExport, types: List<ExportType>) {
    Column(modifier = Modifier.padding(top = 16.dp)) {
        SectionHeader(text = stringResource(R.string.export_backup))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            types.forEach { type ->
                val description = stringResource(type.descriptionId)
                OutlinedButton(
                    onClick = { export.start(type.write) },
                    modifier = Modifier.weight(1f).semantics { contentDescription = description },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(text = type.name, maxLines = 1)
                }
            }
        }
    }
}

/** Writes a file and then offers to share it. */
internal class FileExport(
    private val context: Context,
    private val scope: CoroutineScope,
    private val requestStoragePermission: (onGranted: () -> Unit) -> Unit,
) {
    private var isRunning = false

    /** Does nothing while another file is being written. [write] returns the path of the file. */
    fun start(write: () -> Result<String>) {
        if (isRunning) return
        requestStoragePermission {
            isRunning = true
            scope.launch {
                withContext(Dispatchers.IO) { write() }
                    .onSuccess { share(it) }
                    .onFailure { context.makeToast(R.string.export_failed) }
                isRunning = false
            }
        }
    }

    private fun share(path: String) {
        context.makeToast(R.string.exported_successfully)
        FileUtil.createIntentForSharingFile(path)?.let {
            context.startActivity(Intent.createChooser(it, context.getString(R.string.share)))
        }
    }
}

/** Belongs to the page and not to its buttons, which are gone when the user scrolls down. */
@Composable
internal fun rememberFileExport(): FileExport {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val requestStoragePermission = rememberStoragePermissionRequester()
    return remember(context, requestStoragePermission) {
        FileExport(context, scope, requestStoragePermission)
    }
}

/** "9.8M views · 120.4K likes". A site does not always tell them: then they are below 0. */
@Composable
internal fun audienceTexts(viewCount: Long, likeCount: Long): List<String> {
    @Composable
    fun text(id: Int, count: Long) =
        pluralStringResource(
            id,
            count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            shortCount(count),
        )
    return listOfNotNull(
        if (viewCount >= 0) text(R.plurals.view_count, viewCount) else null,
        if (likeCount >= 0) text(R.plurals.like_count, likeCount) else null,
    )
}

private fun shortCount(count: Long): String =
    when {
        count >= 1_000_000_000 -> "%.1fB".format(count / 1_000_000_000.0)
        count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
        count >= 1_000 -> "%.1fK".format(count / 1_000.0)
        else -> count.toString()
    }

/** yt-dlp writes a date as "20100930". */
internal fun uploadDateText(date: String): String =
    runCatching { SimpleDateFormat("yyyyMMdd", Locale.ROOT).parse(date) }
        .getOrNull()
        ?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(it) } ?: date
