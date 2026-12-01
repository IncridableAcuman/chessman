package com.chessman.presentation.auth.login

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanErrorState
import com.chessman.core.designsystem.component.ChessmanOutlinedButton
import com.chessman.core.designsystem.component.ChessmanPasswordField
import com.chessman.core.designsystem.component.ChessmanTextField
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme

@Composable
fun LoginRoute(
    onNavigateToRegister: () -> Unit,
    onNavigateToHome: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                LoginEffect.NavigateToHome -> onNavigateToHome()
            }
        }
    }

    LoginScreen(
        uiState = uiState,
        onIdentifierChanged = viewModel::onIdentifierChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
        onRememberMeChanged = viewModel::onRememberMeChanged,
        onSubmitLogin = viewModel::onSubmitLogin,
        onContinueAsGuest = viewModel::onContinueAsGuest,
        onNavigateToRegister = onNavigateToRegister,
        onDismissBackendNotice = viewModel::onDismissBackendNotice,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    uiState: LoginUiState,
    onIdentifierChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onRememberMeChanged: (Boolean) -> Unit,
    onSubmitLogin: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onDismissBackendNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing
    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.xl, vertical = spacing.xl),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    imageVector = ChessmanIcons.BrandCrown,
                    contentDescription = stringResource(R.string.cd_brand_emblem),
                    colorFilter = ColorFilter.tint(colors.primary),
                    modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(spacing.md))
                Text(
                    text = stringResource(R.string.login_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = stringResource(R.string.login_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(spacing.xl))

                ChessmanCard {
                    ChessmanTextField(
                        value = uiState.identifier,
                        onValueChange = onIdentifierChanged,
                        label = stringResource(R.string.login_identifier_label),
                        placeholder = stringResource(R.string.login_identifier_placeholder),
                        leadingIcon = ChessmanIcons.Person,
                        errorMessage = uiState.identifierError?.asString(),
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
                        label = stringResource(R.string.login_password_label),
                        placeholder = stringResource(R.string.login_password_placeholder),
                        errorMessage = uiState.passwordError?.asString(),
                        enabled = !uiState.isLoading,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onSubmitLogin()
                            },
                        ),
                        passwordVisible = uiState.passwordVisible,
                        onToggleVisibility = onTogglePasswordVisibility,
                    )

                    Spacer(modifier = Modifier.height(spacing.sm))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .toggleable(
                                value = uiState.rememberMe,
                                enabled = !uiState.isLoading,
                                role = Role.Checkbox,
                                onValueChange = onRememberMeChanged,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = uiState.rememberMe,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.primary,
                                uncheckedColor = colors.outline,
                                checkmarkColor = colors.onPrimary,
                            ),
                        )
                        Text(
                            text = stringResource(R.string.login_remember_me),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = spacing.sm),
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.md))

                    ChessmanButton(
                        text = stringResource(R.string.login_button),
                        onClick = {
                            focusManager.clearFocus()
                            onSubmitLogin()
                        },
                        isLoading = uiState.isLoading,
                        leadingIcon = ChessmanIcons.Login,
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
                        onRetry = {
                            onDismissBackendNotice()
                            onContinueAsGuest()
                        },
                    )
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                HorizontalDivider(color = colors.outlineVariant)

                Spacer(modifier = Modifier.height(spacing.lg))

                ChessmanOutlinedButton(
                    text = stringResource(R.string.login_guest_button),
                    onClick = onContinueAsGuest,
                    enabled = !uiState.isLoading,
                    leadingIcon = ChessmanIcons.Account,
                )

                Spacer(modifier = Modifier.height(spacing.md))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.login_no_account_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    TextButton(
                        onClick = onNavigateToRegister,
                        enabled = !uiState.isLoading,
                    ) {
                        Text(
                            text = stringResource(R.string.login_register_link),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
                }
            }
        }
    }
}
