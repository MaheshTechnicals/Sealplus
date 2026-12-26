package com.junkfood.seal.ui.page.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.SealPage

/** Everything that is not a plain download of one link. */
@Composable
fun MoreToolsPage(
    onNavigateToBrowser: () -> Unit,
    onNavigateToBatchUrlImport: () -> Unit,
    onDownloadSubtitles: () -> Unit,
    onNavigateToThumbnailDownload: () -> Unit,
    onNavigateToVideoInfoDownload: () -> Unit,
    onNavigateToCommentDownload: () -> Unit,
    onNavigateToCustomCommands: () -> Unit,
) {
    SealPage(title = stringResource(R.string.tools)) {
        fun tool(titleId: Int, descriptionId: Int, icon: ImageVector, onClick: () -> Unit) =
            item(key = titleId) {
                PreferenceItem(
                    title = stringResource(titleId),
                    description = stringResource(descriptionId),
                    icon = icon,
                    onClick = onClick,
                )
            }

        tool(
            R.string.browser_title,
            R.string.browser_short_desc,
            Icons.Outlined.Language,
            onNavigateToBrowser,
        )
        tool(
            R.string.batch_url_import,
            R.string.batch_url_import_short_desc,
            Icons.Outlined.PlaylistAdd,
            onNavigateToBatchUrlImport,
        )
        tool(
            R.string.subtitle,
            R.string.subtitle_download_short_desc,
            Icons.Outlined.Subtitles,
            onDownloadSubtitles,
        )
        tool(
            R.string.thumbnail,
            R.string.thumbnail_download_short_desc,
            Icons.Outlined.Image,
            onNavigateToThumbnailDownload,
        )
        tool(
            R.string.tool_video_info,
            R.string.video_info_download_short_desc,
            Icons.Outlined.Info,
            onNavigateToVideoInfoDownload,
        )
        tool(
            R.string.tool_comments,
            R.string.comment_download_short_desc,
            Icons.Outlined.ChatBubbleOutline,
            onNavigateToCommentDownload,
        )
        tool(
            R.string.custom_command,
            R.string.custom_command_desc,
            Icons.Outlined.Terminal,
            onNavigateToCustomCommands,
        )
    }
}
