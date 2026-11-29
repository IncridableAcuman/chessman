package com.chessman

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.core.navigation.ChessmanRoute
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import com.chessman.domain.model.WinReason
import com.chessman.domain.usecase.CreateGameUseCase
import com.chessman.domain.usecase.GetLegalMovesUseCase
import com.chessman.domain.usecase.MakeMoveUseCase
import com.chessman.domain.usecase.RedoMoveUseCase
import com.chessman.domain.usecase.UndoMoveUseCase
import com.chessman.presentation.game.GameScreen
import com.chessman.presentation.game.GameUiEvent
import com.chessman.presentation.game.GameUiState
import com.chessman.presentation.game.PendingPromotion
import com.chessman.presentation.game.TimeControlOption
import com.chessman.presentation.game.board.ChessBoardSemantics
import com.chessman.presentation.game.board.InteractiveBoardState
import com.chessman.presentation.game.board.InteractiveChessBoard
import com.chessman.presentation.game.components.MoveHistoryRowItem
import com.chessman.presentation.home.HomeScreen
import com.chessman.presentation.home.HomeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GameFlowComposeUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun chessboardRendersSelectionLegalIndicatorsAndFlipState() {
        var state by mutableStateOf(
            InteractiveBoardState(
                board = ChessBoard.initial(),
                selectedSquare = null,
                legalDestinations = emptySet(),
                isFlipped = false,
            ),
        )

        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                InteractiveChessBoard(
                    state = state,
                    onSquareClick = { tapped ->
                        if (tapped == Square.fromAlgebraic("e2")) {
                            state = state.copy(
                                selectedSquare = tapped,
                                legalDestinations = setOf(
                                    Square.fromAlgebraic("e3"),
                                    Square.fromAlgebraic("e4"),
                                ),
                            )
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithTag("chessboard").assertIsDisplayed()
        composeRule.onNodeWithTag("board_square_e2").performClick()

        composeRule.onNodeWithTag("board_square_e2")
            .assert(SemanticsMatcher.expectValue(ChessBoardSemantics.IsSelected, true))
        composeRule.onNodeWithTag("board_square_e4")
            .assert(SemanticsMatcher.expectValue(ChessBoardSemantics.IsLegalDestination, true))

        state = state.copy(isFlipped = true)
        composeRule.onNodeWithTag("chessboard")
            .assert(SemanticsMatcher.expectValue(ChessBoardSemantics.BoardFlipped, true))
    }

    @Test
    fun gameScreenExecutesMovesFlipUndoRedoAndPromotionDialog() {
        val createGame = CreateGameUseCase()
        val getLegalMoves = GetLegalMovesUseCase()
        val makeMove = MakeMoveUseCase()
        val undoMove = UndoMoveUseCase()
        val redoMove = RedoMoveUseCase()

        var game: ChessGame = (createGame(
            id = "ui-test-game",
            mode = GameMode.LOCAL_PRACTICE,
            whitePlayer = ChessPlayer.human("w", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "Black", PieceColor.BLACK),
        ) as com.chessman.domain.common.DomainResult.Success).value

        fun toUiState(
            g: ChessGame,
            selected: Square? = null,
            flipped: Boolean = false,
            promotion: PendingPromotion? = null,
            showResult: Boolean = false,
        ): GameUiState {
            val moves = selected?.let { getLegalMoves(g, it) }.orEmpty()
            return GameUiState(
                isLoading = false,
                gameId = g.id,
                mode = g.mode,
                board = g.currentPosition.board,
                activeColor = g.currentPosition.activeColor,
                status = g.status,
                result = g.result,
                selectedSquare = selected,
                legalDestinations = moves.filterNot { it.isCapture }.map { it.to }.toSet(),
                captureDestinations = moves.filter { it.isCapture }.map { it.to }.toSet(),
                lastMoveFrom = g.moveHistory.lastOrNull()?.from,
                lastMoveTo = g.moveHistory.lastOrNull()?.to,
                isBoardFlipped = flipped,
                canUndo = g.canUndo,
                canRedo = g.canRedo,
                plyCount = g.plyCount,
                moveHistoryRows = g.moveHistory.mapIndexed { idx, move ->
                    MoveHistoryRowItem(
                        moveNumber = idx + 1,
                        whiteSan = move.notation?.san ?: move.uci,
                        blackSan = null,
                        isWhiteLatest = idx == g.moveHistory.lastIndex,
                        isBlackLatest = false,
                    )
                },
                pendingPromotion = promotion,
                showResultDialog = showResult,
            )
        }

        var uiState by mutableStateOf(toUiState(game))
        var chosenPromotion: PieceType? = null

        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                GameScreen(
                    uiState = uiState,
                    onEvent = { event ->
                        when (event) {
                            is GameUiEvent.SquareTapped -> {
                                val sel = uiState.selectedSquare
                                if (sel == null) {
                                    if (game.currentPosition.board[event.square]?.color == game.currentPosition.activeColor) {
                                        uiState = toUiState(game, selected = event.square, flipped = uiState.isBoardFlipped)
                                    }
                                } else {
                                    val legal = getLegalMoves(game, sel).firstOrNull { it.to == event.square }
                                    if (legal != null) {
                                        game = (makeMove(game, sel, event.square) as com.chessman.domain.common.DomainResult.Success).value
                                        uiState = toUiState(game, selected = null, flipped = uiState.isBoardFlipped)
                                    }
                                }
                            }
                            GameUiEvent.FlipBoardClicked -> {
                                uiState = uiState.copy(isBoardFlipped = !uiState.isBoardFlipped)
                            }
                            GameUiEvent.UndoClicked -> {
                                game = (undoMove(game) as com.chessman.domain.common.DomainResult.Success).value
                                uiState = toUiState(game, flipped = uiState.isBoardFlipped)
                            }
                            GameUiEvent.RedoClicked -> {
                                game = (redoMove(game) as com.chessman.domain.common.DomainResult.Success).value
                                uiState = toUiState(game, flipped = uiState.isBoardFlipped)
                            }
                            is GameUiEvent.PromotionSelected -> {
                                chosenPromotion = event.pieceType
                                uiState = uiState.copy(pendingPromotion = null)
                            }
                            else -> Unit
                        }
                    },
                )
            }
        }

        // Undo/Redo initially disabled
        composeRule.onNodeWithTag("control_undo").assertIsNotEnabled()
        composeRule.onNodeWithTag("control_redo").assertIsNotEnabled()

        // Execute e2 -> e4
        composeRule.onNodeWithTag("board_square_e2").performClick()
        composeRule.onNodeWithTag("board_square_e4").performClick()

        composeRule.onNodeWithTag("board_square_e4")
            .assert(SemanticsMatcher.expectValue(ChessBoardSemantics.DisplayedPiece, "P"))
        composeRule.onNodeWithTag("control_undo").assertIsEnabled()

        // Flip board
        composeRule.onNodeWithTag("control_flip").performClick()
        composeRule.onNodeWithTag("chessboard")
            .assert(SemanticsMatcher.expectValue(ChessBoardSemantics.BoardFlipped, true))

        // Undo then Redo
        composeRule.onNodeWithTag("control_undo").performClick()
        composeRule.onNodeWithTag("control_redo").assertIsEnabled()
        composeRule.onNodeWithTag("control_redo").performClick()
        composeRule.onNodeWithTag("board_square_e4")
            .assert(SemanticsMatcher.expectValue(ChessBoardSemantics.DisplayedPiece, "P"))

        // Show Promotion Dialog and select Rook
        uiState = uiState.copy(
            pendingPromotion = PendingPromotion(
                from = Square.fromAlgebraic("a7"),
                to = Square.fromAlgebraic("a8"),
                color = PieceColor.WHITE,
            ),
        )
        composeRule.onNodeWithTag("promotion_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("promotion_choice_ROOK").performClick()
        assertEquals(PieceType.ROOK, chosenPromotion)
    }

    @Test
    fun resultDialogDisplaysOutcomeAndTriggersActions() {
        var newGameClicked = false
        var homeClicked = false

        composeRule.setContent {
            ChessmanTheme(darkTheme = false) {
                GameScreen(
                    uiState = GameUiState(
                        isLoading = false,
                        mode = GameMode.LOCAL_MULTIPLAYER,
                        status = GameStatus.CHECKMATE,
                        result = ChessGameResult.Win(PieceColor.WHITE, WinReason.CHECKMATE),
                        plyCount = 12,
                        durationMillis = 95_000L,
                        showResultDialog = true,
                    ),
                    onEvent = { event ->
                        when (event) {
                            GameUiEvent.StartNewGameFromResult -> newGameClicked = true
                            GameUiEvent.ReturnHomeFromResult -> homeClicked = true
                            else -> Unit
                        }
                    },
                )
            }
        }

        val activity = composeRule.activity
        composeRule.onNodeWithTag("game_result_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(activity.getString(R.string.game_result_white_wins)).assertIsDisplayed()
        composeRule.onNodeWithText(activity.getString(R.string.game_result_reason_checkmate)).assertIsDisplayed()

        composeRule.onNodeWithText(activity.getString(R.string.game_result_new_game)).performClick()
        assertTrue(newGameClicked)

        composeRule.onNodeWithText(activity.getString(R.string.game_result_return_home)).performClick()
        assertTrue(homeClicked)
    }

    @Test
    fun navigationFromHomeIntoLocalTwoPlayerGameWorks() {
        var navigatedMode: GameMode? = null
        var navigatedMinutes: Int? = null

        composeRule.setContent {
            val navController = rememberNavController()
            ChessmanTheme(darkTheme = true) {
                NavHost(
                    navController = navController,
                    startDestination = ChessmanRoute.Home,
                ) {
                    composable<ChessmanRoute.Home> {
                        var homeState by remember { mutableStateOf(HomeUiState()) }
                        HomeScreen(
                            uiState = homeState,
                            isDarkTheme = true,
                            onSelectTimeControl = { homeState = homeState.copy(selectedTimeControl = it) },
                            onStartLocalTwoPlayer = {
                                navController.navigate(
                                    ChessmanRoute.Game(
                                        modeName = GameMode.LOCAL_MULTIPLAYER.name,
                                        timeMinutes = homeState.selectedTimeControl.minutes ?: -1,
                                    ),
                                )
                            },
                            onStartLocalPractice = {},
                            onResumeSavedGame = {},
                            onDeleteSavedGame = {},
                            onToggleTheme = {},
                            onSignOutToLogin = {},
                            onReplayOnboarding = {},
                        )
                    }
                    composable<ChessmanRoute.Game> { entry ->
                        val route = entry.toRoute<ChessmanRoute.Game>()
                        navigatedMode = route.gameMode
                        navigatedMinutes = route.clockMinutesOrNull
                        GameScreen(
                            uiState = GameUiState(
                                isLoading = false,
                                mode = route.gameMode,
                                isTimed = route.clockMinutesOrNull != null,
                                whiteRemainingMillis = route.clockMinutesOrNull?.let { it * 60_000L },
                                blackRemainingMillis = route.clockMinutesOrNull?.let { it * 60_000L },
                            ),
                            onEvent = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("time_control_${TimeControlOption.FIVE_MINUTES.name}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("home_local_two_player_button")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("chessboard").assertIsDisplayed()
        assertEquals(GameMode.LOCAL_MULTIPLAYER, navigatedMode)
        assertEquals(5, navigatedMinutes)
    }
}
