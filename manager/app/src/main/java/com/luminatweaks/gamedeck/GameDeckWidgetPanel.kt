@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import kotlin.math.roundToInt

private val READY_DECK_WIDGET_KEYS = listOf(
    "telemetry",
    "profile",
    "music",
    "refresh_rate",
    "charge_hold",
    "fps_monitor",
    "sliders"
)

private const val DRAG_LONG_PRESS_MS = 280L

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
    "fps_monitor" -> DeckWidgetMeta("fps_monitor", "FPS Monitor", Icons.Rounded.Analytics)
    "sliders" -> DeckWidgetMeta("sliders", "Kecerahan & Volume", Icons.Rounded.Tune)
    else -> DeckWidgetMeta(key, key, Icons.Rounded.Widgets)
}

internal fun isDeckWidgetEnabled(state: GameDeckUiState, key: String): Boolean = when (key) {
    "telemetry" -> state.showTelemetryWidget
    "profile" -> state.showProfileWidget
    "music" -> state.showMusicWidget
    "refresh_rate" -> state.showRefreshRateWidget
    "charge_hold" -> state.showChargeHoldWidget
    "fps_monitor" -> state.showFpsMonitorWidget
    "sliders" -> state.showSlidersWidget
    else -> false
}

@Composable
private fun DeckWidgetRealPreview(
    key: String,
    state: GameDeckUiState,
    fillWidth: Boolean = false,
    compactHeight: Dp = 60.dp
) {
    val compactMod = if (fillWidth) Modifier.fillMaxWidth() else Modifier
    when (key) {
        "telemetry" -> DeckCorePreview(state)
        "profile" -> DeckProfilePreview(state)
        "music" -> DeckMusicPreview(state)
        "refresh_rate" -> DeckRefreshPreview(state)
        "charge_hold", "fps_monitor" -> DeckTogglePreview(key, state, compactMod)
        "sliders" -> DeckSlidersPreview(state)
    }
}

private fun widgetCornerDp(key: String, panelInnerWidth: Dp): Dp = when (key) {
    "telemetry", "profile", "refresh_rate", "charge_hold", "fps_monitor", "music", "sliders" -> 22.dp
    else -> 22.dp
}

private fun widgetShape(key: String, panelInnerWidth: Dp): Shape = when (key) {
    "telemetry", "profile", "refresh_rate", "charge_hold", "fps_monitor", "music", "sliders" -> RoundedCornerShape(22.dp)
    else -> RoundedCornerShape(22.dp)
}

private fun fallbackWidgetHeightDp(key: String, panelInnerWidth: Dp): Dp = when (key) {
    "telemetry" -> 132.dp
    "profile" -> 92.dp
    "refresh_rate" -> 88.dp
    "music" -> 88.dp
    "charge_hold", "fps_monitor" -> 54.dp
    "sliders" -> 124.dp
    else -> 60.dp
}

private fun fallbackWidgetWidthDp(key: String): Dp = when (key) {
    "refresh_rate" -> 84.dp
    "charge_hold" -> 92.dp
    "fps_monitor" -> 96.dp
    else -> 120.dp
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

private sealed interface PreviewRow {
    data class Full(val item: PreviewSequenceItem) : PreviewRow
    data class CompactGroup(val items: List<PreviewSequenceItem>) : PreviewRow
}

private fun buildPreviewRows(items: List<PreviewSequenceItem>): List<PreviewRow> {
    val rows = mutableListOf<PreviewRow>()
    val compactBuffer = mutableListOf<PreviewSequenceItem>()
    fun flush() {
        if (compactBuffer.isNotEmpty()) {
            rows.add(PreviewRow.CompactGroup(compactBuffer.toList()))
            compactBuffer.clear()
        }
    }
    for (item in items) {
        if (item.key in COMPACT_PILL_WIDGET_KEYS) {
            compactBuffer.add(item)
        } else {
            flush()
            rows.add(PreviewRow.Full(item))
        }
    }
    flush()
    return rows
}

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
    val pillGapPx = with(density) { 8.dp.toPx() }

    fun itemHeightPxFor(key: String): Float {
        measuredBodySizes[key]?.height?.takeIf { it > 0 }?.let { return it.toFloat() }
        return with(density) { fallbackWidgetHeightDp(key, panelInnerWidthDp).toPx() }
    }

    fun itemWidthPxFor(key: String): Float {
        if (key !in COMPACT_PILL_WIDGET_KEYS) {
            return with(density) { panelInnerWidthDp.toPx() }.coerceAtLeast(1f)
        }
        measuredBodySizes[key]?.width?.takeIf { it > 0 }?.let { return it.toFloat() }
        return with(density) { fallbackWidgetWidthDp(key).toPx() }
    }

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
        val maxW = with(density) { panelInnerWidthDp.toPx() }.coerceAtLeast(1f)
        var curY = top
        val padPx = with(density) { 0.dp.toPx() }
        val pillHeightPx = with(density) { 60.dp.toPx() }
        var i = 0

        while (i < seq.size) {
            val k = seq[i]
            if (k !in COMPACT_PILL_WIDGET_KEYS) {
                val h = itemHeightPxFor(k)
                if (i == safeSlot) {
                    return Offset(left + maxW / 2f, curY + h / 2f)
                }
                curY += h + itemGapPx
                i++
            } else {
                var end = i
                while (end < seq.size && seq[end] in COMPACT_PILL_WIDGET_KEYS) end++
                val count = end - i
                val innerMaxW = (maxW - padPx * 2f).coerceAtLeast(1f)
                val singleRow = isCompactSingleRow(count, panelInnerWidthDp)
                val capsuleH = if (singleRow) {
                    pillHeightPx + padPx * 2f
                } else {
                    pillHeightPx * 2f + pillGapPx + padPx * 2f
                }
                if (safeSlot in i until end) {
                    val localIdx = safeSlot - i
                    if (singleRow) {
                        val slotW = ((innerMaxW - pillGapPx * (count - 1)) / count).coerceAtLeast(1f)
                        val cx = left + padPx + localIdx * (slotW + pillGapPx) + slotW / 2f
                        val cy = curY + padPx + pillHeightPx / 2f
                        return Offset(cx, cy)
                    } else {
                        return Offset(left + maxW / 2f, curY + capsuleH / 2f)
                    }
                }
                curY += capsuleH + itemGapPx
                i = end
            }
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
        val wPx = itemWidthPxFor(hit.key).roundToInt().coerceAtLeast(1)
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

    fun commitWidgetList(nextPlaced: List<String>) {
        if (nextPlaced == localPlacedKeys) return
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

    fun removePlacedKey(key: String) {
        if (activeDrag != null) return
        commitWidgetList(localPlacedKeys.filterNot { it == key })
    }

    fun addTrayKey(key: String) {
        if (activeDrag != null || key in localPlacedKeys) return
        commitWidgetList(localPlacedKeys + key)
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
                            title = deckLabel("Posisi Panel", "Panel Layout"),
                            countText = "${localPlacedKeys.size}/${READY_DECK_WIDGET_KEYS.size}",
                            activeAccent = activeDrag?.panelDropIndex != null
                        )

                        PanelDropPreviewSurface(
                            state = state,
                            placedKeys = localPlacedKeys,
                            activeDrag = activeDrag,
                            panelInnerWidthDp = panelInnerWidthDp,
                            scrollState = panelScrollState,
                            onZoneMeasured = { panelZoneRect = it },
                            onContentMeasured = { panelContentRect = it },
                            onItemRectMeasured = { k, r -> placedItemRects[k] = r },
                            onBodySizeMeasured = { k, s -> measuredBodySizes[k] = s },
                            onRemoveKey = ::removePlacedKey,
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
                            title = deckLabel("Pustaka Widget", "Widget Library"),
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
                            onAddKey = ::addTrayKey,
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
            val shape = widgetShape(drag.key, panelInnerWidthDp)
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
                DeckWidgetRealPreview(
                    key = drag.key,
                    state = state,
                    fillWidth = drag.key in COMPACT_PILL_WIDGET_KEYS,
                    compactHeight = 60.dp
                )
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
                text = "Atur Widget",
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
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
                    contentDescription = "Selesai",
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Selesai",
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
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
    val textColor by animateColorAsState(
        targetValue = when {
            isRemoveHighlight -> scheme.error
            activeAccent -> scheme.primary
            else -> scheme.onSurface
        },
        animationSpec = tween(160),
        label = "colHeaderText"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            isRemoveHighlight -> scheme.errorContainer
            activeAccent -> scheme.primaryContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = tween(160),
        label = "colHeaderBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            isRemoveHighlight -> scheme.onErrorContainer
            activeAccent -> scheme.onPrimaryContainer
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(160),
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
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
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
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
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
    panelInnerWidthDp: Dp,
    scrollState: ScrollState,
    onZoneMeasured: (Rect) -> Unit,
    onContentMeasured: (Rect) -> Unit,
    onItemRectMeasured: (String, Rect) -> Unit,
    onBodySizeMeasured: (String, IntSize) -> Unit,
    onRemoveKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val shellShape = RoundedCornerShape(30.dp)
    val isDraggingOverPanel = activeDrag?.panelDropIndex != null

    val visibleOthers = remember(placedKeys, activeDrag?.key) {
        if (activeDrag != null) placedKeys.filterNot { it == activeDrag.key } else placedKeys
    }
    val dropIndex = activeDrag?.panelDropIndex
    val dragWidthDp = activeDrag?.let { with(density) { it.previewSizePx.width.toDp() } } ?: 0.dp
    val dragHeightDp = activeDrag?.let { with(density) { it.previewSizePx.height.toDp() } } ?: 0.dp
    val dragCornerDp = activeDrag?.let { widgetCornerDp(it.key, panelInnerWidthDp) } ?: 24.dp

    val rows = remember(visibleOthers, dropIndex, activeDrag?.key) {
        val sequence = buildList {
            for (slot in 0..visibleOthers.size) {
                if (dropIndex == slot && activeDrag != null) {
                    add(PreviewSequenceItem(activeDrag.key, isDropSlot = true))
                }
                if (slot < visibleOthers.size) {
                    add(PreviewSequenceItem(visibleOthers[slot], isDropSlot = false))
                }
            }
        }
        buildPreviewRows(sequence)
    }

    Surface(
        modifier = modifier.onGloballyPositioned { onZoneMeasured(it.boundsInWindow()) },
        shape = shellShape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (isDraggingOverPanel) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.28f)
        )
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
                            .clip(RoundedCornerShape(24.dp))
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
                                text = deckLabel("Ketuk + atau geser widget ke sini", "Tap + or drag widgets here"),
                                style = TextStyle(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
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
                        rows.forEach { row ->
                            when (row) {
                                is PreviewRow.Full -> {
                                    if (row.item.isDropSlot) {
                                        DropGuideSlot(
                                            widgetKey = row.item.key,
                                            height = dragHeightDp,
                                            cornerRadius = dragCornerDp,
                                            tintColor = scheme.primary,
                                            isRemove = false
                                        )
                                    } else {
                                        val k = row.item.key
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned { coords ->
                                                    onItemRectMeasured(k, coords.boundsInWindow())
                                                    onBodySizeMeasured(k, coords.size)
                                                }
                                        ) {
                                            DeckWidgetRealPreview(key = k, state = state)
                                            if (activeDrag == null) {
                                                WidgetActionBadge(
                                                    isAdd = false,
                                                    contentDescription = deckLabel("Lepas widget", "Remove widget"),
                                                    onClick = { onRemoveKey(k) },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 6.dp, end = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                is PreviewRow.CompactGroup -> {
                                    CompactPillGroupSurface(count = row.items.size) { singleRow ->
                                        if (singleRow) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(0.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                row.items.forEach { item ->
                                                    if (item.isDropSlot) {
                                                        DropGuideSlot(
                                                            widgetKey = item.key,
                                                            height = 60.dp,
                                                            cornerRadius = 26.dp,
                                                            tintColor = scheme.primary,
                                                            isRemove = false,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    } else {
                                                        val k = item.key
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .onGloballyPositioned { coords ->
                                                                    onItemRectMeasured(k, coords.boundsInWindow())
                                                                    onBodySizeMeasured(k, coords.size)
                                                                }
                                                        ) {
                                                            DeckWidgetRealPreview(
                                                                key = k,
                                                                state = state,
                                                                fillWidth = true,
                                                                compactHeight = 60.dp
                                                            )
                                                            if (activeDrag == null) {
                                                                WidgetActionBadge(
                                                                    isAdd = false,
                                                                    contentDescription = deckLabel("Lepas widget", "Remove widget"),
                                                                    onClick = { onRemoveKey(k) },
                                                                    modifier = Modifier
                                                                        .align(Alignment.TopEnd)
                                                                        .padding(top = 4.dp, end = 4.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            FlowRow(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(0.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                row.items.forEach { item ->
                                                    if (item.isDropSlot) {
                                                        DropGuideSlot(
                                                            widgetKey = item.key,
                                                            height = 60.dp,
                                                            cornerRadius = 26.dp,
                                                            tintColor = scheme.primary,
                                                            isRemove = false,
                                                            modifier = Modifier.width(dragWidthDp)
                                                        )
                                                    } else {
                                                        val k = item.key
                                                        Box(
                                                            modifier = Modifier.onGloballyPositioned { coords ->
                                                                onItemRectMeasured(k, coords.boundsInWindow())
                                                                onBodySizeMeasured(k, coords.size)
                                                            }
                                                        ) {
                                                            DeckWidgetRealPreview(
                                                                key = k,
                                                                state = state,
                                                                fillWidth = false,
                                                                compactHeight = 60.dp
                                                            )
                                                            if (activeDrag == null) {
                                                                WidgetActionBadge(
                                                                    isAdd = false,
                                                                    contentDescription = deckLabel("Lepas widget", "Remove widget"),
                                                                    onClick = { onRemoveKey(k) },
                                                                    modifier = Modifier
                                                                        .align(Alignment.TopEnd)
                                                                        .padding(top = 4.dp, end = 4.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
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
    onAddKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val shellShape = RoundedCornerShape(30.dp)
    val removingOverTray = activeDrag != null && activeDrag.fromPanel && activeDrag.overTray

    val visibleTrayKeys = remember(trayKeys, activeDrag?.key) {
        if (activeDrag != null && !activeDrag.fromPanel) {
            trayKeys.filterNot { it == activeDrag.key }
        } else {
            trayKeys
        }
    }
    val trayRows = remember(visibleTrayKeys) {
        buildPreviewRows(visibleTrayKeys.map { PreviewSequenceItem(it, isDropSlot = false) })
    }

    Surface(
        modifier = modifier.onGloballyPositioned { onZoneMeasured(it.boundsInWindow()) },
        shape = shellShape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (removingOverTray) scheme.error.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.28f)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            if (visibleTrayKeys.isEmpty() && !removingOverTray) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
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
                            style = TextStyle(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = deckLabel("Ketuk − atau geser ke sini untuk melepas", "Tap − or drag here to remove"),
                            style = TextStyle(
                                fontSize = 10.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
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
                        val cDp = widgetCornerDp(activeDrag.key, previewWidthDp)
                        DropGuideSlot(
                            widgetKey = activeDrag.key,
                            height = hDp,
                            cornerRadius = cDp,
                            tintColor = scheme.error,
                            isRemove = true,
                            modifier = if (activeDrag.key in COMPACT_PILL_WIDGET_KEYS) {
                                Modifier.width(with(density) { activeDrag.previewSizePx.width.toDp() })
                            } else {
                                Modifier
                                    .widthIn(max = previewWidthDp)
                                    .fillMaxWidth()
                            }
                        )
                    }

                    trayRows.forEach { row ->
                        when (row) {
                            is PreviewRow.Full -> {
                                val key = row.item.key
                                val meta = remember(key) { deckWidgetMeta(key) }
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = previewWidthDp)
                                        .fillMaxWidth()
                                        .onGloballyPositioned { coords ->
                                            onItemRectMeasured(key, coords.boundsInWindow())
                                        },
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    TrayItemLabel(
                                        title = meta.title,
                                        fillWidth = true,
                                        onAdd = if (activeDrag == null) ({ onAddKey(key) }) else null
                                    )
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
                            is PreviewRow.CompactGroup -> {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    row.items.forEach { item ->
                                        val key = item.key
                                        val meta = remember(key) { deckWidgetMeta(key) }
                                        Column(
                                            modifier = Modifier.onGloballyPositioned { coords ->
                                                onItemRectMeasured(key, coords.boundsInWindow())
                                            },
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            TrayItemLabel(
                                                title = meta.title,
                                                fillWidth = false,
                                                onAdd = if (activeDrag == null) ({ onAddKey(key) }) else null
                                            )
                                            Box(
                                                modifier = Modifier.onGloballyPositioned { coords ->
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
                }
            }
        }
    }
}

@Composable
private fun TrayItemLabel(
    title: String,
    fillWidth: Boolean,
    onAdd: (() -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = title,
            style = TextStyle(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (fillWidth) Modifier.weight(1f) else Modifier
        )
        if (onAdd != null) {
            WidgetActionBadge(
                isAdd = true,
                contentDescription = deckLabel("Tambah widget", "Add widget"),
                onClick = onAdd
            )
        }
    }
}

@Composable
private fun WidgetActionBadge(
    isAdd: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .size(22.dp)
            .then(pressScale(src, 0.88f))
            .clip(CircleShape)
            .clickable(
                interactionSource = src,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            ),
        shape = CircleShape,
        color = if (isAdd) scheme.primary else scheme.errorContainer,
        contentColor = if (isAdd) scheme.onPrimary else scheme.onErrorContainer,
        shadowElevation = 2.dp,
        border = if (isAdd) null else BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.28f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isAdd) Icons.Rounded.Add else Icons.Rounded.Remove,
                contentDescription = contentDescription,
                modifier = Modifier.size(14.dp)
            )
        }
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
    val shape = RoundedCornerShape(cornerRadius)
    val labelText = when {
        isRemove && widgetKey in COMPACT_PILL_WIDGET_KEYS -> "Lepas"
        isRemove -> "Lepas ${meta.title}"
        widgetKey == "refresh_rate" -> "Hz"
        widgetKey == "charge_hold" -> "Hold"
        widgetKey == "fps_monitor" -> "FPS"
        else -> meta.title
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
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = tintColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
