package com.au3f.app.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class RhythmAudioProcessorTest {
    @Test fun emptyPullsPreservePcmAndAnalysis() {
        val queue = AudioVisualSyncQueue()
        val processor = RhythmAudioProcessor(queue)
        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT)
        assertEquals(format, processor.configure(format))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val zero = ByteBuffer.allocateDirect(0)
        repeat(3) {
            processor.queueInput(AudioProcessor.EMPTY_BUFFER)
            processor.queueInput(zero)
            assertFalse(processor.output.hasRemaining())
        }

        val input = ByteBuffer.allocateDirect(4 + FFT_SIZE * 4).order(ByteOrder.nativeOrder())
        input.putInt(1234)
        repeat(FFT_SIZE) { i ->
            val value = (24000 * sin(2 * PI * 96 * i / 48000)).toInt().toShort()
            input.putShort(value).putShort(value)
        }
        input.flip()
        input.position(4)
        val expected = input.duplicate()
        processor.queueInput(input)
        assertFalse(input.hasRemaining())
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        processor.queueInput(zero)
        val output = processor.output
        assertEquals(0, output.position())
        assertEquals(expected, output)
        val frame = AudioVisualState()
        queue.drain(Long.MAX_VALUE, frame)
        assertEquals((FFT_SIZE - 1) * 1_000_000L / 48000, frame.timeUs)
        assertTrue(frame.bass > .4f && frame.bass > frame.mid)
        assertTrue(frame.spectrumBars.any { it > 0f })
    }

    @Test fun bypassesUnsupportedPcmAndAcceptsConvertedSamples() {
        for (encoding in intArrayOf(C.ENCODING_PCM_8BIT, C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT)) {
            val format = AudioProcessor.AudioFormat(48000, 1, encoding)
            val queue = AudioVisualSyncQueue()
            val processor = RhythmAudioProcessor(queue)
            assertSame(AudioProcessor.AudioFormat.NOT_SET, processor.configure(format))
            assertFalse(processor.isActive)
            val converter = ToInt16PcmAudioProcessor()
            val pcm = converter.configure(format)
            assertEquals(C.ENCODING_PCM_16BIT, pcm.encoding)
            converter.flush(AudioProcessor.StreamMetadata.DEFAULT)
            processor.configure(pcm)
            processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
            val input = ByteBuffer.allocateDirect(format.bytesPerFrame * HOP_SIZE).order(ByteOrder.nativeOrder())
            repeat(HOP_SIZE) {
                when (encoding) {
                    C.ENCODING_PCM_8BIT -> input.put(0xC0.toByte())
                    C.ENCODING_PCM_24BIT -> input.put(0).put(0).put(0x40)
                    C.ENCODING_PCM_32BIT -> input.putInt(0x40000000)
                    C.ENCODING_PCM_FLOAT -> input.putFloat(.5f)
                }
            }
            input.flip()
            converter.queueInput(input)
            processor.queueInput(converter.output)
            val output = processor.output.order(ByteOrder.nativeOrder())
            assertEquals(HOP_SIZE * 2, output.remaining())
            assertTrue(output.short.toInt() in 16383..16384)
            val frame = AudioVisualState()
            queue.drain(Long.MAX_VALUE, frame)
            assertEquals((HOP_SIZE - 1) * 1_000_000L / 48000, frame.timeUs)
        }
    }
}
