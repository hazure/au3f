package com.au3f.app.ui.visualizers

import androidx.compose.ui.geometry.Offset
import com.au3f.app.audio.AudioVisualState
import com.au3f.app.viewmodel.PlayerUiState
import com.au3f.app.viewmodel.parsePercent
import com.au3f.app.viewmodel.percentLabel
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class GearKinematicsTest {
    @Test fun impulseRecoilAndNetTravel() {
        val c = GearBeatPulseController()
        c.trigger(124f, 2f)
        assertTrue(c.speed(.001f) > 163f)
        assertEquals(-48f, c.speed(.32f), .001f)
        repeat(60) { c.update(1f / 120) }
        assertTrue(c.mainAngle > 0)
        assertEquals(normalizeAngleDeg(-1.35f * c.mainAngle), c.subAngle, .002f)
        val a = c.mainAngle
        c.update(10f)
        c.update(Float.NaN)
        assertEquals(a + .7f, c.mainAngle, .001f)
    }
    @Test fun linearAndPositiveAcrossBeats() {
        for (gain in listOf(0f, 2f, 5f, 15f, 100f)) {
            val c = GearBeatPulseController()
            c.trigger(124f, gain)
            assertEquals(14f + 75 * gain, c.speed(0f), .001f)
            assertEquals(if (gain == 0f) 14f else -24 * gain, c.speed(.32f), .001f)
            var travel = 0f
            repeat(480) {
                val previous = c.mainAngle
                c.update(.001f)
                travel += (c.mainAngle - previous + 540f) % 360f - 180f
            }
            assertTrue(travel > 0f)
            if (gain == 0f) assertEquals(14f * .48f, c.mainAngle, .001f)
        }
    }

    @Test fun extremeAndInvalidValues() {
        for (gain in listOf(1000f, Float.MAX_VALUE, Float.NaN, Float.POSITIVE_INFINITY)) {
            val c = GearBeatPulseController()
            c.trigger(124f, gain)
            repeat(90) {
                c.update(1f / 120)
                assertTrue(c.mainAngle >= 0 && c.mainAngle < 360)
                assertTrue(c.subAngle >= 0 && c.subAngle < 360)
            }
        }
        val home = HomeBeatController()
        home.trigger(30f)
        home.update(.015f)
        assertTrue(home.width >= .15f && home.height >= .15f)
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
    @Test fun independentGainsAndSafeCoordinates() {
        val u = PlayerUiState()
        val c = BackgroundWaveformController()
        assertEquals(1f, u.waveformAmplitude, 0f)
        assertEquals(2f, u.gearKickbackAmplitude, 0f)
        u.gearKickbackAmplitude = 15f
        for (gain in listOf(0f, 5f, 25f)) {
            u.waveformAmplitude = gain
            assertEquals(72.0 * gain, c.amplitudePx(72f, u.waveformAmplitude), 0.0)
        }
        u.waveformAmplitude = Float.NaN
        u.gearKickbackAmplitude = Float.POSITIVE_INFINITY
        assertEquals(25f, u.waveformAmplitude, 0f)
        assertEquals(15f, u.gearKickbackAmplitude, 0f)
        assertEquals(72.0, c.amplitudePx(72f, Float.NaN), 0.0)
        val huge = c.amplitudePx(72f, Float.MAX_VALUE)
        assertEquals(0f, c.sampleY(.4f, 440f, huge, 1000f), 0f)
        assertEquals(1000f, c.sampleY(-.4f, 440f, huge, 1000f), 0f)
        assertEquals(440f, c.sampleY(Float.NaN, 440f, huge, 1000f), 0f)
    }

    @Test fun percentInput() {
        for ((text, gain) in mapOf("200" to 2f, "1250" to 12.5f, "0" to 0f, "12.5" to .125f, "1000000" to 10000f)) {
            assertEquals(gain, parsePercent(text))
            assertEquals(text, percentLabel(gain))
        }
        for (invalid in listOf("", "-1", "NaN", "Infinity", "2.3.4", "9".repeat(50))) assertNull(parsePercent(invalid))
    }

    @Test fun rawSmoothingAndPause() {
        val wave = BackgroundWaveformController()
        val state = PlayerUiState()
        val audio = AudioVisualState()
        for (i in audio.rawWaveform.indices) audio.rawWaveform[i] = if (i % 100 < 50) -.4f else .4f
        val original = audio.rawWaveform.copyOf()
        assertFalse(state.waveformSmoothingEnabled)
        audio.setPlaybackActive(true)
        wave.prepare(audio, 511f, 100f, 10f, 1f, false)
        for (i in 0 until 512) {
            val y = wave.lineBuffer[if (i == 0) 1 else 4 * i - 1]
            assertEquals(44f - original[50 + i] * 10, y, .00001f)
        }
        wave.prepare(audio, 511f, 100f, 10f, 1f, true)
        assertTrue(wave.smoothY[12] in 40.1f..43.9f)
        assertArrayEquals(original, audio.rawWaveform, 0f)
        audio.setPlaybackActive(false)
        wave.prepare(audio, 511f, 100f, 10f, 1f, false)
        assertTrue(wave.lineBuffer.indices.all { it % 2 == 0 || wave.lineBuffer[it] == 44f })
        audio.rawWaveform.fill(.001f)
        audio.setPlaybackActive(true)
        wave.prepare(audio, 511f, 100f, 10f, 1f, false)
        assertTrue(wave.lineBuffer.indices.all { it % 2 == 0 || wave.lineBuffer[it] == 44f })
    }
}
