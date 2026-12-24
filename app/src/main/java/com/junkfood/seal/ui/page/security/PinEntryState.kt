package com.junkfood.seal.ui.page.security

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.junkfood.seal.R
import com.junkfood.seal.util.AuthenticationManager
import kotlinx.coroutines.delay

private const val PIN_LENGTH = 4

/**
 * State of a PIN field, shared by [LockScreen] and the "verify current PIN" dialog. Wrong attempts
 * and the lockout live in [AuthenticationManager], so they count for both places together.
 */
@Stable
internal class PinEntryState {
    var pin by mutableStateOf("")
    var isError by mutableStateOf(false)

    /** Stays until the next digit, so it can be read while the pad already works again. */
    var errorMessage by mutableStateOf("")
    var lockoutSecondsLeft by mutableIntStateOf(AuthenticationManager.getLockoutSecondsLeft())

    val isLockedOut: Boolean
        get() = lockoutSecondsLeft > 0

    /** False while a complete PIN is being checked, so it cannot change during the check. */
    val isEnabled: Boolean
        get() = pin.length < PIN_LENGTH && !isLockedOut

    fun onDigit(digit: String) {
        if (!isEnabled) return
        errorMessage = ""
        pin += digit
    }

    fun onBackspace() {
        if (isEnabled) pin = pin.dropLast(1)
    }
}

@Composable
internal fun rememberPinEntryState(onVerified: () -> Unit): PinEntryState {
    val context = LocalContext.current
    val currentOnVerified by rememberUpdatedState(onVerified)
    val state = remember { PinEntryState() }

    LaunchedEffect(state.isLockedOut) {
        while (state.isLockedOut) {
            delay(500)
            state.lockoutSecondsLeft = AuthenticationManager.getLockoutSecondsLeft()
        }
    }

    LaunchedEffect(state.pin) {
        if (state.pin.length < PIN_LENGTH) return@LaunchedEffect
        delay(100) // Lets the last dot fill first
        if (AuthenticationManager.verifyPin(state.pin)) {
            currentOnVerified()
        } else {
            state.lockoutSecondsLeft = AuthenticationManager.getLockoutSecondsLeft()
            if (!state.isLockedOut) {
                state.errorMessage =
                    context.getString(
                        R.string.incorrect_pin_attempts,
                        AuthenticationManager.getRemainingAttempts(),
                    )
            }
            state.isError = true
            delay(500)
            state.isError = false
            // Must stay last: a new value restarts this effect and cancels what follows.
            state.pin = ""
        }
    }

    return state
}
