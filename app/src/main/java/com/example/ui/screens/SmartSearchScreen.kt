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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.local.FileTagNoteEntity
import com.example.data.local.SearchHistoryEntity
import com.example.model.KronoFileItem
import com.example.model.SearchDateFilter
import com.example.model.SearchScope
import com.example.model.SearchSizeFilter
import com.example.model.SearchSpecialFilter
import com.example.model.SearchTypeFilter
import com.example.model.TagPreset
import com.example.ui.components.FileThumbnailOrIcon
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassConfirmDialog
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassBadgePill
import com.example.ui.components.LiquidGlassCheckboxOrb
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.colorForTagLabel
import com.example.ui.icons.rounded.Bolt
import com.example.ui.icons.rounded.Checklist
import com.example.ui.icons.rounded.FilterList
import com.example.ui.icons.rounded.History
import com.example.ui.icons.rounded.Label
import com.example.ui.icons.rounded.MoveToInbox
import com.example.ui.icons.rounded.SearchOff
import com.example.ui.icons.rounded.Visibility
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.DeepSapphire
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
import com.example.viewmodel.SearchUiState

@Composable
fun SmartSearchScreen(
  searchState: SearchUiState,
  results: List<KronoFileItem>,
  recentSearches: List<SearchHistoryEntity>,
  currentFolderRel: String,
  onQueryChange: (String) -> Unit,
  onCommitQuery: (String) -> Unit,
  onClearHistory: () -> Unit,
  onSelectType: (SearchTypeFilter) -> Unit,
  onSelectSize: (SearchSizeFilter) -> Unit,
  onSelectDate: (SearchDateFilter) -> Unit,
  onSelectScope: (SearchScope) -> Unit,
  onOpenFile: (KronoFileItem) -> Unit,
  onShareFiles: (List<KronoFileItem>) -> Unit = {},
  onLockFilesToVault: (List<KronoFileItem>) -> Unit = {},
  onMoveToTrash: (List<KronoFileItem>) -> Unit = {},
  hasBottomBar: Boolean = true,
  onSelectSpecialFilter: (SearchSpecialFilter) -> Unit = {},
  fileTagNotes: Map<String, FileTagNoteEntity> = emptyMap(),
  onSelectTagFilter: (String?) -> Unit = {},
  onGlanceItem: (KronoFileItem) -> Unit = {},
  onStageToSafeDrop: (List<KronoFileItem>) -> Unit = {},
  onQueueIntent: (List<KronoFileItem>) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var selectMode by remember { mutableStateOf(false) }
  var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
  var showBatchTrashConfirm by remember { mutableStateOf(false) }

  val selectableResults = remember(results) { results.filter { !it.isDirectory } }

  LaunchedEffect(selectableResults) {
    if (selectableResults.isEmpty()) {
      selectMode = false
      selectedPaths = emptySet()
    } else {
      val valid = selectableResults.mapTo(HashSet()) { it.absolutePath }
      val pruned = selectedPaths.intersect(valid)
      if (pruned.size != selectedPaths.size) selectedPaths = pruned
    }
  }

  BackHandler(enabled = selectMode) {
    selectMode = false
    selectedPaths = emptySet()
  }

  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  Box(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .widthIn(max = 980.dp)
          .align(Alignment.TopCenter)
          .padding(top = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Title & Deterministic Offline Badge + Select Mode Toggle
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Smart Search",
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "100% OFFLINE",
          style = MaterialTheme.typography.labelSmall,
          color = ActiveAccentCyan,
        )
        if (selectableResults.isNotEmpty()) {
          GlassBubbleButton(
            icon = Icons.Rounded.Checklist,
            contentDescription = if (selectMode) "Exit Selection Mode" else "Select Search Results",
            onClick = {
              selectMode = !selectMode
              if (!selectMode) selectedPaths = emptySet()
            },
            isActive = selectMode,
            tint = if (selectMode) Color.White else IceCyan,
            accentStart = PrismaticViolet,
            accentEnd = IceCyan,
            soundCue = KronoSoundCue.TOGGLE,
            modifier = Modifier.testTag("search_select_mode_button"),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 1. Prominent Claymorphism Search Input Bar
      GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        cornerRadius = 24.dp,
        borderAccentStart = NeonCyan.copy(alpha = 0.58f),
        borderAccentEnd = NeonViolet.copy(alpha = 0.48f),
        fillAlphaTop = 0.18f,
        fillAlphaBottom = 0.08f,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassIconOrb(
            icon = Icons.Rounded.Search,
            contentDescription = "Search",
            accent = IceCyan,
            secondaryAccent = DeepSapphire,
            boxSize = 38.dp,
            iconSize = 20.dp,
            cornerRadius = 13.dp,
          )
          Box(
            modifier =
              Modifier.weight(1f)
                .padding(start = 10.dp, end = 6.dp)
                .background(
                  color = com.example.ui.theme.ClayRecessedWell.copy(alpha = 0.65f),
                  shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                )
                .border(
                  width = 1.dp,
                  color = com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.24f),
                  shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (searchState.query.isEmpty()) {
              Text(
                text = "Search filenames, extensions (.pdf, .js, .wav)...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            BasicTextField(
              value = searchState.query,
              onValueChange = onQueryChange,
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
              cursorBrush = SolidColor(IceCyan),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(onSearch = { onCommitQuery(searchState.query) }),
              modifier = Modifier.fillMaxWidth().testTag("smart_search_input"),
            )
          }
          if (searchState.query.isNotEmpty()) {
            GlassBubbleButton(
              icon = Icons.Rounded.Close,
              contentDescription = "Clear search",
              onClick = { onQueryChange("") },
              size = 48.dp,
              iconSize = 18.dp,
              tint = TextPrimary,
              accentStart = PrismaticViolet,
              accentEnd = IceCyan,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 2. Smart Filter Chips (Type / Size / Date / Scope)
      LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(SearchTypeFilter.entries, key = { "type_${it.name}" }) { filter ->
          GlassChip(
            label = filter.label,
            selected = searchState.typeFilter == filter,
            onClick = { onSelectType(filter) },
            accentColor = NeonCyan,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(SearchSizeFilter.entries, key = { "size_${it.name}" }) { sizeFilter ->
          GlassChip(
            label = sizeFilter.label,
            selected = searchState.sizeFilter == sizeFilter,
            onClick = { onSelectSize(sizeFilter) },
            accentColor = WarmAmber,
          )
        }
        items(SearchDateFilter.entries, key = { "date_${it.name}" }) { dateFilter ->
          GlassChip(
            label = dateFilter.label,
            selected = searchState.dateFilter == dateFilter,
            onClick = { onSelectDate(dateFilter) },
            accentColor = NeonViolet,
          )
        }
        item {
          val inFolderScope = searchState.scope == SearchScope.CURRENT_FOLDER
          val folderLabel =
            if (currentFolderRel.isBlank()) "Scope: Root"
            else "Folder: ${currentFolderRel.substringAfterLast('/')}"
          GlassChip(
            label = if (inFolderScope) folderLabel else "Entire Storage",
            selected = inFolderScope,
            onClick = {
              onSelectScope(
                if (inFolderScope) SearchScope.ENTIRE_STORAGE else SearchScope.CURRENT_FOLDER
              )
            },
            accentColor = NeonCyan,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // 2B. Offline Smart Finder Special Filters (0-Byte Empty / Duplicate Candidates)
      LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("smart_finder_filters"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(SearchSpecialFilter.entries, key = { "special_${it.name}" }) { special ->
          GlassChip(
            label = special.label,
            selected = searchState.specialFilter == special,
            onClick = { onSelectSpecialFilter(special) },
            accentColor =
              when (special) {
                SearchSpecialFilter.NONE -> IceCyan
                SearchSpecialFilter.ZERO_BYTE -> MoltenAmber
                SearchSpecialFilter.DUPLICATE_CANDIDATES -> LiquidEmerald
              },
            leadingIcon = Icons.Rounded.FilterList,
            modifier = Modifier.testTag("smart_finder_${special.name}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      val availableTags =
        remember(fileTagNotes) {
          val presetLabels = TagPreset.entries.map { it.label }
          val customLabels =
            fileTagNotes.values.map { it.tagLabel.trim() }.filter { it.isNotBlank() }
          (presetLabels + customLabels).distinctBy { it.lowercase() }
        }
      LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("search_tag_filters"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item {
          GlassChip(
            label = "All Tags",
            selected = searchState.tagFilter == null,
            onClick = { onSelectTagFilter(null) },
            accentColor = IceCyan,
            modifier = Modifier.testTag("search_tag_all"),
          )
        }
        items(availableTags, key = { "tag_$it" }) { tag ->
          val active = searchState.tagFilter?.equals(tag, ignoreCase = true) == true
          GlassChip(
            label = tag,
            selected = active,
            onClick = { onSelectTagFilter(if (active) null else tag) },
            accentColor = colorForTagLabel(tag),
            leadingIcon = Icons.Rounded.Label,
            modifier = Modifier.testTag("search_tag_$tag"),
          )
        }
      }

      if (selectMode && selectableResults.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        GlassCard(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("search_select_toolbar"),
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
              text = "${selectedPaths.size} selected",
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            GlassChip(
              label = "Select All",
              selected = true,
              onClick = { selectedPaths = selectableResults.mapTo(HashSet()) { it.absolutePath } },
              accentColor = IceCyan,
              modifier = Modifier.testTag("search_select_all_button"),
            )
            if (selectedPaths.isNotEmpty()) {
              GlassChip(
                label = "Deselect All",
                selected = false,
                onClick = { selectedPaths = emptySet() },
                accentColor = PrismaticViolet,
                modifier = Modifier.testTag("search_deselect_all_button"),
              )
            }
            GlassChip(
              label = "Done",
              selected = false,
              onClick = {
                selectMode = false
                selectedPaths = emptySet()
              },
              accentColor = WarmGold,
              soundCue = KronoSoundCue.BACK,
              modifier = Modifier.testTag("search_select_done_button"),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 3. Recent Searches + 4. Search Results List
      val extraBatchClearance = if (selectMode && selectedPaths.isNotEmpty()) 84.dp else 0.dp
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = navBottom + (if (hasBottomBar) 140.dp else 28.dp) + extraBatchClearance,
          ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (recentSearches.isNotEmpty() && searchState.query.isBlank()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Recent Searches", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                LiquidGlassFrostedButton(
                  onClick = onClearHistory,
                  contentColor = WarmAmber,
                ) {
                  Text("Clear History", color = WarmAmber)
                }
              }
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recentSearches, key = { it.query }) { entry ->
                  GlassChip(
                    label = entry.query,
                    selected = false,
                    leadingIcon = Icons.Rounded.History,
                    onClick = { onQueryChange(entry.query) },
                    accentColor = NeonCyan,
                  )
                }
              }
            }
          }
        }

        item {
          Text(
            text = "${results.size} matching file(s)",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
          )
        }

        if (results.isEmpty()) {
          item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SearchOff,
                  contentDescription = null,
                  tint = NeonCyan,
                  modifier = Modifier.size(36.dp),
                )
                Text("No exact matches found", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                  "Adjust filters or try another filename, extension, or folder keyword.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }
          }
        } else {
          items(results, key = { it.id }) { item ->
            val isSelected = item.absolutePath in selectedPaths
            SearchResultCard(
              item = item,
              query = searchState.query,
              tagNote = fileTagNotes[item.absolutePath],
              selectMode = selectMode && !item.isDirectory,
              selected = isSelected,
              onGlance = { onGlanceItem(item) },
              onClick = {
                if (selectMode && !item.isDirectory) {
                  selectedPaths =
                    if (isSelected) selectedPaths - item.absolutePath
                    else selectedPaths + item.absolutePath
                } else {
                  if (searchState.query.isNotBlank()) onCommitQuery(searchState.query)
                  onOpenFile(item)
                }
              },
            )
          }
        }
      }
    }

    if (selectMode && selectedPaths.isNotEmpty()) {
      val selectedItems =
        remember(selectableResults, selectedPaths) {
          selectableResults.filter { it.absolutePath in selectedPaths }
        }
      GlassCard(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .padding(
              start = 16.dp,
              end = 16.dp,
              bottom = navBottom + if (hasBottomBar) 96.dp else 18.dp,
            )
            .testTag("search_batch_bar"),
        cornerRadius = 26.dp,
        borderAccentStart = IceCyan.copy(alpha = 0.65f),
        borderAccentEnd = PrismaticViolet.copy(alpha = 0.55f),
        fillAlphaTop = 0.24f,
        fillAlphaBottom = 0.14f,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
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
            modifier = Modifier.testTag("search_batch_safe_drop"),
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
            modifier = Modifier.testTag("search_batch_queue"),
          )
          LiquidGlassFrostedButton(
            onClick = {
              onShareFiles(selectedItems)
              selectMode = false
              selectedPaths = emptySet()
            },
            contentColor = IceCyan,
            modifier = Modifier.weight(1f).testTag("search_batch_share"),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Share", maxLines = 1)
          }
          LiquidGlassActionButton(
            onClick = {
              onLockFilesToVault(selectedItems)
              selectMode = false
              selectedPaths = emptySet()
            },
            accentStart = PrismaticViolet,
            accentEnd = DeepSapphire,
            modifier = Modifier.weight(1f).testTag("search_batch_vault"),
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Vault", fontWeight = FontWeight.Bold, maxLines = 1)
          }
          LiquidGlassActionButton(
            onClick = { showBatchTrashConfirm = true },
            accentStart = NeonRed,
            accentEnd = MoltenAmber,
            soundCue = KronoSoundCue.DESTRUCTIVE,
            modifier = Modifier.weight(1f).testTag("search_batch_trash"),
          ) {
            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Trash", fontWeight = FontWeight.Bold, maxLines = 1)
          }
        }
      }
    }
  }

  if (showBatchTrashConfirm) {
    val selectedItems = selectableResults.filter { it.absolutePath in selectedPaths }
    GlassConfirmDialog(
      title = "Move ${selectedItems.size} Item(s) to Trash?",
      message = "Selected files will be moved safely to KronoFiles Trash Bin where you can restore or delete them permanently.",
      confirmLabel = "Move to Trash",
      isDestructive = true,
      onConfirm = {
        showBatchTrashConfirm = false
        onMoveToTrash(selectedItems)
        selectMode = false
        selectedPaths = emptySet()
      },
      onDismiss = { showBatchTrashConfirm = false },
    )
  }
}

@Composable
private fun SearchResultCard(
  item: KronoFileItem,
  query: String,
  tagNote: FileTagNoteEntity? = null,
  selectMode: Boolean,
  selected: Boolean,
  onGlance: () -> Unit = {},
  onClick: () -> Unit,
) {
  val highlightedName =
    remember(item.name, query) {
      val q = query.trim()
      if (q.isEmpty()) {
        buildAnnotatedString { append(item.name) }
      } else {
        val idx = item.name.indexOf(q, ignoreCase = true)
        if (idx < 0) {
          buildAnnotatedString { append(item.name) }
        } else {
          buildAnnotatedString {
            append(item.name.substring(0, idx))
            withStyle(SpanStyle(color = NeonCyan, fontWeight = FontWeight.Bold)) {
              append(item.name.substring(idx, idx + q.length))
            }
            append(item.name.substring(idx + q.length))
          }
        }
      }
    }

  GlassCard(
    modifier = Modifier.fillMaxWidth().testTag("search_result_${item.id}"),
    cornerRadius = 18.dp,
    borderAccentStart = if (selectMode && selected) IceCyan else Color.White.copy(alpha = 0.65f),
    borderAccentEnd = if (selectMode && selected) LiquidEmerald else NeonViolet.copy(alpha = 0.25f),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (selectMode) {
        LiquidGlassCheckboxOrb(
          checked = selected,
          onCheckedChange = { onClick() },
          accent = IceCyan,
          contentDescription = "Select ${item.name}",
          modifier = Modifier.testTag("search_checkbox_${item.id}"),
        )
      }
      FileThumbnailOrIcon(item = item)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = highlightedName,
          style = MaterialTheme.typography.titleSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = item.relativePath,
          style = MaterialTheme.typography.labelSmall,
          color = NeonViolet.copy(alpha = 0.9f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${FormatUtils.formatBytes(item.sizeBytes)} • ${FormatUtils.formatDateShort(item.lastModifiedMs)}",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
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
              )
            }
            if (tagNote.stickyNote.isNotBlank()) {
              Text(
                text = tagNote.stickyNote,
                style = MaterialTheme.typography.labelSmall,
                color = ActiveAccentCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
          }
        }
      }
      if (!selectMode) {
        GlassBubbleButton(
          icon = Icons.Rounded.Visibility,
          contentDescription = "Instant Glance for ${item.name}",
          onClick = onGlance,
          size = 48.dp,
          iconSize = 18.dp,
          tint = IceCyan,
          modifier = Modifier.testTag("search_glance_${item.id}"),
        )
      }
    }
  }
}
