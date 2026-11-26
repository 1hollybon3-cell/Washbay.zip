package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val DaylightColorScheme =
  lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = PureCardSurface,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = DeepCobaltInk,
    secondary = AquaSecondary,
    onSecondary = PureCardSurface,
    secondaryContainer = AquaContainer,
    onSecondaryContainer = DeepAquaInk,
    tertiary = EmeraldGreen,
    onTertiary = PureCardSurface,
    tertiaryContainer = EmeraldSurface,
    onTertiaryContainer = EmeraldGreen,
    error = CrimsonAlert,
    onError = PureCardSurface,
    errorContainer = CrimsonSurface,
    onErrorContainer = CrimsonAlert,
    background = DaylightCanvas,
    onBackground = DeepNavyInk,
    surface = PureCardSurface,
    onSurface = DeepNavyInk,
    surfaceVariant = ElevatedTintSurface,
    onSurfaceVariant = SlateSecondaryInk,
    outline = CrispBorder,
    outlineVariant = CrispBorder,
  )

val WashBayShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
  )

@Composable
fun WashBayTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = DaylightColorScheme,
    typography = WashBayTypography,
    shapes = WashBayShapes,
    content = content,
  )
}
