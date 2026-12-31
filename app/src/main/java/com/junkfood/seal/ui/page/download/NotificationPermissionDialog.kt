package com.junkfood.seal.ui.page.download

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog

@Composable
@Preview
fun NotificationPermissionDialog(
    onDismissRequest: () -> Unit = {},
    onPermissionGranted: () -> Unit = {},
) {
    SealDialog(
        onDismissRequest = onDismissRequest,
        icon = Icons.Outlined.NotificationsActive,
        title = { Text(text = stringResource(id = R.string.enable_notifications)) },
        text = { Text(text = stringResource(id = R.string.enable_notifications_desc)) },
        confirmButton = {
            ConfirmButton(
                text = stringResource(id = R.string.okay),
                onClick = onPermissionGranted,
            )
        },
        dismissButton = {
            DismissButton(text = stringResource(id = R.string.disable), onClick = onDismissRequest)
        },
    )
}
