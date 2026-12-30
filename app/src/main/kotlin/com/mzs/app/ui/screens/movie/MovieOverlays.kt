package com.mzs.app.ui.screens.movie

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.domain.model.FloatingEmoji
import com.mzs.app.domain.model.MessageType
import com.mzs.app.domain.model.PartnerCamSize
import com.mzs.app.ui.screens.chat.ChatViewModel
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Renders floating emoji reactions sent by either partner across the full video surface.
 */
@Composable
fun FloatingEmojiLayer(
    emojis: List<FloatingEmoji>,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        emojis.forEach { item ->
            val progress = remember(item.id) { Animatable(0f) }
            val alpha = remember(item.id) { Animatable(1f) }
            LaunchedEffect(item.id) {
                launch {
                    progress.animateTo(1f, animationSpec = tween(2_200, easing = FastOutSlowInEasing))
                }
                launch {
                    alpha.animateTo(0f, animationSpec = tween(600, delayMillis = 1_550))
                }
            }
            val startX = (widthPx * item.startXFraction).roundToInt()
            val y = ((1f - progress.value) * heightPx * 0.72f + heightPx * 0.14f).roundToInt()

            Text(
                text = item.emoji,
                fontSize = 32.sp,
                modifier = Modifier
                    .offset { IntOffset(startX, y) }
                    .alpha(alpha.value),
            )
        }
    }
}

/**
 * Draggable floating partner video window inside the movie player.
 * Shows live LiveKit partner video when in a call (with resize small/medium, mute, and hide controls),
 * or a compact call launcher pill when no call is active.
 */
@Composable
fun DraggablePartnerCamSlot(
    partnerName: String,
    isCallActive: Boolean = false,
    isPartnerCameraOn: Boolean = false,
    isMicMuted: Boolean = false,
    camSize: PartnerCamSize = PartnerCamSize.SMALL,
    isHidden: Boolean = false,
    partnerVideoContent: @Composable () -> Unit = {},
    onToggleSize: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleHidden: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        if (isHidden && isCallActive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 64.dp, end = 16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, MzsPrimary.copy(alpha = 0.55f), CircleShape)
                    .clickable { onToggleHidden(false) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Show partner cam",
                    tint = MzsAccent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Show Cam",
                    style = MaterialTheme.typography.labelSmall,
                    color = MzsTextPrimary,
                )
            }
            return@BoxWithConstraints
        }

        val density = LocalDensity.current
        val targetWidthDp = if (isCallActive) camSize.widthDp else 104
        val targetHeightDp = if (isCallActive) camSize.heightDp else 132
        val slotWidthPx = with(density) { targetWidthDp.dp.toPx() }
        val slotHeightPx = with(density) { targetHeightDp.dp.toPx() }
        val marginPx = with(density) { 16.dp.toPx() }
        val maxX = (constraints.maxWidth - slotWidthPx - marginPx).coerceAtLeast(marginPx)
        val maxY = (constraints.maxHeight - slotHeightPx - marginPx).coerceAtLeast(marginPx)

        var offsetX by remember(maxX) { mutableFloatStateOf(maxX) }
        var offsetY by remember(maxY) { mutableFloatStateOf(with(density) { 64.dp.toPx() }.coerceIn(marginPx, maxY)) }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(width = targetWidthDp.dp, height = targetHeightDp.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = 0.56f))
                .border(
                    width = 1.dp,
                    color = if (isCallActive) MzsAccent.copy(alpha = 0.65f) else MzsPrimary.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(18.dp),
                )
                .pointerInput(maxX, maxY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxY)
                    }
                },
        ) {
            if (isCallActive && isPartnerCameraOn) {
                partnerVideoContent()
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MzsPrimary.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isCallActive) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = if (isCallActive) MzsAccent else MzsTextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isCallActive) "$partnerName\nCamera off" else "$partnerName\nCam",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        color = MzsTextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Drag indicator
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Drag partner camera",
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .size(14.dp),
            )

            // Live call overlay controls: mute, resize small/medium, hide
            if (isCallActive) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (isMicMuted) Color.White else Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onToggleMute),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (isMicMuted) "Unmute" else "Mute",
                            tint = if (isMicMuted) MzsBackground else Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onToggleSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Resize partner camera",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { onToggleHidden(true) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = "Hide partner camera",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Translucent side-panel chat overlay reusing Phase 4's ChatViewModel without leaving the movie.
 */
@Composable
fun MovieChatSidePanel(
    onClose: () -> Unit,
    onQuickEmoji: (String) -> Unit,
    modifier: Modifier = Modifier,
    chatViewModel: ChatViewModel = hiltViewModel(),
) {
    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 260.dp, max = 330.dp)
            .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
            .background(MzsBackground.copy(alpha = 0.78f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
            )
            .imePadding()
            .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Watch Party Chat",
                    style = MaterialTheme.typography.titleSmall,
                    color = MzsTextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = if (uiState.isPartnerOnline) "${uiState.partnerName} · Online" else uiState.partnerName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.isPartnerOnline) MzsAccent else MzsTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close chat",
                    tint = MzsTextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(MzsSpacing.xs))

        // Compact floating emoji bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            listOf("❤️", "😂", "😮", "🔥", "🍿").forEach { emoji ->
                IconButton(
                    onClick = { onQuickEmoji(emoji) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Text(text = emoji, fontSize = 18.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(MzsSpacing.xs))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(uiState.messages.take(40), key = { it.id }) { msg ->
                val isMine = msg.senderId == uiState.currentUserId
                val text = when (msg.type) {
                    MessageType.TEXT -> msg.content.orEmpty()
                    MessageType.IMAGE -> "Photo"
                    MessageType.VOICE -> "Voice note"
                }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isMine) MzsGradients.primaryDiagonal else Brush.linearGradient(
                                    listOf(MzsSurfaceVariant.copy(alpha = 0.85f), MzsSurfaceVariant.copy(alpha = 0.85f)),
                                ),
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MzsTextPrimary,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(MzsSpacing.sm))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MzsRadii.pill))
                .background(MzsSurfaceVariant.copy(alpha = 0.82f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(MzsRadii.pill))
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = uiState.messageInput,
                onValueChange = chatViewModel::onMessageInputChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = MzsTextPrimary),
                cursorBrush = SolidColor(MzsAccent),
                modifier = Modifier.weight(1f),
                decorationBox = { innerTextField ->
                    if (uiState.messageInput.isEmpty()) {
                        Text(
                            text = "Whisper to ${uiState.partnerName}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MzsTextSecondary,
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                },
            )
            IconButton(
                onClick = chatViewModel::onSendTextClick,
                enabled = uiState.messageInput.isNotBlank(),
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (uiState.messageInput.isNotBlank()) MzsPrimary else Color.Transparent),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = if (uiState.messageInput.isNotBlank()) Color.White else MzsTextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
