package com.junkfood.seal.ui.page.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.CommandLogs
import com.junkfood.seal.ui.component.ButtonChip
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SheetTitle
import com.junkfood.seal.util.makeToast

/** What yt-dlp has written so far for the custom command of the task [taskId]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandLogSheet(taskId: String, onDismiss: () -> Unit) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val log = CommandLogs[taskId]
    // Long lines go on to the right instead of on the next line.
    var isExpanded by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    // The newest lines are at the end.
    LaunchedEffect(scrollState.maxValue) { scrollState.scrollTo(scrollState.maxValue) }

    SealModalBottomSheet(onDismissRequest = onDismiss, contentPadding = PaddingValues()) {
        SheetTitle(stringResource(R.string.logs), modifier = Modifier.padding(horizontal = PageMargin))
        SelectionContainer(modifier = Modifier.fillMaxHeight(0.7f).verticalScroll(scrollState)) {
            Text(
                text = log.ifEmpty { stringResource(R.string.log_empty) },
                modifier =
                    Modifier.fillMaxWidth()
                        .then(
                            if (isExpanded) Modifier.horizontalScroll(rememberScrollState())
                            else Modifier
                        )
                        .padding(horizontal = PageMargin, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ButtonChip(icon = Icons.Outlined.ContentCopy, label = stringResource(R.string.copy_log)) {
                clipboardManager.setText(AnnotatedString(log))
                context.makeToast(R.string.copied)
            }
            if (!isExpanded) {
                ButtonChip(icon = Icons.Outlined.UnfoldMore, label = stringResource(R.string.expand)) {
                    isExpanded = true
                }
            }
        }
    }
}
