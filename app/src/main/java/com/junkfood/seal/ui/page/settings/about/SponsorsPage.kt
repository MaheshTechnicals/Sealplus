package com.junkfood.seal.ui.page.settings.about

import android.util.Log
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.util.Sponsor
import com.junkfood.seal.util.SponsorUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "SponsorsPage"

@Composable
fun SponsorsPage(onNavigateBack: () -> Unit) {
    var sponsors by remember { mutableStateOf<List<Sponsor>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    // A new value loads the list again.
    var retryKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(retryKey) {
        isLoading = true
        error = null
        withContext(Dispatchers.IO) { SponsorUtil.getSponsors() }
            .onSuccess { response ->
                // New sponsors are added at the end of the file, but they come first here.
                sponsors = response.sponsors.reversed()
            }
            .onFailure { e ->
                Log.e(TAG, "Error fetching sponsors", e)
                error = e
            }
        isLoading = false
    }

    SealPage(title = stringResource(R.string.our_sponsors), onNavigateBack = onNavigateBack) {
        when {
            isLoading ->
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LoadingSpinner()
                        Text(
                            text = stringResource(R.string.loading_sponsors),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

            error != null ->
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            text = stringResource(R.string.sponsors_failed),
                            hint = error?.message,
                        )
                        Button(onClick = { retryKey++ }) { Text(stringResource(R.string.retry)) }
                    }
                }

            sponsors.isEmpty() ->
                item {
                    EmptyState(
                        text = stringResource(R.string.no_sponsors_yet),
                        modifier = Modifier.padding(vertical = 32.dp),
                        hint = stringResource(R.string.be_first_to_support),
                    )
                }

            else -> {
                item {
                    Column(
                        modifier =
                            Modifier.padding(horizontal = PageMargin)
                                .padding(top = 8.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.our_amazing_sponsors),
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text =
                                pluralStringResource(
                                    R.plurals.supporter_count,
                                    sponsors.size,
                                    sponsors.size,
                                ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(items = sponsors, key = { it.id }) { SponsorRow(it) }
            }
        }
    }
}

@Composable
private fun SponsorRow(sponsor: Sponsor) {
    val initials =
        remember(sponsor.name) {
            sponsor.name
                .split(" ")
                .take(2)
                .mapNotNull { it.firstOrNull()?.uppercase() }
                .joinToString("")
                .take(2)
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = PageMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier =
                Modifier.size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    // The name is next to it.
                    .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = sponsor.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        serviceLogoOf(sponsor.method)?.let { ServiceLogo(it, size = 28.dp) }
    }
}

/** @param method as it is written in sponsors.json */
@DrawableRes
private fun serviceLogoOf(method: String): Int? =
    when (method.trim().uppercase()) {
        "UPI" -> R.drawable.google_pay
        "PAYPAL" -> R.drawable.paypal
        "COFEE" -> R.drawable.coffee_cup
        "GITHUB" -> R.drawable.github
        "CRYPTO" -> R.drawable.bitcoin
        else -> null
    }
