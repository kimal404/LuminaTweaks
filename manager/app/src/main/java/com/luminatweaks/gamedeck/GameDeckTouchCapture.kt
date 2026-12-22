package com.luminatweaks.gamedeck

import android.os.SystemClock
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One touch event read from the kernel, already converted to display fractions (0..1). */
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

private fun axisRange(block: String, axis: String): Pair<Int, Int>? {
    val m = Regex("$axis\\s*:\\s*value\\s+-?\\d+,\\s*min\\s+(-?\\d+),\\s*max\\s+(-?\\d+)").find(block)
        ?: return null
    val min = m.groupValues[1].toInt()
    val max = m.groupValues[2].toInt()
    return if (max > min) min to max else null
}

/**
 * Turns `getevent -lt` lines (multitouch protocol B) into DOWN/MOVE/UP events.
 * [rotation] returns the current Surface rotation (0..3); the touch panel always reports in its
 * natural orientation, so coordinates are rotated to match what the user sees.
 */
class GetEventParser(
    private val device: TouchDevice,
    private val rotation: () -> Int,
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

    private val slots = Array(MAX_SLOTS) { Slot() }
    private var current = 0
    private var timeMs = 0L

    fun feed(line: String) {
        TIME.find(line)?.let {
            val sec = it.groupValues[1].toLong()
            val frac = it.groupValues[2].padEnd(3, '0').take(3).toLong()
            timeMs = sec * 1000L + frac
        } ?: run { timeMs = clock() }

        val m = EVENT.find(line) ?: return
        val type = m.groupValues[1]
        val code = m.groupValues[2]
        val value = m.groupValues[3].toLong(16)
        when {
            type == "EV_ABS" && code == "ABS_MT_SLOT" -> current = value.toInt().coerceIn(0, MAX_SLOTS - 1)
            type == "EV_ABS" && code == "ABS_MT_TRACKING_ID" -> {
                val s = slots[current]
                if (value == END_ID) s.ended = true else s.started = true
            }
            type == "EV_ABS" && code == "ABS_MT_POSITION_X" -> {
                slots[current].x = value.toInt()
                slots[current].moved = true
            }
            type == "EV_ABS" && code == "ABS_MT_POSITION_Y" -> {
                slots[current].y = value.toInt()
                slots[current].moved = true
            }
            type == "EV_SYN" && code == "SYN_REPORT" -> flush()
        }
    }

    private fun flush() {
        for (i in slots.indices) {
            val s = slots[i]
            when {
                s.started && !s.active -> {
                    s.active = true
                    send(StepAction.DOWN, i, s)
                }
                s.ended && s.active -> {
                    s.active = false
                    send(StepAction.UP, i, s)
                }
                s.moved && s.active -> send(StepAction.MOVE, i, s)
            }
            s.started = false
            s.ended = false
            s.moved = false
        }
    }

    private fun send(action: StepAction, slot: Int, s: Slot) {
        val nx = ((s.x - device.minX).toFloat() / (device.maxX - device.minX)).coerceIn(0f, 1f)
        val ny = ((s.y - device.minY).toFloat() / (device.maxY - device.minY)).coerceIn(0f, 1f)
        val (fx, fy) = when (rotation()) {
            1 -> ny to (1f - nx)
            2 -> (1f - nx) to (1f - ny)
            3 -> (1f - ny) to nx
            else -> nx to ny
        }
        emit(RawTouch(action, slot, fx, fy, timeMs))
    }

    private companion object {
        const val MAX_SLOTS = 10
        const val END_ID = 0xffffffffL
        val TIME = Regex("""\[\s*(\d+)\.(\d+)\]""")
        val EVENT = Regex("""(EV_[A-Z]+)\s+([A-Z_0-9]+)\s+([0-9a-fA-F]{8})""")
    }
}

/**
 * Reads the real touchscreen through root `getevent`, without grabbing it, so the game keeps
 * receiving every touch while it is being recorded.
 */
internal class TouchCapture(
    private val scope: CoroutineScope,
    private val rotation: () -> Int
) {
    @Volatile
    private var process: Process? = null

    @Volatile
    private var childPid: Int? = null

    /** Returns null when capture started, or a short error text. */
    suspend fun start(onTouch: (RawTouch) -> Unit): String? = withContext(Dispatchers.IO) {
        stop()
        val listing = runCatching { suOutput("getevent -pl") }.getOrNull()
            ?: return@withContext "root"
        val devices = parseTouchDevices(listing)
        val device = devices.firstOrNull { it.direct } ?: devices.firstOrNull()
            ?: return@withContext "device"
        val proc = runCatching {
            ProcessBuilder("su", "-c", "echo $$; exec getevent -lt '${device.path}'")
                .redirectErrorStream(true)
                .start()
        }.getOrNull() ?: return@withContext "root"
        process = proc
        val parser = GetEventParser(device, rotation, emit = onTouch)
        scope.launch(Dispatchers.IO) {
            runCatching {
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    val firstLine = reader.readLine()?.trim()
                    val parsedPid = firstLine?.toIntOrNull()
                    if (parsedPid != null) {
                        childPid = parsedPid
                    } else if (firstLine != null) {
                        parser.feed(firstLine)
                    }
                    var line = reader.readLine()
                    while (line != null) {
                        parser.feed(line)
                        line = reader.readLine()
                    }
                }
            }
        }
        null
    }

    fun stop() {
        val proc = process
        val pid = childPid
        process = null
        childPid = null
        if (proc != null) {
            runCatching { proc.destroy() }
        }
        if (pid != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { suOutput("kill -9 $pid 2>/dev/null || true") }
            }
        }
    }

    private fun suOutput(cmd: String): String {
        val proc = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        val text = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        return text
    }
}
