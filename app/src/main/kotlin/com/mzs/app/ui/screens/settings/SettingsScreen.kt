package com.mzs.app.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomSheet
import com.mzs.app.ui.components.MzsTopBar
import com.mzs.app.ui.components.PartnerAvatar
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onLoggedOut: () -> Unit,
    onUnpaired: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.event) {
        when (uiState.event) {
            SettingsEvent.LoggedOut -> {
                viewModel.onEventHandled()
                onLoggedOut()
            }
            SettingsEvent.Unpaired -> {
                viewModel.onEventHandled()
                onUnpaired()
            }
            null -> Unit
        }
    }

    SettingsContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onRequestUnpair = { viewModel.setUnpairSheetVisible(true) },
        onRequestLogout = { viewModel.setLogoutSheetVisible(true) },
    )

    if (uiState.showUnpairSheet) {
        MzsBottomSheet(
            onDismissRequest = { viewModel.setUnpairSheetVisible(false) },
            title = "Unpair room?",
            subtitle = "This deletes the room and returns both of you to the Pair screen.",
        ) {
            GradientButton(
                text = "Unpair",
                onClick = viewModel::confirmUnpair,
                isLoading = uiState.isUnpairing,
                enabled = !uiState.isUnpairing,
                gradient = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFBE185D), Color(0xFFE11D48)),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            TextButton(
                onClick = { viewModel.setUnpairSheetVisible(false) },
                enabled = !uiState.isUnpairing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Keep room",
                    style = MaterialTheme.typography.labelLarge,
                    color = MzsTextSecondary,
                )
            }
        }
    }

    if (uiState.showLogoutSheet) {
        MzsBottomSheet(
            onDismissRequest = { viewModel.setLogoutSheetVisible(false) },
            title = "Log out?",
            subtitle = "You can sign back in anytime to rejoin your room.",
        ) {
            GradientButton(
                text = "Log Out",
                onClick = viewModel::confirmLogout,
                isLoading = uiState.isLoggingOut,
                enabled = !uiState.isLoggingOut,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            TextButton(
                onClick = { viewModel.setLogoutSheetVisible(false) },
                enabled = !uiState.isLoggingOut,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MzsTextSecondary,
                )
            }
        }
    }
}

@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    onBackClick: () -> Unit,
    onRequestUnpair: () -> Unit,
    onRequestLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MzsBackground,
        topBar = {
            MzsTopBar(
                title = "Settings",
                subtitle = "Account & pairing",
                onBackClick = onBackClick,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = MzsSpacing.screenHorizontal,
                    end = MzsSpacing.screenHorizontal,
                    top = innerPadding.calculateTopPadding() + MzsSpacing.lg,
                    bottom = innerPadding.calculateBottomPadding() + MzsSpacing.xxl,
                ),
            verticalArrangement = Arrangement.spacedBy(MzsSpacing.lg),
        ) {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = MzsSpacing.xxl),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MzsPrimary, strokeWidth = 3.dp)
                }
            } else {
                // Account Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xl),
                ) {
                    Text(
                        text = "ACCOUNT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PartnerAvatar(
                            displayName = uiState.displayName.ifBlank { "Member" },
                            imageUrl = uiState.avatarUrl,
                            size = 52.dp,
                            showAccentRing = true,
                            cutoutColor = MzsSurface,
                        )
                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.displayName.ifBlank { "Member" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MzsTextPrimary,
                            )
                            if (uiState.email.isNotBlank()) {
                                Text(
                                    text = uiState.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MzsTextSecondary,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(MzsSpacing.lg))
                    SettingsActionRow(
                        label = "Log Out",
                        subtitle = "End your current session on this device",
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        tint = MzsPrimary,
                        onClick = onRequestLogout,
                    )
                }

                // Pairing Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xl),
                ) {
                    Text(
                        text = "PAIRING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.md))
                    Text(
                        text = when {
                            !uiState.partnerName.isNullOrBlank() -> "Paired with ${uiState.partnerName}"
                            uiState.hasRoom -> "Waiting for partner"
                            else -> "Not paired"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MzsTextPrimary,
                    )
                    if (!uiState.roomCode.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                        Text(
                            text = "Room code: ${uiState.roomCode}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MzsTextSecondary,
                        )
                    }

                    if (uiState.hasRoom) {
                        Spacer(modifier = Modifier.height(MzsSpacing.lg))
                        SettingsActionRow(
                            label = "Unpair",
                            subtitle = "Disconnect and delete the current room",
                            icon = Icons.Rounded.LinkOff,
                            tint = MzsError,
                            onClick = onRequestUnpair,
                        )
                    }
                }

                AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MzsRadii.field))
                            .background(MzsErrorContainer)
                            .border(1.dp, MzsError.copy(alpha = 0.45f), RoundedCornerShape(MzsRadii.field))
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
                            text = uiState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MzsError,
                        )
                    }
                }

                Text(
                    text = "More settings coming in future phases.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsThemeTokens.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = MzsSpacing.xs),
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(MzsSurfaceVariant.copy(alpha = 0.65f))
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(MzsSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MzsTextSecondary,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun SettingsScreenPreview() {
    MZSTheme {
        SettingsContent(
            uiState = SettingsUiState(
                isLoading = false,
                displayName = "Alex",
                email = "alex@mzs.app",
                partnerName = "Maya",
                roomCode = "482917",
                hasRoom = true,
            ),
            onBackClick = {},
            onRequestUnpair = {},
            onRequestLogout = {},
        )
    }
}
