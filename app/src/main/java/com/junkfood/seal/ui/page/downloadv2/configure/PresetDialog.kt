package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.junkfood.seal.ui.page.settings.format.AudioQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.SubtitleQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.VideoQuickSettingsDialog
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.AUDIO_FORMAT
import com.junkfood.seal.util.AUDIO_QUALITY
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadType.Audio
import com.junkfood.seal.util.DownloadType.Subtitles
import com.junkfood.seal.util.DownloadType.Video
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.VIDEO_FORMAT
import com.junkfood.seal.util.VIDEO_QUALITY

/** Edits what "Preset" means for a download of this [type]. It also counts for all later ones. */
@Composable
internal fun PresetDialog(
    type: DownloadType?,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val update = { onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences()) }
    when (type) {
        Subtitles ->
            SubtitleQuickSettingsDialog(onDismissRequest = onDismissRequest, onSave = update)

        Video -> {
            var res by remember(preferences) { mutableIntStateOf(preferences.videoResolution) }
            var format by remember(preferences) { mutableIntStateOf(preferences.videoFormat) }

            VideoQuickSettingsDialog(
                videoResolution = res,
                videoFormatPreference = format,
                onResolutionSelect = { res = it },
                onFormatSelect = { format = it },
                onDismissRequest = onDismissRequest,
                onSave = {
                    VIDEO_FORMAT.updateInt(format)
                    VIDEO_QUALITY.updateInt(res)
                    update()
                },
            )
        }

        Audio -> {
            var quality by remember(preferences) { mutableIntStateOf(preferences.audioQuality) }
            var customPreset by
                remember(preferences) { mutableStateOf(preferences.useCustomAudioPreset) }
            var conversionFmt by
                remember(preferences) { mutableIntStateOf(preferences.audioConvertFormat) }
            var convertAudio by remember(preferences) { mutableStateOf(preferences.convertAudio) }
            var preferredFormat by remember(preferences) { mutableIntStateOf(preferences.audioFormat) }

            AudioQuickSettingsDialog(
                modifier = Modifier,
                preferences = preferences,
                audioQuality = quality,
                onQualitySelect = { quality = it },
                useCustomAudioPreset = customPreset,
                onCustomPresetToggle = { customPreset = it },
                convertAudio = convertAudio,
                onConvertToggled = { convertAudio = it },
                conversionFormat = conversionFmt,
                onConversionSelect = { conversionFmt = it },
                preferredFormat = preferredFormat,
                onPreferredSelect = { preferredFormat = it },
                onDismissRequest = onDismissRequest,
                onSave = {
                    AUDIO_QUALITY.updateInt(quality)
                    USE_CUSTOM_AUDIO_PRESET.updateBoolean(customPreset)
                    AUDIO_CONVERSION_FORMAT.updateInt(conversionFmt)
                    AUDIO_CONVERT.updateBoolean(customPreset && convertAudio)
                    AUDIO_FORMAT.updateInt(preferredFormat)
                    update()
                },
            )
        }

        else -> {}
    }
}
