package com.junkfood.seal.ui.page.settings.appearance

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSingleChoiceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferencesHintCard
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.settings.about.weblate
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.LocaleLanguageCodeMap
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.setLanguage
import com.junkfood.seal.util.toDisplayName
import java.util.Locale

@Composable
fun LanguagePage(onNavigateBack: () -> Unit = {}) {
    // Null while the app follows the system language.
    var selectedLocale by remember {
        mutableStateOf(AppCompatDelegate.getApplicationLocales()[0])
    }
    val context = LocalContext.current
    val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                val uri = Uri.fromParts("package", context.packageName, null)
                data = uri
            }
        } else {
            Intent()
        }

    val preferredLocales = remember {
        val defaultLocaleListCompat = LocaleListCompat.getDefault()
        val mLocaleSet = mutableSetOf<Locale>()

        for (index in 0..defaultLocaleListCompat.size()) {
            val locale = defaultLocaleListCompat[index]
            if (locale != null) {
                mLocaleSet.add(locale)
            }
        }

        return@remember mLocaleSet
    }

    val supportedLocales = LocaleLanguageCodeMap.keys

    val suggestedLocales =
        remember(preferredLocales) {
            val localeSet = mutableSetOf<Locale>()

            preferredLocales.forEach { desired ->
                val matchedLocale =
                    supportedLocales.firstOrNull { supported ->
                        LocaleListCompat.matchesLanguageAndScript(
                            /* supported = */ desired,
                            /* desired = */ supported,
                        )
                    }
                if (matchedLocale != null) {
                    localeSet.add(matchedLocale)
                }
            }

            return@remember localeSet
        }

    val otherLocales = supportedLocales - suggestedLocales

    val isSystemLocaleSettingsAvailable =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_ALL)
                .isNotEmpty()
        } else {
            false
        }
    LanguagePageImpl(
        onNavigateBack = onNavigateBack,
        suggestedLocales = suggestedLocales,
        otherLocales = otherLocales,
        isSystemLocaleSettingsAvailable = isSystemLocaleSettingsAvailable,
        onNavigateToSystemLocaleSettings = {
            if (isSystemLocaleSettingsAvailable) {
                context.startActivity(intent)
            }
        },
        selectedLocale = selectedLocale,
    ) {
        selectedLocale = it
        PreferenceUtil.saveLocalePreference(it)
        setLanguage(it)
    }
}

@Composable
private fun LanguagePageImpl(
    onNavigateBack: () -> Unit = {},
    suggestedLocales: Set<Locale>,
    otherLocales: Set<Locale>,
    isSystemLocaleSettingsAvailable: Boolean = false,
    onNavigateToSystemLocaleSettings: () -> Unit,
    selectedLocale: Locale?,
    onLanguageSelected: (Locale?) -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current

    SealPage(title = stringResource(id = R.string.language), onNavigateBack = onNavigateBack) {
        item {
            PreferencesHintCard(
                title = stringResource(R.string.translate),
                description = stringResource(R.string.translate_desc),
                icon = Icons.Outlined.Translate,
            ) {
                uriHandler.openUri(weblate)
            }
        }

        item { PreferenceSubtitle(text = stringResource(id = R.string.suggested)) }
        item {
            PreferenceSingleChoiceItem(
                text = stringResource(id = R.string.follow_system),
                selected = selectedLocale == null,
            ) {
                onLanguageSelected(null)
            }
        }
        items(suggestedLocales.toList()) { locale ->
            PreferenceSingleChoiceItem(
                text = locale.toDisplayName(),
                selected = selectedLocale == locale,
            ) {
                onLanguageSelected(locale)
            }
        }

        item { PreferenceSubtitle(text = stringResource(id = R.string.all_languages)) }
        items(otherLocales.toList()) { locale ->
            PreferenceSingleChoiceItem(
                text = locale.toDisplayName(),
                selected = selectedLocale == locale,
            ) {
                onLanguageSelected(locale)
            }
        }

        if (isSystemLocaleSettingsAvailable) {
            item {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                PreferenceItem(
                    title = stringResource(R.string.system_settings),
                    onClick = onNavigateToSystemLocaleSettings,
                )
            }
        }
    }
}

@Preview
@Composable
private fun LanguagePagePreview() {
    var language by remember { mutableStateOf(Locale.JAPANESE) }
    val map = setOf(Locale.forLanguageTag("en-US"))
    SealTheme {
        LanguagePageImpl(
            suggestedLocales = map,
            otherLocales = map + Locale.forLanguageTag("ja-JP"),
            isSystemLocaleSettingsAvailable = true,
            onNavigateToSystemLocaleSettings = {},
            selectedLocale = language,
        ) {
            language = it
        }
    }
}
