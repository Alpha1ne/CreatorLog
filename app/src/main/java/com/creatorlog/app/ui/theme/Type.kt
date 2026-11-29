package com.creatorlog.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun creatorTextStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Float = 0f
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp
)

// Define every Material role so default display sizes cannot bypass this scale.
val Typography = Typography(
    displayLarge = creatorTextStyle(32, 40, FontWeight.SemiBold, -0.5f),
    displayMedium = creatorTextStyle(30, 38, FontWeight.SemiBold, -0.4f),
    displaySmall = creatorTextStyle(28, 36, FontWeight.SemiBold, -0.3f),
    headlineLarge = creatorTextStyle(28, 36, FontWeight.SemiBold, -0.3f),
    headlineMedium = creatorTextStyle(26, 32, FontWeight.SemiBold, -0.2f),
    headlineSmall = creatorTextStyle(24, 30, FontWeight.SemiBold, -0.2f),
    titleLarge = creatorTextStyle(24, 30, FontWeight.SemiBold, -0.2f),
    titleMedium = creatorTextStyle(18, 24, FontWeight.SemiBold),
    titleSmall = creatorTextStyle(16, 22, FontWeight.Medium),
    bodyLarge = creatorTextStyle(16, 24),
    bodyMedium = creatorTextStyle(15, 22),
    bodySmall = creatorTextStyle(13, 20),
    labelLarge = creatorTextStyle(14, 20, FontWeight.Medium),
    labelMedium = creatorTextStyle(13, 18, FontWeight.Medium),
    labelSmall = creatorTextStyle(12, 16, FontWeight.Medium)
)
