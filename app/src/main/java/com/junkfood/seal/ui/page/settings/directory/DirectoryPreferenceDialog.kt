package com.junkfood.seal.ui.page.settings.directory

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSubtitle
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.page.settings.DialogDescription
import com.junkfood.seal.ui.page.settings.general.DialogCheckBoxItem

@Composable
fun DirectoryPreferenceDialog(
    onDismissRequest: () -> Unit = {},
    isWebsiteSelected: Boolean,
    isPlaylistTitleSelected: Boolean,
    onConfirm: (isWebsiteSelected: Boolean, isPlaylistTitleSelected: Boolean) -> Unit = { _, _ -> },
) {
    var website by remember { mutableStateOf(isWebsiteSelected) }
    var playlistTitle by remember { mutableStateOf(isPlaylistTitleSelected) }

    SealDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            ConfirmButton {
                onConfirm(website, playlistTitle)
                onDismissRequest()
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        title = { Text(text = stringResource(id = R.string.subdirectory)) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogDescription(text = stringResource(id = R.string.subdirectory_desc))
                DialogCheckBoxItem(
                    text = stringResource(id = R.string.website),
                    checked = website,
                ) {
                    website = it
                }
                DialogCheckBoxItem(
                    text = stringResource(id = R.string.playlist_title),
                    checked = playlistTitle,
                ) {
                    playlistTitle = it
                }

                DialogSubtitle(text = stringResource(R.string.subdirectory_hint))
                Text(
                    text =
                        buildString {
                            append(".../")
                            if (website) append("website/")
                            if (playlistTitle) append("playlist_title/")
                            append("file_name")
                        },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    style =
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                )
            }
        },
    )
}

@Preview
@Composable
private fun DirectoryPreferenceDialogPreview() {
    DirectoryPreferenceDialog(
        onDismissRequest = {},
        isWebsiteSelected = false,
        isPlaylistTitleSelected = false,
    )
}
