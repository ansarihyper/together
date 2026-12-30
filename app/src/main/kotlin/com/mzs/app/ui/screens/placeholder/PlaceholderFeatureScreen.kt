package com.mzs.app.ui.screens.placeholder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.MzsBottomNavReservedHeight
import com.mzs.app.ui.components.MzsTopBar
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary

/**
 * Reusable placeholder screen for upcoming Phase 4+ tabs and feature routes.
 */
@Composable
fun PlaceholderFeatureScreen(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    description: String = "Coming in next phase",
    accentColor: Color = MzsPrimary,
    onBackClick: (() -> Unit)? = null,
    bottomPadding: Dp = 0.dp,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.36f),
                    radius = size.minDimension * 0.72f,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.36f),
                radius = size.minDimension * 0.72f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.72f),
                    radius = size.minDimension * 0.56f,
                ),
                center = Offset(size.width * 0.8f, size.height * 0.72f),
                radius = size.minDimension * 0.56f,
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MzsTextPrimary,
            topBar = {
                MzsTopBar(
                    title = title,
                    subtitle = subtitle,
                    onBackClick = onBackClick,
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(
                        start = MzsSpacing.screenHorizontal,
                        end = MzsSpacing.screenHorizontal,
                        bottom = bottomPadding,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MzsSpacing.xxl),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(accentColor, MzsAccent),
                                    ),
                                )
                                .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                tint = MzsTextPrimary,
                                modifier = Modifier.size(34.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(MzsSpacing.xl))

                        Text(
                            text = "UPCOMING",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                            color = accentColor,
                        )

                        Spacer(modifier = Modifier.height(MzsSpacing.xs))

                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MzsTextPrimary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(MzsSpacing.sm))

                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MzsTextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(MzsSpacing.xl))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.32f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(MzsGradients.primaryHorizontal),
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun PlaceholderChatPreview() {
    MZSTheme {
        PlaceholderFeatureScreen(
            title = "Chat",
            subtitle = "Private messaging",
            icon = Icons.Rounded.ChatBubbleOutline,
            bottomPadding = MzsBottomNavReservedHeight,
        )
    }
}
