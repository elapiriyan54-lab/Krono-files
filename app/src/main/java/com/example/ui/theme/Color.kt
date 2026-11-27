package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Luminous Abyssal Emerald-Sapphire Liquid Canvas (100% preserved)
val ObsidianDeep = Color(0xFF041118)
val ObsidianBg = Color(0xFF051820)
val ObsidianSurface = Color(0xFF0E2632)
val ObsidianElevated = Color(0xFF173848)
val AbyssalTeal = Color(0xFF0B4146)
val LiquidEmerald = Color(0xFF10F2B4)
val MilkyFrost = Color(0xE6F0F8FC)

// Liquid Glass Core Pairings
// 1. Ice Cyan & Deep Sapphire (#38BDF8 / #0284C7)
val IceCyan = Color(0xFF38BDF8)
val DeepSapphire = Color(0xFF0284C7)
val NeonCyan = IceCyan
val NeonCyanSoft = Color(0xFF93E2FD)

// 2. Prismatic Violet & Electric Blue (#A855F7 / #3B82F6)
val PrismaticViolet = Color(0xFFA855F7)
val ElectricBlue = Color(0xFF3B82F6)
val NeonViolet = PrismaticViolet
val NeonVioletSoft = Color(0xFFD0A3FD)

// 3. Molten Amber & Warm Gold (#F59E0B / #FBBF24)
val MoltenAmber = Color(0xFFF59E0B)
val WarmGold = Color(0xFFFBBF24)
val WarmAmber = MoltenAmber
val WarmAmberDeep = Color(0xFFD97706)

// 4. Frosted Pearl Highlight (#F8FAFC)
val FrostedPearl = Color(0xFFF8FAFC)

// Status & Semantic Luminous Accents
val NeonGreen = Color(0xFF28F0A8)
val NeonRed = Color(0xFFFF5C77)

// Multi-Layered Luminous Liquid Glass Fills & Specular / Prismatic Rim Tokens
val GlassSlateTop = Color(0x4A5CC8BE)      // Illuminated emerald-cyan pearl top sheen
val GlassSlateMid = Color(0x2E184E56)      // Translucent abyssal-teal glass body
val GlassSlateBottom = Color(0x420A2A34)   // Deep luminous sapphire-emerald base
val GlassFillHigh = Color(0x527DD3FC)
val GlassFillMedium = Color(0x3638BDF8)
val GlassFillLow = Color(0x241E4054)
val GlassSurfaceDark = Color(0xEB0E2E38)

val GlassPearlSpecular = Color(0x78F8FAFC)
val GlassPearlHairline = Color(0x9CF8FAFC)
val GlassShadowDeep = Color(0x8A010A10)

val GlassBorderSubtle = Color(0x66F8FAFC)
val GlassBorderCyan = Color(0xE038BDF8)
val GlassBorderSapphire = Color(0xC80284C7)
val GlassBorderViolet = Color(0xBA9366F9)
val GlassBorderAmber = Color(0xE0FBBF24)

// Baseline Non-Composable Text Color Constants
val DefaultTextPrimary = Color(0xFFF8FAFC)
val DefaultTextSecondary = Color(0xFFE2EEF8)
val DefaultTextMuted = Color(0xFFBED2E6)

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

