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
 * Builds multi-pointer MotionEvents (fallback path used inside the root helper when the kernel
 * slot injector is unavailable). Coordinates are normalized 0..1.
 */
internal class MultiPointerMotionSender(
    private val screenW: () -> Int,
    private val screenH: () -> Int,
    private val sink: (MotionEvent) -> Unit
) {
    private class Active(val callerKey: Int, val slotId: Int, var x: Float, var y: Float)

    private val lock = Any()
    private val allocator = PointerSlotAllocator(MAX_POINTERS)
    private val active = ArrayList<Active>()
    private var downTime = 0L
    private var lastEventTime = 0L

    fun down(pointer: Int, fx: Float, fy: Float) = synchronized(lock) {
        if (active.any { it.callerKey == pointer }) return@synchronized
        val slot = allocator.acquire(pointer)
        if (slot < 0) return@synchronized
        val w = screenW().coerceAtLeast(1)
        val h = screenH().coerceAtLeast(1)
        active.add(Active(pointer, slot, fx.coerceIn(0f, 1f) * w, fy.coerceIn(0f, 1f) * h))
        val first = active.size == 1
        if (first) downTime = SystemClock.uptimeMillis()
        send(
            if (first) MotionEvent.ACTION_DOWN
            else MotionEvent.ACTION_POINTER_DOWN or (active.lastIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        )
    }

    fun move(pointer: Int, fx: Float, fy: Float) = synchronized(lock) {
        val a = active.firstOrNull { it.callerKey == pointer } ?: return@synchronized
        a.x = fx.coerceIn(0f, 1f) * screenW().coerceAtLeast(1)
        a.y = fy.coerceIn(0f, 1f) * screenH().coerceAtLeast(1)
        send(MotionEvent.ACTION_MOVE)
    }

    fun up(pointer: Int) = synchronized(lock) {
        val index = active.indexOfFirst { it.callerKey == pointer }
        if (index < 0) return@synchronized
        send(
            if (active.size == 1) MotionEvent.ACTION_UP
            else MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        )
        active.removeAt(index)
        allocator.release(pointer)
    }

    fun releaseAll() = synchronized(lock) {
        while (active.size > 1) {
            val removed = active[active.lastIndex]
            send(MotionEvent.ACTION_POINTER_UP or (active.lastIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT))
            active.removeAt(active.lastIndex)
            allocator.release(removed.callerKey)
        }
        if (active.isNotEmpty()) {
            send(MotionEvent.ACTION_UP)
            active.clear()
        }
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
        val now = maxOf(SystemClock.uptimeMillis(), lastEventTime + 1, downTime)
        lastEventTime = now
        val ev = MotionEvent.obtain(
            downTime, now, action, n, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        try {
            sink(ev)
        } finally {
            ev.recycle()
        }
    }

    private companion object {
        const val MAX_POINTERS = 10
    }
}

/**
 * Sends pointer down/move/up calls to the root helper, which injects them as extra multi-touch
 * slots on the real touchscreen device so real-finger scrolling is never cancelled.
 */
internal class TouchInjector(
    private val client: GameDeckFreeformClient,
    private val screenW: () -> Int,
    private val screenH: () -> Int,
    private val rotation: () -> Int = { 0 }
) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val pendingUps = HashMap<Int, Runnable>()

    val isConnected: Boolean get() = client.isConnected

    suspend fun connect(): Boolean = client.ensureConnected() != null

    fun down(pointer: Int, fx: Float, fy: Float) {
        client.injectTouchSlot(StepAction.DOWN, pointer, fx, fy, rotation())
    }

    fun move(pointer: Int, fx: Float, fy: Float) {
        client.injectTouchSlot(StepAction.MOVE, pointer, fx, fy, rotation())
    }

    fun up(pointer: Int) {
        client.injectTouchSlot(StepAction.UP, pointer, 0f, 0f, rotation())
    }

    fun tap(pointer: Int, fx: Float, fy: Float, holdMs: Long = 42L) {
        val r = Runnable {
            synchronized(pendingUps) { pendingUps.remove(pointer) }
            up(pointer)
        }
        synchronized(pendingUps) {
            pendingUps.remove(pointer)?.let { mainHandler.removeCallbacks(it) }
            pendingUps[pointer] = r
        }
        down(pointer, fx, fy)
        mainHandler.postDelayed(r, holdMs.coerceAtLeast(1L))
    }

    fun releaseAll() {
        synchronized(pendingUps) {
            pendingUps.values.forEach { mainHandler.removeCallbacks(it) }
            pendingUps.clear()
        }
        client.releaseTouchSlots()
    }
}
