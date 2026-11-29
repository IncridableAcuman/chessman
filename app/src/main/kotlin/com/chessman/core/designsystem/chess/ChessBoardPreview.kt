package com.chessman.core.designsystem.chess

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chessman.R
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square

/**
 * Non-interactive visual chessboard preview component used for onboarding illustrations,
 * theme previews, and non-gameplay presentation cards.
 */
@Composable
fun ChessBoardPreview(
    board: ChessBoard = ChessBoard.initial(),
    modifier: Modifier = Modifier,
    highlightedSquares: Set<Square> = emptySet(),
    checkSquare: Square? = null,
    showCoordinates: Boolean = false,
    contentDescriptionText: String = stringResource(R.string.cd_chessboard_preview),
) {
    val colors = ChessmanTheme.colors

    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = contentDescriptionText },
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.5.dp, colors.outline),
        shadowElevation = 4.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
        ) {
            val coordFontSize = (maxWidth.value / 34f).coerceIn(8f, 11f).sp

            Column(modifier = Modifier.fillMaxSize()) {
                for (rank in 7 downTo 0) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        for (file in 0..7) {
                            val square = Square.of(file, rank)
                            val baseColor = if (square.isLightSquare) {
                                colors.boardLightSquare
                            } else {
                                colors.boardDarkSquare
                            }
                            val overlayColor = when {
                                square == checkSquare -> colors.boardCheckHighlight
                                square in highlightedSquares -> colors.boardHighlight
                                else -> Color.Transparent
                            }
                            val piece = board[square]

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(baseColor)
                                    .background(overlayColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (showCoordinates && file == 0) {
                                    Text(
                                        text = square.rankNumber.toString(),
                                        fontSize = coordFontSize,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (square.isLightSquare) {
                                            colors.boardDarkSquare
                                        } else {
                                            colors.boardLightSquare
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(start = 2.dp, top = 1.dp),
                                    )
                                }
                                if (showCoordinates && rank == 0) {
                                    Text(
                                        text = square.fileChar.toString(),
                                        fontSize = coordFontSize,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (square.isLightSquare) {
                                            colors.boardDarkSquare
                                        } else {
                                            colors.boardLightSquare
                                        },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 2.dp, bottom = 1.dp),
                                    )
                                }
                                if (piece != null) {
                                    Image(
                                        imageVector = ChessPieceVectors.forPiece(piece),
                                        contentDescription = pieceContentDescription(piece, square),
                                        modifier = Modifier
                                            .fillMaxSize(0.84f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun pieceContentDescription(piece: ChessPiece, square: Square): String {
    val colorName = when (piece.color) {
        PieceColor.WHITE -> stringResource(R.string.piece_color_white)
        PieceColor.BLACK -> stringResource(R.string.piece_color_black)
    }
    val typeName = when (piece.type) {
        PieceType.KING -> stringResource(R.string.piece_type_king)
        PieceType.QUEEN -> stringResource(R.string.piece_type_queen)
        PieceType.ROOK -> stringResource(R.string.piece_type_rook)
        PieceType.BISHOP -> stringResource(R.string.piece_type_bishop)
        PieceType.KNIGHT -> stringResource(R.string.piece_type_knight)
        PieceType.PAWN -> stringResource(R.string.piece_type_pawn)
    }
    return stringResource(R.string.cd_chess_piece_on_square, colorName, typeName, square.algebraic)
}
