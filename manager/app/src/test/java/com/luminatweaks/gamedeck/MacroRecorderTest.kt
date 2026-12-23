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

    @Test
    fun effectiveDelayCapsOnlyDownWhenTrimIdleEnabled() {
        val down = MacroStep(StepAction.DOWN, 0, 0.2f, 0.3f, 1500L)
        val move = MacroStep(StepAction.MOVE, 0, 0.4f, 0.5f, 250L)
        val up = MacroStep(StepAction.UP, 0, 0.4f, 0.5f, 400L)
        assertEquals(90L, effectiveStepDelayMs(down, trimIdle = true, speed = 1f))
        assertEquals(250L, effectiveStepDelayMs(move, trimIdle = true, speed = 1f))
        assertEquals(400L, effectiveStepDelayMs(up, trimIdle = true, speed = 1f))
    }

    @Test
    fun effectiveDelayPreservesDownWhenTrimIdleDisabled() {
        val down = MacroStep(StepAction.DOWN, 0, 0.2f, 0.3f, 1500L)
        assertEquals(1500L, effectiveStepDelayMs(down, trimIdle = false, speed = 1f))
    }

    @Test
    fun effectiveDelayDividesBySpeedSafely() {
        val down = MacroStep(StepAction.DOWN, 0, 0.2f, 0.3f, 1200L)
        val move = MacroStep(StepAction.MOVE, 0, 0.4f, 0.5f, 200L)
        assertEquals(45L, effectiveStepDelayMs(down, trimIdle = true, speed = 2f))
        assertEquals(100L, effectiveStepDelayMs(move, trimIdle = true, speed = 2f))
        assertEquals(200L, effectiveStepDelayMs(move, trimIdle = true, speed = 0f))
        assertEquals(200L, effectiveStepDelayMs(move, trimIdle = true, speed = -1f))
        assertEquals(200L, effectiveStepDelayMs(move, trimIdle = true, speed = Float.NaN))
    }

    @Test
    fun estimatedDurationReflectsTrimIdleAndSpeed() {
        val m = Macro(
            id = "m1",
            name = "Swap",
            steps = listOf(
                MacroStep(StepAction.DOWN, 0, 0.1f, 0.1f, 0L),
                MacroStep(StepAction.UP, 0, 0.1f, 0.1f, 100L),
                MacroStep(StepAction.DOWN, 0, 0.2f, 0.2f, 1500L),
                MacroStep(StepAction.UP, 0, 0.2f, 0.2f, 100L)
            ),
            repeat = false,
            trimIdle = true,
            speed = 2f
        )
        // Effective: 0 + 50 + min(1500,90)/2=45 + 50 = 145
        assertEquals(145L, estimatedMacroDurationMs(m))
        assertEquals(1700L, estimatedMacroDurationMs(m.copy(trimIdle = false, speed = 1f)))
    }

    @Test
    fun estimatedDurationHandlesShortMacrosAndBadSpeed() {
        val empty = Macro("e", "Empty", emptyList(), false)
        val single = Macro("s", "One", listOf(MacroStep(StepAction.DOWN, 0, 0f, 0f, 50L)), false)
        assertEquals(0L, estimatedMacroDurationMs(empty))
        assertEquals(0L, estimatedMacroDurationMs(single))
    }
}
