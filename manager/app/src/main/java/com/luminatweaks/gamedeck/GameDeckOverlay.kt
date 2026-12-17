@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.luminatweaks.gamedeck

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.model.AppItem
import com.luminatweaks.ui.screen.FloatingFpsConfig
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val DECK_RAIL_WIDTH_DP = 78f
internal const val DECK_RAIL_GAP_DP = 10f
internal const val DECK_CARD_WIDTH_DP = 368f
internal const val DECK_TOTAL_WIDTH_DP = DECK_CARD_WIDTH_DP
internal const val MAX_DECK_QUICK_APPS = 8
private val DECK_SLIDER_THUMB_RADIUS = 22.dp
private val DECK_TAP_SLOP = 12.dp
private val LocalDeckOpacity = staticCompositionLocalOf { 0.94f }

private data class DeckProfileOption(
    val shortLabel: String,
    val fullLabel: String,
    val command: String
)

private val deckProfileOptions = listOf(
    DeckProfileOption("Eco", "Eco", "eco"),
    DeckProfileOption("Balanced", "Balanced", "balanced"),
    DeckProfileOption("Performance", "Performance", "performance"),
    DeckProfileOption("Lite", "Performance Lite", "performance_lite")
)

private fun deckOverrideSelected(current: String, option: DeckProfileOption): Boolean {
    val trimmed = current.trim()
    return trimmed.equals(option.fullLabel, ignoreCase = true) ||
        trimmed.equals(option.shortLabel, ignoreCase = true)
}

@Composable
private fun softCardBg(): Color {
    val alpha = (LocalDeckOpacity.current * 0.94f).coerceIn(0.46f, 0.98f)
    return MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = alpha)
}

private fun softConnectedShape(
    index: Int,
    count: Int,
    outer: Dp = 22.dp,
    inner: Dp = 6.dp
): Shape = when {
    count <= 1 -> RoundedCornerShape(outer)
    index <= 0 -> RoundedCornerShape(
        topStart = outer,
        topEnd = outer,
        bottomStart = inner,
        bottomEnd = inner
    )
    index >= count - 1 -> RoundedCornerShape(
        topStart = inner,
        topEnd = inner,
        bottomStart = outer,
        bottomEnd = outer
    )
    else -> RoundedCornerShape(inner)
}

private fun softHorizontalShape(
    index: Int,
    count: Int,
    outer: Dp = 18.dp,
    inner: Dp = 6.dp
): Shape = when {
    count <= 1 -> RoundedCornerShape(outer)
    index <= 0 -> RoundedCornerShape(
        topStart = outer,
        bottomStart = outer,
        topEnd = inner,
        bottomEnd = inner
    )
    index >= count - 1 -> RoundedCornerShape(
        topStart = inner,
        bottomStart = inner,
        topEnd = outer,
        bottomEnd = outer
    )
    else -> RoundedCornerShape(inner)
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
    onVolumeChanged: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onMusicPlayPause: () -> Unit = {},
    onMusicNext: () -> Unit = {},
    onMusicPrevious: () -> Unit = {},
    onMusicSeek: (Long) -> Unit = {},
    onOpenMusicApp: () -> Unit = {},
    onToggleDashboardWidget: (String) -> Unit = {},
    onResetDashboardWidgets: () -> Unit = {},
    onMoveDashboardWidget: (Int, Int) -> Unit = { _, _ -> },
    onToggleKeepScreenOn: () -> Unit = {},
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
    onOpenManager: () -> Unit,
    onCollapseSettled: () -> Unit
) {
    val current by state
    val isLeft = current.side == GameDeckSide.LEFT
    val openProgress = remember {
        Animatable(if (current.expanded) 1f else 0f)
    }

    LaunchedEffect(current.expanded) {
        if (current.expanded) {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = 400f
                )
            )
        } else {
            if (openProgress.value > 0f) {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = 470f
                    )
                )
            }
            onCollapseSettled()
        }
    }

    if (!isWindowExpanded) {
        EdgeDeckHandle(
            isLeft = isLeft,
            isPressed = isHandlePressed
        )
    } else {
        val density = LocalDensity.current
        val slideOffset = with(density) { 26.dp.toPx() }
        val screenHeightPx = LocalContext.current.resources.displayMetrics.heightPixels.toFloat().coerceAtLeast(1f)
        val panelHeightPx = (screenHeightPx * 0.88f)
            .coerceIn(with(density) { 316.dp.toPx() }, with(density) { 356.dp.toPx() })
            .coerceAtLeast(1f)
        val pivotY = (0.5f + (handleYOffsetPx.toFloat() / panelHeightPx)).coerceIn(0.10f, 0.90f)
        var lastBanner by remember { mutableStateOf("") }
        var lastBannerIcon by remember { mutableStateOf("check_circle") }
        LaunchedEffect(current.statusBannerKey) {
            current.statusBanner?.let {
                lastBanner = it
                lastBannerIcon = current.statusBannerIcon
            }
        }
        val bannerText = current.statusBanner ?: lastBanner

        Box(modifier = Modifier.fillMaxSize()) {
            GameDeckWorkspace(
                state = current,
                openProgress = openProgress.value.coerceIn(0f, 1f),
                slideOffsetPx = slideOffset,
                pivotY = pivotY,
                onCollapse = onCollapse,
                onProfileSelected = onProfileSelected,
                onSetAutoMode = onSetAutoMode,
                onRefreshRateSelected = onRefreshRateSelected,
                onBrightnessChanged = onBrightnessChanged,
                onVolumeChanged = onVolumeChanged,
                onToggleMute = onToggleMute,
                onMusicPlayPause = onMusicPlayPause,
                onMusicNext = onMusicNext,
                onMusicPrevious = onMusicPrevious,
                onMusicSeek = onMusicSeek,
                onOpenMusicApp = onOpenMusicApp,
                onToggleDashboardWidget = onToggleDashboardWidget,
                onResetDashboardWidgets = onResetDashboardWidgets,
                onMoveDashboardWidget = onMoveDashboardWidget,
                onToggleKeepScreenOn = onToggleKeepScreenOn,
                onToggleDnd = onToggleDnd,
                onToggleAutoBrightnessLock = onToggleAutoBrightnessLock,
                onToggleRotationLock = onToggleRotationLock,
                onClearRam = onClearRam,
                onTakeScreenshot = onTakeScreenshot,
                onQuickAppClick = onQuickAppClick,
                onToggleQuickApp = onToggleQuickApp,
                onAppPickerVisibilityChanged = onAppPickerVisibilityChanged,
                onWidgetEditorVisibilityChanged = onWidgetEditorVisibilityChanged,
                onFloatingHudChange = onFloatingHudChange,
                onOpenManager = onOpenManager
            )
            AnimatedVisibility(
                visible = current.statusBanner != null,
                enter = fadeIn(tween(200)) + slideInVertically(
                    animationSpec = tween(200),
                    initialOffsetY = { it / 2 }
                ),
                exit = fadeOut(tween(200)) + slideOutVertically(
                    animationSpec = tween(200),
                    targetOffsetY = { it / 2 }
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ) {
                StatusBannerPill(text = bannerText, iconName = lastBannerIcon)
            }
        }
    }
}

@Composable
private fun EdgeDeckHandle(
    isLeft: Boolean,
    isPressed: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    var hinting by remember { mutableStateOf(true) }

    val handleWidth by animateDpAsState(
        targetValue = when {
            isPressed -> 10.dp
            hinting -> 8.dp
            else -> 5.dp
        },
        animationSpec = motion.defaultSpatialSpec(),
        label = "deckHandleWidth"
    )
    val handleHeight by animateDpAsState(
        targetValue = when {
            isPressed -> 68.dp
            hinting -> 64.dp
            else -> 48.dp
        },
        animationSpec = motion.defaultSpatialSpec(),
        label = "deckHandleHeight"
    )
    val handleAlpha by animateFloatAsState(
        targetValue = if (isPressed || hinting) 0.96f else 0.62f,
        animationSpec = motion.defaultEffectsSpec(),
        label = "deckHandleAlpha"
    )

    LaunchedEffect(Unit) {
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
                .graphicsLayer { alpha = handleAlpha },
            shape = CircleShape,
            color = scheme.primary,
            contentColor = scheme.onPrimary,
            shadowElevation = 8.dp
        ) {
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

@Composable
private fun GameDeckWorkspace(
    state: GameDeckUiState,
    openProgress: Float,
    slideOffsetPx: Float,
    pivotY: Float,
    onCollapse: () -> Unit,
    onProfileSelected: (String?) -> Unit,
    onSetAutoMode: (Boolean) -> Unit,
    onRefreshRateSelected: (Int?) -> Unit,
    onBrightnessChanged: (Int, Boolean) -> Unit,
    onVolumeChanged: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onMusicPlayPause: () -> Unit,
    onMusicNext: () -> Unit,
    onMusicPrevious: () -> Unit,
    onMusicSeek: (Long) -> Unit,
    onOpenMusicApp: () -> Unit,
    onToggleDashboardWidget: (String) -> Unit,
    onResetDashboardWidgets: () -> Unit,
    onMoveDashboardWidget: (Int, Int) -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleAutoBrightnessLock: () -> Unit,
    onToggleRotationLock: () -> Unit,
    onClearRam: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onQuickAppClick: (String) -> Unit,
    onToggleQuickApp: (String) -> Unit,
    onAppPickerVisibilityChanged: (Boolean) -> Unit,
    onWidgetEditorVisibilityChanged: (Boolean) -> Unit,
    onFloatingHudChange: (FloatingFpsConfig) -> Unit,
    onOpenManager: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    var isWidgetEditorMounted by remember { mutableStateOf(false) }
    var isWidgetEditorClosing by remember { mutableStateOf(false) }
    val widgetEditorProgress = remember { Animatable(0f) }

    LaunchedEffect(pagerState.currentPage) {
        onAppPickerVisibilityChanged(pagerState.currentPage == 2)
    }

    val openWidgetEditor: () -> Unit = {
        if (!isWidgetEditorMounted && !isWidgetEditorClosing) {
            onWidgetEditorVisibilityChanged(true)
            isWidgetEditorMounted = true
            coroutineScope.launch {
                widgetEditorProgress.snapTo(0f)
                widgetEditorProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 420f
                    )
                )
            }
        }
    }

    val closeWidgetEditor: () -> Unit = {
        if (isWidgetEditorMounted && !isWidgetEditorClosing) {
            isWidgetEditorClosing = true
            coroutineScope.launch {
                widgetEditorProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 200,
                        easing = FastOutSlowInEasing
                    )
                )
                isWidgetEditorMounted = false
                isWidgetEditorClosing = false
                onWidgetEditorVisibilityChanged(false)
            }
        }
    }

    val isLeft = state.side == GameDeckSide.LEFT
    val closeThreshold = with(density) { 26.dp.toPx() }
    val editorP = widgetEditorProgress.value.coerceIn(0f, 1f)
    val safeAlpha = state.opacity.coerceIn(0.45f, 1f)

    val headerSwipeDismiss = Modifier.pointerInput(isLeft, closeThreshold) {
        var dx = 0f
        var dy = 0f
        detectDragGestures(
            onDragStart = {
                dx = 0f
                dy = 0f
            },
            onDragEnd = {
                val outward = if (isLeft) -dx else dx
                if (abs(dx) > abs(dy) * 1.15f && outward > closeThreshold) {
                    onCollapse()
                }
            },
            onDragCancel = {
                dx = 0f
                dy = 0f
            }
        ) { change, dragAmount ->
            change.consume()
            dx += dragAmount.x
            dy += dragAmount.y
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        val panelWidth = if (isLandscape) {
            (maxWidth * 0.48f).coerceIn(330.dp, 376.dp)
        } else {
            (maxWidth - 28.dp).coerceIn(304.dp, 368.dp)
        }
        val panelHeight = if (isLandscape) {
            (maxHeight - 20.dp).coerceIn(308.dp, 362.dp)
        } else {
            (maxHeight * 0.68f).coerceIn(380.dp, 540.dp)
        }

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isWidgetEditorMounted) {
                    detectTapGestures {
                        if (!isWidgetEditorMounted) {
                            onCollapse()
                        }
                    }
                }
        )

        val outerShape = RoundedCornerShape(30.dp)
        val headerGlowColor = lerp(scheme.surfaceContainerHigh, scheme.primaryContainer, 0.24f)
            .copy(alpha = safeAlpha)
        val shellBaseColor = scheme.surfaceContainerLow.copy(alpha = safeAlpha)
        val deepCanvasColor = scheme.surfaceContainerLowest.copy(
            alpha = (safeAlpha * 0.96f).coerceIn(0.42f, 0.98f)
        )

        CompositionLocalProvider(LocalDeckOpacity provides safeAlpha) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                        .width(panelWidth)
                        .height(panelHeight)
                        .graphicsLayer {
                            val s = (0.91f + 0.09f * openProgress) * (1f - 0.05f * editorP)
                            scaleX = s
                            scaleY = s
                            alpha = ((openProgress * 1.25f).coerceIn(0f, 1f) * (1f - 2.3f * editorP).coerceIn(0f, 1f))
                            translationX = if (isLeft) {
                                -(1f - openProgress) * slideOffsetPx
                            } else {
                                (1f - openProgress) * slideOffsetPx
                            }
                            transformOrigin = TransformOrigin(if (isLeft) 0f else 1f, pivotY)
                        }
                        .shadow(16.dp, outerShape)
                        .clip(outerShape)
                        .background(
                            Brush.verticalGradient(
                                0.0f to headerGlowColor,
                                0.30f to shellBaseColor,
                                1.0f to shellBaseColor
                            )
                        )
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(headerSwipeDismiss)
                                .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SoftDeckHeaderRow(
                                state = state,
                                onOpenWidgetEditor = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    openWidgetEditor()
                                }
                            )

                            SoftPillTabBar(
                                selectedIndex = pagerState.targetPage,
                                quickAppsCount = state.quickApps.size,
                                onSelect = { index ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                                .clip(RoundedCornerShape(25.dp))
                                .background(deepCanvasColor)
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                key = { it }
                            ) { page ->
                                when (page) {
                                    0 -> SoftDashboardTab(
                                        state = state,
                                        onProfileSelected = onProfileSelected,
                                        onSetAutoMode = onSetAutoMode,
                                        onRefreshRateSelected = onRefreshRateSelected,
                                        onBrightnessChanged = onBrightnessChanged,
                                        onVolumeChanged = onVolumeChanged,
                                        onToggleMute = onToggleMute,
                                        onMusicPlayPause = onMusicPlayPause,
                                        onMusicNext = onMusicNext,
                                        onMusicPrevious = onMusicPrevious,
                                        onMusicSeek = onMusicSeek,
                                        onOpenMusicApp = onOpenMusicApp,
                                        onQuickAppClick = onQuickAppClick,
                                        onOpenAppsTab = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            coroutineScope.launch { pagerState.animateScrollToPage(2) }
                                        }
                                    )
                                    1 -> SoftToolsTab(
                                        state = state,
                                        onToggleKeepScreenOn = onToggleKeepScreenOn,
                                        onToggleDnd = onToggleDnd,
                                        onToggleAutoBrightnessLock = onToggleAutoBrightnessLock,
                                        onToggleRotationLock = onToggleRotationLock,
                                        onClearRam = onClearRam,
                                        onTakeScreenshot = onTakeScreenshot,
                                        onFloatingHudChange = onFloatingHudChange,
                                        onOpenManager = onOpenManager
                                    )
                                    else -> SoftAppsTab(
                                        quickApps = state.quickApps,
                                        onQuickAppClick = onQuickAppClick,
                                        onToggleQuickApp = onToggleQuickApp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWidgetEditorMounted) {
            FullScreenWidgetEditorOverlay(
                state = state,
                progress = editorP,
                onToggleWidget = onToggleDashboardWidget,
                onMoveWidget = onMoveDashboardWidget,
                onResetWidgets = onResetDashboardWidgets,
                onDone = closeWidgetEditor
            )
        }
    }
}

@Composable
private fun SoftDeckHeaderRow(
    state: GameDeckUiState,
    onOpenWidgetEditor: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val fps = state.fps.coerceAtLeast(0)
    val targetHz = state.targetHz.coerceAtLeast(1)
    val fpsRatio = fps.toFloat() / targetHz.toFloat()
    val rawFpsColor = when {
        fps <= 0 -> scheme.onSurfaceVariant
        fpsRatio >= 0.90f -> scheme.primary
        fpsRatio >= 0.65f -> scheme.tertiary
        else -> scheme.error
    }
    val fpsColor by animateColorAsState(
        targetValue = rawFpsColor,
        animationSpec = tween(220),
        label = "softHeaderFpsColor"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (fps > 0) "$fps" else "--",
                style = TextStyle(
                    fontSize = 23.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.6).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fpsColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "FPS",
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp),
                maxLines = 1,
                softWrap = false
            )
            if (fps > 0 && state.frametimeMs > 0f) {
                Text(
                    text = String.format(Locale.US, "· %.1fms", state.frametimeMs),
                    style = TextStyle(
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = 2.dp),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            MetricChip(
                icon = Icons.Rounded.Thermostat,
                label = state.tempLabel
            )
            BatteryCapsulePill(
                percent = state.batteryPercent,
                isCharging = state.isCharging,
                isBatterySaver = state.isBatterySaver,
                isEcoProfile = state.profile.trim().equals("Eco", ignoreCase = true)
            )
            Surface(
                onClick = onOpenWidgetEditor,
                modifier = Modifier.size(32.dp),
                shape = CircleShape,
                color = scheme.primary,
                contentColor = scheme.onPrimary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Atur Widget",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SoftPillTabBar(
    selectedIndex: Int,
    quickAppsCount: Int,
    onSelect: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tabs = listOf(
        "DASHBOARD",
        "TOOLS",
        if (quickAppsCount > 0) "APPS · $quickAppsCount" else "APPS"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { idx, title ->
            val selected = selectedIndex == idx
            val bg by animateColorAsState(
                targetValue = if (selected) {
                    scheme.primary
                } else {
                    scheme.surfaceContainerLowest.copy(alpha = 0.82f)
                },
                animationSpec = tween(200),
                label = "softPillTabBg_$idx"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                animationSpec = tween(200),
                label = "softPillTabFg_$idx"
            )
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.94f else 1f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                label = "softPillTabScale_$idx"
            )

            Box(
                modifier = Modifier
                    .weight(if (idx == 0) 1.18f else 0.91f)
                    .height(34.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(idx) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = fg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SoftDashboardTab(
    state: GameDeckUiState,
    onProfileSelected: (String?) -> Unit,
    onSetAutoMode: (Boolean) -> Unit,
    onRefreshRateSelected: (Int?) -> Unit,
    onBrightnessChanged: (Int, Boolean) -> Unit,
    onVolumeChanged: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onMusicPlayPause: () -> Unit,
    onMusicNext: () -> Unit,
    onMusicPrevious: () -> Unit,
    onMusicSeek: (Long) -> Unit,
    onOpenMusicApp: () -> Unit,
    onQuickAppClick: (String) -> Unit,
    onOpenAppsTab: () -> Unit
) {
    val orderedKeys = state.widgetOrder.ifEmpty { DEFAULT_DASHBOARD_WIDGET_ORDER }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        orderedKeys.forEach { widgetKey ->
            when (widgetKey) {
                "telemetry" -> if (state.showTelemetryWidget) {
                    SoftTelemetryPairCard(state = state)
                }
                "profile" -> if (state.showProfileWidget) {
                    SoftProfileCard(
                        state = state,
                        onProfileSelected = onProfileSelected,
                        onToggleAutoMode = { onSetAutoMode(!state.profileAutoMode) }
                    )
                }
                "music" -> if (state.showMusicWidget) {
                    SoftPixelMusicCard(
                        title = state.musicTitle,
                        artist = state.musicArtist,
                        packageName = state.musicPackage,
                        albumArt = state.musicArt,
                        isPlaying = state.isMusicPlaying,
                        positionMs = state.musicPositionMs,
                        durationMs = state.musicDurationMs,
                        onPrevious = onMusicPrevious,
                        onPlayPause = onMusicPlayPause,
                        onNext = onMusicNext,
                        onSeek = onMusicSeek,
                        onOpenApp = onOpenMusicApp
                    )
                }
                "refresh_rate" -> if (state.showRefreshRateWidget) {
                    SoftRefreshRateRow(
                        modes = state.rrModes,
                        selectedHz = state.selectedRrHz,
                        liveHz = state.targetHz,
                        gameScoped = state.gamePackage != null,
                        perApp = state.rrPerApp,
                        onSelect = onRefreshRateSelected
                    )
                }
                "sliders" -> if (state.showSlidersWidget) {
                    SoftConnectedSlidersCard(
                        brightnessPercent = state.brightnessPercent,
                        volumePercent = state.volumePercent,
                        volumeMuted = state.volumeMuted,
                        onBrightnessChanged = onBrightnessChanged,
                        onVolumeChanged = onVolumeChanged,
                        onToggleMute = onToggleMute
                    )
                }
            }
        }

        if (state.quickApps.isNotEmpty()) {
            SoftPinnedAppsStrip(
                quickApps = state.quickApps,
                onQuickAppClick = onQuickAppClick,
                onEditClick = onOpenAppsTab
            )
        }
    }
}

@Composable
private fun SoftTelemetryPairCard(state: GameDeckUiState) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ExpressiveRadialGauge(
            percent = state.cpuPercent,
            label = "CPU",
            activeColor = scheme.primary,
            badgeContainerColor = scheme.primaryContainer,
            badgeContentColor = scheme.onPrimaryContainer,
            shape = softHorizontalShape(index = 0, count = 2, outer = 22.dp, inner = 7.dp),
            modifier = Modifier
                .weight(1f)
                .height(106.dp)
        )
        ExpressiveRadialGauge(
            percent = state.gpuPercent,
            label = "GPU",
            activeColor = scheme.tertiary,
            badgeContainerColor = scheme.tertiaryContainer,
            badgeContentColor = scheme.onTertiaryContainer,
            shape = softHorizontalShape(index = 1, count = 2, outer = 22.dp, inner = 7.dp),
            modifier = Modifier
                .weight(1f)
                .height(106.dp)
        )
    }
}

@Composable
private fun SoftProfileCard(
    state: GameDeckUiState,
    onProfileSelected: (String?) -> Unit,
    onToggleAutoMode: () -> Unit,
    interactive: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val autoMode = state.profileAutoMode

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Surface(
            shape = softConnectedShape(index = 0, count = 2, outer = 22.dp, inner = 7.dp),
            color = softCardBg(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "Profil Performa",
                        style = TextStyle(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = state.profile,
                        style = TextStyle(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                SoftModePillButton(
                    autoMode = autoMode,
                    onToggle = onToggleAutoMode,
                    interactive = interactive
                )
            }
        }

        Surface(
            shape = softConnectedShape(index = 1, count = 2, outer = 22.dp, inner = 7.dp),
            color = softCardBg(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                deckProfileOptions.forEachIndexed { idx, option ->
                    val manualSelected = !autoMode && deckOverrideSelected(state.profileOverride, option)
                    val autoActive = autoMode && state.profile.trim().equals(option.fullLabel, ignoreCase = true)
                    val highlighted = manualSelected || autoActive
                    val pillBg by animateColorAsState(
                        targetValue = when {
                            manualSelected -> scheme.primary
                            autoActive -> scheme.secondaryContainer
                            else -> scheme.surfaceContainer
                        },
                        animationSpec = tween(190),
                        label = "softProfBg_$idx"
                    )
                    val pillFg by animateColorAsState(
                        targetValue = when {
                            manualSelected -> scheme.onPrimary
                            autoActive -> scheme.onSecondaryContainer
                            autoMode -> scheme.onSurfaceVariant.copy(alpha = 0.65f)
                            else -> scheme.onSurface
                        },
                        animationSpec = tween(190),
                        label = "softProfFg_$idx"
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                        label = "softProfScale_$idx"
                    )
                    val shape = if (highlighted) {
                        CircleShape
                    } else {
                        softHorizontalShape(index = idx, count = deckProfileOptions.size, outer = 16.dp, inner = 8.dp)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                            .clip(shape)
                            .background(pillBg)
                            .then(
                                if (interactive) {
                                    Modifier.clickable(
                                        interactionSource = interactionSource,
                                        indication = ripple()
                                    ) {
                                        if (!autoMode) {
                                            onProfileSelected(option.command)
                                        } else {
                                            onProfileSelected(null)
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.shortLabel,
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = pillFg,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SoftModePillButton(
    autoMode: Boolean,
    onToggle: () -> Unit,
    interactive: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val pillBg by animateColorAsState(
        targetValue = if (autoMode) scheme.tertiary else scheme.primary,
        animationSpec = tween(200),
        label = "softModePillBg"
    )
    val pillFg by animateColorAsState(
        targetValue = if (autoMode) scheme.onTertiary else scheme.onPrimary,
        animationSpec = tween(200),
        label = "softModePillFg"
    )
    val inner: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (autoMode) "Auto" else "Manual",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
    if (interactive) {
        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = pillBg,
            contentColor = pillFg,
            content = inner
        )
    } else {
        Surface(
            shape = CircleShape,
            color = pillBg,
            contentColor = pillFg,
            content = inner
        )
    }
}

@Composable
private fun SoftPixelMusicCard(
    title: String,
    artist: String,
    packageName: String?,
    albumArt: Bitmap?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenApp: () -> Unit,
    interactive: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val appIcon = rememberAppIcon(packageName)
    val artBitmap = remember(albumArt) {
        albumArt?.takeIf { !it.isRecycled }?.asImageBitmap()
    }
    val hasTrack = title.isNotBlank()
    val displayTitle = title.ifBlank { "Tidak ada musik diputar" }
    val displaySubtitle = when {
        artist.isNotBlank() -> artist
        hasTrack -> "Media aktif"
        else -> "Putar musik di aplikasi pemutar"
    }

    var livePosMs by remember(positionMs, durationMs) { mutableLongStateOf(positionMs) }
    LaunchedEffect(isPlaying, positionMs, durationMs) {
        livePosMs = positionMs
        if (isPlaying && durationMs > 0L) {
            while (true) {
                delay(500L)
                livePosMs = (livePosMs + 500L).coerceAtMost(durationMs)
            }
        }
    }

    val progressFraction = if (durationMs > 0L) {
        (livePosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val cardBg by animateColorAsState(
        targetValue = if (hasTrack) scheme.primary else softCardBg(),
        animationSpec = tween(260),
        label = "softMusicCardBg"
    )
    val titleColor by animateColorAsState(
        targetValue = if (hasTrack) scheme.onPrimary else scheme.onSurface,
        animationSpec = tween(260),
        label = "softMusicTitleColor"
    )
    val subColor by animateColorAsState(
        targetValue = if (hasTrack) scheme.onPrimary.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
        animationSpec = tween(260),
        label = "softMusicSubColor"
    )
    val skipBtnBg = if (hasTrack) scheme.onPrimary.copy(alpha = 0.18f) else scheme.surfaceContainerHigh
    val skipBtnFg = if (hasTrack) scheme.onPrimary else scheme.onSurface
    val playBtnBg = if (hasTrack) scheme.surfaceContainerLowest else scheme.secondaryContainer
    val playBtnFg = if (hasTrack) scheme.primary else scheme.onSecondaryContainer

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (hasTrack) scheme.onPrimary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh)
                        .clickable(enabled = interactive && !packageName.isNullOrBlank()) { onOpenApp() },
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(
                        targetState = artBitmap,
                        animationSpec = tween(220),
                        label = "softMusicArt"
                    ) { bmp ->
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (appIcon != null) {
                            Image(
                                bitmap = appIcon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = titleColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = interactive && !packageName.isNullOrBlank()) { onOpenApp() },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = displayTitle,
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = displaySubtitle,
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SoftCircularIconBtn(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Sebelumnya",
                        bg = skipBtnBg,
                        fg = skipBtnFg,
                        size = 30.dp,
                        iconSize = 17.dp,
                        enabled = interactive,
                        onClick = onPrevious
                    )
                    SoftCircularIconBtn(
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda" else "Putar",
                        bg = playBtnBg,
                        fg = playBtnFg,
                        size = 34.dp,
                        iconSize = 19.dp,
                        enabled = interactive,
                        onClick = onPlayPause
                    )
                    SoftCircularIconBtn(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Berikutnya",
                        bg = skipBtnBg,
                        fg = skipBtnFg,
                        size = 30.dp,
                        iconSize = 17.dp,
                        enabled = interactive,
                        onClick = onNext
                    )
                }
            }

            if (durationMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatTrackDuration(livePosMs),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = subColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    ExpressiveWavySeekbar(
                        progress = progressFraction,
                        isPlaying = isPlaying,
                        enabled = interactive,
                        activeColor = if (hasTrack) scheme.onPrimary else scheme.primary,
                        inactiveColor = if (hasTrack) scheme.onPrimary.copy(alpha = 0.28f) else scheme.surfaceContainerHighest,
                        onSeekFraction = { frac ->
                            val target = (frac * durationMs).toLong()
                            livePosMs = target
                            onSeek(target)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatTrackDuration(durationMs),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = subColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun SoftCircularIconBtn(
    icon: ImageVector,
    contentDescription: String?,
    bg: Color,
    fg: Color,
    size: Dp,
    iconSize: Dp,
    enabled: Boolean,
    onClick: () -> Unit
) {
    if (enabled) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(size),
            shape = CircleShape,
            color = bg,
            contentColor = fg
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    } else {
        Surface(
            modifier = Modifier.size(size),
            shape = CircleShape,
            color = bg,
            contentColor = fg
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
private fun SoftRefreshRateRow(
    modes: List<Int>,
    selectedHz: Int?,
    liveHz: Int,
    gameScoped: Boolean = false,
    perApp: Boolean = false,
    onSelect: (Int?) -> Unit,
    interactive: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }
    val sortedModes = remember(modes) { modes.distinct().sorted() }
    val displayLiveHz = if (liveHz > 0) liveHz else (selectedHz ?: 60)
    val pillLabel = when {
        selectedHz != null && perApp -> "Game · $selectedHz Hz"
        selectedHz != null -> "$selectedHz Hz"
        gameScoped -> "Global · $displayLiveHz Hz"
        else -> "Auto · $displayLiveHz Hz"
    }
    val pillBg = if (selectedHz != null) scheme.primary else scheme.secondaryContainer
    val pillFg = if (selectedHz != null) scheme.onPrimary else scheme.onSecondaryContainer

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = softCardBg(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoftCircleIconBadge(
                icon = Icons.Rounded.Refresh,
                containerColor = scheme.secondaryContainer,
                iconTint = scheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "Refresh Rate",
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Layar aktif $displayLiveHz Hz",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Box {
                val pillInner: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = pillLabel,
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (interactive) {
                    Surface(
                        onClick = { menuExpanded = true },
                        shape = CircleShape,
                        color = pillBg,
                        contentColor = pillFg,
                        content = pillInner
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (gameScoped) {
                                        "Ikut Global ($displayLiveHz Hz)"
                                    } else {
                                        "Auto ($displayLiveHz Hz)"
                                    },
                                    fontWeight = if (selectedHz == null) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onSelect(null)
                            }
                        )
                        sortedModes.forEach { hz ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "$hz Hz",
                                        fontWeight = if (selectedHz == hz) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSelect(hz)
                                }
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        contentColor = pillFg,
                        content = pillInner
                    )
                }
            }
        }
    }
}

@Composable
private fun SoftConnectedSlidersCard(
    brightnessPercent: Int,
    volumePercent: Int,
    volumeMuted: Boolean,
    onBrightnessChanged: (Int, Boolean) -> Unit,
    onVolumeChanged: (Int) -> Unit,
    onToggleMute: () -> Unit,
    interactive: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    var brightnessDragging by remember { mutableStateOf(false) }
    var brightnessLocal by remember { mutableIntStateOf(brightnessPercent.coerceIn(5, 100)) }
    LaunchedEffect(brightnessPercent) {
        if (!brightnessDragging) {
            brightnessLocal = brightnessPercent.coerceIn(5, 100)
        }
    }
    var volumeDragging by remember { mutableStateOf(false) }
    var volumeLocal by remember {
        mutableIntStateOf(if (volumeMuted) 0 else volumePercent.coerceIn(0, 100))
    }
    LaunchedEffect(volumePercent, volumeMuted) {
        if (!volumeDragging) {
            volumeLocal = if (volumeMuted) 0 else volumePercent.coerceIn(0, 100)
        }
    }

    val brightnessFraction = (brightnessLocal / 100f).coerceIn(0.05f, 1f)
    val volumeFraction = (volumeLocal / 100f).coerceIn(0f, 1f)
    val brightnessIcon = when {
        brightnessFraction < 0.33f -> Icons.Rounded.BrightnessLow
        brightnessFraction < 0.66f -> Icons.Rounded.BrightnessMedium
        else -> Icons.Rounded.BrightnessHigh
    }
    val volumeIcon = when {
        volumeMuted || volumeFraction <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeMute
        volumeFraction < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Surface(
            shape = softConnectedShape(index = 0, count = 2, outer = 22.dp, inner = 7.dp),
            color = softCardBg(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SoftCircleIconBadge(
                        icon = brightnessIcon,
                        containerColor = scheme.tertiaryContainer,
                        iconTint = scheme.onTertiaryContainer,
                        size = 32.dp,
                        iconSize = 17.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Kecerahan",
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$brightnessLocal%",
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.tertiary
                    )
                }
                DeckExpressiveSlider(
                    value = brightnessLocal,
                    min = 5,
                    max = 100,
                    accentColor = scheme.tertiary,
                    enabled = interactive,
                    onValueChange = { pct, commit ->
                        brightnessDragging = !commit
                        brightnessLocal = pct
                        onBrightnessChanged(pct, commit)
                    }
                )
            }
        }

        Surface(
            shape = softConnectedShape(index = 1, count = 2, outer = 22.dp, inner = 7.dp),
            color = softCardBg(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = if (interactive) {
                            Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onToggleMute)
                        } else {
                            Modifier
                        }
                    ) {
                        SoftCircleIconBadge(
                            icon = volumeIcon,
                            containerColor = if (volumeMuted || volumeLocal == 0) {
                                scheme.errorContainer
                            } else {
                                scheme.primaryContainer
                            },
                            iconTint = if (volumeMuted || volumeLocal == 0) {
                                scheme.onErrorContainer
                            } else {
                                scheme.onPrimaryContainer
                            },
                            size = 32.dp,
                            iconSize = 17.dp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Suara",
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$volumeLocal%",
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = if (volumeMuted || volumeLocal == 0) scheme.error else scheme.primary
                    )
                }
                DeckExpressiveSlider(
                    value = volumeLocal,
                    min = 0,
                    max = 100,
                    accentColor = scheme.primary,
                    enabled = interactive,
                    onValueChange = { pct, commit ->
                        volumeDragging = !commit
                        volumeLocal = pct
                        onVolumeChanged(pct)
                    }
                )
            }
        }
    }
}

@Composable
private fun SoftPinnedAppsStrip(
    quickApps: List<GameDeckQuickApp>,
    onQuickAppClick: (String) -> Unit,
    onEditClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = softCardBg(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickApps.forEach { app ->
                val icon = rememberAppIcon(app.packageName)
                Surface(
                    onClick = { onQuickAppClick(app.packageName) },
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Text(
                                text = app.label.take(1).uppercase(Locale.ROOT),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface
                            )
                        }
                    }
                }
            }
            Surface(
                onClick = onEditClick,
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Kelola pintasan",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SoftToolsTab(
    state: GameDeckUiState,
    onToggleKeepScreenOn: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleAutoBrightnessLock: () -> Unit,
    onToggleRotationLock: () -> Unit,
    onClearRam: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onFloatingHudChange: (FloatingFpsConfig) -> Unit,
    onOpenManager: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SoftSectionTitle("Overlay & Layar")
            FloatingHudDeckCard(
                config = state.floatingHud,
                shape = softConnectedShape(index = 0, count = 4, outer = 22.dp, inner = 6.dp),
                onChange = onFloatingHudChange
            )
            SoftToolSwitchRow(
                icon = Icons.Rounded.Visibility,
                badgeBg = scheme.tertiaryContainer,
                badgeFg = scheme.onTertiaryContainer,
                title = "Layar Tetap Nyala",
                subtitle = if (state.keepScreenOn) "Aktif selama sesi" else "Ikut pengaturan sistem",
                checked = state.keepScreenOn,
                shape = softConnectedShape(index = 1, count = 4, outer = 22.dp, inner = 6.dp),
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleKeepScreenOn()
                }
            )
            SoftToolSwitchRow(
                icon = Icons.Rounded.BrightnessAuto,
                badgeBg = scheme.secondaryContainer,
                badgeFg = scheme.onSecondaryContainer,
                title = "Kunci Kecerahan",
                subtitle = if (state.autoBrightnessLocked) "Kecerahan otomatis dimatikan" else "Kecerahan otomatis aktif",
                checked = state.autoBrightnessLocked,
                shape = softConnectedShape(index = 2, count = 4, outer = 22.dp, inner = 6.dp),
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleAutoBrightnessLock()
                }
            )
            SoftToolSwitchRow(
                icon = Icons.Rounded.ScreenLockRotation,
                badgeBg = scheme.primaryContainer,
                badgeFg = scheme.onPrimaryContainer,
                title = "Kunci Rotasi",
                subtitle = if (state.rotationLocked) "Orientasi layar terkunci" else "Rotasi layar bebas",
                checked = state.rotationLocked,
                shape = softConnectedShape(index = 3, count = 4, outer = 22.dp, inner = 6.dp),
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRotationLock()
                }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SoftSectionTitle("Fokus & Utilitas")
            SoftToolSwitchRow(
                icon = Icons.Rounded.NotificationsOff,
                badgeBg = scheme.errorContainer,
                badgeFg = scheme.onErrorContainer,
                title = "Jangan Ganggu",
                subtitle = if (state.dndEnabled) "Notifikasi dibisukan" else "Semua notifikasi masuk",
                checked = state.dndEnabled,
                shape = softConnectedShape(index = 0, count = 4, outer = 22.dp, inner = 6.dp),
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleDnd()
                }
            )
            SoftToolActionRow(
                icon = Icons.Rounded.CleaningServices,
                badgeBg = scheme.tertiaryContainer,
                badgeFg = scheme.onTertiaryContainer,
                title = "Bersihkan RAM",
                subtitle = state.ramStatusLabel,
                shape = softConnectedShape(index = 1, count = 4, outer = 22.dp, inner = 6.dp),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClearRam()
                }
            )
            SoftToolActionRow(
                icon = Icons.Rounded.Screenshot,
                badgeBg = scheme.secondaryContainer,
                badgeFg = scheme.onSecondaryContainer,
                title = "Screenshot",
                subtitle = "Tangkap layar instan",
                shape = softConnectedShape(index = 2, count = 4, outer = 22.dp, inner = 6.dp),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTakeScreenshot()
                }
            )
            SoftToolActionRow(
                icon = Icons.Rounded.Apps,
                badgeBg = scheme.primaryContainer,
                badgeFg = scheme.onPrimaryContainer,
                title = "Lumina Manager",
                subtitle = "Buka aplikasi utama",
                shape = softConnectedShape(index = 3, count = 4, outer = 22.dp, inner = 6.dp),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenManager()
                }
            )
        }
    }
}

@Composable
private fun SoftSectionTitle(title: String) {
    Text(
        text = title,
        style = TextStyle(
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, bottom = 3.dp),
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun SoftCircleIconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun SoftToolSwitchRow(
    icon: ImageVector,
    badgeBg: Color,
    badgeFg: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    onToggle: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onToggle,
        shape = shape,
        color = softCardBg(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            SoftCircleIconBadge(
                icon = icon,
                containerColor = badgeBg,
                iconTint = badgeFg
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = TextStyle(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = scheme.onPrimary,
                    checkedTrackColor = scheme.primary,
                    checkedIconColor = scheme.primary,
                    uncheckedThumbColor = scheme.onSurfaceVariant,
                    uncheckedTrackColor = scheme.surfaceContainerHighest,
                    uncheckedIconColor = scheme.surface,
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun SoftToolActionRow(
    icon: ImageVector,
    badgeBg: Color,
    badgeFg: Color,
    title: String,
    subtitle: String,
    shape: Shape,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = shape,
        color = softCardBg(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            SoftCircleIconBadge(
                icon = icon,
                containerColor = badgeBg,
                iconTint = badgeFg
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = TextStyle(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SoftAppsTab(
    quickApps: List<GameDeckQuickApp>,
    onQuickAppClick: (String) -> Unit,
    onToggleQuickApp: (String) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val selectedPackages = remember(quickApps) { quickApps.map { it.packageName }.toSet() }
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val systemMask = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        val loaded = withContext(Dispatchers.IO) {
            ConfigRepository.loadInstalledApps(pm)
                .filter { item ->
                    if (item.packageName == selfPkg) return@filter false
                    if (item.packageName in selectedPackages) return@filter true
                    if (pm.getLaunchIntentForPackage(item.packageName) == null) return@filter false
                    val info = runCatching { pm.getApplicationInfo(item.packageName, 0) }.getOrNull()
                        ?: return@filter false
                    (info.flags and systemMask) == 0
                }
                .sortedWith(
                    compareByDescending<AppItem> { it.packageName in selectedPackages }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                )
        }
        apps = loaded
        loading = false
    }

    val filteredApps = remember(apps, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (quickApps.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = scheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    quickApps.forEach { app ->
                        val icon = rememberAppIcon(app.packageName)
                        Surface(
                            onClick = { onQuickAppClick(app.packageName) },
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = scheme.surfaceContainerLowest.copy(alpha = 0.72f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (icon != null) {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Text(
                                        text = app.label.take(1).uppercase(Locale.ROOT),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp),
                shape = CircleShape,
                color = softCardBg()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Cari & sematkan aplikasi...",
                                fontSize = 11.5.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 12.sp,
                                color = scheme.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(scheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Hapus",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = scheme.tertiary,
                contentColor = scheme.onTertiary
            ) {
                Text(
                    text = "${selectedPackages.size}/$MAX_DECK_QUICK_APPS",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (loading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(modifier = Modifier.size(32.dp))
                }
            } else if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "Aplikasi tidak ditemukan" else "Tidak ada aplikasi pengguna",
                        fontSize = 11.5.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val checked = app.packageName in selectedPackages
                        val enabled = checked || selectedPackages.size < MAX_DECK_QUICK_APPS
                        QuickAppGridTile(
                            app = app,
                            checked = checked,
                            enabled = enabled,
                            onClick = { onToggleQuickApp(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAppGridTile(
    app: AppItem,
    checked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val icon = rememberAppIcon(app.packageName)

    val cornerRadius by animateDpAsState(
        targetValue = if (checked) 22.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "appGridTileCorner"
    )
    val tileBg by animateColorAsState(
        targetValue = if (checked) scheme.primaryContainer else softCardBg(),
        animationSpec = tween(180),
        label = "appGridTileBg"
    )
    val tileText by animateColorAsState(
        targetValue = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = tween(180),
        label = "appGridTileText"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "appGridBadgeBg"
    )

    Surface(
        onClick = { if (enabled) onClick() },
        shape = RoundedCornerShape(cornerRadius),
        color = tileBg,
        contentColor = tileText,
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (checked) {
                                scheme.surfaceContainerLowest.copy(alpha = 0.35f)
                            } else {
                                scheme.surfaceContainerHigh
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (icon != null) {
                        Image(
                            bitmap = icon,
                            contentDescription = app.name,
                            modifier = Modifier
                                .size(25.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = app.name.take(1).uppercase(Locale.ROOT),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = tileText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = app.name,
                    fontSize = 10.sp,
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    color = tileText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingHudDeckCard(
    config: FloatingFpsConfig,
    shape: Shape,
    onChange: (FloatingFpsConfig) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "floatingHudArrow"
    )
    val canDisableMetric = config.activeModuleCount > 1

    Surface(
        shape = shape,
        color = softCardBg(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                SoftCircleIconBadge(
                    icon = Icons.Rounded.Speed,
                    containerColor = scheme.primaryContainer,
                    iconTint = scheme.onPrimaryContainer
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Floating HUD",
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (config.enabled) "Overlay aktif" else "Nonaktif",
                        style = TextStyle(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = if (config.enabled) scheme.primary else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            expanded = !expanded
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Tutup pengaturan" else "Buka pengaturan",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(17.dp)
                            .rotate(arrowRotation)
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onChange(config.copy(enabled = enabled))
                    },
                    thumbContent = {
                        Icon(
                            imageVector = if (config.enabled) Icons.Rounded.Check else Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = scheme.onPrimary,
                        checkedTrackColor = scheme.primary,
                        checkedIconColor = scheme.primary,
                        uncheckedThumbColor = scheme.onSurfaceVariant,
                        uncheckedTrackColor = scheme.surfaceContainerHighest,
                        uncheckedIconColor = scheme.surface,
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(tween(160)),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)
                ) + fadeOut(tween(120))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HudSectionLabel(text = "Metrik Tampil")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HudConfigChip(label = "FPS", selected = config.showFps) {
                            if (config.showFps && !canDisableMetric) return@HudConfigChip
                            onChange(config.copy(showFps = !config.showFps))
                        }
                        HudConfigChip(label = "Frametime", selected = config.showFrametime) {
                            if (config.showFrametime && !canDisableMetric) return@HudConfigChip
                            onChange(config.copy(showFrametime = !config.showFrametime))
                        }
                        HudConfigChip(label = "CPU", selected = config.showCpuCluster) {
                            if (config.showCpuCluster && !canDisableMetric) return@HudConfigChip
                            onChange(config.copy(showCpuCluster = !config.showCpuCluster))
                        }
                        HudConfigChip(label = "Suhu", selected = config.showTemp) {
                            if (config.showTemp && !canDisableMetric) return@HudConfigChip
                            onChange(config.copy(showTemp = !config.showTemp))
                        }
                        HudConfigChip(label = "RAM", selected = config.showRam) {
                            if (config.showRam && !canDisableMetric) return@HudConfigChip
                            onChange(config.copy(showRam = !config.showRam))
                        }
                        HudConfigChip(label = "Profil", selected = config.showProfile) {
                            if (config.showProfile && !canDisableMetric) return@HudConfigChip
                            onChange(config.copy(showProfile = !config.showProfile))
                        }
                    }

                    HudSectionLabel(text = "Ukuran Teks")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HudConfigChip(label = "Kecil", selected = config.scale <= 0.9f) {
                            onChange(config.copy(scale = 0.85f))
                        }
                        HudConfigChip(label = "Normal", selected = config.scale > 0.9f && config.scale < 1.1f) {
                            onChange(config.copy(scale = 1f))
                        }
                        HudConfigChip(label = "Besar", selected = config.scale >= 1.1f) {
                            onChange(config.copy(scale = 1.2f))
                        }
                    }

                    HudSectionLabel(text = "Opasitas Latar")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HudConfigChip(label = "55%", selected = config.bgAlpha < 0.65f) {
                            onChange(config.copy(bgAlpha = 0.55f))
                        }
                        HudConfigChip(label = "75%", selected = config.bgAlpha >= 0.65f && config.bgAlpha < 0.85f) {
                            onChange(config.copy(bgAlpha = 0.75f))
                        }
                        HudConfigChip(label = "90%", selected = config.bgAlpha >= 0.85f) {
                            onChange(config.copy(bgAlpha = 0.9f))
                        }
                    }

                    HudSectionLabel(text = "Interval")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HudConfigChip(label = "150 ms", selected = config.intervalMs == 150) {
                            onChange(config.copy(intervalMs = 150))
                        }
                        HudConfigChip(label = "250 ms", selected = config.intervalMs == 250) {
                            onChange(config.copy(intervalMs = 250))
                        }
                        HudConfigChip(label = "500 ms", selected = config.intervalMs == 500) {
                            onChange(config.copy(intervalMs = 500))
                        }
                        HudConfigChip(label = "1 s", selected = config.intervalMs == 1000) {
                            onChange(config.copy(intervalMs = 1000))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveRadialGauge(
    percent: Int,
    label: String,
    activeColor: Color,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    shape: Shape = RoundedCornerShape(22.dp),
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val safePercent = percent.coerceIn(0, 100)
    val animatedPercent by animateFloatAsState(
        targetValue = safePercent.toFloat(),
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 340f),
        label = "gaugeSweepPercent"
    )

    Surface(
        shape = shape,
        color = softCardBg(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp),
            contentAlignment = Alignment.Center
        ) {
            val inactiveStrokeColor = scheme.surfaceContainerHigh
            val stopDotColor = scheme.onSurfaceVariant.copy(alpha = 0.6f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val scaleX = size.width / 140f
                val scaleY = size.height / 132f
                val s = min(scaleX, scaleY)

                val cx = size.width / 2f
                val cy = size.height * 0.54f
                val radius = 52f * s
                val strokeW = 12f * s

                val totalSweepLen = 217.82f
                val gapLength = 14f
                val clamped = animatedPercent.coerceIn(4f, 96f)
                val activeLen = max(4f, (clamped / 100f) * totalSweepLen - gapLength / 2f)
                val inactiveLen = max(4f, ((100f - clamped) / 100f) * totalSweepLen - gapLength / 2f)
                val inactiveStartLen = activeLen + gapLength

                val activeSweepDeg = (activeLen / totalSweepLen) * 240f
                val inactiveSweepDeg = (inactiveLen / totalSweepLen) * 240f
                val inactiveStartDeg = 150f + (inactiveStartLen / totalSweepLen) * 240f
                val pillAngle = -120f + (clamped / 100f) * 240f

                val arcTopLeft = Offset(cx - radius, cy - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                drawArc(
                    color = inactiveStrokeColor,
                    startAngle = inactiveStartDeg,
                    sweepAngle = inactiveSweepDeg,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                drawArc(
                    color = activeColor,
                    startAngle = 150f,
                    sweepAngle = activeSweepDeg,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                rotate(degrees = 120f, pivot = Offset(cx, cy)) {
                    drawCircle(
                        color = stopDotColor,
                        radius = 2.2f * s,
                        center = Offset(cx, cy - radius)
                    )
                }

                rotate(degrees = pillAngle, pivot = Offset(cx, cy)) {
                    val pillW = 5f * s
                    val pillH = 14f * s
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(cx - pillW / 2f, cy - radius - pillH / 2f),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(top = 13.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$safePercent",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeColor,
                        modifier = Modifier.padding(start = 1.dp, bottom = 2.dp),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = CircleShape,
                    color = badgeContainerColor
                ) {
                    Text(
                        text = label,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeContentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.5.dp),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryCapsulePill(
    percent: Int,
    isCharging: Boolean,
    isBatterySaver: Boolean,
    isEcoProfile: Boolean
) {
    val safePercent = percent.coerceIn(0, 100)
    val fillFraction by animateFloatAsState(
        targetValue = (safePercent / 100f).coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 260),
        label = "batteryPillFill"
    )
    val isLow = !isCharging && safePercent <= 20
    val isSaver = !isCharging && !isLow && (isBatterySaver || isEcoProfile)

    val targetFillColor = when {
        isCharging -> Color(0xFF22C55E)
        isLow -> Color(0xFFEF4444)
        isSaver -> Color(0xFFF97316)
        else -> Color(0xFFFFFFFF)
    }
    val fillColor by animateColorAsState(
        targetValue = targetFillColor,
        animationSpec = tween(durationMillis = 220),
        label = "batteryPillColor"
    )
    val textMeasurer = rememberTextMeasurer()
    val pillTextStyle = remember {
        TextStyle(
            fontSize = 8.5.sp,
            lineHeight = 8.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.3).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    }
    val percentLabel = safePercent.toString()
    val textLayout = remember(percentLabel) {
        textMeasurer.measure(percentLabel, style = pillTextStyle)
    }

    Canvas(
        modifier = Modifier
            .width(if (isCharging) 29.dp else 24.dp)
            .height(12.dp)
    ) {
        val capsuleW = 24.dp.toPx()
        val capsuleH = size.height
        val radiusPx = 3.8.dp.toPx()
        val capsulePath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = capsuleW,
                    bottom = capsuleH,
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            )
        }

        clipPath(capsulePath) {
            drawRect(
                color = Color(0xFF9CA3AF),
                size = Size(capsuleW, capsuleH)
            )
            drawRect(
                color = fillColor,
                size = Size(capsuleW * fillFraction, capsuleH)
            )
            val tx = (capsuleW - textLayout.size.width) / 2f
            val ty = (capsuleH - textLayout.size.height) / 2f
            drawText(
                textLayoutResult = textLayout,
                color = Color(0xFF101318),
                topLeft = Offset(tx, ty)
            )
        }

        if (isCharging) {
            val bx = capsuleW - 1.6.dp.toPx()
            val by = 1.2.dp.toPx()
            val bw = 6.dp.toPx()
            val bh = 9.6.dp.toPx()
            val boltPath = Path().apply {
                moveTo(bx + bw * 0.62f, by)
                lineTo(bx, by + bh * 0.56f)
                lineTo(bx + bw * 0.44f, by + bh * 0.56f)
                lineTo(bx + bw * 0.34f, by + bh)
                lineTo(bx + bw, by + bh * 0.42f)
                lineTo(bx + bw * 0.55f, by + bh * 0.42f)
                close()
            }
            drawPath(
                path = boltPath,
                color = Color(0xFF141218),
                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
            )
            drawPath(
                path = boltPath,
                color = Color.White
            )
        }
    }
}

@Composable
private fun FullScreenWidgetEditorOverlay(
    state: GameDeckUiState,
    progress: Float,
    onToggleWidget: (String) -> Unit,
    onMoveWidget: (Int, Int) -> Unit,
    onResetWidgets: () -> Unit,
    onDone: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    data class WidgetEditorItem(
        val key: String,
        val title: String,
        val icon: ImageVector,
        val enabled: Boolean
    )

    val orderedKeys = state.widgetOrder.ifEmpty { DEFAULT_DASHBOARD_WIDGET_ORDER }
    val allItems = orderedKeys.mapNotNull { key ->
        when (key) {
            "telemetry" -> WidgetEditorItem(key, "Telemetri & CPU/GPU", Icons.Rounded.Speed, state.showTelemetryWidget)
            "profile" -> WidgetEditorItem(key, "Profil Performa", Icons.Rounded.Tune, state.showProfileWidget)
            "music" -> WidgetEditorItem(key, "Pemutar Musik", Icons.Rounded.MusicNote, state.showMusicWidget)
            "refresh_rate" -> WidgetEditorItem(key, "Refresh Rate", Icons.Rounded.Refresh, state.showRefreshRateWidget)
            "sliders" -> WidgetEditorItem(key, "Kecerahan & Suara", Icons.Rounded.BrightnessMedium, state.showSlidersWidget)
            else -> null
        }
    }
    val activeItems = allItems.filter { it.enabled }
    val libraryItems = allItems.filter { !it.enabled }
    val isDefaultConfig = libraryItems.isEmpty() && orderedKeys == DEFAULT_DASHBOARD_WIDGET_ORDER

    var draggedKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var settlingKey by remember { mutableStateOf<String?>(null) }
    var lastSwapMs by remember { mutableLongStateOf(0L) }
    val settlingOffset = remember { Animatable(0f) }

    val defaultStepPx = with(density) { 82.dp.toPx() }
    val itemSpacingPx = with(density) { 12.dp.toPx() }
    val autoScrollMarginPx = with(density) { 54.dp.toPx() }
    val enterSlidePx = with(density) { 26.dp.toPx() }
    val activeListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()

    val currentActiveItems by rememberUpdatedState(activeItems)
    val currentOrderedKeys by rememberUpdatedState(orderedKeys)
    val currentDragOffsetY by rememberUpdatedState(dragOffsetY)

    fun processReorderStep(activeKey: String) {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastSwapMs < 110L) return

        val listVis = currentActiveItems
        val listGlob = currentOrderedKeys
        val curVisIdx = listVis.indexOfFirst { it.key == activeKey }
        val curGlobIdx = listGlob.indexOf(activeKey)
        if (curVisIdx < 0 || curGlobIdx < 0) return

        val visibleMap = activeListState.layoutInfo.visibleItemsInfo.associateBy { it.key }
        val currentSize = visibleMap[activeKey]?.size?.toFloat() ?: defaultStepPx
        val anchorIdx = activeListState.firstVisibleItemIndex
        val anchorOffset = activeListState.firstVisibleItemScrollOffset

        if (dragOffsetY > 0f && curVisIdx < listVis.lastIndex) {
            val nextItem = listVis[curVisIdx + 1]
            val nextSize = visibleMap[nextItem.key]?.size?.toFloat() ?: currentSize
            val threshold = (nextSize + itemSpacingPx) * 0.56f
            if (dragOffsetY >= threshold) {
                val targetGlobIdx = listGlob.indexOf(nextItem.key)
                if (targetGlobIdx >= 0) {
                    lastSwapMs = nowMs
                    onMoveWidget(curGlobIdx, targetGlobIdx)
                    if (curVisIdx == anchorIdx) {
                        coroutineScope.launch {
                            activeListState.scrollToItem(anchorIdx, anchorOffset)
                        }
                    }
                    dragOffsetY -= (nextSize + itemSpacingPx)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        } else if (dragOffsetY < 0f && curVisIdx > 0) {
            val prevItem = listVis[curVisIdx - 1]
            val prevSize = visibleMap[prevItem.key]?.size?.toFloat() ?: currentSize
            val threshold = (prevSize + itemSpacingPx) * 0.56f
            if (dragOffsetY <= -threshold) {
                val targetGlobIdx = listGlob.indexOf(prevItem.key)
                if (targetGlobIdx >= 0) {
                    lastSwapMs = nowMs
                    onMoveWidget(curGlobIdx, targetGlobIdx)
                    if (curVisIdx - 1 == anchorIdx) {
                        coroutineScope.launch {
                            activeListState.scrollToItem(anchorIdx, anchorOffset)
                        }
                    }
                    dragOffsetY += (prevSize + itemSpacingPx)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }

    fun releaseDraggedCard(activeKey: String) {
        if (draggedKey != activeKey) return
        val releaseDelta = dragOffsetY
        draggedKey = null
        dragOffsetY = 0f
        settlingKey = activeKey
        coroutineScope.launch {
            settlingOffset.snapTo(releaseDelta)
            settlingOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            if (settlingKey == activeKey) {
                settlingKey = null
            }
        }
    }

    LaunchedEffect(draggedKey) {
        val activeKey = draggedKey ?: return@LaunchedEffect
        while (draggedKey == activeKey) {
            delay(16L)
            val layoutInfo = activeListState.layoutInfo
            val vpH = layoutInfo.viewportSize.height.toFloat()
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeKey }
            if (vpH <= 0f || visibleItem == null) continue
            val visualTop = visibleItem.offset.toFloat() + currentDragOffsetY
            val visualBottom = visualTop + visibleItem.size.toFloat()
            val scrollDelta = when {
                currentDragOffsetY > 16f && visualBottom > vpH - autoScrollMarginPx && activeListState.canScrollForward -> 9f
                currentDragOffsetY < -16f && visualTop < autoScrollMarginPx && activeListState.canScrollBackward -> -9f
                else -> 0f
            }
            if (scrollDelta != 0f) {
                val consumed = activeListState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    dragOffsetY += consumed
                    processReorderStep(activeKey)
                }
            }
        }
    }

    val p = progress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.82f * p))
            .displayCutoutPadding()
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = ((p - 0.10f) / 0.90f).coerceIn(0f, 1f)
                    val s = 0.93f + 0.07f * p
                    scaleX = s
                    scaleY = s
                    translationY = (1f - p) * enterSlidePx
                },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SoftCircleIconBadge(
                        icon = Icons.Rounded.Tune,
                        containerColor = scheme.primary,
                        iconTint = scheme.onPrimary,
                        size = 42.dp,
                        iconSize = 21.dp
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Atur Widget",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "Tahan kartu atau tarik = untuk urutkan",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResetWidgets()
                        },
                        enabled = !isDefaultConfig,
                        shape = CircleShape,
                        color = if (isDefaultConfig) scheme.surfaceContainerHighest else scheme.tertiary,
                        contentColor = if (isDefaultConfig) {
                            scheme.onSurfaceVariant.copy(alpha = 0.45f)
                        } else {
                            scheme.onTertiary
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Reset susunan widget",
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Reset",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDone()
                        },
                        shape = CircleShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Selesai",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(28.dp),
                    color = scheme.surfaceContainerLowest
                ) {
                    if (activeItems.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Minimal 1 widget aktif",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = activeListState,
                            userScrollEnabled = draggedKey == null,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = activeItems,
                                key = { it.key }
                            ) { item ->
                                val isDragging = draggedKey == item.key
                                val isSettling = settlingKey == item.key
                                val isElevated = isDragging || isSettling

                                val cardScale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.015f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = 0.76f,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "fullEditorDragScale"
                                )
                                val cardElevation by animateDpAsState(
                                    targetValue = if (isDragging) 14.dp else if (isSettling) 4.dp else 0.dp,
                                    animationSpec = spring(
                                        dampingRatio = 0.78f,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "fullEditorDragElev"
                                )
                                val cardBg by animateColorAsState(
                                    targetValue = if (isElevated) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh,
                                    animationSpec = tween(durationMillis = 180),
                                    label = "fullEditorCardBg"
                                )
                                val activeTranslationY = when {
                                    isDragging -> dragOffsetY
                                    isSettling -> settlingOffset.value
                                    else -> 0f
                                }

                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = cardBg,
                                    shadowElevation = cardElevation,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (!isDragging) {
                                                Modifier.animateItem(
                                                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                    placementSpec = spring(
                                                        dampingRatio = 0.82f,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    ),
                                                    fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .zIndex(
                                            when {
                                                isDragging -> 10f
                                                isSettling -> 5f
                                                else -> 0f
                                            }
                                        )
                                        .graphicsLayer {
                                            translationY = activeTranslationY
                                            scaleX = cardScale
                                            scaleY = cardScale
                                        }
                                        .pointerInput(item.key) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    settlingKey = null
                                                    draggedKey = item.key
                                                    dragOffsetY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragEnd = {
                                                    releaseDraggedCard(item.key)
                                                },
                                                onDragCancel = {
                                                    releaseDraggedCard(item.key)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    processReorderStep(item.key)
                                                }
                                            )
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isElevated) {
                                                            scheme.primary
                                                        } else {
                                                            scheme.secondaryContainer
                                                        }
                                                    )
                                                    .pointerInput(item.key) {
                                                        detectVerticalDragGestures(
                                                            onDragStart = {
                                                                settlingKey = null
                                                                draggedKey = item.key
                                                                dragOffsetY = 0f
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            },
                                                            onDragEnd = {
                                                                releaseDraggedCard(item.key)
                                                            },
                                                            onDragCancel = {
                                                                releaseDraggedCard(item.key)
                                                            },
                                                            onVerticalDrag = { change, dragAmount ->
                                                                change.consume()
                                                                dragOffsetY += dragAmount
                                                                processReorderStep(item.key)
                                                            }
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DragHandle,
                                                    contentDescription = "Geser urutan",
                                                    tint = if (isElevated) scheme.onPrimary else scheme.onSecondaryContainer,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            Text(
                                                text = item.title,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleWidget(item.key)
                                                },
                                                enabled = activeItems.size > 1,
                                                modifier = Modifier.size(32.dp),
                                                shape = CircleShape,
                                                color = if (activeItems.size > 1) {
                                                    scheme.errorContainer
                                                } else {
                                                    scheme.surfaceContainer
                                                },
                                                contentColor = if (activeItems.size > 1) {
                                                    scheme.onErrorContainer
                                                } else {
                                                    scheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Remove,
                                                        contentDescription = "Sembunyikan ${item.title}",
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(scheme.surfaceContainerLowest)
                                                .padding(8.dp)
                                        ) {
                                            CompositionLocalProvider(LocalDeckOpacity provides 1f) {
                                                LiveDashboardWidgetPreview(widgetKey = item.key, state = state)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(28.dp),
                    color = scheme.surfaceContainerLowest
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pustaka Widget",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = scheme.primary
                            ) {
                                Text(
                                    text = "${activeItems.size}/${allItems.size} Aktif",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (libraryItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    SoftCircleIconBadge(
                                        icon = Icons.Rounded.Check,
                                        containerColor = scheme.primaryContainer,
                                        iconTint = scheme.onPrimaryContainer,
                                        size = 50.dp,
                                        iconSize = 25.dp
                                    )
                                    Text(
                                        text = "Semua widget aktif",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Ketuk tombol - pada kartu aktif untuk menyimpannya di sini.",
                                        fontSize = 11.sp,
                                        color = scheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = libraryListState,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                items(
                                    items = libraryItems,
                                    key = { it.key }
                                ) { item ->
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleWidget(item.key)
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        color = scheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                placementSpec = spring(
                                                    dampingRatio = 0.82f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                SoftCircleIconBadge(
                                                    icon = item.icon,
                                                    containerColor = scheme.primaryContainer,
                                                    iconTint = scheme.onPrimaryContainer,
                                                    size = 34.dp,
                                                    iconSize = 18.dp
                                                )
                                                Text(
                                                    text = item.title,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(scheme.primary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = "Pasang ${item.title}",
                                                        tint = scheme.onPrimary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(scheme.surfaceContainerLowest)
                                                    .padding(8.dp)
                                            ) {
                                                CompositionLocalProvider(LocalDeckOpacity provides 1f) {
                                                    LiveDashboardWidgetPreview(widgetKey = item.key, state = state)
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
private fun LiveDashboardWidgetPreview(
    widgetKey: String,
    state: GameDeckUiState
) {
    when (widgetKey) {
        "telemetry" -> SoftTelemetryPairCard(state = state)
        "profile" -> SoftProfileCard(
            state = state,
            onProfileSelected = {},
            onToggleAutoMode = {},
            interactive = false
        )
        "music" -> SoftPixelMusicCard(
            title = state.musicTitle,
            artist = state.musicArtist,
            packageName = state.musicPackage,
            albumArt = state.musicArt,
            isPlaying = state.isMusicPlaying,
            positionMs = state.musicPositionMs,
            durationMs = state.musicDurationMs,
            onPrevious = {},
            onPlayPause = {},
            onNext = {},
            onSeek = {},
            onOpenApp = {},
            interactive = false
        )
        "refresh_rate" -> SoftRefreshRateRow(
            modes = state.rrModes,
            selectedHz = state.selectedRrHz,
            liveHz = state.targetHz,
            gameScoped = state.gamePackage != null,
            perApp = state.rrPerApp,
            onSelect = {},
            interactive = false
        )
        "sliders" -> SoftConnectedSlidersCard(
            brightnessPercent = state.brightnessPercent,
            volumePercent = state.volumePercent,
            volumeMuted = state.volumeMuted,
            onBrightnessChanged = { _, _ -> },
            onVolumeChanged = {},
            onToggleMute = {},
            interactive = false
        )
    }
}

private fun formatTrackDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

@Composable
private fun ExpressiveWavySeekbar(
    progress: Float,
    isPlaying: Boolean,
    enabled: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val waveAmplitude by animateFloatAsState(
        targetValue = if (isPlaying && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "wavySeekAmp"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "wavySeekPhase")
    val phaseRad by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavySeekPhaseRad"
    )
    var lastDragFraction by remember { mutableFloatStateOf(clampedProgress) }

    Canvas(
        modifier = modifier
            .height(20.dp)
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                onSeekFraction((offset.x / w).coerceIn(0f, 1f))
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    lastDragFraction = (offset.x / w).coerceIn(0f, 1f)
                                    onSeekFraction(lastDragFraction)
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    lastDragFraction = (change.position.x / w).coerceIn(0f, 1f)
                                    onSeekFraction(lastDragFraction)
                                }
                            )
                        }
                } else {
                    Modifier
                }
            )
    ) {
        val w = size.width
        val centerY = size.height / 2f
        val thumbRadius = 4.6.dp.toPx()
        val strokeW = 2.6.dp.toPx()
        val usableStart = thumbRadius
        val usableEnd = (w - thumbRadius).coerceAtLeast(usableStart + 1f)
        val usableSpan = usableEnd - usableStart
        val thumbX = usableStart + usableSpan * clampedProgress

        val inactiveStart = (thumbX + thumbRadius + 2.5.dp.toPx()).coerceAtMost(usableEnd)
        if (inactiveStart < usableEnd) {
            drawLine(
                color = inactiveColor,
                start = Offset(inactiveStart, centerY),
                end = Offset(usableEnd, centerY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        val activeEnd = (thumbX - thumbRadius - 1.5.dp.toPx()).coerceAtLeast(usableStart)
        if (activeEnd > usableStart) {
            val maxAmp = 2.2.dp.toPx() * waveAmplitude
            val wavelengthPx = 15.dp.toPx()
            val path = Path()
            var x = usableStart
            val step = 1.8.dp.toPx()
            var first = true
            while (x <= activeEnd) {
                val angle: Float = ((x - usableStart) / wavelengthPx) * (2f * PI.toFloat()) - phaseRad
                val y: Float = centerY + sin(angle).toFloat() * maxAmp
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += step
            }
            val endAngle: Float = ((activeEnd - usableStart) / wavelengthPx) * (2f * PI.toFloat()) - phaseRad
            path.lineTo(activeEnd, centerY + sin(endAngle).toFloat() * maxAmp)

            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(
                    width = strokeW,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        drawCircle(
            color = activeColor,
            radius = thumbRadius,
            center = Offset(thumbX, centerY)
        )
    }
}

@Composable
private fun DeckExpressiveSlider(
    value: Int,
    min: Int,
    max: Int,
    accentColor: Color,
    onValueChange: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val span = (max - min).coerceAtLeast(1)
    var lastTick by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var latestValue by remember { mutableIntStateOf(value) }
    LaunchedEffect(value) {
        latestValue = value
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Main
                    )
                    val reach = DECK_SLIDER_THUMB_RADIUS.toPx()
                    val usable = size.width - reach * 2f
                    if (usable <= 0f) return@awaitEachGesture
                    val fraction = ((down.position.x - reach) / usable).coerceIn(0f, 1f)
                    val tapped = (min + fraction * span).roundToInt().coerceIn(min, max)
                    val slop = DECK_TAP_SLOP.toPx()
                    var dragged = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            ?: break
                        if (!change.pressed) break
                        if ((change.position - down.position).getDistance() > slop) {
                            dragged = true
                        }
                    }
                    if (!dragged) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onValueChange(tapped, false)
                        onValueChange(tapped, true)
                    }
                }
            }
    ) {
        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val mapped = raw.roundToInt().coerceIn(min, max)
                if (mapped != lastTick) {
                    lastTick = mapped
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                latestValue = mapped
                onValueChange(mapped, false)
            },
            onValueChangeFinished = {
                onValueChange(latestValue, true)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            valueRange = min.toFloat()..max.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                activeTickColor = accentColor,
                inactiveTrackColor = accentColor.copy(alpha = 0.22f)
            )
        )
    }
}

@Composable
private fun MetricChip(
    icon: ImageVector,
    label: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun HudSectionLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 2.dp, top = 2.dp),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun HudConfigChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    FilterChip(
        selected = selected,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        label = {
            Text(
                text = label,
                style = TextStyle(
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

@Composable
private fun StatusBannerPill(text: String, iconName: String) {
    val scheme = MaterialTheme.colorScheme
    val icon = when (iconName) {
        "error" -> Icons.Rounded.Error
        "info" -> Icons.Rounded.Info
        else -> Icons.Rounded.CheckCircle
    }
    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurface,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (iconName == "error") scheme.error else scheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = TextStyle(
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun rememberAppIcon(packageName: String?): ImageBitmap? {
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
