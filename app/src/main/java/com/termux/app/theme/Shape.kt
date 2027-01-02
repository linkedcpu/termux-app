package com.termux.app.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

fun getDynamicShapes(baseRadius: Int) = Shapes(
    extraSmall = RoundedCornerShape((baseRadius * 0.25f).toInt().dp),
    small = RoundedCornerShape((baseRadius * 0.5f).toInt().dp),
    medium = RoundedCornerShape(baseRadius.dp),
    large = RoundedCornerShape((baseRadius * 1.5f).toInt().dp),
    extraLarge = RoundedCornerShape((baseRadius * 2f).toInt().dp)
)
