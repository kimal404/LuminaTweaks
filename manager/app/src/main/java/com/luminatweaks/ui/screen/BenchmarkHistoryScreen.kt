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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.data.BenchmarkRepository
import com.luminatweaks.data.BenchmarkSession
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalCornerRadius
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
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

private sealed interface BenchmarkRoute {
    data object History : BenchmarkRoute
    data class Detail(val session: BenchmarkSession) : BenchmarkRoute
    data class Compare(
        val first: BenchmarkSession,
        val second: BenchmarkSession,
        val returnToDetail: BenchmarkSession? = null
    ) : BenchmarkRoute
}

@Composable
internal fun BenchmarkScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<BenchmarkSession>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var route by remember { mutableStateOf<BenchmarkRoute>(BenchmarkRoute.History) }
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

    BackHandler(enabled = route !is BenchmarkRoute.History || compareMode) {
        when (val current = route) {
            is BenchmarkRoute.Compare -> {
                route = current.returnToDetail?.let { BenchmarkRoute.Detail(it) } ?: BenchmarkRoute.History
                compareSelection = emptyList()
                compareMode = false
            }
            is BenchmarkRoute.Detail -> route = BenchmarkRoute.History
            BenchmarkRoute.History -> {
                compareMode = false
                compareSelection = emptyList()
            }
        }
    }

    LuminaDrillTransition(
        targetState = route,
        isForward = { from, to ->
            (from is BenchmarkRoute.History && to !is BenchmarkRoute.History) ||
                (from is BenchmarkRoute.Detail && to is BenchmarkRoute.Compare)
        }
    ) { current ->
        when (current) {
            is BenchmarkRoute.Detail -> {
                val otherSessions = remember(sessions, current.session.id, current.session.packageName) {
                    sessions
                        .filter { it.id != current.session.id }
                        .sortedWith(
                            compareByDescending<BenchmarkSession> { it.packageName == current.session.packageName }
                                .thenByDescending { it.startMs }
                        )
                }
                BenchmarkDetailView(
                    session = current.session,
                    otherSessions = otherSessions,
                    onCompareWith = { other ->
                        route = BenchmarkRoute.Compare(
                            first = current.session,
                            second = other,
                            returnToDetail = current.session
                        )
                    },
                    onDelete = {
                        val targetId = current.session.id
                        route = BenchmarkRoute.History
                        scope.launch {
                            BenchmarkRepository.deleteSession(targetId)
                            sessions = BenchmarkRepository.loadSessions()
                        }
                    },
                    onBack = { route = BenchmarkRoute.History }
                )
            }
            is BenchmarkRoute.Compare -> {
                BenchmarkCompareView(
                    first = current.first,
                    second = current.second,
                    onBack = {
                        route = current.returnToDetail?.let { BenchmarkRoute.Detail(it) } ?: BenchmarkRoute.History
                        compareSelection = emptyList()
                        compareMode = false
                    }
                )
            }
            BenchmarkRoute.History -> {
                BenchmarkHistoryView(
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
private fun BenchmarkHistoryView(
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
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        item(key = "filter_all") {
                            FilterChip(
                                selected = selectedPkgFilter == null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectPkgFilter(null)
                                },
                                label = { Text(localizedLabel("Semua", "All")) }
                            )
                        }
                        items(distinctPackages, key = { it }) { pkg ->
                            val label = remember(pkg) { resolveBenchAppLabel(context, pkg) }
                            FilterChip(
                                selected = selectedPkgFilter == pkg,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectPkgFilter(if (selectedPkgFilter == pkg) null else pkg)
                                },
                                label = { Text(label) }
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
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(LocalCornerRadius.current),
                        color = scheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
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
                }
            } else {
                item(key = "history_header") {
                    BenchSectionHeader(
                        title = localizedLabel("Riwayat Sesi", "Session History"),
                        badge = visibleSessions.size.toString()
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
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            BenchAppIcon(packageName = session.packageName, size = 46.dp)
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
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = appLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatBenchDate(session.startMs)} · ${formatBenchDuration(session.durationS)}",
                style = MaterialTheme.typography.labelMedium.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Badge(
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer
                ) {
                    Text(
                        text = shortProfileName(session.profile),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = "1% ${fmt1(session.onePercentLow)} · ${fmt1(session.tempMax)}°C",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                text = "AVG FPS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
