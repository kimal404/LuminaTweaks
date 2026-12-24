package com.luminatweaks.gamedeck

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Converts raw touch callbacks (from passive getevent capture or views) into timed macro steps.
 * - Ignores touches that begin inside [isIgnoredArea] (e.g. the floating Save/Cancel pill).
 * - Throttles dense MOVE events so recordings stay compact while preserving swipes.
 * - Caps total duration at 60 seconds and closes any dangling active pointers on [finish].
 */
class MacroRecorder(
    private val now: () -> Long = { SystemClock.uptimeMillis() },
    private val isIgnoredArea: (Float, Float) -> Boolean = { _, _ -> false }
) {
    private val lock = Any()
    private val steps = ArrayList<MacroStep>()
    private val ignoredPointers = HashSet<Int>()
    private val activePointers = HashMap<Int, Pair<Float, Float>>()
    private val lastMoveTime = HashMap<Int, Long>()

    private var start = -1L
    private var last = -1L

    @Volatile
    var tapCount: Int = 0
        private set

    fun onTouch(action: StepAction, pointer: Int, fx: Float, fy: Float, timestampMs: Long? = null) {
        synchronized(lock) {
            val x = fx.coerceIn(0f, 1f)
            val y = fy.coerceIn(0f, 1f)
            val t = timestampMs ?: now()

            when (action) {
                StepAction.DOWN -> {
                    if (isIgnoredArea(x, y)) {
                        ignoredPointers.add(pointer)
                        return
                    }
                    ignoredPointers.remove(pointer)
                }
                StepAction.MOVE -> {
                    if (pointer in ignoredPointers) return
                    val prevPos = activePointers[pointer]
                    val prevMove = lastMoveTime[pointer] ?: 0L
                    if (prevPos != null && t - prevMove < MOVE_MIN_INTERVAL_MS &&
                        abs(x - prevPos.first) < MOVE_MIN_DELTA &&
                        abs(y - prevPos.second) < MOVE_MIN_DELTA
                    ) {
                        return
                    }
                }
                StepAction.UP -> {
                    if (ignoredPointers.remove(pointer)) return
                }
            }

            if (start < 0L) {
                start = t
                last = t
            }
            if (t - start > MAX_MS) return

            val delayMs = (t - last).coerceAtLeast(0L)
            steps.add(MacroStep(action, pointer, x, y, delayMs))
            last = t

            when (action) {
                StepAction.DOWN -> {
                    activePointers[pointer] = x to y
                    lastMoveTime[pointer] = t
                    tapCount += 1
                }
                StepAction.MOVE -> {
                    activePointers[pointer] = x to y
                    lastMoveTime[pointer] = t
                }
                StepAction.UP -> {
                    activePointers.remove(pointer)
                    lastMoveTime.remove(pointer)
                }
            }
        }
    }

    fun finish(): List<MacroStep> = synchronized(lock) {
        if (activePointers.isNotEmpty()) {
            activePointers.forEach { (pointer, pos) ->
                steps.add(MacroStep(StepAction.UP, pointer, pos.first, pos.second, 0L))
            }
            activePointers.clear()
        }
        steps.toList()
    }

    private companion object {
        const val MAX_MS = 60_000L
        const val MOVE_MIN_INTERVAL_MS = 16L
        const val MOVE_MIN_DELTA = 0.004f
    }
}

internal const val IDLE_DOWN_CAP_MS = 90L

internal fun effectiveStepDelayMs(step: MacroStep, trimIdle: Boolean, speed: Float): Long {
    val raw = step.delayMs.coerceAtLeast(0L)
    val capped = if (trimIdle && step.action == StepAction.DOWN) minOf(raw, IDLE_DOWN_CAP_MS) else raw
    val safeSpeed = if (speed.isFinite() && speed >= 1f) speed.coerceAtMost(5f) else 1f
    return (capped / safeSpeed).toLong().coerceAtLeast(0L)
}

internal fun estimatedMacroDurationMs(macro: Macro): Long {
    if (macro.steps.size < 2) return 0L
    var total = 0L
    for (step in macro.steps) {
        total += effectiveStepDelayMs(step, macro.trimIdle, macro.speed)
    }
    return total
}

/** Replays a macro through [TouchInjector]; always releases injected pointers when it ends. */
internal class MacroPlayer(
    private val scope: CoroutineScope,
    private val injector: TouchInjector,
    private val onStateChanged: (playingMacroId: String?) -> Unit = {}
) {
    private var job: Job? = null
    @Volatile
    private var runToken = 0L

    @Volatile
    var activeMacroId: String? = null
        private set

    val isPlaying: Boolean get() = job?.isActive == true

    fun play(macro: Macro) {
        if (macro.steps.size < 2) return
        stop()
        val token = ++runToken
        activeMacroId = macro.id
        onStateChanged(macro.id)
        job = scope.launch {
            try {
                do {
                    for (s in macro.steps) {
                        val waitMs = effectiveStepDelayMs(s, macro.trimIdle, macro.speed)
                        if (waitMs > 0L) delay(waitMs)
                        when (s.action) {
                            StepAction.DOWN -> injector.down(s.pointer, s.x, s.y)
                            StepAction.MOVE -> injector.move(s.pointer, s.x, s.y)
                            StepAction.UP -> injector.up(s.pointer)
                        }
                    }
                    injector.releaseAll()
                    if (macro.repeat) delay(LOOP_GAP_MS)
                } while (macro.repeat && isActive)
            } finally {
                injector.releaseAll()
                if (runToken == token) {
                    activeMacroId = null
                    job = null
                    onStateChanged(null)
                }
            }
        }
    }

    fun stop() {
        val hadJob = job != null || activeMacroId != null
        runToken += 1
        job?.cancel()
        job = null
        activeMacroId = null
        injector.releaseAll()
        if (hadJob) onStateChanged(null)
    }

    private companion object {
        const val LOOP_GAP_MS = 50L
    }
}
