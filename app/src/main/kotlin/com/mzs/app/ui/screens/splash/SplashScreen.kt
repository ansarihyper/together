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
    onNavigate: (SplashDestination) -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.destination) {
        uiState.destination?.let(onNavigate)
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
        targetValue = if (visible) 1f else 0.88f,
        animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
        label = "splashScale",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MzsBackground),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsPrimary.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(size.width * 0.34f, size.height * 0.38f),
                    radius = size.minDimension * 0.74f,
                ),
                center = Offset(size.width * 0.34f, size.height * 0.38f),
                radius = size.minDimension * 0.74f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MzsAccent.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.70f, size.height * 0.56f),
                    radius = size.minDimension * 0.58f,
                ),
                center = Offset(size.width * 0.70f, size.height * 0.56f),
                radius = size.minDimension * 0.58f,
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
            MzsBrandMark(modifier = Modifier.size(104.dp))
            Spacer(modifier = Modifier.height(MzsSpacing.xl))
            Text(
                text = "MZS",
                style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 7.sp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(MzsSpacing.xs))
            Text(
                text = "Watch. Listen. Together.",
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.6.sp),
                color = MzsTextSecondary,
            )
        }

        Text(
            text = "PRIVATE SPACE FOR TWO",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            color = MzsThemeTokens.colors.textTertiary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = MzsSpacing.xxl),
        )
    }
}

/**
 * MZS brand mark: two overlapping circles with a uniting white heart,
 * rendered with a purple (#8B5CF6) to pink (#EC4899) gradient.
 */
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
        Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            val w = size.width
            val h = size.height
            val cy = h * 0.5f
            val r = minOf(w, h) * 0.30f

            // Left overlapping circle (purple -> violet)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF8B5CF6), Color(0xFFA855F7)),
                    start = Offset(w * 0.1f, cy - r),
                    end = Offset(w * 0.62f, cy + r),
                ),
                radius = r,
                center = Offset(w * 0.36f, cy),
                alpha = 0.92f,
            )
            // Right overlapping circle (magenta -> pink)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFC026D3), Color(0xFFEC4899)),
                    start = Offset(w * 0.38f, cy - r),
                    end = Offset(w * 0.9f, cy + r),
                ),
                radius = r,
                center = Offset(w * 0.64f, cy),
                alpha = 0.88f,
            )
            // Centered white heart uniting both halves
            val heart = Path().apply {
                val hx = w * 0.5f
                val hy = cy + h * 0.015f
                moveTo(hx, hy + r * 0.55f)
                cubicTo(hx - r * 0.95f, hy + r * 0.02f, hx - r * 0.78f, hy - r * 0.68f, hx, hy - r * 0.22f)
                cubicTo(hx + r * 0.78f, hy - r * 0.68f, hx + r * 0.95f, hy + r * 0.02f, hx, hy + r * 0.55f)
                close()
            }
            drawPath(path = heart, color = Color.White)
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
