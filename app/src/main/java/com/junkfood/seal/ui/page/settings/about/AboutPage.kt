package com.junkfood.seal.ui.page.settings.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.UrlAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.App.Companion.packageInfo
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealDrawing
import com.junkfood.seal.ui.component.SealPage

private const val issuesUrl = "https://github.com/MaheshTechnicals/Sealplus/issues"
private const val ytdlpIssuesUrl = "https://github.com/yt-dlp/yt-dlp/issues/3766"
private const val releaseURL = "https://github.com/MaheshTechnicals/Sealplus/releases"
private const val repoUrl = "https://github.com/MaheshTechnicals/Sealplus/blob/main/README.md"
const val weblate = "https://hosted.weblate.org/engage/seal/"
const val YtdlpRepository = "https://github.com/yt-dlp/yt-dlp"
private const val telegramChannelUrl = "https://t.me/maheshtechnicals"
private const val youtubeChannelUrl = "https://youtube.com/@maheshtechnicals"
private const val websiteUrl = "https://sealplus.in/"
private const val websiteName = "sealplus.in"

@Composable
fun AboutPage(
    onNavigateBack: () -> Unit,
    onNavigateToCreditsPage: () -> Unit,
    onNavigateToUpdatePage: () -> Unit,
    onNavigateToDonatePage: () -> Unit,
    onNavigateToOnboarding: () -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    SealPage(title = stringResource(R.string.about), onNavigateBack = onNavigateBack) {
        item {
            SealHeader(
                title = stringResource(R.string.app_name),
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.version)} ${packageInfo.versionName ?: ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = context.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.auto_update),
                description = stringResource(R.string.check_for_updates_desc),
                icon = Icons.Outlined.Update,
                onClick = onNavigateToUpdatePage,
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.sponsor),
                description = stringResource(R.string.sponsor_desc),
                icon = Icons.Outlined.VolunteerActivism,
                onClick = onNavigateToDonatePage,
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.issue_tracker),
                description = stringResource(R.string.issue_tracker_hint),
                icon = Icons.Outlined.BugReport,
                onClick = { uriHandler.openUri(issuesUrl) },
            )
        }
        item {
            PreferenceItem(
                title = "yt-dlp: " + stringResource(R.string.issue_tracker),
                icon = Icons.Outlined.BugReport,
                onClick = { uriHandler.openUri(ytdlpIssuesUrl) },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.release),
                description = stringResource(R.string.release_desc),
                icon = Icons.Outlined.NewReleases,
                onClick = { uriHandler.openUri(releaseURL) },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.readme),
                description = stringResource(R.string.readme_desc),
                icon = Icons.Outlined.Description,
                onClick = { uriHandler.openUri(repoUrl) },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.website),
                description = websiteName,
                icon = Icons.Outlined.Public,
                onClick = { uriHandler.openUri(websiteUrl) },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.telegram_channel),
                description = telegramChannelUrl,
                icon = painterResource(R.drawable.icons8_telegram_app),
                onClick = { uriHandler.openUri(telegramChannelUrl) },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.youtube_channel),
                description = youtubeChannelUrl,
                icon = painterResource(R.drawable.icons8_youtube),
                onClick = { uriHandler.openUri(youtubeChannelUrl) },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.view_onboarding),
                description = stringResource(R.string.view_onboarding_desc),
                icon = Icons.Outlined.Slideshow,
                onClick = onNavigateToOnboarding,
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.credits),
                description = stringResource(R.string.credits_desc),
                icon = Icons.Outlined.AutoAwesome,
                onClick = onNavigateToCreditsPage,
            )
        }
    }
}

/** The seal next to a title, for the pages that are about the app itself. */
@Composable
internal fun SealHeader(
    title: String,
    modifier: Modifier = Modifier,
    sealColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SealDrawing(size = 72.dp, color = sealColor)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            content()
        }
    }
}

@OptIn(ExperimentalTextApi::class)
@Composable
@Preview
fun AutoUpdateUnavailableDialog(onDismissRequest: () -> Unit = {}) {
    val uriHandler = LocalUriHandler.current
    val hapticFeedback = LocalHapticFeedback.current
    val hyperLinkText = stringResource(id = R.string.switch_to_github_builds)
    val text = stringResource(id = R.string.auto_update_disabled_msg, "F-Droid", hyperLinkText)

    val annotatedString = buildAnnotatedString {
        append(text)
        val startIndex = text.indexOf(hyperLinkText)
        val endIndex = startIndex + hyperLinkText.length
        addUrlAnnotation(
            UrlAnnotation("https://github.com/MaheshTechnicals/Sealplus/releases/latest"),
            start = startIndex,
            end = endIndex,
        )
        addStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = TextDecoration.Underline,
            ),
            start = startIndex,
            end = endIndex,
        )
    }
    SealDialog(
        onDismissRequest = onDismissRequest,
        icon = Icons.Outlined.Info,
        title = { Text(text = stringResource(id = R.string.feature_unavailable)) },
        text = {
            ClickableText(
                text = annotatedString,
                onClick = { index ->
                    annotatedString.getUrlAnnotations(index, index).firstOrNull()?.let {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        uriHandler.openUri(it.item.url)
                    }
                },
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
            )
        },
        confirmButton = {
            ConfirmButton(stringResource(id = R.string.got_it)) { onDismissRequest() }
        },
    )
}
