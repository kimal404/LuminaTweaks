package com.luminatweaks.gamedeck

import android.annotation.SuppressLint
import android.content.Context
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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.compositionContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LuminaTheme
import kotlin.math.roundToInt

/**
 * Owns all floating mapping overlay windows (M3E Compose, zero emoji):
 * - Play-mode virtual buttons (Tap / Turbo / Macro)
 * - Edit-mode draggable buttons, target markers (for Tap/Turbo), and Done toolbar
 * - Passive record-mode compact draggable pill (leaves the game 100% interactive)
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
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private val views = ArrayList<View>()
    private val turboTicks = HashMap<String, Runnable>()

    private val playingMacroIdState = mutableStateOf<String?>(null)
    private val recordElapsedSecState = mutableIntStateOf(0)
    private val recordTapCountState = mutableIntStateOf(0)

    @Volatile
    private var recordPillView: View? = null

    private var recordPillParams: WindowManager.LayoutParams? = null
    private var recordTimerTick: Runnable? = null

    fun setPlayingMacroId(id: String?) {
        handler.post { playingMacroIdState.value = id }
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
        val margin = (10f * density)
        val px = fx * screenW
        val py = fy * screenH
        return px >= (loc[0] - margin) &&
            px <= (loc[0] + w + margin) &&
            py >= (loc[1] - margin) &&
            py <= (loc[1] + h + margin)
    }

    fun hide() {
        player.stop()
        injector.releaseAll()
        turboTicks.values.forEach { handler.removeCallbacks(it) }
        turboTicks.clear()
        recordTimerTick?.let { handler.removeCallbacks(it) }
        recordTimerTick = null
        recordPillView = null
        recordPillParams = null
        views.forEach { runCatching { windowManager.removeViewImmediate(it) } }
        views.clear()
        handler.removeCallbacksAndMessages(null)
    }

    // ---- Play mode ----

    @SuppressLint("ClickableViewAccessibility")
    fun showPlay(config: MappingConfig) {
        hide()
        val recomposer = recomposerProvider() ?: return
        val (screenW, screenH) = screenSize()

        config.buttons.forEachIndexed { index, button ->
            val pointerId = PLAY_POINTER_BASE + (index % 10)
            val pressedState = mutableStateOf(false)
            val sizePx = windowSizePx(button)

            val composeView = createComposeView(recomposer) {
                val activeMacroId = playingMacroIdState.value
                val isMacroRunning = button.mode == ButtonMode.MACRO &&
                    button.macroId != null &&
                    activeMacroId == button.macroId
                MappingFloatingButtonContent(
                    number = index + 1,
                    mode = button.mode,
                    pressed = pressedState.value,
                    running = isMacroRunning,
                    editMode = false
                )
            }

            val container = FrameLayout(context).apply {
                addView(
                    composeView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                setOnTouchListener { _, e ->
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            pressedState.value = true
                            pressButton(button, config, pointerId)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            pressedState.value = false
                            releaseButton(button, pointerId)
                        }
                    }
                    true
                }
            }

            val params = overlayParams(sizePx, sizePx)
            positionCentered(params, button.x * screenW, button.y * screenH, sizePx)
            addWindow(container, params)
        }
    }

    private fun pressButton(button: MapButton, config: MappingConfig, pointerId: Int) {
        when (button.mode) {
            ButtonMode.TAP -> injector.down(pointerId, button.targetX, button.targetY)
            ButtonMode.TURBO -> {
                turboTicks.remove(button.id)?.let { handler.removeCallbacks(it) }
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
                val targetId = button.macroId ?: return
                if (player.isPlaying && player.activeMacroId == targetId) {
                    player.stop()
                } else {
                    config.macros.firstOrNull { it.id == targetId }?.let { player.play(it) }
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

    // ---- Edit mode ----

    fun showEdit(
        config: MappingConfig,
        onChange: (MappingConfig) -> Unit,
        onDone: () -> Unit
    ) {
        hide()
        val recomposer = recomposerProvider() ?: return
        var current = config
        val (screenW, screenH) = screenSize()

        config.buttons.forEachIndexed { index, button ->
            val sizePx = windowSizePx(button)
            val buttonView = createComposeView(recomposer) {
                MappingFloatingButtonContent(
                    number = index + 1,
                    mode = button.mode,
                    pressed = false,
                    running = false,
                    editMode = true
                )
            }
            val btnParams = overlayParams(sizePx, sizePx)
            positionCentered(btnParams, button.x * screenW, button.y * screenH, sizePx)
            val btnHost = wrapDraggable(buttonView, screenW, screenH, sizePx) { fx, fy ->
                current = current.copy(buttons = current.buttons.map {
                    if (it.id == button.id) it.copy(x = fx, y = fy) else it
                })
                onChange(current)
            }
            addWindow(btnHost, btnParams)

            // Target marker is only needed for Tap/Turbo; Macro replays its own recorded coordinates.
            if (button.mode != ButtonMode.MACRO) {
                val mSize = markerPx()
                val markerView = createComposeView(recomposer) {
                    MappingTargetMarkerContent(number = index + 1)
                }
                val markerParams = overlayParams(mSize, mSize)
                positionCentered(markerParams, button.targetX * screenW, button.targetY * screenH, mSize)
                val markerHost = wrapDraggable(markerView, screenW, screenH, mSize) { fx, fy ->
                    current = current.copy(buttons = current.buttons.map {
                        if (it.id == button.id) it.copy(targetX = fx, targetY = fy) else it
                    })
                    onChange(current)
                }
                addWindow(markerHost, markerParams)
            }
        }

        val doneBar = createComposeView(recomposer) {
            MappingEditToolbarPill(onDone = onDone)
        }
        val doneParams = overlayParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(32)
        }
        addWindow(doneBar, doneParams)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun wrapDraggable(
        child: View,
        screenW: Int,
        screenH: Int,
        sizePx: Int,
        onMoved: (Float, Float) -> Unit
    ): View {
        var startRawX = 0f
        var startRawY = 0f
        var startX = 0
        var startY = 0
        return FrameLayout(context).apply {
            addView(
                child,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            setOnTouchListener { v, e ->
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
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val cx = (lp.x + sizePx / 2f) / screenW.coerceAtLeast(1)
                        val cy = (lp.y + sizePx / 2f) / screenH.coerceAtLeast(1)
                        onMoved(cx.coerceIn(0f, 1f), cy.coerceIn(0f, 1f))
                    }
                }
                true
            }
        }
    }

    // ---- Passive record mode (compact draggable M3E pill) ----

    fun showRecordPill(
        onSave: () -> Unit,
        onCancel: () -> Unit
    ) {
        hide()
        val recomposer = recomposerProvider() ?: return
        recordElapsedSecState.intValue = 0
        recordTapCountState.intValue = 0

        val params = overlayParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(36)
        }

        lateinit var pillView: ComposeView
        pillView = createComposeView(recomposer) {
            MappingRecordFloatingPill(
                elapsedSec = recordElapsedSecState.intValue,
                tapCount = recordTapCountState.intValue,
                onSave = onSave,
                onCancel = onCancel,
                onDrag = { dx, dy ->
                    val lp = recordPillParams ?: return@MappingRecordFloatingPill
                    lp.x += dx.roundToInt()
                    lp.y += dy.roundToInt()
                    runCatching { windowManager.updateViewLayout(pillView, lp) }
                }
            )
        }

        recordPillView = pillView
        recordPillParams = params
        addWindow(pillView, params)

        val tick = object : Runnable {
            override fun run() {
                recordElapsedSecState.intValue += 1
                handler.postDelayed(this, 1_000L)
            }
        }
        recordTimerTick = tick
        handler.postDelayed(tick, 1_000L)
    }

    // ---- helpers ----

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

    private fun overlayParams(w: Int, h: Int): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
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

    private fun dp(v: Int): Int = (v * density).roundToInt()
    private fun windowSizePx(b: MapButton): Int = dp((BUTTON_MIN_DP + BUTTON_RANGE_DP * b.size).roundToInt())
    private fun markerPx(): Int = dp(44)

    private companion object {
        const val PLAY_POINTER_BASE = 20
        const val TURBO_HOLD_MS = 40L
        const val TURBO_PERIOD_MS = 83L
        const val BUTTON_MIN_DP = 44
        const val BUTTON_RANGE_DP = 44
    }
}

private fun mapOverlayTxt(
    size: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight = FontWeight.Bold,
    tnum: Boolean = false
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingFloatingButtonContent(
    number: Int,
    mode: ButtonMode,
    pressed: Boolean,
    running: Boolean,
    editMode: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = motion.fastSpatialSpec(),
        label = "mapBtnScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            running -> scheme.tertiaryContainer.copy(alpha = 0.92f)
            pressed -> scheme.primary.copy(alpha = 0.90f)
            editMode -> scheme.primaryContainer.copy(alpha = 0.88f)
            else -> scheme.surfaceContainerHighest.copy(alpha = 0.72f)
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "mapBtnBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            running -> scheme.onTertiaryContainer
            pressed -> scheme.onPrimary
            editMode -> scheme.onPrimaryContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "mapBtnFg"
    )
    val borderCol by animateColorAsState(
        targetValue = when {
            running -> scheme.tertiary
            pressed || editMode -> scheme.primary
            else -> scheme.primary.copy(alpha = 0.65f)
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "mapBtnBorder"
    )

    val icon = when {
        running -> Icons.Rounded.Stop
        mode == ButtonMode.TAP -> Icons.Rounded.TouchApp
        mode == ButtonMode.TURBO -> Icons.Rounded.Bolt
        else -> Icons.Rounded.PlayArrow
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = if (running || pressed) RoundedCornerShape(16.dp) else CircleShape,
            color = bg,
            contentColor = fg,
            border = BorderStroke(1.5.dp, borderCol)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(if (running) scheme.tertiary else scheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$number",
                        style = mapOverlayTxt(9.sp, FontWeight.Bold, tnum = true),
                        color = if (running) scheme.onTertiary else scheme.onPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MappingTargetMarkerContent(number: Int) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = scheme.tertiaryContainer.copy(alpha = 0.82f),
            contentColor = scheme.onTertiaryContainer,
            border = BorderStroke(1.5.dp, scheme.tertiary)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.GpsFixed,
                    contentDescription = null,
                    tint = scheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(scheme.tertiary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$number",
                        style = mapOverlayTxt(8.5.sp, FontWeight.Bold, tnum = true),
                        color = scheme.onTertiary,
                        maxLines = 1
                    )
                }
            }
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
        color = scheme.surfaceContainerHigh.copy(alpha = 0.94f),
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = deckLabel("Geser tombol & target", "Drag buttons & targets"),
                style = mapOverlayTxt(12.sp, FontWeight.SemiBold),
                color = scheme.onSurface
            )
            Surface(
                shape = CircleShape,
                color = scheme.primary,
                contentColor = scheme.onPrimary,
                modifier = Modifier
                    .height(30.dp)
                    .then(pressScale(doneSrc, 0.92f))
                    .clickable(interactionSource = doneSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDone()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = deckLabel("Selesai", "Done"),
                        style = mapOverlayTxt(11.5.sp, FontWeight.Bold),
                        color = scheme.onPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MappingRecordFloatingPill(
    elapsedSec: Int,
    tapCount: Int,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val saveSrc = remember { MutableInteractionSource() }
    val cancelSrc = remember { MutableInteractionSource() }

    val pulseAlpha by rememberInfiniteTransition(label = "macroRecPulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "macroRecPulseAlpha"
    )

    val mins = elapsedSec / 60
    val secs = elapsedSec % 60
    val timeLabel = "%02d:%02d".format(mins, secs)

    Surface(
        modifier = Modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            },
        shape = CircleShape,
        color = scheme.errorContainer.copy(alpha = 0.95f),
        contentColor = scheme.onErrorContainer,
        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(CircleShape)
                    .background(scheme.error)
            )
            Text(
                text = "$timeLabel · $tapCount ${deckLabel("aksi", "acts")}",
                style = mapOverlayTxt(11.sp, FontWeight.Bold, tnum = true),
                color = scheme.onErrorContainer,
                maxLines = 1,
                softWrap = false
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .then(pressScale(saveSrc, 0.88f))
                    .clip(CircleShape)
                    .background(scheme.primary)
                    .clickable(interactionSource = saveSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSave()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = deckLabel("Simpan makro", "Save macro"),
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .then(pressScale(cancelSrc, 0.88f))
                    .clip(CircleShape)
                    .background(scheme.onErrorContainer.copy(alpha = 0.14f))
                    .clickable(interactionSource = cancelSrc, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCancel()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = deckLabel("Batal", "Cancel"),
                    tint = scheme.onErrorContainer,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
