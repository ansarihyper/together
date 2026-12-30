package com.mzs.app.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.domain.model.RecentMovie
import com.mzs.app.domain.model.Song
import com.mzs.app.domain.util.MovieSyncMath
import com.mzs.app.domain.util.MusicSyncMath
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomNavReservedHeight
import com.mzs.app.ui.components.MzsBottomSheet
import com.mzs.app.ui.components.PartnerAvatar
import com.mzs.app.ui.screens.music.SongArtworkThumb
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsOffline
import com.mzs.app.ui.theme.MzsOnline
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onWatchMovieClick: () -> Unit,
    onListenMusicClick: () -> Unit,
    onChatClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onUnpaired: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMoviePlayer: () -> Unit = onWatchMovieClick,
    bottomBarPadding: Dp = MzsBottomNavReservedHeight,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshSilently()
        onPauseOrDispose { }
    }

    LaunchedEffect(uiState.isUnpairedRedirect) {
        if (uiState.isUnpairedRedirect) {
            viewModel.onUnpairedHandled()
            onUnpaired()
        }
    }

    HomeContent(
        uiState = uiState,
        bottomBarPadding = bottomBarPadding,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onOpenDetails = { viewModel.setSheetVisible(true) },
        onWatchMovieClick = onWatchMovieClick,
        onResumeMovieClick = { movie ->
            viewModel.resumeMovie(movie)
            onOpenMoviePlayer()
        },
        onListenMusicClick = onListenMusicClick,
        onSongClick = { song ->
            viewModel.playSong(song)
            onListenMusicClick()
        },
        onChatClick = onChatClick,
        onVideoCallClick = onVideoCallClick,
        modifier = modifier,
    )

    if (uiState.isSheetVisible) {
        MzsBottomSheet(
            onDismissRequest = { viewModel.setSheetVisible(false) },
            title = "Room Details",
            subtitle = "Synced live via Supabase Presence",
        ) {
            RoomDetailRow(label = "You", value = uiState.currentUserName.ifBlank { "Member" })
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            RoomDetailRow(label = "Partner", value = uiState.partnerName.ifBlank { "Partner" })
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            RoomDetailRow(
                label = "Status",
                value = if (uiState.isPartnerOnline) "Online" else uiState.partnerLastSeenLabel,
                dotColor = if (uiState.isPartnerOnline) MzsOnline else MzsOffline,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            RoomDetailRow(label = "Room code", value = uiState.roomCode.ifBlank { "------" })
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            RoomDetailRow(
                label = if (uiState.daysTogether == 1L) "Day together" else "Days together",
                value = uiState.daysTogether.toString(),
            )
            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            GradientButton(
                text = "Done",
                onClick = { viewModel.setSheetVisible(false) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    uiState: HomeUiState,
    bottomBarPadding: Dp,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenDetails: () -> Unit,
    onWatchMovieClick: () -> Unit,
    onResumeMovieClick: (RecentMovie) -> Unit = {},
    onListenMusicClick: () -> Unit,
    onSongClick: (Song) -> Unit = {},
    onChatClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pullState = rememberPullToRefreshState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        // Subtle ambient violet/pink glow behind header & hero cards
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.10f),
                    radius = size.minDimension * 0.85f,
                ),
                center = Offset(size.width * 0.16f, size.height * 0.10f),
                radius = size.minDimension * 0.85f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.30f),
                    radius = size.minDimension * 0.68f,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.30f),
                radius = size.minDimension * 0.68f,
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MzsTextPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
        ) { innerPadding ->
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(bottom = bottomBarPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MzsPrimary, strokeWidth = 3.dp)
                    }
                }

                uiState.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = MzsSpacing.screenHorizontal)
                            .padding(bottom = bottomBarPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(MzsSpacing.xl),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MzsError,
                                modifier = Modifier.size(30.dp),
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.md))
                            Text(
                                text = "Couldn't load Home",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.xs))
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MzsTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.xl))
                            GradientButton(
                                text = "Retry",
                                onClick = onRetry,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                else -> {
                    var contentVisible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        delay(40L)
                        contentVisible = true
                    }

                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        state = pullState,
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeWindowInsets(innerPadding),
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = pullState,
                                isRefreshing = uiState.isRefreshing,
                                containerColor = MzsSurfaceVariant,
                                color = MzsAccent,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding(),
                            )
                        },
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding() + MzsSpacing.md,
                                bottom = innerPadding.calculateBottomPadding() + bottomBarPadding + MzsSpacing.lg,
                            ),
                            verticalArrangement = Arrangement.spacedBy(MzsSpacing.xl),
                        ) {
                            // 1. Header: avatars with heart, partner name, online / last seen
                            item {
                                StaggeredEntrance(visible = contentVisible, delayMs = 0) {
                                    HomeCoupleHeader(
                                        currentUserName = uiState.currentUserName,
                                        currentUserAvatarUrl = uiState.currentUserAvatarUrl,
                                        partnerName = uiState.partnerName,
                                        partnerAvatarUrl = uiState.partnerAvatarUrl,
                                        isPartnerOnline = uiState.isPartnerOnline,
                                        partnerLastSeenLabel = uiState.partnerLastSeenLabel,
                                        roomCode = uiState.roomCode,
                                        onClick = onOpenDetails,
                                        modifier = Modifier.padding(horizontal = MzsSpacing.screenHorizontal),
                                    )
                                }
                            }

                            // 2. Time-of-day greeting
                            item {
                                StaggeredEntrance(visible = contentVisible, delayMs = 60) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = MzsSpacing.screenHorizontal),
                                    ) {
                                        Text(
                                            text = uiState.greeting.ifBlank { "Welcome back" },
                                            style = MaterialTheme.typography.displaySmall,
                                            color = MzsTextPrimary,
                                        )
                                        Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                                        Text(
                                            text = "Your private space together",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MzsTextSecondary,
                                        )
                                    }
                                }
                            }

                            // 3. Two big gradient glass cards: Watch Movie & Listen Music
                            item {
                                StaggeredEntrance(visible = contentVisible, delayMs = 120) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = MzsSpacing.screenHorizontal),
                                        horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
                                    ) {
                                        MediaHeroActionCard(
                                            title = "Watch Movie",
                                            subtitle = "Watch together",
                                            icon = Icons.Rounded.Movie,
                                            topColor = Color(0xFF7B1F56),
                                            bottomColor = Color(0xFF1F1035),
                                            glowColor = MzsAccent,
                                            onClick = onWatchMovieClick,
                                            modifier = Modifier.weight(1f),
                                        )
                                        MediaHeroActionCard(
                                            title = "Listen Music",
                                            subtitle = "Sync playlists",
                                            icon = Icons.Rounded.MusicNote,
                                            topColor = Color(0xFF4C2299),
                                            bottomColor = Color(0xFF160F33),
                                            glowColor = MzsPrimary,
                                            onClick = onListenMusicClick,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            // 4. Quick actions row: Chat (with unread badge & last message preview), Video Call
                            item {
                                StaggeredEntrance(visible = contentVisible, delayMs = 170) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = MzsSpacing.screenHorizontal),
                                        verticalArrangement = Arrangement.spacedBy(MzsSpacing.md),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
                                        ) {
                                            QuickActionPill(
                                                label = "Chat",
                                                icon = Icons.Rounded.ChatBubbleOutline,
                                                tint = MzsPrimary,
                                                badgeCount = uiState.unreadChatCount,
                                                onClick = onChatClick,
                                                modifier = Modifier.weight(1f),
                                            )
                                            QuickActionPill(
                                                label = "Video Call",
                                                icon = Icons.Rounded.Videocam,
                                                tint = MzsAccent,
                                                onClick = onVideoCallClick,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }

                                        if (!uiState.lastMessagePreview.isNullOrBlank()) {
                                            LastMessagePreviewStrip(
                                                partnerName = uiState.partnerName,
                                                preview = uiState.lastMessagePreview,
                                                unreadCount = uiState.unreadChatCount,
                                                onClick = onChatClick,
                                            )
                                        }
                                    }
                                }
                            }

                            // 5. Days-together counter card
                            item {
                                StaggeredEntrance(visible = contentVisible, delayMs = 220) {
                                    DaysTogetherCard(
                                        days = uiState.daysTogether,
                                        pairedSinceLabel = uiState.pairedSinceLabel,
                                        roomCode = uiState.roomCode,
                                        onClick = onOpenDetails,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = MzsSpacing.screenHorizontal),
                                    )
                                }
                            }

                            // 6. Continue watching (real recent movies from local DB or empty state)
                            item {
                                StaggeredEntrance(visible = contentVisible, delayMs = 270) {
                                    if (uiState.recentMovies.isNotEmpty()) {
                                        ContinueWatchingSection(
                                            movies = uiState.recentMovies,
                                            onMovieClick = onResumeMovieClick,
                                        )
                                    } else {
                                        EmptyMediaSection(
                                            title = "Continue watching",
                                            items = listOf(
                                                EmptySlotItem(
                                                    title = "Nothing playing yet",
                                                    subtitle = "Pick a local movie to sync",
                                                    icon = Icons.Rounded.Movie,
                                                    accent = MzsAccent,
                                                ),
                                                EmptySlotItem(
                                                    title = "Resume anytime",
                                                    subtitle = "Saved on this device",
                                                    icon = Icons.Rounded.PlayArrow,
                                                    accent = MzsPrimary,
                                                ),
                                            ),
                                            onCardClick = onWatchMovieClick,
                                        )
                                    }
                                }
                            }

                            // 7. Recently played together (real shared songs or empty state)
                            item {
                                StaggeredEntrance(visible = contentVisible, delayMs = 310) {
                                    if (uiState.recentSongs.isNotEmpty()) {
                                        RecentlyPlayedSongsSection(
                                            songs = uiState.recentSongs,
                                            onSongClick = onSongClick,
                                        )
                                    } else {
                                        EmptyMediaSection(
                                            title = "Recently played together",
                                            items = listOf(
                                                EmptySlotItem(
                                                    title = "No tracks yet",
                                                    subtitle = "Upload music to sync live",
                                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                                    accent = MzsPrimary,
                                                ),
                                                EmptySlotItem(
                                                    title = "Shared library",
                                                    subtitle = "Tap to open music player",
                                                    icon = Icons.Rounded.MusicNote,
                                                    accent = MzsAccent,
                                                ),
                                            ),
                                            onCardClick = onListenMusicClick,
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

@Composable
private fun StaggeredEntrance(
    visible: Boolean,
    delayMs: Int,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 420, delayMillis = delayMs, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = tween(durationMillis = 460, delayMillis = delayMs, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 4 },
            ),
    ) {
        content()
    }
}

@Composable
private fun HomeCoupleHeader(
    currentUserName: String,
    currentUserAvatarUrl: String?,
    partnerName: String,
    partnerAvatarUrl: String?,
    isPartnerOnline: Boolean,
    partnerLastSeenLabel: String,
    roomCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Side-by-side avatars with a small heart between them
        Row(verticalAlignment = Alignment.CenterVertically) {
            PartnerAvatar(
                displayName = currentUserName.ifBlank { "You" },
                imageUrl = currentUserAvatarUrl,
                size = 44.dp,
                showAccentRing = true,
                cutoutColor = MzsBackground,
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MzsSurface)
                    .border(1.dp, MzsThemeTokens.colors.divider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = MzsAccent,
                    modifier = Modifier.size(12.dp),
                )
            }
            PartnerAvatar(
                displayName = partnerName.ifBlank { "Partner" },
                imageUrl = partnerAvatarUrl,
                size = 44.dp,
                isOnline = isPartnerOnline,
                showOfflineDot = true,
                showAccentRing = isPartnerOnline,
                cutoutColor = MzsBackground,
            )
        }

        Spacer(modifier = Modifier.width(MzsSpacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = partnerName.ifBlank { "Partner" },
                style = MaterialTheme.typography.titleLarge,
                color = MzsTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isPartnerOnline) MzsOnline else MzsOffline),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPartnerOnline) "Online" else partnerLastSeenLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPartnerOnline) MzsOnline else MzsTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (roomCode.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MzsThemeTokens.colors.glassFillSubtle)
                    .border(1.dp, MzsThemeTokens.colors.divider, CircleShape)
                    .padding(horizontal = MzsSpacing.md, vertical = 6.dp),
            ) {
                Text(
                    text = roomCode,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        letterSpacing = 1.sp,
                    ),
                    color = MzsTextSecondary,
                )
            }
        }
    }
}

@Composable
private fun MediaHeroActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    glowColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.height(180.dp),
        shape = RoundedCornerShape(MzsRadii.card),
        contentPadding = PaddingValues(0.dp),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = listOf(topColor, bottomColor))),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.24f),
                        radius = size.minDimension * 0.78f,
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.24f),
                    radius = size.minDimension * 0.78f,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MzsGradients.artScrim),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(MzsSpacing.lg)
                    .size(44.dp)
                    .clip(RoundedCornerShape(MzsRadii.field))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(MzsRadii.field)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MzsTextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(MzsSpacing.lg),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MzsTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
) {
    GlassCard(
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(MzsRadii.pill),
        contentPadding = PaddingValues(horizontal = MzsSpacing.lg),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(MzsSpacing.sm))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MzsTextPrimary,
                maxLines = 1,
            )
            if (badgeCount > 0) {
                Spacer(modifier = Modifier.width(MzsSpacing.sm))
                Box(
                    modifier = Modifier
                        .height(20.dp)
                        .clip(CircleShape)
                        .background(MzsAccent)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun LastMessagePreviewStrip(
    partnerName: String,
    preview: String,
    unreadCount: Int,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MzsRadii.field),
        contentPadding = PaddingValues(horizontal = MzsSpacing.lg, vertical = MzsSpacing.md),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = null,
                tint = MzsPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(MzsSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (unreadCount > 0) "$unreadCount new from $partnerName" else "Last message",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unreadCount > 0) MzsAccent else MzsTextSecondary,
                )
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DaysTogetherCard(
    days: Long,
    pairedSinceLabel: String?,
    roomCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(MzsRadii.card),
        contentPadding = PaddingValues(0.dp),
        onClick = onClick,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MzsPrimary.copy(alpha = 0.25f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.25f),
                        radius = size.maxDimension * 0.65f,
                    ),
                    center = Offset(size.width * 0.90f, size.height * 0.25f),
                    radius = size.maxDimension * 0.65f,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MzsSpacing.xl, vertical = MzsSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MzsGradients.primaryDiagonal)
                            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MzsTextPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(MzsSpacing.lg))
                    Column {
                        Text(
                            text = "DAYS TOGETHER",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                            color = MzsTextSecondary,
                        )
                        Text(
                            text = if (days == 1L) "Day 1" else "$days days",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MzsTextPrimary,
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (!pairedSinceLabel.isNullOrBlank()) {
                        Text(
                            text = pairedSinceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MzsTextSecondary,
                        )
                    }
                    if (roomCode.isNotBlank()) {
                        Text(
                            text = "Room $roomCode",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MzsAccent,
                        )
                    }
                }
            }
        }
    }
}

private data class EmptySlotItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
)

@Composable
private fun ContinueWatchingSection(
    movies: List<RecentMovie>,
    onMovieClick: (RecentMovie) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MzsSpacing.md)) {
        Text(
            text = "Continue watching",
            style = MaterialTheme.typography.headlineMedium,
            color = MzsTextPrimary,
            modifier = Modifier.padding(horizontal = MzsSpacing.screenHorizontal),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = MzsSpacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
        ) {
            items(items = movies, key = { it.uriString }) { movie ->
                GlassCard(
                    modifier = Modifier
                        .width(268.dp)
                        .height(106.dp),
                    shape = RoundedCornerShape(MzsRadii.albumArt),
                    contentPadding = PaddingValues(MzsSpacing.md),
                    onClick = { onMovieClick(movie) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MzsAccent.copy(alpha = 0.16f))
                                .border(1.dp, MzsAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Resume movie",
                                tint = MzsAccent,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = movie.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MzsTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${MovieSyncMath.formatMovieTime(movie.lastPositionMs)} / ${MovieSyncMath.formatMovieTime(movie.durationMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MzsTextSecondary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { movie.progressFraction },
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
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentlyPlayedSongsSection(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MzsSpacing.md)) {
        Text(
            text = "Recently played together",
            style = MaterialTheme.typography.headlineMedium,
            color = MzsTextPrimary,
            modifier = Modifier.padding(horizontal = MzsSpacing.screenHorizontal),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = MzsSpacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
        ) {
            items(items = songs, key = { it.id }) { song ->
                GlassCard(
                    modifier = Modifier
                        .width(248.dp)
                        .height(96.dp),
                    shape = RoundedCornerShape(MzsRadii.albumArt),
                    contentPadding = PaddingValues(MzsSpacing.md),
                    onClick = { onSongClick(song) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SongArtworkThumb(
                            coverUrl = song.coverUrl,
                            title = song.title,
                            size = 64.dp,
                            cornerRadius = 14.dp,
                        )
                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MzsTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = MusicSyncMath.formatTrackTime(song.durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MzsAccent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMediaSection(
    title: String,
    items: List<EmptySlotItem>,
    onCardClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MzsSpacing.md)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MzsTextPrimary,
            modifier = Modifier.padding(horizontal = MzsSpacing.screenHorizontal),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = MzsSpacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
        ) {
            items(items) { item ->
                GlassCard(
                    modifier = Modifier
                        .width(262.dp)
                        .height(112.dp),
                    shape = RoundedCornerShape(MzsRadii.albumArt),
                    contentPadding = PaddingValues(MzsSpacing.lg),
                    onClick = onCardClick,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(MzsRadii.field))
                                .background(item.accent.copy(alpha = 0.16f))
                                .border(
                                    1.dp,
                                    item.accent.copy(alpha = 0.30f),
                                    RoundedCornerShape(MzsRadii.field),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = item.accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MzsTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomDetailRow(
    label: String,
    value: String,
    dotColor: Color? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(MzsSurfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field))
            .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MzsTextSecondary,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(modifier = Modifier.width(MzsSpacing.sm))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MzsTextPrimary,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 1060)
@Composable
private fun HomeScreenPreview() {
    MZSTheme {
        HomeContent(
            uiState = HomeUiState(
                isLoading = false,
                greeting = "Good evening, Alex",
                currentUserName = "Alex",
                partnerName = "Maya",
                partnerLastSeenLabel = "Last seen 5m ago",
                isPartnerOnline = true,
                roomCode = "482917",
                daysTogether = 42L,
                pairedSinceLabel = "Since Nov 19, 2026",
                lastMessagePreview = "Starting it right now! 🍿",
                unreadChatCount = 2,
            ),
            bottomBarPadding = MzsBottomNavReservedHeight,
            onRefresh = {},
            onRetry = {},
            onOpenDetails = {},
            onWatchMovieClick = {},
            onListenMusicClick = {},
            onChatClick = {},
            onVideoCallClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 1060)
@Composable
private fun HomeScreenWithSongsPreview() {
    MZSTheme {
        HomeContent(
            uiState = HomeUiState(
                isLoading = false,
                greeting = "Good evening, Alex",
                currentUserName = "Alex",
                partnerName = "Maya",
                partnerLastSeenLabel = "Last seen 5m ago",
                isPartnerOnline = true,
                roomCode = "482917",
                daysTogether = 42L,
                pairedSinceLabel = "Since Nov 19, 2026",
                lastMessagePreview = "Starting it right now! 🍿",
                unreadChatCount = 2,
                recentMovies = listOf(
                    RecentMovie(
                        uriString = "content://movie/1",
                        fileName = "Interstellar.2014.1080p.mkv",
                        fileSize = 2_450_000_000L,
                        durationMs = 10_140_000L,
                        lastPositionMs = 3_420_000L,
                        lastPlayedAtMs = 1L,
                    ),
                ),
                recentSongs = listOf(
                    Song("s1", "r1", "u1", "Particles", "Nothing But Thieves", audioPath = "a1", durationMs = 236_000L),
                    Song("s2", "r1", "u2", "Midnight City", "M83", audioPath = "a2", durationMs = 243_000L),
                ),
            ),
            bottomBarPadding = MzsBottomNavReservedHeight,
            onRefresh = {},
            onRetry = {},
            onOpenDetails = {},
            onWatchMovieClick = {},
            onListenMusicClick = {},
            onChatClick = {},
            onVideoCallClick = {},
        )
    }
}
