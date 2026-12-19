package com.au3f.app.ui.components

import android.graphics.Paint
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import com.au3f.app.audio.BeatTriggerMode
import com.au3f.app.viewmodel.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun SettingsBottomSheet(vm: MainViewModel, show: Boolean, close: () -> Unit) {
    val u = vm.ui
    OverlayBottomSheet(show = show, title = "律动设置", onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            SmallTitle("视觉与主题")
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(vertical = 12.dp)) {
                TabRowWithContour(listOf("齿轮", "主页", "播放"), u.icon.ordinal, { u.icon = RhythmIconType.entries[it] }, Modifier.fillMaxWidth().padding(horizontal = 12.dp))
                SwitchPreference(u.sub, { u.sub = it }, "显示左上角辅助图标")
                SwitchPreference(u.wave, { u.wave = it }, "显示背景波形")
                if (u.wave) {
                    WaveformAmplitude(vm)
                    SwitchPreference(u.waveformSmoothingEnabled, { u.waveformSmoothingEnabled = it }, "波形平滑处理")
                }
                TabRowWithContour(listOf("深色", "跟随系统", "浅色"), u.theme.ordinal, { u.theme = AppThemeMode.entries[it] }, Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            }
            SmallTitle("节奏引擎调校")
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                TabRowWithContour(listOf("BPM 锁相", "低通直触"), u.mode.ordinal, { u.mode = BeatTriggerMode.entries[it] }, Modifier.fillMaxWidth())
                Text("齿轮卡回与律动幅度 · ${(u.amplitude * 100).roundToInt()}%", Modifier.padding(vertical = 12.dp))
                Slider(u.amplitude, { u.amplitude = it }, Modifier.fillMaxWidth(), valueRange = .5f..1.8f)
                Text("音画延迟补偿 · ${if (u.offset > 0) "+" else ""}${u.offset} ms", Modifier.padding(vertical = 12.dp))
                Slider(u.offset.toFloat(), { u.offset = (it / 5).roundToInt() * 5 }, Modifier.fillMaxWidth(), valueRange = -300f..300f, steps = 119)
                Text("左滑画面变晚（适配蓝牙）· 右滑画面提前", Modifier.padding(top = 8.dp), fontSize = 12.sp)
            }
            SmallTitle("实时音频监控")
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) { Monitor(vm) }
        }
    }
}

@Composable
private fun WaveformAmplitude(vm: MainViewModel) {
    val gain = vm.waveformAmplitude
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("背景波形幅度")
            Text("${(gain * 100).roundToInt()}%")
        }
        Slider(gain, { vm.waveformAmplitude = (it * 10).roundToInt() / 10f },
            Modifier.fillMaxWidth().padding(top = 10.dp), valueRange = 2f..5f, steps = 29)
    }
}

@Composable
private fun Monitor(vm: MainViewModel) {
    val colors = MiuixTheme.colorScheme
    val ink = colors.onSurfaceContainer
    val bar = colors.primary
    val base = ink.copy(alpha = .09f)
    val paint = remember(ink) { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink.toArgb() } }
    val labels = remember { arrayOf("Bass", "Mid", "High") }
    val tempos = remember { Array(181) { "$it BPM" } }
    val confidence = remember { Array(101) { "置信度 $it%" } }
    Canvas(Modifier.fillMaxWidth().height(144.dp)) {
        vm.tick.longValue
        val a = vm.audio
        val canvas = drawContext.canvas.nativeCanvas
        paint.textSize = 13.sp.toPx()
        val row = size.height / 5
        for (i in 0..3) {
            val x = if (i == 3) 0f else 52.dp.toPx()
            val y = row * if (i == 3) 4.4f else i + .4f
            val value = when (i) { 0 -> a.bass; 1 -> a.mid; 2 -> a.high; else -> a.beatPhase }
            if (i < 3) canvas.drawText(labels[i], 0f, y + 7.dp.toPx(), paint)
            val w = size.width - x
            drawRect(base, Offset(x, y), Size(w, 5.dp.toPx()))
            drawRect(bar, Offset(x, y), Size(w * value, 5.dp.toPx()))
        }
        canvas.drawText(tempos[a.bpm.roundToInt().coerceIn(0, 180)], 0f, row * 3.9f, paint)
        canvas.drawText(confidence[(a.confidence * 100).roundToInt().coerceIn(0, 100)], size.width * .48f, row * 3.9f, paint)
    }
}
