package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.outlined.Public
import androidx.annotation.StringRes
import com.junkfood.seal.ui.page.settings.format.SubtitleQuickSettingsDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.VideoFile

import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NewLabel
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.ui.common.HapticFeedback.longPressHapticFeedback
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.motion.materialSharedAxisX
import com.junkfood.seal.ui.page.settings.network.ProxyEditDialog
import com.junkfood.seal.ui.page.settings.network.ProxySelector
import com.junkfood.seal.ui.component.ButtonChip
import com.junkfood.seal.ui.component.DrawerSheetSubtitle
import com.junkfood.seal.ui.component.GradientCircularProgressIndicator
import com.junkfood.seal.ui.component.OutlinedButtonWithIcon
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SealModalBottomSheetM2Variant
import com.junkfood.seal.ui.component.SingleChoiceChip
import com.junkfood.seal.ui.component.SingleChoiceSegmentedButton
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.ui.page.command.TemplatePickerDialog
import com.junkfood.seal.ui.page.downloadv2.configure.ActionButton.Download
import com.junkfood.seal.ui.page.downloadv2.configure.ActionButton.FetchInfo
import com.junkfood.seal.ui.page.downloadv2.configure.ActionButton.StartTask
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Configure
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Error
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.InputUrl
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Loading
import com.junkfood.seal.ui.page.settings.command.CommandTemplateDialog
import com.junkfood.seal.ui.page.settings.format.AudioQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.FormatSortingDialog
import com.junkfood.seal.ui.page.settings.format.VideoQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.network.CookiesQuickSettingsDialog
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.AUDIO_FORMAT
import com.junkfood.seal.util.AUDIO_QUALITY
import com.junkfood.seal.util.COOKIES
import com.junkfood.seal.util.CUSTOM_COMMAND
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadType.Audio
import com.junkfood.seal.util.DownloadType.Command
import com.junkfood.seal.util.DownloadType.Playlist
import com.junkfood.seal.util.DownloadType.Subtitles
import com.junkfood.seal.util.DownloadType.Video
import com.junkfood.seal.util.DownloadType.entries
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.DownloadUtil.toFormatSorter
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.FORMAT_SELECTION
import com.junkfood.seal.util.FORMAT_SORTING
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.ProxyStore
import com.junkfood.seal.util.SiteAccess
import com.junkfood.seal.util.SORTING_FIELDS
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.TEMPLATE_ID
import com.junkfood.seal.util.NOT_CONVERT
import com.junkfood.seal.util.forType
import com.junkfood.seal.util.languageNames
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.VIDEO_FORMAT
import com.junkfood.seal.util.VIDEO_QUALITY
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun DownloadType.label(): String =
    stringResource(
        when (this) {
            Audio -> R.string.audio
            Video -> R.string.video
            Command -> R.string.commands
            Playlist -> R.string.playlist
            Subtitles -> R.string.subtitle
        }
    )

private val DownloadType.icon: ImageVector
    @Composable
    get() =
        when (this) {
            Video -> Icons.Outlined.VideoFile
            Audio -> Icons.Outlined.MusicNote
            Playlist -> Icons.AutoMirrored.Outlined.PlaylistPlay
            Command -> Icons.Outlined.Code
            Subtitles -> Icons.Outlined.Subtitles
        }

val PreferencesMock = DownloadUtil.DownloadPreferences.EMPTY

data class Config(
    val downloadType: DownloadType? = PreferenceUtil.getDownloadType(),
    val typeEntries: List<DownloadType> =
        listOfNotNull(
            Audio,
            Video,
            Subtitles,
            Playlist,
            Command.takeIf { CUSTOM_COMMAND.getBoolean() },
        ),
    val useFormatSelection: Boolean = FORMAT_SELECTION.getBoolean(),
    val savedLinks: Set<String> = PreferenceUtil.getSavedLinks(),
) {
    companion object {
        fun updatePreferences(newValue: Config, oldValue: Config) {
            with(newValue) {
                if (downloadType != oldValue.downloadType) {
                    downloadType?.let { PreferenceUtil.updateDownloadType(it) }
                }
                if (useFormatSelection != oldValue.useFormatSelection) {
                    FORMAT_SELECTION.updateBoolean(useFormatSelection)
                }
                if (savedLinks != oldValue.savedLinks) {
                    PreferenceUtil.updateSavedLinks(savedLinks)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDialog(
    modifier: Modifier = Modifier,
    config: Config,
    sheetState: SheetState,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
    state: DownloadDialogViewModel.SheetState = InputUrl(),
    onNavigateToCookieGeneratorPage: (String) -> Unit = {},
    onActionPost: (Action) -> Unit = {},
) {
    var showVideoPresetDialog by remember { mutableStateOf(false) }
    var showAudioPresetDialog by remember { mutableStateOf(false) }
    var showSubtitlePresetDialog by remember { mutableStateOf(false) }

    SealModalBottomSheet(
        sheetState = sheetState,
        contentPadding = PaddingValues(),
        onDismissRequest = { onActionPost(Action.HideSheet) },
    ) {
        DownloadDialogContent(
            modifier = modifier,
            state = state,
            config = config,
            preferences = preferences,
            onPreferencesUpdate = onPreferencesUpdate,
            onPresetEdit = { type ->
                when (type) {
                    Audio -> showAudioPresetDialog = true

                    Video -> showVideoPresetDialog = true

                    Subtitles -> showSubtitlePresetDialog = true

                    else -> {}
                }
            },
            onNavigateToCookieGeneratorPage = onNavigateToCookieGeneratorPage,
            onActionPost = onActionPost,
        )
    }

    if (showSubtitlePresetDialog) {
        SubtitleQuickSettingsDialog(
            onDismissRequest = { showSubtitlePresetDialog = false },
            onSave = {
                onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
            },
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
                onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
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
                onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
            },
        )
    }
}

@Composable
private fun ErrorPage(modifier: Modifier = Modifier, state: Error, onActionPost: (Action) -> Unit) {
    val view = LocalView.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val url =
        state.action.run {
            when (this) {
                is Action.FetchFormats -> url
                is Action.FetchPlaylist -> url
                else -> {
                    // Gracefully handle any non-fetch action that ends up in Error state —
                    // show an empty URL rather than crashing. Log for diagnostics.
                    android.util.Log.w("DownloadDialogV2", "ErrorPage shown for unexpected action type: ${this::class.simpleName}")
                    ""
                }
            }
        }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(R.string.fetch_info_error_msg),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
        val need = remember(state) { SiteAccess.needOf(state.throwable.message, url) }
        // The app says it in its own words then.
        if (need != SiteAccess.Need.OtherCountry) {
            Text(
                text = state.throwable.message.toString(),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier.padding(vertical = 16.dp, horizontal = 20.dp).fillMaxWidth(),
                maxLines = 20,
                overflow = TextOverflow.Clip,
            )
        }

        var userName by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        if (need?.isAboutProxy == true) {
            CountryFields(url = url, need = need, message = state.throwable.message)
        } else if (need != null && url.isNotEmpty()) {
            AccessFields(
                need = need,
                userName = userName,
                onUserNameChange = { userName = it },
                password = password,
                onPasswordChange = { password = it },
            )
        }

        Row(modifier = Modifier) {
            FilledTonalButton(
                onClick = {
                    when {
                        password.isEmpty() -> {}
                        need == SiteAccess.Need.VideoPassword ->
                            SiteAccess.setVideoPassword(url, password)
                        userName.isNotEmpty() -> SiteAccess.setLogin(url, userName.trim(), password)
                    }
                    onActionPost(state.action)
                }
            ) {
                Text(stringResource(R.string.retry))
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    view.longPressHapticFeedback()
                    clipboardManager.setText(
                        AnnotatedString(
                            App.getVersionReport() + "\nURL: ${url}\n${state.throwable.message}"
                        )
                    )
                    context.makeToast(R.string.error_copied)
                }
            ) {
                Text(stringResource(R.string.copy_error_report))
            }
        }
    }
}

/** For a video that its site does not show in this country. */
@Composable
private fun CountryFields(url: String, need: SiteAccess.Need, message: String?) {
    var chosenId by remember(url) { mutableStateOf(CountryAccess.proxyFor(url)?.id) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text =
                stringResource(
                    when (need) {
                        SiteAccess.Need.WorkingProxy -> R.string.needs_working_proxy
                        SiteAccess.Need.OtherProxy -> R.string.needs_other_proxy
                        else -> R.string.needs_other_country
                    }
                ),
            modifier = Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.titleSmall,
        )
        CountryAccess.countriesIn(message)?.let {
            Text(
                text = stringResource(R.string.needs_other_country_only, it),
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            text =
                stringResource(
                    if (need == SiteAccess.Need.OtherProxy) R.string.needs_other_proxy_desc
                    else R.string.needs_other_country_desc
                ),
            modifier = Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProxySelector(
            selectedId = chosenId,
            onSelect = {
                chosenId = it.id
                CountryAccess.choose(url, it.id)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            errorMessage = message,
        )
    }
}

/** Lets the user download [urls] through a proxy from the start, for example for another country. */
@Composable
private fun ProxyChoice(urls: List<String>, chosenId: String?, onChoose: (String?) -> Unit) {
    var isAdding by remember { mutableStateOf(false) }

    fun choose(id: String?) {
        urls.forEach { CountryAccess.choose(it, id) }
        onChoose(id)
    }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            Row(
                modifier =
                    Modifier.fillMaxWidth().toggleable(value = chosenId != null, role = Role.Switch) { isOn ->
                        if (!isOn) choose(null)
                        else ProxyStore.default?.let { choose(it.id) } ?: run { isAdding = true }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.proxy_use_one),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = stringResource(R.string.proxy_use_one_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = chosenId != null, onCheckedChange = null)
            }
            if (chosenId != null) {
                ProxySelector(
                    selectedId = chosenId,
                    onSelect = { choose(it.id) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
                )
            }
        }
    }
    if (isAdding) ProxyEditDialog(onDismiss = { isAdding = false }, onSaved = { choose(it.id) })
}

/** For a video or a site that yt-dlp can only open with a password. */
@Composable
private fun AccessFields(
    need: SiteAccess.Need,
    userName: String,
    onUserNameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
) {
    val isLogin = need == SiteAccess.Need.Login
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text =
                stringResource(if (isLogin) R.string.needs_login else R.string.needs_video_password),
            style = MaterialTheme.typography.titleSmall,
        )
        if (isLogin) {
            Text(
                text = stringResource(R.string.needs_login_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = userName,
                onValueChange = onUserNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.user_name)) },
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email),
            )
        }
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
    }
}

@Composable
private fun DownloadDialogContent(
    modifier: Modifier = Modifier,
    state: DownloadDialogViewModel.SheetState,
    config: Config,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
    onPresetEdit: (DownloadType?) -> Unit,
    onNavigateToCookieGeneratorPage: (String) -> Unit,
    onActionPost: (Action) -> Unit,
) {
    AnimatedContent(
        modifier = modifier,
        targetState = state,
        label = "",
        transitionSpec = {
            materialSharedAxisX(initialOffsetX = { it / 4 }, targetOffsetX = { -it / 4 })
        },
    ) { state ->
        when (state) {
            is Configure -> {
                check(state.urlList.isNotEmpty())
                // Not saved as the last used type, unless the user takes another one.
                val config = state.type?.let { config.copy(downloadType = it) } ?: config
                if (state.urlList.size == 1) {
                    ConfigurePage(
                        url = state.urlList.first(),
                        config = config,
                        preferences = preferences,
                        onPresetEdit = onPresetEdit,
                        onConfigSave = {
                            Config.updatePreferences(newValue = it, oldValue = config)
                        },
                        onPreferencesUpdate = onPreferencesUpdate,
                        settingChips = { selectedType ->
                            AdditionalSettings(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                isQuickDownload = false,
                                preference = preferences,
                                selectedType = selectedType,
                                onNavigateToCookieGeneratorPage = onNavigateToCookieGeneratorPage,
                                onPreferenceUpdate = {
                                    onPreferencesUpdate(
                                        DownloadUtil.DownloadPreferences.createFromPreferences()
                                    )
                                },
                            )
                        },
                        onActionPost = { onActionPost(it) },
                    )
                } else {
                    ConfigurePagePlaylistVariant(
                        initialDownloadType = config.downloadType,
                        preferences = preferences,
                        onPreferencesUpdate = onPreferencesUpdate,
                        onPresetEdit = onPresetEdit,
                        urls = state.urlList,
                        onDismissRequest = { onActionPost(Action.HideSheet) },
                    ) {
                        onActionPost(
                            Action.DownloadWithPreset(
                                urlList = state.urlList,
                                preferences = preferences.forType(it),
                            )
                        )
                    }
                }
            }

            is Error -> {
                ErrorPage(state = state, onActionPost = onActionPost)
            }

            is Loading -> {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 120.dp)) {
                    Box(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center,
                    ) {
                        GradientCircularProgressIndicator(
                            size = 88.dp,
                            strokeWidth = 5.dp,
                        )
                        Image(
                            painter = painterResource(R.drawable.splash_logo),
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.fetching_info),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp),
                    )
                }
            }

            is InputUrl -> {
                InputUrlPage(
                    title =
                        if (state.type == Subtitles) R.string.subtitle_download else R.string.new_task,
                    config = config,
                    onConfigUpdate = { Config.updatePreferences(newValue = it, oldValue = config) },
                    onActionPost = onActionPost,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
private fun ErrorPreview() {
    SealModalBottomSheet(
        onDismissRequest = {},
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        ErrorPage(
            state =
                Error(
                    action =
                        Action.FetchFormats(
                            url = "",
                            audioOnly = true,
                            preferences = PreferencesMock,
                        ),
                    throwable = Exception("Not good"),
                ),
            onActionPost = {},
        )
    }
}

/** The languages of one video, for a download of its subtitles alone. */
@Composable
fun SubtitlePage(state: SelectionState.SubtitleSelection, onDismissRequest: () -> Unit) {
    val sheetState =
        androidx.compose.material.rememberModalBottomSheetState(
            initialValue = ModalBottomSheetValue.Hidden,
            skipHalfExpanded = true,
        )
    LaunchedEffect(state) { sheetState.show() }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide(); onDismissRequest() } }
    BackHandler(onBack = close)

    SealModalBottomSheetM2Variant(sheetState = sheetState, sheetGesturesEnabled = false) {
        key(state) { SubtitleSelectionPage(videoInfo = state.info, onNavigateBack = close) }
    }
}

@Composable
fun FormatPage(
    modifier: Modifier = Modifier,
    state: SelectionState.FormatSelection,
    onDismissRequest: () -> Unit,
) {
    val sheetState =
        androidx.compose.material.rememberModalBottomSheetState(
            initialValue = ModalBottomSheetValue.Hidden,
            skipHalfExpanded = true,
        )

    LaunchedEffect(state) { sheetState.show() }
    val scope = rememberCoroutineScope()
    BackHandler { scope.launch { sheetState.hide(); onDismissRequest() } }

    SealModalBottomSheetM2Variant(sheetState = sheetState, sheetGesturesEnabled = false) {
        // The next link can replace the state while this page is open. Its video starts fresh.
        key(state) {
            FormatPage(
                modifier = modifier,
                videoInfo = state.info,
                audioOnly = state.audioOnly,
                onNavigateBack = {
                    scope.launch { sheetState.hide(); onDismissRequest() }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
/*@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Light", uiMode = Configuration.UI_MODE_NIGHT_NO)*/
@Composable
private fun ConfigurePagePreview() {
    SealTheme() {
        SealModalBottomSheet(
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            onDismissRequest = {},
            contentPadding = PaddingValues(),
        ) {
            ConfigurePage(
                config =
                    Config(
                        downloadType = Audio,
                        useFormatSelection = true,
                        typeEntries = entries - Command,
                    ),
                preferences = PreferencesMock,
                onConfigSave = {},
                settingChips = {},
            ) {}
        }
    }
}

@Composable
private fun ConfigurePage(
    modifier: Modifier = Modifier,
    url: String = "",
    config: Config,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit = {},
    settingChips: @Composable (DownloadType?) -> Unit,
    onPresetEdit: (DownloadType?) -> Unit = {},
    onConfigSave: (Config) -> Unit,
    onActionPost: (Action) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selectedType by
        remember(config) {
            // The last type can be Commands although custom commands are turned off now.
            mutableStateOf(config.downloadType?.let { if (it in config.typeEntries) it else Video })
        }
    var useFormatSelection by remember(config) { mutableStateOf(config.useFormatSelection) }
    // A playlist always uses the preset. The choice for other downloads stays as it was.
    val usePreset = !useFormatSelection || selectedType == Playlist
    val canProceed = selectedType in config.typeEntries

    var proxyId by remember(url) { mutableStateOf(CountryAccess.proxyFor(url)?.id) }

    LaunchedEffect(url, selectedType, preferences, proxyId) {
        if (selectedType !in listOf(Audio, Video, Subtitles)) return@LaunchedEffect
        // Not for a sheet that was opened by mistake.
        delay(300)
        onActionPost(Action.ReadEarly(url, preferences.forType(selectedType)))
    }

    var showTemplateSelectionDialog by remember { mutableStateOf(false) }
    var showTemplateCreatorDialog by remember { mutableStateOf(false) }
    var showTemplateEditorDialog by remember { mutableStateOf(false) }
    // An edit reaches this list a moment after the dialog has closed.
    val templateList by PreferenceUtil.templateListStateFlow.collectAsStateWithLifecycle()
    val template by
        remember(
            templateList,
            showTemplateCreatorDialog,
            showTemplateSelectionDialog,
            showTemplateEditorDialog,
        ) {
            mutableStateOf(PreferenceUtil.getTemplate())
        }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Header(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            title = stringResource(R.string.settings_before_download),
            icon = Icons.Outlined.SettingsSuggest,
        )
        Spacer(Modifier.height(4.dp))
        SectionLabel(text = stringResource(id = R.string.download_type))
        DownloadTypeSelectionGroup(
            typeEntries = config.typeEntries,
            selectedType = selectedType,
            onSelect = { selectedType = it },
        )
        Spacer(Modifier.height(4.dp))
        if (selectedType != Command) {
            SectionLabel(text = stringResource(id = R.string.format_selection))
            Preset(
                modifier = Modifier,
                preference = preferences,
                selected = usePreset,
                downloadType = selectedType,
                onClick = { if (selectedType != Playlist) useFormatSelection = false },
                showEditIcon = usePreset && selectedType != Playlist,
                onEdit = { onPresetEdit(selectedType) },
            )
            Custom(
                selected = !usePreset,
                enabled = selectedType != Playlist,
                description =
                    if (selectedType == Subtitles) R.string.subtitles_custom_desc
                    else R.string.custom_format_selection_desc,
                onClick = { useFormatSelection = true },
            )
            if (usePreset && selectedType != Subtitles) {
                FormatSorting(preferences = preferences, onPreferencesUpdate = onPreferencesUpdate)
            }
        } else {
            if (showTemplateSelectionDialog) {
                TemplatePickerDialog { showTemplateSelectionDialog = false }
            }
            if (showTemplateCreatorDialog) {
                CommandTemplateDialog(
                    onDismissRequest = { showTemplateCreatorDialog = false },
                    confirmationCallback = { scope.launch { TEMPLATE_ID.updateInt(it) } },
                )
            }
            if (showTemplateEditorDialog) {
                CommandTemplateDialog(
                    commandTemplate = template,
                    onDismissRequest = { showTemplateEditorDialog = false },
                )
            }
            SectionLabel(text = stringResource(id = R.string.template_selection))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ButtonChip(
                    icon = Icons.Outlined.Code,
                    label = template.name,
                    onClick = { showTemplateSelectionDialog = true },
                )
                ButtonChip(
                    icon = Icons.Outlined.NewLabel,
                    label = stringResource(id = R.string.new_template),
                    onClick = { showTemplateCreatorDialog = true },
                )
                ButtonChip(
                    icon = Icons.Outlined.Edit,
                    label = stringResource(id = R.string.edit_template, template.name),
                    onClick = { showTemplateEditorDialog = true },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        ProxyChoice(urls = listOf(url), chosenId = proxyId, onChoose = { proxyId = it })
        var expanded by remember { mutableStateOf(false) }
        ExpandableTitle(expanded = expanded, onClick = { expanded = !expanded }) {
            settingChips(selectedType)
        }
        Spacer(Modifier.height(4.dp))
        ActionButtons(
            canProceed = canProceed,
            selectedType = selectedType,
            useFormatSelection = !usePreset,
            onCancel = { onActionPost(Action.HideSheet) },
            onDownload = {
                if (selectedType != Subtitles) EXTRACT_AUDIO.updateBoolean(selectedType == Audio)
                onConfigSave(
                    config.copy(
                        useFormatSelection = useFormatSelection,
                        downloadType = selectedType,
                    )
                )
                onActionPost(
                    Action.DownloadWithPreset(
                        urlList = listOf(url),
                        preferences = preferences.forType(selectedType),
                    )
                )
            },
            onFetchInfo = {
                if (selectedType == Audio || selectedType == Video) {
                    EXTRACT_AUDIO.updateBoolean(selectedType == Audio)
                }
                onConfigSave(
                    config.copy(
                        useFormatSelection = useFormatSelection,
                        downloadType = selectedType,
                    )
                )
                if (selectedType == Playlist) {
                    onActionPost(
                        // The next page offers the type that was used last.
                        Action.FetchPlaylist(url = url, preferences = preferences)
                    )
                } else {
                    onActionPost(
                        Action.FetchFormats(
                            url = url,
                            audioOnly = selectedType == Audio,
                            preferences = preferences.forType(selectedType),
                        )
                    )
                }
            },
            onTaskStart = {
                onConfigSave(
                    config.copy(
                        useFormatSelection = useFormatSelection,
                        downloadType = selectedType,
                    )
                )
                onActionPost(
                    Action.RunCommand(url = url, template = template, preferences = preferences)
                )
            },
        )
    }
}

@Composable
fun ConfigurePagePlaylistVariant(
    modifier: Modifier = Modifier,
    initialDownloadType: DownloadType?,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
    onPresetEdit: (DownloadType?) -> Unit = {},
    urls: List<String> = emptyList(),
    onDismissRequest: () -> Unit,
    onDownload: (DownloadType) -> Unit,
) {

    val typeEntries = listOf(Video, Audio, Subtitles)
    var selectedType by
        remember(initialDownloadType) {
            mutableStateOf(initialDownloadType?.takeIf { it in typeEntries } ?: Video)
        }

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Column(modifier = modifier.padding(horizontal = 20.dp)) {
            Header(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                title = stringResource(R.string.settings_before_download),
                icon = Icons.Outlined.SettingsSuggest,
            )
            SectionLabel(text = stringResource(id = R.string.download_type))
            DownloadTypeSelectionGroup(
                typeEntries = typeEntries,
                selectedType = selectedType,
                onSelect = {
                    selectedType = it
                    if (it != Subtitles) EXTRACT_AUDIO.updateBoolean(it == Audio)
                },
            )
            SectionLabel(text = stringResource(id = R.string.format_selection))
            Preset(
                modifier = Modifier,
                preference = preferences,
                selected = true,
                downloadType = selectedType,
                onClick = {},
                showEditIcon = true,
                onEdit = { onPresetEdit(selectedType) },
            )
            if (selectedType != Subtitles) {
                FormatSorting(preferences = preferences, onPreferencesUpdate = onPreferencesUpdate)
            }
            if (urls.isNotEmpty()) {
                var proxyId by remember(urls) { mutableStateOf(CountryAccess.proxyFor(urls.first())?.id) }
                ProxyChoice(urls = urls, chosenId = proxyId, onChoose = { proxyId = it })
            }
        }
        var expanded by remember { mutableStateOf(false) }
        ExpandableTitle(
            modifier = Modifier.padding(horizontal = 20.dp),
            expanded = expanded, onClick = { expanded = !expanded }) {
            AdditionalSettings(
                modifier = Modifier.padding(horizontal = 16.dp),
                isQuickDownload = false,
                preference = preferences,
                selectedType = selectedType,
                onPreferenceUpdate = {
                    onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
                },
            )
        }

        ActionButtons(
            modifier = Modifier.padding(horizontal = 20.dp),
            canProceed = true,
            selectedType = selectedType,
            useFormatSelection = false,
            onCancel = onDismissRequest,
            onDownload = {
                onDownload(selectedType)
                onDismissRequest()
            },
            onFetchInfo = { throw IllegalStateException() },
            onTaskStart = { throw IllegalStateException() },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdditionalSettings(
    modifier: Modifier = Modifier,
    isQuickDownload: Boolean,
    selectedType: DownloadType?,
    preference: DownloadUtil.DownloadPreferences,
    onNavigateToCookieGeneratorPage: (String) -> Unit = {},
    onPreferenceUpdate: () -> Unit,
) {
    val cookiesProfiles by DatabaseUtil.getCookiesFlow().collectAsStateWithLifecycle(emptyList())
    var showCookiesDialog by rememberSaveable { mutableStateOf(false) }

    with(preference) {
        FlowRow(
            modifier = modifier.fillMaxWidth(),
            maxItemsInEachRow = 3,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val selectedChipColors =
                FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                )

            if (cookiesProfiles.isNotEmpty()) {
                FilterChip(
                    selected = preference.cookies,
                    onClick = {
                        if (isQuickDownload) {
                            COOKIES.updateBoolean(!cookies)
                            onPreferenceUpdate()
                        } else {
                            showCookiesDialog = true
                        }
                    },
                    label = { Text(stringResource(id = R.string.cookies)) },
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(50.dp),
                    colors = selectedChipColors,
                    border = null,
                    leadingIcon = if (preference.cookies) {
                        { Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null,
                )
            }

            FilterChip(
                selected = downloadSubtitle || selectedType == Subtitles,
                enabled = selectedType != Command && selectedType != Subtitles,
                onClick = {
                    SUBTITLE.updateBoolean(!downloadSubtitle)
                    onPreferenceUpdate()
                },
                label = { Text(stringResource(id = R.string.download_subtitles)) },
                modifier = Modifier.height(36.dp),
                shape = RoundedCornerShape(50.dp),
                colors = selectedChipColors,
                border = null,
                leadingIcon = if (downloadSubtitle || selectedType == Subtitles) {
                    { Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
            )
            // "Create thumbnail" and "Download docs" toggles were removed from here — both are
            // now covered by their own dedicated tools ("Thumbnail Download" and "Video Info
            // Download" on the More Tools page), so keeping duplicate controls in the main
            // download configure sheet was redundant. The underlying yt-dlp options
            // (--write-thumbnail / writeDocsTextFile) and their preference keys (THUMBNAIL,
            // DOWNLOAD_DOCS) are untouched — this only removes the toggle UI here, so a value
            // set previously (or by another surface) still behaves the same if ever read again.
        }

        if (showCookiesDialog && cookiesProfiles.isNotEmpty()) {
            CookiesQuickSettingsDialog(
                onDismissRequest = { showCookiesDialog = false },
                onConfirm = {},
                cookieProfiles = cookiesProfiles,
                onCookieProfileClicked = { onNavigateToCookieGeneratorPage(it.url) },
                isCookiesEnabled = cookies,
                onCookiesToggled = {
                    COOKIES.updateBoolean(!cookies)
                    onPreferenceUpdate()
                },
            )
        }
    }
}

@Composable
fun ExpandableTitle(
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val rotation by
        animateFloatAsState(
            if (expanded) 180f else 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            label = "",
        )
    val containerColor by
        animateColorAsState(
            if (expanded) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.surfaceContainerLow,
            label = "",
        )
    val borderColor by
        animateColorAsState(
            if (expanded) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            else Color.Transparent,
            label = "",
        )
    val corner by
        animateDpAsState(
            if (expanded) 18.dp else 14.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMedium, visibilityThreshold = Dp.VisibilityThreshold),
            label = "",
        )

    Column {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = {
                    view.slightHapticFeedback()
                    onClick()
                }),
            shape = RoundedCornerShape(corner),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = stringResource(R.string.additional_settings),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                )
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer(rotationZ = rotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(220)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(150)),
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
private fun SingleChoiceItem(
    modifier: Modifier = Modifier,
    title: String,
    desc: String,
    selected: Boolean,
    icon: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by
        animateFloatAsState(
            targetValue = if (pressed) 0.98f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
            label = "choiceItemScale",
        )
    val corner by
        animateDpAsState(
            if (selected) 22.dp else 18.dp,
            animationSpec =
                spring(
                    stiffness = Spring.StiffnessMedium,
                    visibilityThreshold = Dp.VisibilityThreshold,
                ),
            label = "",
        )
    val color by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surfaceContainerHigh,
            label = "",
        )
    val borderColor by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else Color.Transparent,
            label = "",
        )
    val iconContainerColor by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
            label = "",
        )
    val iconTintColor by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            label = "",
        )

    Surface(
        selected = selected,
        onClick = onClick,
        color = color,
        shape = RoundedCornerShape(corner),
        border = BorderStroke(1.dp, borderColor),
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.38f),
        enabled = enabled,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(color = iconContainerColor, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalContentColor provides iconTintColor) { icon?.invoke() }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedContent(
                targetState = selected,
                label = "choiceItemTrailing",
                transitionSpec = {
                    (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith
                        (scaleOut(targetScale = 0.6f) + fadeOut())
                },
            ) { isSelected ->
                if (isSelected) {
                    Box(
                        modifier =
                            Modifier.size(24.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                } else {
                    Row { action?.invoke() }
                }
            }
        }
    }
}

@Composable
internal fun Header(
    modifier: Modifier = Modifier,
    title: String,
    icon: ImageVector? = null,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val entrance by
        animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            label = "headerEntrance",
        )

    Column(modifier = modifier) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 12.dp)
                    .graphicsLayer {
                        scaleX = 0.7f + 0.3f * entrance
                        scaleY = 0.7f + 0.3f * entrance
                        alpha = entrance
                    }
                    .size(52.dp)
                    .background(
                        brush =
                            Brush.linearGradient(
                                colors =
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary,
                                    )
                            ),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            modifier =
                Modifier.align(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp)
                    .graphicsLayer { alpha = entrance },
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SectionLabel(modifier: Modifier = Modifier, text: String) {
    Row(
        modifier = modifier.padding(top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier.size(4.dp)
                    .background(color = MaterialTheme.colorScheme.primary, shape = CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun DownloadTypeSelectionGroup(
    modifier: Modifier = Modifier,
    typeEntries: List<DownloadType>,
    selectedType: DownloadType?,
    onSelect: (DownloadType) -> Unit,
) {
    val view = LocalView.current
    val gap = if (typeEntries.size > 4) 6.dp else 8.dp
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // All five fit on most phones. On a narrow one the row can be moved.
        val width = ((maxWidth - gap * (typeEntries.size - 1)) / typeEntries.size).coerceAtLeast(64.dp)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            typeEntries.forEach { type ->
                DownloadTypeCard(
                    modifier = Modifier.width(width),
                    type = type,
                    selected = selectedType == type,
                    onClick = {
                        view.slightHapticFeedback()
                        onSelect(type)
                    },
                )
            }
        }
    }
}

@Composable
private fun DownloadTypeCard(
    modifier: Modifier = Modifier,
    type: DownloadType,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by
        animateFloatAsState(
            targetValue = if (pressed) 0.94f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
            label = "typeCardScale",
        )
    val containerColor by
        animateColorAsState(
            targetValue =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHigh,
            label = "typeCardContainer",
        )
    val contentColor by
        animateColorAsState(
            targetValue =
                if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            label = "typeCardContent",
        )
    val corner by
        animateDpAsState(
            targetValue = if (selected) 18.dp else 14.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMedium, visibilityThreshold = Dp.VisibilityThreshold),
            label = "typeCardCorner",
        )

    Surface(
        modifier =
            modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(corner),
        interactionSource = interactionSource,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = type.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = type.label(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Preset(
    modifier: Modifier = Modifier,
    preference: DownloadUtil.DownloadPreferences,
    downloadType: DownloadType?,
    selected: Boolean,
    showEditIcon: Boolean,
    onEdit: () -> Unit,
    onClick: () -> Unit,
) {
    val isSorting = preference.usesFormatSorting
    val unsorted = preference.copy(formatSorting = false)
    val description =
        when {
            downloadType == Subtitles ->
                listOfNotNull(
                        languageNames(
                            preference.subtitleLanguage,
                            stringResource(R.string.subtitles_video_language),
                        ),
                        PreferenceStrings.getSubtitleFileType(preference.convertSubtitle)
                            .takeIf { preference.convertSubtitle != NOT_CONVERT },
                    )
                    .joinToString(" · ")
            isSorting -> stringResource(R.string.format_sorting_decides_quality)
            downloadType == Audio -> PreferenceStrings.getAudioPresetText(unsorted)
            downloadType == Video -> PreferenceStrings.getVideoPresetText(unsorted)
            downloadType == Playlist -> stringResource(R.string.preset_format_selection_desc)
            else -> ""
        }
    // Sorting replaces every video choice of the preset. For audio, converting still applies.
    val canEdit = showEditIcon && selected && !(isSorting && downloadType == Video)

    SingleChoiceItem(
        modifier = modifier,
        title = stringResource(R.string.preset),
        desc = description,
        icon = {
            Icon(
                imageVector = Icons.Outlined.SettingsSuggest,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        selected = selected,
        action = {
            if (canEdit) {
                TextButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.edit),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        onClick = {
            if (canEdit) {
                onEdit()
            } else {
                onClick()
            }
        },
    )
}

@Composable
private fun Custom(
    modifier: Modifier = Modifier,
    selected: Boolean,
    enabled: Boolean = true,
    @StringRes description: Int = R.string.custom_format_selection_desc,
    onClick: () -> Unit,
) {
    SingleChoiceItem(
        modifier = modifier,
        title = stringResource(R.string.custom),
        desc = stringResource(description),
        icon = {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        selected = selected,
        enabled = enabled,
        onClick = onClick,
    )
}

private val DownloadUtil.DownloadPreferences.usesFormatSorting: Boolean
    get() = formatSorting && sortingFields.isNotEmpty()

/** Shows the sort fields for yt-dlp's -S option and turns them on or off. Tap it to edit them. */
@Composable
private fun FormatSorting(
    modifier: Modifier = Modifier,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    val setSorting: (Boolean) -> Unit = {
        FORMAT_SORTING.updateBoolean(it)
        onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
    }

    Surface(
        onClick = { showDialog = true },
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Sort,
                contentDescription = null,
                modifier = Modifier.padding(horizontal = 11.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.format_sorting),
                    style =
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text =
                        preferences.sortingFields.ifEmpty {
                            stringResource(R.string.format_sorting_desc)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                modifier = Modifier.padding(start = 12.dp),
                checked = preferences.usesFormatSorting,
                // Without fields there is nothing to turn on yet.
                onCheckedChange = {
                    if (preferences.sortingFields.isEmpty()) showDialog = true else setSorting(it)
                },
            )
        }
    }

    if (showDialog) {
        var fields by remember { mutableStateOf(preferences.sortingFields) }
        FormatSortingDialog(
            fields = fields,
            onImport = { fields = preferences.toFormatSorter() },
            onDismissRequest = { showDialog = false },
            onConfirm = {
                val newFields = it.trim()
                SORTING_FIELDS.updateString(newFields)
                setSorting(newFields.isNotEmpty())
            },
        )
    }
}

private enum class ActionButton {
    FetchInfo,
    Download,
    StartTask,
}

@Composable
private fun ActionButton.Icon() {
    Icon(
        imageVector =
            when (this) {
                FetchInfo -> Icons.AutoMirrored.Filled.ArrowForward
                Download -> Icons.Outlined.FileDownload
                StartTask -> Icons.Filled.DownloadDone
            },
        contentDescription = null,
        modifier = Modifier.size(18.dp),
        tint = LocalContentColor.current,
    )
}

@Composable
private fun ActionButton.Label() {
    Text(
        stringResource(
            when (this) {
                FetchInfo -> R.string.proceed
                Download -> R.string.download
                StartTask -> R.string.start
            }
        ),
        modifier = Modifier.padding(start = 8.dp),
    )
}

@Composable
private fun ActionButtons(
    modifier: Modifier = Modifier,
    canProceed: Boolean,
    selectedType: DownloadType?,
    useFormatSelection: Boolean,
    onCancel: () -> Unit,
    onFetchInfo: () -> Unit,
    onDownload: () -> Unit,
    onTaskStart: () -> Unit,
) {
    val action =
        if (selectedType == Command) {
            StartTask
        } else if (selectedType == Playlist || useFormatSelection) {
            FetchInfo
        } else {
            Download
        }

    Row(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            modifier = Modifier.weight(1f).height(52.dp),
            onClick = onCancel,
            shape = RoundedCornerShape(50.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)),
        ) {
            Text(
                text = stringResource(R.string.cancel),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        GradientActionButton(
            modifier = Modifier.weight(2f).height(52.dp),
            enabled = canProceed,
            onClick = {
                when (action) {
                    FetchInfo -> onFetchInfo()
                    Download -> onDownload()
                    StartTask -> onTaskStart()
                }
            },
        ) {
            AnimatedContent(
                targetState = action,
                label = "",
                transitionSpec = {
                    (fadeIn(animationSpec = tween(220, delayMillis = 90))).togetherWith(
                        fadeOut(animationSpec = tween(90))
                    )
                },
            ) { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    a.Icon()
                    Spacer(modifier = Modifier.width(4.dp))
                    a.Label()
                }
            }
        }
    }
}

/**
 * A primary call-to-action button rendered with a gradient fill (primary -> tertiary),
 * used for the main "Proceed / Download / Start" action so it stands out against the
 * outlined "Cancel" button. Falls back to a flat disabled look when [enabled] is false.
 */
@Composable
private fun GradientActionButton(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by
        animateFloatAsState(
            targetValue = if (pressed && enabled) 0.97f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
            label = "actionButtonScale",
        )

    val brush =
        if (enabled) {
            Brush.linearGradient(
                colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
            )
        } else {
            Brush.linearGradient(
                colors =
                    listOf(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    )
            )
        }
    val contentColor =
        if (enabled) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    Surface(
        modifier =
            modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50.dp),
        color = Color.Transparent,
        interactionSource = interactionSource,
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(brush),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
            }
        }
    }
}
