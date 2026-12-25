/*
 * Copyright (C) 2026 kimal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)

package com.luminatweaks.ui.screen

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.component.rememberSliderHaptics
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticEngine
import com.luminatweaks.ui.theme.LuminaHapticPulse
import com.luminatweaks.util.TempSensorSource
import com.luminatweaks.util.ThermalSensorReader
import com.luminatweaks.util.formatOverlayProfileName
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class FpsOverlayLayoutStyle(
    val key: String,
    val labelId: String,
    val labelEn: String
) {
    PILLS("pills", "Kapsul", "Pills"),
    COMPACT("compact", "Ringkas", "Strip"),
    STACKED("stacked", "Vertikal", "Vertical");

    companion object {
        fun fromKey(key: String?): FpsOverlayLayoutStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: PILLS
    }
}

data class FloatingFpsConfig(
    val enabled: Boolean = false,
    val autoGame: Boolean = true,
    val showFps: Boolean = true,
    val showCpuLoad: Boolean = false,
    val showCpuCluster: Boolean = false,
    val showGpuLoad: Boolean = false,
    val showTemp: Boolean = false,
    val tempSource: TempSensorSource = TempSensorSource.OFF,
    val showRam: Boolean = false,
    val showProfile: Boolean = false,
    val layoutStyle: FpsOverlayLayoutStyle = FpsOverlayLayoutStyle.PILLS,
    val scale: Float = 1.0f,
    val bgAlpha: Float = 0.88f,
    val intervalMs: Int = 250
) {
    val activeModuleCount: Int
        get() = listOf(
            showFps,
            showCpuLoad,
            showCpuCluster,
            showGpuLoad,
            showTemp && tempSource != TempSensorSource.OFF,
            showRam,
            showProfile
        ).count { it }

    fun restoredDefaults(): FloatingFpsConfig = copy(
        showFps = true,
        showCpuLoad = false,
        showCpuCluster = false,
        showGpuLoad = false,
        showTemp = false,
        tempSource = TempSensorSource.OFF,
        showRam = false,
        showProfile = false,
        layoutStyle = FpsOverlayLayoutStyle.PILLS,
        scale = 1.0f,
        bgAlpha = 0.88f,
        intervalMs = 250
    )
}

object FloatingFpsPrefs {
    private const val PREF_NAME = "floating_fps_prefs"

    fun load(context: Context): FloatingFpsConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val rawShowTemp = sp.getBoolean("show_temp", false)
        val rawSource = sp.getString("temp_source", null)
        val tempSource = if (rawSource != null) {
            TempSensorSource.fromKey(rawSource)
        } else if (rawShowTemp) {
            TempSensorSource.BATTERY
        } else {
            TempSensorSource.OFF
        }
        val rawShowFps = sp.getBoolean("show_fps", true)
        val rawCpuLoad = sp.getBoolean("show_cpu_load", false)
        val rawCpuClock = sp.getBoolean("show_cpu_cluster", false)
        val rawGpuLoad = sp.getBoolean("show_gpu_load", false)
        val rawTempActive = tempSource != TempSensorSource.OFF
        val rawRam = sp.getBoolean("show_ram", false)
        val rawProfile = sp.getBoolean("show_profile", false)
        val hasAny = rawShowFps || rawCpuLoad || rawCpuClock || rawGpuLoad || rawTempActive || rawRam || rawProfile
        return FloatingFpsConfig(
            enabled = sp.getBoolean("enabled", false),
            autoGame = sp.getBoolean("auto_game", true),
            showFps = rawShowFps || !hasAny,
            showCpuLoad = rawCpuLoad,
            showCpuCluster = rawCpuClock,
            showGpuLoad = rawGpuLoad,
            showTemp = rawTempActive,
            tempSource = tempSource,
            showRam = rawRam,
            showProfile = rawProfile,
            layoutStyle = FpsOverlayLayoutStyle.fromKey(sp.getString("layout_style", null)),
            scale = sp.getFloat("scale", 1.0f).coerceIn(0.8f, 1.3f),
            bgAlpha = sp.getFloat("bg_alpha", 0.88f).coerceIn(0.25f, 1.0f),
            intervalMs = 250
        )
    }

    fun save(context: Context, config: FloatingFpsConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", config.enabled)
            .putBoolean("auto_game", config.autoGame)
            .putBoolean("show_fps", config.showFps)
            .putBoolean("show_cpu_load", config.showCpuLoad)
            .putBoolean("show_cpu_cluster", config.showCpuCluster)
            .putBoolean("show_gpu_load", config.showGpuLoad)
            .putBoolean("show_temp", config.tempSource != TempSensorSource.OFF)
            .putString("temp_source", config.tempSource.key)
            .putBoolean("show_ram", config.showRam)
            .putBoolean("show_profile", config.showProfile)
            .putString("layout_style", config.layoutStyle.key)
            .putFloat("scale", config.scale)
            .putFloat("bg_alpha", config.bgAlpha)
            .putInt("interval_ms", 250)
            .apply()
    }

    fun loadPosition(context: Context): Pair<Int, Int>? {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (!sp.contains("pos_x") || !sp.contains("pos_y")) return null
        return sp.getInt("pos_x", 0) to sp.getInt("pos_y", 0)
    }

    fun savePosition(context: Context, x: Int, y: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putInt("pos_x", x)
            .putInt("pos_y", y)
            .apply()
    }
}

private data class SimulatedFpsTelemetry(
    val fps: Int = 120,
    val targetHz: Int = 120,
    val cpuLoadLabel: String = "42%",
    val cpuClusterLabel: String = "3.3GHz",
    val gpuLoadLabel: String = "58%",
    val tempLabel: String = "38.1°C",
    val ramLabel: String = "54%",
    val profileLabel: String = "Perf"
)

@Composable
private fun rememberSimulatedFpsTelemetry(
    targetHz: Int,
    active: Boolean = true
): SimulatedFpsTelemetry {
    val safeTarget = targetHz.coerceAtLeast(60)
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(active, safeTarget) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            delay(320L)
            tick += 1
        }
    }

    val pattern = intArrayOf(0, 0, -1, 0, 0, -2, 0, 0, -1, 0, 0, 0)
    val delta = pattern[tick % pattern.size]
    val currentFps = (safeTarget + delta).coerceIn(1, safeTarget)
    return SimulatedFpsTelemetry(
        fps = currentFps,
        targetHz = safeTarget,
        cpuLoadLabel = "${40 + (tick % 6)}%",
        gpuLoadLabel = "${55 + (tick % 7)}%"
    )
}

private fun shortTempTag(source: TempSensorSource): String {
    val raw = source.shortLabel.trim()
    return when {
        raw.isEmpty() -> "TMP"
        raw.equals("SKIN", ignoreCase = true) -> "BODY"
        raw.equals("CPU", ignoreCase = true) -> "CPU°"
        raw.equals("GPU", ignoreCase = true) -> "GPU°"
        else -> raw.uppercase(Locale.ROOT)
    }
}

private data class PreviewMetricEntry(
    val label: String,
    val shortLabel: String,
    val stackLabel: String,
    val value: String
)

private fun splitBalancedRowIndices(widths: IntArray, maxW: Int, gap: Int): List<List<Int>> {
    val count = widths.size
    if (count == 0) return emptyList()

    fun rangeWidth(start: Int, endExclusive: Int): Int {
        var total = 0
        for (i in start until endExclusive) {
            total += widths[i]
            if (i > start) total += gap
        }
        return total
    }

    if (count == 1 || maxW <= 0 || rangeWidth(0, count) <= maxW) {
        return listOf((0 until count).toList())
    }

    var bestSplit = 1
    var bestMax = Int.MAX_VALUE
    for (split in 1 until count) {
        val mw = maxOf(rangeWidth(0, split), rangeWidth(split, count))
        if (mw < bestMax) {
            bestMax = mw
            bestSplit = split
        }
    }
    if (bestMax <= maxW) {
        return listOf(
            (0 until bestSplit).toList(),
            (bestSplit until count).toList()
        )
    }

    val wrapped = ArrayList<List<Int>>()
    var current = ArrayList<Int>()
    var currentW = 0
    for (i in 0 until count) {
        val needed = if (current.isEmpty()) widths[i] else gap + widths[i]
        if (current.isNotEmpty() && currentW + needed > maxW) {
            wrapped.add(current)
            current = ArrayList()
            current.add(i)
            currentW = widths[i]
        } else {
            current.add(i)
            currentW += needed
        }
    }
    if (current.isNotEmpty()) wrapped.add(current)
    return wrapped
}

@Composable
internal fun FpsPreviewScaledHost(
    scale: Float,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val safeScale = scale.coerceIn(0.8f, 1.3f)
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val child = measurables.firstOrNull() ?: return@Layout layout(0, 0) {}
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val childConstraints = if (singleLine || maxW == Int.MAX_VALUE) {
            Constraints(minWidth = 0, maxWidth = Constraints.Infinity, minHeight = 0, maxHeight = Constraints.Infinity)
        } else {
            Constraints(
                minWidth = 0,
                maxWidth = (maxW / safeScale).roundToInt().coerceAtLeast(1),
                minHeight = 0,
                maxHeight = Constraints.Infinity
            )
        }
        val placeable = child.measure(childConstraints)
        val effectiveScale = if (maxW < Int.MAX_VALUE && placeable.width * safeScale > maxW) {
            (maxW.toFloat() / placeable.width.coerceAtLeast(1)).coerceIn(0.35f, safeScale)
        } else {
            safeScale
        }
        val outW = (placeable.width * effectiveScale).roundToInt().coerceIn(0, maxW)
        val outH = (placeable.height * effectiveScale).roundToInt().coerceAtLeast(1)
        layout(outW, outH) {
            placeable.placeWithLayer(0, 0) {
                scaleX = effectiveScale
                scaleY = effectiveScale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

@Composable
private fun FloatingPillsFlowLayout(
    pillHeight: Dp,
    horizontalSpacing: Dp,
    verticalSpacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(0, 0) {}
        }
        val hGap = horizontalSpacing.roundToPx()
        val vGap = verticalSpacing.roundToPx()
        val hPx = pillHeight.roundToPx()
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val naturalWidths = IntArray(measurables.size) { i ->
            measurables[i].maxIntrinsicWidth(hPx).coerceAtLeast(1)
        }
        val rows = splitBalancedRowIndices(naturalWidths, maxW, hGap)
        val rawContentW = rows.maxOf { idxs ->
            idxs.sumOf { naturalWidths[it] } + hGap * (idxs.size - 1).coerceAtLeast(0)
        }
        val contentW = rawContentW.coerceIn(constraints.minWidth, maxW)

        val placedRows: List<List<Placeable>> = rows.map { idxs ->
            idxs.map { i ->
                measurables[i].measure(Constraints.fixed(naturalWidths[i], hPx))
            }
        }

        val totalH = placedRows.size * hPx + (placedRows.size - 1).coerceAtLeast(0) * vGap
        layout(contentW, totalH.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            placedRows.forEach { row ->
                val rw = row.sumOf { it.width } + hGap * (row.size - 1).coerceAtLeast(0)
                var x = (contentW - rw) / 2
                row.forEach { p ->
                    p.placeRelative(x, y)
                    x += p.width + hGap
                }
                y += hPx + vGap
            }
        }
    }
}

@Composable
private fun VerticalHudCardLayout(
    header: @Composable () -> Unit,
    divider: @Composable () -> Unit,
    rows: List<Pair<String, String>>,
    hasHeader: Boolean,
    labelColor: Color,
    valueColor: Color,
    noPad: PlatformTextStyle,
    minWidth: Dp,
    rowSpacing: Dp,
    modifier: Modifier = Modifier
) {
    val hasDetails = rows.isNotEmpty()
    Layout(
        content = {
            if (hasHeader) header() else Box(Modifier.size(0.dp))
            if (hasHeader && hasDetails) divider() else Box(Modifier.size(0.dp))
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = noPad
                        ),
                        color = labelColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = noPad
                        ),
                        color = valueColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(start = 14.dp)
                            .alignByBaseline()
                    )
                }
            }
        },
        modifier = modifier
    ) { measurables, constraints ->
        val minWPx = minWidth.roundToPx()
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val headerNatW = if (hasHeader) measurables[0].maxIntrinsicWidth(Constraints.Infinity) else 0
        val rowNatWidths = IntArray(rows.size) { i ->
            measurables[2 + i].maxIntrinsicWidth(Constraints.Infinity)
        }
        val maxRowNatW = rowNatWidths.maxOrNull() ?: 0
        val cardW = maxOf(minWPx, headerNatW, maxRowNatW).coerceIn(constraints.minWidth, maxW)

        val headerPlaceable = if (hasHeader) {
            measurables[0].measure(Constraints.fixedWidth(cardW))
        } else {
            null
        }
        val divPlaceable = if (hasHeader && hasDetails) {
            measurables[1].measure(Constraints.fixedWidth(cardW))
        } else {
            null
        }
        val rowPlaceables = Array(rows.size) { i ->
            measurables[2 + i].measure(Constraints.fixedWidth(cardW))
        }

        val headerGap = 5.dp.roundToPx()
        val rGap = rowSpacing.roundToPx()
        var totalH = 0
        headerPlaceable?.let { totalH += it.height }
        divPlaceable?.let { totalH += headerGap + it.height + headerGap }
        rowPlaceables.forEachIndexed { i, p ->
            if (i > 0) totalH += rGap
            totalH += p.height
        }

        layout(cardW, totalH.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            headerPlaceable?.let {
                it.placeRelative(0, y)
                y += it.height
            }
            divPlaceable?.let {
                y += headerGap
                it.placeRelative(0, y)
                y += it.height + headerGap
            }
            rowPlaceables.forEachIndexed { i, p ->
                if (i > 0) y += rGap
                p.placeRelative(0, y)
                y += p.height
            }
        }
    }
}

@Composable
internal fun FpsOverlayStyledPreview(
    config: FloatingFpsConfig,
    fpsValue: Int,
    cpuLoadLabel: String,
    cpuClockLabel: String,
    gpuLoadLabel: String,
    tempLabel: String,
    ramLabel: String,
    profileLabel: String
) {
    val scheme = MaterialTheme.colorScheme
    val outerAlpha = config.bgAlpha.coerceIn(0.25f, 1.0f)
    val fpsPillBg = scheme.primaryContainer.copy(alpha = outerAlpha)
    val neutralPillBg = scheme.surfaceContainerHighest.copy(alpha = outerAlpha)
    val valueFg = scheme.onSurface
    val mutedFg = scheme.onSurface.copy(alpha = 0.64f)
    val dotColor = scheme.onSurface.copy(alpha = 0.38f)
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val formattedProfile = formatOverlayProfileName(profileLabel)

    val secondaryItems = remember(
        config.showCpuLoad,
        config.showCpuCluster,
        config.showGpuLoad,
        config.showTemp,
        config.tempSource,
        config.showRam,
        cpuLoadLabel,
        cpuClockLabel,
        gpuLoadLabel,
        tempLabel,
        ramLabel
    ) {
        buildList {
            if (config.showCpuLoad) add(PreviewMetricEntry("CPU", "C", "CPU", cpuLoadLabel))
            if (config.showCpuCluster) add(PreviewMetricEntry("", "", "Clock", cpuClockLabel))
            if (config.showGpuLoad) add(PreviewMetricEntry("GPU", "G", "GPU", gpuLoadLabel))
            if (config.showTemp && config.tempSource != TempSensorSource.OFF) {
                val tag = shortTempTag(config.tempSource)
                add(PreviewMetricEntry(tag, tag, tag, tempLabel))
            }
            if (config.showRam) add(PreviewMetricEntry("RAM", "R", "RAM", ramLabel))
        }
    }

    when (config.layoutStyle) {
        FpsOverlayLayoutStyle.PILLS -> {
            FloatingPillsFlowLayout(
                pillHeight = 24.dp,
                horizontalSpacing = 4.dp,
                verticalSpacing = 4.dp
            ) {
                if (config.showFps) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(fpsPillBg)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "$fpsValue",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = noPad
                            ),
                            color = scheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                        Text(
                            text = "FPS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = noPad
                            ),
                            color = scheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                }
                secondaryItems.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(neutralPillBg)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
                    ) {
                        if (entry.label.isNotEmpty()) {
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = noPad
                                ),
                                color = mutedFg,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.alignByBaseline()
                            )
                        }
                        Text(
                            text = entry.value,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = noPad
                            ),
                            color = valueFg,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                }
                if (config.showProfile) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(scheme.secondaryContainer.copy(alpha = outerAlpha))
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = formattedProfile,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = noPad
                            ),
                            color = scheme.onSecondaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        FpsOverlayLayoutStyle.COMPACT -> {
            Surface(
                shape = CircleShape,
                color = neutralPillBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    var renderedAny = false
                    if (config.showFps) {
                        renderedAny = true
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                        ) {
                            Text(
                                text = "$fpsValue",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = noPad
                                ),
                                color = scheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.alignByBaseline()
                            )
                            Text(
                                text = "FPS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = noPad
                                ),
                                color = mutedFg,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.alignByBaseline()
                            )
                        }
                    }
                    secondaryItems.forEach { entry ->
                        if (renderedAny) {
                            Box(
                                modifier = Modifier
                                    .size(2.5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                        renderedAny = true
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                        ) {
                            if (entry.shortLabel.isNotEmpty()) {
                                Text(
                                    text = entry.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = noPad
                                    ),
                                    color = mutedFg,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.alignByBaseline()
                                )
                            }
                            Text(
                                text = entry.value,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = noPad
                                ),
                                color = valueFg,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.alignByBaseline()
                            )
                        }
                    }
                    if (config.showProfile) {
                        if (renderedAny) {
                            Box(
                                modifier = Modifier
                                    .size(2.5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                        Text(
                            text = formattedProfile,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = noPad
                            ),
                            color = scheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        FpsOverlayLayoutStyle.STACKED -> {
            val hasTop = config.showFps || config.showProfile
            val detailRows = secondaryItems.map { it.stackLabel to it.value }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = neutralPillBg
            ) {
                VerticalHudCardLayout(
                    hasHeader = hasTop,
                    header = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = when {
                                config.showFps && config.showProfile -> Arrangement.SpaceBetween
                                else -> Arrangement.Center
                            }
                        ) {
                            if (config.showFps) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "$fpsValue",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFeatureSettings = "tnum",
                                            platformStyle = noPad
                                        ),
                                        color = valueFg,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.alignByBaseline()
                                    )
                                    Text(
                                        text = "FPS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            platformStyle = noPad
                                        ),
                                        color = scheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.alignByBaseline()
                                    )
                                }
                            }
                            if (config.showProfile) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(fpsPillBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formattedProfile,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            platformStyle = noPad
                                        ),
                                        color = scheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    },
                    divider = {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = scheme.onSurface.copy(alpha = 0.14f)
                        )
                    },
                    rows = detailRows,
                    labelColor = mutedFg,
                    valueColor = valueFg,
                    noPad = noPad,
                    minWidth = 118.dp,
                    rowSpacing = 3.5.dp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
internal fun FpsLayoutStyleGallery(
    selectedStyle: FpsOverlayLayoutStyle,
    onSelect: (FpsOverlayLayoutStyle) -> Unit,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        FpsOverlayLayoutStyle.entries.forEach { style ->
            val selected = style == selectedStyle
            val container by animateColorAsState(
                targetValue = if (selected) scheme.primaryContainer else scheme.surfaceContainerLow,
                animationSpec = motion.fastEffectsSpec<Color>(),
                label = "layoutCardBg"
            )
            val corner by animateDpAsState(
                targetValue = if (selected) {
                    if (compact) 20.dp else 24.dp
                } else {
                    if (compact) 14.dp else 18.dp
                },
                animationSpec = motion.fastSpatialSpec<Dp>(),
                label = "layoutCardCorner"
            )
            val barColor = if (selected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.55f)
            val subBar = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.36f) else scheme.onSurfaceVariant.copy(alpha = 0.28f)
            val stageBg = if (selected) scheme.surfaceContainerLowest.copy(alpha = 0.35f) else scheme.surfaceContainerHigh
            val src = remember { MutableInteractionSource() }
            val shape = RoundedCornerShape(corner)

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .then(pressScale(src, 0.96f))
                    .clip(shape)
                    .semantics { role = Role.RadioButton }
                    .clickable(interactionSource = src, indication = null) { onSelect(style) },
                shape = shape,
                color = container
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 8.dp else 10.dp,
                        vertical = if (compact) 10.dp else 12.dp
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 40.dp else 46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(stageBg),
                        contentAlignment = Alignment.Center
                    ) {
                        when (style) {
                            FpsOverlayLayoutStyle.PILLS -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(Modifier.size(width = 16.dp, height = 8.dp).clip(CircleShape).background(barColor))
                                        Box(Modifier.size(width = 14.dp, height = 8.dp).clip(CircleShape).background(subBar))
                                        Box(Modifier.size(width = 14.dp, height = 8.dp).clip(CircleShape).background(subBar))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(Modifier.size(width = 18.dp, height = 8.dp).clip(CircleShape).background(subBar))
                                        Box(Modifier.size(width = 13.dp, height = 8.dp).clip(CircleShape).background(subBar))
                                    }
                                }
                            }
                            FpsOverlayLayoutStyle.COMPACT -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) scheme.onPrimaryContainer.copy(alpha = 0.14f) else scheme.surfaceContainer)
                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(width = 11.dp, height = 4.dp).clip(CircleShape).background(barColor))
                                    Box(Modifier.size(2.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(width = 9.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(2.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(width = 10.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(2.dp).clip(CircleShape).background(subBar))
                                    Box(Modifier.size(width = 8.dp, height = 4.dp).clip(CircleShape).background(subBar))
                                }
                            }
                            FpsOverlayLayoutStyle.STACKED -> {
                                Column(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) scheme.onPrimaryContainer.copy(alpha = 0.14f) else scheme.surfaceContainer)
                                        .padding(horizontal = 5.dp, vertical = 5.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(width = 10.dp, height = 4.5.dp).clip(CircleShape).background(barColor))
                                        Box(Modifier.size(width = 8.dp, height = 4.5.dp).clip(CircleShape).background(subBar))
                                    }
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(subBar))
                                    repeat(3) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Box(Modifier.size(width = 8.dp, height = 3.dp).clip(CircleShape).background(subBar))
                                            Box(Modifier.size(width = 10.dp, height = 3.dp).clip(CircleShape).background(subBar))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = localizedLabel(style.labelId, style.labelEn),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            platformStyle = noPad
                        ),
                        color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun FpsMetricBentoTile(
    icon: ImageVector,
    title: String,
    valueText: String,
    checked: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val container by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerLow,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "bentoTileBg"
    )
    val content by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "bentoTileFg"
    )
    val iconBg by animateColorAsState(
        targetValue = if (checked) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "bentoIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "bentoIconTint"
    )
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)

    Surface(
        modifier = modifier
            .then(pressScale(src, 0.96f, enabled))
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(shape)
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            }
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = container
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 11.dp else 14.dp,
                vertical = if (compact) 10.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 34.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = noPad
                    ),
                    color = if (checked) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                        platformStyle = noPad
                    ),
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(if (compact) 18.dp else 20.dp)
                        .clip(CircleShape)
                        .background(if (checked) scheme.primary else scheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FpsQuickActionPill(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val container by animateColorAsState(
        targetValue = when {
            active && accent -> scheme.primaryContainer
            active -> scheme.secondaryContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "quickActionBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            active && accent -> scheme.onPrimaryContainer
            active -> scheme.onSecondaryContainer
            else -> scheme.onSurfaceVariant
        },
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "quickActionFg"
    )
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .then(pressScale(src, 0.96f))
            .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
            .background(container)
            .semantics {
                role = Role.Switch
                toggleableState = if (active) ToggleableState.On else ToggleableState.Off
            }
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 9.dp else 11.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(if (compact) 18.dp else 20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = noPad
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(platformStyle = noPad),
                color = fg.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun TelemetryOverlayScreen(
    config: FloatingFpsConfig,
    targetHz: Int,
    onConfigChange: (FloatingFpsConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val hapticConfig = LocalHapticConfig.current
    val scope = rememberCoroutineScope()
    val telemetry = rememberSimulatedFpsTelemetry(targetHz = targetHz, active = true)
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    var scaleDraft by remember { mutableFloatStateOf(config.scale) }
    var alphaDraft by remember { mutableFloatStateOf(config.bgAlpha) }
    var showTempSheet by remember { mutableStateOf(false) }

    LaunchedEffect(config.scale) {
        scaleDraft = config.scale
    }
    LaunchedEffect(config.bgAlpha) {
        alphaDraft = config.bgAlpha
    }

    val availableSensors = remember { ThermalSensorReader.availableSources() }
    var sensorReadings by remember {
        val initial: Map<TempSensorSource, String> = emptyMap()
        mutableStateOf(initial)
    }

    LaunchedEffect(showTempSheet, config.tempSource) {
        sensorReadings = withContext(Dispatchers.IO) {
            availableSensors
                .filter { it != TempSensorSource.OFF }
                .associateWith { ThermalSensorReader.readLabel(context, it) }
        }
    }

    val previewConfig = remember(config, scaleDraft, alphaDraft) {
        config.copy(scale = scaleDraft, bgAlpha = alphaDraft)
    }

    val activeCount = config.activeModuleCount
    val canRestore = config != config.restoredDefaults()
    val restoreSrc = remember { MutableInteractionSource() }
    val restoreDesc = localizedLabel("Pulihkan pengaturan default", "Restore default settings")

    val toggleMetric: (Boolean, () -> FloatingFpsConfig) -> Unit = { current, updater ->
        if (!current || activeCount > 1) {
            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
            onConfigChange(updater())
        }
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val dotColor = scheme.outlineVariant.copy(alpha = 0.28f)
    val liveSelectedTemp = sensorReadings[config.tempSource].takeIf { !it.isNullOrBlank() } ?: telemetry.tempLabel
    val tempActive = config.showTemp && config.tempSource != TempSensorSource.OFF
    val selectedSensorLabel = localizedLabel(config.tempSource.labelId, config.tempSource.labelEn)
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val sheetScrim = if (isAmoled) Color.Black.copy(alpha = 0.50f) else scheme.scrim.copy(alpha = 0.32f)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            Box(
                modifier = Modifier.luminaHazeHeader(
                    hazeState = hazeState,
                    surfaceColor = scheme.background,
                    overlappedFraction = scrollBehavior.state.overlappedFraction
                )
            ) {
                TopAppBar(
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = localizedLabel("FPS Meter", "FPS Meter"),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        Row(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .height(34.dp)
                                .graphicsLayer { alpha = if (canRestore) 1f else 0.45f }
                                .then(pressScale(restoreSrc, 0.94f, canRestore))
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = restoreDesc
                                }
                                .clickable(
                                    enabled = canRestore,
                                    interactionSource = restoreSrc,
                                    indication = null
                                ) {
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    scaleDraft = 1.0f
                                    alphaDraft = 0.88f
                                    showTempSheet = false
                                    onConfigChange(config.restoredDefaults())
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = localizedLabel("Pulihkan", "Restore"),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = noPad
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    scrollBehavior = scrollBehavior,
                    windowInsets = TopAppBarDefaults.windowInsets
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = 28.dp + navInset,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "hero_stage") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = scheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 112.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(scheme.surfaceContainerLow)
                                .clipToBounds()
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val step = 16.dp.toPx()
                                val radius = 1.dp.toPx()
                                var y = step / 2f
                                while (y < size.height) {
                                    var x = step / 2f
                                    while (x < size.width) {
                                        drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                                        x += step
                                    }
                                    y += step
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(scheme.surfaceContainerHigh)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (config.enabled) scheme.primary else scheme.onSurfaceVariant)
                                    )
                                    Text(
                                        text = if (config.enabled) {
                                            localizedLabel("Aktif", "Live")
                                        } else {
                                            localizedLabel("Siaga", "Standby")
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            platformStyle = noPad
                                        ),
                                        color = if (config.enabled) scheme.primary else scheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = localizedLabel(config.layoutStyle.labelId, config.layoutStyle.labelEn),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = noPad
                                    ),
                                    color = scheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth()
                                    .padding(
                                        top = 34.dp,
                                        bottom = 14.dp,
                                        start = 10.dp,
                                        end = 10.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                FpsPreviewScaledHost(
                                    scale = previewConfig.scale,
                                    singleLine = previewConfig.layoutStyle == FpsOverlayLayoutStyle.COMPACT
                                ) {
                                    FpsOverlayStyledPreview(
                                        config = previewConfig,
                                        fpsValue = telemetry.fps,
                                        cpuLoadLabel = telemetry.cpuLoadLabel,
                                        cpuClockLabel = telemetry.cpuClusterLabel,
                                        gpuLoadLabel = telemetry.gpuLoadLabel,
                                        tempLabel = liveSelectedTemp,
                                        ramLabel = telemetry.ramLabel,
                                        profileLabel = telemetry.profileLabel
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FpsQuickActionPill(
                                icon = Icons.Rounded.Visibility,
                                title = localizedLabel("Overlay", "Overlay"),
                                subtitle = if (config.enabled) {
                                    localizedLabel("Aktif di layar", "Shown on screen")
                                } else {
                                    localizedLabel("Nonaktif", "Off")
                                },
                                active = config.enabled,
                                accent = true,
                                onClick = {
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    onConfigChange(config.copy(enabled = !config.enabled))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FpsQuickActionPill(
                                icon = Icons.Rounded.SportsEsports,
                                title = localizedLabel("Hanya di game", "Games only"),
                                subtitle = if (config.autoGame) {
                                    localizedLabel("Otomatis saat main", "Auto in games")
                                } else {
                                    localizedLabel("Semua layar", "All screens")
                                },
                                active = config.autoGame,
                                accent = false,
                                onClick = {
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    onConfigChange(config.copy(autoGame = !config.autoGame))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item(key = "group_layout") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionHeader(
                        icon = Icons.Rounded.ViewQuilt,
                        title = localizedLabel("Gaya layout", "Layout style")
                    )
                    FpsLayoutStyleGallery(
                        selectedStyle = config.layoutStyle,
                        onSelect = { style ->
                            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                            onConfigChange(config.copy(layoutStyle = style))
                        }
                    )
                }
            }

            item(key = "group_metrics") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionHeader(
                        icon = Icons.Rounded.Insights,
                        title = localizedLabel("Metrik overlay", "Overlay metrics"),
                        trailing = "$activeCount " + localizedLabel("aktif", "active")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.Speed,
                            title = "FPS",
                            valueText = "${telemetry.fps} FPS",
                            checked = config.showFps,
                            onClick = { toggleMetric(config.showFps) { config.copy(showFps = !config.showFps) } },
                            modifier = Modifier.weight(1f)
                        )
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.DeveloperBoard,
                            title = "RAM",
                            valueText = telemetry.ramLabel,
                            checked = config.showRam,
                            onClick = { toggleMetric(config.showRam) { config.copy(showRam = !config.showRam) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.Memory,
                            title = localizedLabel("Load CPU", "CPU load"),
                            valueText = telemetry.cpuLoadLabel,
                            checked = config.showCpuLoad,
                            onClick = { toggleMetric(config.showCpuLoad) { config.copy(showCpuLoad = !config.showCpuLoad) } },
                            modifier = Modifier.weight(1f)
                        )
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.Bolt,
                            title = localizedLabel("Clock CPU", "CPU clock"),
                            valueText = telemetry.cpuClusterLabel,
                            checked = config.showCpuCluster,
                            onClick = { toggleMetric(config.showCpuCluster) { config.copy(showCpuCluster = !config.showCpuCluster) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.GraphicEq,
                            title = localizedLabel("Load GPU", "GPU load"),
                            valueText = telemetry.gpuLoadLabel,
                            checked = config.showGpuLoad,
                            onClick = { toggleMetric(config.showGpuLoad) { config.copy(showGpuLoad = !config.showGpuLoad) } },
                            modifier = Modifier.weight(1f)
                        )
                        FpsMetricBentoTile(
                            icon = Icons.Rounded.Tune,
                            title = localizedLabel("Profil", "Profile"),
                            valueText = formatOverlayProfileName(telemetry.profileLabel),
                            checked = config.showProfile,
                            onClick = { toggleMetric(config.showProfile) { config.copy(showProfile = !config.showProfile) } },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    TempSensorRowTrigger(
                        selectedLabel = selectedSensorLabel,
                        valueText = if (tempActive) liveSelectedTemp else localizedLabel("Mati", "Off"),
                        active = tempActive,
                        onClick = {
                            LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                            showTempSheet = true
                        }
                    )
                }
            }

            item(key = "group_appearance") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioSectionHeader(
                        icon = Icons.Rounded.Tune,
                        title = localizedLabel("Tampilan", "Appearance")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        HudSliderRow(
                            index = 0,
                            count = 2,
                            label = localizedLabel("Ukuran", "Scale"),
                            valueText = "${(scaleDraft * 100).roundToInt()}%",
                            value = scaleDraft,
                            valueRange = 0.8f..1.3f,
                            onValueChange = { scaleDraft = it },
                            onValueChangeFinished = {
                                onConfigChange(config.copy(scale = scaleDraft))
                            }
                        )
                        HudSliderRow(
                            index = 1,
                            count = 2,
                            label = localizedLabel("Opasitas", "Opacity"),
                            valueText = "${(alphaDraft * 100).roundToInt()}%",
                            value = alphaDraft,
                            valueRange = 0.25f..1.0f,
                            onValueChange = { alphaDraft = it },
                            onValueChangeFinished = {
                                onConfigChange(config.copy(bgAlpha = alphaDraft))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showTempSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTempSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = scheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            scrimColor = sheetScrim,
            dragHandle = null,
            contentWindowInsets = { WindowInsets.statusBars }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = navInset)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(scheme.onSurfaceVariant.copy(alpha = 0.4f))
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = localizedLabel("Sensor suhu", "Temperature sensor"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface
                    )
                    Text(
                        text = localizedLabel(
                            "Pilih satu sumber suhu yang ditampilkan di overlay FPS",
                            "Choose one temperature source to show on the FPS overlay"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    availableSensors.forEachIndexed { idx, source ->
                        val isSelected = source == config.tempSource
                        val reading = sensorReadings[source].orEmpty()
                        val rowShape = connectedContainerShape(index = idx, count = availableSensors.size)
                        val rowBg by animateColorAsState(
                            targetValue = if (isSelected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>(),
                            label = "tempSheetRowBg"
                        )
                        val disabledOff = source == TempSensorSource.OFF && tempActive && activeCount <= 1
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { alpha = if (disabledOff) 0.45f else 1f }
                                .clip(rowShape)
                                .semantics { role = Role.RadioButton }
                                .clickable(enabled = !disabledOff) {
                                    LuminaHapticEngine.perform(context, hapticConfig, LuminaHapticPulse.Tick)
                                    onConfigChange(
                                        config.copy(
                                            showTemp = source != TempSensorSource.OFF,
                                            tempSource = source
                                        )
                                    )
                                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                                        if (!sheetState.isVisible) {
                                            showTempSheet = false
                                        }
                                    }
                                },
                            shape = rowShape,
                            color = rowBg
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                                Text(
                                    text = localizedLabel(source.labelId, source.labelEn),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        platformStyle = noPad
                                    ),
                                    color = if (isSelected) scheme.onSecondaryContainer else scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (source != TempSensorSource.OFF && reading.isNotBlank()) {
                                    Text(
                                        text = reading,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                            platformStyle = noPad
                                        ),
                                        color = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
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

@Composable
private fun TempSensorRowTrigger(
    selectedLabel: String,
    valueText: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val bg by animateColorAsState(
        targetValue = if (active) scheme.secondaryContainer else scheme.surfaceContainerLow,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "tempTriggerBg"
    )
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    val openDesc = localizedLabel("Pilih sensor suhu", "Choose temperature sensor")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.98f))
            .clip(shape)
            .semantics {
                role = Role.Button
                contentDescription = openDesc
            }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (active) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = localizedLabel("Sensor suhu", "Temperature sensor"),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = noPad
                    ),
                    color = if (active) scheme.onSecondaryContainer else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (active) {
                        selectedLabel
                    } else {
                        localizedLabel("Ketuk untuk memilih sensor", "Tap to choose a sensor")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(platformStyle = noPad),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = noPad
                ),
                color = if (active) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun StudioSectionHeader(
    icon: ImageVector,
    title: String,
    trailing: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                platformStyle = noPad
            ),
            color = scheme.primary,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = noPad
                ),
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun FpsHeroMetricTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueText: String,
    checked: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val container by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer else scheme.surfaceContainerLow,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "heroMetricBg"
    )
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(src, 0.98f))
            .clip(shape)
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = container
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 12.dp else 14.dp,
                    vertical = if (compact) 10.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 38.dp)
                    .clip(CircleShape)
                    .background(
                        if (checked) scheme.primary.copy(alpha = 0.16f)
                        else scheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = noPad
                    ),
                    color = if (checked) scheme.onSecondaryContainer else scheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(platformStyle = noPad),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = noPad
                ),
                color = if (checked) scheme.primary else scheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) scheme.primary else scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HudSliderRow(
    index: Int,
    count: Int,
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)
    val sliderHaptics = rememberSliderHaptics()
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = noPad
                ),
                color = scheme.onSurface
            )
            Surface(
                shape = CircleShape,
                color = scheme.primaryContainer
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = noPad
                    ),
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = { raw ->
                sliderHaptics(raw, valueRange, 0)
                onValueChange(raw)
            },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary,
                inactiveTrackColor = scheme.surfaceContainerHighest
            )
        )
    }
}

@Composable
internal fun TempSensorPickerCard(
    selectedSource: TempSensorSource,
    availableSources: List<TempSensorSource>,
    readings: Map<TempSensorSource, String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelect: (TempSensorSource) -> Unit,
    compact: Boolean = false,
    shape: Shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val noPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val active = selectedSource != TempSensorSource.OFF
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "tempPickerChevron"
    )
    val selectedLabel = localizedLabel(selectedSource.labelId, selectedSource.labelEn)
    val selectedReading = readings[selectedSource].orEmpty()
    val valueText = when {
        !active -> localizedLabel("Mati", "Off")
        selectedReading.isNotBlank() -> selectedReading
        else -> "--°C"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = if (active) scheme.secondaryContainer else scheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { role = Role.Button }
                    .clickable(onClick = onToggleExpand)
                    .padding(
                        horizontal = if (compact) 12.dp else 14.dp,
                        vertical = if (compact) 10.dp else 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 34.dp else 36.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) scheme.primary.copy(alpha = 0.16f)
                            else scheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = localizedLabel("Sensor suhu", "Temperature sensor"),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = noPad
                        ),
                        color = if (active) scheme.onSecondaryContainer else scheme.onSurface
                    )
                    Text(
                        text = if (active) {
                            selectedLabel
                        } else {
                            localizedLabel("Ketuk untuk memilih sensor", "Tap to choose a sensor")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(platformStyle = noPad),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = noPad
                    ),
                    color = if (active) scheme.primary else scheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = localizedLabel("Pilih sensor suhu", "Choose temperature sensor"),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(motion.fastEffectsSpec<Float>()) + expandVertically(motion.defaultSpatialSpec<IntSize>()),
                exit = fadeOut(motion.fastEffectsSpec<Float>()) + shrinkVertically(motion.fastSpatialSpec<IntSize>())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    availableSources.forEachIndexed { idx, source ->
                        val isSelected = source == selectedSource
                        val reading = readings[source].orEmpty()
                        val itemShape = connectedContainerShape(index = idx, count = availableSources.size)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(
                                    if (isSelected) scheme.primary.copy(alpha = 0.14f)
                                    else scheme.surfaceContainerHigh.copy(alpha = 0.55f)
                                )
                                .semantics { role = Role.RadioButton }
                                .clickable { onSelect(source) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null
                            )
                            Text(
                                text = localizedLabel(source.labelId, source.labelEn),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    platformStyle = noPad
                                ),
                                color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (source != TempSensorSource.OFF && reading.isNotBlank()) {
                                Text(
                                    text = reading,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                        platformStyle = noPad
                                    ),
                                    color = if (isSelected) scheme.primary else scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
