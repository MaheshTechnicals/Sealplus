package com.junkfood.seal.ui.page.settings.general

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.ToastKind
import com.junkfood.seal.ui.common.booleanState
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSingleChoiceItemVariant
import com.junkfood.seal.ui.component.DialogSubtitle
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.page.settings.SelectField
import com.junkfood.seal.util.PreferenceStrings.getUpdateIntervalText
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.junkfood.seal.util.UpdateIntervalList
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.YT_DLP_AUTO_UPDATE
import com.junkfood.seal.util.YT_DLP_NIGHTLY
import com.junkfood.seal.util.YT_DLP_STABLE
import com.junkfood.seal.util.YT_DLP_UPDATE_CHANNEL
import com.junkfood.seal.util.YT_DLP_UPDATE_INTERVAL
import com.junkfood.seal.util.YT_DLP_VERSION
import com.junkfood.seal.util.makeToast
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Updates yt-dlp, and leads to the settings of the update.
 *
 * @param isUpdating kept by the page, because a row that is scrolled away forgets everything
 */
@Composable
fun YtdlpUpdateItem(isUpdating: Boolean, onUpdatingChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }
    var version by remember {
        mutableStateOf(
            YoutubeDL.getInstance().version(context.applicationContext)
                ?: context.getString(R.string.ytdlp_update)
        )
    }
    PreferenceItem(
        title = stringResource(id = R.string.ytdlp_update_action),
        description = version,
        icon = if (isUpdating) null else Icons.Outlined.Update,
        leadingIcon =
            if (isUpdating) {
                { LoadingSpinner(modifier = Modifier.padding(end = 18.dp), size = 22.dp) }
            } else null,
        onClick = {
            // Not tied to this page: the update goes on when the user leaves it.
            App.applicationScope.launch(Dispatchers.Main) {
                onUpdatingChange(true)
                runCatching {
                        UpdateUtil.updateYtDlp()
                        version = YT_DLP_VERSION.getString()
                    }
                    .onFailure {
                        it.printStackTrace()
                        App.context.makeToast(R.string.yt_dlp_update_fail)
                    }
                    .onSuccess {
                        App.context.makeToast(
                            context.getString(R.string.yt_dlp_up_to_date) +
                                " (${YT_DLP_VERSION.getString()})",
                            ToastKind.Success,
                        )
                    }
                onUpdatingChange(false)
            }
        },
        onClickLabel = stringResource(id = R.string.update),
        trailingIcon = {
            // The icon, not its touch area, ends where the switches of the other rows end.
            IconButton(onClick = { showDialog = true }, modifier = Modifier.offset(x = 12.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = stringResource(id = R.string.open_settings),
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
    if (showDialog) YtdlpUpdateChannelDialog(onDismissRequest = { showDialog = false })
}

@Composable
fun YtdlpUpdateChannelDialog(modifier: Modifier = Modifier, onDismissRequest: () -> Unit) {
    var channel by YT_DLP_UPDATE_CHANNEL.intState
    var isAutoUpdateOn by YT_DLP_AUTO_UPDATE.booleanState
    var updateInterval by remember { mutableLongStateOf(YT_DLP_UPDATE_INTERVAL.getLong()) }

    SealDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(id = R.string.update)) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogSubtitle(text = stringResource(id = R.string.update_channel))
                DialogSingleChoiceItemVariant(
                    title = stringResource(id = R.string.stable_channel),
                    desc = stringResource(id = R.string.ytdlp_stable_desc),
                    selected = channel == YT_DLP_STABLE,
                ) {
                    channel = YT_DLP_STABLE
                }
                DialogSingleChoiceItemVariant(
                    title = stringResource(id = R.string.ytdlp_nightly),
                    desc = stringResource(id = R.string.ytdlp_nightly_desc),
                    selected = channel == YT_DLP_NIGHTLY,
                ) {
                    channel = YT_DLP_NIGHTLY
                }

                // Null: never by itself.
                SelectField(
                    label = stringResource(id = R.string.auto_update),
                    value =
                        if (isAutoUpdateOn) getUpdateIntervalText(updateInterval)
                        else stringResource(id = R.string.disabled),
                    options = listOf<Long?>(null) + UpdateIntervalList.keys,
                    optionText = { interval ->
                        stringResource(
                            interval?.let { UpdateIntervalList[it] } ?: R.string.disabled
                        )
                    },
                    onSelect = { interval ->
                        isAutoUpdateOn = interval != null
                        if (interval != null) updateInterval = interval
                    },
                    modifier = Modifier.padding(horizontal = 24.dp).padding(top = 12.dp),
                )
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                YT_DLP_AUTO_UPDATE.updateBoolean(isAutoUpdateOn)
                YT_DLP_UPDATE_CHANNEL.updateInt(channel)
                YT_DLP_UPDATE_INTERVAL.updateLong(updateInterval)
                onDismissRequest()
            }
        },
    )
}
