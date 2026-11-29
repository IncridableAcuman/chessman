package com.chessman.core.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.chessman.presentation.ai.AiSetupRoute
import com.chessman.presentation.auth.login.LoginRoute
import com.chessman.presentation.auth.register.RegisterRoute
import com.chessman.presentation.game.GameLaunchRequest
import com.chessman.presentation.game.GameRoute
import com.chessman.presentation.history.MatchHistoryRoute
import com.chessman.presentation.home.HomeRoute
import com.chessman.presentation.onboarding.OnboardingRoute
import com.chessman.presentation.profile.ProfileRoute
import com.chessman.presentation.puzzles.PuzzleSolverRoute
import com.chessman.presentation.puzzles.PuzzlesRoute
import com.chessman.presentation.settings.SettingsRoute
import com.chessman.presentation.splash.SplashRoute

/**
 * Centralized Navigation Compose host for Chessman's entry flow.
 * Guards against duplicate navigation events and keeps back-stack transitions explicit.
 */
@Composable
fun ChessmanNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: ChessmanRoute = ChessmanRoute.Splash,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { fadeOut() },
    ) {
        composable<ChessmanRoute.Splash> {
            SplashRoute(
                onNavigate = { destination ->
                    navController.navigateReplacingRoot(
                        destination = destination,
                        popUpToRoute = ChessmanRoute.Splash,
                    )
                },
            )
        }

        composable<ChessmanRoute.Onboarding> {
            OnboardingRoute(
                onNavigateToLogin = {
                    navController.navigateReplacingRoot(
                        destination = ChessmanRoute.Login,
                        popUpToRoute = ChessmanRoute.Onboarding,
                    )
                },
            )
        }

        composable<ChessmanRoute.Login> {
            LoginRoute(
                onNavigateToRegister = {
                    navController.navigateSingleTopResumed(ChessmanRoute.Register)
                },
                onNavigateToHome = {
                    navController.navigateClearingEntryStack(ChessmanRoute.Home)
                },
            )
        }

        composable<ChessmanRoute.Register> {
            RegisterRoute(
                onNavigateBackToLogin = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
                onNavigateToHome = {
                    navController.navigateClearingEntryStack(ChessmanRoute.Home)
                },
            )
        }

        composable<ChessmanRoute.Home> {
            HomeRoute(
                onNavigateToGame = { request ->
                    navController.navigateSingleTopResumed(
                        ChessmanRoute.Game(
                            modeName = request.mode.name,
                            savedGameId = request.savedGameId,
                            timeMinutes = request.timeMinutes ?: ChessmanRoute.Game.NO_CLOCK_MINUTES,
                            incrementSeconds = request.incrementSeconds,
                            aiDifficultyName = request.aiDifficulty?.name,
                            humanColorName = request.humanColor?.name,
                        ),
                    )
                },
                onNavigateToAiSetup = {
                    navController.navigateSingleTopResumed(ChessmanRoute.AiSetup)
                },
                onNavigateToPuzzles = {
                    navController.navigateSingleTopResumed(ChessmanRoute.Puzzles)
                },
                onNavigateToHistory = {
                    navController.navigateSingleTopResumed(ChessmanRoute.MatchHistory)
                },
                onNavigateToProfile = {
                    navController.navigateSingleTopResumed(ChessmanRoute.Profile)
                },
                onNavigateToSettings = {
                    navController.navigateSingleTopResumed(ChessmanRoute.Settings)
                },
                onNavigateToLogin = {
                    navController.navigateClearingEntryStack(ChessmanRoute.Login)
                },
                onNavigateToOnboarding = {
                    navController.navigateClearingEntryStack(ChessmanRoute.Onboarding)
                },
            )
        }

        composable<ChessmanRoute.AiSetup> {
            AiSetupRoute(
                onNavigateBack = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
                onStartAiGame = { request ->
                    navController.navigateReplacingRoot(
                        destination = ChessmanRoute.Game(
                            modeName = request.mode.name,
                            savedGameId = request.savedGameId,
                            timeMinutes = request.timeMinutes ?: ChessmanRoute.Game.NO_CLOCK_MINUTES,
                            incrementSeconds = request.incrementSeconds,
                            aiDifficultyName = request.aiDifficulty?.name,
                            humanColorName = request.humanColor?.name,
                        ),
                        popUpToRoute = ChessmanRoute.AiSetup,
                    )
                },
            )
        }

        composable<ChessmanRoute.Settings> {
            SettingsRoute(
                onNavigateBack = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
            )
        }

        composable<ChessmanRoute.Profile> {
            ProfileRoute(
                onNavigateBack = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
            )
        }

        composable<ChessmanRoute.MatchHistory> {
            MatchHistoryRoute(
                onNavigateBack = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
            )
        }

        composable<ChessmanRoute.Puzzles> {
            PuzzlesRoute(
                onNavigateBack = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
                onOpenPuzzle = { puzzleId ->
                    navController.navigateSingleTopResumed(ChessmanRoute.PuzzleSolver(puzzleId))
                },
            )
        }

        composable<ChessmanRoute.PuzzleSolver> {
            PuzzleSolverRoute(
                onNavigateBack = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
            )
        }

        composable<ChessmanRoute.Game> { backStackEntry ->
            val route = backStackEntry.toRoute<ChessmanRoute.Game>()
            GameRoute(
                launchRequest = GameLaunchRequest(
                    mode = route.gameMode,
                    savedGameId = route.savedGameId,
                    timeMinutes = route.clockMinutesOrNull,
                    incrementSeconds = route.incrementSeconds,
                    aiDifficulty = route.aiDifficultyOrNull,
                    humanColor = route.humanColorOrNull,
                ),
                onNavigateBack = {
                    if (navController.isCurrentResumed()) {
                        navController.popBackStack()
                    }
                },
            )
        }
    }
}

private fun NavHostController.isCurrentResumed(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

private fun NavHostController.navigateSingleTopResumed(destination: ChessmanRoute) {
    if (!isCurrentResumed()) return
    navigate(destination) {
        launchSingleTop = true
    }
}

private fun NavHostController.navigateReplacingRoot(
    destination: ChessmanRoute,
    popUpToRoute: ChessmanRoute,
) {
    if (!isCurrentResumed()) return
    navigate(destination) {
        popUpTo(popUpToRoute) { inclusive = true }
        launchSingleTop = true
    }
}

private fun NavHostController.navigateClearingEntryStack(destination: ChessmanRoute) {
    if (!isCurrentResumed()) return
    navigate(destination) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
