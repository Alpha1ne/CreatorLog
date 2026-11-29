package com.creatorlog.app.ui.theme

import androidx.compose.ui.graphics.Color

// CreatorLog semantic palette. Category label constants below remain stable because
// their ARGB values are also used by the Planner's persisted colour choices.
object CreatorLogPalette {
    val PrimaryLight = Color(0xFF315F71)
    val PrimaryDark = Color(0xFF9AC7D8)
    val OnPrimaryDark = Color(0xFF10191E)
    val SecondaryLight = Color(0xFF4E626B)
    val SecondaryDark = Color(0xFFB5C8D0)
    val AccentLight = Color(0xFF795A2B)
    val AccentDark = Color(0xFFD9B87F)
    val SelectedLight = Color(0xFFDCEBF1)
    val SelectedDark = Color(0xFF29444F)
    val SupportingLight = Color(0xFFE8EEF1)
    val SupportingDark = Color(0xFF28363D)
    val OutlineLight = Color(0xFF71838C)
    val OutlineDark = Color(0xFF8299A4)
    val SuccessLight = Color(0xFF286447)
    val SuccessDark = Color(0xFF96D3AF)
    val WarningLight = Color(0xFF79500F)
    val WarningDark = Color(0xFFE7BF78)
    val ErrorLight = Color(0xFFAA363F)
    val ErrorDark = Color(0xFFFFADB2)
    val ErrorContainerLight = Color(0xFFFFE8EA)
    val ErrorContainerDark = Color(0xFF4B252C)
    val AccentContainerLight = Color(0xFFF1E6D3)
    val AccentContainerDark = Color(0xFF403525)
}

// Legacy screen accents and stored category colours; migrate screen usage in its phase.
val PrimaryBlue = Color(0xFF5B5BD6)
val SecondaryPurple = Color(0xFF7C3AED)
val AccentAzure = Color(0xFF3B82F6)

// --- Light Theme ---
val BackgroundLight = Color(0xFFF4F6F7)
val SurfaceLight = Color(0xFFFFFFFF)
val TextPrimaryLight = Color(0xFF20282D)
val TextSecondaryLight = Color(0xFF55636B)
val DividerLight = Color(0xFFCED9DE)

// --- Dark Theme ---
val BackgroundDark = Color(0xFF161F24)
val SurfaceDark = Color(0xFF1E2A30)
val CardDark = CreatorLogPalette.SupportingDark
val TextPrimaryDark = Color(0xFFE5EDF0)
val TextSecondaryDark = Color(0xFFACBBC2)
val DividerDark = Color(0xFF42565F)

// --- Status Colors ---
val StatusPosted = Color(0xFF22C55E)
val StatusScheduled = Color(0xFFF59E0B)
val StatusReminder = Color(0xFFEF4444)
val StatusDuplicate = Color(0xFF8B5CF6)

// --- Gradient Pairs ---
val HeroGradientStart = PrimaryBlue
val HeroGradientEnd = SecondaryPurple
val CalendarHeaderStart = PrimaryBlue
val CalendarHeaderEnd = Color(0xFF4338CA)
val AnalyticsGradientStart = AccentAzure
val AnalyticsGradientEnd = PrimaryBlue
