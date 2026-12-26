package com.junkfood.seal.ui.page.settings

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.EnergySavingsLeaf
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SettingsApplications
import androidx.compose.material.icons.outlined.SignalCellular4Bar
import androidx.compose.material.icons.outlined.SignalWifi4Bar
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.ViewComfy
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferencesCautionCard
import com.junkfood.seal.ui.component.PreferencesHintCard
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.util.BatteryUtil
import com.junkfood.seal.util.EXTRACT_AUDIO
import com.junkfood.seal.util.PreferenceUtil.getBoolean

private const val TAG = "SettingsPage"

/** A page of the navigation bar. It leads to all other settings. */
@Composable
fun SettingsPage(onNavigateTo: (String) -> Unit) {
    val context = LocalContext.current
    // Shown as long as the system limits the app, even if the user closed the dialog of the home
    // page.
    var showBatteryHint by remember {
        mutableStateOf(!BatteryUtil.isIgnoringBatteryOptimizations(context))
    }
    val batteryIntent = remember { BatteryUtil.buildBatterySettingsIntent(context) }
    val isActivityAvailable = remember { BatteryUtil.isIntentResolvable(context, batteryIntent) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            showBatteryHint = !BatteryUtil.isIgnoringBatteryOptimizations(context)
        }

    SealPage(title = stringResource(R.string.settings)) {
        if (isActivityAvailable) {
            item {
                AnimatedVisibility(
                    visible = showBatteryHint,
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    PreferencesCautionCard(
                        title = stringResource(R.string.battery_configuration),
                        description = stringResource(R.string.battery_configuration_desc),
                        icon = Icons.Outlined.EnergySavingsLeaf,
                    ) {
                        // The page of some manufacturers exists, but does not let other apps open
                        // it. Then the one of Android has to do.
                        runCatching { launcher.launch(batteryIntent) }
                            .onFailure { error ->
                                Log.w(TAG, "The battery page of the manufacturer failed", error)
                                runCatching {
                                        launcher.launch(
                                            BatteryUtil.buildStandardBatteryIntent(context)
                                        )
                                    }
                                    .onFailure { Log.e(TAG, "The battery page failed", it) }
                            }
                    }
                }
            }
        }
        item {
            PreferencesHintCard(
                title = stringResource(R.string.sponsor),
                description = stringResource(R.string.sponsor_desc),
                icon = Icons.Outlined.VolunteerActivism,
            ) {
                onNavigateTo(Route.DONATE)
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.downloads_history)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.general_settings),
                description = stringResource(R.string.general_settings_desc),
                icon = Icons.Outlined.SettingsApplications,
            ) {
                onNavigateTo(Route.GENERAL_DOWNLOAD_PREFERENCES)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.download_directory),
                description = stringResource(R.string.download_directory_desc),
                icon = Icons.Outlined.Folder,
            ) {
                onNavigateTo(Route.DOWNLOAD_DIRECTORY)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.format),
                description = stringResource(R.string.format_settings_desc),
                icon =
                    if (EXTRACT_AUDIO.getBoolean()) Icons.Outlined.AudioFile
                    else Icons.Outlined.VideoFile,
            ) {
                onNavigateTo(Route.DOWNLOAD_FORMAT)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.network),
                description = stringResource(R.string.network_settings_desc),
                icon =
                    if (App.connectivityManager.isActiveNetworkMetered)
                        Icons.Outlined.SignalCellular4Bar
                    else Icons.Outlined.SignalWifi4Bar,
            ) {
                onNavigateTo(Route.NETWORK_PREFERENCES)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.custom_command),
                description = stringResource(R.string.custom_command_desc),
                icon = Icons.Outlined.Terminal,
            ) {
                onNavigateTo(Route.TEMPLATE)
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.settings_group_app)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.look_and_feel),
                description = stringResource(R.string.display_settings),
                icon = Icons.Outlined.Palette,
            ) {
                onNavigateTo(Route.APPEARANCE)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.interface_and_interaction),
                description = stringResource(R.string.settings_before_download),
                icon = Icons.Outlined.ViewComfy,
            ) {
                onNavigateTo(Route.INTERACTION)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.sealplus_extras),
                description = stringResource(R.string.sealplus_extras_desc),
                icon = Icons.Outlined.Extension,
            ) {
                onNavigateTo(Route.SEALPLUS_EXTRAS)
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.settings_group_help)) }
        item {
            PreferenceItem(
                title = stringResource(R.string.trouble_shooting),
                description = stringResource(R.string.trouble_shooting_desc),
                icon = Icons.Outlined.BugReport,
            ) {
                onNavigateTo(Route.TROUBLESHOOTING)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.about),
                description = stringResource(R.string.about_page),
                icon = Icons.Outlined.Info,
            ) {
                onNavigateTo(Route.ABOUT)
            }
        }
    }
}
