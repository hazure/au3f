package com.au3f.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import com.au3f.app.viewmodel.MainViewModel
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun time(ms: Long) = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"

@Composable
fun ControlDock(vm: MainViewModel, modifier: Modifier) {
    val u = vm.ui
    val colors = MiuixTheme.colorScheme
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) vm.load(it) }
    Card(modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(colors.surfaceContainer.copy(alpha = .86f)),
        insideMargin = PaddingValues(12.dp)) {
        ProgressRow(vm)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            val ink = if (u.demo) colors.onPrimary else colors.onSecondaryVariant
            Button({ vm.load(null) }, Modifier.weight(1f), insideMargin = PaddingValues(0.dp),
                colors = if (u.demo) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors()) {
                Icon(MiuixIcons.Music, null, Modifier.size(17.dp), tint = ink)
                Text(" 内置示例", color = ink, fontSize = 14.sp, maxLines = 1)
            }
            IconButton(vm::toggle, Modifier.size(58.dp), backgroundColor = colors.primary, cornerRadius = 29.dp) {
                Icon(if (u.playing) MiuixIcons.Pause else MiuixIcons.Play, if (u.playing) "暂停" else "播放", Modifier.size(30.dp), colors.onPrimary)
            }
            Button({ picker.launch(arrayOf("audio/*")) }, Modifier.weight(1f), insideMargin = PaddingValues(0.dp)) {
                Icon(MiuixIcons.Folder, null, Modifier.size(17.dp))
                Text(" 本地选歌", fontSize = 14.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ProgressRow(vm: MainViewModel) {
    val u = vm.ui
    var drag by remember(u.duration) { mutableFloatStateOf(-1f) }
    val pos = if (drag >= 0) drag.toLong() else u.position
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(pos.toFloat(), { drag = it }, Modifier.weight(1f), enabled = u.duration > 0,
            valueRange = 0f..u.duration.coerceAtLeast(1).toFloat(), onValueChangeFinished = {
                if (drag >= 0) vm.seek(drag.toLong())
                drag = -1f
            })
        Text("${time(pos)} / ${time(u.duration)}", Modifier.padding(start = 10.dp),
            style = TextStyle(fontFeatureSettings = "tnum", fontSize = 12.sp))
    }
}
