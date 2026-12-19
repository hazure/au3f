package com.au3f.app.viewmodel

import androidx.compose.runtime.*
import com.au3f.app.audio.BeatTriggerMode

class PlayerUiState {
    var theme by mutableStateOf(AppThemeMode.DARK)
    var icon by mutableStateOf(RhythmIconType.GEAR)
    var sub by mutableStateOf(true)
    var waveformSmoothingEnabled by mutableStateOf(false)
    var wave by mutableStateOf(true)
    private var waveGain by mutableFloatStateOf(2f)
    var waveformAmplitude: Float
        get() = waveGain
        set(value) { waveGain = if (value.isNaN()) 2f else value.coerceIn(2f, 5f) }
    var mode by mutableStateOf(BeatTriggerMode.BPM_LOCKED)
    var amplitude by mutableFloatStateOf(1f)
    var offset by mutableIntStateOf(0)
    var demo by mutableStateOf(true)
    var title by mutableStateOf("Chiptune Wave Demo (124 BPM)")
    var playing by mutableStateOf(false)
    var position by mutableLongStateOf(0)
    var duration by mutableLongStateOf(0)
    var bpm by mutableIntStateOf(0)
    var error by mutableStateOf<String?>(null)
}
