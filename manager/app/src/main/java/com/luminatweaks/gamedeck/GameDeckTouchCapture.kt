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
    val direct: Boolean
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
        result.add(
            TouchDevice(
                path = path,
                name = name,
                minX = x.first,
                maxX = x.second,
                minY = y.first,
                maxY = y.second,
                direct = block.contains("INPUT_PROP_DIRECT")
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

private fun axisRange(block: String, axis: String): Pair<Int, Int>? {
    val m = Regex("$axis\\s*:\\s*value\\s+-?\\d+,\\s*min\\s+(-?\\d+),\\s*max\\s+(-?\\d+)").find(block)
        ?: return null
    val min = m.groupValues[1].toInt()
    val max = m.groupValues[2].toInt()
    return if (max > min) min to max else null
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
        const val BTN_TOUCH = 0x14a
        const val ABS_X = 0x00
        const val ABS_Y = 0x01
        const val ABS_MT_SLOT = 0x2f
        const val ABS_MT_POSITION_X = 0x35
        const val ABS_MT_POSITION_Y = 0x36
        const val ABS_MT_TRACKING_ID = 0x39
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
