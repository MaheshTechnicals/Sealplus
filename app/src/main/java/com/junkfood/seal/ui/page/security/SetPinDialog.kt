package com.junkfood.seal.ui.page.security

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.AuthenticationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SetPinState {
    ENTER_NEW_PIN,
    CONFIRM_NEW_PIN,
    SUCCESS,
    ERROR,
}

@Composable
fun SetPinDialog(onDismiss: () -> Unit, onPinSet: () -> Unit, modifier: Modifier = Modifier) {
    var state by remember { mutableStateOf(SetPinState.ENTER_NEW_PIN) }
    var firstPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // The confirmed PIN is being hashed and stored.
    val isSaving = state == SetPinState.CONFIRM_NEW_PIN && confirmPin.length == 4

    fun onDigit(digit: String) {
        when (state) {
            SetPinState.ENTER_NEW_PIN -> {
                if (firstPin.length < 4) {
                    firstPin += digit

                    // Auto-advance when valid length
                    if (firstPin.length == 4) {
                        scope.launch {
                            delay(100)
                            if (AuthenticationManager.isValidPinFormat(firstPin)) {
                                state = SetPinState.CONFIRM_NEW_PIN
                            }
                        }
                    }
                }
            }
            SetPinState.CONFIRM_NEW_PIN -> {
                if (confirmPin.length < 4) {
                    confirmPin += digit

                    // Check when lengths match
                    if (confirmPin.length == firstPin.length) {
                        scope.launch {
                            delay(100)
                            if (firstPin == confirmPin) {
                                if (AuthenticationManager.setPin(firstPin)) {
                                    state = SetPinState.SUCCESS
                                    delay(1500)
                                    onPinSet()
                                } else {
                                    errorMessage = context.getString(R.string.error_setting_pin)
                                    state = SetPinState.ERROR
                                    delay(2000)
                                    state = SetPinState.ENTER_NEW_PIN
                                    firstPin = ""
                                    confirmPin = ""
                                }
                            } else {
                                errorMessage = context.getString(R.string.pins_do_not_match)
                                state = SetPinState.ERROR
                                delay(1500)
                                state = SetPinState.CONFIRM_NEW_PIN
                                confirmPin = ""
                            }
                        }
                    }
                }
            }
            else -> {}
        }
    }

    fun onBackspace() {
        when (state) {
            SetPinState.ENTER_NEW_PIN -> firstPin = firstPin.dropLast(1)
            SetPinState.CONFIRM_NEW_PIN -> confirmPin = confirmPin.dropLast(1)
            else -> {}
        }
    }

    SealDialog(
        modifier = modifier,
        onDismissRequest = {
            when {
                // The PIN is stored already, so closing early must still finish the setup.
                state == SetPinState.SUCCESS -> onPinSet()
                !isSaving -> onDismiss()
            }
        },
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
        title = {
            Text(
                text =
                    stringResource(
                        when (state) {
                            SetPinState.ENTER_NEW_PIN -> R.string.enter_new_pin
                            // The keys stay while the error is shown, so nothing jumps.
                            SetPinState.CONFIRM_NEW_PIN,
                            SetPinState.ERROR -> R.string.confirm_pin
                            SetPinState.SUCCESS -> R.string.pin_set_successfully
                        }
                    )
            )
        },
        text = {
            if (state == SetPinState.SUCCESS) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.sealColors.success,
                    )
                    Text(text = stringResource(R.string.pin_has_been_set))
                }
            } else {
                val currentPin = if (state == SetPinState.ENTER_NEW_PIN) firstPin else confirmPin
                PinDialogContent(
                    description =
                        stringResource(
                            if (state == SetPinState.ENTER_NEW_PIN) R.string.enter_pin_4_6_digits
                            else R.string.enter_pin_again
                        ),
                    error = if (state == SetPinState.ERROR) errorMessage else "",
                    filled = currentPin.length,
                    isError = state == SetPinState.ERROR,
                    isEnabled = state != SetPinState.ERROR && currentPin.length < 4,
                    onDigit = { onDigit(it) },
                    onBackspace = { onBackspace() },
                )
            }
        },
        confirmButton = null,
        dismissButton =
            if (state == SetPinState.SUCCESS) null
            else {
                {
                    DismissButton(
                        text = stringResource(android.R.string.cancel),
                        enabled = !isSaving,
                        onClick = onDismiss,
                    )
                }
            },
    )
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SetPinDialogPreview() {
    SealTheme { SetPinDialog(onDismiss = {}, onPinSet = {}) }
}
