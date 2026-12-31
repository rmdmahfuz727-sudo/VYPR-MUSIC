package com.music.bitchord.ui.intro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VyprIntroStateTest {
    @Test
    fun coldLaunchShowsOnceAndPreservesStartAcrossRotation() {
        assertTrue(VyprIntroState.shouldShow())
        val firstStart = VyprIntroState.getOrCreateStartElapsedMs(nowMs = 1_234L)
        val resumedStart = VyprIntroState.getOrCreateStartElapsedMs(nowMs = 2_000L)
        assertEquals(1_234L, firstStart)
        assertEquals(1_234L, resumedStart)
        VyprIntroState.markFinished()
        assertFalse(VyprIntroState.shouldShow())
    }
}
