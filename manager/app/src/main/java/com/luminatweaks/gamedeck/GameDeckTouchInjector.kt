package com.luminatweaks.gamedeck

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent

/**
 * Turns pointer down/move/up calls into multi-pointer MotionEvents sent through the root helper.
 * Pointer ids are caller-chosen (0..9); they are mapped to dense MotionEvent slots internally.
 */
internal class TouchInjector(
    private val client: GameDeckFreeformClient,
    private val screenW: () -> Int,
    private val screenH: () -> Int
) {
    private class Active(val id: Int, var x: Float, var y: Float)

    private val lock = Any()
    private val active = ArrayList<Active>()
    private var downTime = 0L

    suspend fun connect(): Boolean = client.ensureConnected() != null

    fun down(pointer: Int, fx: Float, fy: Float) = synchronized(lock) {
        if (active.any { it.id == pointer } || active.size >= MAX_POINTERS) return@synchronized
        val a = Active(pointer, fx * screenW(), fy * screenH())
        active.add(a)
        val first = active.size == 1
        if (first) downTime = SystemClock.uptimeMillis()
        val action = if (first) {
            MotionEvent.ACTION_DOWN
        } else {
            MotionEvent.ACTION_POINTER_DOWN or (active.lastIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        }
        send(action)
    }

    fun move(pointer: Int, fx: Float, fy: Float) = synchronized(lock) {
        val a = active.firstOrNull { it.id == pointer } ?: return@synchronized
        a.x = fx * screenW()
        a.y = fy * screenH()
        send(MotionEvent.ACTION_MOVE)
    }

    fun up(pointer: Int) = synchronized(lock) {
        val index = active.indexOfFirst { it.id == pointer }
        if (index < 0) return@synchronized
        val action = if (active.size == 1) {
            MotionEvent.ACTION_UP
        } else {
            MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        }
        send(action)
        active.removeAt(index)
    }

    fun releaseAll() = synchronized(lock) {
        if (active.isEmpty()) return@synchronized
        while (active.size > 1) {
            send(MotionEvent.ACTION_POINTER_UP or (active.lastIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
            active.removeAt(active.lastIndex)
        }
        send(MotionEvent.ACTION_UP)
        active.clear()
    }

    private fun send(action: Int) {
        val n = active.size
        val props = Array(n) { i ->
            MotionEvent.PointerProperties().apply {
                id = active[i].id
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(n) { i ->
            MotionEvent.PointerCoords().apply {
                x = active[i].x
                y = active[i].y
                pressure = 1f
                size = 1f
            }
        }
        val ev = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, n, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        try {
            client.injectMotionEvent(DEFAULT_DISPLAY, ev)
        } finally {
            ev.recycle()
        }
    }

    private companion object {
        const val MAX_POINTERS = 10
        const val DEFAULT_DISPLAY = 0
    }
}
