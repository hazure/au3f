package com.au3f.app.ui.visualizers

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.au3f.app.audio.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class WaveformPerformanceAndFidelityTest {
    private val c = BackgroundWaveformController()
    private val audio = AudioVisualState().apply { setPlaybackActive(true) }
    private fun draw(gain: Float = 1f) = c.prepare(audio, 1080f, 1600f, 160f, gain, false)

    @Test fun fidelityAndContinuity() {
        for (kind in 0..2) {
            val src = AudioVisualState()
            for (i in src.rawWaveform.indices) {
                val phase = i * 440.0 / 44100 % 1
                src.rawWaveform[i] = when (kind) {
                    0 -> sin(2 * PI * phase).toFloat()
                    1 -> if (phase < .5) 1f else -1f
                    else -> (1 - 4 * abs(phase - .5)).toFloat()
                }
            }
            audio.publishFrame(src)
            assertTrue(draw())
            val lines = c.lineBuffer
            assertEquals(2044, lines.size)
            val start = OscilloscopeTrigger.findRisingEdgeStart(src.rawWaveform)
            for (i in 0..510) {
                val k = i * 4
                assertEquals(i * 1080f / 511, lines[k], .00013f)
                for (j in 0..1) assertTrue(abs(704.0 - src.rawWaveform[start + i + j] * 160.0 - lines[k + 1 + 2 * j]) < 1e-4)
                if (i < 510) {
                    assertEquals(lines[k + 2], lines[k + 4], 0f)
                    assertEquals(lines[k + 3], lines[k + 5], 0f)
                }
            }
        }
    }

    @Test fun skipRepeatedFrames() {
        audio.rawWaveform.fill(.5f)
        assertTrue(draw())
        repeat(100) { assertFalse(draw()) }
        assertEquals(1L, c.searches)
        assertTrue(draw(2f))
        assertEquals(544f, c.lineBuffer[1], 0f)
        assertEquals(1L, c.searches)
        audio.publishFrame(AudioVisualState().apply { rawWaveform.fill(-.5f) })
        assertTrue(draw(2f))
        assertEquals(2L, c.searches)
        assertEquals(864f, c.lineBuffer[1], 0f)
        audio.setPlaybackActive(false)
        assertTrue(draw())
        repeat(20) { assertFalse(draw()) }
        assertEquals(704f, c.lineBuffer[1], 0f)
        assertTrue(c.prepare(audio, 511f, 100f, 10f, 1f, false))
        assertEquals(511f, c.lineBuffer[2042], 0f)
    }

    @Test fun noiseBudget() {
        val random = java.util.Random(124)
        val frames = Array(64) { AudioVisualState().apply {
            for (i in rawWaveform.indices) rawWaveform[i] = random.nextFloat() * 2 - 1
        } }
        repeat(500) { audio.publishFrame(frames[it % 64]); draw(25f) }
        val before = c.searches
        val start = System.nanoTime()
        repeat(5000) {
            audio.publishFrame(frames[it % 64])
            check(draw(25f))
            for (i in 1 until c.lineBuffer.size step 2) check(c.lineBuffer[i] in 0f..1600f)
        }
        val mean = (System.nanoTime() - start) / 5000000000.0
        println("WAVE_MEAN_MS=$mean")
        assertEquals(5000L, c.searches - before)
        assertTrue(mean < .5)
    }

    @Test fun fiveFramesOnePublication() {
        val queue = AudioVisualSyncQueue()
        val frame = AudioVisualState()
        for (i in 1..5) {
            frame.timeUs = i.toLong()
            frame.rawWaveform.fill(i / 10f)
            frame.isLowPassPeak = i < 5
            frame.peakUs = i.toLong()
            frame.peakStrength = if (i == 2) 1f else .5f
            queue.offer(frame)
        }
        val seq = audio.waveformSeq
        queue.drain(5, audio)
        assertEquals(seq + 1, audio.waveformSeq)
        assertTrue(audio.rawWaveform.all { it == .5f })
        assertTrue(audio.isLowPassPeak)
        assertEquals(2L, audio.peakUs)
        queue.drain(6, audio)
        assertEquals(seq + 1, audio.waveformSeq)
        assertFalse(audio.isLowPassPeak)
    }

    @Test fun adaptiveHopUsesContiguousTail() {
        for ((rate, hop) in listOf(44100 to 512, 48000 to 512, 96000 to 1024, 192000 to 2048)) {
            val q = AudioVisualSyncQueue()
            val proc = RhythmAudioProcessor(q)
            proc.configure(AudioProcessor.AudioFormat(rate, 2, C.ENCODING_PCM_16BIT))
            proc.flush(AudioProcessor.StreamMetadata.DEFAULT)
            assertEquals(hop, proc.hopSize)
            val input = ByteBuffer.allocateDirect(8 * hop).order(ByteOrder.nativeOrder())
            for (i in 0 until hop * 2) input.putShort(i.toShort()).putShort(i.toShort())
            input.flip()
            proc.queueInput(input)
            val out = AudioVisualState()
            q.drain((hop - 1) * 1000000L / rate - 1, out)
            assertEquals(0L, out.waveformSeq)
            q.drain((hop - 1) * 1000000L / rate, out)
            assertEquals(1L, out.waveformSeq)
            q.drain(Long.MAX_VALUE, out)
            assertEquals(2L, out.waveformSeq)
            for (i in 0..1023) assertEquals((2 * hop - 1024 + i) / 32768f, out.rawWaveform[i], 0f)
        }
    }
}
