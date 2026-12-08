package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.example.ui.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import com.example.ui.icons.rounded.ArrowDownward
import com.example.ui.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import com.example.ui.icons.rounded.DragHandle
import com.example.ui.icons.rounded.MusicNote
import com.example.ui.icons.rounded.PushPin
import com.example.ui.icons.rounded.QueueMusic
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.model.AudioTrackItem
import com.example.ui.components.ClayDropdownMenu
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassConfirmDialog
import com.example.ui.components.GlassSegmentedToggle
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassCheckboxOrb
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.clayOutlinedTextFieldColors
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.GlassSurfaceBase
import com.example.ui.theme.IceCyan
import com.example.ui.theme.IndigoGlass
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberDeep
import com.example.ui.theme.WarmGold
import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.style.TextAlign
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun AudioHubScreen(
  allTracks: List<AudioTrackItem>,
  playlists: List<PlaylistEntity>,
  allPlaylistTracks: List<PlaylistTrackEntity>,
  onBack: () -> Unit,
  onPlayTrack: (AudioTrackItem, Long) -> Unit,
  onCreatePlaylist: (String, List<AudioTrackItem>) -> Unit,
  onAddTrackToPlaylist: (Long, AudioTrackItem) -> Unit,
  onReorderPlaylistTracks: (List<PlaylistTrackEntity>, Int, Int) -> Unit,
  onCommitPlaylistOrder: (List<PlaylistTrackEntity>) -> Unit = {},
  onRemoveTrackFromPlaylist: (Long) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  initialPlaylistId: Long = -1L,
  pinnedPaths: Set<String> = emptySet(),
  onTogglePinPlaylist: (PlaylistEntity, Int) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember(initialPlaylistId) { mutableIntStateOf(if (initialPlaylistId > 0L) 1 else 0) } // 0=All Tracks, 1=Playlists
  var activePlaylistId by remember(initialPlaylistId) { mutableStateOf(initialPlaylistId.takeIf { it > 0L }) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  var addToPlaylistTarget by remember { mutableStateOf<AudioTrackItem?>(null) }
  var deletePlaylistTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
  var removeTrackTarget by remember { mutableStateOf<PlaylistTrackEntity?>(null) }

  LaunchedEffect(initialPlaylistId) {
    if (initialPlaylistId > 0L) {
      selectedTab = 1
      activePlaylistId = initialPlaylistId
    }
  }

  BackHandler(enabled = activePlaylistId != null) {
    activePlaylistId = null
  }

  val activePlaylist = playlists.find { it.id == activePlaylistId }
  val activePlaylistTracks =
    remember(allPlaylistTracks, activePlaylistId) {
      allPlaylistTracks.filter { it.playlistId == activePlaylistId }.sortedBy { it.sortOrder }
    }
  val trackCountByPlaylist =
    remember(allPlaylistTracks) {
      allPlaylistTracks.groupingBy { it.playlistId }.eachCount()
    }
  val trackByPath = remember(allTracks) { allTracks.associateBy { it.path } }
  val trackByUri =
    remember(allTracks) {
      allTracks.mapNotNull { t -> t.contentUri?.let { uri -> uri to t } }.toMap()
    }

  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .statusBarsPadding()
        .widthIn(max = 960.dp)
        .padding(top = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Top Header
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      GlassBubbleButton(
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "Back",
        onClick = {
          if (activePlaylistId != null) activePlaylistId = null else onBack()
        },
        accentStart = IceCyan,
        accentEnd = DeepSapphire,
        soundCue = KronoSoundCue.BACK,
        modifier = Modifier.testTag("audio_hub_back"),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = activePlaylist?.name ?: "MP3 & Audio",
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val trackCountText =
          if (activePlaylist != null) {
            val n = activePlaylistTracks.size
            if (n == 1) "1 track" else "$n tracks"
          } else {
            val t = allTracks.size
            val p = playlists.size
            val tStr = if (t == 1) "1 track" else "$t tracks"
            val pStr = if (p == 1) "1 playlist" else "$p playlists"
            "$tStr • $pStr"
          }
        Text(
          text =
            if (activePlaylist != null) "$trackCountText • Drag handle to reorder anywhere"
            else trackCountText,
          style = MaterialTheme.typography.bodySmall,
          color = WarmGold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      GlassChip(
        label = "+ New Playlist",
        selected = true,
        onClick = { showCreatePlaylistDialog = true },
        accentColor = MoltenAmber,
        modifier = Modifier.testTag("audio_new_playlist"),
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (activePlaylist == null) {
      GlassSegmentedToggle(
        options = listOf("All Tracks (${allTracks.size})", "Playlists (${playlists.size})"),
        selectedIndex = selectedTab,
        onSelect = { selectedTab = it },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("audio_hub_tabs"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      if (selectedTab == 0) {
        if (allTracks.isEmpty()) {
          AudioEmptyGlassState(
            icon = Icons.Rounded.MusicNote,
            title = "No Audio Files Indexed",
            subtitle = "Import MP3, WAV, FLAC, AAC, or M4A tracks or grant storage access on Home.",
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            itemsIndexed(allTracks, key = { idx, t -> "${t.path}_$idx" }) { _, track ->
              GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                borderAccentStart = NeonCyan.copy(alpha = 0.42f),
                borderAccentEnd = WarmAmber.copy(alpha = 0.36f),
                onClick = { onPlayTrack(track, -1L) },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  MiniVinylBadge()
                  Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${track.artist} • ${track.album}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                  Text(FormatUtils.formatDuration(track.durationMs), style = MaterialTheme.typography.labelMedium, color = ActiveAccentCyan)
                  if (playlists.isNotEmpty()) {
                    GlassBubbleButton(
                      icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                      contentDescription = "Add to playlist",
                      onClick = { addToPlaylistTarget = track },
                      size = 48.dp,
                      iconSize = 20.dp,
                      tint = WarmGold,
                      accentStart = MoltenAmber,
                      accentEnd = WarmGold,
                    )
                  }
                }
              }
            }
          }
        }
      } else {
        if (playlists.isEmpty()) {
          AudioEmptyGlassState(
            icon = Icons.Rounded.QueueMusic,
            title = "No Custom Playlists Yet",
            subtitle = "Tap + New Playlist above to group and reorder your favorite tracks.",
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            itemsIndexed(playlists, key = { _, p -> p.id }) { _, playlist ->
              val count = trackCountByPlaylist[playlist.id] ?: 0
              val isPinned = "playlist://${playlist.id}" in pinnedPaths
              GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                borderAccentStart = WarmGold.copy(alpha = 0.58f),
                borderAccentEnd = IceCyan.copy(alpha = 0.46f),
                onClick = { activePlaylistId = playlist.id },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  LiquidGlassIconOrb(
                    icon = Icons.Rounded.QueueMusic,
                    contentDescription = null,
                    accent = WarmGold,
                    secondaryAccent = MoltenAmber,
                    boxSize = 48.dp,
                    iconSize = 24.dp,
                    cornerRadius = 15.dp,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(playlist.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                      if (count == 1) "1 track • Custom playback order" else "$count tracks • Custom playback order",
                      style = MaterialTheme.typography.bodySmall,
                      color = TextSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  GlassBubbleButton(
                    icon = Icons.Rounded.PushPin,
                    contentDescription = if (isPinned) "Unpin ${playlist.name}" else "Pin ${playlist.name} to Quick Access",
                    onClick = { onTogglePinPlaylist(playlist, count) },
                    size = 48.dp,
                    iconSize = 19.dp,
                    tint = if (isPinned) WarmGold else TextSecondary,
                    accentStart = if (isPinned) WarmGold else IceCyan.copy(alpha = 0.55f),
                    accentEnd = if (isPinned) MoltenAmber else IndigoGlass,
                    isActive = isPinned,
                    soundCue = KronoSoundCue.TOGGLE,
                    modifier = Modifier.testTag("playlist_pin_${playlist.id}"),
                  )
                  GlassBubbleButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete playlist",
                    onClick = { deletePlaylistTarget = playlist },
                    size = 48.dp,
                    iconSize = 20.dp,
                    tint = NeonRed,
                    accentStart = NeonRed,
                    accentEnd = MoltenAmber,
                    soundCue = KronoSoundCue.DESTRUCTIVE,
                  )
                }
              }
            }
          }
        }
      }
    } else {
      // Active Playlist View with True LazyListState Drag-and-Drop Reordering + Auto-Scroll
      var localOrder by remember(activePlaylistTracks) { mutableStateOf(activePlaylistTracks) }
      var draggedIndex by remember { mutableStateOf<Int?>(null) }
      var dragOffsetY by remember { mutableFloatStateOf(0f) }
      val playlistListState = rememberLazyListState()
      val latestOrder by rememberUpdatedState(localOrder)

      fun stepSwapIfNeeded() {
        val cur = draggedIndex ?: return
        val visible = playlistListState.layoutInfo.visibleItemsInfo
        val curInfo = visible.firstOrNull { it.index == cur } ?: return
        val draggedCenter = curInfo.offset + curInfo.size / 2f + dragOffsetY
        val targetInfo =
          visible.firstOrNull { candidate ->
            if (candidate.index == cur) return@firstOrNull false
            val cTop = candidate.offset.toFloat()
            val cBot = (candidate.offset + candidate.size).toFloat()
            if (candidate.index < cur) draggedCenter < (cTop + cBot) * 0.5f
            else draggedCenter > (cTop + cBot) * 0.5f
          }
        if (targetInfo != null && targetInfo.index in latestOrder.indices) {
          val mutable = latestOrder.toMutableList()
          val moved = mutable.removeAt(cur)
          mutable.add(targetInfo.index, moved)
          localOrder = mutable
          draggedIndex = targetInfo.index
          dragOffsetY += (curInfo.offset - targetInfo.offset).toFloat()
        }
      }

      LaunchedEffect(draggedIndex != null) {
        while (draggedIndex != null) {
          val cur = draggedIndex ?: break
          val layoutInfo = playlistListState.layoutInfo
          val curInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur }
          if (curInfo != null) {
            val topEdge = layoutInfo.viewportStartOffset + 84f
            val botEdge = layoutInfo.viewportEndOffset - 84f
            val curTop = curInfo.offset + dragOffsetY
            val curBot = curTop + curInfo.size
            val scrollDelta =
              when {
                curTop < topEdge -> -14f
                curBot > botEdge -> 14f
                else -> 0f
              }
            if (scrollDelta != 0f) {
              val consumed = playlistListState.scrollBy(scrollDelta)
              if (consumed != 0f) {
                stepSwapIfNeeded()
              }
            }
          }
          delay(16L)
        }
      }

      if (localOrder.isEmpty()) {
        AudioEmptyGlassState(
          icon = Icons.Rounded.QueueMusic,
          title = "Playlist Is Empty",
          subtitle = "Go back to All Tracks and tap the Add to Playlist button on any song.",
        )
      } else {
        LazyColumn(
          state = playlistListState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 36.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          itemsIndexed(localOrder, key = { _, t -> t.id }) { index, pTrack ->
            val isDragging = draggedIndex == index
            val audioTrack =
              trackByPath[pTrack.filePath]
                ?: trackByUri[pTrack.filePath]
                ?: AudioTrackItem(
                  path = pTrack.filePath,
                  title = pTrack.title,
                  artist = pTrack.artist,
                  album = pTrack.album,
                  durationMs = pTrack.durationMs,
                  sizeBytes = 0L,
                  waveformPeaks = List(44) { 0.45f },
                  contentUri = pTrack.filePath.takeIf { it.startsWith("content://") },
                )

            GlassCard(
              modifier =
                Modifier.fillMaxWidth()
                  .zIndex(if (isDragging) 2f else 0f)
                  .graphicsLayer {
                    translationY = if (isDragging) dragOffsetY else 0f
                    scaleX = if (isDragging) 1.02f else 1f
                    scaleY = if (isDragging) 1.02f else 1f
                  },
              cornerRadius = 18.dp,
              borderAccentStart = if (isDragging) WarmAmber else NeonCyan.copy(alpha = 0.45f),
              borderAccentEnd = if (isDragging) NeonCyan else WarmAmber.copy(alpha = 0.35f),
              onClick = { onPlayTrack(audioTrack, activePlaylist.id) },
            ) {
              var showTrackMenu by remember { mutableStateOf(false) }
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                // Immediate Drag Handle (real item bounds + edge auto-scroll; Room persisted on drop)
                Box(
                  modifier =
                    Modifier.size(48.dp)
                      .testTag("playlist_drag_handle_$index")
                      .pointerInput(activePlaylistId, pTrack.id) {
                        detectDragGestures(
                          onDragStart = {
                            draggedIndex = latestOrder.indexOfFirst { it.id == pTrack.id }.takeIf { it >= 0 }
                            dragOffsetY = 0f
                          },
                          onDragEnd = {
                            onCommitPlaylistOrder(latestOrder)
                            draggedIndex = null
                            dragOffsetY = 0f
                          },
                          onDragCancel = {
                            localOrder = activePlaylistTracks
                            draggedIndex = null
                            dragOffsetY = 0f
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetY += dragAmount.y
                            stepSwapIfNeeded()
                          },
                        )
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Drag to reorder track ${index + 1}",
                    tint = if (isDragging) WarmAmber else TextSecondary,
                    modifier = Modifier.size(24.dp),
                  )
                }

                Text(
                  text = "${index + 1}",
                  style = MaterialTheme.typography.labelLarge,
                  color = WarmGold,
                )

                MiniVinylBadge(size = 38.dp)

                Column(modifier = Modifier.weight(1f)) {
                  Text(pTrack.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("${pTrack.artist} • ${FormatUtils.formatDuration(pTrack.durationMs)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Box {
                  GlassBubbleButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "Track actions for ${pTrack.title}",
                    onClick = { showTrackMenu = true },
                    size = 48.dp,
                    iconSize = 20.dp,
                    tint = IceCyan,
                    accentStart = IceCyan.copy(alpha = 0.65f),
                    accentEnd = DeepSapphire,
                    modifier = Modifier.testTag("playlist_track_menu_$index"),
                  )
                  ClayDropdownMenu(
                    expanded = showTrackMenu,
                    onDismissRequest = { showTrackMenu = false },
                    borderAccent = IceCyan,
                  ) {
                    if (index > 0) {
                      DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = IceCyan) },
                        text = { Text("Move Up", color = TextPrimary) },
                        onClick = {
                          showTrackMenu = false
                          onReorderPlaylistTracks(localOrder, index, (index - 1).coerceAtLeast(0))
                        },
                      )
                    }
                    if (index < localOrder.lastIndex) {
                      DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = IceCyan) },
                        text = { Text("Move Down", color = TextPrimary) },
                        onClick = {
                          showTrackMenu = false
                          onReorderPlaylistTracks(localOrder, index, (index + 1).coerceAtMost(localOrder.lastIndex))
                        },
                      )
                    }
                    DropdownMenuItem(
                      leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = NeonRed) },
                      text = { Text("Remove from Playlist", color = NeonRed, fontWeight = FontWeight.SemiBold) },
                      onClick = {
                        showTrackMenu = false
                        removeTrackTarget = pTrack
                      },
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

  if (showCreatePlaylistDialog) {
    CreatePlaylistDialog(
      allTracks = allTracks,
      onCreate = { name, selected ->
        showCreatePlaylistDialog = false
        onCreatePlaylist(name, selected)
      },
      onDismiss = { showCreatePlaylistDialog = false },
    )
  }

  addToPlaylistTarget?.let { track ->
    Dialog(onDismissRequest = { addToPlaylistTarget = null }) {
      GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, fillAlphaTop = 0.24f, fillAlphaBottom = 0.12f) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Add '${track.title}' to Playlist",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            itemsIndexed(playlists, key = { _, p -> p.id }) { _, p ->
              GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 15.dp,
                borderAccentStart = WarmGold.copy(alpha = 0.55f),
                borderAccentEnd = IceCyan.copy(alpha = 0.4f),
                fillAlphaTop = 0.16f,
                fillAlphaBottom = 0.08f,
                onClick = {
                  addToPlaylistTarget = null
                  onAddTrackToPlaylist(p.id, track)
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(p.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                  Icon(Icons.Rounded.Add, contentDescription = null, tint = WarmGold)
                }
              }
            }
          }
          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            LiquidGlassFrostedButton(onClick = { addToPlaylistTarget = null }) {
              Text("Cancel", color = TextPrimary)
            }
          }
        }
      }
    }
  }

  deletePlaylistTarget?.let { playlist ->
    GlassConfirmDialog(
      title = "Delete Playlist?",
      message = "Remove custom playlist '${playlist.name}'? Audio files on storage remain untouched.",
      confirmLabel = "Delete Playlist",
      isDestructive = true,
      onConfirm = {
        deletePlaylistTarget = null
        if (activePlaylistId == playlist.id) activePlaylistId = null
        onDeletePlaylist(playlist.id)
      },
      onDismiss = { deletePlaylistTarget = null },
    )
  }

  removeTrackTarget?.let { pTrack ->
    GlassConfirmDialog(
      title = "Remove Track?",
      message = "Remove '${pTrack.title}' from this playlist? The audio file remains in storage.",
      confirmLabel = "Remove",
      isDestructive = true,
      onConfirm = {
        removeTrackTarget = null
        onRemoveTrackFromPlaylist(pTrack.id)
      },
      onDismiss = { removeTrackTarget = null },
    )
  }
}

@Composable
private fun AudioEmptyGlassState(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
) {
  Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    GlassCard(
      modifier = Modifier.fillMaxWidth(),
      cornerRadius = 24.dp,
      borderAccentStart = IceCyan.copy(alpha = 0.55f),
      borderAccentEnd = WarmGold.copy(alpha = 0.45f),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LiquidGlassIconOrb(
          icon = icon,
          contentDescription = null,
          accent = WarmGold,
          secondaryAccent = IceCyan,
          boxSize = 52.dp,
          iconSize = 26.dp,
        )
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, textAlign = TextAlign.Center)
      }
    }
  }
}

@Composable
fun MiniVinylBadge(size: androidx.compose.ui.unit.Dp = 44.dp) {
  Box(
    modifier = Modifier.size(size),
    contentAlignment = Alignment.Center,
  ) {
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(this.size.width / 2f, this.size.height / 2f)
      val outerR = this.size.minDimension * 0.44f
      // Floating luminous shadow underneath vinyl orb
      drawCircle(
        color = GlassShadowDeep.copy(alpha = 0.56f),
        radius = outerR * 1.05f,
        center = Offset(center.x, center.y + 2.5.dp.toPx()),
      )
      drawCircle(
        brush =
          Brush.linearGradient(
            listOf(IceCyan.copy(alpha = 0.52f), WarmGold.copy(alpha = 0.52f))
          ),
        radius = outerR,
        center = center,
        style = Stroke(width = 4.dp.toPx()),
      )
      drawCircle(
        brush = Brush.linearGradient(listOf(FrostedPearl.copy(alpha = 0.78f), IceCyan, WarmGold)),
        radius = outerR,
        center = center,
        style = Stroke(width = 1.8.dp.toPx()),
      )
      drawCircle(
        brush = Brush.radialGradient(listOf(GlassSurfaceBase, IndigoGlass.copy(alpha = 0.72f))),
        radius = outerR * 0.78f,
        center = center,
      )
      drawCircle(color = WarmAmberDeep.copy(alpha = 0.65f), radius = outerR * 0.34f, center = center)
      drawCircle(color = WarmGold, radius = outerR * 0.14f, center = center)
      // Soft matte clay specular highlight arc across top-left
      drawArc(
        color = FrostedPearl.copy(alpha = 0.48f),
        startAngle = 200f,
        sweepAngle = 80f,
        useCenter = false,
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
        topLeft = Offset(center.x - outerR * 0.88f, center.y - outerR * 0.88f),
        size = Size(outerR * 1.76f, outerR * 1.76f),
      )
    }
  }
}

@Composable
private fun CreatePlaylistDialog(
  allTracks: List<AudioTrackItem>,
  onCreate: (String, List<AudioTrackItem>) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var selectedPaths by remember { mutableStateOf(allTracks.take(2).map { it.path }.toSet()) }

  Dialog(onDismissRequest = onDismiss) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28.dp, fillAlphaTop = 0.22f, fillAlphaBottom = 0.1f) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("New Custom Playlist", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Playlist Name") },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = clayOutlinedTextFieldColors(focusedAccent = WarmGold),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Select Tracks (${selectedPaths.size}/${allTracks.size})",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
          )
          if (allTracks.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              GlassChip(
                label = "Select All",
                selected = selectedPaths.size == allTracks.size,
                onClick = { selectedPaths = allTracks.map { it.path }.toSet() },
                accentColor = IceCyan,
                modifier = Modifier.testTag("playlist_create_select_all"),
              )
              if (selectedPaths.isNotEmpty()) {
                GlassChip(
                  label = "Clear",
                  selected = false,
                  onClick = { selectedPaths = emptySet() },
                  accentColor = WarmGold,
                  modifier = Modifier.testTag("playlist_create_clear"),
                )
              }
            }
          }
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          itemsIndexed(allTracks, key = { idx, t -> "${t.path}_$idx" }) { _, track ->
            val checked = track.path in selectedPaths
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable {
                    selectedPaths = if (checked) selectedPaths - track.path else selectedPaths + track.path
                  }
                  .padding(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              LiquidGlassCheckboxOrb(
                checked = checked,
                onCheckedChange = {
                  selectedPaths = if (checked) selectedPaths - track.path else selectedPaths + track.path
                },
                accent = WarmGold,
              )
              Text(track.title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LiquidGlassFrostedButton(onClick = onDismiss) {
            Text("Cancel", color = TextPrimary)
          }
          LiquidGlassActionButton(
            onClick = {
              val chosen = allTracks.filter { it.path in selectedPaths }
              onCreate(name.ifBlank { "My Playlist" }, chosen)
            },
            accentStart = MoltenAmber,
            accentEnd = WarmGold,
          ) {
            Text("Create", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
