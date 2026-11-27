package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun buildKronoColorScheme(textColors: KronoTextColors): ColorScheme =
  darkColorScheme(
    primary = IceCyan,
    onPrimary = ObsidianDeep,
    primaryContainer = Color(0xFF0B4666),
    onPrimaryContainer = NeonCyanSoft,
    secondary = PrismaticViolet,
    onSecondary = textColors.primary,
    secondaryContainer = Color(0xFF331B5E),
    onSecondaryContainer = NeonVioletSoft,
    tertiary = WarmAmber,
    onTertiary = ObsidianDeep,
    tertiaryContainer = Color(0xFF4A2E08),
    onTertiaryContainer = WarmGold,
    background = ObsidianBg,
    onBackground = textColors.primary,
    surface = ObsidianSurface,
    onSurface = textColors.primary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = textColors.secondary,
    outline = GlassBorderSubtle,
    error = NeonRed,
    onError = textColors.primary,
  )

private val KronoShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun KronoFilesTheme(
  appearancePrefs: AppearancePrefs = AppearancePrefs(),
  content: @Composable () -> Unit,
) {
  val textColors =
    remember(appearancePrefs.customStyleEnabled, appearancePrefs.fontColorPreset) {
      if (appearancePrefs.customStyleEnabled) {
        KronoTextColors(
          primary = appearancePrefs.fontColorPreset.primary,
          secondary = appearancePrefs.fontColorPreset.secondary,
          muted = appearancePrefs.fontColorPreset.muted,
        )
      } else {
        KronoTextColors(
          primary = DefaultTextPrimary,
          secondary = DefaultTextSecondary,
          muted = DefaultTextMuted,
        )
      }
    }
  val colorScheme = remember(textColors) { buildKronoColorScheme(textColors) }
  val typography = remember(appearancePrefs) { kronoTypographyFor(appearancePrefs) }

  CompositionLocalProvider(LocalKronoTextColors provides textColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = KronoShapes,
      content = content,
    )
  }
}
