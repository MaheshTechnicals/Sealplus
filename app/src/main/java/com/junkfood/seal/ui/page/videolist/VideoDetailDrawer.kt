package com.junkfood.seal.ui.page.videolist

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.junkfood.seal.MainActivity
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.slideAway
import com.junkfood.seal.ui.page.home.DetailRow
import com.junkfood.seal.ui.page.home.fileTypeOf
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.shortSizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun formatDownloadTime(millis: Long): String {
    val totalSeconds = millis / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}

/** A downloaded file: what it is, and what can be done with it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailDrawer(
    info: DownloadedVideoInfo,
    isFileAvailable: Boolean = true,
    onDismissRequest: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current

    // Reading the file takes too long for the main thread.
    val localInfo by
        produceState<LocalMediaInfo?>(initialValue = null, key1 = info.videoPath) {
            value = withContext(Dispatchers.IO) { readLocalMediaInfo(info.videoPath) }
        }

    /** Lets the sheet slide away first. */
    fun closeAnd(action: () -> Unit) {
        scope.launch {
            sheetState.slideAway()
            onDismissRequest()
            action()
        }
    }

    fun copy(text: String, messageId: Int) {
        clipboard.setText(AnnotatedString(text))
        context.makeToast(messageId)
    }

    SealModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismissRequest,
        contentPadding = PaddingValues(),
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                // Not every site has a picture. Then one of the video itself is shown.
                val picture: Any? = info.thumbnailUrl.ifBlank { null } ?: localInfo?.frame
                if (picture != null) {
                    AsyncImage(
                        model = picture,
                        contentDescription = null,
                        modifier =
                            Modifier.fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentScale = ContentScale.Crop,
                    )
                }
                SelectionContainer {
                    Text(
                        text = info.videoTitle,
                        modifier = Modifier.padding(top = 16.dp),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val source =
                    listOf(info.videoAuthor, info.extractor).filter {
                        it.isNotBlank() && it != "null" && it != "playlist"
                    }
                if (source.isNotEmpty()) {
                    Text(
                        text = source.joinToString(" · "),
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!isFileAvailable) {
                    Text(
                        text = stringResource(R.string.file_unavailable),
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                val shareTitle = stringResource(R.string.share)
                if (isFileAvailable) {
                    SheetAction(Icons.Outlined.Share, shareTitle, Modifier.weight(1f)) {
                        view.slightHapticFeedback()
                        FileUtil.createIntentForSharingFile(info.videoPath)?.runCatching {
                            context.startActivity(Intent.createChooser(this, shareTitle))
                        }
                    }
                } else {
                    SheetAction(
                        Icons.Outlined.FileDownload,
                        stringResource(R.string.redownload),
                        Modifier.weight(1f),
                    ) {
                        closeAnd {
                            context.startActivity(
                                Intent(context, MainActivity::class.java).apply {
                                    action = Intent.ACTION_SEND
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, info.videoUrl)
                                }
                            )
                        }
                    }
                }
                SheetAction(
                    Icons.AutoMirrored.Outlined.OpenInNew,
                    stringResource(R.string.open_url),
                    Modifier.weight(1f),
                ) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    closeAnd {
                        // The saved link can be empty, or no installed app can open it.
                        uriHandler
                            .runCatching { openUri(info.videoUrl) }
                            .onFailure { context.makeToast(R.string.open_link_failed) }
                    }
                }
                SheetAction(
                    Icons.Outlined.VisibilityOff,
                    stringResource(R.string.hide),
                    Modifier.weight(1f),
                ) {
                    view.slightHapticFeedback()
                    closeAnd(onHide)
                }
                SheetAction(
                    Icons.Outlined.Delete,
                    stringResource(R.string.remove),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.error,
                ) {
                    view.slightHapticFeedback()
                    closeAnd(onDelete)
                }
            }

            val facts =
                listOfNotNull(
                    fileTypeOf(info.videoPath)?.let { R.string.file_format to it },
                    localInfo?.resolutionLabel?.let { R.string.resolution to it },
                    localInfo
                        ?.durationMs
                        ?.takeIf { it > 0 }
                        ?.let { R.string.duration to formatDurationMs(it) },
                    localInfo?.let { R.string.file_size to shortSizeText(context, it.sizeBytes) },
                    info.downloadTimeMillis
                        .takeIf { it > 0 }
                        ?.let { R.string.download_time to formatDownloadTime(it) },
                    info.averageSpeedBytesPerSec
                        .takeIf { it > 0 }
                        ?.let { R.string.average_speed to shortSizeText(context, it) + "/s" },
                )
            facts.forEach { (labelId, value) -> DetailRow(stringResource(labelId), value) }
            if (info.videoPath.isNotBlank()) {
                DetailRow(stringResource(R.string.file_path), info.videoPath, canCopy = true)
            }
            DetailRow(stringResource(R.string.source_url), info.videoUrl, canCopy = true)
        }
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            modifier
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = color,
        )
        Text(
            text = text,
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
