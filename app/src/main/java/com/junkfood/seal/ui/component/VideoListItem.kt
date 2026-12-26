package com.junkfood.seal.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.page.home.fileTypeOf
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.shortSizeText

/**
 * A downloaded file in a list. A tap opens it. While several files are being chosen, a tap chooses
 * it instead.
 *
 * @param videoFileSize null while the size is still being read, 0 when the file is gone
 * @param onLongClick starts choosing several files. Null where that is not possible
 * @param actions the button at the end of the row. It makes room for the check box
 */
@Composable
fun MediaListItem(
    title: String,
    author: String,
    thumbnailUrl: String,
    videoPath: String,
    videoFileSize: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelectEnabled: Boolean = false,
    isSelected: Boolean = false,
    onSelect: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val isMissing = videoFileSize == 0L
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (isSelectEnabled)
                        Modifier.toggleable(
                            value = isSelected,
                            role = Role.Checkbox,
                            onValueChange = { onSelect() },
                        )
                    else
                        Modifier.combinedClickable(
                            onClickLabel = stringResource(R.string.open_file),
                            onLongClickLabel = stringResource(R.string.multiselect_mode),
                            onLongClick = onLongClick,
                            onClick = onClick,
                        )
                )
                .alpha(if (isMissing) 0.6f else 1f)
                .padding(start = PageMargin, end = 6.dp)
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(visible = isSelectEnabled) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = null,
                modifier = Modifier.padding(end = 16.dp),
            )
        }
        MediaThumbnail(model = thumbnailUrl, icon = mediaIcon(videoPath))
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
            Text(
                text =
                    if (isMissing) stringResource(R.string.file_unavailable)
                    else
                        listOfNotNull(
                                fileTypeOf(videoPath),
                                videoFileSize?.let { shortSizeText(context, it) },
                                author.takeIf { it.isNotBlank() && it != "null" },
                            )
                            .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (isMissing) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedVisibility(visible = !isSelectEnabled) { actions() }
    }
}

@Preview
@Composable
private fun MediaListItemPreview() {
    SealTheme {
        Surface {
            MediaListItem(
                title = stringResource(R.string.video_title_sample_text),
                author = stringResource(R.string.video_creator_sample_text),
                thumbnailUrl = "",
                videoPath = "video.mp4",
                videoFileSize = 412 * 1024 * 1024L,
                onClick = {},
            )
        }
    }
}
