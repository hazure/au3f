package com.au3f.app.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

@UnstableApi
class RhythmAudioProcessor(private val queue: AudioVisualSyncQueue) : BaseAudioProcessor() {
    private val window = FloatArray(FFT_SIZE)
    private val fft = FftProcessor()
    private val analyzer = RealtimeBpmAnalyzer(48000)
    private val frame = AudioVisualState()
    private val empty = AudioVisualState()
    internal var hopSize = HOP_SIZE
        private set
    private var untilAnalysis = HOP_SIZE
    private var processedFrames = 0L
    private var baseMediaTimeUs = 0L
    private var rate = 48000

    override fun onConfigure(input: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (input.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        return input
    }

    @Synchronized fun anchor(us: Long) {
        queue.clear()
        restart(us)
    }

    private fun restart(us: Long) {
        baseMediaTimeUs = us
        processedFrames = 0L
        window.fill(0f)
        hopSize = when {
            rate <= 48000 -> HOP_SIZE
            rate <= 96000 -> FFT_SIZE
            else -> 2 * FFT_SIZE
        }
        untilAnalysis = hopSize
        frame.copyFrame(empty)
        analyzer.reset(rate)
    }

    @Synchronized override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        if (inputAudioFormat.sampleRate > 0) rate = inputAudioFormat.sampleRate
        val offset = streamMetadata.positionOffsetUs
        if (offset == 0L && processedFrames > 0) {
            queue.markLoop()
            restart(offset)
        } else anchor(offset)
    }

    @Synchronized override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val channels = inputAudioFormat.channelCount
        var index = inputBuffer.position()
        while (index + 2 * channels <= inputBuffer.limit()) {
            var sample = 0f
            repeat(channels) {
                sample += inputBuffer.getShort(index)
                index += 2
            }
            sample /= 32768f * channels
            val us = baseMediaTimeUs + processedFrames * 1_000_000L / rate
            val peak = analyzer.sample(sample, us)
            if (peak > 0) {
                frame.peakUs = us
                frame.isLowPassPeak = true
                frame.peakStrength = peak
            }
            // At high rates keep the last contiguous FFT window, never decimate PCM.
            if (untilAnalysis <= FFT_SIZE) window[FFT_SIZE - untilAnalysis] = sample
            untilAnalysis--
            processedFrames++
            if (untilAnalysis == 0) {
                analyzer.decay(hopSize.toDouble() / rate)
                System.arraycopy(window, 0, frame.rawWaveform, 0, RAW_WAVEFORM_CAPTURE_SIZE)
                fft.analyze(window, rate, frame)
                frame.timeUs = us
                frame.bpm = analyzer.bpm
                frame.confidence = analyzer.confidence
                queue.offer(frame)
                frame.isLowPassPeak = false
                frame.peakStrength = 0f
                if (hopSize == HOP_SIZE) System.arraycopy(window, HOP_SIZE, window, 0, HOP_SIZE)
                untilAnalysis = hopSize
            }
        }
        val output = replaceOutputBuffer(remaining)
        output.put(inputBuffer)
        output.flip()
    }
}
