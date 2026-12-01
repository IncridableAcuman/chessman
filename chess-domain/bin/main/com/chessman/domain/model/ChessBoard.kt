package com.chessman.domain.model

/**
 * Immutable 8x8 chessboard storing pieces by [Square] index (0..63).
 * Internally uses a packed integer array for compact storage and fast defensive copies.
 */
class ChessBoard private constructor(
    private val cells: IntArray,
) {
    init {
        require(cells.size == 64) { "ChessBoard must have exactly 64 squares" }
    }

    operator fun get(square: Square): ChessPiece? = decode(cells[square.index])

    operator fun get(file: Int, rank: Int): ChessPiece? = get(Square.of(file, rank))

    fun withPiece(square: Square, piece: ChessPiece?): ChessBoard {
        val next = cells.copyOf()
        next[square.index] = encode(piece)
        return ChessBoard(next)
    }

    fun withoutPiece(square: Square): ChessBoard = withPiece(square, null)

    fun movePiece(from: Square, to: Square, replacementPiece: ChessPiece? = null): ChessBoard {
        val moving = cells[from.index]
        val next = cells.copyOf()
        next[from.index] = EMPTY
        next[to.index] = replacementPiece?.let(::encode) ?: moving
        return ChessBoard(next)
    }

    fun findKing(color: PieceColor): Square? {
        val target = encode(ChessPiece(PieceType.KING, color))
        for (i in 0 until 64) {
            if (cells[i] == target) return Square(i)
        }
        return null
    }

    fun pieces(color: PieceColor? = null): List<Pair<Square, ChessPiece>> {
        val result = ArrayList<Pair<Square, ChessPiece>>(32)
        for (i in 0 until 64) {
            val piece = decode(cells[i]) ?: continue
            if (color == null || piece.color == color) {
                result.add(Square(i) to piece)
            }
        }
        return result
    }

    internal fun copyCells(): IntArray = cells.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChessBoard) return false
        return cells.contentEquals(other.cells)
    }

    override fun hashCode(): Int = cells.contentHashCode()

    companion object {
        private const val EMPTY = 0

        // Stable 1..12 encoding aligned with PieceType ordinal & PieceColor.
        private fun encode(piece: ChessPiece?): Int {
            if (piece == null) return EMPTY
            val base = piece.type.ordinal + 1
            return if (piece.color == PieceColor.WHITE) base else -base
        }

        private fun decode(code: Int): ChessPiece? {
            if (code == EMPTY) return null
            val color = if (code > 0) PieceColor.WHITE else PieceColor.BLACK
            val ordinal = (if (code > 0) code else -code) - 1
            return ChessPiece(PieceType.entries[ordinal], color)
        }

        internal fun fromCellsCopy(cells: IntArray): ChessBoard {
            require(cells.size == 64) { "ChessBoard requires 64 cells" }
            return ChessBoard(cells.copyOf())
        }

        fun empty(): ChessBoard = ChessBoard(IntArray(64))

        fun fromPieces(placements: Map<Square, ChessPiece>): ChessBoard {
            val cells = IntArray(64)
            for ((square, piece) in placements) {
                cells[square.index] = encode(piece)
            }
            return ChessBoard(cells)
        }

        fun initial(): ChessBoard {
            val cells = IntArray(64)
            val backRank = arrayOf(
                PieceType.ROOK,
                PieceType.KNIGHT,
                PieceType.BISHOP,
                PieceType.QUEEN,
                PieceType.KING,
                PieceType.BISHOP,
                PieceType.KNIGHT,
                PieceType.ROOK,
            )
            for (file in 0..7) {
                cells[Square.of(file, 0).index] = encode(ChessPiece(backRank[file], PieceColor.WHITE))
                cells[Square.of(file, 1).index] = encode(ChessPiece(PieceType.PAWN, PieceColor.WHITE))
                cells[Square.of(file, 6).index] = encode(ChessPiece(PieceType.PAWN, PieceColor.BLACK))
                cells[Square.of(file, 7).index] = encode(ChessPiece(backRank[file], PieceColor.BLACK))
            }
            return ChessBoard(cells)
        }
    }
}
