package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class KronoFontColorPreset(
  val key: String,
  val label: String,
  val description: String,
  val primary: Color,
  val secondary: Color,
  val muted: Color,
) {
  PURE_PEARL(
    key = "PURE_PEARL",
    label = "Pure Pearl",
    description = "Crisp white glass legibility",
    primary = Color(0xFFFFFFFF),
    secondary = Color(0xFFEAF5FC),
    muted = Color(0xFFC8DCEB),
  ),
  ICE_CRYSTAL(
    key = "ICE_CRYSTAL",
    label = "Ice Cyan",
    description = "Luminous arctic cyan ink",
    primary = Color(0xFFE8FBFF),
    secondary = Color(0xFFAEE8FF),
    muted = Color(0xFF7ED4FA),
  ),
  EMERALD_MINT(
    key = "EMERALD_MINT",
    label = "Emerald Mint",
    description = "Fresh liquid mint contrast",
    primary = Color(0xFFE9FFF7),
    secondary = Color(0xFFAAFFE1),
    muted = Color(0xFF76E9C0),
  ),
  WARM_GOLD(
    key = "WARM_GOLD",
    label = "Warm Champagne",
    description = "Soft golden pearl warmth",
    primary = Color(0xFFFFFAED),
    secondary = Color(0xFFFFE5A8),
    muted = Color(0xFFF3C87B),
  );

  companion object {
    fun fromKey(key: String?): KronoFontColorPreset =
      entries.firstOrNull { it.key == key } ?: PURE_PEARL
  }
}

enum class KronoFontStylePreset(
  val key: String,
  val label: String,
  val description: String,
) {
  CRISP_GLASS(
    key = "CRISP_GLASS",
    label = "Crisp Glass",
    description = "Space Grotesk display + Plus Jakarta body",
  ),
  MODERN_SANS(
    key = "MODERN_SANS",
    label = "Modern Sans",
    description = "Unified rounded Plus Jakarta Sans",
  ),
  GEOMETRIC_DISPLAY(
    key = "GEOMETRIC_DISPLAY",
    label = "Geometric",
    description = "Architectural Space Grotesk everywhere",
  ),
  TECHNICAL_MONO(
    key = "TECHNICAL_MONO",
    label = "Mono Precision",
    description = "Tabular JetBrains Mono clarity",
  );

  companion object {
    fun fromKey(key: String?): KronoFontStylePreset =
      entries.firstOrNull { it.key == key } ?: CRISP_GLASS
  }
}

enum class KronoLetterSpacing(
  val key: String,
  val label: String,
  val extraSp: Float,
) {
  COMPACT(key = "COMPACT", label = "Compact", extraSp = 0.0f),
  BALANCED(key = "BALANCED", label = "Balanced", extraSp = 0.30f),
  WIDE(key = "WIDE", label = "Wide", extraSp = 0.65f);

  companion object {
    fun fromKey(key: String?): KronoLetterSpacing =
      entries.firstOrNull { it.key == key } ?: BALANCED
  }
}

data class AppearancePrefs(
  val customStyleEnabled: Boolean = true,
  val fontColorPreset: KronoFontColorPreset = KronoFontColorPreset.PURE_PEARL,
  val fontStylePreset: KronoFontStylePreset = KronoFontStylePreset.CRISP_GLASS,
  val boldWeightBoost: Boolean = true,
  val letterSpacing: KronoLetterSpacing = KronoLetterSpacing.BALANCED,
  val opticalTextCrispness: Boolean = true,
  val actionSoundsEnabled: Boolean = true,
)
