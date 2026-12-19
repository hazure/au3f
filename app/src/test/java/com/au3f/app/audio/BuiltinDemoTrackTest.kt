package com.au3f.app.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class BuiltinDemoTrackTest {
    @get:Rule val folder = TemporaryFolder()
    private val rate = 44100
    private val frames = (rate * 60.0 * 64 / BuiltinDemoTrack.DEMO_BPM).roundToInt()

    @Test fun formatDynamicsAndLock() {
        val start = System.nanoTime()
        val data = BuiltinDemoTrack.wav()
        val ms = (System.nanoTime() - start) / 1e6
        println("DEMO cold synthesis ms=$ms")
        val wav = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(44 + 2 * frames, data.size)
        assertEquals("RIFF", String(data, 0, 4))
        assertEquals(data.size - 8, wav.getInt(4))
        assertEquals("WAVEfmt ", String(data, 8, 8))
        assertEquals(16, wav.getInt(16))
        assertEquals(1, wav.getShort(20).toInt())
        assertEquals(1, wav.getShort(22).toInt())
        assertEquals(rate, wav.getInt(24))
        assertEquals(rate * 2, wav.getInt(28))
        assertEquals(2, wav.getShort(32).toInt())
        assertEquals(16, wav.getShort(34).toInt())
        assertEquals("data", String(data, 36, 4))
        assertEquals(2 * frames, wav.getInt(40))
        assertEquals(wav.getShort(44), wav.getShort(data.size - 2))
        val analyzer = RealtimeBpmAnalyzer(rate)
        val energy = DoubleArray(16)
        var peak = 0f
        var sum = 0.0
        var locked = -1
        for (i in 0 until frames) {
            val x = wav.getShort(44 + 2 * i) / 32768f
            peak = max(peak, abs(x))
            sum += x
            energy[i * 16 / frames] += x.toDouble() * x
            analyzer.sample(x, i * 1000000L / rate)
            if (i % 512 == 511) analyzer.decay(512.0 / rate)
            if (locked < 0 && abs(analyzer.bpm - BuiltinDemoTrack.DEMO_BPM) <= 2) locked = i
            if (i in rate * 2..rate * 5 / 2 && i % 4410 == 0) assertEquals(BuiltinDemoTrack.DEMO_BPM.toFloat(), analyzer.bpm, 2f)
        }
        fun rms(a: Int, b: Int) = sqrt((a until b).sumOf { energy[it] } / ((b - a) * frames / 16))
        println("DEMO peak=$peak dc=${sum / frames} intro=${rms(0,4)} drop=${rms(8,14)} outro=${rms(14,16)} lock=${locked.toDouble()/rate} final=${analyzer.bpm}")
        assertTrue(peak in .72f.. .80f)
        assertTrue(abs(sum / frames) < .0001)
        assertTrue(locked in 1..2 * rate)
        assertTrue(rms(8,14) > 1.25 * rms(0,4))
        assertTrue(rms(8,14) > 1.5 * rms(14,16))
        assertTrue("Synthesis took $ms ms", ms < 200)
    }

    @Test fun cachedFileIsReused() {
        val file = BuiltinDemoTrack.create(folder.root)
        assertEquals(44L + 2L * frames, file.length())
        assertTrue(file.setLastModified(1000000000000L))
        assertEquals(file, BuiltinDemoTrack.create(folder.root))
        assertEquals(1000000000000L, file.lastModified())
    }
}
