package com.au3f.app.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class FftProcessorTest {
    @Test fun separatesBandsWithFastAttackAndRelease() {
        val fft = FftProcessor()
        for ((i, hz) in listOf(96, 900, 4800).withIndex()) {
            val s = AudioVisualState()
            val input = FloatArray(1024) { sin(2 * PI * hz * it / 48000).toFloat() }
            fft.analyze(input, 48000, s)
            val levels = listOf(s.bass, s.mid, s.high)
            assertTrue(levels[i] > .6 && levels.sum() - levels[i] < .05)
            val max = s.spectrumBars.max()
            assertEquals(.88f, levels[i], .001f)
            input.fill(0f)
            fft.analyze(input, 48000, s)
            assertEquals(max * .55f, s.spectrumBars.max(), .0001f)
            assertEquals(levels[i] * .55f, listOf(s.bass, s.mid, s.high)[i], .0001f)
        }
    }
}

class AudioVisualSyncQueueTest {
    @Test fun decodedLoopWaitsForPlaybackTransition() {
        val q = AudioVisualSyncQueue()
        val s = AudioVisualState()
        s.timeUs = 11000000
        q.offer(s)
        q.markLoop()
        s.timeUs = 11000
        s.isLowPassPeak = true
        s.peakStrength = 1f
        q.offer(s)
        q.drain(12000000, s)
        assertFalse(s.isLowPassPeak)
        q.startLoop()
        q.drain(12000, s)
        assertTrue(s.isLowPassPeak)
    }

    @Test fun strongestPeakSurvivesLatestSpectrum() {
        val q = AudioVisualSyncQueue()
        val s = AudioVisualState()
        for (i in 1..5) {
            s.timeUs = i * 1000L
            s.peakUs = s.timeUs - 10
            s.isLowPassPeak = i <= 2
            s.peakStrength = 1f / i
            s.spectrumBars[3] = i / 5f
            q.offer(s)
        }
        q.drain(4500, s)
        assertTrue(s.isLowPassPeak)
        assertEquals(990L, s.peakUs)
        assertEquals(.8f, s.spectrumBars[3], .001f)
        q.drain(5000, s)
        assertFalse(s.isLowPassPeak)
        assertEquals(5000L, s.timeUs)
    }
}

class PlaybackClockInterpolatorTest {
    @Test fun monotonicSmoothAndSeek() {
        val clock = PlaybackClockInterpolator()
        clock.reset(0, 0)
        assertEquals(8333L, clock.position(8333333))
        assertEquals(103000L, clock.position(100000000, 120000))
        assertEquals(300000L, clock.position(200000000, 300000))
        assertEquals(300000L, clock.position(201000000, 200000))
        clock.reset(7000, 300000000)
        assertEquals(8000L, clock.position(301000000))
    }
}

class RealtimeBpmAnalyzerTest {
    private val analyzer = RealtimeBpmAnalyzer(8000)
    private fun feed(bpm: Int, seconds: Int, start: Int = 0) {
        for (i in 0 until seconds * 8000) {
            val t = i / 8000.0 % (60.0 / bpm)
            val kick = sin(2 * PI * 70 * t) * exp(-28 * t)
            analyzer.sample(kick.toFloat(), start * 1000000L + i * 125L)
            if (i % 512 == 511) analyzer.decay(.064)
        }
    }
    @Test fun locksAndResets() {
        for (bpm in listOf(120, 124, 138)) {
            feed(bpm, 2)
            assertEquals(bpm.toFloat(), analyzer.bpm, 2f)
            analyzer.reset(8000)
            assertEquals(0, analyzer.count)
            assertEquals(0f, analyzer.bpm, 0f)
            assertTrue(analyzer.votes.all { it == 0f })
        }
    }
    @Test fun boundedAndAdapts() {
        feed(120, 32)
        assertEquals(32, analyzer.count)
        val before = analyzer.votes.max()
        analyzer.decay(16.0)
        assertEquals(before / 2, analyzer.votes.max(), .001f)
        feed(138, 24, 48)
        assertEquals(138f, analyzer.bpm, 2f)
        assertEquals(200, analyzer.votes.size)
    }
    @Test fun realDemoLocksWithinTwoSeconds() {
        val input = ByteBuffer.wrap(BuiltinDemoTrack.wav()).order(ByteOrder.LITTLE_ENDIAN)
        input.position(44)
        analyzer.reset(44100)
        var i = 0L
        while (input.hasRemaining()) {
            analyzer.sample(input.short / 32768f, i * 1000000 / 44100)
            i++
            if (i % 512 == 0L) analyzer.decay(512.0 / 44100)
            if (i == 88200L) assertEquals(124f, analyzer.bpm, 2f)
        }
        assertEquals(124f, analyzer.bpm, 2f)
    }
}

class BpmBeatClockTest {
    @Test fun instantLockDriftAndSeek() {
        val c = BpmBeatClock()
        val s = AudioVisualState().apply { bpm = 120f; isLowPassPeak = true; peakStrength = 1f }
        for (anchor in listOf(0L, 91000000L)) {
            c.reset()
            for (t in listOf(0, 650000, 1150000)) {
                s.peakUs = anchor + t
                c.advance(s.peakUs + 8000, s, BeatTriggerMode.BPM_LOCKED)
            }
            assertTrue(abs(s.beat.onsetTimeUs - s.peakUs) <= 15000)
            s.isLowPassPeak = false
            c.advance(s.peakUs + 501000, s, BeatTriggerMode.BPM_LOCKED)
            assertEquals(anchor + 1650000, s.beat.onsetTimeUs)
            s.isLowPassPeak = true
        }
    }
    @Test fun offsetAndDirectCooldown() {
        assertEquals(165000L, visualTime(0, 100))
        assertEquals(-35000L, visualTime(0, -100))
        val c = BpmBeatClock()
        val s = AudioVisualState().apply { isLowPassPeak = true; peakStrength = 1f }
        for (us in listOf(0L, 100000L, 190000L)) {
            s.peakUs = us
            c.advance(us, s, BeatTriggerMode.DIRECT_PEAK)
        }
        assertEquals(2L, s.beat.sequence)
    }
}
