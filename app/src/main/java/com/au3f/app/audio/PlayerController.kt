package com.au3f.app.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.*
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

@UnstableApi
class PlayerController(context: Context, private val reportError: (String?) -> Unit) : Player.Listener {
    val visual = AudioVisualState()
    private val empty = AudioVisualState()
    private val queue = AudioVisualSyncQueue()
    private val processor = RhythmAudioProcessor(queue)
    private val clock = PlaybackClockInterpolator()
    private val beat = BpmBeatClock()
    private var observed = 0L
    private val factory = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean,
                                    enableAudioOutputPlaybackParams: Boolean): AudioSink =
            DefaultAudioSink.Builder(context).setEnableFloatOutput(false)
                .setAudioProcessors(arrayOf(ToInt16PcmAudioProcessor(), processor)).build()
    }
    val player = ExoPlayer.Builder(context, factory).build().apply {
        setAudioAttributes(AudioAttributes.DEFAULT, true)
        setHandleAudioBecomingNoisy(true)
        addListener(this@PlayerController)
    }

    fun load(uri: Uri, demo: Boolean) {
        player.stop()
        anchor(0)
        player.repeatMode = if (demo) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()
    }

    fun toggle() {
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) player.pause()
        else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    private fun anchor(us: Long, loop: Boolean = false) {
        if (loop) queue.startLoop() else processor.anchor(us)
        visual.copyFrame(empty)
        visual.beatPhase = 0f
        beat.reset()
        observed = System.nanoTime()
        clock.reset(us, observed)
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
        anchor(newPosition.positionMs * 1000L, reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION)
    }

    override fun onPlayerError(error: PlaybackException) {
        Log.e("Au3fPlayer", "Playback error: ${error.errorCodeName}", error)
        reportError("播放失败 (${error.errorCodeName})")
    }

    override fun onPlayerErrorChanged(error: PlaybackException?) {
        if (error == null) reportError(null)
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        observed = System.nanoTime()
        clock.reset(player.currentPosition * 1000L, observed)
    }

    fun frame(now: Long, offsetMs: Int, mode: BeatTriggerMode) {
        if (!player.isPlaying) return
        val time = if (now - observed >= 100_000_000L) {
            observed = now
            clock.position(now, player.currentPosition * 1000L)
        } else clock.position(now)
        val target = visualTime(time, offsetMs)
        queue.drain(target, visual)
        beat.advance(target, visual, mode)
    }

    fun release() {
        player.removeListener(this)
        player.release()
    }
}
