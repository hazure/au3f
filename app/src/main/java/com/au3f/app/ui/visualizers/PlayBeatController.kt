package com.au3f.app.ui.visualizers

import kotlin.math.sin

class PlayBeatController : PulsePool() {
    var x = 0f
    var size = 1f
    var echo = 0f
    private fun push(t: Float): Float = when {
        t < .015f -> -2 * smooth(t / .015f)
        t < .095f -> -2 + 14 * smooth((t - .015f) / .08f)
        else -> 12 * (1 - smooth((t - .095f) / .24f))
    }
    override fun update(delta: Float) {
        super.update(delta)
        x = (3 * sin(phase) + push(age) * amp).safe()
        size = (1 + .01f * sin(phase)).coerceAtLeast(.15f)
        echo = (push(age - .06f) * amp * .42f).safe()
    }
}
