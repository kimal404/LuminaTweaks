package com.luminatweaks.gamedeck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchCaptureTest {

    @Test
    fun parseTouchDevicesFindsDirectTouchscreen() {
        val sample = """
            add device 1: /dev/input/event2
              name:     "gpio-keys"
              events:
                KEY (0001): KEY_VOLUMEUP
            add device 2: /dev/input/event4
              name:     "fts_ts"
              events:
                ABS (0003): ABS_MT_SLOT           : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0
                            ABS_MT_POSITION_X     : value 0, min 0, max 1080, fuzz 0, flat 0, resolution 0
                            ABS_MT_POSITION_Y     : value 0, min 0, max 2400, fuzz 0, flat 0, resolution 0
                            ABS_MT_TRACKING_ID    : value 0, min 0, max 65535, fuzz 0, flat 0, resolution 0
              input props:
                INPUT_PROP_DIRECT
        """.trimIndent()
        val devices = parseTouchDevices(sample)
        assertEquals(1, devices.size)
        assertEquals("/dev/input/event4", devices[0].path)
        assertEquals(1080, devices[0].maxX)
        assertEquals(2400, devices[0].maxY)
        assertTrue(devices[0].direct)
    }

    @Test
    fun parserEmitsRotatedDownMoveUpWithTimestamps() {
        val dev = TouchDevice("/dev/input/event4", "ts", 0, 1000, 0, 2000, true)
        val out = ArrayList<RawTouch>()
        // rotation = 1 (90 deg CCW landscape): fx = ny, fy = 1 - nx
        val parser = GetEventParser(dev, rotation = { 1 }, clock = { 0L }) { out.add(it) }
        val lines = listOf(
            "[  100.100000] EV_ABS       ABS_MT_TRACKING_ID   00000001",
            "[  100.100000] EV_ABS       ABS_MT_POSITION_X    000000fa", // 250 -> nx=0.25 -> fy=0.75
            "[  100.100000] EV_ABS       ABS_MT_POSITION_Y    000003e8", // 1000 -> ny=0.5 -> fx=0.5
            "[  100.100000] EV_SYN       SYN_REPORT           00000000",
            "[  100.250000] EV_ABS       ABS_MT_POSITION_Y    000005dc", // 1500 -> ny=0.75 -> fx=0.75
            "[  100.250000] EV_SYN       SYN_REPORT           00000000",
            "[  100.400000] EV_ABS       ABS_MT_TRACKING_ID   ffffffff",
            "[  100.400000] EV_SYN       SYN_REPORT           00000000"
        )
        lines.forEach { parser.feed(it) }

        assertEquals(3, out.size)
        assertEquals(StepAction.DOWN, out[0].action)
        assertEquals(0.5f, out[0].x, 0.001f)
        assertEquals(0.75f, out[0].y, 0.001f)
        assertEquals(100100L, out[0].timeMs)

        assertEquals(StepAction.MOVE, out[1].action)
        assertEquals(0.75f, out[1].x, 0.001f)
        assertEquals(100250L, out[1].timeMs)

        assertEquals(StepAction.UP, out[2].action)
        assertEquals(100400L, out[2].timeMs)
    }

    @Test
    fun recorderIgnoresTouchesInPillAreaAndClosesDanglingPointers() {
        val rec = MacroRecorder(
            now = { 0L },
            isIgnoredArea = { fx, fy -> fx in 0.4f..0.6f && fy in 0.0f..0.1f }
        )
        // Normal tap in shop
        rec.onTouch(StepAction.DOWN, 0, 0.2f, 0.5f, timestampMs = 100L)
        rec.onTouch(StepAction.UP, 0, 0.2f, 0.5f, timestampMs = 150L)
        // Tap on floating Save pill -> must be completely ignored
        rec.onTouch(StepAction.DOWN, 0, 0.5f, 0.05f, timestampMs = 300L)
        rec.onTouch(StepAction.MOVE, 0, 0.52f, 0.05f, timestampMs = 320L)
        rec.onTouch(StepAction.UP, 0, 0.52f, 0.05f, timestampMs = 350L)
        // Dangling touch still down when Stop happens
        rec.onTouch(StepAction.DOWN, 1, 0.8f, 0.8f, timestampMs = 500L)

        val steps = rec.finish()
        assertEquals(2, rec.tapCount)
        assertEquals(4, steps.size)
        assertEquals(StepAction.UP, steps.last().action)
        assertEquals(1, steps.last().pointer)
    }
}
