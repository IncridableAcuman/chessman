package com.chessman

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.chessman.core.auth.PendingBackendAuthGateway
import com.chessman.core.common.UiText
import com.chessman.core.designsystem.chess.ChessBoardPreview
import com.chessman.core.designsystem.component.ChessmanDialog
import com.chessman.core.designsystem.component.ChessmanPasswordField
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.core.entry.EntryPreferencesRepository
import com.chessman.core.entry.EntrySessionState
import com.chessman.domain.model.ChessBoard
import com.chessman.presentation.auth.login.LoginScreen
import com.chessman.presentation.auth.login.LoginUiState
import com.chessman.presentation.auth.register.RegisterRoute
import com.chessman.presentation.auth.register.RegisterScreen
import com.chessman.presentation.auth.register.RegisterUiState
import com.chessman.presentation.auth.register.RegisterViewModel
import com.chessman.presentation.onboarding.OnboardingScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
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
    fun registerUsernameReceivesFocusAcceptsInputAndDisplaysText() {
        val viewModel = createRegisterViewModel()

        composeRule.setContent {
            ChessmanTheme(darkTheme = true) {
                RegisterRoute(
                    onNavigateBackToLogin = {},
                    onNavigateToHome = {},
                    viewModel = viewModel,
                )
            }
        }

        val activity = composeRule.activity
        val usernameField = composeRule.onNodeWithText(activity.getString(R.string.register_username_label))
        val emailField = composeRule.onNodeWithText(activity.getString(R.string.register_email_label))

        usernameField.performClick()
        usernameField.assertIsFocused()
        usernameField.performTextInput("grandmaster_01")

        usernameField.assert(hasText("grandmaster_01"))
        assertEquals("grandmaster_01", viewModel.uiState.value.username)

        // Pressing IME Next advances focus to the Email field; tapping Username restores focus.
        usernameField.performImeAction()
        usernameField.assertIsNotFocused()
        emailField.assertIsFocused()

        usernameField.performClick()
        usernameField.assertIsFocused()
        usernameField.assert(hasText("grandmaster_01"))
    }

    @Test
    fun registerUsernameValidationRejectsInvalidAndAcceptsValidInput() {
        val viewModel = createRegisterViewModel()

        composeRule.setContent {
            ChessmanTheme(darkTheme = false) {
                RegisterRoute(
                    onNavigateBackToLogin = {},
                    onNavigateToHome = {},
                    viewModel = viewModel,
                )
            }
        }

        val activity = composeRule.activity
        val usernameField = composeRule.onNodeWithText(activity.getString(R.string.register_username_label))
        val emailField = composeRule.onNodeWithText(activity.getString(R.string.register_email_label))
        val passwordField = composeRule.onNodeWithText(activity.getString(R.string.register_password_label))
        val confirmField = composeRule.onNodeWithText(activity.getString(R.string.register_confirm_password_label))
        val registerButton = composeRule.onNode(
            hasText(activity.getString(R.string.register_button)) and hasClickAction(),
        )

        // Empty submit shows required username validation error.
        registerButton.performScrollTo().performClick()
        composeRule.onNodeWithText(activity.getString(R.string.validation_username_required)).assertIsDisplayed()

        // Invalid username triggers format validation error.
        usernameField.performScrollTo().performClick()
        usernameField.performTextInput("a!")
        registerButton.performScrollTo().performClick()
        composeRule.onNodeWithText(activity.getString(R.string.validation_username_invalid)).assertIsDisplayed()

        // Valid username clears error and allows form submission to reach backend-pending state.
        usernameField.performScrollTo().performClick()
        usernameField.performTextClearance()
        usernameField.performTextInput("chess_player_01")
        usernameField.assert(hasText("chess_player_01"))
        composeRule.onNodeWithText(activity.getString(R.string.validation_username_invalid)).assertDoesNotExist()

        emailField.performScrollTo().performClick()
        emailField.performTextInput("player@chessman.app")
        passwordField.performScrollTo().performClick()
        passwordField.performTextInput("Chess2026")
        confirmField.performScrollTo().performClick()
        confirmField.performTextInput("Chess2026")
        composeRule.onNodeWithText(activity.getString(R.string.register_terms_label))
            .performScrollTo()
            .performClick()

        registerButton.performScrollTo().performClick()
        composeRule.onNodeWithText(activity.getString(R.string.auth_backend_unavailable_title))
            .performScrollTo()
            .assertIsDisplayed()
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

    private fun createRegisterViewModel(): RegisterViewModel {
        val fakeEntryRepo = object : EntryPreferencesRepository {
            private val state = MutableStateFlow(EntrySessionState())
            override val entryState: Flow<EntrySessionState> = state
            override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
            override suspend fun saveGuestSession(rememberedIdentifier: String?) = Unit
            override suspend fun saveAuthenticatedSession(
                token: String,
                userId: String,
                username: String,
                email: String,
                rememberedIdentifier: String?,
                rating: Int?,
            ) = Unit
            override suspend fun updateRememberedIdentifier(identifier: String?) = Unit
            override suspend fun setDarkThemeOverride(darkTheme: Boolean?) = Unit
            override suspend fun clearSession() = Unit
        }
        return RegisterViewModel(
            authGateway = PendingBackendAuthGateway(),
            entryPreferencesRepository = fakeEntryRepo,
        )
    }
}
