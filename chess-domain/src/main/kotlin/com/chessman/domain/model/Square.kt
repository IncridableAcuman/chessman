package com.chessman.domain.model

/**
 * Value object representing one of the 64 squares on a chessboard.
 * Index encoding: `rank * 8 + file`, where `file` is 0..7 (a..h) and `rank` is 0..7 (1..8).
 */
@JvmInline
value class Square(val index: Int) {
    init {
        require(index in 0..63) { "Square index must be in 0..63, got $index" }
    }

    val file: Int get() = index and 7
    val rank: Int get() = index ushr 3

    val fileChar: Char get() = ('a'.code + file).toChar()
    val rankNumber: Int get() = rank + 1

    val algebraic: String get() = "$fileChar$rankNumber"

    /**
     * Standard board coloring: a1 (file=0, rank=0) is a dark square; h1 (7, 0) is light.
     */
    val isLightSquare: Boolean get() = ((file + rank) and 1) == 1

    fun offset(fileDelta: Int, rankDelta: Int): Square? {
        val nextFile = file + fileDelta
        val nextRank = rank + rankDelta
        return if (nextFile in 0..7 && nextRank in 0..7) {
            of(nextFile, nextRank)
        } else {
            null
        }
    }

    override fun toString(): String = algebraic

    companion object {
        val ALL: List<Square> = List(64) { Square(it) }

        val A1 = of(0, 0)
        val B1 = of(1, 0)
        val C1 = of(2, 0)
        val D1 = of(3, 0)
        val E1 = of(4, 0)
        val F1 = of(5, 0)
        val G1 = of(6, 0)
        val H1 = of(7, 0)

        val A8 = of(0, 7)
        val B8 = of(1, 7)
        val C8 = of(2, 7)
        val D8 = of(3, 7)
        val E8 = of(4, 7)
        val F8 = of(5, 7)
        val G8 = of(6, 7)
        val H8 = of(7, 7)

        fun of(file: Int, rank: Int): Square {
            require(file in 0..7) { "File must be in 0..7, got $file" }
            require(rank in 0..7) { "Rank must be in 0..7, got $rank" }
            return Square((rank shl 3) or file)
        }

        fun fromAlgebraic(coord: String): Square =
            fromAlgebraicOrNull(coord)
                ?: throw IllegalArgumentException("Invalid algebraic square: '$coord'")

        fun fromAlgebraicOrNull(coord: String): Square? {
            if (coord.length != 2) return null
            val file = coord[0] - 'a'
            val rank = coord[1] - '1'
            if (file !in 0..7 || rank !in 0..7) return null
            return of(file, rank)
        }
    }
}
