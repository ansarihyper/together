package com.mzs.app.ui.screens.movie

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.data.media.MoviePlayerState
import com.mzs.app.data.remote.MovieFileExtractor
import com.mzs.app.domain.model.MovieFileInfo
import com.mzs.app.domain.model.MovieMatchStatus
import com.mzs.app.domain.model.PartnerMovieFile
import com.mzs.app.domain.model.RecentMovie
import com.mzs.app.domain.util.MovieSyncMath
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsTopBar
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
import kotlinx.coroutines.launch

@Composable
fun MovieHubScreen(
    onBackClick: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MovieViewModel = hiltViewModel(),
) {
    val state by viewModel.playerState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val moviePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val file = MovieFileExtractor.extractAndPersistPermission(context, uri)
            viewModel.selectLocalMovie(file)
            onOpenPlayer()
        }
    }

    MovieHubContent(
        state = state,
        onBackClick = onBackClick,
        onPickLocalMovie = { moviePicker.launch(arrayOf("video/*")) },
        onResumeRecent = { recent ->
            viewModel.selectLocalMovie(
                file = MovieFileInfo(
                    uriString = recent.uriString,
                    fileName = recent.fileName,
                    fileSize = recent.fileSize,
                    durationMs = recent.durationMs,
                ),
                resumeFromMs = recent.lastPositionMs,
            )
            onOpenPlayer()
        },
        onRemoveRecent = viewModel::removeRecentMovie,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )
}

@Composable
fun MovieHubContent(
    state: MoviePlayerState,
    onBackClick: () -> Unit,
    onPickLocalMovie: () -> Unit,
    onResumeRecent: (RecentMovie) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.14f),
                    radius = size.minDimension * 0.72f,
                ),
                center = Offset(size.width * 0.22f, size.height * 0.14f),
                radius = size.minDimension * 0.72f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.78f),
                    radius = size.minDimension * 0.65f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.78f),
                radius = size.minDimension * 0.65f,
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MzsTextPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                MzsTopBar(
                    title = "Watch Movie",
                    subtitle = "Local files · synced controls only",
                    onBackClick = onBackClick,
                )
            },
        ) { innerPadding ->
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MzsAccent, strokeWidth = 3.dp)
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeWindowInsets(innerPadding),
                        contentPadding = PaddingValues(
                            start = MzsSpacing.screenHorizontal,
                            end = MzsSpacing.screenHorizontal,
                            top = innerPadding.calculateTopPadding() + MzsSpacing.md,
                            bottom = innerPadding.calculateBottomPadding() + MzsSpacing.xxl,
                        ),
                        verticalArrangement = Arrangement.spacedBy(MzsSpacing.lg),
                    ) {
                        if (state.isOffline) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(MzsRadii.field))
                                        .background(MzsErrorContainer)
                                        .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = MzsError,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(MzsSpacing.sm))
                                    Text(
                                        text = "Offline · you can still watch local movies",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MzsError,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MzsTextPrimary,
                                        modifier = Modifier.clickable(onClick = onRetry),
                                    )
                                }
                            }
                        }

                        // Partner active session banner
                        val partnerFile = state.partnerFile
                        if (partnerFile != null) {
                            item {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(MzsSpacing.lg),
                                ) {
                                    Text(
                                        text = "${state.partnerName.uppercase()} PICKED A MOVIE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MzsAccent,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = partnerFile.fileName,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${MovieSyncMath.formatFileSize(partnerFile.fileSize)} · ${MovieSyncMath.formatMovieTime(partnerFile.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MzsTextSecondary,
                                    )
                                    Spacer(modifier = Modifier.height(MzsSpacing.md))
                                    GradientButton(
                                        text = "Pick matching file",
                                        onClick = onPickLocalMovie,
                                        leadingIcon = Icons.Rounded.FolderOpen,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }

                        // Main picker hero card
                        item {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(MzsSpacing.xl),
                                onClick = onPickLocalMovie,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(MzsRadii.field))
                                            .background(MzsGradients.primaryDiagonal),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Movie,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(MzsSpacing.lg))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pick Local Movie",
                                            style = MaterialTheme.typography.headlineSmall,
                                        )
                                        Text(
                                            text = "No upload needed. Each phone plays its own copy in sync.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MzsTextSecondary,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(MzsSpacing.lg))
                                GradientButton(
                                    text = "Browse Device Files",
                                    onClick = onPickLocalMovie,
                                    leadingIcon = Icons.Rounded.FolderOpen,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        // Continue watching (local SQLite DB)
                        item {
                            Text(
                                text = "Continue watching",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        }

                        if (state.recentMovies.isEmpty()) {
                            item {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(MzsSpacing.xl),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Movie,
                                            contentDescription = null,
                                            tint = MzsPrimary,
                                            modifier = Modifier.size(34.dp),
                                        )
                                        Spacer(modifier = Modifier.height(MzsSpacing.sm))
                                        Text(
                                            text = "No recent movies yet",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Picked movies and your resume position are saved locally on this phone.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MzsTextSecondary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.recentMovies, key = { it.uriString }) { recent ->
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(MzsSpacing.md),
                                    onClick = { onResumeRecent(recent) },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MzsSurfaceVariant),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Resume",
                                                tint = MzsAccent,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = recent.fileName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${MovieSyncMath.formatMovieTime(recent.lastPositionMs)} / ${MovieSyncMath.formatMovieTime(recent.durationMs)} · ${MovieSyncMath.formatFileSize(recent.fileSize)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MzsTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            LinearProgressIndicator(
                                                progress = { recent.progressFraction },
                                                color = MzsAccent,
                                                trackColor = MzsSurfaceVariant,
                                                gapSize = 0.dp,
                                                drawStopIndicator = {},
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(CircleShape),
                                            )
                                        }
                                        IconButton(onClick = { onRemoveRecent(recent.uriString) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove from history",
                                                tint = MzsTextSecondary,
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
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 820)
@Composable
private fun MovieHubPreview() {
    MZSTheme {
        MovieHubContent(
            state = MoviePlayerState(
                partnerName = "Maya",
                partnerFile = PartnerMovieFile(
                    fileName = "Interstellar.2014.1080p.mkv",
                    fileSize = 2_450_000_000L,
                    durationMs = 10_140_000L,
                    selectedBy = "Maya",
                ),
                matchStatus = MovieMatchStatus.NONE,
                recentMovies = listOf(
                    RecentMovie(
                        uriString = "content://movie/1",
                        fileName = "Dune.Part.Two.1080p.mkv",
                        fileSize = 3_120_000_000L,
                        durationMs = 9_960_000L,
                        lastPositionMs = 4_200_000L,
                        lastPlayedAtMs = 1L,
                    ),
                ),
            ),
            onBackClick = {},
            onPickLocalMovie = {},
            onResumeRecent = {},
            onRemoveRecent = {},
            onRetry = {},
        )
    }
}
