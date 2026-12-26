package com.junkfood.seal.ui.page.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.rememberStoragePermissionRequester
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.PageBottomBar
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PasteButton
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.ui.component.SegmentedChoice
import com.junkfood.seal.ui.component.SingleSelectChip
import com.junkfood.seal.ui.page.settings.format.AudioQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.VideoQuickSettingsDialog
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.AUDIO_FORMAT
import com.junkfood.seal.util.AUDIO_QUALITY
import com.junkfood.seal.util.CONVERT_M4A
import com.junkfood.seal.util.CONVERT_MP3
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.FORMAT_COMPATIBILITY
import com.junkfood.seal.util.FORMAT_QUALITY
import com.junkfood.seal.util.HIGH
import com.junkfood.seal.util.LOW
import com.junkfood.seal.util.M4A
import com.junkfood.seal.util.MEDIUM
import com.junkfood.seal.util.NOT_SPECIFIED
import com.junkfood.seal.util.OPUS
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.RES_1080P
import com.junkfood.seal.util.RES_1440P
import com.junkfood.seal.util.RES_2160P
import com.junkfood.seal.util.RES_480P
import com.junkfood.seal.util.RES_720P
import com.junkfood.seal.util.RES_HIGHEST
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.VIDEO_FORMAT
import com.junkfood.seal.util.VIDEO_QUALITY
import com.junkfood.seal.util.findURLsFromString
import com.junkfood.seal.util.makeToast
import org.koin.compose.koinInject

/** Room for about 2000 links. The text is kept in the saved state, which has a size limit. */
private const val MAX_URL_TEXT_LENGTH = 100_000

private val VideoResolutions =
    listOf(RES_HIGHEST, RES_2160P, RES_1440P, RES_1080P, RES_720P, RES_480P)

private val AudioQualities = listOf(NOT_SPECIFIED, HIGH, MEDIUM, LOW)

/** Adds the [urls] that [text] does not contain yet, each on its own line. */
internal fun appendNewUrls(text: String, urls: List<String>): String {
    val newUrls = urls.distinct() - findURLsFromString(text).toSet()
    return (listOf(text.trimEnd()) + newUrls).filter { it.isNotEmpty() }.joinToString("\n")
}

/** The audio format these settings lead to (see DownloadUtil), or null for the best one. */
internal fun getBatchAudioFormat(preferences: DownloadUtil.DownloadPreferences): String? =
    with(preferences) {
        when {
            !useCustomAudioPreset -> null
            convertAudio && audioConvertFormat == CONVERT_MP3 -> "MP3"
            convertAudio && audioConvertFormat == CONVERT_M4A -> "M4A"
            audioFormat == OPUS -> "OPUS"
            audioFormat == M4A -> "M4A"
            else -> null
        }
    }

/** Downloads many links with the same settings. */
@Composable
fun BatchUrlImportPage(onNavigateBack: () -> Unit, downloader: DownloaderV2 = koinInject()) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val requestStoragePermission = rememberStoragePermissionRequester()

    var urlText by rememberSaveable { mutableStateOf("") }
    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    var selectedType by remember {
        mutableStateOf(if (preferences.extractAudio) DownloadType.Audio else DownloadType.Video)
    }
    var showVideoPresetDialog by remember { mutableStateOf(false) }
    var showAudioPresetDialog by remember { mutableStateOf(false) }

    val detectedUrls = remember(urlText) { findURLsFromString(urlText).distinct() }

    // Without the custom preset, the saved audio settings are not used for the download.
    val isConverting = preferences.useCustomAudioPreset && preferences.convertAudio
    val audioFormat =
        if (preferences.useCustomAudioPreset) preferences.audioFormat else NOT_SPECIFIED
    val audioQuality =
        if (preferences.useCustomAudioPreset) preferences.audioQuality else NOT_SPECIFIED

    fun updatePreferences() {
        preferences = DownloadUtil.DownloadPreferences.createFromPreferences()
    }

    fun updateAudioPreset(format: Int, quality: Int, convert: Boolean) {
        AUDIO_FORMAT.updateInt(format)
        AUDIO_QUALITY.updateInt(quality)
        AUDIO_CONVERT.updateBoolean(convert)
        USE_CUSTOM_AUDIO_PRESET.updateBoolean(
            format != NOT_SPECIFIED || quality != NOT_SPECIFIED || convert
        )
        updatePreferences()
    }

    fun download() {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            context.makeToast(PreferenceUtil.getNetworkErrorMessage())
            return
        }
        requestStoragePermission {
            val chosen = preferences.copy(extractAudio = selectedType == DownloadType.Audio)
            downloader.enqueueUrls(detectedUrls, chosen)
            context.makeToast(R.string.task_added)
            onNavigateBack()
        }
    }

    SealPage(
        title = stringResource(R.string.batch_url_import),
        modifier = Modifier.imePadding(),
        onNavigateBack = onNavigateBack,
        bottomBar = {
            PageBottomBar {
                Text(
                    text = pluralStringResource(R.plurals.link_count, detectedUrls.size, detectedUrls.size),
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DownloadButton(
                    text = stringResource(R.string.download),
                    onClick = ::download,
                    enabled = detectedUrls.isNotEmpty(),
                )
            }
        },
    ) {
        item(key = "links") {
            ToolTextField(
                value = urlText,
                onValueChange = { urlText = it.take(MAX_URL_TEXT_LENGTH) },
                placeholder = stringResource(R.string.batch_url_hint),
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
                label = stringResource(R.string.video_links),
                singleLine = false,
                minLines = 5,
                maxLines = 12,
                textStyle = MaterialTheme.typography.bodyMedium,
                // Not the keyboard for links: it has no key for a new line.
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            ) {
                Column {
                    PasteButton {
                        val urls = findURLsFromString(clipboardManager.getText()?.text.orEmpty())
                        if (urls.isEmpty()) {
                            context.makeToast(R.string.paste_fail_msg)
                        } else {
                            urlText = appendNewUrls(urlText, urls).take(MAX_URL_TEXT_LENGTH)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            context.makeToast(R.string.urls_pasted)
                        }
                    }
                    if (urlText.isNotEmpty()) ClearButton { urlText = "" }
                }
            }
        }

        item(key = "type") {
            SegmentedChoice(
                options = listOf(DownloadType.Video, DownloadType.Audio),
                selected = selectedType,
                label = {
                    stringResource(if (it == DownloadType.Audio) R.string.audio else R.string.video)
                },
                onSelect = {
                    selectedType = it
                    EXTRACT_AUDIO.updateBoolean(it == DownloadType.Audio)
                    updatePreferences()
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp),
            )
        }

        val isAudio = selectedType == DownloadType.Audio
        item(key = "settings header") {
            SectionHeader(
                text =
                    stringResource(
                        if (isAudio) R.string.audio_settings else R.string.video_settings
                    ),
                modifier = Modifier.padding(top = 12.dp),
            ) {
                IconButton(
                    onClick = {
                        if (isAudio) showAudioPresetDialog = true else showVideoPresetDialog = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.edit),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (isAudio) {
                PresetChips(
                    label = stringResource(R.string.quality),
                    options = AudioQualities,
                    selected = audioQuality,
                    best = NOT_SPECIFIED,
                    text = { PreferenceStrings.getAudioQualityDesc(it) },
                    onSelect = { updateAudioPreset(audioFormat, it, isConverting) },
                )
            } else {
                PresetChips(
                    label = stringResource(R.string.resolution),
                    options = VideoResolutions,
                    selected = preferences.videoResolution,
                    best = RES_HIGHEST,
                    text = { PreferenceStrings.getVideoResolutionDesc(it) },
                    onSelect = {
                        VIDEO_QUALITY.updateInt(it)
                        updatePreferences()
                    },
                )
            }
        }

        item(key = "format") {
            ToolOption(stringResource(R.string.format)) {
                if (isAudio) {
                    val format = getBatchAudioFormat(preferences)
                    SegmentedChoice(
                        // MP3 is only there when the settings convert to it.
                        options = listOf(null, "OPUS", "M4A", format).distinct(),
                        selected = format,
                        label = { it ?: stringResource(R.string.quality_best) },
                        onSelect = {
                            if (it != format) {
                                val newFormat =
                                    when (it) {
                                        "OPUS" -> OPUS
                                        "M4A" -> M4A
                                        else -> NOT_SPECIFIED
                                    }
                                updateAudioPreset(newFormat, audioQuality, convert = false)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SegmentedChoice(
                        options = listOf(FORMAT_QUALITY, FORMAT_COMPATIBILITY),
                        selected = preferences.videoFormat,
                        label = { PreferenceStrings.getVideoFormatLabel(it) },
                        onSelect = {
                            VIDEO_FORMAT.updateInt(it)
                            updatePreferences()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (detectedUrls.isNotEmpty()) {
            item(key = "found header") {
                SectionHeader(
                    text = stringResource(R.string.video_links),
                    modifier = Modifier.animateItem().padding(top = 20.dp),
                    count = detectedUrls.size,
                )
            }
            items(items = detectedUrls, key = { it }) { url ->
                Text(
                    text = url,
                    modifier =
                        Modifier.animateItem().padding(horizontal = PageMargin, vertical = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showVideoPresetDialog) {
        var res by remember(preferences) { mutableIntStateOf(preferences.videoResolution) }
        var format by remember(preferences) { mutableIntStateOf(preferences.videoFormat) }
        VideoQuickSettingsDialog(
            videoResolution = res,
            videoFormatPreference = format,
            onResolutionSelect = { res = it },
            onFormatSelect = { format = it },
            onDismissRequest = { showVideoPresetDialog = false },
            onSave = {
                VIDEO_FORMAT.updateInt(format)
                VIDEO_QUALITY.updateInt(res)
                updatePreferences()
            },
        )
    }

    if (showAudioPresetDialog) {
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
            onDismissRequest = { showAudioPresetDialog = false },
            onSave = {
                AUDIO_QUALITY.updateInt(quality)
                USE_CUSTOM_AUDIO_PRESET.updateBoolean(customPreset)
                AUDIO_CONVERSION_FORMAT.updateInt(conversionFmt)
                AUDIO_CONVERT.updateBoolean(convertAudio)
                AUDIO_FORMAT.updateInt(preferredFormat)
                updatePreferences()
            },
        )
    }
}

/**
 * Some values of a setting that has more of them. The settings dialog can also set one of the
 * others, and then that one is here too.
 */
@Composable
private fun PresetChips(
    label: String,
    options: List<Int>,
    selected: Int,
    best: Int,
    text: @Composable (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    ToolOption(label = label) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (options + selected).distinct().forEach { option ->
                SingleSelectChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = {
                        Text(
                            if (option == best) stringResource(R.string.quality_best)
                            else text(option)
                        )
                    },
                )
            }
        }
    }
}
