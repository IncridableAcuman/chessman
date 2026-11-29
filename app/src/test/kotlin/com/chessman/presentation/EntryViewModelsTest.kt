package com.chessman.presentation

import com.chessman.R
import com.chessman.core.auth.AuthValidator
import com.chessman.core.auth.PendingBackendAuthGateway
import com.chessman.core.common.UiText
import com.chessman.core.entry.EntrySessionState
import com.chessman.core.entry.FakeEntryPreferencesRepository
import com.chessman.core.entry.LocalSessionType
import com.chessman.presentation.auth.login.LoginEffect
import com.chessman.presentation.auth.login.LoginViewModel
import com.chessman.presentation.auth.register.RegisterEffect
import com.chessman.presentation.auth.register.RegisterViewModel
import com.chessman.presentation.home.HomePlaceholderEffect
import com.chessman.presentation.home.HomePlaceholderViewModel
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
    fun `home placeholder viewModel handles theme toggle, sign out, and onboarding replay`() = runTest(testDispatcher) {
        val repo = FakeEntryPreferencesRepository(
            EntrySessionState(onboardingCompleted = true, sessionType = LocalSessionType.GUEST),
        )
        val vm = HomePlaceholderViewModel(repo)
        val effects = mutableListOf<HomePlaceholderEffect>()
        val job = launch { vm.effects.collect { effects.add(it) } }

        vm.toggleTheme(currentlyDark = true)
        advanceUntilIdle()
        assertEquals(false, repo.entryState.first().darkThemeOverride)

        vm.signOutToLogin()
        advanceUntilIdle()
        assertEquals(LocalSessionType.NONE, repo.entryState.first().sessionType)

        vm.replayOnboarding()
        advanceUntilIdle()
        assertFalse(repo.entryState.first().onboardingCompleted)
        assertEquals(
            listOf(HomePlaceholderEffect.NavigateToLogin, HomePlaceholderEffect.NavigateToOnboarding),
            effects,
        )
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
}
