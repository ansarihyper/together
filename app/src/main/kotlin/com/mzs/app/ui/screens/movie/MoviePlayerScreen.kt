package com.mzs.app.ui.screens.movie

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.util.TypedValue
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.mzs.app.data.media.CallUiState
import com.mzs.app.data.media.MoviePlayerState
import com.mzs.app.data.remote.MovieFileExtractor
import com.mzs.app.domain.model.MovieAspectRatio
import com.mzs.app.domain.model.MovieFileInfo
import com.mzs.app.domain.model.MovieMatchStatus
import com.mzs.app.domain.util.CallTimerFormatter
import com.mzs.app.domain.util.MovieSyncMath
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.screens.call.CallViewModel
import com.mzs.app.ui.screens.call.LiveKitParticipantVideo
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun MoviePlayerScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MovieViewModel = hiltViewModel(),
    callViewModel: CallViewModel = hiltViewModel(),
) {
    val state by viewModel.playerState.collectAsStateWithLifecycle()
    val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()
    val callState by callViewModel.callState.collectAsStateWithLifecycle()
    val liveKitRoom by callViewModel.room.collectAsStateWithLifecycle()
    val remoteParticipant by callViewModel.remoteParticipant.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(callState.isCallInProgress) {
        viewModel.setCallActive(callState.isCallInProgress)
    }

    LaunchedEffect(callState.isCallInProgress, callState.isSomeoneSpeaking, state.duckingEnabled) {
        val shouldDuck = callState.isCallInProgress &&
            CallTimerFormatter.shouldDuckMovie(state.duckingEnabled, callState.isSomeoneSpeaking)
        viewModel.setAudioDuckingLevel(shouldDuck)
    }

    val canEnterPip = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    var isLandscape by remember { mutableStateOf(true) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showChatPanel by remember { mutableStateOf(false) }

    val moviePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val file = MovieFileExtractor.extractAndPersistPermission(context, uri)
            viewModel.selectLocalMovie(file)
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = MovieFileExtractor.resolveDisplayName(context, uri, fallback = "External Subtitle")
        viewModel.loadExternalSubtitle(uri, name)
    }

    // Immersive fullscreen + keep screen awake + orientation management (restored cleanly on exit)
    DisposableEffect(Unit) {
        viewModel.onPlayerResumed()
        viewModel.ensurePlayerAttached()
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        onDispose {
            viewModel.onPlayerExited()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(isLandscape) {
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    fun triggerPip() {
        if (!canEnterPip || activity == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            runCatching { activity.enterPictureInPictureMode(params) }
        }
    }

    BackHandler {
        when {
            showChatPanel -> showChatPanel = false
            else -> onBackClick()
        }
    }

    MoviePlayerContent(
        state = state,
        callState = callState,
        isInPipMode = isInPipMode,
        canEnterPip = canEnterPip,
        showChatPanel = showChatPanel,
        partnerCamContent = {
            if (callState.isCallInProgress && callState.isPartnerCameraOn) {
                LiveKitParticipantVideo(
                    room = liveKitRoom,
                    participant = remoteParticipant,
                    mirror = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        onToggleCallMute = callViewModel::toggleMicMute,
        onTogglePartnerCamSize = callViewModel::togglePartnerCamSize,
        onTogglePartnerCamHidden = callViewModel::setPartnerCamHiddenInMovie,
        videoSurface = { zoomScale ->
            val player = viewModel.exoPlayer
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        keepScreenOn = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    }
                },
                update = { pv ->
                    if (pv.player !== player) {
                        pv.player = player
                    }
                    pv.resizeMode = when (state.aspectRatio) {
                        MovieAspectRatio.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        MovieAspectRatio.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        MovieAspectRatio.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                    pv.subtitleView?.setFixedTextSize(
                        TypedValue.COMPLEX_UNIT_SP,
                        state.subtitleSize.sizeSp,
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale),
            )
        },
        onBackClick = onBackClick,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSeekTo = viewModel::seekTo,
        onSeekBy = viewModel::seekBy,
        onCycleAspectRatio = viewModel::cycleAspectRatio,
        onToggleRotate = { isLandscape = !isLandscape },
        onOpenAudioSheet = { showAudioSheet = true },
        onOpenSubtitleSheet = { showSubtitleSheet = true },
        onOpenSettingsSheet = { showSettingsSheet = true },
        onToggleChatPanel = { showChatPanel = !showChatPanel },
        onEnterPip = ::triggerPip,
        onPickFile = { moviePicker.launch(arrayOf("video/*")) },
        onSendReaction = viewModel::sendReaction,
        onAdjustBrightness = { deltaFraction ->
            val win = activity?.window ?: return@MoviePlayerContent 0.5f
            val attrs = win.attributes
            val current = if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
            val next = (current + deltaFraction).coerceIn(0.02f, 1.0f)
            attrs.screenBrightness = next
            win.attributes = attrs
            next
        },
        onAdjustVolume = { deltaFraction ->
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVol.toFloat()
            val next = (current + deltaFraction).coerceIn(0f, 1f)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (next * maxVol).roundToInt(), 0)
            next
        },
        modifier = modifier,
    )

    if (state.showMismatchWarning && state.selectedFile != null && state.partnerFile != null) {
        FileMismatchDialog(
            localFile = state.selectedFile!!,
            partnerFile = state.partnerFile!!,
            onContinueAnyway = viewModel::dismissMismatchAndContinue,
            onPickAnother = {
                viewModel.dismissMismatchWarningOnly()
                moviePicker.launch(arrayOf("video/*"))
            },
        )
    }

    if (showAudioSheet) {
        AudioTrackBottomSheet(
            tracks = state.audioTracks,
            onSelect = viewModel::selectAudioTrack,
            onDismiss = { showAudioSheet = false },
        )
    }

    if (showSubtitleSheet) {
        SubtitleBottomSheet(
            tracks = state.subtitleTracks,
            subtitlesDisabled = state.subtitlesDisabled,
            externalSubtitleName = state.externalSubtitleName,
            subtitleSize = state.subtitleSize,
            onDisable = viewModel::disableSubtitles,
            onSelectTrack = viewModel::selectSubtitleTrack,
            onLoadExternal = { subtitlePicker.launch(arrayOf("*/*")) },
            onSelectSize = viewModel::setSubtitleSize,
            onDismiss = { showSubtitleSheet = false },
        )
    }

    if (showSettingsSheet) {
        MovieSettingsBottomSheet(
            playbackSpeed = state.playbackSpeed,
            aspectRatio = state.aspectRatio,
            subtitleSize = state.subtitleSize,
            matchStatus = state.matchStatus,
            partnerName = state.partnerName,
            canEnterPip = canEnterPip,
            duckingEnabled = state.duckingEnabled,
            onToggleDucking = viewModel::setDuckingEnabled,
            onSelectSpeed = viewModel::setPlaybackSpeed,
            onSelectAspectRatio = viewModel::setAspectRatio,
            onSelectSubtitleSize = viewModel::setSubtitleSize,
            onEnterPip = ::triggerPip,
            onChangeFile = { moviePicker.launch(arrayOf("video/*")) },
            onDismiss = { showSettingsSheet = false },
        )
    }
}

@Composable
fun MoviePlayerContent(
    state: MoviePlayerState,
    isInPipMode: Boolean,
    canEnterPip: Boolean,
    showChatPanel: Boolean,
    videoSurface: @Composable (zoomScale: Float) -> Unit,
    onBackClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleRotate: () -> Unit,
    onOpenAudioSheet: () -> Unit,
    onOpenSubtitleSheet: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onToggleChatPanel: () -> Unit,
    onEnterPip: () -> Unit,
    onPickFile: () -> Unit,
    onSendReaction: (String) -> Unit,
    onAdjustBrightness: (Float) -> Float,
    onAdjustVolume: (Float) -> Float,
    modifier: Modifier = Modifier,
    callState: CallUiState = CallUiState(),
    partnerCamContent: @Composable () -> Unit = {},
    onToggleCallMute: () -> Unit = {},
    onTogglePartnerCamSize: () -> Unit = {},
    onTogglePartnerCamHidden: (Boolean) -> Unit = {},
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var doubleTapHint by remember { mutableStateOf<String?>(null) }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudFraction by remember { mutableFloatStateOf(0.5f) }
    var gestureHudIsBrightness by remember { mutableStateOf(true) }

    val durationMs = state.durationMs.coerceAtLeast(0L)
    val displayedPosMs = if (isDraggingSlider) (dragFraction * durationMs).toLong() else state.positionMs
    val sliderFraction = if (isDraggingSlider) {
        dragFraction
    } else if (durationMs > 0L) {
        (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    // Auto-hide controls after 3.5s while playing
    LaunchedEffect(controlsVisible, state.isPlaying, isDraggingSlider, showChatPanel, isLocked) {
        if (controlsVisible && state.isPlaying && !isDraggingSlider && !showChatPanel && !isLocked) {
            delay(3_500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(doubleTapHint) {
        if (doubleTapHint != null) {
            delay(650L)
            doubleTapHint = null
        }
    }

    LaunchedEffect(gestureHudLabel) {
        if (gestureHudLabel != null) {
            delay(900L)
            gestureHudLabel = null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Video surface with pinch-to-zoom, vertical swipe (brightness/volume), tap & double tap
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked) {
                    if (isLocked) return@pointerInput
                    awaitEachGesture {
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.size >= 2) {
                                val zoomChange = event.calculateZoom()
                                if (zoomChange != 1f) {
                                    zoomScale = (zoomScale * zoomChange).coerceIn(0.85f, 2.5f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .pointerInput(isLocked, showChatPanel) {
                    detectTapGestures(
                        onTap = {
                            if (!showChatPanel) {
                                controlsVisible = !controlsVisible
                            }
                        },
                        onDoubleTap = { offset ->
                            if (!isLocked) {
                                if (offset.x < widthPx / 2f) {
                                    onSeekBy(-10_000L)
                                    doubleTapHint = "« 10s"
                                } else {
                                    onSeekBy(10_000L)
                                    doubleTapHint = "10s »"
                                }
                            }
                        },
                    )
                }
                .pointerInput(isLocked) {
                    if (isLocked) return@pointerInput
                    var dragOnLeft = true
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            dragOnLeft = startOffset.x < widthPx / 2f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val delta = -dragAmount / (heightPx * 0.65f)
                            if (dragOnLeft) {
                                val next = onAdjustBrightness(delta)
                                gestureHudIsBrightness = true
                                gestureHudFraction = next
                                gestureHudLabel = "${(next * 100).roundToInt()}%"
                            } else {
                                val next = onAdjustVolume(delta)
                                gestureHudIsBrightness = false
                                gestureHudFraction = next
                                gestureHudLabel = "${(next * 100).roundToInt()}%"
                            }
                        },
                    )
                },
        ) {
            videoSurface(zoomScale)
        }

        // Empty state when no local movie file is selected
        if (state.selectedFile == null && !isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .safeDrawingPadding()
                    .padding(MzsSpacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(modifier = Modifier.width(340.dp)) {
                    Text(text = "No movie selected", style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pick your local copy of the movie to start synced playback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MzsTextSecondary,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.lg))
                    GradientButton(text = "Pick Movie File", onClick = onPickFile, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // All chrome hidden in PiP mode
        if (!isInPipMode) {
            // Floating emoji reactions across video
            FloatingEmojiLayer(emojis = state.floatingEmojis)

            // Live draggable partner video window when a call is active (or reserved slot otherwise)
            if (state.selectedFile != null && !isLocked && !showChatPanel) {
                DraggablePartnerCamSlot(
                    partnerName = state.partnerName,
                    isCallActive = callState.isCallInProgress,
                    isPartnerCameraOn = callState.isPartnerCameraOn,
                    isMicMuted = callState.isMicMuted,
                    camSize = callState.partnerCamSize,
                    isHidden = callState.isPartnerCamHiddenInMovie,
                    partnerVideoContent = partnerCamContent,
                    onToggleSize = onTogglePartnerCamSize,
                    onToggleMute = onToggleCallMute,
                    onToggleHidden = onTogglePartnerCamHidden,
                )
            }

            // Live sync / buffering / offline chip
            val chipMessage = when {
                state.isPartnerBuffering -> "Partner is buffering..."
                !state.syncChipText.isNullOrBlank() -> state.syncChipText
                state.matchStatus == MovieMatchStatus.WAITING_FOR_PARTNER && state.selectedFile != null ->
                    "Waiting for partner to pick the file"
                else -> null
            }
            AnimatedVisibility(
                visible = chipMessage != null || state.isOffline,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(top = 56.dp),
            ) {
                val offlineOnly = chipMessage == null && state.isOffline
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (offlineOnly) MzsErrorContainer else Color.Black.copy(alpha = 0.68f))
                        .border(
                            width = 1.dp,
                            color = if (offlineOnly) MzsError.copy(alpha = 0.5f) else MzsPrimary.copy(alpha = 0.55f),
                            shape = CircleShape,
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (offlineOnly) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MzsError,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = chipMessage ?: "Offline · local playback active",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (offlineOnly) MzsError else MzsTextPrimary,
                    )
                }
            }

            // Double-tap seek hint
            AnimatedVisibility(
                visible = doubleTapHint != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = doubleTapHint.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MzsTextPrimary,
                    )
                }
            }

            // Brightness / Volume gesture HUD
            AnimatedVisibility(
                visible = gestureHudLabel != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (gestureHudIsBrightness) Icons.Rounded.BrightnessHigh else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = MzsAccent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(gestureHudFraction.coerceIn(0f, 1f))
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MzsAccent),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = gestureHudLabel.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MzsTextPrimary,
                    )
                }
            }

            // Buffering indicator
            if (state.isLocalBuffering || state.isPartnerBuffering) {
                CircularProgressIndicator(
                    color = MzsAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp),
                )
            }

            // Lock pill when locked
            AnimatedVisibility(
                visible = isLocked && controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .safeDrawingPadding()
                    .padding(start = 20.dp),
            ) {
                IconButton(
                    onClick = { isLocked = false },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, MzsAccent.copy(alpha = 0.6f), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = "Unlock controls",
                        tint = MzsAccent,
                    )
                }
            }

            // Full MX-Player-style controls overlay
            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top scrim & bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                                ),
                            )
                            .safeDrawingPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MzsTextPrimary,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.selectedFile?.fileName ?: "Movie Player",
                                style = MaterialTheme.typography.titleMedium,
                                color = MzsTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subLabel = when (state.matchStatus) {
                                MovieMatchStatus.MATCHED -> "Synced with ${state.partnerName}"
                                MovieMatchStatus.MISMATCH -> "File mismatch warning"
                                MovieMatchStatus.WAITING_FOR_PARTNER -> "Waiting for ${state.partnerName}"
                                MovieMatchStatus.NONE -> "Local playback"
                            }
                            Text(
                                text = subLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.matchStatus == MovieMatchStatus.MISMATCH) MzsError else MzsTextSecondary,
                                maxLines = 1,
                            )
                        }
                        IconButton(onClick = onOpenAudioSheet) {
                            Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio track", tint = MzsTextPrimary)
                        }
                        IconButton(onClick = onOpenSubtitleSheet) {
                            Icon(Icons.Rounded.ClosedCaption, contentDescription = "Subtitles", tint = MzsTextPrimary)
                        }
                        IconButton(onClick = onToggleChatPanel) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "Chat overlay", tint = MzsAccent)
                        }
                        if (canEnterPip) {
                            IconButton(onClick = onEnterPip) {
                                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in picture", tint = MzsTextPrimary)
                            }
                        }
                        IconButton(onClick = onOpenSettingsSheet) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = MzsTextPrimary)
                        }
                    }

                    // Center controls: -10s, Play/Pause, +10s
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                .clickable { onSeekBy(-10_000L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10 seconds", tint = Color.White, modifier = Modifier.size(28.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .shadow(elevation = 16.dp, shape = CircleShape, ambientColor = MzsPrimary)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable(onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                .clickable { onSeekBy(10_000L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }

                    // Bottom scrim, seekbar, and tool row
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                                ),
                            )
                            .safeDrawingPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = MovieSyncMath.formatMovieTime(displayedPosMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MzsTextPrimary,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            MovieThinSeekBar(
                                fraction = sliderFraction,
                                onValueChange = {
                                    isDraggingSlider = true
                                    dragFraction = it
                                },
                                onValueChangeFinished = {
                                    isDraggingSlider = false
                                    if (durationMs > 0L) {
                                        onSeekTo((dragFraction * durationMs).toLong())
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = MovieSyncMath.formatMovieTime(durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MzsTextSecondary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Left: Lock, Aspect Ratio, Speed, Rotate
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BottomActionChip(
                                    icon = Icons.Rounded.Lock,
                                    label = "Lock",
                                    onClick = { isLocked = true },
                                )
                                BottomActionChip(
                                    icon = Icons.Rounded.AspectRatio,
                                    label = state.aspectRatio.label,
                                    onClick = onCycleAspectRatio,
                                )
                                BottomActionChip(
                                    icon = Icons.Rounded.Speed,
                                    label = MovieSyncMath.formatSpeed(state.playbackSpeed),
                                    onClick = onOpenSettingsSheet,
                                )
                                BottomActionChip(
                                    icon = Icons.Rounded.ScreenRotation,
                                    label = "Rotate",
                                    onClick = onToggleRotate,
                                )
                            }

                            // Right: quick floating emoji reactions
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf("❤️", "😂", "🔥", "🍿").forEach { emoji ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable { onSendReaction(emoji) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(text = emoji, fontSize = 16.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Translucent side-panel chat overlay reusing Phase 4
            AnimatedVisibility(
                visible = showChatPanel,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .safeDrawingPadding(),
            ) {
                MovieChatSidePanel(
                    onClose = onToggleChatPanel,
                    onQuickEmoji = onSendReaction,
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MovieThinSeekBar(
    fraction: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Slider(
        value = fraction.coerceIn(0f, 1f),
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = 0f..1f,
        thumb = {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        },
        track = { sliderState ->
            val progress = sliderState.value.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(MzsPrimary, MzsAccent))),
                    )
                }
            }
        },
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = MzsPrimary,
            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
        ),
        modifier = modifier.height(26.dp),
    )
}

@Composable
private fun BottomActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MzsTextPrimary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MzsTextPrimary,
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 820, heightDp = 390)
@Composable
private fun MoviePlayerPreview() {
    MZSTheme {
        MoviePlayerContent(
            state = MoviePlayerState(
                partnerName = "Maya",
                selectedFile = MovieFileInfo(
                    uriString = "content://movie/1",
                    fileName = "Interstellar.2014.1080p.mkv",
                    fileSize = 2_450_000_000L,
                    durationMs = 10_140_000L,
                ),
                matchStatus = MovieMatchStatus.MATCHED,
                isPlaying = true,
                positionMs = 3_420_000L,
                durationMs = 10_140_000L,
                playbackSpeed = 1.0f,
                aspectRatio = MovieAspectRatio.FIT,
                syncChipText = "Synced with Maya",
            ),
            isInPipMode = false,
            canEnterPip = true,
            showChatPanel = false,
            videoSurface = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1D1233), Color(0xFF0B0716), Color(0xFF33142C)),
                            ),
                        ),
                )
            },
            onBackClick = {},
            onTogglePlayPause = {},
            onSeekTo = {},
            onSeekBy = {},
            onCycleAspectRatio = {},
            onToggleRotate = {},
            onOpenAudioSheet = {},
            onOpenSubtitleSheet = {},
            onOpenSettingsSheet = {},
            onToggleChatPanel = {},
            onEnterPip = {},
            onPickFile = {},
            onSendReaction = {},
            onAdjustBrightness = { 0.5f },
            onAdjustVolume = { 0.5f },
        )
    }
}
