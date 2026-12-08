package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R

val SpaceGroteskFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val PlusJakartaFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))

val KronoTypography =
  Typography(
    displaySmall =
      TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
      ),
    headlineSmall =
      TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
      ),
    titleSmall =
      TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
      ),
    bodySmall =
      TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
      ),
    labelLarge =
      TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp,
      ),
  )

private fun boostWeight(weight: FontWeight, enabled: Boolean): FontWeight {
  if (!enabled) return weight
  return when (weight) {
    FontWeight.Light,
    FontWeight.Normal -> FontWeight.Medium
    FontWeight.Medium -> FontWeight.SemiBold
    FontWeight.SemiBold -> FontWeight.Bold
    FontWeight.Bold -> FontWeight.ExtraBold
    else -> weight
  }
}

private fun addSpacing(base: TextUnit, extraSp: Float): TextUnit {
  if (extraSp == 0f) return base
  val baseVal = if (base == TextUnit.Unspecified) 0f else base.value
  return (baseVal + extraSp).sp
}

fun kronoTypographyFor(prefs: AppearancePrefs): Typography {
  if (!prefs.customStyleEnabled) return KronoTypography

  val (displayFamily, bodyFamily, labelFamily) =
    when (prefs.fontStylePreset) {
      KronoFontStylePreset.CRISP_GLASS -> Triple(SpaceGroteskFamily, PlusJakartaFamily, JetBrainsMonoFamily)
      KronoFontStylePreset.MODERN_SANS -> Triple(PlusJakartaFamily, PlusJakartaFamily, PlusJakartaFamily)
      KronoFontStylePreset.GEOMETRIC_DISPLAY -> Triple(SpaceGroteskFamily, SpaceGroteskFamily, JetBrainsMonoFamily)
      KronoFontStylePreset.TECHNICAL_MONO -> Triple(JetBrainsMonoFamily, JetBrainsMonoFamily, JetBrainsMonoFamily)
    }

  val crispShadow: Shadow? =
    if (prefs.opticalTextCrispness) {
      Shadow(
        color = Color(0x1E1E293B),
        offset = Offset(0f, 1.0f),
        blurRadius = 2.0f,
      )
    } else {
      null
    }

  val extraSp = prefs.letterSpacing.extraSp

  fun TextStyle.tuned(family: FontFamily, spacingScale: Float = 1f): TextStyle =
    copy(
      fontFamily = family,
      fontWeight = boostWeight(fontWeight ?: FontWeight.Normal, prefs.boldWeightBoost),
      letterSpacing = addSpacing(letterSpacing, extraSp * spacingScale),
      shadow = crispShadow,
    )

  return Typography(
    displaySmall = KronoTypography.displaySmall.tuned(displayFamily, spacingScale = 0.6f),
    headlineMedium = KronoTypography.headlineMedium.tuned(displayFamily, spacingScale = 0.7f),
    headlineSmall = KronoTypography.headlineSmall.tuned(displayFamily, spacingScale = 0.85f),
    titleLarge = KronoTypography.titleLarge.tuned(displayFamily, spacingScale = 0.9f),
    titleMedium = KronoTypography.titleMedium.tuned(bodyFamily),
    titleSmall = KronoTypography.titleSmall.tuned(bodyFamily),
    bodyLarge = KronoTypography.bodyLarge.tuned(bodyFamily),
    bodyMedium = KronoTypography.bodyMedium.tuned(bodyFamily),
    bodySmall = KronoTypography.bodySmall.tuned(bodyFamily),
    labelLarge = KronoTypography.labelLarge.tuned(bodyFamily),
    labelMedium = KronoTypography.labelMedium.tuned(labelFamily),
    labelSmall = KronoTypography.labelSmall.tuned(labelFamily),
  )
}
