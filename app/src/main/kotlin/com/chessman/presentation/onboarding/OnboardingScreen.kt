package com.chessman.presentation.onboarding

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.chess.ChessBoardPreview
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.Square
import com.chessman.domain.rules.FenCodec
import kotlinx.coroutines.launch

private data class OnboardingPageContent(
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val board: ChessBoard,
    val highlightedSquares: Set<Square>,
    val checkSquare: Square? = null,
)

@Composable
fun OnboardingRoute(
    onNavigateToLogin: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                OnboardingEffect.NavigateToLogin -> onNavigateToLogin()
            }
        }
    }

    OnboardingScreen(
        isSubmitting = uiState.isSubmitting,
        onComplete = viewModel::completeOnboarding,
    )
}

@Composable
fun OnboardingScreen(
    isSubmitting: Boolean,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = remember { buildOnboardingPages() }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing
    val isLastPage = pagerState.currentPage == pages.lastIndex

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .padding(horizontal = spacing.xl, vertical = spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with brand label and Skip CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primary,
                )
                if (!isLastPage) {
                    TextButton(
                        onClick = onComplete,
                        enabled = !isSubmitting,
                    ) {
                        Text(
                            text = stringResource(R.string.action_skip),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(48.dp))
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pageIndex ->
                OnboardingPageSlide(page = pages[pageIndex])
            }

            Spacer(modifier = Modifier.height(spacing.md))

            OnboardingPageIndicator(
                pageCount = pages.size,
                currentPage = pagerState.currentPage,
            )

            Spacer(modifier = Modifier.height(spacing.lg))

            ChessmanButton(
                text = stringResource(
                    if (isLastPage) R.string.action_get_started else R.string.action_next,
                ),
                onClick = {
                    if (isLastPage) {
                        onComplete()
                    } else {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                isLoading = isSubmitting,
                leadingIcon = if (isLastPage) null else ChessmanIcons.Forward,
                modifier = Modifier.widthIn(max = 420.dp),
            )
        }
    }
}

@Composable
private fun OnboardingPageSlide(
    page: OnboardingPageContent,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        val isWide = maxWidth >= 600.dp
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.xxl, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChessBoardPreview(
                    board = page.board,
                    highlightedSquares = page.highlightedSquares,
                    checkSquare = page.checkSquare,
                    showCoordinates = true,
                    modifier = Modifier.size(260.dp),
                )
                Column(
                    modifier = Modifier.widthIn(max = 360.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = stringResource(page.titleRes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(spacing.md))
                    Text(
                        text = stringResource(page.descriptionRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                ChessBoardPreview(
                    board = page.board,
                    highlightedSquares = page.highlightedSquares,
                    checkSquare = page.checkSquare,
                    showCoordinates = true,
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .fillMaxWidth(0.82f),
                )
                Spacer(modifier = Modifier.height(spacing.xl))
                Text(
                    text = stringResource(page.titleRes),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(spacing.md))
                Text(
                    text = stringResource(page.descriptionRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 360.dp),
                )
            }
        }
    }
}

@Composable
private fun OnboardingPageIndicator(
    pageCount: Int,
    currentPage: Int,
) {
    val colors = ChessmanTheme.colors
    val indicatorDesc = stringResource(
        R.string.cd_onboarding_page_indicator,
        currentPage + 1,
        pageCount,
    )

    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = indicatorDesc
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 24.dp else 8.dp,
                label = "indicatorWidth",
            )
            val dotColor by animateColorAsState(
                targetValue = if (selected) colors.primary else colors.outline,
                label = "indicatorColor",
            )
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

private fun buildOnboardingPages(): List<OnboardingPageContent> = listOf(
    OnboardingPageContent(
        titleRes = R.string.onboarding_page_1_title,
        descriptionRes = R.string.onboarding_page_1_description,
        board = FenCodec.parseOrThrow(
            "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",
        ).board,
        highlightedSquares = setOf(
            Square.fromAlgebraic("g1"),
            Square.fromAlgebraic("f3"),
            Square.fromAlgebraic("e4"),
        ),
    ),
    OnboardingPageContent(
        titleRes = R.string.onboarding_page_2_title,
        descriptionRes = R.string.onboarding_page_2_description,
        board = FenCodec.parseOrThrow(
            "4k3/8/5N2/3q4/8/8/8/4K2R b - - 0 1",
        ).board,
        highlightedSquares = setOf(
            Square.fromAlgebraic("f6"),
            Square.fromAlgebraic("d5"),
        ),
        checkSquare = Square.E8,
    ),
    OnboardingPageContent(
        titleRes = R.string.onboarding_page_3_title,
        descriptionRes = R.string.onboarding_page_3_description,
        board = FenCodec.parseOrThrow(
            "6k1/4P3/5K2/8/8/8/8/8 w - - 0 1",
        ).board,
        highlightedSquares = setOf(
            Square.fromAlgebraic("e7"),
            Square.E8,
        ),
    ),
)
