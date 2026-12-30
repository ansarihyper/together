package com.mzs.app.ui.screens.music

import android.os.Build
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import com.mzs.app.data.media.MusicPlayerState
import com.mzs.app.domain.model.RepeatModeState
import com.mzs.app.domain.model.Song
import com.mzs.app.domain.util.MusicSyncMath
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsTopBarIconButton
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun NowPlayingScreen(
    onBackClick: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MusicViewModel = hiltViewModel(),
) {
    val state by viewModel.playerState.collectAsStateWithLifecycle()
    val showQueue by viewModel.showQueueSheet.collectAsStateWithLifecycle()

    NowPlayingContent(
        state = state,
        onBackClick = onBackClick,
        onOpenLibrary = onOpenLibrary,
        onOpenQueue = { viewModel.setQueueSheetVisible(true) },
        onTogglePlayPause = viewModel::togglePlayPause,
        onSeekTo = viewModel::seekTo,
        onSkipNext = viewModel::skipNext,
        onSkipPrevious = viewModel::skipPrevious,
        onToggleShuffle = viewModel::toggleShuffle,
        onCycleRepeat = viewModel::cycleRepeatMode,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )

    if (showQueue) {
        QueueBottomSheet(
            queue = state.queue,
            currentSongId = state.currentSong?.id,
            onDismiss = { viewModel.setQueueSheetVisible(false) },
            onPlaySong = { song ->
                viewModel.playSong(song)
                viewModel.setQueueSheetVisible(false)
            },
            onRemove = viewModel::removeFromQueue,
            onMove = viewModel::moveQueueItem,
            onBrowseLibrary = onOpenLibrary,
        )
    }
}

@Composable
fun NowPlayingContent(
    state: MusicPlayerState,
    onBackClick: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenQueue: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = state.currentSong
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = state.durationMs.coerceAtLeast(song?.durationMs ?: 0L)
    val displayedPositionMs = if (isDraggingSlider && durationMs > 0L) {
        (dragFraction * durationMs).toLong()
    } else {
        state.positionMs
    }
    val sliderFraction = when {
        isDraggingSlider -> dragFraction
        durationMs > 0L -> (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        // Blurred album art atmospheric backdrop (API 31+ true blur; rich radial scrim on API 26–30)
        if (!song?.coverUrl.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SubcomposeAsyncImage(
                model = song.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MzsBackground.copy(alpha = 0.72f),
                                MzsBackground.copy(alpha = 0.84f),
                                MzsBackground.copy(alpha = 0.96f),
                            ),
                        ),
                    ),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MzsPrimary.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(size.width * 0.30f, size.height * 0.28f),
                        radius = size.minDimension * 0.85f,
                    ),
                    center = Offset(size.width * 0.30f, size.height * 0.28f),
                    radius = size.minDimension * 0.85f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MzsAccent.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.62f),
                        radius = size.minDimension * 0.72f,
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.62f),
                    radius = size.minDimension * 0.72f,
                )
            }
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
                    .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Minimal top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MzsTopBarIconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MzsTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                        color = MzsTextSecondary,
                    )

                    MzsTopBarIconButton(onClick = onOpenLibrary) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = "Music Library",
                            tint = MzsTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MzsSpacing.md))

                // Listening together indicator
                ListeningTogetherPill(
                    currentUserName = state.currentUserName,
                    currentUserAvatarUrl = state.currentUserAvatarUrl,
                    partnerName = state.partnerName,
                    partnerAvatarUrl = state.partnerAvatarUrl,
                    isPartnerOnline = state.isPartnerOnline,
                    isPlaying = state.isPlaying,
                )

                // Offline banner & live sync chip
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !state.syncChipText.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Text(
                            text = state.syncChipText.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MzsTextPrimary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MzsPrimary.copy(alpha = 0.28f))
                                .border(1.dp, MzsPrimary.copy(alpha = 0.55f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.syncChipText.isNullOrBlank() && state.isOffline,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MzsErrorContainer)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = MzsError,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Offline · cached songs still play",
                                style = MaterialTheme.typography.labelSmall,
                                color = MzsError,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(0.5f))

                when {
                    state.isLoading -> {
                        CircularProgressIndicator(color = MzsPrimary, strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    state.errorMessage != null && state.songs.isEmpty() && song == null -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(text = "Couldn't load music", style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.height(MzsSpacing.xs))
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MzsTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.lg))
                            GradientButton(text = "Retry", onClick = onRetry, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    song == null -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = MzsSpacing.lg),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape)
                                        .background(MzsGradients.primaryDiagonal),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = MzsTextPrimary,
                                        modifier = Modifier.size(40.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(MzsSpacing.xl))
                                Text(
                                    text = if (state.songs.isEmpty()) "No songs yet" else "Pick a track to play",
                                    style = MaterialTheme.typography.headlineMedium,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.xs))
                                Text(
                                    text = if (state.songs.isEmpty()) {
                                        "Upload a song in your shared library to start listening together."
                                    } else {
                                        "Open your library or queue to start synced playback."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MzsTextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.xl))
                                GradientButton(
                                    text = "Open Library",
                                    onClick = onOpenLibrary,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    else -> {
                        // Big rounded album art card (matching top-left reference)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .aspectRatio(1f)
                                .shadow(
                                    elevation = 28.dp,
                                    shape = RoundedCornerShape(28.dp),
                                    ambientColor = MzsPrimary.copy(alpha = 0.45f),
                                    spotColor = Color.Black.copy(alpha = 0.75f),
                                )
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF3B1B6E), Color(0xFF1A1330), Color(0xFF6B184B)),
                                    ),
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(28.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            val artFallback: @Composable () -> Unit = {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = song.title,
                                    tint = Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.size(96.dp),
                                )
                            }
                            if (!song.coverUrl.isNullOrBlank()) {
                                SubcomposeAsyncImage(
                                    model = song.coverUrl,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    loading = { artFallback() },
                                    error = { artFallback() },
                                )
                            } else {
                                artFallback()
                            }
                        }

                        Spacer(modifier = Modifier.weight(0.7f))

                        // Title & artist
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        ) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MzsTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MzsTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.height(MzsSpacing.md))

                        // Minimal thin seekbar matching dark premium aesthetic
                        MinimalSeekBar(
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
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = MusicSyncMath.formatTrackTime(displayedPositionMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MzsTextSecondary,
                            )
                            Text(
                                text = MusicSyncMath.formatTrackTime(durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MzsTextSecondary,
                            )
                        }

                        Spacer(modifier = Modifier.height(MzsSpacing.lg))

                        // Minimal playback controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(onClick = onToggleShuffle) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = if (state.shuffleEnabled) MzsAccent else MzsTextSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            IconButton(onClick = onSkipPrevious, modifier = Modifier.size(52.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = MzsTextPrimary,
                                    modifier = Modifier.size(34.dp),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .shadow(
                                        elevation = 18.dp,
                                        shape = CircleShape,
                                        ambientColor = MzsPrimary.copy(alpha = 0.55f),
                                        spotColor = MzsAccent.copy(alpha = 0.45f),
                                    )
                                    .clip(CircleShape)
                                    .background(MzsGradients.primaryDiagonal)
                                    .clickable(role = Role.Button, onClick = onTogglePlayPause),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.isBuffering) {
                                    CircularProgressIndicator(
                                        color = MzsTextPrimary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(26.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                                        tint = MzsTextPrimary,
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }

                            IconButton(onClick = onSkipNext, modifier = Modifier.size(52.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = MzsTextPrimary,
                                    modifier = Modifier.size(34.dp),
                                )
                            }

                            IconButton(onClick = onCycleRepeat) {
                                Icon(
                                    imageVector = if (state.repeatMode == RepeatModeState.ONE) {
                                        Icons.Rounded.RepeatOne
                                    } else {
                                        Icons.Rounded.Repeat
                                    },
                                    contentDescription = "Repeat",
                                    tint = if (state.repeatMode != RepeatModeState.OFF) MzsAccent else MzsTextSecondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(MzsSpacing.lg))

                        // Bottom Queue & Library shortcuts
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MzsThemeTokens.colors.glassFillSubtle)
                                    .border(1.dp, MzsThemeTokens.colors.divider, CircleShape)
                                    .clickable(onClick = onOpenQueue)
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MzsPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Queue (${state.queue.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MzsTextPrimary,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MzsThemeTokens.colors.glassFillSubtle)
                                    .border(1.dp, MzsThemeTokens.colors.divider, CircleShape)
                                    .clickable(onClick = onOpenLibrary)
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    tint = MzsAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Library (${state.songs.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MzsTextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MinimalSeekBar(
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
                    .shadow(elevation = 4.dp, shape = CircleShape, ambientColor = MzsPrimary)
                    .clip(CircleShape)
                    .background(MzsTextPrimary),
            )
        },
        track = { sliderState ->
            val progress = sliderState.value.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(MzsPrimary, MzsAccent),
                                ),
                            ),
                    )
                }
            }
        },
        colors = SliderDefaults.colors(
            thumbColor = MzsTextPrimary,
            activeTrackColor = MzsPrimary,
            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
        ),
        modifier = modifier.height(28.dp),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 860)
@Composable
private fun NowPlayingPreview() {
    MZSTheme {
        NowPlayingContent(
            state = MusicPlayerState(
                currentUserName = "Alex",
                partnerName = "Maya",
                isPartnerOnline = true,
                currentSong = Song(
                    id = "s1",
                    roomId = "r1",
                    uploadedBy = "u1",
                    title = "Particles",
                    artist = "Nothing But Thieves",
                    audioPath = "audio/s1.mp3",
                    durationMs = 236_000L,
                ),
                isPlaying = true,
                positionMs = 64_000L,
                durationMs = 236_000L,
                syncChipText = "Partner changed the song",
            ),
            onBackClick = {},
            onOpenLibrary = {},
            onOpenQueue = {},
            onTogglePlayPause = {},
            onSeekTo = {},
            onSkipNext = {},
            onSkipPrevious = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onRetry = {},
        )
    }
}
