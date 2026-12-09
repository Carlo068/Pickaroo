package com.example.pikaroo.ui.onboarding.view

import com.example.pikaroo.ui.theme.pikarooButtonColors
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.ui.onboarding.viewmodel.OnboardingViewModel
import com.example.pikaroo.common.ui.PickarooWordmark
import com.example.pikaroo.ui.theme.PillShape
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R

@Composable
fun OnboardingView(
    onFinishOnboarding: () -> Unit,
    viewModel: OnboardingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    val pagerState = rememberPagerState(
        pageCount = { uiState.pages.size }
    )

    LaunchedEffect(pagerState.currentPage) {
        viewModel.onPageChanged(pagerState.currentPage)
    }

    LaunchedEffect(uiState.currentPageIndex) {
        if (pagerState.currentPage != uiState.currentPageIndex) {
            pagerState.animateScrollToPage(uiState.currentPageIndex)
        }
    }

    val finishOnboarding: () -> Unit = {
        viewModel.completeOnboarding()
        onFinishOnboarding()
    }

    val currentPage = uiState.pages.getOrNull(
        uiState.currentPageIndex
    ) ?: return

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        val sideBySide = maxWidth >= 720.dp

        // Illustration panel: soft grey band with the pager, wordmark, skip and indicators.
        val illustration: @Composable (Modifier) -> Unit = { panelModifier ->
            Box(modifier = panelModifier) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { pageIndex ->
                    val page = uiState.pages[pageIndex]

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(page.imageRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth(0.78f)
                                .fillMaxHeight(0.72f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp, top = 12.dp)
                ) {
                    PickarooWordmark()
                }

                if (!uiState.isLastPage) {
                    TextButton(
                        onClick = finishOnboarding,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 12.dp, end = 16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_skip),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    uiState.pages.forEachIndexed { index, _ ->
                        val selected = index == uiState.currentPageIndex

                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (selected) 28.dp else 8.dp)
                                .background(
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = PillShape
                                )
                        )
                    }
                }
            }
        }

        // Text and buttons.
        val details: @Composable (Modifier) -> Unit = { detailsModifier ->
            Column(
                modifier = detailsModifier
                    .padding(horizontal = 24.dp)
                    .padding(top = 24.dp, bottom = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    val pageNumber = (uiState.currentPageIndex + 1)
                        .toString()
                        .padStart(2, '0')

                    val totalPages = uiState.pages.size
                        .toString()
                        .padStart(2, '0')

                    Text(
                        text = "$pageNumber / $totalPages",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(currentPage.titleRes),
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.displaySmall
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(currentPage.descriptionRes),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!uiState.isLastPage) {
                        TextButton(
                            onClick = finishOnboarding
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_skip),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Button(
                        onClick = {
                            if (uiState.isLastPage) {
                                finishOnboarding()
                            } else {
                                viewModel.goToNextPage()
                            }
                        },
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = PillShape,
                        colors = pikarooButtonColors(),
                        contentPadding = PaddingValues(
                            horizontal = 24.dp,
                            vertical = 12.dp
                        )
                    ) {
                        Text(
                            text = if (uiState.isLastPage) {
                                stringResource(R.string.onboarding_start)
                            } else {
                                stringResource(R.string.onboarding_next)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (sideBySide) {
            Row(Modifier.fillMaxSize()) {
                illustration(Modifier.weight(1f).fillMaxHeight())
                details(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                illustration(Modifier.fillMaxWidth().weight(0.56f))
                details(Modifier.fillMaxWidth().weight(0.44f))
            }
        }
    }
}
