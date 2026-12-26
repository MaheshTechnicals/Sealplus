package com.junkfood.seal.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Longer lines are hard to read, and rows on a tablet would have their switch far from their text. */
val MaxPageWidth = 640.dp

/** The space between the edge of the screen and the text of a page. */
val PageMargin = 16.dp

/** Keeps content in the middle of a wide screen. */
fun Modifier.pageWidth(max: Dp = MaxPageWidth): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()

/** The bar at the top of every page, with its name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SealTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    maxWidth: Dp = MaxPageWidth,
    actions: @Composable RowScope.() -> Unit = {},
) {
    PageBar(
        title = {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        navigationIcon = { onNavigateBack?.let { BackButton(it) } },
        scrollBehavior = scrollBehavior,
        maxWidth = maxWidth,
        actions = actions,
    )
}

/**
 * For a bar with more than a name. It gets a color of its own when something is below it, and is as
 * wide as the screen, but what is in it starts and ends where the page does.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    maxWidth: Dp = MaxPageWidth,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val isContentBelow by
        remember(scrollBehavior) {
            derivedStateOf { (scrollBehavior?.state?.overlappedFraction ?: 0f) > 0.01f }
        }
    val color by
        animateColorAsState(
            if (isContentBelow) MaterialTheme.colorScheme.surfaceContainerLow
            else MaterialTheme.colorScheme.background,
            label = "bar",
        )
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind { drawRect(color) }
                .windowInsetsPadding(PageInsets.only(WindowInsetsSides.Horizontal))
                .pageWidth(maxWidth)
    ) {
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            expandedHeight = 56.dp,
            windowInsets = PageInsets.only(WindowInsetsSides.Top),
            scrollBehavior = scrollBehavior,
            colors =
                TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                ),
        )
    }
}

/** What a page has to keep free: the bars of Android and the hole of the camera. */
val PageInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/**
 * A page with a bar and a list. The list scrolls over the whole screen, but its content is never
 * wider than [maxWidth].
 *
 * @param onNavigateBack null for a page of the navigation bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SealPage(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    maxWidth: Dp = MaxPageWidth,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = PageInsets,
        topBar = {
            SealTopBar(title, Modifier, onNavigateBack, scrollBehavior, maxWidth, actions)
        },
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
    ) { padding ->
        CenteredList(padding, listState, maxWidth, verticalArrangement, content)
    }
}

/** A list over the whole screen whose content stays in the middle. [padding] is that of a Scaffold. */
@Composable
fun CenteredList(
    padding: PaddingValues,
    state: LazyListState = rememberLazyListState(),
    maxWidth: Dp = MaxPageWidth,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val start = padding.calculateStartPadding(direction)
        val end = padding.calculateEndPadding(direction)
        val side = ((this.maxWidth - start - end - maxWidth) / 2).coerceAtLeast(0.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            verticalArrangement = verticalArrangement,
            contentPadding =
                PaddingValues(
                    start = start + side,
                    end = end + side,
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
            content = content,
        )
    }
}

/** A bar at the bottom of a page or a sheet for what the page is about, for example its main button. */
@Composable
fun PageBottomBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier =
                    Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                            )
                        )
                        .pageWidth(840.dp)
                        .padding(horizontal = PageMargin, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/** The name of a group in a list, and what can be done with the whole group. */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier =
            modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = PageMargin, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        actions()
    }
}

/** Shown instead of an empty list: the seal, and what to do. */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, hint: String? = null) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SealDrawing(modifier = Modifier.padding(bottom = 10.dp), size = 88.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
