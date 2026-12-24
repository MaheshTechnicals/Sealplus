package com.junkfood.seal.ui.common

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.junkfood.seal.App
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Centralized themed toast manager for Seal Plus.
 *
 * When a [ThemedToastHost] is on the screen, toasts are rendered with the custom
 * themed UI. When there is none (e.g. from a background service or BroadcastReceiver),
 * or a dialog or sheet covers it, falls back to a standard Android Toast so the
 * message is never silently lost.
 */
object ThemedToastManager {

    private val _toastFlow = MutableSharedFlow<String>(extraBufferCapacity = 5)
    val toastFlow = _toastFlow.asSharedFlow()

    fun showToast(message: String) {
        // Each ThemedToastHost collects the flow only while its activity is resumed.
        if (_toastFlow.subscriptionCount.value > 0) {
            _toastFlow.tryEmit(message)
        } else {
            showNativeToast(message)
        }
    }

    internal fun showNativeToast(message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(App.context, message, Toast.LENGTH_SHORT).show()
        }
    }

    fun showToast(context: Context, @StringRes stringId: Int) {
        showToast(context.getString(stringId))
    }
}

private const val TOAST_DISPLAY_DURATION = 2500L
private const val TOAST_ANIMATION_DURATION = 300

/** Longer than a menu needs to close, so messages from menu items still use the themed toast. */
private const val WINDOW_FOCUS_TIMEOUT = 300L

/**
 * Composable host that displays themed custom toasts.
 * Place this at the root of your composition tree (inside your theme).
 */
@Composable
fun ThemedToastHost(modifier: Modifier = Modifier) {
    var currentMessage by remember { mutableStateOf<String?>(null) }
    var isVisible by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val windowInfo = LocalWindowInfo.current

    LaunchedEffect(lifecycleOwner, windowInfo) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // Leaving the screen stops the block below at any point, also while a toast is shown.
            isVisible = false
            ThemedToastManager.toastFlow.collect { message ->
                // Dialogs and sheets are windows above this one. While one is open it has the
                // focus and hides everything drawn here.
                val hasFocus =
                    withTimeoutOrNull(WINDOW_FOCUS_TIMEOUT) {
                        snapshotFlow { windowInfo.isWindowFocused }.first { it }
                    } ?: false
                if (!hasFocus) {
                    ThemedToastManager.showNativeToast(message)
                    return@collect
                }
                currentMessage = message
                isVisible = true
                delay(TOAST_DISPLAY_DURATION)
                isVisible = false
                delay(TOAST_ANIMATION_DURATION.toLong())
                currentMessage = null
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter = slideInVertically(
                animationSpec = tween(TOAST_ANIMATION_DURATION, easing = EaseOutCubic)
            ) { it } + fadeIn(animationSpec = tween(TOAST_ANIMATION_DURATION)),
            exit = slideOutVertically(
                animationSpec = tween(TOAST_ANIMATION_DURATION, easing = EaseInCubic)
            ) { it } + fadeOut(animationSpec = tween(TOAST_ANIMATION_DURATION))
        ) {
            currentMessage?.let { message ->
                ThemedToastContent(message = message)
            }
        }
    }
}

@Composable
private fun ThemedToastContent(message: String) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurface = MaterialTheme.colorScheme.onSurface

    val gradientBrush = Brush.horizontalGradient(
        colors = listOf(primary, secondary, tertiary)
    )

    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .padding(horizontal = 24.dp, vertical = 32.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = primary.copy(alpha = 0.3f),
                spotColor = primary.copy(alpha = 0.3f)
            )
            // Gradient border layer
            .clip(shape)
            .background(gradientBrush)
            .padding(1.5.dp)
            // Inner background
            .clip(RoundedCornerShape(19.dp))
            .background(surfaceContainer)
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium
            ),
            color = onSurface
        )
    }
}
