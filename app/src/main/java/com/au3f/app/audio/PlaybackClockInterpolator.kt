package com.au3f.app.audio

const val DEFAULT_VISUAL_LEAD_US = 65_000L
fun visualTime(us: Long, offsetMs: Int) = us + DEFAULT_VISUAL_LEAD_US + offsetMs * 1000L

class PlaybackClockInterpolator {
    private var media = 0L
    private var mono = 0L
    private var last = 0L

    fun reset(us: Long, now: Long) {
        media = us
        mono = now
        last = us
    }

    fun position(now: Long, observedUs: Long? = null): Long {
        var t = media + (now - mono) / 1000L
        if (observedUs != null) {
            val error = observedUs - t
            t += if (kotlin.math.abs(error) > 40_000) error else (error * .15f).toLong()
            media = t
            mono = now
        }
        last = maxOf(last, t)
        return last
    }
}
