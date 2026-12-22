package com.luminatweaks.gamedeck

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Converts raw touch callbacks into timed macro steps. Ignores events after 60 s. */
class MacroRecorder(private val now: () -> Long = { SystemClock.uptimeMillis() }) {
    private val steps = ArrayList<MacroStep>()
    private var start = -1L
    private var last = -1L

    fun onTouch(action: StepAction, pointer: Int, fx: Float, fy: Float) {
        val t = now()
        if (start < 0) {
            start = t
            last = t
        }
        if (t - start > MAX_MS) return
        steps.add(MacroStep(action, pointer, fx.coerceIn(0f, 1f), fy.coerceIn(0f, 1f), t - last))
        last = t
    }

    fun finish(): List<MacroStep> = steps.toList()

    private companion object {
        const val MAX_MS = 60_000L
    }
}

/** Replays a macro through [TouchInjector]; always releases injected pointers when it ends. */
internal class MacroPlayer(
    private val scope: CoroutineScope,
    private val injector: TouchInjector
) {
    private var job: Job? = null

    val isPlaying: Boolean get() = job?.isActive == true

    fun play(macro: Macro) {
        if (macro.steps.size < 2) return
        stop()
        job = scope.launch {
            try {
                do {
                    for (s in macro.steps) {
                        if (s.delayMs > 0) delay(s.delayMs)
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
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        injector.releaseAll()
    }

    private companion object {
        const val LOOP_GAP_MS = 50L
    }
}
