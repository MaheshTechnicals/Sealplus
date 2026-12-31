package com.junkfood.seal.ui.page.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.rememberStoragePermissionRequester
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.PageBottomBar
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PasteButton
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.ui.component.slideAway
import com.junkfood.seal.ui.page.downloadv2.configure.ConfigurePagePlaylistVariant
import com.junkfood.seal.ui.page.downloadv2.configure.PresetDialog
import com.junkfood.seal.util.CONFIGURE
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.findURLsFromString
import com.junkfood.seal.util.forType
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Room for about 2000 links. The text is kept in the saved state, which has a size limit. */
private const val MAX_URL_TEXT_LENGTH = 100_000

/** Adds the [urls] that [text] does not contain yet, each on its own line. */
internal fun appendNewUrls(text: String, urls: List<String>): String {
    val newUrls = urls.distinct() - findURLsFromString(text).toSet()
    return (listOf(text.trimEnd()) + newUrls).filter { it.isNotEmpty() }.joinToString("\n")
}

/** Downloads many links at once. How, the user chooses in the same sheet as for a single one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchUrlImportPage(onNavigateBack: () -> Unit, downloader: DownloaderV2 = koinInject()) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val requestStoragePermission = rememberStoragePermissionRequester()

    var urlText by rememberSaveable { mutableStateOf("") }
    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    var isSheetShown by remember { mutableStateOf(false) }
    var editedPreset by remember { mutableStateOf<DownloadType?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val detectedUrls = remember(urlText) { findURLsFromString(urlText).distinct() }

    fun closeSheet() {
        scope.launch {
            sheetState.slideAway()
            isSheetShown = false
        }
    }

    fun download(chosen: DownloadUtil.DownloadPreferences) {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) {
            context.makeToast(PreferenceUtil.getNetworkErrorMessage())
            return
        }
        requestStoragePermission {
            downloader.enqueueUrls(detectedUrls, chosen)
            context.makeToast(R.string.task_added)
            onNavigateBack()
        }
    }

    SealPage(
        title = stringResource(R.string.batch_url_import),
        modifier = Modifier.imePadding(),
        onNavigateBack = onNavigateBack,
        bottomBar = {
            PageBottomBar {
                Text(
                    text = pluralStringResource(R.plurals.link_count, detectedUrls.size, detectedUrls.size),
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DownloadButton(
                    text = stringResource(R.string.download),
                    onClick = {
                        // The sheet needs the place of the keyboard.
                        focusManager.clearFocus()
                        if (CONFIGURE.getBoolean()) isSheetShown = true else download(preferences)
                    },
                    enabled = detectedUrls.isNotEmpty(),
                )
            }
        },
    ) {
        item(key = "links") {
            ToolTextField(
                value = urlText,
                onValueChange = { urlText = it.take(MAX_URL_TEXT_LENGTH) },
                placeholder = stringResource(R.string.batch_url_hint),
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
                label = stringResource(R.string.video_links),
                singleLine = false,
                minLines = 5,
                maxLines = 12,
                textStyle = MaterialTheme.typography.bodyMedium,
                // Not the keyboard for links: it has no key for a new line.
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            ) {
                Column {
                    PasteButton {
                        val urls = findURLsFromString(clipboardManager.getText()?.text.orEmpty())
                        if (urls.isEmpty()) {
                            context.makeToast(R.string.paste_fail_msg)
                        } else {
                            urlText = appendNewUrls(urlText, urls).take(MAX_URL_TEXT_LENGTH)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            context.makeToast(R.string.urls_pasted)
                        }
                    }
                    if (urlText.isNotEmpty()) ClearButton { urlText = "" }
                }
            }
        }

        if (detectedUrls.isNotEmpty()) {
            item(key = "found header") {
                SectionHeader(
                    text = stringResource(R.string.video_links),
                    modifier = Modifier.animateItem().padding(top = 20.dp),
                    count = detectedUrls.size,
                )
            }
            items(items = detectedUrls, key = { it }) { url ->
                Text(
                    text = url,
                    modifier =
                        Modifier.animateItem().padding(horizontal = PageMargin, vertical = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (isSheetShown) {
        SealModalBottomSheet(
            sheetState = sheetState,
            contentPadding = PaddingValues(),
            onDismissRequest = ::closeSheet,
        ) {
            ConfigurePagePlaylistVariant(
                initialDownloadType = remember { PreferenceUtil.getDownloadType() },
                preferences = preferences,
                onPreferencesUpdate = { preferences = it },
                onPresetEdit = { editedPreset = it },
                urls = detectedUrls,
                onDismissRequest = ::closeSheet,
                onDownload = { download(preferences.forType(it)) },
            )
        }
    }

    PresetDialog(
        type = editedPreset,
        preferences = preferences,
        onPreferencesUpdate = { preferences = it },
        onDismissRequest = { editedPreset = null },
    )
}
