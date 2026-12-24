package com.junkfood.seal.ui.common

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.junkfood.seal.R
import com.junkfood.seal.util.makeToast

/** Android 10 and older need this permission to save anything in Download/SealPlus. */
fun Context.needsStoragePermission(): Boolean =
    Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

/** Returns a function that runs its block once the app may write files, asking the user if needed. */
@Composable
fun rememberStoragePermissionRequester(): (onGranted: () -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) pending?.invoke() else context.makeToast(R.string.permission_denied)
            pending = null
        }
    return remember(launcher) {
        { onGranted ->
            if (context.needsStoragePermission()) {
                pending = onGranted
                launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                onGranted()
            }
        }
    }
}

/** Asks once when the app opens, so that the first download does not fail. */
@Composable
fun StoragePermissionEffect() {
    val request = rememberStoragePermissionRequester()
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            request {}
        }
    }
}
