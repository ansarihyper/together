package com.mzs.app.ui.screens.call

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun CallPermissionScreen(
    isVideoCall: Boolean,
    needsCamera: Boolean,
    needsMic: Boolean,
    needsNotifications: Boolean,
    onAllowClick: () -> Unit,
    onCancelClick: () -> Unit,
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
                    colors = listOf(MzsPrimary.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.2f),
                    radius = size.minDimension * 0.8f,
                ),
                center = Offset(size.width * 0.2f, size.height * 0.2f),
                radius = size.minDimension * 0.8f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.72f),
                    radius = size.minDimension * 0.65f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.72f),
                radius = size.minDimension * 0.65f,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.xl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MzsPrimary.copy(alpha = 0.2f))
                    .border(1.dp, MzsPrimary.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = MzsAccent,
                    modifier = Modifier.size(34.dp),
                )
            }

            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            Text(
                text = "Permissions for your call",
                style = MaterialTheme.typography.headlineMedium,
                color = MzsTextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.xs))
            Text(
                text = "MZS only uses these permissions while you are in an active private call with your partner.",
                style = MaterialTheme.typography.bodyMedium,
                color = MzsTextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(MzsSpacing.xl))

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(MzsSpacing.lg),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(MzsSpacing.md)) {
                    if (needsMic) {
                        PermissionItem(
                            icon = Icons.Rounded.Mic,
                            title = "Microphone",
                            description = "So your partner can hear you talk.",
                        )
                    }
                    if (needsCamera && isVideoCall) {
                        PermissionItem(
                            icon = Icons.Rounded.Videocam,
                            title = "Camera",
                            description = "To share your live video during video calls.",
                        )
                    }
                    if (needsNotifications) {
                        PermissionItem(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            description = "To keep your active call visible in the background.",
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            GradientButton(
                text = "Allow & Continue",
                onClick = onAllowClick,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            TextButton(onClick = onCancelClick) {
                Text(text = "Not now", color = MzsTextSecondary)
            }
        }
    }
}

@Composable
private fun PermissionItem(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(MzsSurfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field))
            .padding(MzsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MzsPrimary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(MzsSpacing.md))
        Column {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MzsTextPrimary)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = MzsTextSecondary)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 760)
@Composable
private fun CallPermissionPreview() {
    MZSTheme {
        CallPermissionScreen(
            isVideoCall = true,
            needsCamera = true,
            needsMic = true,
            needsNotifications = true,
            onAllowClick = {},
            onCancelClick = {},
        )
    }
}
