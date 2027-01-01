package com.junkfood.seal.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.util.LocalNetwork

/** Asks the user what [LocalNetwork] wants to know. Every activity that can download has one. */
@Composable
fun LocalNetworkPrompt() {
    if (!LocalNetwork.isNeeded) return
    val context = LocalContext.current
    val question by LocalNetwork.question.collectAsStateWithLifecycle()
    var needsSettings by remember { mutableStateOf(false) }
    var askedAt by remember { mutableLongStateOf(0) }

    val askAndroid =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            val activity = context.findActivity()
            // After two times "no", Android answers by itself and shows nothing.
            val isAnsweredByAndroid =
                SystemClock.elapsedRealtime() - askedAt < 1_000 &&
                    activity != null &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, LocalNetwork.PERMISSION)
            if (!isGranted && isAnsweredByAndroid) needsSettings = true else question?.answer(isGranted)
        }

    LaunchedEffect(question) {
        val asked = question
        if (asked == null) needsSettings = false
        else if (!asked.isShown) {
            asked.isShown = true
            askedAt = SystemClock.elapsedRealtime()
            askAndroid.launch(LocalNetwork.PERMISSION)
        }
    }
    LifecycleStartEffect(Unit) {
        LocalNetwork.onScreenShown()
        onStopOrDispose { LocalNetwork.onScreenHidden() }
    }
    LifecycleResumeEffect(needsSettings) {
        // Back from the settings
        if (needsSettings && LocalNetwork.isAllowed) question?.answer(true)
        onPauseOrDispose {}
    }

    if (needsSettings) {
        SealDialog(
            onDismissRequest = { question?.answer(false) },
            icon = Icons.Outlined.Lan,
            title = { Text(stringResource(R.string.local_network_title)) },
            text = { Text(stringResource(R.string.local_network_settings)) },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.open_settings)) {
                    val page = Uri.fromParts("package", context.packageName, null)
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, page))
                }
            },
            dismissButton = {
                DismissButton(text = stringResource(R.string.cancel)) { question?.answer(false) }
            },
        )
    }
}

internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
