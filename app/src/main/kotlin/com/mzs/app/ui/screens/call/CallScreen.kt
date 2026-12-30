package com.mzs.app.ui.screens.call

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.data.media.CallUiState
import com.mzs.app.domain.model.CallPhase
import com.mzs.app.domain.model.CallQualityLevel
import com.mzs.app.domain.model.CallType
import com.mzs.app.domain.util.CallTimerFormatter
import com.mzs.app.ui.components.PartnerAvatar
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsOnline
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import kotlin.math.roundToInt

@Composable
fun CallScreen(
    initialCallType: CallType,
    autoStartCall: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CallViewModel = hiltViewModel(),
) {
    val state by viewModel.callState.collectAsStateWithLifecycle()
    val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()
    val room by viewModel.room.collectAsStateWithLifecycle()
    val localParticipant by viewModel.localParticipant.collectAsStateWithLifecycle()
    val remoteParticipant by viewModel.remoteParticipant.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    val canEnterPip = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    fun hasPerm(perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    val activeCallType = if (state.isCallInProgress || state.phase == CallPhase.INCOMING_RINGING) {
        state.callType
    } else {
        initialCallType
    }
    val isVideo = activeCallType == CallType.VIDEO

    var needsMic by remember { mutableStateOf(!hasPerm(Manifest.permission.RECORD_AUDIO)) }
    var needsCamera by remember { mutableStateOf(isVideo && !hasPerm(Manifest.permission.CAMERA)) }
    var needsNotifications by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !hasPerm(Manifest.permission.POST_NOTIFICATIONS),
        )
    }
    var didTriggerStart by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        needsMic = !hasPerm(Manifest.permission.RECORD_AUDIO)
        needsCamera = isVideo && !hasPerm(Manifest.permission.CAMERA)
        needsNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPerm(Manifest.permission.POST_NOTIFICATIONS)
    }

    val allRequiredGranted = !needsMic && (!isVideo || !needsCamera)

    LaunchedEffect(allRequiredGranted, autoStartCall, state.phase) {
        if (allRequiredGranted && autoStartCall && !didTriggerStart && state.phase == CallPhase.IDLE) {
            didTriggerStart = true
            viewModel.startOutgoingCall(initialCallType)
        }
    }

    // Dismiss screen automatically after call ends gracefully
    LaunchedEffect(state.phase) {
        if (state.phase == CallPhase.ENDED && state.errorMessage == null) {
            kotlinx.coroutines.delay(900L)
            onDismiss()
        }
    }

    fun enterPip() {
        if (!canEnterPip || activity == null) {
            onDismiss()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(9, 16))
                .build()
            val entered = runCatching { activity.enterPictureInPictureMode(params) }.getOrDefault(false)
            if (!entered) onDismiss()
        } else {
            onDismiss()
        }
    }

    BackHandler {
        if (state.isCallInProgress && canEnterPip) {
            enterPip()
        } else {
            onDismiss()
        }
    }

    if (!allRequiredGranted && !isInPipMode) {
        CallPermissionScreen(
            isVideoCall = isVideo,
            needsCamera = needsCamera,
            needsMic = needsMic,
            needsNotifications = needsNotifications,
            onAllowClick = {
                val req = buildList {
                    if (needsMic) add(Manifest.permission.RECORD_AUDIO)
                    if (isVideo && needsCamera) add(Manifest.permission.CAMERA)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && needsNotifications) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (req.isNotEmpty()) {
                    permLauncher.launch(req.toTypedArray())
                }
            },
            onCancelClick = onDismiss,
            modifier = modifier,
        )
        return
    }

    CallScreenContent(
        state = state,
        isInPipMode = isInPipMode,
        canEnterPip = canEnterPip,
        partnerVideo = {
            if (state.callType == CallType.VIDEO && state.isPartnerCameraOn) {
                LiveKitParticipantVideo(
                    room = room,
                    participant = remoteParticipant,
                    mirror = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        selfVideo = {
            if (state.callType == CallType.VIDEO && state.isCameraEnabled) {
                LiveKitParticipantVideo(
                    room = room,
                    participant = localParticipant,
                    mirror = state.isFrontCamera,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        onMinimizeToPip = ::enterPip,
        onToggleMic = viewModel::toggleMicMute,
        onToggleCamera = viewModel::toggleCamera,
        onFlipCamera = viewModel::flipCamera,
        onToggleSpeaker = viewModel::toggleSpeaker,
        onEndCall = {
            viewModel.endCall()
            onDismiss()
        },
        modifier = modifier,
    )
}

@Composable
fun CallScreenContent(
    state: CallUiState,
    isInPipMode: Boolean,
    canEnterPip: Boolean,
    partnerVideo: @Composable () -> Unit,
    selfVideo: @Composable () -> Unit,
    onMinimizeToPip: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        // Ambient background when voice-only or partner camera is off
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.35f),
                    radius = size.minDimension * 0.85f,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.35f),
                radius = size.minDimension * 0.85f,
            )
        }

        // Fullscreen partner video or avatar fallback
        if (state.callType == CallType.VIDEO && state.isPartnerCameraOn) {
            partnerVideo()
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PartnerAvatar(
                    displayName = state.partnerName.ifBlank { "Partner" },
                    imageUrl = state.partnerAvatarUrl,
                    size = if (isInPipMode) 64.dp else 124.dp,
                    isOnline = state.isPartnerJoined,
                    showAccentRing = true,
                    cutoutColor = MzsBackground,
                )
                if (!isInPipMode) {
                    Spacer(modifier = Modifier.height(MzsSpacing.lg))
                    Text(
                        text = state.partnerName.ifBlank { "Partner" },
                        style = MaterialTheme.typography.headlineLarge,
                        color = MzsTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = statusTextForCall(state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MzsTextSecondary,
                    )
                }
            }
        }

        if (!isInPipMode) {
            // Top bar: PiP / Minimize, Partner & Timer, Connection Quality
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)),
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onMinimizeToPip) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = if (canEnterPip) "Picture in picture" else "Back",
                        tint = MzsTextPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(MzsSpacing.xs))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.partnerName.ifBlank { "Partner" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MzsTextPrimary,
                    )
                    Text(
                        text = if (state.phase == CallPhase.ACTIVE || state.phase == CallPhase.RECONNECTING) {
                            CallTimerFormatter.formatDuration(state.callDurationSeconds)
                        } else {
                            statusTextForCall(state)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MzsTextSecondary,
                    )
                }
                ConnectionQualityPill(quality = state.connectionQuality)
            }

            // Status / error banner
            val banner = state.errorMessage ?: state.bannerMessage
            if (!banner.isNullOrBlank() && state.phase != CallPhase.ACTIVE) {
                val isError = state.errorMessage != null || banner.contains("Poor") || banner.contains("left")
                Text(
                    text = banner,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isError) MzsError else MzsTextPrimary,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 68.dp)
                        .clip(CircleShape)
                        .background(if (isError) MzsErrorContainer else Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, if (isError) MzsError.copy(alpha = 0.5f) else MzsPrimary.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            // Small draggable self-view (video calls)
            if (state.callType == CallType.VIDEO) {
                val density = LocalDensity.current
                val selfW = with(density) { 104.dp.toPx() }
                val selfH = with(density) { 148.dp.toPx() }
                val margin = with(density) { 16.dp.toPx() }
                val maxX = (constraints.maxWidth - selfW - margin).coerceAtLeast(margin)
                val maxY = (constraints.maxHeight - selfH - with(density) { 126.dp.toPx() }).coerceAtLeast(margin)
                var posX by remember(maxX) { mutableFloatStateOf(maxX) }
                var posY by remember(maxY) { mutableFloatStateOf(maxY) }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                        .size(width = 104.dp, height = 148.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MzsSurfaceVariant)
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                        .pointerInput(maxX, maxY) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                posX = (posX + drag.x).coerceIn(margin, maxX)
                                posY = (posY + drag.y).coerceIn(with(density) { 80.dp.toPx() }, maxY)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isCameraEnabled) {
                        selfVideo()
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.VideocamOff,
                            contentDescription = "Camera off",
                            tint = MzsTextSecondary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // Bottom frosted control pill
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = MzsSpacing.xl, start = MzsSpacing.md, end = MzsSpacing.md)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CallControlButton(
                    icon = if (state.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (state.isMicMuted) "Unmute" else "Mute",
                    active = state.isMicMuted,
                    onClick = onToggleMic,
                )
                if (state.callType == CallType.VIDEO) {
                    CallControlButton(
                        icon = if (state.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        contentDescription = if (state.isCameraEnabled) "Turn camera off" else "Turn camera on",
                        active = !state.isCameraEnabled,
                        onClick = onToggleCamera,
                    )
                    CallControlButton(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = "Flip camera",
                        active = false,
                        onClick = onFlipCamera,
                    )
                }
                CallControlButton(
                    icon = if (state.isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Hearing,
                    contentDescription = "Toggle speaker",
                    active = state.isSpeakerOn,
                    onClick = onToggleSpeaker,
                )
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(MzsError)
                        .clickable(onClick = onEndCall),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "End call",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CallControlButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) MzsBackground else Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun ConnectionQualityPill(quality: CallQualityLevel) {
    val activeColor = when (quality) {
        CallQualityLevel.EXCELLENT, CallQualityLevel.GOOD -> MzsOnline
        CallQualityLevel.POOR -> MzsAccent
        CallQualityLevel.LOST -> MzsError
        CallQualityLevel.UNKNOWN -> MzsTextSecondary
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (bar in 1..4) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((4 + bar * 3).dp)
                    .clip(CircleShape)
                    .background(if (bar <= quality.bars) activeColor else Color.White.copy(alpha = 0.22f)),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = quality.label, style = MaterialTheme.typography.labelSmall, color = MzsTextPrimary)
    }
}

private fun statusTextForCall(state: CallUiState): String = when (state.phase) {
    CallPhase.OUTGOING_RINGING -> "Calling..."
    CallPhase.INCOMING_RINGING -> "Incoming call..."
    CallPhase.CONNECTING -> "Connecting..."
    CallPhase.RECONNECTING -> "Reconnecting..."
    CallPhase.ACTIVE -> if (state.isPartnerJoined) "Connected" else "Waiting for ${state.partnerName}..."
    CallPhase.ENDED -> state.bannerMessage ?: "Call ended"
    CallPhase.IDLE -> "Ready"
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 780)
@Composable
private fun CallScreenPreview() {
    MZSTheme {
        CallScreenContent(
            state = CallUiState(
                phase = CallPhase.ACTIVE,
                callType = CallType.VIDEO,
                partnerName = "Maya",
                isPartnerJoined = true,
                isPartnerCameraOn = false,
                isCameraEnabled = true,
                isSpeakerOn = true,
                callDurationSeconds = 252L,
                connectionQuality = CallQualityLevel.EXCELLENT,
            ),
            isInPipMode = false,
            canEnterPip = true,
            partnerVideo = {},
            selfVideo = {},
            onMinimizeToPip = {},
            onToggleMic = {},
            onToggleCamera = {},
            onFlipCamera = {},
            onToggleSpeaker = {},
            onEndCall = {},
        )
    }
}
