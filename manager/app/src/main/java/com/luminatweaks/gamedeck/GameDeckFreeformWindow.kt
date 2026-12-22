@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.os.Build
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as ComposeSurface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.compositionContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LuminaTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class GameDeckFreeformManager(
    private val context: Context,
    private val windowManager: WindowManager,
    private val lifecycleOwner: LifecycleOwner,
    private val viewModelStoreOwner: ViewModelStoreOwner,
    private val savedStateRegistryOwner: SavedStateRegistryOwner,
    private val scope: CoroutineScope,
    private val onFallback: (String) -> Unit
) {
    companion object {
        private const val HEADER_DP = 28f
        private const val FOOTER_DP = 24f
        private const val FRAME_PAD_DP = 4f
        private const val BUBBLE_SIZE_DP = 52f
        private const val MIN_WIN_W_DP = 168f
        private const val MIN_WIN_H_DP = 240f
        private const val RESIZE_UNVEIL_DELAY_MS = 240L
        private const val TAP_SLOP_DP = 5.5f
    }

    private val client = GameDeckFreeformClient(context)

    private var hostView: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var recomposer: Recomposer? = null
    private var recomposerJob: Job? = null
    private var launchJob: Job? = null
    private var resizeJob: Job? = null

    private var activePackage: String? = null
    private var activeComponent: String = ""
    private var activeLabel: String = ""
    private var activeDisplayId: Int = -1
    private var activeSurface: Surface? = null
    private var activeSurfaceTexture: SurfaceTexture? = null

    private var vdWidth = 1080
    private var vdHeight = 1680
    private var vdDpi = 440

    private var expandedX = 48
    private var expandedY = 80
    private var expandedW = 720
    private var expandedH = 1120
    private var bubbleX = 24
    private var bubbleY = 180

    private var touchDownX = 0f
    private var touchDownY = 0f
    private var touchDownTime = 0L
    private var touchSlopExceeded = false

    private val isMinimizedState = mutableStateOf(false)
    private val isLoadingState = mutableStateOf(true)
    private val isResizingState = mutableStateOf(false)
    private val appPkgState = mutableStateOf("")
    private val appLabelState = mutableStateOf("")
    private val displayIdState = mutableIntStateOf(-1)

    fun openApp(packageName: String) {
        if (activePackage == packageName && hostView != null) {
            if (isMinimizedState.value) {
                setMinimized(false)
            }
            return
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent == null) {
            onFallback(packageName)
            return
        }
        val component = launchIntent.component?.flattenToShortString().orEmpty()
        val label = runCatching {
            context.packageManager.getApplicationLabel(
                context.packageManager.getApplicationInfo(packageName, 0)
            ).toString()
        }.getOrDefault(packageName)

        closeCurrentWindow(shutdownClient = false)

        activePackage = packageName
        activeComponent = component
        activeLabel = label
        appPkgState.value = packageName
        appLabelState.value = label
        isMinimizedState.value = false
        isLoadingState.value = true
        isResizingState.value = false
        activeDisplayId = -1
        displayIdState.intValue = -1

        computeInitialGeometry()
        attachFloatingWindow()
    }

    fun onConfigurationChanged() {
        val host = hostView ?: return
        val params = layoutParams ?: return
        val dm = context.resources.displayMetrics
        val d = dm.density
        if (isMinimizedState.value) {
            val bPx = (BUBBLE_SIZE_DP * d).roundToInt()
            bubbleX = bubbleX.coerceIn(0, (dm.widthPixels - bPx).coerceAtLeast(0))
            bubbleY = bubbleY.coerceIn(0, (dm.heightPixels - bPx).coerceAtLeast(0))
            params.x = bubbleX
            params.y = bubbleY
            params.width = bPx
            params.height = bPx
            runCatching { windowManager.updateViewLayout(host, params) }
        } else {
            val chromeW = (FRAME_PAD_DP * 2f * d).roundToInt()
            val chromeH = ((HEADER_DP + FOOTER_DP) * d).roundToInt()
            val maxW = (dm.widthPixels * 0.92f).roundToInt().coerceAtLeast(300)
            val maxH = (dm.heightPixels * 0.90f).roundToInt().coerceAtLeast(300)
            expandedW = expandedW.coerceAtMost(maxW)
            expandedH = expandedH.coerceAtMost(maxH)
            val contentH = (expandedH - chromeH).coerceAtLeast(160)
            val contentW = (expandedW - chromeW).coerceAtLeast(160).coerceAtMost(contentH)
            expandedW = (contentW + chromeW).coerceAtMost(maxW)
            expandedX = expandedX.coerceIn(0, (dm.widthPixels - expandedW).coerceAtLeast(0))
            expandedY = expandedY.coerceIn(0, (dm.heightPixels - expandedH).coerceAtLeast(0))
            params.x = expandedX
            params.y = expandedY
            params.width = expandedW
            params.height = expandedH
            runCatching { windowManager.updateViewLayout(host, params) }
            if (activeDisplayId > 0) {
                commitDisplayResize()
            }
        }
    }

    fun releaseAll() {
        closeCurrentWindow(shutdownClient = true)
    }

    private fun resolvePhysicalDisplay(): Triple<Int, Int, Int> {
        val dm = context.resources.displayMetrics
        val nativeDpi = dm.densityDpi.coerceIn(160, 640)
        val (rawW, rawH) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            dm.widthPixels to dm.heightPixels
        }
        val shortSide = minOf(rawW, rawH).coerceAtLeast(720)
        val longSide = maxOf(rawW, rawH).coerceAtLeast(shortSide)
        return Triple(shortSide, longSide, nativeDpi)
    }

    private fun computeInitialGeometry() {
        val dm = context.resources.displayMetrics
        val d = dm.density
        val isLandscape = dm.widthPixels > dm.heightPixels
        val chromeW = (FRAME_PAD_DP * 2f * d).roundToInt()
        val chromeH = ((HEADER_DP + FOOTER_DP) * d).roundToInt()
        val winH: Int
        val winW: Int
        if (isLandscape) {
            winH = (dm.heightPixels * 0.92f).roundToInt()
                .coerceIn((280f * d).roundToInt(), (dm.heightPixels - 14f * d).roundToInt())
            val contentH = (winH - chromeH).coerceAtLeast(180)
            val contentW = (contentH / 1.55f).roundToInt()
                .coerceIn((180f * d).roundToInt(), (dm.widthPixels * 0.34f).roundToInt())
                .coerceAtMost(contentH)
            winW = contentW + chromeW
        } else {
            val maxWinW = (290f * d).roundToInt()
            winW = (dm.widthPixels * 0.64f).roundToInt()
                .coerceIn((210f * d).roundToInt(), maxWinW)
            val contentW = (winW - chromeW).coerceAtLeast(160)
            winH = ((contentW * 1.65f).roundToInt() + chromeH)
                .coerceIn((340f * d).roundToInt(), (dm.heightPixels * 0.68f).roundToInt())
        }
        expandedW = winW
        expandedH = winH
        expandedX = if (isLandscape) {
            (dm.widthPixels - winW - (20f * d).roundToInt()).coerceAtLeast(12)
        } else {
            ((dm.widthPixels - winW) / 2).coerceAtLeast(12)
        }
        expandedY = ((dm.heightPixels - winH) / 2).coerceAtLeast((8f * d).roundToInt())
        bubbleX = (dm.widthPixels - (BUBBLE_SIZE_DP * d).roundToInt() - (12f * d).roundToInt()).coerceAtLeast(12)
        bubbleY = (dm.heightPixels * 0.28f).roundToInt()
        updateVirtualDisplayMetrics(expandedW, expandedH)
    }

    private fun updateVirtualDisplayMetrics(winW: Int, winH: Int) {
        val dm = context.resources.displayMetrics
        val d = dm.density
        val chromeW = (FRAME_PAD_DP * 2f * d).roundToInt()
        val chromeH = ((HEADER_DP + FOOTER_DP) * d).roundToInt()
        val contentW = (winW - chromeW).coerceAtLeast(160)
        val contentH = (winH - chromeH).coerceAtLeast(180)
        updateVirtualDisplayMetricsForContent(contentW, contentH)
    }

    private fun updateVirtualDisplayMetricsForContent(contentW: Int, contentH: Int) {
        val safeW = contentW.coerceAtLeast(160)
        val safeH = contentH.coerceAtLeast(safeW)
        val (physShort, physLong, nativeDpi) = resolvePhysicalDisplay()
        val widthScale = physShort.toFloat() / minOf(safeW, safeH).toFloat()
        val heightScale = physLong.toFloat() / maxOf(safeW, safeH).toFloat()
        val scale = minOf(widthScale, heightScale)

        val alignedW = ((safeW * scale).roundToInt().coerceIn(480, physShort) / 2) * 2
        val alignedH = ((safeH * scale).roundToInt().coerceIn(480, physLong) / 2) * 2
        vdWidth = alignedW
        vdHeight = alignedH
        vdDpi = nativeDpi
    }

    private fun attachFloatingWindow() {
        val uiContext = AndroidUiDispatcher.CurrentThread
        val activeRecomposer = Recomposer(uiContext)
        recomposer = activeRecomposer
        recomposerJob = scope.launch(uiContext) {
            activeRecomposer.runRecomposeAndApplyChanges()
        }

        val view = ComposeView(context).apply {
            compositionContext = activeRecomposer
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(viewModelStoreOwner)
            setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)
            setContent {
                LuminaTheme {
                    FreeformFloatingContent(
                        packageName = appPkgState.value,
                        appLabel = appLabelState.value,
                        minimized = isMinimizedState.value,
                        loading = isLoadingState.value,
                        resizing = isResizingState.value,
                        onDragBy = { dx, dy -> moveWindowBy(dx, dy) },
                        onResizeStart = { beginResize() },
                        onResizeBy = { fromLeft, dx, dy -> resizeWindowBy(fromLeft, dx, dy) },
                        onResizeFinished = { commitDisplayResize() },
                        onBackClick = {
                            val id = activeDisplayId
                            if (id > 0) client.injectKeyCode(id, KeyEvent.KEYCODE_BACK)
                        },
                        onMinimizeToggle = { setMinimized(!isMinimizedState.value) },
                        onFullscreenClick = { expandToFullscreen() },
                        onCloseClick = { closeCurrentWindow(shutdownClient = false) },
                        onSurfaceAvailable = { st, w, h -> handleSurfaceAvailable(st, w, h) },
                        onSurfaceSizeChanged = { st -> handleSurfaceSizeChanged(st) },
                        onSurfaceDestroyed = { handleSurfaceDestroyed() },
                        onTouchContent = { ev, vw, vh -> forwardTouch(ev, vw, vh) }
                    )
                }
            }
        }

        val container = FrameLayout(context).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(viewModelStoreOwner)
            setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)
            addView(
                view,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            expandedW,
            expandedH,
            expandedX,
            expandedY,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val added = runCatching {
            windowManager.addView(container, params)
            true
        }.getOrDefault(false)

        if (!added) {
            val pkg = activePackage
            closeCurrentWindow(shutdownClient = false)
            if (!pkg.isNullOrBlank()) onFallback(pkg)
            return
        }

        hostView = container
        layoutParams = params
    }

    private fun handleSurfaceAvailable(st: SurfaceTexture, surfaceW: Int, surfaceH: Int) {
        if (activeDisplayId <= 0 && surfaceW > 0 && surfaceH > 0) {
            updateVirtualDisplayMetricsForContent(surfaceW, surfaceH)
        }
        activeSurfaceTexture = st
        st.setDefaultBufferSize(vdWidth, vdHeight)
        val newSurface = Surface(st)
        val oldSurface = activeSurface
        activeSurface = newSurface
        if (oldSurface != null && oldSurface !== newSurface) {
            runCatching { oldSurface.release() }
        }

        val existingDisplay = activeDisplayId
        if (existingDisplay > 0) {
            launchJob?.cancel()
            launchJob = scope.launch {
                client.setDisplaySurface(existingDisplay, newSurface)
                isLoadingState.value = false
            }
            return
        }

        val pkg = activePackage ?: return
        val comp = activeComponent
        launchJob?.cancel()
        launchJob = scope.launch {
            val id = client.createDisplay(vdWidth, vdHeight, vdDpi, newSurface)
            if (id <= 0 || activePackage != pkg) {
                withContext(Dispatchers.Main) {
                    if (activePackage == pkg) {
                        closeCurrentWindow(shutdownClient = false)
                        onFallback(pkg)
                    }
                }
                return@launch
            }
            activeDisplayId = id
            displayIdState.intValue = id

            val launched = client.launchAppOnDisplay(id, pkg, comp)
            withContext(Dispatchers.Main) {
                if (activePackage != pkg) return@withContext
                if (!launched) {
                    closeCurrentWindow(shutdownClient = false)
                    onFallback(pkg)
                } else {
                    isLoadingState.value = false
                }
            }
        }
    }

    private fun handleSurfaceSizeChanged(st: SurfaceTexture) {
        st.setDefaultBufferSize(vdWidth, vdHeight)
    }

    private fun handleSurfaceDestroyed() {
        val id = activeDisplayId
        activeSurfaceTexture = null
        val surf = activeSurface
        activeSurface = null
        if (id > 0 && isMinimizedState.value) {
            scope.launch {
                client.setDisplaySurface(id, null)
                runCatching { surf?.release() }
            }
        } else {
            runCatching { surf?.release() }
        }
    }

    private fun forwardTouch(ev: MotionEvent, viewW: Int, viewH: Int) {
        if (isResizingState.value) {
            touchSlopExceeded = false
            return
        }
        val id = activeDisplayId
        if (id <= 0 || viewW <= 0 || viewH <= 0) return
        val count = ev.pointerCount
        if (count <= 0) return

        val sx = vdWidth.toFloat() / viewW.toFloat()
        val sy = vdHeight.toFloat() / viewH.toFloat()
        val maxX = (vdWidth - 1).coerceAtLeast(0).toFloat()
        val maxY = (vdHeight - 1).coerceAtLeast(0).toFloat()
        val tapSlopPx = TAP_SLOP_DP * context.resources.displayMetrics.density
        val actionMasked = ev.actionMasked

        var pinToDown = false
        when (actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = ev.x
                touchDownY = ev.y
                touchDownTime = ev.downTime
                touchSlopExceeded = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                touchSlopExceeded = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (count == 1 && !touchSlopExceeded) {
                    val dist = hypot(ev.x - touchDownX, ev.y - touchDownY)
                    if (dist < tapSlopPx) {
                        return
                    }
                    touchSlopExceeded = true
                }
            }
            MotionEvent.ACTION_UP -> {
                pinToDown = count == 1 && !touchSlopExceeded
                touchSlopExceeded = false
            }
            MotionEvent.ACTION_CANCEL -> {
                touchSlopExceeded = false
            }
        }

        val props = Array(count) { i ->
            MotionEvent.PointerProperties().also {
                ev.getPointerProperties(i, it)
                if (it.toolType == MotionEvent.TOOL_TYPE_UNKNOWN) {
                    it.toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
        }

        fun normalizeCoords(srcX: Float, srcY: Float, out: MotionEvent.PointerCoords) {
            out.x = (srcX * sx).coerceIn(0f, maxX)
            out.y = (srcY * sy).coerceIn(0f, maxY)
            if (out.pressure <= 0f) out.pressure = 1f
            if (out.size <= 0f) out.size = 0.05f
        }

        val downTime = if (touchDownTime > 0L) touchDownTime else ev.downTime
        val historySize = if (actionMasked == MotionEvent.ACTION_MOVE) ev.historySize else 0

        val mapped = if (historySize > 0) {
            val firstCoords = Array(count) { i ->
                MotionEvent.PointerCoords().also {
                    ev.getHistoricalPointerCoords(i, 0, it)
                    normalizeCoords(it.x, it.y, it)
                }
            }
            val firstTime = ev.getHistoricalEventTime(0).coerceAtLeast(downTime)
            MotionEvent.obtain(
                downTime,
                firstTime,
                ev.action,
                count,
                props,
                firstCoords,
                ev.metaState,
                ev.buttonState,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                0
            ).apply {
                for (h in 1 until historySize) {
                    val hCoords = Array(count) { i ->
                        MotionEvent.PointerCoords().also {
                            ev.getHistoricalPointerCoords(i, h, it)
                            normalizeCoords(it.x, it.y, it)
                        }
                    }
                    addBatch(ev.getHistoricalEventTime(h).coerceAtLeast(downTime), hCoords, ev.metaState)
                }
                val curCoords = Array(count) { i ->
                    MotionEvent.PointerCoords().also {
                        ev.getPointerCoords(i, it)
                        normalizeCoords(it.x, it.y, it)
                    }
                }
                addBatch(ev.eventTime.coerceAtLeast(downTime), curCoords, ev.metaState)
            }
        } else {
            val curCoords = Array(count) { i ->
                MotionEvent.PointerCoords().also {
                    ev.getPointerCoords(i, it)
                    val srcX = if (pinToDown && i == 0) touchDownX else it.x
                    val srcY = if (pinToDown && i == 0) touchDownY else it.y
                    normalizeCoords(srcX, srcY, it)
                }
            }
            MotionEvent.obtain(
                downTime,
                ev.eventTime.coerceAtLeast(downTime),
                ev.action,
                count,
                props,
                curCoords,
                ev.metaState,
                ev.buttonState,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                0
            )
        }

        try {
            client.injectMotionEvent(id, mapped)
        } finally {
            mapped.recycle()
        }
    }

    private fun moveWindowBy(dx: Float, dy: Float) {
        val host = hostView ?: return
        val params = layoutParams ?: return
        val dm = context.resources.displayMetrics
        if (isMinimizedState.value) {
            val bPx = (BUBBLE_SIZE_DP * dm.density).roundToInt()
            bubbleX = (bubbleX + dx.roundToInt()).coerceIn(0, (dm.widthPixels - bPx).coerceAtLeast(0))
            bubbleY = (bubbleY + dy.roundToInt()).coerceIn(0, (dm.heightPixels - bPx).coerceAtLeast(0))
            params.x = bubbleX
            params.y = bubbleY
        } else {
            val minVisible = (48f * dm.density).roundToInt()
            expandedX = (expandedX + dx.roundToInt())
                .coerceIn(-expandedW + minVisible, (dm.widthPixels - minVisible).coerceAtLeast(0))
            expandedY = (expandedY + dy.roundToInt())
                .coerceIn(0, (dm.heightPixels - minVisible).coerceAtLeast(0))
            params.x = expandedX
            params.y = expandedY
        }
        runCatching { windowManager.updateViewLayout(host, params) }
    }

    private fun beginResize() {
        if (isMinimizedState.value) return
        resizeJob?.cancel()
        isResizingState.value = true
    }

    private fun resizeWindowBy(fromLeft: Boolean, dx: Float, dy: Float) {
        if (isMinimizedState.value) return
        val host = hostView ?: return
        val params = layoutParams ?: return
        val dm = context.resources.displayMetrics
        val d = dm.density
        val chromeW = (FRAME_PAD_DP * 2f * d).roundToInt()
        val chromeH = ((HEADER_DP + FOOTER_DP) * d).roundToInt()
        val minContentW = ((MIN_WIN_W_DP * d).roundToInt() - chromeW).coerceAtLeast(160)
        val minContentH = ((MIN_WIN_H_DP * d).roundToInt() - chromeH).coerceAtLeast(minContentW)
        val maxW = (dm.widthPixels * 0.94f).roundToInt().coerceAtLeast(minContentW + chromeW)
        val maxH = (dm.heightPixels * 0.92f).roundToInt().coerceAtLeast(minContentH + chromeH)
        val maxContentW = (maxW - chromeW).coerceAtLeast(minContentW)
        val maxContentH = (maxH - chromeH).coerceAtLeast(minContentH)

        val deltaX = dx.roundToInt()
        val deltaY = dy.roundToInt()

        var nextContentW = ((expandedW - chromeW) + if (fromLeft) -deltaX else deltaX)
            .coerceIn(minContentW, maxContentW)
        var nextContentH = ((expandedH - chromeH) + deltaY)
            .coerceIn(minContentH, maxContentH)

        if (nextContentW > nextContentH) {
            if (deltaY < 0) {
                nextContentW = nextContentH.coerceAtLeast(minContentW)
                nextContentH = nextContentH.coerceAtLeast(nextContentW)
            } else {
                nextContentH = nextContentW.coerceAtMost(maxContentH)
                nextContentW = nextContentW.coerceAtMost(nextContentH)
            }
        }

        val nextW = (nextContentW + chromeW).coerceIn(minContentW + chromeW, maxW)
        val nextH = (nextContentH + chromeH).coerceIn(minContentH + chromeH, maxH)

        if (fromLeft) {
            val appliedDelta = expandedW - nextW
            expandedX = (expandedX + appliedDelta).coerceIn(0, (dm.widthPixels - nextW).coerceAtLeast(0))
        }
        expandedW = nextW
        expandedH = nextH

        params.x = expandedX
        params.y = expandedY
        params.width = expandedW
        params.height = expandedH
        runCatching { windowManager.updateViewLayout(host, params) }
    }

    private fun commitDisplayResize() {
        val id = activeDisplayId
        if (id <= 0) {
            isResizingState.value = false
            return
        }
        updateVirtualDisplayMetrics(expandedW, expandedH)
        val targetW = vdWidth
        val targetH = vdHeight
        val targetDpi = vdDpi
        activeSurfaceTexture?.setDefaultBufferSize(targetW, targetH)
        resizeJob?.cancel()
        resizeJob = scope.launch {
            client.resizeDisplay(id, targetW, targetH, targetDpi)
            delay(RESIZE_UNVEIL_DELAY_MS)
            withContext(Dispatchers.Main) {
                activeSurfaceTexture?.setDefaultBufferSize(targetW, targetH)
                isResizingState.value = false
            }
        }
    }

    private fun setMinimized(minimize: Boolean) {
        if (isMinimizedState.value == minimize) return
        val host = hostView ?: return
        val params = layoutParams ?: return
        val dm = context.resources.displayMetrics
        isMinimizedState.value = minimize
        if (minimize) {
            val bPx = (BUBBLE_SIZE_DP * dm.density).roundToInt()
            bubbleX = bubbleX.coerceIn(0, (dm.widthPixels - bPx).coerceAtLeast(0))
            bubbleY = bubbleY.coerceIn(0, (dm.heightPixels - bPx).coerceAtLeast(0))
            params.x = bubbleX
            params.y = bubbleY
            params.width = bPx
            params.height = bPx
        } else {
            expandedX = expandedX.coerceIn(0, (dm.widthPixels - expandedW).coerceAtLeast(0))
            expandedY = expandedY.coerceIn(0, (dm.heightPixels - expandedH).coerceAtLeast(0))
            params.x = expandedX
            params.y = expandedY
            params.width = expandedW
            params.height = expandedH
        }
        runCatching { windowManager.updateViewLayout(host, params) }
    }

    private fun expandToFullscreen() {
        val pkg = activePackage ?: return
        closeCurrentWindow(shutdownClient = false)
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return
        runCatching { context.startActivity(intent) }
    }

    private fun closeCurrentWindow(shutdownClient: Boolean) {
        launchJob?.cancel()
        launchJob = null
        resizeJob?.cancel()
        resizeJob = null

        val releaseId = activeDisplayId
        activeDisplayId = -1
        displayIdState.intValue = -1
        activePackage = null
        activeComponent = ""
        activeLabel = ""
        isMinimizedState.value = false
        isLoadingState.value = false
        isResizingState.value = false
        touchSlopExceeded = false
        touchDownTime = 0L

        recomposerJob?.cancel()
        recomposerJob = null
        runCatching { recomposer?.cancel() }
        recomposer = null

        hostView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        hostView = null
        layoutParams = null

        activeSurfaceTexture = null
        val surf = activeSurface
        activeSurface = null

        scope.launch {
            if (releaseId > 0) {
                client.releaseDisplay(releaseId)
            }
            runCatching { surf?.release() }
            if (shutdownClient) {
                client.shutdown()
            }
        }
    }
}

private class FreeformTextureView(
    context: Context,
    var onTouchCallback: (MotionEvent, Int, Int) -> Unit
) : TextureView(context) {
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        onTouchCallback(event, width, height)
        return true
    }
}

@Composable
private fun RawScreenDragOverlay(
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit = {},
    onTap: (() -> Unit)? = null
) {
    val startCb by rememberUpdatedState(onDragStart)
    val dragCb by rememberUpdatedState(onDragDelta)
    val endCb by rememberUpdatedState(onDragEnd)
    val tapCb by rememberUpdatedState(onTap)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            View(ctx).apply {
                var lastRawX = 0f
                var lastRawY = 0f
                var startRawX = 0f
                var startRawY = 0f
                var moved = false
                val slopPx = (if (onTap == null) 3f else 8f) * ctx.resources.displayMetrics.density

                setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            startRawX = ev.rawX
                            startRawY = ev.rawY
                            lastRawX = ev.rawX
                            lastRawY = ev.rawY
                            moved = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = ev.rawX - lastRawX
                            val dy = ev.rawY - lastRawY
                            lastRawX = ev.rawX
                            lastRawY = ev.rawY
                            if (!moved && (abs(ev.rawX - startRawX) > slopPx || abs(ev.rawY - startRawY) > slopPx)) {
                                moved = true
                                startCb()
                            }
                            if (moved) {
                                dragCb(dx, dy)
                            }
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (moved) {
                                endCb()
                            } else {
                                tapCb?.invoke()
                            }
                            moved = false
                            true
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            if (moved) endCb()
                            moved = false
                            true
                        }
                        else -> false
                    }
                }
            }
        }
    )
}

@Composable
private fun FreeformFloatingContent(
    packageName: String,
    appLabel: String,
    minimized: Boolean,
    loading: Boolean,
    resizing: Boolean,
    onDragBy: (Float, Float) -> Unit,
    onResizeStart: () -> Unit,
    onResizeBy: (Boolean, Float, Float) -> Unit,
    onResizeFinished: () -> Unit,
    onBackClick: () -> Unit,
    onMinimizeToggle: () -> Unit,
    onFullscreenClick: () -> Unit,
    onCloseClick: () -> Unit,
    onSurfaceAvailable: (SurfaceTexture, Int, Int) -> Unit,
    onSurfaceSizeChanged: (SurfaceTexture) -> Unit,
    onSurfaceDestroyed: () -> Unit,
    onTouchContent: (MotionEvent, Int, Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val appIcon = rememberAppIcon(packageName)

    if (minimized) {
        val bubbleShape = RoundedCornerShape(18.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .shadow(10.dp, bubbleShape)
                .clip(bubbleShape)
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = appLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
            } else {
                Text(
                    text = appLabel.take(1).uppercase(Locale.ROOT),
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface
                )
            }
            RawScreenDragOverlay(
                modifier = Modifier.fillMaxSize(),
                onDragDelta = onDragBy,
                onTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMinimizeToggle()
                }
            )
        }
        return
    }

    val shellShape = RoundedCornerShape(18.dp)
    ComposeSurface(
        modifier = Modifier
            .fillMaxSize()
            .shadow(14.dp, shellShape),
        shape = shellShape,
        color = scheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                        Text(
                            text = appLabel,
                            style = TextStyle(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    RawScreenDragOverlay(
                        modifier = Modifier.fillMaxSize(),
                        onDragDelta = onDragBy
                    )
                }

                HeaderCircleAction(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Kecilkan",
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMinimizeToggle()
                    }
                )
                HeaderCircleAction(
                    icon = Icons.Rounded.OpenInFull,
                    contentDescription = deckLabel("Layar penuh", "Fullscreen"),
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onFullscreenClick()
                    }
                )
                HeaderCircleAction(
                    icon = Icons.Rounded.Close,
                    contentDescription = deckLabel("Tutup", "Close"),
                    containerColor = scheme.errorContainer,
                    contentColor = scheme.onErrorContainer,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCloseClick()
                    }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FreeformTextureView(ctx, onTouchContent).apply {
                            isOpaque = false
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {
                                    onSurfaceAvailable(surface, width, height)
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {
                                    onSurfaceSizeChanged(surface)
                                }

                                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                    onSurfaceDestroyed()
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                            }
                        }
                    },
                    update = { view ->
                        view.onTouchCallback = onTouchContent
                    }
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = resizing && !loading,
                    enter = fadeIn(animationSpec = tween(durationMillis = 80)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 150))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scheme.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon,
                                contentDescription = appLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(scheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = appLabel.take(1).uppercase(Locale.ROOT),
                                    style = TextStyle(
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = scheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scheme.surfaceContainer.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularWavyProgressIndicator(modifier = Modifier.size(30.dp))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CornerResizeHandle(
                    isLeft = true,
                    idleColor = scheme.onSurface.copy(alpha = 0.88f),
                    activeColor = scheme.primary,
                    onStart = onResizeStart,
                    onDrag = { dx, dy -> onResizeBy(true, dx, dy) },
                    onEnd = onResizeFinished
                )

                BottomNavigationBarHandle(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onTapBack = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBackClick()
                    },
                    onSwipeUpDismiss = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCloseClick()
                    }
                )

                CornerResizeHandle(
                    isLeft = false,
                    idleColor = scheme.onSurface.copy(alpha = 0.88f),
                    activeColor = scheme.primary,
                    onStart = onResizeStart,
                    onDrag = { dx, dy -> onResizeBy(false, dx, dy) },
                    onEnd = onResizeFinished
                )
            }
        }
    }
}

@Composable
private fun BottomNavigationBarHandle(
    modifier: Modifier = Modifier,
    onTapBack: () -> Unit,
    onSwipeUpDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val tapCb by rememberUpdatedState(onTapBack)
    val dismissCb by rememberUpdatedState(onSwipeUpDismiss)

    var pullProgress by remember { mutableFloatStateOf(0f) }
    var armedDismiss by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = pullProgress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navPillProgress"
    )
    val pillWidth by animateDpAsState(
        targetValue = if (armedDismiss) 78.dp else (62f + animatedProgress * 12f).dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navPillWidth"
    )
    val pillColor by animateColorAsState(
        targetValue = when {
            armedDismiss -> scheme.error
            pullProgress > 0.12f -> scheme.primary
            else -> scheme.onSurface.copy(alpha = 0.72f)
        },
        animationSpec = tween(durationMillis = 120),
        label = "navPillColor"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(pillWidth)
                .height(4.5.dp)
                .graphicsLayer {
                    translationY = -animatedProgress * 4.dp.toPx()
                }
                .clip(CircleShape)
                .background(pillColor)
        )

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                View(ctx).apply {
                    var startRawX = 0f
                    var startRawY = 0f
                    var moved = false
                    var crossed = false
                    val density = ctx.resources.displayMetrics.density
                    val slopPx = 6f * density
                    val dismissThresholdPx = 38f * density

                    setOnTouchListener { v, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                startRawX = ev.rawX
                                startRawY = ev.rawY
                                moved = false
                                crossed = false
                                pullProgress = 0f
                                armedDismiss = false
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dyUp = (startRawY - ev.rawY).coerceAtLeast(0f)
                                val dxAbs = abs(ev.rawX - startRawX)
                                if (!moved && (dyUp > slopPx || dxAbs > slopPx)) {
                                    moved = true
                                }
                                if (moved) {
                                    val p = (dyUp / dismissThresholdPx).coerceIn(0f, 1f)
                                    pullProgress = p
                                    val isArmed = p >= 1f
                                    if (isArmed != crossed) {
                                        crossed = isArmed
                                        armedDismiss = isArmed
                                        if (isArmed) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                true
                            }
                            MotionEvent.ACTION_UP -> {
                                val dyUp = (startRawY - ev.rawY).coerceAtLeast(0f)
                                val shouldDismiss = dyUp >= dismissThresholdPx
                                pullProgress = 0f
                                armedDismiss = false
                                val wasMoved = moved
                                moved = false
                                crossed = false
                                if (shouldDismiss) {
                                    dismissCb()
                                } else if (!wasMoved) {
                                    tapCb()
                                }
                                true
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                pullProgress = 0f
                                armedDismiss = false
                                moved = false
                                crossed = false
                                true
                            }
                            else -> false
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun HeaderCircleAction(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(19.dp)
            .then(pressScale(source, 0.88f))
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(13.dp)
        )
    }
}

@Composable
private fun CornerResizeHandle(
    isLeft: Boolean,
    idleColor: Color,
    activeColor: Color,
    onStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onEnd: () -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    val arcColor by animateColorAsState(
        targetValue = if (dragging) activeColor else idleColor,
        animationSpec = tween(durationMillis = 120),
        label = "cornerArcColor"
    )

    Box(
        modifier = Modifier
            .width(36.dp)
            .height(24.dp),
        contentAlignment = if (isLeft) Alignment.BottomStart else Alignment.BottomEnd
    ) {
        Canvas(
            modifier = Modifier
                .padding(
                    start = if (isLeft) 5.dp else 0.dp,
                    end = if (isLeft) 0.dp else 5.dp,
                    bottom = 4.dp
                )
                .size(15.dp)
        ) {
            val stroke = 3.4.dp.toPx()
            val pad = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = arcColor,
                startAngle = if (isLeft) 90f else 0f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        RawScreenDragOverlay(
            modifier = Modifier.fillMaxSize(),
            onDragStart = {
                dragging = true
                onStart()
            },
            onDragDelta = onDrag,
            onDragEnd = {
                dragging = false
                onEnd()
            }
        )
    }
}
