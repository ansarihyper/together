package com.mzs.app.ui.screens.call

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzs.app.domain.model.CallType
import com.mzs.app.ui.components.PartnerAvatar
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsOnline
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary

@Composable
fun IncomingCallScreen(
    partnerName: String,
    partnerAvatarUrl: String?,
    callType: CallType,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulse = rememberInfiniteTransition(label = "incomingPulse")
    val ring1 by pulse.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.38f,
        animationSpec = infiniteRepeatable(tween(1_400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring1",
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(tween(1_400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ringAlpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.36f),
                    radius = size.minDimension * 0.85f,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.36f),
                radius = size.minDimension * 0.85f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.72f),
                    radius = size.minDimension * 0.65f,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.72f),
                radius = size.minDimension * 0.65f,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(vertical = MzsSpacing.xxl, horizontal = MzsSpacing.screenHorizontal),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (callType == CallType.VIDEO) "INCOMING VIDEO CALL" else "INCOMING VOICE CALL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MzsAccent,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.xs))
                Text(
                    text = "MZS Private Room",
                    style = MaterialTheme.typography.bodySmall,
                    color = MzsTextSecondary,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .scale(ring1)
                            .clip(CircleShape)
                            .background(MzsPrimary.copy(alpha = ringAlpha)),
                    )
                    PartnerAvatar(
                        displayName = partnerName.ifBlank { "Partner" },
                        imageUrl = partnerAvatarUrl,
                        size = 128.dp,
                        isOnline = true,
                        showAccentRing = true,
                        cutoutColor = MzsBackground,
                    )
                }
                Spacer(modifier = Modifier.height(MzsSpacing.xl))
                Text(
                    text = partnerName.ifBlank { "Partner" },
                    style = MaterialTheme.typography.displaySmall,
                    color = MzsTextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ringing...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MzsTextSecondary,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MzsSpacing.xxl, vertical = MzsSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MzsError)
                            .clickable(onClick = onDecline),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "Decline call",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    Text("Decline", style = MaterialTheme.typography.labelLarge, color = MzsTextSecondary)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MzsOnline)
                            .clickable(onClick = onAccept),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (callType == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                            contentDescription = "Accept call",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(MzsSpacing.sm))
                    Text("Accept", style = MaterialTheme.typography.labelLarge, color = MzsTextPrimary)
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 780)
@Composable
private fun IncomingCallPreview() {
    MZSTheme {
        IncomingCallScreen(
            partnerName = "Maya",
            partnerAvatarUrl = null,
            callType = CallType.VIDEO,
            onAccept = {},
            onDecline = {},
        )
    }
}
