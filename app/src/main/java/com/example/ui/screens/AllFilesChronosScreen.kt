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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FileTagNoteEntity
import com.example.model.ChronosBucket
import com.example.model.DateFileSection
import com.example.model.FileKind
import com.example.model.FilesViewMode
import com.example.model.KronoFileItem
import com.example.model.SortBy
import com.example.ui.components.ClayDropdownMenu
import com.example.ui.components.FileThumbnailOrIcon
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassConfirmDialog
import com.example.ui.components.GlassSegmentedToggle
import com.example.ui.components.GlassTextInputDialog
import com.example.ui.components.LiquidGlassBadgePill
import com.example.ui.components.colorForTagLabel
import com.example.ui.icons.automirrored.rounded.Sort
import com.example.ui.icons.rounded.Bolt
import com.example.ui.icons.rounded.CheckBox
import com.example.ui.icons.rounded.CheckBoxOutlineBlank
import com.example.ui.icons.rounded.Checklist
import com.example.ui.icons.rounded.ContentCut
import com.example.ui.icons.rounded.DeleteSweep
import com.example.ui.icons.rounded.FolderZip
import com.example.ui.icons.rounded.GridView
import com.example.ui.icons.rounded.Image
import com.example.ui.icons.rounded.Label
import com.example.ui.icons.rounded.MoveToInbox
import com.example.ui.icons.rounded.PictureAsPdf
import com.example.ui.icons.rounded.PushPin
import com.example.ui.icons.rounded.ViewAgenda
import com.example.ui.icons.rounded.Wifi
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FrostedPearl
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
import com.example.viewmodel.ExplorerUiState
import java.io.File

private fun buildFallbackDateSections(files: List<KronoFileItem>): List<DateFileSection> {
  if (files.isEmpty()) return emptyList()
  val nowMs = System.currentTimeMillis()
  return files
    .sortedByDescending { it.lastModifiedMs }
    .groupBy { FormatUtils.startOfDayMs(it.lastModifiedMs) }
    .entries
    .sortedByDescending { it.key }
    .map { (dayStart, dayFiles) ->
      DateFileSection(
        label = FormatUtils.formatDateSectionLabel(dayStart, nowMs),
        dayStartMs = dayStart,
        files = dayFiles,
      )
    }
}

@Composable
fun AllFilesChronosScreen(
  state: ExplorerUiState,
  chronosGrouped: List<Pair<ChronosBucket, List<KronoFileItem>>>,
  isUsingDeviceStorage: Boolean,
  hasMediaFallbackAccess: Boolean = false,
  onNavigateBack: (() -> Unit)?,
  onNavigateFolder: (String) -> Unit,
  onChangeViewMode: (FilesViewMode) -> Unit,
  onSortSelect: (SortBy) -> Unit,
  onToggleSelectMode: () -> Unit,
  onToggleItemSelect: (String) -> Unit,
  onSelectAll: () -> Unit = {},
  onDeselectAll: () -> Unit = {},
  onOpenFile: (KronoFileItem) -> Unit,
  onRenameFile: (KronoFileItem, String) -> Unit,
  onMoveFile: (KronoFileItem, String) -> Unit,
  onCopyFile: (KronoFileItem, String) -> Unit,
  onCompressItems: (List<KronoFileItem>, String) -> Unit,
  onExtractArchive: (KronoFileItem) -> Unit,
  onLockToVault: (KronoFileItem) -> Unit,
  onLockMultipleToVault: (List<KronoFileItem>) -> Unit,
  onShareFile: (KronoFileItem) -> Unit,
  onDeletePaths: (List<String>) -> Unit,
  isGridView: Boolean = state.isGridView,
  onToggleGridView: () -> Unit = {},
  dateSections: List<DateFileSection> = emptyList(),
  pinnedPaths: Set<String> = emptySet(),
  onTogglePin: (KronoFileItem) -> Unit = {},
  onMoveToTrash: (List<KronoFileItem>) -> Unit = {},
  onOpenTrash: (() -> Unit)? = null,
  trashCount: Int = 0,
  hasBottomBar: Boolean = true,
  onGlanceItem: (KronoFileItem) -> Unit = {},
  onStageToSafeDrop: (List<KronoFileItem>) -> Unit = {},
  onQueueIntent: (List<KronoFileItem>) -> Unit = {},
  fileTagNotes: Map<String, FileTagNoteEntity> = emptyMap(),
  onEditTagNote: (List<KronoFileItem>) -> Unit = {},
  onShareViaWifi: (List<KronoFileItem>) -> Unit = {},
  onImagesToPdf: (List<KronoFileItem>) -> Unit = {},
  onMergePdfs: (List<KronoFileItem>) -> Unit = {},
  onSplitPdf: (KronoFileItem) -> Unit = {},
  onCompressImages: (List<KronoFileItem>) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(enabled = state.selectMode || state.currentFolderRel.isNotBlank()) {
    when {
      state.selectMode -> onToggleSelectMode()
      state.currentFolderRel.isNotBlank() -> {
        val parent = state.currentFolderRel.substringBeforeLast('/', "")
        onNavigateFolder(if (parent == state.currentFolderRel) "" else parent)
      }
    }
  }

  var showSortMenu by remember { mutableStateOf(false) }
  var showArchiveActionDialog by remember { mutableStateOf(false) }
  var showBatchMoreMenu by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var moveTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var copyTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var deleteTargets by remember { mutableStateOf<List<KronoFileItem>?>(null) }

  val title = state.activeCategoryFilter?.label ?: "All Files"
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val extraBatchClearance = if (state.selectMode && state.selectedPaths.isNotEmpty()) 84.dp else 0.dp
  val baseBottom = if (hasBottomBar) 136.dp else 28.dp
  val listBottomPadding = navBottom + baseBottom + extraBatchClearance

  val resolvedDateSections =
    remember(dateSections, state.viewMode, state.items, state.allFilesForChronos) {
      if (dateSections.isNotEmpty()) {
        dateSections
      } else {
        val source =
          if (state.viewMode == FilesViewMode.CHRONOS) state.allFilesForChronos
          else state.items
        buildFallbackDateSections(source)
      }
    }

  val useDateGroupingInList =
    state.viewMode == FilesViewMode.CHRONOS ||
      (state.activeCategoryFilter != null && state.sortBy == SortBy.DATE && !state.ascending)

  val chronosListState = rememberLazyListState()
  val chronosGridState = rememberLazyGridState()
  val folderListState = rememberLazyListState()
  val folderGridState = rememberLazyGridState()
  var prevGridMode by remember { mutableStateOf(isGridView) }

  LaunchedEffect(isGridView, state.viewMode) {
    if (prevGridMode != isGridView) {
      if (state.viewMode == FilesViewMode.CHRONOS) {
        if (isGridView) {
          val idx = chronosListState.firstVisibleItemIndex
          if (idx > 0) runCatching { chronosGridState.scrollToItem(idx) }
        } else {
          val idx = chronosGridState.firstVisibleItemIndex
          if (idx > 0) runCatching { chronosListState.scrollToItem(idx) }
        }
      } else {
        if (isGridView) {
          val idx = folderListState.firstVisibleItemIndex
          if (idx > 0) runCatching { folderGridState.scrollToItem(idx) }
        } else {
          val idx = folderGridState.firstVisibleItemIndex
          if (idx > 0) runCatching { folderListState.scrollToItem(idx) }
        }
      }
      prevGridMode = isGridView
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .widthIn(max = 980.dp)
          .align(Alignment.TopCenter),
    ) {
      // 1. Top Header & Actions
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (onNavigateBack != null || state.currentFolderRel.isNotBlank()) {
          GlassBubbleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = {
              if (state.currentFolderRel.isNotBlank()) {
                val parent = state.currentFolderRel.substringBeforeLast('/', "")
                onNavigateFolder(if (parent == state.currentFolderRel) "" else parent)
              } else {
                onNavigateBack?.invoke()
              }
            },
            accentStart = IceCyan,
            accentEnd = DeepSapphire,
            soundCue = KronoSoundCue.BACK,
            modifier = Modifier.testTag("files_back_button"),
          )
        }
        Text(
          text = title,
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Box {
          GlassBubbleButton(
            icon = Icons.AutoMirrored.Rounded.Sort,
            contentDescription = "Sort files",
            onClick = { showSortMenu = true },
            tint = IceCyan,
            accentStart = IceCyan,
            accentEnd = DeepSapphire,
            modifier = Modifier.testTag("files_sort_button"),
          )
          ClayDropdownMenu(
            expanded = showSortMenu,
            onDismissRequest = { showSortMenu = false },
            borderAccent = IceCyan,
          ) {
            SortBy.entries.forEach { sort ->
              DropdownMenuItem(
                text = {
                  Text(
                    text = "${sort.label} ${if (state.sortBy == sort) (if (state.ascending) "↑" else "↓") else ""}",
                    color = if (state.sortBy == sort) IceCyan else TextPrimary,
                  )
                },
                onClick = {
                  showSortMenu = false
                  onSortSelect(sort)
                },
              )
            }
          }
        }

        GlassBubbleButton(
          icon = Icons.Rounded.Checklist,
          contentDescription = "Select mode",
          onClick = onToggleSelectMode,
          isActive = state.selectMode,
          tint = if (state.selectMode) Color.White else TextPrimary,
          accentStart = PrismaticViolet,
          accentEnd = ElectricBlue,
          modifier = Modifier.testTag("files_select_mode_button"),
        )

        GlassBubbleButton(
          icon = Icons.Rounded.FolderZip,
          contentDescription = "Compress to ZIP",
          onClick = { showArchiveActionDialog = true },
          tint = WarmGold,
          accentStart = MoltenAmber,
          accentEnd = WarmGold,
          modifier = Modifier.testTag("files_zip_action_button"),
        )
      }

      // 1b. View Switcher + Grid/Bar Toggle + Optional Trash Shortcut
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        GlassSegmentedToggle(
          options = listOf("Folder / List", "Chronos Timeline"),
          selectedIndex = if (state.viewMode == FilesViewMode.FOLDER) 0 else 1,
          onSelect = { idx ->
            onChangeViewMode(if (idx == 0) FilesViewMode.FOLDER else FilesViewMode.CHRONOS)
          },
          modifier = Modifier.weight(1f).testTag("files_view_toggle"),
        )
        GlassBubbleButton(
          icon = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
          contentDescription = if (isGridView) "Switch to Bar List View" else "Switch to Grid View",
          onClick = onToggleGridView,
          isActive = isGridView,
          tint = if (isGridView) Color.White else TextPrimary,
          accentStart = IceCyan,
          accentEnd = LiquidEmerald,
          soundCue = KronoSoundCue.TOGGLE,
          modifier = Modifier.testTag("files_layout_toggle"),
        )
        if (onOpenTrash != null && trashCount > 0) {
          GlassBubbleButton(
            icon = Icons.Rounded.Delete,
            contentDescription = "Open Trash Bin",
            onClick = onOpenTrash,
            badgeCount = trashCount,
            tint = MoltenAmber,
            accentStart = MoltenAmber,
            accentEnd = NeonRed,
            modifier = Modifier.testTag("files_trash_button"),
          )
        }
      }

      if (state.selectMode) {
        Spacer(modifier = Modifier.height(10.dp))
        GlassCard(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("files_select_toolbar"),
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
              text = "${state.selectedPaths.size} selected",
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            GlassChip(
              label = "Select All",
              selected = true,
              onClick = onSelectAll,
              accentColor = IceCyan,
              modifier = Modifier.testTag("files_select_all_button"),
            )
            if (state.selectedPaths.isNotEmpty()) {
              GlassChip(
                label = "Deselect All",
                selected = false,
                onClick = onDeselectAll,
                accentColor = PrismaticViolet,
                modifier = Modifier.testTag("files_deselect_all_button"),
              )
            }
            GlassChip(
              label = "Done",
              selected = false,
              onClick = onToggleSelectMode,
              accentColor = WarmGold,
              soundCue = KronoSoundCue.BACK,
              modifier = Modifier.testTag("files_select_done_button"),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 2. Breadcrumb / Path Bar (Folder Mode)
      if (state.viewMode == FilesViewMode.FOLDER && state.activeCategoryFilter == null) {
        val segments =
          remember(state.currentFolderRel) {
            if (state.currentFolderRel.isBlank()) emptyList()
            else state.currentFolderRel.split('/').filter { it.isNotBlank() }
          }
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          item {
            GlassChip(
              label =
                when {
                  hasMediaFallbackAccess -> "Device Media"
                  isUsingDeviceStorage -> "Device Storage"
                  else -> "App Sandbox"
                },
              selected = segments.isEmpty(),
              onClick = { onNavigateFolder("") },
              accentColor = NeonCyan,
            )
          }
          items(segments.size) { idx ->
            val pathSoFar = segments.take(idx + 1).joinToString("/")
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              GlassChip(
                label = segments[idx],
                selected = idx == segments.lastIndex,
                onClick = { onNavigateFolder(pathSoFar) },
                accentColor = NeonViolet,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

      // 3. Main Content: Chronos OR Folder / Category (Bar List OR Grid View)
      if (state.viewMode == FilesViewMode.CHRONOS) {
        if (resolvedDateSections.isEmpty() && chronosGrouped.isEmpty()) {
          EmptyExplorerCard(
            title = "No Files in Chronos Timeline",
            subtitle = "Files appear under Today, Yesterday, and exact date sections once indexed or imported.",
          )
        } else if (isGridView) {
          LazyVerticalGrid(
            state = chronosGridState,
            columns = GridCells.Adaptive(minSize = 114.dp),
            modifier = Modifier.fillMaxSize().testTag("files_chronos_grid"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            resolvedDateSections.forEach { section ->
              item(key = "grid_date_${section.dayStartMs}", span = { GridItemSpan(maxLineSpan) }) {
                DateSectionHeaderBanner(label = section.label, count = section.files.size)
              }
              items(section.files, key = { "chronos_grid_${it.id}" }) { item ->
                FileGlassGridTile(
                  item = item,
                  selectMode = state.selectMode,
                  isSelected = item.absolutePath in state.selectedPaths,
                  isPinned = item.absolutePath in pinnedPaths,
                  onClick = {
                    if (state.selectMode) onToggleItemSelect(item.absolutePath)
                    else onOpenFile(item)
                  },
                  onTogglePin = { onTogglePin(item) },
                  onRename = { renameTarget = item },
                  onMove = { moveTarget = item },
                  onCopy = { copyTarget = item },
                  onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                  onExtract = { onExtractArchive(item) },
                  onLockToVault = { onLockToVault(item) },
                  onShare = { onShareFile(item) },
                  onMoveToTrash = { onMoveToTrash(listOf(item)) },
                  onDelete = { deleteTargets = listOf(item) },
                  onGlance = { onGlanceItem(item) },
                  onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                  onQueueIntent = { onQueueIntent(listOf(item)) },
                  tagNote = fileTagNotes[item.absolutePath],
                  onEditTagNote = { onEditTagNote(listOf(item)) },
                  onShareViaWifi = { onShareViaWifi(listOf(item)) },
                  onSplitPdf = { onSplitPdf(item) },
                  onCompressImage = { onCompressImages(listOf(item)) },
                )
              }
            }
          }
        } else {
          LazyColumn(
            state = chronosListState,
            modifier = Modifier.fillMaxSize().testTag("files_chronos_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            resolvedDateSections.forEach { section ->
              item(key = "header_${section.dayStartMs}") {
                DateSectionHeaderBanner(label = section.label, count = section.files.size)
              }
              items(section.files, key = { "chronos_${it.id}" }) { item ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  // Glowing timeline rail
                  Box(
                    modifier = Modifier.width(12.dp).height(76.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier =
                        Modifier.width(2.dp)
                          .fillMaxHeight()
                          .background(
                            Brush.verticalGradient(
                              listOf(NeonCyan.copy(alpha = 0.85f), WarmAmber.copy(alpha = 0.65f))
                            )
                          )
                    )
                    Box(
                      modifier =
                        Modifier.size(7.dp)
                          .clip(CircleShape)
                          .background(NeonCyan)
                    )
                  }
                  FileGlassRow(
                    item = item,
                    selectMode = state.selectMode,
                    isSelected = item.absolutePath in state.selectedPaths,
                    isPinned = item.absolutePath in pinnedPaths,
                    onClick = {
                      if (state.selectMode) onToggleItemSelect(item.absolutePath)
                      else onOpenFile(item)
                    },
                    onTogglePin = { onTogglePin(item) },
                    onRename = { renameTarget = item },
                    onMove = { moveTarget = item },
                    onCopy = { copyTarget = item },
                    onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                    onExtract = { onExtractArchive(item) },
                    onLockToVault = { onLockToVault(item) },
                    onShare = { onShareFile(item) },
                    onMoveToTrash = { onMoveToTrash(listOf(item)) },
                    onDelete = { deleteTargets = listOf(item) },
                    onGlance = { onGlanceItem(item) },
                    onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                    onQueueIntent = { onQueueIntent(listOf(item)) },
                    tagNote = fileTagNotes[item.absolutePath],
                    onEditTagNote = { onEditTagNote(listOf(item)) },
                    onShareViaWifi = { onShareViaWifi(listOf(item)) },
                    onSplitPdf = { onSplitPdf(item) },
                    onCompressImage = { onCompressImages(listOf(item)) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      } else {
        // Folder / Category View
        if (state.items.isEmpty()) {
          EmptyExplorerCard(
            title = if (state.activeCategoryFilter != null) "No ${state.activeCategoryFilter.label} Found" else "Folder is Empty",
            subtitle = "Use + on Home to create folders, PDFs, or import device media.",
          )
        } else if (isGridView) {
          LazyVerticalGrid(
            state = folderGridState,
            columns = GridCells.Adaptive(minSize = 114.dp),
            modifier = Modifier.fillMaxSize().testTag("files_grid_view"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (useDateGroupingInList) {
              resolvedDateSections.forEach { section ->
                item(key = "cat_grid_date_${section.dayStartMs}", span = { GridItemSpan(maxLineSpan) }) {
                  DateSectionHeaderBanner(label = section.label, count = section.files.size)
                }
                items(section.files, key = { "cat_grid_${it.id}" }) { item ->
                  FileGlassGridTile(
                    item = item,
                    selectMode = state.selectMode,
                    isSelected = item.absolutePath in state.selectedPaths,
                    isPinned = item.absolutePath in pinnedPaths,
                    onClick = {
                      if (state.selectMode) onToggleItemSelect(item.absolutePath)
                      else if (item.isDirectory) onNavigateFolder(item.relativePath)
                      else onOpenFile(item)
                    },
                    onTogglePin = { onTogglePin(item) },
                    onRename = { renameTarget = item },
                    onMove = { moveTarget = item },
                    onCopy = { copyTarget = item },
                    onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                    onExtract = { onExtractArchive(item) },
                    onLockToVault = { onLockToVault(item) },
                    onShare = { onShareFile(item) },
                    onMoveToTrash = { onMoveToTrash(listOf(item)) },
                    onDelete = { deleteTargets = listOf(item) },
                    onGlance = { onGlanceItem(item) },
                    onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                    onQueueIntent = { onQueueIntent(listOf(item)) },
                    tagNote = fileTagNotes[item.absolutePath],
                    onEditTagNote = { onEditTagNote(listOf(item)) },
                    onShareViaWifi = { onShareViaWifi(listOf(item)) },
                    onSplitPdf = { onSplitPdf(item) },
                    onCompressImage = { onCompressImages(listOf(item)) },
                  )
                }
              }
            } else {
              items(state.items, key = { "grid_${it.id}" }) { item ->
                FileGlassGridTile(
                  item = item,
                  selectMode = state.selectMode,
                  isSelected = item.absolutePath in state.selectedPaths,
                  isPinned = item.absolutePath in pinnedPaths,
                  onClick = {
                    if (state.selectMode) onToggleItemSelect(item.absolutePath)
                    else if (item.isDirectory) onNavigateFolder(item.relativePath)
                    else onOpenFile(item)
                  },
                  onTogglePin = { onTogglePin(item) },
                  onRename = { renameTarget = item },
                  onMove = { moveTarget = item },
                  onCopy = { copyTarget = item },
                  onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                  onExtract = { onExtractArchive(item) },
                  onLockToVault = { onLockToVault(item) },
                  onShare = { onShareFile(item) },
                  onMoveToTrash = { onMoveToTrash(listOf(item)) },
                  onDelete = { deleteTargets = listOf(item) },
                  onGlance = { onGlanceItem(item) },
                  onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                  onQueueIntent = { onQueueIntent(listOf(item)) },
                  tagNote = fileTagNotes[item.absolutePath],
                  onEditTagNote = { onEditTagNote(listOf(item)) },
                  onShareViaWifi = { onShareViaWifi(listOf(item)) },
                  onSplitPdf = { onSplitPdf(item) },
                  onCompressImage = { onCompressImages(listOf(item)) },
                )
              }
            }
          }
        } else {
          LazyColumn(
            state = folderListState,
            modifier = Modifier.fillMaxSize().testTag("files_bar_list_view"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (useDateGroupingInList) {
              resolvedDateSections.forEach { section ->
                item(key = "cat_header_${section.dayStartMs}") {
                  DateSectionHeaderBanner(label = section.label, count = section.files.size)
                }
                items(section.files, key = { it.id }) { item ->
                  FileGlassRow(
                    item = item,
                    selectMode = state.selectMode,
                    isSelected = item.absolutePath in state.selectedPaths,
                    isPinned = item.absolutePath in pinnedPaths,
                    onClick = {
                      if (state.selectMode) onToggleItemSelect(item.absolutePath)
                      else if (item.isDirectory) onNavigateFolder(item.relativePath)
                      else onOpenFile(item)
                    },
                    onTogglePin = { onTogglePin(item) },
                    onRename = { renameTarget = item },
                    onMove = { moveTarget = item },
                    onCopy = { copyTarget = item },
                    onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                    onExtract = { onExtractArchive(item) },
                    onLockToVault = { onLockToVault(item) },
                    onShare = { onShareFile(item) },
                    onMoveToTrash = { onMoveToTrash(listOf(item)) },
                    onDelete = { deleteTargets = listOf(item) },
                    onGlance = { onGlanceItem(item) },
                    onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                    onQueueIntent = { onQueueIntent(listOf(item)) },
                    tagNote = fileTagNotes[item.absolutePath],
                    onEditTagNote = { onEditTagNote(listOf(item)) },
                    onShareViaWifi = { onShareViaWifi(listOf(item)) },
                    onSplitPdf = { onSplitPdf(item) },
                    onCompressImage = { onCompressImages(listOf(item)) },
                  )
                }
              }
            } else {
              items(state.items, key = { it.id }) { item ->
                FileGlassRow(
                  item = item,
                  selectMode = state.selectMode,
                  isSelected = item.absolutePath in state.selectedPaths,
                  isPinned = item.absolutePath in pinnedPaths,
                  onClick = {
                    if (state.selectMode) onToggleItemSelect(item.absolutePath)
                    else if (item.isDirectory) onNavigateFolder(item.relativePath)
                    else onOpenFile(item)
                  },
                  onTogglePin = { onTogglePin(item) },
                  onRename = { renameTarget = item },
                  onMove = { moveTarget = item },
                  onCopy = { copyTarget = item },
                  onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                  onExtract = { onExtractArchive(item) },
                  onLockToVault = { onLockToVault(item) },
                  onShare = { onShareFile(item) },
                  onMoveToTrash = { onMoveToTrash(listOf(item)) },
                  onDelete = { deleteTargets = listOf(item) },
                  onGlance = { onGlanceItem(item) },
                  onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                  onQueueIntent = { onQueueIntent(listOf(item)) },
                  tagNote = fileTagNotes[item.absolutePath],
                  onEditTagNote = { onEditTagNote(listOf(item)) },
                  onShareViaWifi = { onShareViaWifi(listOf(item)) },
                  onSplitPdf = { onSplitPdf(item) },
                  onCompressImage = { onCompressImages(listOf(item)) },
                )
              }
            }
          }
        }
      }
    }

    // Batch Action Bar in Select Mode
    if (state.selectMode && state.selectedPaths.isNotEmpty()) {
      val selectedItems =
        (state.items + state.allFilesForChronos)
          .distinctBy { it.absolutePath }
          .filter { it.absolutePath in state.selectedPaths }
      GlassCard(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = if (hasBottomBar) 108.dp else 20.dp)
            .widthIn(max = 580.dp)
            .fillMaxWidth(),
        cornerRadius = 22.dp,
        borderAccentStart = IceCyan,
        borderAccentEnd = WarmGold,
        fillAlphaTop = 0.28f,
        fillAlphaBottom = 0.16f,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "${selectedItems.size} selected",
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          val selectedNonDirs = selectedItems.filter { !it.isDirectory }
          val selectedImages = selectedNonDirs.filter { it.kind == FileKind.IMAGE }
          val selectedPdfs = selectedNonDirs.filter { it.kind == FileKind.PDF }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GlassBubbleButton(
              icon = Icons.Rounded.MoveToInbox,
              contentDescription = "Stage in Safe Drop",
              onClick = { onStageToSafeDrop(selectedItems) },
              tint = LiquidEmerald,
              size = 48.dp,
            )
            GlassBubbleButton(
              icon = Icons.Rounded.FolderZip,
              contentDescription = "Compress Selected",
              onClick = { onCompressItems(selectedItems, "Krono_Selection_${System.currentTimeMillis() % 1000}.zip") },
              tint = WarmAmber,
              size = 48.dp,
            )
            GlassBubbleButton(
              icon = Icons.Rounded.DeleteSweep,
              contentDescription = "Move Selected to Trash",
              onClick = { onMoveToTrash(selectedItems) },
              tint = MoltenAmber,
              size = 48.dp,
              soundCue = KronoSoundCue.DESTRUCTIVE,
              modifier = Modifier.testTag("files_batch_trash"),
            )
            Box {
              GlassBubbleButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "More batch tools",
                onClick = { showBatchMoreMenu = true },
                tint = IceCyan,
                size = 48.dp,
                modifier = Modifier.testTag("files_batch_more_button"),
              )
              ClayDropdownMenu(
                expanded = showBatchMoreMenu,
                onDismissRequest = { showBatchMoreMenu = false },
                borderAccent = IceCyan,
              ) {
                DropdownMenuItem(
                  leadingIcon = { Icon(Icons.Rounded.Label, contentDescription = null, tint = IceCyan) },
                  text = { Text("Tag / Note Selected", color = TextPrimary) },
                  onClick = {
                    showBatchMoreMenu = false
                    onEditTagNote(selectedItems)
                  },
                )
                if (selectedNonDirs.isNotEmpty()) {
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Wifi, contentDescription = null, tint = PrismaticViolet) },
                    text = { Text("Send via Wi-Fi (${selectedNonDirs.size})", color = PrismaticViolet) },
                    onClick = {
                      showBatchMoreMenu = false
                      onShareViaWifi(selectedNonDirs)
                    },
                  )
                }
                if (selectedImages.isNotEmpty()) {
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = NeonRed) },
                    text = { Text("Images to Single PDF (${selectedImages.size})", color = TextPrimary) },
                    onClick = {
                      showBatchMoreMenu = false
                      onImagesToPdf(selectedImages)
                    },
                  )
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, tint = LiquidEmerald) },
                    text = { Text("Compress / Resize Images (${selectedImages.size})", color = LiquidEmerald) },
                    onClick = {
                      showBatchMoreMenu = false
                      onCompressImages(selectedImages)
                    },
                  )
                }
                if (selectedPdfs.size >= 2) {
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = WarmGold) },
                    text = { Text("Merge ${selectedPdfs.size} PDFs", color = WarmGold) },
                    onClick = {
                      showBatchMoreMenu = false
                      onMergePdfs(selectedPdfs)
                    },
                  )
                }
                if (selectedPdfs.size == 1) {
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = WarmGold) },
                    text = { Text("Split PDF Pages", color = WarmGold) },
                    onClick = {
                      showBatchMoreMenu = false
                      onSplitPdf(selectedPdfs.first())
                    },
                  )
                }
                DropdownMenuItem(
                  leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MoltenAmber) },
                  text = { Text("Queue Next Action", color = MoltenAmber) },
                  onClick = {
                    showBatchMoreMenu = false
                    onQueueIntent(selectedItems)
                  },
                )
                if (selectedNonDirs.isNotEmpty()) {
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = NeonViolet) },
                    text = { Text("Lock Selected to Vault", color = NeonViolet) },
                    onClick = {
                      showBatchMoreMenu = false
                      onLockMultipleToVault(selectedNonDirs)
                    },
                  )
                }
                DropdownMenuItem(
                  leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = NeonRed) },
                  text = { Text("Delete Permanently", color = NeonRed, fontWeight = FontWeight.SemiBold) },
                  onClick = {
                    showBatchMoreMenu = false
                    deleteTargets = selectedItems
                  },
                )
              }
            }
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    GlassTextInputDialog(
      title = "Rename File",
      label = "New Name",
      initialValue = target.name,
      confirmLabel = "Rename",
      onConfirm = { newName ->
        renameTarget = null
        onRenameFile(target, newName)
      },
      onDismiss = { renameTarget = null },
    )
  }

  moveTarget?.let { target ->
    FolderPickerDialog(
      title = "Move '${target.name}' To",
      folders = state.allFolders,
      isUsingDeviceStorage = isUsingDeviceStorage,
      hasMediaFallbackAccess = hasMediaFallbackAccess,
      onSelectFolder = { folderRel ->
        moveTarget = null
        onMoveFile(target, folderRel)
      },
      onDismiss = { moveTarget = null },
    )
  }

  copyTarget?.let { target ->
    FolderPickerDialog(
      title = "Copy '${target.name}' To",
      folders = state.allFolders,
      isUsingDeviceStorage = isUsingDeviceStorage,
      hasMediaFallbackAccess = hasMediaFallbackAccess,
      onSelectFolder = { folderRel ->
        copyTarget = null
        onCopyFile(target, folderRel)
      },
      onDismiss = { copyTarget = null },
    )
  }

  if (showArchiveActionDialog) {
    val selected =
      (state.items + state.allFilesForChronos)
        .distinctBy { it.absolutePath }
        .filter { it.absolutePath in state.selectedPaths }
        .ifEmpty { state.items.filter { !it.isDirectory }.take(5) }
    GlassTextInputDialog(
      title = "Compress ${selected.size} Item(s) to ZIP",
      label = "Archive Filename",
      initialValue = "Krono_Backup.zip",
      confirmLabel = "Compress",
      onConfirm = { zipName ->
        showArchiveActionDialog = false
        onCompressItems(selected, zipName)
      },
      onDismiss = { showArchiveActionDialog = false },
    )
  }

  deleteTargets?.let { targets ->
    GlassConfirmDialog(
      title = "Delete ${targets.size} Item(s)?",
      message = "This permanently removes ${targets.joinToString { it.name }} from offline storage.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = {
        deleteTargets = null
        onDeletePaths(targets.map { it.absolutePath })
      },
      onDismiss = { deleteTargets = null },
    )
  }
}

@Composable
private fun EmptyExplorerCard(
  title: String,
  subtitle: String,
) {
  Box(
    modifier = Modifier.fillMaxSize().padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun DateSectionHeaderBanner(
  label: String,
  count: Int,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
  ) {
    Box(
      modifier =
        Modifier.size(10.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(NeonCyan, LiquidEmerald)))
    )
    Text(
      text = label,
      style = MaterialTheme.typography.titleMedium,
      color = NeonCyan,
      fontWeight = FontWeight.SemiBold,
    )
    Text(
      text = if (count == 1) "1 item" else "$count items",
      style = MaterialTheme.typography.labelMedium,
      color = TextMuted,
    )
  }
}

@Composable
fun FileGlassGridTile(
  item: KronoFileItem,
  selectMode: Boolean,
  isSelected: Boolean,
  isPinned: Boolean = false,
  onClick: () -> Unit,
  onTogglePin: () -> Unit = {},
  onRename: () -> Unit,
  onMove: () -> Unit,
  onCopy: () -> Unit,
  onCompress: () -> Unit,
  onExtract: () -> Unit,
  onLockToVault: () -> Unit,
  onShare: () -> Unit,
  onMoveToTrash: () -> Unit = {},
  onDelete: () -> Unit,
  onGlance: () -> Unit = {},
  onStageToSafeDrop: () -> Unit = {},
  onQueueIntent: () -> Unit = {},
  tagNote: FileTagNoteEntity? = null,
  onEditTagNote: () -> Unit = {},
  onShareViaWifi: () -> Unit = {},
  onSplitPdf: () -> Unit = {},
  onCompressImage: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var showMenu by remember { mutableStateOf(false) }

  GlassCard(
    modifier = modifier.fillMaxWidth(),
    cornerRadius = 24.dp,
    borderAccentStart = if (isSelected) NeonCyan else NeonCyan.copy(alpha = 0.42f),
    borderAccentEnd = if (isSelected) WarmAmber else WarmAmber.copy(alpha = 0.34f),
    onClick = onClick,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        FileThumbnailOrIcon(
          item = item,
          boxSize = 74.dp,
          cornerRadius = 18.dp,
        )
        if (selectMode) {
          Icon(
            imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
            contentDescription = "Select",
            tint = if (isSelected) NeonCyan else TextSecondary,
            modifier = Modifier.align(Alignment.TopStart).size(22.dp),
          )
        } else if (isPinned) {
          Icon(
            imageVector = Icons.Rounded.PushPin,
            contentDescription = "Pinned",
            tint = WarmGold,
            modifier = Modifier.align(Alignment.TopStart).size(16.dp),
          )
        }
        Box(modifier = Modifier.align(Alignment.TopEnd)) {
          GlassBubbleButton(
            icon = Icons.Rounded.MoreVert,
            contentDescription = "File actions for ${item.name}",
            onClick = { showMenu = true },
            size = 48.dp,
            iconSize = 18.dp,
            tint = TextSecondary,
            accentStart = com.example.ui.theme.GlassLowerDepth,
            accentEnd = IceCyan.copy(alpha = 0.30f),
          )
          FileActionsDropdown(
            item = item,
            expanded = showMenu,
            isPinned = isPinned,
            onDismiss = { showMenu = false },
            onOpen = onClick,
            onTogglePin = onTogglePin,
            onRename = onRename,
            onMove = onMove,
            onCopy = onCopy,
            onCompress = onCompress,
            onExtract = onExtract,
            onLockToVault = onLockToVault,
            onShare = onShare,
            onMoveToTrash = onMoveToTrash,
            onDelete = onDelete,
            onGlance = onGlance,
            onStageToSafeDrop = onStageToSafeDrop,
            onQueueIntent = onQueueIntent,
            onEditTagNote = onEditTagNote,
            onShareViaWifi = onShareViaWifi,
            onSplitPdf = onSplitPdf,
            onCompressImage = onCompressImage,
          )
        }
      }

      Text(
        text = item.name,
        style = MaterialTheme.typography.labelLarge,
        color = TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
      Text(
        text =
          if (item.isDirectory) {
            if (item.childCount == 1) "1 item" else "${item.childCount} items"
          } else {
            FormatUtils.formatBytes(item.sizeBytes)
          },
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (tagNote != null && (tagNote.tagLabel.isNotBlank() || tagNote.stickyNote.isNotBlank())) {
        val badgeText = tagNote.tagLabel.ifBlank { "Note" }
        LiquidGlassBadgePill(
          text = badgeText,
          accent = colorForTagLabel(badgeText),
          leadingIcon = Icons.Rounded.Label,
        )
      }
    }
  }
}

@Composable
fun FileGlassRow(
  item: KronoFileItem,
  selectMode: Boolean,
  isSelected: Boolean,
  isPinned: Boolean = false,
  onClick: () -> Unit,
  onTogglePin: () -> Unit = {},
  onRename: () -> Unit,
  onMove: () -> Unit,
  onCopy: () -> Unit,
  onCompress: () -> Unit,
  onExtract: () -> Unit,
  onLockToVault: () -> Unit,
  onShare: () -> Unit,
  onMoveToTrash: () -> Unit = {},
  onDelete: () -> Unit,
  onGlance: () -> Unit = {},
  onStageToSafeDrop: () -> Unit = {},
  onQueueIntent: () -> Unit = {},
  tagNote: FileTagNoteEntity? = null,
  onEditTagNote: () -> Unit = {},
  onShareViaWifi: () -> Unit = {},
  onSplitPdf: () -> Unit = {},
  onCompressImage: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var showMenu by remember { mutableStateOf(false) }

  GlassCard(
    modifier = modifier.fillMaxWidth(),
    cornerRadius = 24.dp,
    borderAccentStart =
      if (isSelected) NeonCyan else NeonCyan.copy(alpha = 0.42f),
    borderAccentEnd =
      if (isSelected) WarmAmber else WarmAmber.copy(alpha = 0.34f),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (selectMode) {
        Icon(
          imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
          contentDescription = "Select",
          tint = if (isSelected) NeonCyan else TextSecondary,
          modifier = Modifier.size(24.dp),
        )
      }

      FileThumbnailOrIcon(item = item)

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (isPinned) {
            Icon(
              imageVector = Icons.Rounded.PushPin,
              contentDescription = "Pinned",
              tint = WarmGold,
              modifier = Modifier.size(14.dp),
            )
          }
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val meta =
          if (item.isDirectory) {
            val itemLabel = if (item.childCount == 1) "1 item" else "${item.childCount} items"
            "$itemLabel • ${FormatUtils.formatDateShort(item.lastModifiedMs)}"
          } else {
            "${FormatUtils.formatBytes(item.sizeBytes)} • ${FormatUtils.formatDateShort(item.lastModifiedMs)}"
          }
        Text(
          text = meta,
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (tagNote != null && (tagNote.tagLabel.isNotBlank() || tagNote.stickyNote.isNotBlank())) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                style = MaterialTheme.typography.labelSmall,
                color = ActiveAccentCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      Box {
        GlassBubbleButton(
          icon = Icons.Rounded.MoreVert,
          contentDescription = "File actions for ${item.name}",
          onClick = { showMenu = true },
          size = 48.dp,
          iconSize = 20.dp,
          tint = TextSecondary,
          accentStart = com.example.ui.theme.GlassLowerDepth,
          accentEnd = IceCyan.copy(alpha = 0.35f),
        )
        FileActionsDropdown(
          item = item,
          expanded = showMenu,
          isPinned = isPinned,
          onDismiss = { showMenu = false },
          onOpen = onClick,
          onTogglePin = onTogglePin,
          onRename = onRename,
          onMove = onMove,
          onCopy = onCopy,
          onCompress = onCompress,
          onExtract = onExtract,
          onLockToVault = onLockToVault,
          onShare = onShare,
          onMoveToTrash = onMoveToTrash,
          onDelete = onDelete,
          onGlance = onGlance,
          onStageToSafeDrop = onStageToSafeDrop,
          onQueueIntent = onQueueIntent,
          onEditTagNote = onEditTagNote,
          onShareViaWifi = onShareViaWifi,
          onSplitPdf = onSplitPdf,
          onCompressImage = onCompressImage,
        )
      }
    }
  }
}

@Composable
private fun FileActionsDropdown(
  item: KronoFileItem,
  expanded: Boolean,
  isPinned: Boolean,
  onDismiss: () -> Unit,
  onOpen: () -> Unit,
  onTogglePin: () -> Unit,
  onRename: () -> Unit,
  onMove: () -> Unit,
  onCopy: () -> Unit,
  onCompress: () -> Unit,
  onExtract: () -> Unit,
  onLockToVault: () -> Unit,
  onShare: () -> Unit,
  onMoveToTrash: () -> Unit,
  onDelete: () -> Unit,
  onGlance: () -> Unit = {},
  onStageToSafeDrop: () -> Unit = {},
  onQueueIntent: () -> Unit = {},
  onEditTagNote: () -> Unit = {},
  onShareViaWifi: () -> Unit = {},
  onSplitPdf: () -> Unit = {},
  onCompressImage: () -> Unit = {},
) {
  val isVirtualFolder = item.id.startsWith("virtual_")
  val canDirectModify = !isVirtualFolder && (item.contentUri == null || File(item.absolutePath).canWrite())
  ClayDropdownMenu(
    expanded = expanded,
    onDismissRequest = onDismiss,
    borderAccent = IceCyan,
  ) {
    if (isVirtualFolder) {
      DropdownMenuItem(text = { Text("Open Folder", color = IceCyan) }, onClick = { onDismiss(); onOpen() })
    } else {
      DropdownMenuItem(
        text = { Text("Instant Glance", color = IceCyan, fontWeight = FontWeight.SemiBold) },
        onClick = { onDismiss(); onGlance() },
      )
      DropdownMenuItem(
        text = { Text("Tag / Sticky Note", color = ActiveAccentCyan, fontWeight = FontWeight.Medium) },
        onClick = { onDismiss(); onEditTagNote() },
      )
      if (!item.isDirectory) {
        DropdownMenuItem(
          text = { Text("Send via Wi-Fi", color = PrismaticViolet) },
          onClick = { onDismiss(); onShareViaWifi() },
        )
        DropdownMenuItem(
          text = { Text("Stage in Safe Drop", color = LiquidEmerald) },
          onClick = { onDismiss(); onStageToSafeDrop() },
        )
      }
      if (!item.isDirectory && item.kind == FileKind.PDF) {
        DropdownMenuItem(
          text = { Text("Split PDF Pages", color = WarmGold) },
          onClick = { onDismiss(); onSplitPdf() },
        )
      }
      if (!item.isDirectory && item.kind == FileKind.IMAGE) {
        DropdownMenuItem(
          text = { Text("Compress / Resize Image", color = LiquidEmerald) },
          onClick = { onDismiss(); onCompressImage() },
        )
      }
      DropdownMenuItem(
        text = { Text("Queue Next Action", color = MoltenAmber) },
        onClick = { onDismiss(); onQueueIntent() },
      )
      DropdownMenuItem(
        text = { Text(if (isPinned) "Unpin from Home" else "Pin to Home", color = WarmGold) },
        onClick = { onDismiss(); onTogglePin() },
      )
      // Rename supported on BOTH direct files AND MediaStore content:// URIs
      DropdownMenuItem(text = { Text("Rename", color = TextPrimary) }, onClick = { onDismiss(); onRename() })
      if (canDirectModify) {
        DropdownMenuItem(text = { Text("Move", color = TextPrimary) }, onClick = { onDismiss(); onMove() })
      }
      DropdownMenuItem(text = { Text("Copy", color = TextPrimary) }, onClick = { onDismiss(); onCopy() })
      DropdownMenuItem(text = { Text("Compress to ZIP", color = WarmAmber) }, onClick = { onDismiss(); onCompress() })
      if (item.kind == FileKind.ARCHIVE) {
        DropdownMenuItem(text = { Text("Extract Archive", color = NeonCyan) }, onClick = { onDismiss(); onExtract() })
      }
      if (!item.isDirectory) {
        DropdownMenuItem(text = { Text("Lock to Safe Vault", color = NeonViolet) }, onClick = { onDismiss(); onLockToVault() })
        DropdownMenuItem(text = { Text("Share", color = TextPrimary) }, onClick = { onDismiss(); onShare() })
        DropdownMenuItem(text = { Text("Move to Trash", color = MoltenAmber) }, onClick = { onDismiss(); onMoveToTrash() })
      } else if (canDirectModify) {
        DropdownMenuItem(text = { Text("Move to Trash", color = MoltenAmber) }, onClick = { onDismiss(); onMoveToTrash() })
      }
      DropdownMenuItem(
        text = { Text("Delete Permanently", color = NeonRed, fontWeight = FontWeight.SemiBold) },
        onClick = { onDismiss(); onDelete() },
      )
    }
  }
}
