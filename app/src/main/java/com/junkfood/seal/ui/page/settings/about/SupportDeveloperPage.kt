package com.junkfood.seal.ui.page.settings.about

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.makeToast

// The money goes to these addresses. They are the same in every language.
private const val UPI_ID = "MaheshTechnicals@idbi"
private const val UPI_NAME = "Mahesh Technicals"
private const val UPI_NOTE = "Support Seal Plus Development"
private const val PAYPAL_URL = "https://www.paypal.com/paypalme/Varma161"
private const val GITHUB_SPONSORS_URL = "https://github.com/sponsors/MaheshTechnicals"

private const val GITHUB_NAME = "@MaheshTechnicals"
private const val GITHUB_URL = "https://github.com/MaheshTechnicals"

@Composable
fun SupportDeveloperPage(
    onNavigateBack: () -> Unit,
    onNavigateToSponsors: () -> Unit = {},
    onNavigateToCrypto: () -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    SealPage(title = stringResource(R.string.support_developer), onNavigateBack = onNavigateBack) {
        item {
            SealHeader(
                title = stringResource(R.string.support_development),
                sealColor = MaterialTheme.sealColors.action,
            ) {
                Text(
                    text = stringResource(R.string.support_development_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { PreferenceSubtitle(text = stringResource(R.string.support_options)) }
        item {
            SupportRow(
                title = stringResource(R.string.upi_payment),
                description = UPI_ID,
                leading = { ServiceLogo(R.drawable.google_pay) },
                opensOtherApp = true,
                onClick = { openUpiPayment(context) },
            )
        }
        item {
            SupportRow(
                title = stringResource(R.string.paypal),
                description = stringResource(R.string.paypal_desc),
                leading = { ServiceLogo(R.drawable.paypal) },
                opensOtherApp = true,
                onClick = { uriHandler.openUri(PAYPAL_URL) },
            )
        }
        item {
            SupportRow(
                title = stringResource(R.string.github_sponsors),
                description = stringResource(R.string.github_sponsors_desc),
                leading = { ServiceLogo(R.drawable.github) },
                opensOtherApp = true,
                onClick = { uriHandler.openUri(GITHUB_SPONSORS_URL) },
            )
        }
        item {
            SupportRow(
                title = stringResource(R.string.crypto_currency),
                description = stringResource(R.string.crypto_currency_desc),
                leading = { ServiceLogo(R.drawable.bitcoin) },
                opensOtherApp = false,
                onClick = onNavigateToCrypto,
            )
        }
        item {
            SupportRow(
                title = stringResource(R.string.our_sponsors),
                description = stringResource(R.string.our_sponsors_desc),
                leading = { RowIcon(Icons.Outlined.Group) },
                opensOtherApp = false,
                onClick = onNavigateToSponsors,
            )
        }

        item { PreferenceSubtitle(text = stringResource(R.string.about_developer)) }
        item { DeveloperRow() }
        item {
            SupportRow(
                title = stringResource(R.string.github),
                description = GITHUB_NAME,
                leading = { RowIcon(Icons.Outlined.Code) },
                opensOtherApp = true,
                onClick = { uriHandler.openUri(GITHUB_URL) },
            )
        }

        item { PreferenceInfo(text = stringResource(R.string.donations_thanks)) }
    }
}

/** @param opensOtherApp the icon at the end tells whether a tap leaves the app */
@Composable
private fun SupportRow(
    title: String,
    description: String,
    leading: @Composable () -> Unit,
    opensOtherApp: Boolean,
    onClick: () -> Unit,
) {
    PreferenceItem(
        title = title,
        description = description,
        leadingIcon = { Box(modifier = Modifier.padding(end = 16.dp)) { leading() } },
        trailingIcon = {
            Icon(
                imageVector =
                    if (opensOtherApp) Icons.AutoMirrored.Outlined.OpenInNew
                    else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.padding(start = 12.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = onClick,
    )
}

/** Not a button, so it does not react to a touch. */
@Composable
private fun DeveloperRow() {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = PageMargin, vertical = 10.dp)
                .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(Icons.Outlined.Person, modifier = Modifier.padding(end = 16.dp))
        Column {
            Text(
                text = stringResource(R.string.developer_name),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.developer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** As wide as a [ServiceLogo], so that the texts of all rows start at the same place. */
@Composable
private fun RowIcon(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The logo of a payment service. Logos have dark letters, so they need white paper behind them. */
@Composable
internal fun ServiceLogo(
    @DrawableRes logo: Int,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    Image(
        painter = painterResource(logo),
        contentDescription = null,
        modifier =
            modifier
                .size(size)
                .clip(MaterialTheme.shapes.small)
                .background(Color.White)
                .padding(size / 8),
    )
}

/**
 * Lets the user choose one of their UPI apps (Google Pay, PhonePe, Paytm, BHIM...) with everything
 * but the amount filled in. Without such an app, the UPI ID is copied.
 */
private fun openUpiPayment(context: Context) {
    try {
        val uri =
            Uri.parse("upi://pay")
                .buildUpon()
                .appendQueryParameter("pa", UPI_ID)
                .appendQueryParameter("pn", UPI_NAME)
                .appendQueryParameter("tn", UPI_NOTE)
                .appendQueryParameter("cu", "INR")
                .build()
        context.startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_VIEW, uri),
                context.getString(R.string.pay_with),
            )
        )
    } catch (e: Exception) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", UPI_ID))
        context.makeToast(
            if (e is ActivityNotFoundException) R.string.no_upi_app else R.string.upi_app_failed
        )
    }
}
