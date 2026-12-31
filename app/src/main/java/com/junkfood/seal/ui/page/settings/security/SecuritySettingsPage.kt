package com.junkfood.seal.ui.page.settings.security

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DialogSingleChoiceItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitch
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.security.PinDialogContent
import com.junkfood.seal.ui.page.security.SetPinDialog
import com.junkfood.seal.ui.page.security.errorText
import com.junkfood.seal.ui.page.security.rememberPinEntryState
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.AuthenticationManager
import com.junkfood.seal.util.makeToast

@Composable
fun SecuritySettingsPage(onBackPressed: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var securityEnabled by remember { mutableStateOf(AuthenticationManager.isSecurityEnabled()) }
    var useBiometric by remember { mutableStateOf(AuthenticationManager.useBiometric()) }
    var requireAuthOnLaunch by remember {
        mutableStateOf(AuthenticationManager.requireAuthOnLaunch())
    }
    var authTimeout by remember { mutableIntStateOf(AuthenticationManager.getAuthTimeout()) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showVerifyOldPinDialog by remember { mutableStateOf(false) }
    var showTimeoutDialog by remember { mutableStateOf(false) }
    var showDisableSecurityDialog by remember { mutableStateOf(false) }
    var showResetAppLockDialog by remember { mutableStateOf(false) }

    val isPinSet = AuthenticationManager.isPinSet()
    var isBiometricAvailable by remember {
        mutableStateOf(AuthenticationManager.isBiometricAvailable(context))
    }
    // The user may come back from the system settings after adding a fingerprint.
    LifecycleResumeEffect(Unit) {
        isBiometricAvailable = AuthenticationManager.isBiometricAvailable(context)
        onPauseOrDispose {}
    }
    val biometricStatusMessage = AuthenticationManager.getBiometricStatusMessage(context)

    SealPage(
        title = stringResource(R.string.security_settings),
        modifier = modifier,
        onNavigateBack = onBackPressed,
    ) {
        item { PreferenceSubtitle(text = stringResource(R.string.app_lock)) }
        item {
            PreferenceSwitch(
                title = stringResource(R.string.enable_app_lock),
                description = stringResource(R.string.protect_app_with_pin_biometric),
                icon = Icons.Outlined.Lock,
                isChecked = securityEnabled,
                onClick = {
                    if (!securityEnabled) {
                        // Enabling security - need to set PIN first
                        if (!isPinSet) {
                            showSetPinDialog = true
                        } else {
                            securityEnabled = true
                            AuthenticationManager.setSecurityEnabled(true)
                            context.makeToast(R.string.security_enabled)
                        }
                    } else {
                        showDisableSecurityDialog = true
                    }
                },
            )
        }

        if (securityEnabled && isPinSet) {
            item { PreferenceSubtitle(text = stringResource(R.string.authentication_methods)) }
            item {
                PreferenceSwitch(
                    title = stringResource(R.string.use_biometric_authentication),
                    description =
                        if (isBiometricAvailable) {
                            stringResource(R.string.unlock_with_fingerprint_face)
                        } else {
                            biometricStatusMessage
                        },
                    icon = Icons.Outlined.Fingerprint,
                    enabled = isBiometricAvailable,
                    isChecked = useBiometric && isBiometricAvailable,
                    onClick = {
                        useBiometric = !useBiometric
                        AuthenticationManager.setUseBiometric(useBiometric)
                    },
                )
            }

            item { PreferenceSubtitle(text = stringResource(R.string.pin_management)) }
            item {
                PreferenceItem(
                    title = stringResource(R.string.change_pin),
                    description = stringResource(R.string.update_your_pin_code),
                    icon = Icons.Outlined.Key,
                    onClick = { showVerifyOldPinDialog = true },
                )
            }

            item { PreferenceSubtitle(text = stringResource(R.string.security_options)) }
            item {
                PreferenceSwitch(
                    title = stringResource(R.string.require_auth_on_launch),
                    description =
                        stringResource(R.string.always_require_authentication_when_opening),
                    icon = Icons.Outlined.LockOpen,
                    isChecked = requireAuthOnLaunch,
                    onClick = {
                        requireAuthOnLaunch = !requireAuthOnLaunch
                        AuthenticationManager.setRequireAuthOnLaunch(requireAuthOnLaunch)
                    },
                )
            }
            item {
                PreferenceItem(
                    title = stringResource(R.string.authentication_timeout),
                    description =
                        if (authTimeout == 0) stringResource(R.string.auth_timeout_immediately)
                        else stringResource(R.string.auth_timeout_description, authTimeout),
                    icon = Icons.Outlined.Timer,
                    onClick = { showTimeoutDialog = true },
                )
            }

            item { PreferenceSubtitle(text = stringResource(R.string.reset_options)) }
            item {
                PreferenceItem(
                    title = stringResource(R.string.reset_app_lock),
                    description = stringResource(R.string.reset_app_lock_desc),
                    icon = Icons.Outlined.RestartAlt,
                    onClick = { showResetAppLockDialog = true },
                )
            }
        }

        item { PreferenceInfo(text = stringResource(R.string.security_info_message)) }
    }

    if (showSetPinDialog) {
        SetPinDialog(
            onDismiss = { showSetPinDialog = false },
            onPinSet = {
                showSetPinDialog = false
                securityEnabled = true
                AuthenticationManager.setSecurityEnabled(true)
                context.makeToast(R.string.security_enabled)
            },
        )
    }

    // The PIN can only be changed by someone who knows the old one.
    if (showVerifyOldPinDialog) {
        VerifyOldPinDialog(
            onDismiss = { showVerifyOldPinDialog = false },
            onVerified = {
                showVerifyOldPinDialog = false
                showChangePinDialog = true
            },
        )
    }

    if (showChangePinDialog) {
        SetPinDialog(
            onDismiss = { showChangePinDialog = false },
            onPinSet = {
                showChangePinDialog = false
                context.makeToast(R.string.pin_changed_successfully)
            },
        )
    }

    if (showTimeoutDialog) {
        AuthTimeoutDialog(
            currentTimeout = authTimeout,
            onDismiss = { showTimeoutDialog = false },
            onConfirm = { newTimeout ->
                authTimeout = newTimeout
                AuthenticationManager.setAuthTimeout(newTimeout)
                showTimeoutDialog = false
                context.makeToast(R.string.timeout_updated)
            },
        )
    }

    if (showDisableSecurityDialog) {
        SealDialog(
            onDismissRequest = { showDisableSecurityDialog = false },
            icon = Icons.Outlined.LockOpen,
            isDanger = true,
            title = { Text(stringResource(R.string.disable_security)) },
            text = { Text(stringResource(R.string.disable_security_warning)) },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.disable)) {
                    securityEnabled = false
                    AuthenticationManager.setSecurityEnabled(false)
                    AuthenticationManager.resetAuthTime()
                    showDisableSecurityDialog = false
                    context.makeToast(R.string.security_disabled)
                }
            },
            dismissButton = {
                DismissButton(text = stringResource(android.R.string.cancel)) {
                    showDisableSecurityDialog = false
                }
            },
        )
    }

    if (showResetAppLockDialog) {
        SealDialog(
            onDismissRequest = { showResetAppLockDialog = false },
            icon = Icons.Outlined.RestartAlt,
            isDanger = true,
            title = { Text(stringResource(R.string.reset_app_lock)) },
            text = {
                Text(
                    text = stringResource(R.string.reset_app_lock_warning),
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    // It has a list in it.
                    textAlign = TextAlign.Start,
                )
            },
            confirmButton = {
                DestructiveButton(text = stringResource(R.string.reset)) {
                    AuthenticationManager.resetAppLock()
                    securityEnabled = false
                    showResetAppLockDialog = false
                    context.makeToast(R.string.app_lock_reset_success)
                    // Navigate back after reset
                    onBackPressed()
                }
            },
            dismissButton = {
                DismissButton(text = stringResource(android.R.string.cancel)) {
                    showResetAppLockDialog = false
                }
            },
        )
    }
}

@Composable
private fun VerifyOldPinDialog(onDismiss: () -> Unit, onVerified: () -> Unit) {
    val state = rememberPinEntryState(onVerified)

    SealDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.verify_old_pin)) },
        text = {
            PinDialogContent(
                description = stringResource(R.string.enter_current_pin_to_continue),
                error = state.errorText(),
                filled = state.pin.length,
                isError = state.isError,
                isEnabled = !state.isLockedOut,
                onDigit = state::onDigit,
                onBackspace = state::onBackspace,
            )
        },
        confirmButton = null,
        dismissButton = {
            DismissButton(text = stringResource(android.R.string.cancel), onClick = onDismiss)
        },
    )
}

@Composable
private fun AuthTimeoutDialog(
    currentTimeout: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var selectedTimeout by remember { mutableIntStateOf(currentTimeout) }
    val timeoutOptions = listOf(0, 1, 2, 5, 10, 15, 30, 60)

    SealDialog(
        onDismissRequest = onDismiss,
        isList = true,
        title = { Text(stringResource(R.string.authentication_timeout)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.select_timeout_duration),
                    modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                timeoutOptions.forEach { timeout ->
                    DialogSingleChoiceItem(
                        text =
                            if (timeout == 0) stringResource(R.string.immediately)
                            else stringResource(R.string.timeout_minutes, timeout),
                        selected = selectedTimeout == timeout,
                    ) {
                        selectedTimeout = timeout
                    }
                }
            }
        },
        confirmButton = {
            ConfirmButton(text = stringResource(android.R.string.ok)) {
                onConfirm(selectedTimeout)
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(android.R.string.cancel), onClick = onDismiss)
        },
    )
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SecuritySettingsPagePreview() {
    SealTheme { SecuritySettingsPage(onBackPressed = {}) }
}
