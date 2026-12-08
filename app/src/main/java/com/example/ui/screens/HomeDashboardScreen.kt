package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import com.example.ui.icons.rounded.Android
import com.example.ui.icons.rounded.CleaningServices
import com.example.ui.icons.rounded.Code
import com.example.ui.icons.rounded.CreateNewFolder
import com.example.ui.icons.rounded.Description
import com.example.ui.icons.rounded.Download
import com.example.ui.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Lock
import com.example.ui.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import com.example.ui.icons.rounded.PhotoLibrary
import com.example.ui.icons.rounded.PictureAsPdf
import com.example.ui.icons.rounded.PushPin
import com.example.ui.icons.rounded.QueueMusic
import com.example.ui.icons.rounded.Timeline
import com.example.ui.icons.rounded.UploadFile
import com.example.ui.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.icons.rounded.AdminPanelSettings
import com.example.ui.icons.rounded.CloudDone
import com.example.ui.icons.rounded.CloudOff
import com.example.ui.icons.rounded.CloudSync
import com.example.ui.icons.rounded.CloudUpload
import com.example.ui.icons.rounded.NotificationsActive
import com.example.ui.icons.rounded.PermMedia
import com.example.ui.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import com.example.R
import com.example.data.local.ChronoMemoryEntity
import com.example.data.local.PinnedItemEntity
import com.example.data.storage.KronoStorageRepository
import com.example.model.BackgroundVideoSource
import com.example.model.ChronoMoodMode
import com.example.model.FileCategory
import com.example.model.FileKind
import com.example.model.StorageStats
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassTextInputDialog
import com.example.ui.components.LiquidGlassBadgePill
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.icons.rounded.Bolt
import com.example.ui.icons.rounded.CalendarMonth
import com.example.ui.icons.rounded.MoveToInbox
import com.example.ui.icons.rounded.PieChart
import com.example.ui.icons.rounded.Schedule
import com.example.ui.icons.rounded.WbSunny
import com.example.ui.icons.rounded.Wifi
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.CrystalHighlight
import com.example.ui.theme.CrystalSpecular
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.GlassLowerDepth
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.GlassSurfaceBase
import com.example.ui.theme.IceCyan
import com.example.ui.theme.IndigoGlass
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue
import com.example.util.LocalKronoSound
import com.example.viewmodel.DriveSyncUiState
import com.example.viewmodel.StoragePermissionUiState

private data class CategoryTileSpec(
  val category: FileCategory,
  val icon: ImageVector,
  val accent: Color,
  val subtitle: String,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
  userName: String,
  storageStats: StorageStats,
  permissionState: StoragePermissionUiState,
  driveSyncState: DriveSyncUiState,
  unreadNotifications: Int,
  onOpenVault: () -> Unit,
  onOpenNotifications: () -> Unit,
  onOpenChronos: () -> Unit,
  onOpenCleanup: () -> Unit,
  onOpenCategory: (FileCategory) -> Unit,
  onImportMedia: () -> Unit,
  onImportDocument: () -> Unit,
  onCreateFolder: (String) -> Unit,
  onCreateNewDocument: (String) -> Unit,
  onOpenAbout: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
  onUpdateUserName: (String) -> Unit,
  onRequestAllFilesAccess: () -> Unit,
  onRequestMediaAndAlertsPermissions: () -> Unit,
  onConnectGoogleDrive: () -> Unit,
  onSyncNewFilesToDrive: () -> Unit,
  onDisconnectGoogleDrive: () -> Unit,
  pinnedItems: List<PinnedItemEntity> = emptyList(),
  trashCount: Int = 0,
  chronoMoodMode: ChronoMoodMode = ChronoMoodMode.AUTO,
  intentQueueCount: Int = 0,
  safeDropCount: Int = 0,
  recentMemories: List<ChronoMemoryEntity> = emptyList(),
  onOpenPinnedItem: (PinnedItemEntity) -> Unit = {},
  onUnpinItem: (String) -> Unit = {},
  onOpenTrash: () -> Unit = {},
  onOpenCalendar: () -> Unit = {},
  onOpenSafeDrop: () -> Unit = {},
  onOpenIntentQueue: () -> Unit = {},
  onOpenChronoMemory: () -> Unit = {},
  onInspectMemoryPath: (String) -> Unit = {},
  wifiTransferRunning: Boolean = false,
  onOpenWifiTransfer: () -> Unit = {},
  onOpenFolderAnalyzer: () -> Unit = {},
  backgroundVideoSource: BackgroundVideoSource? = null,
  onReturnToVideoFromAudio: (BackgroundVideoSource) -> Unit = {},
  hasBottomBar: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val playSound = LocalKronoSound.current
  var showFabSheet by remember { mutableStateOf(false) }
  var showNewFolderDialog by remember { mutableStateOf(false) }
  var showNameDialog by remember { mutableStateOf(false) }

  val categories =
    remember {
      listOf(
        CategoryTileSpec(FileCategory.PHOTOS, Icons.Rounded.PhotoLibrary, NeonCyan, "Gallery & Shots"),
        CategoryTileSpec(FileCategory.VIDEOS, Icons.Rounded.VideoLibrary, NeonViolet, "HD Clips"),
        CategoryTileSpec(FileCategory.AUDIO, Icons.Rounded.MusicNote, WarmAmber, "MP3 & Playlists"),
        CategoryTileSpec(FileCategory.DOCUMENTS, Icons.Rounded.Description, NeonCyan, "Doc / Code / PDF"),
        CategoryTileSpec(FileCategory.DOWNLOADS, Icons.Rounded.Download, NeonGreen, "Offline Saved"),
        CategoryTileSpec(FileCategory.APKS, Icons.Rounded.Android, NeonGreen, "App Packages"),
        CategoryTileSpec(FileCategory.ARCHIVES, Icons.Rounded.FolderZip, WarmAmber, "ZIP / RAR Vault"),
      )
    }

  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  Box(modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val gridColumns =
        when {
          maxWidth >= 840.dp -> 4
          maxWidth >= 600.dp -> 3
          else -> 2
        }
      val rows = categories.chunked(gridColumns)

      LazyColumn(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .widthIn(max = 980.dp)
            .align(Alignment.TopCenter),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = navBottom + if (hasBottomBar) 196.dp else 96.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        // 1. Top Header Bar
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier =
                Modifier.weight(1f)
                  .padding(end = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(50.dp)
                    .drawBehind {
                      val cr = 16.dp.toPx()
                      drawRoundRect(
                        color = Color.White.copy(alpha = 0.78f),
                        topLeft = Offset(-1.5.dp.toPx(), -1.5.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(cr, cr),
                      )
                      drawRoundRect(
                        color = GlassShadowDeep.copy(alpha = 0.34f),
                        topLeft = Offset(1.5.dp.toPx(), 4.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(cr, cr),
                      )
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .border(
                      width = 1.4.dp,
                      brush =
                        Brush.linearGradient(
                          listOf(Color.White, LiquidEmerald.copy(alpha = 0.55f), GlassShadowDeep.copy(alpha = 0.24f))
                        ),
                      shape = RoundedCornerShape(16.dp),
                    )
                    .clickable {
                      playSound(KronoSoundCue.TAP)
                      onOpenAbout()
                    }
                    .testTag("home_logo_about_button"),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  painter = painterResource(id = R.drawable.kronofiles_logo),
                  contentDescription = "About KronoFiles",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
              Column(
                modifier =
                  Modifier.weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                      playSound(KronoSoundCue.TAP)
                      showNameDialog = true
                    }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("home_profile_name_button"),
              ) {
                Text(
                  text = if (userName.isBlank()) "KronoFiles Studio" else "Welcome back!",
                  style = MaterialTheme.typography.bodySmall,
                  color = ActiveAccentCyan,
                )
                Text(
                  text = if (userName.isBlank()) "Welcome back!" else userName,
                  style = MaterialTheme.typography.headlineSmall,
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              GlassBubbleButton(
                icon = Icons.Rounded.Tune,
                contentDescription = "Font, Readability & Sound Settings",
                onClick = onOpenSettings,
                tint = LiquidEmerald,
                accentStart = LiquidEmerald,
                accentEnd = IceCyan,
                modifier = Modifier.testTag("home_settings_button"),
              )
              GlassBubbleButton(
                icon = Icons.Rounded.Lock,
                contentDescription = "Open Safe Vault",
                onClick = onOpenVault,
                tint = IceCyan,
                accentStart = IceCyan,
                accentEnd = DeepSapphire,
                modifier = Modifier.testTag("home_vault_button"),
              )
              GlassBubbleButton(
                icon = Icons.Rounded.Notifications,
                contentDescription = "Open Notifications",
                onClick = onOpenNotifications,
                tint = PrismaticViolet,
                accentStart = PrismaticViolet,
                accentEnd = WarmGold,
                badgeCount = unreadNotifications,
                modifier = Modifier.testTag("home_notifications_button"),
              )
            }
          }
        }

        // 2. Hero Storage Dashboard Card
        item {
          StorageHeroCard(
            stats = storageStats,
            permissionState = permissionState,
            driveSyncState = driveSyncState,
            trashCount = trashCount,
            onOpenChronos = onOpenChronos,
            onOpenCleanup = onOpenCleanup,
            onOpenTrash = onOpenTrash,
            onImportMedia = onImportMedia,
            onConnectGoogleDrive = onConnectGoogleDrive,
            onSyncNewFilesToDrive = onSyncNewFilesToDrive,
            onDisconnectGoogleDrive = onDisconnectGoogleDrive,
          )
        }

        // 2b. Real-Device Storage & Alert Permission Prompt Card (only if any key permission is missing)
        if (!permissionState.hasAllFilesAccess || !permissionState.hasMediaAccess || !permissionState.hasNotificationAccess) {
          item {
            PermissionOnboardingGlassCard(
              permissionState = permissionState,
              onRequestAllFilesAccess = onRequestAllFilesAccess,
              onRequestMediaAndAlertsPermissions = onRequestMediaAndAlertsPermissions,
            )
          }
        }

        // 2b-i. Return to Video Audio Banner (when a video was minimized to background audio)
        if (backgroundVideoSource != null) {
          item {
            GlassCard(
              modifier = Modifier.fillMaxWidth().testTag("home_return_video_banner"),
              cornerRadius = 22.dp,
              borderAccentStart = IceCyan,
              borderAccentEnd = WarmGold,
              onClick = { onReturnToVideoFromAudio(backgroundVideoSource) },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                LiquidGlassIconOrb(
                  icon = Icons.Rounded.VideoLibrary,
                  contentDescription = null,
                  accent = IceCyan,
                  secondaryAccent = WarmGold,
                  boxSize = 38.dp,
                  iconSize = 20.dp,
                  cornerRadius = 12.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Video Audio Playing",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                  )
                  Text(
                    text = backgroundVideoSource.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = ActiveAccentCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                GlassChip(
                  label = "Return to Video",
                  selected = true,
                  onClick = { onReturnToVideoFromAudio(backgroundVideoSource) },
                  accentColor = IceCyan,
                  modifier = Modifier.testTag("home_return_video_chip"),
                )
              }
            }
          }
        }

        // 2b-ii. Unique Workspace Tools Strip (Calendar, Safe Drop, Intent Queue, Wi-Fi Share, Folder Sizes, Mood)
        item {
          WorkspaceToolsGlassStrip(
            chronoMoodMode = chronoMoodMode,
            safeDropCount = safeDropCount,
            intentQueueCount = intentQueueCount,
            wifiTransferRunning = wifiTransferRunning,
            onOpenCalendar = onOpenCalendar,
            onOpenSafeDrop = onOpenSafeDrop,
            onOpenIntentQueue = onOpenIntentQueue,
            onOpenWifiTransfer = onOpenWifiTransfer,
            onOpenFolderAnalyzer = onOpenFolderAnalyzer,
            onOpenMoodSettings = onOpenSettings,
          )
        }

        // 2b-iii. Recent Chrono-Context Memory Trail
        if (recentMemories.isNotEmpty()) {
          item {
            ChronoMemoryPreviewCard(
              memories = recentMemories.take(3),
              onViewTrail = onOpenChronoMemory,
              onInspectPath = onInspectMemoryPath,
            )
          }
        }

        // 2c. Pinned Quick Access Strip
        if (pinnedItems.isNotEmpty()) {
          item {
            Column(
              modifier = Modifier.fillMaxWidth().testTag("home_pinned_section"),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = WarmGold,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "Quick Access",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                  )
                }
                Text(
                  text = "${pinnedItems.size} pinned",
                  style = MaterialTheme.typography.labelMedium,
                  color = WarmGold,
                )
              }
              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(pinnedItems, key = { it.absolutePath }) { pin ->
                  val isPlaylistPin = pin.extension == "playlist" || pin.absolutePath.startsWith("playlist://")
                  val pinKind =
                    if (pin.isDirectory) FileKind.FOLDER
                    else KronoStorageRepository.classifyExtension(pin.extension)
                  val pinIcon = if (isPlaylistPin) Icons.Rounded.QueueMusic else FormatUtils.iconForKind(pinKind)
                  val pinAccent = if (isPlaylistPin) WarmGold else FormatUtils.accentForKind(pinKind)
                  val pinSubtitle =
                    when {
                      isPlaylistPin ->
                        if (pin.sizeBytes == 1L) "1 track • Playlist" else "${pin.sizeBytes} tracks • Playlist"
                      pin.isDirectory -> "Folder"
                      else -> FormatUtils.formatBytes(pin.sizeBytes)
                    }
                  GlassCard(
                    modifier = Modifier.width(184.dp).testTag("pinned_card_${pin.name}"),
                    cornerRadius = 22.dp,
                    borderAccentStart = pinAccent.copy(alpha = 0.65f),
                    borderAccentEnd = WarmGold.copy(alpha = 0.45f),
                    onClick = { onOpenPinnedItem(pin) },
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      LiquidGlassIconOrb(
                        icon = pinIcon,
                        contentDescription = pin.name,
                        accent = pinAccent,
                        secondaryAccent = if (isPlaylistPin) MoltenAmber else ElectricBlue,
                        boxSize = 38.dp,
                        iconSize = 19.dp,
                        cornerRadius = 12.dp,
                      )
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = pin.name,
                          style = MaterialTheme.typography.labelLarge,
                          color = TextPrimary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = pinSubtitle,
                          style = MaterialTheme.typography.labelSmall,
                          color = TextSecondary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      GlassBubbleButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Unpin ${pin.name}",
                        onClick = { onUnpinItem(pin.absolutePath) },
                        size = 48.dp,
                        iconSize = 15.dp,
                        tint = TextSecondary,
                        accentStart = GlassLowerDepth,
                        accentEnd = WarmGold.copy(alpha = 0.35f),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // 3. Category Grid Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Storage Categories",
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary,
            )
            Text(
              text = "${FormatUtils.formatBytes(storageStats.kronoManagedBytes)} indexed",
              style = MaterialTheme.typography.labelMedium,
              color = ActiveAccentCyan,
            )
          }
        }

        // Responsive Category Grid Rows
        items(rows.size) { rowIdx ->
          val rowItems = rows[rowIdx]
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            rowItems.forEach { spec ->
              val summary = storageStats.categorySummaries[spec.category]
              CategoryGlassTile(
                spec = spec,
                count = summary?.itemCount ?: 0,
                sizeBytes = summary?.totalBytes ?: 0L,
                onClick = { onOpenCategory(spec.category) },
                modifier = Modifier.weight(1f),
              )
            }
            repeat(gridColumns - rowItems.size) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }

    // 4. 3D Claymorphism Focal '+' FAB above floating navigation dock
    GlassBubbleButton(
      icon = Icons.Rounded.Add,
      contentDescription = "Create or Import File",
      onClick = { showFabSheet = true },
      size = 64.dp,
      iconSize = 32.dp,
      tint = Color.White,
      accentStart = WarmGold,
      accentEnd = IceCyan,
      isActive = true,
      soundCue = KronoSoundCue.PRIMARY,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .navigationBarsPadding()
          .padding(end = 20.dp, bottom = if (hasBottomBar) 106.dp else 20.dp)
          .testTag("home_fab_add"),
    )
  }

  if (showFabSheet) {
    ModalBottomSheet(
      onDismissRequest = { showFabSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = Color.Transparent,
      dragHandle = null,
      contentColor = TextPrimary,
    ) {
      GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        cornerRadius = 30.dp,
        borderAccentStart = IceCyan,
        borderAccentEnd = MoltenAmber,
        fillAlphaTop = 0.24f,
        fillAlphaBottom = 0.14f,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.align(Alignment.CenterHorizontally)
                .width(44.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(GlassShadowDeep.copy(alpha = 0.48f)),
          )
          Text(
            text = "Quick Offline Create & Import",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
          )
          FabActionRow(
            icon = Icons.Rounded.CreateNewFolder,
            title = "New Folder",
            subtitle =
              when {
                permissionState.hasAllFilesAccess -> "Create a folder inside Device Storage"
                permissionState.hasMediaFallbackAccess -> "Create a folder inside KronoStorage (App Docs/Files)"
                else -> "Create a folder inside App Sandbox"
              },
            accent = IceCyan,
            onClick = {
              showFabSheet = false
              showNewFolderDialog = true
            },
            tag = "fab_new_folder",
          )
          FabActionRow(
            icon = Icons.Rounded.PictureAsPdf,
            title = "Create PDF",
            subtitle = "Author text offline and compile to PDF",
            accent = NeonRed,
            onClick = {
              showFabSheet = false
              onCreateNewDocument("pdf")
            },
            tag = "fab_create_pdf",
          )
          FabActionRow(
            icon = Icons.Rounded.Code,
            title = "Create Doc / Sheet / Code File",
            subtitle = "Choose format below (.txt, .md, .docx, .xlsx, .csv, .json, .html, .kt, .py)",
            accent = NeonViolet,
            onClick = {
              showFabSheet = false
              onCreateNewDocument("txt")
            },
            tag = "fab_create_doc",
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val formats = listOf("txt", "md", "docx", "xlsx", "csv", "html", "css", "js", "json", "xml", "kt", "py")
            items(formats.size) { idx ->
              val ext = formats[idx]
              GlassChip(
                label = ".$ext",
                selected = false,
                onClick = {
                  showFabSheet = false
                  onCreateNewDocument(ext)
                },
                accentColor = NeonCyan,
                modifier = Modifier.testTag("fab_format_$ext"),
              )
            }
          }
          FabActionRow(
            icon = Icons.Rounded.UploadFile,
            title = "Import from Device",
            subtitle = "Pick Photos/Videos (Photo Picker) or Docs offline",
            accent = WarmAmber,
            onClick = {
              showFabSheet = false
              onImportDocument()
            },
            tag = "fab_import_device",
          )
          Spacer(modifier = Modifier.height(10.dp))
        }
      }
    }
  }

  if (showNewFolderDialog) {
    GlassTextInputDialog(
      title = "Create New Folder",
      label = "Folder Name",
      initialValue = "New Folder",
      confirmLabel = "Create",
      onConfirm = { name ->
        showNewFolderDialog = false
        onCreateFolder(name)
      },
      onDismiss = { showNewFolderDialog = false },
    )
  }

  if (showNameDialog) {
    GlassTextInputDialog(
      title = "Profile Greeting",
      label = "Display Name",
      initialValue = userName,
      confirmLabel = "Save",
      onConfirm = { name ->
        showNameDialog = false
        onUpdateUserName(name)
      },
      onDismiss = { showNameDialog = false },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionOnboardingGlassCard(
  permissionState: StoragePermissionUiState,
  onRequestAllFilesAccess: () -> Unit,
  onRequestMediaAndAlertsPermissions: () -> Unit,
) {
  GlassCard(
    modifier = Modifier.fillMaxWidth().testTag("home_permission_card"),
    cornerRadius = 22.dp,
    borderAccentStart = WarmAmber.copy(alpha = 0.68f),
    borderAccentEnd = NeonCyan.copy(alpha = 0.58f),
    fillAlphaTop = 0.16f,
    fillAlphaBottom = 0.08f,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LiquidGlassIconOrb(
          icon = Icons.Rounded.AdminPanelSettings,
          contentDescription = "Storage Permissions",
          accent = WarmGold,
          secondaryAccent = MoltenAmber,
          boxSize = 42.dp,
          iconSize = 22.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              when {
                permissionState.hasAllFilesAccess && permissionState.hasMediaAccess -> "Enable Heads-Up Notifications"
                permissionState.hasAllFilesAccess -> "Enable Media & Heads-Up Alerts"
                else -> "Unlock Real Device Storage"
              },
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
          )
          Text(
            text =
              when {
                permissionState.hasAllFilesAccess && permissionState.hasMediaAccess ->
                  "Allow notification permission for low-storage, duplicate, and 30-min playback alerts."
                permissionState.hasAllFilesAccess ->
                  "Allow notifications & media library metadata for real heads-up alerts."
                permissionState.hasMediaFallbackAccess ->
                  "Media library active — grant All Files Access for folders, docs & cleanup on /storage/emulated/0/."
                else ->
                  "Grant All Files Access to manage /storage/emulated/0/ (currently showing App Sandbox)."
              },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!permissionState.hasAllFilesAccess) {
          GlassChip(
            label = "Grant All Files Access",
            selected = true,
            leadingIcon = Icons.Rounded.AdminPanelSettings,
            onClick = onRequestAllFilesAccess,
            accentColor = NeonCyan,
            modifier = Modifier.testTag("grant_all_files_chip"),
          )
        }
        if (!permissionState.hasMediaAccess || !permissionState.hasNotificationAccess) {
          GlassChip(
            label =
              if (permissionState.hasMediaAccess && !permissionState.hasNotificationAccess) "Allow Notifications"
              else "Allow Media & Alerts",
            selected = permissionState.hasAllFilesAccess,
            leadingIcon = if (!permissionState.hasNotificationAccess) Icons.Rounded.NotificationsActive else Icons.Rounded.PermMedia,
            onClick = onRequestMediaAndAlertsPermissions,
            accentColor = WarmAmber,
            modifier = Modifier.testTag("grant_media_alerts_chip"),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageHeroCard(
  stats: StorageStats,
  permissionState: StoragePermissionUiState,
  driveSyncState: DriveSyncUiState,
  trashCount: Int,
  onOpenChronos: () -> Unit,
  onOpenCleanup: () -> Unit,
  onOpenTrash: () -> Unit,
  onImportMedia: () -> Unit,
  onConnectGoogleDrive: () -> Unit,
  onSyncNewFilesToDrive: () -> Unit,
  onDisconnectGoogleDrive: () -> Unit,
) {
  val animatedSweep by animateFloatAsState(
    targetValue = (stats.usedFraction * 360f).coerceIn(18f, 350f),
    animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
    label = "ring_sweep",
  )
  val usedPercent = (stats.usedFraction * 100).toInt()

  val videosBytes = stats.categorySummaries[FileCategory.VIDEOS]?.totalBytes ?: 0L
  val imagesBytes = stats.categorySummaries[FileCategory.PHOTOS]?.totalBytes ?: 0L
  val audioBytes = stats.categorySummaries[FileCategory.AUDIO]?.totalBytes ?: 0L
  val documentsBytes =
    (stats.categorySummaries[FileCategory.DOCUMENTS]?.totalBytes ?: 0L) +
      (stats.categorySummaries[FileCategory.DOWNLOADS]?.totalBytes ?: 0L)
  val archivesBytes = stats.categorySummaries[FileCategory.ARCHIVES]?.totalBytes ?: 0L
  val apksBytes = stats.categorySummaries[FileCategory.APKS]?.totalBytes ?: 0L
  val indexedTotal =
    (videosBytes + imagesBytes + audioBytes + documentsBytes + archivesBytes + apksBytes).coerceAtLeast(1L)

  GlassCard(
    modifier = Modifier.fillMaxWidth(),
    cornerRadius = 28.dp,
    borderAccentStart = NeonCyan.copy(alpha = 0.52f),
    borderAccentEnd = WarmAmber.copy(alpha = 0.40f),
    fillAlphaTop = 0.16f,
    fillAlphaBottom = 0.06f,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Circular Ring Chart inside Recessed Clay Groove
        Box(
          modifier = Modifier.size(114.dp),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val strokeWidth = 13.dp.toPx()
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

            drawArc(
              color = ClayRecessedWell,
              startAngle = 0f,
              sweepAngle = 360f,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            drawArc(
              brush =
                Brush.sweepGradient(
                  listOf(IceCyan, DeepSapphire, PrismaticViolet, WarmGold, MoltenAmber, IceCyan)
                ),
              startAngle = -90f,
              sweepAngle = animatedSweep,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "$usedPercent%",
              style = MaterialTheme.typography.headlineSmall,
              color = TextPrimary,
            )
            Text(
              text = "USED",
              style = MaterialTheme.typography.labelSmall,
              color = ActiveAccentCyan,
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                when {
                  permissionState.hasAllFilesAccess -> "Device Storage"
                  permissionState.hasMediaFallbackAccess -> "Device Media"
                  else -> "App Sandbox"
                },
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
          StorageMetricLine("Total", FormatUtils.formatGbShort(stats.totalBytes), TextSecondary)
          StorageMetricLine("Used", FormatUtils.formatGbShort(stats.usedBytes), NeonViolet)
          StorageMetricLine("Free", FormatUtils.formatGbShort(stats.freeBytes), ActiveAccentCyan)
        }
      }

      // 6-Category Visual Storage Breakdown Bar (Recessed Clay Well)
      if (stats.kronoManagedBytes > 0L) {
        val breakdownCategories =
          listOf(
            Triple("Videos", videosBytes, PrismaticViolet),
            Triple("Images", imagesBytes, IceCyan),
            Triple("Audio", audioBytes, WarmGold),
            Triple("Documents", documentsBytes, DeepSapphire),
            Triple("Archives", archivesBytes, IndigoGlass),
            Triple("APKs", apksBytes, LiquidEmerald),
          )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .height(11.dp)
                .clip(RoundedCornerShape(50))
                .background(ClayRecessedWell)
                .border(0.85.dp, GlassShadowDeep.copy(alpha = 0.28f), RoundedCornerShape(50))
                .testTag("home_storage_breakdown_bar"),
          ) {
            breakdownCategories.forEach { (_, bytes, segColor) ->
              val frac = (bytes.toFloat() / indexedTotal.toFloat()).coerceIn(0f, 1f)
              if (frac > 0.01f) {
                Box(
                  modifier =
                    Modifier.weight(frac)
                      .height(11.dp)
                      .background(segColor),
                )
              }
            }
          }
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            breakdownCategories.forEach { (label, _, segColor) ->
              BreakdownDotLabel(label, segColor)
            }
          }
        }
      }

      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          GlassChip(
            label = "Chronos Timeline",
            selected = true,
            leadingIcon = Icons.Rounded.Timeline,
            onClick = onOpenChronos,
            accentColor = NeonCyan,
            modifier = Modifier.testTag("hero_chronos_pill"),
          )
        }
        item {
          GlassChip(
            label = "Smart Cleanup",
            selected = false,
            leadingIcon = Icons.Rounded.CleaningServices,
            onClick = onOpenCleanup,
            accentColor = WarmAmber,
            modifier = Modifier.testTag("hero_cleanup_pill"),
          )
        }
        item {
          GlassChip(
            label = if (trashCount > 0) "Trash ($trashCount)" else "Trash Bin",
            selected = false,
            leadingIcon = Icons.Rounded.Delete,
            onClick = onOpenTrash,
            accentColor = MoltenAmber,
            modifier = Modifier.testTag("home_trash_button"),
          )
        }
        item {
          GlassChip(
            label = "Import Media",
            selected = false,
            leadingIcon = Icons.Rounded.PhotoLibrary,
            onClick = onImportMedia,
            accentColor = NeonViolet,
            modifier = Modifier.testTag("hero_import_media_pill"),
          )
        }
      }

      GoogleDriveSyncStrip(
        state = driveSyncState,
        onConnect = onConnectGoogleDrive,
        onSyncNow = onSyncNewFilesToDrive,
        onDisconnect = onDisconnectGoogleDrive,
      )
    }
  }
}

@Composable
private fun BreakdownDotLabel(label: String, dotColor: Color) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      modifier =
        Modifier.size(7.dp)
          .clip(CircleShape)
          .background(dotColor),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = TextSecondary,
    )
  }
}

@Composable
private fun GoogleDriveSyncStrip(
  state: DriveSyncUiState,
  onConnect: () -> Unit,
  onSyncNow: () -> Unit,
  onDisconnect: () -> Unit,
) {
  val accent = if (state.isConnected) NeonGreen else NeonCyan
  GlassCard(
    modifier = Modifier.fillMaxWidth(),
    cornerRadius = 22.dp,
    borderAccentStart = accent.copy(alpha = 0.58f),
    borderAccentEnd = WarmAmber.copy(alpha = 0.42f),
    fillAlphaTop = 0.20f,
    fillAlphaBottom = 0.10f,
    elevationShadowAlpha = 0.30f,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .drawBehind {
                drawCircle(
                  color = GlassShadowDeep.copy(alpha = 0.28f),
                  radius = size.minDimension * 0.54f,
                  center = Offset(size.width / 2f + 1.dp.toPx(), size.height / 2f + 2.5.dp.toPx()),
                )
              }
              .clip(CircleShape)
              .background(
                Brush.linearGradient(
                  listOf(Color.White, GlassSurfaceBase, accent.copy(alpha = 0.16f)),
                )
              )
              .border(
                1.2.dp,
                Brush.linearGradient(listOf(Color.White, accent.copy(alpha = 0.50f))),
                CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (state.isSyncing) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = IceCyan,
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = if (state.isConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
              contentDescription = "Google Drive Sync",
              tint = accent,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text =
              if (state.isConnected) state.accountEmail ?: "Google Drive Connected"
              else "Google Drive Backup",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              when {
                state.isSyncing -> state.progressText ?: "Uploading new & modified files..."
                state.isConnected && state.lastSyncMs > 0L ->
                  "${state.syncedCount} synced • ${FormatUtils.formatRelativeTime(state.lastSyncMs)}"
                state.isConnected ->
                  "${state.syncedCount} synced • Ready for incremental sync"
                else -> "On-demand incremental sync for new files"
              },
            style = MaterialTheme.typography.labelSmall,
            color = if (state.isSyncing) ActiveAccentCyan else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (!state.isConnected) {
          GlassChip(
            label = "Connect",
            selected = true,
            leadingIcon = Icons.Rounded.CloudUpload,
            onClick = onConnect,
            accentColor = IceCyan,
            modifier = Modifier.testTag("hero_drive_connect_button"),
          )
        }
      }

      if (state.isConnected) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          GlassChip(
            label = if (state.isSyncing) "Syncing..." else "Sync New Files",
            selected = true,
            leadingIcon = Icons.Rounded.CloudSync,
            onClick = { if (!state.isSyncing) onSyncNow() },
            accentColor = IceCyan,
            modifier = Modifier.testTag("hero_drive_sync_button"),
          )
          if (!state.isSyncing) {
            GlassBubbleButton(
              icon = Icons.Rounded.CloudOff,
              contentDescription = "Disconnect Google Drive",
              onClick = onDisconnect,
              size = 48.dp,
              iconSize = 20.dp,
              tint = WarmGold,
              accentStart = MoltenAmber,
              accentEnd = WarmGold,
              modifier = Modifier.testTag("hero_drive_disconnect_button"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StorageMetricLine(label: String, value: String, valueColor: Color) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge,
      color = valueColor,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
private fun CategoryGlassTile(
  spec: CategoryTileSpec,
  count: Int,
  sizeBytes: Long,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GlassCard(
    modifier = modifier.testTag("category_${spec.category.name.lowercase()}"),
    cornerRadius = 24.dp,
    borderAccentStart = NeonCyan.copy(alpha = 0.45f),
    borderAccentEnd = WarmAmber.copy(alpha = 0.38f),
    onClick = onClick,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LiquidGlassIconOrb(
          icon = spec.icon,
          contentDescription = spec.category.label,
          accent = spec.accent,
          secondaryAccent = if (spec.accent == WarmAmber) WarmGold else ElectricBlue,
          boxSize = 44.dp,
          iconSize = 22.dp,
          cornerRadius = 15.dp,
        )
        Text(
          text = "$count",
          style = MaterialTheme.typography.labelMedium,
          color =
            when (spec.accent) {
              WarmAmber -> WarmGold
              NeonCyan -> ActiveAccentCyan
              else -> spec.accent
            },
          fontWeight = FontWeight.SemiBold,
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = spec.category.label,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (sizeBytes > 0) FormatUtils.formatBytes(sizeBytes) else spec.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun FabActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  onClick: () -> Unit,
  tag: String,
) {
  GlassCard(
    modifier = Modifier.fillMaxWidth().testTag(tag),
    cornerRadius = 22.dp,
    borderAccentStart = accent.copy(alpha = 0.55f),
    borderAccentEnd = GlassShadowDeep.copy(alpha = 0.25f),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      LiquidGlassIconOrb(
        icon = icon,
        contentDescription = title,
        accent = accent,
        secondaryAccent = if (accent == WarmAmber) WarmGold else ElectricBlue,
        boxSize = 44.dp,
        iconSize = 22.dp,
        cornerRadius = 14.dp,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
      }
    }
  }
}

@Composable
private fun WorkspaceToolsGlassStrip(
  chronoMoodMode: ChronoMoodMode,
  safeDropCount: Int,
  intentQueueCount: Int,
  wifiTransferRunning: Boolean,
  onOpenCalendar: () -> Unit,
  onOpenSafeDrop: () -> Unit,
  onOpenIntentQueue: () -> Unit,
  onOpenWifiTransfer: () -> Unit,
  onOpenFolderAnalyzer: () -> Unit,
  onOpenMoodSettings: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().testTag("home_workspace_tools"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Workspace Tools",
        style = MaterialTheme.typography.titleLarge,
        color = TextPrimary,
      )
      LiquidGlassBadgePill(
        text = "Mood: ${chronoMoodMode.label}",
        accent = IceCyan,
      )
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      item {
        WorkspaceToolTile(
          icon = Icons.Rounded.Wifi,
          title = "Wi-Fi Share",
          subtitle = if (wifiTransferRunning) "Portal Live" else "Offline LAN",
          accent = if (wifiTransferRunning) LiquidEmerald else IceCyan,
          badgeText = if (wifiTransferRunning) "LIVE" else null,
          onClick = onOpenWifiTransfer,
          tag = "tool_wifi_share",
        )
      }
      item {
        WorkspaceToolTile(
          icon = Icons.Rounded.PieChart,
          title = "Folder Sizes",
          subtitle = "Disk Analyzer",
          accent = WarmGold,
          badgeText = null,
          onClick = onOpenFolderAnalyzer,
          tag = "tool_folder_sizes",
        )
      }
      item {
        WorkspaceToolTile(
          icon = Icons.Rounded.CalendarMonth,
          title = "Calendar",
          subtitle = "Files by Date",
          accent = LiquidEmerald,
          badgeText = null,
          onClick = onOpenCalendar,
          tag = "tool_calendar",
        )
      }
      item {
        WorkspaceToolTile(
          icon = Icons.Rounded.MoveToInbox,
          title = "Safe Drop",
          subtitle = if (safeDropCount == 1) "1 staged" else "$safeDropCount staged",
          accent = IceCyan,
          badgeText = if (safeDropCount > 0) "$safeDropCount" else null,
          onClick = onOpenSafeDrop,
          tag = "tool_safe_drop",
        )
      }
      item {
        WorkspaceToolTile(
          icon = Icons.Rounded.Bolt,
          title = "Intent Queue",
          subtitle = if (intentQueueCount == 1) "1 queued" else "$intentQueueCount queued",
          accent = MoltenAmber,
          badgeText = if (intentQueueCount > 0) "$intentQueueCount" else null,
          onClick = onOpenIntentQueue,
          tag = "tool_intent_queue",
        )
      }
      item {
        WorkspaceToolTile(
          icon = Icons.Rounded.WbSunny,
          title = "Mood Tint",
          subtitle = chronoMoodMode.label,
          accent = PrismaticViolet,
          badgeText = null,
          onClick = onOpenMoodSettings,
          tag = "tool_mood_mode",
        )
      }
    }
  }
}

@Composable
private fun WorkspaceToolTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  badgeText: String?,
  onClick: () -> Unit,
  tag: String,
) {
  GlassCard(
    modifier = Modifier.width(152.dp).testTag(tag),
    cornerRadius = 22.dp,
    borderAccentStart = accent.copy(alpha = 0.62f),
    borderAccentEnd = IceCyan.copy(alpha = 0.36f),
    onClick = onClick,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LiquidGlassIconOrb(
          icon = icon,
          contentDescription = title,
          accent = accent,
          secondaryAccent = DeepSapphire,
          boxSize = 38.dp,
          iconSize = 19.dp,
          cornerRadius = 13.dp,
        )
        if (badgeText != null) {
          LiquidGlassBadgePill(text = badgeText, accent = accent)
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun ChronoMemoryPreviewCard(
  memories: List<ChronoMemoryEntity>,
  onViewTrail: () -> Unit,
  onInspectPath: (String) -> Unit,
) {
  GlassCard(
    modifier = Modifier.fillMaxWidth().testTag("home_chrono_memory_card"),
    cornerRadius = 24.dp,
    borderAccentStart = PrismaticViolet.copy(alpha = 0.56f),
    borderAccentEnd = IceCyan.copy(alpha = 0.44f),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Schedule,
            contentDescription = "Chrono-Context Memory",
            accent = PrismaticViolet,
            secondaryAccent = IceCyan,
            boxSize = 34.dp,
            iconSize = 18.dp,
            cornerRadius = 11.dp,
          )
          Text(
            text = "Chrono-Context Memory",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
        }
        GlassChip(
          label = "View Trail",
          selected = false,
          onClick = onViewTrail,
          accentColor = PrismaticViolet,
          modifier = Modifier.testTag("home_view_memory_trail_chip"),
        )
      }
      memories.forEach { mem ->
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(14.dp))
              .clickable { onInspectPath(mem.filePath) }
              .padding(horizontal = 8.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = mem.fileName,
              style = MaterialTheme.typography.labelLarge,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${mem.actionLabel} • ${mem.folderContext}",
              style = MaterialTheme.typography.labelSmall,
              color = WarmGold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = FormatUtils.formatRelativeTime(mem.recordedAtMs),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
        }
      }
    }
  }
}
