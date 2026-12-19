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
    @Test fun rawSmoothingAndPause() {
        val wave = BackgroundWaveformController()
        val state = PlayerUiState()
        val audio = AudioVisualState()
        for (i in audio.rawWaveform.indices) audio.rawWaveform[i] = if (i % 100 < 50) -.4f else .4f
        val original = audio.rawWaveform.copyOf()
        assertFalse(state.waveformSmoothingEnabled)
        wave.update(audio, true, false)
        assertArrayEquals(original.copyOfRange(50, 562), wave.points, 0f)
        wave.update(audio, true, true)
        assertTrue(abs(wave.points[50]) < .4f)
        assertArrayEquals(original, audio.rawWaveform, 0f)
        wave.update(audio, false, false)
        assertTrue(wave.points.all { it == 0f })
        audio.rawWaveform.fill(.001f)
        wave.update(audio, true, false)
        assertTrue(wave.points.all { it == 0f })
    }
}
