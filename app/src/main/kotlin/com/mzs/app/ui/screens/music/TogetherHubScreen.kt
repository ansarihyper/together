package com.mzs.app.ui.screens.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomNavReservedHeight
import com.mzs.app.ui.components.MzsTopBar
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun TogetherHubScreen(
    onOpenNowPlaying: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWatchMovie: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBarPadding: Dp = MzsBottomNavReservedHeight,
    viewModel: MusicViewModel = hiltViewModel(),
) {
    val state by viewModel.playerState.collectAsStateWithLifecycle()
    val showQueue by viewModel.showQueueSheet.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.2f),
                    radius = size.minDimension * 0.78f,
                ),
                center = Offset(size.width * 0.2f, size.height * 0.2f),
                radius = size.minDimension * 0.78f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.7f),
                    radius = size.minDimension * 0.65f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.7f),
                radius = size.minDimension * 0.65f,
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MzsTextPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                MzsTopBar(
                    title = "Together",
                    subtitle = "Synced music & media",
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(innerPadding),
                contentPadding = PaddingValues(
                    start = MzsSpacing.screenHorizontal,
                    end = MzsSpacing.screenHorizontal,
                    top = innerPadding.calculateTopPadding() + MzsSpacing.md,
                    bottom = innerPadding.calculateBottomPadding() + bottomBarPadding + MzsSpacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(MzsSpacing.lg),
            ) {
                // Active music player card
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(MzsSpacing.xl),
                        onClick = onOpenNowPlaying,
                    ) {
                        ListeningTogetherPill(
                            currentUserName = state.currentUserName,
                            currentUserAvatarUrl = state.currentUserAvatarUrl,
                            partnerName = state.partnerName,
                            partnerAvatarUrl = state.partnerAvatarUrl,
                            isPartnerOnline = state.isPartnerOnline,
                            isPlaying = state.isPlaying,
                        )

                        Spacer(modifier = Modifier.height(MzsSpacing.lg))

                        val song = state.currentSong
                        if (song != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SongArtworkThumb(
                                    coverUrl = song.coverUrl,
                                    title = song.title,
                                    size = 64.dp,
                                    cornerRadius = 16.dp,
                                )
                                Spacer(modifier = Modifier.width(MzsSpacing.md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = song.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MzsTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = viewModel::togglePlayPause) {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play or pause",
                                        tint = MzsTextPrimary,
                                    )
                                }
                                IconButton(onClick = viewModel::skipNext) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Next track",
                                        tint = MzsTextPrimary,
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Synced Music Player",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.xs))
                            Text(
                                text = "Listen to uploaded tracks in real-time sync with ${state.partnerName}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MzsTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.lg))
                            GradientButton(
                                text = "Open Player",
                                onClick = onOpenNowPlaying,
                                leadingIcon = Icons.Rounded.MusicNote,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Library & Queue row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
                    ) {
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(MzsSpacing.lg),
                            onClick = onOpenLibrary,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(MzsRadii.field))
                                    .background(MzsGradients.primaryDiagonal),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    tint = MzsTextPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(MzsSpacing.md))
                            Text(text = "Library", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${state.songs.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsTextSecondary,
                            )
                        }

                        GlassCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(MzsSpacing.lg),
                            onClick = { viewModel.setQueueSheetVisible(true) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(MzsRadii.field))
                                    .background(MzsSurfaceVariant)
                                    .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MzsAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(MzsSpacing.md))
                            Text(text = "Queue", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${state.queue.size} up next",
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsTextSecondary,
                            )
                        }
                    }
                }

                // Movie teaser (upcoming phase only — no movie player built yet)
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(MzsSpacing.xl),
                        onClick = onOpenWatchMovie,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MzsAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Movie,
                                    contentDescription = null,
                                    tint = MzsAccent,
                                )
                            }
                            Spacer(modifier = Modifier.width(MzsSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Watch Movie", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Local files · synced playback",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MzsTextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQueue) {
        QueueBottomSheet(
            queue = state.queue,
            currentSongId = state.currentSong?.id,
            onDismiss = { viewModel.setQueueSheetVisible(false) },
            onPlaySong = { song ->
                viewModel.playSong(song)
                viewModel.setQueueSheetVisible(false)
                onOpenNowPlaying()
            },
            onRemove = viewModel::removeFromQueue,
            onMove = viewModel::moveQueueItem,
            onBrowseLibrary = onOpenLibrary,
        )
    }
}
