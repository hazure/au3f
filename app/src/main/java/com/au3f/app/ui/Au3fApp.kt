package com.au3f.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import com.au3f.app.ui.components.*
import com.au3f.app.ui.theme.VisualizerPalette
import com.au3f.app.ui.visualizers.*
import com.au3f.app.viewmodel.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.*
import top.yukonga.miuix.kmp.theme.*
import kotlin.math.abs

@Composable
fun Au3fApp(vm: MainViewModel) {
    val u = vm.ui
    val dark = u.theme == AppThemeMode.DARK || (u.theme == AppThemeMode.SYSTEM && isSystemInDarkTheme())
    val theme = remember(dark) { ThemeController(if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light) }
    val palette = remember(dark) { VisualizerPalette(dark) }
    val view = LocalView.current
    SideEffect {
        val activity = view.context as? android.app.Activity
        if (activity != null) WindowCompat.getInsetsController(activity.window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    LaunchedEffect(vm) { while (true) withFrameNanos { vm.frame(it) } }
    var settings by remember { mutableStateOf(false) }
    MiuixTheme(controller = theme) {
        Scaffold { padding ->
            Box(Modifier.fillMaxSize()) {
                Stage(vm, palette)
                Box(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Header(u) { settings = true }
                    ControlDock(vm, Modifier.align(Alignment.BottomCenter))
                }
                SettingsBottomSheet(vm, settings) { settings = false }
            }
        }
    }
}

@Composable
private fun Stage(vm: MainViewModel, palette: VisualizerPalette) {
    val u = vm.ui
    Box(Modifier.fillMaxSize().pointerInput(u) {
        val edge = 40.dp.toPx()
        val threshold = 72.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown()
            val start = down.position
            if (start.x <= edge || start.x >= size.width - edge || start.y < size.height * .2f || start.y > size.height * .76f) return@awaitEachGesture
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed || !change.pressed) break
                val delta = change.position - start
                if (abs(delta.y) > threshold * .65f) break
                if (abs(delta.x) > threshold) {
                    change.consume()
                    u.icon = RhythmIconType.entries[(u.icon.ordinal + if (delta.x < 0) 1 else 2) % 3]
                    break
                }
            }
        }
    }) {
        if (u.wave) BackgroundWaveformLayer(vm.wave, palette, vm.audio, vm.waveformRevision,
            { vm.waveformAmplitude }, { u.waveformSmoothingEnabled })
        Crossfade(u.icon, animationSpec = tween(260), label = "icon") { icon ->
            when (icon) {
                RhythmIconType.GEAR -> RhythmGearVisualizer(vm.gear, palette, u.sub, vm.tick)
                RhythmIconType.HOME -> HomeIconVisualizer(vm.home, palette, u.sub, vm.tick)
                RhythmIconType.PLAY -> PlayIconVisualizer(vm.play, palette, u.sub, vm.tick)
            }
        }
    }
}

@Composable
private fun Header(u: PlayerUiState, open: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Card(colors = CardDefaults.defaultColors(colors.surfaceContainer.copy(alpha = .86f))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(MiuixIcons.Music, null, Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(u.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(u.error ?: if (u.bpm > 0) "PCM Direct • ${u.bpm} BPM" else "PCM Direct • BPM 分析中...",
                    color = colors.onSurfaceContainer.copy(alpha = .62f), fontSize = 13.sp)
            }
            IconButton(onClick = open) { Icon(MiuixIcons.Tune, "设置") }
        }
    }
}
