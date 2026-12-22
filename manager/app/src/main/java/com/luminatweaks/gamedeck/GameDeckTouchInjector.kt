package com.luminatweaks.gamedeck

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent

/**
 * Maps arbitrary caller keys to dense, stable Android pointer IDs in `0 until maxSlots`.
 * Game engines (Unity, Cocos2d-x, Moonton) reject pointer IDs >= 10, so every injected touch
 * must use a low slot ID (0 for single touch, 1 for second concurrent touch) without swapping IDs
 * mid-gesture when an earlier finger lifts.
 */
internal class PointerSlotAllocator(private val maxSlots: Int = 10) {
    private val used = BooleanArray(maxSlots)
    private val keyToSlot = HashMap<Int, Int>()

    fun acquire(callerKey: Int): Int {
        keyToSlot[callerKey]?.let { return it }
        val free = used.indexOfFirst { !it }
        if (free < 0) return -1
        used[free] = true
        keyToSlot[callerKey] = free
        return free
    }

    fun slotOf(callerKey: Int): Int = keyToSlot[callerKey] ?: -1

    fun release(callerKey: Int): Int {
        val slot = keyToSlot.remove(callerKey) ?: return -1
        if (slot in used.indices) used[slot] = false
        return slot
    }

    fun clear() {
        keyToSlot.clear()
        used.fill(false)
    }
}

/**
 * Turns pointer down/move/up calls into multi-pointer MotionEvents sent through the root helper.
 */
internal class TouchInjector(
    private val client: GameDeckFreeformClient,
    private val screenW: () -> Int,
    private val screenH: () -> Int
) {
    private class Active(val callerKey: Int, val slotId: Int, var x: Float, var y: Float)

    private val lock = Any()
    private val allocator = PointerSlotAllocator(MAX_POINTERS)
    private val active = ArrayList<Active>()
    private var downTime = 0L

    val isConnected: Boolean get() = client.isConnected

    suspend fun connect(): Boolean = client.ensureConnected() != null

    fun down(pointer: Int, fx: Float, fy: Float) = synchronized(lock) {
        if (active.any { it.callerKey == pointer }) return@synchronized
        val slot = allocator.acquire(pointer)
        if (slot < 0) return@synchronized
        val w = screenW().coerceAtLeast(1)
        val h = screenH().coerceAtLeast(1)
        val a = Active(pointer, slot, fx.coerceIn(0f, 1f) * w, fy.coerceIn(0f, 1f) * h)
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
        val a = active.firstOrNull { it.callerKey == pointer } ?: return@synchronized
        val w = screenW().coerceAtLeast(1)
        val h = screenH().coerceAtLeast(1)
        a.x = fx.coerceIn(0f, 1f) * w
        a.y = fy.coerceIn(0f, 1f) * h
        send(MotionEvent.ACTION_MOVE)
    }

    fun up(pointer: Int) = synchronized(lock) {
        val index = active.indexOfFirst { it.callerKey == pointer }
        if (index < 0) return@synchronized
        val action = if (active.size == 1) {
            MotionEvent.ACTION_UP
        } else {
            MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        }
        send(action)
        active.removeAt(index)
        allocator.release(pointer)
    }

    fun tap(pointer: Int, fx: Float, fy: Float, holdMs: Long = 42L) {
        down(pointer, fx, fy)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            up(pointer)
        }, holdMs)
    }

    fun releaseAll() = synchronized(lock) {
        if (active.isEmpty()) {
            allocator.clear()
            return@synchronized
        }
        while (active.size > 1) {
            val removed = active[active.lastIndex]
            send(MotionEvent.ACTION_POINTER_UP or (active.lastIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
            active.removeAt(active.lastIndex)
            allocator.release(removed.callerKey)
        }
        val last = active[0]
        send(MotionEvent.ACTION_UP)
        active.clear()
        allocator.release(last.callerKey)
        allocator.clear()
    }

    private fun send(action: Int) {
        val n = active.size
        if (n <= 0) return
        val props = Array(n) { i ->
            MotionEvent.PointerProperties().apply {
                id = active[i].slotId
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
        val now = SystemClock.uptimeMillis().coerceAtLeast(downTime)
        val ev = MotionEvent.obtain(
            downTime, now, action, n, props, coords,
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
