package com.junkfood.seal.ui.common

import android.app.Activity
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration

/** Asks for the fastest speed of the screen, and again after a foldable phone was opened. */
@Composable
fun RefreshRateEffect() {
    val activity = LocalActivity.current
    LaunchedEffect(LocalConfiguration.current) { activity?.useFastestRefreshRate() }
}

/**
 * Lets the screen run as fast as it can, for example 90 or 120 times per second. Many phones show an
 * app at 60 until it asks for more. The screen settings of the phone and the battery saver still
 * have the last word.
 */
private fun Activity.useFastestRefreshRate() {
    @Suppress("DEPRECATION")
    val display = (if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay) ?: return
    // Such a screen changes its speed by itself, and slows down when nothing moves.
    if (Build.VERSION.SDK_INT >= 36 && display.hasArrSupport()) return
    val current = display.mode
    val fastest =
        display.supportedModes
            // Another resolution would make the whole screen black for a moment.
            .filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight
            }
            .maxByOrNull { it.refreshRate } ?: return
    if (window.attributes.preferredDisplayModeId != fastest.modeId) {
        window.attributes =
            window.attributes.apply { preferredDisplayModeId = fastest.modeId }
    }
}
