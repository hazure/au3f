package com.au3f.app.ui.visualizers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import com.au3f.app.ui.theme.VisualizerPalette
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Play

@Composable
fun PlayIconVisualizer(c: PlayBeatController, p: VisualizerPalette, sub: Boolean, tick: LongState) {
    IconLayer(MiuixIcons.Play, IconAnchorMode.OPTICAL_TRIANGLE_CENTER, tick) { art ->
        val x = size.width * .62f
        val y = size.height * .58f
        if (sub) stamp(art, p.ink, p.sub, size.width * .21f + c.echo * density,
            y - art.d * .73f - size.minDimension * .1f, .42f)
        for (i in c.ages.indices) {
            val t = c.ages[i] / .64f
            if (t < 1) stamp(art, p.ink, .07f * (1 - t), x + (44 * t * c.strengths[i] - 14) * density, y, .98f)
        }
        stamp(art, p.ink, p.main + c.glow * .025f, x + c.x * density, y, c.size)
    }
}
