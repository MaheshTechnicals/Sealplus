package com.junkfood.seal.ui.page

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.DialogButtonHeight
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.releaseNotes
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Downloads [release] and calls [onDownloaded] each time the APK is ready to be installed. */
@Composable
fun UpdateDialog(
    onDismissRequest: () -> Unit,
    release: UpdateUtil.Release,
    onDownloaded: () -> Unit = { UpdateUtil.installLatestApk() },
) {
    var currentDownloadStatus by remember {
        mutableStateOf(UpdateUtil.DownloadStatus.NotYet as UpdateUtil.DownloadStatus)
    }
    val context = LocalContext.current

    // Closing the dialog cancels the download.
    val scope = rememberCoroutineScope()
    UpdateDialogImpl(
        onDismissRequest = onDismissRequest,
        title = release.name.toString(),
        onConfirmUpdate = {
            // Set here and not only by the download, so a second tap never starts another one.
            currentDownloadStatus = UpdateUtil.DownloadStatus.Progress(0)
            scope.launch {
                runCatching {
                        UpdateUtil.downloadApk(release = release).collect { downloadStatus ->
                            currentDownloadStatus = downloadStatus
                            if (downloadStatus is UpdateUtil.DownloadStatus.Finished) {
                                onDownloaded()
                            }
                        }
                    }
                    .onFailure {
                        // The user closed the dialog.
                        if (it is CancellationException) throw it
                        it.printStackTrace()
                        currentDownloadStatus = UpdateUtil.DownloadStatus.NotYet
                        context.makeToast(R.string.app_update_failed)
                    }
            }
        },
        releaseNote = release.body.toString(),
        downloadStatus = currentDownloadStatus,
    )
}

@Composable
fun UpdateDialogImpl(
    onDismissRequest: () -> Unit,
    title: String,
    onConfirmUpdate: () -> Unit,
    releaseNote: String,
    downloadStatus: UpdateUtil.DownloadStatus,
) {
    SealDialog(
        // Only the button closes it: a tap next to the dialog would cancel the download.
        onDismissRequest = {},
        icon = Icons.Outlined.SystemUpdate,
        title = { Text(title) },
        text = {
            val strong = MaterialTheme.colorScheme.onSurface
            Text(
                text = remember(releaseNote, strong) { releaseNotes(releaseNote, strong) },
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                textAlign = TextAlign.Start,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (downloadStatus !is UpdateUtil.DownloadStatus.Progress) onConfirmUpdate()
                },
                modifier = Modifier.heightIn(min = DialogButtonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (downloadStatus is UpdateUtil.DownloadStatus.Progress) {
                        // Keeps moving while GitHub has not sent anything yet.
                        LoadingSpinner(
                            modifier = Modifier.padding(end = 8.dp),
                            size = 16.dp,
                            color = LocalContentColor.current,
                        )
                        Text("${downloadStatus.percent} %")
                    } else {
                        Text(stringResource(R.string.update))
                    }
                }
            }
        },
        dismissButton = { DismissButton(onClick = onDismissRequest) },
    )
}

@Preview
@Composable
private fun Preview() {
    var b by remember { mutableStateOf(false) }
    val flow: MutableStateFlow<UpdateUtil.DownloadStatus> = remember {
        MutableStateFlow(UpdateUtil.DownloadStatus.NotYet)
    }

    LaunchedEffect(b) {
        if (b) {
            repeat(100) { i ->
                flow.update { UpdateUtil.DownloadStatus.Progress(percent = i) }
                delay(50)
            }
        } else {
            flow.update { UpdateUtil.DownloadStatus.NotYet }
        }
    }

    val status by flow.collectAsStateWithLifecycle()

    UpdateDialogImpl(
        onDismissRequest = { b = false },
        title = "v1.12.0",
        onConfirmUpdate = { b = true },
        releaseNote = "ReleaseNoteHTML",
        downloadStatus = status,
    )
}
