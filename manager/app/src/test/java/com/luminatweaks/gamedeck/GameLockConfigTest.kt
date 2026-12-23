package com.luminatweaks.gamedeck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLockConfigTest {

    @Test
    fun defaultsDisableAllLocksAndZeroAntiTouch() {
        val cfg = GameLockConfig()
        assertFalse(cfg.blockNav)
        assertFalse(cfg.blockEdgePanel)
        assertFalse(cfg.blockThreeFingerShot)
        assertEquals(0, cfg.edgeAntiTouchDp)
        assertEquals(null, cfg.touchSensitivity)
        assertFalse(cfg.swipeStabilize)
    }

    @Test
    fun sanitizedClampsEdgeAntiTouchAndSensitivity() {
        val low = GameLockConfig(edgeAntiTouchDp = -10, touchSensitivity = -5).sanitized()
        val high = GameLockConfig(edgeAntiTouchDp = 99, touchSensitivity = 140).sanitized()
        assertEquals(0, low.edgeAntiTouchDp)
        assertEquals(0, low.touchSensitivity)
        assertEquals(40, high.edgeAntiTouchDp)
        assertEquals(100, high.touchSensitivity)
    }

    @Test
    fun restoreTrackerKeepsFirstSavedOriginalValue() {
        val tracker = GameLockRestoreTracker()
        assertTrue(tracker.recordOriginal("edge_enable", "1"))
        assertFalse(tracker.recordOriginal("edge_enable", "0"))
        assertEquals("1", tracker.drain()["edge_enable"])
        assertTrue(tracker.drain().isEmpty())
    }
}
