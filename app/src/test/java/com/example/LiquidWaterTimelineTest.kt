package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import com.example.media.AudioReactiveLevels
import com.example.media.KronoAudioReactiveMeter
import com.example.media.MediaReactiveChannel
import com.example.ui.components.LiquidWaterTimelineSeekBar
import com.example.ui.theme.KronoFilesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiquidWaterTimelineTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun displaysElapsedAndDurationAndTogglesRemainingTime() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      KronoFilesTheme {
        LiquidWaterTimelineSeekBar(
          positionMs = 5_000L,
          durationMs = 18_000L,
          isPlaying = true,
          reactiveLevels = AudioReactiveLevels(amplitude = 0.65f, beatPulse = 0.4f, rippleEnergy = 0.55f),
          onSeekTo = {},
          testTagPrefix = "test_timeline",
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("test_timeline_elapsed", useUnmergedTree = true).assertTextEquals("00:05")
    composeTestRule.onNodeWithTag("test_timeline_duration").assertTextEquals("00:18")

    composeTestRule.onNodeWithTag("test_timeline_duration").performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("test_timeline_duration").assertTextEquals("-00:13")
  }

  @Test
  fun scrubbingWaveTrackUpdatesPlaybackPosition() {
    composeTestRule.mainClock.autoAdvance = false
    var currentPos by mutableLongStateOf(2_000L)

    composeTestRule.setContent {
      KronoFilesTheme {
        LiquidWaterTimelineSeekBar(
          positionMs = currentPos,
          durationMs = 60_000L,
          isPlaying = false,
          onSeekTo = { currentPos = it },
          testTagPrefix = "scrub_timeline",
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("scrub_timeline_wave_track").performTouchInput {
      swipeRight()
    }
    composeTestRule.mainClock.advanceTimeBy(120L)

    assertTrue("Expected seek position to advance after scrubbing, was $currentPos", currentPos > 10_000L)
    assertTrue("Expected seek position <= duration, was $currentPos", currentPos <= 60_000L)
  }

  @Test
  fun reactiveMeterResetClearsAudioAndVideoLevels() {
    KronoAudioReactiveMeter.reset(MediaReactiveChannel.AUDIO)
    KronoAudioReactiveMeter.reset(MediaReactiveChannel.VIDEO)
    assertEquals(0f, KronoAudioReactiveMeter.audioLevels.value.amplitude, 0.0001f)
    assertEquals(0f, KronoAudioReactiveMeter.videoLevels.value.amplitude, 0.0001f)
  }

  @Test
  fun displaysHourLongDurationAndAudioErrorRecoveryCard() {
    composeTestRule.mainClock.autoAdvance = false
    val track =
      com.example.model.AudioTrackItem(
        path = "/storage/emulated/0/Music/sample.opus",
        title = "Sample Opus",
        artist = "Tester",
        album = "Audit",
        durationMs = 3_665_000L,
        sizeBytes = 1024L,
        waveformPeaks = List(44) { 0.4f },
      )
    composeTestRule.setContent {
      KronoFilesTheme {
        com.example.ui.screens.VinylAudioPlayerScreen(
          state =
            com.example.viewmodel.AudioPlayerUiState(
              queue = listOf(track),
              currentIndex = 0,
              isPlaying = false,
              positionMs = 5_000L,
              durationMs = 3_665_000L,
              errorMessage = "Codec unsupported on test device",
            ),
          favoritePaths = emptySet(),
          onBack = {},
          onShareTrack = {},
          onToggleFavorite = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onSeekTo = {},
          onVinylScrubStart = {},
          onVinylScrubDelta = {},
          onVinylScrubEnd = {},
          onSelectQueueTrack = {},
          onTriggerInactivityTest = {},
          onStayAwake = {},
          onStopForInactivity = {},
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("vinyl_error_card").assertExists()
    composeTestRule.onNodeWithTag("vinyl_timeline_duration").assertTextEquals("1:01:05")
  }
}
