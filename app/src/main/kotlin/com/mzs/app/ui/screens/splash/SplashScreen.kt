package com.mzs.app.ui.screens.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun SplashScreen(
    onNavigateToLogin: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isReady) {
        if (uiState.isReady) {
            onNavigateToLogin()
        }
    }

    SplashContent()
}

@Composable
fun SplashContent(
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splashAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.90f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "splashScale",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        // Subtle ambient violet/pink glow behind emblem
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.35f, size.height * 0.38f),
                    radius = size.minDimension * 0.72f,
                ),
                center = Offset(size.width * 0.35f, size.height * 0.38f),
                radius = size.minDimension * 0.72f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.72f, size.height * 0.56f),
                    radius = size.minDimension * 0.56f,
                ),
                center = Offset(size.width * 0.72f, size.height * 0.56f),
                radius = size.minDimension * 0.56f,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MzsBrandMark(modifier = Modifier.size(92.dp))
            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            Text(
                text = "MZS",
                style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 6.sp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.sm))
            Text(
                text = "Phase 1 · Design System",
                style = MaterialTheme.typography.bodyMedium,
                color = MzsTextSecondary,
            )
        }

        Text(
            text = "DARK · MINIMAL",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            color = MzsThemeTokens.colors.textTertiary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = MzsSpacing.xxl),
        )
    }
}

@Composable
internal fun MzsBrandMark(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MzsThemeTokens.colors.glassFill)
            .border(width = 1.dp, brush = MzsGradients.glassBorder, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(0f, h * 0.88f)
                lineTo(0f, h * 0.16f)
                lineTo(w * 0.5f, h * 0.62f)
                lineTo(w, h * 0.16f)
                lineTo(w, h * 0.88f)
            }
            drawPath(
                path = path,
                brush = MzsGradients.primaryDiagonal,
                style = Stroke(
                    width = w * 0.16f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawCircle(
                color = MzsAccent,
                radius = w * 0.085f,
                center = Offset(w * 0.5f, h * 0.12f),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun SplashScreenPreview() {
    MZSTheme {
        SplashContent()
    }
}
