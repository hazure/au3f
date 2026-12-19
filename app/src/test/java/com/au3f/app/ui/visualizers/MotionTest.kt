package com.au3f.app.ui.visualizers

import androidx.compose.ui.geometry.Offset
import com.au3f.app.audio.AudioVisualState
import com.au3f.app.viewmodel.PlayerUiState
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class GearKinematicsTest {
    @Test fun impulseRecoilAndNetTravel() {
        val c = GearBeatPulseController()
        c.trigger(124f, 1.5f)
        assertTrue(c.speed(.001f) > 150)
        assertEquals(-45f, c.speed(.32f), .001f)
        repeat(60) { c.update(1f / 120) }
        assertTrue(c.mainAngle > 0)
        assertEquals(-1.35f * c.mainAngle, c.subAngle, .001f)
        val a = c.mainAngle
        c.update(10f)
        c.update(Float.NaN)
        assertEquals(a + .7f, c.mainAngle, .001f)
    }
    @Test fun gapAndAnchor() {
        val g = GearGeometry(1080f, 2400f)
        assertEquals(86.4f, hypot(g.subX - g.x, g.subY - g.y) - g.diameter * .74f, .001f)
        val m = calibration(133f, 50f, 1000f, 900f, g.diameter, IconAnchorMode.GEOMETRIC_CENTER)
        assertTrue(m.map(Offset(633f, 500f)).getDistance() < .01f)
    }
}

class IconControllersTest {
    @Test fun anchors() {
        for (mode in IconAnchorMode.entries) {
            val m = calibration(30f, 40f, 800f, 600f, 1200f, mode)
            val point = when (mode) {
                IconAnchorMode.BOTTOM_CENTER -> Offset(430f, 640f)
                IconAnchorMode.OPTICAL_TRIANGLE_CENTER -> Offset(366f, 340f)
                else -> Offset(430f, 340f)
            }
            assertTrue(m.map(point).getDistance() < .01f)
            assertEquals(1200f, m.map(Offset(830f, 40f)).x - m.map(Offset(30f, 40f)).x, .01f)
        }
    }
    @Test fun idleAndRing() {
        val home = HomeBeatController()
        val play = PlayBeatController()
        home.update(.03f); play.update(.03f)
        assertTrue(home.y > 0 && play.x > 0)
        for (c in listOf(home, play)) {
            val pool = c.ages
            repeat(4) { c.trigger(1f); c.update(.01f) }
            assertSame(pool, c.ages)
            assertArrayEquals(floatArrayOf(.01f, .03f, .02f), pool, .0001f)
        }
        assertTrue(home.height < 1 && play.x < 0)
        repeat(8) { play.update(.01f) }
        assertTrue(play.x > 11 && play.echo < 2)
    }
}

class BackgroundWaveformControllerTest {
    @Test fun fastAttackAtSixtyHz() {
        val wave = BackgroundWaveformController()
        val audio = AudioVisualState().apply { bass = 1f }
        val dt = 1f / 60f
        // Point 27 is near a low-band crest. Compare with its instantaneous unsmoothed target.
        val u = 27.0 / 63
        fun response(seconds: Float): Double {
            val target = sin(PI * u).pow(1.6) * tanh(.72 * sin(2 * PI * u * 1.8 - 7.2 * seconds * 1.15) * 1.15)
            return wave.main[27] / target
        }
        wave.update(dt, audio, true)
        assertTrue(response(dt) > .60)
        wave.update(dt, audio, true)
        assertTrue(response(2 * dt) > .83)
        // Sample at 40 ms between the second and third 60 Hz frames.
        wave.update(.040f - 2 * dt, audio, true)
        assertTrue(response(.040f) > .85)
        val before = wave.main[27]
        audio.bass = 0f
        wave.update(dt, audio, true)
        assertTrue(wave.main[27] / before in .62f.. .64f)
    }

    @Test fun gainBoundsPauseAndResume() {
        val state = PlayerUiState()
        assertEquals(2f, state.waveformAmplitude, 0f)
        state.waveformAmplitude = 9f
        assertEquals(5f, state.waveformAmplitude, 0f)
        state.waveformAmplitude = -1f
        assertEquals(2f, state.waveformAmplitude, 0f)
        state.waveformAmplitude = Float.NaN
        assertEquals(2f, state.waveformAmplitude, 0f)
        val wave = BackgroundWaveformController()
        val audio = AudioVisualState()
        wave.update(.03f, audio, true)
        assertEquals(132f, wave.amplitudePx(44f, 800f, 5f), .001f)
        wave.update(.03f, audio, true)
        assertEquals(88f, wave.amplitudePx(44f, 800f, 2f), .001f)
        assertEquals(154f, wave.amplitudePx(44f, 800f, 3.5f), .001f)
        assertEquals(220f, wave.amplitudePx(44f, 800f, 5f), .001f)
        wave.update(.01f, audio, false)
        assertEquals(44f, wave.amplitudePx(44f, 800f, 5f), 0f)
    }

    @Test fun strongMixStaysRoundedAndBeatExpires() {
        val wave = BackgroundWaveformController()
        val audio = AudioVisualState().apply {
            bass = 1f; mid = 1f; high = 1f; spectrumBars.fill(1f)
        }
        wave.onBeat(1f)
        repeat(120) { frame ->
            wave.update(.01f, audio, true)
            if (frame == 0) assertEquals(1f, wave.pulse, 0f)
            if (frame == 7) assertEquals(.125f, wave.pulse, .001f)
            if (frame >= 15) assertEquals(0f, wave.pulse, 0f)
            for (a in listOf(wave.main, wave.shadow)) {
                assertTrue(a.all { it.isFinite() && abs(it) < 1f })
                assertEquals(0f, a.first(), 0f)
                assertEquals(0f, a.last(), 0f)
                assertFalse(a.indices.drop(1).any { abs(a[it]) > .7f && a[it] == a[it - 1] })
            }
        }
    }

    @Test fun edgesRestLagAndLimits() {
        val wave = BackgroundWaveformController()
        val audio = AudioVisualState()
        wave.update(.03f, audio, false)
        assertTrue(wave.main.any { it != 0f })
        assertTrue(wave.shadow.all { it == 0f })
        audio.bass = 1000f
        repeat(100) { wave.update(.04f, audio, true) }
        wave.update(Float.NaN, audio, true)
        for (points in listOf(wave.main, wave.shadow)) {
            assertTrue(points.all { it in -1f..1f })
            assertEquals(0f, points.first(), 0f)
            assertEquals(0f, points.last(), 0f)
            assertTrue(points.max() > .1f)
        }
    }
}
