package com.au3f.app.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class BuiltinDemoTrackTest {
    private val wav = ByteBuffer.wrap(BuiltinDemoTrack.wav()).order(ByteOrder.LITTLE_ENDIAN)
    private fun sample(i: Int) = wav.getShort(44 + i * 2) / 32768.0
    private fun section(beat: Int) = DoubleArray(13230) { sample((beat * 44100.0 * 60 / 124).roundToInt() + 4410 + it) }

    @Test fun formatAndSections() {
        assertEquals("RIFF", String(wav.array(), 0, 4))
        assertEquals("WAVE", String(wav.array(), 8, 4))
        assertEquals(44100, wav.getInt(24))
        assertEquals(16, wav.getShort(34).toInt())
        assertEquals(wav.capacity() - 44, wav.getInt(40))
        assertEquals(32 * 60.0 / 124, wav.getInt(40) / 88200.0, 1.0 / 44100)
        assertEquals(0.0, sample(0), 0.0)
        assertEquals(0, wav.getShort(wav.capacity() - 2).toInt())
        val sine = section(0)
        for (i in sine.indices) assertEquals(.4 * sin(2 * PI * 220 * i / 44100), sine[i], .0001)
        for (beat in listOf(8, 12, 29)) {
            val x = section(beat)
            assertTrue(x.all { abs(it) in .399.. .401 })
            assertEquals(if (beat == 12) .25 else .5, x.count { it > 0 }.toDouble() / x.size, .005)
        }
        val tri = section(16)
        assertTrue((1 until tri.size).count { abs(abs(tri[it] - tri[it - 1]) - 1.6 * 110 / 44100) < .00005 } > tri.size * .99)
        fun flips(beat: Int): Int {
            val x = section(beat)
            assertTrue(x.all { abs(it) in .399.. .401 })
            return (1 until x.size).count { x[it] != x[it - 1] }
        }
        assertTrue(flips(24) > 5 * flips(25))
    }

    @Test fun locksEarly() {
        val analyzer = RealtimeBpmAnalyzer(44100)
        repeat(110250) { i ->
            analyzer.sample(sample(i).toFloat(), i * 1000000L / 44100)
            if (i % 512 == 511) analyzer.decay(512.0 / 44100)
            if (i >= 88199 && i % 4410 == 4409) assertEquals(124f, analyzer.bpm, 2f)
        }
    }
}
