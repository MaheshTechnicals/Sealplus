package com.junkfood.seal.ui.page.settings.network

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.OfflineBolt
import androidx.compose.material.icons.outlined.SecurityUpdateWarning
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.SignalCellular4Bar
import androidx.compose.material.icons.outlined.SignalWifi4Bar
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.PreferenceSwitchWithDivider
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.settings.ChoiceDialog
import com.junkfood.seal.ui.page.settings.SliderItem
import com.junkfood.seal.ui.page.settings.choiceText
import com.junkfood.seal.util.ARIA2C
import com.junkfood.seal.util.FORCE_IPV4
import com.junkfood.seal.util.NETWORK_ANY
import com.junkfood.seal.util.NETWORK_MOBILE_ONLY
import com.junkfood.seal.util.NETWORK_PAUSE_DELAY_SECONDS
import com.junkfood.seal.util.NETWORK_TYPE_RESTRICTION
import com.junkfood.seal.util.NETWORK_WIFI_ONLY
import com.junkfood.seal.util.NO_CHECK_CERTIFICATE
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateValue
import com.junkfood.seal.util.RATE_LIMIT
import kotlin.math.roundToInt
import org.koin.compose.koinInject

private val NetworkTypeTexts =
    listOf(
        NETWORK_ANY to R.string.any_network,
        NETWORK_WIFI_ONLY to R.string.wifi_only,
        NETWORK_MOBILE_ONLY to R.string.mobile_only,
    )

@Composable
fun NetworkPreferences(navigateToCookieProfilePage: () -> Unit = {}, onNavigateBack: () -> Unit) {
    var showConnectionLimitDialog by remember { mutableStateOf(false) }
    var connectionLimit by remember { mutableIntStateOf(PreferenceUtil.connectionLimit) }
    var showRateLimitDialog by remember { mutableStateOf(false) }
    var showNetworkTypeDialog by remember { mutableStateOf(false) }
    var networkTypeRestriction by NETWORK_TYPE_RESTRICTION.intState
    val downloader: DownloaderV2 = koinInject()
    var aria2c by remember { mutableStateOf(ARIA2C.getBoolean()) }
    var forceIpv4 by FORCE_IPV4.booleanState
    var noCheckCertificate by NO_CHECK_CERTIFICATE.booleanState

    SealPage(title = stringResource(id = R.string.network), onNavigateBack = onNavigateBack) {
        item { PreferenceSubtitle(text = stringResource(R.string.general_settings)) }
        item {
            var isRateLimitEnabled by remember { mutableStateOf(RATE_LIMIT.getBoolean()) }

            PreferenceSwitchWithDivider(
                title = stringResource(R.string.rate_limit),
                description = stringResource(R.string.rate_limit_desc),
                icon = Icons.Outlined.Speed,
                isChecked = isRateLimitEnabled,
                onChecked = {
                    isRateLimitEnabled = !isRateLimitEnabled
                    updateValue(RATE_LIMIT, isRateLimitEnabled)
                },
                onClick = { showRateLimitDialog = true },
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
                onClick = { showNetworkTypeDialog = true },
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

        item { PreferenceSubtitle(text = stringResource(id = R.string.advanced_settings)) }

        item {
            PreferenceSwitch(
                title = stringResource(R.string.aria2),
                icon = Icons.Outlined.Bolt,
                description = stringResource(R.string.aria2_desc),
                isChecked = aria2c,
                onClick = {
                    aria2c = !aria2c
                    updateValue(ARIA2C, aria2c)
                },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(id = R.string.concurrent_download),
                description =
                    if (connectionLimit == 0) stringResource(R.string.concurrent_download_desc)
                    else connectionLimitText(connectionLimit),
                icon = Icons.Outlined.OfflineBolt,
            ) {
                showConnectionLimitDialog = true
            }
        }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.force_ipv4),
                description = stringResource(id = R.string.force_ipv4_desc),
                icon = Icons.Outlined.SettingsEthernet,
                isChecked = forceIpv4,
            ) {
                forceIpv4 = !forceIpv4
                FORCE_IPV4.updateBoolean(forceIpv4)
            }
        }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.no_check_certificate),
                description = stringResource(id = R.string.no_check_certificate_desc),
                icon = Icons.Outlined.SecurityUpdateWarning,
                isChecked = noCheckCertificate,
            ) {
                noCheckCertificate = !noCheckCertificate
                NO_CHECK_CERTIFICATE.updateBoolean(noCheckCertificate)
            }
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.cookies),
                description = stringResource(R.string.cookies_desc),
                icon = Icons.Outlined.Cookie,
                onClick = { navigateToCookieProfilePage() },
            )
        }
    }

    if (showConnectionLimitDialog) {
        ConnectionLimitDialog(
            limit = connectionLimit,
            onDismissRequest = { showConnectionLimitDialog = false },
        ) {
            connectionLimit = it
            PreferenceUtil.connectionLimit = it
        }
    }

    if (showNetworkTypeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.network_type_restriction),
            description = stringResource(R.string.network_type_restriction_desc),
            choices = NetworkTypeTexts,
            initialChoice = networkTypeRestriction,
            onDismissRequest = { showNetworkTypeDialog = false },
        ) {
            NETWORK_TYPE_RESTRICTION.updateInt(it)
            downloader.applySettings()
            networkTypeRestriction = it
        }
    }

    if (showRateLimitDialog) {
        RateLimitDialog { showRateLimitDialog = false }
    }
}
