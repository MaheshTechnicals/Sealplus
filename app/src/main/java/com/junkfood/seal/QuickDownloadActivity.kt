package com.junkfood.seal

import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.SettingsProvider
import com.junkfood.seal.ui.common.StoragePermissionEffect
import com.junkfood.seal.ui.common.ThemedToastHost
import com.junkfood.seal.ui.common.needsStoragePermission
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.page.downloadv2.configure.SubtitlePage
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.CONFIGURE
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.matchUrlFromSharedText
import com.junkfood.seal.util.setLanguage
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.getViewModel

private const val TAG = "QuickDownloadActivity"

/** AppCompatActivity applies the app's own language below Android 13. */
class QuickDownloadActivity : AppCompatActivity() {
    private var sharedUrlCached: String = ""

    private fun Intent.getSharedURL(): String? {
        val intent = this

        return when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString
            }

            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { matchUrlFromSharedText(it) }
            }

            else -> {
                null
            }
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getSharedURL()?.let { sharedUrlCached = it }

        if (sharedUrlCached.isEmpty()) {
            finish()
            return
        }

        // The download service is started by the downloader when a task actually runs. Starting
        // it here kept the "Seal is Downloading" notification alive after the panel was closed.

        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT < 33) {
            lifecycleScope.launch(Dispatchers.IO) {
                setLanguage(PreferenceUtil.getLocaleFromPreference())
            }
        }

        val viewModel: DownloadDialogViewModel = getViewModel()

        // Without the permission the window stays open to ask for it (Android 10 and older).
        if (!CONFIGURE.getBoolean() && !needsStoragePermission()) {
            // "Configure before download" is off: enqueue with saved preferences and close.
            viewModel.startDownload(listOf(sharedUrlCached))
            finish()
            return
        }

        // A recreated window still shows what the user was choosing, unless the process was killed.
        val isNew =
            viewModel.sheetValueFlow.value == DownloadDialogViewModel.SheetValue.Hidden &&
                viewModel.selectionStateFlow.value == SelectionState.Idle
        if (isNew) {
            viewModel.postAction(Action.ShowSheet(listOf(sharedUrlCached)))
        }

        setContent {
            SettingsProvider(calculateWindowSizeClass(this).widthSizeClass) {
                SealTheme(
                    darkTheme = LocalDarkTheme.current.isDarkTheme(),
                    isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                ) {
                    StoragePermissionEffect()

                    var preferences by remember {
                        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
                    }

                    val sheetValue = viewModel.sheetValueFlow.collectAsStateWithLifecycle().value

                    val state = viewModel.sheetStateFlow.collectAsStateWithLifecycle().value

                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

                    val selectionState =
                        viewModel.selectionStateFlow.collectAsStateWithLifecycle().value

                    var showDialog by remember { mutableStateOf(false) }

                    val isFullPage = selectionState != SelectionState.Idle
                    val pageColor = MaterialTheme.colorScheme.background.toArgb()
                    LaunchedEffect(isFullPage) { hideAppBehind(isFullPage, pageColor) }

                    LaunchedEffect(sheetValue, selectionState) {
                        if (sheetValue == DownloadDialogViewModel.SheetValue.Expanded) {
                            showDialog = true
                        } else if (sheetValue == DownloadDialogViewModel.SheetValue.Hidden) {
                            launch { sheetState.hide() }
                                .invokeOnCompletion { cause ->
                                    // Cancelled when a new link opens the sheet again.
                                    if (cause != null) return@invokeOnCompletion
                                    showDialog = false
                                    if (selectionState == SelectionState.Idle) {
                                        this@QuickDownloadActivity.finish()
                                    }
                                }
                        }
                    }

                    if (showDialog) {
                        DownloadDialog(
                            state = state,
                            sheetState = sheetState,
                            config = Config(),
                            preferences = preferences,
                            onPreferencesUpdate = { preferences = it },
                            onActionPost = { viewModel.postAction(it) },
                        )
                    }

                    when (selectionState) {
                        is SelectionState.FormatSelection ->
                            FormatPage(
                                state = selectionState,
                                onDismissRequest = {
                                    viewModel.postAction(Action.Reset)
                                    this.finish()
                                },
                            )

                        is SelectionState.SubtitleSelection ->
                            SubtitlePage(
                                state = selectionState,
                                onDismissRequest = {
                                    viewModel.postAction(Action.Reset)
                                    this.finish()
                                },
                            )

                        SelectionState.Idle -> {}
                        is SelectionState.PlaylistSelection -> {
                            PlaylistSelectionPage(
                                state = selectionState,
                                onDismissRequest = {
                                    viewModel.postAction(Action.Reset)
                                    this.finish()
                                },
                            )
                        }
                    }

                    // Themed toast overlay for QuickDownloadActivity
                    ThemedToastHost()
                }
            }
        }
    }

    /**
     * This window is transparent, so that the sheet opens above the app that shared the link. That
     * app then goes on drawing, for example a video. Under a full page nobody sees it, and it made
     * the page slow and let it flicker.
     */
    private fun hideAppBehind(isFullPage: Boolean, pageColor: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || isFinishing) return
        window.setBackgroundDrawable((if (isFullPage) pageColor else Color.TRANSPARENT).toDrawable())
        window.setFormat(if (isFullPage) PixelFormat.OPAQUE else PixelFormat.TRANSLUCENT)
        setTranslucent(!isFullPage)
    }

    /** Another link was shared while this window was open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val url = intent.getSharedURL()?.takeIf { it.isNotEmpty() } ?: return
        sharedUrlCached = url
        val viewModel: DownloadDialogViewModel = getViewModel()
        viewModel.postAction(Action.Reset)
        viewModel.startDownload(listOf(url))
        if (!CONFIGURE.getBoolean()) finish()
    }
}
