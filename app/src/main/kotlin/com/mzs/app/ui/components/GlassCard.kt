package com.mzs.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

/**
 * Translucent dark glass container with a specular top sheen and hairline gradient border.
 * Uses layered alpha fills rather than RenderEffect blur so it stays crisp and fast on API 26+.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(MzsRadii.card),
    containerColor: Color = MzsThemeTokens.colors.glassFill,
    borderBrush: Brush = MzsGradients.glassBorder,
    borderWidth: Dp = 1.dp,
    contentPadding: PaddingValues = PaddingValues(MzsSpacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = MzsPrimary.copy(alpha = 0.25f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .background(MzsGradients.glassSheen)
            .border(width = borderWidth, brush = borderBrush, shape = shape)
            .then(clickModifier),
    ) {
        CompositionLocalProvider(LocalContentColor provides MzsTextPrimary) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun GlassCardPreview() {
    MZSTheme {
        Surface(color = MzsBackground) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Text(
                    text = "Glass Surface",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Subtle translucent layering with hairline borders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MzsTextSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
