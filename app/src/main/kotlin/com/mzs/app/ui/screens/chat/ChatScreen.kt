package com.mzs.app.ui.screens.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import com.mzs.app.data.media.VoicePlaybackState
import com.mzs.app.data.remote.ChatImageEncoder
import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.MessageDeliveryStatus
import com.mzs.app.domain.model.MessageReaction
import com.mzs.app.domain.model.MessageType
import com.mzs.app.domain.util.ChatTimeFormatter
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsBottomNavReservedHeight
import com.mzs.app.ui.components.MzsBottomSheet
import com.mzs.app.ui.components.PartnerAvatar
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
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
import com.mzs.app.ui.theme.MzsTextTertiary
import com.mzs.app.ui.theme.MzsThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    bottomBarPadding: Dp = MzsBottomNavReservedHeight,
    onVoiceCallClick: () -> Unit = {},
    onVideoCallClick: () -> Unit = {},
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        viewModel.markVisibleAsRead()
        onPauseOrDispose { }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { ChatImageEncoder.encodeToJpegBytes(context, uri) }
                .onSuccess { bytes -> viewModel.sendImageBytes(bytes) }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.onStartVoiceRecording()
        }
    }

    ChatContent(
        uiState = uiState,
        playbackState = playbackState,
        bottomBarPadding = bottomBarPadding,
        onInputChange = viewModel::onMessageInputChange,
        onSendText = viewModel::onSendTextClick,
        onSendQuickHello = viewModel::sendQuickHello,
        onPickImage = {
            imagePicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onRecordPressStart = {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.onStartVoiceRecording()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onRecordPressEnd = viewModel::onStopVoiceRecording,
        onPreviewPlayToggle = viewModel::onTogglePreviewPlayback,
        onCancelPreview = viewModel::onCancelVoicePreview,
        onSendPreview = viewModel::onSendVoicePreview,
        onLoadOlder = viewModel::loadOlderMessages,
        onRetryLoad = viewModel::loadChat,
        onReplyCancel = viewModel::onCancelReply,
        onMessageLongPress = { viewModel.onSelectMessageForActions(it) },
        onSwipeReply = { viewModel.onStartReply(it) },
        onImageClick = { viewModel.onViewImage(it) },
        onVoicePlayToggle = { viewModel.onToggleVoiceMessagePlayback(it) },
        onReactionTap = { msg, emoji -> viewModel.onToggleReaction(msg, emoji) },
        onRetryMessage = { viewModel.retryMessage(it) },
        onDismissBanner = viewModel::dismissBanner,
        onVoiceCallClick = onVoiceCallClick,
        onVideoCallClick = onVideoCallClick,
        modifier = modifier,
    )

    // Long-press message actions & emoji reaction picker sheet
    val selected = uiState.selectedMessageForActions
    if (selected != null) {
        MzsBottomSheet(
            onDismissRequest = { viewModel.onSelectMessageForActions(null) },
            title = "Message",
            subtitle = ChatTimeFormatter.previewTextForMessage(selected),
            showDivider = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MzsSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ChatViewModel.QUICK_EMOJIS.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MzsSurfaceVariant)
                            .border(1.dp, MzsThemeTokens.colors.divider, CircleShape)
                            .clickable { viewModel.onToggleReaction(selected, emoji) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = emoji, fontSize = 22.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(MzsSpacing.md))

            SheetActionItem(
                label = "Reply",
                icon = Icons.AutoMirrored.Rounded.Reply,
                tint = MzsPrimary,
                onClick = { viewModel.onStartReply(selected) },
            )

            if (selected.senderId == uiState.currentUserId) {
                Spacer(modifier = Modifier.height(MzsSpacing.sm))
                SheetActionItem(
                    label = "Delete message",
                    icon = Icons.Rounded.DeleteOutline,
                    tint = MzsError,
                    onClick = { viewModel.onDeleteMessage(selected) },
                )
            }
        }
    }

    // Fullscreen dark image viewer dialog (edge-to-edge per edge-to-edge skill)
    val viewingUrl = uiState.viewingImageUrl
    if (viewingUrl != null) {
        Dialog(
            onDismissRequest = { viewModel.onViewImage(null) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { viewModel.onViewImage(null) },
            ) {
                SubcomposeAsyncImage(
                    model = viewingUrl,
                    contentDescription = "Full photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(
                    onClick = { viewModel.onViewImage(null) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(MzsSpacing.lg)
                        .clip(CircleShape)
                        .background(MzsSurface.copy(alpha = 0.8f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close photo",
                        tint = MzsTextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
fun ChatContent(
    uiState: ChatUiState,
    playbackState: VoicePlaybackState,
    bottomBarPadding: Dp,
    onInputChange: (String) -> Unit,
    onSendText: () -> Unit,
    onSendQuickHello: () -> Unit,
    onPickImage: () -> Unit,
    onRecordPressStart: () -> Unit,
    onRecordPressEnd: () -> Unit,
    onPreviewPlayToggle: () -> Unit,
    onCancelPreview: () -> Unit,
    onSendPreview: () -> Unit,
    onLoadOlder: () -> Unit,
    onRetryLoad: () -> Unit,
    onReplyCancel: () -> Unit,
    onMessageLongPress: (ChatMessage) -> Unit,
    onSwipeReply: (ChatMessage) -> Unit,
    onImageClick: (String) -> Unit,
    onVoicePlayToggle: (ChatMessage) -> Unit,
    onReactionTap: (ChatMessage, String) -> Unit,
    onRetryMessage: (ChatMessage) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    onVoiceCallClick: () -> Unit = {},
    onVideoCallClick: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    val messagesById = remember(uiState.messages) { uiState.messages.associateBy { it.id } }

    // Scroll to newest message when a new message arrives at index 0
    val newestMessageId = uiState.messages.firstOrNull()?.id
    LaunchedEffect(newestMessageId) {
        if (newestMessageId != null && listState.firstVisibleItemIndex <= 2) {
            listState.animateScrollToItem(0)
        }
    }

    // Trigger pagination when nearing the oldest loaded message
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadOlder()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MzsBackground,
        contentColor = MzsTextPrimary,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ChatHeaderBar(
                partnerName = uiState.partnerName,
                partnerAvatarUrl = uiState.partnerAvatarUrl,
                isOnline = uiState.isPartnerOnline,
                isTyping = uiState.isPartnerTyping,
                lastSeenLabel = uiState.partnerLastSeenLabel,
                onVoiceCallClick = onVoiceCallClick,
                onVideoCallClick = onVideoCallClick,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .padding(bottom = bottomBarPadding),
        ) {
            AnimatedVisibility(visible = uiState.isOffline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MzsErrorContainer)
                        .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MzsError,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(MzsSpacing.sm))
                    Text(
                        text = "Offline · reconnecting to chat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MzsError,
                    )
                }
            }

            AnimatedVisibility(visible = !uiState.bannerMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MzsSurfaceVariant)
                        .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.bannerMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MzsError,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismissBanner, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = MzsTextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Messages area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    uiState.isLoading -> {
                        CircularProgressIndicator(
                            color = MzsPrimary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    uiState.errorMessage != null && uiState.messages.isEmpty() -> {
                        GlassCard(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = MzsSpacing.screenHorizontal),
                            contentPadding = PaddingValues(MzsSpacing.xl),
                        ) {
                            Text(
                                text = "Couldn't open chat",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.xs))
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MzsTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.lg))
                            GradientButton(
                                text = "Retry",
                                onClick = onRetryLoad,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    uiState.messages.isEmpty() -> {
                        GlassCard(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = MzsSpacing.screenHorizontal),
                            contentPadding = PaddingValues(MzsSpacing.xxl),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                PartnerAvatar(
                                    displayName = uiState.partnerName,
                                    imageUrl = uiState.partnerAvatarUrl,
                                    size = 64.dp,
                                    isOnline = uiState.isPartnerOnline,
                                    showOfflineDot = true,
                                    showAccentRing = true,
                                    cutoutColor = MzsSurface,
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.lg))
                                Text(
                                    text = "Say hi to ${uiState.partnerName} 💜",
                                    style = MaterialTheme.typography.headlineSmall,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.xs))
                                Text(
                                    text = "Your messages are private to this room.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MzsTextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(MzsSpacing.xl))
                                GradientButton(
                                    text = "Say Hi 👋",
                                    onClick = onSendQuickHello,
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            reverseLayout = true,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = MzsSpacing.md,
                                vertical = MzsSpacing.md,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(
                                items = uiState.messages,
                                key = { _, item -> item.id },
                            ) { index, msg ->
                                val isMine = msg.senderId == uiState.currentUserId
                                val replyTarget = msg.replyToId?.let { messagesById[it] }
                                val replySender = when {
                                    replyTarget == null -> ""
                                    replyTarget.senderId == uiState.currentUserId -> "You"
                                    else -> uiState.partnerName
                                }

                                val currentDate = ChatTimeFormatter.localDateKey(msg.createdAt)
                                val olderMsg = uiState.messages.getOrNull(index + 1)
                                val olderDate = olderMsg?.let { ChatTimeFormatter.localDateKey(it.createdAt) }
                                val showDateHeader = currentDate != null && currentDate != olderDate

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (showDateHeader) {
                                        ChatDateSeparator(
                                            label = ChatTimeFormatter.formatDateSeparator(msg.createdAt),
                                        )
                                    }
                                    ChatMessageBubbleRow(
                                        message = msg,
                                        isMine = isMine,
                                        isPartnerOnline = uiState.isPartnerOnline,
                                        replyTarget = replyTarget,
                                        replySenderLabel = replySender,
                                        currentUserId = uiState.currentUserId,
                                        playbackState = playbackState,
                                        onLongPress = { onMessageLongPress(msg) },
                                        onSwipeReply = { onSwipeReply(msg) },
                                        onImageClick = onImageClick,
                                        onVoicePlayToggle = { onVoicePlayToggle(msg) },
                                        onReactionTap = { emoji -> onReactionTap(msg, emoji) },
                                        onRetryClick = { onRetryMessage(msg) },
                                    )
                                }
                            }

                            if (uiState.isLoadingOlder) {
                                item(key = "loading_older") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(MzsSpacing.md),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            color = MzsPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reply banner
            AnimatedVisibility(visible = uiState.replyingTo != null) {
                val replying = uiState.replyingTo ?: return@AnimatedVisibility
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MzsSurface)
                        .border(1.dp, MzsThemeTokens.colors.divider)
                        .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(MzsAccent),
                    )
                    Spacer(modifier = Modifier.width(MzsSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (replying.senderId == uiState.currentUserId) {
                                "Replying to yourself"
                            } else {
                                "Replying to ${uiState.partnerName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MzsAccent,
                        )
                        Text(
                            text = ChatTimeFormatter.previewTextForMessage(replying),
                            style = MaterialTheme.typography.bodySmall,
                            color = MzsTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onReplyCancel, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel reply",
                            tint = MzsTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Bottom composer bar (normal / recording / voice preview)
            when {
                uiState.recordedVoicePreview != null -> {
                    val isPlayingPreview = playbackState.activeId == ChatViewModel.PREVIEW_AUDIO_ID &&
                        playbackState.isPlaying
                    VoicePreviewComposerBar(
                        durationText = ChatTimeFormatter.formatDuration(uiState.recordedVoicePreview.durationSeconds),
                        isPlaying = isPlayingPreview,
                        onTogglePlay = onPreviewPlayToggle,
                        onDelete = onCancelPreview,
                        onSend = onSendPreview,
                    )
                }

                uiState.isRecordingVoice -> {
                    RecordingActiveBar(
                        seconds = uiState.recordingSeconds,
                        onReleaseStop = onRecordPressEnd,
                    )
                }

                else -> {
                    ChatInputBar(
                        value = uiState.messageInput,
                        onValueChange = onInputChange,
                        onPickImage = onPickImage,
                        onSendText = onSendText,
                        onRecordPressStart = onRecordPressStart,
                        onRecordPressEnd = onRecordPressEnd,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatHeaderBar(
    partnerName: String,
    partnerAvatarUrl: String?,
    isOnline: Boolean,
    isTyping: Boolean,
    lastSeenLabel: String,
    onVoiceCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MzsSurface.copy(alpha = 0.88f))
            .statusBarsPadding()
            .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartnerAvatar(
            displayName = partnerName.ifBlank { "Partner" },
            imageUrl = partnerAvatarUrl,
            size = 44.dp,
            isOnline = isOnline,
            showOfflineDot = true,
            showAccentRing = isOnline,
            cutoutColor = MzsSurface,
        )
        Spacer(modifier = Modifier.width(MzsSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = partnerName.ifBlank { "Partner" },
                style = MaterialTheme.typography.titleLarge,
                color = MzsTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when {
                    isTyping -> "typing..."
                    isOnline -> "Online"
                    else -> lastSeenLabel
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isTyping -> MzsAccent
                    isOnline -> MzsOnline
                    else -> MzsTextSecondary
                },
            )
        }
        IconButton(onClick = onVoiceCallClick) {
            Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = "Voice call",
                tint = MzsPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
        IconButton(onClick = onVideoCallClick) {
            Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = "Video call",
                tint = MzsAccent,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onSendText: () -> Unit,
    onRecordPressStart: () -> Unit,
    onRecordPressEnd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp, max = 120.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MzsSurface)
                .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(26.dp))
                .padding(start = 6.dp, end = MzsSpacing.lg, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPickImage,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = "Send image",
                    tint = MzsTextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "Message...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MzsTextTertiary,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MzsTextPrimary),
                    cursorBrush = SolidColor(MzsPrimary),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (value.isNotBlank()) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MzsGradients.primaryDiagonal)
                    .clickable(role = Role.Button, onClick = onSendText),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send message",
                    tint = MzsTextPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        } else {
            // Hold to record voice note
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MzsGradients.primaryDiagonal)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onRecordPressStart()
                                tryAwaitRelease()
                                onRecordPressEnd()
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Hold to record voice note",
                    tint = MzsTextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun RecordingActiveBar(
    seconds: Int,
    onReleaseStop: () -> Unit,
) {
    val pulse by rememberInfiniteTransition(label = "recPulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "recAlpha",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm)
            .height(50.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(MzsErrorContainer)
            .border(1.dp, MzsError.copy(alpha = 0.5f), RoundedCornerShape(26.dp))
            .padding(horizontal = MzsSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(MzsError),
            )
            Spacer(modifier = Modifier.width(MzsSpacing.md))
            Text(
                text = "Recording ${ChatTimeFormatter.formatDuration(seconds)}",
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = MzsTextPrimary,
            )
        }
        Text(
            text = "Tap to stop",
            style = MaterialTheme.typography.labelMedium,
            color = MzsError,
            modifier = Modifier.clickable(onClick = onReleaseStop),
        )
    }
}

@Composable
private fun VoicePreviewComposerBar(
    durationText: String,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onDelete: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MzsSpacing.md, vertical = MzsSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MzsSurface)
                .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(26.dp))
                .padding(horizontal = MzsSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Discard recording",
                    tint = MzsError,
                )
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Preview recording",
                    tint = MzsPrimary,
                )
            }
            Text(
                text = "Voice note · $durationText",
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MzsTextPrimary,
            )
        }
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(MzsGradients.primaryDiagonal)
                .clickable(role = Role.Button, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Send voice note",
                tint = MzsTextPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun SheetActionItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(MzsSurfaceVariant.copy(alpha = 0.65f))
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(MzsSpacing.md))
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = tint)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F, heightDp = 820)
@Composable
private fun ChatScreenPreview() {
    val sampleMessages = listOf(
        ChatMessage(
            id = "m4",
            roomId = "r1",
            senderId = "me",
            type = MessageType.TEXT,
            content = "Starting it right now! 🍿",
            replyToId = "m3",
            createdAt = "2026-12-30T16:28:00Z",
            deliveryStatus = MessageDeliveryStatus.DELIVERED,
        ),
        ChatMessage(
            id = "m3",
            roomId = "r1",
            senderId = "partner",
            type = MessageType.VOICE,
            content = "12",
            voiceDurationSeconds = 12,
            createdAt = "2026-12-30T16:26:00Z",
            reactions = listOf(
                MessageReaction("rx1", "m3", "me", "💜"),
            ),
        ),
        ChatMessage(
            id = "m2",
            roomId = "r1",
            senderId = "me",
            type = MessageType.TEXT,
            content = "Movie night in 5?",
            createdAt = "2026-12-30T16:24:00Z",
            readAt = "2026-12-30T16:24:20Z",
            deliveryStatus = MessageDeliveryStatus.READ,
        ),
        ChatMessage(
            id = "m1",
            roomId = "r1",
            senderId = "partner",
            type = MessageType.TEXT,
            content = "Hey! Just got home, miss you ✨",
            createdAt = "2026-12-30T16:20:00Z",
        ),
    )

    MZSTheme {
        ChatContent(
            uiState = ChatUiState(
                isLoading = false,
                currentUserId = "me",
                partnerName = "Maya",
                isPartnerOnline = true,
                messages = sampleMessages,
            ),
            playbackState = VoicePlaybackState(),
            bottomBarPadding = MzsBottomNavReservedHeight,
            onInputChange = {},
            onSendText = {},
            onSendQuickHello = {},
            onPickImage = {},
            onRecordPressStart = {},
            onRecordPressEnd = {},
            onPreviewPlayToggle = {},
            onCancelPreview = {},
            onSendPreview = {},
            onLoadOlder = {},
            onRetryLoad = {},
            onReplyCancel = {},
            onMessageLongPress = {},
            onSwipeReply = {},
            onImageClick = {},
            onVoicePlayToggle = {},
            onReactionTap = { _, _ -> },
            onRetryMessage = {},
            onDismissBanner = {},
        )
    }
}
