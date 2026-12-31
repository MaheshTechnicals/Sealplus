package com.junkfood.seal.ui.page.hidden

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.MediaListItem
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** The files that the user has hidden. The caller asks for the PIN before it opens this page. */
@Composable
fun HiddenContentPage(
    viewModel: HiddenContentViewModel = koinViewModel(),
    onNavigateBack: () -> Unit,
) {
    // Null until it is read, so that a full list does not start as "nothing here".
    val hiddenList by viewModel.hiddenVideoListFlow.collectAsStateWithLifecycle(initialValue = null)
    val fileSizeMap by viewModel.fileSizeMapFlow.collectAsStateWithLifecycle(emptyMap())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var itemToDelete by remember { mutableStateOf<DownloadedVideoInfo?>(null) }

    SealPage(title = stringResource(R.string.hidden_content), onNavigateBack = onNavigateBack) {
        val files = hiddenList ?: return@SealPage
        if (files.isEmpty()) {
            item(key = "empty") {
                Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(text = stringResource(R.string.no_hidden_content))
                }
            }
        }
        items(items = files, key = { it.id }) { info ->
            MediaListItem(
                title = info.videoTitle,
                author = info.videoAuthor,
                thumbnailUrl = info.thumbnailUrl,
                videoPath = info.videoPath,
                videoFileSize = fileSizeMap[info.id],
                modifier = Modifier.animateItem(),
                onClick = {
                    FileUtil.openFile(path = info.videoPath) {
                        context.makeToast(R.string.file_unavailable)
                    }
                },
                actions = {
                    MoreMenu { close ->
                        SealMenuItem(stringResource(R.string.unhide), Icons.Outlined.Visibility) {
                            close()
                            viewModel.unhideItem(info)
                        }
                        SealMenuItem(
                            stringResource(R.string.delete),
                            Icons.Outlined.Delete,
                            isDestructive = true,
                        ) {
                            close()
                            itemToDelete = info
                        }
                    }
                },
            )
        }
    }

    itemToDelete?.let { info ->
        SealDialog(
            onDismissRequest = { itemToDelete = null },
            icon = Icons.Outlined.Delete,
            isDanger = true,
            title = { Text(stringResource(R.string.delete_info)) },
            text = { Text(stringResource(R.string.delete_hidden_msg).format(info.videoTitle)) },
            confirmButton = {
                DestructiveButton(stringResource(R.string.delete)) {
                    scope.launch(Dispatchers.IO) {
                        DatabaseUtil.deleteInfoList(listOf(info), deleteFile = true)
                    }
                    itemToDelete = null
                }
            },
            dismissButton = { DismissButton { itemToDelete = null } },
        )
    }
}
