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
import androidx.lifecycle.lifecycleScope
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.LocalNetworkPrompt
import com.junkfood.seal.ui.common.SettingsProvider
import com.junkfood.seal.ui.common.StoragePermissionEffect
import com.junkfood.seal.ui.common.ThemedToastHost
import com.junkfood.seal.ui.common.needsStoragePermission
import com.junkfood.seal.ui.component.slideAway
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.page.downloadv2.configure.SongPage
import com.junkfood.seal.ui.page.downloadv2.configure.SubtitlePage
import com.junkfood.seal.ui.page.share.ShareLinkDialog
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.util.CONFIGURE
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.matchUrlFromSharedText
import com.junkfood.seal.util.setLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.getViewModel

private const val TAG = "QuickDownloadActivity"

/** AppCompatActivity applies the app's own language below Android 13. */
class QuickDownloadActivity : AppCompatActivity() {
    private var sharedUrlCached: String = ""

    /** The link that the user is asked about, until the answer. Null while the sheet is used. */
    private var askedUrl by mutableStateOf<String?>(null)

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

        // A recreated window still shows what the user was choosing, unless the process was killed.
        val isNew =
            viewModel.sheetValueFlow.value == DownloadDialogViewModel.SheetValue.Hidden &&
                viewModel.selectionStateFlow.value == SelectionState.Idle
        if (isNew) show(sharedUrlCached, viewModel)

        setContent {
            SettingsProvider(calculateWindowSizeClass(this).widthSizeClass) {
                SealTheme(
                    darkTheme = LocalDarkTheme.current.isDarkTheme(),
                    isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                ) {
                    StoragePermissionEffect()
                    LocalNetworkPrompt()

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
                            // Ends here when a new link opens the sheet again.
                            sheetState.slideAway()
                            showDialog = false
                            if (selectionState == SelectionState.Idle && askedUrl == null) {
                                this@QuickDownloadActivity.finish()
                            }
                        }
                    }

                    askedUrl?.let { url ->
                        ShareLinkDialog(
                            url = url,
                            onQuickDownload = {
                                viewModel.startDownload(listOf(url))
                                finish()
                            },
                            onOpenInBrowser = { openInBrowser(url, viewModel) },
                            onDismissRequest = ::finish,
                        )
                    }

                    if (showDialog) {
                        DownloadDialog(
                            state = state,
                            sheetState = sheetState,
                            config = Config(),
                            preferences = preferences,
                            onPreferencesUpdate = { preferences = it },
                            onOpenInBrowser = { openInBrowser(it, viewModel) },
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

                        is SelectionState.SongSelection ->
                            SongPage(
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
        show(url, viewModel)
    }

    /**
     * The sheet, or for people who have turned it off, a question: a download would start without
     * another word, and the browser could not be chosen at all.
     */
    private fun show(url: String, viewModel: DownloadDialogViewModel) {
        // Without the permission the window stays open to ask for it (Android 10 and older).
        if (CONFIGURE.getBoolean() || needsStoragePermission()) {
            viewModel.postAction(Action.ShowSheet(listOf(url)))
            askedUrl = null
        } else {
            // Set first: when the sheet of the last link closes, it would close this window as well.
            askedUrl = url
            viewModel.postAction(Action.HideSheet)
        }
    }

    /** The browser is a page of the app, behind the app lock if there is one. */
    private fun openInBrowser(url: String, viewModel: DownloadDialogViewModel) {
        // It may be reading the video already.
        viewModel.postAction(Action.HideSheet)
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_IN_BROWSER)
                .putExtra(Intent.EXTRA_TEXT, url)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }
}
