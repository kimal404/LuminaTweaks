@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.screen.FloatingFpsConfig
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val DECK_RAIL_WIDTH_DP = 78f
internal const val DECK_RAIL_GAP_DP = 10f
internal const val DECK_CARD_WIDTH_DP = 356f
internal const val DECK_TOTAL_WIDTH_DP = DECK_RAIL_WIDTH_DP + DECK_RAIL_GAP_DP + DECK_CARD_WIDTH_DP
internal const val MAX_DECK_QUICK_APPS = 8

private enum class DeckTab {
    MODE,
    TOOLS,
    APPS,
    WIDGETS
}

@Composable
internal fun GameDeckEdgeHandle(
    isLeft: Boolean,
    isPressed: Boolean,
    visible: Boolean,
    handleStyle: GameDeckHandleStyle = GameDeckHandleStyle.PILL,
    handleAlpha: Float = 0.65f,
    handleHeightDp: Int = 48,
    hintPulse: Boolean = true
) {
    if (handleStyle == GameDeckHandleStyle.HIDDEN) return
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    var hinting by remember(hintPulse) { mutableStateOf(hintPulse) }

    val baseAlpha = handleAlpha.coerceIn(0.25f, 1f)
    val baseHeight = handleHeightDp.coerceIn(32, 72)
    val isLine = handleStyle == GameDeckHandleStyle.LINE
    val handleWidth by animateDpAsState(
        targetValue = when {
            isLine && isPressed -> 4.dp
            isLine -> 3.dp
            isPressed -> 8.dp
            hinting -> 7.dp
            else -> 5.dp
        },
        animationSpec = motion.defaultSpatialSpec(),
        label = "deckHandleWidth"
    )
    val handleHeight by animateDpAsState(
        targetValue = when {
            isLine && isPressed -> (baseHeight + 6).dp
            isLine -> (baseHeight - 6).coerceAtLeast(26).dp
            isPressed -> (baseHeight + 14).dp
            hinting -> (baseHeight + 10).dp
            else -> baseHeight.dp
        },
        animationSpec = motion.defaultSpatialSpec(),
        label = "deckHandleHeight"
    )
    val restingAlpha by animateFloatAsState(
        targetValue = if (isPressed || hinting) (baseAlpha + 0.28f).coerceIn(0.45f, 1f) else baseAlpha,
        animationSpec = motion.defaultEffectsSpec(),
        label = "deckHandleRestingAlpha"
    )
    val visibilityAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (visible) 180 else 110,
            easing = if (visible) DeckMotion.EmphasizedDecelerate else DeckMotion.EmphasizedAccelerate
        ),
        label = "deckHandleVisAlpha"
    )
    val edgeShiftPx by animateFloatAsState(
        targetValue = if (visible) {
            0f
        } else {
            with(density) { (if (isLeft) -10.dp else 10.dp).toPx() }
        },
        animationSpec = tween(
            durationMillis = if (visible) 200 else 120,
            easing = if (visible) DeckMotion.EmphasizedDecelerate else DeckMotion.EmphasizedAccelerate
        ),
        label = "deckHandleShift"
    )

    LaunchedEffect(hintPulse) {
        if (!hintPulse) {
            hinting = false
            return@LaunchedEffect
        }
        hinting = true
        delay(2_000L)
        hinting = false
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .width(handleWidth)
                .height(handleHeight)
                .graphicsLayer {
                    alpha = (restingAlpha * visibilityAlpha).coerceIn(0f, 1f)
                    translationX = edgeShiftPx
                },
            shape = CircleShape,
            color = scheme.primary,
            contentColor = scheme.onPrimary,
            shadowElevation = if (isLine) 1.dp else 3.dp
        ) {
            if (!isLine) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier
                            .size(11.dp)
                            .graphicsLayer { scaleX = if (isLeft) 1f else -1f }
                    )
                }
            }
        }
    }
}

@Composable
fun GameDeckRoot(
    state: State<GameDeckUiState>,
    isWindowExpanded: Boolean,
    isHandlePressed: Boolean,
    handleYOffsetPx: Int = 0,
    onCollapse: () -> Unit,
    onProfileSelected: (String?) -> Unit,
    onSetAutoMode: (Boolean) -> Unit,
    onRefreshRateSelected: (Int?) -> Unit,
    onBrightnessChanged: (Int, Boolean) -> Unit,
    onVolumeChanged: (Int, Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onMusicPlayPause: () -> Unit = {},
    onMusicNext: () -> Unit = {},
    onMusicPrevious: () -> Unit = {},
    onMusicSeek: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit = {},
    onToggleDashboardWidget: (String) -> Unit = {},
    onResetDashboardWidgets: () -> Unit = {},
    onMoveDashboardWidget: (Int, Int) -> Unit = { _, _ -> },
    onCommitWidgetLayout: (List<String>, Set<String>) -> Unit = { _, _ -> },
    onToggleKeepScreenOn: () -> Unit = {},
    onToggleChargeHold: () -> Unit = {},
    onToggleDnd: () -> Unit,
    onToggleAutoBrightnessLock: () -> Unit,
    onToggleRotationLock: () -> Unit,
    onClearRam: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onQuickAppClick: (String) -> Unit,
    onToggleQuickApp: (String) -> Unit,
    onAppPickerVisibilityChanged: (Boolean) -> Unit = {},
    onWidgetEditorVisibilityChanged: (Boolean) -> Unit = {},
    onFloatingHudChange: (FloatingFpsConfig) -> Unit = {},
    onCrosshairChange: (CrosshairConfig) -> Unit = {},
    onColorFilterChange: (ColorFilterConfig) -> Unit = {},
    onScreenRecordConfigChange: (ScreenRecordConfig) -> Unit = {},
    onToggleScreenRecord: () -> Unit = {},
    onTogglePauseScreenRecord: () -> Unit = {},
    onToggleBenchmarkRecord: () -> Unit = {},
    onGameLockChange: (GameLockConfig) -> Unit = {},
    mappingActions: MappingActions = MappingActions.None,
    onOpenManager: () -> Unit,
    onCollapseSettled: () -> Unit
) {
    val current by state
    val openProgress = remember {
        Animatable(if (current.expanded) 1f else 0f)
    }

    LaunchedEffect(current.expanded) {
        if (current.expanded) {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = 310f,
                    visibilityThreshold = 0.001f
                )
            )
        } else {
            if (openProgress.value > 0f) {
                val remainingMs = (220f * openProgress.value.coerceIn(0.25f, 1f)).toInt()
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = remainingMs,
                        easing = DeckMotion.EmphasizedAccelerate
                    )
                )
            }
            onCollapseSettled()
        }
    }

    if (!isWindowExpanded && openProgress.value <= 0.001f) return

    val density = LocalDensity.current
    val screenHeightPx = LocalContext.current.resources.displayMetrics.heightPixels.toFloat().coerceAtLeast(1f)
    val heightPct = current.panelHeightPercent.coerceIn(65, 95) / 100f
    val panelHeightPx = (screenHeightPx * heightPct)
        .coerceIn(with(density) { 260.dp.toPx() }, with(density) { 740.dp.toPx() })
        .coerceAtLeast(1f)
    val pivotY = (0.5f + (handleYOffsetPx.toFloat() / panelHeightPx)).coerceIn(0.10f, 0.90f)

    Box(modifier = Modifier.fillMaxSize()) {
        GameDeckRailStage(
            state = current,
            isWindowExpanded = isWindowExpanded,
            openProgress = openProgress,
            pivotY = pivotY,
            onCollapse = onCollapse,
            onQuickAppClick = onQuickAppClick,
            onToggleQuickApp = onToggleQuickApp,
            onAppPickerVisibilityChanged = onAppPickerVisibilityChanged,
            onCommitWidgetLayout = onCommitWidgetLayout,
            onResetDashboardWidgets = onResetDashboardWidgets,
            onWidgetEditorVisibilityChanged = onWidgetEditorVisibilityChanged,
            onProfileSelected = onProfileSelected,
            onSetAutoMode = onSetAutoMode,
            onRefreshRateSelected = onRefreshRateSelected,
            onToggleChargeHold = onToggleChargeHold,
            onFloatingHudChange = onFloatingHudChange,
            onMusicPrevious = onMusicPrevious,
            onMusicPlayPause = onMusicPlayPause,
            onMusicNext = onMusicNext,
            onMusicSeek = onMusicSeek,
            onOpenMusicApp = onOpenMusicApp,
            onBrightnessChanged = onBrightnessChanged,
            onVolumeChanged = onVolumeChanged,
            onToggleMute = onToggleMute,
            onToggleKeepScreenOn = onToggleKeepScreenOn,
            onToggleDnd = onToggleDnd,
            onToggleAutoBrightnessLock = onToggleAutoBrightnessLock,
            onToggleRotationLock = onToggleRotationLock,
            onClearRam = onClearRam,
            onTakeScreenshot = onTakeScreenshot,
            onOpenManager = onOpenManager,
            onCrosshairChange = onCrosshairChange,
            onColorFilterChange = onColorFilterChange,
            onScreenRecordConfigChange = onScreenRecordConfigChange,
            onToggleScreenRecord = onToggleScreenRecord,
            onTogglePauseScreenRecord = onTogglePauseScreenRecord,
            onToggleBenchmarkRecord = onToggleBenchmarkRecord,
            onGameLockChange = onGameLockChange,
            mappingActions = mappingActions
        )
    }
}

@Composable
private fun GameDeckRailStage(
    state: GameDeckUiState,
    isWindowExpanded: Boolean,
    openProgress: Animatable<Float, *>,
    pivotY: Float,
    onCollapse: () -> Unit,
    onQuickAppClick: (String) -> Unit,
    onToggleQuickApp: (String) -> Unit,
    onAppPickerVisibilityChanged: (Boolean) -> Unit,
    onCommitWidgetLayout: (List<String>, Set<String>) -> Unit,
    onResetDashboardWidgets: () -> Unit,
    onWidgetEditorVisibilityChanged: (Boolean) -> Unit,
    onProfileSelected: (String?) -> Unit,
    onSetAutoMode: (Boolean) -> Unit,
    onRefreshRateSelected: (Int?) -> Unit,
    onToggleChargeHold: () -> Unit,
    onFloatingHudChange: (FloatingFpsConfig) -> Unit,
    onMusicPrevious: () -> Unit = {},
    onMusicPlayPause: () -> Unit = {},
    onMusicNext: () -> Unit = {},
    onMusicSeek: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit = {},
    onBrightnessChanged: (Int, Boolean) -> Unit = { _, _ -> },
    onVolumeChanged: (Int, Boolean) -> Unit = { _, _ -> },
    onToggleMute: () -> Unit = {},
    onToggleKeepScreenOn: () -> Unit = {},
    onToggleDnd: () -> Unit = {},
    onToggleAutoBrightnessLock: () -> Unit = {},
    onToggleRotationLock: () -> Unit = {},
    onClearRam: () -> Unit = {},
    onTakeScreenshot: () -> Unit = {},
    onOpenManager: () -> Unit = {},
    onCrosshairChange: (CrosshairConfig) -> Unit = {},
    onColorFilterChange: (ColorFilterConfig) -> Unit = {},
    onScreenRecordConfigChange: (ScreenRecordConfig) -> Unit = {},
    onToggleScreenRecord: () -> Unit = {},
    onTogglePauseScreenRecord: () -> Unit = {},
    onToggleBenchmarkRecord: () -> Unit = {},
    onGameLockChange: (GameLockConfig) -> Unit = {},
    mappingActions: MappingActions = MappingActions.None
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLeft = state.side == GameDeckSide.LEFT
    val sysBlurOn = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                (context.getSystemService(android.content.Context.WINDOW_SERVICE) as? android.view.WindowManager)?.isCrossWindowBlurEnabled == true
            }.getOrDefault(false)
        } else {
            false
        }
    }
    val blurActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && state.blurRadiusDp > 0 && sysBlurOn
    val safeAlpha = state.opacity.coerceIn(if (blurActive) 0.45f else 0.92f, 1f)
    val progress = openProgress.value.coerceIn(0f, 1f)

    fun tickHaptic() {
        if (state.hapticEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    var activeTab by remember { mutableStateOf(DeckTab.MODE) }
    var lastMainTab by remember { mutableStateOf(DeckTab.MODE) }
    var toolsInSubpage by remember { mutableStateOf(false) }
    var sliderDragging by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    var lastSyncedPage by remember { mutableStateOf(pagerState.currentPage) }
    val appsOpen = activeTab == DeckTab.APPS
    val widgetsOpen = activeTab == DeckTab.WIDGETS

    LaunchedEffect(pagerState) {
        snapshotFlow { Triple(pagerState.currentPage, pagerState.settledPage, pagerState.isScrollInProgress) }
            .collect { (current, settled, scrolling) ->
                val page = if (scrolling) current else settled
                if (!scrolling || page != lastSyncedPage) {
                    lastSyncedPage = page
                    val pageTab = if (page == 0) DeckTab.MODE else DeckTab.TOOLS
                    lastMainTab = pageTab
                    if (activeTab == DeckTab.MODE || activeTab == DeckTab.TOOLS) {
                        activeTab = pageTab
                    }
                }
            }
    }

    LaunchedEffect(appsOpen) {
        onAppPickerVisibilityChanged(appsOpen)
    }

    LaunchedEffect(widgetsOpen) {
        onWidgetEditorVisibilityChanged(widgetsOpen)
    }

    LaunchedEffect(isWindowExpanded) {
        if (!isWindowExpanded && (activeTab == DeckTab.APPS || activeTab == DeckTab.WIDGETS)) {
            activeTab = lastMainTab
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactPortrait = maxWidth < maxHeight
        val horizPad = if (isCompactPortrait) 8.dp else 12.dp
        val railWidth = if (isCompactPortrait) 64.dp else DECK_RAIL_WIDTH_DP.dp
        val gap = if (isCompactPortrait) 8.dp else DECK_RAIL_GAP_DP.dp
        val availableWidth = (maxWidth - horizPad * 2).coerceAtLeast(280.dp)
        val panelWidth = (availableWidth - railWidth - gap).coerceIn(220.dp, DECK_CARD_WIDTH_DP.dp)
        val basePct = state.panelHeightPercent.coerceIn(65, 95) / 100f
        val heightFraction = if (isCompactPortrait) (basePct - 0.16f).coerceIn(0.50f, 0.85f) else basePct
        val maxLandscapeH = (maxHeight - 16.dp).coerceAtLeast(260.dp).coerceAtMost(480.dp)
        val railHeight = (maxHeight * heightFraction).coerceIn(
            if (isCompactPortrait) 360.dp else 260.dp,
            if (isCompactPortrait) 640.dp else maxLandscapeH
        )

        val totalWidthDp = railWidth + gap + panelWidth
        val fullSlidePx = with(density) { (totalWidthDp + horizPad + 18.dp).toPx() }
        val closeThresholdPx = with(density) { 24.dp.toPx() }

        val dismissSwipe = Modifier.pointerInput(isLeft, fullSlidePx) {
            var dx = 0f
            var dy = 0f
            var horizontalLocked = false
            detectDragGestures(
                onDragStart = {
                    dx = 0f
                    dy = 0f
                    horizontalLocked = false
                },
                onDragEnd = {
                    if (horizontalLocked) {
                        val outward = if (isLeft) -dx else dx
                        if (outward > closeThresholdPx || openProgress.value < 0.78f) {
                            onCollapse()
                        } else {
                            scope.launch {
                                openProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(
                                        dampingRatio = 0.86f,
                                        stiffness = 340f
                                    )
                                )
                            }
                        }
                    }
                    horizontalLocked = false
                },
                onDragCancel = {
                    if (horizontalLocked) {
                        scope.launch {
                            openProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.86f,
                                    stiffness = 340f
                                )
                            )
                        }
                    }
                    horizontalLocked = false
                }
            ) { change, dragAmount ->
                dx += dragAmount.x
                dy += dragAmount.y
                if (!horizontalLocked && abs(dx) > 6f && abs(dx) > abs(dy) * 1.15f) {
                    horizontalLocked = true
                }
                if (horizontalLocked) {
                    change.consume()
                    val outward = (if (isLeft) -dx else dx).coerceAtLeast(0f)
                    val targetP = (1f - (outward / fullSlidePx)).coerceIn(0.05f, 1f)
                    scope.launch { openProgress.snapTo(targetP) }
                }
            }
        }

        val shellBase = if (blurActive) {
            lerp(scheme.surfaceContainerLow, scheme.primary, 0.14f)
        } else {
            scheme.surfaceContainerLow
        }
        val shellBg = shellBase.copy(alpha = safeAlpha)
        val isAmoled = scheme.surfaceContainerLowest == Color.Black
        val scrimBase = if (isAmoled) Color.Black else scheme.scrim
        val scrimAlpha = if (widgetsOpen) {
            if (isAmoled) 0.50f else 0.44f
        } else {
            0f
        }

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBase.copy(alpha = scrimAlpha * progress))
                .pointerInput(widgetsOpen) {
                    detectTapGestures {
                        if (!widgetsOpen) {
                            onCollapse()
                        }
                    }
                }
        )

        AnimatedContent(
            targetState = widgetsOpen,
            transitionSpec = {
                (fadeIn(tween(180, easing = DeckMotion.EmphasizedDecelerate)) +
                    scaleIn(initialScale = 0.97f, animationSpec = tween(200, easing = DeckMotion.EmphasizedDecelerate))) togetherWith
                    (fadeOut(tween(140, easing = DeckMotion.EmphasizedAccelerate)) +
                        scaleOut(targetScale = 0.97f, animationSpec = tween(160, easing = DeckMotion.EmphasizedAccelerate)))
            },
            label = "deckFullWidgetEditorSwitch"
        ) { showFullEditor ->
            if (showFullEditor) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scheme.surface)
                        .graphicsLayer {
                            alpha = (progress / 0.55f).coerceIn(0f, 1f)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .displayCutoutPadding()
                            .padding(horizontal = horizPad, vertical = 8.dp)
                    ) {
                        DeckWidgetEditorPanel(
                            state = state,
                            onCommitWidgetLayout = onCommitWidgetLayout,
                            onResetWidgets = onResetDashboardWidgets,
                            onClose = {
                                lastMainTab = DeckTab.MODE
                                activeTab = DeckTab.MODE
                                scope.launch { pagerState.scrollToPage(0) }
                            }
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .displayCutoutPadding()
                        .padding(horizontal = horizPad, vertical = 8.dp)
                ) {
                    val railNode: @Composable () -> Unit = {
                        DeckSideRail(
                            width = railWidth,
                            height = railHeight,
                            cornerRadiusDp = state.cornerRadiusDp,
                            backgroundColor = shellBg,
                            activeTab = activeTab,
                            quickApps = state.quickApps,
                            showQuickApps = state.showRailApps,
                            dismissSwipe = dismissSwipe,
                            onSelectTab = { tab ->
                                tickHaptic()
                                when (tab) {
                                    DeckTab.APPS -> {
                                        activeTab = if (activeTab == DeckTab.APPS) lastMainTab else DeckTab.APPS
                                    }
                                    DeckTab.MODE, DeckTab.TOOLS -> {
                                        val wasApps = activeTab == DeckTab.APPS
                                        val targetPage = if (tab == DeckTab.TOOLS) 1 else 0
                                        lastMainTab = tab
                                        activeTab = tab
                                        scope.launch {
                                            if (wasApps) {
                                                pagerState.scrollToPage(targetPage)
                                            } else {
                                                pagerState.animateScrollToPage(targetPage)
                                            }
                                        }
                                    }
                                    DeckTab.WIDGETS -> {
                                        lastMainTab = tab
                                        activeTab = tab
                                    }
                                }
                            },
                            onQuickAppClick = { pkg ->
                                tickHaptic()
                                onQuickAppClick(pkg)
                            }
                        )
                    }

                    val mainPanelNode: @Composable () -> Unit = {
                        val panelShape = RoundedCornerShape((state.cornerRadiusDp + 6).coerceIn(18, 34).dp)
                        val pagerAlpha by animateFloatAsState(
                            targetValue = if (appsOpen) 0f else 1f,
                            animationSpec = tween(
                                durationMillis = if (appsOpen) 110 else 160,
                                easing = if (appsOpen) DeckMotion.EmphasizedAccelerate else DeckMotion.EmphasizedDecelerate
                            ),
                            label = "deckPagerAlpha"
                        )
                        val appsShieldSrc = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .width(panelWidth)
                                .height(railHeight)
                                .clip(panelShape)
                                .background(shellBg)
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                userScrollEnabled = !appsOpen && !sliderDragging && !(pagerState.settledPage == 1 && toolsInSubpage),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = pagerAlpha }
                            ) { page ->
                                if (page == 0) {
                                    DeckModePanel(
                                        state = state,
                                        onProfileSelected = onProfileSelected,
                                        onSetAutoMode = onSetAutoMode,
                                        onRefreshRateSelected = onRefreshRateSelected,
                                        onToggleChargeHold = onToggleChargeHold,
                                        onFloatingHudChange = onFloatingHudChange,
                                        onMusicPrevious = onMusicPrevious,
                                        onMusicPlayPause = onMusicPlayPause,
                                        onMusicNext = onMusicNext,
                                        onMusicSeek = onMusicSeek,
                                        onOpenMusicApp = onOpenMusicApp,
                                        onBrightnessChanged = onBrightnessChanged,
                                        onVolumeChanged = onVolumeChanged,
                                        onToggleMute = onToggleMute,
                                        onSliderDragStateChanged = { sliderDragging = it },
                                        onToggleScreenRecord = onToggleScreenRecord,
                                        onTogglePauseScreenRecord = onTogglePauseScreenRecord,
                                        onToggleBenchmarkRecord = onToggleBenchmarkRecord,
                                        onOpenWidgetEditor = {
                                            tickHaptic()
                                            lastMainTab = DeckTab.MODE
                                            activeTab = DeckTab.WIDGETS
                                        }
                                    )
                                } else {
                                    DeckToolsPanel(
                                        state = state,
                                        onToggleKeepScreenOn = onToggleKeepScreenOn,
                                        onToggleDnd = onToggleDnd,
                                        onToggleAutoBrightnessLock = onToggleAutoBrightnessLock,
                                        onToggleRotationLock = onToggleRotationLock,
                                        onClearRam = onClearRam,
                                        onTakeScreenshot = onTakeScreenshot,
                                        onOpenManager = onOpenManager,
                                        onCrosshairChange = onCrosshairChange,
                                        onColorFilterChange = onColorFilterChange,
                                        onScreenRecordConfigChange = onScreenRecordConfigChange,
                                        onToggleScreenRecord = onToggleScreenRecord,
                                        onTogglePauseScreenRecord = onTogglePauseScreenRecord,
                                        onGameLockChange = onGameLockChange,
                                        onFloatingHudChange = onFloatingHudChange,
                                        mappingActions = mappingActions,
                                        onSubpageChanged = { toolsInSubpage = it }
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = appsOpen,
                                enter = fadeIn(tween(160, easing = DeckMotion.EmphasizedDecelerate)) + slideInVertically(
                                    animationSpec = tween(190, easing = DeckMotion.EmphasizedDecelerate),
                                    initialOffsetY = { it / 18 }
                                ),
                                exit = fadeOut(tween(110, easing = DeckMotion.EmphasizedAccelerate)) + slideOutVertically(
                                    animationSpec = tween(130, easing = DeckMotion.EmphasizedAccelerate),
                                    targetOffsetY = { -it / 22 }
                                ),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clickable(
                                                interactionSource = appsShieldSrc,
                                                indication = null,
                                                onClick = {}
                                            )
                                    )
                                    DeckAppsPickerPanel(
                                        quickApps = state.quickApps,
                                        onToggleQuickApp = { pkg ->
                                            tickHaptic()
                                            onToggleQuickApp(pkg)
                                        },
                                        onClose = {
                                            tickHaptic()
                                            activeTab = lastMainTab
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                            .graphicsLayer {
                                val s = 0.96f + 0.04f * progress
                                scaleX = s
                                scaleY = s
                                alpha = (progress / 0.55f).coerceIn(0f, 1f)
                                translationX = if (isLeft) {
                                    -(1f - progress) * fullSlidePx
                                } else {
                                    (1f - progress) * fullSlidePx
                                }
                                transformOrigin = TransformOrigin(if (isLeft) 0f else 1f, pivotY)
                            },
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLeft) {
                            railNode()
                            mainPanelNode()
                        } else {
                            mainPanelNode()
                            railNode()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckSideRail(
    width: Dp,
    height: Dp,
    cornerRadiusDp: Int,
    backgroundColor: Color,
    activeTab: DeckTab,
    quickApps: List<GameDeckQuickApp>,
    showQuickApps: Boolean,
    dismissSwipe: Modifier,
    onSelectTab: (DeckTab) -> Unit,
    onQuickAppClick: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val railShape = RoundedCornerShape((cornerRadiusDp + 6).coerceIn(18, 34).dp)
    val appsActive = activeTab == DeckTab.APPS

    Column(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(railShape)
            .background(backgroundColor)
            .then(dismissSwipe)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RailNavItem(
                icon = Icons.Rounded.Speed,
                label = "Mode",
                selected = activeTab == DeckTab.MODE || activeTab == DeckTab.WIDGETS,
                onClick = { onSelectTab(DeckTab.MODE) }
            )
            RailNavItem(
                icon = Icons.Rounded.GridView,
                label = "Tools",
                selected = activeTab == DeckTab.TOOLS,
                onClick = { onSelectTab(DeckTab.TOOLS) }
            )
        }

        if (showQuickApps) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(28.dp)
                    .height(1.5.dp)
                    .clip(CircleShape)
                    .background(scheme.outlineVariant.copy(alpha = 0.45f))
            )

            Text(
                text = deckLabel("Apps", "Apps"),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickApps.forEach { app ->
                    RailQuickAppTile(
                        app = app,
                        onClick = { onQuickAppClick(app.packageName) }
                    )
                }

                val addSource = remember { MutableInteractionSource() }
                val addBg by animateColorAsState(
                    targetValue = if (appsActive) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "railAddBg"
                )
                val addFg by animateColorAsState(
                    targetValue = if (appsActive) scheme.onPrimaryContainer else scheme.onSurface,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "railAddFg"
                )
                val addCorner by animateDpAsState(
                    targetValue = if (appsActive) 22.dp else 16.dp,
                    animationSpec = motion.fastSpatialSpec<Dp>(),
                    label = "railAddCorner"
                )
                val addRotation by animateFloatAsState(
                    targetValue = if (appsActive) 45f else 0f,
                    animationSpec = motion.fastSpatialSpec<Float>(),
                    label = "railAddRot"
                )

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .then(pressScale(addSource, 0.92f))
                        .clip(RoundedCornerShape(addCorner))
                        .background(addBg)
                        .semantics { role = Role.Button }
                        .clickable(
                            interactionSource = addSource,
                            indication = null,
                            onClick = { onSelectTab(DeckTab.APPS) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (appsActive) deckLabel("Tutup pintasan", "Close shortcuts") else deckLabel("Tambah aplikasi", "Add app"),
                        tint = addFg,
                        modifier = Modifier
                            .size(21.dp)
                            .rotate(addRotation)
                    )
                }
            }
        }
    }
}

@Composable
private fun RailNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 46.dp else 28.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "railIndWidth"
    )
    val indicatorBg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else Color.Transparent,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "railIndBg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "railIconFg"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "railLabelFg"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.92f))
            .semantics { role = Role.Tab }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(indicatorBg)
            )
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RailQuickAppTile(
    app: GameDeckQuickApp,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val icon = rememberAppIcon(app.packageName)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(44.dp)
            .then(pressScale(interactionSource, 0.90f))
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = app.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Text(
                text = app.label.take(1).uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface
            )
        }
    }
}

@Composable
internal fun rememberAppIcon(packageName: String?): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        if (packageName.isNullOrBlank()) {
            null
        } else {
            runCatching {
                context.packageManager.getApplicationIcon(packageName)
                    .toBitmap(96, 96)
                    .asImageBitmap()
            }.getOrNull()
        }
    }
}
