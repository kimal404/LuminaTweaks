package com.luminatweaks.gamedeck

import androidx.compose.ui.res.stringResource
import com.luminatweaks.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.compositionContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object OverlayExpressiveShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

private enum class EditDrawerMode { NONE, LIST, DETAIL }

private enum class EditAnchor { CHIP, TARGET }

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

    private data class EditChipWindow(
        val buttonId: String,
        val buttonState: MutableState<MapButton>,
        val codeState: MutableState<String>,
        val view: View,
        val params: WindowManager.LayoutParams
    )

    private data class EditReticleWindow(
        val buttonId: String,
        val codeState: MutableState<String>,
        val modeState: MutableState<ButtonMode>,
        val view: View,
        val params: WindowManager.LayoutParams
    )

    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private val views = ArrayList<View>()
    private val playTriggers = ArrayList<ManagedTriggerWindow>()
    private val repeatRunners = HashMap<String, RepeatTapRunner>()
    private val toggledTurboIds = HashSet<String>()

    private val playingMacroIdState = mutableStateOf<String?>(null)
    private val activeTurboIdsState = mutableStateOf<Set<String>>(emptySet())
    private val recordActiveState = mutableStateOf(false)
    private val recordElapsedSecState = mutableIntStateOf(0)
    private val recordTapCountState = mutableIntStateOf(0)

    @Volatile
    private var recordPillView: View? = null
    private var recordTimerTick: Runnable? = null

    private val editConfigState = mutableStateOf(MappingConfig(false, emptyList(), emptyList()))
    private var editBaselineConfig = MappingConfig(false, emptyList(), emptyList())
    private val editDirtyState = mutableStateOf(false)
    private val editSelectedIdState = mutableStateOf<String?>(null)
    private val editSelectedMacroIdState = mutableStateOf<String?>(null)
    private val editDrawerModeState = mutableStateOf(EditDrawerMode.NONE)
    private val editChipWindows = ArrayList<EditChipWindow>()
    private val editReticleWindows = ArrayList<EditReticleWindow>()
    private var editConnectorView: ConnectorBackdropView? = null
    private var editResizeHost: View? = null
    private var editResizeParams: WindowManager.LayoutParams? = null
    private var editResizeButtonId: String? = null
    private var editDrawerHost: View? = null
    private var editDrawerParams: WindowManager.LayoutParams? = null
    private var editToolbarHost: View? = null
    private var editToolbarParams: WindowManager.LayoutParams? = null
    private var editOnChange: ((MappingConfig) -> Unit)? = null
    private var editOnDone: (() -> Unit)? = null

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

    private fun updatePlayTriggersTouchable(playingMacroId: String?, @Suppress("UNUSED_PARAMETER") repeating: Boolean) {
        for (tw in playTriggers) {
            val shouldPassThrough = playingMacroId != null && tw.macroId != playingMacroId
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
        editChipWindows.clear()
        editReticleWindows.clear()
        editConnectorView = null
        editResizeHost = null
        editResizeParams = null
        editResizeButtonId = null
        editDrawerHost = null
        editDrawerParams = null
        editToolbarHost = null
        editToolbarParams = null
        editOnChange = null
        editOnDone = null
        editSelectedIdState.value = null
        editSelectedMacroIdState.value = null
        editDrawerModeState.value = EditDrawerMode.NONE
        editDirtyState.value = false
        playTriggers.clear()
        views.forEach { runCatching { windowManager.removeViewImmediate(it) } }
        views.clear()
        handler.removeCallbacksAndMessages(null)
    }

    private fun stopAllTurbos() {
        repeatRunners.values.forEach { it.stop() }
        repeatRunners.clear()
        toggledTurboIds.clear()
        activeTurboIdsState.value = emptySet()
    }

    fun showPlay(
        config: MappingConfig,
        onPositionChanged: (buttonId: String, fx: Float, fy: Float) -> Unit
    ) {
        hide()
        val recomposer = recomposerProvider() ?: return
        val (screenW, screenH) = screenSize()

        config.buttons.forEachIndexed { index, button ->
            if (!button.enabled) return@forEachIndexed
            val pointerKey = PLAY_POINTER_KEY_BASE + index
            val pressedState = mutableStateOf(false)
            val codeLabel = resolvedTriggerLabel(button, index + 1)
            val (chipW, chipH) = chipDimensionsPx(button)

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
                    editMode = false,
                    opacity = button.opacity
                )
            }

            val params = touchableWindowParams(chipW, chipH)
            positionCentered(params, button.x * screenW, button.y * screenH, chipW, chipH, screenW, screenH)

            val host = object : FrameLayout(context) {
                private var holdCommitted = false

                override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            holdCommitted = false
                            pressedState.value = true
                            if (button.mode != ButtonMode.MACRO) {
                                holdCommitted = true
                                startHoldAction(button, pointerKey)
                            }
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> return true
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            pressedState.value = false
                            val canceled = ev.actionMasked == MotionEvent.ACTION_CANCEL
                            if (holdCommitted) {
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
                if (button.repeatTriggerMode == RepeatTriggerMode.TOGGLE) {
                    toggleTurboLoop(button, pointerKey)
                } else {
                    toggledTurboIds.remove(button.id)
                    startTurboLoop(button, pointerKey)
                }
            }
            ButtonMode.MACRO -> Unit
        }
    }

    private fun stopHoldAction(button: MapButton, pointerKey: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.up(pointerKey)
            ButtonMode.TURBO -> {
                if (button.repeatTriggerMode == RepeatTriggerMode.HOLD) {
                    stopTurboLoop(button.id)
                }
            }
            ButtonMode.MACRO -> Unit
        }
    }

    private fun performQuickTapAction(button: MapButton, config: MappingConfig, pointerKey: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.tap(pointerKey, button.targetX, button.targetY, TAP_PULSE_MS)
            ButtonMode.TURBO -> {
                if (button.repeatTriggerMode == RepeatTriggerMode.TOGGLE) {
                    toggleTurboLoop(button, pointerKey)
                } else {
                    val interval = button.repeatIntervalMs.coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
                    val hold = clampRepeatHoldMs(button.repeatHoldMs, interval)
                    val fire = Runnable {
                        val (tx, ty) = resolveRepeatTarget(button)
                        injector.tap(pointerKey, tx, ty, hold)
                    }
                    if (button.repeatStartDelayMs <= 0L) fire.run()
                    else handler.postDelayed(fire, button.repeatStartDelayMs)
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

    private fun resolveRepeatTarget(button: MapButton): Pair<Float, Float> {
        val pct = button.repeatRadiusPct.coerceIn(0, 100)
        if (pct <= 0) return button.targetX to button.targetY
        val (sw, sh) = screenSize()
        val radiusPx = (pct / 100f) * REPEAT_MAX_RADIUS_DP * density
        val angle = Random.nextDouble() * (2.0 * PI)
        val dist = sqrt(Random.nextDouble()) * radiusPx
        val tx = (button.targetX + (cos(angle) * dist).toFloat() / sw.coerceAtLeast(1)).coerceIn(0f, 1f)
        val ty = (button.targetY + (sin(angle) * dist).toFloat() / sh.coerceAtLeast(1)).coerceIn(0f, 1f)
        return tx to ty
    }

    private fun toggleTurboLoop(button: MapButton, pointerKey: Int) {
        if (button.id in toggledTurboIds) {
            toggledTurboIds.remove(button.id)
            stopTurboLoop(button.id)
        } else {
            toggledTurboIds.add(button.id)
            startTurboLoop(button, pointerKey)
        }
    }

    private fun startTurboLoop(button: MapButton, pointerKey: Int) {
        repeatRunners.remove(button.id)?.stop()
        val startDelay = button.repeatStartDelayMs.coerceIn(0L, MAX_REPEAT_START_DELAY_MS)
        val interval = button.repeatIntervalMs.coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
        val hold = clampRepeatHoldMs(button.repeatHoldMs, interval)
        val runner = RepeatTapRunner(
            handler = handler,
            injector = injector,
            pointerKey = pointerKey,
            targetProvider = { resolveRepeatTarget(button) },
            startDelayMs = startDelay,
            periodMs = interval,
            holdMs = hold
        )
        repeatRunners[button.id] = runner
        activeTurboIdsState.value = activeTurboIdsState.value + button.id
        runner.start()
    }

    private fun stopTurboLoop(buttonId: String) {
        repeatRunners.remove(buttonId)?.stop()
        activeTurboIdsState.value = activeTurboIdsState.value - buttonId
    }

    /**
     * Drift-free per-trigger repeat tap scheduler anchored on [SystemClock.uptimeMillis].
     * Cancels both pending down and up callbacks on stop, skips missed ticks after stalls,
     * and guarantees an immediate UP if a virtual tap is currently pressed.
     */
    private class RepeatTapRunner(
        private val handler: Handler,
        private val injector: TouchInjector,
        private val pointerKey: Int,
        private val targetProvider: () -> Pair<Float, Float>,
        private val startDelayMs: Long,
        private val periodMs: Long,
        private val holdMs: Long
    ) {
        private var running = false
        private var isDown = false
        private var anchorMs = 0L
        private var tickIndex = 0L
        private var pendingDown: Runnable? = null
        private var pendingUp: Runnable? = null

        fun start() {
            if (running) return
            running = true
            anchorMs = SystemClock.uptimeMillis() + startDelayMs
            tickIndex = 0L
            scheduleDownAt(anchorMs)
        }

        fun stop() {
            running = false
            pendingDown?.let { handler.removeCallbacks(it) }
            pendingDown = null
            pendingUp?.let { handler.removeCallbacks(it) }
            pendingUp = null
            if (isDown) {
                isDown = false
                injector.up(pointerKey)
            }
        }

        private fun scheduleDownAt(targetAtMs: Long) {
            if (!running) return
            val task = Runnable {
                pendingDown = null
                if (!running) return@Runnable
                val now = SystemClock.uptimeMillis()
                val nextTick = nextScheduledRepeatTick(
                    startMs = anchorMs,
                    nowMs = now,
                    periodMs = periodMs,
                    holdMs = holdMs,
                    currentTick = tickIndex
                )
                if (nextTick != tickIndex) {
                    tickIndex = nextTick
                    scheduleDownAt(anchorMs + tickIndex * periodMs)
                    return@Runnable
                }
                val scheduledAt = anchorMs + tickIndex * periodMs
                val (tx, ty) = targetProvider()
                isDown = true
                injector.down(pointerKey, tx, ty)
                val upAt = scheduledAt + holdMs
                val upTask = Runnable {
                    pendingUp = null
                    if (isDown) {
                        isDown = false
                        injector.up(pointerKey)
                    }
                    if (running) {
                        tickIndex += 1L
                        scheduleDownAt(anchorMs + tickIndex * periodMs)
                    }
                }
                pendingUp = upTask
                handler.postAtTime(upTask, upAt.coerceAtLeast(SystemClock.uptimeMillis()))
            }
            pendingDown = task
            handler.postAtTime(task, targetAtMs.coerceAtLeast(SystemClock.uptimeMillis()))
        }
    }

    fun showEdit(
        config: MappingConfig,
        initialSelectedId: String? = null,
        initialMacroId: String? = null,
        onChange: (MappingConfig) -> Unit,
        onDone: () -> Unit
    ) {
        hide()
        val recomposer = recomposerProvider() ?: return
        editBaselineConfig = config
        editConfigState.value = config
        editDirtyState.value = false
        editOnChange = onChange
        editOnDone = onDone

        val validBtnId = initialSelectedId?.takeIf { id -> config.buttons.any { it.id == id } }
        val validMacroId = if (validBtnId == null) {
            initialMacroId?.takeIf { id -> config.macros.any { it.id == id } }
        } else {
            null
        }
        editSelectedIdState.value = validBtnId
        editSelectedMacroIdState.value = validMacroId
        editDrawerModeState.value = if (validBtnId != null || validMacroId != null) {
            EditDrawerMode.DETAIL
        } else {
            EditDrawerMode.NONE
        }

        val (screenW, _) = screenSize()

        val connectorView = ConnectorBackdropView(context).apply {
            buttons = config.buttons
            selectedId = validBtnId
        }
        editConnectorView = connectorView
        addWindow(connectorView, untouchableFullscreenParams())

        rebuildEditTargets(recomposer)

        val toolbarCompose = createComposeView(recomposer) {
            val cfg = editConfigState.value
            val dirty = editDirtyState.value
            val listOpen = editDrawerModeState.value == EditDrawerMode.LIST
            LaunchedEffect(dirty, cfg.buttons.size, listOpen) {
                val h = editToolbarHost
                val p = editToolbarParams
                if (h != null && p != null) {
                    h.requestLayout()
                    h.post {
                        if (h.isAttachedToWindow) {
                            val (sw, _) = screenSize()
                            val measured = h.measuredWidth.takeIf { it > 0 } ?: h.width
                            if (measured > 0) {
                                p.x = p.x.coerceIn(dp(8), (sw - measured - dp(8)).coerceAtLeast(dp(8)))
                            }
                            runCatching { windowManager.updateViewLayout(h, p) }
                        }
                    }
                }
            }
            MappingEditToolbarPill(
                buttonCount = cfg.buttons.size,
                isDirty = dirty,
                listOpen = listOpen,
                onToggleList = {
                    val curMode = editDrawerModeState.value
                    editSelectedMacroIdState.value = null
                    editDrawerModeState.value = if (curMode == EditDrawerMode.LIST) {
                        EditDrawerMode.NONE
                    } else {
                        EditDrawerMode.LIST
                    }
                    syncEditDrawerWindow(recomposer)
                    syncEditDrawerFocusability()
                },
                onDiscard = {
                    editConfigState.value = editBaselineConfig
                    editDirtyState.value = false
                    val selId = editSelectedIdState.value
                    if (selId != null && editBaselineConfig.buttons.none { it.id == selId }) {
                        editSelectedIdState.value = null
                        if (editDrawerModeState.value == EditDrawerMode.DETAIL) {
                            editDrawerModeState.value = EditDrawerMode.LIST
                        }
                    }
                    val selMacroId = editSelectedMacroIdState.value
                    if (selMacroId != null && editBaselineConfig.macros.none { it.id == selMacroId }) {
                        editSelectedMacroIdState.value = null
                        if (editDrawerModeState.value == EditDrawerMode.DETAIL) {
                            editDrawerModeState.value = EditDrawerMode.LIST
                        }
                    }
                    rebuildEditTargets(recomposer)
                    syncEditDrawerWindow(recomposer)
                    syncEditDrawerFocusability()
                },
                onSave = {
                    val raw = editConfigState.value
                    val committed = raw.copy(
                        enabled = raw.buttons.any { it.enabled },
                        lockPositions = true
                    )
                    editConfigState.value = committed
                    editBaselineConfig = committed
                    editDirtyState.value = false
                    editOnChange?.invoke(committed)
                    editConnectorView?.invalidate()
                },
                onDone = {
                    editOnDone?.invoke()
                }
            )
        }
        val toolbarParams = touchableWindowParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = ((screenW - dp(310)) / 2).coerceAtLeast(dp(12))
            y = dp(12)
        }
        val toolbarHost = createInteractiveBarHost(toolbarCompose, toolbarParams)
        editToolbarHost = toolbarHost
        editToolbarParams = toolbarParams
        addWindow(toolbarHost, toolbarParams)

        if (editDrawerModeState.value != EditDrawerMode.NONE) {
            syncEditDrawerWindow(recomposer)
            syncEditDrawerFocusability()
        }
    }

    private fun updateEditConfig(next: MappingConfig, rebuildTargets: Boolean = false) {
        editConfigState.value = next
        editDirtyState.value = next != editBaselineConfig
        editConnectorView?.buttons = next.buttons
        editConnectorView?.selectedId = editSelectedIdState.value
        editConnectorView?.invalidate()
        val recomposer = recomposerProvider() ?: return
        if (rebuildTargets) {
            rebuildEditTargets(recomposer)
        } else {
            syncEditChipAppearances(next)
            syncEditResizeHandle(recomposer)
        }
        syncEditDrawerFocusability()
    }

    private fun selectEditButton(buttonId: String, anchor: EditAnchor = EditAnchor.TARGET) {
        val recomposer = recomposerProvider() ?: return
        editSelectedIdState.value = buttonId
        editSelectedMacroIdState.value = null
        editDrawerModeState.value = EditDrawerMode.DETAIL
        editConnectorView?.selectedId = buttonId
        editConnectorView?.activeAnchor = anchor
        editConnectorView?.invalidate()
        syncEditResizeHandle(recomposer)
        syncEditDrawerWindow(recomposer)
        syncEditDrawerFocusability()
    }

    private fun syncEditChipAppearances(cfg: MappingConfig) {
        val (screenW, screenH) = screenSize()
        cfg.buttons.forEachIndexed { idx, button ->
            val code = resolvedTriggerLabel(button, idx + 1)
            editChipWindows.firstOrNull { it.buttonId == button.id }?.let { cw ->
                cw.buttonState.value = button
                cw.codeState.value = code
                val (chipW, chipH) = chipDimensionsPx(button)
                val tx = (button.x * screenW - chipW / 2f).roundToInt()
                    .coerceIn(0, (screenW - chipW).coerceAtLeast(0))
                val ty = (button.y * screenH - chipH / 2f).roundToInt()
                    .coerceIn(0, (screenH - chipH).coerceAtLeast(0))
                if (cw.params.width != chipW || cw.params.height != chipH ||
                    cw.params.x != tx || cw.params.y != ty
                ) {
                    cw.params.width = chipW
                    cw.params.height = chipH
                    cw.params.x = tx
                    cw.params.y = ty
                    runCatching { windowManager.updateViewLayout(cw.view, cw.params) }
                }
            }
            editReticleWindows.firstOrNull { it.buttonId == button.id }?.let { rw ->
                rw.codeState.value = code
                rw.modeState.value = button.mode
            }
        }
    }

    private fun rebuildEditTargets(recomposer: Recomposer) {
        editChipWindows.forEach { removeTrackedWindow(it.view) }
        editChipWindows.clear()
        editReticleWindows.forEach { removeTrackedWindow(it.view) }
        editReticleWindows.clear()
        removeResizeHandle()

        val cfg = editConfigState.value
        val (screenW, screenH) = screenSize()

        editConnectorView?.buttons = cfg.buttons
        editConnectorView?.selectedId = editSelectedIdState.value
        editConnectorView?.invalidate()

        cfg.buttons.forEachIndexed { index, button ->
            val (chipW, chipH) = chipDimensionsPx(button)
            val codeLabel = resolvedTriggerLabel(button, index + 1)
            val pressedState = mutableStateOf(false)
            val buttonState = mutableStateOf(button)
            val codeState = mutableStateOf(codeLabel)

            val chipCompose = createComposeView(recomposer) {
                val cur = buttonState.value
                MappingTriggerChipContent(
                    codeLabel = codeState.value,
                    mode = cur.mode,
                    pressed = pressedState.value,
                    running = false,
                    editMode = true,
                    opacity = cur.opacity,
                    selected = editSelectedIdState.value == cur.id
                )
            }
            val chipParams = touchableWindowParams(chipW, chipH)
            positionCentered(chipParams, button.x * screenW, button.y * screenH, chipW, chipH, screenW, screenH)
            val chipHost = createEditDragHost(
                child = chipCompose,
                params = chipParams,
                winWProvider = { chipParams.width },
                winHProvider = { chipParams.height },
                onPressState = { down ->
                    pressedState.value = down
                    if (down && editSelectedIdState.value == button.id) {
                        editConnectorView?.activeAnchor = EditAnchor.CHIP
                        editConnectorView?.invalidate()
                    }
                },
                onTap = { selectEditButton(button.id, EditAnchor.CHIP) },
                onMove = { fx, fy, commit ->
                    val next = editConfigState.value.copy(
                        buttons = editConfigState.value.buttons.map {
                            if (it.id == button.id) it.copy(x = fx, y = fy) else it
                        }
                    )
                    editConfigState.value = next
                    editDirtyState.value = next != editBaselineConfig
                    editChipWindows.firstOrNull { it.buttonId == button.id }?.buttonState?.value =
                        next.buttons.first { it.id == button.id }
                    editConnectorView?.activeAnchor = EditAnchor.CHIP
                    editConnectorView?.buttons = next.buttons
                    editConnectorView?.invalidate()
                    if (editResizeButtonId == button.id) {
                        repositionResizeHandle(next.buttons.firstOrNull { it.id == button.id })
                    }
                    if (commit && editSelectedIdState.value == button.id) {
                        syncEditDrawerSide()
                    }
                }
            )
            if (addWindow(chipHost, chipParams)) {
                editChipWindows.add(EditChipWindow(button.id, buttonState, codeState, chipHost, chipParams))
            }

            if (button.mode != ButtonMode.MACRO) {
                val rSize = reticlePx()
                val reticlePressed = mutableStateOf(false)
                val rCodeState = mutableStateOf(codeLabel)
                val rModeState = mutableStateOf(button.mode)
                val reticleCompose = createComposeView(recomposer) {
                    MappingTargetReticleContent(
                        codeLabel = rCodeState.value,
                        pressed = reticlePressed.value,
                        selected = editSelectedIdState.value == button.id,
                        repeatMode = rModeState.value == ButtonMode.TURBO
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
                    winWProvider = { rSize },
                    winHProvider = { rSize },
                    onPressState = { down ->
                        reticlePressed.value = down
                        if (down && editSelectedIdState.value == button.id) {
                            editConnectorView?.activeAnchor = EditAnchor.TARGET
                            editConnectorView?.invalidate()
                        }
                    },
                    onTap = { selectEditButton(button.id, EditAnchor.TARGET) },
                    onMove = { fx, fy, commit ->
                        val next = editConfigState.value.copy(
                            buttons = editConfigState.value.buttons.map {
                                if (it.id == button.id) it.copy(targetX = fx, targetY = fy) else it
                            }
                        )
                        editConfigState.value = next
                        editDirtyState.value = next != editBaselineConfig
                        editConnectorView?.activeAnchor = EditAnchor.TARGET
                        editConnectorView?.buttons = next.buttons
                        editConnectorView?.invalidate()
                        if (editResizeButtonId == button.id) {
                            repositionResizeHandle(next.buttons.firstOrNull { it.id == button.id })
                        }
                        if (commit && editSelectedIdState.value == button.id) {
                            syncEditDrawerSide()
                        }
                    }
                )
                if (addWindow(reticleHost, reticleParams)) {
                    editReticleWindows.add(EditReticleWindow(button.id, rCodeState, rModeState, reticleHost, reticleParams))
                }
            }
        }

        syncEditResizeHandle(recomposer)
        bringOverlayChromeToFront()
    }

    private fun syncEditResizeHandle(recomposer: Recomposer) {
        val selId = editSelectedIdState.value
        val btn = selId?.let { id -> editConfigState.value.buttons.firstOrNull { it.id == id } }
        if (btn == null) {
            removeResizeHandle()
            return
        }
        if (editResizeHost != null && editResizeButtonId == btn.id) {
            repositionResizeHandle(btn)
            return
        }
        removeResizeHandle()
        val handlePx = dp(RESIZE_HANDLE_DP)
        val composeView = createComposeView(recomposer) {
            MappingRadiusResizeHandle()
        }
        val params = touchableWindowParams(handlePx, handlePx)
        val (hx, hy) = computeResizeHandleCenter(btn)
        val (sw, sh) = screenSize()
        positionCentered(params, hx, hy, handlePx, handlePx, sw, sh)
        val host = createEditResizeHandleHost(composeView, params, handlePx, btn.id)
        if (addWindow(host, params)) {
            editResizeHost = host
            editResizeParams = params
            editResizeButtonId = btn.id
            bringOverlayChromeToFront()
        }
    }

    private fun removeResizeHandle() {
        editResizeHost?.let { removeTrackedWindow(it) }
        editResizeHost = null
        editResizeParams = null
        editResizeButtonId = null
    }

    private fun computeResizeHandleCenter(btn: MapButton): Pair<Float, Float> {
        val (sw, sh) = screenSize()
        val rimPx = (triggerChipHeightDp(btn.size) / 2f) * density + 4f * density
        val hx = btn.x * sw + DIAG_COS * rimPx
        val hy = btn.y * sh + DIAG_COS * rimPx
        return hx to hy
    }

    private fun repositionResizeHandle(btn: MapButton?) {
        val host = editResizeHost ?: return
        val params = editResizeParams ?: return
        if (btn == null) return
        val (sw, sh) = screenSize()
        val handlePx = params.width
        val (hx, hy) = computeResizeHandleCenter(btn)
        val nx = (hx - handlePx / 2f).roundToInt().coerceIn(0, (sw - handlePx).coerceAtLeast(0))
        val ny = (hy - handlePx / 2f).roundToInt().coerceIn(0, (sh - handlePx).coerceAtLeast(0))
        if (params.x != nx || params.y != ny) {
            params.x = nx
            params.y = ny
            runCatching { windowManager.updateViewLayout(host, params) }
        }
    }

    private fun createEditResizeHandleHost(
        child: ComposeView,
        params: WindowManager.LayoutParams,
        handlePx: Int,
        buttonId: String
    ): View = object : FrameLayout(context) {
        private var downRawX = 0f
        private var downRawY = 0f
        private var startCenterX = 0f
        private var startCenterY = 0f

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            val btn = editConfigState.value.buttons.firstOrNull { it.id == buttonId } ?: return true
            val (sw, sh) = screenSize()
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startCenterX = params.x + handlePx / 2f
                    startCenterY = params.y + handlePx / 2f
                    return true
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val fx = startCenterX + (ev.rawX - downRawX)
                    val fy = startCenterY + (ev.rawY - downRawY)
                    val cx = btn.x * sw
                    val cy = btn.y * sh
                    val dist = hypot(fx - cx, fy - cy)
                    val targetSizeDp = ((dist - 4f * density).coerceAtLeast(0f) * 2f) / density
                    val nextSize = ((targetSizeDp - 36f) / 60f).coerceIn(0.2f, 1f)
                    if (kotlin.math.abs(btn.size - nextSize) > 0.005f) {
                        val updated = editConfigState.value.copy(
                            buttons = editConfigState.value.buttons.map {
                                if (it.id == buttonId) it.copy(size = nextSize) else it
                            }
                        )
                        editConfigState.value = updated
                        editDirtyState.value = updated != editBaselineConfig
                        syncEditChipAppearances(updated)
                        editConnectorView?.buttons = updated.buttons
                        editConnectorView?.invalidate()
                        repositionResizeHandle(updated.buttons.firstOrNull { it.id == buttonId })
                    }
                    return true
                }
            }
            return true
        }
    }.also { attachViewTreeOwners(it, child) }

    private fun syncEditDrawerWindow(recomposer: Recomposer) {
        val mode = editDrawerModeState.value
        if (mode == EditDrawerMode.NONE) {
            editDrawerHost?.let { removeTrackedWindow(it) }
            editDrawerHost = null
            editDrawerParams = null
            return
        }
        val (sw, sh) = screenSize()
        val drawerW = dp(280).coerceAtMost((sw * 0.44f).roundToInt())
        val drawerH = (sh - dp(74)).coerceIn(dp(200), dp(340))
        val targetX = computeEditDrawerX(sw, drawerW)
        val targetY = dp(60)

        val existing = editDrawerHost
        val existingParams = editDrawerParams
        if (existing != null && existingParams != null) {
            if (existingParams.x != targetX || existingParams.y != targetY ||
                existingParams.width != drawerW || existingParams.height != drawerH
            ) {
                existingParams.x = targetX
                existingParams.y = targetY
                existingParams.width = drawerW
                existingParams.height = drawerH
                runCatching { windowManager.updateViewLayout(existing, existingParams) }
            }
            return
        }

        val drawerCompose = createComposeView(recomposer) {
            val cfg = editConfigState.value
            val curMode = editDrawerModeState.value
            val selId = editSelectedIdState.value
            val selIndex = selId?.let { id -> cfg.buttons.indexOfFirst { it.id == id } } ?: -1
            val selButton = selIndex.takeIf { it >= 0 }?.let { cfg.buttons[it] }
            val selMacro = if (selButton == null) {
                editSelectedMacroIdState.value?.let { id -> cfg.macros.firstOrNull { it.id == id } }
            } else {
                null
            }

            when {
                curMode == EditDrawerMode.DETAIL && selButton != null -> {
                    MappingEditDetailDrawer(
                        button = selButton,
                        buttonIndex = selIndex,
                        macros = cfg.macros,
                        canDuplicate = cfg.buttons.size < MAX_BUTTONS,
                        onBackToList = {
                            editSelectedMacroIdState.value = null
                            editDrawerModeState.value = EditDrawerMode.LIST
                            syncEditDrawerSide()
                            syncEditDrawerFocusability()
                        },
                        onUpdateButton = { updated, modeChanged ->
                            val next = editConfigState.value.copy(
                                buttons = editConfigState.value.buttons.map {
                                    if (it.id == updated.id) updated else it
                                }
                            )
                            updateEditConfig(next, rebuildTargets = modeChanged)
                        },
                        onLiveAppearance = { size, opacity ->
                            editChipWindows.firstOrNull { it.buttonId == selButton.id }?.let { cw ->
                                val live = cw.buttonState.value.copy(size = size, opacity = opacity)
                                cw.buttonState.value = live
                                val (screenW, screenH) = screenSize()
                                val (chipW, chipH) = chipDimensionsPx(live)
                                val nx = (live.x * screenW - chipW / 2f).roundToInt()
                                    .coerceIn(0, (screenW - chipW).coerceAtLeast(0))
                                val ny = (live.y * screenH - chipH / 2f).roundToInt()
                                    .coerceIn(0, (screenH - chipH).coerceAtLeast(0))
                                if (cw.params.width != chipW || cw.params.height != chipH ||
                                    cw.params.x != nx || cw.params.y != ny
                                ) {
                                    cw.params.width = chipW
                                    cw.params.height = chipH
                                    cw.params.x = nx
                                    cw.params.y = ny
                                    runCatching { windowManager.updateViewLayout(cw.view, cw.params) }
                                }
                                if (editResizeButtonId == selButton.id) {
                                    repositionResizeHandle(live)
                                }
                            }
                        },
                        onUpdateMacro = { updatedMacro ->
                            val next = editConfigState.value.copy(
                                macros = editConfigState.value.macros.map {
                                    if (it.id == updatedMacro.id) updatedMacro else it
                                }
                            )
                            updateEditConfig(next, rebuildTargets = false)
                        },
                        onReset = {
                            val resetBtn = selButton.copy(
                                size = 0.45f,
                                opacity = 0.85f,
                                label = null,
                                repeatStartDelayMs = DEFAULT_REPEAT_START_DELAY_MS,
                                repeatIntervalMs = DEFAULT_REPEAT_INTERVAL_MS,
                                repeatHoldMs = DEFAULT_REPEAT_HOLD_MS,
                                repeatRadiusPct = DEFAULT_REPEAT_RADIUS_PCT,
                                repeatTriggerMode = DEFAULT_REPEAT_TRIGGER_MODE
                            )
                            val targetMacroId = if (selButton.mode == ButtonMode.MACRO) selButton.macroId else null
                            val nextMacros = if (targetMacroId != null) {
                                editConfigState.value.macros.map {
                                    if (it.id == targetMacroId) it.copy(repeat = false, trimIdle = true, speed = 1f) else it
                                }
                            } else {
                                editConfigState.value.macros
                            }
                            val next = editConfigState.value.copy(
                                buttons = editConfigState.value.buttons.map {
                                    if (it.id == selButton.id) resetBtn else it
                                },
                                macros = nextMacros
                            )
                            updateEditConfig(next, rebuildTargets = false)
                        },
                        onDuplicate = {
                            val curCfg = editConfigState.value
                            if (curCfg.buttons.size < MAX_BUTTONS) {
                                val dup = selButton.copy(
                                    id = UUID.randomUUID().toString(),
                                    x = (selButton.x - 0.06f).coerceIn(0.08f, 0.92f),
                                    y = (selButton.y + 0.08f).coerceIn(0.12f, 0.88f),
                                    targetX = (selButton.targetX + 0.05f).coerceIn(0.08f, 0.92f),
                                    targetY = (selButton.targetY + 0.05f).coerceIn(0.12f, 0.88f),
                                    label = null,
                                    enabled = true
                                )
                                editSelectedIdState.value = dup.id
                                editSelectedMacroIdState.value = null
                                updateEditConfig(
                                    curCfg.copy(buttons = curCfg.buttons + dup),
                                    rebuildTargets = true
                                )
                                syncEditDrawerSide()
                            }
                        },
                        onDelete = {
                            val next = editConfigState.value.copy(
                                buttons = editConfigState.value.buttons.filterNot { it.id == selButton.id }
                            )
                            editSelectedIdState.value = null
                            editSelectedMacroIdState.value = null
                            editDrawerModeState.value = if (next.buttons.isEmpty()) {
                                EditDrawerMode.NONE
                            } else {
                                EditDrawerMode.LIST
                            }
                            updateEditConfig(next, rebuildTargets = true)
                            syncEditDrawerWindow(recomposer)
                            syncEditDrawerFocusability()
                        }
                    )
                }
                curMode == EditDrawerMode.DETAIL && selMacro != null -> {
                    MappingEditMacroOnlyDrawer(
                        macro = selMacro,
                        canBind = cfg.buttons.size < MAX_BUTTONS,
                        onBackToList = {
                            editSelectedMacroIdState.value = null
                            editDrawerModeState.value = if (cfg.buttons.isEmpty()) {
                                EditDrawerMode.NONE
                            } else {
                                EditDrawerMode.LIST
                            }
                            syncEditDrawerWindow(recomposer)
                            syncEditDrawerFocusability()
                        },
                        onUpdateMacro = { updatedMacro ->
                            val next = editConfigState.value.copy(
                                macros = editConfigState.value.macros.map {
                                    if (it.id == updatedMacro.id) updatedMacro else it
                                }
                            )
                            updateEditConfig(next, rebuildTargets = false)
                        },
                        onBindToScreen = {
                            val curCfg = editConfigState.value
                            if (curCfg.buttons.size < MAX_BUTTONS) {
                                val btn = newMapButton(curCfg.buttons.size, ButtonMode.MACRO, selMacro.id)
                                editSelectedIdState.value = btn.id
                                editSelectedMacroIdState.value = null
                                updateEditConfig(
                                    curCfg.copy(enabled = true, buttons = curCfg.buttons + btn),
                                    rebuildTargets = true
                                )
                                syncEditDrawerSide()
                            }
                        },
                        onDeleteMacro = {
                            val next = editConfigState.value.copy(
                                macros = editConfigState.value.macros.filterNot { it.id == selMacro.id },
                                buttons = editConfigState.value.buttons.filterNot {
                                    it.mode == ButtonMode.MACRO && it.macroId == selMacro.id
                                }
                            )
                            editSelectedMacroIdState.value = null
                            editDrawerModeState.value = if (next.buttons.isEmpty()) {
                                EditDrawerMode.NONE
                            } else {
                                EditDrawerMode.LIST
                            }
                            updateEditConfig(next, rebuildTargets = true)
                            syncEditDrawerWindow(recomposer)
                            syncEditDrawerFocusability()
                        }
                    )
                }
                else -> {
                    MappingEditListDrawer(
                        buttons = cfg.buttons,
                        macros = cfg.macros,
                        selectedId = selId,
                        canAdd = cfg.buttons.size < MAX_BUTTONS,
                        onSelectButton = { id -> selectEditButton(id) },
                        onAddButton = {
                            val curCfg = editConfigState.value
                            if (curCfg.buttons.size < MAX_BUTTONS) {
                                val created = newMapButton(curCfg.buttons.size, ButtonMode.TAP, null)
                                editSelectedIdState.value = created.id
                                editSelectedMacroIdState.value = null
                                editDrawerModeState.value = EditDrawerMode.DETAIL
                                updateEditConfig(
                                    curCfg.copy(buttons = curCfg.buttons + created),
                                    rebuildTargets = true
                                )
                                syncEditDrawerSide()
                            }
                        },
                        onClose = {
                            editDrawerModeState.value = EditDrawerMode.NONE
                            syncEditDrawerWindow(recomposer)
                            syncEditDrawerFocusability()
                        }
                    )
                }
            }
        }
        val params = touchableWindowParams(drawerW, drawerH).apply {
            gravity = Gravity.TOP or Gravity.START
            x = targetX
            y = targetY
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        }
        val host = FrameLayout(context).also { attachViewTreeOwners(it, drawerCompose) }
        if (addWindow(host, params)) {
            editDrawerHost = host
            editDrawerParams = params
            syncEditDrawerFocusability()
            bringToolbarToFront()
        }
    }

    private fun syncEditDrawerFocusability() {
        val host = editDrawerHost ?: return
        val p = editDrawerParams ?: return
        val cfg = editConfigState.value
        val needsFocus = when (editDrawerModeState.value) {
            EditDrawerMode.DETAIL -> {
                val selBtn = editSelectedIdState.value?.let { id -> cfg.buttons.firstOrNull { it.id == id } }
                (selBtn?.mode == ButtonMode.MACRO && selBtn.macroId != null) ||
                    (selBtn == null && editSelectedMacroIdState.value != null)
            }
            else -> false
        }
        val base = p.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        val nextFlags = if (needsFocus) base else base or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (p.flags != nextFlags) {
            p.flags = nextFlags
            runCatching { windowManager.updateViewLayout(host, p) }
        }
    }

    private fun computeEditDrawerX(screenW: Int, drawerW: Int): Int {
        val margin = dp(10)
        if (editDrawerModeState.value == EditDrawerMode.LIST) {
            return (screenW - drawerW - margin).coerceAtLeast(margin)
        }
        val selId = editSelectedIdState.value
        val btn = selId?.let { id -> editConfigState.value.buttons.firstOrNull { it.id == id } }
        val anchorX = when {
            btn == null -> 0.7f
            btn.mode == ButtonMode.MACRO -> btn.x
            else -> btn.targetX
        }
        return if (anchorX >= 0.48f) margin else (screenW - drawerW - margin).coerceAtLeast(margin)
    }

    private fun syncEditDrawerSide() {
        val host = editDrawerHost ?: return
        val params = editDrawerParams ?: return
        val (sw, _) = screenSize()
        val targetX = computeEditDrawerX(sw, params.width)
        if (params.x != targetX) {
            params.x = targetX
            runCatching { windowManager.updateViewLayout(host, params) }
        }
    }

    private fun bringOverlayChromeToFront() {
        editDrawerHost?.let { host ->
            val p = editDrawerParams ?: return@let
            runCatching {
                windowManager.removeViewImmediate(host)
                windowManager.addView(host, p)
            }
        }
        bringToolbarToFront()
    }

    private fun bringToolbarToFront() {
        editToolbarHost?.let { host ->
            val p = editToolbarParams ?: return@let
            runCatching {
                windowManager.removeViewImmediate(host)
                windowManager.addView(host, p)
            }
        }
    }

    private fun removeTrackedWindow(view: View) {
        views.remove(view)
        runCatching { windowManager.removeViewImmediate(view) }
    }

    private fun createEditDragHost(
        child: ComposeView,
        params: WindowManager.LayoutParams,
        winWProvider: () -> Int,
        winHProvider: () -> Int,
        onPressState: (Boolean) -> Unit,
        onTap: () -> Unit,
        onMove: (fx: Float, fy: Float, commit: Boolean) -> Unit
    ): View {
        val slopPx = 8f * density
        return object : FrameLayout(context) {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startX = 0
            private var startY = 0
            private var dragging = false

            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                val (sw, sh) = screenSize()
                val winW = winWProvider()
                val winH = winHProvider()
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = ev.rawX
                        downRawY = ev.rawY
                        startX = params.x
                        startY = params.y
                        dragging = false
                        onPressState(true)
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = ev.rawX - downRawX
                        val dy = ev.rawY - downRawY
                        if (!dragging && hypot(dx, dy) > slopPx) {
                            dragging = true
                        }
                        if (dragging) {
                            params.x = (startX + dx.roundToInt())
                                .coerceIn(0, (sw - winW).coerceAtLeast(0))
                            params.y = (startY + dy.roundToInt())
                                .coerceIn(0, (sh - winH).coerceAtLeast(0))
                            runCatching { windowManager.updateViewLayout(this, params) }
                            val cx = ((params.x + winW / 2f) / sw.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val cy = ((params.y + winH / 2f) / sh.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onMove(cx, cy, false)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        onPressState(false)
                        if (dragging) {
                            dragging = false
                            val cx = ((params.x + winW / 2f) / sw.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val cy = ((params.y + winH / 2f) / sh.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onMove(cx, cy, true)
                        } else if (ev.actionMasked == MotionEvent.ACTION_UP) {
                            onTap()
                        }
                        return true
                    }
                }
                return true
            }
        }.also { attachViewTreeOwners(it, child) }
    }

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

    private fun touchableWindowParams(w: Int, h: Int): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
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
        val sizeDp = triggerChipHeightDp(b.size)
        return dp(sizeDp) to dp(sizeDp)
    }

    private fun reticlePx(): Int = dp(46)

    private inner class ConnectorBackdropView(ctx: Context) : View(ctx) {
        var buttons: List<MapButton> = emptyList()
        var selectedId: String? = null
        var activeAnchor: EditAnchor = EditAnchor.TARGET

        private val coordRect = RectF()
        private val chipCoordRect = RectF()
        private val scrimPaint = Paint().apply {
            color = android.graphics.Color.argb(64, 8, 12, 20)
        }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f * density
            color = android.graphics.Color.argb(170, 146, 178, 255)
            pathEffect = DashPathEffect(floatArrayOf(7f * density, 5f * density), 0f)
        }
        private val activeLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * density
            color = android.graphics.Color.argb(235, 255, 224, 150)
            pathEffect = DashPathEffect(floatArrayOf(7f * density, 5f * density), 0f)
        }
        private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * density
            color = android.graphics.Color.argb(105, 255, 255, 255)
            pathEffect = DashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
        }
        private val activeGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.25f * density
            color = android.graphics.Color.argb(190, 255, 255, 255)
            pathEffect = DashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.argb(230, 255, 198, 109)
        }
        private val radiusFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.argb(58, 229, 57, 53)
        }
        private val coordBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.argb(232, 24, 26, 32)
        }
        private val secondaryCoordBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = android.graphics.Color.argb(180, 24, 26, 32)
        }
        private val coordTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 10f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val secondaryCoordTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(220, 255, 255, 255)
            textSize = 10f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        private fun computeCoordPill(
            cx: Float,
            cy: Float,
            offsetR: Float,
            w: Float,
            h: Float,
            text: String,
            preferBelow: Boolean,
            out: RectF
        ): Float {
            val textW = coordTextPaint.measureText(text)
            val padH = 8f * density
            val pillW = textW + padH * 2f
            val pillH = 20f * density
            val minTop = 58f * density
            val maxTop = (h - pillH - 8f * density).coerceAtLeast(minTop)
            val aboveTop = cy - offsetR - pillH - 8f * density
            val belowTop = cy + offsetR + 8f * density
            val left = (cx - pillW / 2f).coerceIn(
                8f * density,
                (w - pillW - 8f * density).coerceAtLeast(8f * density)
            )
            val top = when {
                preferBelow && belowTop <= maxTop -> belowTop.coerceAtLeast(minTop)
                aboveTop >= minTop -> aboveTop.coerceAtMost(maxTop)
                else -> belowTop.coerceIn(minTop, maxTop)
            }
            out.set(left, top, left + pillW, top + pillH)
            return left + padH
        }

        private fun drawCoordPill(canvas: Canvas, rect: RectF, text: String, textX: Float, emphasized: Boolean) {
            val bg = if (emphasized) coordBgPaint else secondaryCoordBgPaint
            val tp = if (emphasized) coordTextPaint else secondaryCoordTextPaint
            val fm = tp.fontMetrics
            val r = rect.height() / 2f
            canvas.drawRoundRect(rect, r, r, bg)
            val textY = rect.top + rect.height() / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(text, textX, textY, tp)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawRect(0f, 0f, w, h, scrimPaint)

            val activeBtn = selectedId?.let { id -> buttons.firstOrNull { it.id == id } }
            if (activeBtn != null) {
                val sx = activeBtn.x * w
                val sy = activeBtn.y * h
                val hasTarget = activeBtn.mode != ButtonMode.MACRO
                val tx = activeBtn.targetX * w
                val ty = activeBtn.targetY * h

                val chipActive = !hasTarget || activeAnchor == EditAnchor.CHIP
                val targetActive = hasTarget && activeAnchor == EditAnchor.TARGET

                if (hasTarget && !targetActive) {
                    canvas.drawLine(0f, ty, w, ty, guidePaint)
                    canvas.drawLine(tx, 0f, tx, h, guidePaint)
                }
                if (!chipActive) {
                    canvas.drawLine(0f, sy, w, sy, guidePaint)
                    canvas.drawLine(sx, 0f, sx, h, guidePaint)
                }
                if (hasTarget && targetActive) {
                    canvas.drawLine(0f, ty, w, ty, activeGuidePaint)
                    canvas.drawLine(tx, 0f, tx, h, activeGuidePaint)
                }
                if (chipActive) {
                    canvas.drawLine(0f, sy, w, sy, activeGuidePaint)
                    canvas.drawLine(sx, 0f, sx, h, activeGuidePaint)
                }
            }

            for (b in buttons) {
                if (b.mode == ButtonMode.MACRO) continue
                val isSel = b.id == selectedId
                val sx = b.x * w
                val sy = b.y * h
                val tx = b.targetX * w
                val ty = b.targetY * h
                canvas.drawLine(sx, sy, tx, ty, if (isSel) activeLinePaint else linePaint)
                canvas.drawCircle(tx, ty, 3.5f * density, dotPaint)
            }

            if (activeBtn != null) {
                val sx = activeBtn.x * w
                val sy = activeBtn.y * h
                val hasTarget = activeBtn.mode != ButtonMode.MACRO
                val tx = activeBtn.targetX * w
                val ty = activeBtn.targetY * h

                val chipActive = !hasTarget || activeAnchor == EditAnchor.CHIP
                val chipOffsetR = (triggerChipHeightDp(activeBtn.size) / 2f) * density + 3f * density
                val chipText = "X ${sx.roundToInt()} · Y ${sy.roundToInt()}"
                val chipTextX = computeCoordPill(sx, sy, chipOffsetR, w, h, chipText, preferBelow = false, out = chipCoordRect)

                if (hasTarget) {
                    val targetOffsetR = if (activeBtn.mode == ButtonMode.TURBO) {
                        maxOf(24f * density, (activeBtn.repeatRadiusPct / 100f) * REPEAT_MAX_RADIUS_DP * density)
                    } else {
                        24f * density
                    }
                    val targetText = "X ${tx.roundToInt()} · Y ${ty.roundToInt()}"
                    val targetTextX = computeCoordPill(tx, ty, targetOffsetR, w, h, targetText, preferBelow = false, out = coordRect)

                    val finalChipTextX = if (RectF.intersects(chipCoordRect, coordRect)) {
                        computeCoordPill(sx, sy, chipOffsetR, w, h, chipText, preferBelow = true, out = chipCoordRect)
                    } else {
                        chipTextX
                    }

                    if (chipActive) {
                        drawCoordPill(canvas, coordRect, targetText, targetTextX, emphasized = false)
                        drawCoordPill(canvas, chipCoordRect, chipText, finalChipTextX, emphasized = true)
                    } else {
                        drawCoordPill(canvas, chipCoordRect, chipText, finalChipTextX, emphasized = false)
                        drawCoordPill(canvas, coordRect, targetText, targetTextX, emphasized = true)
                    }
                } else {
                    drawCoordPill(canvas, chipCoordRect, chipText, chipTextX, emphasized = true)
                }
            }
        }
    }

    private companion object {
        const val PLAY_POINTER_KEY_BASE = 100
        const val HOLD_COMMIT_MS = 135L
        const val TAP_PULSE_MS = 45L
        const val RESIZE_HANDLE_DP = 30
        const val DIAG_COS = 0.70710678f
    }
}

internal fun triggerCodeLabel(mode: ButtonMode, number: Int): String = when (mode) {
    ButtonMode.MACRO -> "M$number"
    ButtonMode.TURBO -> "B$number"
    ButtonMode.TAP -> "T$number"
}

internal fun resolvedTriggerLabel(button: MapButton, number: Int): String =
    button.label?.takeIf { it.isNotBlank() } ?: triggerCodeLabel(button.mode, number)

internal fun triggerChipHeightDp(size: Float): Int =
    (36 + 60 * size.coerceIn(0.2f, 1f)).roundToInt()

private val overlayNoFontPadding = PlatformTextStyle(includeFontPadding = false)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingTriggerChipContent(
    codeLabel: String,
    mode: ButtonMode,
    pressed: Boolean,
    running: Boolean,
    editMode: Boolean,
    opacity: Float = 0.85f,
    selected: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "chipScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            running -> scheme.tertiaryContainer.copy(alpha = 0.95f)
            pressed -> scheme.primaryContainer.copy(alpha = 0.95f)
            selected -> scheme.primaryContainer.copy(alpha = 0.95f)
            editMode -> scheme.secondaryContainer.copy(alpha = 0.92f)
            else -> scheme.surfaceContainerHigh.copy(alpha = 0.88f)
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            running -> scheme.onTertiaryContainer
            pressed || selected -> scheme.onPrimaryContainer
            editMode -> scheme.onSecondaryContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "chipFg"
    )
    val ringTint by animateColorAsState(
        targetValue = when {
            running -> scheme.tertiary
            pressed || selected -> scheme.primary
            mode == ButtonMode.TURBO -> scheme.secondary.copy(alpha = 0.65f)
            else -> Color.Transparent
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "chipRingTint"
    )

    val morphProgress = remember { Animatable(if (running) 1f else 0f) }
    val spinDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running, mode) {
        val target = when {
            running -> 1f
            mode == ButtonMode.TURBO -> 0.55f
            else -> 0f
        }
        morphProgress.animateTo(target, motion.defaultSpatialSpec<Float>())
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

    val subIcon = when (mode) {
        ButtonMode.MACRO -> Icons.Rounded.PlayArrow
        ButtonMode.TURBO -> Icons.Rounded.Bolt
        ButtonMode.TAP -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(1.5.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (editMode) maxOf(opacity.coerceIn(0.2f, 1f), 0.50f) else opacity.coerceIn(0.2f, 1f)
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = bg,
            contentColor = fg,
            shadowElevation = if (selected) 4.dp else 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (running) {
                            morphPath.rewind()
                            val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), morphPath)
                            morphMatrix.reset()
                            morphMatrix.scale(size.width, size.height)
                            outline.transform(morphMatrix)
                            rotate(spinDeg.floatValue) {
                                drawPath(outline, ringTint.copy(alpha = 0.28f))
                            }
                        } else if (ringTint.alpha > 0.01f) {
                            drawCircle(
                                color = ringTint.copy(alpha = 0.22f),
                                radius = size.minDimension * 0.44f
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (running) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (subIcon != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = codeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                platformStyle = overlayNoFontPadding
                            ),
                            color = fg,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = subIcon,
                            contentDescription = null,
                            tint = fg.copy(alpha = 0.85f),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                } else {
                    Text(
                        text = codeLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                            platformStyle = overlayNoFontPadding
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingTargetReticleContent(
    codeLabel: String,
    pressed: Boolean,
    selected: Boolean = false,
    repeatMode: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.08f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "reticleScale"
    )
    val accent = when {
        selected && repeatMode -> scheme.error
        selected -> scheme.primary
        else -> scheme.tertiary
    }
    val container = when {
        selected && repeatMode -> scheme.errorContainer.copy(alpha = 0.42f)
        selected -> scheme.primaryContainer.copy(alpha = 0.42f)
        else -> scheme.tertiaryContainer.copy(alpha = 0.40f)
    }
    val badgeFg = when {
        selected && repeatMode -> scheme.onError
        selected -> scheme.onPrimary
        else -> scheme.onTertiary
    }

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
                val center = Offset(cx, cy)
                drawCircle(
                    color = accent,
                    radius = 10.dp.toPx(),
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx())
                )
                drawCircle(color = accent, radius = 4.dp.toPx(), center = center)
                drawCircle(color = badgeFg, radius = 1.5.dp.toPx(), center = center)
            },
        contentAlignment = Alignment.TopEnd
    ) {
        Surface(
            shape = CircleShape,
            color = accent,
            contentColor = badgeFg
        ) {
            Text(
                text = codeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 9.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = overlayNoFontPadding
                ),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MappingRadiusResizeHandle() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = CircleShape,
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        shadowElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = null,
                tint = scheme.onError,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingEditToolbarPill(
    buttonCount: Int,
    isDirty: Boolean,
    listOpen: Boolean,
    onToggleList: () -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    onDone: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val listSrc = remember { MutableInteractionSource() }
    val discardSrc = remember { MutableInteractionSource() }
    val saveSrc = remember { MutableInteractionSource() }
    val doneSrc = remember { MutableInteractionSource() }
    val lblButtons = stringResource(R.string.deck_map_buttons)
    val lblDiscard = stringResource(R.string.deck_map_discard)
    val lblSave = stringResource(R.string.deck_map_save)
    val lblDone = stringResource(R.string.action_done)

    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh.copy(alpha = 0.96f),
        contentColor = scheme.onSurface,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 7.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Surface(
                shape = CircleShape,
                color = scheme.surfaceContainerHighest
            ) {
                Text(
                    text = "$buttonCount/$MAX_BUTTONS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = overlayNoFontPadding
                    ),
                    color = scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .then(pressScale(listSrc, 0.94f))
                    .clip(CircleShape)
                    .background(if (listOpen) scheme.primaryContainer else scheme.secondaryContainer)
                    .semantics { role = Role.Button }
                    .clickable(interactionSource = listSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleList()
                    }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = null,
                    tint = if (listOpen) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = lblButtons,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = overlayNoFontPadding
                    ),
                    color = if (listOpen) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
                    maxLines = 1
                )
            }

            if (isDirty) {
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .then(pressScale(discardSrc, 0.94f))
                        .clip(CircleShape)
                        .background(scheme.errorContainer)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = discardSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDiscard()
                        }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lblDiscard,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = scheme.onErrorContainer,
                        maxLines = 1
                    )
                }
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .then(pressScale(saveSrc, 0.94f))
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = saveSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSave()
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
                        text = lblSave,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = scheme.onPrimary,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .then(pressScale(doneSrc, 0.94f))
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .semantics { role = Role.Button }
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
                        text = lblDone,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = scheme.onPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MappingEditListDrawer(
    buttons: List<MapButton>,
    macros: List<Macro>,
    selectedId: String?,
    canAdd: Boolean,
    onSelectButton: (String) -> Unit,
    onAddButton: () -> Unit,
    onClose: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val closeSrc = remember { MutableInteractionSource() }
    val addSrc = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainer.copy(alpha = 0.96f),
        contentColor = scheme.onSurface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.deck_map_manage_buttons),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = overlayNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .then(pressScale(closeSrc, 0.9f))
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = closeSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClose()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .deckFadingEdges(scrollState)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                buttons.forEachIndexed { idx, btn ->
                    val code = resolvedTriggerLabel(btn, idx + 1)
                    val title = btn.name?.takeIf { it.isNotBlank() } ?: when (btn.mode) {
                        ButtonMode.TAP -> "Tap"
                        ButtonMode.TURBO -> "Repeat tap"
                        ButtonMode.MACRO -> macros.firstOrNull { it.id == btn.macroId }?.name
                            ?: stringResource(R.string.deck_map_macro)
                    }
                    val subtitle = when (btn.mode) {
                        ButtonMode.TURBO -> "${if (btn.repeatTriggerMode == RepeatTriggerMode.TOGGLE) "Toggle" else stringResource(R.string.deck_map_hold)} · ${btn.repeatIntervalMs}ms · ${btn.repeatHoldMs}ms · ${btn.repeatRadiusPct}%"
                        ButtonMode.TAP, ButtonMode.MACRO -> "${triggerChipHeightDp(btn.size)}dp · ${(btn.opacity * 100f).roundToInt()}%"
                    }
                    val isSel = btn.id == selectedId
                    val rowSrc = remember(btn.id) { MutableInteractionSource() }
                    val rowShape = deckGroupedShape(idx, buttons.size, 18.dp, 4.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(pressScale(rowSrc, 0.97f))
                            .clip(rowShape)
                            .semantics { role = Role.Button }
                            .clickable(interactionSource = rowSrc, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectButton(btn.id)
                            },
                        shape = rowShape,
                        color = if (isSel) scheme.primaryContainer else scheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isSel) scheme.primary else scheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum",
                                        platformStyle = overlayNoFontPadding
                                    ),
                                    color = if (isSel) scheme.onPrimary else scheme.onSecondaryContainer,
                                    maxLines = 1
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        platformStyle = overlayNoFontPadding
                                    ),
                                    color = if (isSel) scheme.onPrimaryContainer else scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum",
                                        platformStyle = overlayNoFontPadding
                                    ),
                                    color = if (isSel) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = if (isSel) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .graphicsLayer { alpha = if (canAdd) 1f else 0.5f }
                    .then(pressScale(addSrc, 0.96f, canAdd))
                    .clip(CircleShape)
                    .background(if (canAdd) scheme.primary else scheme.surfaceContainerHigh)
                    .semantics { role = Role.Button }
                    .clickable(interactionSource = addSrc, indication = null, enabled = canAdd) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddButton()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = if (canAdd) scheme.onPrimary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.deck_map_add_button),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = overlayNoFontPadding
                    ),
                    color = if (canAdd) scheme.onPrimary else scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MacroSettingsSection(
    macro: Macro,
    onUpdateMacro: (Macro) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    var draftName by remember(macro.id, macro.name) { mutableStateOf(macro.name) }
    var draftSpeed by remember(macro.id, macro.speed) { mutableFloatStateOf(macro.speed) }

    val saveName: () -> Unit = {
        val cleaned = draftName.trim().take(40)
        if (cleaned.isNotEmpty() && cleaned != macro.name) {
            onUpdateMacro(macro.copy(name = cleaned))
        }
        focusManager.clearFocus()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.deck_map_macro_name),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = overlayNoFontPadding
                ),
                color = scheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.surfaceContainerHigh)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draftName.isEmpty()) {
                        Text(
                            text = stringResource(R.string.deck_map_macro_name_hint),
                            style = MaterialTheme.typography.bodySmall.copy(platformStyle = overlayNoFontPadding),
                            color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = draftName,
                        onValueChange = { if (it.length <= 40) draftName = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = scheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = overlayNoFontPadding
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { saveName() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val canSave = draftName.trim().isNotEmpty() && draftName.trim() != macro.name
                val saveSrc = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .graphicsLayer { alpha = if (canSave) 1f else 0.55f }
                        .then(pressScale(saveSrc, 0.94f, canSave))
                        .clip(CircleShape)
                        .background(if (canSave) scheme.primary else scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = saveSrc, indication = null, enabled = canSave) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            saveName()
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.deck_map_save),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = if (canSave) scheme.onPrimary else scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            DeckConnectedSelector(
                labels = listOf(stringResource(R.string.deck_map_once), "Loop"),
                selectedIndex = if (macro.repeat) 1 else 0,
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateMacro(macro.copy(repeat = idx == 1))
                },
                height = 34.dp,
                fontSize = 11.sp
            )
            DeckConnectedSelector(
                labels = listOf(stringResource(R.string.deck_map_raw), "Turbo"),
                selectedIndex = if (macro.trimIdle) 1 else 0,
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateMacro(macro.copy(trimIdle = idx == 1))
                },
                height = 34.dp,
                fontSize = 11.sp
            )
            DeckSteppedSlider(
                label = stringResource(R.string.deck_map_speed),
                leadingIcon = Icons.Rounded.Speed,
                valueText = formatSpeed2(draftSpeed),
                value = draftSpeed,
                valueRange = 1f..5f,
                stepCount = SPEED_STEP_COUNT,
                minLabel = "1.00x",
                maxLabel = "5.00x",
                onValueChange = { draftSpeed = it },
                onValueChangeFinished = { onUpdateMacro(macro.copy(speed = it)) }
            )
        }
    }
}

@Composable
private fun MappingEditMacroOnlyDrawer(
    macro: Macro,
    canBind: Boolean,
    onBackToList: () -> Unit,
    onUpdateMacro: (Macro) -> Unit,
    onBindToScreen: () -> Unit,
    onDeleteMacro: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val backSrc = remember { MutableInteractionSource() }
    val bindSrc = remember { MutableInteractionSource() }
    val delSrc = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainer.copy(alpha = 0.96f),
        contentColor = scheme.onSurface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .then(pressScale(backSrc, 0.9f))
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = backSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBackToList()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = scheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = macro.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = overlayNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .deckFadingEdges(scrollState)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MacroSettingsSection(
                    macro = macro,
                    onUpdateMacro = onUpdateMacro
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .graphicsLayer { alpha = if (canBind) 1f else 0.5f }
                        .then(pressScale(bindSrc, 0.95f, canBind))
                        .clip(CircleShape)
                        .background(if (canBind) scheme.primary else scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = bindSrc, indication = null, enabled = canBind) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBindToScreen()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = if (canBind) scheme.onPrimary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.deck_map_add_to_screen),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = if (canBind) scheme.onPrimary else scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(38.dp)
                        .then(pressScale(delSrc, 0.92f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.errorContainer)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = delSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDeleteMacro()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.deck_map_delete_macro_cd),
                        tint = scheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MappingEditDetailDrawer(
    button: MapButton,
    buttonIndex: Int,
    macros: List<Macro>,
    canDuplicate: Boolean,
    onBackToList: () -> Unit,
    onUpdateButton: (MapButton, modeChanged: Boolean) -> Unit,
    onLiveAppearance: (size: Float, opacity: Float) -> Unit,
    onUpdateMacro: (Macro) -> Unit,
    onReset: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val backSrc = remember { MutableInteractionSource() }
    val dupSrc = remember { MutableInteractionSource() }
    val resetSrc = remember { MutableInteractionSource() }
    val delSrc = remember { MutableInteractionSource() }

    val displayCode = resolvedTriggerLabel(button, buttonIndex + 1)
    val boundMacro = if (button.mode == ButtonMode.MACRO) {
        macros.firstOrNull { it.id == button.macroId }
    } else {
        null
    }

    var draftSize by remember(button.id, button.size) { mutableFloatStateOf(button.size) }
    var draftOpacity by remember(button.id, button.opacity) { mutableFloatStateOf(button.opacity) }
    var draftStartDelay by remember(button.id, button.repeatStartDelayMs) {
        mutableFloatStateOf(button.repeatStartDelayMs.toFloat())
    }
    var draftInterval by remember(button.id, button.repeatIntervalMs) {
        mutableFloatStateOf(button.repeatIntervalMs.toFloat())
    }
    var draftHold by remember(button.id, button.repeatHoldMs) {
        mutableFloatStateOf(button.repeatHoldMs.toFloat())
    }
    var draftRadius by remember(button.id, button.repeatRadiusPct) {
        mutableFloatStateOf(button.repeatRadiusPct.toFloat())
    }

    val liveStartDelayMs = draftStartDelay.roundToInt().toLong()
        .coerceIn(0L, MAX_REPEAT_START_DELAY_MS)
    val liveIntervalMs = draftInterval.roundToInt().toLong()
        .coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
    val maxHoldMs = (liveIntervalMs - REPEAT_GAP_MIN_MS)
        .coerceIn(MIN_REPEAT_HOLD_MS, MAX_REPEAT_HOLD_MS)
    val liveHoldMs = draftHold.roundToInt().toLong()
        .coerceIn(MIN_REPEAT_HOLD_MS, maxHoldMs)
    val liveRadiusPct = draftRadius.roundToInt().coerceIn(0, 100)

    val commitRepeat: () -> Unit = {
        val nextStart = draftStartDelay.roundToInt().toLong()
            .coerceIn(0L, MAX_REPEAT_START_DELAY_MS)
        val nextInterval = draftInterval.roundToInt().toLong()
            .coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
        val nextHold = clampRepeatHoldMs(draftHold.roundToInt().toLong(), nextInterval)
        val nextRadius = draftRadius.roundToInt().coerceIn(0, 100)
        draftStartDelay = nextStart.toFloat()
        draftInterval = nextInterval.toFloat()
        draftHold = nextHold.toFloat()
        draftRadius = nextRadius.toFloat()
        onUpdateButton(
            button.copy(
                repeatStartDelayMs = nextStart,
                repeatIntervalMs = nextInterval,
                repeatHoldMs = nextHold,
                repeatRadiusPct = nextRadius
            ),
            false
        )
    }

    val titleText = "$displayCode · " + (button.name?.takeIf { it.isNotBlank() } ?: when (button.mode) {
        ButtonMode.TAP -> "Tap"
        ButtonMode.TURBO -> "Repeat tap"
        ButtonMode.MACRO -> boundMacro?.name ?: stringResource(R.string.deck_map_macro)
    })
    val switchDesc = stringResource(R.string.deck_map_enable_item_cd, displayCode)

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainer.copy(alpha = 0.96f),
        contentColor = scheme.onSurface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .then(pressScale(backSrc, 0.9f))
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = backSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBackToList()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = scheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = overlayNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = button.enabled,
                    modifier = Modifier.semantics { contentDescription = switchDesc },
                    onCheckedChange = { next ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateButton(button.copy(enabled = next), false)
                    },
                    thumbContent = {
                        Icon(
                            imageVector = if (button.enabled) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = null,
                            tint = if (button.enabled) scheme.primary else scheme.surfaceContainerHighest,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .deckFadingEdges(scrollState)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DeckConnectedSelector(
                    labels = listOf("Tap", "Repeat", stringResource(R.string.deck_map_macro)),
                    selectedIndex = button.mode.ordinal,
                    onSelect = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val nextMode = ButtonMode.entries[idx]
                        if (nextMode != button.mode) {
                            val autoMacro = if (nextMode == ButtonMode.MACRO && button.macroId == null) {
                                macros.firstOrNull()?.id
                            } else {
                                button.macroId
                            }
                            onUpdateButton(button.copy(mode = nextMode, macroId = autoMacro), true)
                        }
                    },
                    height = 36.dp,
                    fontSize = 11.sp
                )

                if (button.mode == ButtonMode.TURBO) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.deck_map_trigger_mode),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = overlayNoFontPadding
                                ),
                                color = scheme.primary
                            )
                            DeckConnectedSelector(
                                labels = listOf("Toggle", stringResource(R.string.deck_map_hold)),
                                selectedIndex = if (button.repeatTriggerMode == RepeatTriggerMode.TOGGLE) 0 else 1,
                                onSelect = { idx ->
                                    onUpdateButton(
                                        button.copy(
                                            repeatTriggerMode = if (idx == 0) RepeatTriggerMode.TOGGLE else RepeatTriggerMode.HOLD
                                        ),
                                        false
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                height = 36.dp,
                                fontSize = 11.sp
                            )
                            DeckStepperRow(
                                label = stringResource(R.string.deck_map_start_delay),
                                valueText = "${liveStartDelayMs}ms",
                                canDecrement = liveStartDelayMs > 0L,
                                canIncrement = liveStartDelayMs < MAX_REPEAT_START_DELAY_MS,
                                onDecrement = {
                                    val cur = draftStartDelay.roundToInt().toLong().coerceIn(0L, MAX_REPEAT_START_DELAY_MS)
                                    val next = (cur - 1L).coerceIn(0L, MAX_REPEAT_START_DELAY_MS)
                                    if (next == cur) false else {
                                        draftStartDelay = next.toFloat()
                                        true
                                    }
                                },
                                onIncrement = {
                                    val cur = draftStartDelay.roundToInt().toLong().coerceIn(0L, MAX_REPEAT_START_DELAY_MS)
                                    val next = (cur + 1L).coerceIn(0L, MAX_REPEAT_START_DELAY_MS)
                                    if (next == cur) false else {
                                        draftStartDelay = next.toFloat()
                                        true
                                    }
                                },
                                onCommit = commitRepeat
                            )
                            DeckStepperRow(
                                label = "Interval",
                                valueText = "${liveIntervalMs}ms",
                                canDecrement = liveIntervalMs > MIN_REPEAT_INTERVAL_MS,
                                canIncrement = liveIntervalMs < MAX_REPEAT_INTERVAL_MS,
                                onDecrement = {
                                    val cur = draftInterval.roundToInt().toLong().coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
                                    val next = (cur - 1L).coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
                                    if (next == cur) false else {
                                        draftInterval = next.toFloat()
                                        val nextMaxHold = (next - REPEAT_GAP_MIN_MS).coerceIn(MIN_REPEAT_HOLD_MS, MAX_REPEAT_HOLD_MS)
                                        if (draftHold > nextMaxHold.toFloat()) draftHold = nextMaxHold.toFloat()
                                        true
                                    }
                                },
                                onIncrement = {
                                    val cur = draftInterval.roundToInt().toLong().coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
                                    val next = (cur + 1L).coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
                                    if (next == cur) false else {
                                        draftInterval = next.toFloat()
                                        true
                                    }
                                },
                                onCommit = commitRepeat
                            )
                            DeckStepperRow(
                                label = stringResource(R.string.deck_map_tap_duration),
                                valueText = "${liveHoldMs}ms",
                                canDecrement = liveHoldMs > MIN_REPEAT_HOLD_MS,
                                canIncrement = liveHoldMs < maxHoldMs,
                                onDecrement = {
                                    val curInt = draftInterval.roundToInt().toLong().coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
                                    val curMax = (curInt - REPEAT_GAP_MIN_MS).coerceIn(MIN_REPEAT_HOLD_MS, MAX_REPEAT_HOLD_MS)
                                    val cur = draftHold.roundToInt().toLong().coerceIn(MIN_REPEAT_HOLD_MS, curMax)
                                    val next = (cur - 1L).coerceIn(MIN_REPEAT_HOLD_MS, curMax)
                                    if (next == cur) false else {
                                        draftHold = next.toFloat()
                                        true
                                    }
                                },
                                onIncrement = {
                                    val curInt = draftInterval.roundToInt().toLong().coerceIn(MIN_REPEAT_INTERVAL_MS, MAX_REPEAT_INTERVAL_MS)
                                    val curMax = (curInt - REPEAT_GAP_MIN_MS).coerceIn(MIN_REPEAT_HOLD_MS, MAX_REPEAT_HOLD_MS)
                                    val cur = draftHold.roundToInt().toLong().coerceIn(MIN_REPEAT_HOLD_MS, curMax)
                                    val next = (cur + 1L).coerceIn(MIN_REPEAT_HOLD_MS, curMax)
                                    if (next == cur) false else {
                                        draftHold = next.toFloat()
                                        true
                                    }
                                },
                                onCommit = commitRepeat
                            )
                            DeckStepperRow(
                                label = stringResource(R.string.deck_map_radius),
                                valueText = "${liveRadiusPct}%",
                                canDecrement = liveRadiusPct > 0,
                                canIncrement = liveRadiusPct < 100,
                                onDecrement = {
                                    val cur = draftRadius.roundToInt().coerceIn(0, 100)
                                    val next = (cur - 1).coerceIn(0, 100)
                                    if (next == cur) false else {
                                        draftRadius = next.toFloat()
                                        true
                                    }
                                },
                                onIncrement = {
                                    val cur = draftRadius.roundToInt().coerceIn(0, 100)
                                    val next = (cur + 1).coerceIn(0, 100)
                                    if (next == cur) false else {
                                        draftRadius = next.toFloat()
                                        true
                                    }
                                },
                                onCommit = commitRepeat
                            )
                        }
                    }
                }

                if (button.mode == ButtonMode.MACRO) {
                    if (macros.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            macros.chunked(2).forEach { rowMacros ->
                                DeckConnectedSelector(
                                    labels = rowMacros.map { it.name },
                                    selectedIndex = rowMacros.indexOfFirst { it.id == button.macroId },
                                    onSelect = { idx ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpdateButton(button.copy(macroId = rowMacros[idx].id), false)
                                    },
                                    height = 34.dp,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                    }
                    if (boundMacro != null) {
                        MacroSettingsSection(
                            macro = boundMacro,
                            onUpdateMacro = onUpdateMacro
                        )
                    }
                }

                DeckConnectedSelector(
                    labels = TRIGGER_SLOT_LABELS,
                    selectedIndex = TRIGGER_SLOT_LABELS.indexOf(displayCode),
                    onSelect = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateButton(button.copy(label = TRIGGER_SLOT_LABELS[idx]), false)
                    },
                    height = 34.dp,
                    fontSize = 11.sp
                )

                DeckContinuousSlider(
                    label = displayCode,
                    leadingIcon = Icons.Rounded.OpenInFull,
                    valueText = "${triggerChipHeightDp(draftSize)}dp",
                    value = draftSize,
                    valueRange = 0.2f..1f,
                    onValueChange = {
                        draftSize = it
                        onLiveAppearance(it, draftOpacity)
                    },
                    onValueChangeFinished = {
                        onUpdateButton(button.copy(size = it), false)
                    }
                )

                DeckContinuousSlider(
                    label = stringResource(R.string.deck_ch_opacity),
                    leadingIcon = Icons.Rounded.Opacity,
                    valueText = "${(draftOpacity * 100f).roundToInt()}%",
                    value = draftOpacity,
                    valueRange = 0.2f..1f,
                    onValueChange = {
                        draftOpacity = it
                        onLiveAppearance(draftSize, it)
                    },
                    onValueChangeFinished = {
                        onUpdateButton(button.copy(opacity = it), false)
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .graphicsLayer { alpha = if (canDuplicate) 1f else 0.5f }
                        .then(pressScale(dupSrc, 0.95f, canDuplicate))
                        .clip(CircleShape)
                        .background(if (canDuplicate) scheme.secondaryContainer else scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = dupSrc, indication = null, enabled = canDuplicate) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDuplicate()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (canDuplicate) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.deck_map_duplicate),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = if (canDuplicate) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(38.dp)
                        .then(pressScale(resetSrc, 0.92f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.surfaceContainerHigh)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = resetSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReset()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = stringResource(R.string.action_reset),
                        tint = scheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(38.dp)
                        .then(pressScale(delSrc, 0.92f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.errorContainer)
                        .semantics { role = Role.Button }
                        .clickable(interactionSource = delSrc, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDelete()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.deck_map_delete_button_cd),
                        tint = scheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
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
        modifier = Modifier.height(36.dp),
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
                    text = stringResource(R.string.deck_map_ready),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        platformStyle = overlayNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .then(pressScale(startSrc, 0.92f))
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .semantics { role = Role.Button }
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
                        text = stringResource(R.string.deck_mode_start),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = scheme.onPrimary,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = formatRecordDuration(elapsedSec),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = overlayNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Surface(
                    shape = CircleShape,
                    color = if (tapCount > 0) scheme.primaryContainer else scheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "$tapCount ${stringResource(R.string.deck_map_acts)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = overlayNoFontPadding
                        ),
                        color = if (tapCount > 0) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .then(pressScale(saveSrc, 0.92f))
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .semantics { role = Role.Button }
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
                        text = stringResource(R.string.deck_map_save),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = overlayNoFontPadding
                        ),
                        color = scheme.onPrimary,
                        maxLines = 1
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .then(pressScale(cancelSrc, 0.88f))
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest)
                    .semantics { role = Role.Button }
                    .clickable(interactionSource = cancelSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCancel()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
