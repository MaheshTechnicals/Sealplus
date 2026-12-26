package com.junkfood.seal.ui.page.settings.about

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.PreferenceSingleChoiceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitchWithContainer
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.page.UpdateDialog
import com.junkfood.seal.util.AUTO_UPDATE
import com.junkfood.seal.util.PRE_RELEASE
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.STABLE
import com.junkfood.seal.util.UPDATE_CHANNEL
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun UpdatePage(onNavigateBack: () -> Unit) {
    var autoUpdate by remember { mutableStateOf(PreferenceUtil.isAutoUpdateEnabled()) }
    var updateChannel by UPDATE_CHANNEL.intState
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var isLoading by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf(UpdateUtil.Release()) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showUnavailableDialog by remember { mutableStateOf(App.isFDroidBuild()) }

    fun checkForUpdates() {
        if (isLoading) return
        scope.launch {
            runCatching {
                    isLoading = true
                    withContext(Dispatchers.IO) {
                        UpdateUtil.checkForUpdate()?.let {
                            release = it
                            showUpdateDialog = true
                        }
                            ?: App.applicationScope.launch(Dispatchers.Main) {
                                context.makeToast(R.string.app_up_to_date)
                            }
                    }
                    isLoading = false
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    it.printStackTrace()
                    context.makeToast(
                        if (PreferenceUtil.isNetworkAvailable()) R.string.app_update_failed
                        else R.string.network_unavailable
                    )
                    isLoading = false
                }
        }
    }

    SealPage(title = stringResource(R.string.auto_update), onNavigateBack = onNavigateBack) {
        item {
            PreferenceSwitchWithContainer(
                title = stringResource(R.string.enable_auto_update),
                isChecked = autoUpdate,
            ) {
                autoUpdate = !autoUpdate
                AUTO_UPDATE.updateBoolean(autoUpdate)
            }
        }
        item { PreferenceSubtitle(text = stringResource(R.string.update_channel)) }
        item {
            PreferenceSingleChoiceItem(
                text = stringResource(R.string.stable_channel),
                selected = updateChannel == STABLE,
            ) {
                updateChannel = STABLE
                UPDATE_CHANNEL.updateInt(updateChannel)
            }
        }
        item {
            PreferenceSingleChoiceItem(
                text = stringResource(R.string.pre_release_channel),
                selected = updateChannel == PRE_RELEASE,
            ) {
                updateChannel = PRE_RELEASE
                UPDATE_CHANNEL.updateInt(updateChannel)
            }
        }
        item { PreferenceInfo(text = stringResource(R.string.update_channel_desc)) }
        item {
            ProgressIndicatorButton(
                modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
                text = stringResource(R.string.check_for_updates),
                icon = Icons.Outlined.Update,
                isLoading = isLoading,
                onClick = { checkForUpdates() },
            )
        }
    }

    if (showUpdateDialog)
        UpdateDialog(onDismissRequest = { showUpdateDialog = false }, release = release)

    if (showUnavailableDialog) {
        AutoUpdateUnavailableDialog {
            showUnavailableDialog = false
            onNavigateBack()
        }
    }
}

/** The icon turns into a spinner while the button does its work. */
@Composable
fun ProgressIndicatorButton(
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        modifier = modifier,
        onClick = onClick,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
    ) {
        if (isLoading) LoadingSpinner(size = 18.dp, color = LocalContentColor.current)
        else Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = text, modifier = Modifier.padding(start = 8.dp))
    }
}
