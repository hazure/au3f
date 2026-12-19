package com.au3f.app.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

object BuiltinDemoTrack {
    const val RATE = 44100
    fun wav(): ByteArray {
        val frames = (RATE * 60.0 * 24 / 124).roundToInt()
        val bytes = ByteBuffer.allocate(44 + 2 * frames).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(bytes.capacity() - 8).put("WAVEfmt ".toByteArray())
        bytes.putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(2 * RATE).putShort(2).putShort(16)
        bytes.put("data".toByteArray()).putInt(2 * frames)
        val roots = doubleArrayOf(65.41, 55.0, 43.65, 49.0)
        for (i in 0 until frames) {
            val beat = i * 24.0 / frames
            val t = (beat % 1) * 60 / 124
            val f = roots[beat.toInt() / 4 % 4]
            val kick = .78 * sin(2 * PI * (52 * t + 2 * (1 - exp(-50 * t)))) * exp(-22 * t)
            val chord = .05 * sin(2 * PI * f * t) + .06 * (sin(8 * PI * f * t) + sin(12 * PI * f * t))
            val hat = .09 * sin(2 * PI * 7100 * t) * exp(-95 * (t % (30.0 / 124)))
            bytes.putShort(((kick + chord * sin(PI * (beat % 1)) + hat) * 31000).toInt().toShort())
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
