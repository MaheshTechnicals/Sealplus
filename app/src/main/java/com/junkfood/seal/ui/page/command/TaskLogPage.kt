package com.junkfood.seal.ui.page.command

import android.util.Log
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.junkfood.seal.Downloader
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ButtonChip
import com.junkfood.seal.ui.component.PageInsets
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealTopBar

private const val TAG = "TaskLogPage"

/** What yt-dlp has written so far for one command. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskLogPage(onNavigateBack: () -> Unit, taskHashCode: Int) {
    Log.d(TAG, "TaskLogPage: $taskHashCode")
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val task = Downloader.mutableTaskList.values.find { it.hashCode() == taskHashCode } ?: return
    // Long lines go on to the right instead of on the next line.
    var expandLog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = PageInsets,
        topBar = {
            SealTopBar(
                title = stringResource(R.string.logs),
                onNavigateBack = onNavigateBack,
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            LogActions(
                task = task,
                canExpand = !expandLog,
                onExpand = { expandLog = true },
            )
        },
    ) { paddings ->
        val scrollState = rememberScrollState()
        LaunchedEffect(scrollState.maxValue) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }

        Column(modifier = Modifier.padding(paddings).fillMaxSize().verticalScroll(scrollState)) {
            SelectionContainer {
                Text(
                    text = task.output,
                    modifier =
                        Modifier.then(
                                if (expandLog) Modifier.horizontalScroll(rememberScrollState())
                                else Modifier
                            )
                            .padding(horizontal = PageMargin, vertical = 12.dp),
                    style =
                        MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
    }
}

@Composable
private fun LogActions(
    task: Downloader.CustomCommandTask,
    canExpand: Boolean,
    onExpand: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    val state = task.state
    val isFailed = state is Downloader.CustomCommandTask.State.Error
    Column(
        modifier =
            Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                )
            )
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ButtonChip(
                icon = Icons.Outlined.ContentCopy,
                label = stringResource(R.string.copy_log),
            ) {
                task.onCopyLog(clipboardManager)
            }
            if (isFailed) {
                ButtonChip(
                    icon = Icons.Outlined.ErrorOutline,
                    label = stringResource(R.string.copy_error_report),
                    iconColor = MaterialTheme.colorScheme.error,
                ) {
                    task.onCopyError(clipboardManager)
                }
            }
            if (state is Downloader.CustomCommandTask.State.Running) {
                ButtonChip(icon = Icons.Outlined.Close, label = stringResource(R.string.cancel)) {
                    task.onCancel()
                }
            }
            if (isFailed || state is Downloader.CustomCommandTask.State.Canceled) {
                ButtonChip(
                    icon = Icons.Outlined.Refresh,
                    label = stringResource(R.string.restart),
                ) {
                    task.onRestart()
                }
            }
            if (canExpand) {
                ButtonChip(
                    icon = Icons.Outlined.UnfoldMore,
                    label = stringResource(R.string.expand),
                    onClick = onExpand,
                )
            }
        }
    }
}
