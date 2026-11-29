package com.chessman.presentation.puzzles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPuzzle
import com.chessman.domain.model.PuzzleTheme

@Composable
fun PuzzlesRoute(
    onNavigateBack: () -> Unit,
    onOpenPuzzle: (String) -> Unit,
    viewModel: PuzzlesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PuzzlesScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onOpenPuzzle = onOpenPuzzle,
    )
}

@Composable
fun PuzzlesScreen(
    uiState: PuzzlesUiState,
    onNavigateBack: () -> Unit,
    onOpenPuzzle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            com.chessman.core.designsystem.component.ChessmanTopBar(
                title = stringResource(R.string.puzzles_title),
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
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = stringResource(R.string.puzzles_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Text(
                    text = stringResource(
                        R.string.puzzles_solved_progress,
                        uiState.solvedIds.size,
                        uiState.puzzles.size,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                )
                uiState.puzzles.forEachIndexed { index, puzzle ->
                    PuzzleCard(
                        index = index,
                        puzzle = puzzle,
                        isSolved = puzzle.id in uiState.solvedIds,
                        onClick = { onOpenPuzzle(puzzle.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PuzzleCard(
    index: Int,
    puzzle: ChessPuzzle,
    isSolved: Boolean,
    onClick: () -> Unit,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("puzzle_card_${puzzle.id}")
            .clickable(onClick = onClick),
        shape = ChessmanTheme.shapes.card,
        color = colors.surface,
        border = BorderStroke(
            1.dp,
            if (isSolved) colors.success.copy(alpha = 0.6f) else colors.outlineVariant,
        ),
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.primary.copy(alpha = 0.16f),
            ) {
                Icon(
                    imageVector = ChessmanIcons.Puzzle,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(24.dp),
                )
            }
            Spacer(modifier = Modifier.size(spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.puzzle_number, index + 1),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (puzzle.isDaily) {
                        Spacer(modifier = Modifier.size(spacing.xs))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.secondary.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = stringResource(R.string.puzzle_daily_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(puzzle.theme.labelRes()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(
                        R.string.puzzle_meta,
                        stringResource(puzzle.difficulty.labelRes()),
                        puzzle.rating,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
            Icon(
                imageVector = if (isSolved) ChessmanIcons.Success else ChessmanIcons.Forward,
                contentDescription = null,
                tint = if (isSolved) colors.success else colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun PuzzleTheme.labelRes(): Int = when (this) {
    PuzzleTheme.MATE_IN_ONE -> R.string.puzzle_theme_mate_in_one
    PuzzleTheme.MATE_IN_TWO -> R.string.puzzle_theme_mate_in_two
    PuzzleTheme.FORK -> R.string.puzzle_theme_fork
    PuzzleTheme.PIN -> R.string.puzzle_theme_pin
    PuzzleTheme.SKEWER -> R.string.puzzle_theme_skewer
    PuzzleTheme.DISCOVERED_ATTACK -> R.string.puzzle_theme_discovered_attack
    PuzzleTheme.SACRIFICE -> R.string.puzzle_theme_sacrifice
    PuzzleTheme.ENDGAME -> R.string.puzzle_theme_endgame
}

@Composable
private fun ChessDifficulty.labelRes(): Int = when (this) {
    ChessDifficulty.BEGINNER -> R.string.puzzle_difficulty_beginner
    ChessDifficulty.EASY -> R.string.puzzle_difficulty_easy
    ChessDifficulty.MEDIUM -> R.string.puzzle_difficulty_medium
    ChessDifficulty.HARD -> R.string.puzzle_difficulty_hard
    ChessDifficulty.EXPERT -> R.string.puzzle_difficulty_expert
}
