package com.junkfood.seal.ui.page.settings.sealplus

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.MAX_DOWNLOADS
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.security.LockScreen
import com.junkfood.seal.ui.page.settings.ChoiceDialog
import com.junkfood.seal.ui.page.settings.SliderItem
import com.junkfood.seal.ui.page.settings.choiceText
import com.junkfood.seal.util.AuthenticationManager
import com.junkfood.seal.util.MAX_CONCURRENT_DOWNLOADS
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
import kotlin.math.roundToInt
import org.koin.compose.koinInject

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
    onNavigateToCountryAccess: () -> Unit = {},
) {
    val downloader: DownloaderV2 = koinInject()
    var notificationSound by remember { mutableStateOf(NOTIFICATION_SOUND.getBoolean()) }
    var sponsorDialogFrequency by remember { mutableIntStateOf(SPONSOR_DIALOG_FREQUENCY.getInt()) }
    var showSponsorFrequencyDialog by remember { mutableStateOf(false) }

    // The page opens only after the PIN, if there is one.
    var showAuthScreen by remember { mutableStateOf(false) }
    var isAuthenticated by remember { mutableStateOf(false) }

    // Back closes the lock screen, not the page behind it.
    BackHandler(enabled = showAuthScreen) { showAuthScreen = false }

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

        item { PreferenceSubtitle(text = stringResource(R.string.network)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.country_access),
                description = stringResource(R.string.country_access_desc),
                icon = Icons.Outlined.Public,
                onClick = onNavigateToCountryAccess,
            )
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
