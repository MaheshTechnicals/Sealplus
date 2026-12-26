package com.junkfood.seal.ui.page

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.PageInsets

/** The pages that are always one tap away. */
enum class TopDestination(
    val route: String,
    val textId: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home(Route.HOME, R.string.home, Icons.Outlined.Home, Icons.Filled.Home),
    Downloads(
        Route.DOWNLOADS,
        R.string.downloads_history,
        Icons.Outlined.VideoLibrary,
        Icons.Filled.VideoLibrary,
    ),
    Tools(Route.MORE_TOOLS, R.string.tools, Icons.Outlined.Build, Icons.Filled.Build),
    Settings(
        Route.SETTINGS_PAGE,
        R.string.settings,
        Icons.Outlined.Settings,
        Icons.Filled.Settings,
    );

    companion object {
        fun of(route: String?): TopDestination? = entries.firstOrNull { it.route == route }
    }
}

/**
 * Puts the navigation next to the page: below it on a phone, and at the side of a tablet or of a
 * phone that lies on its side, where height is rare.
 *
 * @param current null on all other pages. They have the whole screen.
 */
@Composable
fun AppNavigation(
    current: TopDestination?,
    windowWidth: WindowWidthSizeClass,
    onNavigate: (TopDestination) -> Unit,
    content: @Composable () -> Unit,
) {
    // Rotating a phone switches between the two layouts below. Movable, so that the open page (for
    // example the browser) moves along instead of starting again.
    val currentContent by rememberUpdatedState(content)
    val page = remember { movableContentOf { currentContent() } }
    val isWide =
        windowWidth != WindowWidthSizeClass.Compact || LocalConfiguration.current.screenHeightDp < 480

    if (isWide) {
        Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (current != null) {
                NavigationRail(current, onNavigate)
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Box(
                modifier =
                    Modifier.weight(1f)
                        .then(
                            if (current == null) Modifier
                            else
                                Modifier.consumeWindowInsets(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
                                )
                        )
            ) {
                page()
            }
        }
    } else {
        // The bar lies over the page and only moves. If it pushed the page instead, the whole page
        // would be measured again for each frame.
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Box(
                modifier =
                    if (current == null) Modifier.fillMaxSize()
                    else
                        Modifier.fillMaxSize()
                            .padding(bottom = BarHeight + bottom)
                            .consumeWindowInsets(WindowInsets.navigationBars)
            ) {
                page()
            }
            // Still selected while the bar slides away.
            var last by remember { mutableStateOf(current ?: TopDestination.Home) }
            if (current != null) last = current
            AnimatedVisibility(
                visible = current != null,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(220)) { it },
                exit = slideOutVertically(tween(180)) { it },
            ) {
                NavigationBar(last, onNavigate)
            }
        }
    }
}

/** With the line above it. */
private val BarHeight = 59.dp

@Composable
private fun NavigationBar(current: TopDestination, onNavigate: (TopDestination) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .height(BarHeight - DividerDefaults.Thickness)
                        .selectableGroup()
            ) {
                TopDestination.entries.forEach {
                    NavigationItem(it, it == current, Modifier.weight(1f).fillMaxHeight(), onNavigate)
                }
            }
        }
    }
}

@Composable
private fun NavigationRail(current: TopDestination, onNavigate: (TopDestination) -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxHeight()
                // Not the keyboard: the entries would jump while the user types.
                .windowInsetsPadding(
                    PageInsets.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                )
                .width(80.dp)
                // For a very low window, next to another app.
                .verticalScroll(rememberScrollState())
                .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        TopDestination.entries.forEach {
            NavigationItem(it, it == current, Modifier.fillMaxWidth().height(60.dp), onNavigate)
        }
    }
}

@Composable
private fun NavigationItem(
    destination: TopDestination,
    isSelected: Boolean,
    modifier: Modifier,
    onNavigate: (TopDestination) -> Unit,
) {
    val color =
        if (isSelected) MaterialTheme.colorScheme.onBackground
        else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier =
            modifier.selectable(
                selected = isSelected,
                role = Role.Tab,
                onClick = { onNavigate(destination) },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (isSelected) destination.selectedIcon else destination.icon,
            contentDescription = null,
            modifier = Modifier.size(23.dp),
            tint = color,
        )
        Text(
            text = stringResource(destination.textId),
            modifier = Modifier.padding(top = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
