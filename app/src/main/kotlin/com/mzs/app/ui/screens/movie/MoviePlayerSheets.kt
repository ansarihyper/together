package com.mzs.app.ui.screens.movie

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mzs.app.domain.model.MovieAspectRatio
import com.mzs.app.domain.model.MovieFileInfo
import com.mzs.app.domain.model.MovieMatchStatus
import com.mzs.app.domain.model.PartnerMovieFile
import com.mzs.app.domain.model.SubtitleSizeOption
import com.mzs.app.domain.model.TrackOption
import com.mzs.app.domain.util.MovieSyncMath
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomSheet
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsOnline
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
fun AudioTrackBottomSheet(
    tracks: List<TrackOption>,
    onSelect: (TrackOption) -> Unit,
    onDismiss: () -> Unit,
) {
    MzsBottomSheet(
        onDismissRequest = onDismiss,
        title = "Audio Track",
        subtitle = if (tracks.isEmpty()) "No embedded audio tracks detected yet" else "Select playback audio language",
    ) {
        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MzsSpacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Audiotrack,
                        contentDescription = null,
                        tint = MzsTextSecondary,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    Text(
                        text = "Single or unknown audio stream",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MzsTextSecondary,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
            ) {
                items(tracks, key = { it.id }) { track ->
                    SelectableSheetRow(
                        label = track.label,
                        subtitle = track.languageCode?.uppercase(),
                        selected = track.isSelected,
                        onClick = {
                            onSelect(track)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleBottomSheet(
    tracks: List<TrackOption>,
    subtitlesDisabled: Boolean,
    externalSubtitleName: String?,
    subtitleSize: SubtitleSizeOption,
    onDisable: () -> Unit,
    onSelectTrack: (TrackOption) -> Unit,
    onLoadExternal: () -> Unit,
    onSelectSize: (SubtitleSizeOption) -> Unit,
    onDismiss: () -> Unit,
) {
    MzsBottomSheet(
        onDismissRequest = onDismiss,
        title = "Subtitles",
        subtitle = externalSubtitleName?.let { "External: $it" } ?: "Choose track or load .srt / .vtt",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
        ) {
            SelectableSheetRow(
                label = "Off",
                subtitle = "Hide subtitles",
                selected = subtitlesDisabled,
                onClick = {
                    onDisable()
                    onDismiss()
                },
            )

            tracks.forEach { track ->
                SelectableSheetRow(
                    label = track.label,
                    subtitle = track.languageCode?.uppercase(),
                    selected = !subtitlesDisabled && track.isSelected,
                    onClick = {
                        onSelectTrack(track)
                        onDismiss()
                    },
                )
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onLoadExternal()
                },
                shape = RoundedCornerShape(MzsRadii.field),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ClosedCaption,
                    contentDescription = null,
                    tint = MzsPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(MzsSpacing.sm))
                Text(text = "Load external .srt / .vtt file", color = MzsTextPrimary)
            }

            Spacer(modifier = Modifier.height(MzsSpacing.xs))
            Text(
                text = "Subtitle size",
                style = MaterialTheme.typography.labelLarge,
                color = MzsTextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
            ) {
                SubtitleSizeOption.entries.forEach { option ->
                    val selected = option == subtitleSize
                    SelectableChip(
                        label = option.label,
                        selected = selected,
                        onClick = { onSelectSize(option) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieSettingsBottomSheet(
    playbackSpeed: Float,
    aspectRatio: MovieAspectRatio,
    subtitleSize: SubtitleSizeOption,
    matchStatus: MovieMatchStatus,
    partnerName: String,
    canEnterPip: Boolean,
    duckingEnabled: Boolean = true,
    onToggleDucking: (Boolean) -> Unit = {},
    onSelectSpeed: (Float) -> Unit,
    onSelectAspectRatio: (MovieAspectRatio) -> Unit,
    onSelectSubtitleSize: (SubtitleSizeOption) -> Unit,
    onEnterPip: () -> Unit,
    onChangeFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    MzsBottomSheet(
        onDismissRequest = onDismiss,
        title = "Player Settings",
        subtitle = "Synced live with $partnerName",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MzsSpacing.md),
        ) {
            // File match status
            val statusColor = when (matchStatus) {
                MovieMatchStatus.MATCHED -> MzsOnline
                MovieMatchStatus.MISMATCH -> MzsError
                else -> MzsPrimary
            }
            val statusLabel = when (matchStatus) {
                MovieMatchStatus.MATCHED -> "Files match — sync ready"
                MovieMatchStatus.MISMATCH -> "Files look different, sync may be off"
                MovieMatchStatus.WAITING_FOR_PARTNER -> "Waiting for $partnerName to pick the file"
                MovieMatchStatus.NONE -> "Pick a local video file to sync"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MzsRadii.field))
                    .background(statusColor.copy(alpha = 0.14f))
                    .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(MzsRadii.field))
                    .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(modifier = Modifier.width(MzsSpacing.sm))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextPrimary,
                )
            }

            // Playback speed
            Text("Playback speed", style = MaterialTheme.typography.labelLarge, color = MzsTextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MovieSyncMath.SPEED_PRESETS.forEach { speed ->
                    SelectableChip(
                        label = MovieSyncMath.formatSpeed(speed),
                        selected = kotlin.math.abs(playbackSpeed - speed) < 0.01f,
                        onClick = { onSelectSpeed(speed) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Aspect ratio
            Text("Aspect ratio", style = MaterialTheme.typography.labelLarge, color = MzsTextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
            ) {
                MovieAspectRatio.entries.forEach { ratio ->
                    SelectableChip(
                        label = ratio.label,
                        selected = ratio == aspectRatio,
                        onClick = { onSelectAspectRatio(ratio) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Subtitle size
            Text("Subtitle size", style = MaterialTheme.typography.labelLarge, color = MzsTextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
            ) {
                SubtitleSizeOption.entries.forEach { size ->
                    SelectableChip(
                        label = size.label,
                        selected = size == subtitleSize,
                        onClick = { onSelectSubtitleSize(size) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Audio ducking toggle during active voice/video call
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(MzsRadii.field))
                    .background(MzsSurfaceVariant.copy(alpha = 0.55f))
                    .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field))
                    .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio ducking on call",
                        style = MaterialTheme.typography.titleSmall,
                        color = MzsTextPrimary,
                    )
                    Text(
                        text = "Lower movie volume slightly when someone talks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MzsTextSecondary,
                    )
                }
                Spacer(modifier = Modifier.width(MzsSpacing.sm))
                Switch(
                    checked = duckingEnabled,
                    onCheckedChange = onToggleDucking,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MzsAccent,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
            ) {
                if (canEnterPip) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEnterPip()
                        },
                        shape = RoundedCornerShape(MzsRadii.field),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = null,
                            tint = MzsPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PiP", color = MzsTextPrimary, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onChangeFile()
                    },
                    shape = RoundedCornerShape(MzsRadii.field),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = MzsAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Switch file", color = MzsTextPrimary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun FileMismatchDialog(
    localFile: MovieFileInfo,
    partnerFile: PartnerMovieFile,
    onContinueAnyway: () -> Unit,
    onPickAnother: () -> Unit,
) {
    Dialog(onDismissRequest = onContinueAnyway) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(MzsSpacing.xl),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MzsAccent,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(MzsSpacing.md))
                Text(
                    text = "Files look different, sync may be off",
                    style = MaterialTheme.typography.titleLarge,
                    color = MzsTextPrimary,
                )
            }
            Spacer(modifier = Modifier.height(MzsSpacing.md))
            Text(
                text = "Your local copy doesn't closely match your partner's file size or duration.",
                style = MaterialTheme.typography.bodySmall,
                color = MzsTextSecondary,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.md))
            FileCompareRow("You", localFile.fileName, localFile.fileSize, localFile.durationMs)
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            FileCompareRow(
                partnerFile.selectedBy.ifBlank { "Partner" },
                partnerFile.fileName,
                partnerFile.fileSize,
                partnerFile.durationMs,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
            ) {
                OutlinedButton(
                    onClick = onPickAnother,
                    shape = RoundedCornerShape(MzsRadii.button),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Pick another", color = MzsTextPrimary, maxLines = 1)
                }
                GradientButton(
                    text = "Continue",
                    onClick = onContinueAnyway,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FileCompareRow(label: String, name: String, sizeBytes: Long, durationMs: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(MzsSurfaceVariant.copy(alpha = 0.6f))
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field))
            .padding(MzsSpacing.md),
    ) {
        Text(text = "$label · $name", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${MovieSyncMath.formatFileSize(sizeBytes)} · ${MovieSyncMath.formatMovieTime(durationMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MzsTextSecondary,
        )
    }
}

@Composable
private fun SelectableSheetRow(
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(if (selected) MzsPrimary.copy(alpha = 0.2f) else MzsSurfaceVariant.copy(alpha = 0.55f))
            .border(
                width = 1.dp,
                color = if (selected) MzsPrimary.copy(alpha = 0.55f) else MzsThemeTokens.colors.divider,
                shape = RoundedCornerShape(MzsRadii.field),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MzsTextPrimary else MzsTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                    maxLines = 1,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selected",
                tint = MzsAccent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(MzsRadii.pill))
            .background(if (selected) MzsPrimary.copy(alpha = 0.28f) else MzsSurface)
            .border(
                width = 1.dp,
                color = if (selected) MzsAccent else MzsThemeTokens.colors.divider,
                shape = RoundedCornerShape(MzsRadii.pill),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else MzsTextSecondary,
            maxLines = 1,
        )
    }
}
