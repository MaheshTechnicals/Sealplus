package com.junkfood.seal.ui.component

import androidx.compose.material.ModalBottomSheetLayout
import androidx.compose.material.ModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp

/** A whole page that slides over the current one from below, for example the formats of a video. */
@Composable
fun PageSheet(sheetState: ModalBottomSheetState, content: @Composable () -> Unit) {
    ModalBottomSheetLayout(
        sheetState = sheetState,
        sheetShape = RectangleShape,
        sheetBackgroundColor = Color.Transparent,
        sheetElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.4f),
        // The page scrolls itself.
        sheetGesturesEnabled = false,
        sheetContent = { content() },
    ) {}
}
