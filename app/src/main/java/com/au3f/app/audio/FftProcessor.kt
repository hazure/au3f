package com.au3f.app.audio

import kotlin.math.*

const val FFT_SIZE = 1024
const val HOP_SIZE = 512

class FftProcessor {
    private val real = FloatArray(FFT_SIZE)
    private val imag = FloatArray(FFT_SIZE)
    private val hann = FloatArray(FFT_SIZE) { (0.5 - 0.5 * cos(2 * PI * it / (FFT_SIZE - 1))).toFloat() }
    private val twiddle = FloatArray(FFT_SIZE) { cos(2 * PI * it / FFT_SIZE).toFloat() }
    private val reversed = IntArray(FFT_SIZE) { Integer.reverse(it) ushr 22 }
    private val bars = FloatArray(32)
    private val binBar = IntArray(FFT_SIZE / 2)
    private var rate = 0

    private fun smooth(old: Float, power: Float): Float {
        val target = (sqrt(power) * (5f / FFT_SIZE)).coerceAtMost(1f)
        return old + (target - old) * if (target > old) .78f else .095f
    }

    fun analyze(samples: FloatArray, sampleRate: Int, out: AudioVisualState) {
        if (rate != sampleRate) {
            rate = sampleRate
            for (i in 1 until binBar.size) {
                val hz = i * rate.toDouble() / FFT_SIZE
                binBar[i] = (32 * ln(hz / 20) / ln(400.0)).toInt().coerceIn(0, 31)
            }
        }
        for (i in samples.indices) real[reversed[i]] = samples[i] * hann[i]
        imag.fill(0f)
        var half = 1
        while (half < FFT_SIZE) {
            val stride = FFT_SIZE / (2 * half)
            var start = 0
            while (start < FFT_SIZE) {
                for (j in 0 until half) {
                    val a = start + j
                    val b = a + half
                    val c = twiddle[j * stride]
                    val s = twiddle[j * stride + FFT_SIZE / 4]
                    val x = c * real[b] - s * imag[b]
                    val y = s * real[b] + c * imag[b]
                    real[b] = real[a] - x
                    imag[b] = imag[a] - y
                    real[a] += x
                    imag[a] += y
                }
                start += 2 * half
            }
            half *= 2
        }
        bars.fill(0f)
        var low = 0f
        var mid = 0f
        var high = 0f
        for (i in 1 until binBar.size) {
            val hz = i * rate.toFloat() / FFT_SIZE
            if (hz < 20) continue
            if (hz > 8000) break
            val p = real[i] * real[i] + imag[i] * imag[i]
            bars[binBar[i]] += p
            when {
                hz < 250 -> low += p
                hz < 2000 -> mid += p
                else -> high += p
            }
        }
        out.bass = smooth(out.bass, low)
        out.mid = smooth(out.mid, mid)
        out.high = smooth(out.high, high)
        for (i in bars.indices) out.spectrumBars[i] = smooth(out.spectrumBars[i], bars[i])
    }
}
