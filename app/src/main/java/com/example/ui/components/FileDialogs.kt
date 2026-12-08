package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.FileKind
import com.example.model.KronoFileItem
import com.example.ui.icons.rounded.Android
import com.example.ui.icons.rounded.Folder
import com.example.ui.icons.rounded.ZoomOutMap
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

@Composable
fun GlassTextInputDialog(
  title: String,
  label: String,
  initialValue: String,
  confirmLabel: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var value by remember { mutableStateOf(initialValue) }
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth(),
      cornerRadius = 28.dp,
      borderAccentStart = NeonCyan,
      borderAccentEnd = NeonViolet,
      fillAlphaTop = 0.24f,
      fillAlphaBottom = 0.14f,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        OutlinedTextField(
          value = value,
          onValueChange = { value = it },
          label = { Text(label) },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = NeonCyan),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(modifier = Modifier.size(10.dp))
          LiquidGlassActionButton(
            onClick = { onConfirm(value) },
            accentStart = IceCyan,
            accentEnd = DeepSapphire,
          ) {
            Text(confirmLabel, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun GlassConfirmDialog(
  title: String,
  message: String,
  confirmLabel: String,
  isDestructive: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val accent = if (isDestructive) NeonRed else NeonCyan
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth(),
      cornerRadius = 28.dp,
      borderAccentStart = accent,
      borderAccentEnd = NeonViolet,
      fillAlphaTop = 0.24f,
      fillAlphaBottom = 0.14f,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onDismiss, soundCue = KronoSoundCue.BACK) { Text("Cancel") }
          Spacer(modifier = Modifier.size(10.dp))
          LiquidGlassActionButton(
            onClick = onConfirm,
            accentStart = accent,
            accentEnd = if (isDestructive) MoltenAmber else DeepSapphire,
            soundCue = if (isDestructive) KronoSoundCue.DESTRUCTIVE else KronoSoundCue.PRIMARY,
          ) {
            Text(confirmLabel, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun FolderPickerDialog(
  title: String,
  folders: List<KronoFileItem>,
  isUsingDeviceStorage: Boolean = false,
  hasMediaFallbackAccess: Boolean = false,
  onSelectFolder: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth(),
      cornerRadius = 28.dp,
      borderAccentStart = NeonCyan,
      borderAccentEnd = NeonViolet,
      fillAlphaTop = 0.24f,
      fillAlphaBottom = 0.14f,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(folders, key = { it.absolutePath + it.relativePath }) { folder ->
            GlassCard(
              modifier = Modifier.fillMaxWidth(),
              cornerRadius = 20.dp,
              borderAccentStart = IceCyan,
              borderAccentEnd = ElectricBlue,
              fillAlphaTop = 0.18f,
              fillAlphaBottom = 0.10f,
              elevationShadowAlpha = 0.36f,
              onClick = { onSelectFolder(folder.relativePath) },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                LiquidGlassIconOrb(
                  icon = Icons.Rounded.Folder,
                  contentDescription = null,
                  accent = IceCyan,
                  secondaryAccent = DeepSapphire,
                  boxSize = 38.dp,
                  iconSize = 20.dp,
                  cornerRadius = 14.dp,
                )
                Column {
                  Text(
                    text =
                      if (folder.relativePath.isBlank()) {
                        when {
                          hasMediaFallbackAccess -> "Device Media & Docs (Root)"
                          isUsingDeviceStorage -> "Device Storage (Root)"
                          else -> "App Sandbox (Root)"
                        }
                      } else folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                  )
                  if (folder.relativePath.isNotBlank()) {
                    Text(
                      text = folder.relativePath,
                      style = MaterialTheme.typography.labelSmall,
                      color = TextSecondary,
                    )
                  }
                }
              }
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          LiquidGlassFrostedButton(onClick = onDismiss) { Text("Close") }
        }
      }
    }
  }
}

@Composable
fun ImagePreviewDialog(
  file: File,
  title: String,
  contentUri: String? = null,
  sizeBytes: Long = file.length(),
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  val item =
    remember(file.absolutePath, title, contentUri, sizeBytes) {
      KronoFileItem(
        id = contentUri ?: file.absolutePath,
        name = title,
        absolutePath = file.absolutePath,
        relativePath = file.name,
        parentRelativePath = "",
        isDirectory = false,
        sizeBytes = sizeBytes,
        lastModifiedMs = file.lastModified(),
        extension = file.extension.lowercase(),
        kind = FileKind.IMAGE,
        contentUri = contentUri,
      )
    }
  ImagePreviewDialog(
    item = item,
    galleryItems = listOf(item),
    onShare = { onShare() },
    onDismiss = onDismiss,
  )
}

@Composable
fun ImagePreviewDialog(
  item: KronoFileItem,
  galleryItems: List<KronoFileItem> = listOf(item),
  onShare: (KronoFileItem) -> Unit,
  onDismiss: () -> Unit,
  onRename: ((KronoFileItem) -> Unit)? = null,
  onLockToVault: ((KronoFileItem) -> Unit)? = null,
  onMoveToTrash: ((KronoFileItem) -> Unit)? = null,
) {
  val context = LocalContext.current
  val gallery =
    remember(galleryItems, item) {
      val images = galleryItems.filter { it.kind == FileKind.IMAGE && !it.isDirectory }
      when {
        images.isEmpty() -> listOf(item)
        images.any { it.absolutePath == item.absolutePath || it.id == item.id } -> images
        else -> listOf(item) + images
      }
    }
  var currentIndex by
    remember(gallery, item.id) {
      mutableIntStateOf(
        gallery
          .indexOfFirst { it.absolutePath == item.absolutePath || it.id == item.id }
          .coerceAtLeast(0),
      )
    }
  val safeIndex = currentIndex.coerceIn(0, (gallery.size - 1).coerceAtLeast(0))
  val activeItem = gallery[safeIndex]

  var scale by remember(activeItem.id) { mutableFloatStateOf(1f) }
  var offset by remember(activeItem.id) { mutableStateOf(Offset.Zero) }
  var swipeAccumX by remember(activeItem.id) { mutableFloatStateOf(0f) }
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  var hudVisible by remember { mutableStateOf(true) }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color(0xFF0F172A))
          .onSizeChanged { viewportSize = it }
          .testTag("photo_viewer_fullscreen"),
    ) {
      val imageModel: Any =
        remember(activeItem.contentUri, activeItem.absolutePath) {
          activeItem.contentUri?.let { Uri.parse(it) } ?: File(activeItem.absolutePath)
        }
      val request =
        remember(imageModel) {
          ImageRequest.Builder(context)
            .data(imageModel)
            .crossfade(120)
            .build()
        }

      AsyncImage(
        model = request,
        contentDescription = activeItem.name,
        contentScale = ContentScale.Fit,
        modifier =
          Modifier.fillMaxSize()
            .pointerInput(activeItem.id, safeIndex, gallery.size) {
              detectTransformGestures { _, pan, zoom, _ ->
                val newScale = (scale * zoom).coerceIn(1f, 5f)
                if (newScale <= 1.03f && zoom == 1f) {
                  scale = 1f
                  offset = Offset.Zero
                  swipeAccumX += pan.x
                  if (swipeAccumX > 130f && safeIndex > 0) {
                    swipeAccumX = 0f
                    currentIndex = safeIndex - 1
                  } else if (swipeAccumX < -130f && safeIndex < gallery.lastIndex) {
                    swipeAccumX = 0f
                    currentIndex = safeIndex + 1
                  }
                } else {
                  swipeAccumX = 0f
                  scale = newScale
                  val maxOffsetX = (viewportSize.width * (newScale - 1f)) / 2f
                  val maxOffsetY = (viewportSize.height * (newScale - 1f)) / 2f
                  offset =
                    Offset(
                      x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                      y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY),
                    )
                }
              }
            }
            .pointerInput(activeItem.id) {
              detectTapGestures(
                onTap = { hudVisible = !hudVisible },
                onDoubleTap = {
                  if (scale > 1.05f) {
                    scale = 1f
                    offset = Offset.Zero
                  } else {
                    scale = 2.5f
                  }
                },
              )
            }
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              translationX = offset.x
              translationY = offset.y
            },
      )

      // Top Claymorphism HUD
      AnimatedVisibility(
        visible = hudVisible,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(140)),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        GlassCard(
          modifier =
            Modifier.fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 14.dp, vertical = 10.dp),
          cornerRadius = 26.dp,
          borderAccentStart = IceCyan,
          borderAccentEnd = PrismaticViolet,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            GlassBubbleButton(
              icon = Icons.Rounded.Close,
              contentDescription = "Close photo viewer",
              onClick = onDismiss,
              size = 48.dp,
              tint = TextPrimary,
              accentStart = IceCyan,
              accentEnd = DeepSapphire,
              soundCue = KronoSoundCue.BACK,
              modifier = Modifier.testTag("photo_viewer_close"),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = activeItem.name,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val counterText =
                if (gallery.size > 1) "${safeIndex + 1} / ${gallery.size} • "
                else ""
              Text(
                text = "$counterText${FormatUtils.formatBytes(activeItem.sizeBytes)} • ${FormatUtils.formatDateShort(activeItem.lastModifiedMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = ActiveAccentCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (onRename != null) {
              GlassBubbleButton(
                icon = Icons.Rounded.Edit,
                contentDescription = "Rename photo",
                onClick = { onRename(activeItem) },
                size = 48.dp,
                tint = PrismaticViolet,
                accentStart = PrismaticViolet,
                accentEnd = IceCyan,
                modifier = Modifier.testTag("photo_viewer_rename"),
              )
            }
            GlassBubbleButton(
              icon = Icons.Rounded.Share,
              contentDescription = "Share photo",
              onClick = { onShare(activeItem) },
              size = 48.dp,
              tint = IceCyan,
              accentStart = LiquidEmerald,
              accentEnd = IceCyan,
              modifier = Modifier.testTag("photo_viewer_share"),
            )
          }
        }
      }

      // Bottom Claymorphism Control Dock
      AnimatedVisibility(
        visible = hudVisible,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(140)),
        modifier = Modifier.align(Alignment.BottomCenter),
      ) {
        GlassCard(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 14.dp),
          cornerRadius = 28.dp,
          borderAccentStart = IceCyan,
          borderAccentEnd = MoltenAmber,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GlassBubbleButton(
              icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
              contentDescription = "Previous photo",
              onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
              size = 48.dp,
              tint = if (safeIndex > 0) TextPrimary else TextMuted.copy(alpha = 0.4f),
              accentStart = IceCyan,
              accentEnd = DeepSapphire,
              modifier = Modifier.testTag("photo_viewer_prev"),
            )
            LiquidGlassFrostedButton(
              onClick = {
                if (scale > 1.05f) {
                  scale = 1f
                  offset = Offset.Zero
                } else {
                  scale = 2.5f
                }
              },
              modifier = Modifier.testTag("photo_viewer_zoom_toggle"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ZoomOutMap,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = String.format(Locale.US, "%.1fx", scale),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
            if (onLockToVault != null) {
              GlassBubbleButton(
                icon = Icons.Rounded.Lock,
                contentDescription = "Lock photo to Safe Vault",
                onClick = { onLockToVault(activeItem) },
                size = 48.dp,
                tint = PrismaticViolet,
                accentStart = PrismaticViolet,
                accentEnd = ElectricBlue,
                modifier = Modifier.testTag("photo_viewer_vault"),
              )
            }
            if (onMoveToTrash != null) {
              GlassBubbleButton(
                icon = Icons.Rounded.Delete,
                contentDescription = "Move photo to Trash",
                onClick = {
                  onMoveToTrash(activeItem)
                  onDismiss()
                },
                size = 48.dp,
                tint = NeonRed,
                accentStart = NeonRed,
                accentEnd = MoltenAmber,
                soundCue = KronoSoundCue.DESTRUCTIVE,
                modifier = Modifier.testTag("photo_viewer_trash"),
              )
            }
            GlassBubbleButton(
              icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = "Next photo",
              onClick = { if (safeIndex < gallery.lastIndex) currentIndex = safeIndex + 1 },
              size = 48.dp,
              tint = if (safeIndex < gallery.lastIndex) TextPrimary else TextMuted.copy(alpha = 0.4f),
              accentStart = IceCyan,
              accentEnd = DeepSapphire,
              modifier = Modifier.testTag("photo_viewer_next"),
            )
          }
        }
      }
    }
  }
}

@Composable
fun ApkInspectorDialog(
  file: File,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val infoText by
    produceState(
      initialValue = "Inspecting APK package (${FormatUtils.formatBytes(file.length())})...",
      key1 = file.absolutePath,
    ) {
      value =
        withContext(Dispatchers.IO) {
          val pm = context.packageManager
          val pkgInfo = runCatching { pm.getPackageArchiveInfo(file.absolutePath, 0) }.getOrNull()
          if (pkgInfo != null) {
            "Package: ${pkgInfo.packageName}\nVersion: ${pkgInfo.versionName ?: "1.0"}\nSize: ${FormatUtils.formatBytes(file.length())}"
          } else {
            val manifest =
              runCatching {
                ZipInputStream(file.inputStream()).use { zis ->
                  var entry = zis.nextEntry
                  while (entry != null) {
                    if (entry.name.contains("MANIFEST.MF", ignoreCase = true)) {
                      return@runCatching zis.readBytes().decodeToString()
                    }
                    entry = zis.nextEntry
                  }
                  null
                }
              }.getOrNull()
            manifest ?: "APK Package File\nSize: ${FormatUtils.formatBytes(file.length())}\nRead-only offline inspection."
          }
        }
    }
  Dialog(onDismissRequest = onDismiss) {
    GlassCard(
      modifier = Modifier.fillMaxWidth(),
      cornerRadius = 28.dp,
      borderAccentStart = NeonGreen,
      borderAccentEnd = NeonCyan,
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Android,
            contentDescription = null,
            accent = NeonGreen,
            secondaryAccent = IceCyan,
            boxSize = 42.dp,
            iconSize = 22.dp,
            cornerRadius = 15.dp,
          )
          Text(file.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Text(text = infoText, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(
          text = "Offline APK inspector — verifies package metadata before installation.",
          style = MaterialTheme.typography.labelSmall,
          color = WarmGold,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onShare) { Text("Share") }
          LiquidGlassActionButton(
            onClick = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val settingsIntent =
                  Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                  )
                context.startActivity(settingsIntent)
              } else {
                runCatching {
                  val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                  val installIntent =
                    Intent(Intent.ACTION_VIEW).apply {
                      setDataAndType(uri, "application/vnd.android.package-archive")
                      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                  context.startActivity(installIntent)
                }
              }
            },
            accentStart = NeonGreen,
            accentEnd = IceCyan,
          ) {
            Text("Install", fontWeight = FontWeight.Bold)
          }
          LiquidGlassFrostedButton(onClick = onDismiss) { Text("Close") }
        }
      }
    }
  }
}
