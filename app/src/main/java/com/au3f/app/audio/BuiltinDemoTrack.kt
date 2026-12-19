package com.au3f.app.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

object BuiltinDemoTrack {
    const val RATE = 44100
    fun wav(): ByteArray {
        val frames = (RATE * 60.0 * 32 / 124).roundToInt()
        val bytes = ByteBuffer.allocate(44 + 2 * frames).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(bytes.capacity() - 8).put("WAVEfmt ".toByteArray())
        bytes.putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(2 * RATE).putShort(2).putShort(16)
        bytes.put("data".toByteArray()).putInt(2 * frames)
        val notes = doubleArrayOf(220.0, 261.6, 329.6, 293.7, 220.0, 261.6, 329.6, 293.7,
            220.0, 329.6, 392.0, 329.6, 220.0, 329.6, 392.0, 329.6,
            110.0, 130.8, 146.8, 164.8, 220.0, 164.8, 146.8, 130.8,
            0.0, 0.0, 0.0, 0.0, 329.6, 392.0, 220.0, 0.0)
        var register = 0x7fff
        for (beat in notes.indices) {
            val length = ((beat + 1) * frames / 32.0).roundToInt() - (beat * frames / 32.0).roundToInt()
            val divider = if (beat % 2 == 0) 4 else 32
            for (j in 0 until length) {
                val t = j.toDouble() / RATE
                val phase = t * notes[beat] % 1.0
                val carrier = when (beat) {
                    in 0..7, 28 -> sin(2 * PI * phase)
                    in 8..11, 29 -> if (phase < .5) 1.0 else -1.0
                    in 12..15 -> if (phase < .25) 1.0 else -1.0
                    in 16..23, 30 -> 1 - 4 * abs(phase - .5)
                    else -> {
                        if (j % divider == 0) {
                            val tap = (register xor (register shr 1)) and 1
                            register = (register shr 1) or (tap shl 14)
                        }
                        if (register and 1 == 0) -1.0 else 1.0
                    }
                }
                // Leave 440 ms of untouched carrier between the kick and the loop seam.
                val kick = if (t < .042) .90 * sin(2 * PI * 72 * t) * min(1.0, (.042 - t) / .015) else 0.0
                val edge = minOf(1.0, j / 40.0, (length - 1 - j) / 60.0)
                val gain = if (t < .042) .1 + .3 * (t / .042).pow(8) else .4
                val sample = (kick + gain * carrier).coerceIn(-1.0, 1.0) * edge
                bytes.putShort((sample * 32767).roundToInt().toShort())
            }
        }
        return bytes.array()
    }

    fun create(cache: File): File {
        val file = File(cache, "demo-124.wav")
        val tmp = File.createTempFile("demo", ".wav", cache)
        try {
            tmp.writeBytes(wav())
            check(tmp.renameTo(file))
            return file
        } finally { tmp.delete() }
    }
}
