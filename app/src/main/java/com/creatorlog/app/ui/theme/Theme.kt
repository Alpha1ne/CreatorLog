package com.creatorlog.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class CreatorLogStatusColors(val success: Color, val warning: Color)
private val LightStatusColors = CreatorLogStatusColors(CreatorLogPalette.SuccessLight, CreatorLogPalette.WarningLight)
private val DarkStatusColors = CreatorLogStatusColors(CreatorLogPalette.SuccessDark, CreatorLogPalette.WarningDark)
private val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }
val creatorLogStatusColors: CreatorLogStatusColors
    @Composable get() = LocalStatusColors.current

private val DarkColorScheme = darkColorScheme(
    primary = CreatorLogPalette.PrimaryDark,
    onPrimary = CreatorLogPalette.OnPrimaryDark,
    primaryContainer = CreatorLogPalette.SelectedDark,
    onPrimaryContainer = TextPrimaryDark,
    inversePrimary = CreatorLogPalette.PrimaryLight,
    secondary = CreatorLogPalette.SecondaryDark,
    onSecondary = CreatorLogPalette.OnPrimaryDark,
    secondaryContainer = CreatorLogPalette.SupportingDark,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = CreatorLogPalette.AccentDark,
    onTertiary = CreatorLogPalette.OnPrimaryDark,
    tertiaryContainer = CreatorLogPalette.AccentContainerDark,
    onTertiaryContainer = CreatorLogPalette.AccentDark,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = CreatorLogPalette.SupportingDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceTint = CreatorLogPalette.PrimaryDark,
    inverseSurface = BackgroundLight,
    inverseOnSurface = TextPrimaryLight,
    outline = CreatorLogPalette.OutlineDark,
    outlineVariant = DividerDark,
    error = CreatorLogPalette.ErrorDark,
    onError = CreatorLogPalette.OnPrimaryDark,
    errorContainer = CreatorLogPalette.ErrorContainerDark,
    onErrorContainer = CreatorLogPalette.ErrorDark,
    scrim = Color.Black,
    surfaceBright = CreatorLogPalette.SupportingDark,
    surfaceDim = BackgroundDark,
    surfaceContainerLowest = CreatorLogPalette.OnPrimaryDark,
    surfaceContainerLow = BackgroundDark,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = CreatorLogPalette.SupportingDark,
    surfaceContainerHighest = CreatorLogPalette.SelectedDark
)

private val LightColorScheme = lightColorScheme(
    primary = CreatorLogPalette.PrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CreatorLogPalette.SelectedLight,
    onPrimaryContainer = CreatorLogPalette.PrimaryLight,
    inversePrimary = CreatorLogPalette.PrimaryDark,
    secondary = CreatorLogPalette.SecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = CreatorLogPalette.SupportingLight,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = CreatorLogPalette.AccentLight,
    onTertiary = Color.White,
    tertiaryContainer = CreatorLogPalette.AccentContainerLight,
    onTertiaryContainer = CreatorLogPalette.AccentLight,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = CreatorLogPalette.SupportingLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceTint = CreatorLogPalette.PrimaryLight,
    inverseSurface = SurfaceDark,
    inverseOnSurface = TextPrimaryDark,
    outline = CreatorLogPalette.OutlineLight,
    outlineVariant = DividerLight,
    error = CreatorLogPalette.ErrorLight,
    onError = Color.White,
    errorContainer = CreatorLogPalette.ErrorContainerLight,
    onErrorContainer = CreatorLogPalette.ErrorLight,
    scrim = Color.Black,
    surfaceBright = SurfaceLight,
    surfaceDim = CreatorLogPalette.SupportingLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = BackgroundLight,
    surfaceContainer = CreatorLogPalette.SupportingLight,
    surfaceContainerHigh = CreatorLogPalette.SelectedLight,
    surfaceContainerHighest = DividerLight
)

private val CreatorLogShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(DesignSystem.CornerRadiusSmall),
    medium = RoundedCornerShape(DesignSystem.CornerRadiusMedium),
    large = RoundedCornerShape(DesignSystem.CornerRadiusLarge),
    extraLarge = RoundedCornerShape(DesignSystem.CornerRadiusLarge)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalStatusColors provides if (darkTheme) DarkStatusColors else LightStatusColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            shapes = CreatorLogShapes,
            content = content
        )
    }
}
