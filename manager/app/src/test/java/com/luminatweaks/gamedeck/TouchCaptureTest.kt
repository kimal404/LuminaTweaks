package com.luminatweaks.gamedeck

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchCaptureTest {

    @Test
    fun parseAndSelectTouchDevicesSkipsUinputDummyDevices() {
        val sample = """
            add device 1: /dev/input/event2
              name:     "uinput-fpc"
              events:
                ABS (0003): ABS_MT_POSITION_X     : value 0, min 0, max 1080, fuzz 0, flat 0, resolution 0
                            ABS_MT_POSITION_Y     : value 0, min 0, max 2400, fuzz 0, flat 0, resolution 0
              input props:
                INPUT_PROP_DIRECT
            add device 2: /dev/input/event5
              name:     "goodix_ts"
              events:
                ABS (0003): ABS_MT_SLOT           : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0
                            ABS_MT_POSITION_X     : value 0, min 0, max 10800, fuzz 0, flat 0, resolution 0
                            ABS_MT_POSITION_Y     : value 0, min 0, max 24000, fuzz 0, flat 0, resolution 0
                            ABS_MT_TRACKING_ID    : value 0, min 0, max 65535, fuzz 0, flat 0, resolution 0
              input props:
                INPUT_PROP_DIRECT
        """.trimIndent()
        val parsed = parseTouchDevices(sample)
        assertEquals(2, parsed.size)
        val selected = selectTouchDevices(parsed)
        assertEquals(1, selected.size)
        assertEquals("/dev/input/event5", selected[0].path)
        assertTrue(selected[0].direct)
    }

    @Test
    fun evdevBinaryParserDecodes64BitAnd32BitPackets() {
        val dev = TouchDevice("/dev/input/event5", "goodix_ts", 0, 1000, 0, 2000, true)
        val out64 = ArrayList<RawTouch>()
        val parser64 = EvdevBinaryParser(dev, is64Bit = true, clock = { 500L }) { out64.add(it) }

        val packet64 = packEvents(
            is64Bit = true,
            Triple(0x03, 0x2f, 0),    // EV_ABS ABS_MT_SLOT 0
            Triple(0x03, 0x39, 42),   // EV_ABS ABS_MT_TRACKING_ID 42
            Triple(0x03, 0x35, 250),  // EV_ABS ABS_MT_POSITION_X 250 -> nx=0.25
            Triple(0x03, 0x36, 1000), // EV_ABS ABS_MT_POSITION_Y 1000 -> ny=0.50
            Triple(0x00, 0x00, 0),    // EV_SYN SYN_REPORT
            Triple(0x03, 0x36, 1500), // EV_ABS ABS_MT_POSITION_Y 1500 -> ny=0.75
            Triple(0x00, 0x00, 0),    // EV_SYN SYN_REPORT
            Triple(0x03, 0x39, -1),   // EV_ABS ABS_MT_TRACKING_ID -1 (release)
            Triple(0x00, 0x00, 0)     // EV_SYN SYN_REPORT
        )
        parser64.feed(packet64, packet64.size)

        assertEquals(3, out64.size)
        assertEquals(StepAction.DOWN, out64[0].action)
        assertEquals(0.25f, out64[0].x, 0.001f)
        assertEquals(0.50f, out64[0].y, 0.001f)
        assertEquals(StepAction.MOVE, out64[1].action)
        assertEquals(0.75f, out64[1].y, 0.001f)
        assertEquals(StepAction.UP, out64[2].action)

        // Verify landscape rotation = 1 (90 deg CCW): fx = ny, fy = 1 - nx
        val (rx, ry) = rotateNormalizedTouch(out64[0].x, out64[0].y, rotation = 1)
        assertEquals(0.50f, rx, 0.001f)
        assertEquals(0.75f, ry, 0.001f)

        // Verify 32-bit struct input_event (16 bytes) + BTN_TOUCH fallback
        val out32 = ArrayList<RawTouch>()
        val parser32 = EvdevBinaryParser(dev, is64Bit = false, clock = { 900L }) { out32.add(it) }
        val packet32 = packEvents(
            is64Bit = false,
            Triple(0x03, 0x35, 500),
            Triple(0x03, 0x36, 1000),
            Triple(0x01, 0x14a, 1), // EV_KEY BTN_TOUCH 1
            Triple(0x00, 0x00, 0),
            Triple(0x01, 0x14a, 0), // EV_KEY BTN_TOUCH 0
            Triple(0x00, 0x00, 0)
        )
        parser32.feed(packet32, packet32.size)
        assertEquals(listOf(StepAction.DOWN, StepAction.UP), out32.map { it.action })
    }

    @Test
    fun pointerSlotAllocatorKeepsIdsInZeroToNineAndStable() {
        val alloc = PointerSlotAllocator(maxSlots = 10)
        assertEquals(0, alloc.acquire(callerKey = 20))
        assertEquals(1, alloc.acquire(callerKey = 21))
        assertEquals(0, alloc.slotOf(callerKey = 20))
        // Release first finger while second stays held: second must keep slot 1, next gets slot 0
        assertEquals(0, alloc.release(callerKey = 20))
        assertEquals(1, alloc.slotOf(callerKey = 21))
        assertEquals(0, alloc.acquire(callerKey = 25))
    }

    @Test
    fun recorderIgnoresTouchesInPillAreaAndClosesDanglingPointers() {
        val rec = MacroRecorder(
            now = { 0L },
            isIgnoredArea = { fx, fy -> fx in 0.4f..0.6f && fy in 0.0f..0.1f }
        )
        rec.onTouch(StepAction.DOWN, 0, 0.2f, 0.5f, timestampMs = 100L)
        rec.onTouch(StepAction.UP, 0, 0.2f, 0.5f, timestampMs = 150L)
        rec.onTouch(StepAction.DOWN, 0, 0.5f, 0.05f, timestampMs = 300L)
        rec.onTouch(StepAction.MOVE, 0, 0.52f, 0.05f, timestampMs = 320L)
        rec.onTouch(StepAction.UP, 0, 0.52f, 0.05f, timestampMs = 350L)
        rec.onTouch(StepAction.DOWN, 1, 0.8f, 0.8f, timestampMs = 500L)

        val steps = rec.finish()
        assertEquals(2, rec.tapCount)
        assertEquals(4, steps.size)
        assertEquals(StepAction.UP, steps.last().action)
        assertEquals(1, steps.last().pointer)
    }

    private fun packEvents(is64Bit: Boolean, vararg events: Triple<Int, Int, Int>): ByteArray {
        val stride = if (is64Bit) 24 else 16
        val buf = ByteBuffer.allocate(stride * events.size).order(ByteOrder.LITTLE_ENDIAN)
        for ((type, code, value) in events) {
            if (is64Bit) {
                buf.putLong(100L)
                buf.putLong(0L)
            } else {
                buf.putInt(100)
                buf.putInt(0)
            }
            buf.putShort(type.toShort())
            buf.putShort(code.toShort())
            buf.putInt(value)
        }
        return buf.array()
    }

    @Test
    fun unrotateInvertsRotate() {
        for (r in 0..3) {
            val (rx, ry) = rotateNormalizedTouch(0.2f, 0.7f, r)
            val (ux, uy) = unrotateNormalizedTouch(rx, ry, r)
            assertEquals(0.2f, ux, 1e-5f)
            assertEquals(0.7f, uy, 1e-5f)
        }
    }

    private fun decode(bytes: ByteArray): List<Triple<Int, Int, Int>> {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return (0 until bytes.size / 24).map { i ->
            val base = i * 24 + 16
            Triple(bb.getShort(base).toInt(), bb.getShort(base + 2).toInt(), bb.getInt(base + 4))
        }
    }

    @Test
    fun virtualTapUsesHighSlotAndKeepsBtnTouchWhileRealFingerDown() {
        val dev = TouchDevice(
            "/dev/input/event0", "ts", 0, 1079, 0, 2399, true,
            hasMtSlot = true, maxSlot = 9, hasBtnTouch = true
        )
        val b = EvdevSlotFrameBuilder(dev, true)
        // real finger down on slot 0
        val real = packEvdevEvents(true, listOf(
            Triple(0x03, 0x2f, 0), Triple(0x03, 0x39, 100), Triple(0, 0, 0)
        ))
        b.observeHardwareBytes(real, real.size)
        val down = decode(b.buildDown(1, 0.5f, 0.5f, 0)!!)
        assertTrue(down.contains(Triple(0x03, 0x2f, 9)))
        val up = decode(b.buildUp(1)!!)
        assertTrue(up.none { it.first == 0x01 && it.second == 0x14a && it.third == 0 })
        // after real finger lifts, a new tap releases BTN_TOUCH
        val lift = packEvdevEvents(true, listOf(
            Triple(0x03, 0x2f, 0), Triple(0x03, 0x39, -1), Triple(0, 0, 0)
        ))
        b.observeHardwareBytes(lift, lift.size)
        b.buildDown(1, 0.5f, 0.5f, 0)
        val up2 = decode(b.buildUp(1)!!)
        assertTrue(up2.contains(Triple(0x01, 0x14a, 0)))
    }

    @Test
    fun identicalConsecutiveTapsStillEmitCoordinates() {
        val dev = TouchDevice("/dev/input/event0", "ts", 0, 1079, 0, 2399, true, hasMtSlot = true)
        val b = EvdevSlotFrameBuilder(dev, true)
        val a = decode(b.buildDown(1, 0.5f, 0.5f, 0)!!).first { it.second == 0x35 }.third
        b.buildUp(1)
        val c = decode(b.buildDown(1, 0.5f, 0.5f, 0)!!).first { it.second == 0x35 }.third
        assertTrue(a != c)
    }
}
