package com.junkfood.seal.ui.page.settings.interaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.util.DOWNLOAD_TYPE_INITIALIZATION
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.USE_PREVIOUS_SELECTION

@Composable
fun InteractionPreferencePage(modifier: Modifier = Modifier, onBack: () -> Unit) {
    var showDownloadTypeDialog by remember { mutableStateOf(false) }
    val initialType by
        remember(showDownloadTypeDialog) {
            mutableIntStateOf(DOWNLOAD_TYPE_INITIALIZATION.getInt())
        }

    SealPage(
        title = stringResource(id = R.string.interface_and_interaction),
        modifier = modifier,
        onNavigateBack = onBack,
    ) {
        item { PreferenceSubtitle(text = stringResource(id = R.string.settings_before_download)) }
        item {
            PreferenceItem(
                title = stringResource(id = R.string.download_type),
                description =
                    when (initialType) {
                        USE_PREVIOUS_SELECTION ->
                            stringResource(id = R.string.use_previous_selection)
                        else -> stringResource(id = R.string.none)
                    },
            ) {
                showDownloadTypeDialog = true
            }
        }
    }

    if (showDownloadTypeDialog) {
        DownloadTypeCustomizationDialog(
            onDismissRequest = { showDownloadTypeDialog = false },
            selectedItem = initialType,
        ) {
            DOWNLOAD_TYPE_INITIALIZATION.updateInt(it)
            showDownloadTypeDialog = false
        }
    }
}
