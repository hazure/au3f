package com.au3f.app.ui.visualizers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import com.au3f.app.ui.theme.VisualizerPalette
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Home

@Composable
fun HomeIconVisualizer(c: HomeBeatController, p: VisualizerPalette, sub: Boolean, tick: LongState) {
    IconLayer(MiuixIcons.Home, IconAnchorMode.BOTTOM_CENTER, tick) { art ->
        val x = size.width * .64f
        val y = size.height * .76f
        if (sub) stamp(art, p.ink, p.sub, size.width * .23f, y - art.d * 1.06f - size.minDimension * .1f, .42f * c.sub)
        for (i in c.ages.indices) {
            val t = c.ages[i] / .75f
            if (t < 1) stamp(art, p.ink, .085f * (1 - t), x, y + art.d * .12f * t,
                1 + t * .25f * c.strengths[i], outline = true)
        }
        stamp(art, p.ink, p.main + c.glow * .025f, x, y + c.y * density, c.width, c.height, c.nod)
    }
}
