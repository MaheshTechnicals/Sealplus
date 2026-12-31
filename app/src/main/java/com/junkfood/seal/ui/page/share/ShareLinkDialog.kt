package com.junkfood.seal.ui.page.share

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.SealDrawing
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.ui.theme.sealColors

/** Asks what to do with a link that another app has shared. It opens above that app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareLinkDialog(
    url: String,
    onQuickDownload: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val view = LocalView.current
    // It grows a little out of the middle. That is only drawing, so it is smooth on slow phones too.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }

    // Wider than other dialogs, so that both choices fit next to each other.
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier.padding(horizontal = 20.dp).widthIn(min = 280.dp, max = 420.dp).graphicsLayer {
                    alpha = shown.value
                    scaleX = 0.94f + 0.06f * shown.value
                    scaleY = scaleX
                },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SealDrawing(size = 40.dp, color = MaterialTheme.sealColors.action)
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = shortLink(url),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ShareChoice(
                        title = stringResource(R.string.title_activity_share),
                        description = stringResource(R.string.share_quick_download_desc),
                        icon = Icons.Outlined.FileDownload,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        view.slightHapticFeedback()
                        onQuickDownload()
                    }
                    ShareChoice(
                        title = stringResource(R.string.share_web),
                        description = stringResource(R.string.share_web_desc),
                        icon = Icons.Outlined.Language,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        view.slightHapticFeedback()
                        onOpenInBrowser()
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareChoice(
    title: String,
    description: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)) {
            Box(
                modifier = Modifier.size(44.dp).background(MaterialTheme.sealColors.action, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.sealColors.onAction,
                )
            }
            Text(
                text = title,
                modifier = Modifier.padding(top = 14.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = description,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "youtu.be/abc" for "https://www.youtu.be/abc?si=1". Enough to see which link it is. */
internal fun shortLink(url: String): String {
    val link = url.substringAfter("://").removePrefix("www.").substringBefore('#')
    // The video of some links is only in what follows the question mark.
    val needsQuery = Regex("[?&](v|list|id|p)=").containsMatchIn(link)
    return (if (needsQuery) link else link.substringBefore('?')).trimEnd('/')
}

@Preview
@Composable
private fun ShareLinkDialogPreview() {
    SealTheme {
        ShareLinkDialog(
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            onQuickDownload = {},
            onOpenInBrowser = {},
            onDismissRequest = {},
        )
    }
}
