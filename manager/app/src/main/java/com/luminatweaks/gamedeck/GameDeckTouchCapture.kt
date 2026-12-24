package com.luminatweaks.gamedeck

import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One touch event read from the kernel, already converted to normalized coordinates (0..1). */
data class RawTouch(
    val action: StepAction,
    val slot: Int,
    val x: Float,
    val y: Float,
    val timeMs: Long
)

data class TouchDevice(
    val path: String,
    val name: String,
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
    val direct: Boolean,
    val hasMtSlot: Boolean = false,
    val maxSlot: Int = 9,
    val maxTrackingId: Int = 65535,
    val fuzzX: Int = 0,
    val fuzzY: Int = 0,
    val pressureRange: Pair<Int, Int>? = null,
    val touchMajorRange: Pair<Int, Int>? = null,
    val widthMajorRange: Pair<Int, Int>? = null,
    val hasBtnTouch: Boolean = false,
    val hasBtnToolFinger: Boolean = false
)

/** Parses `getevent -pl` output and returns every device that reports multitouch X/Y. */
fun parseTouchDevices(output: String): List<TouchDevice> {
    val result = ArrayList<TouchDevice>()
    val blocks = output.split(Regex("(?m)^add device \\d+:\\s*"))
    for (block in blocks) {
        val path = Regex("^(/dev/input/\\S+)").find(block)?.groupValues?.get(1) ?: continue
        val name = Regex("name:\\s*\"([^\"]*)\"").find(block)?.groupValues?.get(1).orEmpty()
        val x = axisRange(block, "ABS_MT_POSITION_X") ?: continue
        val y = axisRange(block, "ABS_MT_POSITION_Y") ?: continue
        val slotRange = axisRange(block, "ABS_MT_SLOT")
        val trkRange = axisRange(block, "ABS_MT_TRACKING_ID")
        result.add(
            TouchDevice(
                path = path,
                name = name,
                minX = x.first,
                maxX = x.second,
                minY = y.first,
                maxY = y.second,
                direct = block.contains("INPUT_PROP_DIRECT"),
                hasMtSlot = slotRange != null,
                maxSlot = slotRange?.second?.coerceAtLeast(1) ?: 9,
                maxTrackingId = trkRange?.second?.coerceAtLeast(1) ?: 65535,
                fuzzX = axisFuzz(block, "ABS_MT_POSITION_X"),
                fuzzY = axisFuzz(block, "ABS_MT_POSITION_Y"),
                pressureRange = axisRange(block, "ABS_MT_PRESSURE"),
                touchMajorRange = axisRange(block, "ABS_MT_TOUCH_MAJOR"),
                widthMajorRange = axisRange(block, "ABS_MT_WIDTH_MAJOR"),
                hasBtnTouch = Regex("\\bBTN_TOUCH\\b").containsMatchIn(block),
                hasBtnToolFinger = Regex("\\bBTN_TOOL_FINGER\\b").containsMatchIn(block)
            )
        )
    }
    return result
}

/**
 * Selects real hardware touchscreens and filters out virtual `uinput*` fingerprint/dummy nodes
 * (e.g. Xiaomi/OnePlus `uinput-fpc`, `uinput-goodix`) when real touch devices exist.
 */
fun selectTouchDevices(devices: List<TouchDevice>): List<TouchDevice> {
    if (devices.isEmpty()) return emptyList()
    val pool = devices.filter { it.direct }.ifEmpty { devices }
    val nonUinput = pool.filterNot { dev ->
        val lower = dev.name.lowercase()
        lower.startsWith("uinput") || lower.contains("fpc") || lower.contains("fingerprint")
    }
    return nonUinput.ifEmpty { pool }
}

/** Rotates sensor-natural normalized coordinates (0..1) to match current `Display.rotation` (0..3). */
fun rotateNormalizedTouch(nx: Float, ny: Float, rotation: Int): Pair<Float, Float> {
    val cx = nx.coerceIn(0f, 1f)
    val cy = ny.coerceIn(0f, 1f)
    return when (rotation) {
        1 -> cy to (1f - cx)
        2 -> (1f - cx) to (1f - cy)
        3 -> (1f - cy) to cx
        else -> cx to cy
    }
}

/** Converts display-rotated normalized coordinates (0..1) back into sensor-natural touch coordinates. */
fun unrotateNormalizedTouch(sx: Float, sy: Float, rotation: Int): Pair<Float, Float> {
    val cx = sx.coerceIn(0f, 1f)
    val cy = sy.coerceIn(0f, 1f)
    return when (rotation) {
        1 -> (1f - cy) to cx
        2 -> (1f - cx) to (1f - cy)
        3 -> cy to (1f - cx)
        else -> cx to cy
    }
}

/** Packs Linux `struct input_event` tuples `(type, code, value)` into one atomic write buffer. */
fun packEvdevEvents(is64Bit: Boolean, events: List<Triple<Int, Int, Int>>): ByteArray {
    val stride = if (is64Bit) 24 else 16
    val headerOffset = if (is64Bit) 16 else 8
    val buf = ByteBuffer.allocate(events.size * stride).order(ByteOrder.LITTLE_ENDIAN)
    events.forEachIndexed { index, (type, code, value) ->
        val base = index * stride + headerOffset
        buf.putShort(base, type.toShort())
        buf.putShort(base + 2, code.toShort())
        buf.putInt(base + 4, value)
    }
    return buf.array()
}

private fun axisRange(block: String, axis: String): Pair<Int, Int>? {
    val m = Regex("$axis\\s*:\\s*value\\s+-?\\d+,\\s*min\\s+(-?\\d+),\\s*max\\s+(-?\\d+)").find(block)
        ?: return null
    val min = m.groupValues[1].toInt()
    val max = m.groupValues[2].toInt()
    return if (max > min) min to max else null
}

private fun axisFuzz(block: String, axis: String): Int {
    val m = Regex("$axis\\s*:[^\\n]*?fuzz\\s+(-?\\d+)").find(block) ?: return 0
    return m.groupValues[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
}

/**
 * Unbuffered binary decoder for Linux kernel `/dev/input/event*` (`struct input_event`).
 * - 64-bit ABI: 24 bytes per event (`tv_sec:8, tv_usec:8, type:2, code:2, value:4`).
 * - 32-bit ABI: 16 bytes per event (`tv_sec:4, tv_usec:4, type:2, code:2, value:4`).
 * Handles both Multitouch Protocol B (`ABS_MT_SLOT` + `ABS_MT_TRACKING_ID`) and `BTN_TOUCH` fallback.
 */
class EvdevBinaryParser(
    private val device: TouchDevice,
    private val is64Bit: Boolean,
    private val clock: () -> Long = { SystemClock.uptimeMillis() },
    private val emit: (RawTouch) -> Unit
) {
    private class Slot {
        var active = false
        var x = 0
        var y = 0
        var started = false
        var ended = false
        var moved = false
    }

    private val stride = if (is64Bit) 24 else 16
    private val headerOffset = if (is64Bit) 16 else 8
    private val remainder = ByteArray(24)
    private var remainderLen = 0

    private val slots = Array(MAX_SLOTS) { Slot() }
    private var current = 0
    private var sawTrackingIdInPacket = false
    private var pendingBtnTouch: Int? = null

    fun feed(bytes: ByteArray, length: Int) {
        var offset = 0
        if (remainderLen > 0) {
            val need = stride - remainderLen
            if (length < need) {
                System.arraycopy(bytes, 0, remainder, remainderLen, length)
                remainderLen += length
                return
            }
            System.arraycopy(bytes, 0, remainder, remainderLen, need)
            decodeStruct(remainder, 0)
            remainderLen = 0
            offset = need
        }
        while (offset + stride <= length) {
            decodeStruct(bytes, offset)
            offset += stride
        }
        val left = length - offset
        if (left > 0) {
            System.arraycopy(bytes, offset, remainder, 0, left)
            remainderLen = left
        }
    }

    private fun decodeStruct(buf: ByteArray, base: Int) {
        val bb = ByteBuffer.wrap(buf, base + headerOffset, 8).order(ByteOrder.LITTLE_ENDIAN)
        val type = bb.short.toInt() and 0xffff
        val code = bb.short.toInt() and 0xffff
        val value = bb.int
        onEvent(type, code, value)
    }

    fun onEvent(type: Int, code: Int, value: Int) {
        when (type) {
            EV_ABS -> when (code) {
                ABS_MT_SLOT -> current = value.coerceIn(0, MAX_SLOTS - 1)
                ABS_MT_TRACKING_ID -> {
                    sawTrackingIdInPacket = true
                    val s = slots[current]
                    if (value < 0) s.ended = true else s.started = true
                }
                ABS_MT_POSITION_X, ABS_X -> {
                    slots[current].x = value
                    slots[current].moved = true
                }
                ABS_MT_POSITION_Y, ABS_Y -> {
                    slots[current].y = value
                    slots[current].moved = true
                }
            }
            EV_KEY -> if (code == BTN_TOUCH) {
                pendingBtnTouch = value
            }
            EV_SYN -> if (code == SYN_REPORT) {
                flush()
            }
        }
    }

    private fun flush() {
        val btn = pendingBtnTouch
        if (!sawTrackingIdInPacket && btn != null) {
            if (btn != 0) {
                if (!slots[current].active) slots[current].started = true
            } else {
                for (s in slots) {
                    if (s.active) s.ended = true
                }
            }
        }
        sawTrackingIdInPacket = false
        pendingBtnTouch = null

        val now = clock()
        for (i in slots.indices) {
            val s = slots[i]
            when {
                s.started && !s.active -> {
                    s.active = true
                    send(StepAction.DOWN, i, s, now)
                }
                s.ended && s.active -> {
                    s.active = false
                    send(StepAction.UP, i, s, now)
                }
                s.moved && s.active -> send(StepAction.MOVE, i, s, now)
            }
            s.started = false
            s.ended = false
            s.moved = false
        }
    }

    private fun send(action: StepAction, slot: Int, s: Slot, timeMs: Long) {
        val nx = ((s.x - device.minX).toFloat() / (device.maxX - device.minX)).coerceIn(0f, 1f)
        val ny = ((s.y - device.minY).toFloat() / (device.maxY - device.minY)).coerceIn(0f, 1f)
        emit(RawTouch(action, slot, nx, ny, timeMs))
    }

    companion object {
        private const val MAX_SLOTS = 10
        const val EV_SYN = 0x00
        const val EV_KEY = 0x01
        const val EV_ABS = 0x03
        const val SYN_REPORT = 0x00
        const val BTN_TOOL_FINGER = 0x145
        const val BTN_TOUCH = 0x14a
        const val ABS_X = 0x00
        const val ABS_Y = 0x01
        const val ABS_MT_SLOT = 0x2f
        const val ABS_MT_TOUCH_MAJOR = 0x30
        const val ABS_MT_WIDTH_MAJOR = 0x32
        const val ABS_MT_POSITION_X = 0x35
        const val ABS_MT_POSITION_Y = 0x36
        const val ABS_MT_TRACKING_ID = 0x39
        const val ABS_MT_PRESSURE = 0x3a
    }
}

/**
 * Builds Linux Multi-Touch Protocol B `struct input_event` frames on dedicated high virtual slots
 * (e.g. slots 9..6) so virtual taps coexist with real fingers (slots 0..5) on the same touchscreen
 * device without ever cancelling ongoing real-finger scrolls/drags.
 */
class EvdevSlotFrameBuilder(
    val device: TouchDevice,
    private val is64Bit: Boolean
) {
    private val maxUsableSlot = device.maxSlot.coerceAtMost(9)
    val firstVirtualSlot: Int = (maxUsableSlot - 3).coerceAtLeast(2)
    private val virtualSlots: IntArray = (maxUsableSlot downTo firstVirtualSlot).toList().toIntArray()

    private val lock = Any()
    private val realActive = BooleanArray(firstVirtualSlot)
    private val keyToVirtualSlot = HashMap<Int, Int>()
    private val virtualUsed = BooleanArray(virtualSlots.size)
    private val lastRawX = IntArray(virtualSlots.size) { Int.MIN_VALUE }
    private val lastRawY = IntArray(virtualSlots.size) { Int.MIN_VALUE }
    private var lastRealKernelSlot = 0
    private var observeCursorSlot = 0
    private var trackingCounter = 500

    private val stride = if (is64Bit) 24 else 16
    private val headerOffset = if (is64Bit) 16 else 8
    private val remainder = ByteArray(24)
    private var remainderLen = 0

    /** Passively observes raw evdev bytes from `/dev/input/eventX` to track active real-finger slots. */
    fun observeHardwareBytes(bytes: ByteArray, length: Int) = synchronized(lock) {
        var offset = 0
        if (remainderLen > 0) {
            val need = stride - remainderLen
            if (length < need) {
                System.arraycopy(bytes, 0, remainder, remainderLen, length)
                remainderLen += length
                return@synchronized
            }
            System.arraycopy(bytes, 0, remainder, remainderLen, need)
            observeEventAt(remainder, 0)
            remainderLen = 0
            offset = need
        }
        while (offset + stride <= length) {
            observeEventAt(bytes, offset)
            offset += stride
        }
        val left = length - offset
        if (left > 0) {
            System.arraycopy(bytes, offset, remainder, 0, left)
            remainderLen = left
        }
    }

    private fun observeEventAt(buf: ByteArray, base: Int) {
        val bb = ByteBuffer.wrap(buf, base + headerOffset, 8).order(ByteOrder.LITTLE_ENDIAN)
        val type = bb.short.toInt() and 0xffff
        val code = bb.short.toInt() and 0xffff
        val value = bb.int
        if (type == EvdevBinaryParser.EV_ABS) {
            when (code) {
                EvdevBinaryParser.ABS_MT_SLOT -> {
                    observeCursorSlot = value
                    if (value in 0 until firstVirtualSlot) {
                        lastRealKernelSlot = value
                    }
                }
                EvdevBinaryParser.ABS_MT_TRACKING_ID -> {
                    if (observeCursorSlot in 0 until firstVirtualSlot) {
                        realActive[observeCursorSlot] = value >= 0
                    }
                }
            }
        }
    }

    fun buildDown(callerKey: Int, sx: Float, sy: Float, rotation: Int): ByteArray? = synchronized(lock) {
        if (keyToVirtualSlot.containsKey(callerKey)) return@synchronized null
        val vIdx = virtualUsed.indexOfFirst { !it }
        if (vIdx < 0) return@synchronized null
        virtualUsed[vIdx] = true
        val vSlot = virtualSlots[vIdx]
        keyToVirtualSlot[callerKey] = vIdx

        val (rawX, rawY) = computeRawCoords(vIdx, sx, sy, rotation)
        val trkId = nextTrackingId(vSlot)
        val events = ArrayList<Triple<Int, Int, Int>>(11)
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_SLOT, vSlot))
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_TRACKING_ID, trkId))
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_POSITION_X, rawX))
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_POSITION_Y, rawY))
        device.pressureRange?.let { (minP, maxP) ->
            val p = ((minP + maxP) / 2).coerceIn(minP.coerceAtLeast(1), maxP)
            events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_PRESSURE, p))
        }
        device.touchMajorRange?.let { (minM, maxM) ->
            val m = (minM + (maxM - minM) / 14).coerceIn(minM.coerceAtLeast(1), maxM)
            events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_TOUCH_MAJOR, m))
        }
        device.widthMajorRange?.let { (minW, maxW) ->
            val w = (minW + (maxW - minW) / 14).coerceIn(minW.coerceAtLeast(1), maxW)
            events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_WIDTH_MAJOR, w))
        }
        if (device.hasBtnTouch) {
            events.add(Triple(EvdevBinaryParser.EV_KEY, EvdevBinaryParser.BTN_TOUCH, 1))
        }
        if (device.hasBtnToolFinger) {
            events.add(Triple(EvdevBinaryParser.EV_KEY, EvdevBinaryParser.BTN_TOOL_FINGER, 1))
        }
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_SLOT, lastRealKernelSlot))
        events.add(Triple(EvdevBinaryParser.EV_SYN, EvdevBinaryParser.SYN_REPORT, 0))
        packEvdevEvents(is64Bit, events)
    }

    fun buildMove(callerKey: Int, sx: Float, sy: Float, rotation: Int): ByteArray? = synchronized(lock) {
        val vIdx = keyToVirtualSlot[callerKey] ?: return@synchronized null
        val vSlot = virtualSlots[vIdx]
        val (rawX, rawY) = computeRawCoords(vIdx, sx, sy, rotation)
        val events = ArrayList<Triple<Int, Int, Int>>(5)
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_SLOT, vSlot))
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_POSITION_X, rawX))
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_POSITION_Y, rawY))
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_SLOT, lastRealKernelSlot))
        events.add(Triple(EvdevBinaryParser.EV_SYN, EvdevBinaryParser.SYN_REPORT, 0))
        packEvdevEvents(is64Bit, events)
    }

    fun buildUp(callerKey: Int): ByteArray? = synchronized(lock) {
        val vIdx = keyToVirtualSlot.remove(callerKey) ?: return@synchronized null
        virtualUsed[vIdx] = false
        val vSlot = virtualSlots[vIdx]
        val anyStillDown = realActive.any { it } || virtualUsed.any { it }
        val events = buildReleaseSlotEvents(vSlot, emitBtnRelease = !anyStillDown)
        packEvdevEvents(is64Bit, events)
    }

    fun buildReleaseAll(): ByteArray? = synchronized(lock) {
        if (keyToVirtualSlot.isEmpty()) return@synchronized null
        val activeIndices = keyToVirtualSlot.values.toList()
        keyToVirtualSlot.clear()
        virtualUsed.fill(false)
        val events = ArrayList<Triple<Int, Int, Int>>(activeIndices.size * 7)
        val anyRealDown = realActive.any { it }
        activeIndices.forEachIndexed { idx, vIdx ->
            val isLast = idx == activeIndices.lastIndex
            val vSlot = virtualSlots[vIdx]
            events.addAll(buildReleaseSlotEvents(vSlot, emitBtnRelease = isLast && !anyRealDown))
        }
        packEvdevEvents(is64Bit, events)
    }

    private fun buildReleaseSlotEvents(
        vSlot: Int,
        emitBtnRelease: Boolean
    ): List<Triple<Int, Int, Int>> {
        val events = ArrayList<Triple<Int, Int, Int>>(9)
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_SLOT, vSlot))
        if (device.pressureRange != null) {
            events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_PRESSURE, 0))
        }
        if (device.touchMajorRange != null) {
            events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_TOUCH_MAJOR, 0))
        }
        if (device.widthMajorRange != null) {
            events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_WIDTH_MAJOR, 0))
        }
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_TRACKING_ID, -1))
        if (emitBtnRelease) {
            if (device.hasBtnTouch) {
                events.add(Triple(EvdevBinaryParser.EV_KEY, EvdevBinaryParser.BTN_TOUCH, 0))
            }
            if (device.hasBtnToolFinger) {
                events.add(Triple(EvdevBinaryParser.EV_KEY, EvdevBinaryParser.BTN_TOOL_FINGER, 0))
            }
        }
        events.add(Triple(EvdevBinaryParser.EV_ABS, EvdevBinaryParser.ABS_MT_SLOT, lastRealKernelSlot))
        events.add(Triple(EvdevBinaryParser.EV_SYN, EvdevBinaryParser.SYN_REPORT, 0))
        return events
    }

    private fun computeRawCoords(vIdx: Int, sx: Float, sy: Float, rotation: Int): Pair<Int, Int> {
        val (nx, ny) = unrotateNormalizedTouch(sx, sy, rotation)
        val spanX = (device.maxX - device.minX).coerceAtLeast(1)
        val spanY = (device.maxY - device.minY).coerceAtLeast(1)
        var rx = (device.minX + nx * spanX).toInt().coerceIn(device.minX, device.maxX)
        var ry = (device.minY + ny * spanY).toInt().coerceIn(device.minY, device.maxY)
        val nudgeX = (device.fuzzX + 1).coerceAtMost(8)
        val nudgeY = (device.fuzzY + 1).coerceAtMost(8)
        if (rx == lastRawX[vIdx]) {
            rx = if (rx + nudgeX <= device.maxX) rx + nudgeX else (rx - nudgeX).coerceAtLeast(device.minX)
        }
        if (ry == lastRawY[vIdx]) {
            ry = if (ry + nudgeY <= device.maxY) ry + nudgeY else (ry - nudgeY).coerceAtLeast(device.minY)
        }
        lastRawX[vIdx] = rx
        lastRawY[vIdx] = ry
        return rx to ry
    }

    private fun nextTrackingId(vSlot: Int): Int {
        if (device.maxTrackingId < 64) {
            return vSlot.coerceIn(0, device.maxTrackingId)
        }
        val upper = device.maxTrackingId.coerceAtMost(60_000)
        val lower = 500.coerceAtMost(upper / 2).coerceAtLeast(1)
        trackingCounter += 1
        if (trackingCounter > upper || trackingCounter < lower) {
            trackingCounter = lower
        }
        return trackingCounter
    }
}

/**
 * Text parser kept for PTY `getevent -lt` fallback when direct `/dev/input/event*` open is blocked.
 */
class GetEventParser(
    private val device: TouchDevice,
    private val rotation: () -> Int = { 0 },
    private val clock: () -> Long = { SystemClock.uptimeMillis() },
    private val emit: (RawTouch) -> Unit
) {
    private val binary = EvdevBinaryParser(
        device = device,
        is64Bit = true,
        clock = { lastTimeMs },
        emit = { raw ->
            val (rx, ry) = rotateNormalizedTouch(raw.x, raw.y, rotation())
            emit(raw.copy(x = rx, y = ry))
        }
    )
    private var lastTimeMs = 0L

    fun feed(line: String) {
        TIME.find(line)?.let {
            val sec = it.groupValues[1].toLong()
            val frac = it.groupValues[2].padEnd(3, '0').take(3).toLong()
            lastTimeMs = sec * 1000L + frac
        } ?: run { lastTimeMs = clock() }

        val m = EVENT.find(line) ?: return
        val type = m.groupValues[1]
        val code = m.groupValues[2]
        val rawVal = m.groupValues[3]
        when {
            type == "EV_ABS" -> {
                val v = rawVal.toLongOrNull(16)?.toInt() ?: return
                val c = when (code) {
                    "ABS_MT_SLOT" -> EvdevBinaryParser.ABS_MT_SLOT
                    "ABS_MT_TRACKING_ID" -> EvdevBinaryParser.ABS_MT_TRACKING_ID
                    "ABS_MT_POSITION_X" -> EvdevBinaryParser.ABS_MT_POSITION_X
                    "ABS_MT_POSITION_Y" -> EvdevBinaryParser.ABS_MT_POSITION_Y
                    else -> return
                }
                binary.onEvent(EvdevBinaryParser.EV_ABS, c, v)
            }
            type == "EV_KEY" && code == "BTN_TOUCH" -> {
                val down = rawVal == "DOWN" || rawVal == "00000001"
                binary.onEvent(EvdevBinaryParser.EV_KEY, EvdevBinaryParser.BTN_TOUCH, if (down) 1 else 0)
            }
            type == "EV_SYN" && code == "SYN_REPORT" -> {
                binary.onEvent(EvdevBinaryParser.EV_SYN, EvdevBinaryParser.SYN_REPORT, 0)
            }
        }
    }

    private companion object {
        val TIME = Regex("""\[\s*(\d+)\.(\d+)\]""")
        val EVENT = Regex("""(EV_[A-Z]+)\s+([A-Z_0-9]+)\s+([0-9a-fA-F]{8}|DOWN|UP)""")
    }
}

/**
 * Passively captures live touchscreen events through the root helper Binder bridge (unbuffered
 * kernel `/dev/input/event*` reads) and rotates coordinates to match the current display rotation.
 */
internal class TouchCapture(
    private val client: GameDeckFreeformClient,
    private val rotation: () -> Int
) {
    suspend fun start(onTouch: (RawTouch) -> Unit): String? {
        return client.startTouchCapture { raw ->
            val (fx, fy) = rotateNormalizedTouch(raw.x, raw.y, rotation())
            onTouch(raw.copy(x = fx, y = fy))
        }
    }

    fun stop() {
        client.stopTouchCapture()
    }
}
