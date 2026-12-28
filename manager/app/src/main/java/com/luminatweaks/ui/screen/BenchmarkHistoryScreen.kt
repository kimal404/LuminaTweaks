@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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

private val LuminaRefreshIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "LuminaRefresh",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(6.10f, 7.87f)
            arcTo(7.2f, 7.2f, 0f, false, true, 18.53f, 8.96f)
            moveTo(19.44f, 6.00f)
            lineTo(18.53f, 8.96f)
            lineTo(15.68f, 7.75f)
            moveTo(17.90f, 16.13f)
            arcTo(7.2f, 7.2f, 0f, false, true, 5.47f, 15.04f)
            moveTo(4.56f, 18.00f)
            lineTo(5.47f, 15.04f)
            lineTo(8.32f, 16.25f)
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cached = remember { BenchmarkRepository.peekCachedSessions() }
    var sessions by remember { mutableStateOf(cached ?: emptyList()) }
    var isLoading by remember { mutableStateOf(cached == null) }
    var route by remember { mutableStateOf<BenchmarkRoute>(BenchmarkRoute.History) }
    var compareMode by remember { mutableStateOf(false) }
    var compareSelection by remember { mutableStateOf<List<String>>(emptyList()) }
    var deleteMode by remember { mutableStateOf(false) }
    var deleteSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun refresh(showSpinner: Boolean = sessions.isEmpty()) {
        scope.launch {
            if (showSpinner) {
                isLoading = true
            }
            val loaded = BenchmarkRepository.loadSessions()
            prewarmBenchAppMeta(context, loaded.map { it.packageName })
            sessions = loaded
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh(showSpinner = sessions.isEmpty())
    }

    BackHandler(enabled = route !is BenchmarkRoute.History || compareMode || deleteMode) {
        when (val current = route) {
            is BenchmarkRoute.Compare -> {
                route = current.returnToDetail?.let { BenchmarkRoute.Detail(it) } ?: BenchmarkRoute.History
                compareSelection = emptyList()
                compareMode = false
            }
            is BenchmarkRoute.Detail -> route = BenchmarkRoute.History
            BenchmarkRoute.History -> {
                if (deleteMode) {
                    deleteMode = false
                    deleteSelection = emptySet()
                } else {
                    compareMode = false
                    compareSelection = emptyList()
                }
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
                    deleteMode = deleteMode,
                    deleteSelection = deleteSelection,
                    onToggleCompareMode = {
                        deleteMode = false
                        deleteSelection = emptySet()
                        compareMode = !compareMode
                        compareSelection = emptyList()
                    },
                    onToggleDeleteMode = {
                        compareMode = false
                        compareSelection = emptyList()
                        deleteMode = !deleteMode
                        deleteSelection = emptySet()
                    },
                    onToggleSelectAll = {
                        deleteSelection = if (deleteSelection.size == sessions.size) {
                            emptySet()
                        } else {
                            sessions.map { it.id }.toSet()
                        }
                    },
                    onRequestDeleteSelected = {
                        if (deleteSelection.isNotEmpty()) {
                            showDeleteConfirm = true
                        }
                    },
                    onRefresh = { refresh(showSpinner = true) },
                    onSessionClick = { session ->
                        when {
                            deleteMode -> {
                                deleteSelection = if (session.id in deleteSelection) {
                                    deleteSelection - session.id
                                } else {
                                    deleteSelection + session.id
                                }
                            }
                            compareMode -> {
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
                            }
                            else -> {
                                route = BenchmarkRoute.Detail(session)
                            }
                        }
                    },
                    onBack = onBack
                )
            }
        }
    }

    if (showDeleteConfirm) {
        val count = deleteSelection.size
        val idsToDelete = deleteSelection.toList()
        DeleteSelectedSessionsSheet(
            count = count,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                deleteMode = false
                deleteSelection = emptySet()
                scope.launch {
                    idsToDelete.forEach { id ->
                        BenchmarkRepository.deleteSession(id)
                    }
                    sessions = BenchmarkRepository.loadSessions()
                }
            }
        )
    }
}

@Composable
private fun BenchmarkHistoryView(
    sessions: List<BenchmarkSession>,
    isLoading: Boolean,
    compareMode: Boolean,
    compareSelection: List<String>,
    deleteMode: Boolean,
    deleteSelection: Set<String>,
    onToggleCompareMode: () -> Unit,
    onToggleDeleteMode: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onRequestDeleteSelected: () -> Unit,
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
    val allSelected = sessions.isNotEmpty() && deleteSelection.size == sessions.size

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
                            onBack = when {
                                deleteMode -> onToggleDeleteMode
                                compareMode -> onToggleCompareMode
                                else -> onBack
                            },
                            contentDescription = stringResource(R.string.action_back)
                        )
                    },
                    title = {
                        Text(
                            text = when {
                                deleteMode -> stringResource(
                                    R.string.bench_history_selected_count,
                                    deleteSelection.size
                                )
                                compareMode -> stringResource(
                                    R.string.bench_history_select_two,
                                    compareSelection.size
                                )
                                else -> stringResource(R.string.bench_history_title)
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        when {
                            deleteMode -> {
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSelectAll()
                                    }
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (allSelected) {
                                                R.string.bench_history_deselect_all
                                            } else {
                                                R.string.bench_history_select_all
                                            }
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleDeleteMode()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_cancel),
                                        tint = scheme.onSurface
                                    )
                                }
                            }
                            compareMode -> {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleCompareMode()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.bench_action_compare),
                                        tint = scheme.primary
                                    )
                                }
                            }
                            else -> {
                                if (sessions.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleDeleteMode()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.bench_action_delete),
                                            tint = scheme.onSurface
                                        )
                                    }
                                }
                                if (sessions.size >= 2) {
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleCompareMode()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CompareArrows,
                                            contentDescription = stringResource(R.string.bench_action_compare),
                                            tint = scheme.onSurface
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
                                        imageVector = LuminaRefreshIcon,
                                        contentDescription = stringResource(R.string.apps_refresh),
                                        tint = scheme.onSurface
                                    )
                                }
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
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = (if (deleteMode) 96.dp else 28.dp) + navInset,
                    start = 16.dp,
                    end = 16.dp
                )
            ) {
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
                                    text = stringResource(R.string.bench_history_empty_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.bench_history_empty_desc),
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
                            title = stringResource(R.string.bench_history_section_title),
                            badge = sessions.size.toString()
                        )
                    }

                    itemsIndexed(sessions, key = { _, item -> item.id }) { index, session ->
                        val isSelected = when {
                            deleteMode -> session.id in deleteSelection
                            compareMode -> session.id in compareSelection
                            else -> false
                        }
                        val appLabel = remember(session.packageName) {
                            resolveBenchAppLabel(context, session.packageName)
                        }
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                        BenchmarkHistoryRow(
                            session = session,
                            appLabel = appLabel,
                            shape = connectedContainerShape(index = index, count = sessions.size),
                            selectionMode = compareMode || deleteMode,
                            destructiveSelection = deleteMode,
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSessionClick(session)
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = deleteMode,
                enter = slideInVertically { it } + fadeIn(tween(180)),
                exit = slideOutVertically { it } + fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .navigationBarsPadding()
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRequestDeleteSelected()
                    },
                    enabled = deleteSelection.isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.error,
                        contentColor = scheme.onError,
                        disabledContainerColor = scheme.surfaceContainerHighest,
                        disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (deleteSelection.isNotEmpty()) {
                            "${stringResource(R.string.bench_action_delete)} (${deleteSelection.size})"
                        } else {
                            stringResource(R.string.bench_action_delete)
                        },
                        fontWeight = FontWeight.Bold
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
    selectionMode: Boolean,
    destructiveSelection: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val activeAccent = if (destructiveSelection) scheme.error else scheme.primary
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && destructiveSelection -> scheme.errorContainer.copy(alpha = 0.45f)
            selected -> scheme.secondaryContainer.copy(alpha = 0.55f)
            else -> scheme.surfaceContainerLow
        },
        animationSpec = tween(180),
        label = "benchHistoryBg"
    )
    val borderMod = if (selected) Modifier.border(1.5.dp, activeAccent, shape) else Modifier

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
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) activeAccent else scheme.surfaceContainerHighest
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (selected) activeAccent else scheme.outline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (destructiveSelection) scheme.onError else scheme.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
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

@Composable
private fun DeleteSelectedSessionsSheet(
    count: Int,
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
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.bench_history_delete_selected_title, count),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface
            )
            Text(
                text = stringResource(R.string.bench_history_delete_selected_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = onConfirm,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.error,
                        contentColor = scheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.bench_action_delete))
                }
            }
        }
    }
}
