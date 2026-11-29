package com.creatorlog.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Presentation-only palette; follows the app's selected theme, not the system setting. */
data class ReferencePalette(
    val background: Color, val surface: Color, val ink: Color,
    val secondary: Color, val accent: Color, val soft: Color, val edge: Color
)

val referencePalette: ReferencePalette
    @Composable get() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        ReferencePalette(Color(0xFF142620), Color(0xFF21372F), Color(0xFFF2F3E9),
            Color(0xFFBBCBC0), Color(0xFFA9D7BC), Color(0xFF344E41), Color(0xFF456052))
    } else {
        ReferencePalette(Color(0xFFF6F2EB), Color(0xFFFFFCF7), Color(0xFF162C25),
            Color(0xFF526158), Color(0xFF28634F), Color(0xFFE4EBDD), Color(0xFFFFFFFF))
    }
