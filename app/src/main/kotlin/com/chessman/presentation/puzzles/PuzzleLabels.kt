package com.chessman.presentation.puzzles

import androidx.annotation.StringRes
import com.chessman.R
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.PuzzleTheme

@StringRes
internal fun PuzzleTheme.labelRes(): Int = when (this) {
    PuzzleTheme.MATE_IN_ONE -> R.string.puzzle_theme_mate_in_one
    PuzzleTheme.MATE_IN_TWO -> R.string.puzzle_theme_mate_in_two
    PuzzleTheme.FORK -> R.string.puzzle_theme_fork
    PuzzleTheme.PIN -> R.string.puzzle_theme_pin
    PuzzleTheme.SKEWER -> R.string.puzzle_theme_skewer
    PuzzleTheme.DISCOVERED_ATTACK -> R.string.puzzle_theme_discovered_attack
    PuzzleTheme.SACRIFICE -> R.string.puzzle_theme_sacrifice
    PuzzleTheme.ENDGAME -> R.string.puzzle_theme_endgame
}

@StringRes
internal fun ChessDifficulty.puzzleLabelRes(): Int = when (this) {
    ChessDifficulty.BEGINNER -> R.string.puzzle_difficulty_beginner
    ChessDifficulty.EASY -> R.string.puzzle_difficulty_easy
    ChessDifficulty.MEDIUM -> R.string.puzzle_difficulty_medium
    ChessDifficulty.HARD -> R.string.puzzle_difficulty_hard
    ChessDifficulty.EXPERT -> R.string.puzzle_difficulty_expert
}
