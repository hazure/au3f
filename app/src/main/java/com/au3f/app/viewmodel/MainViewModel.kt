package com.au3f.app.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.au3f.app.audio.*
import com.au3f.app.ui.visualizers.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    val ui = PlayerUiState()
    private val engine = PlayerController(app) { ui.error = it }
    val audio = engine.visual
    val tick = mutableLongStateOf(0L)
    val waveformRevision = mutableLongStateOf(0L)
    val gear = GearBeatPulseController()
    val home = HomeBeatController()
    val play = PlayBeatController()
    val wave = BackgroundWaveformController()
    var gearKickbackAmplitude: Float
        get() = ui.gearKickbackAmplitude
        set(value) { ui.gearKickbackAmplitude = value }
    var waveformAmplitude: Float
        get() = ui.waveformAmplitude
        set(value) { ui.waveformAmplitude = value }
    private var request: Job? = null
    private var demoUri: Uri? = null
    private var last = 0L
    private var sequence = 0L
    private var refreshed = 0L

    init { load(null) }

    fun load(uri: Uri?) {
        request?.cancel()
        request = viewModelScope.launch {
            try {
                val source = uri ?: demoUri ?: withContext(Dispatchers.IO) {
                    Uri.fromFile(BuiltinDemoTrack.create(app.cacheDir))
                }.also { demoUri = it }
                val title = if (uri == null) BuiltinDemoTrack.DEMO_TRACK_TITLE else withContext(Dispatchers.IO) {
                    app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "本地音频"
                }
                ui.error = null
                engine.load(source, uri == null)
                ui.demo = uri == null
                ui.title = title
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ui.error = "无法打开音频，请重新选歌"
            }
        }
    }

    fun toggle() = engine.toggle()
    fun seek(ms: Long) = engine.player.seekTo(ms.coerceIn(0L, ui.duration))

    fun frame(now: Long) {
        val dt = if (last == 0L) 0f else (now - last) * 1e-9f
        last = now
        engine.frame(now, ui.offset, ui.mode)
        val player = engine.player
        if (sequence != audio.beat.sequence) {
            sequence = audio.beat.sequence
            val strength = gearKickbackAmplitude
            gear.trigger(audio.bpm, strength)
            home.trigger(strength)
            play.trigger(strength)
        }
        gear.update(dt)
        home.update(dt)
        play.update(dt)
        audio.setPlaybackActive(player.isPlaying)
        if (ui.wave && waveformRevision.longValue != audio.waveformSeq) {
            waveformRevision.longValue = audio.waveformSeq
        }
        tick.longValue = now
        if (now - refreshed >= 200_000_000L) {
            refreshed = now
            ui.duration = player.duration.coerceAtLeast(0)
            ui.position = player.currentPosition.coerceIn(0L, ui.duration)
            ui.playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED && player.playerError == null
            ui.bpm = audio.bpm.roundToInt()
        }
    }

    override fun onCleared() { engine.release() }
}
