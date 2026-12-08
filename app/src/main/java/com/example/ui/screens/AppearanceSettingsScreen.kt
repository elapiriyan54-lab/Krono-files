package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.ClaySwitch
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassSegmentedToggle
import com.example.ui.components.LiquidGlassBadgePill
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.icons.rounded.AutoAwesome
import com.example.ui.icons.rounded.Tune
import com.example.ui.icons.rounded.Visibility
import com.example.ui.icons.rounded.VolumeUp
import com.example.model.ChronoMoodMode
import com.example.model.VaultAutoLockDelay
import com.example.ui.icons.rounded.WbSunny
import com.example.ui.theme.AppearancePrefs
import com.example.ui.theme.BackdropTop
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KronoFontColorPreset
import com.example.ui.theme.KronoFontStylePreset
import com.example.ui.theme.KronoLetterSpacing
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.KronoSoundCue
import com.example.util.LocalKronoSound

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsScreen(
  prefs: AppearancePrefs,
  onBack: () -> Unit,
  onSetCustomStyleEnabled: (Boolean) -> Unit,
  onSelectFontColor: (KronoFontColorPreset) -> Unit,
  onSelectFontStyle: (KronoFontStylePreset) -> Unit,
  onSetBoldWeightBoost: (Boolean) -> Unit,
  onSelectLetterSpacing: (KronoLetterSpacing) -> Unit,
  onSetOpticalCrispness: (Boolean) -> Unit,
  onSetActionSoundsEnabled: (Boolean) -> Unit,
  onResetDefaults: () -> Unit,
  modifier: Modifier = Modifier,
  onSelectChronoMoodMode: (ChronoMoodMode) -> Unit = {},
  vaultAutoLockDelay: VaultAutoLockDelay = VaultAutoLockDelay.IMMEDIATE,
  onSelectVaultAutoLockDelay: (VaultAutoLockDelay) -> Unit = {},
) {
  val playSound = LocalKronoSound.current
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .statusBarsPadding()
        .widthIn(max = 900.dp)
        .padding(top = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      GlassBubbleButton(
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "Back to Home",
        onClick = onBack,
        soundCue = KronoSoundCue.BACK,
        modifier = Modifier.testTag("settings_back"),
      )
      Text(
        text = "Clay Typography & Sound",
        style = MaterialTheme.typography.headlineSmall,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      GlassChip(
        label = "Reset",
        selected = false,
        leadingIcon = Icons.Rounded.Refresh,
        onClick = onResetDefaults,
        accentColor = WarmAmber,
        soundCue = KronoSoundCue.DESTRUCTIVE,
        modifier = Modifier.testTag("settings_reset"),
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("settings_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 36.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. User Permission / Custom Typography Master Toggle Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("settings_permission_card"),
          cornerRadius = 24.dp,
          borderAccentStart = LiquidEmerald.copy(alpha = 0.85f),
          borderAccentEnd = IceCyan.copy(alpha = 0.72f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                accent = LiquidEmerald,
                secondaryAccent = IceCyan,
                boxSize = 46.dp,
                iconSize = 24.dp,
                cornerRadius = 15.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Custom Clay Typography",
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                Text(
                  text = "Soft pastel clay surfaces preserved — boosts text crispness via ink tone, weight & tracking.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }

            AppearanceSwitchRow(
              title = "Enable Custom Readability Styling",
              subtitle =
                if (prefs.customStyleEnabled) "Active: applying your custom font color, weight & spacing"
                else "Off: using standard Claymorphism typography",
              checked = prefs.customStyleEnabled,
              onCheckedChange = {
                playSound(KronoSoundCue.TOGGLE)
                onSetCustomStyleEnabled(it)
              },
              testTag = "settings_custom_style_switch",
            )
          }
        }
      }

      // 2. Live Claymorphism Readability Preview Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("settings_live_preview_card"),
          cornerRadius = 24.dp,
          borderAccentStart = IceCyan.copy(alpha = 0.85f),
          borderAccentEnd = WarmGold.copy(alpha = 0.65f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              LiquidGlassBadgePill(
                text = "LIVE CLAY PREVIEW",
                accent = IceCyan,
                secondaryAccent = LiquidEmerald,
                leadingIcon = Icons.Rounded.Visibility,
              )
              Text(
                text =
                  if (prefs.customStyleEnabled) "${prefs.fontColorPreset.label} • ${prefs.fontStylePreset.label}"
                  else "Baseline Clay",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
              )
            }
            Text(
              text = "KronoFiles_Vault_Report.pdf",
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary,
            )
            Text(
              text = "Matte clay surfaces stay soft and airy while ink contrast, glyph weights, and tracking keep every label crisp.",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
            Text(
              text = "24.8 MB • Indexed offline • Instant local & Safe Vault sync",
              style = MaterialTheme.typography.labelMedium,
              color = TextMuted,
            )
          }
        }
      }

      // 3. Font Color Presets Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth(),
          cornerRadius = 24.dp,
          borderAccentStart = IceCyan.copy(alpha = 0.78f),
          borderAccentEnd = NeonViolet.copy(alpha = 0.62f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.Tune,
                contentDescription = null,
                accent = IceCyan,
                secondaryAccent = NeonViolet,
                boxSize = 40.dp,
                iconSize = 20.dp,
                cornerRadius = 13.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Font Color Tint",
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                Text(
                  text =
                    if (prefs.customStyleEnabled) "Select high-contrast ink over soft matte clay"
                    else "Turn on Custom Readability Styling above to apply color presets",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              KronoFontColorPreset.entries.chunked(2).forEach { pair ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  pair.forEach { preset ->
                    val selected = prefs.fontColorPreset == preset
                    GlassCard(
                      modifier = Modifier.weight(1f).testTag("font_color_${preset.key}"),
                      cornerRadius = 20.dp,
                      borderAccentStart = if (selected) preset.primary else com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.35f),
                      borderAccentEnd = if (selected) preset.muted else IceCyan.copy(alpha = 0.25f),
                      fillAlphaTop = if (selected) 0.34f else 0.18f,
                      fillAlphaBottom = if (selected) 0.22f else 0.10f,
                      soundCue = KronoSoundCue.TAP,
                      onClick = {
                        if (!prefs.customStyleEnabled) onSetCustomStyleEnabled(true)
                        onSelectFontColor(preset)
                      },
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Box(
                          modifier =
                            Modifier.size(22.dp)
                              .clip(CircleShape)
                              .background(preset.primary)
                              .border(1.5.dp, Color.White, CircleShape),
                          contentAlignment = Alignment.Center,
                        ) {
                          if (selected) {
                            Icon(
                              imageVector = Icons.Rounded.Check,
                              contentDescription = null,
                              tint = Color.White,
                              modifier = Modifier.size(14.dp),
                            )
                          }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = preset.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                          Text(
                            text = preset.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = preset.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 4. Font Style & Typography Fine-Tuning Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth(),
          cornerRadius = 24.dp,
          borderAccentStart = NeonViolet.copy(alpha = 0.78f),
          borderAccentEnd = WarmGold.copy(alpha = 0.65f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Font Style & Legibility",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              KronoFontStylePreset.entries.forEach { stylePreset ->
                GlassChip(
                  label = stylePreset.label,
                  selected = prefs.fontStylePreset == stylePreset,
                  onClick = {
                    if (!prefs.customStyleEnabled) onSetCustomStyleEnabled(true)
                    onSelectFontStyle(stylePreset)
                  },
                  accentColor = NeonCyan,
                  soundCue = KronoSoundCue.TAP,
                  modifier = Modifier.testTag("font_style_${stylePreset.key}"),
                )
              }
            }
            Text(
              text = prefs.fontStylePreset.description,
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )

            AppearanceSwitchRow(
              title = "High-Legibility Weight Boost",
              subtitle = "Strengthens letter strokes one step so clay labels never look faint",
              checked = prefs.boldWeightBoost,
              onCheckedChange = {
                playSound(KronoSoundCue.TOGGLE)
                if (!prefs.customStyleEnabled && it) onSetCustomStyleEnabled(true)
                onSetBoldWeightBoost(it)
              },
              testTag = "settings_bold_boost_switch",
            )

            AppearanceSwitchRow(
              title = "Optical Edge Crispness",
              subtitle = "Subtle micro-contour around glyphs only — leaves soft matte clay surfaces 100% clean",
              checked = prefs.opticalTextCrispness,
              onCheckedChange = {
                playSound(KronoSoundCue.TOGGLE)
                if (!prefs.customStyleEnabled && it) onSetCustomStyleEnabled(true)
                onSetOpticalCrispness(it)
              },
              testTag = "settings_optical_crispness_switch",
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Letter Spacing",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
              )
              GlassSegmentedToggle(
                options = KronoLetterSpacing.entries.map { it.label },
                selectedIndex = KronoLetterSpacing.entries.indexOf(prefs.letterSpacing).coerceAtLeast(0),
                onSelect = { idx ->
                  if (!prefs.customStyleEnabled) onSetCustomStyleEnabled(true)
                  onSelectLetterSpacing(KronoLetterSpacing.entries[idx])
                },
                soundCue = KronoSoundCue.TOGGLE,
                modifier = Modifier.fillMaxWidth().testTag("settings_letter_spacing_toggle"),
              )
            }
          }
        }
      }

      // 5. Zero-Latency Distinct Action Sounds Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("settings_sounds_card"),
          cornerRadius = 24.dp,
          borderAccentStart = NeonGreen.copy(alpha = 0.78f),
          borderAccentEnd = IceCyan.copy(alpha = 0.70f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.VolumeUp,
                contentDescription = null,
                accent = NeonGreen,
                secondaryAccent = IceCyan,
                boxSize = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 14.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Zero-Latency Action Sounds",
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                Text(
                  text = "Pre-loaded SoundPool PCM cues react instantaneously on every button click without delaying music.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }

            AppearanceSwitchRow(
              title = "Enable Instant Button Click Sounds",
              subtitle = "Distinct cues for Tap, Confirm, Back, Caution & Toggle",
              checked = prefs.actionSoundsEnabled,
              onCheckedChange = { enabled ->
                onSetActionSoundsEnabled(enabled)
                if (enabled) playSound(KronoSoundCue.TOGGLE)
              },
              testTag = "settings_sounds_switch",
            )

            Text(
              text = "Sound Cue Preview Pad",
              style = MaterialTheme.typography.labelLarge,
              color = TextSecondary,
            )

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              KronoSoundCue.entries.forEach { cue ->
                val accent =
                  when (cue) {
                    KronoSoundCue.TAP -> IceCyan
                    KronoSoundCue.PRIMARY -> LiquidEmerald
                    KronoSoundCue.BACK -> NeonViolet
                    KronoSoundCue.DESTRUCTIVE -> WarmAmber
                    KronoSoundCue.TOGGLE -> NeonCyan
                  }
                GlassChip(
                  label = cue.label,
                  selected = false,
                  onClick = { playSound(cue) },
                  accentColor = accent,
                  soundCue = cue,
                  modifier = Modifier.testTag("sound_test_${cue.key}"),
                )
              }
            }
          }
        }
      }

      // 6. Chrono-Adaptive Mood Mode Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("settings_mood_card"),
          cornerRadius = 24.dp,
          borderAccentStart = WarmGold.copy(alpha = 0.78f),
          borderAccentEnd = IceCyan.copy(alpha = 0.75f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.WbSunny,
                contentDescription = null,
                accent = WarmGold,
                secondaryAccent = IceCyan,
                boxSize = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 14.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Chrono-Adaptive Mood Mode",
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                Text(
                  text = "Adapts backdrop warmth & depth subtly by time of day and active workflow.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ChronoMoodMode.entries.forEach { mood ->
                GlassChip(
                  label = mood.label,
                  selected = prefs.chronoMoodMode == mood,
                  onClick = { onSelectChronoMoodMode(mood) },
                  accentColor =
                    when (mood) {
                      ChronoMoodMode.MORNING -> WarmGold
                      ChronoMoodMode.AFTERNOON -> LiquidEmerald
                      ChronoMoodMode.EVENING -> WarmAmber
                      ChronoMoodMode.NIGHT -> NeonViolet
                      ChronoMoodMode.AUTO -> IceCyan
                    },
                  soundCue = KronoSoundCue.TOGGLE,
                  modifier = Modifier.testTag("mood_mode_${mood.key}"),
                )
              }
            }
            Text(
              text = prefs.chronoMoodMode.subtitle,
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
          }
        }
      }

      // 7. Safe Vault Privacy Auto-Lock Delay Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("settings_vault_autolock_card"),
          cornerRadius = 24.dp,
          borderAccentStart = IceCyan.copy(alpha = 0.78f),
          borderAccentEnd = NeonViolet.copy(alpha = 0.65f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.Lock,
                contentDescription = null,
                accent = IceCyan,
                secondaryAccent = NeonViolet,
                boxSize = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 14.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Safe Vault Auto-Lock Delay",
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                Text(
                  text = "Lock Safe Vault & wipe temporary decrypted previews when switching tabs or apps.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              VaultAutoLockDelay.entries.forEach { delayOption ->
                GlassChip(
                  label = delayOption.label,
                  selected = vaultAutoLockDelay == delayOption,
                  onClick = { onSelectVaultAutoLockDelay(delayOption) },
                  accentColor = IceCyan,
                  soundCue = KronoSoundCue.TOGGLE,
                  modifier = Modifier.testTag("settings_vault_autolock_${delayOption.name.lowercase()}"),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              horizontalArrangement = Arrangement.End,
            ) {
              LiquidGlassFrostedButton(
                onClick = onBack,
                soundCue = KronoSoundCue.BACK,
              ) {
                Text("Done", fontWeight = FontWeight.SemiBold, color = TextPrimary)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AppearanceSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 52.dp)
        .clip(RoundedCornerShape(16.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 6.dp, vertical = 6.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
    ClaySwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      accentColor = LiquidEmerald,
    )
  }
}
