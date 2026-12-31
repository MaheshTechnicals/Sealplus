package com.junkfood.seal.ui.page.settings.network

import android.content.res.Configuration
import android.webkit.CookieManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GeneratingTokens
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CookieProfile
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DialogSwitchItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.FilledButtonWithIcon
import com.junkfood.seal.ui.component.HelpDialog
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.OutlinedButtonChip
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PasteFromClipBoardButton
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.PreferenceSwitchWithContainer
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.settings.DialogActionItem
import com.junkfood.seal.ui.page.settings.DialogDescription
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.COOKIES
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.DownloadUtil.toCookiesFileContent
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.FileUtil.getCookiesFile
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.USER_AGENT
import com.junkfood.seal.util.matchUrlFromClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CookieProfilePage(
    cookiesViewModel: CookiesViewModel,
    navigateToCookieGeneratorPage: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
) {
    val cookies = cookiesViewModel.cookiesFlow.collectAsState(emptyList()).value
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    var showClearCookieDialog by remember { mutableStateOf(false) }
    var isCookieEnabled by remember { mutableStateOf(COOKIES.getBoolean()) }
    val cookieManager = CookieManager.getInstance()
    var showHelpDialog by remember { mutableStateOf(false) }
    val view = LocalView.current

    var cookieList by remember { mutableStateOf(listOf<Cookie>()) }

    var cookieRefreshKey by remember { mutableIntStateOf(0) }

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showManualCookieDialog by remember { mutableStateOf(false) }

    suspend fun loadCookies() {
        cookieList =
            withContext(Dispatchers.IO) {
                // This fails when there is no cookie at all, for example after "Clear all cookies".
                val list = DownloadUtil.getCookieListFromDatabase().getOrNull().orEmpty()
                // The disk may be full. That is no reason for a crash.
                runCatching {
                    val file = context.getCookiesFile()
                    if (list.isEmpty()) file.delete()
                    else FileUtil.writeContentToFile(list.toCookiesFileContent(), file)
                }
                list
            }
    }

    fun refreshCookies() {
        scope.launch { loadCookies() }
    }

    LaunchedEffect(cookieRefreshKey) { loadCookies() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshCookies()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/plain")
        ) { uri ->
            uri?.let {
                scope.launch(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(cookieList.toCookiesFileContent().toByteArray())
                    }
                }
            }
        }

    fun edit(profile: CookieProfile) {
        cookiesViewModel.setEditingProfile(profile)
        showEditDialog = true
    }

    fun askToRemove(profile: CookieProfile) {
        cookiesViewModel.setEditingProfile(profile)
        showDeleteDialog = true
    }

    SealPage(
        title = stringResource(id = R.string.cookies),
        onNavigateBack = onNavigateBack,
        actions = {
            IconButton(onClick = { showHelpDialog = true }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = stringResource(R.string.how_does_it_work),
                )
            }
            MoreMenu { close ->
                SealMenuItem(
                    text = stringResource(id = R.string.export_to_file),
                    icon = Icons.Outlined.FileCopy,
                    enabled = cookieList.isNotEmpty(),
                ) {
                    close()
                    exportLauncher.launch("cookies_exported${System.currentTimeMillis()}.txt")
                }
                SealMenuItem(
                    text = stringResource(id = R.string.clear_all_cookies),
                    icon = Icons.Outlined.DeleteForever,
                    isDestructive = true,
                ) {
                    close()
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    showClearCookieDialog = true
                }
            }
        },
    ) {
        item {
            PreferenceSwitchWithContainer(
                title = stringResource(R.string.use_cookies),
                isChecked = isCookieEnabled,
                onClick = {
                    // Pasted cookies work without those of the browser.
                    val hasCookies =
                        cookies.isNotEmpty() &&
                            (cookieManager.hasCookies() || cookies.any { it.content.isNotEmpty() })
                    if (!isCookieEnabled && !hasCookies) {
                        showHelpDialog = true
                    } else {
                        isCookieEnabled = !isCookieEnabled
                        COOKIES.updateBoolean(isCookieEnabled)
                    }
                },
            )
        }
        items(cookies, key = { it.id }) { profile ->
            PreferenceItem(
                title = profile.url,
                // These do not come from the browser of the app.
                description =
                    if (profile.content.isNotEmpty()) stringResource(R.string.manual_cookies_active)
                    else null,
                onClick = { edit(profile) },
                onClickLabel = stringResource(id = R.string.edit),
                onLongClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    askToRemove(profile)
                },
                onLongClickLabel = stringResource(R.string.remove),
                trailingIcon = {
                    // The dots, not their touch area, end where the switch above ends.
                    MoreMenu(modifier = Modifier.offset(x = 12.dp)) { close ->
                        SealMenuItem(stringResource(R.string.edit), Icons.Outlined.Edit) {
                            close()
                            edit(profile)
                        }
                        SealMenuItem(
                            stringResource(R.string.remove),
                            Icons.Outlined.Delete,
                            isDestructive = true,
                        ) {
                            close()
                            askToRemove(profile)
                        }
                    }
                },
            )
        }
        item {
            FilledButtonWithIcon(
                modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
                icon = Icons.Outlined.Add,
                text = stringResource(id = R.string.generate_new_cookies),
            ) {
                cookiesViewModel.setEditingProfile()
                showEditDialog = true
            }
        }
        item {
            Text(
                text =
                    stringResource(
                        R.string.cookies_in_database,
                        cookieList.size,
                        cookieList.distinctBy { it.domain }.size,
                    ),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item { PreferenceSubtitle(text = stringResource(id = R.string.additional_settings)) }
        item {
            var userAgent by USER_AGENT.booleanState
            PreferenceSwitch(
                title = stringResource(id = R.string.ua_header),
                isChecked = userAgent,
            ) {
                userAgent = !userAgent
                USER_AGENT.updateBoolean(userAgent)
            }
        }
    }

    if (showEditDialog) {
        CookieGeneratorDialog(
            cookiesViewModel = cookiesViewModel,
            navigateToCookieGeneratorPage = {
                showEditDialog = false
                cookiesViewModel.updateCookieProfile()
                navigateToCookieGeneratorPage()
            },
            onPasteCookiesManually = {
                showEditDialog = false
                showManualCookieDialog = true
            },
        ) {
            showEditDialog = false
            cookieRefreshKey++
        }
    }

    if (showManualCookieDialog) {
        ManualCookieInputDialog(
            cookiesViewModel = cookiesViewModel,
            onSaved = {
                isCookieEnabled = true
                COOKIES.updateBoolean(true)
            },
            onDismissRequest = {
                showManualCookieDialog = false
                cookieRefreshKey++
            },
        )
    }

    if (showDeleteDialog) {
        DeleteCookieDialog(cookiesViewModel) { showDeleteDialog = false }
    }

    if (showHelpDialog) {
        HelpDialog(
            text = stringResource(id = R.string.cookies_usage_msg),
            onDismissRequest = { showHelpDialog = false },
        )
    }
    if (showClearCookieDialog) {
        ClearCookiesDialog(onDismissRequest = { showClearCookieDialog = false }) {
            view.slightHapticFeedback()
            // Removing takes a moment, so read again only when it is done.
            CookieManager.getInstance().removeAllCookies { cookieRefreshKey++ }
        }
    }
}

/** New profiles start with "https://", which is not a website yet. */
private fun String.hasWebsite() = substringAfter("://").isNotBlank()

/** The field starts with "https://", and people paste a whole address after it. */
internal fun String.withoutSecondScheme(): String =
    trim().replace(Regex("^https?://(?=https?://)", RegexOption.IGNORE_CASE), "")

@Composable
fun CookieGeneratorDialog(
    cookiesViewModel: CookiesViewModel,
    navigateToCookieGeneratorPage: () -> Unit = {},
    onPasteCookiesManually: () -> Unit = {},
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by cookiesViewModel.stateFlow.collectAsStateWithLifecycle()
    val profile = state.editingCookieProfile
    val url = profile.url
    val hasManualCookies = profile.content.isNotEmpty()
    var showUrlError by remember { mutableStateOf(false) }

    // Both ways to add cookies need the address of the website.
    fun withUrl(action: () -> Unit) {
        if (!url.hasWebsite()) {
            showUrlError = true
            return
        }
        cookiesViewModel.updateUrl(url.withoutSecondScheme())
        action()
    }

    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { CookieManager.getInstance().flush() } }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.cookies)) },
        isList = true,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 8.dp),
                    value = url,
                    label = { Text(stringResource(R.string.website)) },
                    onValueChange = {
                        showUrlError = false
                        cookiesViewModel.updateUrl(it)
                    },
                    isError = showUrlError,
                    supportingText =
                        if (showUrlError) {
                            { Text(stringResource(R.string.url_empty)) }
                        } else null,
                    trailingIcon = {
                        PasteFromClipBoardButton {
                            showUrlError = false
                            cookiesViewModel.updateUrl(context.matchUrlFromClipboard(it))
                        }
                    },
                    maxLines = 1,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = MaterialTheme.shapes.medium,
                )

                // Cookies come from the browser of the app, or from another one.
                DialogActionItem(
                    text = stringResource(id = R.string.generate_new_cookies),
                    icon = Icons.Outlined.GeneratingTokens,
                ) {
                    withUrl(navigateToCookieGeneratorPage)
                }
                DialogActionItem(
                    text = stringResource(id = R.string.paste_cookies_manually),
                    icon = Icons.Outlined.ContentPaste,
                ) {
                    withUrl(onPasteCookiesManually)
                }
                if (hasManualCookies) {
                    DialogActionItem(
                        text = stringResource(id = R.string.clear_manual_cookies),
                        icon = Icons.Outlined.DeleteForever,
                    ) {
                        cookiesViewModel.updateContent("")
                        scope.launch(Dispatchers.IO) {
                            cookiesViewModel.updateCookieProfile(profile.copy(content = ""))
                        }
                        onDismissRequest()
                    }
                }
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton(enabled = url.isNotEmpty()) {
                cookiesViewModel.updateCookieProfile()
                onDismissRequest()
            }
        },
    )
}

/**
 * Lets the user paste cookies, or read them from a file. They are kept in [CookieProfile.content]
 * and used instead of those of the browser.
 *
 * Three formats work: a cookies.txt file (Netscape), the JSON of browser extensions such as
 * Cookie-Editor, and the text of a cookie header ("name=value; name=value").
 */
@Composable
fun ManualCookieInputDialog(
    cookiesViewModel: CookiesViewModel,
    onSaved: () -> Unit = {},
    onDismissRequest: () -> Unit = {},
) {
    val state by cookiesViewModel.stateFlow.collectAsStateWithLifecycle()
    val profile = state.editingCookieProfile
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cookieText by remember { mutableStateOf(profile.content) }

    val importFileLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            uri ?: return@rememberLauncherForActivityResult
            scope.launch(Dispatchers.IO) {
                val content =
                    runCatching {
                            context.contentResolver
                                .openInputStream(uri)
                                ?.bufferedReader()
                                ?.use { it.readText() }
                        }
                        .getOrNull()
                        .orEmpty()
                if (content.isNotEmpty()) withContext(Dispatchers.Main) { cookieText = content }
            }
        }

    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.manual_cookie_dialog_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(text = stringResource(R.string.manual_cookie_dialog_desc))
                Row(modifier = Modifier.padding(vertical = 12.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 10.dp, top = 1.dp).size(18.dp),
                        tint = MaterialTheme.sealColors.warning,
                    )
                    Text(
                        text = stringResource(R.string.cookie_account_ban_warning),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = cookieText,
                    onValueChange = { cookieText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.cookies)) },
                    placeholder = { Text(stringResource(R.string.manual_cookie_input_hint)) },
                    textStyle =
                        MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    shape = MaterialTheme.shapes.medium,
                    minLines = 5,
                    maxLines = 5,
                    // How many letters there are, because only a few of them can be seen.
                    supportingText = {
                        Text(
                            text = cookieText.length.toString(),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End,
                        )
                    },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButtonChip(
                        label = stringResource(R.string.paste),
                        icon = Icons.Outlined.ContentPaste,
                    ) {
                        clipboardManager.getText()?.text?.takeIf { it.isNotEmpty() }?.let {
                            cookieText = it
                        }
                    }
                    OutlinedButtonChip(
                        label = stringResource(R.string.import_cookies_from_file),
                        icon = Icons.Outlined.FolderOpen,
                    ) {
                        importFileLauncher.launch(arrayOf("text/plain", "application/json", "*/*"))
                    }
                    if (cookieText.isNotEmpty()) {
                        OutlinedButtonChip(
                            label = stringResource(R.string.clear),
                            icon = Icons.Outlined.DeleteForever,
                        ) {
                            cookieText = ""
                        }
                    }
                }
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton(enabled = profile.url.hasWebsite() && cookieText.isNotBlank()) {
                cookiesViewModel.updateContent(cookieText)
                scope.launch(Dispatchers.IO) {
                    cookiesViewModel.updateCookieProfile(profile.copy(content = cookieText))
                }
                // Text without any cookie in it would only end every download with an error.
                if (DownloadUtil.parseCookieContent(profile.url, cookieText).isNotEmpty()) onSaved()
                onDismissRequest()
            }
        },
    )
}

@Composable
fun DeleteCookieDialog(cookiesViewModel: CookiesViewModel, onDismissRequest: () -> Unit = {}) {
    val state by cookiesViewModel.stateFlow.collectAsStateWithLifecycle()
    SealDialog(
        onDismissRequest = onDismissRequest,
        icon = Icons.Outlined.Delete,
        isDanger = true,
        title = { Text(stringResource(R.string.remove)) },
        text = {
            Text(
                stringResource(R.string.remove_cookie_profile_desc, state.editingCookieProfile.url)
            )
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            DestructiveButton(text = stringResource(R.string.remove)) {
                cookiesViewModel.deleteCookieProfile()
                onDismissRequest()
            }
        },
    )
}

@Composable
fun ClearCookiesDialog(onDismissRequest: () -> Unit = {}, onConfirm: () -> Unit) {
    SealDialog(
        onDismissRequest = onDismissRequest,
        icon = Icons.Outlined.DeleteSweep,
        isDanger = true,
        title = { Text(stringResource(R.string.clear_all_cookies)) },
        text = { Text(stringResource(R.string.clear_all_cookies_desc)) },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            DestructiveButton(text = stringResource(R.string.clear)) {
                onConfirm()
                onDismissRequest()
            }
        },
    )
}

@Composable
fun CookiesQuickSettingsDialog(
    onDismissRequest: () -> Unit = {},
    onConfirm: () -> Unit = {},
    cookieProfiles: List<CookieProfile> = emptyList(),
    onCookieProfileClicked: (CookieProfile) -> Unit = {},
    isCookiesEnabled: Boolean = false,
    onCookiesToggled: (Boolean) -> Unit = {},
) {
    SealDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            ConfirmButton(
                text = stringResource(id = androidx.appcompat.R.string.abc_action_mode_done)
            ) {
                onDismissRequest()
                onConfirm()
            }
        },
        title = { Text(text = stringResource(id = R.string.cookies)) },
        isList = true,
        text = {
            LazyColumn {
                item {
                    DialogSwitchItem(
                        text = stringResource(id = R.string.use_cookies),
                        value = isCookiesEnabled,
                        onValueChange = onCookiesToggled,
                    )
                }
                item {
                    DialogDescription(
                        text = stringResource(id = R.string.refresh_cookies_desc),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(items = cookieProfiles) { profile ->
                    DialogActionItem(text = profile.url, icon = Icons.Outlined.Refresh) {
                        onCookieProfileClicked(profile)
                    }
                }
            }
        },
    )
}

@Preview
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CookiesQuickSettingsDialogPreview() {
    SealTheme {
        var isCookiesEnabled by remember { mutableStateOf(false) }
        CookiesQuickSettingsDialog(
            cookieProfiles =
                List(4) {
                    CookieProfile(id = it, url = "https://www.example$it.com", content = "")
                },
            isCookiesEnabled = isCookiesEnabled,
            onCookiesToggled = { isCookiesEnabled = it },
        )
    }
}
