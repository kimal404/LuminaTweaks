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

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.data.BenchmarkPoint
import com.luminatweaks.data.BenchmarkRepository
import com.luminatweaks.data.BenchmarkSession
import com.luminatweaks.data.DaemonManager
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.theme.LocalCornerRadius
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun BenchmarkScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<BenchmarkSession>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var autoRecord by remember { mutableStateOf(false) }
    var selectedDetail by remember { mutableStateOf<BenchmarkSession?>(null) }
    var compareMode by remember { mutableStateOf(false) }
    var compareSelection by remember { mutableStateOf<List<String>>(emptyList()) }
    var comparePair by remember { mutableStateOf<Pair<BenchmarkSession, BenchmarkSession>?>(null) }

    fun refresh() {
        scope.launch {
            isLoading = true
            autoRecord = DaemonManager.isBenchmarkAutoEnabled()
            sessions = BenchmarkRepository.loadSessions()
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    BackHandler(enabled = selectedDetail != null || comparePair != null || compareMode) {
        when {
            comparePair != null -> {
                comparePair = null
                compareSelection = emptyList()
                compareMode = false
            }
            selectedDetail != null -> selectedDetail = null
            compareMode -> {
                compareMode = false
                compareSelection = emptyList()
            }
        }
    }

    when {
        comparePair != null -> {
            BenchmarkCompareView(
                first = comparePair!!.first,
                second = comparePair!!.second,
                onBack = {
                    comparePair = null
                    compareSelection = emptyList()
                    compareMode = false
                }
            )
            return
        }
        selectedDetail != null -> {
            BenchmarkDetailView(
                session = selectedDetail!!,
                onDelete = {
                    val targetId = selectedDetail!!.id
                    selectedDetail = null
                    scope.launch {
                        BenchmarkRepository.deleteSession(targetId)
                        sessions = BenchmarkRepository.loadSessions()
                    }
                },
                onBack = { selectedDetail = null }
            )
            return
        }
    }

    val scheme = MaterialTheme.colorScheme
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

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
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = if (compareMode) {
                                localizedLabel(
                                    "Pilih 2 Sesi (${compareSelection.size}/2)",
                                    "Select 2 Sessions (${compareSelection.size}/2)"
                                )
                            } else {
                                localizedLabel("Benchmark Game", "Game Benchmark")
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        if (sessions.size >= 2) {
                            IconButton(
                                onClick = {
                                    compareMode = !compareMode
                                    compareSelection = emptyList()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CompareArrows,
                                    contentDescription = "Compare",
                                    tint = if (compareMode) scheme.primary else scheme.onSurface
                                )
                            }
                        }
                        IconButton(onClick = { refresh() }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh"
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
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = 28.dp + navInset,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "auto_record_switch") {
                ConnectedTweakSwitchRow(
                    index = 0,
                    count = 1,
                    icon = Icons.Rounded.FiberManualRecord,
                    title = localizedLabel("Rekam Otomatis Saat Game", "Auto-Record During Games"),
                    subtitle = localizedLabel(
                        "Simpan sesi >= 60 detik · Ketuk teks FPS di HUD untuk rekam manual",
                        "Saves sessions >= 60s · Tap FPS text in HUD for manual record"
                    ),
                    checked = autoRecord,
                    onCheckedChange = { next ->
                        autoRecord = next
                        scope.launch {
                            DaemonManager.setBenchmarkAuto(next)
                        }
                    }
                )
            }

            if (isLoading) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularWavyProgressIndicator(color = scheme.primary)
                    }
                }
            } else if (sessions.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LocalCornerRadius.current))
                            .background(scheme.surfaceContainerLow)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = localizedLabel("Belum ada data benchmark", "No benchmark sessions yet"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface
                        )
                        Text(
                            text = localizedLabel(
                                "Aktifkan Rekam Otomatis di atas atau ketuk angka FPS di Floating HUD saat bermain game.",
                                "Enable Auto-Record above or tap the FPS pill in Floating HUD while gaming."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                item(key = "history_header") {
                    Text(
                        text = localizedLabel("Riwayat Sesi (${sessions.size})", "Session History (${sessions.size})"),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                itemsIndexed(sessions, key = { _, item -> item.id }) { index, session ->
                    val isSelected = session.id in compareSelection
                    val appLabel = remember(session.packageName) {
                        resolveAppLabel(context, session.packageName)
                    }
                    BenchmarkSessionCard(
                        session = session,
                        appLabel = appLabel,
                        shape = connectedContainerShape(index = index, count = sessions.size),
                        compareMode = compareMode,
                        selected = isSelected,
                        onClick = {
                            if (compareMode) {
                                val next = if (isSelected) {
                                    compareSelection - session.id
                                } else {
                                    (compareSelection + session.id).take(2)
                                }
                                compareSelection = next
                                if (next.size == 2) {
                                    val first = sessions.firstOrNull { it.id == next[0] }
                                    val second = sessions.firstOrNull { it.id == next[1] }
                                    if (first != null && second != null) {
                                        comparePair = first to second
                                    }
                                }
                            } else {
                                selectedDetail = session
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BenchmarkSessionCard(
    session: BenchmarkSession,
    appLabel: String,
    shape: androidx.compose.ui.graphics.Shape,
    compareMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val borderMod = if (selected) {
        Modifier.border(2.dp, scheme.primary, shape)
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(borderMod)
            .clip(shape)
            .background(if (selected) scheme.secondaryContainer.copy(alpha = 0.4f) else scheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatBenchDate(session.startMs)} · ${formatDuration(session.durationS)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
            if (compareMode && selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = scheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = session.profile,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniStatChip(
                label = "Avg FPS",
                value = String.format(Locale.US, "%.1f", session.avgFps),
                highlight = true,
                modifier = Modifier.weight(1f)
            )
            MiniStatChip(
                label = "1% Low",
                value = String.format(Locale.US, "%.1f", session.onePercentLow),
                highlight = false,
                modifier = Modifier.weight(1f)
            )
            MiniStatChip(
                label = localizedLabel("Suhu Max", "Max Temp"),
                value = String.format(Locale.US, "%.1f°C", session.tempMax),
                highlight = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MiniStatChip(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) scheme.primary else scheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun BenchmarkDetailView(
    session: BenchmarkSession,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val appLabel = remember(session.packageName) { resolveAppLabel(context, session.packageName) }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val stability = remember(session) { computeStabilityBands(session) }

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
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = appLabel,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(onClick = onDelete) {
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
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = 28.dp + navInset,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "meta") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaPill(session.profile, scheme.primary)
                    MetaPill("${session.backend.uppercase(Locale.US)} · ${session.targetHz}Hz", scheme.secondary)
                    MetaPill(formatDuration(session.durationS), scheme.tertiary)
                }
            }

            item(key = "metrics_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricCard(
                            label = "Avg FPS",
                            value = String.format(Locale.US, "%.1f", session.avgFps),
                            sub = "Min ${String.format(Locale.US, "%.1f", session.minFps)}",
                            accent = scheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricCard(
                            label = "1% Low",
                            value = String.format(Locale.US, "%.1f", session.onePercentLow),
                            sub = "${session.jankCount} jank",
                            accent = scheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricCard(
                            label = "Frametime",
                            value = String.format(Locale.US, "%.1f ms", session.avgFrametimeMs),
                            sub = "${session.frames} frames",
                            accent = scheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricCard(
                            label = localizedLabel("Suhu Puncak", "Peak Temp"),
                            value = String.format(Locale.US, "%.1f°C", session.tempMax),
                            sub = "Avg ${String.format(Locale.US, "%.1f°C", session.tempAvg)}",
                            accent = if (session.tempMax >= 44f) scheme.error else scheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item(key = "timeline_chart") {
                InteractiveTimelineCard(
                    timeline = session.timeline,
                    targetHz = session.targetHz
                )
            }

            item(key = "stability_bar") {
                StabilityBandCard(
                    highPct = stability.first,
                    midPct = stability.second,
                    lowPct = stability.third
                )
            }
        }
    }
}

@Composable
private fun InteractiveTimelineCard(
    timeline: List<BenchmarkPoint>,
    targetHz: Int
) {
    val scheme = MaterialTheme.colorScheme
    var selectedIdx by remember(timeline) { mutableIntStateOf(-1) }
    val activePoint = timeline.getOrNull(selectedIdx)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = localizedLabel("Timeline FPS & Suhu", "FPS & Temp Timeline"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Text(
                text = if (activePoint != null) {
                    "${selectedIdx}s · ${String.format(Locale.US, "%.1f", activePoint.fps)} FPS · ${String.format(Locale.US, "%.1f°C", activePoint.tempC)}"
                } else {
                    localizedLabel("Geser grafik untuk detail", "Drag chart to inspect")
                },
                style = MaterialTheme.typography.labelSmall,
                color = scheme.primary
            )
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
            val gridColor = scheme.outlineVariant.copy(alpha = 0.35f)
            val maxFps = maxOf(targetHz.toFloat(), timeline.maxOf { it.fps }, 60f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .pointerInput(timeline) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            selectedIdx = (frac * (timeline.size - 1)).roundToInt()
                        }
                    }
                    .pointerInput(timeline) {
                        detectHorizontalDragGestures { change, _ ->
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            selectedIdx = (frac * (timeline.size - 1)).roundToInt()
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val stepX = w / (timeline.size - 1).coerceAtLeast(1)

                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }

                val fpsPath = Path()
                val tempPath = Path()
                timeline.forEachIndexed { i, pt ->
                    val x = i * stepX
                    val yFps = h - (pt.fps / maxFps).coerceIn(0f, 1f) * h
                    val yTemp = h - ((pt.tempC - 25f) / 30f).coerceIn(0f, 1f) * h
                    if (i == 0) {
                        fpsPath.moveTo(x, yFps)
                        tempPath.moveTo(x, yTemp)
                    } else {
                        fpsPath.lineTo(x, yFps)
                        tempPath.lineTo(x, yTemp)
                    }
                }

                drawPath(
                    path = tempPath,
                    color = tempColor.copy(alpha = 0.7f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = fpsPath,
                    color = fpsColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                if (selectedIdx in timeline.indices) {
                    val x = selectedIdx * stepX
                    val yFps = h - (timeline[selectedIdx].fps / maxFps).coerceIn(0f, 1f) * h
                    drawLine(
                        color = fpsColor.copy(alpha = 0.5f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    drawCircle(color = fpsColor, radius = 4.dp.toPx(), center = Offset(x, yFps))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ChartLegendDot(color = fpsColor, label = "FPS (0–${maxFps.roundToInt()})")
                ChartLegendDot(color = tempColor, label = localizedLabel("Suhu (25–55°C)", "Temp (25–55°C)"))
            }
        }
    }
}

@Composable
private fun StabilityBandCard(
    highPct: Int,
    midPct: Int,
    lowPct: Int
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = localizedLabel("Stabilitas Frame", "Frame Stability"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
        ) {
            if (highPct > 0) {
                Box(
                    modifier = Modifier
                        .weight(highPct.toFloat())
                        .fillMaxHeight()
                        .background(scheme.primary)
                )
            }
            if (midPct > 0) {
                Box(
                    modifier = Modifier
                        .weight(midPct.toFloat())
                        .fillMaxHeight()
                        .background(scheme.tertiary)
                )
            }
            if (lowPct > 0) {
                Box(
                    modifier = Modifier
                        .weight(lowPct.toFloat())
                        .fillMaxHeight()
                        .background(scheme.error)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ChartLegendDot(scheme.primary, ">=90%: $highPct%")
            ChartLegendDot(scheme.tertiary, "65-89%: $midPct%")
            ChartLegendDot(scheme.error, "<65%: $lowPct%")
        }
    }
}

@Composable
private fun BenchmarkCompareView(
    first: BenchmarkSession,
    second: BenchmarkSession,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val labelA = remember(first.packageName) { resolveAppLabel(context, first.packageName) }
    val labelB = remember(second.packageName) { resolveAppLabel(context, second.packageName) }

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
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = localizedLabel("Bandingkan Sesi", "Compare Sessions"),
                            fontWeight = FontWeight.Bold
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
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = 28.dp + navInset,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "compare_headers") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompareHeaderCard("A", labelA, first.profile, scheme.primary, Modifier.weight(1f))
                    CompareHeaderCard("B", labelB, second.profile, scheme.tertiary, Modifier.weight(1f))
                }
            }

            item(key = "compare_chart") {
                CompareTimelineCard(first = first, second = second)
            }

            item(key = "compare_table") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompareMetricRow(0, 6, "Avg FPS", first.avgFps, second.avgFps, "", higherIsBetter = true)
                    CompareMetricRow(1, 6, "1% Low", first.onePercentLow, second.onePercentLow, "", higherIsBetter = true)
                    CompareMetricRow(2, 6, "Min FPS", first.minFps, second.minFps, "", higherIsBetter = true)
                    CompareMetricRow(3, 6, "Frametime", first.avgFrametimeMs, second.avgFrametimeMs, " ms", higherIsBetter = false)
                    CompareMetricRow(4, 6, "Jank", first.jankCount.toFloat(), second.jankCount.toFloat(), "", higherIsBetter = false, isInt = true)
                    CompareMetricRow(5, 6, localizedLabel("Suhu Max", "Max Temp"), first.tempMax, second.tempMax, "°C", higherIsBetter = false)
                }
            }
        }
    }
}

@Composable
private fun CompareHeaderCard(
    tag: String,
    appLabel: String,
    profile: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = "Sesi $tag · $profile",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = appLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
    val maxFps = maxOf(first.targetHz.toFloat(), second.targetHz.toFloat(), 60f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = localizedLabel("Kurva FPS (A vs B)", "FPS Curve (A vs B)"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val w = size.width
            val h = size.height
            fun drawCurve(points: List<BenchmarkPoint>, color: Color) {
                if (points.size < 2) return
                val step = w / (points.size - 1).coerceAtLeast(1)
                val path = Path()
                points.forEachIndexed { idx, pt ->
                    val x = idx * step
                    val y = h - (pt.fps / maxFps).coerceIn(0f, 1f) * h
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawCurve(first.timeline, colorA)
            drawCurve(second.timeline, colorB)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ChartLegendDot(colorA, "A (${first.profile})")
            ChartLegendDot(colorB, "B (${second.profile})")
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
        if (isInt) "${v.roundToInt()}$unit" else String.format(Locale.US, "%.1f%s", v, unit)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedContainerShape(index, count))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (aWins) FontWeight.Bold else FontWeight.Medium,
            color = if (aWins) scheme.primary else scheme.onSurface,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = fmt(valB),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (bWins) FontWeight.Bold else FontWeight.Medium,
            color = if (bWins) scheme.tertiary else scheme.onSurface,
            modifier = Modifier.weight(0.9f)
        )
    }
}

@Composable
private fun DetailMetricCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetaPill(text: String, color: Color) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun computeStabilityBands(session: BenchmarkSession): Triple<Int, Int, Int> {
    if (session.timeline.isEmpty()) return Triple(0, 0, 0)
    val target = session.targetHz.coerceAtLeast(60).toFloat()
    var high = 0
    var mid = 0
    var low = 0
    session.timeline.forEach { pt ->
        val ratio = pt.fps / target
        when {
            ratio >= 0.90f -> high++
            ratio >= 0.65f -> mid++
            else -> low++
        }
    }
    val total = session.timeline.size.coerceAtLeast(1)
    val highPct = (high * 100f / total).roundToInt()
    val midPct = (mid * 100f / total).roundToInt()
    val lowPct = (100 - highPct - midPct).coerceAtLeast(0)
    return Triple(highPct, midPct, lowPct)
}

private fun resolveAppLabel(context: Context, pkg: String): String {
    return runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}

private fun formatBenchDate(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(epochMs))
}

private fun formatDuration(seconds: Long): String {
    val m = seconds / 60L
    val s = seconds % 60L
    return if (m > 0L) "${m}m ${s}s" else "${s}s"
}
