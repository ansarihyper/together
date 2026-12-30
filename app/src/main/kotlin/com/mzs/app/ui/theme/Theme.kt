package com.mzs.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MzsDarkColorScheme = darkColorScheme(
    primary = MzsPrimary,
    onPrimary = MzsTextPrimary,
    primaryContainer = MzsPrimaryDeep,
    onPrimaryContainer = MzsTextPrimary,
    secondary = MzsAccent,
    onSecondary = MzsTextPrimary,
    secondaryContainer = MzsSurfaceVariant,
    onSecondaryContainer = MzsTextPrimary,
    tertiary = MzsPrimarySoft,
    onTertiary = MzsBackground,
    background = MzsBackground,
    onBackground = MzsTextPrimary,
    surface = MzsSurface,
    onSurface = MzsTextPrimary,
    surfaceVariant = MzsSurfaceVariant,
    onSurfaceVariant = MzsTextSecondary,
    surfaceContainerLowest = MzsBackground,
    surfaceContainerLow = Color(0xFF140E27),
    surfaceContainer = MzsSurface,
    surfaceContainerHigh = MzsSurfaceVariant,
    surfaceContainerHighest = MzsSurfaceHighlight,
    outline = MzsGlassBorderTop,
    outlineVariant = MzsDivider,
    error = MzsError,
    onError = MzsBackground,
    errorContainer = MzsErrorContainer,
    onErrorContainer = MzsError,
    scrim = MzsScrim,
)

@Immutable
data class MzsExtendedColors(
    val textTertiary: Color = MzsTextTertiary,
    val glassFill: Color = MzsGlassFill,
    val glassFillSubtle: Color = MzsGlassFillSubtle,
    val glassFillStrong: Color = MzsGlassFillStrong,
    val glassBorderTop: Color = MzsGlassBorderTop,
    val glassBorderBottom: Color = MzsGlassBorderBottom,
    val divider: Color = MzsDivider,
    val online: Color = MzsOnline,
    val offline: Color = MzsOffline,
    val scrim: Color = MzsScrim,
)

object MzsGradients {
    val primaryHorizontal = Brush.horizontalGradient(
        colors = listOf(MzsPrimary, MzsAccent),
    )

    val primaryDiagonal = Brush.linearGradient(
        colors = listOf(MzsPrimary, MzsPrimarySoft, MzsAccent),
    )

    val primarySoftRing = Brush.linearGradient(
        colors = listOf(MzsPrimary, MzsAccent),
    )

    val glassBorder = Brush.verticalGradient(
        colors = listOf(MzsGlassBorderTop, MzsGlassBorderBottom),
    )

    val glassSheen = Brush.verticalGradient(
        colors = listOf(MzsGlassSheenTop, Color.Transparent),
    )

    val artScrim = Brush.verticalGradient(
        colors = listOf(
            Color.Transparent,
            MzsBackground.copy(alpha = 0.25f),
            MzsBackground.copy(alpha = 0.90f),
        ),
    )
}

object MzsSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
    val screenHorizontal = 20.dp
}

val LocalMzsExtendedColors = staticCompositionLocalOf { MzsExtendedColors() }

object MzsThemeTokens {
    val colors: MzsExtendedColors
        @Composable get() = LocalMzsExtendedColors.current
}

/**
 * Dark-only Material 3 theme for MZS.
 * System bar appearance is configured via `enableEdgeToEdge` in MainActivity.
 */
@Composable
fun MZSTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMzsExtendedColors provides MzsExtendedColors()) {
        MaterialTheme(
            colorScheme = MzsDarkColorScheme,
            typography = MzsTypography,
            shapes = MzsShapes,
            content = content,
        )
    }
}
