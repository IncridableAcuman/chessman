package com.chessman

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.core.navigation.ChessmanRoute
import com.chessman.presentation.auth.login.LoginScreen
import com.chessman.presentation.auth.login.LoginUiState
import com.chessman.presentation.auth.register.RegisterScreen
import com.chessman.presentation.auth.register.RegisterUiState
import androidx.compose.ui.test.performScrollTo
import com.chessman.presentation.home.HomeScreen
import com.chessman.presentation.home.HomeUiState
import com.chessman.presentation.onboarding.OnboardingScreen
import org.junit.Rule
import org.junit.Test

class NavigationComposeUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun entryNavigationGraphTransitionsBetweenOnboardingLoginRegisterAndHome() {
        composeRule.setContent {
            val navController = rememberNavController()
            ChessmanTheme(darkTheme = true) {
                NavHost(
                    navController = navController,
                    startDestination = ChessmanRoute.Onboarding,
                ) {
                    composable<ChessmanRoute.Onboarding> {
                        OnboardingScreen(
                            isSubmitting = false,
                            onComplete = {
                                navController.navigate(ChessmanRoute.Login) {
                                    popUpTo(ChessmanRoute.Onboarding) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable<ChessmanRoute.Login> {
                        LoginScreen(
                            uiState = LoginUiState(),
                            onIdentifierChanged = {},
                            onPasswordChanged = {},
                            onTogglePasswordVisibility = {},
                            onRememberMeChanged = {},
                            onSubmitLogin = {},
                            onContinueAsGuest = {
                                navController.navigate(ChessmanRoute.Home) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                }
                            },
                            onNavigateToRegister = {
                                navController.navigate(ChessmanRoute.Register)
                            },
                            onDismissBackendNotice = {},
                        )
                    }
                    composable<ChessmanRoute.Register> {
                        RegisterScreen(
                            uiState = RegisterUiState(),
                            onUsernameChanged = {},
                            onEmailChanged = {},
                            onPasswordChanged = {},
                            onConfirmPasswordChanged = {},
                            onTermsAcceptedChanged = {},
                            onTogglePasswordVisibility = {},
                            onToggleConfirmPasswordVisibility = {},
                            onSubmitRegister = {},
                            onContinueAsGuest = {},
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }
                    composable<ChessmanRoute.Home> {
                        HomeScreen(
                            uiState = HomeUiState(),
                            isDarkTheme = true,
                            onSelectTimeControl = {},
                            onStartLocalTwoPlayer = {},
                            onStartLocalPractice = {},
                            onResumeSavedGame = {},
                            onDeleteSavedGame = {},
                            onToggleTheme = {},
                            onSignOutToLogin = {
                                navController.navigate(ChessmanRoute.Login) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                }
                            },
                            onReplayOnboarding = {
                                navController.navigate(ChessmanRoute.Onboarding) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                }
                            },
                        )
                    }
                }
            }
        }

        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.action_skip)).performClick()
        composeRule.onNodeWithText(activity.getString(R.string.login_title)).assertIsDisplayed()

        composeRule.onNodeWithText(activity.getString(R.string.login_register_link)).performClick()
        composeRule.onNode(
            hasText(activity.getString(R.string.register_title)) and hasClickAction().not(),
        ).assertIsDisplayed()

        // Navigate back via TopBar back icon
        composeRule.onNodeWithContentDescription(activity.getString(R.string.cd_navigate_back)).performClick()
        composeRule.onNodeWithText(activity.getString(R.string.login_title)).assertIsDisplayed()

        composeRule.onNodeWithText(activity.getString(R.string.login_guest_button)).performClick()
        composeRule.onNodeWithText(activity.getString(R.string.home_placeholder_heading)).assertIsDisplayed()

        composeRule.onNodeWithText(activity.getString(R.string.home_replay_onboarding_button))
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText(activity.getString(R.string.onboarding_page_1_title)).assertIsDisplayed()
    }
}
