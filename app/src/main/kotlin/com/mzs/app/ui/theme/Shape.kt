package com.mzs.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object MzsRadii {
    val xs = 8.dp
    val sm = 12.dp
    val field = 16.dp
    val md = 18.dp
    val albumArt = 22.dp
    val card = 24.dp
    val button = 28.dp
    val sheet = 28.dp
    val pill = 50.dp
}

val MzsShapes = Shapes(
    extraSmall = RoundedCornerShape(MzsRadii.xs),
    small = RoundedCornerShape(MzsRadii.sm),
    medium = RoundedCornerShape(MzsRadii.field),
    large = RoundedCornerShape(MzsRadii.card),
    extraLarge = RoundedCornerShape(MzsRadii.sheet),
)
