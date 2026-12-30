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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

private data class PlaceholderArtworkCard(
    val title: String,
    val subtitle: String,
    val topColor: Color,
    val bottomColor: Color,
)

private val sampleCards = listOf(
    PlaceholderArtworkCard(
        title = "Card Alpha",
        subtitle = "Poster slot",
        topColor = Color(0xFF4C1D95),
        bottomColor = Color(0xFF140D2B),
    ),
    PlaceholderArtworkCard(
        title = "Card Beta",
        subtitle = "Poster slot",
        topColor = Color(0xFF831843),
        bottomColor = Color(0xFF170D28),
    ),
    PlaceholderArtworkCard(
        title = "Card Gamma",
        subtitle = "Poster slot",
        topColor = Color(0xFF312E81),
        bottomColor = Color(0xFF0F0A1F),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onBackToLogin: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeContent(
        uiState = uiState,
        onOpenSheet = { viewModel.setSheetVisible(true) },
        onBackToLogin = onBackToLogin,
    )

    if (uiState.isSheetVisible) {
        MzsBottomSheet(
            onDismissRequest = { viewModel.setSheetVisible(false) },
            title = "Design Tokens",
            subtitle = "Phase 1 foundation · no features enabled yet",
        ) {
            DesignTokenRow(label = "Background", value = "#0F0A1F", swatch = MzsBackground)
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            DesignTokenRow(label = "Surface", value = "#1A1330", swatch = MzsSurface)
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            DesignTokenRow(label = "Primary", value = "#8B5CF6", swatch = MzsPrimary)
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            DesignTokenRow(label = "Accent", value = "#EC4899", swatch = MzsAccent)
            Spacer(modifier = Modifier.height(MzsSpacing.md))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MzsSurfaceVariant.copy(alpha = 0.65f),
            ) {
                Text(
                    text = "Typography",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                Text(
                    text = "Headings: Poppins · Body: Inter",
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.md))
                Text(
                    text = "Supabase Config",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                Text(
                    text = uiState.supabaseHostLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(MzsSpacing.lg))
            GradientButton(
                text = "Done",
                onClick = { viewModel.setSheetVisible(false) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onOpenSheet: () -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MzsBackground,
        topBar = {
            MzsTopBar(
                title = "MZS",
                subtitle = "Home placeholder",
                containerColor = MzsBackground.copy(alpha = 0.85f),
                showBottomDivider = false,
                actions = {
                    MzsTopBarIconButton(onClick = onBackToLogin) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Back to Login",
                            tint = MzsTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    PartnerAvatar(
                        displayName = "MZ",
                        size = 40.dp,
                        isOnline = true,
                        showAccentRing = true,
                        onClick = onOpenSheet,
                    )
                },
            )
        },
    ) { innerPadding ->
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
            // Hero album-art style card (inspired by the visual reference)
            item {
                FeaturedArtworkPlaceholderCard(
                    onActionClick = onOpenSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MzsSpacing.screenHorizontal),
                )
            }

            // Partner avatar & sheet trigger preview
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
                            displayName = "Partner",
                            size = 50.dp,
                            isOnline = true,
                            showAccentRing = true,
                            cutoutColor = MzsSurface,
                        )
                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Component Preview",
                                style = MaterialTheme.typography.titleMedium,
                                color = MzsTextPrimary,
                            )
                            Text(
                                text = if (uiState.isSupabaseConfigured) {
                                    "Supabase keys detected"
                                } else {
                                    "Tap to open BottomSheet template"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MzsTextSecondary,
                            )
                        }
                    }
                }
            }

            // Section label for poster-style cards
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MzsSpacing.screenHorizontal),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Card Templates",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MzsTextPrimary,
                    )
                    Text(
                        text = "Phase 1",
                        style = MaterialTheme.typography.labelMedium,
                        color = MzsPrimary,
                    )
                }
            }

            // Tall rounded album-art / poster style placeholder carousel
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = MzsSpacing.screenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
                ) {
                    items(sampleCards) { card ->
                        PosterPlaceholderCard(card = card, onClick = onOpenSheet)
                    }
                }
            }

            item {
                Box(modifier = Modifier.padding(horizontal = MzsSpacing.screenHorizontal)) {
                    GradientButton(
                        text = "Preview Bottom Sheet",
                        onClick = onOpenSheet,
                        leadingIcon = Icons.Rounded.Layers,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedArtworkPlaceholderCard(
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(MzsRadii.card),
        contentPadding = PaddingValues(MzsSpacing.lg),
        onClick = onActionClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.06f)
                .clip(RoundedCornerShape(MzsRadii.albumArt))
                .background(MzsSurfaceVariant),
        ) {
            // Minimal abstract dark-violet artwork canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF28194A), Color(0xFF140D26)),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MzsPrimary.copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(size.width * 0.30f, size.height * 0.32f),
                        radius = size.minDimension * 0.68f,
                    ),
                    center = Offset(size.width * 0.30f, size.height * 0.32f),
                    radius = size.minDimension * 0.68f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MzsAccent.copy(alpha = 0.48f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.68f),
                        radius = size.minDimension * 0.56f,
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.68f),
                    radius = size.minDimension * 0.56f,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.24f,
                    center = Offset(size.width * 0.5f, size.height * 0.48f),
                )
            }

            // Subtle dark bottom scrim for text contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MzsGradients.artScrim),
            )

            // Center minimal disc ring mark
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MzsBackground.copy(alpha = 0.45f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MzsTextPrimary,
                    modifier = Modifier.size(30.dp),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(MzsSpacing.lg),
            ) {
                Text(
                    text = "FEATURED SURFACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MzsTextSecondary,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                Text(
                    text = "Album-Art Card",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MzsTextPrimary,
                )
            }
        }

        Spacer(modifier = Modifier.height(MzsSpacing.lg))

        // Minimal thin track bar placeholder (pure visual grammar from reference)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(MzsGradients.primaryHorizontal),
            )
        }

        Spacer(modifier = Modifier.height(MzsSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Placeholder only · Media3 wired",
                style = MaterialTheme.typography.bodySmall,
                color = MzsTextSecondary,
            )
            Text(
                text = "Design System",
                style = MaterialTheme.typography.labelMedium,
                color = MzsAccent,
            )
        }
    }
}

@Composable
private fun PosterPlaceholderCard(
    card: PlaceholderArtworkCard,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .width(156.dp)
            .aspectRatio(0.76f),
        shape = RoundedCornerShape(MzsRadii.albumArt),
        contentPadding = PaddingValues(0.dp),
        onClick = onClick,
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
private fun DesignTokenRow(
    label: String,
    value: String,
    swatch: Color,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            )
            Spacer(modifier = Modifier.width(MzsSpacing.md))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MzsTextPrimary,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MzsTextSecondary,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun HomeScreenPreview() {
    MZSTheme {
        HomeContent(
            uiState = HomeUiState(
                isSupabaseConfigured = false,
                supabaseHostLabel = "Not configured",
            ),
            onOpenSheet = {},
            onBackToLogin = {},
        )
    }
}
