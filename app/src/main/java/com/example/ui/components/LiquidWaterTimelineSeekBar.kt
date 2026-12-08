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
import com.example.ui.theme.ActiveAccentCyan
import com.example.ui.theme.ClayRecessedWell
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassLowerDepth
import com.example.ui.theme.GlassShadowDeep
import com.example.ui.theme.GlassSpecularHighlight
import com.example.ui.theme.GlassSurfaceBase
import com.example.ui.theme.IceCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.PrismaticViolet
import com.example.util.FormatUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Custom 3D Claymorphism capsule timeline & seekbar housing the fluid reactive water ribbon.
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

  val infiniteTransition = rememberInfiniteTransition(label = "clay_capsule_float")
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

  val verticalFloatPx = sin(floatPhase) * 1.4f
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

  val timeLabelStyle = remember {
    TextStyle(
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 13.5.sp,
      letterSpacing = 0.4.sp,
      fontFeatureSettings = "tnum",
      shadow = Shadow(color = Color.White.copy(alpha = 0.85f), offset = Offset(0f, 1f), blurRadius = 2f),
    )
  }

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
    // 3D Inflated Claymorphism Capsule Shell
    Box(
      modifier =
        Modifier.fillMaxSize()
          .offset { IntOffset(0, (verticalFloatPx * 0.8.dp.toPx()).roundToInt()) }
          .drawBehind {
            val corner = size.height / 2f
            drawRoundRect(
              color = GlassShadowDeep.copy(alpha = 0.34f),
              topLeft = Offset(1.dp.toPx(), 4.5.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(corner, corner),
            )
          }
          .clip(RoundedCornerShape(50))
          .drawBehind {
            val w = size.width
            val h = size.height
            val corner = h / 2f
            val cornerRad = CornerRadius(corner, corner)

            // Soft pillowy light-clay capsule body
            drawRoundRect(
              brush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      GlassSpecularHighlight,
                      GlassSurfaceBase,
                      GlassLowerDepth,
                    )
                ),
              topLeft = Offset.Zero,
              size = size,
              cornerRadius = cornerRad,
            )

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
                        Color.White.copy(alpha = 0.55f),
                        Color.Transparent,
                      ),
                    center = Offset(sheenCenterX, h * 0.14f),
                    radius = w * 0.45f,
                  ),
                topLeft = Offset.Zero,
                size = Size(w, h * 0.52f),
              )

              // Soft recessed inner track trough behind the wave
              drawRoundRect(
                color = ClayRecessedWell.copy(alpha = 0.52f),
                topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                size = Size((w - 12.dp.toPx()).coerceAtLeast(1f), (h - 12.dp.toPx()).coerceAtLeast(1f)),
                cornerRadius = CornerRadius((corner - 6.dp.toPx()).coerceAtLeast(2f), (corner - 6.dp.toPx()).coerceAtLeast(2f)),
              )
            }

            // Inner clay contour rim (bottom-right depth + top-left cushion highlight)
            drawRoundRect(
              brush =
                Brush.linearGradient(
                  listOf(Color.White.copy(alpha = 0.96f), GlassShadowDeep.copy(alpha = 0.24f))
                ),
              topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
              size = Size((w - 2.dp.toPx()).coerceAtLeast(1f), (h - 2.dp.toPx()).coerceAtLeast(1f)),
              cornerRadius = CornerRadius((corner - 1.dp.toPx()).coerceAtLeast(1f), (corner - 1.dp.toPx()).coerceAtLeast(1f)),
              style = Stroke(width = 2.dp.toPx()),
            )
          },
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = leftLabelText,
          style = timeLabelStyle,
          color = ActiveAccentCyan,
          maxLines = 1,
          softWrap = false,
          textAlign = TextAlign.Center,
          modifier = Modifier.widthIn(min = 46.dp).testTag("${testTagPrefix}_elapsed"),
        )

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
          val cy = h * 0.5f + sin(floatPhase * 1.15f) * 0.7.dp.toPx()
          val progressX = padX + trackW * effectiveProgress
          val segments = 76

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

            val endEnvelope = sin(u * PI).toFloat().coerceIn(0f, 1f).pow(0.68f)
            val localPeak =
              if (waveformPeaks.isNotEmpty()) {
                val pIdx = (u * waveformPeaks.lastIndex).toInt().coerceIn(0, waveformPeaks.lastIndex)
                0.72f + waveformPeaks[pIdx].coerceIn(0f, 1f) * 0.48f
              } else {
                1f
              }

            val distToThumb = abs(u - effectiveProgress)
            val thumbRipple =
              if (distToThumb < 0.14f) {
                (1f - distToThumb / 0.14f) * (0.28f + 0.35f * smoothedBeat + 0.45f * scrubScale)
              } else {
                0f
              }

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

          // Unplayed subtle pastel clay wave trace
          drawPath(
            path = wavePath,
            brush =
              Brush.horizontalGradient(
                colors =
                  listOf(
                    LiquidEmerald.copy(alpha = 0.22f),
                    IceCyan.copy(alpha = 0.22f),
                    PrismaticViolet.copy(alpha = 0.20f),
                  ),
                startX = padX,
                endX = padX + trackW,
              ),
          )
          drawPath(
            path = topMeniscusPath,
            color = Color.White.copy(alpha = 0.65f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )

          // Active vivid gradient clay-gel ribbon
          if (progressX > padX + 0.5f) {
            clipRect(left = 0f, top = 0f, right = progressX, bottom = h) {
              drawPath(
                path = wavePath,
                brush =
                  Brush.horizontalGradient(
                    colors =
                      listOf(
                        LiquidEmerald,
                        IceCyan,
                        DeepSapphire,
                        PrismaticViolet,
                      ),
                    startX = padX,
                    endX = padX + trackW,
                  ),
              )
              clipPath(wavePath) {
                val ribSpacing = 5.6.dp.toPx()
                val ribDrift = ((flowPhase * 12f) % ribSpacing)
                var rx = padX - ribSpacing + ribDrift
                while (rx <= progressX + ribSpacing) {
                  val ribFrac = ((rx - padX) / trackW).coerceIn(0f, 1f)
                  val ribAlpha = (0.14f + 0.14f * smoothedAmp + 0.08f * sin(ribFrac * 18f - flowPhase))
                    .coerceIn(0.06f, 0.30f)
                  drawLine(
                    color = Color.White.copy(alpha = ribAlpha),
                    start = Offset(rx, 0f),
                    end = Offset(rx + 2.dp.toPx(), h),
                    strokeWidth = 2.dp.toPx(),
                  )
                  rx += ribSpacing
                }
                drawPath(
                  path = innerCausticPath,
                  color = Color.White.copy(alpha = 0.45f),
                  style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
              }
              drawPath(
                path = topMeniscusPath,
                color = Color.White.copy(alpha = 0.68f),
                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
              )
            }
          }

          // Tactile 3D Clay Playhead Bead on wave spine
          val segIdx = (effectiveProgress * segments).toInt().coerceIn(0, segments)
          val thumbX = progressX.coerceIn(padX, padX + trackW)
          val thumbY = midPtsY[segIdx]
          val orbRadius = (5.5.dp.toPx() + smoothedBeat * 1.2.dp.toPx() + scrubScale * 2.0.dp.toPx())

          drawCircle(
            color = GlassShadowDeep.copy(alpha = 0.42f),
            radius = orbRadius * 1.15f,
            center = Offset(thumbX + 1.dp.toPx(), thumbY + 2.dp.toPx()),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(Color.White, IceCyan, DeepSapphire),
                center = Offset(thumbX - orbRadius * 0.3f, thumbY - orbRadius * 0.3f),
                radius = orbRadius * 1.35f,
              ),
            radius = orbRadius,
            center = Offset(thumbX, thumbY),
          )
          drawCircle(
            color = Color.White,
            radius = orbRadius,
            center = Offset(thumbX, thumbY),
            style = Stroke(width = 1.3.dp.toPx()),
          )
        }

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
            style = timeLabelStyle,
            color = ActiveAccentCyan,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}
