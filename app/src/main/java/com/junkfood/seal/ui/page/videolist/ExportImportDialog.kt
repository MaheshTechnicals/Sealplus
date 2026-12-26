package com.junkfood.seal.ui.page.videolist

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.database.backup.BackupUtil.BackupDestination
import com.junkfood.seal.database.backup.BackupUtil.BackupType
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSubtitle
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SingleSelectChip
import com.junkfood.seal.ui.theme.SealTheme

@Composable
fun ExportDialog(
    modifier: Modifier = Modifier,
    itemCount: Int = 0,
    onDismissRequest: () -> Unit = {},
    onExport: (BackupType, BackupDestination) -> Unit,
) {
    var type by remember { mutableStateOf(BackupType.DownloadHistory) }
    var destination by remember { mutableStateOf(BackupDestination.File) }
    SealDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.export_download_history)) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogNote(
                    stringResource(R.string.export_download_history_msg)
                        .format(
                            pluralStringResource(R.plurals.item_count, itemCount).format(itemCount)
                        )
                )
                DialogSubtitle(text = stringResource(R.string.backup_type))
                Choice(
                    options =
                        listOf(
                            BackupType.DownloadHistory to R.string.full_backup,
                            BackupType.URLList to R.string.video_url,
                        ),
                    selected = type,
                    onSelect = { type = it },
                )
                DialogSubtitle(text = stringResource(R.string.export_to))
                PlaceChoice(selected = destination, onSelect = { destination = it })
            }
        },
        confirmButton = {
            ConfirmButton(stringResource(R.string.export_backup)) { onExport(type, destination) }
        },
        dismissButton = {
            DismissButton(stringResource(R.string.cancel), onClick = onDismissRequest)
        },
    )
}

@Composable
fun ImportDialog(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit = {},
    onImport: (BackupDestination) -> Unit,
) {
    var destination by remember { mutableStateOf(BackupDestination.File) }
    SealDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.import_download_history)) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogNote(stringResource(R.string.import_download_history_msg))
                // There is nothing to choose: a list of links cannot be imported.
                DialogSubtitle(text = stringResource(R.string.backup_type))
                Text(
                    text = stringResource(R.string.full_backup),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
                DialogSubtitle(text = stringResource(R.string.import_from))
                PlaceChoice(selected = destination, onSelect = { destination = it })
            }
        },
        confirmButton = {
            ConfirmButton(stringResource(R.string.import_backup)) { onImport(destination) }
        },
        dismissButton = {
            DismissButton(stringResource(R.string.cancel), onClick = onDismissRequest)
        },
    )
}

@Composable
private fun DialogNote(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 24.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PlaceChoice(selected: BackupDestination, onSelect: (BackupDestination) -> Unit) {
    Choice(
        options =
            listOf(
                BackupDestination.File to R.string.file,
                BackupDestination.Clipboard to R.string.clipboard,
            ),
        selected = selected,
        onSelect = onSelect,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choice(options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(
        modifier = Modifier.padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (option, textId) ->
            SingleSelectChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(stringResource(textId)) },
            )
        }
    }
}

@Preview(locale = "ja")
@Composable
private fun PreviewExport() {
    SealTheme { ExportDialog { _, _ -> } }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark")
@Composable
private fun PreviewImport() {
    SealTheme { ImportDialog {} }
}
