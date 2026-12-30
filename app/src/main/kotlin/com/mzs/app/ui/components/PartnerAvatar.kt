package com.mzs.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimaryDeep
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun PartnerAvatar(
    displayName: String,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    size: Dp = 48.dp,
    isOnline: Boolean = false,
    showAccentRing: Boolean = false,
    showOfflineDot: Boolean = false,
    cutoutColor: Color = MzsBackground,
    onClick: (() -> Unit)? = null,
) {
    val ringPadding = if (showAccentRing) 3.dp else 0.dp
    val ringStroke = 2.dp
    val dotSize = (size * 0.28f).coerceIn(11.dp, 16.dp)
    val initials = displayName
        .trim()
        .split(" ")
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "M" }

    val clickModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = false, radius = size / 2),
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier),
    ) {
        val outerRingModifier = if (showAccentRing) {
            Modifier
                .fillMaxSize()
                .border(width = ringStroke, brush = MzsGradients.primarySoftRing, shape = CircleShape)
                .padding(ringPadding)
        } else {
            Modifier.fillMaxSize()
        }

        Box(
            modifier = outerRingModifier
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(MzsSurfaceVariant, MzsPrimaryDeep.copy(alpha = 0.7f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            val monogram: @Composable () -> Unit = {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (size.value * 0.34f).sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MzsTextPrimary,
                )
            }

            if (!imageUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = imageUrl,
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { monogram() },
                    error = { monogram() },
                )
            } else {
                monogram()
            }
        }

        if (isOnline || showOfflineDot) {
            val dotColor = if (isOnline) {
                MzsThemeTokens.colors.online
            } else {
                MzsThemeTokens.colors.offline
            }

            // Layered circles prevent antialiasing bleed of dotColor outside the cutout border.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .background(color = cutoutColor, shape = CircleShape)
                    .padding(2.dp)
                    .background(color = dotColor, shape = CircleShape),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun PartnerAvatarPreview() {
    MZSTheme {
        Surface(color = MzsBackground) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PartnerAvatar(
                    displayName = "Maya",
                    size = 56.dp,
                    isOnline = true,
                    showAccentRing = true,
                )
                PartnerAvatar(
                    displayName = "Zane Reed",
                    size = 48.dp,
                    isOnline = false,
                    showOfflineDot = true,
                )
                PartnerAvatar(
                    displayName = "MZS",
                    size = 38.dp,
                    isOnline = true,
                )
            }
        }
    }
}
