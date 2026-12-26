package com.junkfood.seal.ui.page.tools

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.rememberStoragePermissionRequester
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.OutlinedButtonWithIcon
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SegmentedChoice
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.ThumbnailFormat
import com.junkfood.seal.util.ThumbnailQuality
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.toFileSizeTextAuto
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

/** Saves the picture of a YouTube video. The link is read as soon as it is complete. */
@Composable
fun ThumbnailDownloadPage(
    onNavigateBack: () -> Unit,
    viewModel: ThumbnailDownloadViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val requestStoragePermission = rememberStoragePermissionRequester()
    val state by viewModel.viewStateFlow.collectAsStateWithLifecycle()

    LaunchedEffect(state.downloadSuccess) {
        if (state.downloadSuccess) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            context.makeToast(R.string.thumbnail_downloaded)
            // The file is shown below the button, so often below the screen. First it has to be
            // in the list.
            delay(120L)
            val lastIndex = listState.layoutInfo.totalItemsCount - 1
            listState.animateScrollToItem(lastIndex.coerceAtLeast(0))
        }
    }

    SealPage(
        title = stringResource(R.string.thumbnail),
        modifier = Modifier.imePadding(),
        onNavigateBack = onNavigateBack,
        listState = listState,
    ) {
        item(key = "link") {
            ToolLinkField(
                url = state.url,
                onUrlChange = viewModel::updateUrl,
                isLoading = state.isFetching,
            )
        }

        val isLinkWrong = state.url.isNotBlank() && !state.isUrlValid
        val error = state.errorMessage
        if (error != null || isLinkWrong) {
            item(key = "error") {
                ToolError(
                    error ?: stringResource(R.string.invalid_youtube_url),
                    Modifier.animateItem(),
                )
            }
        }

        if (!state.isFetching && !state.hasPreview) {
            item(key = "note") {
                Text(
                    text = stringResource(R.string.original_resolution_note),
                    modifier =
                        Modifier.animateItem()
                            .padding(horizontal = PageMargin)
                            .padding(top = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@SealPage
        }

        item(key = "picture") {
            Picture(
                url = state.thumbnailUrl,
                isLoading = state.isFetching,
                title = if (state.hasPreview) state.title.orEmpty() else null,
                channelName = state.channelName.orEmpty(),
                modifier = Modifier.animateItem(),
            )
        }
        if (state.isFetching) return@SealPage

        item(key = "format") {
            ToolOption(stringResource(R.string.format), Modifier.animateItem()) {
                SegmentedChoice(
                    options = ThumbnailFormat.entries,
                    selected = state.format,
                    label = { it.label },
                    onSelect = viewModel::updateFormat,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item(key = "quality") {
            ToolOption(stringResource(R.string.quality), Modifier.animateItem()) {
                QualityChoice(
                    format = state.format,
                    quality = state.quality,
                    onSelect = viewModel::updateQuality,
                )
            }
        }
        item(key = "file name") {
            ToolOption(stringResource(R.string.file_name), Modifier.animateItem()) {
                ToolTextField(
                    value = state.fileName,
                    onValueChange = viewModel::updateFileName,
                    // The name that the file gets when the field stays empty.
                    placeholder =
                        state.title.orEmpty().ifBlank { stringResource(R.string.file_name_hint) },
                    label = stringResource(R.string.file_name),
                ) {
                    Text(
                        text = "." + state.format.extension,
                        modifier = Modifier.padding(end = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item(key = "download") {
            Column(
                modifier =
                    Modifier.animateItem().padding(horizontal = 16.dp).padding(top = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.file_size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text =
                            state.fileSizeBytes?.toFileSizeTextAuto()
                                ?: stringResource(R.string.calculating_size),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                DownloadButton(
                    text =
                        stringResource(
                            if (state.isDownloading) R.string.downloading_thumbnail
                            else R.string.download_thumbnail
                        ),
                    onClick = { requestStoragePermission { viewModel.downloadThumbnail() } },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    enabled = !state.isDownloading,
                )
            }
        }
        if (state.downloadSuccess) {
            item(key = "saved file") {
                SavedFile(
                    path = state.savedFilePath,
                    onOpen = { path ->
                        FileUtil.openFile(path) { context.makeToast(R.string.file_unavailable) }
                    },
                    onShare = { path ->
                        FileUtil.createIntentForSharingFile(path)?.let {
                            val title = context.getString(R.string.share)
                            context.startActivity(Intent.createChooser(it, title))
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

/** @param title null until the site has answered */
@Composable
private fun Picture(
    url: String?,
    isLoading: Boolean,
    title: String?,
    channelName: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = 16.dp).padding(top = 16.dp)) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                LoadingSpinner()
            } else {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        if (title != null) {
            Text(
                text = title.ifBlank { stringResource(R.string.untitled_video) },
                modifier = Modifier.padding(horizontal = 4.dp).padding(top = 12.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (channelName.isNotBlank()) {
                Text(
                    text = channelName,
                    modifier = Modifier.padding(horizontal = 4.dp).padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QualityChoice(
    format: ThumbnailFormat,
    quality: ThumbnailQuality,
    onSelect: (ThumbnailQuality) -> Unit,
) {
    // PNG is always lossless, so there is nothing to choose.
    val isUsed = format != ThumbnailFormat.PNG
    Column {
        if (isUsed) {
            SegmentedChoice(
                options = ThumbnailQuality.entries,
                selected = quality,
                label = {
                    stringResource(
                        when (it) {
                            ThumbnailQuality.ORIGINAL -> R.string.original
                            ThumbnailQuality.HIGH -> R.string.quality_high
                            ThumbnailQuality.MEDIUM -> R.string.quality_medium
                            ThumbnailQuality.COMPRESSED -> R.string.quality_compressed
                        }
                    )
                },
                onSelect = onSelect,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
        }
        Text(
            text =
                stringResource(
                    when {
                        !isUsed -> R.string.png_quality_note
                        quality == ThumbnailQuality.ORIGINAL -> R.string.quality_original_desc
                        quality == ThumbnailQuality.HIGH -> R.string.quality_high_desc
                        quality == ThumbnailQuality.MEDIUM -> R.string.quality_medium_desc
                        else -> R.string.quality_compressed_desc
                    }
                ),
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Where the picture is now, and what can be done with it. */
@Composable
private fun SavedFile(
    path: String?,
    onOpen: (String) -> Unit,
    onShare: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = PageMargin).padding(top = 20.dp)) {
        Row {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                modifier = Modifier.padding(end = 12.dp).size(20.dp),
                tint = MaterialTheme.sealColors.success,
            )
            Column {
                Text(
                    text = stringResource(R.string.thumbnail_downloaded),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (path != null) {
                    Text(
                        text = path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (path != null && !path.startsWith("content://")) {
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButtonWithIcon(
                    onClick = { onOpen(path) },
                    icon = Icons.Outlined.OpenInNew,
                    text = stringResource(R.string.open_file),
                )
                OutlinedButtonWithIcon(
                    onClick = { onShare(path) },
                    icon = Icons.Outlined.Share,
                    text = stringResource(R.string.share),
                )
            }
        }
    }
}
