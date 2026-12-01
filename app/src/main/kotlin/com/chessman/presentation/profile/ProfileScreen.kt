package com.chessman.presentation.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanEmptyState
import com.chessman.core.designsystem.component.ChessmanLoadingIndicator
import com.chessman.core.designsystem.component.ChessmanTextField
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.PlayerStatistics

@Composable
fun ProfileRoute(
    onNavigateBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ProfileScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onNameChanged = viewModel::onNameChanged,
        onSaveName = viewModel::saveName,
    )
}

@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    onNavigateBack: () -> Unit,
    onNameChanged: (String) -> Unit,
    onSaveName: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.profile_title),
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (uiState.isLoading) {
                ChessmanLoadingIndicator(
                    modifier = Modifier.padding(top = spacing.xxl),
                    message = stringResource(R.string.splash_loading),
                )
            } else if (uiState.loadErrorRes != null && uiState.displayName.isBlank()) {
                ChessmanEmptyState(
                    title = stringResource(R.string.profile_error_title),
                    description = stringResource(uiState.loadErrorRes),
                    icon = ChessmanIcons.Error,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    ChessmanCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = ChessmanTheme.shapes.card,
                                color = colors.primary.copy(alpha = 0.16f),
                            ) {
                                Icon(
                                    imageVector = ChessmanIcons.Account,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(30.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(spacing.md))
                            Column {
                                Text(
                                    text = uiState.authenticatedAccount?.username
                                        ?: uiState.displayName.ifBlank {
                                            stringResource(R.string.profile_default_name)
                                        },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = if (uiState.authenticatedAccount != null) {
                                        stringResource(
                                            R.string.profile_authenticated_badge,
                                            uiState.authenticatedAccount.email,
                                        )
                                    } else {
                                        stringResource(R.string.profile_local_badge)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.authenticatedAccount != null) {
                                        colors.primary
                                    } else {
                                        colors.textSecondary
                                    },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(spacing.md))

                        ChessmanTextField(
                            value = uiState.displayName,
                            onValueChange = onNameChanged,
                            label = stringResource(R.string.profile_display_name_label),
                            leadingIcon = ChessmanIcons.Person,
                            errorMessage = uiState.nameErrorRes?.let { stringResource(it) },
                            modifier = Modifier.testTag("profile_name_field"),
                        )

                        Spacer(modifier = Modifier.height(spacing.sm))

                        ChessmanButton(
                            text = stringResource(R.string.profile_save_button),
                            onClick = onSaveName,
                            leadingIcon = ChessmanIcons.Success,
                            modifier = Modifier.testTag("profile_save_button"),
                        )

                        if (uiState.isNameSaved) {
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.profile_saved_message),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.success,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        RatingCard(
                            label = stringResource(R.string.profile_rating_label),
                            rating = uiState.statistics.currentRating,
                            modifier = Modifier.weight(1f),
                        )
                        RatingCard(
                            label = stringResource(R.string.profile_peak_rating_label),
                            rating = uiState.statistics.peakRating,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    ChessmanCard {
                        Text(
                            text = stringResource(R.string.profile_section_stats),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(spacing.sm))
                        StatisticsGrid(statistics = uiState.statistics)
                    }

                    ChessmanCard {
                        Text(
                            text = stringResource(R.string.profile_section_puzzles),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(spacing.sm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            StatValue(
                                label = stringResource(R.string.profile_stat_puzzles),
                                value = uiState.statistics.puzzlesSolved.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            StatValue(
                                label = stringResource(R.string.profile_stat_best_streak),
                                value = uiState.statistics.bestPuzzleStreak.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            StatValue(
                                label = stringResource(R.string.profile_stat_current_streak),
                                value = uiState.statistics.currentPuzzleStreak.toString(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingCard(
    label: String,
    rating: Int,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    ChessmanCard(modifier = modifier, useVariantSurface = true) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = ChessmanIcons.Trophy,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = rating.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun StatisticsGrid(statistics: PlayerStatistics) {
    val spacing = ChessmanTheme.spacing
    val formattedWinRate = String.format(LocalLocale.current.platformLocale, "%.0f%%", statistics.winPercentage)

    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            StatValue(
                label = stringResource(R.string.profile_stat_games),
                value = statistics.gamesPlayed.toString(),
                modifier = Modifier.weight(1f),
            )
            StatValue(
                label = stringResource(R.string.profile_stat_wins),
                value = statistics.wins.toString(),
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            StatValue(
                label = stringResource(R.string.profile_stat_losses),
                value = statistics.losses.toString(),
                modifier = Modifier.weight(1f),
            )
            StatValue(
                label = stringResource(R.string.profile_stat_draws),
                value = statistics.draws.toString(),
                modifier = Modifier.weight(1f),
            )
            StatValue(
                label = stringResource(R.string.profile_stat_win_rate),
                value = formattedWinRate,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    Surface(
        modifier = modifier,
        shape = ChessmanTheme.shapes.card,
        color = colors.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
