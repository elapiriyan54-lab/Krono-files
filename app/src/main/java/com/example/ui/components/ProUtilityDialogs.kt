package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.FileTagNoteEntity
import com.example.data.storage.OfflinePdfImageTools
import com.example.model.AbLoopState
import com.example.model.ImageCompressPreset
import com.example.model.KronoFileItem
import com.example.model.TagPreset
import com.example.ui.icons.rounded.ContentCut
import com.example.ui.icons.rounded.Image
import com.example.ui.icons.rounded.Label
import com.example.ui.icons.rounded.PictureAsPdf
import com.example.ui.icons.rounded.Repeat
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.DeepSapphire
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
import com.example.util.KronoSoundCue

fun colorForTagLabel(tag: String): Color {
  val clean = tag.trim().lowercase()
  return when (clean) {
    "#work", "work" -> IceCyan
    "#invoice", "invoice" -> WarmGold
    "#exam", "exam" -> PrismaticViolet
    "#personal", "personal" -> LiquidEmerald
    "#important", "important" -> NeonRed
    else -> DeepSapphire
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileTagNoteEditorDialog(
  targets: List<KronoFileItem>,
  existingTagNote: FileTagNoteEntity?,
  onSave: (tagLabel: String, stickyNote: String) -> Unit,
  onClear: () -> Unit,
  onDismiss: () -> Unit,
) {
  var tagText by remember(targets, existingTagNote) { mutableStateOf(existingTagNote?.tagLabel.orEmpty()) }
  var noteText by remember(targets, existingTagNote) { mutableStateOf(existingTagNote?.stickyNote.orEmpty()) }

  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("tag_note_editor_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = IceCyan,
      borderAccentEnd = PrismaticViolet,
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
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Label,
            contentDescription = null,
            accent = IceCyan,
            secondaryAccent = PrismaticViolet,
            boxSize = 42.dp,
            iconSize = 20.dp,
            cornerRadius = 14.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (targets.size == 1) "Smart Tag & Sticky Note" else "Tag ${targets.size} Selected Items",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
            Text(
              text = if (targets.size == 1) targets.first().name else "Applies tag & note to all selected files",
              style = MaterialTheme.typography.labelSmall,
              color = ActiveAccentCyan,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("tag_note_close"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
          }
        }

        Text(
          text = "Tag Preset",
          style = MaterialTheme.typography.labelLarge,
          color = TextPrimary,
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TagPreset.entries.forEach { preset ->
            val selected = tagText.trim().equals(preset.label, ignoreCase = true)
            GlassChip(
              label = preset.label,
              selected = selected,
              onClick = {
                tagText = if (selected) "" else preset.label
              },
              accentColor = colorForTagLabel(preset.label),
              modifier = Modifier.testTag("tag_preset_${preset.name.lowercase()}"),
            )
          }
        }

        OutlinedTextField(
          value = tagText,
          onValueChange = { tagText = it.take(36) },
          label = { Text("Custom Tag (e.g. #Receipts)") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = IceCyan),
          modifier = Modifier.fillMaxWidth().testTag("tag_custom_input"),
        )

        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it.take(400) },
          label = { Text("Quick Sticky Note") },
          minLines = 3,
          maxLines = 5,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = PrismaticViolet),
          modifier = Modifier.fillMaxWidth().testTag("sticky_note_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (existingTagNote != null || tagText.isNotBlank() || noteText.isNotBlank()) {
            LiquidGlassFrostedButton(
              onClick = onClear,
              contentColor = WarmGold,
              soundCue = KronoSoundCue.DESTRUCTIVE,
              modifier = Modifier.testTag("tag_note_clear"),
            ) {
              Text("Clear", color = WarmGold)
            }
          }
          LiquidGlassFrostedButton(onClick = onDismiss) {
            Text("Cancel", color = TextSecondary)
          }
          LiquidGlassActionButton(
            onClick = { onSave(tagText, noteText) },
            accentStart = IceCyan,
            accentEnd = DeepSapphire,
            soundCue = KronoSoundCue.PRIMARY,
            modifier = Modifier.testTag("tag_note_save"),
          ) {
            Text("Save", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun ImagesToPdfDialog(
  images: List<KronoFileItem>,
  onConfirm: (outputName: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("Krono_Images_${System.currentTimeMillis() % 1000}") }
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("images_to_pdf_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = NeonRed.copy(alpha = 0.72f),
      borderAccentEnd = WarmGold.copy(alpha = 0.65f),
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.PictureAsPdf,
            contentDescription = null,
            accent = NeonRed,
            secondaryAccent = WarmGold,
            boxSize = 42.dp,
            iconSize = 20.dp,
            cornerRadius = 14.dp,
          )
          Column {
            Text("Images to Single PDF", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
              "${images.size} image(s) queued offline • A4 layout",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }
        }
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("PDF File Name") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = IceCyan),
          modifier = Modifier.fillMaxWidth().testTag("images_pdf_name_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onDismiss) { Text("Cancel") }
          LiquidGlassActionButton(
            onClick = { onConfirm(name) },
            accentStart = IceCyan,
            accentEnd = DeepSapphire,
            modifier = Modifier.testTag("images_pdf_confirm"),
          ) {
            Text("Create PDF", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun MergePdfsDialog(
  pdfs: List<KronoFileItem>,
  onConfirm: (outputName: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("Merged_Document_${System.currentTimeMillis() % 1000}") }
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("merge_pdfs_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = IceCyan,
      borderAccentEnd = PrismaticViolet,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.PictureAsPdf,
            contentDescription = null,
            accent = IceCyan,
            secondaryAccent = PrismaticViolet,
            boxSize = 42.dp,
            iconSize = 20.dp,
            cornerRadius = 14.dp,
          )
          Column {
            Text("Merge ${pdfs.size} PDFs", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
              "Pages render sequentially on device (100% offline)",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }
        }
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 120.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(ClayRecessedWell.copy(alpha = 0.72f))
              .padding(10.dp)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          pdfs.forEachIndexed { idx, file ->
            Text(
              text = "${idx + 1}. ${file.name}",
              style = MaterialTheme.typography.labelSmall,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Merged Output Name") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = IceCyan),
          modifier = Modifier.fillMaxWidth().testTag("merge_pdfs_name_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onDismiss) { Text("Cancel") }
          LiquidGlassActionButton(
            onClick = { onConfirm(name) },
            accentStart = IceCyan,
            accentEnd = DeepSapphire,
            modifier = Modifier.testTag("merge_pdfs_confirm"),
          ) {
            Text("Merge PDFs", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun SplitPdfDialog(
  pdf: KronoFileItem,
  onConfirm: (rangeSpec: String, outputName: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var totalPages by remember(pdf.absolutePath) { mutableIntStateOf(0) }
  var rangeSpec by remember(pdf.absolutePath) { mutableStateOf("1-1") }
  var outName by remember(pdf.absolutePath) { mutableStateOf("${pdf.name.substringBeforeLast('.')}_split") }

  LaunchedEffect(pdf.absolutePath) {
    val count = OfflinePdfImageTools.getPdfPageCount(context, pdf)
    totalPages = count
    if (count > 0) {
      rangeSpec = if (count >= 2) "1-$count" else "1"
    }
  }

  val validationError =
    if (totalPages > 0) OfflinePdfImageTools.parsePageRange(rangeSpec, totalPages).exceptionOrNull()?.message
    else null

  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("split_pdf_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = WarmGold,
      borderAccentEnd = IceCyan,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.ContentCut,
            contentDescription = null,
            accent = WarmGold,
            secondaryAccent = IceCyan,
            boxSize = 42.dp,
            iconSize = 20.dp,
            cornerRadius = 14.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Split PDF Pages", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
              text = if (totalPages > 0) "${pdf.name} • $totalPages page(s)" else "${pdf.name} • Reading pages...",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        OutlinedTextField(
          value = rangeSpec,
          onValueChange = { rangeSpec = it },
          label = { Text("Page Range (e.g. 1-3 or 2)") },
          singleLine = true,
          isError = validationError != null,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = WarmGold),
          modifier = Modifier.fillMaxWidth().testTag("split_pdf_range_input"),
        )
        if (validationError != null) {
          Text(validationError, style = MaterialTheme.typography.labelSmall, color = NeonRed)
        }

        OutlinedTextField(
          value = outName,
          onValueChange = { outName = it },
          label = { Text("Output File Name") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = IceCyan),
          modifier = Modifier.fillMaxWidth().testTag("split_pdf_name_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onDismiss) { Text("Cancel") }
          LiquidGlassActionButton(
            onClick = { onConfirm(rangeSpec, outName) },
            enabled = validationError == null && rangeSpec.isNotBlank(),
            accentStart = WarmGold,
            accentEnd = MoltenAmber,
            modifier = Modifier.testTag("split_pdf_confirm"),
          ) {
            Text("Extract", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun CompressImagesDialog(
  images: List<KronoFileItem>,
  onConfirm: (preset: ImageCompressPreset) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedPreset by remember { mutableStateOf(ImageCompressPreset.BALANCED) }
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().testTag("compress_images_dialog"),
      cornerRadius = 28.dp,
      borderAccentStart = LiquidEmerald,
      borderAccentEnd = IceCyan,
      fillAlphaTop = 0.28f,
      fillAlphaBottom = 0.16f,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Image,
            contentDescription = null,
            accent = LiquidEmerald,
            secondaryAccent = IceCyan,
            boxSize = 42.dp,
            iconSize = 20.dp,
            cornerRadius = 14.dp,
          )
          Column {
            Text(
              text = if (images.size == 1) "Compress / Resize Image" else "Compress ${images.size} Images",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
            Text(
              "Saves a new _compressed.jpg copy safely",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          ImageCompressPreset.entries.forEach { preset ->
            val selected = selectedPreset == preset
            GlassCard(
              modifier = Modifier.fillMaxWidth().testTag("compress_preset_${preset.name.lowercase()}"),
              cornerRadius = 18.dp,
              borderAccentStart = if (selected) LiquidEmerald else GlassShadowDeep.copy(alpha = 0.30f),
              borderAccentEnd = if (selected) IceCyan else Color.Transparent,
              fillAlphaTop = if (selected) 0.34f else 0.14f,
              fillAlphaBottom = if (selected) 0.20f else 0.08f,
              onClick = { selectedPreset = preset },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(preset.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                  Text(
                    "Max ${preset.maxDimPx}px • ${preset.jpegQuality}% JPEG quality",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                  )
                }
                if (selected) {
                  Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = LiquidEmerald)
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onDismiss) { Text("Cancel") }
          LiquidGlassActionButton(
            onClick = { onConfirm(selectedPreset) },
            accentStart = LiquidEmerald,
            accentEnd = IceCyan,
            modifier = Modifier.testTag("compress_images_confirm"),
          ) {
            Text("Compress", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun AbLoopControlBar(
  abLoop: AbLoopState,
  onSetA: () -> Unit,
  onSetB: () -> Unit,
  onToggleLoop: () -> Unit,
  onClear: () -> Unit,
  testTagPrefix: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    GlassChip(
      label = abLoop.pointAMs?.let { "A ${FormatUtils.formatDuration(it)}" } ?: "Set A",
      selected = abLoop.pointAMs != null,
      onClick = onSetA,
      accentColor = IceCyan,
      modifier = Modifier.testTag("${testTagPrefix}_ab_set_a"),
    )
    GlassChip(
      label = abLoop.pointBMs?.let { "B ${FormatUtils.formatDuration(it)}" } ?: "Set B",
      selected = abLoop.pointBMs != null,
      onClick = onSetB,
      accentColor = WarmGold,
      modifier = Modifier.testTag("${testTagPrefix}_ab_set_b"),
    )
    GlassChip(
      label = if (abLoop.enabled) "A-B Loop ON" else "A-B Loop",
      selected = abLoop.enabled,
      leadingIcon = Icons.Rounded.Repeat,
      onClick = onToggleLoop,
      accentColor = if (abLoop.isConfigured) LiquidEmerald else TextMuted,
      modifier = Modifier.testTag("${testTagPrefix}_ab_toggle"),
    )
    if (abLoop.pointAMs != null || abLoop.pointBMs != null) {
      GlassChip(
        label = "Clear A-B",
        selected = false,
        onClick = onClear,
        accentColor = NeonRed,
        modifier = Modifier.testTag("${testTagPrefix}_ab_clear"),
      )
    }
  }
}
