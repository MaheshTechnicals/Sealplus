package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.HapticFeedback.longPressHapticFeedback
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.common.motion.materialSharedAxisX
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PageSheet
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SegmentedChoice
import com.junkfood.seal.ui.component.SheetTitle
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Configure
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Error
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.InputUrl
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Loading
import com.junkfood.seal.ui.page.settings.command.CommandTemplateDialog
import com.junkfood.seal.ui.page.settings.command.TemplatePickerDialog
import com.junkfood.seal.ui.page.settings.format.FormatSortingDialog
import com.junkfood.seal.ui.page.settings.network.CookiesQuickSettingsDialog
import com.junkfood.seal.ui.page.proxy.ProxyEditDialog
import com.junkfood.seal.ui.page.proxy.ProxySelector
import com.junkfood.seal.ui.page.proxy.activeProxy
import com.junkfood.seal.ui.page.proxy.switchProxy
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.COOKIES
import com.junkfood.seal.util.CUSTOM_COMMAND
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadType.Audio
import com.junkfood.seal.util.DownloadType.Command
import com.junkfood.seal.util.DownloadType.Playlist
import com.junkfood.seal.util.DownloadType.Subtitles
import com.junkfood.seal.util.DownloadType.Video
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.DownloadUtil.toFormatSorter
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.FORMAT_SELECTION
import com.junkfood.seal.util.FORMAT_SORTING
import com.junkfood.seal.util.NOT_CONVERT
import com.junkfood.seal.util.PLAYLIST_NUMBERS
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.SONG_DETAILS
import com.junkfood.seal.util.SONG_EDIT
import com.junkfood.seal.util.SORTING_FIELDS
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.LocalNetwork
import com.junkfood.seal.util.SiteAccess
import com.junkfood.seal.util.TEMPLATE_ID
import com.junkfood.seal.util.forType
import com.junkfood.seal.util.languageNames
import com.junkfood.seal.util.makeToast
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
    onSignIn: ((String) -> Unit)? = null,
    onOpenInBrowser: (String) -> Unit,
    onActionPost: (Action) -> Unit = {},
) {
    var editedPreset by remember { mutableStateOf<DownloadType?>(null) }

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
            onPresetEdit = { editedPreset = it },
            onNavigateToCookieGeneratorPage = onNavigateToCookieGeneratorPage,
            onSignIn = onSignIn,
            onOpenInBrowser = onOpenInBrowser,
            onActionPost = onActionPost,
        )
    }

    PresetDialog(
        type = editedPreset,
        preferences = preferences,
        onPreferencesUpdate = onPreferencesUpdate,
        onDismissRequest = { editedPreset = null },
    )
}

@Composable
private fun ErrorPage(
    modifier: Modifier = Modifier,
    state: Error,
    onSignIn: ((String) -> Unit)?,
    onActionPost: (Action) -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val url =
        state.action.run {
            when (this) {
                is Action.FetchFormats -> url
                is Action.FetchPlaylist -> url
                is Action.EditSong -> url
                else -> {
                    // Gracefully handle any non-fetch action that ends up in Error state —
                    // show an empty URL rather than crashing. Log for diagnostics.
                    android.util.Log.w("DownloadDialogV2", "ErrorPage shown for unexpected action type: ${this::class.simpleName}")
                    ""
                }
            }
        }
    Column(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        SheetTitle(
            text = stringResource(R.string.fetch_info_error_msg),
            modifier = Modifier.padding(horizontal = PageMargin),
        )
        val need = remember(state) { SiteAccess.needOf(state.throwable.message, url) }
        // The app says it in its own words then.
        if (need == SiteAccess.Need.HomeNetwork) {
            Text(
                text = stringResource(R.string.needs_home_network) + ". " + stringResource(R.string.needs_home_network_hint),
                modifier = Modifier.padding(horizontal = PageMargin).padding(bottom = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (need != SiteAccess.Need.OtherCountry) {
            Text(
                text = state.throwable.message.toString(),
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = PageMargin)
                        .padding(bottom = 16.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                            MaterialTheme.shapes.medium,
                        )
                        .padding(12.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 16,
                overflow = TextOverflow.Ellipsis,
            )
        }

        var userName by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        if (need?.isAboutProxy == true) {
            CountryFields(need = need, message = state.throwable.message) { onActionPost(state.action) }
        } else if (need?.isAboutSignIn == true) {
            val signInPage = remember(url) { SiteAccess.signInPageOf(url) }
            SignInNote(
                need = need,
                onSignIn = if (onSignIn != null && signInPage != null) ({ onSignIn(signInPage) }) else null,
            )
        } else if (need != null && need != SiteAccess.Need.HomeNetwork && url.isNotEmpty()) {
            AccessFields(
                need = need,
                userName = userName,
                onUserNameChange = { userName = it },
                password = password,
                onPasswordChange = { password = it },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    view.longPressHapticFeedback()
                    clipboardManager.setText(
                        AnnotatedString(
                            App.getVersionReport() + "\nURL: ${url}\n${state.throwable.message}"
                        )
                    )
                    context.makeToast(R.string.error_copied)
                },
            ) {
                Text(stringResource(R.string.copy_error_report), maxLines = 1)
            }
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    LocalNetwork.askAgain()
                    when {
                        password.isEmpty() -> {}
                        need == SiteAccess.Need.VideoPassword ->
                            SiteAccess.setVideoPassword(url, password)
                        userName.isNotEmpty() -> SiteAccess.setLogin(url, userName.trim(), password)
                    }
                    onActionPost(state.action)
                },
            ) {
                Text(stringResource(R.string.retry), maxLines = 1)
            }
        }
    }
}

/** For a video that its site does not show in this country. */
@Composable
private fun CountryFields(need: SiteAccess.Need, message: String?, onConnected: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
            modifier = Modifier.padding(horizontal = PageMargin),
            style = MaterialTheme.typography.titleSmall,
        )
        CountryAccess.countriesIn(message)?.let {
            Text(
                text = stringResource(R.string.needs_other_country_only, it),
                modifier = Modifier.padding(horizontal = PageMargin),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            text =
                stringResource(
                    if (need == SiteAccess.Need.OtherProxy) R.string.needs_other_proxy_desc
                    else R.string.needs_other_country_desc
                ),
            modifier = Modifier.padding(horizontal = PageMargin),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProxySelector(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
            errorMessage = message,
            onConnected = onConnected,
        )
    }
}

/** The switch of the whole app, where it is needed. */
@Composable
private fun ProxyChoice() {
    val context = LocalContext.current
    val active by activeProxy()
    val connectingId by ProxySwitch.connectingId.collectAsStateWithLifecycle()
    var isAdding by remember { mutableStateOf(false) }
    val isOn = active != null || connectingId != null

    OptionRow(
        title = stringResource(R.string.proxy),
        description =
            stringResource(
                when {
                    connectingId != null -> R.string.proxy_connecting
                    active != null -> R.string.proxy_on_desc
                    else -> R.string.proxy_use_one_desc
                }
            ),
        modifier =
            Modifier.toggleable(value = isOn, role = Role.Switch) {
                switchProxy(context, it, onAdd = { isAdding = true })
            },
    ) {
        Switch(checked = isOn, onCheckedChange = null)
    }
    AnimatedVisibility(visible = active != null) {
        ProxySelector(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)
        )
    }
    if (isAdding) {
        ProxyEditDialog(
            onDismiss = { isAdding = false },
            onSaved = { ProxySwitch.connect(context, it, isTested = it.works) },
        )
    }
}

/** For a site that wants an account. Without [onSignIn], the user has to do it in the settings. */
@Composable
private fun SignInNote(need: SiteAccess.Need, onSignIn: (() -> Unit)?) {
    val isSure = need == SiteAccess.Need.SignIn
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(if (isSure) R.string.needs_sign_in else R.string.maybe_needs_sign_in),
            style = MaterialTheme.typography.titleSmall,
        )
        val what =
            stringResource(
                if (onSignIn != null) R.string.needs_sign_in_desc else R.string.needs_sign_in_settings
            )
        Text(
            text = if (isSure) what else stringResource(R.string.maybe_needs_sign_in_desc) + " " + what,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onSignIn != null) {
            OutlinedButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.browser_sign_in), maxLines = 1)
            }
        }
    }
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(bottom = 16.dp),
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
    onSignIn: ((String) -> Unit)?,
    onOpenInBrowser: (String) -> Unit,
    onActionPost: (Action) -> Unit,
) {
    AnimatedContent(
        modifier = modifier,
        targetState = state,
        label = "",
        transitionSpec = {
            materialSharedAxisX(initialOffsetX = { it / 12 }, targetOffsetX = { -it / 12 })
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
                        onOpenInBrowser = onOpenInBrowser,
                        config = config,
                        preferences = preferences,
                        onPresetEdit = onPresetEdit,
                        onConfigSave = {
                            Config.updatePreferences(newValue = it, oldValue = config)
                        },
                        onPreferencesUpdate = onPreferencesUpdate,
                        moreOptions = { selectedType ->
                            AdditionalSettings(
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
                ErrorPage(state = state, onSignIn = onSignIn, onActionPost = onActionPost)
            }

            is Loading -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 88.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LoadingSpinner()
                    Text(
                        text = stringResource(R.string.fetching_info),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

    PageSheet(sheetState = sheetState) {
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

    PageSheet(sheetState = sheetState) {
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

@Composable
private fun ConfigurePage(
    modifier: Modifier = Modifier,
    url: String = "",
    onOpenInBrowser: (String) -> Unit,
    config: Config,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit = {},
    moreOptions: @Composable (DownloadType?) -> Unit,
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
    var songChoice by SONG_DETAILS.intState
    val editsSong = usePreset && selectedType == Audio && songChoice == SONG_EDIT

    val proxy by activeProxy()
    LaunchedEffect(url, selectedType, preferences, proxy?.address) {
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
        modifier =
            modifier.verticalScroll(rememberScrollState()).padding(horizontal = PageMargin),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SheetHeader(
                title = stringResource(R.string.download),
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                note = url,
            )
            WebButton { onOpenInBrowser(url) }
        }
        SegmentedChoice(
            options = config.typeEntries,
            selected = selectedType,
            label = { it.label() },
            onSelect = { selectedType = it },
        )
        if (selectedType != Command) {
            OptionGroup {
                Preset(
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
            OptionGroup {
                OptionRow(
                    title = template.name,
                    description = template.template,
                    modifier = Modifier.clickable { showTemplateSelectionDialog = true },
                ) {
                    IconButton(onClick = { showTemplateEditorDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.edit_template, template.name),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OptionRow(
                    title = stringResource(R.string.new_template),
                    modifier = Modifier.clickable { showTemplateCreatorDialog = true },
                )
            }
        }
        OptionGroup {
            if (selectedType != Command && selectedType != Subtitles && usePreset) {
                FormatSorting(preferences = preferences, onPreferencesUpdate = onPreferencesUpdate)
            }
            if (selectedType == Audio) {
                SongChoice(choice = songChoice) {
                    songChoice = it
                    SONG_DETAILS.updateInt(it)
                    onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
                }
            }
            moreOptions(selectedType)
            ProxyChoice()
        }
        ActionButtons(
            canProceed = canProceed,
            selectedType = selectedType,
            useFormatSelection = !usePreset || editsSong,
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
                } else if (editsSong) {
                    onActionPost(Action.EditSong(url = url, preferences = preferences.forType(Audio)))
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

    Column(
        modifier =
            modifier.verticalScroll(rememberScrollState()).padding(horizontal = PageMargin),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeader(
            title = stringResource(R.string.download),
            note =
                if (urls.size > 1) pluralStringResource(R.plurals.link_count, urls.size, urls.size)
                else urls.firstOrNull(),
        )
        SegmentedChoice(
            options = typeEntries,
            selected = selectedType,
            label = { it.label() },
            onSelect = {
                selectedType = it
                if (it != Subtitles) EXTRACT_AUDIO.updateBoolean(it == Audio)
            },
        )
        OptionGroup {
            Preset(
                preference = preferences,
                selected = true,
                downloadType = selectedType,
                onClick = {},
                showEditIcon = true,
                onEdit = { onPresetEdit(selectedType) },
            )
        }
        OptionGroup {
            if (selectedType != Subtitles) {
                FormatSorting(preferences = preferences, onPreferencesUpdate = onPreferencesUpdate)
            }
            if (selectedType == Audio) {
                var songChoice by SONG_DETAILS.intState
                SongChoice(choice = songChoice, canEdit = false) {
                    songChoice = it
                    SONG_DETAILS.updateInt(it)
                    onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
                }
            }
            AdditionalSettings(
                preference = preferences,
                selectedType = selectedType,
                onPreferenceUpdate = {
                    onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
                },
            )
            // Without links, it is the page of a playlist.
            if (urls.isEmpty()) {
                OptionRow(
                    title = stringResource(R.string.playlist_numbers),
                    description = stringResource(R.string.playlist_numbers_desc),
                    modifier =
                        Modifier.toggleable(value = preferences.numberPlaylistFiles, role = Role.Switch) {
                            PLAYLIST_NUMBERS.updateBoolean(it)
                            onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
                        },
                ) {
                    Switch(checked = preferences.numberPlaylistFiles, onCheckedChange = null)
                }
            }
            if (urls.isNotEmpty()) ProxyChoice()
        }

        ActionButtons(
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

/** Whether the names of a song stay as they are, are cleaned, or can be changed first. */
@Composable
private fun SongChoice(choice: Int, canEdit: Boolean = true, onChange: (Int) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    OptionRow(
        title = stringResource(R.string.song_details),
        description = songChoiceText(choice, canEdit),
        modifier = Modifier.clickable { showDialog = true },
    )
    if (showDialog) {
        SongChoiceDialog(
            choice = choice,
            onDismissRequest = { showDialog = false },
            canEdit = canEdit,
            onConfirm = onChange,
        )
    }
}

/** Settings that people often change for a single download. */
@Composable
private fun AdditionalSettings(
    selectedType: DownloadType?,
    preference: DownloadUtil.DownloadPreferences,
    onNavigateToCookieGeneratorPage: (String) -> Unit = {},
    onPreferenceUpdate: () -> Unit,
) {
    val cookiesProfiles by DatabaseUtil.cookieProfiles.collectAsStateWithLifecycle()
    var showCookiesDialog by rememberSaveable { mutableStateOf(false) }

    // A download of the subtitles alone always has them, and a command says it itself.
    if (selectedType != Command && selectedType != Subtitles) {
        OptionRow(
            title = stringResource(R.string.download_subtitles),
            modifier =
                Modifier.toggleable(value = preference.downloadSubtitle, role = Role.Switch) {
                    SUBTITLE.updateBoolean(it)
                    onPreferenceUpdate()
                },
        ) {
            Switch(checked = preference.downloadSubtitle, onCheckedChange = null)
        }
    }
    if (cookiesProfiles.isNotEmpty()) {
        OptionRow(
            title = stringResource(R.string.cookies),
            modifier = Modifier.clickable { showCookiesDialog = true },
        ) {
            Text(
                text = stringResource(if (preference.cookies) R.string.on else R.string.off),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showCookiesDialog && cookiesProfiles.isNotEmpty()) {
        CookiesQuickSettingsDialog(
            onDismissRequest = { showCookiesDialog = false },
            onConfirm = {},
            cookieProfiles = cookiesProfiles,
            onCookieProfileClicked = { onNavigateToCookieGeneratorPage(it.url) },
            isCookiesEnabled = preference.cookies,
            onCookiesToggled = {
                COOKIES.updateBoolean(!preference.cookies)
                onPreferenceUpdate()
            },
        )
    }
}

/** Opens the link in the browser of the app instead, for sites where the video has to be found first. */
@Composable
private fun WebButton(onClick: () -> Unit) {
    val description = stringResource(R.string.share_web_desc)
    Button(
        onClick = onClick,
        modifier = Modifier.height(40.dp).semantics { contentDescription = description },
        shape = MaterialTheme.shapes.medium,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.sealColors.action,
                contentColor = MaterialTheme.sealColors.onAction,
            ),
        contentPadding = PaddingValues(start = 12.dp, end = 14.dp),
    ) {
        Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.web), modifier = Modifier.padding(start = 6.dp), maxLines = 1)
    }
}

/** What the sheet is for, and below it the link that it is about. */
@Composable
internal fun SheetHeader(title: String, modifier: Modifier = Modifier, note: String? = null) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (!note.isNullOrEmpty()) {
            Text(
                text = note.removePrefix("https://").removePrefix("www."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Options that belong together, on a surface of their own. */
@Composable
private fun OptionGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        content = content,
    )
}

@Composable
private fun OptionRow(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(start = 14.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                .alpha(if (enabled) 1f else 0.4f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!description.isNullOrEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

/** One of several ways to download. */
@Composable
private fun ChoiceRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) {
    OptionRow(
        title = title,
        description = description,
        enabled = enabled,
        modifier =
            Modifier.selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        leading = {
            RadioButton(
                selected = selected,
                onClick = null,
                modifier = Modifier.padding(end = 14.dp),
            )
        },
        trailing = trailing,
    )
}

@Composable
private fun Preset(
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

    ChoiceRow(
        title = stringResource(R.string.preset),
        description = description,
        selected = selected,
        onClick = { if (canEdit) onEdit() else onClick() },
        trailing =
            if (!canEdit) null
            else {
                {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.edit),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
    )
}

@Composable
private fun Custom(
    selected: Boolean,
    enabled: Boolean = true,
    @StringRes description: Int = R.string.custom_format_selection_desc,
    onClick: () -> Unit,
) {
    ChoiceRow(
        title = stringResource(R.string.custom),
        description = stringResource(description),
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
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    val setSorting: (Boolean) -> Unit = {
        FORMAT_SORTING.updateBoolean(it)
        onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
    }

    OptionRow(
        title = stringResource(R.string.format_sorting),
        description =
            preferences.sortingFields.ifEmpty { stringResource(R.string.format_sorting_desc) },
        modifier = Modifier.clickable { showDialog = true },
    ) {
        Switch(
            checked = preferences.usesFormatSorting,
            // Without fields there is nothing to turn on yet.
            onCheckedChange = {
                if (preferences.sortingFields.isEmpty()) showDialog = true else setSorting(it)
            },
        )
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

@Composable
private fun ActionButtons(
    canProceed: Boolean,
    selectedType: DownloadType?,
    useFormatSelection: Boolean,
    onCancel: () -> Unit,
    onFetchInfo: () -> Unit,
    onDownload: () -> Unit,
    onTaskStart: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            modifier = Modifier.weight(1f).height(48.dp),
            onClick = onCancel,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(text = stringResource(R.string.cancel), maxLines = 1)
        }
        val modifier = Modifier.weight(2f)
        when {
            selectedType == Command ->
                DownloadButton(
                    text = stringResource(R.string.start),
                    onClick = onTaskStart,
                    modifier = modifier,
                    icon = null,
                    enabled = canProceed,
                )
            selectedType == Playlist || useFormatSelection ->
                DownloadButton(
                    text = stringResource(R.string.proceed),
                    onClick = onFetchInfo,
                    modifier = modifier,
                    icon = null,
                    enabled = canProceed,
                )
            else ->
                DownloadButton(
                    text = stringResource(R.string.download),
                    onClick = onDownload,
                    modifier = modifier,
                    enabled = canProceed,
                )
        }
    }
}
