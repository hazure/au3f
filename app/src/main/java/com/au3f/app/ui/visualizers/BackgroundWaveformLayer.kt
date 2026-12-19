package com.au3f.app.ui.visualizers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.au3f.app.ui.theme.VisualizerPalette

@Composable
fun BackgroundWaveformLayer(c: BackgroundWaveformController, p: VisualizerPalette, tick: LongState,
                            waveformAmplitude: () -> Float) {
    Box(Modifier.fillMaxSize().drawWithCache {
        val rawPath = Path()
        val stroke = Stroke(1.4.dp.toPx(), cap = StrokeCap.Butt, join = StrokeJoin.Bevel)
        val baseline = size.height * .44f
        val base = minOf(size.height * .11f, 72.dp.toPx())
        val dx = size.width / c.points.lastIndex
        onDrawBehind {
            tick.longValue
            val amplitude = c.amplitudePx(base, waveformAmplitude())
            rawPath.rewind()
            rawPath.moveTo(0f, c.sampleY(c.points[0], baseline, amplitude, size.height))
            for (i in 1..c.points.lastIndex) {
                rawPath.lineTo(i * dx, c.sampleY(c.points[i], baseline, amplitude, size.height))
            }
            drawPath(rawPath, p.ink, p.wave, style = stroke)
        }
    })
}
