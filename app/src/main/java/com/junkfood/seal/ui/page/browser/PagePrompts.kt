@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.junkfood.seal.ui.page.browser

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.util.makeToast

/** What any page can ask the user for, in the browser and on the page for signing in. */
internal interface PagePrompts {
    fun askToOpenApp(url: String)

    /** For the camera and the microphone. The page waits until [request] is granted or denied. */
    fun askForDevices(request: PermissionRequest)

    fun cancelDevices(request: PermissionRequest)

    /** The server of [site] wants a user name and a password before it shows anything. */
    fun askForPassword(site: String, handler: HttpAuthHandler)

    fun showFullscreen(view: View, callback: WebChromeClient.CustomViewCallback)

    fun hideFullscreen()

    fun pickFiles(params: WebChromeClient.FileChooserParams, result: ValueCallback<Array<Uri>>)
}

@Stable
internal class PagePromptState(activity: Activity?, private val isBusy: () -> Boolean) : PagePrompts {
    sealed interface Question {
        data class OpenApp(val url: String) : Question

        data class Devices(val request: PermissionRequest) : Question

        data class Password(val site: String, val handler: HttpAuthHandler) : Question
    }

    var question by mutableStateOf<Question?>(null)
    var isFullscreen by mutableStateOf(false)
        private set

    private val fullscreen = VideoFullscreenHost(activity) { isFullscreen = it }
    private var filesResult: ValueCallback<Array<Uri>>? = null
    var launchFilePicker: (Intent) -> Unit = {}

    override fun askToOpenApp(url: String) {
        if (question == null && !isBusy()) question = Question.OpenApp(url)
    }

    override fun askForDevices(request: PermissionRequest) {
        if (question == null && !isBusy()) question = Question.Devices(request) else request.deny()
    }

    override fun cancelDevices(request: PermissionRequest) {
        if ((question as? Question.Devices)?.request == request) question = null
    }

    override fun askForPassword(site: String, handler: HttpAuthHandler) {
        if (question == null && !isBusy()) question = Question.Password(site, handler)
        else handler.cancel()
    }

    override fun showFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) =
        fullscreen.show(view, callback)

    override fun hideFullscreen() = fullscreen.hide()

    override fun pickFiles(
        params: WebChromeClient.FileChooserParams,
        result: ValueCallback<Array<Uri>>,
    ) {
        onFilesPicked(null)
        filesResult = result
        val intent =
            params.createIntent().apply {
                if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE)
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        runCatching { launchFilePicker(intent) }.onFailure { onFilesPicked(null) }
    }

    /** The page can only ask again after it got an answer, also when nothing was picked. */
    fun onFilesPicked(files: List<Uri>?) {
        filesResult?.onReceiveValue(files?.toTypedArray()?.takeIf { it.isNotEmpty() })
        filesResult = null
    }

    /** Answers everything that is still open, before the pages are closed. */
    fun close() {
        when (val open = question) {
            is Question.Devices -> open.request.deny()
            is Question.Password -> open.handler.cancel()
            is Question.OpenApp,
            null -> {}
        }
        question = null
        onFilesPicked(null)
        hideFullscreen()
    }
}

/** [isBusy] tells that something else is open on top of the page. Questions are answered with no then. */
@Composable
internal fun rememberPagePrompts(isBusy: () -> Boolean): PagePromptState {
    val context = LocalContext.current
    val isBusyNow by rememberUpdatedState(isBusy)
    val prompts = remember { PagePromptState(context.findActivity()) { isBusyNow() } }
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data?.takeIf { result.resultCode == Activity.RESULT_OK }
            prompts.onFilesPicked(
                data?.clipData?.let { clip -> List(clip.itemCount) { clip.getItemAt(it).uri } }
                    ?: listOfNotNull(data?.data)
            )
        }
    prompts.launchFilePicker = filePicker::launch
    DisposableEffect(prompts) { onDispose { prompts.close() } }
    return prompts
}

/** What Android and WebView call the same two devices. */
private val devicePermissions =
    mapOf(
        PermissionRequest.RESOURCE_VIDEO_CAPTURE to Manifest.permission.CAMERA,
        PermissionRequest.RESOURCE_AUDIO_CAPTURE to Manifest.permission.RECORD_AUDIO,
    )

@Composable
internal fun PagePromptDialogs(prompts: PagePromptState) {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<PermissionRequest?>(null) }
    val askAndroid =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
            val request = waiting ?: return@rememberLauncherForActivityResult
            waiting = null
            val allowed =
                request.resources.filter { answers[devicePermissions[it]] == true }.toTypedArray()
            // The page may have been closed in the meantime.
            runCatching { if (allowed.isEmpty()) request.deny() else request.grant(allowed) }
        }
    when (val question = prompts.question) {
        null -> {}
        is PagePromptState.Question.OpenApp ->
            QuestionDialog(
                title = stringResource(R.string.browser_open_app_title),
                text = question.url,
                confirmText = stringResource(R.string.browser_popup_open),
                dismissText = stringResource(R.string.cancel),
                onConfirm = {
                    prompts.question = null
                    context.openInApp(question.url)
                },
                onDismiss = { prompts.question = null },
            )
        is PagePromptState.Question.Devices -> {
            val permissions = question.request.resources.mapNotNull { devicePermissions[it] }
            QuestionDialog(
                title =
                    stringResource(
                        when {
                            permissions.size > 1 -> R.string.browser_ask_camera_and_microphone
                            Manifest.permission.CAMERA in permissions -> R.string.browser_ask_camera
                            else -> R.string.browser_ask_microphone
                        }
                    ),
                text = question.request.origin.host.orEmpty(),
                confirmText = stringResource(R.string.browser_allow),
                dismissText = stringResource(R.string.browser_popup_block),
                onConfirm = {
                    prompts.question = null
                    waiting = question.request
                    askAndroid.launch(permissions.toTypedArray())
                },
                onDismiss = {
                    prompts.question = null
                    question.request.deny()
                },
            )
        }
        is PagePromptState.Question.Password ->
            PasswordDialog(
                site = question.site,
                onConfirm = { name, password ->
                    prompts.question = null
                    question.handler.proceed(name, password)
                },
                onDismiss = {
                    prompts.question = null
                    question.handler.cancel()
                },
            )
    }
}

@Composable
private fun PasswordDialog(site: String, onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    SealDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.browser_sign_in)) { onConfirm(name, password) }
        },
        dismissButton = { DismissButton(text = stringResource(R.string.cancel), onClick = onDismiss) },
        title = { Text(text = stringResource(R.string.browser_sign_in)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = site)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.user_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = MaterialTheme.shapes.medium,
                )
            }
        },
    )
}

@Composable
internal fun QuestionDialog(
    title: String,
    text: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    SealDialog(
        onDismissRequest = onDismiss,
        confirmButton = { ConfirmButton(text = confirmText, onClick = onConfirm) },
        dismissButton = { DismissButton(text = dismissText, onClick = onDismiss) },
        title = { Text(text = title) },
        text = { Text(text = text, maxLines = 3, overflow = TextOverflow.Ellipsis) },
    )
}

/** The page of [tab], or a message when it has crashed. */
@Composable
internal fun TabContent(tab: BrowserTab, onReload: () -> Unit) {
    if (tab.hasCrashed) {
        CrashedPage(onReload = onReload)
        return
    }
    val shown = tab.webView
    AndroidView(
        factory = { FrameLayout(it) },
        modifier = Modifier.fillMaxSize(),
        update = { it.showOnly(shown) },
        onRelease = { it.removeAllViews() },
    )
}

private fun FrameLayout.showOnly(view: WebView?) {
    if (view != null && view.parent === this) return
    removeAllViews()
    if (view == null) return
    (view.parent as? ViewGroup)?.removeView(view)
    addView(view)
}

/** Opens a link that only another app understands. The page cannot choose a hidden part of an app. */
private fun Context.openInApp(url: String) {
    runCatching {
            val intent =
                Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            startActivity(intent)
        }
        .onFailure { makeToast(R.string.browser_no_app) }
}

/**
 * Shows a page's own fullscreen video (HTML5 fullscreen) inside the browser window.
 *
 * The status bar and navigation bar are NOT hidden: the video sits between them, so the clock and
 * battery stay visible while a video plays. Their icons switch to light while the black video
 * background is behind them, and are restored when fullscreen ends.
 */
private class VideoFullscreenHost(
    private val activity: Activity?,
    private val onFullscreenChanged: (Boolean) -> Unit,
) {
    private var customView: View? = null
    private var callback: WebChromeClient.CustomViewCallback? = null
    private var previousLightStatusBars: Boolean? = null

    fun show(view: View, cb: WebChromeClient.CustomViewCallback) {
        val window = activity?.window
        val decor = window?.decorView as? FrameLayout
        if (window == null || decor == null) {
            cb.onCustomViewHidden()
            return
        }
        // Only one fullscreen video at a time.
        hide()
        customView = view
        callback = cb
        view.setBackgroundColor(android.graphics.Color.BLACK)
        // Keep the video below the status bar and above the navigation bar, and out of the notch.
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars =
                insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        decor.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val controller = WindowInsetsControllerCompat(window, decor)
        previousLightStatusBars = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        ViewCompat.requestApplyInsets(view)
        onFullscreenChanged(true)
    }

    fun hide() {
        val view = customView ?: return
        val window = activity?.window
        (window?.decorView as? FrameLayout)?.removeView(view)
        ViewCompat.setOnApplyWindowInsetsListener(view, null)
        if (window != null) {
            previousLightStatusBars?.let { WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = it }
        }
        previousLightStatusBars = null
        customView = null
        val done = callback
        callback = null
        onFullscreenChanged(false)
        done?.onCustomViewHidden()
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
