package com.example.media

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

enum class MediaReactiveChannel {
  AUDIO,
  VIDEO,
}

@Immutable
data class AudioReactiveLevels(
  val amplitude: Float = 0f,
  val beatPulse: Float = 0f,
  val rippleEnergy: Float = 0f,
  val updatedAtElapsedMs: Long = 0L,
)

/**
 * Real-time, zero-permission PCM audio amplitude & beat analyzer powered by Media3's
 * [TeeAudioProcessor]. Feeds both MP3 audio and Video players into Compose UI without requiring
 * RECORD_AUDIO runtime permissions.
 */
object KronoAudioReactiveMeter {
  private val _audioLevels = MutableStateFlow(AudioReactiveLevels())
  val audioLevels: StateFlow<AudioReactiveLevels> = _audioLevels.asStateFlow()

  private val _videoLevels = MutableStateFlow(AudioReactiveLevels())
  val videoLevels: StateFlow<AudioReactiveLevels> = _videoLevels.asStateFlow()

  private fun targetFlow(channel: MediaReactiveChannel): MutableStateFlow<AudioReactiveLevels> =
    when (channel) {
      MediaReactiveChannel.AUDIO -> _audioLevels
      MediaReactiveChannel.VIDEO -> _videoLevels
    }

  fun reset(channel: MediaReactiveChannel) {
    targetFlow(channel).value = AudioReactiveLevels()
  }

  @OptIn(UnstableApi::class)
  fun createRenderersFactory(
    context: Context,
    channel: MediaReactiveChannel,
    preferExtensions: Boolean = false,
  ): DefaultRenderersFactory {
    val bufferSink = PcmReactiveBufferSink(channel)
    return object : DefaultRenderersFactory(context) {
      override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
      ): AudioSink {
        return DefaultAudioSink.Builder(context)
          .setEnableFloatOutput(enableFloatOutput)
          .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
          .setAudioProcessors(arrayOf(TeeAudioProcessor(bufferSink)))
          .build()
      }
    }.apply {
      if (preferExtensions) {
        setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
      }
      setEnableDecoderFallback(true)
    }
  }

  @OptIn(UnstableApi::class)
  private class PcmReactiveBufferSink(
    private val channel: MediaReactiveChannel,
  ) : TeeAudioProcessor.AudioBufferSink {
    private var encoding: Int = C.ENCODING_PCM_16BIT
    private var smoothedAmplitude = 0f
    private var slowBaseline = 0f
    private var beatPulse = 0f
    private var lastEmitMs = 0L

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
      this.encoding = encoding
      smoothedAmplitude = 0f
      slowBaseline = 0f
      beatPulse = 0f
      targetFlow(channel).value = AudioReactiveLevels()
    }

    override fun handleBuffer(buffer: ByteBuffer) {
      val remaining = buffer.remaining()
      if (remaining <= 0) return

      val rms = computeSampledRms(buffer, remaining, encoding)
      // Perceptual boost so moderate music levels animate fluidly without clipping
      val normalized = sqrt((rms * 2.4f).coerceIn(0f, 1f))

      // Fast-attack / smooth-decay envelope follower
      val attack = if (normalized > smoothedAmplitude) 0.52f else 0.22f
      smoothedAmplitude += (normalized - smoothedAmplitude) * attack

      // Slow baseline tracks average loudness; sudden upward transients trigger beat pulses
      slowBaseline += (normalized - slowBaseline) * 0.06f
      val delta = (normalized - slowBaseline).coerceAtLeast(0f)
      beatPulse =
        if (delta > 0.075f) {
          maxOf(beatPulse * 0.72f, (delta * 2.8f).coerceIn(0f, 1f))
        } else {
          (beatPulse * 0.86f).coerceAtLeast(0f)
        }

      val now = SystemClock.elapsedRealtime()
      if (now - lastEmitMs >= 24L) {
        lastEmitMs = now
        val ripple = (smoothedAmplitude * 0.65f + beatPulse * 0.35f).coerceIn(0f, 1f)
        targetFlow(channel).value =
          AudioReactiveLevels(
            amplitude = smoothedAmplitude.coerceIn(0f, 1f),
            beatPulse = beatPulse.coerceIn(0f, 1f),
            rippleEnergy = ripple,
            updatedAtElapsedMs = now,
          )
      }
    }

    private fun computeSampledRms(buffer: ByteBuffer, remaining: Int, encoding: Int): Float {
      val startPos = buffer.position()
      val endPos = startPos + remaining
      val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)

      var sumSq = 0.0
      var count = 0

      when (encoding) {
        C.ENCODING_PCM_16BIT -> {
          val totalSamples = remaining / 2
          if (totalSamples <= 0) return 0f
          val stepBytes = maxOf(1, totalSamples / 56) * 2
          var pos = startPos
          while (pos + 1 < endPos) {
            val s = dup.getShort(pos) / 32768.0
            sumSq += s * s
            count++
            pos += stepBytes
          }
        }
        C.ENCODING_PCM_FLOAT -> {
          val totalSamples = remaining / 4
          if (totalSamples <= 0) return 0f
          val stepBytes = maxOf(1, totalSamples / 56) * 4
          var pos = startPos
          while (pos + 3 < endPos) {
            val s = dup.getFloat(pos).toDouble().coerceIn(-1.0, 1.0)
            sumSq += s * s
            count++
            pos += stepBytes
          }
        }
        C.ENCODING_PCM_32BIT -> {
          val totalSamples = remaining / 4
          if (totalSamples <= 0) return 0f
          val stepBytes = maxOf(1, totalSamples / 56) * 4
          var pos = startPos
          while (pos + 3 < endPos) {
            val s = dup.getInt(pos) / 2147483648.0
            sumSq += s * s
            count++
            pos += stepBytes
          }
        }
        C.ENCODING_PCM_24BIT -> {
          val totalSamples = remaining / 3
          if (totalSamples <= 0) return 0f
          val stepBytes = maxOf(1, totalSamples / 56) * 3
          var pos = startPos
          while (pos + 2 < endPos) {
            val b0 = dup.get(pos).toInt() and 0xFF
            val b1 = dup.get(pos + 1).toInt() and 0xFF
            val b2 = dup.get(pos + 2).toInt() // signed high byte
            val sample24 = (b2 shl 16) or (b1 shl 8) or b0
            val s = sample24 / 8388608.0
            sumSq += s * s
            count++
            pos += stepBytes
          }
        }
        C.ENCODING_PCM_8BIT -> {
          val stepBytes = maxOf(1, remaining / 56)
          var pos = startPos
          while (pos < endPos) {
            val u = (dup.get(pos).toInt() and 0xFF) - 128
            val s = u / 128.0
            sumSq += s * s
            count++
            pos += stepBytes
          }
        }
        else -> {
          val stepBytes = maxOf(1, remaining / 48)
          var pos = startPos
          while (pos < endPos) {
            val s = abs(dup.get(pos).toInt()) / 128.0
            sumSq += s * s
            count++
            pos += stepBytes
          }
        }
      }

      if (count == 0) return 0f
      return sqrt(sumSq / count).toFloat().coerceIn(0f, 1f)
    }
  }
}
