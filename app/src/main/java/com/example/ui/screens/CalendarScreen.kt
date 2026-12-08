package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CalendarDisplayMode
import com.example.model.KronoFileItem
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassConfirmDialog
import com.example.ui.components.GlassSegmentedToggle
import com.example.ui.components.GlassTextInputDialog
import com.example.ui.components.LiquidGlassBadgePill
import com.example.ui.icons.rounded.Bolt
import com.example.ui.icons.rounded.CalendarMonth
import com.example.ui.icons.rounded.CheckBox
import com.example.ui.icons.rounded.CheckBoxOutlineBlank
import com.example.ui.icons.rounded.Checklist
import com.example.ui.icons.rounded.ChevronLeft
import com.example.ui.icons.rounded.ChevronRight
import com.example.ui.icons.rounded.DeleteSweep
import com.example.ui.icons.rounded.FolderZip
import com.example.ui.icons.rounded.GridView
import com.example.ui.icons.rounded.MoveToInbox
import com.example.ui.icons.rounded.Today
import com.example.ui.icons.rounded.ViewAgenda
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.GlassLowerDepth
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.GlassSurfaceBase
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.PrismaticViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class CalendarDayCell(
  val dayStartMs: Long,
  val dayOfMonth: Int,
  val inFocusedMonth: Boolean,
)

private fun monthCellsFor(year: Int, month: Int): List<CalendarDayCell> {
  val cal = Calendar.getInstance().apply {
    set(Calendar.YEAR, year)
    set(Calendar.MONTH, month)
    set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }
  val firstDow = cal.get(Calendar.DAY_OF_WEEK) // Sunday = 1
  val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  val leadingEmpty = (firstDow - Calendar.SUNDAY).coerceAtLeast(0)
  val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7

  val cursor = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -leadingEmpty) }
  return List(totalCells) {
    val startMs = FormatUtils.startOfDayMs(cursor.timeInMillis)
    val dom = cursor.get(Calendar.DAY_OF_MONTH)
    val inMonth = cursor.get(Calendar.MONTH) == month && cursor.get(Calendar.YEAR) == year
    cursor.add(Calendar.DAY_OF_YEAR, 1)
    CalendarDayCell(startMs, dom, inMonth)
  }
}

private fun weekCellsFor(anchorDayMs: Long): List<CalendarDayCell> {
  val cal = Calendar.getInstance().apply {
    timeInMillis = anchorDayMs
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }
  val dow = cal.get(Calendar.DAY_OF_WEEK)
  val targetMonth = cal.get(Calendar.MONTH)
  cal.add(Calendar.DAY_OF_YEAR, -(dow - Calendar.SUNDAY))
  return List(7) {
    val startMs = FormatUtils.startOfDayMs(cal.timeInMillis)
    val dom = cal.get(Calendar.DAY_OF_MONTH)
    val inMonth = cal.get(Calendar.MONTH) == targetMonth
    cal.add(Calendar.DAY_OF_YEAR, 1)
    CalendarDayCell(startMs, dom, inMonth)
  }
}

@Composable
fun CalendarScreen(
  calendarFilesByDay: Map<Long, List<KronoFileItem>>,
  pinnedPaths: Set<String> = emptySet(),
  hasBottomBar: Boolean = true,
  onOpenFile: (KronoFileItem) -> Unit,
  onGlanceItem: (KronoFileItem) -> Unit = {},
  onStageToSafeDrop: (List<KronoFileItem>) -> Unit = {},
  onQueueIntent: (List<KronoFileItem>) -> Unit = {},
  onTogglePin: (KronoFileItem) -> Unit = {},
  onRenameFile: (KronoFileItem, String) -> Unit = { _, _ -> },
  onMoveFile: (KronoFileItem, String) -> Unit = { _, _ -> },
  onCopyFile: (KronoFileItem, String) -> Unit = { _, _ -> },
  onCompressItems: (List<KronoFileItem>, String) -> Unit = { _, _ -> },
  onExtractArchive: (KronoFileItem) -> Unit = {},
  onLockToVault: (KronoFileItem) -> Unit = {},
  onLockMultipleToVault: (List<KronoFileItem>) -> Unit = {},
  onShareFiles: (List<KronoFileItem>) -> Unit = {},
  onMoveToTrash: (List<KronoFileItem>) -> Unit = {},
  onDeletePaths: (List<String>) -> Unit = {},
  allFolders: List<KronoFileItem> = emptyList(),
  isUsingDeviceStorage: Boolean = false,
  hasMediaFallbackAccess: Boolean = false,
  initialSelectedDayMs: Long? = null,
  modifier: Modifier = Modifier,
) {
  val todayStartMs = remember { FormatUtils.startOfDayMs(System.currentTimeMillis()) }
  var selectedDayMs by remember(initialSelectedDayMs) {
    mutableLongStateOf(initialSelectedDayMs?.let { FormatUtils.startOfDayMs(it) } ?: todayStartMs)
  }
  val initCal = remember(selectedDayMs) { Calendar.getInstance().apply { timeInMillis = selectedDayMs } }
  var focusedYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
  var focusedMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
  var displayMode by remember { mutableStateOf(CalendarDisplayMode.MONTH) }
  var isGridView by remember { mutableStateOf(false) }
  var selectMode by remember { mutableStateOf(false) }
  var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }

  var renameTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var moveTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var copyTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var deleteTargets by remember { mutableStateOf<List<KronoFileItem>?>(null) }

  val filesForSelectedDate = remember(calendarFilesByDay, selectedDayMs) {
    calendarFilesByDay[selectedDayMs].orEmpty()
  }

  val dateListState = rememberLazyListState()
  val dateGridState = rememberLazyGridState()
  var prevGridView by remember { mutableStateOf(isGridView) }

  LaunchedEffect(isGridView) {
    if (prevGridView != isGridView) {
      if (isGridView) {
        val idx = dateListState.firstVisibleItemIndex
        if (idx > 0) runCatching { dateGridState.scrollToItem(idx) }
      } else {
        val idx = dateGridState.firstVisibleItemIndex
        if (idx > 0) runCatching { dateListState.scrollToItem(idx) }
      }
      prevGridView = isGridView
    }
  }

  LaunchedEffect(filesForSelectedDate) {
    if (filesForSelectedDate.isEmpty()) {
      selectMode = false
      selectedPaths = emptySet()
    } else {
      val valid = filesForSelectedDate.mapTo(HashSet()) { it.absolutePath }
      selectedPaths = selectedPaths.intersect(valid)
    }
  }

  BackHandler(enabled = selectMode) {
    selectMode = false
    selectedPaths = emptySet()
  }

  fun jumpToToday() {
    val c = Calendar.getInstance()
    focusedYear = c.get(Calendar.YEAR)
    focusedMonth = c.get(Calendar.MONTH)
    selectedDayMs = todayStartMs
  }

  fun shiftPeriod(delta: Int) {
    if (displayMode == CalendarDisplayMode.MONTH) {
      val c = Calendar.getInstance().apply {
        set(Calendar.YEAR, focusedYear)
        set(Calendar.MONTH, focusedMonth)
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, delta)
      }
      focusedYear = c.get(Calendar.YEAR)
      focusedMonth = c.get(Calendar.MONTH)
    } else {
      val c = Calendar.getInstance().apply {
        timeInMillis = selectedDayMs
        add(Calendar.DAY_OF_YEAR, delta * 7)
      }
      selectedDayMs = FormatUtils.startOfDayMs(c.timeInMillis)
      focusedYear = c.get(Calendar.YEAR)
      focusedMonth = c.get(Calendar.MONTH)
    }
  }

  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val listBottomPadding = navBottom + if (hasBottomBar) 118.dp else 36.dp

  val monthCells = remember(focusedYear, focusedMonth) { monthCellsFor(focusedYear, focusedMonth) }
  val weekCells = remember(selectedDayMs) { weekCellsFor(selectedDayMs) }

  val periodTitle = remember(displayMode, focusedYear, focusedMonth, selectedDayMs) {
    if (displayMode == CalendarDisplayMode.MONTH) {
      val c = Calendar.getInstance().apply {
        set(Calendar.YEAR, focusedYear)
        set(Calendar.MONTH, focusedMonth)
        set(Calendar.DAY_OF_MONTH, 1)
      }
      SimpleDateFormat("MMMM yyyy", Locale.US).format(c.time)
    } else {
      val start = weekCells.first().dayStartMs
      val end = weekCells.last().dayStartMs
      val fmt = SimpleDateFormat("MMM d", Locale.US)
      "${fmt.format(Date(start))} – ${fmt.format(Date(end))}"
    }
  }

  val selectedDateTitle = remember(selectedDayMs, todayStartMs) {
    FormatUtils.formatDateSectionLabel(selectedDayMs, todayStartMs)
  }

  Box(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .widthIn(max = 1040.dp)
          .align(Alignment.TopCenter)
          .padding(top = 10.dp),
    ) {
      // Top Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.CalendarMonth,
          contentDescription = null,
          tint = IceCyan,
          modifier = Modifier.size(26.dp),
        )
        Text(
          text = "Calendar",
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
          modifier = Modifier.weight(1f),
        )
        GlassChip(
          label = "Today",
          selected = selectedDayMs == todayStartMs,
          onClick = { jumpToToday() },
          accentColor = LiquidEmerald,
          leadingIcon = Icons.Rounded.Today,
          modifier = Modifier.testTag("calendar_today_button"),
        )
        GlassBubbleButton(
          icon = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
          contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
          onClick = { isGridView = !isGridView },
          isActive = isGridView,
          tint = if (isGridView) Color.White else IceCyan,
          accentStart = IceCyan,
          accentEnd = DeepSapphire,
          size = 48.dp,
          modifier = Modifier.testTag("calendar_layout_toggle"),
        )
        if (filesForSelectedDate.isNotEmpty()) {
          GlassBubbleButton(
            icon = Icons.Rounded.Checklist,
            contentDescription = if (selectMode) "Exit Selection Mode" else "Select Date Files",
            onClick = {
              selectMode = !selectMode
              if (!selectMode) selectedPaths = emptySet()
            },
            isActive = selectMode,
            tint = if (selectMode) Color.White else IceCyan,
            accentStart = PrismaticViolet,
            accentEnd = IceCyan,
            size = 48.dp,
            modifier = Modifier.testTag("calendar_select_mode_button"),
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val isWideTablet = maxWidth >= 840.dp
        val calendarCard: @Composable () -> Unit = {
          GlassCard(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("calendar_surface_card"),
            cornerRadius = 26.dp,
            borderAccentStart = IceCyan.copy(alpha = 0.65f),
            borderAccentEnd = PrismaticViolet.copy(alpha = 0.55f),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              // Mode Toggle + Period Arrows
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                GlassBubbleButton(
                  icon = Icons.Rounded.ChevronLeft,
                  contentDescription = "Previous",
                  onClick = { shiftPeriod(-1) },
                  size = 48.dp,
                  tint = TextPrimary,
                  accentStart = GlassLowerDepth,
                  accentEnd = IceCyan.copy(alpha = 0.35f),
                  modifier = Modifier.testTag("calendar_prev_button"),
                )
                Text(
                  text = periodTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                GlassBubbleButton(
                  icon = Icons.Rounded.ChevronRight,
                  contentDescription = "Next",
                  onClick = { shiftPeriod(1) },
                  size = 48.dp,
                  tint = TextPrimary,
                  accentStart = GlassLowerDepth,
                  accentEnd = IceCyan.copy(alpha = 0.35f),
                  modifier = Modifier.testTag("calendar_next_button"),
                )
              }

              GlassSegmentedToggle(
                options = CalendarDisplayMode.entries.map { it.label },
                selectedIndex = CalendarDisplayMode.entries.indexOf(displayMode),
                onSelect = { idx -> displayMode = CalendarDisplayMode.entries[idx] },
                soundCue = KronoSoundCue.TOGGLE,
                modifier = Modifier.fillMaxWidth().testTag("calendar_mode_toggle"),
              )

              // Weekday Headers
              Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dow ->
                  Text(
                    text = dow,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              val cells = if (displayMode == CalendarDisplayMode.MONTH) monthCells else weekCells
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cells.chunked(7).forEach { weekRow ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    weekRow.forEach { cell ->
                      val count = calendarFilesByDay[cell.dayStartMs]?.size ?: 0
                      val isSelected = cell.dayStartMs == selectedDayMs
                      val isToday = cell.dayStartMs == todayStartMs
                      val hasFiles = count > 0
                      val pillShape = RoundedCornerShape(14.dp)

                      Box(
                        modifier =
                          Modifier.weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .drawBehind {
                              val cr = 14.dp.toPx()
                              if (isSelected || hasFiles || isToday) {
                                drawRoundRect(
                                  color = (if (isSelected) IceCyan else GlassShadowDeep).copy(alpha = if (isSelected) 0.28f else 0.20f),
                                  topLeft = Offset(0.5.dp.toPx(), 2.5.dp.toPx()),
                                  size = size,
                                  cornerRadius = CornerRadius(cr, cr),
                                )
                              }
                            }
                            .clip(pillShape)
                            .then(
                              when {
                                isSelected ->
                                  Modifier.background(
                                    Brush.linearGradient(listOf(IceCyan, DeepSapphire))
                                  ).drawBehind {
                                    val cr = 14.dp.toPx()
                                    drawRoundRect(
                                      brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)),
                                      size = Size(size.width, size.height * 0.45f),
                                      cornerRadius = CornerRadius(cr, cr),
                                    )
                                  }.border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.72f), DeepSapphire)), pillShape)
                                hasFiles ->
                                  Modifier.background(
                                    Brush.linearGradient(listOf(Color.White, GlassSurfaceBase, LiquidEmerald.copy(alpha = 0.14f)))
                                  ).border(
                                    1.dp,
                                    Brush.linearGradient(listOf(Color.White, LiquidEmerald.copy(alpha = 0.55f))),
                                    pillShape,
                                  )
                                isToday ->
                                  Modifier.background(
                                    Brush.linearGradient(listOf(Color.White, GlassSurfaceBase))
                                  ).border(1.2.dp, IceCyan, pillShape)
                                cell.inFocusedMonth ->
                                  Modifier.background(ClayRecessedWell.copy(alpha = 0.52f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.65f), pillShape)
                                else ->
                                  Modifier.background(ClayRecessedWell.copy(alpha = 0.28f))
                              }
                            )
                            .clickable {
                              selectedDayMs = cell.dayStartMs
                              val c = Calendar.getInstance().apply { timeInMillis = cell.dayStartMs }
                              focusedYear = c.get(Calendar.YEAR)
                              focusedMonth = c.get(Calendar.MONTH)
                            }
                            .testTag("calendar_day_${cell.dayStartMs}"),
                        contentAlignment = Alignment.Center,
                      ) {
                        Column(
                          horizontalAlignment = Alignment.CenterHorizontally,
                          verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                          Text(
                            text = cell.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color =
                              when {
                                isSelected -> Color.White
                                !cell.inFocusedMonth -> TextMuted.copy(alpha = 0.55f)
                                else -> TextPrimary
                              },
                            fontWeight = if (isSelected || hasFiles || isToday) FontWeight.Bold else FontWeight.Medium,
                          )
                          if (hasFiles) {
                            Box(
                              modifier =
                                Modifier.clip(CircleShape)
                                  .background(if (isSelected) Color.White.copy(alpha = 0.30f) else LiquidEmerald.copy(alpha = 0.85f))
                                  .padding(horizontal = 5.dp, vertical = 0.5.dp),
                              contentAlignment = Alignment.Center,
                            ) {
                              Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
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
        }

        val filesListPane: @Composable (Modifier) -> Unit = { paneMod ->
          Column(modifier = paneMod) {
            // Selected Date Header + Select All Bar
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = selectedDateTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = TextPrimary,
                )
                Text(
                  text =
                    if (filesForSelectedDate.isEmpty()) "No indexed files on this date"
                    else if (filesForSelectedDate.size == 1) "1 file"
                    else "${filesForSelectedDate.size} files",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
              if (selectMode && filesForSelectedDate.isNotEmpty()) {
                val allSelected = selectedPaths.size == filesForSelectedDate.size
                GlassChip(
                  label = if (allSelected) "Deselect All" else "Select All",
                  selected = allSelected,
                  onClick = {
                    selectedPaths =
                      if (allSelected) emptySet()
                      else filesForSelectedDate.mapTo(HashSet()) { it.absolutePath }
                  },
                  accentColor = IceCyan,
                  leadingIcon = if (allSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                  modifier = Modifier.testTag("calendar_select_all_button"),
                )
              } else if (filesForSelectedDate.isNotEmpty()) {
                LiquidGlassBadgePill(
                  text = "${filesForSelectedDate.size} items",
                  accent = IceCyan,
                )
              }
            }

            if (filesForSelectedDate.isEmpty()) {
              Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
                contentAlignment = Alignment.TopCenter,
              ) {
                GlassCard(
                  modifier = Modifier.fillMaxWidth().testTag("calendar_empty_day"),
                  cornerRadius = 22.dp,
                  borderAccentStart = GlassBorderCyan,
                  borderAccentEnd = NeonViolet,
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = "Quiet Day on $selectedDateTitle",
                      style = MaterialTheme.typography.titleSmall,
                      color = TextPrimary,
                    )
                    Text(
                      text = "Dates with green badges contain files. Tap any highlighted day or jump to Today.",
                      style = MaterialTheme.typography.bodySmall,
                      color = TextSecondary,
                      textAlign = TextAlign.Center,
                    )
                  }
                }
              }
            } else if (isGridView) {
              LazyVerticalGrid(
                state = dateGridState,
                columns = GridCells.Adaptive(minSize = 114.dp),
                modifier = Modifier.fillMaxSize().testTag("calendar_files_grid"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(filesForSelectedDate, key = { "cal_grid_${it.id}" }) { item ->
                  FileGlassGridTile(
                    item = item,
                    selectMode = selectMode,
                    isSelected = item.absolutePath in selectedPaths,
                    isPinned = item.absolutePath in pinnedPaths,
                    onClick = {
                      if (selectMode) {
                        selectedPaths =
                          if (item.absolutePath in selectedPaths) selectedPaths - item.absolutePath
                          else selectedPaths + item.absolutePath
                      } else {
                        onOpenFile(item)
                      }
                    },
                    onTogglePin = { onTogglePin(item) },
                    onRename = { renameTarget = item },
                    onMove = { moveTarget = item },
                    onCopy = { copyTarget = item },
                    onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                    onExtract = { onExtractArchive(item) },
                    onLockToVault = { onLockToVault(item) },
                    onShare = { onShareFiles(listOf(item)) },
                    onMoveToTrash = { onMoveToTrash(listOf(item)) },
                    onDelete = { deleteTargets = listOf(item) },
                    onGlance = { onGlanceItem(item) },
                    onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                    onQueueIntent = { onQueueIntent(listOf(item)) },
                  )
                }
              }
            } else {
              LazyColumn(
                state = dateListState,
                modifier = Modifier.fillMaxSize().testTag("calendar_files_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(filesForSelectedDate, key = { "cal_row_${it.id}" }) { item ->
                  FileGlassRow(
                    item = item,
                    selectMode = selectMode,
                    isSelected = item.absolutePath in selectedPaths,
                    isPinned = item.absolutePath in pinnedPaths,
                    onClick = {
                      if (selectMode) {
                        selectedPaths =
                          if (item.absolutePath in selectedPaths) selectedPaths - item.absolutePath
                          else selectedPaths + item.absolutePath
                      } else {
                        onOpenFile(item)
                      }
                    },
                    onTogglePin = { onTogglePin(item) },
                    onRename = { renameTarget = item },
                    onMove = { moveTarget = item },
                    onCopy = { copyTarget = item },
                    onCompress = { onCompressItems(listOf(item), "${item.name}_Archive.zip") },
                    onExtract = { onExtractArchive(item) },
                    onLockToVault = { onLockToVault(item) },
                    onShare = { onShareFiles(listOf(item)) },
                    onMoveToTrash = { onMoveToTrash(listOf(item)) },
                    onDelete = { deleteTargets = listOf(item) },
                    onGlance = { onGlanceItem(item) },
                    onStageToSafeDrop = { onStageToSafeDrop(listOf(item)) },
                    onQueueIntent = { onQueueIntent(listOf(item)) },
                    modifier = Modifier.testTag("calendar_file_${item.id}"),
                  )
                }
              }
            }
          }
        }

        if (isWideTablet) {
          Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(0.45f).fillMaxHeight()) { calendarCard() }
            filesListPane(Modifier.weight(0.55f).fillMaxHeight())
          }
        } else {
          Column(modifier = Modifier.fillMaxSize()) {
            calendarCard()
            Spacer(Modifier.height(8.dp))
            filesListPane(Modifier.weight(1f).fillMaxWidth())
          }
        }
      }
    }

    // Floating Batch Action Bar when items selected
    if (selectMode && selectedPaths.isNotEmpty()) {
      val selectedItems = filesForSelectedDate.filter { it.absolutePath in selectedPaths }
      GlassCard(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = if (hasBottomBar) 108.dp else 20.dp)
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .testTag("calendar_batch_bar"),
        cornerRadius = 22.dp,
        borderAccentStart = IceCyan,
        borderAccentEnd = WarmGold,
        fillAlphaTop = 0.28f,
        fillAlphaBottom = 0.16f,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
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
          GlassBubbleButton(
            icon = Icons.Rounded.Share,
            contentDescription = "Share Selected",
            onClick = { onShareFiles(selectedItems) },
            tint = IceCyan,
            size = 48.dp,
          )
          GlassBubbleButton(
            icon = Icons.Rounded.MoveToInbox,
            contentDescription = "Stage in Safe Drop",
            onClick = {
              onStageToSafeDrop(selectedItems)
              selectMode = false
              selectedPaths = emptySet()
            },
            tint = LiquidEmerald,
            size = 48.dp,
          )
          GlassBubbleButton(
            icon = Icons.Rounded.Bolt,
            contentDescription = "Queue Next Action",
            onClick = {
              onQueueIntent(selectedItems)
              selectMode = false
              selectedPaths = emptySet()
            },
            tint = MoltenAmber,
            size = 48.dp,
          )
          GlassBubbleButton(
            icon = Icons.Rounded.FolderZip,
            contentDescription = "Compress Selected",
            onClick = {
              onCompressItems(selectedItems, "Krono_Date_${System.currentTimeMillis() % 1000}.zip")
              selectMode = false
              selectedPaths = emptySet()
            },
            tint = WarmAmber,
            size = 48.dp,
          )
          GlassBubbleButton(
            icon = Icons.Rounded.Lock,
            contentDescription = "Lock Selected to Vault",
            onClick = {
              onLockMultipleToVault(selectedItems)
              selectMode = false
              selectedPaths = emptySet()
            },
            tint = NeonViolet,
            size = 48.dp,
          )
          GlassBubbleButton(
            icon = Icons.Rounded.DeleteSweep,
            contentDescription = "Move Selected to Trash",
            onClick = {
              onMoveToTrash(selectedItems)
              selectMode = false
              selectedPaths = emptySet()
            },
            tint = MoltenAmber,
            size = 48.dp,
            soundCue = KronoSoundCue.DESTRUCTIVE,
          )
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
      folders = allFolders,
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
      folders = allFolders,
      isUsingDeviceStorage = isUsingDeviceStorage,
      hasMediaFallbackAccess = hasMediaFallbackAccess,
      onSelectFolder = { folderRel ->
        copyTarget = null
        onCopyFile(target, folderRel)
      },
      onDismiss = { copyTarget = null },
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
