package com.au3f.app.ui.visualizers

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.au3f.app.audio.AudioVisualState
import com.au3f.app.ui.theme.VisualizerPalette

fun interface WaveGain { fun read(): Float }
fun interface WaveSmoothing { fun read(): Boolean }

@Composable
fun BackgroundWaveformLayer(c: BackgroundWaveformController, p: VisualizerPalette,
                            audio: AudioVisualState, revision: LongState,
                            gain: WaveGain, smoothing: WaveSmoothing) {
    val density = LocalDensity.current
    val paint = remember(p, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.BUTT
            color = p.ink.copy(alpha = p.wave).toArgb()
            strokeWidth = with(density) { 1.4.dp.toPx() }
        }
    }
    val curve = remember(c) { android.graphics.Path() }
    val lines = remember(c) { c.lineBuffer }
    Canvas(Modifier.fillMaxSize().graphicsLayer { }) {
        revision.longValue
        val smooth = smoothing.read()
        val changed = c.prepare(audio, size.width, size.height, minOf(size.height * .11f, 72.dp.toPx()),
            gain.read(), smooth)
        val canvas = drawContext.canvas.nativeCanvas
        if (!smooth) {
            canvas.drawLines(lines, paint)
        } else {
            if (changed || curve.isEmpty) {
                val y = c.smoothY
                val dx = size.width / y.lastIndex
                curve.rewind()
                curve.moveTo(0f, y[0])
                for (i in 1 until y.lastIndex) {
                    curve.quadTo(i * dx, y[i], (i + .5f) * dx, (y[i] + y[i + 1]) * .5f)
                }
                curve.lineTo(size.width, y[y.lastIndex])
            }
            canvas.drawPath(curve, paint)
        }
    }
}
