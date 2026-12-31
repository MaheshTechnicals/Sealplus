package com.junkfood.seal.ui.common

import android.app.Activity
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.SealColors
import com.junkfood.seal.ui.theme.SealDarkColors
import com.junkfood.seal.ui.theme.SealLightColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest

/** Decides about the icon in front of the message. */
enum class ToastKind {
    Info,
    Success,
    Error,
}

/**
 * The short messages of the app.
 *
 * While the app is on the screen, [ThemedToastHost] shows them in the look of the app. Without it,
 * for example for a button in a notification, only Android itself may show one.
 */
object ThemedToastManager {

    internal data class Message(val text: String, val kind: ToastKind)

    private val handler = Handler(Looper.getMainLooper())
    private val mMessages = MutableSharedFlow<Message>(extraBufferCapacity = 5)
    internal val messages = mMessages.asSharedFlow()

    fun showToast(text: String, kind: ToastKind = ToastKind.Info) {
        val message = Message(text, kind)
        if (emit(message)) return
        // An activity that comes back from choosing a file gives the result before it is resumed.
        handler.postDelayed({ if (!emit(message)) showNativeToast(text) }, RETURN_TIMEOUT)
    }

    /** Each [ThemedToastHost] listens only while its activity is resumed. */
    private fun emit(message: Message): Boolean =
        mMessages.subscriptionCount.value > 0 && mMessages.tryEmit(message)

    internal fun showNativeToast(text: String) {
        handler.post { Toast.makeText(App.context, text, Toast.LENGTH_SHORT).show() }
    }
}

internal fun toastKindOf(@StringRes stringId: Int): ToastKind =
    when (stringId) {
        R.string.app_lock_reset_success,
        R.string.app_up_to_date,
        R.string.bep20_address_copied,
        R.string.browser_data_cleared,
        R.string.browser_download_started,
        R.string.browser_file_saved,
        R.string.comments_copied,
        R.string.copied,
        R.string.description_copied,
        R.string.docs_saved,
        R.string.error_copied,
        R.string.exported_successfully,
        R.string.link_copied,
        R.string.paste_msg,
        R.string.pin_changed_successfully,
        R.string.security_disabled,
        R.string.security_enabled,
        R.string.tags_copied,
        R.string.task_added,
        R.string.thumbnail_downloaded,
        R.string.timeout_updated,
        R.string.title_copied,
        R.string.urls_pasted -> ToastKind.Success
        R.string.app_update_failed,
        R.string.authentication_failed,
        R.string.browser_blob_not_supported,
        R.string.browser_download_failed,
        R.string.browser_no_app,
        R.string.browser_not_secure,
        R.string.comments_too_long_to_copy,
        R.string.directory_not_supported,
        R.string.export_failed,
        R.string.file_not_changeable,
        R.string.file_unavailable,
        R.string.invalid_index_range,
        R.string.mobile_only_restriction_message,
        R.string.network_unavailable,
        R.string.no_upi_app,
        R.string.open_link_failed,
        R.string.paste_fail_msg,
        R.string.permission_denied,
        R.string.permission_issue_desc,
        R.string.share_fail_msg,
        R.string.thumbnail_download_failed,
        R.string.trust_wallet_failed,
        R.string.upi_app_failed,
        R.string.url_empty,
        R.string.wifi_only_restriction_message,
        R.string.yt_dlp_update_fail -> ToastKind.Error
        else -> ToastKind.Info
    }

private const val TAG = "ThemedToast"
private const val RETURN_TIMEOUT = 400L

/** Whoever leaves the app sooner than this has not read the message. */
private const val TIME_TO_NOTICE = 1000L

/** Longer texts stay longer. */
internal fun toastDuration(text: String): Long = (1400L + 45L * text.length).coerceIn(2200L, 5000L)

/**
 * Shows the messages of [ThemedToastManager] while its activity is resumed. Has to be in the theme.
 *
 * Each message has a window of its own. So it is above dialogs and sheets, which are windows too,
 * and it is not drawn again with the page.
 */
@Composable
fun ThemedToastHost() {
    val view = LocalView.current
    val activity = LocalActivity.current ?: return
    val composition = rememberCompositionContext()
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessibility by rememberUpdatedState(LocalAccessibilityManager.current)

    LaunchedEffect(view, activity, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // A new message takes the place of the last one at once.
            ThemedToastManager.messages.collectLatest { message ->
                val window = ToastWindow(activity, view, composition, message)
                if (!window.show()) {
                    ThemedToastManager.showNativeToast(message.text)
                    return@collectLatest
                }
                val start = SystemClock.uptimeMillis()
                val duration = toastDuration(message.text)
                try {
                    delay(
                        accessibility?.calculateRecommendedTimeoutMillis(
                            originalTimeoutMillis = duration,
                            containsIcons = true,
                            containsText = true,
                        ) ?: duration
                    )
                } finally {
                    window.hide()
                    val isLeaving =
                        !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                    if (isLeaving && SystemClock.uptimeMillis() - start < TIME_TO_NOTICE) {
                        ThemedToastManager.showNativeToast(message.text)
                    }
                }
            }
        }
    }
}

private class ToastWindow(
    private val activity: Activity,
    page: View,
    composition: CompositionContext,
    message: ThemedToastManager.Message,
) {
    private val content =
        ComposeView(activity).apply {
            setViewTreeLifecycleOwner(page.findViewTreeLifecycleOwner())
            setViewTreeViewModelStoreOwner(page.findViewTreeViewModelStoreOwner())
            setViewTreeSavedStateRegistryOwner(page.findViewTreeSavedStateRegistryOwner())
            setParentCompositionContext(composition)
            // Screen readers read the name of a pane when it appears.
            ViewCompat.setAccessibilityPaneTitle(this, message.text)
            setContent { ToastCard(message.text, message.kind) }
        }

    fun show(): Boolean {
        if (activity.isFinishing || activity.isDestroyed) return false
        val params =
            WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION,
                    // The keyboard stays open, and touches go to what is below.
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT,
                )
                .apply {
                    // At the top, where no keyboard, sheet or button is.
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    windowAnimations = R.style.Motion_SealPlus_Toast
                    title = TAG
                }
        return runCatching { activity.windowManager.addView(content, params) }
            .onFailure { Log.w(TAG, "No window for a message", it) }
            .isSuccess
    }

    fun hide() {
        // Android has removed it already when the activity is gone.
        if (content.isAttachedToWindow) runCatching { activity.windowManager.removeView(content) }
    }
}

/** Ink on a dark page and paper on a light one would not be seen, so it is the other way round. */
@Composable
private fun ToastCard(text: String, kind: ToastKind) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.inverseSurface.luminance() < 0.5f
    Surface(
        // The space around it is for the shadow.
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        shape = RoundedCornerShape(24.dp),
        color = colors.inverseSurface,
        contentColor = colors.inverseOnSurface,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier =
                Modifier.widthIn(max = 420.dp)
                    .heightIn(min = 48.dp)
                    .padding(start = 14.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector =
                    when (kind) {
                        ToastKind.Info -> Icons.Outlined.Info
                        ToastKind.Success -> Icons.Outlined.CheckCircle
                        ToastKind.Error -> Icons.Outlined.ErrorOutline
                    },
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = iconColor(kind, isDark, colors.inverseOnSurface),
            )
            Text(
                text = text,
                modifier = Modifier.padding(start = 10.dp).weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun iconColor(kind: ToastKind, isDark: Boolean, textColor: Color): Color =
    when (kind) {
        ToastKind.Info -> textColor
        ToastKind.Success -> SealColors.brand(isDark).success
        ToastKind.Error -> if (isDark) SealDarkColors.error else SealLightColors.error
    }
