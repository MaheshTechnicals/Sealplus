package com.junkfood.seal.ui.page.settings.general

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.PrintDisabled
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.PreferenceSwitchWithDivider
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.download.NotificationPermissionDialog
import com.junkfood.seal.ui.page.settings.ChoiceDialog
import com.junkfood.seal.util.CONFIGURE
import com.junkfood.seal.util.DEBUG
import com.junkfood.seal.util.DISABLE_PREVIEW
import com.junkfood.seal.util.DOWNLOAD_ARCHIVE
import com.junkfood.seal.util.DOWNLOAD_TYPE_INITIALIZATION
import com.junkfood.seal.util.FileUtil.getArchiveFile
import com.junkfood.seal.util.NONE
import com.junkfood.seal.util.NOTIFICATION
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PRIVATE_MODE
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.SPONSORBLOCK
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.THUMBNAIL
import com.junkfood.seal.util.USE_PREVIOUS_SELECTION
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GeneralDownloadPreferences(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showSponsorBlockDialog by remember { mutableStateOf(false) }
    var isUpdating by remember { mutableStateOf(false) }

    val downloadSubtitle by SUBTITLE.booleanState

    var displayErrorReport by DEBUG.booleanState
    var isSponsorBlockEnabled by remember { mutableStateOf(SPONSORBLOCK.getBoolean()) }
    var downloadNotification by remember { mutableStateOf(NOTIFICATION.getBoolean()) }

    var isPrivateModeEnabled by remember { mutableStateOf(PRIVATE_MODE.getBoolean()) }

    var isPreviewDisabled by remember { mutableStateOf(DISABLE_PREVIEW.getBoolean()) }
    var isNotificationPermissionGranted by remember {
        mutableStateOf(NotificationUtil.areNotificationsEnabled())
    }
    // The user may come back from the system settings.
    LifecycleResumeEffect(Unit) {
        isNotificationPermissionGranted = NotificationUtil.areNotificationsEnabled()
        onPauseOrDispose {}
    }

    val notificationPermissionLauncher =
        if (Build.VERSION.SDK_INT >= 33)
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                granted ->
                if (granted) {
                    isNotificationPermissionGranted = true
                    NOTIFICATION.updateBoolean(true)
                    downloadNotification = true
                } else if (
                    context is Activity &&
                        !ActivityCompat.shouldShowRequestPermissionRationale(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        )
                ) {
                    // The system does not ask again, so only its settings page can help.
                    context.openNotificationSettings()
                } else {
                    context.makeToast(R.string.permission_denied)
                }
            }
        else null

    var configureBeforeDownload by CONFIGURE.booleanState
    var initialType by DOWNLOAD_TYPE_INITIALIZATION.intState
    var showDownloadTypeDialog by remember { mutableStateOf(false) }

    var useDownloadArchive by DOWNLOAD_ARCHIVE.booleanState
    var showClearArchiveDialog by remember { mutableStateOf(false) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    var archiveFileContent by remember { mutableStateOf("") }

    val isPermissionGranted =
        Build.VERSION.SDK_INT > 29 ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED

    SealPage(
        title = stringResource(id = R.string.general_settings),
        onNavigateBack = onNavigateBack,
    ) {
        item { YtdlpUpdateItem(isUpdating = isUpdating, onUpdatingChange = { isUpdating = it }) }
        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.download_notification),
                description =
                    stringResource(
                        id =
                            if (isNotificationPermissionGranted)
                                R.string.download_notification_desc
                            else R.string.permission_denied
                    ),
                icon =
                    if (!isNotificationPermissionGranted) Icons.Outlined.NotificationsOff
                    else if (!downloadNotification) Icons.Outlined.Notifications
                    else Icons.Outlined.NotificationsActive,
                isChecked = downloadNotification && isNotificationPermissionGranted,
                onClick = {
                    if (!isNotificationPermissionGranted) {
                        showNotificationDialog = true
                    } else {
                        if (downloadNotification) NotificationUtil.cancelAllNotifications()
                        downloadNotification = !downloadNotification
                        PreferenceUtil.updateValue(NOTIFICATION, downloadNotification)
                    }
                },
            )
        }

        item {
            PreferenceSwitch(
                title = stringResource(id = R.string.settings_before_download),
                description = stringResource(id = R.string.settings_before_download_desc),
                icon =
                    if (configureBeforeDownload) Icons.Outlined.DoneAll
                    else Icons.Outlined.RemoveDone,
                isChecked = configureBeforeDownload,
                onClick = {
                    configureBeforeDownload = !configureBeforeDownload
                    PreferenceUtil.updateValue(CONFIGURE, configureBeforeDownload)
                },
            )
        }
        if (configureBeforeDownload) {
            item {
                PreferenceItem(
                    title = stringResource(R.string.download_type),
                    description =
                        stringResource(
                            if (initialType == USE_PREVIOUS_SELECTION) R.string.use_previous_selection
                            else R.string.none
                        ),
                    icon = Icons.Outlined.Category,
                    onClick = { showDownloadTypeDialog = true },
                )
            }
        }

        item {
            var thumbnailSwitch by remember { mutableStateOf(THUMBNAIL.getBoolean()) }
            PreferenceSwitch(
                title = stringResource(id = R.string.create_thumbnail),
                description = stringResource(id = R.string.create_thumbnail_summary),
                icon = Icons.Outlined.Image,
                isChecked = thumbnailSwitch,
                onClick = {
                    thumbnailSwitch = !thumbnailSwitch
                    PreferenceUtil.updateValue(THUMBNAIL, thumbnailSwitch)
                },
            )
        }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.print_details),
                description = stringResource(R.string.print_details_desc),
                icon =
                    if (displayErrorReport) Icons.Outlined.Print
                    else Icons.Outlined.PrintDisabled,
                onClick = {
                    displayErrorReport = !displayErrorReport
                    PreferenceUtil.updateValue(DEBUG, displayErrorReport)
                },
                isChecked = displayErrorReport,
            )
        }

        item { PreferenceSubtitle(text = stringResource(id = R.string.privacy)) }

        item {
            PreferenceSwitch(
                title = stringResource(R.string.private_mode),
                description = stringResource(R.string.private_mode_desc),
                icon =
                    if (isPrivateModeEnabled) Icons.Outlined.HistoryToggleOff
                    else Icons.Outlined.History,
                isChecked = isPrivateModeEnabled,
                onClick = {
                    isPrivateModeEnabled = !isPrivateModeEnabled
                    PreferenceUtil.updateValue(PRIVATE_MODE, isPrivateModeEnabled)
                },
            )
        }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.disable_preview),
                description = stringResource(R.string.disable_preview_desc),
                icon =
                    if (isPreviewDisabled) Icons.Outlined.VisibilityOff
                    else Icons.Outlined.Visibility,
                isChecked = isPreviewDisabled,
                onClick = {
                    isPreviewDisabled = !isPreviewDisabled
                    PreferenceUtil.updateValue(DISABLE_PREVIEW, isPreviewDisabled)
                },
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.advanced_settings)) }
        item {
            PreferenceSwitchWithDivider(
                title = stringResource(id = R.string.download_archive),
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        archiveFileContent = context.getArchiveFile().readText()
                        withContext(Dispatchers.Main) { showClearArchiveDialog = true }
                    }
                },
                icon = Icons.Outlined.Archive,
                description = stringResource(R.string.download_archive_desc),
                isChecked = useDownloadArchive,
                onChecked = {
                    useDownloadArchive = !useDownloadArchive
                    DOWNLOAD_ARCHIVE.updateBoolean(useDownloadArchive)
                },
                enabled = isPermissionGranted,
            )
        }

        item {
            PreferenceSwitchWithDivider(
                title = stringResource(R.string.sponsorblock),
                description = stringResource(R.string.sponsorblock_desc),
                icon = Icons.Outlined.MoneyOff,
                isChecked = isSponsorBlockEnabled,
                onChecked = {
                    isSponsorBlockEnabled = !isSponsorBlockEnabled
                    PreferenceUtil.updateValue(SPONSORBLOCK, isSponsorBlockEnabled)
                },
                onClick = { showSponsorBlockDialog = true },
            )
        }

        if (downloadSubtitle) {
            item { PreferenceInfo(text = stringResource(id = R.string.subtitle_sponsorblock)) }
        }
    }

    if (showDownloadTypeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.download_type),
            choices =
                listOf(
                    USE_PREVIOUS_SELECTION to R.string.use_previous_selection,
                    NONE to R.string.none,
                ),
            initialChoice = initialType,
            onDismissRequest = { showDownloadTypeDialog = false },
        ) {
            DOWNLOAD_TYPE_INITIALIZATION.updateInt(it)
            initialType = it
        }
    }
    if (showSponsorBlockDialog) {
        SponsorBlockDialog { showSponsorBlockDialog = false }
    }
    if (showClearArchiveDialog) {
        DownloadArchiveDialog(
            archiveFileContent = archiveFileContent,
            onDismissRequest = { showClearArchiveDialog = false },
        ) { content ->
            scope.launch(Dispatchers.IO) {
                runCatching { context.getArchiveFile().writeText(content) }
            }
        }
    }

    if (showNotificationDialog) {
        NotificationPermissionDialog(
            onDismissRequest = { showNotificationDialog = false },
            onPermissionGranted = {
                showNotificationDialog = false
                // Before Android 13 there is no permission to ask for, only the system switch.
                notificationPermissionLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS)
                    ?: context.openNotificationSettings()
            },
        )
    }
}

private fun Context.openNotificationSettings() {
    val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(SystemSettings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(
                SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"),
            )
        }
    runCatching { startActivity(intent) }.onFailure { makeToast(R.string.permission_denied) }
}

/** Something that can be on or off. Only for dialogs with `isList = true`. */
@Composable
fun DialogCheckBoxItem(
    modifier: Modifier = Modifier,
    text: String,
    checked: Boolean,
    onValueChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onValueChange)
                .heightIn(min = 46.dp)
                .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            modifier = Modifier.padding(end = 16.dp).clearAndSetSemantics {},
            checked = checked,
            onCheckedChange = null,
        )
        Text(
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            text = text,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
fun DownloadArchiveDialog(
    archiveFileContent: String,
    onDismissRequest: () -> Unit,
    onSaveChangesCallback: (String) -> Unit,
) {
    var editContent by remember { mutableStateOf(archiveFileContent) }

    SealDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            ConfirmButton(text = stringResource(id = R.string.save)) {
                onSaveChangesCallback(editContent)
                onDismissRequest()
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        title = { Text(text = stringResource(id = R.string.edit_file)) },
        text = {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = "archive.txt") },
                value = editContent,
                onValueChange = { editContent = it },
                textStyle =
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                minLines = 8,
                maxLines = 8,
                shape = MaterialTheme.shapes.medium,
            )
        },
    )
}

@Composable
@Preview
private fun DownloadArchiveDialogPreview() {
    DownloadArchiveDialog(
        archiveFileContent = "youtube IPf4AxotvNU\n".repeat(20),
        onDismissRequest = {},
    ) {}
}
