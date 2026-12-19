package com.au3f.app.viewmodel

import androidx.compose.runtime.*
import com.au3f.app.audio.BeatTriggerMode
import com.au3f.app.audio.BuiltinDemoTrack

class PlayerUiState {
    var theme by mutableStateOf(AppThemeMode.DARK)
    var icon by mutableStateOf(RhythmIconType.GEAR)
    var sub by mutableStateOf(true)
    var waveformSmoothingEnabled by mutableStateOf(false)
    var wave by mutableStateOf(true)
    private var waveGain by mutableFloatStateOf(1f)
    var waveformAmplitude: Float
        get() = waveGain
        set(value) { if (value.isFinite() && value >= 0f) waveGain = value }
    private var gearGain by mutableFloatStateOf(2f)
    var gearKickbackAmplitude: Float
        get() = gearGain
        set(value) { if (value.isFinite() && value >= 0f) gearGain = value }
    var mode by mutableStateOf(BeatTriggerMode.BPM_LOCKED)
    var offset by mutableIntStateOf(0)
    var demo by mutableStateOf(true)
    var title by mutableStateOf(BuiltinDemoTrack.DEMO_TRACK_TITLE)
    var playing by mutableStateOf(false)
    var position by mutableLongStateOf(0)
    var duration by mutableLongStateOf(0)
    var bpm by mutableIntStateOf(0)
    var error by mutableStateOf<String?>(null)
}

private val percentSyntax = Regex("[0-9]+(?:[.][0-9]+)?")

fun parsePercent(text: String): Float? {
    val digits = text.trim()
    if (!percentSyntax.matches(digits)) return null
    val percent = digits.toFloatOrNull() ?: return null
    if (!percent.isFinite()) return null
    val gain = percent / 100f
    if (gain == 0f && digits.any { it in '1'..'9' }) return null
    return gain
}

fun percentLabel(gain: Float): String = gain.toString().toBigDecimal().movePointRight(2)
    .stripTrailingZeros().toPlainString()
