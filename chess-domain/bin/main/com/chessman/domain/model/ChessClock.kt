package com.chessman.domain.model

/**
 * Immutable representation of a dual-sided chess clock with Fischer increment support.
 */
data class ChessClock(
    val baseTimeMillis: Long,
    val incrementMillis: Long = 0L,
    val whiteRemainingMillis: Long = baseTimeMillis,
    val blackRemainingMillis: Long = baseTimeMillis,
    val activeColor: PieceColor? = null,
    val isRunning: Boolean = false,
) {
    init {
        require(baseTimeMillis > 0L) { "baseTimeMillis must be positive" }
        require(incrementMillis >= 0L) { "incrementMillis must be non-negative" }
        require(whiteRemainingMillis >= 0L) { "whiteRemainingMillis must be non-negative" }
        require(blackRemainingMillis >= 0L) { "blackRemainingMillis must be non-negative" }
    }

    fun remainingMillis(color: PieceColor): Long = when (color) {
        PieceColor.WHITE -> whiteRemainingMillis
        PieceColor.BLACK -> blackRemainingMillis
    }

    fun isFlagged(color: PieceColor): Boolean = remainingMillis(color) == 0L

    fun start(color: PieceColor): ChessClock = copy(activeColor = color, isRunning = true)

    fun pause(): ChessClock = copy(isRunning = false)

    fun tick(elapsedMillis: Long): ChessClock {
        require(elapsedMillis >= 0L) { "elapsedMillis must be non-negative" }
        if (!isRunning || activeColor == null || elapsedMillis == 0L) return this
        return when (activeColor) {
            PieceColor.WHITE -> copy(
                whiteRemainingMillis = (whiteRemainingMillis - elapsedMillis).coerceAtLeast(0L),
            )
            PieceColor.BLACK -> copy(
                blackRemainingMillis = (blackRemainingMillis - elapsedMillis).coerceAtLeast(0L),
            )
        }
    }

    fun completeMoveFor(moverColor: PieceColor): ChessClock {
        val nextColor = moverColor.opposite()
        return when (moverColor) {
            PieceColor.WHITE -> copy(
                whiteRemainingMillis = if (whiteRemainingMillis > 0L) {
                    whiteRemainingMillis + incrementMillis
                } else {
                    0L
                },
                activeColor = nextColor,
                isRunning = true,
            )
            PieceColor.BLACK -> copy(
                blackRemainingMillis = if (blackRemainingMillis > 0L) {
                    blackRemainingMillis + incrementMillis
                } else {
                    0L
                },
                activeColor = nextColor,
                isRunning = true,
            )
        }
    }

    companion object {
        fun minutes(minutes: Int, incrementSeconds: Int = 0): ChessClock = ChessClock(
            baseTimeMillis = minutes * 60_000L,
            incrementMillis = incrementSeconds * 1_000L,
        )
    }
}
