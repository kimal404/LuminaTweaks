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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminatweaks.R
import com.luminatweaks.data.BenchmarkPoint
import com.luminatweaks.data.BenchmarkRepository
import com.luminatweaks.data.BenchmarkSession
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalCornerRadius
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal val LuminaBenchmarkIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "LuminaBenchmark",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(5.0f, 14.2f)
            lineTo(6.0f, 14.2f)
            curveTo(6.83f, 14.2f, 7.5f, 14.87f, 7.5f, 15.7f)
            lineTo(7.5f, 19.0f)
            curveTo(7.5f, 19.83f, 6.83f, 20.5f, 6.0f, 20.5f)
            lineTo(5.0f, 20.5f)
            curveTo(4.17f, 20.5f, 3.5f, 19.83f, 3.5f, 19.0f)
            lineTo(3.5f, 15.7f)
            curveTo(3.5f, 14.87f, 4.17f, 14.2f, 5.0f, 14.2f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(11.5f, 10.8f)
            lineTo(12.5f, 10.8f)
            curveTo(13.33f, 10.8f, 14.0f, 11.47f, 14.0f, 12.3f)
            lineTo(14.0f, 19.0f)
            curveTo(14.0f, 19.83f, 13.33f, 20.5f, 12.5f, 20.5f)
            lineTo(11.5f, 20.5f)
            curveTo(10.67f, 20.5f, 10.0f, 19.83f, 10.0f, 19.0f)
            lineTo(10.0f, 12.3f)
            curveTo(10.0f, 11.47f, 10.67f, 10.8f, 11.5f, 10.8f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(18.0f, 8.6f)
            lineTo(19.0f, 8.6f)
            curveTo(19.83f, 8.6f, 20.5f, 9.27f, 20.5f, 10.1f)
            lineTo(20.5f, 19.0f)
            curveTo(20.5f, 19.83f, 19.83f, 20.5f, 19.0f, 20.5f)
            lineTo(18.0f, 20.5f)
            curveTo(17.17f, 20.5f, 16.5f, 19.83f, 16.5f, 19.0f)
            lineTo(16.5f, 10.1f)
            curveTo(16.5f, 9.27f, 17.17f, 8.6f, 18.0f, 8.6f)
            close()
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4.6f, 10.2f)
            curveTo(7.8f, 9.8f, 9.6f, 6.4f, 12.2f, 6.3f)
            curveTo(14.5f, 6.2f, 15.8f, 4.5f, 18.4f, 4.3f)
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(18.5f, 2.7f)
            arcTo(1.6f, 1.6f, 0f, false, true, 18.5f, 5.9f)
            arcTo(1.6f, 1.6f, 0f, false, true, 18.5f, 2.7f)
            close()
        }
    }.build()
}

private enum class ChartOverlayMetric {
    TEMP,
    FRAMETIME
}

private sealed interface BenchmarkRoute {
    data object List : BenchmarkRoute
    data class Detail(val session: BenchmarkSession) : BenchmarkRoute
    data class Compare(val first: BenchmarkSession, val second: BenchmarkSession) : BenchmarkRoute
}

@Composable
internal fun BenchmarkScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<BenchmarkSession>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var route by remember { mutableStateOf<BenchmarkRoute>(BenchmarkRoute.List) }
    var compareMode by remember { mutableStateOf(false) }
    var compareSelection by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedPkgFilter by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            isLoading = true
            sessions = BenchmarkRepository.loadSessions()
            if (selectedPkgFilter != null && sessions.none { it.packageName == selectedPkgFilter }) {
                selectedPkgFilter = null
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    BackHandler(enabled = route !is BenchmarkRoute.List || compareMode) {
        when (route) {
            is BenchmarkRoute.Compare -> {
                route = BenchmarkRoute.List
                compareSelection = emptyList()
                compareMode = false
            }
            is BenchmarkRoute.Detail -> route = BenchmarkRoute.List
            BenchmarkRoute.List -> {
                compareMode = false
                compareSelection = emptyList()
            }
        }
    }

    LuminaDrillTransition(
        targetState = route,
        isForward = { from, to -> from is BenchmarkRoute.List && to !is BenchmarkRoute.List }
    ) { current ->
        when (current) {
            is BenchmarkRoute.Detail -> {
                BenchmarkDetailView(
                    session = current.session,
                    onDelete = {
                        val targetId = current.session.id
                        route = BenchmarkRoute.List
                        scope.launch {
                            BenchmarkRepository.deleteSession(targetId)
                            sessions = BenchmarkRepository.loadSessions()
                        }
                    },
                    onBack = { route = BenchmarkRoute.List }
                )
            }
            is BenchmarkRoute.Compare -> {
                BenchmarkCompareView(
                    first = current.first,
                    second = current.second,
                    onBack = {
                        route = BenchmarkRoute.List
                        compareSelection = emptyList()
                        compareMode = false
                    }
                )
            }
            BenchmarkRoute.List -> {
                BenchmarkListView(
                    sessions = sessions,
                    isLoading = isLoading,
                    compareMode = compareMode,
                    compareSelection = compareSelection,
                    selectedPkgFilter = selectedPkgFilter,
                    onToggleCompareMode = {
                        compareMode = !compareMode
                        compareSelection = emptyList()
                    },
                    onSelectPkgFilter = { selectedPkgFilter = it },
                    onRefresh = { refresh() },
                    onSessionClick = { session ->
                        if (compareMode) {
                            val next = if (session.id in compareSelection) {
                                compareSelection - session.id
                            } else {
                                (compareSelection + session.id).take(2)
                            }
                            compareSelection = next
                            if (next.size == 2) {
                                val first = sessions.firstOrNull { it.id == next[0] }
                                val second = sessions.firstOrNull { it.id == next[1] }
                                if (first != null && second != null) {
                                    route = BenchmarkRoute.Compare(first, second)
                                }
                            }
                        } else {
                            route = BenchmarkRoute.Detail(session)
                        }
                    },
                    onBack = onBack
                )
            }
        }
    }
}

@Composable
private fun BenchmarkListView(
    sessions: List<BenchmarkSession>,
    isLoading: Boolean,
    compareMode: Boolean,
    compareSelection: List<String>,
    selectedPkgFilter: String?,
    onToggleCompareMode: () -> Unit,
    onSelectPkgFilter: (String?) -> Unit,
    onRefresh: () -> Unit,
    onSessionClick: (BenchmarkSession) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val distinctPackages = remember(sessions) {
        sessions.map { it.packageName }.distinct()
    }
    val visibleSessions = remember(sessions, selectedPkgFilter) {
        if (selectedPkgFilter == null) sessions else sessions.filter { it.packageName == selectedPkgFilter }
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
                            onBack = if (compareMode) onToggleCompareMode else onBack,
                            contentDescription = stringResource(R.string.action_back)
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
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleCompareMode()
                                }
                            ) {
                                Icon(
                                    imageVector = if (compareMode) Icons.Rounded.Close else Icons.Rounded.CompareArrows,
                                    contentDescription = "Compare",
                                    tint = if (compareMode) scheme.primary else scheme.onSurface
                                )
                            }
                        }
                        if (!compareMode) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRefresh()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh"
                                )
                            }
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
            if (distinctPackages.size >= 2) {
                item(key = "pkg_filter_row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        item(key = "filter_all") {
                            BenchFilterPill(
                                label = localizedLabel("Semua", "All"),
                                selected = selectedPkgFilter == null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectPkgFilter(null)
                                }
                            )
                        }
                        items(distinctPackages, key = { it }) { pkg ->
                            val label = remember(pkg) { resolveBenchAppLabel(context, pkg) }
                            BenchFilterPill(
                                label = label,
                                selected = selectedPkgFilter == pkg,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectPkgFilter(if (selectedPkgFilter == pkg) null else pkg)
                                }
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularWavyProgressIndicator(color = scheme.primary)
                    }
                }
            } else if (visibleSessions.isEmpty()) {
                item(key = "empty") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LocalCornerRadius.current))
                            .background(scheme.surfaceContainerLow)
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(scheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LuminaBenchmarkIcon,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = localizedLabel("Belum ada data benchmark", "No benchmark sessions yet"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface
                        )
                        Text(
                            text = localizedLabel(
                                "Aktifkan Rekam Benchmark di profil game pada menu Aplikasi, atau ketuk angka FPS di Floating HUD saat bermain.",
                                "Enable Record Benchmark inside a game profile in Apps, or tap the FPS pill in Floating HUD while playing."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                item(key = "history_header") {
                    BenchSectionHeader(
                        title = localizedLabel(
                            "Riwayat Sesi (${visibleSessions.size})",
                            "Session History (${visibleSessions.size})"
                        )
                    )
                }

                itemsIndexed(visibleSessions, key = { _, item -> item.id }) { index, session ->
                    val isSelected = session.id in compareSelection
                    val appLabel = remember(session.packageName) {
                        resolveBenchAppLabel(context, session.packageName)
                    }
                    if (index > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    BenchmarkHistoryRow(
                        session = session,
                        appLabel = appLabel,
                        shape = connectedContainerShape(index = index, count = visibleSessions.size),
                        compareMode = compareMode,
                        selected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSessionClick(session)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BenchmarkHistoryRow(
    session: BenchmarkSession,
    appLabel: String,
    shape: Shape,
    compareMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow,
        animationSpec = tween(180),
        label = "benchHistoryBg"
    )
    val borderMod = if (selected) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.975f))
            .then(borderMod)
            .clip(shape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            BenchAppIcon(packageName = session.packageName, size = 44.dp)
            if (compareMode && selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = appLabel,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatBenchDate(session.startMs)} · ${formatBenchDuration(session.durationS)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${shortProfileName(session.profile)} · 1% Low ${fmt1(session.onePercentLow)} · ${fmt1(session.tempMax)}°C",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = fmt1(session.avgFps),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.primary,
                maxLines = 1
            )
            Text(
                text = "FPS · ${session.targetHz}Hz",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BenchmarkDetailView(
    session: BenchmarkSession,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val appLabel = remember(session.packageName) { resolveBenchAppLabel(context, session.packageName) }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val stability = remember(session) { computeStabilityBands(session) }
    var showDeleteSheet by remember { mutableStateOf(false) }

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
                SessionAppIdentityCard(
                    session = session,
                    appLabel = appLabel,
                    shape = RoundedCornerShape(LocalCornerRadius.current)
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
                        shape = connectedContainerShape(index = 1, count = 2)
                    )
                }
            }

            item(key = "stability_accent_card") {
                Spacer(modifier = Modifier.height(10.dp))
                StabilityAccentCard(
                    highPct = stability.first,
                    midPct = stability.second,
                    lowPct = stability.third,
                    shape = RoundedCornerShape(LocalCornerRadius.current)
                )
            }

            item(key = "session_breakdown") {
                BenchSectionHeader(title = localizedLabel("Rincian Sesi", "Session Details"))
                val formattedFrames = remember(session.frames) {
                    NumberFormat.getIntegerInstance(Locale.getDefault()).format(session.frames)
                }
                val jankAccent = if (session.jankCount > 20) scheme.error else scheme.tertiary
                val tempAccent = when {
                    session.tempAvg >= 43f -> scheme.error
                    session.tempAvg >= 39f -> scheme.tertiary
                    else -> scheme.secondary
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompactMetricRow(
                        index = 0,
                        count = 5,
                        icon = Icons.Rounded.AvTimer,
                        label = "Frametime",
                        value = "${fmt1(session.avgFrametimeMs)} ms",
                        iconTint = scheme.primary,
                        valueColor = scheme.onSurface
                    )
                    CompactMetricRow(
                        index = 1,
                        count = 5,
                        icon = Icons.Rounded.Speed,
                        label = localizedLabel("FPS Terendah", "Lowest FPS"),
                        value = "${fmt1(session.minFps)} FPS",
                        iconTint = scheme.secondary,
                        valueColor = scheme.onSurface
                    )
                    CompactMetricRow(
                        index = 2,
                        count = 5,
                        icon = Icons.Rounded.WarningAmber,
                        label = "Jank",
                        value = "${session.jankCount}",
                        iconTint = jankAccent,
                        valueColor = if (session.jankCount > 20) scheme.error else scheme.onSurface
                    )
                    CompactMetricRow(
                        index = 3,
                        count = 5,
                        icon = Icons.Rounded.DeviceThermostat,
                        label = localizedLabel("Suhu Rata-rata", "Average Temp"),
                        value = "${fmt1(session.tempAvg)}°C",
                        iconTint = tempAccent,
                        valueColor = scheme.onSurface
                    )
                    CompactMetricRow(
                        index = 4,
                        count = 5,
                        icon = Icons.Rounded.Layers,
                        label = localizedLabel("Total Frame", "Total Frames"),
                        value = formattedFrames,
                        iconTint = scheme.primary,
                        valueColor = scheme.onSurface
                    )
                }
            }
        }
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
private fun SessionAppIdentityCard(
    session: BenchmarkSession,
    appLabel: String,
    shape: Shape
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BenchAppIcon(packageName = session.packageName, size = 42.dp)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = appLabel,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatBenchDate(session.startMs)} · ${formatBenchDuration(session.durationS)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = CircleShape,
            color = scheme.primaryContainer
        ) {
            Text(
                text = shortProfileName(session.profile),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onPrimaryContainer,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
    val fg = scheme.onPrimaryContainer

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 14.dp),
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
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor.copy(alpha = 0.78f),
            maxLines = 1
        )
    }
}

@Composable
private fun StabilityAccentCard(
    highPct: Int,
    midPct: Int,
    lowPct: Int,
    shape: Shape
) {
    val scheme = MaterialTheme.colorScheme
    val fg = scheme.onTertiaryContainer

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.tertiaryContainer)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(fg.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = localizedLabel("Stabilitas Frame", "Frame Stability"),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "$highPct%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontFeatureSettings = "tnum"
                ),
                color = fg,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(fg.copy(alpha = 0.16f))
        ) {
            if (highPct > 0) {
                Box(
                    modifier = Modifier
                        .weight(highPct.toFloat())
                        .fillMaxHeight()
                        .background(fg)
                )
            }
            if (midPct > 0) {
                Box(
                    modifier = Modifier
                        .weight(midPct.toFloat())
                        .fillMaxHeight()
                        .background(fg.copy(alpha = 0.55f))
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
            BenchLegendDot(fg, localizedLabel("Stabil $highPct%", "Stable $highPct%"), fg.copy(alpha = 0.82f))
            BenchLegendDot(fg.copy(alpha = 0.55f), localizedLabel("Sedang $midPct%", "Mid $midPct%"), fg.copy(alpha = 0.82f))
            BenchLegendDot(scheme.error, localizedLabel("Drop $lowPct%", "Drop $lowPct%"), fg.copy(alpha = 0.82f))
        }
    }
}

@Composable
private fun InteractiveTelemetryChartCard(
    session: BenchmarkSession,
    shape: Shape
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val timeline = session.timeline
    var activeOverlay by remember { mutableStateOf<ChartOverlayMetric?>(ChartOverlayMetric.TEMP) }
    var selectedIdx by remember(timeline) { mutableIntStateOf(-1) }
    val activePoint = timeline.getOrNull(selectedIdx)

    val overlayColor = when (activeOverlay) {
        ChartOverlayMetric.TEMP -> scheme.error
        ChartOverlayMetric.FRAMETIME -> scheme.tertiary
        null -> Color.Transparent
    }

    val maxFrametimeAxis = remember(timeline) {
        val peak = timeline.maxOfOrNull { it.frametimeMs } ?: 33f
        val rounded = (ceil(peak / 10f) * 10f).coerceAtLeast(30f).coerceAtMost(120f)
        rounded
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "chip_fps") {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(scheme.primary)
                    )
                    Text(
                        text = "FPS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.primary
                    )
                }
            }
            item(key = "chip_temp") {
                ChartOverlayChip(
                    label = localizedLabel("Suhu", "Temp"),
                    accent = scheme.error,
                    selected = activeOverlay == ChartOverlayMetric.TEMP,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeOverlay = if (activeOverlay == ChartOverlayMetric.TEMP) null else ChartOverlayMetric.TEMP
                    }
                )
            }
            item(key = "chip_frametime") {
                ChartOverlayChip(
                    label = "Frametime",
                    accent = scheme.tertiary,
                    selected = activeOverlay == ChartOverlayMetric.FRAMETIME,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeOverlay = if (activeOverlay == ChartOverlayMetric.FRAMETIME) null else ChartOverlayMetric.FRAMETIME
                    }
                )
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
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
                        Text(text = "${yMaxFps.roundToInt()}", style = axisStyle, color = scheme.onSurfaceVariant)
                        Text(text = "${(yMaxFps / 2f).roundToInt()}", style = axisStyle, color = scheme.onSurfaceVariant)
                        Text(text = "0", style = axisStyle, color = scheme.onSurfaceVariant)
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
                                    selectedIdx = if (selectedIdx == idx) -1 else idx
                                }
                            }
                            .pointerInput(timeline) {
                                detectHorizontalDragGestures(
                                    onDragEnd = { selectedIdx = -1 },
                                    onDragCancel = { selectedIdx = -1 }
                                ) { change, _ ->
                                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    selectedIdx = (frac * (timeline.size - 1)).roundToInt()
                                }
                            }
                    ) {
                        val topPad = 10.dp.toPx()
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
                        val fillPath = Path()
                        val overlayPath = Path()
                        timeline.forEachIndexed { i, pt ->
                            val x = i * stepX
                            val yFps = topPad + (1f - (pt.fps / yMaxFps).coerceIn(0f, 1f)) * plotH
                            val overlayNorm = when (activeOverlay) {
                                ChartOverlayMetric.TEMP -> ((pt.tempC - 25f) / 30f).coerceIn(0f, 1f)
                                ChartOverlayMetric.FRAMETIME -> (pt.frametimeMs / maxFrametimeAxis).coerceIn(0f, 1f)
                                null -> 0f
                            }
                            val yOverlay = topPad + (1f - overlayNorm) * plotH

                            if (i == 0) {
                                fpsPath.moveTo(x, yFps)
                                fillPath.moveTo(x, topPad + plotH)
                                fillPath.lineTo(x, yFps)
                                overlayPath.moveTo(x, yOverlay)
                            } else {
                                fpsPath.lineTo(x, yFps)
                                fillPath.lineTo(x, yFps)
                                overlayPath.lineTo(x, yOverlay)
                            }
                        }
                        fillPath.lineTo(w, topPad + plotH)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(fpsColor.copy(alpha = 0.22f), Color.Transparent),
                                startY = topPad,
                                endY = topPad + plotH
                            )
                        )

                        if (activeOverlay != null) {
                            drawPath(
                                path = overlayPath,
                                color = overlayColor.copy(alpha = 0.80f),
                                style = Stroke(
                                    width = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        drawPath(
                            path = fpsPath,
                            color = fpsColor,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        if (selectedIdx in timeline.indices) {
                            val x = selectedIdx * stepX
                            val pt = timeline[selectedIdx]
                            val yFps = topPad + (1f - (pt.fps / yMaxFps).coerceIn(0f, 1f)) * plotH
                            drawLine(
                                color = fpsColor.copy(alpha = 0.45f),
                                start = Offset(x, topPad),
                                end = Offset(x, topPad + plotH),
                                strokeWidth = 1.2.dp.toPx()
                            )
                            drawCircle(color = fpsColor.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = Offset(x, yFps))
                            drawCircle(color = fpsColor, radius = 3.5.dp.toPx(), center = Offset(x, yFps))
                        }
                    }

                    if (activeOverlay != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val (topLabel, midLabel, lowLabel) = when (activeOverlay) {
                            ChartOverlayMetric.TEMP -> Triple("55°", "40°", "25°")
                            ChartOverlayMetric.FRAMETIME -> Triple(
                                "${maxFrametimeAxis.roundToInt()}ms",
                                "${(maxFrametimeAxis / 2f).roundToInt()}ms",
                                "0"
                            )
                            null -> Triple("", "", "")
                        }
                        Column(
                            modifier = Modifier
                                .width(28.dp)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(text = topLabel, style = axisStyle, color = overlayColor.copy(alpha = 0.85f))
                            Text(text = midLabel, style = axisStyle, color = overlayColor.copy(alpha = 0.85f))
                            Text(text = lowLabel, style = axisStyle, color = overlayColor.copy(alpha = 0.85f))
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
                        val overlayPart = when (activeOverlay) {
                            ChartOverlayMetric.TEMP -> " · ${fmt1(pt.tempC)}°C"
                            ChartOverlayMetric.FRAMETIME -> " · ${fmt1(pt.frametimeMs)} ms"
                            null -> ""
                        }
                        Surface(
                            shape = CircleShape,
                            color = scheme.surfaceContainerHighest,
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = "${selectedIdx}s · ${fmt1(pt.fps)} FPS$overlayPart",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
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
                text = "Min ${fmt1(session.minFps)} FPS",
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

@Composable
private fun ChartOverlayChip(
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.16f) else scheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "chartChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) accent else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "chartChipFg"
    )

    Row(
        modifier = Modifier
            .then(pressScale(interactionSource, 0.95f))
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (selected) accent else scheme.onSurfaceVariant.copy(alpha = 0.4f))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactMetricRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    iconTint: Color
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedContainerShape(index = index, count = count))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1
        )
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
                        shape = connectedContainerShape(index = 0, count = 2)
                    )
                    CompareSessionStrip(
                        tag = "B",
                        appLabel = labelB,
                        session = second,
                        containerColor = scheme.tertiaryContainer,
                        contentColor = scheme.onTertiaryContainer,
                        shape = connectedContainerShape(index = 1, count = 2)
                    )
                }
            }

            item(key = "compare_chart") {
                BenchSectionHeader(title = localizedLabel("Kurva FPS", "FPS Curve"))
                CompareTimelineCard(first = first, second = second)
            }

            item(key = "compare_metrics") {
                BenchSectionHeader(title = localizedLabel("Perbandingan Metrik", "Metrics Comparison"))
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
private fun CompareSessionStrip(
    tag: String,
    appLabel: String,
    session: BenchmarkSession,
    containerColor: Color,
    contentColor: Color,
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
        BenchAppIcon(packageName = session.packageName, size = 36.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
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
            Text(
                text = "Sesi $tag · ${shortProfileName(session.profile)} · ${formatBenchDate(session.startMs)} · ${formatBenchDuration(session.durationS)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = contentColor.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = contentColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = "${fmt1(session.avgFps)} FPS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = contentColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalCornerRadius.current))
            .background(scheme.surfaceContainerLow)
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
                Text(text = "${yMaxFps.roundToInt()}", style = axisStyle, color = scheme.onSurfaceVariant)
                Text(text = "${(yMaxFps / 2f).roundToInt()}", style = axisStyle, color = scheme.onSurfaceVariant)
                Text(text = "0", style = axisStyle, color = scheme.onSurfaceVariant)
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

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BenchLegendDot(colorA, "A · ${shortProfileName(first.profile)}")
            BenchLegendDot(colorB, "B · ${shortProfileName(second.profile)}")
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
        containerColor = Color.Transparent,
        shape = sheetShape,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0.dp) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(scheme.surfaceContainerLow)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(32.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f))
            )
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
private fun BenchSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Normal
        ),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = 12.dp,
            bottom = 6.dp
        )
    )
}

@Composable
private fun BenchFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "benchFilterBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "benchFilterFg"
    )

    Box(
        modifier = Modifier
            .then(pressScale(interactionSource, 0.95f))
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1
        )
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
private fun BenchAppIcon(packageName: String, size: Dp) {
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
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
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

private fun resolveBenchAppLabel(context: Context, pkg: String): String {
    return runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)
}

private fun shortProfileName(profile: String): String = when (profile.trim().lowercase(Locale.ROOT)) {
    "performance lite", "performance_lite", "performance-lite" -> "Perf Lite"
    else -> profile
}

private fun fmt1(value: Float): String = String.format(Locale.US, "%.1f", value)

private fun formatBenchDate(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(epochMs))
}

private fun formatBenchDuration(seconds: Long): String {
    val m = seconds / 60L
    val s = seconds % 60L
    return if (m > 0L) "${m}m ${s}s" else "${s}s"
}
