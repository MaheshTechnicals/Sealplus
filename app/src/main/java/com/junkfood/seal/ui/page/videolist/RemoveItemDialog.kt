package com.junkfood.seal.ui.page.videolist

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.component.CheckBoxItem
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.util.shortSizeText

/**
 * Asks before [items] leave the history.
 *
 * @param fileSize of all their files, 0 when there are none or when it is not known
 * @param onRemoveConfirm gets true when the files have to be deleted too
 */
@Composable
fun RemoveItemDialog(
    items: List<DownloadedVideoInfo>,
    fileSize: Long,
    onRemoveConfirm: (deleteFile: Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    // Off each time: a file must never be deleted because of an earlier choice.
    var deleteFile by remember { mutableStateOf(false) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        icon = Icons.Outlined.Delete,
        isDanger = true,
        title = { Text(stringResource(R.string.delete_info)) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text =
                        items.singleOrNull()?.let {
                            stringResource(R.string.delete_info_msg).format(it.videoTitle)
                        } ?: stringResource(R.string.delete_multiple_items_msg).format(items.size),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val sizeText =
                    if (fileSize > 0) " (${shortSizeText(context, fileSize)})" else ""
                CheckBoxItem(
                    // The box itself starts below the text.
                    modifier = Modifier.padding(horizontal = 10.dp),
                    text = stringResource(R.string.delete_file) + sizeText,
                    checked = deleteFile,
                    onValueChange = { deleteFile = it },
                )
            }
        },
        confirmButton = {
            DestructiveButton(stringResource(R.string.remove)) {
                onRemoveConfirm(deleteFile)
                onDismissRequest()
            }
        },
        dismissButton = { DismissButton(onClick = onDismissRequest) },
    )
}
