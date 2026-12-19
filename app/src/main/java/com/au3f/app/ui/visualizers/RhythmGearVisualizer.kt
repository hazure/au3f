package com.au3f.app.ui.visualizers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import com.au3f.app.ui.theme.VisualizerPalette
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Settings

@Composable
fun RhythmGearVisualizer(c: GearBeatPulseController, p: VisualizerPalette, sub: Boolean, tick: LongState) {
    IconLayer(MiuixIcons.Settings, IconAnchorMode.GEOMETRIC_CENTER, tick) { art ->
        val g = art.gear
        if (sub) stamp(art, p.ink, p.sub, g.subX, g.subY, .48f, degrees = c.subAngle)
        stamp(art, p.ink, p.main + .025f * c.glow, g.x, g.y, degrees = c.mainAngle)
    }
}
