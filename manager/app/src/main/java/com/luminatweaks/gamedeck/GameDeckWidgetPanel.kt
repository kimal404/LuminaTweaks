@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.component.pressScale
import kotlin.math.roundToInt

private val READY_DECK_WIDGET_KEYS = DEFAULT_DASHBOARD_WIDGET_ORDER
private const val DRAG_LONG_PRESS_MS = 280L
private val wpNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private val ResetLayoutIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ResetLayout",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(8.5f, 4.5f)
            lineTo(4f, 9f)
            lineTo(8.5f, 13.5f)
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4.6f, 9f)
            lineTo(14f, 9f)
            curveTo(17.6f, 9f, 19.8f, 11.2f, 19.8f, 14.25f)
            curveTo(19.8f, 17.3f, 17.6f, 19.5f, 14f, 19.5f)
            lineTo(10.2f, 19.5f)
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.3f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(6.15f, 19.5f)
            lineTo(6.25f, 19.5f)
        }
    }.build()
}

internal data class DeckWidgetMeta(
    val key: String,
    val title: String,
    val icon: ImageVector
)

internal fun deckWidgetMeta(key: String): DeckWidgetMeta = when (key) {
    "telemetry" -> DeckWidgetMeta("telemetry", "CPU & GPU", Icons.Rounded.Memory)
    "profile" -> DeckWidgetMeta("profile", "Performa", Icons.Rounded.Bolt)
    "music" -> DeckWidgetMeta("music", "Musik", Icons.Rounded.MusicNote)
    "refresh_rate" -> DeckWidgetMeta("refresh_rate", "Refresh Rate", Icons.Rounded.Speed)
    "charge_hold" -> DeckWidgetMeta("charge_hold", "ChargeHold", Icons.Rounded.BatteryChargingFull)
    "fps_monitor" -> DeckWidgetMeta("fps_monitor", "FPS Monitor", Icons.Rounded.Insights)
    "screen_record" -> DeckWidgetMeta("screen_record", "Rekam layar", Icons.Rounded.Videocam)
    "fps_log" -> DeckWidgetMeta("fps_log", "Rekam FPS", Icons.Rounded.Analytics)
    "sliders" -> DeckWidgetMeta("sliders", "Kecerahan & Volume", Icons.Rounded.Tune)
    else -> DeckWidgetMeta(key, key, Icons.Rounded.Widgets)
}

@Composable
private fun deckWidgetLocalizedTitle(key: String): String = when (key) {
    "telemetry" -> "CPU & GPU"
    "profile" -> deckLabel("Performa", "Performance")
    "music" -> deckLabel("Musik", "Music")
    "refresh_rate" -> "Refresh rate"
    "charge_hold" -> "ChargeHold"
    "fps_monitor" -> "FPS Monitor"
    "screen_record" -> deckLabel("Rekam layar", "Screen record")
    "fps_log" -> deckLabel("Rekam FPS", "Record FPS")
    "sliders" -> deckLabel("Kecerahan & Volume", "Brightness & Volume")
    else -> key
}

internal fun isDeckWidgetEnabled(state: GameDeckUiState, key: String): Boolean = when (key) {
    "telemetry" -> state.showTelemetryWidget
    "profile" -> state.showProfileWidget
    "music" -> state.showMusicWidget
    "refresh_rate" -> state.showRefreshRateWidget
    "charge_hold" -> state.showChargeHoldWidget
    "fps_monitor" -> state.showFpsMonitorWidget
    "screen_record" -> state.showScreenRecordWidget
    "fps_log" -> state.showFpsLogWidget
    "sliders" -> state.showSlidersWidget
    else -> false
}

@Composable
private fun DeckWidgetRealPreview(
    key: String,
    state: GameDeckUiState
) {
    when (key) {
        "telemetry" -> DeckCorePreview(state)
        "profile" -> DeckProfilePreview(state)
        "music" -> DeckMusicPreview(state)
        "refresh_rate" -> DeckRefreshPreview(state)
        "charge_hold", "fps_monitor", "screen_record", "fps_log" -> DeckTogglePreview(key, state)
        "sliders" -> DeckSlidersPreview(state)
    }
}

private fun widgetCornerDp(cornerRadiusDp: Int): Dp =
    cornerRadiusDp.coerceIn(12, 28).dp

private fun widgetShape(cornerRadiusDp: Int): Shape =
    RoundedCornerShape(widgetCornerDp(cornerRadiusDp))

private fun fallbackWidgetHeightDp(key: String): Dp = when (key) {
    "telemetry" -> 132.dp
    "profile" -> 92.dp
    "refresh_rate" -> 88.dp
    "music" -> 88.dp
    "charge_hold", "fps_monitor", "screen_record", "fps_log" -> 64.dp
    "sliders" -> 124.dp
    else -> 60.dp
}

private data class DragHitTarget(
    val key: String,
    val fromPanel: Boolean,
    val hitRectInWindow: Rect
)

private data class ActiveWidgetDrag(
    val key: String,
    val fromPanel: Boolean,
    val pointerInRoot: Offset,
    val grabOffset: Offset,
    val previewSizePx: IntSize,
    val panelDropIndex: Int?,
    val overTray: Boolean
)

private data class PreviewSequenceItem(
    val key: String,
    val isDropSlot: Boolean
)

private fun orderedPlacedReadyKeys(state: GameDeckUiState): List<String> {
    val base = if (state.widgetOrder.isEmpty()) DEFAULT_DASHBOARD_WIDGET_ORDER else state.widgetOrder
    val active = base.filter { it in READY_DECK_WIDGET_KEYS && isDeckWidgetEnabled(state, it) }
    val missing = READY_DECK_WIDGET_KEYS.filter { it !in base && isDeckWidgetEnabled(state, it) }
    return (active + missing).distinct()
}

@Composable
internal fun DeckWidgetEditorPanel(
    state: GameDeckUiState,
    onCommitWidgetLayout: (List<String>, Set<String>) -> Unit,
    onResetWidgets: () -> Unit,
    onClose: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current

    val currentCommit by rememberUpdatedState(onCommitWidgetLayout)
    val currentState by rememberUpdatedState(state)

    var localPlacedKeys by remember { mutableStateOf(orderedPlacedReadyKeys(state)) }
    val trayKeys = remember(localPlacedKeys) {
        READY_DECK_WIDGET_KEYS.filter { it !in localPlacedKeys }
    }

    LaunchedEffect(
        state.widgetOrder,
        state.showTelemetryWidget,
        state.showProfileWidget,
        state.showMusicWidget,
        state.showRefreshRateWidget,
        state.showChargeHoldWidget,
        state.showFpsMonitorWidget,
        state.showScreenRecordWidget,
        state.showFpsLogWidget,
        state.showSlidersWidget
    ) {
        localPlacedKeys = orderedPlacedReadyKeys(state)
    }

    val panelScrollState = rememberScrollState()
    val trayScrollState = rememberScrollState()

    var rootWindowPos by remember { mutableStateOf(Offset.Zero) }
    var panelZoneRect by remember { mutableStateOf(Rect.Zero) }
    var panelContentRect by remember { mutableStateOf(Rect.Zero) }
    var trayZoneRect by remember { mutableStateOf(Rect.Zero) }
    var isLandscapeLayout by remember { mutableStateOf(true) }
    var panelInnerWidthDp by remember { mutableStateOf((DECK_CARD_WIDTH_DP - 24f).dp) }

    val placedItemRects = remember { mutableStateMapOf<String, Rect>() }
    val trayItemRects = remember { mutableStateMapOf<String, Rect>() }
    val measuredBodySizes = remember { mutableStateMapOf<String, IntSize>() }

    var activeDrag by remember { mutableStateOf<ActiveWidgetDrag?>(null) }

    LaunchedEffect(localPlacedKeys, trayKeys) {
        placedItemRects.keys.toList().filter { it !in localPlacedKeys }.forEach { placedItemRects.remove(it) }
        trayItemRects.keys.toList().filter { it !in trayKeys }.forEach { trayItemRects.remove(it) }
    }

    val itemGapPx = with(density) { 10.dp.toPx() }

    fun itemHeightPxFor(key: String): Float {
        measuredBodySizes[key]?.height?.takeIf { it > 0 }?.let { return it.toFloat() }
        return with(density) { fallbackWidgetHeightDp(key).toPx() }
    }

    fun itemWidthPx(): Float =
        with(density) { panelInnerWidthDp.toPx() }.coerceAtLeast(1f)

    fun isOverPanelRegion(pointerInWindow: Offset): Boolean {
        if (panelZoneRect == Rect.Zero || trayZoneRect == Rect.Zero) return false
        return if (isLandscapeLayout) {
            val splitX = (panelZoneRect.right + trayZoneRect.left) / 2f
            pointerInWindow.x <= splitX
        } else {
            val splitY = (panelZoneRect.bottom + trayZoneRect.top) / 2f
            pointerInWindow.y <= splitY
        }
    }

    fun simulateSlotCenter(others: List<String>, insertKey: String, slot: Int): Offset {
        val safeSlot = slot.coerceIn(0, others.size)
        val seq = others.toMutableList().apply { add(safeSlot, insertKey) }
        val left = if (panelContentRect != Rect.Zero) panelContentRect.left else panelZoneRect.left
        val top = (if (panelContentRect != Rect.Zero) panelContentRect.top else panelZoneRect.top) -
            panelScrollState.value.toFloat()
        val maxW = itemWidthPx()
        var curY = top
        for (i in seq.indices) {
            val h = itemHeightPxFor(seq[i])
            if (i == safeSlot) {
                return Offset(left + maxW / 2f, curY + h / 2f)
            }
            curY += h + itemGapPx
        }
        return Offset(left + maxW / 2f, top + itemHeightPxFor(insertKey) / 2f)
    }

    fun computeDropIndex(
        key: String,
        pointerInWindow: Offset,
        grabOffset: Offset,
        previewW: Int,
        previewH: Int
    ): Int {
        val others = localPlacedKeys.filterNot { it == key }
        if (others.isEmpty()) return 0
        val dragCenter = Offset(
            pointerInWindow.x - grabOffset.x + previewW / 2f,
            pointerInWindow.y - grabOffset.y + previewH / 2f
        )
        var bestIdx = 0
        var bestDist = Float.MAX_VALUE
        for (slot in 0..others.size) {
            val center = simulateSlotCenter(others, key, slot)
            val dist = (dragCenter - center).getDistance()
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = slot
            }
        }
        return bestIdx
    }

    fun findHitTarget(posInWindow: Offset): DragHitTarget? {
        val currentPlaced = localPlacedKeys
        if (panelContentRect == Rect.Zero || panelContentRect.contains(posInWindow)) {
            for (k in currentPlaced) {
                val r = placedItemRects[k] ?: continue
                if (r.contains(posInWindow)) {
                    return DragHitTarget(key = k, fromPanel = true, hitRectInWindow = r)
                }
            }
        }
        if (trayZoneRect == Rect.Zero || trayZoneRect.contains(posInWindow)) {
            val currentTray = READY_DECK_WIDGET_KEYS.filter { it !in currentPlaced }
            for (k in currentTray) {
                val r = trayItemRects[k] ?: continue
                if (r.contains(posInWindow)) {
                    return DragHitTarget(key = k, fromPanel = false, hitRectInWindow = r)
                }
            }
        }
        return null
    }

    fun startDrag(hit: DragHitTarget, downInRoot: Offset, currentInRoot: Offset) {
        val hPx = itemHeightPxFor(hit.key).roundToInt().coerceAtLeast(1)
        val wPx = itemWidthPx().roundToInt().coerceAtLeast(1)
        val downInWindow = downInRoot + rootWindowPos
        val currentInWindow = currentInRoot + rootWindowPos
        val fracX = ((downInWindow.x - hit.hitRectInWindow.left) / hit.hitRectInWindow.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val fracY = ((downInWindow.y - hit.hitRectInWindow.top) / hit.hitRectInWindow.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val grab = Offset(wPx * fracX, hPx * fracY)
        val overPanel = isOverPanelRegion(currentInWindow)
        activeDrag = ActiveWidgetDrag(
            key = hit.key,
            fromPanel = hit.fromPanel,
            pointerInRoot = currentInRoot,
            grabOffset = grab,
            previewSizePx = IntSize(wPx, hPx),
            panelDropIndex = if (overPanel) computeDropIndex(hit.key, currentInWindow, grab, wPx, hPx) else null,
            overTray = !overPanel
        )
    }

    fun updateDrag(currentInRoot: Offset) {
        val cur = activeDrag ?: return
        val currentInWindow = currentInRoot + rootWindowPos
        val overPanel = isOverPanelRegion(currentInWindow)
        val nextDrop = if (overPanel) {
            computeDropIndex(
                cur.key,
                currentInWindow,
                cur.grabOffset,
                cur.previewSizePx.width,
                cur.previewSizePx.height
            )
        } else {
            null
        }
        if (nextDrop != cur.panelDropIndex && nextDrop != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        activeDrag = cur.copy(
            pointerInRoot = currentInRoot,
            panelDropIndex = nextDrop,
            overTray = !overPanel
        )
    }

    fun commitActiveDrag() {
        val cur = activeDrag ?: return
        activeDrag = null
        val others = localPlacedKeys.filterNot { it == cur.key }
        val nextPlaced = when {
            cur.panelDropIndex != null -> {
                val target = cur.panelDropIndex.coerceIn(0, others.size)
                others.toMutableList().apply { add(target, cur.key) }
            }
            cur.overTray -> others
            else -> return
        }
        if (nextPlaced != localPlacedKeys) {
            localPlacedKeys = nextPlaced
            val baseOrder = if (currentState.widgetOrder.isEmpty()) {
                DEFAULT_DASHBOARD_WIDGET_ORDER
            } else {
                currentState.widgetOrder
            }
            val newOrder = nextPlaced + baseOrder.filterNot { it in nextPlaced }
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentCommit(newOrder, nextPlaced.toSet())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootWindowPos = it.positionInWindow() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    val downPos = down.position
                    val hit = findHitTarget(downPos + rootWindowPos) ?: return@awaitEachGesture
                    val pointerId = down.id
                    val slop = viewConfig.touchSlop
                    var lastPos = downPos
                    var aborted = false

                    val timedOut = withTimeoutOrNull(DRAG_LONG_PRESS_MS) {
                        while (!aborted) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId }
                            if (change == null || !change.pressed) {
                                aborted = true
                            } else {
                                lastPos = change.position
                                if ((lastPos - downPos).getDistance() > slop) {
                                    aborted = true
                                }
                            }
                        }
                    } == null

                    if (!timedOut || aborted) return@awaitEachGesture

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    startDrag(hit, downPos, lastPos)
                    var lastDragPos = lastPos

                    try {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                commitActiveDrag()
                                break
                            }
                            val curPos = change.position
                            change.consume()
                            if (curPos != lastDragPos) {
                                lastDragPos = curPos
                                updateDrag(curPos)
                            }
                        }
                    } finally {
                        if (activeDrag != null) {
                            activeDrag = null
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorTopBar(
                onReset = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    localPlacedKeys = READY_DECK_WIDGET_KEYS
                    onResetWidgets()
                },
                onClose = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClose()
                }
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isLandscape = maxWidth >= maxHeight
                isLandscapeLayout = isLandscape
                val colGap = 12.dp
                val panelWidth = if (isLandscape) {
                    minOf(DECK_CARD_WIDTH_DP.dp, (maxWidth - colGap) * 0.50f)
                } else {
                    maxWidth
                }
                panelInnerWidthDp = (panelWidth - 24.dp).coerceAtLeast(220.dp)

                val panelColumnNode: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ColumnSectionHeader(
                            title = deckLabel("Posisi panel", "Panel layout"),
                            countText = "${localPlacedKeys.size}/${READY_DECK_WIDGET_KEYS.size}",
                            activeAccent = activeDrag?.panelDropIndex != null
                        )

                        PanelDropPreviewSurface(
                            state = state,
                            placedKeys = localPlacedKeys,
                            activeDrag = activeDrag,
                            scrollState = panelScrollState,
                            onZoneMeasured = { panelZoneRect = it },
                            onContentMeasured = { panelContentRect = it },
                            onItemRectMeasured = { k, r -> placedItemRects[k] = r },
                            onBodySizeMeasured = { k, s -> measuredBodySizes[k] = s },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }

                val trayColumnNode: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ColumnSectionHeader(
                            title = deckLabel("Widget", "Widgets"),
                            activeAccent = activeDrag?.let { it.fromPanel && it.overTray } == true,
                            isRemoveHighlight = activeDrag?.let { it.fromPanel && it.overTray } == true
                        )

                        WidgetTraySurface(
                            state = state,
                            trayKeys = trayKeys,
                            activeDrag = activeDrag,
                            previewWidthDp = panelInnerWidthDp,
                            scrollState = trayScrollState,
                            onZoneMeasured = { trayZoneRect = it },
                            onItemRectMeasured = { k, r -> trayItemRects[k] = r },
                            onBodySizeMeasured = { k, s -> measuredBodySizes[k] = s },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(colGap)
                    ) {
                        panelColumnNode(
                            Modifier
                                .width(panelWidth)
                                .fillMaxHeight()
                        )
                        trayColumnNode(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(colGap)
                    ) {
                        panelColumnNode(
                            Modifier
                                .fillMaxWidth()
                                .weight(0.56f)
                        )
                        trayColumnNode(
                            Modifier
                                .fillMaxWidth()
                                .weight(0.44f)
                        )
                    }
                }
            }
        }

        val drag = activeDrag
        if (drag != null) {
            val previewW = with(density) { drag.previewSizePx.width.toDp() }
            val previewH = with(density) { drag.previewSizePx.height.toDp() }
            val shape = widgetShape(state.cornerRadiusDp)
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (drag.pointerInRoot.x - drag.grabOffset.x).roundToInt(),
                            (drag.pointerInRoot.y - drag.grabOffset.y).roundToInt()
                        )
                    }
                    .width(previewW)
                    .height(previewH)
                    .graphicsLayer {
                        val s = if (drag.fromPanel && drag.overTray) 0.92f else 1.03f
                        scaleX = s
                        scaleY = s
                        alpha = if (drag.fromPanel && drag.overTray) 0.80f else 0.96f
                    }
                    .shadow(16.dp, shape)
                    .clip(shape)
            ) {
                DeckWidgetRealPreview(key = drag.key, state = state)
            }
        }
    }
}

@Composable
private fun EditorTopBar(
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val resetSource = remember { MutableInteractionSource() }
    val doneSource = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        color = scheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(15.dp)
                )
            }

            Text(
                text = deckLabel("Atur widget", "Edit widgets"),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = wpNoFontPadding
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .then(pressScale(resetSource, 0.90f))
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest)
                    .semantics { role = Role.Button }
                    .clickable(
                        interactionSource = resetSource,
                        indication = null,
                        onClick = onReset
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ResetLayoutIcon,
                    contentDescription = "Reset",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }

            Row(
                modifier = Modifier
                    .height(30.dp)
                    .then(pressScale(doneSource, 0.92f))
                    .clip(CircleShape)
                    .background(scheme.primary)
                    .semantics { role = Role.Button }
                    .clickable(
                        interactionSource = doneSource,
                        indication = null,
                        onClick = onClose
                    )
                    .padding(horizontal = 12.dp),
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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = wpNoFontPadding
                    ),
                    color = scheme.onPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun ColumnSectionHeader(
    title: String,
    countText: String? = null,
    activeAccent: Boolean,
    isRemoveHighlight: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val textColor by animateColorAsState(
        targetValue = when {
            isRemoveHighlight -> scheme.error
            activeAccent -> scheme.primary
            else -> scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "colHeaderText"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            isRemoveHighlight -> scheme.errorContainer
            activeAccent -> scheme.primaryContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "colHeaderBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            isRemoveHighlight -> scheme.onErrorContainer
            activeAccent -> scheme.onPrimaryContainer
            else -> scheme.onSurfaceVariant
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "colHeaderBadgeFg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                platformStyle = wpNoFontPadding
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
        if (countText != null) {
            Surface(
                shape = CircleShape,
                color = badgeBg
            ) {
                Text(
                    text = countText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = wpNoFontPadding
                    ),
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun PanelDropPreviewSurface(
    state: GameDeckUiState,
    placedKeys: List<String>,
    activeDrag: ActiveWidgetDrag?,
    scrollState: ScrollState,
    onZoneMeasured: (Rect) -> Unit,
    onContentMeasured: (Rect) -> Unit,
    onItemRectMeasured: (String, Rect) -> Unit,
    onBodySizeMeasured: (String, IntSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val shellShape = RoundedCornerShape((state.cornerRadiusDp + 6).coerceIn(18, 34).dp)
    val isDraggingOverPanel = activeDrag?.panelDropIndex != null

    val visibleOthers = remember(placedKeys, activeDrag?.key) {
        if (activeDrag != null) placedKeys.filterNot { it == activeDrag.key } else placedKeys
    }
    val dropIndex = activeDrag?.panelDropIndex
    val dragHeightDp = activeDrag?.let { with(density) { it.previewSizePx.height.toDp() } } ?: 0.dp
    val dragCornerDp = widgetCornerDp(state.cornerRadiusDp)

    val sequence = remember(visibleOthers, dropIndex, activeDrag?.key) {
        buildList {
            for (slot in 0..visibleOthers.size) {
                if (dropIndex == slot && activeDrag != null) {
                    add(PreviewSequenceItem(activeDrag.key, isDropSlot = true))
                }
                if (slot < visibleOthers.size) {
                    add(PreviewSequenceItem(visibleOthers[slot], isDropSlot = false))
                }
            }
        }
    }

    Box(
        modifier = modifier
            .clip(shellShape)
            .background(scheme.surfaceContainerLow)
            .onGloballyPositioned { onZoneMeasured(it.boundsInWindow()) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { onContentMeasured(it.boundsInWindow()) }
            ) {
                if (isDraggingOverPanel) {
                    PanelAlignmentGuides(
                        color = scheme.primary.copy(alpha = 0.28f),
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (visibleOthers.isEmpty() && dropIndex == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(widgetCornerDp(state.cornerRadiusDp)))
                            .background(scheme.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Widgets,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = deckLabel("Geser widget ke sini", "Drag widgets here"),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    platformStyle = wpNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState, enabled = activeDrag == null),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        sequence.forEach { item ->
                            if (item.isDropSlot) {
                                DropGuideSlot(
                                    widgetKey = item.key,
                                    height = dragHeightDp,
                                    cornerRadius = dragCornerDp,
                                    tintColor = scheme.primary,
                                    isRemove = false
                                )
                            } else {
                                val k = item.key
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { coords ->
                                            onItemRectMeasured(k, coords.boundsInWindow())
                                            onBodySizeMeasured(k, coords.size)
                                        }
                                ) {
                                    DeckWidgetRealPreview(key = k, state = state)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTraySurface(
    state: GameDeckUiState,
    trayKeys: List<String>,
    activeDrag: ActiveWidgetDrag?,
    previewWidthDp: Dp,
    scrollState: ScrollState,
    onZoneMeasured: (Rect) -> Unit,
    onItemRectMeasured: (String, Rect) -> Unit,
    onBodySizeMeasured: (String, IntSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val shellShape = RoundedCornerShape((state.cornerRadiusDp + 6).coerceIn(18, 34).dp)
    val removingOverTray = activeDrag != null && activeDrag.fromPanel && activeDrag.overTray

    val visibleTrayKeys = remember(trayKeys, activeDrag?.key) {
        if (activeDrag != null && !activeDrag.fromPanel) {
            trayKeys.filterNot { it == activeDrag.key }
        } else {
            trayKeys
        }
    }

    Box(
        modifier = modifier
            .clip(shellShape)
            .background(scheme.surfaceContainerLow)
            .onGloballyPositioned { onZoneMeasured(it.boundsInWindow()) }
            .padding(12.dp)
    ) {
        if (visibleTrayKeys.isEmpty() && !removingOverTray) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(widgetCornerDp(state.cornerRadiusDp)))
                    .background(scheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = deckLabel("Semua widget terpasang", "All widgets placed"),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = wpNoFontPadding
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = deckLabel(
                            "Tahan lalu geser item dari panel ke sini untuk melepas",
                            "Hold and drag an item here to remove it"
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(platformStyle = wpNoFontPadding),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState, enabled = activeDrag == null),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (removingOverTray && activeDrag != null) {
                    val hDp = with(density) { activeDrag.previewSizePx.height.toDp() }
                    val cDp = widgetCornerDp(state.cornerRadiusDp)
                    DropGuideSlot(
                        widgetKey = activeDrag.key,
                        height = hDp,
                        cornerRadius = cDp,
                        tintColor = scheme.error,
                        isRemove = true,
                        modifier = Modifier
                            .widthIn(max = previewWidthDp)
                            .fillMaxWidth()
                    )
                }

                visibleTrayKeys.forEach { key ->
                    val title = deckWidgetLocalizedTitle(key)
                    Column(
                        modifier = Modifier
                            .widthIn(max = previewWidthDp)
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                onItemRectMeasured(key, coords.boundsInWindow())
                            },
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        TrayItemLabel(title = title)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    onBodySizeMeasured(key, coords.size)
                                }
                        ) {
                            DeckWidgetRealPreview(key = key, state = state)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrayItemLabel(title: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = wpNoFontPadding
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PanelAlignmentGuides(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()), 0f)
        val w = 1.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(0f, size.height),
            strokeWidth = w,
            pathEffect = dash
        )
        drawLine(
            color = color,
            start = Offset(size.width, 0f),
            end = Offset(size.width, size.height),
            strokeWidth = w,
            pathEffect = dash
        )
        drawLine(
            color = color.copy(alpha = color.alpha * 0.6f),
            start = Offset(size.width / 2f, 0f),
            end = Offset(size.width / 2f, size.height),
            strokeWidth = w,
            pathEffect = dash
        )
    }
}

@Composable
private fun DropGuideSlot(
    widgetKey: String,
    height: Dp,
    cornerRadius: Dp,
    tintColor: Color,
    isRemove: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    val meta = remember(widgetKey) { deckWidgetMeta(widgetKey) }
    val title = deckWidgetLocalizedTitle(widgetKey)
    val shape = RoundedCornerShape(cornerRadius)
    val labelText = when {
        isRemove -> deckLabel("Lepas $title", "Remove $title")
        widgetKey == "refresh_rate" -> "Hz"
        widgetKey == "charge_hold" -> "Hold"
        widgetKey == "fps_monitor" -> "FPS"
        else -> title
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(tintColor.copy(alpha = 0.11f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.dp.toPx()
            val inset = strokePx / 2f
            val r = (cornerRadius.toPx() - inset).coerceAtLeast(4.dp.toPx())
            val dash = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 6.dp.toPx()), 0f)
            drawRoundRect(
                color = tintColor.copy(alpha = 0.88f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = strokePx, pathEffect = dash)
            )
            val tickLen = 10.dp.toPx()
            val guideColor = tintColor.copy(alpha = 0.55f)
            val midY = size.height / 2f
            drawLine(
                color = guideColor,
                start = Offset(0f, midY),
                end = Offset(tickLen, midY),
                strokeWidth = 1.5.dp.toPx()
            )
            drawLine(
                color = guideColor,
                start = Offset(size.width - tickLen, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.5.dp.toPx()
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isRemove) Icons.Rounded.DeleteOutline else meta.icon,
                contentDescription = null,
                tint = tintColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = wpNoFontPadding
                ),
                color = tintColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
