package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// KronoFiles v2.0 — Modern Tactile Claymorphism Palette
val BackdropTop = Color(0xFFEAEEF9)
val BackdropMid = Color(0xFFF3F6FD)
val BackdropBottom = Color(0xFFE5EAF8)

val GlassSurfaceBase = Color(0xFFF7F9FF)
val GlassSpecularHighlight = Color(0xFFFFFFFF)
val GlassLowerDepth = Color(0xFFE2E8F6)
val ClayRecessedWell = Color(0xFFDCE4F5)

val ObsidianDeep = BackdropTop
val ObsidianBg = BackdropMid
val ObsidianSurface = GlassSurfaceBase
val ObsidianElevated = GlassSpecularHighlight
val AbyssalTeal = GlassLowerDepth
val LiquidEmerald = Color(0xFF059669)
val MilkyFrost = Color(0xFAFFFFFF)

// Saturated High-Contrast Claymorphism Accent Pairings
// 1. Cerulean Sky & Mint Emerald (Primary Accents)
val CyanGlass = Color(0xFF0891B2)
val IceCyan = Color(0xFF0284C7)
val DeepSapphire = Color(0xFF2563EB)
val IndigoGlass = Color(0xFF4F46E5)
val NeonCyan = IceCyan
val ActiveAccentCyan = Color(0xFF0369A1)
val CrystalHighlight = Color(0xFFE0F2FE)
val NeonCyanSoft = CrystalHighlight

// 2. Soft Lavender & Electric Sky (Secondary Accent)
val PrismaticViolet = Color(0xFF7C3AED)
val ElectricBlue = Color(0xFF0EA5E9)
val NeonViolet = PrismaticViolet
val NeonVioletSoft = Color(0xFFEDE9FE)

// 3. Warm Honey & Amber Bronze (Secondary Accent)
val MoltenAmber = Color(0xFFD97706)
val WarmGold = Color(0xFFB45309)
val WarmAmber = MoltenAmber
val WarmAmberDeep = Color(0xFF92400E)

// 4. Crisp Highlight & Clay Inner Cushion Tokens
val FrostedPearl = Color(0xFFFFFFFF)
val CrystalSpecular = Color(0xFFF0F7FF)

// Status & Semantic Clay Accents
val NeonGreen = LiquidEmerald
val NeonRed = Color(0xFFDC2626)

// Soft Matte Clay Surface Fills & Inner/Outer Depth Tokens
val GlassSlateTop = Color(0xFFFCFDFF)
val GlassSlateMid = Color(0xFFF5F8FF)
val GlassSlateBottom = Color(0xFFE8EEF9)
val GlassFillHigh = Color(0x280284C7)
val GlassFillMedium = Color(0x202563EB)
val GlassFillLow = Color(0x1C4F46E5)
val GlassSurfaceDark = Color(0xFFF8FAFF)

val GlassPearlSpecular = Color(0xFAFFFFFF)
val GlassPearlHairline = Color(0xF5FFFFFF)
val GlassShadowDeep = Color(0xFF94A3C8)

val GlassBorderSubtle = Color(0x6694A3C8)
val GlassBorderCyan = Color(0xAA0284C7)
val GlassBorderSapphire = Color(0x992563EB)
val GlassBorderViolet = Color(0x997C3AED)
val GlassBorderAmber = Color(0xAAD97706)

// Baseline Non-Composable Text Color Constants (High Contrast Slate Ink on Clay)
val DefaultTextPrimary = Color(0xFF1E293B)
val DefaultTextSecondary = Color(0xFF475569)
val DefaultTextMuted = Color(0xFF64748B)

@Immutable
data class KronoTextColors(
  val primary: Color = DefaultTextPrimary,
  val secondary: Color = DefaultTextSecondary,
  val muted: Color = DefaultTextMuted,
)

val LocalKronoTextColors = staticCompositionLocalOf { KronoTextColors() }

// Dynamic Readability Text Hierarchy (adapts automatically to user's Font Color Preset)
val TextPrimary: Color
  @Composable @ReadOnlyComposable get() = LocalKronoTextColors.current.primary

val TextSecondary: Color
  @Composable @ReadOnlyComposable get() = LocalKronoTextColors.current.secondary

val TextMuted: Color
  @Composable @ReadOnlyComposable get() = LocalKronoTextColors.current.muted
