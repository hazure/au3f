package com.au3f.app.ui.visualizers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.min

enum class IconAnchorMode { GEOMETRIC_CENTER, BOTTOM_CENTER, OPTICAL_TRIANGLE_CENTER }

internal fun calibration(left: Float, top: Float, width: Float, height: Float, diameter: Float, mode: IconAnchorMode): Matrix {
    val x = left + width * if (mode == IconAnchorMode.OPTICAL_TRIANGLE_CENTER) .42f else .5f
    val y = top + height * if (mode == IconAnchorMode.BOTTOM_CENTER) 1f else .5f
    val scale = diameter / maxOf(width, height)
    return Matrix().apply {
        scale(scale, scale)
        translate(-x, -y)
    }
}

private fun extract(vector: ImageVector, diameter: Float, mode: IconAnchorMode): Path {
    fun collect(group: VectorGroup): Path {
        val result = Path()
        for (node in group) when (node) {
            is VectorPath -> result.addPath(PathParser().addPathNodes(node.pathData).toPath())
            is VectorGroup -> result.addPath(collect(node))
        }
        result.transform(Matrix().apply {
            translate(group.translationX + group.pivotX, group.translationY + group.pivotY)
            rotateZ(group.rotation)
            scale(group.scaleX, group.scaleY)
            translate(-group.pivotX, -group.pivotY)
        })
        return result
    }
    val path = collect(vector.root)
    val bounds = path.getBounds()
    path.transform(calibration(bounds.left, bounds.top, bounds.width, bounds.height, diameter, mode))
    return path
}

internal class IconArt(val path: Path, val d: Float, val gear: GearGeometry, val stroke: Stroke)

@Composable
internal fun IconLayer(vector: ImageVector, mode: IconAnchorMode, tick: LongState, draw: DrawScope.(IconArt) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val gear = remember(w, h) { GearGeometry(w, h) }
        val d = if (mode == IconAnchorMode.GEOMETRIC_CENTER) gear.diameter else min(w * .78f, h * .39f)
        val path = remember(d, vector, mode) { extract(vector, d, mode) }
        val art = remember(path, gear, density) { IconArt(path, d, gear, Stroke(with(density) { 1.4.dp.toPx() })) }
        Canvas(Modifier.fillMaxSize()) {
            tick.longValue
            draw(art)
        }
    }
}

internal fun DrawScope.stamp(art: IconArt, color: Color, alpha: Float, x: Float, y: Float,
                             sx: Float = 1f, sy: Float = sx, degrees: Float = 0f, outline: Boolean = false) {
    withTransform({
        translate(x, y)
        rotate(degrees, Offset.Zero)
        scale(sx, sy, Offset.Zero)
    }) { drawPath(art.path, color, alpha, style = if (outline) art.stroke else Fill) }
}
