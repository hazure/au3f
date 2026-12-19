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

class GearBeatPulseController {
    private var age = 1f
    private var duration = .26f
    private var amp = 1f
    var mainAngle = 0f
    var subAngle = 0f
    val glow get() = (1 - age / duration).coerceAtLeast(0f)

    fun trigger(bpm: Float, strength: Float) {
        age = 0f
        duration = (60f / bpm.safe(120f).coerceIn(70f, 180f) * .52f).coerceIn(.22f, .32f)
        amp = strength.safe(1f).coerceIn(.5f, 1.8f)
    }

    fun speed(t: Float): Float = when {
        t < .14f -> 14 + 96 * amp * (1 - t / .14f).pow(2)
        t < .32f -> 14 - (14 + 30 * amp) * smooth((t - .14f) / .18f)
        t < .56f -> -30 * amp * (1 - smooth((t - .32f) / .24f))
        else -> 14 * smooth((t - .56f) / .44f)
    }

    fun update(delta: Float) {
        val dt = step(delta)
        val turn = speed(age / duration) * dt
        mainAngle = (mainAngle + turn) % 360
        subAngle = (subAngle - turn * 1.35f) % 360
        age = min(1f, age + dt)
    }
}
