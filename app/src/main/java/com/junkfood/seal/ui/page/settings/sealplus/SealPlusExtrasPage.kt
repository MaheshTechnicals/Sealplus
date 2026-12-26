package com.junkfood.seal.ui.page.settings.sealplus

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SignalCellular4Bar
import androidx.compose.material.icons.outlined.SignalWifi4Bar
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.MAX_DOWNLOADS
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSingleChoiceItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.security.LockScreen
import com.junkfood.seal.ui.page.settings.DialogDescription
import com.junkfood.seal.ui.page.settings.ThinSlider
import com.junkfood.seal.util.ARIA2C
import com.junkfood.seal.util.ARIA2C_CONNECTIONS
import com.junkfood.seal.util.AuthenticationManager
import com.junkfood.seal.util.FORMAT_LIST_VIEW
import com.junkfood.seal.util.MAX_CONCURRENT_DOWNLOADS
import com.junkfood.seal.util.NETWORK_ANY
import com.junkfood.seal.util.NETWORK_MOBILE_ONLY
import com.junkfood.seal.util.NETWORK_PAUSE_DELAY_SECONDS
import com.junkfood.seal.util.NETWORK_TYPE_RESTRICTION
import com.junkfood.seal.util.NETWORK_WIFI_ONLY
import com.junkfood.seal.util.NOTIFICATION_ERROR_SOUND
import com.junkfood.seal.util.NOTIFICATION_LED
import com.junkfood.seal.util.NOTIFICATION_SOUND
import com.junkfood.seal.util.NOTIFICATION_SUCCESS_SOUND
import com.junkfood.seal.util.NOTIFICATION_VIBRATE
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.SPONSOR_DIALOG_FREQUENCY
import com.junkfood.seal.util.SPONSOR_FREQ_MONTHLY
import com.junkfood.seal.util.SPONSOR_FREQ_OFF
import com.junkfood.seal.util.SPONSOR_FREQ_WEEKLY
import com.junkfood.seal.util.makeToast
import kotlin.math.roundToInt
import org.koin.compose.koinInject

/** aria2c allows at most 16. */
private val ConnectionCounts = listOf(2, 4, 8, 16)

private val NetworkTypeTexts =
    listOf(
        NETWORK_ANY to R.string.any_network,
        NETWORK_WIFI_ONLY to R.string.wifi_only,
        NETWORK_MOBILE_ONLY to R.string.mobile_only,
    )

private val SponsorFrequencyTexts =
    listOf(
        SPONSOR_FREQ_OFF to R.string.sponsor_dialog_off,
        SPONSOR_FREQ_WEEKLY to R.string.sponsor_dialog_weekly,
        SPONSOR_FREQ_MONTHLY to R.string.sponsor_dialog_monthly,
    )

@Composable
fun SealPlusExtrasPage(
    onNavigateBack: () -> Unit,
    onNavigateToSecurity: () -> Unit = {},
    onNavigateToHiddenContent: () -> Unit = {},
    onNavigateToCountryAccess: () -> Unit = {},
) {
    val context = LocalContext.current
    val downloader: DownloaderV2 = koinInject()
    var networkTypeRestriction by remember { mutableIntStateOf(NETWORK_TYPE_RESTRICTION.getInt()) }
    var showNetworkDialog by remember { mutableStateOf(false) }
    var notificationSound by remember { mutableStateOf(NOTIFICATION_SOUND.getBoolean()) }
    var sponsorDialogFrequency by remember { mutableIntStateOf(SPONSOR_DIALOG_FREQUENCY.getInt()) }
    var showSponsorFrequencyDialog by remember { mutableStateOf(false) }

    // Both pages open only after the PIN, if there is one.
    var showAuthScreen by remember { mutableStateOf(false) }
    var isAuthenticated by remember { mutableStateOf(false) }
    var showHiddenContentAuthScreen by remember { mutableStateOf(false) }
    var hiddenContentAuthDone by remember { mutableStateOf(false) }

    // Back closes the lock screen, not the page behind it.
    BackHandler(enabled = showAuthScreen || showHiddenContentAuthScreen) {
        showAuthScreen = false
        showHiddenContentAuthScreen = false
    }

    if (showAuthScreen && !isAuthenticated) {
        LockScreen(
            onUnlocked = {
                isAuthenticated = true
                showAuthScreen = false
                onNavigateToSecurity()
            },
            useBiometric = AuthenticationManager.useBiometric(),
        )
        return
    }
    if (showHiddenContentAuthScreen && !hiddenContentAuthDone) {
        LockScreen(
            onUnlocked = {
                hiddenContentAuthDone = true
                showHiddenContentAuthScreen = false
                onNavigateToHiddenContent()
            },
            useBiometric = AuthenticationManager.useBiometric(),
        )
        return
    }

    fun isLocked() =
        AuthenticationManager.isSecurityEnabled() && AuthenticationManager.isPinSet()

    SealPage(
        title = stringResource(id = R.string.sealplus_extras),
        onNavigateBack = onNavigateBack,
    ) {
        item { PreferenceSubtitle(text = stringResource(R.string.download_control)) }
        item {
            var maxDownloads by remember {
                mutableIntStateOf(
                    // 0 was "unlimited".
                    MAX_CONCURRENT_DOWNLOADS.getInt().takeIf { it in 1..MAX_DOWNLOADS }
                        ?: MAX_DOWNLOADS
                )
            }
            SliderItem(
                title = stringResource(R.string.max_concurrent_downloads),
                description = stringResource(R.string.concurrent_downloads_desc, maxDownloads),
                icon = Icons.Outlined.Downloading,
                valueText = maxDownloads.toString(),
                value = maxDownloads.toFloat(),
                onValueChange = { maxDownloads = it.roundToInt() },
                onValueChangeFinished = {
                    MAX_CONCURRENT_DOWNLOADS.updateInt(maxDownloads)
                    downloader.applySettings()
                },
                valueRange = 1f..MAX_DOWNLOADS.toFloat(),
                steps = MAX_DOWNLOADS - 2,
            )
        }
        item {
            var connections by remember {
                mutableIntStateOf(
                    ARIA2C_CONNECTIONS.getInt().takeIf { it in ConnectionCounts }
                        ?: ConnectionCounts.last()
                )
            }
            val isAria2cOn = remember { ARIA2C.getBoolean() }
            SliderItem(
                title = stringResource(R.string.aria2c_connections),
                description =
                    if (isAria2cOn) stringResource(R.string.aria2c_connections_desc, connections)
                    else stringResource(R.string.aria2c_connections_off),
                icon = Icons.Outlined.Bolt,
                valueText = connections.toString(),
                value = ConnectionCounts.indexOf(connections).toFloat(),
                onValueChange = {
                    connections =
                        ConnectionCounts[it.roundToInt().coerceIn(ConnectionCounts.indices)]
                },
                onValueChangeFinished = { ARIA2C_CONNECTIONS.updateInt(connections) },
                valueRange = 0f..ConnectionCounts.lastIndex.toFloat(),
                steps = ConnectionCounts.size - 2,
                enabled = isAria2cOn,
                ends = ConnectionCounts.first() to ConnectionCounts.last(),
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.network)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.country_access),
                description = stringResource(R.string.country_access_desc),
                icon = Icons.Outlined.Public,
                onClick = onNavigateToCountryAccess,
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.network_type_restriction),
                description = choiceText(NetworkTypeTexts, networkTypeRestriction, NETWORK_ANY),
                icon =
                    when (networkTypeRestriction) {
                        NETWORK_WIFI_ONLY -> Icons.Outlined.SignalWifi4Bar
                        NETWORK_MOBILE_ONLY -> Icons.Outlined.SignalCellular4Bar
                        else -> Icons.Outlined.NetworkCheck
                    },
                onClick = { showNetworkDialog = true },
            )
        }
        item {
            var delaySeconds by remember { mutableIntStateOf(NETWORK_PAUSE_DELAY_SECONDS.getInt()) }
            SliderItem(
                title = stringResource(R.string.network_pause_delay_title),
                description = stringResource(R.string.network_pause_delay_desc, delaySeconds),
                icon = Icons.Outlined.Timer,
                valueText = delaySeconds.toString(),
                value = delaySeconds.toFloat(),
                onValueChange = { delaySeconds = it.roundToInt().coerceIn(5, 120) },
                onValueChangeFinished = { NETWORK_PAUSE_DELAY_SECONDS.updateInt(delaySeconds) },
                valueRange = 5f..120f,
                steps = 114,
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.format_selection_layout)) }
        item {
            var formatListView by remember { mutableStateOf(FORMAT_LIST_VIEW.getBoolean()) }
            PreferenceSwitch(
                title = stringResource(R.string.format_list_view_title),
                description = stringResource(R.string.format_list_view_desc),
                icon = Icons.Outlined.ViewAgenda,
                isChecked = formatListView,
            ) {
                formatListView = !formatListView
                FORMAT_LIST_VIEW.updateBoolean(formatListView)
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.security_and_privacy)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.app_lock),
                description = stringResource(R.string.lock_app_with_pin_biometric),
                icon = Icons.Outlined.Lock,
                onClick = { if (isLocked()) showAuthScreen = true else onNavigateToSecurity() },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.hidden_content),
                description = stringResource(R.string.hidden_content_desc),
                icon = Icons.Outlined.VisibilityOff,
                onClick = {
                    // Without a PIN, hidden files would not be hidden.
                    if (isLocked()) {
                        hiddenContentAuthDone = false
                        showHiddenContentAuthScreen = true
                    } else {
                        context.makeToast(R.string.hidden_content_requires_app_lock)
                    }
                },
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.notification_settings)) }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.notification_sound_settings),
                description = stringResource(R.string.notification_sound_desc),
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                isChecked = notificationSound,
            ) {
                notificationSound = !notificationSound
                updateNotificationSetting(NOTIFICATION_SOUND, notificationSound)
            }
        }
        item {
            NotificationSwitch(
                key = NOTIFICATION_VIBRATE,
                title = stringResource(R.string.notification_vibrate_settings),
                description = stringResource(R.string.notification_vibrate_desc),
                icon = Icons.Outlined.Vibration,
                enabled = notificationSound,
            )
        }
        item {
            NotificationSwitch(
                key = NOTIFICATION_LED,
                title = stringResource(R.string.notification_led_settings),
                description = stringResource(R.string.notification_led_desc),
                icon = Icons.Outlined.Lightbulb,
                enabled = notificationSound,
            )
        }
        item {
            NotificationSwitch(
                key = NOTIFICATION_SUCCESS_SOUND,
                title = stringResource(R.string.notification_success_sound_settings),
                description = stringResource(R.string.notification_success_sound_desc),
                icon = Icons.Outlined.TaskAlt,
                enabled = notificationSound,
            )
        }
        item {
            NotificationSwitch(
                key = NOTIFICATION_ERROR_SOUND,
                title = stringResource(R.string.notification_error_sound_settings),
                description = stringResource(R.string.notification_error_sound_desc),
                icon = Icons.Outlined.ErrorOutline,
                enabled = notificationSound,
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.sponsor_support_section)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.sponsor_dialog_frequency_title),
                description =
                    choiceText(SponsorFrequencyTexts, sponsorDialogFrequency, SPONSOR_FREQ_WEEKLY),
                icon = Icons.Outlined.VolunteerActivism,
                onClick = { showSponsorFrequencyDialog = true },
            )
        }
    }

    if (showSponsorFrequencyDialog) {
        ChoiceDialog(
            title = stringResource(R.string.sponsor_dialog_frequency_title),
            description = stringResource(R.string.sponsor_dialog_frequency_desc),
            choices = SponsorFrequencyTexts,
            initialChoice = sponsorDialogFrequency,
            onDismissRequest = { showSponsorFrequencyDialog = false },
        ) {
            SPONSOR_DIALOG_FREQUENCY.updateInt(it)
            sponsorDialogFrequency = it
        }
    }
    if (showNetworkDialog) {
        ChoiceDialog(
            title = stringResource(R.string.network_type_restriction),
            description = stringResource(R.string.network_type_restriction_desc),
            choices = NetworkTypeTexts,
            initialChoice = networkTypeRestriction,
            onDismissRequest = { showNetworkDialog = false },
        ) {
            NETWORK_TYPE_RESTRICTION.updateInt(it)
            downloader.applySettings()
            networkTypeRestriction = it
        }
    }
}

private fun updateNotificationSetting(key: String, isOn: Boolean) {
    key.updateBoolean(isOn)
    // On Android 8+ these settings are part of the notification channels.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        NotificationUtil.createNotificationChannel()
    }
}

/** One of the settings that only count while the sound of notifications is on. */
@Composable
private fun NotificationSwitch(
    key: String,
    title: String,
    description: String,
    icon: ImageVector,
    enabled: Boolean,
) {
    var isOn by remember { mutableStateOf(key.getBoolean()) }
    PreferenceSwitch(
        title = title,
        description = description,
        icon = icon,
        isChecked = isOn,
        enabled = enabled,
    ) {
        isOn = !isOn
        updateNotificationSetting(key, isOn)
    }
}

/** A number that is set with a slider. */
@Composable
private fun SliderItem(
    title: String,
    description: String,
    icon: ImageVector,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean = true,
    /** What the user reads below both ends. The slider itself may count something else. */
    ends: Pair<Int, Int> = valueRange.start.roundToInt() to valueRange.endInclusive.roundToInt(),
) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 10.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(top = 2.dp, end = 18.dp).size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = valueText,
                    modifier = Modifier.padding(start = 16.dp).alignByBaseline(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ThinSlider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                description = title,
                enabled = enabled,
                onValueChangeFinished = onValueChangeFinished,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ends.toList().forEach {
                    Text(
                        text = it.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The name of [value], or that of [default] when an older version saved something else. */
@Composable
private fun choiceText(choices: List<Pair<Int, Int>>, value: Int, default: Int): String {
    val choice =
        choices.firstOrNull { it.first == value } ?: choices.first { it.first == default }
    return stringResource(choice.second)
}

@Composable
private fun ChoiceDialog(
    title: String,
    description: String,
    choices: List<Pair<Int, Int>>,
    initialChoice: Int,
    onDismissRequest: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var selected by remember { mutableIntStateOf(initialChoice) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogDescription(text = description)
                choices.forEach { (choice, textId) ->
                    DialogSingleChoiceItem(
                        text = stringResource(textId),
                        selected = selected == choice,
                    ) {
                        selected = choice
                    }
                }
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismissRequest)
        },
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.okay)) {
                onConfirm(selected)
                onDismissRequest()
            }
        },
    )
}
