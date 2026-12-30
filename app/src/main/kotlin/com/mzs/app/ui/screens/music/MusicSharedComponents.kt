package com.mzs.app.ui.screens.music

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.mzs.app.domain.model.QueueItem
import com.mzs.app.domain.model.Song
import com.mzs.app.domain.util.MusicSyncMath
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomSheet
import com.mzs.app.ui.components.PartnerAvatar
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun AnimatedSoundWave(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = MzsAccent,
    maxHeight: Dp = 16.dp,
) {
    val transition = rememberInfiniteTransition(label = "soundWave")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3",
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4",
    )
    val factors = if (isPlaying) listOf(bar1, bar2, bar3, bar4) else listOf(0.28f, 0.42f, 0.28f, 0.36f)

    Row(
        modifier = modifier.height(maxHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
    ) {
        factors.forEach { f ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(maxHeight * f)
                    .clip(CircleShape)
                    .background(barColor),
            )
        }
    }
}

@Composable
fun ListeningTogetherPill(
    currentUserName: String,
    currentUserAvatarUrl: String?,
    partnerName: String,
    partnerAvatarUrl: String?,
    isPartnerOnline: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.36f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartnerAvatar(
            displayName = currentUserName.ifBlank { "You" },
            imageUrl = currentUserAvatarUrl,
            size = 28.dp,
            showAccentRing = true,
            cutoutColor = MzsBackground,
        )
        Spacer(modifier = Modifier.width(4.dp))
        PartnerAvatar(
            displayName = partnerName.ifBlank { "Partner" },
            imageUrl = partnerAvatarUrl,
            size = 28.dp,
            isOnline = isPartnerOnline,
            showOfflineDot = true,
            showAccentRing = isPartnerOnline,
            cutoutColor = MzsBackground,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (isPartnerOnline) "Listening together" else "Waiting for $partnerName",
            style = MaterialTheme.typography.labelMedium,
            color = MzsTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(8.dp))
        AnimatedSoundWave(isPlaying = isPlaying, maxHeight = 14.dp)
    }
}

@Composable
fun SongArtworkThumb(
    coverUrl: String?,
    title: String,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF4C1D95), Color(0xFF831843)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val fallback: @Composable () -> Unit = {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = title,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(size * 0.42f),
            )
        }
        if (!coverUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { fallback() },
                error = { fallback() },
            )
        } else {
            fallback()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<QueueItem>,
    currentSongId: String?,
    onDismiss: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onRemove: (String) -> Unit,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onBrowseLibrary: () -> Unit,
) {
    MzsBottomSheet(
        onDismissRequest = onDismiss,
        title = "Shared Queue",
        subtitle = if (queue.isEmpty()) "Nothing queued yet" else "${queue.size} track(s) in order",
    ) {
        if (queue.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MzsSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MzsPrimary,
                    modifier = Modifier.size(34.dp),
                )
                Spacer(modifier = Modifier.height(MzsSpacing.md))
                Text(
                    text = "Queue is empty",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.xs))
                Text(
                    text = "Add tracks from your shared library to play together.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.lg))
                GradientButton(
                    text = "Open Library",
                    onClick = {
                        onDismiss()
                        onBrowseLibrary()
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
            ) {
                itemsIndexed(
                    items = queue,
                    key = { _, item -> item.id },
                ) { index, item ->
                    val song = item.song ?: return@itemsIndexed
                    val isCurrent = song.id == currentSongId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MzsRadii.field))
                            .background(
                                if (isCurrent) MzsPrimary.copy(alpha = 0.16f) else MzsSurfaceVariant.copy(alpha = 0.65f),
                            )
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) MzsPrimary.copy(alpha = 0.5f) else MzsThemeTokens.colors.divider,
                                shape = RoundedCornerShape(MzsRadii.field),
                            )
                            .clickable { onPlaySong(song) }
                            .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SongArtworkThumb(
                            coverUrl = song.coverUrl,
                            title = song.title,
                            size = 44.dp,
                            cornerRadius = 10.dp,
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
                            Text(
                                text = "${song.artist} · ${MusicSyncMath.formatTrackTime(song.durationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onMove(index, index - 1) },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) MzsTextSecondary else MzsTextSecondary.copy(alpha = 0.25f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { onMove(index, index + 1) },
                            enabled = index < queue.lastIndex,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                tint = if (index < queue.lastIndex) MzsTextSecondary else MzsTextSecondary.copy(alpha = 0.25f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { onRemove(item.id) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove",
                                tint = MzsError,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
