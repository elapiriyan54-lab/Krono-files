package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrashItemEntity
import com.example.model.FileKind
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassConfirmDialog
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassCheckboxOrb
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.icons.rounded.Checklist
import com.example.ui.icons.rounded.DeleteForever
import com.example.ui.icons.rounded.DeleteSweep
import com.example.ui.icons.rounded.RestoreFromTrash
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonRed
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue

@Composable
fun TrashBinScreen(
  trashItems: List<TrashItemEntity>,
  onBack: () -> Unit,
  onRestoreItem: (TrashItemEntity) -> Unit,
  onDeleteForever: (TrashItemEntity) -> Unit,
  onEmptyTrash: () -> Unit,
  onRestoreItems: (List<TrashItemEntity>) -> Unit = { items -> items.forEach(onRestoreItem) },
  onDeleteItemsForever: (List<TrashItemEntity>) -> Unit = { items -> items.forEach(onDeleteForever) },
  modifier: Modifier = Modifier,
) {
  var showEmptyConfirm by remember { mutableStateOf(false) }
  var pendingDeleteItem by remember { mutableStateOf<TrashItemEntity?>(null) }
  var showBatchDeleteConfirm by remember { mutableStateOf(false) }
  var selectMode by remember { mutableStateOf(false) }
  var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
  val totalBytes = remember(trashItems) { trashItems.sumOf { it.sizeBytes } }

  LaunchedEffect(trashItems) {
    if (trashItems.isEmpty()) {
      selectMode = false
      selectedIds = emptySet()
    } else {
      val valid = trashItems.mapTo(HashSet()) { it.id }
      val pruned = selectedIds.intersect(valid)
      if (pruned.size != selectedIds.size) selectedIds = pruned
    }
  }

  BackHandler(enabled = selectMode) {
    selectMode = false
    selectedIds = emptySet()
  }

  Box(modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 920.dp)
          .align(Alignment.TopCenter),
    ) {
      // Top Claymorphism Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        GlassBubbleButton(
          icon = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          onClick = onBack,
          accentStart = IceCyan,
          accentEnd = DeepSapphire,
          soundCue = KronoSoundCue.BACK,
          modifier = Modifier.testTag("trash_back"),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Trash Bin",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
          )
          Text(
            text =
              if (trashItems.isEmpty()) "Recycle Bin is clear"
              else "${trashItems.size} item(s) • ${FormatUtils.formatBytes(totalBytes)}",
            style = MaterialTheme.typography.labelMedium,
            color = IceCyan,
          )
        }
        if (trashItems.isNotEmpty()) {
          GlassBubbleButton(
            icon = Icons.Rounded.Checklist,
            contentDescription = if (selectMode) "Exit Selection Mode" else "Select Multiple Trash Items",
            onClick = {
              selectMode = !selectMode
              if (!selectMode) selectedIds = emptySet()
            },
            isActive = selectMode,
            tint = if (selectMode) androidx.compose.ui.graphics.Color.White else IceCyan,
            accentStart = PrismaticViolet,
            accentEnd = IceCyan,
            soundCue = KronoSoundCue.TOGGLE,
            modifier = Modifier.testTag("trash_select_mode_button"),
          )
          LiquidGlassActionButton(
            onClick = { showEmptyConfirm = true },
            accentStart = NeonRed,
            accentEnd = MoltenAmber,
            soundCue = KronoSoundCue.DESTRUCTIVE,
            modifier = Modifier.testTag("trash_empty_button"),
          ) {
            androidx.compose.material3.Icon(
              imageVector = Icons.Rounded.DeleteSweep,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text("Empty", fontWeight = FontWeight.Bold)
          }
        }
      }

      if (selectMode && trashItems.isNotEmpty()) {
        GlassCard(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("trash_select_toolbar"),
          cornerRadius = 22.dp,
          borderAccentStart = PrismaticViolet.copy(alpha = 0.55f),
          borderAccentEnd = IceCyan.copy(alpha = 0.48f),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "${selectedIds.size} selected",
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            GlassChip(
              label = "Select All",
              selected = true,
              onClick = { selectedIds = trashItems.mapTo(HashSet()) { it.id } },
              accentColor = IceCyan,
              modifier = Modifier.testTag("trash_select_all_button"),
            )
            if (selectedIds.isNotEmpty()) {
              GlassChip(
                label = "Deselect All",
                selected = false,
                onClick = { selectedIds = emptySet() },
                accentColor = PrismaticViolet,
                modifier = Modifier.testTag("trash_deselect_all_button"),
              )
            }
            GlassChip(
              label = "Done",
              selected = false,
              onClick = {
                selectMode = false
                selectedIds = emptySet()
              },
              accentColor = WarmGold,
              soundCue = KronoSoundCue.BACK,
              modifier = Modifier.testTag("trash_select_done_button"),
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

      if (trashItems.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize().padding(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("trash_empty_state"),
            cornerRadius = 26.dp,
            borderAccentStart = IceCyan.copy(alpha = 0.65f),
            borderAccentEnd = LiquidEmerald.copy(alpha = 0.55f),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.Delete,
                contentDescription = null,
                accent = IceCyan,
                secondaryAccent = LiquidEmerald,
                boxSize = 58.dp,
                iconSize = 28.dp,
                cornerRadius = 18.dp,
              )
              Text(
                text = "Trash Bin is Empty",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
              )
              Text(
                text = "Deleted files moved to Trash stay safely recoverable here until you restore or permanently remove them.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding =
            PaddingValues(
              start = 16.dp,
              end = 16.dp,
              top = 4.dp,
              bottom = if (selectMode && selectedIds.isNotEmpty()) 96.dp else 28.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(trashItems, key = { it.id }) { item ->
            val kind =
              remember(item.kindName) {
                runCatching { FileKind.valueOf(item.kindName) }.getOrDefault(FileKind.OTHER)
              }
            val accent = FormatUtils.accentForKind(kind)
            val isSelected = item.id in selectedIds
            fun toggleSelect() {
              selectedIds =
                if (isSelected) selectedIds - item.id
                else selectedIds + item.id
            }
            GlassCard(
              modifier = Modifier.fillMaxWidth().testTag("trash_item_${item.id}"),
              cornerRadius = 24.dp,
              borderAccentStart = if (selectMode && isSelected) IceCyan else accent.copy(alpha = 0.55f),
              borderAccentEnd = if (selectMode && isSelected) LiquidEmerald else WarmGold.copy(alpha = 0.36f),
              onClick = if (selectMode) ::toggleSelect else null,
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  if (selectMode) {
                    LiquidGlassCheckboxOrb(
                      checked = isSelected,
                      onCheckedChange = { toggleSelect() },
                      accent = IceCyan,
                      contentDescription = "Select ${item.fileName}",
                      modifier = Modifier.testTag("trash_checkbox_${item.id}"),
                    )
                  }
                  LiquidGlassIconOrb(
                    icon = FormatUtils.iconForKind(kind),
                    contentDescription = item.fileName,
                    accent = accent,
                    secondaryAccent = ElectricBlue,
                    boxSize = 44.dp,
                    iconSize = 22.dp,
                    cornerRadius = 14.dp,
                  )
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = item.fileName,
                      style = MaterialTheme.typography.titleSmall,
                      color = TextPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "From: ${item.originalRelativePath.ifBlank { "Root" }}",
                      style = MaterialTheme.typography.labelSmall,
                      color = ActiveAccentCyan,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${FormatUtils.formatBytes(item.sizeBytes)} • Trashed ${FormatUtils.formatRelativeTime(item.trashedAtMs)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = TextSecondary,
                    )
                  }
                }
                if (!selectMode) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    LiquidGlassFrostedButton(
                      onClick = { pendingDeleteItem = item },
                      contentColor = NeonRed,
                      soundCue = KronoSoundCue.DESTRUCTIVE,
                      modifier = Modifier.testTag("trash_delete_${item.id}"),
                    ) {
                      androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.size(5.dp))
                      Text("Delete")
                    }
                    LiquidGlassActionButton(
                      onClick = { onRestoreItem(item) },
                      accentStart = LiquidEmerald,
                      accentEnd = IceCyan,
                      soundCue = KronoSoundCue.PRIMARY,
                      modifier = Modifier.testTag("trash_restore_${item.id}"),
                    ) {
                      androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.RestoreFromTrash,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.size(5.dp))
                      Text("Restore", fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    if (selectMode && selectedIds.isNotEmpty()) {
      val selectedItems = remember(trashItems, selectedIds) { trashItems.filter { it.id in selectedIds } }
      GlassCard(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("trash_batch_bar"),
        cornerRadius = 26.dp,
        borderAccentStart = IceCyan.copy(alpha = 0.65f),
        borderAccentEnd = LiquidEmerald.copy(alpha = 0.55f),
        fillAlphaTop = 0.24f,
        fillAlphaBottom = 0.14f,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(
            onClick = { showBatchDeleteConfirm = true },
            contentColor = NeonRed,
            soundCue = KronoSoundCue.DESTRUCTIVE,
            modifier = Modifier.weight(1f).testTag("trash_batch_delete"),
          ) {
            androidx.compose.material3.Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("Delete (${selectedItems.size})")
          }
          LiquidGlassActionButton(
            onClick = {
              onRestoreItems(selectedItems)
              selectMode = false
              selectedIds = emptySet()
            },
            accentStart = LiquidEmerald,
            accentEnd = IceCyan,
            soundCue = KronoSoundCue.PRIMARY,
            modifier = Modifier.weight(1f).testTag("trash_batch_restore"),
          ) {
            androidx.compose.material3.Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("Restore (${selectedItems.size})", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }

  pendingDeleteItem?.let { item ->
    GlassConfirmDialog(
      title = "Delete Permanently?",
      message = "'${item.fileName}' will be permanently erased and cannot be recovered.",
      confirmLabel = "Delete Forever",
      isDestructive = true,
      onConfirm = {
        pendingDeleteItem = null
        onDeleteForever(item)
      },
      onDismiss = { pendingDeleteItem = null },
    )
  }

  if (showBatchDeleteConfirm) {
    val selectedItems = trashItems.filter { it.id in selectedIds }
    GlassConfirmDialog(
      title = "Delete Selected Permanently?",
      message = "Permanently erase ${selectedItems.size} selected item(s) from Trash?",
      confirmLabel = "Delete Forever",
      isDestructive = true,
      onConfirm = {
        showBatchDeleteConfirm = false
        onDeleteItemsForever(selectedItems)
        selectMode = false
        selectedIds = emptySet()
      },
      onDismiss = { showBatchDeleteConfirm = false },
    )
  }

  if (showEmptyConfirm) {
    GlassConfirmDialog(
      title = "Empty Trash Bin?",
      message = "Permanently erase all ${trashItems.size} item(s) (${FormatUtils.formatBytes(totalBytes)})?",
      confirmLabel = "Empty Trash",
      isDestructive = true,
      onConfirm = {
        showEmptyConfirm = false
        onEmptyTrash()
      },
      onDismiss = { showEmptyConfirm = false },
    )
  }
}
