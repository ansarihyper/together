package com.mzs.app.ui.screens.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.mzs.app.data.media.VoicePlaybackState
import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.MessageDeliveryStatus
import com.mzs.app.domain.model.MessageType
import com.mzs.app.domain.util.ChatTimeFormatter
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsPrimaryDeep
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun ChatDateSeparator(
    label: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MzsTextSecondary,
            modifier = Modifier
                .clip(CircleShape)
                .background(MzsSurface.copy(alpha = 0.85f))
                .border(1.dp, MzsThemeTokens.colors.divider, CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatMessageBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    isPartnerOnline: Boolean,
    replyTarget: ChatMessage?,
    replySenderLabel: String,
    currentUserId: String,
    playbackState: VoicePlaybackState,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onImageClick: (String) -> Unit,
    onVoicePlayToggle: () -> Unit,
    onReactionTap: (String) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swipeOffset = remember(message.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val maxSwipePx = 150f
    val triggerSwipePx = 95f

    val effectiveStatus = when {
        message.deliveryStatus == MessageDeliveryStatus.SENDING -> MessageDeliveryStatus.SENDING
        message.deliveryStatus == MessageDeliveryStatus.FAILED -> MessageDeliveryStatus.FAILED
        !message.readAt.isNullOrBlank() -> MessageDeliveryStatus.READ
        isMine && isPartnerOnline -> MessageDeliveryStatus.DELIVERED
        else -> MessageDeliveryStatus.SENT
    }

    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(message.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (swipeOffset.value >= triggerSwipePx) {
                            onSwipeReply()
                        }
                        scope.launch {
                            swipeOffset.animateTo(0f, spring(dampingRatio = 0.72f))
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            swipeOffset.animateTo(0f, spring(dampingRatio = 0.72f))
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (swipeOffset.value + dragAmount).coerceIn(0f, maxSwipePx)
                        scope.launch { swipeOffset.snapTo(next) }
                    },
                )
            },
    ) {
        // Reply hint icon revealed while swiping right
        val replyAlpha = (swipeOffset.value / triggerSwipePx).coerceIn(0f, 1f)
        if (replyAlpha > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .size(32.dp)
                    .alpha(replyAlpha)
                    .clip(CircleShape)
                    .background(MzsSurfaceVariant)
                    .border(1.dp, MzsPrimary.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = "Reply",
                    tint = MzsPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffset.value.roundToInt(), 0) },
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        ) {
            val backgroundModifier = if (isMine) {
                Modifier.background(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF7C3AED), MzsPrimary, MzsAccent),
                    ),
                    shape = bubbleShape,
                )
            } else {
                Modifier
                    .background(color = Color(0xFF231B36), shape = bubbleShape)
                    .border(1.dp, MzsThemeTokens.colors.divider, bubbleShape)
            }

            Box(
                modifier = Modifier
                    .widthIn(min = 84.dp, max = 286.dp)
                    .clip(bubbleShape)
                    .then(backgroundModifier)
                    .combinedClickable(
                        onClick = {
                            if (message.deliveryStatus == MessageDeliveryStatus.FAILED) {
                                onRetryClick()
                            } else if (message.type == MessageType.IMAGE && message.mediaUrl != null) {
                                onImageClick(message.mediaUrl)
                            }
                        },
                        onLongClick = onLongPress,
                    )
                    .padding(
                        horizontal = if (message.type == MessageType.IMAGE) 6.dp else 14.dp,
                        vertical = if (message.type == MessageType.IMAGE) 6.dp else 10.dp,
                    ),
            ) {
                Column {
                    if (replyTarget != null) {
                        ReplyQuoteBox(
                            senderLabel = replySenderLabel,
                            snippet = ChatTimeFormatter.previewTextForMessage(replyTarget),
                            isMine = isMine,
                            modifier = Modifier.padding(
                                bottom = 6.dp,
                                start = if (message.type == MessageType.IMAGE) 4.dp else 0.dp,
                                end = if (message.type == MessageType.IMAGE) 4.dp else 0.dp,
                            ),
                        )
                    }

                    when (message.type) {
                        MessageType.TEXT -> {
                            Text(
                                text = message.content,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                color = MzsTextPrimary,
                            )
                        }

                        MessageType.IMAGE -> {
                            val imageModel: Any? = message.localBytes ?: message.mediaUrl
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(MzsBackground.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (imageModel != null) {
                                    SubcomposeAsyncImage(
                                        model = imageModel,
                                        contentDescription = "Shared photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                } else {
                                    Text(
                                        text = "Photo unavailable",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MzsTextSecondary,
                                    )
                                }
                            }
                        }

                        MessageType.VOICE -> {
                            val isActive = playbackState.activeId == message.id
                            val isPlaying = isActive && playbackState.isPlaying
                            val progress = if (isActive) playbackState.progress else 0f
                            val durationSecs = message.voiceDurationSeconds
                                ?: if (isActive && playbackState.durationMs > 0L) {
                                    (playbackState.durationMs / 1000L).toInt()
                                } else {
                                    0
                                }

                            VoiceBubbleBody(
                                isPlaying = isPlaying,
                                progress = progress,
                                durationText = ChatTimeFormatter.formatDuration(durationSecs),
                                isMine = isMine,
                                onTogglePlay = onVoicePlayToggle,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(horizontal = if (message.type == MessageType.IMAGE) 6.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (effectiveStatus == MessageDeliveryStatus.FAILED) {
                                "Failed · Tap to retry"
                            } else {
                                ChatTimeFormatter.formatTimestamp(message.createdAt)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = when {
                                effectiveStatus == MessageDeliveryStatus.FAILED -> Color(0xFFFFD1DF)
                                isMine -> Color.White.copy(alpha = 0.80f)
                                else -> MzsTextSecondary
                            },
                        )

                        if (isMine) {
                            DeliveryTickIcon(status = effectiveStatus)
                        }
                    }
                }
            }

            // Emoji reactions row under bubble
            if (message.reactions.isNotEmpty()) {
                val grouped = message.reactions.groupBy { it.emoji }
                Row(
                    modifier = Modifier
                        .padding(top = 4.dp, start = 6.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    grouped.forEach { (emoji, list) ->
                        val mine = list.any { it.userId == currentUserId }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (mine) MzsPrimaryDeep.copy(alpha = 0.85f) else MzsSurface,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (mine) MzsPrimary else MzsThemeTokens.colors.divider,
                                    shape = CircleShape,
                                )
                                .clickable { onReactionTap(emoji) }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(text = emoji, fontSize = 12.sp)
                            if (list.size > 1) {
                                Text(
                                    text = list.size.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MzsTextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryTickIcon(status: MessageDeliveryStatus) {
    when (status) {
        MessageDeliveryStatus.SENDING -> Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = "Sending",
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(13.dp),
        )
        MessageDeliveryStatus.FAILED -> Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = "Failed",
            tint = MzsError,
            modifier = Modifier.size(14.dp),
        )
        MessageDeliveryStatus.SENT -> Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = "Sent",
            tint = Color.White.copy(alpha = 0.80f),
            modifier = Modifier.size(14.dp),
        )
        MessageDeliveryStatus.DELIVERED -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Delivered",
            tint = Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(14.dp),
        )
        MessageDeliveryStatus.READ -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Read",
            tint = Color(0xFF67E8F9),
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun ReplyQuoteBox(
    senderLabel: String,
    snippet: String,
    isMine: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = if (isMine) 0.22f else 0.30f))
            .padding(end = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(if (isMine) Color.White.copy(alpha = 0.85f) else MzsAccent),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = senderLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (isMine) Color.White else MzsAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = snippet,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VoiceBubbleBody(
    isPlaying: Boolean,
    progress: Float,
    durationText: String,
    isMine: Boolean,
    onTogglePlay: () -> Unit,
) {
    val barHeights = remember { listOf(8, 16, 12, 22, 14, 24, 10, 18, 22, 12, 16, 8, 18, 10, 14, 20) }

    Row(
        modifier = Modifier.widthIn(min = 190.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (isMine) 0.22f else 0.12f))
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play voice note",
                tint = MzsTextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                barHeights.forEachIndexed { idx, h ->
                    val frac = idx.toFloat() / barHeights.size.toFloat()
                    val active = frac <= progress && progress > 0f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(h.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active -> Color.White
                                    isMine -> Color.White.copy(alpha = 0.42f)
                                    else -> MzsPrimary.copy(alpha = 0.48f)
                                },
                            ),
                    )
                }
            }
            Text(
                text = durationText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}
