package com.example.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.media.AbLoopHelper
import com.example.media.KronoPlaybackService
import com.example.model.AbLoopState
import com.example.model.AudioTrackItem
import com.example.model.BackgroundVideoSource
import com.example.model.RepeatModeState
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AudioPlayerUiState(
  val queue: List<AudioTrackItem> = emptyList(),
  val currentIndex: Int = 0,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 1L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatModeState = RepeatModeState.OFF,
  val isScrubbingVinyl: Boolean = false,
  val vinylRotationDegrees: Float = 0f,
  val inactivityAlertVisible: Boolean = false,
  val inactivityCountdownSec: Int = 30,
  val sleepTimerMinutes: Int? = null,
  val abLoop: AbLoopState = AbLoopState(),
  val backgroundVideoSource: BackgroundVideoSource? = null,
  val errorMessage: String? = null,
) {
  val currentTrack: AudioTrackItem?
    get() = queue.getOrNull(currentIndex)
}

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var mediaController: MediaController? = null
  @Volatile private var pendingQueueStart: Pair<List<AudioTrackItem>, Int>? = null
  @Volatile private var pendingStartPositionMs: Long = 0L
  @Volatile private var isCleared = false

  private val _audioState = MutableStateFlow(AudioPlayerUiState())
  val audioState: StateFlow<AudioPlayerUiState> = _audioState.asStateFlow()

  private val _inactivityTimeoutEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val inactivityTimeoutEvents: SharedFlow<String> = _inactivityTimeoutEvents.asSharedFlow()

  private var progressJob: Job? = null
  private var inactivityJob: Job? = null
  private var lastInteractionMs: Long = System.currentTimeMillis()
  private var wasPlayingBeforeScrub = false
  private var lastScrubSeekElapsedMs: Long = 0L

  companion object {
    const val INACTIVITY_THRESHOLD_MS = 30L * 60L * 1000L // 30 minutes
  }

  private val playerListener =
    object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        _audioState.update {
          it.copy(
            isPlaying = isPlaying,
            errorMessage = if (isPlaying) null else it.errorMessage,
          )
        }
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val player = mediaController ?: return
        val idx = player.currentMediaItemIndex
        if (idx in _audioState.value.queue.indices) {
          _audioState.update {
            it.copy(
              currentIndex = idx,
              durationMs = (player.duration.takeIf { d -> d > 0 } ?: it.queue[idx].durationMs).coerceAtLeast(1L),
              abLoop = AbLoopState(),
              errorMessage = null,
            )
          }
        }
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        val player = mediaController ?: return
        when (playbackState) {
          Player.STATE_READY -> {
            val dur = player.duration.takeIf { it > 0 } ?: _audioState.value.currentTrack?.durationMs ?: 1L
            _audioState.update { it.copy(durationMs = dur.coerceAtLeast(1L), errorMessage = null) }
          }
          Player.STATE_ENDED -> {
            val dur = player.duration.takeIf { it > 0 } ?: _audioState.value.durationMs
            _audioState.update {
              it.copy(
                isPlaying = false,
                positionMs = dur.coerceAtLeast(1L),
              )
            }
          }
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        val msg =
          error.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Audio codec or container unsupported (${error.errorCodeName})."
        _audioState.update { it.copy(isPlaying = false, errorMessage = msg) }
      }
    }

  init {
    startProgressTicker()
    startInactivityMonitor()
  }

  private fun ensureControllerConnected() {
    if (isCleared || mediaController != null || controllerFuture != null) return
    val app = getApplication<Application>()
    val sessionToken = SessionToken(app, ComponentName(app, KronoPlaybackService::class.java))
    val future = MediaController.Builder(app, sessionToken).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching {
          val controller = future.get()
          if (isCleared) {
            runCatching { controller.release() }
            return@addListener
          }
          mediaController = controller
          controller.addListener(playerListener)
          val pending = pendingQueueStart
          if (pending != null) {
            pendingQueueStart = null
            applyQueueToPlayer(controller, pending.first, pending.second)
          } else if (controller.mediaItemCount > 0) {
            val syncedTracks =
              (0 until controller.mediaItemCount).map { idx ->
                val item = controller.getMediaItemAt(idx)
                val meta = item.mediaMetadata
                AudioTrackItem(
                  path = item.mediaId.ifBlank { item.localConfiguration?.uri?.toString().orEmpty() },
                  title = meta.title?.toString().orEmpty().ifBlank { "Track ${idx + 1}" },
                  artist = meta.artist?.toString().orEmpty().ifBlank { "Local Artist" },
                  album = meta.albumTitle?.toString().orEmpty().ifBlank { "KronoFiles" },
                  durationMs = if (idx == controller.currentMediaItemIndex && controller.duration > 0) controller.duration else 1L,
                  sizeBytes = 0L,
                  waveformPeaks = List(44) { 0.45f },
                  contentUri = item.localConfiguration?.uri?.toString()?.takeIf { it.startsWith("content://") },
                )
              }
            val curIdx = controller.currentMediaItemIndex.coerceIn(0, syncedTracks.lastIndex)
            val repeatUi =
              when (controller.repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                else -> RepeatModeState.OFF
              }
            _audioState.update { cur ->
              cur.copy(
                queue = if (cur.queue.isNotEmpty()) cur.queue else syncedTracks,
                currentIndex = curIdx,
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = (controller.duration.takeIf { it > 0 } ?: syncedTracks[curIdx].durationMs).coerceAtLeast(1L),
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeatUi,
              )
            }
          }
        }.onFailure {
          controllerFuture = null
        }
      },
      ContextCompat.getMainExecutor(app),
    )
  }

  fun startQueue(tracks: List<AudioTrackItem>, startIndex: Int) {
    if (tracks.isEmpty()) return
    val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
    markUserInteraction()
    pendingStartPositionMs = 0L

    _audioState.update {
      it.copy(
        queue = tracks,
        currentIndex = safeIndex,
        durationMs = tracks[safeIndex].durationMs.coerceAtLeast(1L),
        positionMs = 0L,
        isPlaying = true,
        abLoop = AbLoopState(),
        backgroundVideoSource = null,
        errorMessage = null,
      )
    }

    val controller = mediaController
    if (controller != null) {
      applyQueueToPlayer(controller, tracks, safeIndex)
    } else {
      pendingQueueStart = tracks to safeIndex
      ensureControllerConnected()
    }
  }

  fun handoffVideoToBackgroundAudio(
    videoPath: String,
    title: String,
    startPositionMs: Long,
    abLoop: AbLoopState = AbLoopState(),
  ) {
    markUserInteraction()
    val safeStart = startPositionMs.coerceAtLeast(0L)
    pendingStartPositionMs = safeStart
    val videoFile = File(videoPath)
    val track =
      AudioTrackItem(
        path = videoPath,
        title = title.ifBlank { videoFile.nameWithoutExtension.ifBlank { "Video Audio" } },
        artist = "Video Background Audio",
        album = "KronoFiles Video",
        durationMs = 1L,
        sizeBytes = if (videoFile.exists()) videoFile.length() else 0L,
        waveformPeaks = List(44) { idx -> if (idx % 2 == 0) 0.65f else 0.38f },
        contentUri = videoPath.takeIf { it.startsWith("content://") },
      )
    val queue = listOf(track)
    _audioState.update {
      it.copy(
        queue = queue,
        currentIndex = 0,
        positionMs = safeStart,
        durationMs = 1L,
        isPlaying = true,
        abLoop = abLoop,
        backgroundVideoSource = BackgroundVideoSource(videoPath, track.title),
        errorMessage = null,
      )
    }
    val controller = mediaController
    if (controller != null) {
      applyQueueToPlayer(controller, queue, 0)
    } else {
      pendingQueueStart = queue to 0
      ensureControllerConnected()
    }
  }

  fun clearBackgroundVideoSource() {
    _audioState.update { it.copy(backgroundVideoSource = null) }
  }

  fun setAbPointA() {
    markUserInteraction()
    _audioState.update { cur ->
      cur.copy(abLoop = AbLoopHelper.setPointA(cur.abLoop, cur.positionMs, cur.durationMs))
    }
  }

  fun setAbPointB() {
    markUserInteraction()
    _audioState.update { cur ->
      cur.copy(abLoop = AbLoopHelper.setPointB(cur.abLoop, cur.positionMs, cur.durationMs))
    }
  }

  fun toggleAbLoop() {
    markUserInteraction()
    _audioState.update { cur ->
      cur.copy(abLoop = AbLoopHelper.toggleLoop(cur.abLoop))
    }
  }

  fun clearAbLoop() {
    markUserInteraction()
    _audioState.update { cur ->
      cur.copy(abLoop = AbLoopHelper.clear())
    }
  }

  private fun applyQueueToPlayer(player: Player, tracks: List<AudioTrackItem>, safeIndex: Int) {
    val startPos = pendingStartPositionMs.coerceAtLeast(0L)
    pendingStartPositionMs = 0L
    player.stop()
    player.clearMediaItems()
    val mediaItems =
      tracks.map { track ->
        val metadata =
          MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .build()
        val uri =
          when {
            !track.contentUri.isNullOrBlank() -> Uri.parse(track.contentUri)
            track.path.startsWith("content://") -> Uri.parse(track.path)
            else -> Uri.fromFile(File(track.path))
          }
        MediaItem.Builder()
          .setUri(uri)
          .setMediaId(track.path)
          .setMediaMetadata(metadata)
          .build()
      }
    player.setMediaItems(mediaItems, safeIndex, startPos)
    val state = _audioState.value
    player.shuffleModeEnabled = state.shuffleEnabled
    player.repeatMode =
      when (state.repeatMode) {
        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
      }
    player.prepare()
    player.setPlaybackSpeed(1.0f)
    player.play()
  }

  fun retryCurrent() {
    markUserInteraction()
    val state = _audioState.value
    if (state.queue.isEmpty()) return
    _audioState.update { it.copy(errorMessage = null, isPlaying = true) }
    val controller = mediaController
    val targetIdx = state.currentIndex.coerceIn(0, state.queue.lastIndex)
    if (controller != null) {
      applyQueueToPlayer(controller, state.queue, targetIdx)
    } else {
      pendingQueueStart = state.queue to targetIdx
      ensureControllerConnected()
    }
  }

  fun clearError() {
    _audioState.update { it.copy(errorMessage = null) }
  }

  fun selectTrackInQueue(index: Int) {
    if (index !in _audioState.value.queue.indices) return
    markUserInteraction()
    val player = mediaController
    if (player != null) {
      player.seekTo(index, 0L)
      player.setPlaybackSpeed(1.0f)
      player.play()
    } else {
      pendingQueueStart = _audioState.value.queue to index
      ensureControllerConnected()
    }
    _audioState.update {
      it.copy(
        currentIndex = index,
        positionMs = 0L,
        durationMs = it.queue[index].durationMs.coerceAtLeast(1L),
        abLoop = AbLoopState(),
        errorMessage = null,
      )
    }
  }

  fun togglePlayPause() {
    markUserInteraction()
    val player = mediaController
    if (player == null) {
      val state = _audioState.value
      if (state.queue.isNotEmpty()) {
        pendingQueueStart = state.queue to state.currentIndex.coerceIn(0, state.queue.lastIndex)
        ensureControllerConnected()
      }
      return
    }
    if (player.isPlaying) {
      player.pause()
    } else {
      if (player.playbackState == Player.STATE_ENDED) {
        player.seekTo(0L)
      }
      player.setPlaybackSpeed(1.0f)
      player.play()
    }
  }

  fun playNext() {
    markUserInteraction()
    val player = mediaController ?: return
    if (player.hasNextMediaItem()) {
      player.seekToNextMediaItem()
    } else if (_audioState.value.queue.isNotEmpty()) {
      player.seekTo(0, 0L)
    }
    player.play()
  }

  fun playPrevious() {
    markUserInteraction()
    val player = mediaController ?: return
    if (player.currentPosition > 3000L) {
      player.seekTo(0L)
    } else if (player.hasPreviousMediaItem()) {
      player.seekToPreviousMediaItem()
    } else if (_audioState.value.queue.isNotEmpty()) {
      player.seekTo(_audioState.value.queue.lastIndex, 0L)
    }
    player.play()
  }

  fun toggleShuffle() {
    markUserInteraction()
    val next = !_audioState.value.shuffleEnabled
    mediaController?.shuffleModeEnabled = next
    _audioState.update { it.copy(shuffleEnabled = next) }
  }

  fun cycleRepeatMode() {
    markUserInteraction()
    val next =
      when (_audioState.value.repeatMode) {
        RepeatModeState.OFF -> RepeatModeState.ALL
        RepeatModeState.ALL -> RepeatModeState.ONE
        RepeatModeState.ONE -> RepeatModeState.OFF
      }
    mediaController?.repeatMode =
      when (next) {
        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
      }
    _audioState.update { it.copy(repeatMode = next) }
  }

  fun seekTo(positionMs: Long) {
    markUserInteraction()
    val clamped = positionMs.coerceIn(0L, _audioState.value.durationMs.coerceAtLeast(1L))
    mediaController?.seekTo(clamped)
    _audioState.update { it.copy(positionMs = clamped) }
  }

  fun onVinylScrubStart() {
    markUserInteraction()
    val player = mediaController
    wasPlayingBeforeScrub = player?.isPlaying == true || _audioState.value.isPlaying
    if (player?.isPlaying == true) {
      player.pause()
    }
    _audioState.update { it.copy(isScrubbingVinyl = true, isPlaying = false) }
  }

  fun onVinylScrubDelta(angleDeltaDegrees: Float) {
    markUserInteraction()
    val dur = _audioState.value.durationMs.coerceAtLeast(1L)
    val scrubWindowMs = minOf(12_000L, (dur / 2L).coerceAtLeast(4_000L))
    val deltaMs = ((angleDeltaDegrees / 360f) * scrubWindowMs).toLong()
    val nextPos = (_audioState.value.positionMs + deltaMs).coerceIn(0L, dur)
    val now = SystemClock.elapsedRealtime()
    if (now - lastScrubSeekElapsedMs >= 80L) {
      lastScrubSeekElapsedMs = now
      mediaController?.seekTo(nextPos)
    }
    _audioState.update {
      it.copy(
        positionMs = nextPos,
        vinylRotationDegrees = (it.vinylRotationDegrees + angleDeltaDegrees) % 360f,
      )
    }
  }

  fun onVinylScrubEnd() {
    val finalPos = _audioState.value.positionMs
    mediaController?.seekTo(finalPos)
    _audioState.update { it.copy(isScrubbingVinyl = false) }
    if (wasPlayingBeforeScrub) {
      mediaController?.let { player ->
        player.setPlaybackSpeed(1.0f)
        player.play()
      }
    }
  }

  fun markUserInteraction() {
    lastInteractionMs = System.currentTimeMillis()
    if (_audioState.value.inactivityAlertVisible) {
      _audioState.update { it.copy(inactivityAlertVisible = false, inactivityCountdownSec = 30) }
    }
  }

  fun triggerInactivityPromptNow() {
    _audioState.update { it.copy(inactivityAlertVisible = true, inactivityCountdownSec = 30) }
  }

  fun stopPlayback() {
    pendingQueueStart = null
    mediaController?.pause()
    _audioState.update { it.copy(isPlaying = false, inactivityAlertVisible = false, inactivityCountdownSec = 30) }
  }

  private fun startProgressTicker() {
    progressJob?.cancel()
    progressJob =
      viewModelScope.launch {
        while (true) {
          val player = mediaController
          if (player != null && player.isPlaying && !_audioState.value.isScrubbingVinyl) {
            val rawPos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.takeIf { it > 0 } ?: _audioState.value.durationMs
            val loopTarget = AbLoopHelper.resolveLoopSeekMs(rawPos, dur, _audioState.value.abLoop)
            val pos =
              if (loopTarget != null) {
                player.seekTo(loopTarget)
                loopTarget
              } else {
                rawPos
              }
            _audioState.update {
              it.copy(
                positionMs = pos,
                durationMs = dur.coerceAtLeast(1L),
                vinylRotationDegrees = (it.vinylRotationDegrees + 0.55f) % 360f,
              )
            }
            delay(32L)
          } else {
            delay(200L)
          }
        }
      }
  }

  private fun startInactivityMonitor() {
    inactivityJob?.cancel()
    inactivityJob =
      viewModelScope.launch {
        while (true) {
          delay(1000L)
          val state = _audioState.value
          if (state.isPlaying && !state.inactivityAlertVisible) {
            if (System.currentTimeMillis() - lastInteractionMs >= INACTIVITY_THRESHOLD_MS) {
              _audioState.update { it.copy(inactivityAlertVisible = true, inactivityCountdownSec = 30) }
            }
          } else if (state.inactivityAlertVisible) {
            val nextSec = state.inactivityCountdownSec - 1
            if (nextSec <= 0) {
              val trackTitle = state.currentTrack?.title ?: "Audio Playback"
              mediaController?.pause()
              _audioState.update {
                it.copy(
                  inactivityAlertVisible = false,
                  isPlaying = false,
                  inactivityCountdownSec = 30,
                )
              }
              _inactivityTimeoutEvents.tryEmit(trackTitle)
            } else {
              _audioState.update { it.copy(inactivityCountdownSec = nextSec) }
            }
          }
        }
      }
  }

  override fun onCleared() {
    super.onCleared()
    isCleared = true
    pendingQueueStart = null
    progressJob?.cancel()
    inactivityJob?.cancel()
    mediaController?.removeListener(playerListener)
    mediaController = null
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
  }
}
