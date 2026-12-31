package com.junkfood.seal.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Every sheet that comes from below. On a wide screen it stays in the middle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SealModalBottomSheet(
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    onDismissRequest: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = PageMargin),
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    // When a row appears at the moment when the sheet comes to rest, the sheet stays where it was, and
    // its buttons end below the screen. So it looks for its place again after each change.
    var height by remember { mutableIntStateOf(0) }
    LaunchedEffect(sheetState, height) {
        delay(300)
        if (sheetState.targetValue == SheetValue.Expanded) sheetState.expand()
    }
    LaunchedEffect(sheetState) { sheetState.finishOpening() }

    ModalBottomSheet(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        sheetMaxWidth = 560.dp,
        properties = properties,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { SheetHandle() },
    ) {
        Column(
            modifier =
                Modifier.onSizeChanged { height = it.height }
                    .padding(contentPadding)
                    .padding(bottom = 16.dp),
            content = content,
        )
    }
}

/**
 * Lets the sheet slide away, before it is removed.
 *
 * A touch on its way stops [SheetState.hide] with an exception. Then nobody would remove the sheet:
 * it stayed above the page, often invisible, and took every touch, as if the app was frozen.
 */
@OptIn(ExperimentalMaterial3Api::class)
suspend fun SheetState.slideAway() {
    try {
        hide()
    } catch (_: CancellationException) {
        // Only go on when it was the touch, and not when the caller itself has ended.
        currentCoroutineContext().ensureActive()
    }
}

/**
 * Opens the sheet again when something has stopped it on its way up, for example a touch. It stayed
 * below the screen then: nothing was to be seen, and the page did not react any more.
 */
@OptIn(ExperimentalMaterial3Api::class)
private suspend fun SheetState.finishOpening() {
    while (withTimeoutOrNull(300) { snapshotFlow { isVisible }.first { it } } == null) {
        if (targetValue != SheetValue.Hidden) continue
        try {
            show()
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
        }
    }
}

@Composable
fun SheetHandle() {
    Box(
        modifier =
            Modifier.padding(top = 10.dp, bottom = 14.dp)
                .size(width = 32.dp, height = 4.dp)
                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
    )
}

/** What a sheet is about. */
@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
    )
}

@Composable
fun DrawerSheetSubtitle(modifier: Modifier = Modifier, text: String) {
    Text(
        text = text,
        modifier =
            modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
}
