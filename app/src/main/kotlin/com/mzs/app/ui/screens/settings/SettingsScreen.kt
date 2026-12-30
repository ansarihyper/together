package com.mzs.app.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.BuildConfig
import com.mzs.app.data.remote.AvatarImageEncoder
import com.mzs.app.domain.model.VideoQualityPreset
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomNavReservedHeight
import com.mzs.app.ui.components.MzsBottomSheet
import com.mzs.app.ui.components.MzsTextField
import com.mzs.app.ui.components.MzsTopBar
import com.mzs.app.ui.components.PartnerAvatar
import com.mzs.app.ui.screens.splash.MzsBrandMark
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsOnline
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onLoggedOut: () -> Unit,
    onUnpaired: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    bottomBarPadding: Dp = 0.dp,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val pickAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            runCatching {
                AvatarImageEncoder.encodeToJpegBytes(context, uri)
            }.onSuccess { bytes ->
                viewModel.onAvatarEncoded(bytes)
            }.onFailure { err ->
                viewModel.onAvatarPickError(err.message ?: "Could not process selected photo.")
            }
        }
    }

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

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    val needsNotifPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    SettingsContent(
        uiState = uiState,
        showBackButton = showBackButton,
        bottomBarPadding = bottomBarPadding,
        needsNotifPermission = needsNotifPermission,
        onRequestNotifPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onBackClick = onBackClick,
        onPickAvatar = {
            pickAvatarLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onDisplayNameChange = viewModel::onDisplayNameChange,
        onSaveDisplayName = viewModel::saveDisplayName,
        onToggleNotifyChat = viewModel::setNotifyChat,
        onToggleNotifyCalls = viewModel::setNotifyCalls,
        onToggleNotifyMedia = viewModel::setNotifyMedia,
        onSelectVideoQuality = viewModel::setVideoQuality,
        onToggleAutoDucking = viewModel::setAutoDuckingEnabled,
        onToggleHaptics = viewModel::setHapticsEnabled,
        onOpenAbout = { viewModel.setAboutSheetVisible(true) },
        onRequestUnpair = { viewModel.setUnpairSheetVisible(true) },
        onRequestLogout = { viewModel.setLogoutSheetVisible(true) },
        modifier = modifier,
    )

    if (uiState.showAboutSheet) {
        MzsBottomSheet(
            onDismissRequest = { viewModel.setAboutSheetVisible(false) },
            title = "About MZS",
            subtitle = "Watch. Listen. Together.",
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MzsBrandMark(modifier = Modifier.size(76.dp))
                Spacer(modifier = Modifier.height(MzsSpacing.md))
                Text(text = "MZS v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(MzsSpacing.xs))
                Text(
                    text = "A private space for two with real-time chat, synced music, local-file movie nights, and LiveKit calls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.md))
                Text(
                    text = "Privacy: Movies stay locally on each phone and are never uploaded.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MzsAccent,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.xl))
                GradientButton(
                    text = "Close",
                    onClick = { viewModel.setAboutSheetVisible(false) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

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
    showBackButton: Boolean,
    bottomBarPadding: Dp,
    onBackClick: () -> Unit,
    onPickAvatar: () -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onSaveDisplayName: () -> Unit,
    onRequestUnpair: () -> Unit,
    onRequestLogout: () -> Unit,
    modifier: Modifier = Modifier,
    needsNotifPermission: Boolean = false,
    onRequestNotifPermission: () -> Unit = {},
    onToggleNotifyChat: (Boolean) -> Unit = {},
    onToggleNotifyCalls: (Boolean) -> Unit = {},
    onToggleNotifyMedia: (Boolean) -> Unit = {},
    onSelectVideoQuality: (VideoQualityPreset) -> Unit = {},
    onToggleAutoDucking: (Boolean) -> Unit = {},
    onToggleHaptics: (Boolean) -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MzsBackground,
        contentColor = MzsTextPrimary,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            MzsTopBar(
                title = "Settings",
                subtitle = "Profile, notifications & sync",
                onBackClick = if (showBackButton) onBackClick else null,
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
                    top = innerPadding.calculateTopPadding() + MzsSpacing.md,
                    bottom = innerPadding.calculateBottomPadding() + bottomBarPadding + MzsSpacing.xl,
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
                // Status feedback banners
                AnimatedVisibility(visible = !uiState.successMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MzsRadii.field))
                            .background(MzsOnline.copy(alpha = 0.14f))
                            .border(1.dp, MzsOnline.copy(alpha = 0.4f), RoundedCornerShape(MzsRadii.field))
                            .padding(MzsSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            tint = MzsOnline,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(MzsSpacing.sm))
                        Text(
                            text = uiState.successMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MzsTextPrimary,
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

                // Profile Edit Card (Avatar upload + Display Name)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xl),
                ) {
                    Text(
                        text = "PROFILE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.lg))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clickable(
                                    enabled = !uiState.isUploadingAvatar,
                                    role = Role.Button,
                                    onClick = onPickAvatar,
                                ),
                        ) {
                            PartnerAvatar(
                                displayName = uiState.savedDisplayName.ifBlank { "Member" },
                                imageUrl = uiState.avatarUrl,
                                size = 76.dp,
                                showAccentRing = true,
                                cutoutColor = MzsSurface,
                            )
                            if (uiState.isUploadingAvatar) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = MzsTextPrimary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(28.dp)
                                        .background(MzsSurface, CircleShape)
                                        .padding(2.dp)
                                        .background(MzsGradients.primaryDiagonal, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Change avatar",
                                        tint = MzsTextPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(MzsSpacing.lg))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.savedDisplayName.ifBlank { "Member" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MzsTextPrimary,
                            )
                            if (uiState.email.isNotBlank()) {
                                Text(
                                    text = uiState.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MzsTextSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.height(MzsSpacing.xs))
                            Text(
                                text = if (uiState.isUploadingAvatar) "Uploading photo..." else "Tap avatar to change",
                                style = MaterialTheme.typography.labelSmall,
                                color = MzsPrimary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(MzsSpacing.xl))

                    MzsTextField(
                        value = uiState.editedDisplayName,
                        onValueChange = onDisplayNameChange,
                        label = "Display name",
                        placeholder = "Your display name",
                        leadingIcon = Icons.Rounded.PersonOutline,
                        enabled = !uiState.isSavingName,
                        isError = uiState.nameError != null,
                        supportingText = uiState.nameError,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                if (uiState.canSaveDisplayName) onSaveDisplayName()
                            },
                        ),
                    )

                    Spacer(modifier = Modifier.height(MzsSpacing.lg))

                    GradientButton(
                        text = "Save Name",
                        onClick = {
                            focusManager.clearFocus()
                            onSaveDisplayName()
                        },
                        enabled = uiState.canSaveDisplayName,
                        isLoading = uiState.isSavingName,
                        modifier = Modifier.fillMaxWidth(),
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

                // Notifications Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xl),
                ) {
                    Text(
                        text = "NOTIFICATIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.md))
                    if (needsNotifPermission) {
                        SettingsActionRow(
                            label = "Enable Android notifications",
                            subtitle = "Required on Android 13+ for calls & messages",
                            icon = Icons.Rounded.Notifications,
                            tint = MzsAccent,
                            onClick = onRequestNotifPermission,
                        )
                        Spacer(modifier = Modifier.height(MzsSpacing.md))
                    }
                    SettingsToggleRow(
                        label = "Chat messages",
                        subtitle = "Show replyable alerts when away from chat",
                        checked = uiState.notifyChat,
                        onCheckedChange = onToggleNotifyChat,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    SettingsToggleRow(
                        label = "Calls",
                        subtitle = "Incoming ringtone & missed call alerts",
                        checked = uiState.notifyCalls,
                        onCheckedChange = onToggleNotifyCalls,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    SettingsToggleRow(
                        label = "Movies & music",
                        subtitle = "When your partner starts watching or listening",
                        checked = uiState.notifyMedia,
                        onCheckedChange = onToggleNotifyMedia,
                    )
                }

                // Video Quality & Sync Settings Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xl),
                ) {
                    Text(
                        text = "CALLS & SYNC",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.md))
                    Text(
                        text = "Video call quality",
                        style = MaterialTheme.typography.titleSmall,
                        color = MzsTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.xs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
                    ) {
                        VideoQualityPreset.entries.forEach { preset ->
                            val selected = uiState.videoQuality == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(MzsRadii.pill))
                                    .background(if (selected) MzsPrimary.copy(alpha = 0.28f) else MzsSurfaceVariant)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) MzsAccent else MzsThemeTokens.colors.divider,
                                        shape = RoundedCornerShape(MzsRadii.pill),
                                    )
                                    .clickable { onSelectVideoQuality(preset) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else MzsTextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(MzsSpacing.md))
                    SettingsToggleRow(
                        label = "Movie audio ducking",
                        subtitle = "Lower movie volume slightly during calls",
                        checked = uiState.autoDuckingEnabled,
                        onCheckedChange = onToggleAutoDucking,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    SettingsToggleRow(
                        label = "Button haptics",
                        subtitle = "Subtle tactile feedback on actions",
                        checked = uiState.hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    Text(
                        text = "Sync tolerance: 300 ms (music) · 400 ms (movies)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsTextSecondary,
                    )
                }

                // Account & About Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xl),
                ) {
                    Text(
                        text = "ACCOUNT & ABOUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.md))
                    SettingsActionRow(
                        label = "About MZS",
                        subtitle = "Version ${BuildConfig.VERSION_NAME} · Watch. Listen. Together.",
                        icon = Icons.Rounded.Info,
                        tint = MzsAccent,
                        onClick = onOpenAbout,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    SettingsActionRow(
                        label = "Log Out",
                        subtitle = "End your current session & clear push token",
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        tint = MzsPrimary,
                        onClick = onRequestLogout,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(MzsSurfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field))
            .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.titleSmall, color = MzsTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MzsTextSecondary)
        }
        Spacer(modifier = Modifier.width(MzsSpacing.sm))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MzsAccent,
            ),
        )
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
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

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 1520)
@Composable
private fun SettingsScreenPreview() {
    MZSTheme {
        SettingsContent(
            uiState = SettingsUiState(
                isLoading = false,
                savedDisplayName = "Alex",
                editedDisplayName = "Alex",
                email = "alex@mzs.app",
                partnerName = "Maya",
                roomCode = "482917",
                hasRoom = true,
            ),
            showBackButton = false,
            bottomBarPadding = MzsBottomNavReservedHeight,
            onBackClick = {},
            onPickAvatar = {},
            onDisplayNameChange = {},
            onSaveDisplayName = {},
            onRequestUnpair = {},
            onRequestLogout = {},
        )
    }
}
