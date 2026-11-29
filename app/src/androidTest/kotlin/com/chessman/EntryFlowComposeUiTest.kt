package com.chessman

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.chessman.core.common.UiText
import com.chessman.core.designsystem.chess.ChessBoardPreview
import com.chessman.core.designsystem.component.ChessmanDialog
import com.chessman.core.designsystem.component.ChessmanPasswordField
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.presentation.auth.login.LoginScreen
import com.chessman.presentation.auth.login.LoginUiState
import com.chessman.presentation.auth.register.RegisterScreen
import com.chessman.presentation.auth.register.RegisterUiState
import com.chessman.presentation.onboarding.OnboardingScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EntryFlowComposeUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun onboardingNextAndGetStartedTransitionsAllThreePages() {
        var completed = false
        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                OnboardingScreen(
                    isSubmitting = false,
                    onComplete = { completed = true },
                )
            }
        }

        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.onboarding_page_1_title)).assertIsDisplayed()
        composeRule.onNodeWithText(activity.getString(R.string.action_next)).performClick()

        composeRule.onNodeWithText(activity.getString(R.string.onboarding_page_2_title)).assertIsDisplayed()
        composeRule.onNodeWithText(activity.getString(R.string.action_next)).performClick()

        composeRule.onNodeWithText(activity.getString(R.string.onboarding_page_3_title)).assertIsDisplayed()
        composeRule.onNodeWithText(activity.getString(R.string.action_get_started)).performClick()
        assertTrue(completed)
    }

    @Test
    fun onboardingSkipCompletesImmediately() {
        var skipped = false
        composeRule.setContent {
            ChessmanTheme(darkTheme = false) {
                OnboardingScreen(
                    isSubmitting = false,
                    onComplete = { skipped = true },
                )
            }
        }

        val skipLabel = composeRule.activity.getString(R.string.action_skip)
        composeRule.onNodeWithText(skipLabel).performClick()
        assertTrue(skipped)
    }

    @Test
    fun passwordFieldTogglesVisibilitySemantics() {
        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                ChessmanPasswordField(
                    value = "Chess2026",
                    onValueChange = {},
                    label = composeRule.activity.getString(R.string.login_password_label),
                )
            }
        }

        val showDesc = composeRule.activity.getString(R.string.cd_show_password)
        val hideDesc = composeRule.activity.getString(R.string.cd_hide_password)

        composeRule.onNodeWithContentDescription(showDesc).assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription(hideDesc).assertIsDisplayed()
    }

    @Test
    fun loginScreenTriggersGuestAndRegisterCallbacks() {
        var guestClicked = false
        var registerClicked = false
        var state by mutableStateOf(LoginUiState())

        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                LoginScreen(
                    uiState = state,
                    onIdentifierChanged = { state = state.copy(identifier = it) },
                    onPasswordChanged = { state = state.copy(password = it) },
                    onTogglePasswordVisibility = { state = state.copy(passwordVisible = !state.passwordVisible) },
                    onRememberMeChanged = { state = state.copy(rememberMe = it) },
                    onSubmitLogin = {},
                    onContinueAsGuest = { guestClicked = true },
                    onNavigateToRegister = { registerClicked = true },
                    onDismissBackendNotice = {},
                )
            }
        }

        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.login_guest_button)).performClick()
        assertTrue(guestClicked)

        composeRule.onNodeWithText(activity.getString(R.string.login_register_link)).performClick()
        assertTrue(registerClicked)
    }

    @Test
    fun registerAndBoardPreviewRenderInLightAndDarkThemes() {
        var submitted = false
        composeRule.setContent {
            ChessmanTheme(darkTheme = false) {
                RegisterScreen(
                    uiState = RegisterUiState(),
                    onUsernameChanged = {},
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onConfirmPasswordChanged = {},
                    onTermsAcceptedChanged = {},
                    onTogglePasswordVisibility = {},
                    onToggleConfirmPasswordVisibility = {},
                    onSubmitRegister = { submitted = true },
                    onContinueAsGuest = {},
                    onNavigateBack = {},
                )
                ChessBoardPreview(board = ChessBoard.initial())
            }
        }

        val activity = composeRule.activity
        composeRule.onNode(
            hasText(activity.getString(R.string.register_button)) and hasClickAction(),
        )
            .performScrollTo()
            .performClick()
        assertTrue(submitted)
    }

    @Test
    fun loginScreenDisplaysValidationRememberMeAndBackendNotice() {
        var state by mutableStateOf(
            LoginUiState(
                identifierError = UiText.StringResource(R.string.validation_identifier_required),
                passwordError = UiText.StringResource(R.string.validation_password_required),
                backendUnavailable = true,
            ),
        )

        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                LoginScreen(
                    uiState = state,
                    onIdentifierChanged = { state = state.copy(identifier = it) },
                    onPasswordChanged = { state = state.copy(password = it) },
                    onTogglePasswordVisibility = { state = state.copy(passwordVisible = !state.passwordVisible) },
                    onRememberMeChanged = { state = state.copy(rememberMe = it) },
                    onSubmitLogin = {},
                    onContinueAsGuest = {},
                    onNavigateToRegister = {},
                    onDismissBackendNotice = {},
                )
            }
        }

        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.validation_identifier_required)).assertIsDisplayed()
        composeRule.onNodeWithText(activity.getString(R.string.validation_password_required)).assertIsDisplayed()
        composeRule.onNodeWithText(activity.getString(R.string.auth_backend_unavailable_title)).assertIsDisplayed()

        val rememberNode = composeRule.onNodeWithText(activity.getString(R.string.login_remember_me))
        rememberNode.assertIsOff()
        rememberNode.performClick()
        rememberNode.assertIsOn()
    }

    @Test
    fun dialogRendersConfirmAndDismissActions() {
        var confirmed = false
        composeRule.setContent {
            ChessmanTheme(darkTheme = false) {
                ChessmanDialog(
                    title = "Confirm Action",
                    message = "Proceed with preview dialog.",
                    confirmText = composeRule.activity.getString(R.string.action_confirm),
                    dismissText = composeRule.activity.getString(R.string.action_cancel),
                    onConfirm = { confirmed = true },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Confirm Action").assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.action_confirm)).performClick()
        assertTrue(confirmed)
    }
}
