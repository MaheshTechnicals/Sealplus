package com.junkfood.seal.ui.page.onboarding

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.SealDrawing
import kotlinx.coroutines.launch

/** @property icon null for the seal */
private enum class OnboardingPage(
    val icon: ImageVector?,
    @StringRes val title: Int,
    @StringRes val description: Int,
) {
    Welcome(null, R.string.onboarding_welcome_title, R.string.onboarding_welcome_desc),
    Downloads(
        Icons.Outlined.FileDownload,
        R.string.onboarding_downloads_title,
        R.string.onboarding_downloads_desc,
    ),
    Customize(
        Icons.Outlined.Tune,
        R.string.onboarding_customize_title,
        R.string.onboarding_customize_desc,
    ),
    Privacy(
        Icons.Outlined.Lock,
        R.string.onboarding_privacy_title,
        R.string.onboarding_privacy_desc,
    ),
}

/** What the app can do, for someone who opens it for the first time. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pages = OnboardingPage.entries
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val isLastPage = currentPage == pages.lastIndex

    fun showPage(index: Int) {
        scope.launch { pagerState.animateScrollToPage(index) }
    }

    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Keeps its height without the button, so that the last page is at the same place.
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (!isLastPage) {
                TextButton(onClick = { showPage(pages.lastIndex) }) {
                    Text(
                        text = stringResource(R.string.skip),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) {
            PageContent(pages[it])
        }

        PageDots(count = pages.size, current = currentPage, modifier = Modifier.padding(16.dp))

        Row(
            modifier =
                Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (currentPage > 0) {
                OutlinedButton(
                    onClick = { showPage(pagerState.currentPage - 1) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(text = stringResource(R.string.back), maxLines = 1)
                }
            }
            Button(
                onClick = { if (isLastPage) onFinish() else showPage(pagerState.currentPage + 1) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = stringResource(if (isLastPage) R.string.get_started else R.string.next),
                    maxLines = 1,
                )
            }
        }
    }
}

/** On a phone that lies on its side, the picture is next to the text instead of above it. */
@Composable
private fun PageContent(page: OnboardingPage) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val scrollable =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 8.dp)
        if (maxWidth > maxHeight && maxHeight < 360.dp) {
            Row(
                modifier = scrollable,
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PagePicture(page)
                PageText(page, TextAlign.Start, Modifier.weight(1f, fill = false))
            }
        } else {
            Column(
                modifier = scrollable,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically),
            ) {
                PagePicture(page)
                PageText(page, TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PagePicture(page: OnboardingPage) {
    if (page.icon == null) {
        SealDrawing(size = 112.dp, color = MaterialTheme.colorScheme.onBackground)
    } else {
        // An icon fills more of its square than the drawing does.
        Icon(
            imageVector = page.icon,
            contentDescription = null,
            modifier = Modifier.padding(16.dp).size(80.dp),
            tint = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun PageText(page: OnboardingPage, textAlign: TextAlign, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.widthIn(max = 420.dp),
        horizontalAlignment =
            if (textAlign == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(page.title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = textAlign,
        )
        Text(
            text = stringResource(page.description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = textAlign,
        )
    }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { index ->
            Box(
                Modifier.size(6.dp)
                    .background(
                        if (index == current) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    )
            )
        }
    }
}
