package com.au3f.app.audio

import kotlin.math.*

class BpmBeatClock {
    private var origin = Double.NaN
    private var previousPeak = Long.MIN_VALUE
    private var emitted = Long.MIN_VALUE
    private var mode = BeatTriggerMode.BPM_LOCKED

    fun reset() {
        origin = Double.NaN
        previousPeak = Long.MIN_VALUE
        emitted = Long.MIN_VALUE
    }

    private fun fire(state: AudioVisualState, us: Long, strength: Float) {
        if (mode == BeatTriggerMode.DIRECT_PEAK && emitted != Long.MIN_VALUE && us - emitted < 180_000) return
        emitted = us
        state.beat.onsetTimeUs = us
        state.beat.strength = strength
        state.beat.sequence++
    }

    fun advance(targetUs: Long, s: AudioVisualState, trigger: BeatTriggerMode) {
        if (trigger != mode) { reset(); mode = trigger }
        val period = if (s.bpm > 0) 60_000_000.0 / s.bpm else 500_000.0
        val direct = mode == BeatTriggerMode.DIRECT_PEAK
        if (s.isLowPassPeak) {
            val peak = s.peakUs
            val cycles = (peak - origin) / period
            val err = cycles - round(cycles)
            val matches = previousPeak != Long.MIN_VALUE && abs((peak - previousPeak) / period - 1) < .12
            if (origin.isNaN() || direct || s.bpm <= 0 || (abs(err) > .22 && matches)) {
                origin = peak.toDouble()
                fire(s, peak, s.peakStrength)
            } else if (abs(err) <= .22) {
                // Leave a large unconfirmed displacement intact for the next peak.
                origin += (err * .34).coerceIn(-.15, .15) * period
            }
            previousPeak = peak
        }
        if (origin.isNaN()) { s.beatPhase = 0f; return }
        val cycles = floor((targetUs - origin) / period)
        if (cycles >= 1) {
            origin += cycles * period
            if (!direct && s.bpm > 0) fire(s, origin.roundToLong(), if (s.isLowPassPeak) s.peakStrength else 1f)
        }
        s.beatPhase = ((targetUs - origin) / period).toFloat().coerceIn(0f, .99999994f)
    }
}
