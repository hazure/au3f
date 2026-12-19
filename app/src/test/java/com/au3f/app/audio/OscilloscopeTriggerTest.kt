package com.au3f.app.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class OscilloscopeTriggerTest {
    @Test fun phaseLock() {
        for (kind in 0..3) {
            var reference: FloatArray? = null
            for (offset in listOf(.013, .137, .293, .572, .824)) {
                val data = FloatArray(1024) {
                    val p = (offset + it * 440.0 / 44100) % 1
                    when (kind) {
                        0 -> sin(2 * PI * p).toFloat()
                        1 -> if (p < .5) 1f else -1f
                        2 -> if (p < .25) 1f else -1f
                        else -> (1 - 4 * abs(p - .5)).toFloat()
                    }
                }
                val start = OscilloscopeTrigger.findRisingEdgeStart(data)
                assertTrue(start > 0 && data[start - 1] < 0 && data[start] >= 0)
                val x = data.copyOfRange(start, start + 512)
                val y = reference ?: x.also { reference = it }
                val a = x.average(); val b = y.average()
                val xy = x.indices.sumOf { (x[it] - a) * (y[it] - b) }
                val xx = x.sumOf { (it - a).pow(2) }; val yy = y.sumOf { (it - b).pow(2) }
                assertTrue("kind=$kind offset=$offset", xy / sqrt(xx * yy) > .98)
            }
        }
    }

    @Test fun unwindowedSquareThroughQueue() {
        val queue = AudioVisualSyncQueue()
        val processor = RhythmAudioProcessor(queue)
        processor.configure(AudioProcessor.AudioFormat(44100, 1, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val input = ByteBuffer.allocateDirect(3072).order(ByteOrder.nativeOrder())
        val expected = FloatArray(1024) { if (it * 440 % 44100 < 22050) .5f else -.5f }
        expected.forEach { input.putShort((it * 32768).toInt().toShort()) }
        repeat(512) { input.putShort(0) }
        input.flip()
        processor.queueInput(input)
        val out = AudioVisualState()
        queue.drain(1023L * 1000000 / 44100, out)
        assertArrayEquals(expected, out.rawWaveform, 0f)
        queue.drain(Long.MAX_VALUE, out)
        assertArrayEquals(expected.copyOfRange(512, 1024), out.rawWaveform.copyOf(512), 0f)
    }

    @Test fun silenceHysteresisAndNoise() {
        val data = FloatArray(1024)
        assertEquals(0, OscilloscopeTrigger.findRisingEdgeStart(data))
        data[0] = -.002f; data[3] = -.6f
        assertEquals(4, OscilloscopeTrigger.findRisingEdgeStart(data))
        var r = 32767
        repeat(40) {
            for (i in data.indices) {
                r = (r shr 1) or (((r xor (r shr 1)) and 1) shl 14)
                data[i] = if (r and 1 == 1) .4f else -.4f
            }
            assertTrue(OscilloscopeTrigger.findRisingEdgeStart(data) in 0..512)
        }
    }
}
