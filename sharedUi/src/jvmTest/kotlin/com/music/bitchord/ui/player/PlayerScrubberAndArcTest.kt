package com.music.bitchord.ui.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.settings.PlayerLayoutStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class PlayerScrubberAndArcTest {

    @Test
    fun `scrubber label lift is zero so timestamps never overlap the progress track`() {
        assertEquals(0.dp, SCRUBBER_LABEL_LIFT)
    }

    @Test
    fun `responsive scrubber stacks labels only on very narrow containers or large font scales`() {
        assertFalse(shouldStackScrubberTimestamps(containerWidthDp = 360f, fontScale = 1.0f))
        assertFalse(shouldStackScrubberTimestamps(containerWidthDp = 295f, fontScale = 1.5f))
        assertTrue(shouldStackScrubberTimestamps(containerWidthDp = 230f, fontScale = 1.0f))
        assertTrue(shouldStackScrubberTimestamps(containerWidthDp = 280f, fontScale = 1.4f))
    }

    @Test
    fun `arc seek fraction maps start mid and end angles accurately`() {
        val center = Offset(200f, 200f)
        val radius = 150f

        fun pointAt(deg: Float): Offset {
            val rad = Math.toRadians(deg.toDouble())
            return Offset(
                center.x + radius * cos(rad).toFloat(),
                center.y + radius * sin(rad).toFloat(),
            )
        }

        val startFrac = arcSeekFractionFromOffset(
            offset = pointAt(ARC_PROGRESS_START_DEG),
            center = center,
            radiusPx = radius,
            hitSlopPx = 32f,
            requireHitBand = true,
        )
        assertNotNull(startFrac)
        assertEquals(0f, startFrac!!, 0.01f)

        val midDeg = ARC_PROGRESS_START_DEG - ARC_PROGRESS_SWEEP_DEG / 2f
        val midFrac = arcSeekFractionFromOffset(
            offset = pointAt(midDeg),
            center = center,
            radiusPx = radius,
            hitSlopPx = 32f,
            requireHitBand = true,
        )
        assertNotNull(midFrac)
        assertEquals(0.5f, midFrac!!, 0.01f)

        val endDeg = ARC_PROGRESS_START_DEG - ARC_PROGRESS_SWEEP_DEG
        val endFrac = arcSeekFractionFromOffset(
            offset = pointAt(endDeg),
            center = center,
            radiusPx = radius,
            hitSlopPx = 32f,
            requireHitBand = true,
        )
        assertNotNull(endFrac)
        assertEquals(1f, endFrac!!, 0.01f)
    }

    @Test
    fun `arc seek rejects initial touch outside the circular ring but clamps during drag`() {
        val center = Offset(200f, 200f)
        val radius = 150f

        // Center of circular artwork is well outside the arc ring.
        assertNull(
            arcSeekFractionFromOffset(
                offset = center,
                center = center,
                radiusPx = radius,
                hitSlopPx = 30f,
                requireHitBand = true,
            ),
        )

        // Upper edge of artwork (12 o'clock) must not grab initial arc touch.
        assertNull(
            arcSeekFractionFromOffset(
                offset = Offset(200f, 50f),
                center = center,
                radiusPx = radius,
                hitSlopPx = 30f,
                requireHitBand = true,
            ),
        )

        // Once dragging (requireHitBand = false), moving past right end clamps cleanly to 1f.
        val clampedEnd = arcSeekFractionFromOffset(
            offset = Offset(380f, 195f),
            center = center,
            radiusPx = radius,
            hitSlopPx = 30f,
            requireHitBand = false,
        )
        assertNotNull(clampedEnd)
        assertEquals(1f, clampedEnd!!, 0.01f)
    }

    @Test
    fun `fluid blend display label maps to full bleed player layout`() {
        assertEquals("Fluid Blend", playerLayoutStyleLabel(PlayerLayoutStyle.FULL_BLEED))
        assertEquals(PlayerLayoutStyle.FULL_BLEED, PlayerLayoutStyle.fromSetting("fluid_blend"))
        assertEquals(PlayerLayoutStyle.FULL_BLEED, PlayerLayoutStyle.fromSetting("Fluid Blend"))
    }
}
