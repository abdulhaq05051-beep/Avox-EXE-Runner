package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorAlphaOutline = HairlineBorder.copy(alpha = 0.55f)

private val WinBoxDarkColorScheme = darkColorScheme(
  primary = CyanPrimary,
  onPrimary = CyanOnPrimary,
  primaryContainer = CyanContainer,
  onPrimaryContainer = CyanOnContainer,
  secondary = IndigoSecondary,
  onSecondary = ObsidianBg,
  secondaryContainer = IndigoContainer,
  onSecondaryContainer = IndigoOnContainer,
  tertiary = EmeraldAccent,
  onTertiary = ObsidianBg,
  tertiaryContainer = EmeraldContainer,
  onTertiaryContainer = EmeraldAccent,
  background = ObsidianBg,
  onBackground = TextPrimary,
  surface = SlateSurface,
  onSurface = TextPrimary,
  surfaceVariant = SlateSurfaceHigh,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLowest = ObsidianBg,
  surfaceContainerLow = SlateSurface,
  surfaceContainer = SlateSurfaceContainer,
  surfaceContainerHigh = SlateSurfaceHigh,
  surfaceContainerHighest = SlateSurfaceHighest,
  outline = HairlineBorder,
  outlineVariant = ColorAlphaOutline,
  error = CoralError,
  onError = ObsidianBg,
  errorContainer = CoralContainer,
  onErrorContainer = CoralError
)

val WinBoxShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun WinBoxTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = WinBoxDarkColorScheme,
    typography = Typography,
    shapes = WinBoxShapes,
    content = content
  )
}
