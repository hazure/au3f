package com.au3f.app.ui.visualizers

import com.au3f.app.audio.AudioVisualState
import kotlin.math.*

class BackgroundWaveformController {
    companion object { const val POINT_COUNT = 64 }
    val main = FloatArray(POINT_COUNT)
    val shadow = FloatArray(POINT_COUNT)
    private val window = FloatArray(POINT_COUNT) { max(0.0, sin(PI * it / 63)).pow(1.6).toFloat() }
    private var phase = 0f
    var pulse = 0f
    fun update(delta: Float, audio: AudioVisualState, playing: Boolean) {
        val dt = step(delta)
        phase = (phase + dt * if (playing) 2.4f else .65f) % 62.831852f
        pulse = pulse.safe().coerceIn(0f, 1f) * exp(-7 * dt)
        val fast = 1 - exp(-16 * dt)
        val slow = 1 - exp(-5 * dt)
        for (i in 1 until main.lastIndex) {
            val x = i / 63f
            val bar = audio.spectrumBars[abs(i * 2 - 63) / 2].safe()
            val amp = if (playing) .12f + .55f * audio.bass.safe() + .38f * bar + pulse * .18f else .085f
            val wave = .68f * sin(13 * x + phase) + .32f * sin(27 * x - phase * 1.7f)
            val target = (window[i] * amp * wave).coerceIn(-1f, 1f)
            shadow[i] += (main[i] - shadow[i]) * slow
            main[i] += (target - main[i]) * fast
        }
    }
}
