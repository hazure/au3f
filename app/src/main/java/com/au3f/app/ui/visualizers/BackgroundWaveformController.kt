package com.au3f.app.ui.visualizers

import com.au3f.app.audio.AudioVisualState
import com.au3f.app.audio.DISPLAY_POINTS
import com.au3f.app.audio.OscilloscopeTrigger
import kotlin.math.abs

class BackgroundWaveformController {
    val points = FloatArray(DISPLAY_POINTS)

    fun update(audio: AudioVisualState, playing: Boolean, smoothing: Boolean) {
        val samples = audio.rawWaveform
        if (!playing || samples.none { abs(it) >= .005f }) {
            points.fill(0f)
            return
        }
        val start = OscilloscopeTrigger.findRisingEdgeStart(samples)
        System.arraycopy(samples, start, points, 0, DISPLAY_POINTS)
        if (smoothing) {
            for (i in 1 until points.lastIndex) {
                val j = start + i
                points[i] = (samples[j - 1] + 6f * samples[j] + samples[j + 1]) * .125f
            }
        }
    }

    fun amplitudePx(base: Float, gain: Float): Double =
        base.toDouble() * gain.safe(1f).coerceAtLeast(0f)

    fun sampleY(sample: Float, baseline: Float, amplitude: Double, height: Float): Float {
        val displacement = sample * amplitude
        if (!displacement.isFinite()) return baseline
        return (baseline - displacement).coerceIn(0.0, height.toDouble()).toFloat()
    }
}
