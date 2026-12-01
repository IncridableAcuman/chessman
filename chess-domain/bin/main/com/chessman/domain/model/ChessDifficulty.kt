package com.chessman.domain.model

/**
 * Calibrated AI difficulty presets mapped to engine strength and search budgets.
 */
enum class ChessDifficulty(
    val skillLevel: Int,
    val targetElo: Int,
    val searchDepth: Int,
    val moveTimeMillis: Long,
) {
    BEGINNER(skillLevel = 1, targetElo = 800, searchDepth = 2, moveTimeMillis = 150L),
    EASY(skillLevel = 5, targetElo = 1150, searchDepth = 5, moveTimeMillis = 300L),
    MEDIUM(skillLevel = 10, targetElo = 1500, searchDepth = 9, moveTimeMillis = 600L),
    HARD(skillLevel = 15, targetElo = 1900, searchDepth = 13, moveTimeMillis = 1000L),
    EXPERT(skillLevel = 20, targetElo = 2400, searchDepth = 18, moveTimeMillis = 1500L),
}
