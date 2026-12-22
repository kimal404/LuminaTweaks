package com.luminatweaks.gamedeck

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * Owns every mapping overlay window: play-mode buttons, edit-mode handles and the record capture layer.
 * All calls must happen on the main thread.
 */
internal class MappingOverlayController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val injector: TouchInjector,
    private val player: MacroPlayer
) {
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private val views = ArrayList<View>()

    private val accent = Color.parseColor("#7C9CFF")
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    fun hide() {
        player.stop()
        injector.releaseAll()
        views.forEach { runCatching { windowManager.removeViewImmediate(it) } }
        views.clear()
        handler.removeCallbacksAndMessages(null)
    }

    // ---- play mode ----

    fun showPlay(config: MappingConfig) {
        hide()
        config.buttons.forEachIndexed { index, button ->
            val pointerId = PLAY_POINTER_BASE + index % 10
            val view = ButtonView(index + 1, button.mode).apply {
                setOnTouchListener { _, e ->
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            isDown = true
                            invalidate()
                            pressButton(button, config, pointerId)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            isDown = false
                            invalidate()
                            releaseButton(button, pointerId)
                        }
                    }
                    true
                }
            }
            addButtonWindow(view, button)
        }
    }

    private fun pressButton(button: MapButton, config: MappingConfig, pointerId: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.down(pointerId, button.targetX, button.targetY)
            ButtonMode.TURBO -> {
                val tick = object : Runnable {
                    override fun run() {
                        injector.down(pointerId, button.targetX, button.targetY)
                        handler.postDelayed({ injector.up(pointerId) }, TURBO_HOLD_MS)
                        handler.postDelayed(this, TURBO_PERIOD_MS)
                    }
                }
                turboTicks[button.id] = tick
                handler.post(tick)
            }
            ButtonMode.MACRO -> {
                if (player.isPlaying) {
                    player.stop()
                } else {
                    config.macros.firstOrNull { it.id == button.macroId }?.let { player.play(it) }
                }
            }
        }
    }

    private fun releaseButton(button: MapButton, pointerId: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.up(pointerId)
            ButtonMode.TURBO -> {
                turboTicks.remove(button.id)?.let { handler.removeCallbacks(it) }
                injector.up(pointerId)
            }
            ButtonMode.MACRO -> Unit
        }
    }

    private val turboTicks = HashMap<String, Runnable>()

    // ---- edit mode ----

    fun showEdit(
        config: MappingConfig,
        onChange: (MappingConfig) -> Unit,
        onDone: () -> Unit
    ) {
        hide()
        var current = config
        val (screenW, screenH) = screenSize()

        config.buttons.forEachIndexed { index, button ->
            val buttonView = ButtonView(index + 1, button.mode)
            val marker = MarkerView(index + 1)
            addButtonWindow(buttonView, button)
            val markerParams = overlayParams(markerPx(), markerPx(), touchable = true)
            positionCentered(markerParams, button.targetX * screenW, button.targetY * screenH, markerPx())
            addWindow(marker, markerParams)

            attachDrag(buttonView, button.id, screenW, screenH, windowSizePx(button)) { fx, fy ->
                current = current.copy(buttons = current.buttons.map {
                    if (it.id == button.id) it.copy(x = fx, y = fy) else it
                })
                onChange(current)
            }
            attachDrag(marker, button.id + "#t", screenW, screenH, markerPx()) { fx, fy ->
                current = current.copy(buttons = current.buttons.map {
                    if (it.id == button.id) it.copy(targetX = fx, targetY = fy) else it
                })
                onChange(current)
            }
        }

        val done = DoneView(deckText(context, "Selesai", "Done")).apply {
            setOnClickListener { onDone() }
        }
        val doneParams = overlayParams(dp(120), dp(44), touchable = true).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(24)
        }
        addWindow(done, doneParams)
    }

    private fun attachDrag(
        view: View,
        key: String,
        screenW: Int,
        screenH: Int,
        sizePx: Int,
        onMoved: (Float, Float) -> Unit
    ) {
        var startRawX = 0f
        var startRawY = 0f
        var startX = 0
        var startY = 0
        view.setOnTouchListener { v, e ->
            val lp = v.layoutParams as WindowManager.LayoutParams
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = e.rawX
                    startRawY = e.rawY
                    startX = lp.x
                    startY = lp.y
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = (startX + (e.rawX - startRawX)).toInt()
                        .coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
                    lp.y = (startY + (e.rawY - startRawY)).toInt()
                        .coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(v, lp) }
                }
                MotionEvent.ACTION_UP -> {
                    val cx = (lp.x + sizePx / 2f) / screenW
                    val cy = (lp.y + sizePx / 2f) / screenH
                    onMoved(cx.coerceIn(0f, 1f), cy.coerceIn(0f, 1f))
                }
            }
            true
        }
    }

    // ---- record mode ----

    fun showRecord(onResult: (List<MacroStep>?) -> Unit) {
        hide()
        val recorder = MacroRecorder()
        val (screenW, screenH) = screenSize()
        val view = RecordView(
            hint = deckText(context, "Lakukan gerakan, lalu tekan Stop", "Perform the moves, then press Stop"),
            stopLabel = "Stop",
            cancelLabel = deckText(context, "Batal", "Cancel")
        ) { result ->
            hide()
            onResult(result)
        }
        view.recorder = recorder
        view.screenW = screenW
        view.screenH = screenH
        val params = overlayParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            touchable = true
        ).apply { gravity = Gravity.TOP or Gravity.START }
        addWindow(view, params)
    }

    // ---- helpers ----

    private fun addButtonWindow(view: View, button: MapButton) {
        val (screenW, screenH) = screenSize()
        val size = windowSizePx(button)
        val params = overlayParams(size, size, touchable = true)
        positionCentered(params, button.x * screenW, button.y * screenH, size)
        addWindow(view, params)
    }

    private fun addWindow(view: View, params: WindowManager.LayoutParams) {
        runCatching {
            windowManager.addView(view, params)
            views.add(view)
        }
    }

    private fun positionCentered(p: WindowManager.LayoutParams, cx: Float, cy: Float, size: Int) {
        p.gravity = Gravity.TOP or Gravity.START
        p.x = (cx - size / 2f).toInt()
        p.y = (cy - size / 2f).toInt()
    }

    private fun overlayParams(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(w, h, type, flags, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun screenSize(): Pair<Int, Int> {
        val dm = DisplayMetrics()
        windowManager.defaultDisplay.getRealMetrics(dm)
        return dm.widthPixels to dm.heightPixels
    }

    private fun dp(v: Int): Int = (v * density).toInt()
    private fun windowSizePx(b: MapButton): Int = dp((BUTTON_MIN_DP + BUTTON_RANGE_DP * b.size).toInt())
    private fun markerPx(): Int = dp(44)

    // ---- views ----

    private inner class ButtonView(private val number: Int, private val mode: ButtonMode) : View(context) {
        var isDown = false
        override fun onDraw(canvas: Canvas) {
            val r = minOf(width, height) / 2f
            fill.color = if (isDown) Color.argb(200, 124, 156, 255) else Color.argb(120, 20, 24, 40)
            canvas.drawCircle(width / 2f, height / 2f, r - density, fill)
            stroke.color = accent
            canvas.drawCircle(width / 2f, height / 2f, r - density * 2, stroke)
            text.textSize = r * 0.8f
            val label = when (mode) {
                ButtonMode.TAP -> "$number"
                ButtonMode.TURBO -> "$number\u26A1"
                ButtonMode.MACRO -> "$number\u25B6"
            }
            canvas.drawText(label, width / 2f, height / 2f + text.textSize / 3f, text)
        }
    }

    private inner class MarkerView(private val number: Int) : View(context) {
        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) / 2f - density * 2
            stroke.color = Color.parseColor("#FFB74D")
            canvas.drawCircle(cx, cy, r, stroke)
            canvas.drawLine(cx - r, cy, cx + r, cy, stroke)
            canvas.drawLine(cx, cy - r, cx, cy + r, stroke)
            text.textSize = 11f * density
            canvas.drawText("$number", cx, cy - r - 2 * density, text)
        }
    }

    private inner class DoneView(private val label: String) : View(context) {
        init { isClickable = true }
        override fun onDraw(canvas: Canvas) {
            fill.color = accent
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), height / 2f, height / 2f, fill)
            text.textSize = 16f * density
            text.color = Color.parseColor("#101828")
            canvas.drawText(label, width / 2f, height / 2f + text.textSize / 3f, text)
            text.color = Color.WHITE
        }
    }

    /** Full-screen capture layer; swallows touches, records them, shows a trail. */
    private inner class RecordView(
        private val hint: String,
        private val stopLabel: String,
        private val cancelLabel: String,
        private val onFinish: (List<MacroStep>?) -> Unit
    ) : View(context) {
        var recorder: MacroRecorder? = null
        var screenW = 1
        var screenH = 1
        private val trails = HashMap<Int, Path>()
        private val stopRect = RectF()
        private val cancelRect = RectF()

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(Color.argb(110, 0, 0, 0))
            stroke.color = accent
            stroke.strokeWidth = 4f * density
            trails.values.forEach { canvas.drawPath(it, stroke) }
            stroke.strokeWidth = 2f * density

            val w = width.toFloat()
            val barH = 44f * density
            val gap = 12f * density
            val btnW = 110f * density
            val top = 24f * density
            stopRect.set(w / 2f - btnW - gap / 2, top, w / 2f - gap / 2, top + barH)
            cancelRect.set(w / 2f + gap / 2, top, w / 2f + btnW + gap / 2, top + barH)
            fill.color = Color.parseColor("#E57373")
            canvas.drawRoundRect(stopRect, barH / 2, barH / 2, fill)
            fill.color = Color.argb(200, 60, 66, 90)
            canvas.drawRoundRect(cancelRect, barH / 2, barH / 2, fill)
            text.textSize = 16f * density
            canvas.drawText(stopLabel, stopRect.centerX(), stopRect.centerY() + text.textSize / 3f, text)
            canvas.drawText(cancelLabel, cancelRect.centerX(), cancelRect.centerY() + text.textSize / 3f, text)
            text.textSize = 14f * density
            canvas.drawText(hint, w / 2f, top + barH + 28f * density, text)
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val index = e.actionIndex
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val x = e.getX(index)
                    val y = e.getY(index)
                    if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                        if (stopRect.contains(x, y)) {
                            onFinish(recorder?.finish())
                            return true
                        }
                        if (cancelRect.contains(x, y)) {
                            onFinish(null)
                            return true
                        }
                    }
                    val id = e.getPointerId(index)
                    trails[id] = Path().apply { moveTo(x, y) }
                    recorder?.onTouch(StepAction.DOWN, id, x / screenW, y / screenH)
                }
                MotionEvent.ACTION_MOVE -> {
                    for (i in 0 until e.pointerCount) {
                        val id = e.getPointerId(i)
                        trails[id]?.lineTo(e.getX(i), e.getY(i))
                        recorder?.onTouch(StepAction.MOVE, id, e.getX(i) / screenW, e.getY(i) / screenH)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    val id = e.getPointerId(index)
                    recorder?.onTouch(StepAction.UP, id, e.getX(index) / screenW, e.getY(index) / screenH)
                    trails.remove(id)
                }
                MotionEvent.ACTION_CANCEL -> {
                    for (i in 0 until e.pointerCount) {
                        recorder?.onTouch(StepAction.UP, e.getPointerId(i), e.getX(i) / screenW, e.getY(i) / screenH)
                    }
                    trails.clear()
                }
            }
            invalidate()
            return true
        }
    }

    private companion object {
        const val PLAY_POINTER_BASE = 20
        const val TURBO_HOLD_MS = 40L
        const val TURBO_PERIOD_MS = 83L
        const val BUTTON_MIN_DP = 40
        const val BUTTON_RANGE_DP = 50
    }
}
