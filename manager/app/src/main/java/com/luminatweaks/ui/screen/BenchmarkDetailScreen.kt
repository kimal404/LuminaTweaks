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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.annotation.SuppressLint
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Wifi
import java.io.File
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminatweaks.R
import com.luminatweaks.data.BenchmarkPoint
import com.luminatweaks.data.BenchmarkSession
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalCornerRadius
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ChartSeriesMetric {
    FPS,
    TEMP,
    FRAMETIME
}

@Composable
internal fun BenchmarkDetailView(
    session: BenchmarkSession,
    otherSessions: List<BenchmarkSession>,
    onCompareWith: (BenchmarkSession) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val appLabel = remember(session.packageName) { resolveBenchAppLabel(context, session.packageName) }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val stablePct = remember(session) { computeStabilityPct(session) }
    val maxFps = remember(session) { resolveMaxFps(session) }
    val minPointIdx = remember(session.timeline) {
        session.timeline.indices.minByOrNull { session.timeline[it].fps } ?: -1
    }
    var selectedChartIdx by remember(session.id) { mutableIntStateOf(-1) }
    var showDeleteSheet by remember { mutableStateOf(false) }
    var showCompareSheet by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }

    val toggleMinHighlight = {
        if (minPointIdx >= 0) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selectedChartIdx = if (selectedChartIdx == minPointIdx) -1 else minPointIdx
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = scheme.background,
        topBar = {
            Box(
                modifier = Modifier.luminaHazeHeader(
                    hazeState = hazeState,
                    surfaceColor = scheme.background,
                    overlappedFraction = scrollBehavior.state.overlappedFraction
                )
            ) {
                LargeFlexibleTopAppBar(
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    },
                    title = {
                        Text(
                            text = localizedLabel("Detail Sesi", "Session Detail"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        if (otherSessions.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCompareSheet = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CompareArrows,
                                    contentDescription = "Compare",
                                    tint = scheme.onSurface
                                )
                            }
                        }
                        IconButton(
                            enabled = !isExporting,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isExporting = true
                                scope.launch {
                                    val ok = exportAndShareBenchmarkCsv(
                                        context = context,
                                        session = session,
                                        appLabel = appLabel,
                                        maxFps = maxFps,
                                        stablePct = stablePct
                                    )
                                    if (!ok) {
                                        Toast.makeText(
                                            context,
                                            localizedLabel("Gagal mengekspor CSV", "Failed to export CSV"),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    isExporting = false
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Export CSV",
                                tint = scheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showDeleteSheet = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = scheme.error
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
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = 28.dp + navInset,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item(key = "app_identity_card") {
                SessionHeaderCard(
                    session = session,
                    appLabel = appLabel
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            item(key = "metrics_chart_connected") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ThreeMetricAccentStrip(
                        session = session,
                        shape = connectedContainerShape(index = 0, count = 2)
                    )
                    InteractiveTelemetryChartCard(
                        session = session,
                        selectedIdx = selectedChartIdx,
                        minPointIdx = minPointIdx,
                        onSelectIdx = { selectedChartIdx = it },
                        shape = connectedContainerShape(index = 1, count = 2)
                    )
                }
            }

            item(key = "frame_analysis_group") {
                BenchSectionHeader(title = localizedLabel("Rincian Sesi", "Session Details"))
                SessionMetricsGroup(
                    session = session,
                    maxFps = maxFps,
                    stablePct = stablePct,
                    minPointIdx = minPointIdx,
                    isMinHighlighted = selectedChartIdx == minPointIdx && minPointIdx >= 0,
                    onHighlightMin = toggleMinHighlight
                )
            }

            item(key = "thermal_efficiency_group") {
                BenchSectionHeader(title = localizedLabel("Termal & Efisiensi", "Thermal & Efficiency"))
                ThermalEfficiencyGroup(session = session)
            }
        }
    }

    if (showCompareSheet) {
        ComparePickerSheet(
            currentPackage = session.packageName,
            candidates = otherSessions,
            onDismiss = { showCompareSheet = false },
            onSelect = { picked ->
                showCompareSheet = false
                onCompareWith(picked)
            }
        )
    }

    if (showDeleteSheet) {
        DeleteSessionSheet(
            appLabel = appLabel,
            onDismiss = { showDeleteSheet = false },
            onConfirm = {
                showDeleteSheet = false
                onDelete()
            }
        )
    }
}

@Composable
private fun SessionHeaderCard(
    session: BenchmarkSession,
    appLabel: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val deviceModel = remember(context) { resolveDeviceDisplayName(context) }
    val socModel = remember { resolveSocDisplayName() }
    val (netIcon, netLabel) = remember(context) { resolveNetworkStatus(context) }
    val deviceInfo = remember(deviceModel, socModel) {
        listOf(deviceModel, socModel).filter { it.isNotEmpty() }.distinct().joinToString(" · ")
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = scheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.padding(end = 12.dp)) {
                    BenchAppIcon(
                        packageName = session.packageName,
                        size = 48.dp,
                        cornerRadius = 24.dp
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = appLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = deviceInfo,
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                thickness = 1.dp,
                color = scheme.outlineVariant.copy(alpha = 0.35f)
            )

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "pill_profile") {
                    SessionMetaPill(
                        icon = Icons.Rounded.Bolt,
                        text = shortProfileName(session.profile)
                    )
                }
                item(key = "pill_date") {
                    SessionMetaPill(
                        icon = Icons.Outlined.CalendarToday,
                        text = formatBenchDate(session.startMs)
                    )
                }
                item(key = "pill_duration") {
                    SessionMetaPill(
                        icon = Icons.Outlined.Timer,
                        text = formatBenchDuration(session.durationS)
                    )
                }
                item(key = "pill_network") {
                    SessionMetaPill(
                        icon = netIcon,
                        text = netLabel
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionMetaPill(
    icon: ImageVector,
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    bold: Boolean = false
) {
    Surface(
        shape = CircleShape,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ThreeMetricAccentStrip(
    session: BenchmarkSession,
    shape: Shape
) {
    val scheme = MaterialTheme.colorScheme
    val fg = scheme.onSurface

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.primaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccentMetricColumn(
                value = fmt1(session.avgFps),
                label = "Avg FPS",
                contentColor = fg,
                modifier = Modifier.weight(1f)
            )
            AccentMetricColumn(
                value = fmt1(session.onePercentLow),
                label = "1% Low",
                contentColor = fg,
                modifier = Modifier.weight(1f)
            )
            AccentMetricColumn(
                value = "${fmt1(session.tempMax)}°C",
                label = localizedLabel("Suhu Max", "Max Temp"),
                contentColor = fg,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AccentMetricColumn(
    value: String,
    label: String,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Black,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1
        )
    }
}

private data class DetailRowItem(
    val label: String,
    val value: String,
    val valueColor: Color,
    val bold: Boolean = true,
    val onClick: (() -> Unit)? = null
)

@Composable
private fun SessionMetricsGroup(
    session: BenchmarkSession,
    maxFps: Float,
    stablePct: Int,
    minPointIdx: Int,
    isMinHighlighted: Boolean,
    onHighlightMin: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val highThreshold = (session.targetHz.coerceAtLeast(60) * 0.90f).roundToInt()
    val consistencyPct = remember(session.onePercentLow, session.avgFps) {
        if (session.avgFps > 0f) {
            ((session.onePercentLow / session.avgFps) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
    }

    val stabilityColor = when {
        stablePct >= 85 -> scheme.primary
        stablePct < 65 -> scheme.error
        else -> scheme.onSurface
    }
    val minLabel = if (minPointIdx >= 0) {
        "Min FPS · ${formatTimelineSec(minPointIdx)}"
    } else {
        "Min FPS"
    }

    val rows = buildList {
        if (session.timeline.isNotEmpty()) {
            add(
                DetailRowItem(
                    label = localizedLabel("Stabilitas (≥$highThreshold FPS)", "Stability (≥$highThreshold FPS)"),
                    value = "$stablePct%",
                    valueColor = stabilityColor
                )
            )
        }
        add(
            DetailRowItem(
                label = "Max FPS",
                value = fmt1(maxFps),
                valueColor = scheme.primary
            )
        )
        add(
            DetailRowItem(
                label = minLabel,
                value = fmt1(session.minFps),
                valueColor = if (isMinHighlighted) scheme.primary else scheme.onSurface,
                onClick = if (minPointIdx >= 0) onHighlightMin else null
            )
        )
        add(
            DetailRowItem(
                label = localizedLabel("Konsistensi 1% Low", "1% Low Consistency"),
                value = "$consistencyPct%",
                valueColor = if (consistencyPct < 65) scheme.error else scheme.onSurface
            )
        )
        add(
            DetailRowItem(
                label = "Frametime",
                value = "${fmt1(session.avgFrametimeMs)} ms",
                valueColor = scheme.onSurface
            )
        )
        add(
            DetailRowItem(
                label = "Jank",
                value = "${session.jankCount}",
                valueColor = if (session.jankCount > 20) scheme.error else scheme.onSurface
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { index, item ->
            DetailMetricRow(
                index = index,
                count = rows.size,
                label = item.label,
                value = item.value,
                valueColor = item.valueColor,
                bold = item.bold,
                onClick = item.onClick
            )
        }
    }
}

@Composable
private fun ThermalEfficiencyGroup(
    session: BenchmarkSession
) {
    val scheme = MaterialTheme.colorScheme
    val firstTemp = remember(session.timeline) {
        session.timeline.firstOrNull { it.tempC > 0f }?.tempC
    }
    val deltaTemp = remember(firstTemp, session.tempMax) {
        if (firstTemp != null && session.tempMax > 0f) {
            (session.tempMax - firstTemp).coerceAtLeast(0f)
        } else {
            null
        }
    }
    val hasBatt = session.battStart in 0..100 && session.battEnd in 0..100
    val hasPower = session.powerAvgW > 0.05f
    val hotThermal = (deltaTemp ?: 0f) >= 4.0f || session.tempMax >= 43f

    val rows = buildList {
        add(
            DetailRowItem(
                label = localizedLabel("Suhu Rata-rata", "Avg Temperature"),
                value = "${fmt1(session.tempAvg)}°C",
                valueColor = scheme.onSurface
            )
        )
        if (firstTemp != null && session.tempMax > 0f) {
            add(
                DetailRowItem(
                    label = localizedLabel("Rentang Suhu", "Temp Range"),
                    value = "${fmt1(firstTemp)}° – ${fmt1(session.tempMax)}°C",
                    valueColor = scheme.onSurface
                )
            )
        }
        if (deltaTemp != null) {
            add(
                DetailRowItem(
                    label = localizedLabel("Kenaikan Suhu", "Temp Rise"),
                    value = "+${fmt1(deltaTemp)}°C",
                    valueColor = if (hotThermal) scheme.error else scheme.primary
                )
            )
        }
        if (hasBatt) {
            val drop = session.battStart - session.battEnd
            val deltaLabel = when {
                drop > 0 -> " (-$drop%)"
                drop < 0 -> " (+${-drop}%)"
                else -> ""
            }
            add(
                DetailRowItem(
                    label = localizedLabel("Baterai", "Battery"),
                    value = "${session.battStart}% → ${session.battEnd}%$deltaLabel",
                    valueColor = if (drop >= 5) scheme.error else scheme.onSurface
                )
            )
        }
        if (hasPower) {
            add(
                DetailRowItem(
                    label = localizedLabel("Daya Rata-rata", "Avg Power"),
                    value = "${fmt1(session.powerAvgW)} W",
                    valueColor = scheme.onSurface
                )
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { index, item ->
            DetailMetricRow(
                index = index,
                count = rows.size,
                label = item.label,
                value = item.value,
                valueColor = item.valueColor,
                bold = item.bold,
                onClick = item.onClick
            )
        }
    }
}

@Composable
private fun DetailMetricRow(
    index: Int,
    count: Int,
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index, count)
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .then(pressScale(interactionSource, 0.98f))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickMod)
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
private fun InteractiveTelemetryChartCard(
    session: BenchmarkSession,
    selectedIdx: Int,
    minPointIdx: Int,
    onSelectIdx: (Int) -> Unit,
    shape: Shape
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val timeline = session.timeline
    var activeMetrics by remember {
        mutableStateOf(setOf(ChartSeriesMetric.FPS, ChartSeriesMetric.TEMP))
    }
    var showMetricsMenu by remember { mutableStateOf(false) }
    val showFps = ChartSeriesMetric.FPS in activeMetrics
    val showTemp = ChartSeriesMetric.TEMP in activeMetrics
    val showFrametime = ChartSeriesMetric.FRAMETIME in activeMetrics

    val activePoint = timeline.getOrNull(selectedIdx)
    val latestSelectedIdx by rememberUpdatedState(selectedIdx)
    val latestOnSelect by rememberUpdatedState(onSelectIdx)

    val maxFrametimeAxis = remember(timeline) {
        val peak = timeline.maxOfOrNull { it.frametimeMs } ?: 33f
        (ceil(peak / 10f) * 10f).coerceAtLeast(30f).coerceAtMost(120f)
    }

    val toggleMetric: (ChartSeriesMetric) -> Unit = { metric ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        activeMetrics = if (metric in activeMetrics) {
            if (activeMetrics.size > 1) activeMetrics - metric else activeMetrics
        } else {
            activeMetrics + metric
        }
    }

    val metricOptions = listOf(
        Triple(ChartSeriesMetric.FPS, "FPS", scheme.primary),
        Triple(ChartSeriesMetric.TEMP, localizedLabel("Suhu", "Temp"), scheme.error),
        Triple(ChartSeriesMetric.FRAMETIME, "Frametime", scheme.tertiary)
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    metricOptions
                        .filter { (metric, _, _) -> metric in activeMetrics }
                        .forEach { (_, label, accent) ->
                            BenchLegendDot(
                                color = accent,
                                label = label,
                                textColor = scheme.onSurfaceVariant
                            )
                        }
                }

                Box {
                    val triggerInteraction = remember { MutableInteractionSource() }
                    val triggerBg by animateColorAsState(
                        targetValue = if (showMetricsMenu) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                        animationSpec = tween(160),
                        label = "metricsTriggerBg"
                    )
                    val triggerFg by animateColorAsState(
                        targetValue = if (showMetricsMenu) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "metricsTriggerFg"
                    )

                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .then(pressScale(triggerInteraction, 0.94f))
                            .clip(CircleShape)
                            .background(triggerBg)
                            .clickable(
                                interactionSource = triggerInteraction,
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showMetricsMenu = true
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = localizedLabel("Pilih metrik", "Select metrics"),
                            tint = triggerFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${activeMetrics.size}/${metricOptions.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = triggerFg,
                            maxLines = 1
                        )
                    }

                    DropdownMenu(
                        expanded = showMetricsMenu,
                        onDismissRequest = { showMetricsMenu = false },
                        offset = DpOffset(x = 0.dp, y = 6.dp),
                        shape = RoundedCornerShape(20.dp),
                        containerColor = scheme.surfaceContainerHigh,
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .width(176.dp)
                                .padding(horizontal = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            metricOptions.forEachIndexed { index, (metric, label, accent) ->
                                val checked = metric in activeMetrics
                                val rowBg by animateColorAsState(
                                    targetValue = if (checked) accent.copy(alpha = 0.16f) else scheme.surfaceContainerLow,
                                    animationSpec = tween(150),
                                    label = "popupMetricBg"
                                )
                                val rowFg by animateColorAsState(
                                    targetValue = if (checked) scheme.onSurface else scheme.onSurfaceVariant,
                                    animationSpec = tween(150),
                                    label = "popupMetricFg"
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(
                                            connectedContainerShape(
                                                index = index,
                                                count = metricOptions.size,
                                                outerRadius = 14.dp,
                                                innerRadius = 4.dp
                                            )
                                        )
                                        .background(rowBg)
                                        .clickable { toggleMetric(metric) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (checked) accent else accent.copy(alpha = 0.35f))
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = rowFg,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (checked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (timeline.size < 2) {
                Text(
                    text = localizedLabel("Data timeline terlalu singkat", "Timeline too short"),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            } else {
                val fpsColor = scheme.primary
                val tempColor = scheme.error
                val ftColor = scheme.tertiary
                val gridColor = scheme.outlineVariant.copy(alpha = 0.4f)
                val yMaxFps = remember(session.targetHz, timeline) {
                    val maxSample = timeline.maxOf { it.fps }
                    val target = session.targetHz.toFloat().coerceAtLeast(60f)
                    if (maxSample <= target + 5f) target else ((maxSample / 10f).roundToInt() * 10f).coerceAtLeast(target)
                }
                val axisStyle = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )

                val leftAxisMetric = when {
                    showFps -> ChartSeriesMetric.FPS
                    showTemp -> ChartSeriesMetric.TEMP
                    else -> ChartSeriesMetric.FRAMETIME
                }
                val rightAxisMetric = when {
                    leftAxisMetric != ChartSeriesMetric.TEMP && showTemp -> ChartSeriesMetric.TEMP
                    leftAxisMetric != ChartSeriesMetric.FRAMETIME && showFrametime -> ChartSeriesMetric.FRAMETIME
                    else -> null
                }
                val leftAxisWidth = if (leftAxisMetric == ChartSeriesMetric.FRAMETIME) 38.dp else 26.dp
                val rightAxisWidth = when (rightAxisMetric) {
                    ChartSeriesMetric.FRAMETIME -> 38.dp
                    ChartSeriesMetric.TEMP -> 24.dp
                    else -> 0.dp
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (leftTop, leftMid, leftLow, leftColor) = when (leftAxisMetric) {
                            ChartSeriesMetric.FPS -> listOf(
                                "${yMaxFps.roundToInt()}",
                                "${(yMaxFps / 2f).roundToInt()}",
                                "0",
                                scheme.onSurfaceVariant
                            )
                            ChartSeriesMetric.TEMP -> listOf("55°", "40°", "25°", tempColor.copy(alpha = 0.85f))
                            ChartSeriesMetric.FRAMETIME -> listOf(
                                "${maxFrametimeAxis.roundToInt()}ms",
                                "${(maxFrametimeAxis / 2f).roundToInt()}ms",
                                "0",
                                ftColor.copy(alpha = 0.85f)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .width(leftAxisWidth)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(text = leftTop as String, style = axisStyle, color = leftColor as Color, maxLines = 1, softWrap = false)
                            Text(text = leftMid as String, style = axisStyle, color = leftColor, maxLines = 1, softWrap = false)
                            Text(text = leftLow as String, style = axisStyle, color = leftColor, maxLines = 1, softWrap = false)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pointerInput(timeline) {
                                    detectTapGestures { offset ->
                                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val idx = (frac * (timeline.size - 1)).roundToInt()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnSelect(if (latestSelectedIdx == idx) -1 else idx)
                                    }
                                }
                                .pointerInput(timeline) {
                                    var lastDragIdx = -1
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val idx = (frac * (timeline.size - 1)).roundToInt()
                                            lastDragIdx = idx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSelect(idx)
                                        },
                                        onDragEnd = { lastDragIdx = -1 },
                                        onDragCancel = { lastDragIdx = -1 }
                                    ) { change, _ ->
                                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        val idx = (frac * (timeline.size - 1)).roundToInt()
                                        if (idx != lastDragIdx) {
                                            lastDragIdx = idx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSelect(idx)
                                        }
                                    }
                                }
                        ) {
                            val topPad = 12.dp.toPx()
                            val bottomPad = 10.dp.toPx()
                            val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                            val w = size.width
                            val stepX = w / (timeline.size - 1).coerceAtLeast(1)
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                            for (i in 0..2) {
                                val y = topPad + plotH * (i / 2f)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = if (i == 2) null else dashEffect
                                )
                            }

                            val fpsPath = Path()
                            val fpsFillPath = Path()
                            val tempPath = Path()
                            val tempFillPath = Path()
                            val ftPath = Path()
                            val ftFillPath = Path()

                            timeline.forEachIndexed { i, pt ->
                                val x = i * stepX
                                val yFps = topPad + (1f - (pt.fps / yMaxFps).coerceIn(0f, 1f)) * plotH
                                val yTemp = topPad + (1f - ((pt.tempC - 25f) / 30f).coerceIn(0f, 1f)) * plotH
                                val yFt = topPad + (1f - (pt.frametimeMs / maxFrametimeAxis).coerceIn(0f, 1f)) * plotH

                                if (i == 0) {
                                    fpsPath.moveTo(x, yFps)
                                    fpsFillPath.moveTo(x, topPad + plotH)
                                    fpsFillPath.lineTo(x, yFps)

                                    tempPath.moveTo(x, yTemp)
                                    tempFillPath.moveTo(x, topPad + plotH)
                                    tempFillPath.lineTo(x, yTemp)

                                    ftPath.moveTo(x, yFt)
                                    ftFillPath.moveTo(x, topPad + plotH)
                                    ftFillPath.lineTo(x, yFt)
                                } else {
                                    fpsPath.lineTo(x, yFps)
                                    fpsFillPath.lineTo(x, yFps)

                                    tempPath.lineTo(x, yTemp)
                                    tempFillPath.lineTo(x, yTemp)

                                    ftPath.lineTo(x, yFt)
                                    ftFillPath.lineTo(x, yFt)
                                }
                            }

                            if (showFps) {
                                fpsFillPath.lineTo(w, topPad + plotH)
                                fpsFillPath.close()
                                drawPath(
                                    path = fpsFillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(fpsColor.copy(alpha = 0.22f), Color.Transparent),
                                        startY = topPad,
                                        endY = topPad + plotH
                                    )
                                )
                            } else if (showTemp) {
                                tempFillPath.lineTo(w, topPad + plotH)
                                tempFillPath.close()
                                drawPath(
                                    path = tempFillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(tempColor.copy(alpha = 0.20f), Color.Transparent),
                                        startY = topPad,
                                        endY = topPad + plotH
                                    )
                                )
                            } else if (showFrametime) {
                                ftFillPath.lineTo(w, topPad + plotH)
                                ftFillPath.close()
                                drawPath(
                                    path = ftFillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(ftColor.copy(alpha = 0.20f), Color.Transparent),
                                        startY = topPad,
                                        endY = topPad + plotH
                                    )
                                )
                            }

                            if (showTemp) {
                                drawPath(
                                    path = tempPath,
                                    color = tempColor.copy(alpha = if (showFps) 0.82f else 1f),
                                    style = Stroke(
                                        width = if (showFps) 1.7.dp.toPx() else 2.2.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            if (showFrametime) {
                                drawPath(
                                    path = ftPath,
                                    color = ftColor.copy(alpha = if (showFps) 0.82f else 1f),
                                    style = Stroke(
                                        width = if (showFps) 1.7.dp.toPx() else 2.2.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            if (showFps) {
                                drawPath(
                                    path = fpsPath,
                                    color = fpsColor,
                                    style = Stroke(
                                        width = 2.2.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )

                                if (minPointIdx in timeline.indices && selectedIdx != minPointIdx) {
                                    val minPt = timeline[minPointIdx]
                                    if (minPt.fps < yMaxFps * 0.96f) {
                                        val mx = minPointIdx * stepX
                                        val my = topPad + (1f - (minPt.fps / yMaxFps).coerceIn(0f, 1f)) * plotH
                                        drawCircle(color = tempColor.copy(alpha = 0.22f), radius = 6.dp.toPx(), center = Offset(mx, my))
                                        drawCircle(color = tempColor, radius = 2.8.dp.toPx(), center = Offset(mx, my))
                                    }
                                }
                            }

                            if (selectedIdx in timeline.indices) {
                                val x = selectedIdx * stepX
                                val pt = timeline[selectedIdx]
                                val guideColor = when {
                                    showFps -> fpsColor
                                    showTemp -> tempColor
                                    else -> ftColor
                                }
                                drawLine(
                                    color = guideColor.copy(alpha = 0.45f),
                                    start = Offset(x, topPad),
                                    end = Offset(x, topPad + plotH),
                                    strokeWidth = 1.2.dp.toPx()
                                )

                                if (showFps) {
                                    val yFps = topPad + (1f - (pt.fps / yMaxFps).coerceIn(0f, 1f)) * plotH
                                    drawCircle(color = fpsColor.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = Offset(x, yFps))
                                    drawCircle(color = fpsColor, radius = 3.5.dp.toPx(), center = Offset(x, yFps))
                                }
                                if (showTemp) {
                                    val yTemp = topPad + (1f - ((pt.tempC - 25f) / 30f).coerceIn(0f, 1f)) * plotH
                                    drawCircle(color = tempColor.copy(alpha = 0.24f), radius = 6.dp.toPx(), center = Offset(x, yTemp))
                                    drawCircle(color = tempColor, radius = 3.dp.toPx(), center = Offset(x, yTemp))
                                }
                                if (showFrametime) {
                                    val yFt = topPad + (1f - (pt.frametimeMs / maxFrametimeAxis).coerceIn(0f, 1f)) * plotH
                                    drawCircle(color = ftColor.copy(alpha = 0.24f), radius = 6.dp.toPx(), center = Offset(x, yFt))
                                    drawCircle(color = ftColor, radius = 3.dp.toPx(), center = Offset(x, yFt))
                                }
                            }
                        }

                        if (rightAxisMetric != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            val (topLabel, midLabel, lowLabel, rightColor) = when (rightAxisMetric) {
                                ChartSeriesMetric.TEMP -> listOf("55°", "40°", "25°", tempColor.copy(alpha = 0.85f))
                                ChartSeriesMetric.FRAMETIME -> listOf(
                                    "${maxFrametimeAxis.roundToInt()}ms",
                                    "${(maxFrametimeAxis / 2f).roundToInt()}ms",
                                    "0",
                                    ftColor.copy(alpha = 0.85f)
                                )
                                else -> listOf("", "", "", Color.Transparent)
                            }
                            Column(
                                modifier = Modifier
                                    .width(rightAxisWidth)
                                    .fillMaxHeight()
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(text = topLabel as String, style = axisStyle, color = rightColor as Color, maxLines = 1, softWrap = false)
                                Text(text = midLabel as String, style = axisStyle, color = rightColor, maxLines = 1, softWrap = false)
                                Text(text = lowLabel as String, style = axisStyle, color = rightColor, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = activePoint != null,
                        enter = fadeIn(tween(120)),
                        exit = fadeOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 2.dp)
                    ) {
                        activePoint?.let { pt ->
                            val metricsText = buildList {
                                if (showFps) add("${fmt1(pt.fps)} FPS")
                                if (showTemp && pt.tempC > 0f) add("${fmt1(pt.tempC)}°C")
                                if (showFrametime && pt.frametimeMs > 0f) add("${fmt1(pt.frametimeMs)}ms")
                            }.joinToString(" · ")
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainerHighest,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onSelectIdx(-1) }
                            ) {
                                Text(
                                    text = "${formatTimelineSec(selectedIdx)} · $metricsText",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = leftAxisWidth + 8.dp,
                            end = if (rightAxisMetric != null) rightAxisWidth + 8.dp else 0.dp
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "0:00", style = axisStyle, color = scheme.onSurfaceVariant.copy(alpha = 0.75f))
                    Text(text = formatTimelineSec(timeline.lastIndex / 2), style = axisStyle, color = scheme.onSurfaceVariant.copy(alpha = 0.75f))
                    Text(text = formatTimelineSec(timeline.lastIndex), style = axisStyle, color = scheme.onSurfaceVariant.copy(alpha = 0.75f))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Refresh Rate ${session.targetHz} Hz",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = localizedLabel(
                        "${formatCompactFrames(session.frames)} Frame",
                        "${formatCompactFrames(session.frames)} Frames"
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = scheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ComparePickerSheet(
    currentPackage: String,
    candidates: List<BenchmarkSession>,
    onDismiss: () -> Unit,
    onSelect: (BenchmarkSession) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState()
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = sheetShape,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = localizedLabel("Bandingkan dengan Sesi", "Compare with Session"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(candidates, key = { _, item -> item.id }) { index, item ->
                    val label = remember(item.packageName) { resolveBenchAppLabel(context, item.packageName) }
                    val sameGame = item.packageName == currentPackage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(connectedContainerShape(index, candidates.size))
                            .background(if (sameGame) scheme.surfaceContainer else scheme.surfaceContainerHigh.copy(alpha = 0.55f))
                            .clickable { onSelect(item) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BenchAppIcon(packageName = item.packageName, size = 36.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${shortProfileName(item.profile)} · ${formatBenchDate(item.startMs)} · ${formatBenchDuration(item.durationS)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${fmt1(item.avgFps)} FPS",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = scheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BenchmarkCompareView(
    first: BenchmarkSession,
    second: BenchmarkSession,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val labelA = remember(first.packageName) { resolveBenchAppLabel(context, first.packageName) }
    val labelB = remember(second.packageName) { resolveBenchAppLabel(context, second.packageName) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = scheme.background,
        topBar = {
            Box(
                modifier = Modifier.luminaHazeHeader(
                    hazeState = hazeState,
                    surfaceColor = scheme.background,
                    overlappedFraction = scrollBehavior.state.overlappedFraction
                )
            ) {
                LargeFlexibleTopAppBar(
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    },
                    title = {
                        Text(
                            text = localizedLabel("Bandingkan Sesi", "Compare Sessions"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = 28.dp + navInset,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item(key = "compare_headers") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompareSessionStrip(
                        tag = "A",
                        appLabel = labelA,
                        session = first,
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                        accentColor = scheme.onPrimaryContainer,
                        badgeBgColor = scheme.onPrimaryContainer.copy(alpha = 0.16f),
                        shape = connectedContainerShape(index = 0, count = 2)
                    )
                    CompareSessionStrip(
                        tag = "B",
                        appLabel = labelB,
                        session = second,
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                        accentColor = scheme.tertiary,
                        badgeBgColor = scheme.tertiary.copy(alpha = 0.16f),
                        shape = connectedContainerShape(index = 1, count = 2)
                    )
                }
            }

            item(key = "compare_chart") {
                BenchSectionHeader(title = localizedLabel("Kurva FPS", "FPS Curve"))
                CompareTimelineCard(first = first, second = second)
            }

            item(key = "compare_metrics") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = localizedLabel("Perbandingan Metrik", "Metrics Comparison"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.1f)
                    )
                    Row(
                        modifier = Modifier.weight(0.85f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(scheme.primary)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = localizedLabel("Sesi A", "Session A"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.primary,
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier.weight(0.85f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(scheme.tertiary)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = localizedLabel("Sesi B", "Session B"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.tertiary,
                            maxLines = 1
                        )
                    }
                }
                val maxA = remember(first) { resolveMaxFps(first) }
                val maxB = remember(second) { resolveMaxFps(second) }
                val showPower = first.powerAvgW > 0.05f || second.powerAvgW > 0.05f
                val rowCount = if (showPower) 8 else 7
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompareMetricRow(0, rowCount, "Avg FPS", first.avgFps, second.avgFps, "", higherIsBetter = true)
                    CompareMetricRow(1, rowCount, "1% Low", first.onePercentLow, second.onePercentLow, "", higherIsBetter = true)
                    CompareMetricRow(2, rowCount, "Max FPS", maxA, maxB, "", higherIsBetter = true)
                    CompareMetricRow(3, rowCount, "Min FPS", first.minFps, second.minFps, "", higherIsBetter = true)
                    CompareMetricRow(4, rowCount, "Frametime", first.avgFrametimeMs, second.avgFrametimeMs, " ms", higherIsBetter = false)
                    CompareMetricRow(5, rowCount, "Jank", first.jankCount.toFloat(), second.jankCount.toFloat(), "", higherIsBetter = false, isInt = true)
                    CompareMetricRow(6, rowCount, localizedLabel("Suhu Max", "Max Temp"), first.tempMax, second.tempMax, "°C", higherIsBetter = false)
                    if (showPower) {
                        CompareMetricRow(7, rowCount, localizedLabel("Daya Avg", "Avg Power"), first.powerAvgW, second.powerAvgW, " W", higherIsBetter = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareSessionStrip(
    tag: String,
    appLabel: String,
    session: BenchmarkSession,
    containerColor: Color,
    contentColor: Color,
    accentColor: Color,
    badgeBgColor: Color,
    shape: Shape
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BenchAppIcon(packageName = session.packageName, size = 38.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Badge(
                    containerColor = badgeBgColor,
                    contentColor = accentColor
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        modifier = Modifier.padding(horizontal = 3.dp)
                    )
                }
                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${formatBenchDate(session.startMs)} · ${formatBenchDuration(session.durationS)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = contentColor.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Badge(
            containerColor = badgeBgColor,
            contentColor = accentColor
        ) {
            Text(
                text = "${fmt1(session.avgFps)} FPS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun CompareTimelineCard(
    first: BenchmarkSession,
    second: BenchmarkSession
) {
    val scheme = MaterialTheme.colorScheme
    val colorA = scheme.primary
    val colorB = scheme.tertiary
    val gridColor = scheme.outlineVariant.copy(alpha = 0.4f)
    val yMaxFps = maxOf(first.targetHz.toFloat(), second.targetHz.toFloat(), 60f)
    val axisStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LocalCornerRadius.current),
        color = scheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(26.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(text = "${yMaxFps.roundToInt()}", style = axisStyle, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text(text = "${(yMaxFps / 2f).roundToInt()}", style = axisStyle, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text(text = "0", style = axisStyle, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }

                Spacer(modifier = Modifier.width(8.dp))

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val topPad = 10.dp.toPx()
                    val bottomPad = 10.dp.toPx()
                    val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val w = size.width
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                    for (i in 0..2) {
                        val y = topPad + plotH * (i / 2f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (i == 2) null else dashEffect
                        )
                    }

                    fun drawCurve(points: List<BenchmarkPoint>, color: Color) {
                        if (points.size < 2) return
                        val step = w / (points.size - 1).coerceAtLeast(1)
                        val path = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = idx * step
                            val y = topPad + (1f - (pt.fps / yMaxFps).coerceIn(0f, 1f)) * plotH
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    drawCurve(first.timeline, colorA)
                    drawCurve(second.timeline, colorB)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BenchLegendDot(colorA, "A · ${shortProfileName(first.profile)} · ${formatBenchTime(first.startMs)}")
                BenchLegendDot(colorB, "B · ${shortProfileName(second.profile)} · ${formatBenchTime(second.startMs)}")
            }
        }
    }
}

@Composable
private fun CompareMetricRow(
    index: Int,
    count: Int,
    label: String,
    valA: Float,
    valB: Float,
    unit: String,
    higherIsBetter: Boolean,
    isInt: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val diff = valB - valA
    val bWins = if (higherIsBetter) diff > 0.05f else diff < -0.05f
    val aWins = if (higherIsBetter) diff < -0.05f else diff > 0.05f
    val fmt: (Float) -> String = { v ->
        if (isInt) "${v.roundToInt()}$unit" else "${fmt1(v)}$unit"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedContainerShape(index, count))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.weight(1.1f)
        )
        Text(
            text = fmt(valA),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (aWins) FontWeight.Bold else FontWeight.Medium,
            color = if (aWins) scheme.primary else scheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.85f)
        )
        Text(
            text = fmt(valB),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (bWins) FontWeight.Bold else FontWeight.Medium,
            color = if (bWins) scheme.tertiary else scheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.85f)
        )
    }
}

@Composable
private fun DeleteSessionSheet(
    appLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState()
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = sheetShape,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = localizedLabel("Hapus sesi benchmark?", "Delete benchmark session?"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Text(
                text = localizedLabel(
                    "Data sesi untuk $appLabel akan dihapus permanen.",
                    "Session data for $appLabel will be permanently deleted."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(localizedLabel("Batal", "Cancel"))
                }
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.error,
                        contentColor = scheme.onError
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(localizedLabel("Hapus", "Delete"))
                }
            }
        }
    }
}

@Composable
internal fun BenchSectionHeader(
    title: String,
    badge: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = 16.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badge != null) {
            Badge(
                containerColor = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun BenchLegendDot(
    color: Color,
    label: String,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = textColor
        )
    }
}

@Composable
internal fun BenchAppIcon(
    packageName: String,
    size: Dp,
    cornerRadius: Dp = 14.dp
) {
    val context = LocalContext.current
    val drawable = remember(packageName) {
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }
    if (drawable != null) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(drawable)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LuminaBenchmarkIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

private fun csvEscape(raw: String): String {
    return if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) {
        "\"${raw.replace("\"", "\"\"")}\""
    } else {
        raw
    }
}

private fun buildBenchmarkCsv(
    session: BenchmarkSession,
    appLabel: String,
    maxFps: Float,
    stablePct: Int
): String = buildString {
    appendLine("# LuminaTweaks Benchmark Report")
    appendLine("# app,${csvEscape(appLabel)}")
    appendLine("# package,${csvEscape(session.packageName)}")
    appendLine("# profile,${csvEscape(session.profile)}")
    appendLine("# target_hz,${session.targetHz}")
    appendLine("# start_ms,${session.startMs}")
    appendLine("# duration_s,${session.durationS}")
    appendLine("# frames,${session.frames}")
    appendLine("# avg_fps,${fmt1(session.avgFps)}")
    appendLine("# one_percent_low,${fmt1(session.onePercentLow)}")
    appendLine("# max_fps,${fmt1(maxFps)}")
    appendLine("# min_fps,${fmt1(session.minFps)}")
    appendLine("# stability_pct,$stablePct")
    appendLine("# avg_frametime_ms,${fmt1(session.avgFrametimeMs)}")
    appendLine("# jank_count,${session.jankCount}")
    appendLine("# temp_avg_c,${fmt1(session.tempAvg)}")
    appendLine("# temp_max_c,${fmt1(session.tempMax)}")
    if (session.battStart in 0..100 && session.battEnd in 0..100) {
        appendLine("# batt_start_pct,${session.battStart}")
        appendLine("# batt_end_pct,${session.battEnd}")
    }
    if (session.powerAvgW > 0.05f) {
        appendLine("# power_avg_w,${fmt1(session.powerAvgW)}")
    }
    appendLine("second,time,fps,frametime_ms,temp_c")
    session.timeline.forEachIndexed { idx, pt ->
        appendLine("$idx,${formatTimelineSec(idx)},${fmt1(pt.fps)},${fmt1(pt.frametimeMs)},${fmt1(pt.tempC)}")
    }
}

private suspend fun exportAndShareBenchmarkCsv(
    context: Context,
    session: BenchmarkSession,
    appLabel: String,
    maxFps: Float,
    stablePct: Int
): Boolean {
    val csv = buildBenchmarkCsv(session, appLabel, maxFps, stablePct)
    val fileName = "LuminaBench_${session.id}.csv"

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(sendIntent, fileName))
            true
        }.getOrDefault(false)
    }

    val uri = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/LuminaTweaks")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val inserted = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching null
            val wrote = resolver.openOutputStream(inserted)?.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
                true
            } ?: false
            if (!wrote) {
                resolver.delete(inserted, null, null)
                return@runCatching null
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(inserted, values, null, null)
            inserted
        }.getOrNull()
    } ?: return false

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_SUBJECT, fileName)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching {
        context.startActivity(Intent.createChooser(shareIntent, fileName))
        true
    }.getOrDefault(false)
}

private fun computeStabilityPct(session: BenchmarkSession): Int {
    if (session.timeline.isEmpty()) return 0
    val target = session.targetHz.coerceAtLeast(60).toFloat()
    val stableCount = session.timeline.count { (it.fps / target) >= 0.90f }
    return (stableCount * 100f / session.timeline.size.coerceAtLeast(1)).roundToInt().coerceIn(0, 100)
}

private fun resolveMaxFps(session: BenchmarkSession): Float {
    val peak = session.timeline.maxOfOrNull { it.fps } ?: 0f
    return maxOf(peak, session.avgFps)
}

private fun formatCompactFrames(frames: Long): String = when {
    frames >= 1_000_000L -> String.format(Locale.US, "%.1fM", frames / 1_000_000f)
    frames >= 1_000L -> String.format(Locale.US, "%.1fk", frames / 1_000f)
    else -> frames.toString()
}

internal fun resolveBenchAppLabel(context: Context, pkg: String): String {
    return runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}

internal fun shortProfileName(profile: String): String = when (profile.trim().lowercase(Locale.ROOT)) {
    "performance lite", "performance_lite", "performance-lite" -> "Perf Lite"
    else -> profile
}

internal fun fmt1(value: Float): String = String.format(Locale.US, "%.1f", value)

private fun formatTimelineSec(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    val m = s / 60
    val rem = s % 60
    return String.format(Locale.US, "%d:%02d", m, rem)
}

internal fun formatBenchDate(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(epochMs))
}

private fun formatBenchTime(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
}

internal fun formatBenchDuration(seconds: Long): String {
    val m = seconds / 60L
    val s = seconds % 60L
    return if (m > 0L) "${m}m ${s}s" else "${s}s"
}

@SuppressLint("PrivateApi")
private fun readSystemProperty(key: String): String {
    return runCatching {
        val spClass = Class.forName("android.os.SystemProperties")
        val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
        (getMethod.invoke(null, key, "") as? String)?.trim().orEmpty()
    }.getOrDefault("")
}

private fun resolveDeviceDisplayName(context: Context): String {
    val marketProps = listOf(
        "ro.product.marketname",
        "ro.product.vendor.marketname",
        "ro.product.odm.marketname",
        "ro.config.marketing_name",
        "ro.oppo.market.name",
        "ro.vendor.oplus.market.name",
        "ro.vivo.market.name"
    )
    for (prop in marketProps) {
        val value = readSystemProperty(prop)
        if (value.isNotEmpty() && !value.equals("unknown", ignoreCase = true)) {
            return value
        }
    }

    val model = Build.MODEL?.trim().orEmpty()
    val brand = Build.BRAND?.trim().orEmpty()
    if (model.isEmpty()) return brand.ifEmpty { context.packageName }
    if (brand.isEmpty() || model.startsWith(brand, ignoreCase = true)) return model

    val formattedBrand = brand.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
    }
    return "$formattedBrand $model"
}

private fun resolveSocDisplayName(): String {
    val manufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Build.SOC_MANUFACTURER?.takeIf {
            it.isNotBlank() && !it.equals("unknown", ignoreCase = true)
        }?.trim().orEmpty()
    } else {
        readSystemProperty("ro.soc.manufacturer")
    }

    val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Build.SOC_MODEL?.takeIf {
            it.isNotBlank() && !it.equals("unknown", ignoreCase = true)
        }?.trim().orEmpty()
    } else {
        ""
    }.ifEmpty {
        listOf(
            "ro.soc.model",
            "ro.mediatek.platform",
            "ro.hardware.chipname",
            "ro.board.platform"
        ).firstNotNullOfOrNull { prop ->
            readSystemProperty(prop).takeIf {
                it.isNotEmpty() && !it.equals("unknown", ignoreCase = true)
            }
        }.orEmpty()
    }.ifEmpty {
        runCatching {
            File("/proc/cpuinfo").useLines { lines ->
                lines.firstOrNull { line ->
                    line.startsWith("Hardware", ignoreCase = true)
                }?.substringAfter(':')?.trim().orEmpty()
            }
        }.getOrDefault("")
    }

    if (socModel.isEmpty()) return manufacturer
    if (manufacturer.isEmpty() || socModel.startsWith(manufacturer, ignoreCase = true)) {
        return socModel
    }
    return "$manufacturer $socModel"
}

private fun resolveDeviceSummary(context: Context): String {
    val device = resolveDeviceDisplayName(context)
    val soc = resolveSocDisplayName()
    return listOf(device, soc)
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(" · ")
}

private fun resolveNetworkStatus(context: Context): Pair<ImageVector, String> {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        when {
            caps == null -> Icons.Outlined.SignalCellularAlt to localizedLabel("Offline", "Offline")
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Icons.Outlined.Wifi to "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                Icons.Outlined.SignalCellularAlt to localizedLabel("Seluler", "Cellular")
            }
            else -> Icons.Outlined.Wifi to localizedLabel("Online", "Online")
        }
    }.getOrDefault(Icons.Outlined.Wifi to localizedLabel("Online", "Online"))
}
