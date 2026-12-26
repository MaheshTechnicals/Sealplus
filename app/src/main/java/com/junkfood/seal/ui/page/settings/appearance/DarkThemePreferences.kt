package com.junkfood.seal.ui.page.settings.appearance

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.component.PreferenceSingleChoiceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.util.DarkThemePreference.Companion.FOLLOW_SYSTEM
import com.junkfood.seal.util.DarkThemePreference.Companion.OFF
import com.junkfood.seal.util.DarkThemePreference.Companion.ON
import com.junkfood.seal.util.PreferenceUtil

@Composable
fun DarkThemePreferences(onNavigateBack: () -> Unit) {
    val darkThemePreference = LocalDarkTheme.current
    val isHighContrastModeEnabled = darkThemePreference.isHighContrastModeEnabled

    SealPage(
        title = stringResource(id = R.string.dark_theme),
        onNavigateBack = onNavigateBack,
    ) {
        if (Build.VERSION.SDK_INT >= 29) {
            item {
                PreferenceSingleChoiceItem(
                    text = stringResource(R.string.follow_system),
                    selected = darkThemePreference.darkThemeValue == FOLLOW_SYSTEM,
                ) {
                    PreferenceUtil.modifyDarkThemePreference(FOLLOW_SYSTEM)
                }
            }
        }
        item {
            PreferenceSingleChoiceItem(
                text = stringResource(R.string.on),
                selected = darkThemePreference.darkThemeValue == ON,
            ) {
                PreferenceUtil.modifyDarkThemePreference(ON)
            }
        }
        item {
            PreferenceSingleChoiceItem(
                text = stringResource(R.string.off),
                selected = darkThemePreference.darkThemeValue == OFF,
            ) {
                PreferenceUtil.modifyDarkThemePreference(OFF)
            }
        }
        item { PreferenceSubtitle(text = stringResource(R.string.additional_settings)) }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.high_contrast),
                icon = Icons.Outlined.Contrast,
                isChecked = isHighContrastModeEnabled,
            ) {
                PreferenceUtil.modifyDarkThemePreference(
                    isHighContrastModeEnabled = !isHighContrastModeEnabled
                )
            }
        }
    }
}
