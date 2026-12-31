package com.junkfood.seal.ui.page.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.DialogButtonHeight
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealDrawing
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.ui.theme.sealColors

/** Asks from time to time whether the user wants to support the app. */
@Composable
fun SponsorSupportDialog(onDismiss: () -> Unit, onSupport: () -> Unit) {
    SealDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SealDrawing(size = 64.dp, color = MaterialTheme.sealColors.action)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(text = stringResource(R.string.sponsor_dialog_title))
                    Text(
                        text = stringResource(R.string.sponsor_dialog_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text = stringResource(R.string.sponsor_dialog_message))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SponsorFeatureRow(
                        icon = Icons.Outlined.Update,
                        text = stringResource(R.string.sponsor_feature_updates),
                    )
                    SponsorFeatureRow(
                        icon = Icons.Outlined.Speed,
                        text = stringResource(R.string.sponsor_feature_performance),
                    )
                    SponsorFeatureRow(
                        icon = Icons.Outlined.Star,
                        text = stringResource(R.string.sponsor_feature_features),
                    )
                }
            }
        },
        confirmButton = {
            // Below each other and outside of the text, so that both can be seen on any screen.
            Column {
                Button(
                    onClick = onSupport,
                    modifier = Modifier.fillMaxWidth().heightIn(min = DialogButtonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(text = stringResource(R.string.support_us))
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.maybe_later),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

@Composable
private fun SponsorFeatureRow(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(text = text, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Preview
@Composable
private fun SponsorSupportDialogPreview() {
    SealTheme { SponsorSupportDialog(onDismiss = {}, onSupport = {}) }
}
