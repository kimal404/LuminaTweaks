package com.luminatweaks.gamedeck

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.compositionContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LuminaTheme
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object OverlayExpressiveShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

private fun overlayHudTxt(
    size: TextUnit,
    weight: FontWeight = FontWeight.Bold,
    tnum: Boolean = false
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

/**
 * Owns all floating mapping overlay windows (M3E Expressive Compose, zero emoji):
 * - Play-mode squircle HUD trigger chips (directly draggable when unlocked + instant tap/hold/macro)
 * - Target placement mode with live connector lines linking Tap/Turbo triggers to precision reticles
 * - Passive record-mode compact draggable M3E pill
 */
internal class MappingOverlayController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val lifecycleOwner: LifecycleOwner,
    private val viewModelStoreOwner: ViewModelStoreOwner,
    private val savedStateRegistryOwner: SavedStateRegistryOwner,
    private val recomposerProvider: () -> Recomposer?,
    private val injector: TouchInjector,
    private val player: MacroPlayer
) {
    private data class ManagedTriggerWindow(
        val buttonId: String,
        val macroId: String?,
        val view: View,
        val params: WindowManager.LayoutParams
    )

    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private val views = ArrayList<View>()
    private val playTriggers = ArrayList<ManagedTriggerWindow>()
    private val turboTicks = HashMap<String, Runnable>()
    private val toggledTurboIds = HashSet<String>()

    private val playingMacroIdState = mutableStateOf<String?>(null)
    private val activeTurboIdsState = mutableStateOf<Set<String>>(emptySet())
    private val recordActiveState = mutableStateOf(false)
    private val recordElapsedSecState = mutableIntStateOf(0)
    private val recordTapCountState = mutableIntStateOf(0)

    @Volatile
    private var recordPillView: View? = null
    private var recordTimerTick: Runnable? = null

    fun markRecordingActive() {
        handler.post {
            if (recordPillView == null || recordActiveState.value) return@post
            recordActiveState.value = true
            recordElapsedSecState.intValue = 0
            recordTimerTick?.let { handler.removeCallbacks(it) }
            val tick = object : Runnable {
                override fun run() {
                    recordElapsedSecState.intValue += 1
                    handler.postDelayed(this, 1_000L)
                }
            }
            recordTimerTick = tick
            handler.postDelayed(tick, 1_000L)
        }
    }

    fun setPlayingMacroState(macroId: String?, repeating: Boolean) {
        handler.post {
            playingMacroIdState.value = macroId
            updatePlayTriggersTouchable(macroId, repeating)
        }
    }

    private fun updatePlayTriggersTouchable(playingMacroId: String?, repeating: Boolean) {
        for (tw in playTriggers) {
            val shouldPassThrough = when {
                playingMacroId == null -> false
                !repeating -> true
                else -> tw.macroId != playingMacroId
            }
            val base = tw.params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            val nextFlags = if (shouldPassThrough) {
                base or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            } else {
                base
            }
            if (tw.params.flags != nextFlags) {
                tw.params.flags = nextFlags
                runCatching { windowManager.updateViewLayout(tw.view, tw.params) }
            }
        }
    }

    fun updateRecordTapCount(count: Int) {
        handler.post { recordTapCountState.intValue = count }
    }

    /** Returns true if normalized screen coordinate (fx, fy) falls inside the floating record pill. */
    fun isInsideRecordPill(fx: Float, fy: Float): Boolean {
        val v = recordPillView ?: return false
        val w = v.width
        val h = v.height
        if (w <= 0 || h <= 0) return false
        val (screenW, screenH) = screenSize()
        if (screenW <= 0 || screenH <= 0) return false
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        val margin = 12f * density
        val px = fx * screenW
        val py = fy * screenH
        return px >= (loc[0] - margin) &&
            px <= (loc[0] + w + margin) &&
            py >= (loc[1] - margin) &&
            py <= (loc[1] + h + margin)
    }

    fun hide() {
        player.stop()
        stopAllTurbos()
        injector.releaseAll()
        recordTimerTick?.let { handler.removeCallbacks(it) }
        recordTimerTick = null
        recordPillView = null
        recordActiveState.value = false
        playTriggers.clear()
        views.forEach { runCatching { windowManager.removeViewImmediate(it) } }
        views.clear()
        handler.removeCallbacksAndMessages(null)
    }

    private fun stopAllTurbos() {
        turboTicks.values.forEach { handler.removeCallbacks(it) }
        turboTicks.clear()
        toggledTurboIds.clear()
        activeTurboIdsState.value = emptySet()
    }

    // ---- Play mode ----

    fun showPlay(
        config: MappingConfig,
        onPositionChanged: (buttonId: String, fx: Float, fy: Float) -> Unit
    ) {
        hide()
        val recomposer = recomposerProvider() ?: return
        val (screenW, screenH) = screenSize()
        val slopPx = 8f * density

        config.buttons.forEachIndexed { index, button ->
            val pointerKey = PLAY_POINTER_KEY_BASE + index
            val pressedState = mutableStateOf(false)
            val (chipW, chipH) = chipDimensionsPx(button)
            val codeLabel = triggerCodeLabel(button.mode, index + 1)

            val composeView = createComposeView(recomposer) {
                val runningMacro = button.mode == ButtonMode.MACRO &&
                    button.macroId != null &&
                    playingMacroIdState.value == button.macroId
                val runningTurbo = button.mode == ButtonMode.TURBO &&
                    button.id in activeTurboIdsState.value
                MappingTriggerChipContent(
                    codeLabel = codeLabel,
                    mode = button.mode,
                    pressed = pressedState.value,
                    running = runningMacro || runningTurbo,
                    editMode = false
                )
            }

            val params = touchableWindowParams(chipW, chipH)
            positionCentered(params, button.x * screenW, button.y * screenH, chipW, chipH, screenW, screenH)

            val host = object : FrameLayout(context) {
                private var downRawX = 0f
                private var downRawY = 0f
                private var startX = 0
                private var startY = 0
                private var dragging = false
                private var holdCommitted = false
                private var pendingHoldRunnable: Runnable? = null

                override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downRawX = ev.rawX
                            downRawY = ev.rawY
                            startX = params.x
                            startY = params.y
                            dragging = false
                            holdCommitted = false
                            pressedState.value = true

                            if (config.lockPositions && button.mode != ButtonMode.MACRO) {
                                holdCommitted = true
                                startHoldAction(button, pointerKey)
                            } else if (!config.lockPositions && button.mode != ButtonMode.MACRO) {
                                val r = Runnable {
                                    if (!dragging && pressedState.value) {
                                        holdCommitted = true
                                        startHoldAction(button, pointerKey)
                                    }
                                }
                                pendingHoldRunnable = r
                                handler.postDelayed(r, HOLD_COMMIT_MS)
                            }
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (!config.lockPositions && !holdCommitted) {
                                val dx = ev.rawX - downRawX
                                val dy = ev.rawY - downRawY
                                if (!dragging && hypot(dx, dy) > slopPx) {
                                    dragging = true
                                    pressedState.value = false
                                    pendingHoldRunnable?.let { handler.removeCallbacks(it) }
                                    pendingHoldRunnable = null
                                }
                                if (dragging) {
                                    val (sw, sh) = screenSize()
                                    params.x = (startX + dx.roundToInt()).coerceIn(0, (sw - chipW).coerceAtLeast(0))
                                    params.y = (startY + dy.roundToInt()).coerceIn(0, (sh - chipH).coerceAtLeast(0))
                                    runCatching { windowManager.updateViewLayout(this, params) }
                                }
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            pressedState.value = false
                            pendingHoldRunnable?.let { handler.removeCallbacks(it) }
                            pendingHoldRunnable = null
                            val canceled = ev.actionMasked == MotionEvent.ACTION_CANCEL

                            if (dragging) {
                                dragging = false
                                val (sw, sh) = screenSize()
                                val cx = ((params.x + chipW / 2f) / sw.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val cy = ((params.y + chipH / 2f) / sh.coerceAtLeast(1)).coerceIn(0f, 1f)
                                onPositionChanged(button.id, cx, cy)
                            } else if (holdCommitted) {
                                holdCommitted = false
                                stopHoldAction(button, pointerKey)
                            } else if (!canceled) {
                                performQuickTapAction(button, config, pointerKey)
                            }
                            return true
                        }
                    }
                    return true
                }
            }.also { attachViewTreeOwners(it, composeView) }

            if (addWindow(host, params)) {
                playTriggers.add(ManagedTriggerWindow(button.id, button.macroId, host, params))
            }
        }
    }

    private fun startHoldAction(button: MapButton, pointerKey: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.down(pointerKey, button.targetX, button.targetY)
            ButtonMode.TURBO -> {
                toggledTurboIds.remove(button.id)
                startTurboLoop(button, pointerKey)
            }
            ButtonMode.MACRO -> Unit
        }
    }

    private fun stopHoldAction(button: MapButton, pointerKey: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.up(pointerKey)
            ButtonMode.TURBO -> stopTurboLoop(button.id, pointerKey)
            ButtonMode.MACRO -> Unit
        }
    }

    private fun performQuickTapAction(button: MapButton, config: MappingConfig, pointerKey: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.tap(pointerKey, button.targetX, button.targetY, TAP_PULSE_MS)
            ButtonMode.TURBO -> {
                if (button.id in toggledTurboIds) {
                    toggledTurboIds.remove(button.id)
                    stopTurboLoop(button.id, pointerKey)
                } else {
                    toggledTurboIds.add(button.id)
                    startTurboLoop(button, pointerKey)
                }
            }
            ButtonMode.MACRO -> {
                val targetId = button.macroId ?: return
                if (player.isPlaying && player.activeMacroId == targetId) {
                    player.stop()
                } else {
                    config.macros.firstOrNull { it.id == targetId }?.let { player.play(it) }
                }
            }
        }
    }

    private fun startTurboLoop(button: MapButton, pointerKey: Int) {
        turboTicks.remove(button.id)?.let { handler.removeCallbacks(it) }
        activeTurboIdsState.value = activeTurboIdsState.value + button.id
        val tick = object : Runnable {
            override fun run() {
                injector.down(pointerKey, button.targetX, button.targetY)
                handler.postDelayed({ injector.up(pointerKey) }, TURBO_HOLD_MS)
                handler.postDelayed(this, TURBO_PERIOD_MS)
            }
        }
        turboTicks[button.id] = tick
        handler.post(tick)
    }

    private fun stopTurboLoop(buttonId: String, pointerKey: Int) {
        turboTicks.remove(buttonId)?.let { handler.removeCallbacks(it) }
        activeTurboIdsState.value = activeTurboIdsState.value - buttonId
        injector.up(pointerKey)
    }

    // ---- Edit / Target Placement mode ----

    fun showEdit(
        config: MappingConfig,
        onChange: (MappingConfig) -> Unit,
        onDone: () -> Unit
    ) {
        hide()
        val recomposer = recomposerProvider() ?: return
        var current = config
        val (screenW, screenH) = screenSize()

        // 1. Non-touchable backdrop drawing live connector lines between Tap/Turbo chips and reticles
        val connectorView = ConnectorBackdropView(context).apply {
            buttons = current.buttons
        }
        addWindow(connectorView, untouchableFullscreenParams())

        // 2. Draggable triggers & target reticles
        config.buttons.forEachIndexed { index, button ->
            val (chipW, chipH) = chipDimensionsPx(button)
            val codeLabel = triggerCodeLabel(button.mode, index + 1)
            val pressedState = mutableStateOf(false)

            val chipCompose = createComposeView(recomposer) {
                MappingTriggerChipContent(
                    codeLabel = codeLabel,
                    mode = button.mode,
                    pressed = pressedState.value,
                    running = false,
                    editMode = true
                )
            }
            val chipParams = touchableWindowParams(chipW, chipH)
            positionCentered(chipParams, button.x * screenW, button.y * screenH, chipW, chipH, screenW, screenH)
            val chipHost = createEditDragHost(
                child = chipCompose,
                params = chipParams,
                winW = chipW,
                winH = chipH,
                onPressState = { pressedState.value = it },
                onMove = { fx, fy, commit ->
                    current = current.copy(buttons = current.buttons.map {
                        if (it.id == button.id) it.copy(x = fx, y = fy) else it
                    })
                    connectorView.buttons = current.buttons
                    connectorView.invalidate()
                    if (commit) onChange(current)
                }
            )
            addWindow(chipHost, chipParams)

            if (button.mode != ButtonMode.MACRO) {
                val rSize = reticlePx()
                val reticlePressed = mutableStateOf(false)
                val reticleCompose = createComposeView(recomposer) {
                    MappingTargetReticleContent(
                        codeLabel = codeLabel,
                        pressed = reticlePressed.value
                    )
                }
                val reticleParams = touchableWindowParams(rSize, rSize)
                positionCentered(
                    reticleParams,
                    button.targetX * screenW,
                    button.targetY * screenH,
                    rSize,
                    rSize,
                    screenW,
                    screenH
                )
                val reticleHost = createEditDragHost(
                    child = reticleCompose,
                    params = reticleParams,
                    winW = rSize,
                    winH = rSize,
                    onPressState = { reticlePressed.value = it },
                    onMove = { fx, fy, commit ->
                        current = current.copy(buttons = current.buttons.map {
                            if (it.id == button.id) it.copy(targetX = fx, targetY = fy) else it
                        })
                        connectorView.buttons = current.buttons
                        connectorView.invalidate()
                        if (commit) onChange(current)
                    }
                )
                addWindow(reticleHost, reticleParams)
            }
        }

        // 3. Top floating M3E toolbar pill (draggable + Done button)
        val toolbarCompose = createComposeView(recomposer) {
            MappingEditToolbarPill(onDone = onDone)
        }
        val toolbarParams = touchableWindowParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenW - dp(250)) / 2).coerceAtLeast(dp(12))
            y = dp(24)
        }
        val toolbarHost = createInteractiveBarHost(toolbarCompose, toolbarParams)
        addWindow(toolbarHost, toolbarParams)
    }

    private fun createEditDragHost(
        child: ComposeView,
        params: WindowManager.LayoutParams,
        winW: Int,
        winH: Int,
        onPressState: (Boolean) -> Unit,
        onMove: (fx: Float, fy: Float, commit: Boolean) -> Unit
    ): View = object : FrameLayout(context) {
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0
        private var startY = 0

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            val (sw, sh) = screenSize()
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startX = params.x
                    startY = params.y
                    onPressState(true)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = (startX + (ev.rawX - downRawX).roundToInt())
                        .coerceIn(0, (sw - winW).coerceAtLeast(0))
                    params.y = (startY + (ev.rawY - downRawY).roundToInt())
                        .coerceIn(0, (sh - winH).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(this, params) }
                    val cx = ((params.x + winW / 2f) / sw.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val cy = ((params.y + winH / 2f) / sh.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onMove(cx, cy, false)
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    onPressState(false)
                    val cx = ((params.x + winW / 2f) / sw.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val cy = ((params.y + winH / 2f) / sh.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onMove(cx, cy, true)
                    return true
                }
            }
            return true
        }
    }.also { attachViewTreeOwners(it, child) }

    // ---- Passive record mode (compact draggable M3E pill) ----

    fun showRecordPill(
        onStart: () -> Unit,
        onSave: () -> Unit,
        onCancel: () -> Unit
    ) {
        hide()
        val recomposer = recomposerProvider() ?: return
        recordActiveState.value = false
        recordElapsedSecState.intValue = 0
        recordTapCountState.intValue = 0
        val (screenW, _) = screenSize()

        val params = touchableWindowParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenW - dp(236)) / 2).coerceAtLeast(dp(12))
            y = dp(28)
        }

        val pillCompose = createComposeView(recomposer) {
            MappingRecordFloatingPill(
                isRecording = recordActiveState.value,
                elapsedSec = recordElapsedSecState.intValue,
                tapCount = recordTapCountState.intValue,
                onStart = onStart,
                onSave = onSave,
                onCancel = onCancel
            )
        }
        val pillHost = createInteractiveBarHost(pillCompose, params)
        recordPillView = pillHost
        addWindow(pillHost, params)
    }

    /**
     * Wraps a Compose toolbar/pill so inner buttons receive normal taps while dragging anywhere
     * on the bar (> 8dp) smoothly repositions the window using screen-absolute `rawX`/`rawY`.
     */
    private fun createInteractiveBarHost(
        child: ComposeView,
        params: WindowManager.LayoutParams
    ): View {
        val slopPx = 8f * density
        return object : FrameLayout(context) {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startX = 0
            private var startY = 0
            private var dragging = false

            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = ev.rawX
                        downRawY = ev.rawY
                        startX = params.x
                        startY = params.y
                        dragging = false
                        super.dispatchTouchEvent(ev)
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.rawX - downRawX
                        val dy = ev.rawY - downRawY
                        if (!dragging && hypot(dx, dy) > slopPx) {
                            dragging = true
                            val cancel = MotionEvent.obtain(ev).apply {
                                action = MotionEvent.ACTION_CANCEL
                            }
                            super.dispatchTouchEvent(cancel)
                            cancel.recycle()
                        }
                        if (dragging) {
                            val (sw, sh) = screenSize()
                            val maxX = (sw - width.coerceAtLeast(dp(80))).coerceAtLeast(0)
                            val maxY = (sh - height.coerceAtLeast(dp(32))).coerceAtLeast(0)
                            params.x = (startX + dx.roundToInt()).coerceIn(0, maxX)
                            params.y = (startY + dy.roundToInt()).coerceIn(0, maxY)
                            runCatching { windowManager.updateViewLayout(this, params) }
                            return true
                        }
                        return super.dispatchTouchEvent(ev)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (dragging) {
                            dragging = false
                            return true
                        }
                        return super.dispatchTouchEvent(ev)
                    }
                }
                return super.dispatchTouchEvent(ev)
            }
        }.also { attachViewTreeOwners(it, child) }
    }

    // ---- helpers ----

    private fun attachViewTreeOwners(container: FrameLayout, child: ComposeView) {
        container.setViewTreeLifecycleOwner(lifecycleOwner)
        container.setViewTreeViewModelStoreOwner(viewModelStoreOwner)
        container.setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)
        container.addView(
            child,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun createComposeView(
        recomposer: Recomposer,
        content: @Composable () -> Unit
    ): ComposeView = ComposeView(context).apply {
        compositionContext = recomposer
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeViewModelStoreOwner(viewModelStoreOwner)
        setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)
        setContent {
            LuminaTheme {
                content()
            }
        }
    }

    private fun addWindow(view: View, params: WindowManager.LayoutParams): Boolean =
        runCatching {
            windowManager.addView(view, params)
            views.add(view)
            true
        }.getOrDefault(false)

    private fun positionCentered(
        p: WindowManager.LayoutParams,
        cx: Float,
        cy: Float,
        w: Int,
        h: Int,
        screenW: Int,
        screenH: Int
    ) {
        p.gravity = Gravity.TOP or Gravity.START
        p.x = (cx - w / 2f).roundToInt().coerceIn(0, (screenW - w).coerceAtLeast(0))
        p.y = (cy - h / 2f).roundToInt().coerceIn(0, (screenH - h).coerceAtLeast(0))
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    /** Matches GameDeckService touchable overlays: NO FLAG_LAYOUT_NO_LIMITS so hit-testing is exact. */
    private fun touchableWindowParams(w: Int, h: Int): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        return WindowManager.LayoutParams(w, h, overlayWindowType(), flags, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun untouchableFullscreenParams(): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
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

    private fun dp(v: Int): Int = (v * density).roundToInt()

    private fun chipDimensionsPx(b: MapButton): Pair<Int, Int> {
        val hDp = (CHIP_MIN_H_DP + CHIP_RANGE_H_DP * b.size).roundToInt()
        val wDp = (hDp * 1.48f).roundToInt()
        return dp(wDp) to dp(hDp)
    }

    private fun reticlePx(): Int = dp(46)

    /** Non-touchable backdrop drawing live dashed lines between Tap/Turbo triggers and targets. */
    private inner class ConnectorBackdropView(ctx: Context) : View(ctx) {
        var buttons: List<MapButton> = emptyList()

        private val scrimPaint = Paint().apply {
            color = android.graphics.Color.argb(46, 8, 12, 20)
        }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
            color = android.graphics.Color.argb(190, 146, 178, 255)
            pathEffect = DashPathEffect(floatArrayOf(7f * density, 5f * density), 0f)
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.argb(220, 255, 198, 109)
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
            val w = width.toFloat()
            val h = height.toFloat()
            for (b in buttons) {
                if (b.mode == ButtonMode.MACRO) continue
                val sx = b.x * w
                val sy = b.y * h
                val tx = b.targetX * w
                val ty = b.targetY * h
                canvas.drawLine(sx, sy, tx, ty, linePaint)
                canvas.drawCircle(tx, ty, 3.5f * density, dotPaint)
            }
        }
    }

    private companion object {
        const val PLAY_POINTER_KEY_BASE = 100
        const val HOLD_COMMIT_MS = 135L
        const val TAP_PULSE_MS = 45L
        const val TURBO_HOLD_MS = 38L
        const val TURBO_PERIOD_MS = 82L
        const val CHIP_MIN_H_DP = 36
        const val CHIP_RANGE_H_DP = 20
    }
}

internal fun triggerCodeLabel(mode: ButtonMode, number: Int): String = when (mode) {
    ButtonMode.MACRO -> "M$number"
    ButtonMode.TURBO -> "B$number"
    ButtonMode.TAP -> "T$number"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingTriggerChipContent(
    codeLabel: String,
    mode: ButtonMode,
    pressed: Boolean,
    running: Boolean,
    editMode: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = motion.fastSpatialSpec(),
        label = "chipScale"
    )
    val corner by animateDpAsState(
        targetValue = if (running || pressed) 11.dp else 15.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "chipCorner"
    )
    val bg by animateColorAsState(
        targetValue = when {
            running -> scheme.tertiaryContainer.copy(alpha = 0.94f)
            pressed -> scheme.primaryContainer.copy(alpha = 0.94f)
            editMode -> scheme.secondaryContainer.copy(alpha = 0.90f)
            else -> scheme.surfaceContainerHigh.copy(alpha = 0.86f)
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            running -> scheme.onTertiaryContainer
            pressed -> scheme.onPrimaryContainer
            editMode -> scheme.onSecondaryContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "chipFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            running -> scheme.tertiary
            pressed -> scheme.primary
            editMode -> scheme.secondary
            else -> scheme.primaryContainer
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "chipBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            running -> scheme.onTertiary
            pressed -> scheme.onPrimary
            editMode -> scheme.onSecondary
            else -> scheme.onPrimaryContainer
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "chipBadgeFg"
    )
    val borderCol by animateColorAsState(
        targetValue = when {
            running -> scheme.tertiary
            pressed || editMode -> scheme.primary
            else -> scheme.outlineVariant.copy(alpha = 0.60f)
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "chipBorder"
    )

    val morphProgress = remember { Animatable(if (running) 1f else 0f) }
    val spinDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running, mode) {
        val target = when {
            running -> 1f
            mode == ButtonMode.TURBO -> 0.65f
            else -> 0f
        }
        morphProgress.animateTo(target, motion.defaultSpatialSpec())
    }
    LaunchedEffect(running) {
        if (running) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { frameNs ->
                    if (lastNs != 0L) {
                        val dt = ((frameNs - lastNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        spinDeg.floatValue = (spinDeg.floatValue + dt * 42f) % 360f
                    }
                    lastNs = frameNs
                }
            }
        }
    }

    val endPolygon = if (mode == ButtonMode.TURBO && !running) {
        OverlayExpressiveShapes.Clover4
    } else {
        OverlayExpressiveShapes.Cookie9
    }
    val morph = remember(endPolygon) { Morph(OverlayExpressiveShapes.Circle, endPolygon) }
    val morphPath = remember { Path() }
    val morphMatrix = remember { Matrix() }

    val icon = when {
        running -> Icons.Rounded.Stop
        mode == ButtonMode.MACRO -> Icons.Rounded.PlayArrow
        mode == ButtonMode.TURBO -> Icons.Rounded.Bolt
        else -> Icons.Rounded.AdsClick
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(1.5.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(corner),
            color = bg,
            contentColor = fg,
            border = BorderStroke(1.2.dp, borderCol)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .drawBehind {
                            if (size.width <= 0f || size.height <= 0f) return@drawBehind
                            morphPath.rewind()
                            val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), morphPath)
                            morphMatrix.reset()
                            morphMatrix.scale(size.width, size.height)
                            outline.transform(morphMatrix)
                            rotate(spinDeg.floatValue) {
                                drawPath(outline, badgeBg)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = codeLabel,
                    style = overlayHudTxt(11.sp, FontWeight.ExtraBold, tnum = true),
                    color = fg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingTargetReticleContent(
    codeLabel: String,
    pressed: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.08f else 1f,
        animationSpec = motion.fastSpatialSpec(),
        label = "reticleScale"
    )
    val accent = scheme.tertiary
    val container = scheme.tertiaryContainer.copy(alpha = 0.72f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension * 0.36f
                drawCircle(color = container, radius = r)
                drawCircle(color = accent, radius = r, style = Stroke(width = 2.dp.toPx()))
                val arm = size.minDimension * 0.48f
                val gap = size.minDimension * 0.14f
                val sw = 1.8.dp.toPx()
                drawLine(accent, Offset(cx - arm, cy), Offset(cx - gap, cy), sw)
                drawLine(accent, Offset(cx + gap, cy), Offset(cx + arm, cy), sw)
                drawLine(accent, Offset(cx, cy - arm), Offset(cx, cy - gap), sw)
                drawLine(accent, Offset(cx, cy + gap), Offset(cx, cy + arm), sw)
                drawCircle(color = accent, radius = 2.4.dp.toPx(), center = Offset(cx, cy))
            },
        contentAlignment = Alignment.TopEnd
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = scheme.tertiary,
            contentColor = scheme.onTertiary
        ) {
            Text(
                text = codeLabel,
                style = overlayHudTxt(8.5.sp, FontWeight.ExtraBold, tnum = true),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingEditToolbarPill(onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val doneSrc = remember { MutableInteractionSource() }

    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh.copy(alpha = 0.95f),
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = deckLabel("Geser tombol & titik target", "Drag triggers & targets"),
                style = overlayHudTxt(11.5.sp, FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1
            )
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .then(pressScale(doneSrc, 0.93f))
                    .clip(CircleShape)
                    .background(scheme.primary)
                    .clickable(interactionSource = doneSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDone()
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = deckLabel("Selesai", "Done"),
                    style = overlayHudTxt(11.sp, FontWeight.Bold),
                    color = scheme.onPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingRecordFloatingPill(
    isRecording: Boolean,
    elapsedSec: Int,
    tapCount: Int,
    onStart: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val startSrc = remember { MutableInteractionSource() }
    val saveSrc = remember { MutableInteractionSource() }
    val cancelSrc = remember { MutableInteractionSource() }

    val pulseAlpha = if (isRecording) {
        val a by rememberInfiniteTransition(label = "macroRecPulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "macroRecPulseAlpha"
        )
        a
    } else {
        1f
    }

    Surface(
        modifier = Modifier.height(34.dp),
        shape = CircleShape,
        color = scheme.surfaceContainerHigh.copy(alpha = 0.96f),
        contentColor = scheme.onSurface,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 11.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(CircleShape)
                    .background(if (isRecording) scheme.error else scheme.primary)
            )
            if (!isRecording) {
                Text(
                    text = deckLabel("Siap", "Ready"),
                    style = overlayHudTxt(11.sp, FontWeight.ExtraBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Row(
                    modifier = Modifier
                        .height(25.dp)
                        .then(pressScale(startSrc, 0.92f))
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .clickable(interactionSource = startSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onStart()
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = deckLabel("Mulai", "Start"),
                        style = overlayHudTxt(10.5.sp, FontWeight.Bold),
                        color = scheme.onPrimary,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = formatRecordDuration(elapsedSec),
                    style = overlayHudTxt(11.sp, FontWeight.ExtraBold, tnum = true),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Surface(
                    shape = CircleShape,
                    color = if (tapCount > 0) scheme.primaryContainer else scheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "$tapCount ${deckLabel("aksi", "acts")}",
                        style = overlayHudTxt(10.sp, FontWeight.Bold, tnum = true),
                        color = if (tapCount > 0) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .height(25.dp)
                        .then(pressScale(saveSrc, 0.92f))
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .clickable(interactionSource = saveSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSave()
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = deckLabel("Simpan", "Save"),
                        style = overlayHudTxt(10.5.sp, FontWeight.Bold),
                        color = scheme.onPrimary,
                        maxLines = 1
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(25.dp)
                    .then(pressScale(cancelSrc, 0.88f))
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest)
                    .clickable(interactionSource = cancelSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCancel()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = deckLabel("Batal", "Cancel"),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
