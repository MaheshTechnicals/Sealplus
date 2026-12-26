package com.junkfood.seal.ui.page.settings.general

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.OutlinedButtonChip
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.SPONSORBLOCK_CATEGORIES
import com.junkfood.seal.util.YtDlpText

const val ytdlpReference = "https://github.com/yt-dlp/yt-dlp#usage-and-options"
const val sponsorBlockReference = "https://github.com/yt-dlp/yt-dlp#sponsorblock-options"

@Composable
fun SponsorBlockDialog(onDismissRequest: () -> Unit) {
    var categories by remember { mutableStateOf(PreferenceUtil.getSponsorBlockCategories()) }
    val uriHandler = LocalUriHandler.current

    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.sponsorblock)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.sponsorblock_categories_desc))
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                    value = categories,
                    label = { Text(stringResource(R.string.sponsorblock_categories)) },
                    onValueChange = { categories = it },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = MaterialTheme.shapes.medium,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("default", "all")) { preset ->
                        OutlinedButtonChip(label = preset) { categories = preset }
                    }
                    items(YtDlpText.sponsorBlockCategories.filterNot { it in categories }) {
                        category ->
                        OutlinedButtonChip(label = category) {
                            val chosen = categories.replace(Regex("(all)|(default)"), "")
                            categories = "$chosen,$category".removePrefix(",")
                        }
                    }
                }
                OutlinedButtonChip(
                    label = stringResource(R.string.yt_dlp_docs),
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                ) {
                    uriHandler.openUri(sponsorBlockReference)
                }
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                onDismissRequest()
                // yt-dlp needs a value here. Without one it reads the next option as the value.
                PreferenceUtil.encodeString(
                    SPONSORBLOCK_CATEGORIES,
                    YtDlpText.sponsorBlockCategories(categories),
                )
            }
        },
    )
}
