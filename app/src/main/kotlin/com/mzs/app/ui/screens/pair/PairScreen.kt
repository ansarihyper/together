package com.mzs.app.ui.screens.pair

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.domain.model.Room
import com.mzs.app.ui.components.GlassCard
import com.mzs.app.ui.components.GradientButton
import com.mzs.app.ui.components.MzsTopBar
import com.mzs.app.ui.components.MzsTopBarIconButton
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsErrorContainer
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsOnline
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens
import kotlinx.coroutines.delay

@Composable
fun PairScreen(
    onPaired: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: PairViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.mode) {
        if (uiState.mode is PairUiMode.Connected) {
            delay(1300L)
            onPaired()
        }
    }

    PairContent(
        uiState = uiState,
        onCreateRoom = viewModel::onCreateRoomClick,
        onShowJoin = viewModel::onShowJoinInput,
        onBackToChoose = viewModel::onBackToChoose,
        onJoinCodeChange = viewModel::onJoinCodeChange,
        onJoinSubmit = viewModel::onJoinRoomSubmit,
        onCancelRoom = viewModel::onCancelRoom,
        onRetry = viewModel::loadRoomState,
        onCopyCode = { code ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("MZS Room Code", code))
        },
        onShareCode = { code ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Join my MZS room with code: $code",
                )
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share room code"))
        },
        onEnterHome = onPaired,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
fun PairContent(
    uiState: PairUiState,
    onCreateRoom: () -> Unit,
    onShowJoin: () -> Unit,
    onBackToChoose: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinSubmit: () -> Unit,
    onCancelRoom: () -> Unit,
    onRetry: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onEnterHome: () -> Unit,
    onOpenSettings: () -> Unit,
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
                    colors = listOf(MzsPrimary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.22f),
                    radius = size.minDimension * 0.78f,
                ),
                center = Offset(size.width * 0.2f, size.height * 0.22f),
                radius = size.minDimension * 0.78f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.78f),
                    radius = size.minDimension * 0.65f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.78f),
                radius = size.minDimension * 0.65f,
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MzsTextPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                MzsTopBar(
                    title = "Pair",
                    subtitle = when (uiState.mode) {
                        is PairUiMode.WaitingForPartner -> "Waiting for partner"
                        is PairUiMode.Connected -> "Connected"
                        else -> "Link with your partner"
                    },
                    onBackClick = if (uiState.mode is PairUiMode.JoinInput) onBackToChoose else null,
                    actions = {
                        MzsTopBarIconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = MzsTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.xl),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val mode = uiState.mode) {
                    PairUiMode.Loading -> {
                        CircularProgressIndicator(
                            color = MzsPrimary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(MzsSpacing.lg))
                        Text(
                            text = "Checking your room...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MzsTextSecondary,
                        )
                    }

                    is PairUiMode.Error -> {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(MzsSpacing.xl),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MzsError,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.md))
                            Text(
                                text = "Couldn't load pairing status",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Spacer(modifier = Modifier.height(MzsSpacing.xs))
                            Text(
                                text = mode.message,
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

                    PairUiMode.Choose -> {
                        ChoosePairModeContent(
                            isSubmitting = uiState.isSubmitting,
                            errorMessage = uiState.actionError,
                            onCreateRoom = onCreateRoom,
                            onShowJoin = onShowJoin,
                        )
                    }

                    PairUiMode.JoinInput -> {
                        JoinRoomInputContent(
                            code = uiState.joinCode,
                            isSubmitting = uiState.isSubmitting,
                            errorMessage = uiState.joinError,
                            onCodeChange = onJoinCodeChange,
                            onSubmit = onJoinSubmit,
                            onBack = onBackToChoose,
                        )
                    }

                    is PairUiMode.WaitingForPartner -> {
                        WaitingForPartnerContent(
                            room = mode.room,
                            isCancelling = uiState.isCancelling,
                            errorMessage = uiState.actionError,
                            onCopyCode = onCopyCode,
                            onShareCode = onShareCode,
                            onCancelRoom = onCancelRoom,
                        )
                    }

                    is PairUiMode.Connected -> {
                        ConnectedContent(
                            partnerName = mode.partnerName,
                            onEnterHome = onEnterHome,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoosePairModeContent(
    isSubmitting: Boolean,
    errorMessage: String?,
    onCreateRoom: () -> Unit,
    onShowJoin: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Connect your space",
            style = MaterialTheme.typography.displaySmall,
            color = MzsTextPrimary,
        )
        Spacer(modifier = Modifier.height(MzsSpacing.sm))
        Text(
            text = "Create a private room for two or join with your partner's 6-digit code.",
            style = MaterialTheme.typography.bodyLarge,
            color = MzsTextSecondary,
        )

        Spacer(modifier = Modifier.height(MzsSpacing.xxl))

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(MzsSpacing.xl),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(MzsRadii.field))
                    .background(MzsGradients.primaryDiagonal),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddLink,
                    contentDescription = null,
                    tint = MzsTextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.height(MzsSpacing.lg))
            Text(
                text = "Create Room",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.xs))
            Text(
                text = "Generate a unique 6-digit invite code to share with your partner.",
                style = MaterialTheme.typography.bodyMedium,
                color = MzsTextSecondary,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.lg))
            GradientButton(
                text = "Create Room",
                onClick = onCreateRoom,
                isLoading = isSubmitting,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(MzsSpacing.lg))

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(MzsSpacing.xl),
            onClick = if (!isSubmitting) onShowJoin else null,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(MzsRadii.field))
                        .background(MzsSurfaceVariant)
                        .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.field)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = MzsAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(MzsSpacing.lg))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Join Room",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                    Text(
                        text = "Enter a 6-digit code from your partner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MzsTextSecondary,
                    )
                }
            }
        }

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            ErrorBanner(
                message = errorMessage.orEmpty(),
                modifier = Modifier.padding(top = MzsSpacing.lg),
            )
        }
    }
}

@Composable
private fun JoinRoomInputContent(
    code: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Enter invite code",
            style = MaterialTheme.typography.displaySmall,
            color = MzsTextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(MzsSpacing.sm))
        Text(
            text = "Type the 6-digit code shown on your partner's screen.",
            style = MaterialTheme.typography.bodyLarge,
            color = MzsTextSecondary,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(MzsSpacing.xxl))

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(MzsSpacing.xl),
        ) {
            SixDigitCodeField(
                code = code,
                enabled = !isSubmitting,
                isError = errorMessage != null,
                focusRequester = focusRequester,
                onCodeChange = onCodeChange,
                onDone = {
                    focusManager.clearFocus()
                    onSubmit()
                },
            )

            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                ErrorBanner(
                    message = errorMessage.orEmpty(),
                    modifier = Modifier.padding(top = MzsSpacing.lg),
                )
            }

            Spacer(modifier = Modifier.height(MzsSpacing.xl))

            GradientButton(
                text = "Join Room",
                onClick = {
                    focusManager.clearFocus()
                    onSubmit()
                },
                enabled = code.length == PairViewModel.CODE_LENGTH && !isSubmitting,
                isLoading = isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(MzsSpacing.md))

        TextButton(onClick = onBack, enabled = !isSubmitting) {
            Text(
                text = "Back to options",
                style = MaterialTheme.typography.labelLarge,
                color = MzsTextSecondary,
            )
        }
    }
}

@Composable
private fun SixDigitCodeField(
    code: String,
    enabled: Boolean,
    isError: Boolean,
    focusRequester: FocusRequester,
    onCodeChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
            ) { focusRequester.requestFocus() },
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = code,
            onValueChange = onCodeChange,
            enabled = enabled,
            singleLine = true,
            cursorBrush = SolidColor(Color.Transparent),
            textStyle = MaterialTheme.typography.headlineMedium.copy(color = Color.Transparent),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
        ) {
            for (index in 0 until PairViewModel.CODE_LENGTH) {
                val char = code.getOrNull(index)
                val isActive = index == code.length && enabled
                val borderColor = when {
                    isError -> MzsError
                    isActive -> MzsPrimary
                    char != null -> MzsPrimary.copy(alpha = 0.55f)
                    else -> MzsThemeTokens.colors.divider
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .clip(RoundedCornerShape(MzsRadii.field))
                        .background(MzsSurfaceVariant.copy(alpha = if (char != null) 0.9f else 0.55f))
                        .border(
                            width = if (isActive || isError) 1.5.dp else 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(MzsRadii.field),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = char?.toString() ?: "",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MzsTextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun WaitingForPartnerContent(
    room: Room,
    isCancelling: Boolean,
    errorMessage: String?,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onCancelRoom: () -> Unit,
) {
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000L)
            copied = false
        }
    }

    val formattedCode = remember(room.code) {
        if (room.code.length == 6) {
            "${room.code.substring(0, 3)}  ${room.code.substring(3, 6)}"
        } else {
            room.code
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PulsingRadarEmblem()

        Spacer(modifier = Modifier.height(MzsSpacing.xl))

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(MzsSpacing.xl),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "YOUR ROOM CODE",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                    color = MzsTextSecondary,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.md))
                Text(
                    text = formattedCode,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 42.sp,
                        letterSpacing = 4.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MzsTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(MzsSpacing.lg))
                WaitingDotsLabel()

                Spacer(modifier = Modifier.height(MzsSpacing.xl))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MzsSpacing.md),
                ) {
                    SecondaryActionPill(
                        text = if (copied) "Copied" else "Copy",
                        icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        tint = if (copied) MzsOnline else MzsTextPrimary,
                        onClick = {
                            onCopyCode(room.code)
                            copied = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryActionPill(
                        text = "Share",
                        icon = Icons.Rounded.Share,
                        tint = MzsAccent,
                        onClick = { onShareCode(room.code) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            ErrorBanner(
                message = errorMessage.orEmpty(),
                modifier = Modifier.padding(top = MzsSpacing.lg),
            )
        }

        Spacer(modifier = Modifier.height(MzsSpacing.lg))

        TextButton(onClick = onCancelRoom, enabled = !isCancelling) {
            Text(
                text = if (isCancelling) "Cancelling..." else "Cancel room",
                style = MaterialTheme.typography.labelLarge,
                color = MzsTextSecondary,
            )
        }
    }
}

@Composable
private fun PulsingRadarEmblem() {
    val transition = rememberInfiniteTransition(label = "waitingPulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseProgress",
    )

    Box(
        modifier = Modifier.size(124.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            listOf(progress, (progress + 0.5f) % 1f).forEach { p ->
                val radius = maxRadius * (0.42f + 0.58f * p)
                val alpha = (1f - p) * 0.45f
                drawCircle(
                    color = MzsPrimary.copy(alpha = alpha),
                    radius = radius,
                    center = center,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MzsGradients.primaryDiagonal)
                .border(1.5.dp, Color.White.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = MzsTextPrimary,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun WaitingDotsLabel() {
    val transition = rememberInfiniteTransition(label = "waitingDots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dotsPhase",
    )
    val dotCount = phase.toInt().coerceIn(0, 2) + 1
    val dots = ".".repeat(dotCount).padEnd(3, ' ')

    Text(
        text = "Waiting for partner$dots",
        style = MaterialTheme.typography.bodyMedium,
        color = MzsTextSecondary,
    )
}

@Composable
private fun ConnectedContent(
    partnerName: String,
    onEnterHome: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MzsSpacing.xxl),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MzsGradients.primaryDiagonal)
                    .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Connected",
                    tint = MzsTextPrimary,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            Text(
                text = "Connected",
                style = MaterialTheme.typography.displaySmall,
                color = MzsTextPrimary,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            Text(
                text = "You're now paired with $partnerName.",
                style = MaterialTheme.typography.bodyLarge,
                color = MzsTextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            GradientButton(
                text = "Open Home",
                onClick = onEnterHome,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SecondaryActionPill(
    text: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(MzsRadii.button))
            .background(MzsSurfaceVariant)
            .border(1.dp, MzsThemeTokens.colors.divider, RoundedCornerShape(MzsRadii.button))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MzsSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(MzsSpacing.sm))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MzsTextPrimary,
        )
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzsRadii.field))
            .background(MzsErrorContainer)
            .border(1.dp, MzsError.copy(alpha = 0.45f), RoundedCornerShape(MzsRadii.field))
            .padding(MzsSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = MzsError,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(MzsSpacing.sm))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MzsError,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun PairChoosePreview() {
    MZSTheme {
        PairContent(
            uiState = PairUiState(mode = PairUiMode.Choose),
            onCreateRoom = {},
            onShowJoin = {},
            onBackToChoose = {},
            onJoinCodeChange = {},
            onJoinSubmit = {},
            onCancelRoom = {},
            onRetry = {},
            onCopyCode = {},
            onShareCode = {},
            onEnterHome = {},
            onOpenSettings = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun PairWaitingPreview() {
    MZSTheme {
        PairContent(
            uiState = PairUiState(
                mode = PairUiMode.WaitingForPartner(
                    Room(id = "r1", code = "482917", ownerId = "u1"),
                ),
            ),
            onCreateRoom = {},
            onShowJoin = {},
            onBackToChoose = {},
            onJoinCodeChange = {},
            onJoinSubmit = {},
            onCancelRoom = {},
            onRetry = {},
            onCopyCode = {},
            onShareCode = {},
            onEnterHome = {},
            onOpenSettings = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun PairJoinPreview() {
    MZSTheme {
        PairContent(
            uiState = PairUiState(
                mode = PairUiMode.JoinInput,
                joinCode = "4829",
            ),
            onCreateRoom = {},
            onShowJoin = {},
            onBackToChoose = {},
            onJoinCodeChange = {},
            onJoinSubmit = {},
            onCancelRoom = {},
            onRetry = {},
            onCopyCode = {},
            onShareCode = {},
            onEnterHome = {},
            onOpenSettings = {},
        )
    }
}
