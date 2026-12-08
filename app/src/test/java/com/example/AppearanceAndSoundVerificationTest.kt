package com.example

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KronoDatabase
import com.example.data.local.KronoPreferences
import com.example.data.storage.KronoFileSeeder
import com.example.ui.components.ClaySwitch
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.AppearancePrefs
import com.example.ui.theme.BackdropBottom
import com.example.ui.theme.BackdropMid
import com.example.ui.theme.BackdropTop
import com.example.ui.theme.CrystalSpecular
import com.example.ui.theme.CyanGlass
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.DefaultTextMuted
import com.example.ui.theme.DefaultTextPrimary
import com.example.ui.theme.DefaultTextSecondary
import com.example.ui.theme.GlassLowerDepth
import com.example.ui.theme.GlassSpecularHighlight
import com.example.ui.theme.GlassSurfaceBase
import com.example.ui.theme.IceCyan
import com.example.ui.theme.IndigoGlass
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KronoFilesTheme
import com.example.ui.theme.KronoFontColorPreset
import com.example.ui.theme.KronoFontStylePreset
import com.example.ui.theme.KronoLetterSpacing
import com.example.ui.theme.KronoTypography
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.kronoTypographyFor
import com.example.util.KronoSoundCue
import com.example.util.KronoSoundEngine
import com.example.util.LocalKronoSound
import com.example.ui.icons.rounded.Tune
import androidx.compose.material.icons.Icons
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppearanceAndSoundVerificationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun soundEngineGeneratesDistinctValidPcmWavsAndPlaysFailSafely() {
    val wavs = KronoSoundCue.entries.associateWith { KronoSoundEngine.buildWavBytes(it) }
    wavs.values.forEach { bytes ->
      assertTrue("WAV should exceed 44-byte header", bytes.size > 44)
      assertEquals("RIFF", bytes.copyOfRange(0, 4).decodeToString())
      assertEquals("WAVE", bytes.copyOfRange(8, 12).decodeToString())
      assertEquals("fmt ", bytes.copyOfRange(12, 16).decodeToString())
      assertEquals("data", bytes.copyOfRange(36, 40).decodeToString())
    }
    val uniqueHashes = wavs.values.map { it.contentHashCode() }.toSet()
    assertEquals("Each action cue must produce a distinct waveform", KronoSoundCue.entries.size, uniqueHashes.size)

    val app = ApplicationProvider.getApplicationContext<Application>()
    KronoSoundEngine.warmUp(app)
    KronoSoundEngine.enabled = false
    KronoSoundEngine.play(KronoSoundCue.PRIMARY)
    KronoSoundEngine.enabled = true
    KronoSoundEngine.play(KronoSoundCue.TAP)
  }

  @Test
  fun typographyGeneratorAppliesStyleWeightSpacingAndOpticalShadow() {
    val baseline =
      kronoTypographyFor(
        AppearancePrefs(customStyleEnabled = false)
      )
    assertEquals(KronoTypography, baseline)

    val tuned =
      kronoTypographyFor(
        AppearancePrefs(
          customStyleEnabled = true,
          fontStylePreset = KronoFontStylePreset.TECHNICAL_MONO,
          boldWeightBoost = true,
          letterSpacing = KronoLetterSpacing.WIDE,
          opticalTextCrispness = true,
        )
      )
    assertEquals(JetBrainsMonoFamily, tuned.bodyLarge.fontFamily)
    assertEquals(FontWeight.Medium, tuned.bodyLarge.fontWeight)
    assertEquals(KronoLetterSpacing.WIDE.extraSp, tuned.bodyLarge.letterSpacing.value, 0.01f)
    assertNotNull(tuned.bodyLarge.shadow)

    val flatNoShadow =
      kronoTypographyFor(
        AppearancePrefs(
          customStyleEnabled = true,
          boldWeightBoost = false,
          opticalTextCrispness = false,
        )
      )
    assertNull(flatNoShadow.bodyLarge.shadow)
    assertEquals(FontWeight.Normal, flatNoShadow.bodyLarge.fontWeight)
  }

  @Test
  fun themePropagatesFontColorPresetsWhenEnabledAndFallsBackWhenDisabled() {
    var observedPrimaryColor: Color = Color.Unspecified
    var customEnabled by mutableStateOf(true)

    composeTestRule.setContent {
      KronoFilesTheme(
        appearancePrefs =
          AppearancePrefs(
            customStyleEnabled = customEnabled,
            fontColorPreset = KronoFontColorPreset.EMERALD_MINT,
          )
      ) {
        observedPrimaryColor = TextPrimary
        Text("Sample", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(KronoFontColorPreset.EMERALD_MINT.primary, observedPrimaryColor)

    composeTestRule.runOnUiThread { customEnabled = false }
    composeTestRule.waitForIdle()
    assertEquals(DefaultTextPrimary, observedPrimaryColor)
  }

  @Test
  fun glassButtonsEmitDistinctSoundCuesImmediatelyOnClick() {
    val played = mutableListOf<KronoSoundCue>()
    composeTestRule.setContent {
      KronoFilesTheme {
        CompositionLocalProvider(LocalKronoSound provides { cue -> played.add(cue) }) {
          androidx.compose.foundation.layout.Column {
            GlassBubbleButton(
              icon = Icons.Rounded.Tune,
              contentDescription = "Tap",
              onClick = {},
            )
            LiquidGlassActionButton(
              onClick = {},
              soundCue = KronoSoundCue.DESTRUCTIVE,
            ) {
              Text("Delete")
            }
            LiquidGlassFrostedButton(onClick = {}) {
              Text("Cancel")
            }
          }
        }
      }
    }

    composeTestRule.onNodeWithText("Delete").performClick()
    composeTestRule.onNodeWithText("Cancel").performClick()
    composeTestRule.waitForIdle()

    assertEquals(listOf(KronoSoundCue.DESTRUCTIVE, KronoSoundCue.BACK), played)
  }

  @Test
  fun appearanceSettingsScreenAllowsPermissionAndCustomizationAndSoundPreview() {
    val played = mutableListOf<KronoSoundCue>()
    var customEnabled by mutableStateOf(true)
    var selectedColor by mutableStateOf(KronoFontColorPreset.PURE_PEARL)
    var selectedStyle by mutableStateOf(KronoFontStylePreset.CRISP_GLASS)
    var soundsEnabled by mutableStateOf(true)
    var resetCalled = false

    composeTestRule.setContent {
      val currentPrefs =
        AppearancePrefs(
          customStyleEnabled = customEnabled,
          fontColorPreset = selectedColor,
          fontStylePreset = selectedStyle,
          actionSoundsEnabled = soundsEnabled,
        )
      KronoFilesTheme(appearancePrefs = currentPrefs) {
        CompositionLocalProvider(LocalKronoSound provides { cue -> played.add(cue) }) {
          AppearanceSettingsScreen(
            prefs = currentPrefs,
            onBack = {},
            onSetCustomStyleEnabled = { customEnabled = it },
            onSelectFontColor = { selectedColor = it },
            onSelectFontStyle = { selectedStyle = it },
            onSetBoldWeightBoost = {},
            onSelectLetterSpacing = {},
            onSetOpticalCrispness = {},
            onSetActionSoundsEnabled = { soundsEnabled = it },
            onResetDefaults = { resetCalled = true },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("settings_permission_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_live_preview_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_custom_style_switch").performClick()
    composeTestRule.waitForIdle()
    assertFalse(customEnabled)

    composeTestRule.onNodeWithTag("settings_list").performScrollToIndex(2)
    composeTestRule.onNodeWithTag("font_color_${KronoFontColorPreset.ICE_CRYSTAL.key}").performClick()
    composeTestRule.waitForIdle()
    assertEquals(KronoFontColorPreset.ICE_CRYSTAL, selectedColor)

    composeTestRule.onNodeWithTag("settings_list").performScrollToIndex(3)
    composeTestRule.onNodeWithTag("font_style_${KronoFontStylePreset.TECHNICAL_MONO.key}").performClick()
    composeTestRule.waitForIdle()
    assertEquals(KronoFontStylePreset.TECHNICAL_MONO, selectedStyle)

    composeTestRule.onNodeWithTag("settings_list").performScrollToIndex(4)
    composeTestRule.onNodeWithTag("sound_test_primary").performClick()
    composeTestRule.onNodeWithTag("sound_test_destructive").performClick()
    composeTestRule.waitForIdle()
    assertTrue(played.contains(KronoSoundCue.PRIMARY))
    assertTrue(played.contains(KronoSoundCue.DESTRUCTIVE))

    composeTestRule.onNodeWithTag("settings_reset").performClick()
    composeTestRule.waitForIdle()
    assertTrue(resetCalled)
  }

  @Test
  fun preferencesPersistsAppearanceAndSoundSettings(): Unit = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = KronoPreferences(app)
    prefs.setCustomStyleEnabled(false)
    prefs.setFontColorPreset(KronoFontColorPreset.WARM_GOLD)
    prefs.setFontStylePreset(KronoFontStylePreset.GEOMETRIC_DISPLAY)
    prefs.setBoldWeightBoost(false)
    prefs.setLetterSpacing(KronoLetterSpacing.WIDE)
    prefs.setOpticalTextCrispness(false)
    prefs.setActionSoundsEnabled(false)

    val saved = prefs.appearancePrefs.first()
    assertFalse(saved.customStyleEnabled)
    assertEquals(KronoFontColorPreset.WARM_GOLD, saved.fontColorPreset)
    assertEquals(KronoFontStylePreset.GEOMETRIC_DISPLAY, saved.fontStylePreset)
    assertFalse(saved.boldWeightBoost)
    assertEquals(KronoLetterSpacing.WIDE, saved.letterSpacing)
    assertFalse(saved.opticalTextCrispness)
    assertFalse(saved.actionSoundsEnabled)

    prefs.resetAppearanceDefaults()
    val reset = prefs.appearancePrefs.first()
    assertTrue(reset.customStyleEnabled)
    assertEquals(KronoFontColorPreset.PURE_PEARL, reset.fontColorPreset)
    assertTrue(reset.actionSoundsEnabled)
  }

  @Test
  fun claymorphismPaletteMatchesExactSpec() {
    assertEquals(Color(0xFFEAEEF9), BackdropTop)
    assertEquals(Color(0xFFF3F6FD), BackdropMid)
    assertEquals(Color(0xFFE5EAF8), BackdropBottom)
    assertEquals(Color(0xFFF7F9FF), GlassSurfaceBase)
    assertEquals(Color(0xFFFFFFFF), GlassSpecularHighlight)
    assertEquals(Color(0xFFE2E8F6), GlassLowerDepth)
    assertEquals(Color(0xFF0891B2), CyanGlass)
    assertEquals(Color(0xFF0284C7), IceCyan)
    assertEquals(Color(0xFF059669), LiquidEmerald)
    assertEquals(Color(0xFF2563EB), DeepSapphire)
    assertEquals(Color(0xFF4F46E5), IndigoGlass)
    assertEquals(Color(0xFFD97706), MoltenAmber)
    assertEquals(Color(0xFF7C3AED), PrismaticViolet)
    assertEquals(Color(0xFFF0F7FF), CrystalSpecular)
    assertEquals(Color(0xFF1E293B), DefaultTextPrimary)
    assertEquals(Color(0xFF475569), DefaultTextSecondary)
    assertEquals(Color(0xFF64748B), DefaultTextMuted)
    assertEquals(Color(0xFF0369A1), ActiveAccentCyan)
    assertEquals(Color(0xFF1E293B), KronoFontColorPreset.PURE_PEARL.primary)
    assertEquals(Color(0xFF475569), KronoFontColorPreset.PURE_PEARL.secondary)
    assertEquals(Color(0xFF64748B), KronoFontColorPreset.PURE_PEARL.muted)
  }

  @Test
  fun claySwitchTogglesCheckedStateAndPlaysToggleSoundCue() {
    val played = mutableListOf<KronoSoundCue>()
    var checked by mutableStateOf(false)

    composeTestRule.setContent {
      KronoFilesTheme {
        CompositionLocalProvider(LocalKronoSound provides { cue -> played.add(cue) }) {
          ClaySwitch(
            checked = checked,
            onCheckedChange = { checked = it },
            modifier = androidx.compose.ui.Modifier.testTag("clay_switch_test"),
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("clay_switch_test").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue(checked)
    assertEquals(listOf(KronoSoundCue.TOGGLE), played)

    composeTestRule.onNodeWithTag("clay_switch_test").performClick()
    composeTestRule.waitForIdle()
    assertFalse(checked)
    assertEquals(listOf(KronoSoundCue.TOGGLE, KronoSoundCue.TOGGLE), played)
  }

  @Test
  fun seederProducesPureClaymorphismAssetsWithoutGlassOrBlur(): Unit = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val db = KronoDatabase.getInstance(app)
    val prefs = KronoPreferences(app)
    val tempRoot = File(app.cacheDir, "clay_seed_test_${System.currentTimeMillis()}").apply { mkdirs() }
    try {
      prefs.setSeededVersion("")
      KronoFileSeeder.ensureSeeded(app, tempRoot, db, prefs)

      val clayHtml = File(tempRoot, "Documents/clay_preview.html")
      val themeCss = File(tempRoot, "Documents/theme.css")
      assertTrue("clay_preview.html must exist", clayHtml.exists())
      assertFalse("legacy glass_preview.html must not be created", File(tempRoot, "Documents/glass_preview.html").exists())
      val htmlText = clayHtml.readText()
      val cssText = themeCss.readText()
      assertTrue(htmlText.contains("clay-panel"))
      assertFalse(htmlText.contains("glassmorphism", ignoreCase = true))
      assertFalse(cssText.contains("backdrop-filter", ignoreCase = true))
      assertTrue(cssText.contains(".clay-panel"))
    } finally {
      tempRoot.deleteRecursively()
    }
  }
}
