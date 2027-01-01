package com.junkfood.seal.ui.page.settings.network

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.text.isDigitsOnly
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSingleChoiceItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.page.settings.DialogDescription
import com.junkfood.seal.util.MAX_RATE
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.isNumberInRange

@Composable
fun RateLimitDialog(onDismissRequest: () -> Unit) {
    var isError by remember { mutableStateOf(false) }
    var maxRate by remember { mutableStateOf(PreferenceUtil.getMaxDownloadRate()) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.rate_limit)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.rate_limit_desc))
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    isError = isError,
                    supportingText =
                        if (isError) ({ Text(stringResource(R.string.invalid_input)) }) else null,
                    value = maxRate,
                    label = { Text(stringResource(R.string.max_rate)) },
                    onValueChange = {
                        if (it.isDigitsOnly()) maxRate = it
                        isError = false
                    },
                    suffix = { Text("K") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                if (maxRate.isNumberInRange(1, 100_0000)) {
                    PreferenceUtil.encodeString(MAX_RATE, maxRate)
                    onDismissRequest()
                } else {
                    isError = true
                }
            }
        },
    )
}

private val ConnectionLimits = listOf(0, 8, 4, 1)

@Composable
fun ConnectionLimitDialog(limit: Int, onDismissRequest: () -> Unit, onConfirm: (Int) -> Unit) {
    var selected by remember { mutableIntStateOf(limit) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.concurrent_download)) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogDescription(text = stringResource(R.string.connection_limit_desc))
                ConnectionLimits.forEach { choice ->
                    DialogSingleChoiceItem(
                        text = connectionLimitText(choice),
                        selected = selected == choice,
                    ) {
                        selected = choice
                    }
                }
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton {
                onConfirm(selected)
                onDismissRequest()
            }
        },
    )
}

@Composable
internal fun connectionLimitText(limit: Int): String =
    if (limit == 0) stringResource(R.string.connection_limit_automatic)
    else pluralStringResource(R.plurals.connection_limit, limit, limit)
