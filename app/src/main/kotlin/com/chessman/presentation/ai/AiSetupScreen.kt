package com.chessman.presentation.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.presentation.game.GameLaunchRequest
import com.chessman.presentation.game.TimeControlOption

@Composable
fun AiSetupRoute(
    onNavigateBack: () -> Unit,
    onStartAiGame: (GameLaunchRequest) -> Unit,
    viewModel: AiSetupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AiSetupEffect.StartAiMatch -> onStartAiGame(effect.launchRequest)
            }
        }
    }

    AiSetupScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSelectDifficulty = viewModel::selectDifficulty,
        onSelectColor = viewModel::selectColor,
        onSelectTimeControl = viewModel::selectTimeControl,
        onStartMatch = { viewModel.startMatch() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSetupScreen(
    uiState: AiSetupUiState,
    onNavigateBack: () -> Unit,
    onSelectDifficulty: (ChessDifficulty) -> Unit,
    onSelectColor: (AiColorChoice) -> Unit,
    onSelectTimeControl: (TimeControlOption) -> Unit,
    onStartMatch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.ai_setup_title),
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = stringResource(R.string.ai_setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )

                ChessmanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ChessmanIcons.Ai,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = stringResource(R.string.ai_setup_difficulty_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.sm))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChessDifficulty.entries.forEach { difficulty ->
                            val isSelected = difficulty == uiState.selectedDifficulty
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectDifficulty(difficulty) }
                                    .testTag("ai_difficulty_${difficulty.name}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) colors.primary else colors.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(difficulty.titleRes()),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isSelected) colors.primary else colors.textPrimary,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(difficulty.descriptionRes()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) colors.primary.copy(alpha = 0.22f) else colors.surface,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ai_setup_elo_format, difficulty.targetElo),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) colors.primary else colors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ChessmanCard {
                    Text(
                        text = stringResource(R.string.ai_setup_color_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AiColorChoice.entries.forEach { choice ->
                            FilterChip(
                                selected = choice == uiState.selectedColor,
                                onClick = { onSelectColor(choice) },
                                label = { Text(text = stringResource(choice.labelResId)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = colors.primary,
                                ),
                                modifier = Modifier.testTag("ai_color_${choice.name}"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.md))

                    Text(
                        text = stringResource(R.string.home_time_control_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TimeControlOption.entries.forEach { option ->
                            FilterChip(
                                selected = option == uiState.selectedTimeControl,
                                onClick = { onSelectTimeControl(option) },
                                label = { Text(text = stringResource(option.labelResId)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = colors.primary,
                                ),
                                modifier = Modifier.testTag("ai_time_${option.name}"),
                            )
                        }
                    }
                }

                ChessmanButton(
                    text = stringResource(R.string.ai_setup_start_button),
                    onClick = onStartMatch,
                    enabled = !uiState.isStarting,
                    leadingIcon = ChessmanIcons.Play,
                    modifier = Modifier.testTag("ai_setup_start_button"),
                )
            }
        }
    }
}

@StringRes
fun ChessDifficulty.titleRes(): Int = when (this) {
    ChessDifficulty.BEGINNER -> R.string.ai_difficulty_beginner
    ChessDifficulty.EASY -> R.string.ai_difficulty_easy
    ChessDifficulty.MEDIUM -> R.string.ai_difficulty_medium
    ChessDifficulty.HARD -> R.string.ai_difficulty_hard
    ChessDifficulty.EXPERT -> R.string.ai_difficulty_expert
}

@StringRes
private fun ChessDifficulty.descriptionRes(): Int = when (this) {
    ChessDifficulty.BEGINNER -> R.string.ai_difficulty_beginner_desc
    ChessDifficulty.EASY -> R.string.ai_difficulty_easy_desc
    ChessDifficulty.MEDIUM -> R.string.ai_difficulty_medium_desc
    ChessDifficulty.HARD -> R.string.ai_difficulty_hard_desc
    ChessDifficulty.EXPERT -> R.string.ai_difficulty_expert_desc
}
