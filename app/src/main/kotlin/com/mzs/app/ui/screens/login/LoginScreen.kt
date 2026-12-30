package com.mzs.app.ui.screens.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsTextField
import com.mzs.app.ui.screens.splash.MzsBrandMark
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun LoginScreen(
    onAuthenticated: (isPaired: Boolean) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.authenticatedIsPaired) {
        val paired = uiState.authenticatedIsPaired ?: return@LaunchedEffect
        viewModel.onNavigationHandled()
        onAuthenticated(paired)
    }

    LoginContent(
        uiState = uiState,
        onModeChange = viewModel::onModeChange,
        onDisplayNameChange = viewModel::onDisplayNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSubmit = viewModel::onSubmit,
    )
}

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onModeChange: (AuthMode) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.minDimension * 0.85f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.14f),
                radius = size.minDimension * 0.85f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.82f),
                    radius = size.minDimension * 0.65f,
                ),
                center = Offset(size.width * 0.12f, size.height * 0.82f),
                radius = size.minDimension * 0.65f,
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MzsTextPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.xxl),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    MzsBrandMark(modifier = Modifier.size(56.dp))
                    Spacer(modifier = Modifier.height(MzsSpacing.xl))
                    Text(
                        text = if (uiState.mode == AuthMode.SignIn) {
                            "Welcome back"
                        } else {
                            "Create account"
                        },
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    Text(
                        text = if (uiState.mode == AuthMode.SignIn) {
                            "Sign in to reconnect with your partner."
                        } else {
                            "Set up your MZS profile and pair in seconds."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MzsTextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(MzsSpacing.xl))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xl),
                ) {
                    AuthModeToggle(
                        selectedMode = uiState.mode,
                        enabled = !uiState.isLoading,
                        onSelect = onModeChange,
                    )

                    Spacer(modifier = Modifier.height(MzsSpacing.xl))

                    AnimatedVisibility(visible = !uiState.confirmationSentToEmail.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = MzsSpacing.lg)
                                .clip(RoundedCornerShape(MzsRadii.field))
                                .background(MzsPrimary.copy(alpha = 0.16f))
                                .border(
                                    width = 1.dp,
                                    color = MzsPrimary.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(MzsRadii.field),
                                )
                                .padding(MzsSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MarkEmailRead,
                                contentDescription = null,
                                tint = MzsPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(MzsSpacing.md))
                            Text(
                                text = "Verification link sent to ${uiState.confirmationSentToEmail}. Confirm it, then sign in.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsTextPrimary,
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.mode == AuthMode.SignUp) {
                        Column {
                            MzsTextField(
                                value = uiState.displayName,
                                onValueChange = onDisplayNameChange,
                                label = "Display name",
                                placeholder = "How your partner sees you",
                                leadingIcon = Icons.Rounded.PersonOutline,
                                enabled = !uiState.isLoading,
                                isError = uiState.displayNameError != null,
                                supportingText = uiState.displayNameError,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.lg))
                        }
                    }

                    MzsTextField(
                        value = uiState.email,
                        onValueChange = onEmailChange,
                        label = "Email",
                        placeholder = "you@example.com",
                        leadingIcon = Icons.Rounded.MailOutline,
                        enabled = !uiState.isLoading,
                        isError = uiState.emailError != null,
                        supportingText = uiState.emailError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                    )

                    Spacer(modifier = Modifier.height(MzsSpacing.lg))

                    MzsTextField(
                        value = uiState.password,
                        onValueChange = onPasswordChange,
                        label = "Password",
                        placeholder = "Minimum 6 characters",
                        leadingIcon = Icons.Rounded.Lock,
                        isPassword = true,
                        enabled = !uiState.isLoading,
                        isError = uiState.passwordError != null,
                        supportingText = uiState.passwordError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onSubmit()
                            },
                        ),
                    )

                    AnimatedVisibility(visible = !uiState.generalError.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = MzsSpacing.lg)
                                .clip(RoundedCornerShape(MzsRadii.field))
                                .background(MzsErrorContainer)
                                .border(
                                    width = 1.dp,
                                    color = MzsError.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(MzsRadii.field),
                                )
                                .padding(MzsSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MzsError,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(MzsSpacing.sm))
                            Text(
                                text = uiState.generalError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsError,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(MzsSpacing.xl))

                    GradientButton(
                        text = if (uiState.mode == AuthMode.SignIn) "Sign In" else "Create Account",
                        onClick = {
                            focusManager.clearFocus()
                            onSubmit()
                        },
                        isLoading = uiState.isLoading,
                        enabled = !uiState.isLoading,
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(MzsSpacing.xl))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.isSupabaseConfigured) {
                                    MzsThemeTokens.colors.online
                                } else {
                                    MzsPrimary
                                },
                            ),
                    )
                    Spacer(modifier = Modifier.width(MzsSpacing.sm))
                    Text(
                        text = if (uiState.isSupabaseConfigured) {
                            "Connected · ${uiState.supabaseHostLabel}"
                        } else {
                            "Add SUPABASE_URL & SUPABASE_ANON_KEY to local.properties"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MzsTextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModeToggle(
    selectedMode: AuthMode,
    enabled: Boolean,
    onSelect: (AuthMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.pill))
            .background(MzsSurfaceVariant.copy(alpha = 0.72f))
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.pill))
            .padding(4.dp),
    ) {
        AuthModePill(
            text = "Sign In",
            selected = selectedMode == AuthMode.SignIn,
            enabled = enabled,
            onClick = { onSelect(AuthMode.SignIn) },
            modifier = Modifier.weight(1f),
        )
        AuthModePill(
            text = "Sign Up",
            selected = selectedMode == AuthMode.SignUp,
            enabled = enabled,
            onClick = { onSelect(AuthMode.SignUp) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AuthModePill(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgModifier = if (selected) {
        Modifier.background(MzsGradients.primaryHorizontal, RoundedCornerShape(MzsRadii.pill))
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(MzsRadii.pill))
            .then(bgModifier)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MzsTextPrimary else MzsTextSecondary,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun LoginScreenPreview() {
    MZSTheme {
        LoginContent(
            uiState = LoginUiState(
                mode = AuthMode.SignUp,
                displayName = "Alex",
                email = "alex@mzs.app",
                isSupabaseConfigured = true,
                supabaseHostLabel = "mzs-project.supabase.co",
            ),
            onModeChange = {},
            onDisplayNameChange = {},
            onEmailChange = {},
            onPasswordChange = {},
            onSubmit = {},
        )
    }
}
