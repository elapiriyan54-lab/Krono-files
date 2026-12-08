package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.automirrored.rounded.OpenInNew
import com.example.ui.icons.rounded.AspectRatio
import com.example.ui.icons.rounded.Bookmark
import com.example.ui.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import com.example.ui.icons.rounded.ErrorOutline
import com.example.ui.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import com.example.ui.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import com.example.ui.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import com.example.ui.icons.rounded.Replay10
import com.example.ui.icons.rounded.ScreenRotation
import com.example.ui.icons.rounded.Speed
import com.example.ui.icons.rounded.Subtitles
import com.example.ui.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.local.MediaBookmarkEntity
import com.example.media.AbLoopHelper
import com.example.media.KronoAudioReactiveMeter
import com.example.media.KronoVideoEngine
import com.example.media.MediaReactiveChannel
import com.example.media.VideoTracksHealth
import com.example.model.AbLoopState
import com.example.ui.components.AbLoopControlBar
import com.example.ui.components.ClayDropdownMenu
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.LiquidWaterTimelineSeekBar
import com.example.ui.components.MediaBookmarksDialog
import com.example.ui.icons.rounded.MusicNote
import com.example.ui.theme.BackdropMid
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.GlassSurfaceBase
import com.example.ui.theme.IceCyan
import com.example.ui.theme.IndigoGlass
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoNotificationHelper
import com.example.util.KronoSoundCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
  videoPath: String,
  onClose: () -> Unit,
  onLogInactivityAlert: (String) -> Unit,
  bookmarks: List<MediaBookmarkEntity> = emptyList(),
  onAddBookmark: (Long, String) -> Unit = { _, _ -> },
  onDeleteBookmark: (Long) -> Unit = {},
  initialStartPositionMs: Long = 0L,
  onMinimizeToBackgroundAudio: (videoPath: String, title: String, positionMs: Long, abLoop: AbLoopState) -> Unit = { _, _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val videoFile = remember(videoPath) { File(videoPath) }
  val videoUri =
    remember(videoPath) {
      if (videoPath.startsWith("content://")) Uri.parse(videoPath) else Uri.fromFile(videoFile)
    }
  val displayTitle by
    produceState(
      initialValue = if (videoPath.startsWith("content://")) "Device Video" else videoFile.name,
      key1 = videoPath,
    ) {
      if (videoPath.startsWith("content://")) {
        value =
          withContext(Dispatchers.IO) {
            runCatching {
              context.contentResolver.query(videoUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                  val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                  if (idx >= 0) c.getString(idx) else null
                } else null
              }
            }.getOrNull() ?: "Device Video"
          }
      }
    }
  BackHandler(onBack = onClose)

  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

  val trackSelector = remember(videoPath) { KronoVideoEngine.createTrackSelector(context) }

  val exoPlayer = remember(videoPath) {
    KronoVideoEngine.createExoPlayer(
      context = context,
      videoUri = videoUri,
      displayTitle = displayTitle,
      trackSelector = trackSelector,
    )
  }

  val videoReactiveLevels by KronoAudioReactiveMeter.videoLevels.collectAsStateWithLifecycle()

  var isPlaying by remember { mutableStateOf(true) }
  var playbackError by remember(videoPath) { mutableStateOf<String?>(null) }
  var tracksHealth by remember(videoPath) { mutableStateOf(VideoTracksHealth()) }
  val hasUnsupportedVideoCodec = tracksHealth.hasUnsupportedVideoCodec
  val hasUnsupportedAudioCodec = tracksHealth.hasUnsupportedAudioCodec
  val unsupportedCodecDetail = tracksHealth.unsupportedDetail
  var externalLauncherNotice by remember(videoPath) { mutableStateOf<String?>(null) }
  var positionMs by remember { mutableLongStateOf(0L) }
  var durationMs by remember { mutableLongStateOf(0L) }
  var controlsVisible by remember { mutableStateOf(true) }
  var controlsInteractionTick by remember { mutableIntStateOf(0) }
  var controlsLocked by remember { mutableStateOf(false) }
  var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
  var playbackSpeed by remember(videoPath) { mutableFloatStateOf(1.0f) }
  var isLandscapeForced by remember { mutableStateOf(false) }
  var showTrackDialog by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }
  var showBookmarksDialog by remember { mutableStateOf(false) }
  var doubleTapSeekBadge by remember { mutableStateOf<String?>(null) }
  var doubleTapSeekTick by remember { mutableIntStateOf(0) }
  var backgroundAudioEnabled by remember(videoPath) { mutableStateOf(false) }
  var abLoop by remember(videoPath) { mutableStateOf(AbLoopState()) }

  LaunchedEffect(videoPath, initialStartPositionMs) {
    if (initialStartPositionMs > 0L) {
      exoPlayer.seekTo(initialStartPositionMs)
      positionMs = initialStartPositionMs
    }
  }

  // Gesture Overlay States
  val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
  var volumeFrac by remember {
    mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol)
  }
  var brightnessFrac by remember {
    val cur = activity?.window?.attributes?.screenBrightness ?: -1f
    val initial =
      if (cur in 0f..1f) cur
      else {
        val sys =
          runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 165)
          }.getOrDefault(165)
        (sys.coerceIn(13, 255) / 255f)
      }
    mutableFloatStateOf(initial)
  }
  var activeGestureHud by remember { mutableStateOf<String?>(null) } // "VOLUME" or "BRIGHTNESS"
  var gestureTick by remember { mutableIntStateOf(0) }
  var isDraggingGesture by remember { mutableStateOf(false) }

  // 30-Min No-Interaction Guard
  var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var showInactivityDialog by remember { mutableStateOf(false) }
  var inactivityCountdown by remember { mutableIntStateOf(30) }

  fun recordInteraction() {
    controlsInteractionTick++
    lastInteractionMs = System.currentTimeMillis()
    if (showInactivityDialog) {
      showInactivityDialog = false
      inactivityCountdown = 30
    }
    activity?.window?.let { win ->
      val lp = win.attributes
      if (lp.screenBrightness in 0f..0.08f) {
        lp.screenBrightness = brightnessFrac
        win.attributes = lp
      }
    }
  }

  val configuration = LocalConfiguration.current
  val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || isLandscapeForced

  val lifecycleOwner = LocalLifecycleOwner.current
  val latestBackgroundAudio by rememberUpdatedState(backgroundAudioEnabled)
  val latestDisplayTitle by rememberUpdatedState(displayTitle)
  val latestVideoPath by rememberUpdatedState(videoPath)
  DisposableEffect(exoPlayer, lifecycleOwner) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
          isPlaying = playing
          if (playing) {
            playbackError = null
          } else {
            KronoAudioReactiveMeter.reset(MediaReactiveChannel.VIDEO)
            if (playbackError == null) {
              controlsVisible = true
            }
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_ENDED) {
            isPlaying = false
            controlsVisible = true
            KronoAudioReactiveMeter.reset(MediaReactiveChannel.VIDEO)
          }
        }

        override fun onTracksChanged(tracks: Tracks) {
          tracksHealth = KronoVideoEngine.inspectTracksHealth(tracks)
          if (tracksHealth.shouldKeepOverlayAccessible) {
            controlsVisible = true
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          isPlaying = false
          controlsVisible = true
          KronoAudioReactiveMeter.reset(MediaReactiveChannel.VIDEO)
          playbackError =
            error.localizedMessage?.takeIf { it.isNotBlank() }
              ?: "Codec or container unsupported (${error.errorCodeName})."
        }
      }
    val lifecycleObserver =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_PAUSE -> {
            if (!latestBackgroundAudio && exoPlayer.isPlaying) {
              exoPlayer.pause()
            }
          }
          Lifecycle.Event.ON_STOP -> {
            if (latestBackgroundAudio && exoPlayer.isPlaying) {
              KronoNotificationHelper.postVideoBackgroundNotification(
                context = context,
                title = latestDisplayTitle,
                videoPath = latestVideoPath,
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
              )
            }
          }
          Lifecycle.Event.ON_RESUME -> {
            KronoNotificationHelper.cancelVideoBackgroundNotification(context)
          }
          else -> Unit
        }
      }
    exoPlayer.addListener(listener)
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
    onDispose {
      KronoNotificationHelper.cancelVideoBackgroundNotification(context)
      KronoAudioReactiveMeter.reset(MediaReactiveChannel.VIDEO)
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      exoPlayer.removeListener(listener)
      exoPlayer.release()
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      activity?.window?.let { win ->
        val lp = win.attributes
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        win.attributes = lp
      }
    }
  }

  // 120ms smooth playback timeline & A-B loop poller
  LaunchedEffect(exoPlayer) {
    while (true) {
      delay(120L)
      val curPos = exoPlayer.currentPosition.coerceAtLeast(0L)
      val curDur = exoPlayer.duration.takeIf { it > 0 } ?: 0L
      positionMs = curPos
      durationMs = curDur
      if (exoPlayer.isPlaying) {
        AbLoopHelper.resolveLoopSeekMs(curPos, curDur, abLoop)?.let { loopTarget ->
          exoPlayer.seekTo(loopTarget)
          positionMs = loopTarget
        }
      }
    }
  }

  // Dedicated 1000ms 30-minute inactivity & 30s countdown guard
  LaunchedEffect(exoPlayer) {
    while (true) {
      delay(1000L)
      if (isPlaying && !showInactivityDialog) {
        if (System.currentTimeMillis() - lastInteractionMs >= 30L * 60L * 1000L) {
          showInactivityDialog = true
          inactivityCountdown = 30
        }
      } else if (showInactivityDialog) {
        inactivityCountdown -= 1
        if (inactivityCountdown <= 0) {
          exoPlayer.pause()
          showInactivityDialog = false
          controlsLocked = true
          // Dim screen for inactivity sleep
          activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = 0.05f
            win.attributes = lp
          }
          onLogInactivityAlert(displayTitle)
        }
      }
    }
  }

  LaunchedEffect(activeGestureHud, gestureTick, isDraggingGesture) {
    if (activeGestureHud != null && !isDraggingGesture) {
      delay(1200L)
      activeGestureHud = null
    }
  }

  LaunchedEffect(doubleTapSeekBadge, doubleTapSeekTick) {
    if (doubleTapSeekBadge != null) {
      delay(750L)
      doubleTapSeekBadge = null
    }
  }

  fun seekRelative(deltaMs: Long) {
    recordInteraction()
    val maxDur = (exoPlayer.duration.takeIf { it > 0L } ?: durationMs).coerceAtLeast(0L)
    val current = exoPlayer.currentPosition.coerceAtLeast(0L)
    val target = KronoVideoEngine.computeSeekTargetMs(current, maxDur, deltaMs)
    exoPlayer.seekTo(target)
    positionMs = target
    doubleTapSeekBadge = if (deltaMs < 0) "-10s" else "+10s"
    doubleTapSeekTick++
  }

  fun cyclePlaybackSpeed() {
    recordInteraction()
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val currentIdx = presets.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.01f }
    val next = presets[(currentIdx + 1) % presets.size]
    playbackSpeed = next
    exoPlayer.setPlaybackSpeed(next)
  }

  fun formatSpeedBadge(speed: Float): String =
    when {
      kotlin.math.abs(speed - 0.5f) < 0.01f -> "0.5x"
      kotlin.math.abs(speed - 0.75f) < 0.01f -> "0.75x"
      kotlin.math.abs(speed - 1.25f) < 0.01f -> "1.25x"
      kotlin.math.abs(speed - 1.5f) < 0.01f -> "1.5x"
      kotlin.math.abs(speed - 2.0f) < 0.01f -> "2.0x"
      else -> "1.0x"
    }

  fun openInExternalPlayer() {
    externalLauncherNotice = null
    val shareUri =
      if (videoPath.startsWith("content://")) {
        videoUri
      } else {
        runCatching {
          FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            videoFile,
          )
        }.getOrDefault(videoUri)
      }
    val mime = KronoVideoEngine.resolveExternalPlayerMime(videoPath, displayTitle)
    val intent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(shareUri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    runCatching {
      context.startActivity(Intent.createChooser(intent, "Open video with"))
    }.onFailure {
      externalLauncherNotice = "No external video player installed on this device."
    }
  }

  // Auto-hide center Play/Pause & HUD controls after 3s of inactivity during active video playback
  LaunchedEffect(
    controlsVisible,
    isPlaying,
    playbackError,
    tracksHealth,
    showTrackDialog,
    showMoreMenu,
    showInactivityDialog,
    showBookmarksDialog,
    controlsInteractionTick,
  ) {
    if (
      controlsVisible &&
      isPlaying &&
      playbackError == null &&
      !tracksHealth.shouldKeepOverlayAccessible &&
      !showTrackDialog &&
      !showMoreMenu &&
      !showInactivityDialog &&
      !showBookmarksDialog
    ) {
      delay(3000L)
      controlsVisible = false
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black),
  ) {
    // Media3 PlayerView
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          player = exoPlayer
          useController = false
          layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
      },
      update = { view ->
        view.resizeMode = resizeMode
        view.keepScreenOn = isPlaying
      },
      modifier = Modifier.fillMaxSize(),
    )

    // Gesture Layer (Tap to toggle HUD, Double-tap left/right = ±10s seek, Left-half Vertical Drag = Volume, Right-half Vertical Drag = Brightness)
    Row(
      modifier =
        Modifier.fillMaxSize()
          .pointerInput(controlsLocked) {
            detectTapGestures(
              onTap = {
                recordInteraction()
                controlsVisible = !controlsVisible
              },
              onDoubleTap = { offset ->
                if (!controlsLocked) {
                  val isLeft = offset.x < size.width / 2f
                  seekRelative(if (isLeft) -10_000L else 10_000L)
                }
              },
            )
          },
    ) {
      // Left Half: Volume Drag (Landscape Only)
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxHeight()
            .pointerInput(controlsLocked, isLandscape) {
              if (!controlsLocked && isLandscape) {
                detectVerticalDragGestures(
                  onDragStart = {
                    isDraggingGesture = true
                    recordInteraction()
                  },
                  onDragEnd = { isDraggingGesture = false },
                  onDragCancel = { isDraggingGesture = false },
                ) { change, dragAmount ->
                  change.consume()
                  recordInteraction()
                  val delta = -dragAmount / (size.height.toFloat().coerceAtLeast(300f))
                  volumeFrac = (volumeFrac + delta).coerceIn(0f, 1f)
                  val targetVol = (volumeFrac * maxVol).roundToInt().coerceIn(0, maxVol)
                  audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                  activeGestureHud = "VOLUME"
                  gestureTick++
                }
              }
            }
      )
      // Right Half: Brightness Drag (Landscape Only)
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxHeight()
            .pointerInput(controlsLocked, isLandscape) {
              if (!controlsLocked && isLandscape) {
                detectVerticalDragGestures(
                  onDragStart = {
                    isDraggingGesture = true
                    recordInteraction()
                  },
                  onDragEnd = { isDraggingGesture = false },
                  onDragCancel = { isDraggingGesture = false },
                ) { change, dragAmount ->
                  change.consume()
                  recordInteraction()
                  val delta = -dragAmount / (size.height.toFloat().coerceAtLeast(300f))
                  brightnessFrac = (brightnessFrac + delta).coerceIn(0.05f, 1f)
                  activity?.window?.let { win ->
                    val lp = win.attributes
                    lp.screenBrightness = brightnessFrac
                    win.attributes = lp
                  }
                  activeGestureHud = "BRIGHTNESS"
                  gestureTick++
                }
              }
            }
      )
    }

    // Vertical Glass Volume / Brightness HUD Overlay
    AnimatedVisibility(
      visible = activeGestureHud != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center),
    ) {
      val isVol = activeGestureHud == "VOLUME"
      val frac = if (isVol) volumeFrac else brightnessFrac
      val accent = if (isVol) NeonCyan else WarmAmber
      GlassCard(
        cornerRadius = 24.dp,
        borderAccentStart = accent,
        borderAccentEnd = NeonViolet,
        fillAlphaTop = 0.24f,
        fillAlphaBottom = 0.12f,
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = if (isVol) Icons.Rounded.VolumeUp else Icons.Rounded.BrightnessHigh,
            contentDescription = activeGestureHud,
            tint = accent,
            modifier = Modifier.size(28.dp),
          )
          Box(
            modifier =
              Modifier.width(14.dp)
                .height(124.dp)
                .clip(RoundedCornerShape(50))
                .background(com.example.ui.theme.ClayRecessedWell)
                .border(1.dp, com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.35f), RoundedCornerShape(50)),
            contentAlignment = Alignment.BottomCenter,
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .fillMaxHeight(frac)
                  .clip(RoundedCornerShape(50))
                  .background(Brush.verticalGradient(listOf(accent, NeonViolet)))
            )
          }
          Text(
            text = "${(frac * 100).toInt()}%",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
          )
        }
      }
    }

    // Double-tap ±10s Seek Pill Feedback
    AnimatedVisibility(
      visible = doubleTapSeekBadge != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center).padding(bottom = 136.dp),
    ) {
      Box(
        modifier =
          Modifier.drawBehind {
            val cr = size.height / 2f
            drawRoundRect(
              color = com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.34f),
              topLeft = Offset(1.dp.toPx(), 4.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(cr, cr),
            )
          }
            .clip(RoundedCornerShape(50))
            .background(
              Brush.linearGradient(
                listOf(Color.White, GlassSurfaceBase, com.example.ui.theme.GlassLowerDepth)
              )
            )
            .border(1.2.dp, Brush.linearGradient(listOf(Color.White, IceCyan.copy(alpha = 0.65f))), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .testTag("video_double_tap_feedback"),
      ) {
        Text(
          text = doubleTapSeekBadge ?: "",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    // Claymorphism Controls Overlay
    AnimatedVisibility(
      visible = controlsVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactTopBar = maxWidth < 560.dp

        // Subtle cool-slate edge veils frame the clay HUD cleanly over bright or dark video frames
        Box(
          modifier =
            Modifier.align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(116.dp)
              .background(
                Brush.verticalGradient(listOf(Color(0x361E293B), Color.Transparent))
              )
        )
        Box(
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .fillMaxWidth()
              .height(142.dp)
              .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color(0x3D1E293B)))
              )
        )

        Box(
          modifier =
            Modifier.fillMaxSize()
              .statusBarsPadding()
              .navigationBarsPadding()
              .padding(16.dp),
        ) {
        // Top Clay Control Bar
        GlassCard(
          modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
          cornerRadius = 24.dp,
          fillAlphaTop = 0.24f,
          fillAlphaBottom = 0.14f,
        ) {
          val resizeLabel =
            when (resizeMode) {
              AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
              AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
              else -> "Fit"
            }
          fun cycleResize() {
            recordInteraction()
            resizeMode =
              when (resizeMode) {
                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
              }
          }
          fun toggleOrientation() {
            recordInteraction()
            isLandscapeForced = !isLandscapeForced
            activity?.requestedOrientation =
              if (isLandscapeForced) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
              else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
          }
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            GlassBubbleButton(
              icon = Icons.Rounded.Close,
              contentDescription = "Close Video",
              onClick = onClose,
              soundCue = KronoSoundCue.BACK,
              modifier = Modifier.testTag("video_close"),
            )
            Text(
              text = displayTitle,
              style = MaterialTheme.typography.titleSmall,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (!controlsLocked) {
              GlassChip(
                label = formatSpeedBadge(playbackSpeed),
                selected = kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f,
                leadingIcon = Icons.Rounded.Speed,
                onClick = ::cyclePlaybackSpeed,
                accentColor = IceCyan,
                modifier = Modifier.testTag("video_speed_button"),
              )
              GlassBubbleButton(
                icon = Icons.Rounded.Bookmark,
                contentDescription = "Timeline Bookmarks (${bookmarks.size})",
                onClick = {
                  recordInteraction()
                  showBookmarksDialog = true
                },
                isActive = bookmarks.isNotEmpty(),
                tint = if (bookmarks.isNotEmpty()) Color.White else IceCyan,
                accentStart = IceCyan,
                accentEnd = NeonViolet,
                modifier = Modifier.testTag("video_bookmarks_button"),
              )
            }
            if (!controlsLocked && !compactTopBar) {
              GlassChip(
                label = if (backgroundAudioEnabled) "Bg On" else "Bg Audio",
                selected = backgroundAudioEnabled,
                leadingIcon = Icons.Rounded.MusicNote,
                onClick = {
                  recordInteraction()
                  backgroundAudioEnabled = !backgroundAudioEnabled
                },
                accentColor = LiquidEmerald,
                modifier = Modifier.testTag("video_bg_audio_toggle"),
              )
              GlassChip(
                label = "Audio Mode",
                selected = false,
                leadingIcon = Icons.Rounded.MusicNote,
                onClick = {
                  val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                  val loop = abLoop
                  exoPlayer.pause()
                  exoPlayer.stop()
                  onMinimizeToBackgroundAudio(videoPath, displayTitle, pos, loop)
                },
                accentColor = WarmGold,
                modifier = Modifier.testTag("video_minimize_audio_button"),
              )
              GlassBubbleButton(
                icon = Icons.Rounded.Subtitles,
                contentDescription = "Subtitle and Audio Tracks",
                onClick = {
                  recordInteraction()
                  showTrackDialog = true
                },
                tint = NeonCyan,
              )
              GlassBubbleButton(
                icon = Icons.Rounded.AspectRatio,
                contentDescription = "Aspect Ratio ($resizeLabel)",
                onClick = ::cycleResize,
                tint = WarmAmber,
                modifier = Modifier.testTag("video_aspect_button"),
              )
              GlassBubbleButton(
                icon = Icons.Rounded.ScreenRotation,
                contentDescription = "Toggle Orientation",
                onClick = ::toggleOrientation,
                tint = NeonViolet,
              )
            }
            if (!controlsLocked && compactTopBar) {
              Box {
                GlassBubbleButton(
                  icon = Icons.Rounded.MoreVert,
                  contentDescription = "Video options",
                  onClick = {
                    recordInteraction()
                    showMoreMenu = true
                  },
                  tint = NeonCyan,
                  modifier = Modifier.testTag("video_more_options"),
                )
                ClayDropdownMenu(
                  expanded = showMoreMenu,
                  onDismissRequest = { showMoreMenu = false },
                  borderAccent = IceCyan,
                ) {
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = if (backgroundAudioEnabled) LiquidEmerald else IceCyan) },
                    text = {
                      Text(
                        if (backgroundAudioEnabled) "Background Audio: ON" else "Background Audio: OFF",
                        color = if (backgroundAudioEnabled) LiquidEmerald else TextPrimary,
                      )
                    },
                    onClick = {
                      showMoreMenu = false
                      recordInteraction()
                      backgroundAudioEnabled = !backgroundAudioEnabled
                    },
                  )
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = WarmGold) },
                    text = { Text("Minimize to Audio Player", color = WarmGold) },
                    onClick = {
                      showMoreMenu = false
                      val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                      val loop = abLoop
                      exoPlayer.pause()
                      exoPlayer.stop()
                      onMinimizeToBackgroundAudio(videoPath, displayTitle, pos, loop)
                    },
                  )
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null, tint = IceCyan) },
                    text = { Text("Speed: ${formatSpeedBadge(playbackSpeed)}", color = TextPrimary) },
                    onClick = {
                      showMoreMenu = false
                      cyclePlaybackSpeed()
                    },
                  )
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = NeonCyan) },
                    text = { Text("Audio & Subtitles", color = TextPrimary) },
                    onClick = {
                      showMoreMenu = false
                      recordInteraction()
                      showTrackDialog = true
                    },
                  )
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = WarmAmber) },
                    text = { Text("Aspect Ratio: $resizeLabel", color = TextPrimary) },
                    onClick = {
                      showMoreMenu = false
                      cycleResize()
                    },
                  )
                  DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = NeonViolet) },
                    text = { Text(if (isLandscape) "Switch to Portrait" else "Switch to Landscape", color = TextPrimary) },
                    onClick = {
                      showMoreMenu = false
                      toggleOrientation()
                    },
                  )
                }
              }
            }
            GlassBubbleButton(
              icon = if (controlsLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
              contentDescription = "Lock Controls",
              onClick = {
                recordInteraction()
                controlsLocked = !controlsLocked
              },
              tint = if (controlsLocked) WarmAmber else TextPrimary,
              isActive = controlsLocked,
              soundCue = KronoSoundCue.TOGGLE,
              modifier = Modifier.testTag("video_lock_toggle"),
            )
          }
        }

        // Center Play/Pause 3D Clay Orb or Codec Fallback Card
        if (playbackError != null) {
          GlassCard(
            modifier =
              Modifier.align(Alignment.Center)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            cornerRadius = 24.dp,
            borderAccentStart = NeonRed,
            borderAccentEnd = WarmGold,
            fillAlphaTop = 0.28f,
            fillAlphaBottom = 0.14f,
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              LiquidGlassIconOrb(
                icon = Icons.Rounded.ErrorOutline,
                contentDescription = "Playback error",
                accent = NeonRed,
                secondaryAccent = MoltenAmber,
                boxSize = 54.dp,
                iconSize = 28.dp,
              )
              Text(
                text = "Unsupported Codec or Container",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center,
              )
              Text(
                text = externalLauncherNotice ?: playbackError ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = if (externalLauncherNotice != null) WarmGold else TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                LiquidGlassFrostedButton(
                  onClick = {
                    recordInteraction()
                    playbackError = null
                    externalLauncherNotice = null
                    exoPlayer.setMediaItem(KronoVideoEngine.buildMediaItem(videoUri, displayTitle))
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                  },
                  contentColor = IceCyan,
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Retry")
                }
                LiquidGlassActionButton(
                  onClick = ::openInExternalPlayer,
                  accentStart = IceCyan,
                  accentEnd = LiquidEmerald,
                  modifier = Modifier.testTag("video_external_fallback"),
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("External Player", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        } else if (!controlsLocked) {
          if (hasUnsupportedVideoCodec || hasUnsupportedAudioCodec || externalLauncherNotice != null) {
            GlassCard(
              modifier =
                Modifier.align(Alignment.TopCenter)
                  .padding(top = 74.dp)
                  .widthIn(max = 520.dp)
                  .fillMaxWidth()
                  .testTag("video_unsupported_codec_banner"),
              cornerRadius = 18.dp,
              borderAccentStart = WarmAmber,
              borderAccentEnd = IceCyan,
              fillAlphaTop = 0.24f,
              fillAlphaBottom = 0.14f,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(20.dp))
                Text(
                  text = externalLauncherNotice ?: unsupportedCodecDetail ?: "Codec unsupported on device",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextPrimary,
                  modifier = Modifier.weight(1f),
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                LiquidGlassActionButton(
                  onClick = ::openInExternalPlayer,
                  accentStart = IceCyan,
                  accentEnd = LiquidEmerald,
                  modifier = Modifier.testTag("video_external_fallback"),
                ) {
                  Text("External", fontWeight = FontWeight.Bold)
                }
              }
            }
          } else if (tracksHealth.isAudioOnlyContainer) {
            GlassCard(
              modifier =
                Modifier.align(Alignment.TopCenter)
                  .padding(top = 74.dp)
                  .widthIn(max = 460.dp)
                  .fillMaxWidth()
                  .testTag("video_audio_only_banner"),
              cornerRadius = 18.dp,
              borderAccentStart = IceCyan,
              borderAccentEnd = LiquidEmerald,
              fillAlphaTop = 0.24f,
              fillAlphaBottom = 0.14f,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = IceCyan, modifier = Modifier.size(20.dp))
                Text(
                  text = "Audio stream in container (${tracksHealth.primaryAudioMime ?: "audio"})",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextPrimary,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          } else if (tracksHealth.isVideoOnlyNoAudio) {
            GlassCard(
              modifier =
                Modifier.align(Alignment.TopCenter)
                  .padding(top = 74.dp)
                  .testTag("video_silent_no_audio_pill"),
              cornerRadius = 50.dp,
              borderAccentStart = WarmGold,
              borderAccentEnd = IceCyan,
              fillAlphaTop = 0.22f,
              fillAlphaBottom = 0.12f,
            ) {
              Text(
                text = "Silent • Video-only (no audio track)",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
              )
            }
          }

          Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
          ) {
            GlassBubbleButton(
              icon = Icons.Rounded.Replay10,
              contentDescription = "Rewind 10 seconds",
              onClick = { seekRelative(-10_000L) },
              size = 58.dp,
              iconSize = 28.dp,
              tint = IceCyan,
              accentStart = IceCyan,
              accentEnd = DeepSapphire,
              soundCue = KronoSoundCue.TAP,
              modifier = Modifier.testTag("video_seek_back_10"),
            )
            GlassBubbleButton(
              icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause Video" else "Play Video",
              onClick = {
                recordInteraction()
                if (exoPlayer.isPlaying) {
                  exoPlayer.pause()
                } else {
                  if (exoPlayer.playbackState == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0L)
                  }
                  exoPlayer.play()
                }
              },
              size = 78.dp,
              iconSize = 36.dp,
              tint = Color.White,
              accentStart = if (isPlaying) MoltenAmber else IceCyan,
              accentEnd = if (isPlaying) IceCyan else WarmGold,
              isActive = true,
              soundCue = KronoSoundCue.TOGGLE,
              modifier = Modifier.testTag("video_play_pause"),
            )
            GlassBubbleButton(
              icon = Icons.Rounded.Forward10,
              contentDescription = "Forward 10 seconds",
              onClick = { seekRelative(10_000L) },
              size = 58.dp,
              iconSize = 28.dp,
              tint = IceCyan,
              accentStart = IceCyan,
              accentEnd = LiquidEmerald,
              soundCue = KronoSoundCue.TAP,
              modifier = Modifier.testTag("video_seek_forward_10"),
            )
          }

          // Bottom Clay Timeline Seekbar & Gesture Hint
          Column(
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 680.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.drawBehind {
                  val cr = size.height / 2f
                  drawRoundRect(
                    color = com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.30f),
                    topLeft = Offset(0.5.dp.toPx(), 2.5.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(cr, cr),
                  )
                }
                  .clip(RoundedCornerShape(50))
                  .background(
                    Brush.linearGradient(
                      listOf(Color.White, GlassSurfaceBase, com.example.ui.theme.GlassLowerDepth)
                    )
                  )
                  .border(1.dp, Brush.linearGradient(listOf(Color.White, com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.25f))), RoundedCornerShape(50))
                  .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
              Text(
                text = if (isLandscape) "Swipe Left: Volume • Right: Brightness" else "Landscape: Swipe Volume & Brightness",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            AbLoopControlBar(
              abLoop = abLoop,
              onSetA = {
                recordInteraction()
                abLoop = AbLoopHelper.setPointA(abLoop, positionMs, durationMs)
              },
              onSetB = {
                recordInteraction()
                abLoop = AbLoopHelper.setPointB(abLoop, positionMs, durationMs)
              },
              onToggleLoop = {
                recordInteraction()
                abLoop = AbLoopHelper.toggleLoop(abLoop)
              },
              onClear = {
                recordInteraction()
                abLoop = AbLoopHelper.clear()
              },
              testTagPrefix = "video",
            )
            LiquidWaterTimelineSeekBar(
              positionMs = positionMs,
              durationMs = durationMs,
              isPlaying = isPlaying,
              reactiveLevels = videoReactiveLevels,
              onSeekTo = { targetMs ->
                recordInteraction()
                if (durationMs > 0L) {
                  exoPlayer.seekTo(targetMs.coerceIn(0L, durationMs))
                  positionMs = targetMs.coerceIn(0L, durationMs)
                }
              },
              testTagPrefix = "video_timeline",
            )
          }
        }
        }
      }
    }

    if (showBookmarksDialog) {
      MediaBookmarksDialog(
        mediaName = displayTitle,
        currentPositionMs = positionMs,
        bookmarks = bookmarks,
        onDismiss = { showBookmarksDialog = false },
        onAddBookmark = onAddBookmark,
        onSeekTo = { targetMs ->
          recordInteraction()
          exoPlayer.seekTo(targetMs.coerceAtLeast(0L))
          positionMs = targetMs.coerceAtLeast(0L)
        },
        onDeleteBookmark = onDeleteBookmark,
      )
    }
  }

  if (showTrackDialog) {
    val tracks = exoPlayer.currentTracks
    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    Dialog(onDismissRequest = { showTrackDialog = false }) {
      GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, fillAlphaTop = 0.24f, fillAlphaBottom = 0.12f) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Audio & Subtitle Tracks", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            item {
              Text("Audio Streams (${audioGroups.sumOf { it.length }})", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
            }
            if (audioGroups.isEmpty()) {
              item {
                Text("No selectable audio streams detected.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
              }
            } else {
              audioGroups.forEachIndexed { gIdx, group ->
                items((0 until group.length).toList(), key = { "audio_${gIdx}_$it" }) { tIdx ->
                  val fmt = group.getTrackFormat(tIdx)
                  val selected = group.isTrackSelected(tIdx)
                  val supported = group.isTrackSupported(tIdx)
                  val label =
                    buildString {
                      append(fmt.label ?: fmt.language?.uppercase() ?: "Track ${gIdx + 1}.${tIdx + 1}")
                      fmt.channelCount.takeIf { it > 0 }?.let { append(" • ${it}ch") }
                      if (!supported) append(" (Unsupported)")
                    }
                  val rowAccent = if (selected) IceCyan else com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.32f)
                  GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderAccentStart = rowAccent,
                    borderAccentEnd = if (selected) DeepSapphire else com.example.ui.theme.GlassLowerDepth,
                    fillAlphaTop = if (selected) 0.42f else 0.12f,
                    fillAlphaBottom = if (selected) 0.24f else 0.06f,
                    elevationShadowAlpha = if (selected) 0.45f else 0.22f,
                    onClick =
                      if (supported) {
                        {
                          exoPlayer.trackSelectionParameters =
                            exoPlayer.trackSelectionParameters
                              .buildUpon()
                              .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                              .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                              .build()
                        }
                      } else null,
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(label, style = MaterialTheme.typography.bodyMedium, color = if (supported) TextPrimary else TextSecondary)
                      if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = IceCyan, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }

            item {
              Spacer(modifier = Modifier.height(4.dp))
              Text("Subtitle Tracks (${textGroups.sumOf { it.length }})", style = MaterialTheme.typography.labelLarge, color = WarmGold)
            }
            item {
              val subDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
                textGroups.none { g -> (0 until g.length).any { g.isTrackSelected(it) } }
              GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                borderAccentStart = if (subDisabled) WarmAmber else com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.32f),
                borderAccentEnd = if (subDisabled) WarmGold else com.example.ui.theme.GlassLowerDepth,
                fillAlphaTop = if (subDisabled) 0.38f else 0.12f,
                fillAlphaBottom = if (subDisabled) 0.20f else 0.06f,
                elevationShadowAlpha = if (subDisabled) 0.45f else 0.22f,
                onClick = {
                  exoPlayer.trackSelectionParameters =
                    exoPlayer.trackSelectionParameters
                      .buildUpon()
                      .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                      .build()
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text("Subtitles Off", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                  if (subDisabled) Icon(Icons.Rounded.Check, contentDescription = "Off", tint = WarmGold, modifier = Modifier.size(18.dp))
                }
              }
            }
            textGroups.forEachIndexed { gIdx, group ->
              items((0 until group.length).toList(), key = { "sub_${gIdx}_$it" }) { tIdx ->
                val fmt = group.getTrackFormat(tIdx)
                val selected = group.isTrackSelected(tIdx)
                val label = fmt.label ?: fmt.language?.uppercase() ?: "Subtitle ${gIdx + 1}.${tIdx + 1}"
                GlassCard(
                  modifier = Modifier.fillMaxWidth(),
                  cornerRadius = 18.dp,
                  borderAccentStart = if (selected) WarmAmber else com.example.ui.theme.GlassShadowDeep.copy(alpha = 0.32f),
                  borderAccentEnd = if (selected) WarmGold else com.example.ui.theme.GlassLowerDepth,
                  fillAlphaTop = if (selected) 0.38f else 0.12f,
                  fillAlphaBottom = if (selected) 0.20f else 0.06f,
                  elevationShadowAlpha = if (selected) 0.45f else 0.22f,
                  onClick = {
                    exoPlayer.trackSelectionParameters =
                      exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                        .build()
                  },
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = WarmGold, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GlassChip(
              label = "Preview 30m Alert",
              selected = false,
              onClick = {
                showTrackDialog = false
                showInactivityDialog = true
                inactivityCountdown = 30
              },
              accentColor = NeonViolet,
            )
            LiquidGlassFrostedButton(onClick = { showTrackDialog = false }) {
              Text("Close", color = TextPrimary)
            }
          }
        }
      }
    }
  }

  if (showInactivityDialog) {
    Dialog(onDismissRequest = { recordInteraction() }) {
      GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        borderAccentStart = NeonViolet,
        borderAccentEnd = WarmAmber,
        fillAlphaTop = 0.24f,
        fillAlphaBottom = 0.12f,
      ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Are you still watching?", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          Text(
            "30-minute playback inactivity threshold reached. Auto-pausing & dimming screen in ${inactivityCountdown}s.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LiquidGlassFrostedButton(
              onClick = {
                showInactivityDialog = false
                exoPlayer.pause()
                onLogInactivityAlert(displayTitle)
              },
              contentColor = WarmGold,
            ) {
              Text("Pause", color = WarmGold)
            }
            LiquidGlassActionButton(
              onClick = {
                controlsLocked = false
                recordInteraction()
              },
              accentStart = LiquidEmerald,
              accentEnd = IceCyan,
            ) {
              Text("Continue", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
