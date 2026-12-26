package com.junkfood.seal.ui.page.settings.about

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.makeToast

private const val BEP20_ADDRESS = "0x8c857c0FaDc6B3d58678Af5F5A28905a75Cc0c16"
private const val TRUST_WALLET_URL =
    "https://link.trustwallet.com/send?coin=20000714&address=0x8c857c0FaDc6B3d58678Af5F5A28905a75Cc0c16&token_id=0x55d398326f99059fF775485246999027B3197955"
private const val QR_CODE_API_URL =
    "https://api.qrserver.com/v1/create-qr-code/?size=400x400&data=https%3A%2F%2Flink.trustwallet.com%2Fsend%3Fcoin%3D20000714%26address%3D0x8c857c0FaDc6B3d58678Af5F5A28905a75Cc0c16%26token_id%3D0x55d398326f99059fF775485246999027B3197955"

@Composable
fun CryptoDonationPage(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    SealPage(title = stringResource(R.string.crypto_donation), onNavigateBack = onNavigateBack) {
        item {
            Column(
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.crypto_donation_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(R.string.crypto_donation_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = PageMargin)
                        .padding(top = 16.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 12.dp).size(22.dp),
                    tint = MaterialTheme.sealColors.warning,
                )
                Text(
                    text = stringResource(R.string.crypto_network_warning),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.supported_network)) }
        item {
            Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                Text(
                    text = stringResource(R.string.bep20_network),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.crypto_token),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.wallet_address)) }
        item {
            Column(modifier = Modifier.padding(horizontal = PageMargin)) {
                // Never cut off: people compare it with what their wallet shows.
                SelectionContainer(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(16.dp)
                ) {
                    Text(
                        text = BEP20_ADDRESS,
                        style =
                            MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                    )
                }
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(BEP20_ADDRESS))
                        context.makeToast(R.string.bep20_address_copied)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                    )
                    Text(text = stringResource(R.string.copy_address))
                }
                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri(TRUST_WALLET_URL) }
                            .onFailure {
                                runCatching {
                                        val intent =
                                            Intent(Intent.ACTION_VIEW, Uri.parse(TRUST_WALLET_URL))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }
                                    .onFailure { context.makeToast(R.string.trust_wallet_failed) }
                            }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalanceWallet,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.pay_via_trust_wallet),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.padding(start = 8.dp).size(16.dp),
                    )
                }
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.scan_qr_code)) }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AsyncImageImpl(
                    model = QR_CODE_API_URL,
                    contentDescription = stringResource(R.string.crypto_qr_code),
                    modifier =
                        Modifier.padding(top = 4.dp)
                            .size(220.dp)
                            .clip(MaterialTheme.shapes.medium)
                            // Cameras need a white edge around the code, also on a dark page.
                            .background(Color.White)
                            .padding(12.dp),
                )
                Text(
                    text = stringResource(R.string.scan_qr_code_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.important_notes)) }
        item {
            Text(
                text = stringResource(R.string.crypto_notes),
                modifier = Modifier.padding(horizontal = PageMargin),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
