package com.junkfood.seal.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.junkfood.seal.util.FileKind

/** What a file is. Without a [name], it will be a video most of the time. */
fun mediaIcon(name: String?): ImageVector =
    when (name?.let(FileKind::of)) {
        null, FileKind.Video -> Icons.Outlined.VideoFile
        FileKind.Audio -> Icons.Outlined.MusicNote
        FileKind.Subtitles -> Icons.Outlined.Subtitles
        FileKind.Image -> Icons.Outlined.Image
        FileKind.Archive -> Icons.Outlined.FolderZip
        FileKind.App -> Icons.Outlined.InstallMobile
        FileKind.Document -> Icons.Outlined.Description
        FileKind.Other -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }

/**
 * The picture of a video or a song in a list. All of them have the same shape, so that the text next
 * to them starts at the same place.
 *
 * @param icon shown until the picture is there, or when there is none
 * @param label a few letters in the corner, for example how long it is
 */
@Composable
fun MediaThumbnail(
    model: Any?,
    modifier: Modifier = Modifier,
    width: Dp = 104.dp,
    icon: ImageVector = Icons.Outlined.VideoFile,
    label: String? = null,
) {
    Box(
        modifier =
            modifier
                .width(width)
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        if (model != null && model != "") {
            AsyncImage(
                model = model,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        if (!label.isNullOrEmpty()) {
            Text(
                text = label,
                modifier =
                    Modifier.align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
    }
}
