package com.chessman

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.presentation.ai.AiColorChoice
import com.chessman.presentation.ai.AiSetupScreen
import com.chessman.presentation.ai.AiSetupUiState
import com.chessman.presentation.game.GameScreen
import com.chessman.presentation.game.GameUiState
import com.chessman.presentation.game.TimeControlOption
import com.chessman.presentation.home.HomeScreen
import com.chessman.presentation.home.HomeUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AiFlowComposeUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun homeToAiSetupToGameNavigationPreservesSelectedAiOptions() {
        var navigatedDifficulty: ChessDifficulty? = null
        var navigatedColor: PieceColor? = null
        var navigatedMinutes: Int? = null

        composeRule.setContent {
            val navController = rememberNavController()
            ChessmanTheme(darkTheme = true) {
                NavHost(
                    navController = navController,
                    startDestination = ChessmanRoute.Home,
                ) {
                    composable<ChessmanRoute.Home> {
                        HomeScreen(
                            uiState = HomeUiState(),
                            isDarkTheme = true,
                            onSelectTimeControl = {},
                            onStartLocalTwoPlayer = {},
                            onStartLocalPractice = {},
                            onOpenAiSetup = { navController.navigate(ChessmanRoute.AiSetup) },
                            onResumeSavedGame = {},
                            onDeleteSavedGame = {},
                            onToggleTheme = {},
                            onSignOutToLogin = {},
                            onReplayOnboarding = {},
                        )
                    }
                    composable<ChessmanRoute.AiSetup> {
                        var setupState by remember { mutableStateOf(AiSetupUiState()) }
                        AiSetupScreen(
                            uiState = setupState,
                            onNavigateBack = { navController.popBackStack() },
                            onSelectDifficulty = { setupState = setupState.copy(selectedDifficulty = it) },
                            onSelectColor = { setupState = setupState.copy(selectedColor = it) },
                            onSelectTimeControl = { setupState = setupState.copy(selectedTimeControl = it) },
                            onStartMatch = {
                                val resolvedColor = setupState.selectedColor.resolveColor()
                                navController.navigate(
                                    ChessmanRoute.Game(
                                        modeName = GameMode.VS_AI.name,
                                        timeMinutes = setupState.selectedTimeControl.minutes
                                            ?: ChessmanRoute.Game.NO_CLOCK_MINUTES,
                                        aiDifficultyName = setupState.selectedDifficulty.name,
                                        humanColorName = resolvedColor.name,
                                    ),
                                )
                            },
                        )
                    }
                    composable<ChessmanRoute.Game> { entry ->
                        val route = entry.toRoute<ChessmanRoute.Game>()
                        navigatedDifficulty = route.aiDifficultyOrNull
                        navigatedColor = route.humanColorOrNull
                        navigatedMinutes = route.clockMinutesOrNull
                        GameScreen(
                            uiState = GameUiState(
                                isLoading = false,
                                mode = route.gameMode,
                                aiDifficulty = route.aiDifficultyOrNull,
                                humanColor = route.humanColorOrNull,
                                isAiThinking = true,
                            ),
                            onEvent = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("home_play_vs_ai_button")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("ai_difficulty_${ChessDifficulty.HARD.name}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("ai_color_${AiColorChoice.BLACK.name}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("ai_time_${TimeControlOption.FIVE_MINUTES.name}")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("ai_setup_start_button")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("chessboard").assertIsDisplayed()
        val activity = composeRule.activity
        composeRule.onAllNodesWithText(activity.getString(R.string.game_ai_thinking))
            .onFirst()
            .assertIsDisplayed()

        assertEquals(ChessDifficulty.HARD, navigatedDifficulty)
        assertEquals(PieceColor.BLACK, navigatedColor)
        assertEquals(5, navigatedMinutes)
    }

    @Test
    fun retryBannerAppearsWhenAiSearchFails() {
        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                GameScreen(
                    uiState = GameUiState(
                        isLoading = false,
                        mode = GameMode.VS_AI,
                        aiDifficulty = ChessDifficulty.MEDIUM,
                        humanColor = PieceColor.WHITE,
                        activeColor = PieceColor.BLACK,
                        aiSearchFailed = true,
                    ),
                    onEvent = {},
                )
            }
        }

        composeRule.onNodeWithTag("retry_ai_move_button").assertIsDisplayed()
        composeRule.onNodeWithTag("control_redo").assertIsNotEnabled()
    }
}
