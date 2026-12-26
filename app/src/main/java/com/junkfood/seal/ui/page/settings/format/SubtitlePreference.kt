package com.junkfood.seal.ui.page.settings.format

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.PreferenceSwitchWithContainer
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.util.AUTO_SUBTITLE
import com.junkfood.seal.util.AUTO_TRANSLATED_SUBTITLES
import com.junkfood.seal.util.EMBED_SUBTITLE
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.KEEP_SUBTITLE_FILES
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.SPONSORBLOCK
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.SUBTITLE_LANGUAGE

@Composable
fun SubtitlePreference(onNavigateBack: () -> Unit) {
    var downloadSubtitle by SUBTITLE.booleanState
    val sponsorBlock by SPONSORBLOCK.booleanState
    var embedSubtitle by EMBED_SUBTITLE.booleanState
    var autoSubtitle by AUTO_SUBTITLE.booleanState
    var autoTranslatedSubtitle by AUTO_TRANSLATED_SUBTITLES.booleanState

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showConversionDialog by remember { mutableStateOf(false) }
    var showEmbedSubtitleDialog by remember { mutableStateOf(false) }
    var showAutoTranslateDialog by remember { mutableStateOf(false) }

    val subtitleFormatText by
        remember(showConversionDialog) {
            mutableStateOf(PreferenceStrings.getSubtitleConversionFormat())
        }

    val subtitleLang by
        remember(showLanguageDialog) { mutableStateOf(SUBTITLE_LANGUAGE.getString()) }
    val sponsorBlockText = stringResource(id = R.string.subtitle_sponsorblock)
    val embedSubtitleText = stringResource(R.string.embed_subtitles_mkv_msg)

    val hint by
        remember(sponsorBlock, embedSubtitle) {
            derivedStateOf {
                StringBuilder()
                    .apply {
                        if (sponsorBlock) append(sponsorBlockText)
                        if (isNotEmpty()) append("\n\n")
                        if (embedSubtitle) append(embedSubtitleText)
                    }
                    .toString()
            }
        }

    val downloadAudio by EXTRACT_AUDIO.booleanState

    SealPage(title = stringResource(id = R.string.subtitle), onNavigateBack = onNavigateBack) {
        item {
            PreferenceSwitchWithContainer(
                title = stringResource(id = R.string.download_subtitles),
                isChecked = downloadSubtitle,
                onClick = {
                    downloadSubtitle = !downloadSubtitle
                    SUBTITLE.updateBoolean(downloadSubtitle)
                },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(id = R.string.subtitle_language),
                icon = Icons.Outlined.Language,
                description = subtitleLang,
                onClick = { showLanguageDialog = true },
            )
        }

        item {
            PreferenceItem(
                title = stringResource(id = R.string.convert_subtitle),
                description = subtitleFormatText,
                icon = Icons.Outlined.Sync,
            ) {
                showConversionDialog = true
            }
        }

        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.auto_subtitle),
                icon = Icons.Outlined.ClosedCaption,
                description = stringResource(id = R.string.auto_subtitle_desc),
                isChecked = autoSubtitle,
                onClick = {
                    autoSubtitle = !autoSubtitle
                    AUTO_SUBTITLE.updateBoolean(autoSubtitle)
                },
            )
        }

        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.auto_translated_subtitles),
                icon = Icons.Outlined.Translate,
                isChecked = autoTranslatedSubtitle,
                enabled = autoSubtitle,
            ) {
                if (!autoTranslatedSubtitle) {
                    showAutoTranslateDialog = true
                } else {
                    autoTranslatedSubtitle = false
                    AUTO_TRANSLATED_SUBTITLES.updateBoolean(false)
                }
            }
        }

        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.embed_subtitles),
                description = stringResource(id = R.string.embed_subtitles_desc),
                isChecked = embedSubtitle,
                enabled = !downloadAudio,
                onClick = {
                    if (embedSubtitle) {
                        embedSubtitle = false
                        EMBED_SUBTITLE.updateBoolean(false)
                    } else {
                        showEmbedSubtitleDialog = true
                    }
                },
                icon = Icons.Outlined.Subtitles,
            )
        }

        item {
            var keepSubtitles by KEEP_SUBTITLE_FILES.booleanState
            PreferenceSwitch(
                title = stringResource(id = R.string.keep_subtitle_files),
                isChecked = keepSubtitles,
                enabled = !downloadAudio && embedSubtitle,
                onClick = {
                    keepSubtitles = !keepSubtitles
                    KEEP_SUBTITLE_FILES.updateBoolean(keepSubtitles)
                },
                icon = Icons.Outlined.Save,
            )
        }

        item { if (hint.isNotEmpty()) PreferenceInfo(text = hint) }
    }

    if (showLanguageDialog) SubtitleLanguageDialog { showLanguageDialog = false }
    if (showConversionDialog) SubtitleConversionDialog { showConversionDialog = false }
    if (showEmbedSubtitleDialog) {
        ExperimentalFeatureDialog(
            text = stringResource(id = R.string.embed_subtitles_mkv_msg),
            onDismissRequest = { showEmbedSubtitleDialog = false },
        ) {
            embedSubtitle = true
            EMBED_SUBTITLE.updateBoolean(true)
        }
    }
    if (showAutoTranslateDialog) {
        ExperimentalFeatureDialog(
            text = stringResource(id = R.string.auto_translated_subtitles_msg),
            onDismissRequest = { showAutoTranslateDialog = false },
        ) {
            autoTranslatedSubtitle = true
            AUTO_TRANSLATED_SUBTITLES.updateBoolean(true)
        }
    }
}
