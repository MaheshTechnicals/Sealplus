package com.junkfood.seal.ui.common

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.junkfood.seal.ui.common.motion.materialSharedAxisXIn
import com.junkfood.seal.ui.common.motion.materialSharedAxisXOut
import com.junkfood.seal.ui.page.TopDestination

/*
 * How pages come and go. All of it is moved and faded by the graphics chip, without measuring the
 * page again, and depends on time and not on frames: at 30, 60, 90 or 120 frames per second it takes
 * equally long, with more steps in between on a faster screen.
 */

private const val PAGE_MILLIS = 280
private const val TAB_MILLIS = 160

/** The part of the width that a page moves. */
private const val SLIDE = 0.08f

/** The pages of the navigation are next to each other. They do not lie on top of one another. */
private val AnimatedContentTransitionScope<NavBackStackEntry>.isBetweenTabs: Boolean
    get() =
        TopDestination.of(initialState.destination.route) != null &&
            TopDestination.of(targetState.destination.route) != null

private val tabIn = fadeIn(tween(TAB_MILLIS, delayMillis = 40))
private val tabOut = fadeOut(tween(TAB_MILLIS / 2))

fun NavGraphBuilder.animatedComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        enterTransition = {
            if (isBetweenTabs) tabIn
            else materialSharedAxisXIn({ (it * SLIDE).toInt() }, PAGE_MILLIS)
        },
        exitTransition = {
            if (isBetweenTabs) tabOut
            else materialSharedAxisXOut({ -(it * SLIDE).toInt() }, PAGE_MILLIS)
        },
        popEnterTransition = {
            if (isBetweenTabs) tabIn
            else materialSharedAxisXIn({ -(it * SLIDE).toInt() }, PAGE_MILLIS)
        },
        popExitTransition = {
            if (isBetweenTabs) tabOut
            else materialSharedAxisXOut({ (it * SLIDE).toInt() }, PAGE_MILLIS)
        },
        content = content,
    )

/** For the details of something in a list. They come from below. */
fun NavGraphBuilder.slideInVerticallyComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        enterTransition = {
            slideInVertically(tween(PAGE_MILLIS, easing = FastOutSlowInEasing)) { it / 6 } +
                fadeIn(tween(PAGE_MILLIS / 2))
        },
        exitTransition = { fadeOut(tween(PAGE_MILLIS / 2)) },
        popEnterTransition = { fadeIn(tween(PAGE_MILLIS / 2)) },
        popExitTransition = {
            slideOutVertically(tween(PAGE_MILLIS, easing = FastOutSlowInEasing)) { it / 6 } +
                fadeOut(tween(PAGE_MILLIS / 2))
        },
        content = content,
    )
