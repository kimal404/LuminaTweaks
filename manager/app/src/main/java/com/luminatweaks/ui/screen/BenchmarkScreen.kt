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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminatweaks.R
import com.luminatweaks.data.BenchmarkPoint
import com.luminatweaks.data.BenchmarkRepository
import com.luminatweaks.data.BenchmarkSession
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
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
                    onSelectPkgFilter = { selectedPkgFilter = it },
                    onToggleCompareMode = {
                        compareMode = !compareMode
                        compareSelection = emptyList()
                    },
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
    onSelectPkgFilter: (String?) -> Unit,
    onToggleCompareMode: () -> Unit,
    onRefresh: () -> Unit,
    onSessionClick: (BenchmarkSession) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val uniquePackages = remember(sessions) {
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
                            onBack = {
                                if (compareMode) onToggleCompareMode() else onBack()
                            },
                            contentDescription = stringResource(R.string.setup_back)
                        )
                    },
                    title = {
                        Text(
                            text = if (compareMode) {
                                localizedLabel(
                                    "Bandingkan (${compareSelection.size}/2)",
                                    "Compare (${compareSelection.size}/2)"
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
                            val tint by animateColorAsState(
                                targetValue = if (compareMode) scheme.primary else scheme.onSurfaceVariant,
                                label = "compareTint"
                            )
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleCompareMode()
                                }
                            ) {
                                Icon(
                                    imageVector = if (compareMode) Icons.Rounded.Close else Icons.Rounded.CompareArrows,
                                    contentDescription = localizedLabel("Bandingkan", "Compare"),
                                    tint = tint
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRefresh()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = localizedLabel("Muat ulang", "Refresh"),
                                tint = scheme.onSurfaceVariant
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
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item(key = "compare_banner") {
                AnimatedVisibility(
                    visible = compareMode,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(scheme.secondaryContainer)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(scheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CompareArrows,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = localizedLabel("Mode Bandingkan Aktif", "Compare Mode Active"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSecondaryContainer
                            )
                            Text(
                                text = localizedLabel(
                                    "Pilih dua sesi untuk melihat selisih FPS dan suhu",
                                    "Pick two sessions to inspect FPS and thermal deltas"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSecondaryContainer.copy(alpha = 0.8f)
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
            } else if (sessions.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(scheme.surfaceContainerLow)
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(scheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LuminaBenchmarkIcon,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = localizedLabel("Belum Ada Riwayat Benchmark", "No Benchmark Sessions Yet"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = localizedLabel(
                                "Aktifkan Rekam Benchmark di Profil Aplikasi untuk merekam otomatis, atau ketuk teks FPS di Floating HUD saat bermain.",
                                "Enable Record Benchmark inside an App Profile for automatic capture, or tap the FPS text in Floating HUD while playing."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                if (uniquePackages.size >= 2) {
                    item(key = "pkg_filters") {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "filter_all") {
                                ExpressiveFilterPill(
                                    label = localizedLabel("Semua (${sessions.size})", "All (${sessions.size})"),
                                    selected = selectedPkgFilter == null,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPkgFilter(null)
                                    }
                                )
                            }
                            items(uniquePackages, key = { it }) { pkg ->
                                val label = remember(pkg) { resolveAppLabel(context, pkg) }
                                ExpressiveFilterPill(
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

                item(key = "history_header") {
                    BenchmarkSectionHeader(
                        title = localizedLabel(
                            "Riwayat Sesi (${visibleSessions.size})",
                            "Session History (${visibleSessions.size})"
                        ),
                        topPadding = 4.dp
                    )
                }

                itemsIndexed(visibleSessions, key = { _, item -> item.id }) { index, session ->
                    val slotIdx = compareSelection.indexOf(session.id)
                    val appLabel = remember(session.packageName) {
                        resolveAppLabel(context, session.packageName)
                    }
                    BenchmarkSessionRow(
                        session = session,
                        appLabel = appLabel,
                        index = index,
                        count = visibleSessions.size,
                        compareSlot = if (slotIdx >= 0) slotIdx else null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSessionClick(session)
                        }
                    )
                    if (index < visibleSessions.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow,
        label = "pillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        label = "pillFg"
    )

    Row(
        modifier = Modifier
            .then(pressScale(interactionSource, 0.96f))
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BenchmarkSessionRow(
    session: BenchmarkSession,
    appLabel: String,
    index: Int,
    count: Int,
    compareSlot: Int?,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)
    val interactionSource = remember { MutableInteractionSource() }
    val isSelected = compareSlot != null
    val bg by animateColorAsState(
        targetValue = if (isSelected) scheme.secondaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow,
        label = "rowBg"
    )
    val borderMod = if (isSelected) {
        Modifier.border(1.5.dp, scheme.primary, shape)
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.975f))
            .then(borderMod)
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center
        ) {
            AppIconSquircle(packageName = session.packageName, size = 44.dp, radius = 14.dp)
            if (compareSlot != null) {
                val badgeColor = if (compareSlot == 0) scheme.primary else scheme.tertiary
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(badgeColor.copy(alpha = 0.88f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (compareSlot == 0) "A" else "B",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (compareSlot == 0) scheme.onPrimary else scheme.onTertiary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = appLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatBenchDate(session.startMs)} · ${formatDuration(session.durationS)} · ${session.profile}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "1% Low ${String.format(Locale.US, "%.1f", session.onePercentLow)} · ${String.format(Locale.US, "%.1f°C", session.tempMax)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = String.format(Locale.US, "%.1f", session.avgFps),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = scheme.primary,
                maxLines = 1
            )
            Text(
                text = "FPS · ${session.targetHz}Hz",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
    val appLabel = remember(session.packageName) { resolveAppLabel(context, session.packageName) }
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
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
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showDeleteSheet = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = localizedLabel("Hapus sesi", "Delete session"),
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
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item(key = "hero_card") {
                BenchmarkHeroCard(
                    session = session,
                    appLabel = appLabel,
                    stability = stability
                )
            }

            item(key = "chart_section") {
                BenchmarkSectionHeader(
                    title = localizedLabel("Grafik Telemetri", "Telemetry Timeline")
                )
                InteractiveTimelineCard(
                    timeline = session.timeline,
                    targetHz = session.targetHz,
                    minFps = session.minFps,
                    maxTemp = session.tempMax
                )
            }

            item(key = "metrics_section") {
                BenchmarkSectionHeader(
                    title = localizedLabel("Rincian Performa", "Performance Breakdown")
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TelemetryMetricRow(
                        index = 0,
                        count = 4,
                        icon = Icons.Rounded.Speed,
                        title = "1% Low",
                        subtitle = localizedLabel(
                            "FPS terendah tercatat ${String.format(Locale.US, "%.1f", session.minFps)}",
                            "Lowest recorded ${String.format(Locale.US, "%.1f", session.minFps)} FPS"
                        ),
                        value = "${String.format(Locale.US, "%.1f", session.onePercentLow)} FPS",
                        valueColor = scheme.primary
                    )
                    TelemetryMetricRow(
                        index = 1,
                        count = 4,
                        icon = Icons.Rounded.AvTimer,
                        title = localizedLabel("Rata-rata Frametime", "Average Frametime"),
                        subtitle = localizedLabel(
                            "${session.frames} total frame direkam",
                            "${session.frames} total frames captured"
                        ),
                        value = String.format(Locale.US, "%.1f ms", session.avgFrametimeMs),
                        valueColor = scheme.onSurface
                    )
                    TelemetryMetricRow(
                        index = 2,
                        count = 4,
                        icon = Icons.Rounded.WarningAmber,
                        title = localizedLabel("Lonjakan Frame (Jank)", "Frame Jank"),
                        subtitle = localizedLabel(
                            "Frame > 20 ms & > 2× rata-rata",
                            "Frames > 20 ms & > 2× moving average"
                        ),
                        value = "${session.jankCount}",
                        valueColor = if (session.jankCount > 25) scheme.error else scheme.onSurface
                    )
                    TelemetryMetricRow(
                        index = 3,
                        count = 4,
                        icon = Icons.Rounded.DeviceThermostat,
                        title = localizedLabel("Suhu Puncak", "Peak Temperature"),
                        subtitle = localizedLabel(
                            "Rata-rata sesi ${String.format(Locale.US, "%.1f°C", session.tempAvg)}",
                            "Session average ${String.format(Locale.US, "%.1f°C", session.tempAvg)}"
                        ),
                        value = String.format(Locale.US, "%.1f°C", session.tempMax),
                        valueColor = if (session.tempMax >= 44f) scheme.error else scheme.onSurface
                    )
                }
            }
        }
    }

    DeleteSessionConfirmSheet(
        show = showDeleteSheet,
        appLabel = appLabel,
        dateLabel = formatBenchDate(session.startMs),
        onConfirm = {
            showDeleteSheet = false
            onDelete()
        },
        onDismiss = { showDeleteSheet = false }
    )
}

@Composable
private fun BenchmarkHeroCard(
    session: BenchmarkSession,
    appLabel: String,
    stability: Triple<Int, Int, Int>
) {
    val scheme = MaterialTheme.colorScheme
    val modeLabel = if (session.mode.equals("auto", ignoreCase = true)) {
        localizedLabel("Otomatis", "Auto")
    } else {
        localizedLabel("Manual", "Manual")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(scheme.surfaceContainerLow)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconSquircle(packageName = session.packageName, size = 44.dp, radius = 14.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatBenchDate(session.startMs)} · ${formatDuration(session.durationS)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = scheme.secondaryContainer
            ) {
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = localizedLabel("Rata-rata FPS", "Average FPS"),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f", session.avgFps),
                        style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = scheme.primary
                    )
                    Text(
                        text = "/ ${session.targetHz} Hz",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HeroTagPill(text = session.profile, accent = scheme.primary)
                HeroTagPill(text = session.backend.uppercase(Locale.US), accent = scheme.onSurfaceVariant)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = localizedLabel("Stabilitas Frame", "Frame Stability"),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                Text(
                    text = localizedLabel("${stability.first}% stabil", "${stability.first}% steady"),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (stability.first > 0) {
                    Box(
                        modifier = Modifier
                            .weight(stability.first.toFloat())
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(scheme.primary)
                    )
                }
                if (stability.second > 0) {
                    Box(
                        modifier = Modifier
                            .weight(stability.second.toFloat())
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(scheme.tertiary)
                    )
                }
                if (stability.third > 0) {
                    Box(
                        modifier = Modifier
                            .weight(stability.third.toFloat())
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(scheme.error)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ChartLegendDot(scheme.primary, localizedLabel("Stabil ${stability.first}%", "Steady ${stability.first}%"))
                ChartLegendDot(scheme.tertiary, localizedLabel("Sedang ${stability.second}%", "Mid ${stability.second}%"))
                ChartLegendDot(scheme.error, localizedLabel("Drop ${stability.third}%", "Drop ${stability.third}%"))
            }
        }
    }
}

@Composable
private fun HeroTagPill(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TelemetryMetricRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: String,
    valueColor: Color
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun InteractiveTimelineCard(
    timeline: List<BenchmarkPoint>,
    targetHz: Int,
    minFps: Float,
    maxTemp: Float
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var selectedIdx by remember(timeline) { mutableIntStateOf(-1) }
    var showTemp by remember { mutableStateOf(true) }
    val activePoint = timeline.getOrNull(selectedIdx)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(scheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (showTemp) {
                        localizedLabel("FPS & Suhu", "FPS & Thermals")
                    } else {
                        localizedLabel("Kurva FPS", "FPS Curve")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface
                )
                Text(
                    text = localizedLabel(
                        "Min ${String.format(Locale.US, "%.1f", minFps)} FPS · Puncak ${String.format(Locale.US, "%.1f°C", maxTemp)}",
                        "Min ${String.format(Locale.US, "%.1f", minFps)} FPS · Peak ${String.format(Locale.US, "%.1f°C", maxTemp)}"
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.surfaceContainer)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ChartTogglePill(
                    label = "FPS",
                    selected = !showTemp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showTemp = false
                    }
                )
                ChartTogglePill(
                    label = localizedLabel("+ Suhu", "+ Temp"),
                    selected = showTemp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showTemp = true
                    }
                )
            }
        }

        AnimatedContent(
            targetState = activePoint to selectedIdx,
            transitionSpec = {
                fadeIn(spring(stiffness = Spring.StiffnessMedium)) togetherWith
                    fadeOut(spring(stiffness = Spring.StiffnessMedium))
            },
            label = "scrubReadout"
        ) { (pt, idx) ->
            if (pt != null && idx >= 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.secondaryContainer.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${idx}s",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSecondaryContainer
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", pt.fps)} FPS · ${String.format(Locale.US, "%.1f", pt.frametimeMs)} ms",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f°C", pt.tempC),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.error
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = localizedLabel("Sentuh atau geser grafik untuk inspeksi", "Tap or drag chart to inspect"),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant
                    )
                    Text(
                        text = "${timeline.size}s",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }

        if (timeline.size < 2) {
            Text(
                text = localizedLabel("Data timeline terlalu singkat", "Timeline data is too short"),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        } else {
            val fpsColor = scheme.primary
            val tempColor = scheme.error
            val gridColor = scheme.outlineVariant.copy(alpha = 0.28f)
            val targetColor = scheme.primary.copy(alpha = 0.4f)
            val maxFps = maxOf(targetHz.toFloat(), timeline.maxOf { it.fps }, 60f)
            val ceilFps = ((maxFps / 10f).roundToInt() * 10f).coerceAtLeast(targetHz.toFloat())

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp, bottom = 6.dp)
                        .pointerInput(timeline) {
                            detectTapGestures { offset ->
                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val next = (frac * (timeline.size - 1)).roundToInt()
                                if (next != selectedIdx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIdx = next
                                }
                            }
                        }
                        .pointerInput(timeline) {
                            detectHorizontalDragGestures { change, _ ->
                                val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val next = (frac * (timeline.size - 1)).roundToInt()
                                if (next != selectedIdx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIdx = next
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val stepX = w / (timeline.size - 1).coerceAtLeast(1)

                    for (i in 0..2) {
                        val y = h * (i / 2f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                    }

                    val targetY = h - (targetHz.toFloat() / ceilFps).coerceIn(0f, 1f) * h
                    drawLine(
                        color = targetColor,
                        start = Offset(0f, targetY),
                        end = Offset(w, targetY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    val fpsPath = Path()
                    val fillPath = Path()
                    val tempPath = Path()
                    timeline.forEachIndexed { i, pt ->
                        val x = i * stepX
                        val yFps = h - (pt.fps / ceilFps).coerceIn(0f, 1f) * h
                        val yTemp = h - ((pt.tempC - 25f) / 30f).coerceIn(0f, 1f) * h
                        if (i == 0) {
                            fpsPath.moveTo(x, yFps)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, yFps)
                            tempPath.moveTo(x, yTemp)
                        } else {
                            fpsPath.lineTo(x, yFps)
                            fillPath.lineTo(x, yFps)
                            tempPath.lineTo(x, yTemp)
                        }
                    }
                    fillPath.lineTo(w, h)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(fpsColor.copy(alpha = 0.24f), Color.Transparent),
                            startY = 0f,
                            endY = h
                        )
                    )

                    if (showTemp) {
                        drawPath(
                            path = tempPath,
                            color = tempColor.copy(alpha = 0.8f),
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    drawPath(
                        path = fpsPath,
                        color = fpsColor,
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    if (selectedIdx in timeline.indices) {
                        val pt = timeline[selectedIdx]
                        val x = selectedIdx * stepX
                        val yFps = h - (pt.fps / ceilFps).coerceIn(0f, 1f) * h
                        drawLine(
                            color = scheme.onSurface.copy(alpha = 0.3f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        if (showTemp) {
                            val yTemp = h - ((pt.tempC - 25f) / 30f).coerceIn(0f, 1f) * h
                            drawCircle(color = tempColor.copy(alpha = 0.25f), radius = 6.dp.toPx(), center = Offset(x, yTemp))
                            drawCircle(color = tempColor, radius = 3.2.dp.toPx(), center = Offset(x, yTemp))
                        }
                        drawCircle(color = fpsColor.copy(alpha = 0.25f), radius = 8.dp.toPx(), center = Offset(x, yFps))
                        drawCircle(color = fpsColor, radius = 4.dp.toPx(), center = Offset(x, yFps))
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    AxisLabel("${ceilFps.roundToInt()}")
                    AxisLabel("${(ceilFps / 2f).roundToInt()}")
                    AxisLabel("0")
                }

                if (showTemp) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        AxisLabel("55°", color = tempColor.copy(alpha = 0.8f))
                        AxisLabel("40°", color = tempColor.copy(alpha = 0.65f))
                        AxisLabel("25°", color = tempColor.copy(alpha = 0.65f))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ChartLegendDot(color = fpsColor, label = "FPS (Target ${targetHz}Hz)")
                    if (showTemp) {
                        ChartLegendDot(color = tempColor, label = localizedLabel("Suhu (25–55°C)", "Temp (25–55°C)"))
                    }
                }
                if (selectedIdx >= 0) {
                    Text(
                        text = localizedLabel("Reset", "Clear"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedIdx = -1 }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else Color.Transparent,
        label = "chartToggleBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        label = "chartToggleFg"
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
private fun AxisLabel(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = color
    )
}

@Composable
private fun BenchmarkCompareView(
    first: BenchmarkSession,
    second: BenchmarkSession,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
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
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            item(key = "compare_headers") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompareSessionHeaderRow(
                        index = 0,
                        count = 2,
                        tag = "A",
                        session = first,
                        appLabel = labelA,
                        accent = scheme.primary
                    )
                    CompareSessionHeaderRow(
                        index = 1,
                        count = 2,
                        tag = "B",
                        session = second,
                        appLabel = labelB,
                        accent = scheme.tertiary
                    )
                }
            }

            item(key = "compare_chart") {
                BenchmarkSectionHeader(
                    title = localizedLabel("Perbandingan Kurva", "Curve Comparison")
                )
                CompareTimelineCard(first = first, second = second)
            }

            item(key = "compare_table") {
                BenchmarkSectionHeader(
                    title = localizedLabel("Selisih Metrik (B vs A)", "Metric Delta (B vs A)")
                )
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
private fun CompareSessionHeaderRow(
    index: Int,
    count: Int,
    tag: String,
    session: BenchmarkSession,
    appLabel: String,
    accent: Color
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(connectedContainerShape(index, count))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AppIconSquircle(packageName = session.packageName, size = 34.dp, radius = 10.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = appLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${session.profile} · ${formatBenchDate(session.startMs)} · ${formatDuration(session.durationS)}",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = String.format(Locale.US, "%.1f", session.avgFps),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

@Composable
private fun CompareTimelineCard(
    first: BenchmarkSession,
    second: BenchmarkSession
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val colorA = scheme.primary
    val colorB = scheme.tertiary
    val gridColor = scheme.outlineVariant.copy(alpha = 0.28f)
    val maxFps = maxOf(
        first.targetHz.toFloat(),
        second.targetHz.toFloat(),
        first.timeline.maxOfOrNull { it.fps } ?: 0f,
        second.timeline.maxOfOrNull { it.fps } ?: 0f,
        60f
    )
    val maxLen = maxOf(first.timeline.size, second.timeline.size)
    var scrubIdx by remember(first.id, second.id) { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(scheme.surfaceContainerLow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (scrubIdx >= 0 && maxLen > 1) {
            val ptA = first.timeline.getOrNull(scrubIdx)
            val ptB = second.timeline.getOrNull(scrubIdx)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${scrubIdx}s",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface
                )
                Text(
                    text = "A: ${ptA?.let { String.format(Locale.US, "%.1f", it.fps) } ?: "-"} FPS",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colorA
                )
                Text(
                    text = "B: ${ptB?.let { String.format(Locale.US, "%.1f", it.fps) } ?: "-"} FPS",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colorB
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .pointerInput(first.id, second.id) {
                    detectHorizontalDragGestures { change, _ ->
                        if (maxLen < 2) return@detectHorizontalDragGestures
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val next = (frac * (maxLen - 1)).roundToInt()
                        if (next != scrubIdx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scrubIdx = next
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..2) {
                val y = h * (i / 2f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }

            fun drawCurve(points: List<BenchmarkPoint>, color: Color, fillAlpha: Float) {
                if (points.size < 2) return
                val step = w / (maxLen - 1).coerceAtLeast(1)
                val path = Path()
                val fill = Path()
                points.forEachIndexed { idx, pt ->
                    val x = idx * step
                    val y = h - (pt.fps / maxFps).coerceIn(0f, 1f) * h
                    if (idx == 0) {
                        path.moveTo(x, y)
                        fill.moveTo(x, h)
                        fill.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fill.lineTo(x, y)
                    }
                }
                val endX = (points.lastIndex) * step
                fill.lineTo(endX, h)
                fill.close()
                drawPath(
                    fill,
                    Brush.verticalGradient(listOf(color.copy(alpha = fillAlpha), Color.Transparent), 0f, h)
                )
                drawPath(path, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            drawCurve(first.timeline, colorA, 0.16f)
            drawCurve(second.timeline, colorB, 0.12f)

            if (scrubIdx in 0 until maxLen && maxLen > 1) {
                val x = scrubIdx * (w / (maxLen - 1))
                drawLine(scheme.onSurface.copy(alpha = 0.28f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.2.dp.toPx())
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChartLegendDot(colorA, "A · ${first.profile}")
                ChartLegendDot(colorB, "B · ${second.profile}")
            }
            Text(
                text = localizedLabel("Geser untuk inspeksi", "Drag to inspect"),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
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
    val deltaText = when {
        abs(diff) <= 0.05f -> "0"
        isInt -> "${if (diff > 0) "+" else ""}${diff.roundToInt()}$unit"
        else -> String.format(Locale.US, "%+.1f%s", diff, unit)
    }
    val deltaColor = when {
        bWins -> scheme.primary
        aWins -> scheme.error
        else -> scheme.onSurfaceVariant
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
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (aWins) FontWeight.Bold else FontWeight.Normal,
            color = if (aWins) scheme.primary else scheme.onSurface,
            modifier = Modifier.weight(0.75f),
            textAlign = TextAlign.End
        )
        Text(
            text = fmt(valB),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (bWins) FontWeight.Bold else FontWeight.Normal,
            color = if (bWins) scheme.tertiary else scheme.onSurface,
            modifier = Modifier.weight(0.75f),
            textAlign = TextAlign.End
        )
        Box(
            modifier = Modifier
                .weight(0.8f)
                .padding(start = 8.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = deltaColor.copy(alpha = 0.12f)
            ) {
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = deltaColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun DeleteSessionConfirmSheet(
    show: Boolean,
    appLabel: String,
    dateLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!show) return

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val scheme = MaterialTheme.colorScheme
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    fun dismissAndRun(after: () -> Unit) {
        scope.launch {
            try {
                sheetState.hide()
            } catch (_: CancellationException) {
                return@launch
            }
            if (!sheetState.isVisible) {
                currentOnDismiss()
                after()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = currentOnDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = if (scheme.surfaceContainerLowest == Color.Black) {
            Color.Black.copy(alpha = 0.5f)
        } else {
            scheme.scrim.copy(alpha = 0.32f)
        },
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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(32.dp)
                    .height(4.dp)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape)
            )
            Text(
                text = localizedLabel("Hapus Sesi Benchmark?", "Delete Benchmark Session?"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Text(
                text = localizedLabel(
                    "Rekaman $appLabel ($dateLabel) akan dihapus permanen dari penyimpanan.",
                    "The $appLabel session ($dateLabel) will be permanently removed."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val cancelInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(pressScale(cancelInteraction, 0.96f))
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerHigh)
                        .clickable(
                            interactionSource = cancelInteraction,
                            indication = null
                        ) { dismissAndRun {} }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = localizedLabel("Batal", "Cancel"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface
                    )
                }

                val deleteInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(pressScale(deleteInteraction, 0.96f))
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.errorContainer)
                        .clickable(
                            interactionSource = deleteInteraction,
                            indication = null
                        ) { dismissAndRun(onConfirm) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = localizedLabel("Hapus", "Delete"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIconSquircle(
    packageName: String,
    size: Dp,
    radius: Dp
) {
    val context = LocalContext.current
    val packageManager = remember { context.packageManager }
    val scheme = MaterialTheme.colorScheme
    val drawable = remember(packageName) {
        runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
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
                .clip(RoundedCornerShape(radius))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(radius))
                .background(scheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = LuminaBenchmarkIcon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
private fun BenchmarkSectionHeader(
    title: String,
    topPadding: Dp = 18.dp
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = topPadding,
            bottom = 8.dp
        )
    )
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
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
