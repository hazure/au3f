package com.au3f.app.ui.visualizers

import kotlin.math.*

abstract class PulsePool {
    val ages = FloatArray(3) { 1f }
    val strengths = FloatArray(3)
    private var next = 0
    protected var age = 1f
    protected var phase = 0f
    protected var amp = 1f
    protected var sign = 1f
    val glow get() = max(0f, 1 - age * 4)

    fun trigger(strength: Float) {
        sign = -sign
        age = 0f
        amp = strength.safe(2f).coerceAtLeast(0f)
        if (amp == 0f) {
            age = 1f
            ages.fill(1f)
            return
        }
        ages[next] = 0f
        strengths[next] = amp
        next = (next + 1) % 3
    }

    open fun update(delta: Float) {
        val dt = step(delta)
        age = min(1f, age + dt)
        phase = (phase + dt * 1.6f) % 6.2831855f
        for (i in ages.indices) ages[i] = min(1f, ages[i] + dt)
    }
}

class HomeBeatController : PulsePool() {
    var y = 0f
    var height = 1f
    var width = 1f
    var nod = 0f
    var sub = 1f
    override fun update(delta: Float) {
        super.update(delta)
        val press = smooth(age / .015f) * (1 - smooth((age - .015f) / .065f)) * amp
        val lift = smooth((age - .015f) / .09f) * (1 - smooth((age - .105f) / .22f))
        y = (3.5f * sin(phase) - 5 * lift * amp).safe()
        height = (1 + .008f * sin(phase) - .067f * press + .036f * lift * amp).coerceAtLeast(.15f)
        width = (1 + .008f * sin(phase) + .04f * press).coerceAtLeast(.15f)
        nod = sign * 2.2f * lift
        sub = 1 - .008f * sin(phase * .5f)
    }
}
