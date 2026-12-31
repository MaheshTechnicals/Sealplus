package com.junkfood.seal.ui.page.security

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.ToastKind
import com.junkfood.seal.ui.component.SealDrawing
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.AuthenticationManager
import com.junkfood.seal.util.makeToast

private const val PIN_LENGTH = 4
private val KeyGap = 10.dp

@Composable
fun LockScreen(
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    useBiometric: Boolean = AuthenticationManager.useBiometric(),
) {
    val pinState = rememberPinEntryState {
        AuthenticationManager.updateLastAuthTime()
        onUnlocked()
    }
    val context = LocalContext.current

    // Show biometric prompt on first composition if available
    var biometricShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (
            useBiometric && AuthenticationManager.isBiometricAvailable(context) && !biometricShown
        ) {
            if (context is FragmentActivity) {
                biometricShown = true
                AuthenticationManager.showBiometricPrompt(
                    activity = context,
                    title = context.getString(R.string.unlock_seal_plus),
                    subtitle = context.getString(R.string.biometric_prompt_subtitle),
                    description = context.getString(R.string.biometric_prompt_description),
                    allowDeviceCredential = false,
                    onSuccess = {
                        if (!context.isFinishing) {
                            biometricShown = false
                            AuthenticationManager.updateLastAuthTime()
                            onUnlocked()
                        }
                    },
                    onError = { biometricShown = false },
                    onFailed = { biometricShown = false },
                )
            }
        }
    }

    val onBiometric: (() -> Unit)? =
        if (
            useBiometric &&
                AuthenticationManager.isBiometricAvailable(context) &&
                context is FragmentActivity
        ) {
            {
                AuthenticationManager.showBiometricPrompt(
                    activity = context,
                    title = context.getString(R.string.unlock_seal_plus),
                    subtitle = context.getString(R.string.biometric_prompt_subtitle),
                    allowDeviceCredential = false,
                    onSuccess = {
                        AuthenticationManager.updateLastAuthTime()
                        onUnlocked()
                    },
                    onError = { error -> context.makeToast(error, ToastKind.Error) },
                    onFailed = { context.makeToast(R.string.authentication_failed) },
                )
            }
        } else null

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                // Other content can be below this screen, and it must not receive touches.
                .pointerInput(Unit) {}
                .safeDrawingPadding()
    ) {
        val scrollable =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        val pad: @Composable (Modifier, Dp) -> Unit = { padModifier, padHeight ->
            PinPad(
                onDigit = pinState::onDigit,
                onBackspace = pinState::onBackspace,
                isEnabled = pinState.isEnabled,
                keySize = keySizeFor(padHeight, max = 72.dp),
                modifier = padModifier,
                onBiometric = onBiometric,
            )
        }

        val height = maxHeight
        if (maxWidth >= 480.dp && maxWidth > height && height < 600.dp) {
            // Phone in landscape: header and pad do not fit below each other.
            Row(modifier = scrollable, verticalAlignment = Alignment.CenterVertically) {
                LockScreenHeader(
                    state = pinState,
                    hasDrawing = true,
                    modifier = Modifier.weight(1f),
                )
                pad(Modifier.weight(1f), height - 32.dp)
            }
        } else {
            // On a small phone, big keys are worth more than the drawing.
            val hasDrawing = height >= 560.dp
            Column(
                modifier = scrollable,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            ) {
                LockScreenHeader(state = pinState, hasDrawing = hasDrawing)
                // The rest is for the header and the space around it.
                pad(Modifier, height - if (hasDrawing) 290.dp else 200.dp)
            }
        }
    }
}

@Composable
private fun LockScreenHeader(
    state: PinEntryState,
    hasDrawing: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (hasDrawing) {
            SealDrawing(modifier = Modifier.padding(bottom = 16.dp), size = 72.dp)
        }
        Text(
            text = stringResource(R.string.seal_plus),
            style = MaterialTheme.typography.headlineSmall,
            // Nothing sets a default text colour here, and black is invisible on a dark theme.
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.enter_pin_to_unlock),
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        PinDots(
            filled = state.pin.length,
            isError = state.isError,
            modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
        )
        PinError(text = state.errorText())
    }
}

/** Why the last PIN was not accepted, or how long a lockout lasts. Empty if all is well. */
@Composable
internal fun PinEntryState.errorText(): String =
    if (isLockedOut)
        stringResource(R.string.too_many_attempts) +
            "\n" +
            stringResource(R.string.lockout_countdown, lockoutSecondsLeft)
    else errorMessage

/** Has the height of two lines also when it is empty, so that the keys never move. */
@Composable
private fun PinError(text: String) {
    Box(modifier = Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(visible = text.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * A PIN field inside of a dialog. If the dialog is wider than high, the keys are next to the text.
 *
 * @param error shown instead of [description] if it is not empty
 */
@Composable
internal fun PinDialogContent(
    description: String,
    error: String,
    filled: Int,
    isError: Boolean,
    isEnabled: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
) {
    val header: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = error.ifEmpty { description },
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (error.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
            )
            PinDots(filled = filled, isError = isError, modifier = Modifier.padding(top = 12.dp))
        }
    }
    val pad: @Composable (Dp) -> Unit = { padHeight ->
        PinPad(
            onDigit = onDigit,
            onBackspace = onBackspace,
            isEnabled = isEnabled,
            keySize = keySizeFor(padHeight, max = 64.dp),
            // The color of the lock screen is darker than a dialog: the keys would look like holes.
            keyColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val scrollable = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        val height = maxHeight
        if (maxWidth > height) {
            Row(
                modifier = scrollable,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                header(Modifier.weight(1f))
                pad(height)
            }
        } else {
            Column(
                modifier = scrollable,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                header(Modifier)
                pad(height - 88.dp)
            }
        }
    }
}

/** The size with which four rows of keys fit into [height]. */
private fun keySizeFor(height: Dp, max: Dp): Dp = ((height - KeyGap * 3) / 4).coerceIn(44.dp, max)

/** One dot for each digit. They shake when the PIN was wrong. */
@Composable
internal fun PinDots(filled: Int, isError: Boolean, modifier: Modifier = Modifier) {
    val shake by
        animateDpAsState(
            targetValue = if (isError) 8.dp else 0.dp,
            animationSpec =
                repeatable(
                    iterations = 3,
                    animation = tween(50),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "shake",
        )
    Row(
        modifier = modifier.graphicsLayer { translationX = shake.toPx() },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(PIN_LENGTH) { PinDot(isFilled = it < filled, isError = isError) }
    }
}

@Composable
private fun PinDot(isFilled: Boolean, isError: Boolean) {
    val fill by animateFloatAsState(if (isFilled) 1f else 0f, tween(120), label = "fill")
    val color =
        if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val borderColor = if (isFilled || isError) color else MaterialTheme.colorScheme.outline
    Box(
        modifier =
            Modifier.size(12.dp)
                .border(1.5.dp, borderColor, CircleShape)
                .graphicsLayer {
                    scaleX = fill
                    scaleY = fill
                }
                .background(color, CircleShape)
    )
}

/** @param onBiometric null if there is nothing but the PIN */
@Composable
internal fun PinPad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    isEnabled: Boolean,
    keySize: Dp,
    modifier: Modifier = Modifier,
    keyColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onBiometric: (() -> Unit)? = null,
) {
    val digitColor by
        animateColorAsState(
            if (isEnabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            label = "digits",
        )
    val digitKey: @Composable (String) -> Unit = { digit ->
        Surface(
            onClick = { onDigit(digit) },
            modifier = Modifier.size(keySize),
            enabled = isEnabled,
            shape = CircleShape,
            color = keyColor,
            contentColor = digitColor,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(text = digit, style = MaterialTheme.typography.titleLarge)
            }
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KeyGap),
    ) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap * 2)) {
                row.forEach { digitKey(it) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap * 2)) {
            if (onBiometric != null) {
                IconKey(
                    icon = Icons.Outlined.Fingerprint,
                    contentDescription = stringResource(R.string.use_biometric),
                    isEnabled = isEnabled,
                    size = keySize,
                    onClick = onBiometric,
                )
            } else {
                Spacer(modifier = Modifier.size(keySize))
            }
            digitKey("0")
            IconKey(
                icon = Icons.AutoMirrored.Outlined.Backspace,
                contentDescription = stringResource(R.string.backspace),
                isEnabled = isEnabled,
                size = keySize,
                onClick = onBackspace,
            )
        }
    }
}

@Composable
private fun IconKey(
    icon: ImageVector,
    contentDescription: String,
    isEnabled: Boolean,
    size: Dp,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(size), enabled = isEnabled) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "Small", widthDp = 320, heightDp = 480)
@Preview(name = "Landscape", widthDp = 720, heightDp = 340)
@Composable
private fun LockScreenPreview() {
    SealTheme { LockScreen(onUnlocked = {}, useBiometric = true) }
}
