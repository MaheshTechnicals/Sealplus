package com.junkfood.seal.ui.page.settings.format

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArtTrack
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SpatialAudioOff
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.PreferenceSwitchWithDivider
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.downloadv2.configure.SongChoiceDialog
import com.junkfood.seal.ui.page.downloadv2.configure.songChoiceText
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.CONFIGURE
import com.junkfood.seal.util.CROP_ARTWORK
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.DownloadUtil.toFormatSorter
import com.junkfood.seal.util.EMBED_METADATA
import com.junkfood.seal.util.EMBED_SUBTITLE
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.FORMAT_SORTING
import com.junkfood.seal.util.MERGE_MULTI_AUDIO_STREAM
import com.junkfood.seal.util.MERGE_OUTPUT_MKV
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.SONG_DETAILS
import com.junkfood.seal.util.SORTING_FIELDS
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.VIDEO_CLIP
import com.junkfood.seal.util.VIDEO_FORMAT
import com.junkfood.seal.util.VIDEO_QUALITY

@Composable
fun DownloadFormatPreferences(onNavigateBack: () -> Unit, navigateToSubtitlePage: () -> Unit) {
    val isSheetShown = remember { CONFIGURE.getBoolean() }
    var audioSwitch by remember { mutableStateOf(EXTRACT_AUDIO.getBoolean()) }
    var isArtworkCroppingEnabled by remember { mutableStateOf(CROP_ARTWORK.getBoolean()) }
    val downloadSubtitle by SUBTITLE.booleanState
    val embedSubtitle by EMBED_SUBTITLE.booleanState
    var remuxToMkv by MERGE_OUTPUT_MKV.booleanState
    var embedMetadata by EMBED_METADATA.booleanState

    var showAudioConvertDialog by remember { mutableStateOf(false) }
    var showSongDialog by remember { mutableStateOf(false) }
    var showVideoQualityDialog by remember { mutableStateOf(false) }
    var showVideoFormatDialog by remember { mutableStateOf(false) }
    var showFormatSorterDialog by remember { mutableStateOf(false) }
    var showVideoClipDialog by remember { mutableStateOf(false) }

    var songChoice by SONG_DETAILS.intState
    var videoFormat by VIDEO_FORMAT.intState
    var videoQuality by VIDEO_QUALITY.intState
    var convertFormat by AUDIO_CONVERSION_FORMAT.intState
    var sortingFields by
        remember(showFormatSorterDialog) { mutableStateOf(SORTING_FIELDS.getString()) }
    var convertAudio by AUDIO_CONVERT.booleanState
    var useCustomAudioPreset by USE_CUSTOM_AUDIO_PRESET.booleanState
    var isFormatSortingEnabled by FORMAT_SORTING.booleanState
    // Without any fields, the format and quality below still count.
    val isSortingUsed = isFormatSortingEnabled && sortingFields.isNotBlank()
    var isVideoClipEnabled by VIDEO_CLIP.booleanState
    var mergeAudioStream by MERGE_MULTI_AUDIO_STREAM.booleanState
    var showMergeAudioDialog by remember { mutableStateOf(false) }

    SealPage(title = stringResource(id = R.string.format), onNavigateBack = onNavigateBack) {
        item { PreferenceSubtitle(text = stringResource(id = R.string.audio)) }
        // With the sheet, the user chooses it there for each download.
        if (!isSheetShown) {
            item {
                PreferenceSwitch(
                    title = stringResource(id = R.string.extract_audio),
                    description = stringResource(id = R.string.extract_audio_summary),
                    icon = Icons.Outlined.MusicNote,
                    isChecked = audioSwitch,
                    onClick = {
                        audioSwitch = !audioSwitch
                        PreferenceUtil.updateValue(EXTRACT_AUDIO, audioSwitch)
                        // The sheet starts with this type when it is turned on again.
                        PreferenceUtil.updateDownloadType(
                            if (audioSwitch) DownloadType.Audio else DownloadType.Video
                        )
                    },
                )
            }
        }
        item {
            PreferenceSwitchWithDivider(
                title = stringResource(R.string.convert_audio_format),
                description = PreferenceStrings.getAudioConvertDesc(convertFormat),
                icon = Icons.Outlined.Sync,
                onClick = { showAudioConvertDialog = true },
                // Converting is part of the custom audio preset, see "Best quality".
                isChecked = convertAudio && useCustomAudioPreset,
                onChecked = {
                    convertAudio = !(convertAudio && useCustomAudioPreset)
                    AUDIO_CONVERT.updateBoolean(convertAudio)
                    if (convertAudio) {
                        useCustomAudioPreset = true
                        USE_CUSTOM_AUDIO_PRESET.updateBoolean(true)
                    }
                },
            )
        }
        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.embed_metadata),
                description = stringResource(id = R.string.embed_metadata_desc),
                isChecked = embedMetadata,
                icon = Icons.Outlined.ArtTrack,
                onClick = {
                    embedMetadata = !embedMetadata
                    EMBED_METADATA.updateBoolean(embedMetadata)
                },
            )
        }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.crop_artwork),
                description = stringResource(R.string.crop_artwork_desc),
                icon = Icons.Outlined.Crop,
                enabled = embedMetadata,
                isChecked = isArtworkCroppingEnabled,
            ) {
                isArtworkCroppingEnabled = !isArtworkCroppingEnabled
                PreferenceUtil.updateValue(CROP_ARTWORK, isArtworkCroppingEnabled)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.song_details),
                description = songChoiceText(songChoice),
                icon = Icons.Outlined.DriveFileRenameOutline,
            ) {
                showSongDialog = true
            }
        }
        item { PreferenceSubtitle(text = stringResource(id = R.string.video)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.video_format_preference),
                description = PreferenceStrings.getVideoFormatLabel(videoFormat),
                icon = Icons.Outlined.VideoFile,
                enabled = !isSortingUsed,
            ) {
                showVideoFormatDialog = true
            }
        }
        item {
            PreferenceItem(
                title = stringResource(id = R.string.video_quality),
                description = PreferenceStrings.getVideoResolutionDesc(videoQuality),
                icon = Icons.Outlined.HighQuality,
                enabled = !isSortingUsed,
            ) {
                showVideoQualityDialog = true
            }
        }

        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.remux_container_mkv),
                description = stringResource(id = R.string.remux_container_mkv_desc),
                isChecked = (downloadSubtitle && embedSubtitle) || remuxToMkv,
                icon = Icons.Outlined.Movie,
                enabled = !(downloadSubtitle && embedSubtitle),
                onClick = {
                    remuxToMkv = !remuxToMkv
                    MERGE_OUTPUT_MKV.updateBoolean(remuxToMkv)
                },
            )
        }
        if (downloadSubtitle && embedSubtitle) {
            item {
                PreferenceInfo(text = stringResource(id = R.string.embed_subtitles_mkv_msg))
            }
        }

        item { PreferenceSubtitle(text = stringResource(id = R.string.advanced_settings)) }
        item {
            PreferenceItem(
                title = stringResource(id = R.string.subtitle),
                icon = Icons.Outlined.Subtitles,
                description = stringResource(id = R.string.subtitle_desc),
            ) {
                navigateToSubtitlePage()
            }
        }
        item {
            PreferenceSwitchWithDivider(
                title = stringResource(id = R.string.format_sorting),
                icon = Icons.AutoMirrored.Outlined.Sort,
                description = stringResource(id = R.string.format_sorting_desc),
                isChecked = isFormatSortingEnabled,
                onChecked = {
                    isFormatSortingEnabled = !isFormatSortingEnabled
                    FORMAT_SORTING.updateBoolean(isFormatSortingEnabled)
                },
                onClick = { showFormatSorterDialog = true },
            )
        }
        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.clip_video),
                description = stringResource(id = R.string.clip_video_desc),
                icon = Icons.Outlined.ContentCut,
                isChecked = isVideoClipEnabled,
            ) {
                if (!isVideoClipEnabled) showVideoClipDialog = true
                else {
                    isVideoClipEnabled = false
                    VIDEO_CLIP.updateBoolean(false)
                }
            }
        }
        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.merge_audiostream),
                description = stringResource(id = R.string.merge_audiostream_desc),
                isChecked = mergeAudioStream,
                icon = Icons.Outlined.SpatialAudioOff,
                onClick = {
                    if (mergeAudioStream) {
                        mergeAudioStream = false
                        MERGE_MULTI_AUDIO_STREAM.updateBoolean(false)
                    } else {
                        showMergeAudioDialog = true
                    }
                },
            )
        }
    }

    if (showSongDialog) {
        SongChoiceDialog(choice = songChoice, onDismissRequest = { showSongDialog = false }) {
            songChoice = it
            SONG_DETAILS.updateInt(it)
        }
    }
    if (showAudioConvertDialog) {
        AudioConversionDialog(
            onDismissRequest = { showAudioConvertDialog = false },
            audioFormat = convertFormat,
            onConfirm = {
                convertFormat = it
                AUDIO_CONVERSION_FORMAT.updateInt(it)
            },
        )
    }
    if (showVideoQualityDialog) {
        VideoQualityDialog(
            videoQuality = videoQuality,
            onDismissRequest = { showVideoQualityDialog = false },
        ) {
            videoQuality = it
            VIDEO_QUALITY.updateInt(it)
        }
    }
    if (showVideoFormatDialog) {
        VideoFormatDialog(
            videoFormatPreference = videoFormat,
            onDismissRequest = { showVideoFormatDialog = false },
        ) {
            PreferenceUtil.encodeInt(VIDEO_FORMAT, it)
            videoFormat = it
        }
    }
    if (showFormatSorterDialog) {
        FormatSortingDialog(
            fields = sortingFields,
            onImport = {
                sortingFields =
                    DownloadUtil.DownloadPreferences.createFromPreferences().toFormatSorter()
            },
            onDismissRequest = { showFormatSorterDialog = false },
            showSwitch = false,
            onConfirm = {
                sortingFields = it
                SORTING_FIELDS.updateString(sortingFields)
            },
        )
    }
    if (showVideoClipDialog) {
        ExperimentalFeatureDialog(
            text = stringResource(id = R.string.clip_video_dialog_msg),
            onDismissRequest = { showVideoClipDialog = false },
        ) {
            isVideoClipEnabled = true
            VIDEO_CLIP.updateBoolean(true)
        }
    }
    if (showMergeAudioDialog) {
        ExperimentalFeatureDialog(
            text = stringResource(id = R.string.merge_audiostream_desc),
            onDismissRequest = { showMergeAudioDialog = false },
        ) {
            mergeAudioStream = true
            MERGE_MULTI_AUDIO_STREAM.updateBoolean(true)
        }
    }
}
