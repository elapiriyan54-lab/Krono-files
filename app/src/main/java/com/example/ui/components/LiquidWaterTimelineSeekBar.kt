package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AudioReactiveLevels
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.IceCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.NeonCyanSoft
import com.example.util.FormatUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Custom 3D Liquid Glass capsule timeline & seekbar with:
 * - Frosted dark glass capsule housing with double beveled specular rims & sheen drift
 * - Organic floating micro-bob + fluid emerald-to-cyan/blue water ribbon inside
 * - Vertical caustic refraction ribs & glossy water meniscus contours
 * - Real-time audio-reactive wave amplitude, ripples, and beat pulse (with calm idle wave fallback)
 * - Instant zero-lag tap & horizontal drag scrubbing for both Audio (MP3) and Video players
 */
@Composable
fun LiquidWaterTimelineSeekBar(
  positionMs: Long,
  durationMs: Long,
  isPlaying: Boolean,
  onSeekTo: (Long) -> Unit,
  modifier: Modifier = Modifier,
  reactiveLevels: AudioReactiveLevels = AudioReactiveLevels(),
  waveformPeaks: List<Float> = emptyList(),
  capsuleHeight: Dp = 56.dp,
  testTagPrefix: String = "liquid_timeline",
) {
  val displayDurationMs = durationMs.coerceAtLeast(0L)
  val safeDurationMs = durationMs.coerceAtLeast(1L)
  val currentOnSeekTo by rememberUpdatedState(onSeekTo)
  val currentDurationMs by rememberUpdatedState(displayDurationMs)

  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }
  var showRemainingTime by remember { mutableStateOf(false) }

  val externalProgress =
    if (displayDurationMs <= 0L) 0f
    else (positionMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
  val effectiveProgress = if (isDragging) dragFraction else externalProgress
  val displayPositionMs =
    when {
      displayDurationMs <= 0L -> 0L
      isDragging -> (dragFraction * safeDurationMs.toFloat()).toLong().coerceIn(0L, displayDurationMs)
      else -> positionMs.coerceIn(0L, displayDurationMs)
    }

  // Gentle vertical floating motion & glass sheen drift
  val infiniteTransition = rememberInfiniteTransition(label = "liquid_capsule_float")
  val floatPhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
      label = "float_phase",
    )
  val sheenSweep by
    infiniteTransition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.35f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(5600, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "sheen_sweep",
    )

  // Continuous 60fps fluid wave clock + smooth audio-reactive envelope
  var flowPhase by remember { mutableFloatStateOf(0f) }
  var smoothedAmp by remember { mutableFloatStateOf(0f) }
  var smoothedBeat by remember { mutableFloatStateOf(0f) }
  var lastSeekDispatchMs by remember { mutableLongStateOf(0L) }

  val currentIsPlaying by rememberUpdatedState(isPlaying)
  val currentReactive by rememberUpdatedState(reactiveLevels)
  val currentPeaks by rememberUpdatedState(waveformPeaks)
  val currentProgressState by rememberUpdatedState(effectiveProgress)

  LaunchedEffect(Unit) {
    var lastFrameNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        val dtSec =
          if (lastFrameNanos == 0L) 0.016f
          else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = frameNanos

        val nowElapsed = SystemClock.elapsedRealtime()
        val reactiveFresh =
          currentIsPlaying &&
            currentReactive.updatedAtElapsedMs > 0L &&
            (nowElapsed - currentReactive.updatedAtElapsedMs) < 260L

        val peakHint =
          if (currentPeaks.isNotEmpty()) {
            val idx =
              (currentProgressState * currentPeaks.lastIndex.toFloat())
                .toInt()
                .coerceIn(0, currentPeaks.lastIndex)
            currentPeaks[idx].coerceIn(0f, 1f)
          } else {
            0.42f
          }

        val targetAmp =
          when {
            !currentIsPlaying -> 0f
            reactiveFresh ->
              (currentReactive.amplitude * 0.84f + peakHint * 0.16f).coerceIn(0.08f, 1f)
            else -> (0.24f + peakHint * 0.34f).coerceIn(0.18f, 0.72f)
          }

        val targetBeat =
          when {
            !currentIsPlaying -> 0f
            reactiveFresh -> currentReactive.beatPulse
            else -> 0.12f * (0.5f + 0.5f * sin(flowPhase * 1.3f))
          }

        val ampLerp = if (targetAmp > smoothedAmp) 0.24f else 0.10f
        smoothedAmp += (targetAmp - smoothedAmp) * ampLerp
        smoothedBeat += (targetBeat - smoothedBeat) * (if (targetBeat > smoothedBeat) 0.35f else 0.14f)

        // Speed up water flow subtly with active playback and beat energy
        val flowSpeed =
          if (currentIsPlaying) 2.25f + smoothedAmp * 2.15f + smoothedBeat * 1.4f
          else 0.85f
        flowPhase = (flowPhase + dtSec * flowSpeed) % (1000f * PI.toFloat())
      }
    }
  }

  val scrubScale by
    animateFloatAsState(
      targetValue = if (isDragging) 1.0f else 0f,
      animationSpec = spring(stiffness = 450f, dampingRatio = 0.75f),
      label = "scrub_scale",
    )

  val verticalFloatPx = sin(floatPhase) * 1.6f
  val wavePath = remember { Path() }
  val topMeniscusPath = remember { Path() }
  val bottomMeniscusPath = remember { Path() }
  val innerCausticPath = remember { Path() }
  val outerCapsulePath = remember { Path() }

  val leftLabelText = FormatUtils.formatDuration(displayPositionMs)
  val rightLabelText =
    if (showRemainingTime) {
      "-${FormatUtils.formatDuration((displayDurationMs - displayPositionMs).coerceAtLeast(0L))}"
    } else {
      FormatUtils.formatDuration(displayDurationMs)
    }

  val mintGlowStyle = remember {
    TextStyle(
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 13.5.sp,
      letterSpacing = 0.5.sp,
      fontFeatureSettings = "tnum",
      shadow = Shadow(color = Color(0xEB01080C), offset = Offset(0f, 1.5f), blurRadius = 6f),
    )
  }
  val cyanGlowStyle = remember {
    TextStyle(
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 13.5.sp,
      letterSpacing = 0.5.sp,
      fontFeatureSettings = "tnum",
      shadow = Shadow(color = Color(0xEB01080C), offset = Offset(0f, 1.5f), blurRadius = 6f),
    )
  }

  // Outer container holds touch stability; visual capsule floats gently inside
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(capsuleHeight)
        .semantics {
          progressBarRangeInfo = ProgressBarRangeInfo(effectiveProgress, 0f..1f)
        }
        .testTag("${testTagPrefix}_container"),
    contentAlignment = Alignment.Center,
  ) {
    // Floating 3D Liquid Glass Capsule Shell
    Box(
      modifier =
        Modifier.fillMaxSize()
          .offset { IntOffset(0, (verticalFloatPx * 0.9.dp.toPx()).roundToInt()) }
          .clip(RoundedCornerShape(50))
          .drawBehind {
            val w = size.width
            val h = size.height
            val corner = h / 2f
            val cornerRad = CornerRadius(corner, corner)

            // Subtle ambient emerald-cyan halo behind the glass tube
            drawRoundRect(
              brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      LiquidEmerald.copy(alpha = 0.14f + smoothedBeat * 0.10f),
                      IceCyan.copy(alpha = 0.18f + smoothedAmp * 0.10f),
                      ElectricBlue.copy(alpha = 0.12f),
                    )
                ),
              topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
              size = Size(w + 4.dp.toPx(), h + 4.dp.toPx()),
              cornerRadius = CornerRadius(corner + 2.dp.toPx(), corner + 2.dp.toPx()),
            )

            // Frosted deep abyssal interior glass body (shielded against bright video scenes)
            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color(0xCC0A1E26),
                      Color(0xC4051218),
                      Color(0xD2030A0E),
                      Color(0xC2091E26),
                    )
                ),
              topLeft = Offset.Zero,
              size = size,
              cornerRadius = cornerRad,
            )

            // Drifting translucent upper dome specular sheen
            outerCapsulePath.reset()
            outerCapsulePath.addRoundRect(
              RoundRect(Rect(Offset.Zero, size), cornerRad)
            )
            clipPath(outerCapsulePath) {
              val sheenCenterX = w * sheenSweep
              drawRect(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        FrostedPearl.copy(alpha = 0.16f),
                        NeonCyanSoft.copy(alpha = 0.06f),
                        Color.Transparent,
                      ),
                    center = Offset(sheenCenterX, h * 0.12f),
                    radius = w * 0.45f,
                  ),
                topLeft = Offset.Zero,
                size = Size(w, h * 0.56f),
              )

              // Upper liquid-glass dome curved highlight
              drawRoundRect(
                brush =
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        FrostedPearl.copy(alpha = 0.24f),
                        Color.Transparent,
                      ),
                    startY = 1.dp.toPx(),
                    endY = h * 0.36f,
                  ),
                topLeft = Offset(3.dp.toPx(), 1.5.dp.toPx()),
                size = Size((w - 6.dp.toPx()).coerceAtLeast(1f), h * 0.34f),
                cornerRadius = CornerRadius(corner, corner),
              )

              // Soft bottom internal bounce reflection
              drawRoundRect(
                brush =
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        Color.Transparent,
                        IceCyan.copy(alpha = 0.14f),
                        FrostedPearl.copy(alpha = 0.18f),
                      ),
                    startY = h * 0.68f,
                    endY = h,
                  ),
                topLeft = Offset(4.dp.toPx(), h * 0.68f),
                size = Size((w - 8.dp.toPx()).coerceAtLeast(1f), h * 0.30f),
                cornerRadius = CornerRadius(corner, corner),
              )
            }

            // Inner dark bevel groove for 3D thick glass wall illusion
            drawRoundRect(
              color = Color(0x9002080C),
              topLeft = Offset(1.8.dp.toPx(), 1.8.dp.toPx()),
              size = Size((w - 3.6.dp.toPx()).coerceAtLeast(1f), (h - 3.6.dp.toPx()).coerceAtLeast(1f)),
              cornerRadius = CornerRadius((corner - 1.8.dp.toPx()).coerceAtLeast(1f), (corner - 1.8.dp.toPx()).coerceAtLeast(1f)),
              style = Stroke(width = 2.0.dp.toPx()),
            )

            // Outer thick Frosted Pearl + Ice Cyan beveled glass rim
            drawRoundRect(
              brush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      FrostedPearl.copy(alpha = 0.88f),
                      IceCyan.copy(alpha = 0.42f),
                      FrostedPearl.copy(alpha = 0.18f),
                      NeonCyanSoft.copy(alpha = 0.55f),
                      FrostedPearl.copy(alpha = 0.85f),
                    ),
                  start = Offset(0f, 0f),
                  end = Offset(w, h),
                ),
              topLeft = Offset(0.75.dp.toPx(), 0.75.dp.toPx()),
              size = Size((w - 1.5.dp.toPx()).coerceAtLeast(1f), (h - 1.5.dp.toPx()).coerceAtLeast(1f)),
              cornerRadius = CornerRadius((corner - 0.75.dp.toPx()).coerceAtLeast(1f), (corner - 0.75.dp.toPx()).coerceAtLeast(1f)),
              style = Stroke(width = 1.6.dp.toPx()),
            )

            // Crisp top-left and bottom-right glass rim flare arcs
            drawRoundRect(
              brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      FrostedPearl.copy(alpha = 0.75f),
                      FrostedPearl.copy(alpha = 0.35f),
                      LiquidEmerald.copy(alpha = 0.25f),
                      IceCyan.copy(alpha = 0.45f),
                      FrostedPearl.copy(alpha = 0.72f),
                    )
                ),
              topLeft = Offset(2.5.dp.toPx(), 2.2.dp.toPx()),
              size = Size((w - 5.dp.toPx()).coerceAtLeast(1f), (h - 4.4.dp.toPx()).coerceAtLeast(1f)),
              cornerRadius = CornerRadius((corner - 2.2.dp.toPx()).coerceAtLeast(1f), (corner - 2.2.dp.toPx()).coerceAtLeast(1f)),
              style = Stroke(width = 0.85.dp.toPx()),
            )
          },
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        // Left elapsed time in glowing mint-cyan tabular monospace
        Text(
          text = leftLabelText,
          style = mintGlowStyle,
          color = Color(0xFF7BFCD1),
          maxLines = 1,
          softWrap = false,
          textAlign = TextAlign.Center,
          modifier = Modifier.widthIn(min = 46.dp).testTag("${testTagPrefix}_elapsed"),
        )

        // Central Fluid Water-Flow Wave Ribbon & Interactive Scrubbing Track
        Canvas(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .pointerInput(safeDurationMs) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  down.consume()
                  val w = size.width.toFloat().coerceAtLeast(1f)
                  val horizontalPad = 8.dp.toPx()
                  val usableW = (w - horizontalPad * 2f).coerceAtLeast(1f)

                  fun xToFraction(x: Float): Float =
                    ((x - horizontalPad) / usableW).coerceIn(0f, 1f)

                  isDragging = true
                  val initialFrac = xToFraction(down.position.x)
                  dragFraction = initialFrac
                  currentOnSeekTo((initialFrac * currentDurationMs.toFloat()).toLong())
                  lastSeekDispatchMs = SystemClock.elapsedRealtime()

                  val pointerId = down.id
                  try {
                    while (true) {
                      val event = awaitPointerEvent()
                      val change =
                        event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                      if (change == null || !change.pressed) {
                        break
                      }
                      if (change.position.x != change.previousPosition.x) {
                        change.consume()
                        val nextFrac = xToFraction(change.position.x)
                        dragFraction = nextFrac
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastSeekDispatchMs >= 32L) {
                          lastSeekDispatchMs = now
                          currentOnSeekTo((nextFrac * currentDurationMs.toFloat()).toLong())
                        }
                      }
                    }
                  } finally {
                    currentOnSeekTo((dragFraction * currentDurationMs.toFloat()).toLong())
                    isDragging = false
                  }
                }
              }
              .testTag("${testTagPrefix}_wave_track"),
        ) {
          val w = size.width
          val h = size.height
          if (w <= 4f || h <= 4f) return@Canvas

          val padX = 8.dp.toPx()
          val trackW = (w - padX * 2f).coerceAtLeast(1f)
          val cy = h * 0.5f + sin(floatPhase * 1.15f) * 0.8.dp.toPx()
          val progressX = padX + trackW * effectiveProgress
          val segments = 76

          // Dynamic wave intensity driven by playback & real-time PCM audio levels
          val reactiveBoost = smoothedAmp * 0.72f + smoothedBeat * 0.45f
          val waveDrive = if (isPlaying) 0.34f + reactiveBoost * 0.66f else 0.18f
          val maxVerticalSwing = h * (0.16f + 0.16f * waveDrive + 0.04f * scrubScale)
          val maxBellyHalfHeight = h * (0.14f + 0.15f * waveDrive + 0.03f * scrubScale)

          wavePath.reset()
          topMeniscusPath.reset()
          bottomMeniscusPath.reset()
          innerCausticPath.reset()

          val topY = FloatArray(segments + 1)
          val botY = FloatArray(segments + 1)
          val midPtsY = FloatArray(segments + 1)
          val ptsX = FloatArray(segments + 1)

          for (i in 0..segments) {
            val u = i.toFloat() / segments.toFloat()
            val x = padX + trackW * u
            ptsX[i] = x

            // Pinched liquid droplet taper at both ends (like reference water ribbon)
            val endEnvelope = sin(u * PI).toFloat().coerceIn(0f, 1f).pow(0.68f)

            // Peak modulation along track + dynamic live travel
            val localPeak =
              if (waveformPeaks.isNotEmpty()) {
                val pIdx = (u * waveformPeaks.lastIndex).toInt().coerceIn(0, waveformPeaks.lastIndex)
                0.72f + waveformPeaks[pIdx].coerceIn(0f, 1f) * 0.48f
              } else {
                1f
              }

            // Proximity ripple bulge around current playhead
            val distToThumb = abs(u - effectiveProgress)
            val thumbRipple =
              if (distToThumb < 0.14f) {
                (1f - distToThumb / 0.14f) * (0.28f + 0.35f * smoothedBeat + 0.45f * scrubScale)
              } else {
                0f
              }

            // Multi-harmonic organic S-curve centerline
            val primaryWave = sin(u * 3.2f * PI.toFloat() - flowPhase)
            val secondaryWave = 0.52f * sin(u * 6.4f * PI.toFloat() + flowPhase * 0.78f + 0.9f)
            val microRipple =
              (0.18f + 0.24f * smoothedAmp) * sin(u * 13.5f * PI.toFloat() - flowPhase * 2.1f)
            val spineOffset =
              (primaryWave + secondaryWave + microRipple) *
                0.58f *
                maxVerticalSwing *
                endEnvelope *
                (0.85f + 0.22f * localPeak)

            // Breathing lobe thickness forming pinched nodes and glossy water bellies
            val lobeMod =
              0.46f +
                0.54f * abs(sin(u * 2.85f * PI.toFloat() - flowPhase * 0.62f + 0.45f))
            val halfThick =
              (1.3.dp.toPx() + maxBellyHalfHeight * endEnvelope * lobeMod * localPeak * (1f + thumbRipple))
                .coerceAtMost(h * 0.42f)

            val mY = cy + spineOffset
            midPtsY[i] = mY
            topY[i] = (mY - halfThick).coerceIn(2.dp.toPx(), h - 2.dp.toPx())
            botY[i] = (mY + halfThick).coerceIn(2.dp.toPx(), h - 2.dp.toPx())
          }

          // Build closed organic water ribbon path + top/bottom/inner meniscus paths
          wavePath.moveTo(ptsX[0], midPtsY[0])
          topMeniscusPath.moveTo(ptsX[0], topY[0])
          bottomMeniscusPath.moveTo(ptsX[0], botY[0])
          innerCausticPath.moveTo(ptsX[0], midPtsY[0])

          for (i in 1..segments) {
            val prevX = ptsX[i - 1]
            val curX = ptsX[i]
            val midX = (prevX + curX) * 0.5f

            wavePath.quadraticTo(prevX, topY[i - 1], midX, (topY[i - 1] + topY[i]) * 0.5f)
            topMeniscusPath.quadraticTo(prevX, topY[i - 1], midX, (topY[i - 1] + topY[i]) * 0.5f)

            val prevInnerY = midPtsY[i - 1] * 0.65f + topY[i - 1] * 0.35f
            val curInnerY = midPtsY[i] * 0.65f + topY[i] * 0.35f
            innerCausticPath.quadraticTo(prevX, prevInnerY, midX, (prevInnerY + curInnerY) * 0.5f)
          }
          wavePath.lineTo(ptsX[segments], midPtsY[segments])
          topMeniscusPath.lineTo(ptsX[segments], topY[segments])
          innerCausticPath.lineTo(ptsX[segments], midPtsY[segments])

          for (i in segments downTo 1) {
            val prevX = ptsX[i]
            val curX = ptsX[i - 1]
            val midX = (prevX + curX) * 0.5f
            wavePath.quadraticTo(prevX, botY[i], midX, (botY[i] + botY[i - 1]) * 0.5f)
          }
          wavePath.close()

          for (i in 1..segments) {
            val prevX = ptsX[i - 1]
            val curX = ptsX[i]
            val midX = (prevX + curX) * 0.5f
            bottomMeniscusPath.quadraticTo(prevX, botY[i - 1], midX, (botY[i - 1] + botY[i]) * 0.5f)
          }
          bottomMeniscusPath.lineTo(ptsX[segments], botY[segments])

          // 1. Unplayed subtle glass water ribbon ghost across the full track
          drawPath(
            path = wavePath,
            brush =
              Brush.horizontalGradient(
                colors =
                  listOf(
                    Color(0x2226E5B2),
                    Color(0x2838BDF8),
                    Color(0x228AC4FF),
                    Color(0x1EE2F4FF),
                  ),
                startX = padX,
                endX = padX + trackW,
              ),
          )
          drawPath(
            path = topMeniscusPath,
            color = FrostedPearl.copy(alpha = 0.24f),
            style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawPath(
            path = bottomMeniscusPath,
            color = IceCyan.copy(alpha = 0.16f),
            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )

          // Small detached clear liquid droplet beads at left & right pinch ends (reference signature)
          val leftDropletX = (padX - 3.5.dp.toPx()).coerceAtLeast(2.dp.toPx())
          val rightDropletX = (padX + trackW + 3.5.dp.toPx()).coerceAtMost(w - 2.dp.toPx())
          drawCircle(
            brush =
              Brush.radialGradient(
                listOf(FrostedPearl.copy(alpha = 0.72f), LiquidEmerald.copy(alpha = 0.55f), Color.Transparent)
              ),
            radius = 2.4.dp.toPx(),
            center = Offset(leftDropletX, midPtsY[0]),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                listOf(
                  FrostedPearl.copy(alpha = if (effectiveProgress > 0.97f) 0.95f else 0.45f),
                  IceCyan.copy(alpha = if (effectiveProgress > 0.97f) 0.75f else 0.30f),
                  Color.Transparent,
                )
              ),
            radius = 2.5.dp.toPx(),
            center = Offset(rightDropletX, midPtsY[segments]),
          )

          // 2. Illuminated Played Water Ribbon clipped cleanly to [0 .. progressX]
          if (progressX > padX + 0.5f) {
            clipRect(left = 0f, top = 0f, right = progressX, bottom = h) {
              // Soft outer luminous bloom beneath the active water ribbon
              drawPath(
                path = wavePath,
                brush =
                  Brush.horizontalGradient(
                    colors =
                      listOf(
                        LiquidEmerald.copy(alpha = 0.32f + smoothedBeat * 0.18f),
                        IceCyan.copy(alpha = 0.34f + smoothedAmp * 0.16f),
                        ElectricBlue.copy(alpha = 0.26f),
                      ),
                    startX = padX,
                    endX = padX + trackW,
                  ),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )

              // Rich emerald -> aqua -> ice-cyan -> sky-blue liquid fill
              drawPath(
                path = wavePath,
                brush =
                  Brush.horizontalGradient(
                    colors =
                      listOf(
                        Color(0xD414EB9F),
                        Color(0xD82CF4CD),
                        Color(0xDC38BDF8),
                        Color(0xDA60B6FF),
                        Color(0xD0B6E8FF),
                      ),
                    startX = padX,
                    endX = padX + trackW,
                  ),
              )

              // Caustic vertical/diagonal light refraction ribs inside the water body
              clipPath(wavePath) {
                val ribSpacing = 5.6.dp.toPx()
                val ribDrift = ((flowPhase * 12f) % ribSpacing)
                var rx = padX - ribSpacing + ribDrift
                while (rx <= progressX + ribSpacing) {
                  val ribFrac = ((rx - padX) / trackW).coerceIn(0f, 1f)
                  val ribAlpha = (0.14f + 0.16f * smoothedAmp + 0.10f * sin(ribFrac * 18f - flowPhase))
                    .coerceIn(0.06f, 0.34f)
                  drawLine(
                    brush =
                      Brush.verticalGradient(
                        listOf(
                          FrostedPearl.copy(alpha = ribAlpha * 1.15f),
                          LiquidEmerald.copy(alpha = ribAlpha * 0.55f),
                          Color.Transparent,
                        )
                      ),
                    start = Offset(rx, 0f),
                    end = Offset(rx + 2.dp.toPx(), h),
                    strokeWidth = 2.4.dp.toPx(),
                  )
                  rx += ribSpacing
                }

                // Bright glassy inner refraction stream
                drawPath(
                  path = innerCausticPath,
                  brush =
                    Brush.horizontalGradient(
                      colors =
                        listOf(
                          FrostedPearl.copy(alpha = 0.72f),
                          NeonCyanSoft.copy(alpha = 0.65f),
                          FrostedPearl.copy(alpha = 0.78f),
                        ),
                      startX = padX,
                      endX = padX + trackW,
                    ),
                  style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
              }

              // Crisp 3D liquid meniscus edge highlights (top + bottom)
              drawPath(
                path = topMeniscusPath,
                brush =
                  Brush.horizontalGradient(
                    colors =
                      listOf(
                        FrostedPearl.copy(alpha = 0.88f),
                        NeonCyanSoft.copy(alpha = 0.92f),
                        FrostedPearl.copy(alpha = 0.90f),
                      ),
                    startX = padX,
                    endX = padX + trackW,
                  ),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
              drawPath(
                path = bottomMeniscusPath,
                brush =
                  Brush.horizontalGradient(
                    colors =
                      listOf(
                        LiquidEmerald.copy(alpha = 0.68f),
                        IceCyan.copy(alpha = 0.78f),
                        FrostedPearl.copy(alpha = 0.70f),
                      ),
                    startX = padX,
                    endX = padX + trackW,
                  ),
                style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            }
          }

          // 3. Refractive 3D Liquid Playhead Droplet Node right on the wave spine
          val segIdx = (effectiveProgress * segments).toInt().coerceIn(0, segments)
          val thumbX = progressX.coerceIn(padX, padX + trackW)
          val thumbY = midPtsY[segIdx]
          val orbRadius = (5.0.dp.toPx() + smoothedBeat * 1.4.dp.toPx() + scrubScale * 2.2.dp.toPx())

          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    NeonCyanSoft.copy(alpha = 0.62f + scrubScale * 0.25f),
                    LiquidEmerald.copy(alpha = 0.28f),
                    Color.Transparent,
                  ),
                center = Offset(thumbX, thumbY),
                radius = orbRadius * 2.5f,
              ),
            radius = orbRadius * 2.5f,
            center = Offset(thumbX, thumbY),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    FrostedPearl,
                    NeonCyanSoft,
                    IceCyan,
                    Color(0xFF0A4A66),
                  ),
                center = Offset(thumbX - orbRadius * 0.3f, thumbY - orbRadius * 0.3f),
                radius = orbRadius * 1.35f,
              ),
            radius = orbRadius,
            center = Offset(thumbX, thumbY),
          )
          drawCircle(
            color = FrostedPearl.copy(alpha = 0.9f),
            radius = orbRadius,
            center = Offset(thumbX, thumbY),
            style = Stroke(width = 1.1.dp.toPx()),
          )
        }

        // Right total / remaining duration in glowing ice-cyan tabular monospace (tap to toggle)
        Box(
          modifier =
            Modifier.widthIn(min = 48.dp)
              .fillMaxHeight()
              .clip(RoundedCornerShape(12.dp))
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                showRemainingTime = !showRemainingTime
              }
              .testTag("${testTagPrefix}_duration"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = rightLabelText,
            style = cyanGlowStyle,
            color = Color(0xFF7FD9FF),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}
