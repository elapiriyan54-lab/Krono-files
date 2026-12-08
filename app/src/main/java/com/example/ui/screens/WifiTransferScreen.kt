package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.storage.KronoStorageRepository
import com.example.model.KronoFileItem
import com.example.model.WifiTransferUiState
import com.example.ui.components.FileThumbnailOrIcon
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassBadgePill
import com.example.ui.components.LiquidGlassCheckboxOrb
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.icons.rounded.Download
import com.example.ui.icons.rounded.UploadFile
import com.example.ui.icons.rounded.Wifi
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonRed
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue

@Composable
fun WifiTransferScreen(
  state: WifiTransferUiState,
  availableFiles: List<KronoFileItem>,
  onBack: () -> Unit,
  onStartServer: () -> Unit,
  onStopServer: () -> Unit,
  onAddFilesToShare: (List<KronoFileItem>) -> Unit,
  onRemoveSharedFile: (String) -> Unit,
  onClearSharedFiles: () -> Unit,
  onClearEvents: () -> Unit,
  onCopiedUrl: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val clipboard = LocalClipboardManager.current
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  var showFilePicker by remember { mutableStateOf(false) }
  var pickerSelectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
  val pickableFiles = remember(availableFiles) { availableFiles.filter { !it.isDirectory } }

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
        modifier = Modifier.testTag("wifi_back_button"),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Local Wi-Fi Transfer",
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "100% Offline LAN / Hotspot Browser Portal",
          style = MaterialTheme.typography.labelSmall,
          color = ActiveAccentCyan,
        )
      }
      GlassChip(
        label = if (state.isRunning) "Stop Server" else "Start Server",
        selected = state.isRunning,
        leadingIcon = Icons.Rounded.Wifi,
        onClick = { if (state.isRunning) onStopServer() else onStartServer() },
        accentColor = if (state.isRunning) NeonRed else LiquidEmerald,
        soundCue = KronoSoundCue.TOGGLE,
        modifier = Modifier.testTag("wifi_toggle_server"),
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("wifi_transfer_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 32.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Live Server URL & Hotspot Portal Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("wifi_status_card"),
          cornerRadius = 26.dp,
          borderAccentStart = if (state.isRunning) LiquidEmerald else IceCyan.copy(alpha = 0.55f),
          borderAccentEnd = IceCyan,
          fillAlphaTop = 0.24f,
          fillAlphaBottom = 0.12f,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.Wifi,
                contentDescription = null,
                accent = if (state.isRunning) LiquidEmerald else IceCyan,
                secondaryAccent = DeepSapphire,
                boxSize = 48.dp,
                iconSize = 24.dp,
                cornerRadius = 16.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (state.isRunning) "Server Live on Local Network" else "Wi-Fi Server Offline",
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                Text(
                  text =
                    if (state.isRunning)
                      "Open this URL in any browser on the same Wi-Fi or hotspot. Uploads save to ${state.uploadsFolderRel}."
                    else "Tap Start Server to share selected files and receive browser uploads with zero internet.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }

            if (state.isRunning && state.serverUrl.isNotBlank()) {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ClayRecessedWell.copy(alpha = 0.8f))
                    .border(1.dp, GlassShadowDeep.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = state.serverUrl,
                  style = MaterialTheme.typography.titleMedium,
                  color = ActiveAccentCyan,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f).testTag("wifi_server_url_text"),
                )
                GlassChip(
                  label = "Copy URL",
                  selected = true,
                  onClick = {
                    clipboard.setText(AnnotatedString(state.serverUrl))
                    onCopiedUrl(state.serverUrl)
                  },
                  accentColor = IceCyan,
                  modifier = Modifier.testTag("wifi_copy_url_button"),
                )
              }
            } else {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                LiquidGlassActionButton(
                  onClick = onStartServer,
                  accentStart = LiquidEmerald,
                  accentEnd = IceCyan,
                  modifier = Modifier.testTag("wifi_start_button"),
                ) {
                  Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(6.dp))
                  Text("Start Local Portal", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      // 2. Shared Files Header + Actions
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Shared Files (${state.sharedItems.size})",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.sharedItems.isNotEmpty()) {
              GlassChip(
                label = "Clear",
                selected = false,
                onClick = onClearSharedFiles,
                accentColor = WarmGold,
                modifier = Modifier.testTag("wifi_clear_shared_button"),
              )
            }
            GlassChip(
              label = "Add Files",
              selected = true,
              leadingIcon = Icons.Rounded.Add,
              onClick = {
                pickerSelectedPaths = emptySet()
                showFilePicker = true
              },
              accentColor = IceCyan,
              modifier = Modifier.testTag("wifi_add_files_button"),
            )
          }
        }
      }

      if (state.sharedItems.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("No files shared yet", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
              Text(
                "Tap 'Add Files' above or select files in All Files -> Send via Wi-Fi. Connected browsers can still upload files to you anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
        }
      } else {
        items(state.sharedItems, key = { it.absolutePath }) { item ->
          GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("wifi_shared_${item.name}"),
            cornerRadius = 20.dp,
            borderAccentStart = IceCyan.copy(alpha = 0.55f),
            borderAccentEnd = PrismaticViolet.copy(alpha = 0.35f),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.Download,
                contentDescription = null,
                accent = IceCyan,
                secondaryAccent = DeepSapphire,
                boxSize = 40.dp,
                iconSize = 20.dp,
                cornerRadius = 13.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${FormatUtils.formatBytes(item.sizeBytes)} • ${KronoStorageRepository.guessMimeType(item.extension)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              GlassBubbleButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Remove ${item.name}",
                onClick = { onRemoveSharedFile(item.absolutePath) },
                size = 48.dp,
                iconSize = 18.dp,
                tint = NeonRed,
                modifier = Modifier.testTag("wifi_remove_${item.name}"),
              )
            }
          }
        }
      }

      // 3. Live Transfer Activity Feed
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Transfer Log (${state.events.size})",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          if (state.events.isNotEmpty()) {
            GlassChip(
              label = "Clear Log",
              selected = false,
              leadingIcon = Icons.Rounded.Delete,
              onClick = onClearEvents,
              accentColor = WarmAmber,
              modifier = Modifier.testTag("wifi_clear_log_button"),
            )
          }
        }
      }

      if (state.events.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
            Text(
              text = "Uploads from browsers and downloads of shared files will appear here live.",
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(state.events, key = { it.id }) { ev ->
          val isUpload = ev.direction == "UPLOAD"
          val accent = if (isUpload) LiquidEmerald else IceCyan
          GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("wifi_event_${ev.id}"),
            cornerRadius = 18.dp,
            borderAccentStart = accent.copy(alpha = 0.55f),
            borderAccentEnd = GlassShadowDeep.copy(alpha = 0.25f),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              LiquidGlassIconOrb(
                icon = if (isUpload) Icons.Rounded.UploadFile else Icons.Rounded.Download,
                contentDescription = null,
                accent = accent,
                secondaryAccent = DeepSapphire,
                boxSize = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 12.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = ev.fileName,
                  style = MaterialTheme.typography.labelLarge,
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${if (isUpload) "Received upload" else "Sent download"} • ${FormatUtils.formatBytes(ev.sizeBytes)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
              LiquidGlassBadgePill(
                text = FormatUtils.formatRelativeTime(ev.timestampMs),
                accent = accent,
              )
            }
          }
        }
      }
    }
  }

  if (showFilePicker) {
    Dialog(onDismissRequest = { showFilePicker = false }) {
      GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("wifi_file_picker_dialog"),
        cornerRadius = 28.dp,
        borderAccentStart = IceCyan,
        borderAccentEnd = LiquidEmerald,
        fillAlphaTop = 0.28f,
        fillAlphaBottom = 0.16f,
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Add Files to Wi-Fi Portal", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${pickerSelectedPaths.size} selected",
              style = MaterialTheme.typography.labelLarge,
              color = ActiveAccentCyan,
              modifier = Modifier.weight(1f),
            )
            GlassChip(
              label = "Select All",
              selected = true,
              onClick = { pickerSelectedPaths = pickableFiles.mapTo(HashSet()) { it.absolutePath } },
              accentColor = IceCyan,
              modifier = Modifier.testTag("wifi_picker_select_all"),
            )
            if (pickerSelectedPaths.isNotEmpty()) {
              GlassChip(
                label = "Deselect All",
                selected = false,
                onClick = { pickerSelectedPaths = emptySet() },
                accentColor = PrismaticViolet,
                modifier = Modifier.testTag("wifi_picker_deselect_all"),
              )
            }
          }
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(pickableFiles, key = { it.id }) { item ->
              val checked = item.absolutePath in pickerSelectedPaths
              fun toggle() {
                pickerSelectedPaths =
                  if (checked) pickerSelectedPaths - item.absolutePath
                  else pickerSelectedPaths + item.absolutePath
              }
              GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("wifi_picker_row_${item.id}"),
                cornerRadius = 18.dp,
                borderAccentStart = if (checked) IceCyan else GlassShadowDeep.copy(alpha = 0.25f),
                borderAccentEnd = if (checked) LiquidEmerald else Color.Transparent,
                onClick = ::toggle,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  LiquidGlassCheckboxOrb(
                    checked = checked,
                    onCheckedChange = { toggle() },
                    accent = IceCyan,
                    contentDescription = "Select ${item.name}",
                    modifier = Modifier.testTag("wifi_picker_check_${item.id}"),
                  )
                  FileThumbnailOrIcon(item = item, boxSize = 36.dp, cornerRadius = 10.dp)
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      item.name,
                      style = MaterialTheme.typography.labelLarge,
                      color = TextPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      FormatUtils.formatBytes(item.sizeBytes),
                      style = MaterialTheme.typography.labelSmall,
                      color = TextSecondary,
                    )
                  }
                }
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          ) {
            LiquidGlassFrostedButton(onClick = { showFilePicker = false }) { Text("Cancel") }
            LiquidGlassActionButton(
              onClick = {
                val chosen = pickableFiles.filter { it.absolutePath in pickerSelectedPaths }
                showFilePicker = false
                if (chosen.isNotEmpty()) onAddFilesToShare(chosen)
              },
              enabled = pickerSelectedPaths.isNotEmpty(),
              accentStart = IceCyan,
              accentEnd = LiquidEmerald,
              modifier = Modifier.testTag("wifi_picker_confirm"),
            ) {
              Text("Share (${pickerSelectedPaths.size})", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
