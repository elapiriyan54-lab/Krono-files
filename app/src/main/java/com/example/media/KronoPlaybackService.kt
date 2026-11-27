package com.example.media

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.util.KronoNotificationHelper

class KronoPlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null

  private val reactiveResetListener =
    object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (!isPlaying) {
          KronoAudioReactiveMeter.reset(MediaReactiveChannel.AUDIO)
        }
      }
    }

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    KronoNotificationHelper.ensureChannels(this)
    val notificationProvider =
      DefaultMediaNotificationProvider.Builder(this)
        .setChannelId(KronoNotificationHelper.CHANNEL_MEDIA)
        .build()
        .apply { setSmallIcon(R.drawable.ic_notification_krono) }
    setMediaNotificationProvider(notificationProvider)

    val renderersFactory =
      KronoAudioReactiveMeter.createRenderersFactory(
        context = this,
        channel = MediaReactiveChannel.AUDIO,
        preferExtensions = true,
      )
    val extractorsFactory =
      DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)

    val player =
      ExoPlayer.Builder(this, renderersFactory)
        .setMediaSourceFactory(DefaultMediaSourceFactory(this, extractorsFactory))
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build(),
          /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply { addListener(reactiveResetListener) }

    val sessionActivity =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    mediaSession =
      MediaSession.Builder(this, player)
        .setSessionActivity(sessionActivity)
        .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    KronoAudioReactiveMeter.reset(MediaReactiveChannel.AUDIO)
    mediaSession?.run {
      player.removeListener(reactiveResetListener)
      player.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }
}
