package com.luminatweaks.gamedeck

import org.junit.Assert.assertEquals
import org.junit.Test

class MacroRecorderTest {

    @Test
    fun recorderComputesDelays() {
        var t = 1000L
        val r = MacroRecorder(now = { t })
        r.onTouch(StepAction.DOWN, 0, 0.1f, 0.1f)
        t = 1120L
        r.onTouch(StepAction.MOVE, 0, 0.2f, 0.2f)
        t = 1300L
        r.onTouch(StepAction.UP, 0, 0.2f, 0.2f)
        assertEquals(listOf(0L, 120L, 180L), r.finish().map { it.delayMs })
    }

    @Test
    fun recorderStopsAfterSixtySeconds() {
        var t = 0L
        val r = MacroRecorder(now = { t })
        r.onTouch(StepAction.DOWN, 0, 0.1f, 0.1f)
        t = 61_000L
        r.onTouch(StepAction.DOWN, 1, 0.5f, 0.5f)
        r.onTouch(StepAction.UP, 0, 0.1f, 0.1f)
        val steps = r.finish()
        assertEquals(1, r.tapCount)
        assertEquals(2, steps.size)
        assertEquals(0L, steps.last().delayMs)
    }
}
