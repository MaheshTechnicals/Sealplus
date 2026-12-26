package com.junkfood.seal.ui.page.settings.troubleshooting

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.settings.general.YtdlpUpdateItem
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.RESTRICT_FILENAMES

private const val SealIssues = "https://github.com/MaheshTechnicals/Sealplus/issues"
private const val YtdlpIssues = "https://github.com/yt-dlp/yt-dlp/issues/3766"

@Composable
fun TroubleShootingPage(
    modifier: Modifier = Modifier,
    onNavigateTo: (String) -> Unit,
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var isUpdating by remember { mutableStateOf(false) }

    SealPage(
        title = stringResource(R.string.trouble_shooting),
        modifier = modifier,
        onNavigateBack = onBack,
    ) {
        item { PreferenceInfo(text = stringResource(R.string.issue_tracker_hint)) }
        item {
            PreferenceItem(
                title =
                    stringResource(R.string.app_name) +
                        ": " +
                        stringResource(R.string.issue_tracker),
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                onClick = { uriHandler.openUri(SealIssues) },
            )
        }
        item {
            PreferenceItem(
                title = "yt-dlp: " + stringResource(R.string.issue_tracker),
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                onClick = { uriHandler.openUri(YtdlpIssues) },
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.update)) }
        item { YtdlpUpdateItem(isUpdating = isUpdating, onUpdatingChange = { isUpdating = it }) }

        item { PreferenceSubtitle(text = stringResource(R.string.network)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.cookies),
                description = stringResource(R.string.cookies_desc),
                icon = Icons.Outlined.Cookie,
                onClick = { onNavigateTo(Route.COOKIE_PROFILE) },
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.download_directory)) }
        item {
            var restrictFilenames by RESTRICT_FILENAMES.booleanState
            PreferenceSwitch(
                title = stringResource(id = R.string.restrict_filenames),
                description = stringResource(id = R.string.restrict_filenames_desc),
                icon = Icons.Outlined.Spellcheck,
                isChecked = restrictFilenames,
            ) {
                restrictFilenames = !restrictFilenames
                RESTRICT_FILENAMES.updateBoolean(restrictFilenames)
            }
        }
    }
}
