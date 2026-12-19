package com.au3f.app.audio

enum class BeatTriggerMode { BPM_LOCKED, DIRECT_PEAK }

class BeatEvent {
    var onsetTimeUs = 0L
    var strength = 0f
    var sequence = 0L
}

class AudioVisualState {
    var timeUs = 0L
    var bass = 0f
    var mid = 0f
    var high = 0f
    val spectrumBars = FloatArray(32)
    var bpm = 0f
    var confidence = 0f
    var isLowPassPeak = false
    var peakStrength = 0f
    var peakUs = 0L
    var beatPhase = 0f
    val beat = BeatEvent()

    fun copyFrame(src: AudioVisualState) {
        timeUs = src.timeUs
        bass = src.bass
        mid = src.mid
        high = src.high
        src.spectrumBars.copyInto(spectrumBars)
        bpm = src.bpm
        confidence = src.confidence
        isLowPassPeak = src.isLowPassPeak
        peakStrength = src.peakStrength
        peakUs = src.peakUs
    }
}
