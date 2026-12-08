package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.model.ChronoMoodMode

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
    label = "Deep Slate",
    description = "Crisp graphite ink on matte clay",
    primary = Color(0xFF1E293B),
    secondary = Color(0xFF475569),
    muted = Color(0xFF64748B),
  ),
  ICE_CRYSTAL(
    key = "ICE_CRYSTAL",
    label = "Ocean Cobalt",
    description = "Deep cerulean-blue clay contrast",
    primary = Color(0xFF0C4A6E),
    secondary = Color(0xFF0369A1),
    muted = Color(0xFF0284C7),
  ),
  EMERALD_MINT(
    key = "EMERALD_MINT",
    label = "Forest Emerald",
    description = "Rich emerald-ink clarity",
    primary = Color(0xFF064E3B),
    secondary = Color(0xFF047857),
    muted = Color(0xFF059669),
  ),
  WARM_GOLD(
    key = "WARM_GOLD",
    label = "Warm Espresso",
    description = "Warm bronze-amber contrast",
    primary = Color(0xFF451A03),
    secondary = Color(0xFF78350F),
    muted = Color(0xFF92400E),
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
    label = "Soft Clay Sans",
    description = "Space Grotesk display + Plus Jakarta body",
  ),
  MODERN_SANS(
    key = "MODERN_SANS",
    label = "Modern Rounded",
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
  val chronoMoodMode: ChronoMoodMode = ChronoMoodMode.AUTO,
)
