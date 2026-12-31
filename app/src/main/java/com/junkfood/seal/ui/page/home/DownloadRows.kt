package com.junkfood.seal.ui.page.home

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloadGroup
import com.junkfood.seal.download.Stage
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.stageText
import com.junkfood.seal.ui.component.DownloadProgressBar
import com.junkfood.seal.ui.component.FileGroupItem
import com.junkfood.seal.ui.component.GroupArrow
import com.junkfood.seal.ui.component.GroupState
import com.junkfood.seal.ui.component.GroupTag
import com.junkfood.seal.ui.component.LineStart
import com.junkfood.seal.ui.component.MediaThumbnail
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PartStart
import com.junkfood.seal.ui.component.PartThumbnailWidth
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.StackedThumbnail
import com.junkfood.seal.ui.component.TextStart
import com.junkfood.seal.ui.component.branchToPart
import com.junkfood.seal.ui.component.groupToggle
import com.junkfood.seal.ui.component.lineToParts
import com.junkfood.seal.ui.component.mediaIcon
import com.junkfood.seal.ui.page.downloadv2.UiAction
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.HistoryEntry
import com.junkfood.seal.util.NETWORK_TYPE_RESTRICTION
import com.junkfood.seal.util.NETWORK_WIFI_ONLY
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.SiteAccess
import com.junkfood.seal.util.shortSizeText
import com.junkfood.seal.util.toDurationText
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Size and date of a downloaded file. */
internal data class FileFacts(val sizeBytes: Long, val lastModified: Long) {
    companion object {
        /** The file is gone. */
        val Missing = FileFacts(-1, 0)
    }
}

/** Files on the SD card are content URIs. Call off the main thread. */
internal fun readFileFacts(context: Context, path: String): FileFacts =
    if (path.startsWith("content://")) {
        DocumentFile.fromSingleUri(context, Uri.parse(path))
            ?.takeIf { it.exists() }
            ?.let { FileFacts(it.length(), it.lastModified()) }
    } else {
        File(path).takeIf { it.exists() }?.let { FileFacts(it.length(), it.lastModified()) }
    } ?: FileFacts.Missing

/** "MP4", or null when the name of the file does not say it. */
internal fun fileTypeOf(path: String): String? =
    path.substringAfterLast('.', "").takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }?.uppercase()

/**
 * For a row inside of a group.
 *
 * @property title replaces the one of the file
 * @property isSameVideo the group shows the picture already
 */
data class GroupPart(
    val isLast: Boolean,
    val title: String? = null,
    val isSameVideo: Boolean = false,
)

/** The picture and the title of a download, and what is next to and below them. */
@Composable
private fun DownloadRow(
    thumbnail: Any?,
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    part: GroupPart? = null,
    actions: @Composable () -> Unit,
    below: @Composable () -> Unit = {},
    info: @Composable () -> Unit,
) {
    if (part != null) {
        Column(modifier = modifier.fillMaxWidth().branchToPart(part.isLast).padding(vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = PartStart, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaThumbnail(model = thumbnail, icon = icon, width = PartThumbnailWidth)
                Column(
                    modifier = Modifier.weight(1f).padding(start = 10.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    info()
                }
                actions()
            }
            below()
        }
        return
    }
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = PageMargin, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediaThumbnail(model = thumbnail, icon = icon)
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                info()
            }
            actions()
        }
        below()
    }
}

@Composable
private fun RowNote(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines: Int = 1) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A download that is finished. A tap opens its file.
 *
 * @param part when it is shown inside of a group
 */
@Composable
fun FinishedDownloadRow(
    downloadInfo: DownloadedVideoInfo,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onShowDetails: () -> Unit,
    onDelete: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
    refreshKey: Int = 0,
    part: GroupPart? = null,
) {
    val context = LocalContext.current
    // Null until it is known, so that an existing file does not flash as missing.
    val facts by
        produceState<FileFacts?>(initialValue = null, downloadInfo.videoPath, refreshKey) {
            value = withContext(Dispatchers.IO) { readFileFacts(context, downloadInfo.videoPath) }
        }
    val isMissing = facts == FileFacts.Missing
    val menu =
        @Composable {
            MoreMenu { close ->
                SealMenuItem(stringResource(R.string.details), Icons.Outlined.Info) {
                    close()
                    onShowDetails()
                }
                SealMenuItem(stringResource(R.string.share), Icons.Outlined.Share) {
                    close()
                    onShare()
                }
                SealMenuItem(stringResource(R.string.copy_link), Icons.Outlined.Link) {
                    close()
                    onCopyLink()
                }
                SealMenuItem(stringResource(R.string.hide), Icons.Outlined.VisibilityOff) {
                    close()
                    onHide()
                }
                SealMenuItem(
                    stringResource(R.string.delete),
                    Icons.Outlined.Delete,
                    isDestructive = true,
                ) {
                    close()
                    onDelete()
                }
            }
        }

    if (part != null) {
        FileGroupItem(
            title = part.title ?: downloadInfo.videoTitle,
            path = downloadInfo.videoPath,
            fileSize = facts?.sizeBytes?.coerceAtLeast(0),
            isLast = part.isLast,
            onClick = onClick,
            modifier = modifier,
            thumbnailUrl = downloadInfo.thumbnailUrl.takeUnless { part.isSameVideo },
            actions = menu,
        )
        return
    }

    DownloadRow(
        thumbnail = downloadInfo.thumbnailUrl,
        icon = mediaIcon(downloadInfo.videoPath),
        title = downloadInfo.videoTitle,
        modifier = modifier.clickable(onClick = onClick).alpha(if (isMissing) 0.6f else 1f),
        actions = menu,
    ) {
        if (isMissing) {
            RowNote(stringResource(R.string.file_unavailable), color = MaterialTheme.colorScheme.error)
        } else {
            RowNote(
                listOfNotNull(
                        fileTypeOf(downloadInfo.videoPath),
                        facts?.let { shortSizeText(context, it.sizeBytes) },
                        downloadInfo.videoAuthor.takeIf { it.isNotBlank() && it != "null" },
                    )
                    .joinToString(" · ")
            )
        }
    }
}

/** A download of the queue: what it does now, how far it is, and what can be done with it. */
@Composable
fun QueuedDownloadRow(
    task: Task,
    state: Task.State,
    onAction: (UiAction) -> Unit,
    modifier: Modifier = Modifier,
    showThumbnail: Boolean = true,
    part: GroupPart? = null,
) {
    val context = LocalContext.current
    val downloadState = state.downloadState
    val progress =
        when (downloadState) {
            is Task.DownloadState.Running -> downloadState.progress
            is Task.DownloadState.Paused -> downloadState.progress ?: -1f
            else -> -1f
        }

    // Nothing starts without the right network, and "Queue" alone would not say why.
    val isWaiting =
        downloadState == Task.DownloadState.Idle || downloadState == Task.DownloadState.ReadyWithInfo
    val isNetworkMissing = isNetworkMissing(isWaiting)
    val isPausedByNetwork =
        (downloadState as? Task.DownloadState.Paused)?.reason == Task.PauseReason.Network

    val statusText =
        when {
            isNetworkMissing || isPausedByNetwork -> networkText()
            downloadState is Task.DownloadState.Running ->
                downloadState.stageText { context.getString(it) }
            downloadState is Task.DownloadState.Paused -> stringResource(R.string.status_paused)
            downloadState is Task.DownloadState.Canceled -> stringResource(R.string.status_canceled)
            downloadState is Task.DownloadState.Error -> stringResource(R.string.download_error)
            downloadState is Task.DownloadState.Completed -> stringResource(R.string.completed)
            downloadState is Task.DownloadState.FetchingInfo -> stringResource(R.string.fetching_info)
            // Waiting for a download slot to open.
            else -> stringResource(R.string.queue_status)
        }
    val percentText = if (progress >= 0) "${(progress * 100).toInt()}%" else null
    val statusColor =
        when {
            isNetworkMissing || isPausedByNetwork -> MaterialTheme.sealColors.warning
            downloadState is Task.DownloadState.Error -> MaterialTheme.colorScheme.error
            downloadState is Task.DownloadState.Running -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

    // "252 of 560 MB", and at the other end "8.2 MB/s · 01:20 left".
    val detail = (downloadState as? Task.DownloadState.Running)?.detail
    val amountText =
        detail?.total?.let {
            stringResource(
                R.string.amount_of_total,
                shortSizeText(context, detail.done ?: 0),
                (if (detail.isTotalEstimate) "~" else "") + shortSizeText(context, it),
            )
        } ?: detail?.recordedBytes?.let { shortSizeText(context, it) }
    val speedText =
        listOfNotNull(
                detail?.speed?.takeIf { it > 0 }?.let { shortSizeText(context, it) + "/s" },
                detail?.secondsLeft?.takeIf { it > 0 }?.let {
                    stringResource(R.string.time_left, it.toDurationText())
                },
                detail?.recordedSeconds?.toDurationText(),
            )
            .joinToString(separator = " · ")

    val errorMessage = (downloadState as? Task.DownloadState.Error)?.throwable?.message
    val isWorking =
        downloadState is Task.DownloadState.Running || downloadState is Task.DownloadState.FetchingInfo
    val proxyFlag =
        // The way can change while the link is read.
        remember(isWorking, downloadState) {
            if (isWorking) CountryAccess.proxyFor(task.url)?.flag else null
        }
    val need = remember(errorMessage) { SiteAccess.needOf(errorMessage, task.url) }
    val errorText =
        when (need) {
            SiteAccess.Need.VideoPassword -> R.string.needs_video_password to R.string.needs_input_hint
            SiteAccess.Need.Login -> R.string.needs_login to R.string.needs_input_hint
            SiteAccess.Need.SignIn -> R.string.needs_sign_in to R.string.needs_sign_in_hint
            SiteAccess.Need.MaybeSignIn ->
                R.string.maybe_needs_sign_in to R.string.maybe_needs_sign_in_hint
            SiteAccess.Need.OtherCountry ->
                R.string.needs_other_country to R.string.needs_other_country_hint
            SiteAccess.Need.WorkingProxy ->
                R.string.needs_working_proxy to R.string.needs_working_proxy_hint
            SiteAccess.Need.OtherProxy -> R.string.needs_other_proxy to R.string.needs_other_proxy_desc
            null -> null
        }?.let { (what, hint) -> stringResource(what) + ". " + stringResource(hint) }
            ?: remember(errorMessage) { errorSummary(errorMessage) }
    // A live stream cannot be paused, only ended.
    val isRecording = (downloadState as? Task.DownloadState.Running)?.stage == Stage.Live
    val canRetry =
        downloadState is Task.DownloadState.Canceled || downloadState is Task.DownloadState.Error

    DownloadRow(
        // The picture of the page is there before the site has said anything.
        thumbnail =
            (state.viewState.thumbnailUrl?.takeIf { it.isNotBlank() } ?: state.videoInfo?.thumbnail)
                ?.takeIf { showThumbnail },
        icon = mediaIcon((downloadState as? Task.DownloadState.Completed)?.filePath),
        title = state.viewState.title,
        modifier = modifier,
        part = part,
        actions = {
            if (need?.isAboutProxy == true) {
                RowAction(Icons.Outlined.Public, R.string.proxy_choose) {
                    onAction(UiAction.ChooseProxy)
                }
            } else if (need?.isAboutSignIn == true) {
                RowAction(Icons.Outlined.Person, R.string.browser_sign_in) {
                    onAction(UiAction.SignIn)
                }
            } else if (canRetry) {
                RowAction(Icons.Outlined.Refresh, R.string.retry) { onAction(UiAction.Retry) }
            }
            if (downloadState is Task.DownloadState.Running) {
                RowAction(
                    if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Pause,
                    if (isRecording) R.string.stop_and_save else R.string.pause,
                ) {
                    onAction(UiAction.Pause)
                }
            }
            if (downloadState is Task.DownloadState.Paused) {
                RowAction(Icons.Outlined.PlayArrow, R.string.resume) { onAction(UiAction.Resume) }
            }
            QueueMenu(downloadState, onAction)
        },
        below = {
            if (downloadState is Task.DownloadState.Running || downloadState is Task.DownloadState.Paused) {
                Spacer(Modifier.height(if (part == null) 10.dp else 6.dp))
                DownloadProgressBar(
                    progress = progress,
                    modifier =
                        Modifier.padding(start = if (part == null) PageMargin else PartStart, end = PageMargin),
                    isPaused = downloadState is Task.DownloadState.Paused,
                )
            }
            // The card of the group has the speed of all.
            if (part == null && (amountText != null || speedText.isNotEmpty())) {
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    RowNote(amountText.orEmpty(), Modifier.weight(1f, fill = false))
                    RowNote(speedText, Modifier.padding(start = 12.dp))
                }
            }
        },
    ) {
        Row {
            RowNote(
                // "Downloading video 45%", but "Downloading video…" without a number.
                text = if (percentText != null) statusText.trimEnd('…', '.') else statusText,
                modifier = Modifier.weight(1f, fill = false),
                color = statusColor,
            )
            // Never cut off, however long the text before it is.
            if (percentText != null) {
                // Not "2/4 38%".
                val isPart = (downloadState as? Task.DownloadState.Running)?.part != null
                RowNote((if (isPart) " · " else " ") + percentText, color = statusColor)
            }
            // The country whose proxy is used.
            if (proxyFlag != null) RowNote("  $proxyFlag")
        }
        if (errorText != null) RowNote(errorText, maxLines = 3)
    }
}

/** Whether the settings do not allow the network that the phone has. Only looked at while [isWaiting]. */
@Composable
private fun isNetworkMissing(isWaiting: Boolean): Boolean {
    val isMissing by
        produceState(initialValue = false, isWaiting) {
            while (isWaiting) {
                value =
                    withContext(Dispatchers.IO) { !PreferenceUtil.isNetworkAvailableForDownload() }
                delay(3_000)
            }
            value = false
        }
    return isMissing
}

@Composable
private fun networkText(): String =
    stringResource(
        if (NETWORK_TYPE_RESTRICTION.getInt() == NETWORK_WIFI_ONLY) R.string.status_waiting_for_wifi
        else R.string.status_waiting_for_network
    )

/** What the buttons of a group do with its downloads. */
internal enum class GroupAction { Pause, Resume, Retry, Cancel, Remove }

/** A playlist or a batch in the queue: how far all of it is. A tap shows each download below it. */
@Composable
internal fun QueuedGroupRow(
    entry: QueueEntry.Group,
    group: GroupState,
    onToggle: () -> Unit,
    onAction: (GroupAction) -> Unit,
    modifier: Modifier = Modifier,
    showThumbnail: Boolean = true,
) {
    val context = LocalContext.current
    val summary = entry.summary
    val isNetworkMissing = isNetworkMissing(!summary.isRunning && summary.isWaiting)
    val isActive = summary.isRunning || summary.isWaiting
    val number = "${summary.current}/${summary.total}"
    val status =
        when {
            isNetworkMissing || (!isActive && summary.isPausedByNetwork) -> networkText()
            summary.isRunning -> stringResource(R.string.status_downloading).trimEnd('…', '.') + " $number"
            summary.isWaiting -> stringResource(R.string.queue_status) + " $number"
            summary.isPaused -> stringResource(R.string.status_paused) + " $number"
            summary.canceled > summary.failed ->
                stringResource(R.string.some_canceled, summary.canceled, summary.total)
            summary.failed > 0 -> stringResource(R.string.some_failed, summary.failed, summary.total)
            else -> stringResource(R.string.completed)
        }
    val canContinue = isActive || summary.isPaused
    val percent = "${(summary.progress * 100).toInt()}%".takeIf { canContinue }

    Column(
        modifier =
            modifier.fillMaxWidth().groupToggle(group, onToggle).lineToParts(group).padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = PageMargin, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StackedThumbnail(
                model = entry.thumbnailUrl.takeIf { showThumbnail },
                icon = Icons.Outlined.VideoFile,
            )
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = groupTitle(entry.group, entry.firstTitle, summary.total),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                GroupTag(entry.group.kind.textId)
            }
            when {
                isActive ->
                    RowAction(Icons.Outlined.Pause, R.string.pause_all) { onAction(GroupAction.Pause) }
                summary.isPaused ->
                    RowAction(Icons.Outlined.PlayArrow, R.string.resume_all) { onAction(GroupAction.Resume) }
                summary.failed + summary.canceled > 0 ->
                    RowAction(Icons.Outlined.Refresh, R.string.retry_all) { onAction(GroupAction.Retry) }
            }
            GroupArrow(group, onToggle, Modifier.size(40.dp))
        }
        if (canContinue) {
            Spacer(Modifier.height(10.dp))
            DownloadProgressBar(
                progress = summary.progress,
                modifier = Modifier.padding(horizontal = PageMargin),
                isPaused = !isActive,
            )
        }
        // Below the title, so that the line to the downloads does not cross it.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = TextStart, end = PageMargin, top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RowNote(
                text = listOfNotNull(status, percent).joinToString(" · "),
                modifier = Modifier.weight(1f, fill = false),
                color =
                    when {
                        isNetworkMissing || (!isActive && summary.isPausedByNetwork) ->
                            MaterialTheme.sealColors.warning
                        canContinue -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.error
                    },
            )
            summary.speed?.let {
                RowNote(shortSizeText(context, it) + "/s", Modifier.padding(start = 12.dp))
            }
        }
    }
}

/** The first row of an open group. */
@Composable
internal fun QueuedGroupButtons(
    summary: GroupSummary,
    onAction: (GroupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canContinue = summary.isRunning || summary.isWaiting || summary.isPaused
    Row(
        modifier = modifier.fillMaxWidth().branchToPart(isLast = false, end = LineStart).padding(start = PartStart - 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (canContinue && summary.failed + summary.canceled > 0) {
            TextButton(onClick = { onAction(GroupAction.Retry) }) { Text(stringResource(R.string.retry_all)) }
        }
        TextButton(
            onClick = { onAction(if (canContinue) GroupAction.Cancel else GroupAction.Remove) },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text(stringResource(if (canContinue) R.string.cancel_all else R.string.remove))
        }
    }
}

/** A batch has no name of its own. */
@Composable
internal fun groupTitle(group: DownloadGroup?, firstTitle: String, count: Int): String {
    val name = group?.title.orEmpty().ifEmpty { firstTitle }
    return if (group != null && group.title.isEmpty() && count > 1)
        stringResource(R.string.title_and_more, name, count - 1)
    else name
}

@Composable
internal fun entryTitle(entry: HistoryEntry): String =
    if (entry.group == null) entry.title
    else groupTitle(entry.group, entry.items.first().videoTitle, entry.items.size)

/** "4 subtitles · English, Hindi" or "12 videos · Name of the channel". */
@Composable
internal fun groupNote(entry: HistoryEntry): String {
    val count = entry.items.size
    if (entry.isSubtitles) {
        return pluralStringResource(R.plurals.subtitle_count, count, count) + " · " + entry.names.joinToString()
    }
    val isVideo = entry.items.all { mediaIcon(it.videoPath) == Icons.Outlined.VideoFile }
    val number = pluralStringResource(if (isVideo) R.plurals.video_count else R.plurals.file_count, count, count)
    val author = entry.items.map { it.videoAuthor }.distinct().singleOrNull()?.takeIf { it.isNotBlank() && it != "null" }
    return listOfNotNull(number, author).joinToString(" · ")
}

@Composable
private fun RowAction(icon: ImageVector, textId: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(textId),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun QueueMenu(downloadState: Task.DownloadState, onAction: (UiAction) -> Unit) {
    MoreMenu { close ->
        @Composable
        fun Item(textId: Int, icon: ImageVector, action: UiAction, isDestructive: Boolean = false) =
            SealMenuItem(stringResource(textId), icon, isDestructive) {
                close()
                onAction(action)
            }
        val isFinished =
            downloadState is Task.DownloadState.Completed ||
                downloadState is Task.DownloadState.Error ||
                downloadState is Task.DownloadState.Canceled
        if (downloadState is Task.DownloadState.Error || downloadState is Task.DownloadState.Canceled) {
            Item(R.string.retry, Icons.Outlined.Refresh, UiAction.Retry)
        }
        if (downloadState is Task.DownloadState.Completed) {
            Item(R.string.details, Icons.Outlined.Info, UiAction.ShowDetails)
        }
        Item(R.string.copy_link, Icons.Outlined.Link, UiAction.CopyVideoURL)
        if (downloadState is Task.DownloadState.Error) {
            Item(
                R.string.copy_error_report,
                Icons.Outlined.ContentCopy,
                UiAction.CopyErrorReport(downloadState.throwable),
            )
        }
        if (isFinished) Item(R.string.delete, Icons.Outlined.Delete, UiAction.Delete, isDestructive = true)
        else Item(R.string.cancel, Icons.Outlined.Close, UiAction.Cancel, isDestructive = true)
    }
}
