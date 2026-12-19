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

private fun Path.trace(points: FloatArray, dx: Float, y: Float, amplitude: Float) {
    rewind()
    moveTo(0f, y)
    for (i in 1 until points.lastIndex) {
        quadraticTo(i * dx, y + points[i] * amplitude, (i + .5f) * dx,
            y + (points[i] + points[i + 1]) * .5f * amplitude)
    }
    lineTo(points.lastIndex * dx, y)
}

@Composable
fun BackgroundWaveformLayer(c: BackgroundWaveformController, p: VisualizerPalette, tick: LongState,
                            waveformAmplitude: () -> Float) {
    Box(Modifier.fillMaxSize().drawWithCache {
        val main = Path()
        val shadow = Path()
        val thick = Stroke(1.8.dp.toPx())
        val thin = Stroke(1.dp.toPx())
        val edge = p.ink.copy(alpha = 0f)
        val brush = Brush.horizontalGradient(0f to edge, .12f to p.ink, .88f to p.ink, 1f to edge)
        val y = size.height * .44f
        val baseAmpPx = minOf(size.height * .065f, 44.dp.toPx())
        val dx = size.width / c.main.lastIndex
        onDrawBehind {
            tick.longValue
            val amp = c.amplitudePx(baseAmpPx, size.height, waveformAmplitude())
            main.trace(c.main, dx, y, amp)
            shadow.trace(c.shadow, dx, y, amp)
            drawPath(shadow, brush, p.shadow, style = thin)
            drawPath(main, brush, p.wave + c.pulse * .018f, style = thick)
        }
    })
}
