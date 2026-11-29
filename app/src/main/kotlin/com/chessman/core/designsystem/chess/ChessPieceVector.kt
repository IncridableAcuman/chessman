package com.chessman.core.designsystem.chess

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType

/**
 * Resolution-independent vector assets for all 12 standard chess pieces
 * (6 piece types x 2 colors) rendered on a 45x45 Staunton coordinate grid.
 */
object ChessPieceVectors {

    private val WhiteFill = SolidColor(Color(0xFFFAF6EE))
    private val WhiteStroke = SolidColor(Color(0xFF1C2128))
    private val BlackFill = SolidColor(Color(0xFF1F252D))
    private val BlackStroke = SolidColor(Color(0xFF0E1217))
    private val BlackDetail = SolidColor(Color(0xFFC8D1DC))

    val WhiteKing: ImageVector by lazy { buildKing(isWhite = true) }
    val WhiteQueen: ImageVector by lazy { buildQueen(isWhite = true) }
    val WhiteRook: ImageVector by lazy { buildRook(isWhite = true) }
    val WhiteBishop: ImageVector by lazy { buildBishop(isWhite = true) }
    val WhiteKnight: ImageVector by lazy { buildKnight(isWhite = true) }
    val WhitePawn: ImageVector by lazy { buildPawn(isWhite = true) }

    val BlackKing: ImageVector by lazy { buildKing(isWhite = false) }
    val BlackQueen: ImageVector by lazy { buildQueen(isWhite = false) }
    val BlackRook: ImageVector by lazy { buildRook(isWhite = false) }
    val BlackBishop: ImageVector by lazy { buildBishop(isWhite = false) }
    val BlackKnight: ImageVector by lazy { buildKnight(isWhite = false) }
    val BlackPawn: ImageVector by lazy { buildPawn(isWhite = false) }

    fun forPiece(piece: ChessPiece): ImageVector = when (piece.color) {
        PieceColor.WHITE -> when (piece.type) {
            PieceType.KING -> WhiteKing
            PieceType.QUEEN -> WhiteQueen
            PieceType.ROOK -> WhiteRook
            PieceType.BISHOP -> WhiteBishop
            PieceType.KNIGHT -> WhiteKnight
            PieceType.PAWN -> WhitePawn
        }
        PieceColor.BLACK -> when (piece.type) {
            PieceType.KING -> BlackKing
            PieceType.QUEEN -> BlackQueen
            PieceType.ROOK -> BlackRook
            PieceType.BISHOP -> BlackBishop
            PieceType.KNIGHT -> BlackKnight
            PieceType.PAWN -> BlackPawn
        }
    }

    private fun buildPawn(isWhite: Boolean): ImageVector = vector("Pawn", isWhite) { fill, stroke, _ ->
        path(
            "M22.5,9 C19.5,9 17.5,11.2 17.5,14 C17.5,15.7 18.4,17.2 19.7,18.1 " +
                "C16.7,19.6 15,22.5 15,25.8 C15,28.1 16.1,30.1 17.6,31.3 " +
                "L14.5,33.5 L12.5,38 L32.5,38 L30.5,33.5 L27.4,31.3 " +
                "C28.9,30.1 30,28.1 30,25.8 C30,22.5 28.3,19.6 25.3,18.1 " +
                "C26.6,17.2 27.5,15.7 27.5,14 C27.5,11.2 25.5,9 22.5,9 Z",
            fill = fill,
            stroke = stroke,
        )
    }

    private fun buildRook(isWhite: Boolean): ImageVector = vector("Rook", isWhite) { fill, stroke, detail ->
        path(
            "M11,11 L15,11 L15,14.5 L19.5,14.5 L19.5,11 L25.5,11 L25.5,14.5 L30,14.5 L30,11 L34,11 " +
                "L34,18 L30.5,20.5 L30.5,32 L33.5,34.5 L33.5,38.5 L11.5,38.5 L11.5,34.5 L14.5,32 L14.5,20.5 L11,18 Z",
            fill = fill,
            stroke = stroke,
        )
        strokePath("M14.5,20.5 L30.5,20.5 M14.5,32 L30.5,32 M12.5,35.2 L32.5,35.2", detail)
    }

    private fun buildKnight(isWhite: Boolean): ImageVector = vector("Knight", isWhite) { fill, stroke, detail ->
        path(
            "M14,38.5 L33,38.5 L32,33 C32,27 33,21 29,16 C27,13.5 25.5,11.5 24,9 " +
                "L21.5,11.5 L19.5,8.5 L18.5,12 C14.5,14 11.5,17.5 11,21.5 " +
                "C10.8,23.2 12.2,24.5 13.8,24.2 L18.5,23 L17,26.5 " +
                "C14.5,28.5 13.5,32 13.5,35.5 Z",
            fill = fill,
            stroke = stroke,
        )
        // Eye & nostril accent
        path("M17.5,16.8 A1.1,1.1 0 1,1 17.4,16.8 Z", fill = detail, stroke = detail, strokeWidth = 0.8f)
        strokePath("M14.5,35 L31.5,35", detail)
    }

    private fun buildBishop(isWhite: Boolean): ImageVector = vector("Bishop", isWhite) { fill, stroke, detail ->
        // Finial tip
        path("M22.5,6.5 A2.2,2.2 0 1,1 22.4,6.5 Z", fill = fill, stroke = stroke)
        // Mitre body + plinth
        path(
            "M22.5,11 C17.5,14 15,19 15.5,24 C16,27.5 17.5,30 19,31.5 " +
                "L14.5,34.5 L12.5,38.5 L32.5,38.5 L30.5,34.5 L26,31.5 " +
                "C27.5,30 29,27.5 29.5,24 C30,19 27.5,14 22.5,11 Z",
            fill = fill,
            stroke = stroke,
        )
        // Mitre cross & collar lines
        strokePath("M22.5,16.5 L22.5,22.5 M19.5,19.5 L25.5,19.5 M17.5,31.5 L27.5,31.5 M14.5,35 L30.5,35", detail)
    }

    private fun buildQueen(isWhite: Boolean): ImageVector = vector("Queen", isWhite) { fill, stroke, detail ->
        // Crown points
        val crowns = listOf(
            8.5f to 13.5f,
            15.0f to 10.0f,
            22.5f to 8.5f,
            30.0f to 10.0f,
            36.5f to 13.5f,
        )
        crowns.forEach { (cx, cy) ->
            path(
                "M$cx,$cy A1.6,1.6 0 1,1 ${cx - 0.1f},$cy Z",
                fill = fill,
                stroke = stroke,
                strokeWidth = 1.2f,
            )
        }
        path(
            "M9,15 L14,25 L15.5,12 L20.5,24 L22.5,10.5 L24.5,24 L29.5,12 L31,25 L36,15 " +
                "L32.5,31.5 L34,35 L33,38.5 L12,38.5 L11,35 L12.5,31.5 Z",
            fill = fill,
            stroke = stroke,
        )
        strokePath("M13,31.5 L32,31.5 M12,35 L33,35", detail)
    }

    private fun buildKing(isWhite: Boolean): ImageVector = vector("King", isWhite) { fill, stroke, detail ->
        // Cross above crown
        strokePath("M22.5,5.5 L22.5,13 M19,8.5 L26,8.5", stroke, strokeWidth = 2.1f)
        // King crown + body
        path(
            "M22.5,14 C19.5,14 17.5,16 17.5,18.5 C17.5,19.5 18,20.5 18.8,21.2 " +
                "C15.5,18.5 10.5,19.5 10.5,24.5 C10.5,28 13.5,30.5 15.5,32 " +
                "L13.5,35.2 L12.5,38.5 L32.5,38.5 L31.5,35.2 L29.5,32 " +
                "C31.5,30.5 34.5,28 34.5,24.5 C34.5,19.5 29.5,18.5 26.2,21.2 " +
                "C27,20.5 27.5,19.5 27.5,18.5 C27.5,16 25.5,14 22.5,14 Z",
            fill = fill,
            stroke = stroke,
        )
        strokePath("M15.5,32 L29.5,32 M13.8,35.2 L31.2,35.2 M22.5,21.5 L22.5,31.5", detail)
    }

    private fun vector(
        pieceName: String,
        isWhite: Boolean,
        block: VectorDsl.(fill: SolidColor, stroke: SolidColor, detail: SolidColor) -> Unit,
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = "${if (isWhite) "White" else "Black"}$pieceName",
            defaultWidth = 45.dp,
            defaultHeight = 45.dp,
            viewportWidth = 45f,
            viewportHeight = 45f,
        )
        val fill = if (isWhite) WhiteFill else BlackFill
        val stroke = if (isWhite) WhiteStroke else BlackStroke
        val detail = if (isWhite) WhiteStroke else BlackDetail
        VectorDsl(builder).block(fill, stroke, detail)
        return builder.build()
    }

    private class VectorDsl(private val builder: ImageVector.Builder) {
        fun path(
            data: String,
            fill: SolidColor,
            stroke: SolidColor,
            strokeWidth: Float = 1.6f,
        ) {
            builder.addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                fill = fill,
                stroke = stroke,
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }

        fun strokePath(
            data: String,
            stroke: SolidColor,
            strokeWidth: Float = 1.4f,
        ) {
            builder.addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                stroke = stroke,
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }
}
