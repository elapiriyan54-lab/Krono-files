package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FolderAnalyzerUiState
import com.example.ui.icons.rounded.Folder
import com.example.ui.icons.rounded.PieChart
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.LiquidGlassBadgePill
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue
import kotlin.math.roundToInt

@Composable
fun FolderSizeAnalyzerScreen(
  state: FolderAnalyzerUiState,
  onBack: () -> Unit,
  onRescan: () -> Unit,
  onOpenFolder: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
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
        contentDescription = "Back",
        onClick = onBack,
        soundCue = KronoSoundCue.BACK,
        modifier = Modifier.testTag("analyzer_back_button"),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Folder Size Analyzer",
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Recursive Disk Usage Breakdown",
          style = MaterialTheme.typography.labelSmall,
          color = ActiveAccentCyan,
        )
      }
      GlassChip(
        label = if (state.isScanning) "Scanning..." else "Rescan",
        selected = !state.isScanning,
        leadingIcon = Icons.Rounded.Refresh,
        onClick = { if (!state.isScanning) onRescan() },
        accentColor = IceCyan,
        modifier = Modifier.testTag("analyzer_rescan_button"),
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("analyzer_folder_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 32.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("analyzer_summary_card"),
          cornerRadius = 26.dp,
          borderAccentStart = IceCyan,
          borderAccentEnd = WarmGold,
          fillAlphaTop = 0.24f,
          fillAlphaBottom = 0.12f,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            LiquidGlassIconOrb(
              icon = Icons.Rounded.PieChart,
              contentDescription = null,
              accent = IceCyan,
              secondaryAccent = WarmGold,
              boxSize = 52.dp,
              iconSize = 26.dp,
              cornerRadius = 16.dp,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = FormatUtils.formatBytes(state.totalScannedBytes),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  if (state.isScanning) "Analyzing directory trees on background thread..."
                  else "${state.folders.size} folder group(s) ranked largest to smallest",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
            if (state.isScanning) {
              CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = IceCyan,
                strokeWidth = 2.4.dp,
              )
            }
          }
        }
      }

      if (!state.isScanning && state.folders.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("No Folders Indexed", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              Text(
                "Tap Rescan or import files to view disk usage by directory.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
        }
      } else {
        itemsIndexed(state.folders, key = { _, f -> f.absolutePath }) { idx, folder ->
          val palette =
            when (idx % 4) {
              0 -> IceCyan to DeepSapphire
              1 -> PrismaticViolet to IceCyan
              2 -> WarmGold to MoltenAmber
              else -> LiquidEmerald to IceCyan
            }
          val animFrac by animateFloatAsState(
            targetValue = folder.fractionOfRoot.coerceIn(0.02f, 1f),
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            label = "folder_bar_$idx",
          )
          val pct = (folder.fractionOfRoot * 100f).roundToInt()

          GlassCard(
            modifier =
              Modifier.fillMaxWidth()
                .testTag("analyzer_folder_${folder.relativePath.ifBlank { "root" }}"),
            cornerRadius = 22.dp,
            borderAccentStart = palette.first.copy(alpha = 0.60f),
            borderAccentEnd = palette.second.copy(alpha = 0.35f),
            onClick = { onOpenFolder(folder.relativePath) },
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                LiquidGlassIconOrb(
                  icon = Icons.Rounded.Folder,
                  contentDescription = null,
                  accent = palette.first,
                  secondaryAccent = palette.second,
                  boxSize = 40.dp,
                  iconSize = 20.dp,
                  cornerRadius = 13.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = folder.relativePath.ifBlank { "/" },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = FormatUtils.formatBytes(folder.totalBytes),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.first,
                    fontWeight = FontWeight.Bold,
                  )
                  LiquidGlassBadgePill(
                    text = "$pct%",
                    accent = palette.first,
                    secondaryAccent = palette.second,
                  )
                }
              }

              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ClayRecessedWell)
                    .border(0.8.dp, GlassShadowDeep.copy(alpha = 0.25f), RoundedCornerShape(50)),
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxWidth(animFrac)
                      .fillMaxHeight()
                      .clip(RoundedCornerShape(50))
                      .background(Brush.horizontalGradient(listOf(palette.first, palette.second))),
                )
              }

              Text(
                text = "${folder.fileCount} files • ${folder.subfolderCount} subfolders • Direct ${FormatUtils.formatBytes(folder.directBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
            }
          }
        }
      }
    }
  }
}
