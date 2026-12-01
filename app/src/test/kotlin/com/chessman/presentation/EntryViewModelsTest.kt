package com.chessman.presentation

import com.chessman.R
import com.chessman.core.auth.AuthGateway
import com.chessman.core.auth.AuthSubmissionError
import com.chessman.core.auth.AuthSubmissionResult
import com.chessman.core.auth.AuthValidator
import com.chessman.core.auth.AuthenticatedSession
import com.chessman.core.auth.AuthenticatedUser
import com.chessman.core.auth.PendingBackendAuthGateway
import com.chessman.core.common.UiText
import com.chessman.core.entry.FakeEntryPreferencesRepository
import com.chessman.core.entry.LocalSessionType
import com.chessman.presentation.auth.login.LoginEffect
import com.chessman.presentation.auth.login.LoginViewModel
import com.chessman.presentation.auth.register.RegisterEffect
import com.chessman.presentation.auth.register.RegisterViewModel
import com.chessman.presentation.onboarding.OnboardingEffect
import com.chessman.presentation.onboarding.OnboardingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EntryViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `onboarding viewModel persists completion and prevents duplicate navigation`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository()
        val vm = OnboardingViewModel(repo)

        val effects = mutableListOf<OnboardingEffect>()
        val job = launch { vm.effects.collect { effects.add(it) } }

        vm.completeOnboarding()
        vm.completeOnboarding()
        advanceUntilIdle()

        assertTrue(repo.entryState.first().onboardingCompleted)
        assertEquals(listOf(OnboardingEffect.NavigateToLogin), effects)
        job.cancel()
    }

    @Test
    fun `login validation rejects blank fields and short password`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository()
        val vm = LoginViewModel(PendingBackendAuthGateway(), repo)
        advanceUntilIdle()

        vm.onSubmitLogin()
        assertEquals(
            UiText.StringResource(R.string.validation_identifier_required),
            vm.uiState.value.identifierError,
        )
        assertEquals(
            UiText.StringResource(R.string.validation_password_required),
            vm.uiState.value.passwordError,
        )

        vm.onIdentifierChanged("player@chessman.app")
        vm.onPasswordChanged("short")
        vm.onSubmitLogin()
        assertNull(vm.uiState.value.identifierError)
        assertEquals(
            UiText.PluralResource(R.plurals.validation_password_min_length, AuthValidator.MIN_PASSWORD_LENGTH),
            vm.uiState.value.passwordError,
        )
    }

    @Test
    fun `login honest backend-pending state and guest mode work cleanly`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository()
        val vm = LoginViewModel(PendingBackendAuthGateway(), repo)
        val effects = mutableListOf<LoginEffect>()
        val job = launch { vm.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        vm.onIdentifierChanged("magnus_fan")
        vm.onPasswordChanged("Chess1234")
        vm.onRememberMeChanged(true)
        vm.onTogglePasswordVisibility()
        assertTrue(vm.uiState.value.passwordVisible)

        vm.onSubmitLogin()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.backendUnavailable)
        assertEquals("magnus_fan", repo.entryState.first().rememberedIdentifier)
        assertEquals(LocalSessionType.NONE, repo.entryState.first().sessionType)

        vm.onContinueAsGuest()
        advanceUntilIdle()
        assertEquals(LocalSessionType.GUEST, repo.entryState.first().sessionType)
        assertEquals(listOf(LoginEffect.NavigateToHome), effects)
        job.cancel()
    }

    @Test
    fun `registration validation checks all fields and terms acceptance`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository()
        val vm = RegisterViewModel(PendingBackendAuthGateway(), repo)
        val effects = mutableListOf<RegisterEffect>()
        val job = launch { vm.effects.collect { effects.add(it) } }

        // Submit empty -> all field errors
        vm.onSubmitRegister()
        assertNotNull(vm.uiState.value.usernameError)
        assertNotNull(vm.uiState.value.emailError)
        assertNotNull(vm.uiState.value.passwordError)
        assertNotNull(vm.uiState.value.termsError)

        // Invalid username, email, weak password, mismatched confirm
        vm.onUsernameChanged("a!")
        vm.onEmailChanged("not-an-email")
        vm.onPasswordChanged("onlyletters")
        vm.onConfirmPasswordChanged("different")
        vm.onSubmitRegister()
        assertEquals(UiText.StringResource(R.string.validation_username_invalid), vm.uiState.value.usernameError)
        assertEquals(UiText.StringResource(R.string.validation_email_invalid), vm.uiState.value.emailError)
        assertEquals(UiText.StringResource(R.string.validation_password_complexity), vm.uiState.value.passwordError)
        assertEquals(
            UiText.StringResource(R.string.validation_confirm_password_mismatch),
            vm.uiState.value.confirmPasswordError,
        )

        // Valid inputs + terms -> honest backendUnavailable notice
        vm.onUsernameChanged("chess_player_01")
        vm.onEmailChanged("player@chessman.app")
        vm.onPasswordChanged("Chess2026")
        vm.onConfirmPasswordChanged("Chess2026")
        vm.onTermsAcceptedChanged(true)
        vm.onTogglePasswordVisibility()
        vm.onToggleConfirmPasswordVisibility()
        assertTrue(vm.uiState.value.passwordVisible)
        assertTrue(vm.uiState.value.confirmPasswordVisible)

        vm.onSubmitRegister()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.backendUnavailable)
        assertFalse(vm.uiState.value.isLoading)

        vm.onContinueAsGuest()
        advanceUntilIdle()
        assertEquals(listOf(RegisterEffect.NavigateToHome), effects)
        job.cancel()
    }

    @Test
    fun `auth validator enforces username, email, password, and terms rules`() {
        assertNull(AuthValidator.validateUsername("  gm_2026  "))
        assertNotNull(AuthValidator.validateUsername("ab"))
        assertNotNull(AuthValidator.validateUsername("user-name!"))

        assertNull(AuthValidator.validateEmail("  master@chessman.uz "))
        assertNotNull(AuthValidator.validateEmail("missing-domain@"))
        assertNotNull(AuthValidator.validateEmail("plainaddress"))

        assertNull(AuthValidator.validateRegistrationPassword("Chess123"))
        assertNotNull(AuthValidator.validateRegistrationPassword("12345678"))
        assertNotNull(AuthValidator.validateRegistrationPassword("OnlyChars"))
        assertNotNull(AuthValidator.validateRegistrationPassword("Ch1"))

        assertNull(AuthValidator.validateConfirmPassword("Chess123", "Chess123"))
        assertNotNull(AuthValidator.validateConfirmPassword("Chess123", "Chess124"))

        assertNull(AuthValidator.validateTermsAccepted(true))
        assertNotNull(AuthValidator.validateTermsAccepted(false))
    }

    @Test
    fun `login success persists authenticated session and navigates home`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository()
        val fakeGateway = object : AuthGateway {
            override suspend fun login(identifier: String, password: String) =
                AuthSubmissionResult.Success(
                    AuthenticatedSession(
                        token = "token-abc",
                        user = AuthenticatedUser(
                            id = "uuid-1",
                            username = "magnus_fan",
                            email = "magnus@chessman.app",
                            rating = 1200,
                            createdAt = "2026-12-01T00:00:00Z",
                        ),
                    ),
                )

            override suspend fun register(username: String, email: String, password: String) =
                error("unused")
        }
        val vm = LoginViewModel(fakeGateway, repo)
        val effects = mutableListOf<LoginEffect>()
        val job = launch { vm.effects.collect { effects.add(it) } }
        advanceUntilIdle()

        vm.onIdentifierChanged("magnus_fan")
        vm.onPasswordChanged("Chess1234")
        vm.onRememberMeChanged(true)
        vm.onSubmitLogin()
        advanceUntilIdle()

        val state = repo.entryState.first()
        assertEquals(LocalSessionType.AUTHENTICATED, state.sessionType)
        assertEquals("token-abc", state.authToken)
        assertEquals("magnus_fan", state.authenticatedUsername)
        assertEquals("magnus@chessman.app", state.authenticatedEmail)
        assertEquals(listOf(LoginEffect.NavigateToHome), effects)
        assertFalse(vm.uiState.value.isLoading)
        assertNull(vm.uiState.value.authError)
        job.cancel()
    }

    @Test
    fun `login invalid credentials displays localized error`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository()
        val fakeGateway = object : AuthGateway {
            override suspend fun login(identifier: String, password: String) =
                AuthSubmissionResult.Failure(AuthSubmissionError.InvalidCredentials)

            override suspend fun register(username: String, email: String, password: String) =
                error("unused")
        }
        val vm = LoginViewModel(fakeGateway, repo)
        advanceUntilIdle()

        vm.onIdentifierChanged("magnus_fan")
        vm.onPasswordChanged("WrongPass1")
        vm.onSubmitLogin()
        advanceUntilIdle()

        assertEquals(
            UiText.StringResource(R.string.auth_error_invalid_credentials),
            vm.uiState.value.authError,
        )
        assertFalse(vm.uiState.value.backendUnavailable)
        assertEquals(LocalSessionType.NONE, repo.entryState.first().sessionType)
    }

    @Test
    fun `registration success saves authenticated session and duplicate conflicts map to field errors`() =
        runTest(testDispatcher) {
            val repo = FakeEntryPreferencesRepository()
            var nextResult: AuthSubmissionResult = AuthSubmissionResult.Failure(AuthSubmissionError.UsernameTaken)
            val fakeGateway = object : AuthGateway {
                override suspend fun login(identifier: String, password: String) = error("unused")
                override suspend fun register(username: String, email: String, password: String) = nextResult
            }
            val vm = RegisterViewModel(fakeGateway, repo)
            val effects = mutableListOf<RegisterEffect>()
            val job = launch { vm.effects.collect { effects.add(it) } }

            vm.onUsernameChanged("chess_player_01")
            vm.onEmailChanged("player@chessman.app")
            vm.onPasswordChanged("Chess2026")
            vm.onConfirmPasswordChanged("Chess2026")
            vm.onTermsAcceptedChanged(true)

            vm.onSubmitRegister()
            advanceUntilIdle()
            assertEquals(
                UiText.StringResource(R.string.auth_error_username_taken),
                vm.uiState.value.usernameError,
            )

            nextResult = AuthSubmissionResult.Failure(AuthSubmissionError.EmailTaken)
            vm.onSubmitRegister()
            advanceUntilIdle()
            assertEquals(
                UiText.StringResource(R.string.auth_error_email_taken),
                vm.uiState.value.emailError,
            )

            nextResult = AuthSubmissionResult.Success(
                AuthenticatedSession(
                    token = "reg-token-999",
                    user = AuthenticatedUser(
                        id = "uuid-2",
                        username = "chess_player_01",
                        email = "player@chessman.app",
                        rating = 1200,
                        createdAt = "2026-12-01T00:00:00Z",
                    ),
                ),
            )
            vm.onSubmitRegister()
            advanceUntilIdle()

            val state = repo.entryState.first()
            assertEquals(LocalSessionType.AUTHENTICATED, state.sessionType)
            assertEquals("reg-token-999", state.authToken)
            assertEquals("chess_player_01", state.authenticatedUsername)
            assertEquals(listOf(RegisterEffect.NavigateToHome), effects)
            job.cancel()
        }
}
