package com.chessman.presentation.auth.register

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanErrorState
import com.chessman.core.designsystem.component.ChessmanPasswordField
import com.chessman.core.designsystem.component.ChessmanTextField
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme

@Composable
fun RegisterRoute(
    onNavigateBackToLogin: () -> Unit,
    onNavigateToHome: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                RegisterEffect.NavigateToHome -> onNavigateToHome()
            }
        }
    }

    RegisterScreen(
        uiState = uiState,
        onUsernameChanged = viewModel::onUsernameChanged,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
        onTermsAcceptedChanged = viewModel::onTermsAcceptedChanged,
        onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
        onToggleConfirmPasswordVisibility = viewModel::onToggleConfirmPasswordVisibility,
        onSubmitRegister = viewModel::onSubmitRegister,
        onContinueAsGuest = viewModel::onContinueAsGuest,
        onNavigateBack = onNavigateBackToLogin,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    uiState: RegisterUiState,
    onUsernameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onTermsAcceptedChanged: (Boolean) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onToggleConfirmPasswordVisibility: () -> Unit,
    onSubmitRegister: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing
    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.register_title),
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.xl, vertical = spacing.lg),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.register_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(spacing.lg))

                ChessmanCard {
                    ChessmanTextField(
                        value = uiState.username,
                        onValueChange = onUsernameChanged,
                        label = stringResource(R.string.register_username_label),
                        placeholder = stringResource(R.string.register_username_placeholder),
                        leadingIcon = ChessmanIcons.Person,
                        errorMessage = uiState.usernameError?.asString(),
                        enabled = !uiState.isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        ),
                    )

                    Spacer(modifier = Modifier.height(spacing.md))

                    ChessmanTextField(
                        value = uiState.email,
                        onValueChange = onEmailChanged,
                        label = stringResource(R.string.register_email_label),
                        placeholder = stringResource(R.string.register_email_placeholder),
                        leadingIcon = ChessmanIcons.Email,
                        errorMessage = uiState.emailError?.asString(),
                        enabled = !uiState.isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        ),
                    )

                    Spacer(modifier = Modifier.height(spacing.md))

                    ChessmanPasswordField(
                        value = uiState.password,
                        onValueChange = onPasswordChanged,
                        label = stringResource(R.string.register_password_label),
                        errorMessage = uiState.passwordError?.asString(),
                        enabled = !uiState.isLoading,
                        imeAction = ImeAction.Next,
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        ),
                        passwordVisible = uiState.passwordVisible,
                        onToggleVisibility = onTogglePasswordVisibility,
                    )

                    Spacer(modifier = Modifier.height(spacing.md))

                    ChessmanPasswordField(
                        value = uiState.confirmPassword,
                        onValueChange = onConfirmPasswordChanged,
                        label = stringResource(R.string.register_confirm_password_label),
                        errorMessage = uiState.confirmPasswordError?.asString(),
                        enabled = !uiState.isLoading,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onSubmitRegister()
                            },
                        ),
                        passwordVisible = uiState.confirmPasswordVisible,
                        onToggleVisibility = onToggleConfirmPasswordVisibility,
                    )

                    Spacer(modifier = Modifier.height(spacing.md))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(
                                enabled = !uiState.isLoading,
                                role = Role.Checkbox,
                                onClick = { onTermsAcceptedChanged(!uiState.termsAccepted) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = uiState.termsAccepted,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.primary,
                                uncheckedColor = if (uiState.termsError != null) colors.error else colors.outline,
                                checkmarkColor = colors.onPrimary,
                            ),
                        )
                        Text(
                            text = stringResource(R.string.register_terms_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = spacing.sm),
                        )
                    }

                    if (uiState.termsError != null) {
                        Text(
                            text = uiState.termsError.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            modifier = Modifier.padding(start = spacing.md, top = spacing.xs),
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.lg))

                    ChessmanButton(
                        text = stringResource(R.string.register_button),
                        onClick = {
                            focusManager.clearFocus()
                            onSubmitRegister()
                        },
                        isLoading = uiState.isLoading,
                    )
                }

                if (uiState.authError != null) {
                    Spacer(modifier = Modifier.height(spacing.lg))
                    ChessmanErrorState(
                        title = stringResource(R.string.auth_error_title),
                        message = uiState.authError.asString(),
                    )
                }

                if (uiState.backendUnavailable) {
                    Spacer(modifier = Modifier.height(spacing.lg))
                    ChessmanErrorState(
                        title = stringResource(R.string.auth_backend_unavailable_title),
                        message = stringResource(R.string.auth_backend_unavailable_message),
                        retryLabel = stringResource(R.string.login_guest_button),
                        onRetry = onContinueAsGuest,
                    )
                }

                Spacer(modifier = Modifier.height(spacing.md))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.register_have_account_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    TextButton(
                        onClick = onNavigateBack,
                        enabled = !uiState.isLoading,
                    ) {
                        Text(
                            text = stringResource(R.string.register_login_link),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                }
            }
        }
    }
}
