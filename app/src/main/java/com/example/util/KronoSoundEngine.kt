package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class KronoSoundCue(
  val key: String,
  val label: String,
  val volume: Float,
) {
  TAP(key = "tap", label = "Clay Tap", volume = 0.42f),
  PRIMARY(key = "primary", label = "Confirm Chime", volume = 0.50f),
  BACK(key = "back", label = "Soft Back", volume = 0.38f),
  DESTRUCTIVE(key = "destructive", label = "Caution Pulse", volume = 0.52f),
  TOGGLE(key = "toggle", label = "Tactile Tick", volume = 0.40f),
}

val LocalKronoSound = staticCompositionLocalOf<(KronoSoundCue) -> Unit> { {} }

/**
 * Zero-latency procedural PCM sound engine backed by Android [SoundPool].
 *
 * All 5 short action cues (14ms-42ms @ 44.1 kHz mono PCM) are synthesized and pre-decoded into
 * native SoundPool memory once at startup so button taps execute an O(1) non-blocking native
 * trigger with zero audio-focus theft and zero synthesis/decoding work on the click path.
 */
object KronoSoundEngine {
  private const val SAMPLE_RATE = 44_100
  private val warmUpStarted = AtomicBoolean(false)
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile var enabled: Boolean = true

  @Volatile private var soundPool: SoundPool? = null
  private val soundIds = ConcurrentHashMap<KronoSoundCue, Int>()
  private val loadedSamples = ConcurrentHashMap<Int, Boolean>()

  fun warmUp(context: Context) {
    val appCtx = context.applicationContext
    if (!warmUpStarted.compareAndSet(false, true)) return

    ioScope.launch {
      var createdPool: SoundPool? = null
      runCatching {
        val attrs =
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val pool =
          SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build()
        createdPool = pool

        pool.setOnLoadCompleteListener { _, sampleId, status ->
          if (status == 0 && sampleId > 0) {
            loadedSamples[sampleId] = true
          }
        }

        val soundDir = File(appCtx.cacheDir, "krono_sounds").apply { mkdirs() }
        KronoSoundCue.entries.forEach { cue ->
          val wavFile = File(soundDir, "krono_cue_${cue.key}.wav")
          val wavBytes = buildWavBytes(cue)
          if (!wavFile.exists() || wavFile.length() != wavBytes.size.toLong()) {
            val tmpWav = File(soundDir, ".tmp_${cue.key}_${System.nanoTime()}.wav")
            try {
              tmpWav.writeBytes(wavBytes)
              if (wavFile.exists()) wavFile.delete()
              if (!tmpWav.renameTo(wavFile)) {
                wavFile.writeBytes(wavBytes)
                tmpWav.delete()
              }
            } catch (t: Throwable) {
              runCatching { tmpWav.delete() }
              throw t
            }
          }
          val id = pool.load(wavFile.absolutePath, 1)
          if (id > 0) {
            soundIds[cue] = id
          }
        }
        soundPool = pool
      }.onFailure {
        runCatching { createdPool?.release() }
        soundPool = null
        soundIds.clear()
        loadedSamples.clear()
        // Keep engine fail-safe if running in a headless/Robolectric test environment
        warmUpStarted.set(false)
      }
    }
  }

  fun play(cue: KronoSoundCue) {
    if (!enabled) return
    val pool = soundPool ?: return
    val id = soundIds[cue] ?: return
    runCatching {
      pool.play(id, cue.volume, cue.volume, 1, 0, 1.0f)
    }
  }

  fun release() {
    runCatching { soundPool?.release() }
    soundPool = null
    soundIds.clear()
    loadedSamples.clear()
    warmUpStarted.set(false)
  }

  /**
   * Builds a complete 16-bit 44.1 kHz mono RIFF/WAVE byte buffer for [cue].
   */
  fun buildWavBytes(cue: KronoSoundCue): ByteArray {
    val samples = synthesizeSamples(cue)
    val dataBytes = samples.size * 2
    val out = ByteArrayOutputStream(44 + dataBytes)

    fun writeAscii(s: String) {
      s.forEach { out.write(it.code) }
    }
    fun writeIntLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
      out.write((v shr 16) and 0xFF)
      out.write((v shr 24) and 0xFF)
    }
    fun writeShortLE(v: Int) {
      out.write(v and 0xFF)
      out.write((v shr 8) and 0xFF)
    }

    // Standard RIFF/WAVE header
    writeAscii("RIFF")
    writeIntLE(36 + dataBytes)
    writeAscii("WAVE")
    writeAscii("fmt ")
    writeIntLE(16) // PCM chunk size
    writeShortLE(1) // AudioFormat = 1 (PCM)
    writeShortLE(1) // NumChannels = 1 (Mono)
    writeIntLE(SAMPLE_RATE)
    writeIntLE(SAMPLE_RATE * 2) // ByteRate
    writeShortLE(2) // BlockAlign
    writeShortLE(16) // BitsPerSample
    writeAscii("data")
    writeIntLE(dataBytes)

    samples.forEach { sample -> writeShortLE(sample.toInt()) }
    return out.toByteArray()
  }

  private fun synthesizeSamples(cue: KronoSoundCue): ShortArray {
    val durationMs =
      when (cue) {
        KronoSoundCue.TAP -> 20
        KronoSoundCue.PRIMARY -> 36
        KronoSoundCue.BACK -> 24
        KronoSoundCue.DESTRUCTIVE -> 42
        KronoSoundCue.TOGGLE -> 15
      }
    val totalSamples = (SAMPLE_RATE * durationMs) / 1000
    val out = ShortArray(totalSamples)
    var phase1 = 0.0
    var phase2 = 0.0

    for (i in 0 until totalSamples) {
      val t = i.toDouble() / totalSamples.toDouble()
      val attack = (i / (SAMPLE_RATE * 0.0018)).coerceIn(0.0, 1.0)
      val tailFade = ((1.0 - t) / 0.14).coerceIn(0.0, 1.0)

      val signal =
        when (cue) {
          KronoSoundCue.TAP -> {
            // Crisp tactile clay tap: 1420Hz -> 1980Hz + subtle shimmer harmonic
            val freq = 1420.0 + 560.0 * t
            phase1 += 2.0 * PI * freq / SAMPLE_RATE
            phase2 += 2.0 * PI * (freq * 1.5) / SAMPLE_RATE
            val env = exp(-t * 6.8) * attack * tailFade
            (0.75 * sin(phase1) + 0.25 * sin(phase2)) * env * 0.72
          }
          KronoSoundCue.PRIMARY -> {
            // Bright ascending dual-harmonic confirm chime: A5 (880Hz) -> E6 (1318.5Hz)
            val freq1 = 880.0 + 438.5 * t
            val freq2 = 1318.5 + 440.0 * t
            phase1 += 2.0 * PI * freq1 / SAMPLE_RATE
            phase2 += 2.0 * PI * freq2 / SAMPLE_RATE
            val env = exp(-t * 5.0) * attack * tailFade
            (0.60 * sin(phase1) + 0.40 * sin(phase2)) * env * 0.78
          }
          KronoSoundCue.BACK -> {
            // Smooth descending clay blip: 760Hz -> 470Hz
            val freq = 760.0 - 290.0 * t
            phase1 += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * 6.0) * attack * tailFade
            sin(phase1) * env * 0.68
          }
          KronoSoundCue.DESTRUCTIVE -> {
            // Distinct double-step warm caution thud: 310Hz -> 190Hz
            val freq = 310.0 - 120.0 * t
            phase1 += 2.0 * PI * freq / SAMPLE_RATE
            phase2 += 2.0 * PI * (freq * 1.48) / SAMPLE_RATE
            val pulse = if (t in 0.36..0.46) 0.35 else 1.0
            val env = exp(-t * 4.4) * attack * tailFade * pulse
            (0.72 * sin(phase1) + 0.28 * sin(phase2)) * env * 0.80
          }
          KronoSoundCue.TOGGLE -> {
            // Snappy tactile tick: 1080Hz -> 1540Hz
            val freq = 1080.0 + 460.0 * t
            phase1 += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * 8.2) * attack * tailFade
            sin(phase1) * env * 0.66
          }
        }

      out[i] = (signal.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
    }
    return out
  }
}
