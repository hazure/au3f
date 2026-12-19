package com.au3f.app.audio

class AudioVisualSyncQueue {
    private val ring = Array(1024) { AudioVisualState() }
    private var read = 0
    private var size = 0

    private var beforeLoop = -1

    @Synchronized fun clear() { read = 0; size = 0; beforeLoop = -1 }

    // The decoder may already be writing the next iteration while the speaker plays the tail.
    @Synchronized fun markLoop() { beforeLoop = size }

    @Synchronized fun startLoop() {
        if (beforeLoop > 0) {
            read = (read + beforeLoop) % ring.size
            size -= beforeLoop
        }
        beforeLoop = -1
    }

    @Synchronized fun offer(frame: AudioVisualState) {
        if (size == ring.size) {
            read = (read + 1) % ring.size
            size--
            if (beforeLoop > 0) beforeLoop--
        }
        ring[(read + size) % ring.size].copyFrame(frame)
        size++
    }

    @Synchronized fun drain(targetUs: Long, out: AudioVisualState) {
        var strongest = 0f
        var onset = 0L
        var last: AudioVisualState? = null
        while (size > 0 && beforeLoop != 0) {
            val frame = ring[read]
            if (frame.timeUs > targetUs) break
            if (frame.isLowPassPeak && frame.peakStrength > strongest) {
                strongest = frame.peakStrength
                onset = frame.peakUs
            }
            last = frame
            if (beforeLoop > 0) beforeLoop--
            read = (read + 1) % ring.size
            size--
        }
        // Copy once while the slot is still protected against producer reuse.
        if (last != null) out.publishFrame(last)
        out.isLowPassPeak = strongest > 0f
        out.peakStrength = strongest
        out.peakUs = onset
    }
}
