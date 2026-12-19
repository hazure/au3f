package com.au3f.app.ui.visualizers

import com.au3f.app.audio.AudioVisualState
import kotlin.math.*

class BackgroundWaveformController {
    companion object { const val POINT_COUNT = 64 }
    val main = FloatArray(POINT_COUNT)
    val shadow = FloatArray(POINT_COUNT)
    private val window = FloatArray(POINT_COUNT) { max(0.0, sin(PI * it / 63)).pow(1.6).toFloat() }
    private var phase = 0f
    private var activeTime = 0f
    private var beatAge = .14f
    private var peak = 0f
    var pulse = 0f
        private set

    fun onBeat(strength: Float) {
        peak = strength.safe().coerceIn(0f, 1f)
        pulse = peak
        beatAge = 0f
    }

    fun amplitudePx(base: Float, height: Float, gain: Float): Float {
        val active = (base * gain.safe(2f).coerceIn(2f, 5f)).coerceAtMost(height * .36f)
        return base + (active - base) * smooth(activeTime / .06f)
    }

    fun update(delta: Float, audio: AudioVisualState, playing: Boolean) {
        val dt = step(delta)
        val bass = audio.bass.safe().coerceIn(0f, 1f)
        val mid = audio.mid.safe().coerceIn(0f, 1f)
        val high = audio.high.safe().coerceIn(0f, 1f)
        activeTime = if (playing) min(.06f, activeTime + dt) else 0f
        val speed = if (playing) 3.8f + bass * 3.4f else .65f
        phase = (phase + dt * speed) % (40 * PI).toFloat()
        val remaining = 1f - beatAge / .14f
        pulse = peak * remaining * remaining * remaining
        beatAge = min(.14f, beatAge + dt)
        val attack = 1f - exp(-55f * dt)
        val release = 1f - exp(-28f * dt)
        val ghost = 1f - exp(-18f * dt)
        for (i in 1 until main.lastIndex) {
            val u = i / 63f
            val wave = if (playing) {
                val angle = u * 2f * PI.toFloat()
                val lowWave = bass * .72f * sin(angle * 1.8f - phase * 1.15f)
                val midWave = mid * .48f * sin(angle * 3.6f + phase * 1.6f)
                val highWave = high * .25f * sin(angle * 7.2f - phase * 2.3f)
                val bar = audio.spectrumBars[abs(i * 2 - 63) / 2].safe().coerceIn(0f, 1f)
                val spectrumMod = 1f + .38f * bar + .18f * pulse
                tanh((lowWave + midWave + highWave) * spectrumMod * 1.15f)
            } else .085f * (.68f * sin(13 * u + phase) + .32f * sin(27 * u - phase * 1.7f))
            val target = window[i] * wave
            shadow[i] += (main[i] - shadow[i]) * ghost
            val alpha = if (abs(target) >= abs(main[i])) attack else release
            main[i] += (target - main[i]) * alpha
        }
    }
}
