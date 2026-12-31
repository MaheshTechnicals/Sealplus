package com.junkfood.seal.ui.page.settings.format

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.common.motion.materialSharedAxisX
import com.junkfood.seal.ui.common.stringState
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSingleChoiceItem
import com.junkfood.seal.ui.component.DialogSingleChoiceItemVariant
import com.junkfood.seal.ui.component.DialogSubtitle
import com.junkfood.seal.ui.component.DialogSwitchItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.OutlinedButtonChip
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.page.settings.DialogDescription
import com.junkfood.seal.ui.page.settings.SelectField
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.CONVERT_ASS
import com.junkfood.seal.util.CONVERT_LRC
import com.junkfood.seal.util.CONVERT_M4A
import com.junkfood.seal.util.CONVERT_MP3
import com.junkfood.seal.util.CONVERT_SRT
import com.junkfood.seal.util.CONVERT_SUBTITLE
import com.junkfood.seal.util.CONVERT_VTT
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FORMAT_COMPATIBILITY
import com.junkfood.seal.util.FORMAT_QUALITY
import com.junkfood.seal.util.M4A
import com.junkfood.seal.util.NOT_CONVERT
import com.junkfood.seal.util.NOT_SPECIFIED
import com.junkfood.seal.util.OPUS
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.RES_HIGHEST
import com.junkfood.seal.util.RES_LOWEST
import com.junkfood.seal.util.SUBTITLE_LANGUAGE
import com.junkfood.seal.util.ULTRA_LOW
import com.junkfood.seal.util.YtDlpText
import com.junkfood.seal.util.getStringDefault

private const val subtitleOptions = "https://github.com/yt-dlp/yt-dlp#subtitle-options"
private const val sortingFormats = "https://github.com/yt-dlp/yt-dlp#sorting-formats"

/** Asks before a feature is turned on that does not work with every video. */
@Composable
internal fun ExperimentalFeatureDialog(
    text: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    SealDialog(
        onDismissRequest = onDismissRequest,
        icon = Icons.Outlined.Science,
        title = { Text(stringResource(id = R.string.enable_experimental_feature)) },
        text = { Text(text) },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                onConfirm()
                onDismissRequest()
            }
        },
    )
}

@Composable
private fun VideoFormatChoice(selected: Int, onSelect: (Int) -> Unit) {
    for (format in listOf(FORMAT_COMPATIBILITY, FORMAT_QUALITY)) {
        DialogSingleChoiceItemVariant(
            title = PreferenceStrings.getVideoFormatLabel(format),
            desc = PreferenceStrings.getVideoFormatDescComp(format),
            selected = selected == format,
        ) {
            onSelect(format)
        }
    }
}

@Composable
fun VideoQuickSettingsDialog(
    videoResolution: Int,
    videoFormatPreference: Int,
    onResolutionSelect: (Int) -> Unit,
    onFormatSelect: (Int) -> Unit,
    onSave: () -> Unit = {},
    onDismissRequest: () -> Unit = {},
) {
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(id = R.string.edit_preset)) },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismissRequest)
        },
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.save)) {
                onSave()
                onDismissRequest()
            }
        },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogSubtitle(text = stringResource(R.string.video_format_preference))
                VideoFormatChoice(selected = videoFormatPreference, onSelect = onFormatSelect)
                SelectField(
                    label = stringResource(R.string.video_resolution),
                    value = PreferenceStrings.getVideoResolutionDesc(videoResolution),
                    options = (RES_HIGHEST..RES_LOWEST).toList(),
                    optionText = { PreferenceStrings.getVideoResolutionDesc(it) },
                    onSelect = onResolutionSelect,
                    modifier = Modifier.padding(horizontal = 24.dp).padding(top = 12.dp),
                )
            }
        },
    )
}

@Preview
@Composable
private fun VideoPreview() {
    VideoQuickSettingsDialog(
        videoResolution = RES_HIGHEST,
        videoFormatPreference = FORMAT_QUALITY,
        onResolutionSelect = {},
        onFormatSelect = {},
    )
}

/** An audio format to look for, or one that the file is converted to. */
private data class AudioFormatOption(val format: Int, val isConversion: Boolean) {
    @Composable
    fun text(): String =
        if (isConversion) PreferenceStrings.getAudioConvertDesc(format)
        else PreferenceStrings.getAudioFormatDesc(format)
}

private val AudioFormatOptions =
    (OPUS..M4A).map { AudioFormatOption(it, isConversion = false) } +
        (CONVERT_MP3..CONVERT_M4A).map { AudioFormatOption(it, isConversion = true) }

@Composable
fun AudioQuickSettingsDialog(
    modifier: Modifier = Modifier,
    preferences: DownloadUtil.DownloadPreferences,
    onDismissRequest: () -> Unit = {},
    useCustomAudioPreset: Boolean,
    onCustomPresetToggle: (Boolean) -> Unit,
    convertAudio: Boolean,
    preferredFormat: Int,
    conversionFormat: Int,
    onConvertToggled: (Boolean) -> Unit,
    onPreferredSelect: (Int) -> Unit,
    onConversionSelect: (Int) -> Unit,
    audioQuality: Int,
    onQualitySelect: (Int) -> Unit,
    onSave: () -> Unit,
) {
    var editingPreset by remember { mutableStateOf(false) }
    SealDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.edit_preset)) },
        isList = true,
        text = {
            AnimatedContent(
                targetState = editingPreset,
                transitionSpec = {
                    materialSharedAxisX(initialOffsetX = { it / 5 }, targetOffsetX = { -it / 5 })
                        .using(SizeTransform())
                },
                label = "preset",
            ) { isEditing ->
                if (!isEditing) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        DialogSubtitle(text = stringResource(R.string.presets))
                        DialogSingleChoiceItemVariant(
                            title = stringResource(R.string.best_quality),
                            desc = stringResource(R.string.best_quality_desc),
                            selected = !useCustomAudioPreset,
                            onClick = { onCustomPresetToggle(false) },
                        )
                        DialogSingleChoiceItemVariant(
                            title = stringResource(R.string.custom),
                            desc =
                                PreferenceStrings.getAudioPresetText(
                                    preferences.copy(useCustomAudioPreset = true)
                                ),
                            selected = useCustomAudioPreset,
                            action =
                                if (useCustomAudioPreset) {
                                    { EditPresetButton(onClick = { editingPreset = true }) }
                                } else null,
                            onClick = { onCustomPresetToggle(true) },
                        )
                    }
                } else {
                    Column(
                        modifier =
                            Modifier.verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SelectField(
                            label = stringResource(R.string.audio_format),
                            value =
                                AudioFormatOption(
                                        format =
                                            if (convertAudio) conversionFormat
                                            else preferredFormat,
                                        isConversion = convertAudio,
                                    )
                                    .text(),
                            options = AudioFormatOptions,
                            optionText = { it.text() },
                            onSelect = {
                                if (it.isConversion) onConversionSelect(it.format)
                                else onPreferredSelect(it.format)
                                onConvertToggled(it.isConversion)
                            },
                        )
                        SelectField(
                            label = stringResource(R.string.audio_quality),
                            value =
                                if (convertAudio) stringResource(R.string.unavailable)
                                else PreferenceStrings.getAudioQualityDesc(audioQuality),
                            options = (NOT_SPECIFIED..ULTRA_LOW).toList(),
                            optionText = { PreferenceStrings.getAudioQualityDesc(it) },
                            onSelect = onQualitySelect,
                            enabled = !convertAudio,
                        )
                    }
                }
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismissRequest)
        },
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.save)) {
                onSave()
                onDismissRequest()
            }
        },
    )
}

@Composable
private fun EditPresetButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.padding(horizontal = 8.dp)) {
        Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.edit),
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AudioConversionDialog(
    onDismissRequest: () -> Unit,
    audioFormat: Int,
    onConfirm: (Int) -> Unit = {},
) {
    var selected by remember { mutableIntStateOf(audioFormat) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.convert_audio_format)) },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                AUDIO_CONVERSION_FORMAT.updateInt(selected)
                onConfirm(selected)
                onDismissRequest()
            }
        },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogDescription(text = stringResource(R.string.convert_audio_format_desc))
                for (format in CONVERT_MP3..CONVERT_M4A) {
                    DialogSingleChoiceItem(
                        text = PreferenceStrings.getAudioConvertDesc(format),
                        selected = selected == format,
                    ) {
                        selected = format
                    }
                }
            }
        },
    )
}

@Composable
@Preview
fun VideoFormatDialog(
    videoFormatPreference: Int = FORMAT_COMPATIBILITY,
    onDismissRequest: () -> Unit = {},
    onConfirm: (Int) -> Unit = {},
) {
    var preference by remember { mutableIntStateOf(videoFormatPreference) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.video_format_preference)) },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                onConfirm(preference)
                onDismissRequest()
            }
        },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                VideoFormatChoice(selected = preference, onSelect = { preference = it })
            }
        },
    )
}

@Composable
fun FormatSortingDialog(
    fields: String,
    showSwitch: Boolean = false,
    toggleableValue: Boolean = false,
    onSwitchChecked: (Boolean) -> Unit = {},
    onImport: () -> Unit = {},
    onDismissRequest: () -> Unit = {},
    onConfirm: (String) -> Unit = {},
) {
    // Counts imports, so that importing also replaces edited text when [fields] did not change.
    var importCount by remember { mutableIntStateOf(0) }
    var sortingFields by remember(fields, importCount) { mutableStateOf(fields) }
    val isValid = YtDlpText.isSortingValid(sortingFields)
    val uriHandler = LocalUriHandler.current
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.format_sorting)) },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton(text = stringResource(id = R.string.save), enabled = isValid) {
                onConfirm(YtDlpText.sortingFields(sortingFields))
                onDismissRequest()
            }
        },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogDescription(text = stringResource(R.string.format_sorting_desc))
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    value = sortingFields,
                    onValueChange = { sortingFields = it },
                    isError = !isValid,
                    supportingText =
                        if (isValid) null else ({ Text(stringResource(R.string.invalid_input)) }),
                    leadingIcon = { Text(text = "-S", fontFamily = FontFamily.Monospace) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = MaterialTheme.shapes.medium,
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButtonChip(
                        label = stringResource(id = R.string.import_from_preferences),
                        icon = Icons.Outlined.SettingsSuggest,
                    ) {
                        onImport()
                        importCount++
                    }
                    OutlinedButtonChip(
                        label = stringResource(R.string.yt_dlp_docs),
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    ) {
                        uriHandler.openUri(sortingFormats)
                    }
                }
                if (showSwitch) {
                    DialogSwitchItem(
                        modifier = Modifier.padding(top = 8.dp),
                        text = stringResource(id = R.string.use_format_sorting),
                        value = toggleableValue,
                        onValueChange = onSwitchChecked,
                    )
                }
            }
        },
    )
}

@Preview
@Composable
private fun FormatSortingDialogPreview() {
    var value by remember { mutableStateOf(false) }
    FormatSortingDialog(
        fields = "",
        showSwitch = true,
        toggleableValue = value,
        onSwitchChecked = { value = it },
    )
}

@Composable
fun VideoQualityDialog(
    videoQuality: Int = 0,
    onDismissRequest: () -> Unit = {},
    onConfirm: (Int) -> Unit = {},
) {
    var videoResolution by remember { mutableIntStateOf(videoQuality) }

    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.video_quality)) },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                onConfirm(videoResolution)
                onDismissRequest()
            }
        },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogDescription(text = stringResource(R.string.video_quality_desc))
                for (resolution in RES_HIGHEST..RES_LOWEST) {
                    DialogSingleChoiceItem(
                        text = PreferenceStrings.getVideoResolutionDesc(resolution),
                        selected = videoResolution == resolution,
                    ) {
                        videoResolution = resolution
                    }
                }
            }
        },
    )
}

@Composable
fun SubtitleLanguageDialog(onDismissRequest: () -> Unit) {
    val languages by SUBTITLE_LANGUAGE.stringState
    SubtitleLanguageDialogImpl(
        onDismissRequest = onDismissRequest,
        initialLanguages = languages,
        onConfirm = { SUBTITLE_LANGUAGE.updateString(it) },
    )
}

@Composable
@Preview
private fun SubtitleLanguageDialogImpl(
    onDismissRequest: () -> Unit = {},
    initialLanguages: String = "en.*,.*-orig",
    onConfirm: (String) -> Unit = {},
) {
    var languages by remember(initialLanguages) { mutableStateOf(initialLanguages) }
    val uriHandler = LocalUriHandler.current
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(id = R.string.subtitle_language)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(text = stringResource(id = R.string.subtitle_language_desc))
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    value = languages,
                    onValueChange = { languages = it },
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    isError = !YtDlpText.isSubtitleLanguageValid(languages),
                    label = { Text(stringResource(id = R.string.subtitle_language)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = MaterialTheme.shapes.medium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButtonChip(
                        label = stringResource(id = R.string.reset),
                        icon = Icons.Outlined.Sync,
                    ) {
                        languages = SUBTITLE_LANGUAGE.getStringDefault()
                    }
                    OutlinedButtonChip(
                        label = stringResource(R.string.yt_dlp_docs),
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    ) {
                        uriHandler.openUri(subtitleOptions)
                    }
                }
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton(enabled = YtDlpText.isSubtitleLanguageValid(languages)) {
                onConfirm(languages)
                onDismissRequest()
            }
        },
    )
}

/** The languages and the file type of a download of the subtitles alone. */
@Composable
fun SubtitleQuickSettingsDialog(onDismissRequest: () -> Unit, onSave: () -> Unit) {
    val savedLanguages by SUBTITLE_LANGUAGE.stringState
    var languages by remember(savedLanguages) { mutableStateOf(savedLanguages) }
    var fileType by CONVERT_SUBTITLE.intState
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(id = R.string.edit_preset)) },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismissRequest)
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.save),
                enabled = YtDlpText.isSubtitleLanguageValid(languages) && languages.isNotBlank(),
            ) {
                SUBTITLE_LANGUAGE.updateString(languages.trim())
                CONVERT_SUBTITLE.updateInt(fileType)
                onSave()
                onDismissRequest()
            }
        },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    value = languages,
                    onValueChange = { languages = it },
                    isError = !YtDlpText.isSubtitleLanguageValid(languages),
                    label = { Text(stringResource(id = R.string.subtitle_language)) },
                    supportingText = { Text(stringResource(R.string.subtitle_language_desc)) },
                    trailingIcon = {
                        IconButton(onClick = { languages = SUBTITLE_LANGUAGE.getStringDefault() }) {
                            Icon(
                                imageVector = Icons.Outlined.Sync,
                                contentDescription = stringResource(R.string.reset),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                DialogSubtitle(text = stringResource(R.string.subtitles_file_type))
                for (type in
                    listOf(NOT_CONVERT, CONVERT_SRT, CONVERT_VTT, CONVERT_ASS, CONVERT_LRC)) {
                    DialogSingleChoiceItem(
                        text = PreferenceStrings.getSubtitleFileType(type),
                        selected = fileType == type,
                    ) {
                        fileType = type
                    }
                }
            }
        },
    )
}

@Composable
fun SubtitleConversionDialog(onDismissRequest: () -> Unit) {
    var currentFormat by CONVERT_SUBTITLE.intState
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(id = R.string.convert_subtitle)) },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                CONVERT_SUBTITLE.updateInt(currentFormat)
                onDismissRequest()
            }
        },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogDescription(text = stringResource(id = R.string.convert_subtitle_desc))
                for (format in NOT_CONVERT..CONVERT_VTT) {
                    DialogSingleChoiceItem(
                        text = PreferenceStrings.getSubtitleConversionFormat(format),
                        selected = currentFormat == format,
                    ) {
                        currentFormat = format
                    }
                }
            }
        },
    )
}
