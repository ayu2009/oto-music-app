package com.example.otomusic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * Soft "glass" surface: a gentle accent-tinted gradient fill plus a
 * light-catching hairline border. Pure Compose, fully offline.
 */
fun Modifier.otoGlass(base: Color, accent: Color, shape: Shape): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(lerp(base, accent, 0.06f), base)
            )
        )
        .border(
            BorderStroke(
                1.dp,
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.04f))
                )
            ),
            shape
        )
