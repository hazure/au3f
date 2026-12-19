package com.au3f.app.audio

import kotlin.math.*

class RealtimeBpmAnalyzer(sampleRate: Int) {
    companion object { const val MIN_PEAK_GAP_US = 220_000L }
    private val peaks = LongArray(32)
    internal val votes = FloatArray(200)
    private var head = 0
    var count = 0
        private set
    private var b = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var z1 = 0f
    private var z2 = 0f
    private var release = 0f
    private var envelope = 0f
    private var armed = true
    private var candidate = 0f
    private var confirmations = 0
    var bpm = 0f
        private set
    var confidence = 0f
        private set

    init { reset(sampleRate) }

    fun reset(rate: Int) {
        val w = 2 * PI * 150 / rate
        val alpha = sin(w) / (2 * .7071)
        b = ((1 - cos(w)) / (2 * (1 + alpha))).toFloat()
        a1 = (-2 * cos(w) / (1 + alpha)).toFloat()
        a2 = ((1 - alpha) / (1 + alpha)).toFloat()
        release = exp(-1.0 / rate).toFloat()
        z1 = 0f; z2 = 0f; envelope = 0f; armed = true
        head = 0; count = 0; confirmations = 0
        bpm = 0f; confidence = 0f
        votes.fill(0f)
    }

    fun decay(elapsedSec: Double) {
        val factor = exp(-ln(2.0) * elapsedSec / 16).toFloat()
        for (i in votes.indices) votes[i] *= factor
        confidence *= factor
    }

    fun sample(x: Float, us: Long): Float {
        val y = b * x + z1
        z1 = 2 * b * x - a1 * y + z2
        z2 = b * x - a2 * y
        val level = abs(y)
        envelope = max(level, envelope * release)
        val threshold = max(.06f, envelope * .62f)
        if (level < threshold * .5f) armed = true
        if (!armed || level <= threshold) return 0f
        armed = false
        if (count > 0 && us - peaks[(head + 31) and 31] < MIN_PEAK_GAP_US) return 0f
        for (i in 1..min(count, 12)) {
            val gap = us - peaks[(head - i) and 31]
            if (gap !in 250_000L..3_000_000L) continue
            var tempo = 60_000_000f / gap
            while (tempo < 80) tempo *= 2
            while (tempo > 179.5f) tempo /= 2
            val k = ((tempo - 80) * 2).roundToInt()
            votes[k] += 1f
            if (k > 0) votes[k - 1] += .45f
            if (k < 199) votes[k + 1] += .45f
        }
        peaks[head] = us
        head = (head + 1) and 31
        count = min(32, count + 1)
        if (count >= 3) estimate()
        return (.5f + level * 2f).coerceAtMost(1.8f)
    }

    private fun estimate() {
        var k = 0
        for (i in 1..199) if (votes[i] > votes[k]) k = i
        val center = votes[k]
        if (center < .5f) return
        val left = if (k == 0) 0f else votes[k - 1]
        val right = if (k == 199) 0f else votes[k + 1]
        val offset = .5f * (right - left) / max(1e-6f, 2 * center - left - right)
        val value = (80 + .5f * (k + offset)).coerceIn(80f, 179.5f)
        if (bpm != 0f && abs(value - bpm) > 2.5f) {
            confirmations = if (abs(value - candidate) <= 2.5f) confirmations + 1 else 1
            candidate = value
            if (confirmations < 3) return
        }
        confirmations = 0
        bpm = value
        var rival = 0f
        for (i in votes.indices) if (abs(i - k) > 5) rival = max(rival, votes[i])
        confidence = center / (center + rival + 1)
    }
}
