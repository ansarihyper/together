package com.mzs.app.ui.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomSheet
import com.mzs.app.ui.components.MzsTopBar
import com.mzs.app.ui.components.MzsTopBarIconButton
import com.mzs.app.ui.components.PartnerAvatar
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

private data class UpcomingSlotCard(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color,
)

private val upcomingSlots = listOf(
    UpcomingSlotCard(
        title = "Listen",
        subtitle = "Coming soon",
        icon = Icons.Rounded.MusicNote,
        topColor = Color(0xFF4C1D95),
        bottomColor = Color(0xFF140D2B),
    ),
    UpcomingSlotCard(
        title = "Watch",
        subtitle = "Coming soon",
        icon = Icons.Rounded.Movie,
        topColor = Color(0xFF831843),
        bottomColor = Color(0xFF170D28),
    ),
    UpcomingSlotCard(
        title = "Chat",
        subtitle = "Coming soon",
        icon = Icons.Rounded.ChatBubbleOutline,
        topColor = Color(0xFF312E81),
        bottomColor = Color(0xFF0F0A1F),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onUnpaired: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isUnpairedRedirect) {
        if (uiState.isUnpairedRedirect) {
            viewModel.onUnpairedHandled()
            onUnpaired()
        }
    }

    HomeContent(
        uiState = uiState,
        onOpenSheet = { viewModel.setSheetVisible(true) },
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::loadHome,
    )

    if (uiState.isSheetVisible) {
        MzsBottomSheet(
            onDismissRequest = { viewModel.setSheetVisible(false) },
            title = "Room Details",
            subtitle = "Synced in real time via Supabase Presence",
        ) {
            DetailRow(
                label = "You",
                value = uiState.currentUserName.ifBlank { "Member" },
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            DetailRow(
                label = "Partner",
                value = uiState.partnerName.ifBlank { "Partner" },
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            DetailRow(
                label = "Presence",
                value = if (uiState.isPartnerOnline) "Online" else "Offline",
                dotColor = if (uiState.isPartnerOnline) MzsOnline else MzsOffline,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            DetailRow(
                label = "Room code",
                value = uiState.roomCode.ifBlank { "------" },
            )
            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            GradientButton(
                text = "Open Settings",
                onClick = {
                    viewModel.setSheetVisible(false)
                    onOpenSettings()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onOpenSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitle = when {
        uiState.isLoading -> "Loading room..."
        uiState.errorMessage != null -> "Offline"
        uiState.isPartnerOnline -> "${uiState.partnerName} is online"
        uiState.partnerName.isNotBlank() -> "${uiState.partnerName} is offline"
        else -> "Private room"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MzsBackground,
        topBar = {
            MzsTopBar(
                title = "MZS",
                subtitle = subtitle,
                containerColor = MzsBackground.copy(alpha = 0.85f),
                actions = {
                    MzsTopBarIconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MzsTextSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    if (uiState.partnerName.isNotBlank()) {
                        PartnerAvatar(
                            displayName = uiState.partnerName,
                            imageUrl = uiState.partnerAvatarUrl,
                            size = 40.dp,
                            isOnline = uiState.isPartnerOnline,
                            showOfflineDot = true,
                            showAccentRing = uiState.isPartnerOnline,
                            onClick = onOpenSheet,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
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
                        .padding(horizontal = MzsSpacing.screenHorizontal),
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .consumeWindowInsets(innerPadding),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + MzsSpacing.md,
                        bottom = innerPadding.calculateBottomPadding() + MzsSpacing.xxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(MzsSpacing.xl),
                ) {
                    item {
                        PairedSpaceHeroCard(
                            currentUserName = uiState.currentUserName,
                            currentUserAvatarUrl = uiState.currentUserAvatarUrl,
                            partnerName = uiState.partnerName,
                            partnerAvatarUrl = uiState.partnerAvatarUrl,
                            isPartnerOnline = uiState.isPartnerOnline,
                            roomCode = uiState.roomCode,
                            onClick = onOpenSheet,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MzsSpacing.screenHorizontal),
                        )
                    }

                    item {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MzsSpacing.screenHorizontal),
                            onClick = onOpenSheet,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PartnerAvatar(
                                    displayName = uiState.partnerName.ifBlank { "Partner" },
                                    imageUrl = uiState.partnerAvatarUrl,
                                    size = 50.dp,
                                    isOnline = uiState.isPartnerOnline,
                                    showOfflineDot = true,
                                    showAccentRing = uiState.isPartnerOnline,
                                    cutoutColor = MzsSurface,
                                )
                                Spacer(modifier = Modifier.width(MzsSpacing.md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = uiState.partnerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MzsTextPrimary,
                                    )
                                    Text(
                                        text = if (uiState.isPartnerOnline) {
                                            "Online in your room"
                                        } else {
                                            "Currently offline"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (uiState.isPartnerOnline) MzsOnline else MzsTextSecondary,
                                    )
                                }
                                Text(
                                    text = "Details",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MzsPrimary,
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MzsSpacing.screenHorizontal),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Shared Spaces",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MzsTextPrimary,
                            )
                            Text(
                                text = "Next phases",
                                style = MaterialTheme.typography.labelMedium,
                                color = MzsTextSecondary,
                            )
                        }
                    }

                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = MzsSpacing.screenHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
                        ) {
                            items(upcomingSlots) { slot ->
                                UpcomingPosterCard(card = slot)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PairedSpaceHeroCard(
    currentUserName: String,
    currentUserAvatarUrl: String?,
    partnerName: String,
    partnerAvatarUrl: String?,
    isPartnerOnline: Boolean,
    roomCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(MzsRadii.card),
        contentPadding = PaddingValues(MzsSpacing.lg),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.06f)
                .clip(RoundedCornerShape(MzsRadii.albumArt))
                .background(MzsSurfaceVariant),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF28194A), Color(0xFF140D26)),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MzsPrimary.copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(size.width * 0.28f, size.height * 0.34f),
                        radius = size.minDimension * 0.70f,
                    ),
                    center = Offset(size.width * 0.28f, size.height * 0.34f),
                    radius = size.minDimension * 0.70f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MzsAccent.copy(alpha = 0.50f), Color.Transparent),
                        center = Offset(size.width * 0.76f, size.height * 0.64f),
                        radius = size.minDimension * 0.58f,
                    ),
                    center = Offset(size.width * 0.76f, size.height * 0.64f),
                    radius = size.minDimension * 0.58f,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MzsGradients.artScrim),
            )

            // Live status pill at top-right
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(MzsSpacing.lg)
                    .clip(CircleShape)
                    .background(MzsBackground.copy(alpha = 0.58f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.xs + 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isPartnerOnline) MzsOnline else MzsOffline),
                )
                Spacer(modifier = Modifier.width(MzsSpacing.sm))
                Text(
                    text = if (isPartnerOnline) "Online" else "Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = MzsTextPrimary,
                )
            }

            // Side-by-side paired avatars
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MzsSpacing.lg),
            ) {
                PartnerAvatar(
                    displayName = currentUserName.ifBlank { "You" },
                    imageUrl = currentUserAvatarUrl,
                    size = 76.dp,
                    isOnline = true,
                    showAccentRing = true,
                    cutoutColor = Color(0xFF20153C),
                )
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(MzsGradients.primaryHorizontal),
                )
                PartnerAvatar(
                    displayName = partnerName.ifBlank { "Partner" },
                    imageUrl = partnerAvatarUrl,
                    size = 76.dp,
                    isOnline = isPartnerOnline,
                    showOfflineDot = true,
                    showAccentRing = isPartnerOnline,
                    cutoutColor = Color(0xFF20153C),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(MzsSpacing.lg),
            ) {
                Text(
                    text = "PAIRED ROOM",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                    color = MzsTextSecondary,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                Text(
                    text = "$currentUserName & $partnerName",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MzsTextPrimary,
                )
            }
        }

        Spacer(modifier = Modifier.height(MzsSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Room $roomCode",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MzsTextSecondary,
            )
            Text(
                text = "Tap for details",
                style = MaterialTheme.typography.labelMedium,
                color = MzsAccent,
            )
        }
    }
}

@Composable
private fun UpcomingPosterCard(card: UpcomingSlotCard) {
    GlassCard(
        modifier = Modifier
            .width(152.dp)
            .aspectRatio(0.78f),
        shape = RoundedCornerShape(MzsRadii.albumArt),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(card.topColor, card.bottomColor),
                    ),
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MzsGradients.artScrim),
            )
            Icon(
                imageVector = card.icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(MzsSpacing.md)
                    .size(22.dp),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(MzsSpacing.md),
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MzsTextPrimary,
                )
                Text(
                    text = card.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                )
            }
        }
    }
}

@Composable
private fun DetailRow(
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

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun HomeScreenPreview() {
    MZSTheme {
        HomeContent(
            uiState = HomeUiState(
                isLoading = false,
                currentUserName = "Alex",
                partnerName = "Maya",
                roomCode = "482917",
                isPartnerOnline = true,
            ),
            onOpenSheet = {},
            onOpenSettings = {},
            onRetry = {},
        )
    }
}
