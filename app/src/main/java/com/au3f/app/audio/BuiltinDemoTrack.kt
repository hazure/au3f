package com.au3f.app.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

object BuiltinDemoTrack {
    const val RATE = 44100
    const val DEMO_BPM = 126
    const val DEMO_TRACK_TITLE = "Neon Switchback ($DEMO_BPM BPM)"
    private const val FRAMES = RATE * 60 * 64 / DEMO_BPM
    private const val BEAT = FRAMES / 64
    private const val EDGE = 154 // 3.49 ms
    private const val VERSION = "switchback-mix-02"

    // D minor: Dm / Bb / F / C, with A major pulling back to the tonic.
    private val roots = intArrayOf(38, 34, 41, 36, 34, 36, 38, 33, 38, 34, 41, 36, 34, 33, 38, 33)
    private val minor = intArrayOf(0, 3, 7, 12)
    private val major = intArrayOf(0, 4, 7, 12)
    private val pattern = intArrayOf(0, 2, 1, 3, 2, 1, 2, 3)
    // Pairs of sixteenth-note positions and MIDI pitches. The answer starts off the beat.
    private val hook = arrayOf(
        intArrayOf(0, 74, 3, 77, 5, 81, 8, 79, 10, 77, 14, 76),
        intArrayOf(1, 74, 4, 77, 6, 74, 9, 70, 12, 72, 14, 74),
        intArrayOf(0, 77, 3, 81, 5, 84, 8, 81, 11, 79, 14, 77),
        intArrayOf(1, 76, 4, 79, 7, 76, 9, 72, 12, 76, 15, 77),
        intArrayOf(0, 74, 3, 77, 5, 82, 8, 81, 10, 77, 13, 74),
        intArrayOf(0, 76, 2, 81, 5, 79, 7, 76, 10, 73, 12, 76, 14, 73)
    )
    private val steps = IntArray(128) { (440.0 * 2.0.pow((it - 69) / 12.0) * 16777216 / RATE).roundToInt() }
    private val ramp = FloatArray(EDGE + 1) { (.5 - .5 * cos(PI * it / EDGE)).toFloat() }
    private val duck = FloatArray(BEAT) {
        when {
            it >= BEAT - EDGE -> .25f + .75f * ramp[BEAT - 1 - it]
            it >= 4410 -> 1f
            else -> (.25 + .75 * (1 - exp(-it / 1300.0)) / (1 - exp(-4410.0 / 1300))).toFloat()
        }
    }
    private val kick = FloatArray(8000) {
        val t = it.toDouble() / RATE
        val cycles = 46 * t + 119 * .007 * (1 - exp(-t / .007))
        (sin(2 * PI * cycles) * exp(-t * 20)).toFloat() * edge(it, 8000)
    }

    private fun edge(i: Int, length: Int) = ramp[minOf(i, length - 1 - i, EDGE)]

    private class Mix {
        val pcm = FloatArray(FRAMES)
        private var lfsr = 0x7fff

        // A quarter-duty pulse uses +1 / -1/3 levels to keep its mean at zero.
        fun tone(at: Int, length: Int, note: Int, level: Float, duty: Int) {
            val step = steps[note]
            var phase = 0
            var clock = at % BEAT
            for (i in 0 until length) {
                val wave = when (duty) {
                    0 -> 1f - abs(phase - 8388608) * (1f / 4194304)
                    25 -> if (phase < 4194304) 1f else -1f / 3
                    else -> if (phase < 8388608) 1f else -1f
                }
                pcm[at + i] += wave * level * edge(i, length) * duck[clock]
                phase = (phase + step) and 0xffffff
                if (++clock == BEAT) clock = 0
            }
        }

        fun noise(at: Int, length: Int, level: Float, divider: Int, rise: Boolean = false) {
            var ticks = 0
            for (i in 0 until length) {
                val progress = i.toFloat() / length
                if (ticks == 0) {
                    val tap = (lfsr xor (lfsr shr 1)) and 1
                    lfsr = (lfsr shr 1) or (tap shl 14)
                    ticks = if (rise) 1 + (31 * (1 - progress)).toInt() else divider
                }
                ticks--
                val env = if (rise) progress else 1 - progress
                val sign = if (lfsr and 1 == 0) -level else level
                pcm[at + i] += sign * env * env * edge(i, length)
            }
        }

        fun arrange() {
            val barSize = BEAT * 4
            for (bar in roots.indices) {
                val start = bar * barSize
                val root = roots[bar]
                val chord = if (root == 38) minor else major
                val drop = bar in 8..13
                val build = bar in 4..7
                // Keep the attack consistent; vary the weight of the kick through its tail.
                val tail = when { drop -> .82f; bar >= 14 -> .42f; else -> .66f }
                for (b in 0..3) {
                    val at = start + b * BEAT
                    for (i in kick.indices) {
                        val blend = ramp[(i - 440).coerceIn(0, EDGE)]
                        pcm[at + i] += kick[i] * (.82f + (tail - .82f) * blend)
                    }
                    if (drop) {
                        tone(at + 440, BEAT * 3 / 5 - 440, root, .23f, 0)
                        tone(at + BEAT * 5 / 8, BEAT / 3, root + if (b == 3) 7 else 12, .20f, 0)
                        noise(at + BEAT / 2, 3300, .13f, 2)
                        if (b % 2 == 1) noise(at + 440, 6300, .26f, 8)
                    } else if (!build || bar != 7 || b < 3) {
                        tone(at + BEAT / 4, BEAT * 2 / 3, root + if (b == 3) 19 else 12,
                            if (bar >= 14) .11f else .15f, 0)
                    }
                }
                if (build) {
                    val rolls = when (bar) { 4 -> 4; 5 -> 8; else -> 16 }
                    for (n in 0 until rolls) {
                        val at = start + n * barSize / rolls
                        noise(at + 440, minOf(5300, barSize / rolls - 560), if (n % 4 == 0) .19f else .12f, 7)
                    }
                }
                if (build || drop) {
                    for (n in 0..15) {
                        if (bar == 7 && n >= 14) break
                        val octave = if (build) 24 + 12 * ((bar - 4) / 2) else 36
                        val pitch = root + octave + chord[pattern[n % 8]]
                        tone(start + n * barSize / 16, barSize / 19, pitch, if (drop) .095f else .115f, 25)
                    }
                }
                if (drop || bar == 2 || bar == 3 || bar == 14) {
                    val line = hook[when { drop -> bar - 8; bar == 3 -> 3; bar == 2 -> 2; else -> 0 }]
                    for (i in line.indices step 2) {
                        if (!drop && i >= 6) break
                        val pos = line[i]
                        val end = if (i + 2 < line.size) line[i + 2] else 16
                        val length = (end - pos) * barSize / 16 - 850
                        val duty = if ((i / 2 + bar) % 3 == 1) 25 else 50
                        tone(start + pos * barSize / 16, length, line[i + 1], if (drop) .235f else .105f, duty)
                    }
                }
            }
            noise(4 * barSize, 4 * barSize - BEAT / 2, .13f, 1, rise = true)
        }
    }

    fun wav(): ByteArray {
        val mix = Mix()
        mix.arrange()
        val pcm = mix.pcm
        var sum = 0.0
        for (i in pcm.indices) {
            val x = pcm[i]
            pcm[i] = x / (1f + .14f * x * x)
            sum += pcm[i]
        }
        val dc = (sum / FRAMES).toFloat()
        var peak = 0f
        for (i in pcm.indices) peak = maxOf(peak, abs(pcm[i] - dc))
        val scale = .76f * 32767 / peak
        val bytes = ByteBuffer.allocate(44 + 2 * FRAMES).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(bytes.capacity() - 8).put("WAVEfmt ".toByteArray())
        bytes.putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(2 * RATE).putShort(2).putShort(16)
        bytes.put("data".toByteArray()).putInt(2 * FRAMES)
        for (i in pcm.indices) bytes.putShort(((pcm[i] - dc) * scale).roundToInt().toShort())
        return bytes.array()
    }

    @Synchronized fun create(cache: File): File {
        val version = "$DEMO_TRACK_TITLE:$VERSION:${roots.contentHashCode()}:${hook.contentDeepHashCode()}"
        val file = File(cache, "demo-${version.hashCode().toUInt().toString(16)}.wav")
        if (file.isFile && file.length() == 44L + 2L * FRAMES) return file
        val tmp = File.createTempFile("demo", ".wav", cache)
        try {
            tmp.writeBytes(wav())
            check(tmp.renameTo(file))
            return file
        } finally { tmp.delete() }
    }
}
