package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.CenteredList
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.MediaThumbnail
import com.junkfood.seal.ui.component.PageBottomBar
import com.junkfood.seal.ui.component.PageInsets
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PageSheet
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SealTopBar
import com.junkfood.seal.ui.component.slideAway
import com.junkfood.seal.ui.page.download.PlaylistSelectionDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.settings.format.AudioQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.SubtitleQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.VideoQuickSettingsDialog
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.AUDIO_FORMAT
import com.junkfood.seal.util.AUDIO_QUALITY
import com.junkfood.seal.util.DownloadType.Audio
import com.junkfood.seal.util.DownloadType.Subtitles
import com.junkfood.seal.util.DownloadType.Video
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PlaylistResult
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.VIDEO_FORMAT
import com.junkfood.seal.util.VIDEO_QUALITY
import com.junkfood.seal.util.forType
import com.junkfood.seal.util.toDurationText
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistSelectionPage(
    state: SelectionState.PlaylistSelection,
    downloader: DownloaderV2 = koinInject(),
    onDismissRequest: () -> Unit = {},
) {
    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    var showVideoPresetDialog by remember { mutableStateOf(false) }
    var showAudioPresetDialog by remember { mutableStateOf(false) }
    var showSubtitlePresetDialog by remember { mutableStateOf(false) }

    var selection by remember { mutableStateOf(emptyList<Int>()) }

    fun createTasks(preferences: DownloadUtil.DownloadPreferences) =
        TaskFactory.createWithPlaylistResult(
            playlistUrl = state.result.originalUrl ?: state.result.webpageUrl.toString(),
            indexList = selection,
            playlistResult = state.result,
            preferences = preferences,
        )

    val sheetState =
        androidx.compose.material.rememberModalBottomSheetState(
            initialValue = ModalBottomSheetValue.Hidden,
            skipHalfExpanded = true,
        )

    // Use Unit as key (always runs once when this composable first enters composition)
    // instead of `state`. Using `state` (a data class) as the key means LaunchedEffect
    // does NOT relaunch if the user fetches the same playlist URL a second time — Kotlin
    // data class equality makes the new and old PlaylistSelection objects compare equal,
    // so Compose skips the re-run and sheetState.show() is never called, leaving the
    // sheet permanently hidden. Using Unit guarantees the sheet always opens when this
    // composable is first composed (which happens exactly when selectionState transitions
    // from Idle → PlaylistSelection).
    LaunchedEffect(Unit) { sheetState.show() }
    val scope = rememberCoroutineScope()
    val onBack: () -> Unit = {
        // Sequential suspend pattern: hide first, then dismiss.
        // invokeOnCompletion fires even on cancellation (e.g. composition restarts),
        // which could call onDismissRequest() at the wrong time.
        scope.launch {
            sheetState.hide()
            onDismissRequest()
        }
    }

    BackHandler(onBack = onBack)

    var showConfigurationSheet by remember { mutableStateOf(false) }

    val configureSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    PageSheet(sheetState = sheetState) {
        PlaylistSelectionPageImpl(result = state.result, onDismissRequest = onBack) {
            selection = it
            showConfigurationSheet = true
        }
    }

    val onDismissConfigurationSheet: () -> Unit = {
        scope.launch { configureSheetState.slideAway(); showConfigurationSheet = false }
    }

    if (showConfigurationSheet) {

        SealModalBottomSheet(
            sheetState = configureSheetState,
            contentPadding = PaddingValues(),
            onDismissRequest = onDismissConfigurationSheet,
        ) {
            ConfigurePagePlaylistVariant(
                modifier = Modifier,
                initialDownloadType = state.type,
                preferences = preferences,
                onPreferencesUpdate = { preferences = it },
                onPresetEdit = { type ->
                    when (type) {
                        Audio -> showAudioPresetDialog = true

                        Video -> showVideoPresetDialog = true

                        Subtitles -> showSubtitlePresetDialog = true

                        else -> {}
                    }
                },
                onDismissRequest = onDismissConfigurationSheet,
                onDownload = {
                    downloader.enqueueAll(createTasks(preferences.forType(it)))
                    // The sheet can still be tapped while it slides out.
                    selection = emptyList()
                    onDismissConfigurationSheet()
                    onBack()
                },
            )
        }
    }

    if (showSubtitlePresetDialog) {
        SubtitleQuickSettingsDialog(
            onDismissRequest = { showSubtitlePresetDialog = false },
            onSave = { preferences = DownloadUtil.DownloadPreferences.createFromPreferences() },
        )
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
                preferences = DownloadUtil.DownloadPreferences.createFromPreferences()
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
                AUDIO_CONVERT.updateBoolean(customPreset && convertAudio)
                AUDIO_FORMAT.updateInt(preferredFormat)
                preferences = DownloadUtil.DownloadPreferences.createFromPreferences()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistSelectionPageImpl(
    result: PlaylistResult,
    onDismissRequest: () -> Unit = {},
    onConfirmSelection: (List<Int>) -> Unit,
) {
    val view = LocalView.current

    val selectedItems =
        rememberSaveable(
            saver =
                listSaver<MutableList<Int>, Int>(
                    save = {
                        if (it.isNotEmpty()) {
                            it.toList()
                        } else {
                            emptyList()
                        }
                    },
                    restore = { it.toMutableStateList() },
                )
        ) {
            mutableStateListOf()
        }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showDialog by remember { mutableStateOf(false) }
    val playlistCount = result.entries?.size ?: 0

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = PageInsets,
        topBar = {
            SealTopBar(
                title =
                    if (selectedItems.isEmpty()) stringResource(R.string.download_playlist)
                    else stringResource(R.string.selected_item_count).format(selectedItems.size),
                onNavigateBack = onDismissRequest,
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(
                        onClick = {
                            view.slightHapticFeedback()
                            showDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.PlaylistAdd,
                            contentDescription = stringResource(R.string.download_range_selection),
                        )
                    }
                },
            )
        },
        bottomBar = {
            val isAllSelected = selectedItems.size == playlistCount && playlistCount != 0
            PageBottomBar {
                Row(
                    modifier =
                        Modifier.weight(1f)
                            .heightIn(min = 48.dp)
                            .toggleable(value = isAllSelected, role = Role.Checkbox) {
                                view.slightHapticFeedback()
                                selectedItems.clear()
                                if (it) selectedItems.addAll(1..playlistCount)
                            },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = isAllSelected, onCheckedChange = null)
                    Text(
                        text = stringResource(R.string.select_all),
                        modifier = Modifier.padding(start = 14.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                DownloadButton(
                    text = stringResource(R.string.start_download),
                    onClick = {
                        view.slightHapticFeedback()
                        onConfirmSelection(selectedItems.toList())
                    },
                    enabled = selectedItems.isNotEmpty(),
                )
            }
        },
    ) { paddings ->
        CenteredList(paddings) {
            item {
                Text(
                    text = result.title ?: result.webpageUrl.orEmpty(),
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(
                items = result.entries ?: emptyList(),
                contentType = { _, _ -> "video" },
            ) { indexFromZero, entry ->
                val index = indexFromZero + 1
                TooltipBox(
                    state = rememberTooltipState(),
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text(text = entry.title ?: index.toString()) } },
                ) {
                    PlaylistRow(
                        picture = entry.thumbnailUrl,
                        title = entry.title ?: index.toString(),
                        author =
                            entry.channel ?: entry.uploader ?: result.channel ?: result.uploader,
                        duration = entry.duration?.takeIf { it > 0 }?.roundToInt()?.toDurationText(),
                        selected = selectedItems.contains(index),
                        onSelectedChange = {
                            if (it) selectedItems.add(index) else selectedItems.remove(index)
                        },
                    )
                }
            }
        }
    }
    if (showDialog) {
        PlaylistSelectionDialog(
            playlistInfo = result,
            onDismissRequest = { showDialog = false },
            onConfirm = {
                selectedItems.clear()
                selectedItems.addAll(it)
            },
        )
    }
}

@Composable
private fun PlaylistRow(
    picture: String?,
    title: String,
    author: String?,
    duration: String?,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .toggleable(
                    value = selected,
                    role = Role.Checkbox,
                    onValueChange = onSelectedChange,
                )
                .padding(horizontal = PageMargin, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selected, onCheckedChange = null)
        MediaThumbnail(
            model = picture,
            modifier = Modifier.padding(horizontal = 14.dp),
            label = duration,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!author.isNullOrEmpty()) {
                Text(
                    text = author,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
