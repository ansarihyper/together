package com.mzs.app.ui.screens.music

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.data.media.MusicPlayerState
import com.mzs.app.data.remote.AudioMetadataExtractor
import com.mzs.app.domain.model.Song
import com.mzs.app.domain.util.MusicSyncMath
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsTopBar
import com.mzs.app.ui.components.MzsTopBarIconButton
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens
import kotlinx.coroutines.launch

@Composable
fun MusicLibraryScreen(
    onBackClick: () -> Unit,
    onSongSelected: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MusicViewModel = hiltViewModel(),
) {
    val state by viewModel.playerState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { AudioMetadataExtractor.extract(context, uri) }
                .onSuccess { extracted -> viewModel.uploadSong(extracted) }
                .onFailure { err ->
                    viewModel.reportUploadError(err.message ?: "Could not read selected audio file.")
                }
        }
    }

    MusicLibraryContent(
        state = state,
        onBackClick = onBackClick,
        onUploadClick = { audioPicker.launch(arrayOf("audio/*")) },
        onPlaySong = { song ->
            viewModel.playSong(song)
            onSongSelected()
        },
        onAddToQueue = viewModel::addToQueue,
        onDeleteSong = viewModel::deleteSong,
        onDismissUploadError = viewModel::clearUploadError,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )
}

@Composable
fun MusicLibraryContent(
    state: MusicPlayerState,
    onBackClick: () -> Unit,
    onUploadClick: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onDeleteSong: (Song) -> Unit,
    onDismissUploadError: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MzsBackground,
        contentColor = MzsTextPrimary,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            MzsTopBar(
                title = "Music Library",
                subtitle = "${state.songs.size} shared tracks",
                onBackClick = onBackClick,
                actions = {
                    MzsTopBarIconButton(onClick = onUploadClick) {
                        Icon(
                            imageVector = Icons.Rounded.Upload,
                            contentDescription = "Upload song",
                            tint = MzsPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            AnimatedVisibility(visible = state.isUploading) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.sm),
                    contentPadding = PaddingValues(MzsSpacing.lg),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Uploading ${state.uploadingTitle.orEmpty()}...",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(MzsSpacing.sm))
                        Text(
                            text = "${(state.uploadProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MzsAccent,
                        )
                    }
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    LinearProgressIndicator(
                        progress = { state.uploadProgress.coerceIn(0f, 1f) },
                        color = MzsAccent,
                        trackColor = MzsSurfaceVariant,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                    )
                }
            }

            AnimatedVisibility(visible = !state.uploadError.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.xs)
                        .clip(RoundedCornerShape(MzsRadii.field))
                        .background(MzsErrorContainer)
                        .border(1.dp, MzsError.copy(alpha = 0.45f), RoundedCornerShape(MzsRadii.field))
                        .padding(start = MzsSpacing.md, end = MzsSpacing.xs, top = MzsSpacing.xs, bottom = MzsSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.uploadError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MzsError,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismissUploadError, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = MzsError,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MzsPrimary, strokeWidth = 3.dp)
                    }
                }

                state.errorMessage != null && state.songs.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = MzsSpacing.screenHorizontal),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(text = "Couldn't load library", style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.height(MzsSpacing.xs))
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MzsTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.lg))
                            GradientButton(text = "Retry", onClick = onRetry, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                state.songs.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = MzsSpacing.screenHorizontal),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(MzsSpacing.xxl),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MzsPrimary,
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.lg))
                                Text(
                                    text = "Your shared library is empty",
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.xs))
                                Text(
                                    text = "Upload an audio file from your phone. Title, artist, and cover art are extracted automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MzsTextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.xl))
                                GradientButton(
                                    text = "Upload Song",
                                    onClick = onUploadClick,
                                    leadingIcon = Icons.Rounded.Upload,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = MzsSpacing.screenHorizontal,
                            end = MzsSpacing.screenHorizontal,
                            top = MzsSpacing.md,
                            bottom = innerPadding.calculateBottomPadding() + MzsSpacing.xxl,
                        ),
                        verticalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
                    ) {
                        items(items = state.songs, key = { it.id }) { song ->
                            val isCurrent = state.currentSong?.id == song.id
                            val canDelete = song.uploadedBy == state.currentUserId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(MzsRadii.field))
                                    .background(
                                        if (isCurrent) MzsPrimary.copy(alpha = 0.16f) else MzsSurfaceVariant.copy(alpha = 0.55f),
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isCurrent) MzsPrimary.copy(alpha = 0.45f) else MzsThemeTokens.colors.divider,
                                        shape = RoundedCornerShape(MzsRadii.field),
                                    )
                                    .clickable { onPlaySong(song) }
                                    .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SongArtworkThumb(
                                    coverUrl = song.coverUrl,
                                    title = song.title,
                                    size = 52.dp,
                                    cornerRadius = 12.dp,
                                )
                                Spacer(modifier = Modifier.width(MzsSpacing.md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCurrent) MzsAccent else MzsTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${song.artist} · ${MusicSyncMath.formatTrackTime(song.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MzsTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isCurrent) {
                                    AnimatedSoundWave(
                                        isPlaying = state.isPlaying,
                                        maxHeight = 14.dp,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onAddToQueue(song) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = "Add to queue",
                                        tint = MzsPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (canDelete) {
                                    IconButton(
                                        onClick = { onDeleteSong(song) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete song",
                                            tint = MzsError,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 780)
@Composable
private fun MusicLibraryPreview() {
    MZSTheme {
        MusicLibraryContent(
            state = MusicPlayerState(
                currentUserId = "u1",
                songs = listOf(
                    Song("s1", "r1", "u1", "Particles", "Nothing But Thieves", audioPath = "a1", durationMs = 236_000L),
                    Song("s2", "r1", "u2", "Midnight City", "M83", audioPath = "a2", durationMs = 243_000L),
                ),
                currentSong = Song("s1", "r1", "u1", "Particles", "Nothing But Thieves", audioPath = "a1", durationMs = 236_000L),
                isPlaying = true,
                isUploading = true,
                uploadingTitle = "Starlight.mp3",
                uploadProgress = 0.62f,
            ),
            onBackClick = {},
            onUploadClick = {},
            onPlaySong = {},
            onAddToQueue = {},
            onDeleteSong = {},
            onDismissUploadError = {},
            onRetry = {},
        )
    }
}
