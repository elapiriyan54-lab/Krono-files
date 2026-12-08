package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun buildKronoColorScheme(textColors: KronoTextColors): ColorScheme =
  lightColorScheme(
    primary = IceCyan,
    onPrimary = FrostedPearl,
    primaryContainer = CrystalHighlight,
    onPrimaryContainer = ActiveAccentCyan,
    secondary = PrismaticViolet,
    onSecondary = FrostedPearl,
    secondaryContainer = NeonVioletSoft,
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = MoltenAmber,
    onTertiary = FrostedPearl,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = WarmAmberDeep,
    background = BackdropTop,
    onBackground = textColors.primary,
    surface = GlassSurfaceBase,
    onSurface = textColors.primary,
    surfaceVariant = GlassLowerDepth,
    onSurfaceVariant = textColors.secondary,
    outline = GlassBorderSubtle,
    error = NeonRed,
    onError = FrostedPearl,
  )

private val KronoShapes =
  Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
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
