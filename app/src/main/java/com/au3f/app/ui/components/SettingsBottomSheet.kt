package com.au3f.app.ui.components

import android.graphics.Paint
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            SmallTitle("视觉与主题")
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(vertical = 12.dp)) {
                TabRowWithContour(listOf("齿轮", "主页", "播放"), u.icon.ordinal, { u.icon = RhythmIconType.entries[it] }, Modifier.fillMaxWidth().padding(horizontal = 12.dp))
                SwitchPreference(u.sub, { u.sub = it }, "显示左上角辅助图标")
                SwitchPreference(u.wave, { u.wave = it }, "显示背景波形")
                if (u.wave) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        UnlimitedPercentControl("背景波形幅度", vm.waveformAmplitude, .5f, 3f) {
                            vm.waveformAmplitude = it
                        }
                    }
                    SwitchPreference(u.waveformSmoothingEnabled, { u.waveformSmoothingEnabled = it }, "波形平滑处理")
                }
                TabRowWithContour(listOf("深色", "跟随系统", "浅色"), u.theme.ordinal, { u.theme = AppThemeMode.entries[it] }, Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            }
            SmallTitle("节奏引擎调校")
            Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                TabRowWithContour(listOf("BPM 锁相", "低通直触"), u.mode.ordinal, { u.mode = BeatTriggerMode.entries[it] }, Modifier.fillMaxWidth())
                UnlimitedPercentControl("齿轮卡回与律动幅度", vm.gearKickbackAmplitude, 2f, 5f) {
                    vm.gearKickbackAmplitude = it
                }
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
private fun UnlimitedPercentControl(title: String, gain: Float, min: Float, max: Float, applyGain: (Float) -> Unit) {
    val input = rememberTextFieldState()
    val focus = LocalFocusManager.current
    var invalid by remember { mutableStateOf(false) }
    fun submit() {
        val value = parsePercent(input.text.toString())
        invalid = value == null
        if (value != null) {
            applyGain(value)
            focus.clearFocus(force = true)
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, Modifier.weight(1f))
            Text("${percentLabel(gain)}%", color = MiuixTheme.colorScheme.primary)
        }
        Slider(gain.coerceIn(min, max), {
            val next = (it * 10).roundToInt() / 10f
            applyGain(next)
            input.setTextAndPlaceCursorAtEnd(percentLabel(next))
            invalid = false
        }, Modifier.fillMaxWidth().padding(vertical = 10.dp), valueRange = min..max,
            steps = ((max - min) * 10).roundToInt() - 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TextField(state = input, modifier = Modifier.weight(1f), label = "自定义 %（无上限）",
                useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                onKeyboardAction = { submit() })
            Button(onClick = { submit() }, minWidth = 64.dp, insideMargin = PaddingValues(horizontal = 12.dp)) {
                Text("应用")
            }
        }
        if (invalid) Text("请输入有效的非负百分比", fontSize = 13.sp, color = MiuixTheme.colorScheme.primary)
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
