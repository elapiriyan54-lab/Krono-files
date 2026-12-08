package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.ChronoMemoryEntity
import com.example.data.local.FileTagNoteEntity
import com.example.data.local.IntentQueueEntity
import com.example.data.local.MediaBookmarkEntity
import com.example.data.local.SafeDropEntity
import com.example.model.GlanceMetadata
import com.example.model.IntentActionType
import com.example.model.KronoFileItem
import com.example.ui.icons.rounded.Bolt
import com.example.ui.icons.rounded.Bookmark
import com.example.ui.icons.rounded.BookmarkAdd
import com.example.ui.icons.rounded.DeleteSweep
import com.example.ui.icons.rounded.FolderZip
import com.example.ui.icons.rounded.Label
import com.example.ui.icons.rounded.MoveToInbox
import com.example.ui.icons.rounded.PushPin
import com.example.ui.icons.rounded.Schedule
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstantGlanceDialog(
  item: KronoFileItem,
  metadata: GlanceMetadata?,
  memories: List<ChronoMemoryEntity>,
  isPinned: Boolean,
  tagNote: FileTagNoteEntity? = null,
  onEditTagNote: () -> Unit = {},
  onDismiss: () -> Unit,
  onOpen: () -> Unit,
  onStageToSafeDrop: () -> Unit,
  onQueueIntent: () -> Unit,
  onShare: () -> Unit,
  onTogglePin: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("instant_glance_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = IceCyan,
      borderAccentEnd = NeonViolet,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FileThumbnailOrIcon(item = item, boxSize = 48.dp, cornerRadius = 14.dp)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = item.name,
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Instant Glance Preview",
              style = MaterialTheme.typography.labelSmall,
              color = ActiveAccentCyan,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("glance_close_button"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = TextMuted)
          }
        }

        GlassCard(
          modifier = Modifier.fillMaxWidth(),
          cornerRadius = 18.dp,
          borderAccentStart = GlassBorderCyan,
          borderAccentEnd = NeonViolet,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            GlanceSpecRow("Size", if (item.isDirectory) "${item.childCount} items" else FormatUtils.formatBytes(item.sizeBytes))
            GlanceSpecRow("Modified", FormatUtils.formatDateShort(item.lastModifiedMs))
            GlanceSpecRow("Location", item.parentRelativePath.ifBlank { "Storage Root" })
            GlanceSpecRow(
              "MIME Type",
              metadata?.mimeType ?: if (item.isDirectory) "Folder" else item.extension.uppercase().ifBlank { "File" },
            )
            if (metadata?.widthPx != null && metadata.heightPx != null) {
              GlanceSpecRow("Dimensions", "${metadata.widthPx} x ${metadata.heightPx} px")
            }
            if (metadata?.durationMs != null) {
              GlanceSpecRow("Duration", FormatUtils.formatDuration(metadata.durationMs))
            }
          }
        }

        if (tagNote != null && (tagNote.tagLabel.isNotBlank() || tagNote.stickyNote.isNotBlank())) {
          GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("glance_tag_note_card"),
            cornerRadius = 18.dp,
            borderAccentStart = colorForTagLabel(tagNote.tagLabel).copy(alpha = 0.72f),
            borderAccentEnd = PrismaticViolet.copy(alpha = 0.45f),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (tagNote.tagLabel.isNotBlank()) {
                LiquidGlassBadgePill(
                  text = tagNote.tagLabel,
                  accent = colorForTagLabel(tagNote.tagLabel),
                  leadingIcon = Icons.Rounded.Label,
                )
              }
              if (tagNote.stickyNote.isNotBlank()) {
                Text(
                  text = tagNote.stickyNote,
                  style = MaterialTheme.typography.bodySmall,
                  color = TextPrimary,
                )
              }
            }
          }
        }

        if (memories.isNotEmpty()) {
          Text(
            text = "Chrono-Context History",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            memories.take(3).forEach { mem ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "• ${mem.actionLabel} (${mem.folderContext})",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = FormatUtils.formatRelativeTime(mem.recordedAtMs),
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                )
              }
            }
          }
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!item.isDirectory) {
            GlassChip(
              label = "Safe Drop",
              selected = false,
              onClick = onStageToSafeDrop,
              accentColor = LiquidEmerald,
              leadingIcon = Icons.Rounded.MoveToInbox,
              modifier = Modifier.testTag("glance_safe_drop_button"),
            )
          }
          GlassChip(
            label = "Queue Action",
            selected = false,
            onClick = onQueueIntent,
            accentColor = MoltenAmber,
            leadingIcon = Icons.Rounded.Bolt,
            modifier = Modifier.testTag("glance_queue_button"),
          )
          GlassChip(
            label = if (isPinned) "Pinned" else "Pin",
            selected = isPinned,
            onClick = onTogglePin,
            accentColor = IceCyan,
            leadingIcon = Icons.Rounded.PushPin,
            modifier = Modifier.testTag("glance_pin_button"),
          )
          GlassChip(
            label = if (tagNote != null && (tagNote.tagLabel.isNotBlank() || tagNote.stickyNote.isNotBlank())) "Edit Tag / Note" else "Tag / Note",
            selected = tagNote != null,
            onClick = onEditTagNote,
            accentColor = tagNote?.let { colorForTagLabel(it.tagLabel) } ?: WarmGold,
            leadingIcon = Icons.Rounded.Label,
            modifier = Modifier.testTag("glance_tag_note_button"),
          )
          if (!item.isDirectory) {
            GlassChip(
              label = "Share",
              selected = false,
              onClick = onShare,
              accentColor = NeonViolet,
              leadingIcon = Icons.Rounded.Share,
              modifier = Modifier.testTag("glance_share_button"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Close", color = TextSecondary)
          }
          LiquidGlassFrostedButton(
            onClick = onOpen,
            modifier = Modifier.testTag("glance_open_button"),
          ) {
            Text("Open", fontWeight = FontWeight.SemiBold, color = TextPrimary)
          }
        }
      }
    }
  }
}

@Composable
private fun GlanceSpecRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    Spacer(Modifier.size(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
      color = TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SafeDropTrayDialog(
  items: List<SafeDropEntity>,
  onDismiss: () -> Unit,
  onRemoveItem: (String) -> Unit,
  onClearAll: () -> Unit,
  onShareItems: (List<SafeDropEntity>) -> Unit,
  onMoveItems: (List<SafeDropEntity>) -> Unit,
  onZipItems: (List<SafeDropEntity>, String) -> Unit,
) {
  var selectedPaths by remember(items) { mutableStateOf(items.map { it.filePath }.toSet()) }
  var zipPromptOpen by remember { mutableStateOf(false) }
  var zipNameInput by remember { mutableStateOf("SafeDropBundle") }
  val selectedItems = items.filter { it.filePath in selectedPaths }
  val allSelected = items.isNotEmpty() && selectedPaths.size == items.size

  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("safe_drop_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = LiquidEmerald,
      borderAccentEnd = IceCyan,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.MoveToInbox,
            contentDescription = null,
            accent = LiquidEmerald,
            secondaryAccent = IceCyan,
            boxSize = 40.dp,
            iconSize = 20.dp,
            cornerRadius = 12.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Safe Drop Tray", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
              "${items.size} staged across folders",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }
          if (items.isNotEmpty()) {
            TextButton(
              onClick = {
                selectedPaths = if (allSelected) emptySet() else items.map { it.filePath }.toSet()
              },
              modifier = Modifier.testTag("safe_drop_select_all"),
            ) {
              Text(if (allSelected) "Deselect All" else "Select All", color = IceCyan)
            }
          }
        }

        if (items.isEmpty()) {
          Text(
            "Stage files from any folder or calendar day into Safe Drop Tray for quick cross-folder Move, ZIP, or Share.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(items, key = { it.filePath }) { entry ->
              val checked = entry.filePath in selectedPaths
              GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderAccentStart = if (checked) LiquidEmerald else GlassBorderCyan,
                borderAccentEnd = IceCyan,
                onClick = {
                  selectedPaths =
                    if (checked) selectedPaths - entry.filePath else selectedPaths + entry.filePath
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      entry.fileName,
                      style = MaterialTheme.typography.titleSmall,
                      color = TextPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${entry.parentRelativePath.ifBlank { "Root" }} • ${FormatUtils.formatBytes(entry.sizeBytes)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = TextMuted,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  if (checked) {
                    LiquidGlassBadgePill("Selected", LiquidEmerald)
                  }
                  IconButton(
                    onClick = { onRemoveItem(entry.filePath) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Unstage ${entry.fileName}", tint = TextMuted)
                  }
                }
              }
            }
          }

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            GlassChip(
              label = "Share (${selectedItems.size})",
              selected = false,
              onClick = { if (selectedItems.isNotEmpty()) onShareItems(selectedItems) },
              accentColor = IceCyan,
              leadingIcon = Icons.Rounded.Share,
              modifier = Modifier.testTag("safe_drop_share_button"),
            )
            GlassChip(
              label = "Move",
              selected = false,
              onClick = { if (selectedItems.isNotEmpty()) onMoveItems(selectedItems) },
              accentColor = LiquidEmerald,
              modifier = Modifier.testTag("safe_drop_move_button"),
            )
            GlassChip(
              label = "ZIP",
              selected = false,
              onClick = { if (selectedItems.isNotEmpty()) zipPromptOpen = true },
              accentColor = MoltenAmber,
              leadingIcon = Icons.Rounded.FolderZip,
              modifier = Modifier.testTag("safe_drop_zip_button"),
            )
            GlassChip(
              label = "Clear Tray",
              selected = false,
              onClick = onClearAll,
              accentColor = NeonRed,
              leadingIcon = Icons.Rounded.DeleteSweep,
              modifier = Modifier.testTag("safe_drop_clear_button"),
            )
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) {
            Text("Done", color = IceCyan, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }

  if (zipPromptOpen) {
    GlassTextInputDialog(
      title = "Create ZIP Archive",
      label = "Archive name",
      initialValue = zipNameInput,
      confirmLabel = "Create",
      onConfirm = { name ->
        zipNameInput = name
        zipPromptOpen = false
        onZipItems(selectedItems, name.ifBlank { "SafeDropBundle" })
      },
      onDismiss = { zipPromptOpen = false },
    )
  }
}

@Composable
fun QueueIntentPickerDialog(
  itemCount: Int,
  onDismiss: () -> Unit,
  onConfirm: (IntentActionType, String) -> Unit,
) {
  var selectedAction by remember { mutableStateOf(IntentActionType.SHARE) }
  var note by remember { mutableStateOf("") }

  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth(),
      cornerRadius = 28.dp,
      borderAccentStart = MoltenAmber,
      borderAccentEnd = IceCyan,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Queue Next Action ($itemCount)",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
        IntentActionType.entries.forEach { action ->
          val active = action == selectedAction
          GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("intent_pick_${action.name}"),
            cornerRadius = 14.dp,
            borderAccentStart = if (active) MoltenAmber else GlassBorderCyan,
            borderAccentEnd = IceCyan,
            onClick = { selectedAction = action },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(action.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
              if (active) LiquidGlassBadgePill("Selected", MoltenAmber)
            }
          }
        }
        ClayInputWell(
          value = note,
          onValueChange = { note = it },
          placeholder = "Optional reminder note",
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
          LiquidGlassFrostedButton(
            onClick = { onConfirm(selectedAction, note) },
            modifier = Modifier.testTag("intent_pick_confirm"),
          ) {
            Text("Add to Stack", fontWeight = FontWeight.SemiBold, color = TextPrimary)
          }
        }
      }
    }
  }
}

@Composable
fun IntentQueueDialog(
  entries: List<IntentQueueEntity>,
  onDismiss: () -> Unit,
  onExecute: (IntentQueueEntity) -> Unit,
  onRemove: (Long) -> Unit,
  onClearAll: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("intent_queue_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = MoltenAmber,
      borderAccentEnd = IceCyan,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Bolt,
            contentDescription = null,
            accent = MoltenAmber,
            secondaryAccent = IceCyan,
            boxSize = 40.dp,
            iconSize = 20.dp,
            cornerRadius = 12.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Intent Queue", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
              "${entries.size} pending follow-up action(s)",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }
          if (entries.isNotEmpty()) {
            TextButton(
              onClick = onClearAll,
              modifier = Modifier.testTag("intent_queue_clear_button"),
            ) {
              Text("Clear", color = NeonRed)
            }
          }
        }

        if (entries.isEmpty()) {
          Text(
            "Park files for pending Rename, Move, ZIP, Share, Vault, or Trash actions so you can execute them cleanly when ready.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(entries, key = { it.id }) { entry ->
              val action = runCatching { IntentActionType.valueOf(entry.actionTypeName) }.getOrDefault(IntentActionType.SHARE)
              GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderAccentStart = MoltenAmber,
                borderAccentEnd = IceCyan,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      entry.fileName,
                      style = MaterialTheme.typography.titleSmall,
                      color = TextPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      buildString {
                        append(action.label)
                        if (entry.note.isNotBlank()) append(" • ${entry.note}")
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmGold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  GlassChip(
                    label = "Run",
                    selected = true,
                    onClick = { onExecute(entry) },
                    accentColor = LiquidEmerald,
                    modifier = Modifier.testTag("intent_run_${entry.id}"),
                  )
                  IconButton(
                    onClick = { onRemove(entry.id) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove queued action", tint = TextMuted)
                  }
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Done", color = TextSecondary)
          }
          if (entries.isNotEmpty()) {
            LiquidGlassFrostedButton(
              onClick = { onExecute(entries.first()) },
              modifier = Modifier.testTag("intent_execute_next_button"),
            ) {
              Text("Execute Next", fontWeight = FontWeight.SemiBold, color = TextPrimary)
            }
          }
        }
      }
    }
  }
}

@Composable
fun MediaBookmarksDialog(
  mediaName: String,
  currentPositionMs: Long,
  bookmarks: List<MediaBookmarkEntity>,
  onDismiss: () -> Unit,
  onAddBookmark: (Long, String) -> Unit,
  onSeekTo: (Long) -> Unit,
  onDeleteBookmark: (Long) -> Unit,
) {
  var labelInput by remember { mutableStateOf("") }
  val dismissInteraction = remember { MutableInteractionSource() }
  val cardInteraction = remember { MutableInteractionSource() }

  BackHandler(onBack = onDismiss)

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0xFF1E293B).copy(alpha = 0.38f))
        .clickable(
          interactionSource = dismissInteraction,
          indication = null,
          onClick = onDismiss,
        )
        .padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlassCard(
      modifier =
        Modifier.widthIn(max = 440.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = cardInteraction,
            indication = null,
            onClick = {},
          )
          .testTag("media_bookmarks_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = NeonCyan,
      borderAccentEnd = NeonViolet,
      fillAlphaTop = 0.30f,
      fillAlphaBottom = 0.18f,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Bookmark,
            contentDescription = null,
            accent = NeonCyan,
            secondaryAccent = NeonViolet,
            boxSize = 40.dp,
            iconSize = 20.dp,
            cornerRadius = 12.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Timeline Moments", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
              mediaName,
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        ClayInputWell(
          value = labelInput,
          onValueChange = { labelInput = it },
          placeholder = "Moment @ ${FormatUtils.formatDuration(currentPositionMs)}",
          fieldModifier = Modifier.testTag("bookmark_label_input"),
        )

        LiquidGlassFrostedButton(
          onClick = {
            onAddBookmark(currentPositionMs, labelInput)
            labelInput = ""
          },
          modifier = Modifier.fillMaxWidth().testTag("add_bookmark_confirm_button"),
        ) {
          Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = IceCyan, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text(
            "Save Moment at ${FormatUtils.formatDuration(currentPositionMs)}",
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
          )
        }

        if (bookmarks.isEmpty()) {
          Text(
            "No saved moments yet. Save timestamps while playing to jump right back anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(bookmarks, key = { it.id }) { bm ->
              GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("bookmark_item_${bm.id}"),
                cornerRadius = 16.dp,
                borderAccentStart = IceCyan,
                borderAccentEnd = NeonViolet,
                onClick = {
                  onSeekTo(bm.positionMs)
                  onDismiss()
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  LiquidGlassBadgePill(FormatUtils.formatDuration(bm.positionMs), IceCyan)
                  Text(
                    bm.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  IconButton(
                    onClick = { onDeleteBookmark(bm.id) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_bookmark_${bm.id}"),
                  ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete bookmark", tint = TextMuted)
                  }
                }
              }
            }
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) {
            Text("Done", color = IceCyan, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@Composable
fun ChronoMemoryDialog(
  memories: List<ChronoMemoryEntity>,
  onDismiss: () -> Unit,
  onClearAll: () -> Unit,
  onInspectPath: (String) -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("chrono_memory_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = NeonViolet,
      borderAccentEnd = IceCyan,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Schedule,
            contentDescription = null,
            accent = NeonViolet,
            secondaryAccent = IceCyan,
            boxSize = 40.dp,
            iconSize = 20.dp,
            cornerRadius = 12.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Chrono-Context Memory", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text("Date, time & folder trail of recent files", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          }
          if (memories.isNotEmpty()) {
            TextButton(onClick = onClearAll) { Text("Clear", color = NeonRed) }
          }
        }

        if (memories.isEmpty()) {
          Text(
            "Files you open, rename, move, ZIP, or stage automatically leave a lightweight offline time & folder trace here.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(memories, key = { it.id }) { mem ->
              GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderAccentStart = NeonViolet,
                borderAccentEnd = IceCyan,
                onClick = {
                  onInspectPath(mem.filePath)
                  onDismiss()
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      mem.fileName,
                      style = MaterialTheme.typography.titleSmall,
                      color = TextPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${mem.actionLabel} • ${mem.folderContext}",
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmGold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    text = FormatUtils.formatDateShort(mem.recordedAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                  )
                }
              }
            }
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) {
            Text("Done", color = IceCyan, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@Composable
private fun ClayInputWell(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  fieldModifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(ClayRecessedWell)
        .drawBehind {
          val cr = 18.dp.toPx()
          drawRoundRect(
            brush = Brush.verticalGradient(listOf(GlassShadowDeep.copy(alpha = 0.32f), Color.Transparent)),
            topLeft = Offset.Zero,
            size = Size(size.width, size.height * 0.42f),
            cornerRadius = CornerRadius(cr, cr),
          )
        }
        .border(
          1.2.dp,
          Brush.linearGradient(listOf(GlassShadowDeep.copy(alpha = 0.34f), Color.White)),
          RoundedCornerShape(18.dp),
        )
        .padding(horizontal = 14.dp, vertical = 12.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    if (value.isEmpty()) {
      Text(
        text = placeholder,
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
      cursorBrush = SolidColor(IceCyan),
      modifier = fieldModifier.fillMaxWidth(),
    )
  }
}
