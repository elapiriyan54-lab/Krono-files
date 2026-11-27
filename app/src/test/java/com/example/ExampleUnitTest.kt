package com.example

import com.example.data.storage.KronoStorageRepository
import com.example.model.FileKind
import com.example.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun classifiesAllCommonAudioFormatsAndMimeTypes() {
    val expectedAudio =
      mapOf(
        "mp3" to "audio/mpeg",
        "aac" to "audio/aac",
        "m4a" to "audio/mp4",
        "wav" to "audio/wav",
        "flac" to "audio/flac",
        "ogg" to "audio/ogg",
        "opus" to "audio/opus",
        "mka" to "audio/x-matroska",
        "amr" to "audio/amr",
      )
    expectedAudio.forEach { (ext, mime) ->
      assertEquals("Extension $ext should be AUDIO", FileKind.AUDIO, KronoStorageRepository.classifyExtension(ext))
      assertEquals("Extension $ext MIME mismatch", mime, KronoStorageRepository.guessMimeType(ext))
    }
  }

  @Test
  fun classifiesAllCommonVideoFormatsAndMimeTypes() {
    val expectedVideo =
      mapOf(
        "mp4" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "avi" to "video/x-msvideo",
        "mov" to "video/quicktime",
        "3gp" to "video/3gpp",
        "flv" to "video/x-flv",
      )
    expectedVideo.forEach { (ext, mime) ->
      assertEquals("Extension $ext should be VIDEO", FileKind.VIDEO, KronoStorageRepository.classifyExtension(ext))
      assertEquals("Extension $ext MIME mismatch", mime, KronoStorageRepository.guessMimeType(ext))
    }
  }

  @Test
  fun formatsShortAndLongDurationsAccurately() {
    assertEquals("00:05", FormatUtils.formatDuration(5_000L))
    assertEquals("00:18", FormatUtils.formatDuration(18_000L))
    assertEquals("1:01:05", FormatUtils.formatDuration(3_665_000L))
  }
}
