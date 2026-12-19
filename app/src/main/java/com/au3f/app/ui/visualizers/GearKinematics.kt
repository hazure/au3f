package com.au3f.app.ui.visualizers

import kotlin.math.*

internal fun Float.safe(default: Float = 0f) = if (isFinite()) this else default
internal fun step(dt: Float) = dt.safe().coerceIn(0f, .05f)
internal fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

class GearGeometry(w: Float, h: Float) {
    val diameter = min(w * .88f, h * .44f)
    val x = w * .68f
    val y = h * .6f
    private val distance = diameter * .74f + min(w, h) * .08f
    val subX = x + distance * cos(-132 * PI / 180).toFloat()
    val subY = y + distance * sin(-132 * PI / 180).toFloat()
}

fun normalizeAngleDeg(deg: Float): Float {
    if (!deg.isFinite()) return 0f
    val mod = deg % 360f
    val positive = if (mod < 0f) mod + 360f else mod
    return if (positive >= 360f) 0f else positive
}

class GearBeatPulseController {
    private var age = 1f
    private var duration = .26f
    private var amp = 1f
    var mainAngle = 0f
    var subAngle = 0f
    val glow get() = if (amp == 0f) 0f else (1 - age / duration).coerceAtLeast(0f)

    fun trigger(bpm: Float, strength: Float) {
        age = 0f
        duration = (60f / bpm.safe(120f).coerceIn(70f, 180f) * .52f).coerceIn(.22f, .32f)
        amp = strength.safe(2f).coerceAtLeast(0f)
    }

    // The forward lobe has more area than the recoil, including at high gain.
    private fun velocity(t: Float): Double = when {
        amp == 0f -> 14.0
        t < .14f -> 14.0 + 75.0 * amp * (1 - smooth(t / .14f))
        t < .32f -> 14.0 - (14.0 + 24.0 * amp) * smooth((t - .14f) / .18f)
        t < .56f -> -24.0 * amp * (1 - smooth((t - .32f) / .24f))
        else -> 14.0 * smooth((t - .56f) / .44f)
    }

    fun speed(t: Float): Float = velocity(t).toFloat().safe(14f)

    fun update(delta: Float) {
        val dt = step(delta)
        val turn = velocity(age / duration) * dt
        mainAngle = normalizeAngleDeg((mainAngle + turn % 360.0).toFloat())
        subAngle = normalizeAngleDeg((subAngle - (turn * 1.35) % 360.0).toFloat())
        age = min(1f, age + dt)
    }
}
