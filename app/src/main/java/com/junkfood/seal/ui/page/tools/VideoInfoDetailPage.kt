package com.junkfood.seal.ui.page.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.SavedVideoInfo
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.OutlinedButtonChip
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.VideoInfoExportUtil
import com.junkfood.seal.util.makeToast

/** Everything that was saved about one video, to read, to copy and to export. */
@Composable
fun VideoInfoDetailPage(videoInfoId: Int, onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val export = rememberFileExport()

    var info by remember { mutableStateOf<SavedVideoInfo?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    // SavedVideoInfo.tags decodes the JSON on every call.
    val tags = remember(info) { info?.tags.orEmpty() }

    LaunchedEffect(videoInfoId) {
        isLoading = true
        info = DatabaseUtil.getSavedVideoInfoById(videoInfoId)
        isLoading = false
    }

    fun copy(text: String, messageId: Int) {
        clipboardManager.setText(AnnotatedString(text))
        context.makeToast(messageId)
    }

    SealPage(
        title = stringResource(R.string.tool_video_info),
        onNavigateBack = onNavigateBack,
        actions = {
            info?.videoUrl?.takeIf { it.isNotBlank() }?.let { ShareLinkButton(it) }
        },
    ) {
        val current = info
        if (current == null) {
            if (!isLoading) {
                item {
                    EmptyState(
                        text = stringResource(R.string.no_saved_video_info),
                        modifier = Modifier.padding(top = 40.dp),
                    )
                }
            }
            return@SealPage
        }

        item {
            val facts =
                listOf(current.uploader, current.durationString) +
                    audienceTexts(current.viewCount, current.likeCount) +
                    uploadDateText(current.uploadDate)
            VideoHeader(
                thumbnailUrl = current.thumbnailUrl,
                title = current.title,
                meta = facts.filter { it.isNotBlank() }.joinToString(" · "),
                onCopyTitle = { copy(current.title, R.string.title_copied) },
            )
        }

        item {
            SectionHeader(
                text = stringResource(R.string.description),
                modifier = Modifier.padding(top = 16.dp),
            ) {
                if (current.description.isNotBlank()) {
                    CopyButton(stringResource(R.string.copy_description)) {
                        copy(current.description, R.string.description_copied)
                    }
                }
            }
            if (current.description.isBlank()) {
                NothingText(R.string.no_description_available)
            } else {
                Text(
                    text = current.description,
                    modifier = Modifier.padding(horizontal = PageMargin),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        item {
            SectionHeader(
                text = stringResource(R.string.tags),
                modifier = Modifier.padding(top = 16.dp),
                count = tags.size.takeIf { it > 0 },
            ) {
                if (tags.isNotEmpty()) {
                    CopyButton(stringResource(R.string.copy_tags)) {
                        copy(tags.joinToString(", "), R.string.tags_copied)
                    }
                }
            }
            if (tags.isEmpty()) {
                NothingText(R.string.no_tags_available)
            } else {
                FlowRow(
                    modifier = Modifier.padding(horizontal = PageMargin),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.forEach { tag ->
                        OutlinedButtonChip(label = tag) { copy(tag, R.string.copied) }
                    }
                }
            }
        }

        item {
            ExportSection(
                export = export,
                types =
                    listOf(
                        ExportType("TXT", R.string.export_as_txt) {
                            VideoInfoExportUtil.exportAsTxt(current)
                        },
                        ExportType("JSON", R.string.export_as_json) {
                            VideoInfoExportUtil.exportAsJson(current)
                        },
                    ),
            )
        }
    }
}

@Composable
private fun NothingText(textId: Int) {
    Text(
        text = stringResource(textId),
        modifier = Modifier.padding(horizontal = PageMargin),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
