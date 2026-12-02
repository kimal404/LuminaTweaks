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

package com.luminatweaks.gamedeck

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale
import kotlin.math.abs
import kotlinx.coroutines.launch

private val MendatMendutSpring = spring<Float>(
    dampingRatio = 0.47f,
    stiffness = 265f
)

private val MendatMendutSwipeSpring = spring<Float>(
    dampingRatio = 0.50f,
    stiffness = 340f
)

private data class StageHeroSnapshot(
    val index: Int,
    val game: SpaceGameItem?
)

@Composable
internal fun SpaceConsoleStage(
    games: List<SpaceGameItem>,
    totalAppsCount: Int,
    selectedIndex: Int,
    activeGame: SpaceGameItem?,
    stageAccent: Color,
    deviceModel: String,
    socModel: String,
    kernelVersion: String,
    managerVersion: String,
    telemetry: SpaceTelemetry,
    moduleState: SpaceHomeModuleState,
    isRestartingDaemon: Boolean,
    mediaInfo: LiveMediaInfo,
    soundEnabled: Boolean,
    themeVolume: Float,
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelectIndex: (Int) -> Unit,
    onLaunchGame: (SpaceGameItem) -> Unit,
    onOpenSettings: (SpaceGameItem) -> Unit,
    onRemoveGame: (SpaceGameItem) -> Unit,
    onOpenLibrary: () -> Unit,
    onDaemonClick: () -> Unit,
    onSheetFeedback: (Boolean) -> Unit,
    onPopupFeedback: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onThemeVolumeChange: (Float) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onExit: () -> Unit
) {
    val rowState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val sheetProgress = remember { Animatable(0f) }
    val swipeOffsetX = remember { Animatable(0f) }
    var lastDragDelta by remember { mutableFloatStateOf(0f) }
    var mediaPopupOpen by remember { mutableStateOf(false) }
    var audioPopupOpen by remember { mutableStateOf(false) }

    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentGamesCount by rememberUpdatedState(games.size)
    val currentOnSelectIndex by rememberUpdatedState(onSelectIndex)

    val hasMedia = mediaInfo.title.isNotEmpty() || mediaInfo.isPlaying
    val anyPopupOpen = (mediaPopupOpen && hasMedia) || audioPopupOpen

    LaunchedEffect(hasMedia) {
        if (!hasMedia) mediaPopupOpen = false
    }

    LaunchedEffect(selectedIndex, games.size) {
        if (games.isNotEmpty() && selectedIndex in games.indices) {
            rowState.animateScrollToItem(selectedIndex)
        }
    }

    fun animateSheetTo(expand: Boolean) {
        onSheetFeedback(expand)
        scope.launch {
            sheetProgress.animateTo(
                targetValue = if (expand) 1f else 0f,
                animationSpec = MendatMendutSpring
            )
        }
    }

    fun dismissPopups() {
        if (mediaPopupOpen || audioPopupOpen) {
            mediaPopupOpen = false
            audioPopupOpen = false
            onPopupFeedback(false)
        }
    }

    BackHandler(enabled = anyPopupOpen || sheetProgress.value > 0.35f) {
        when {
            anyPopupOpen -> dismissPopups()
            else -> animateSheetTo(false)
        }
    }

    val heroSnapshot = remember(selectedIndex, activeGame?.packageName) {
        StageHeroSnapshot(
            index = selectedIndex,
            game = activeGame
        )
    }

    val swipeSwitchThresholdPx = with(density) { 54.dp.toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.32f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x52050810)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 11.dp)
        ) {
            SpaceTopBar(
                telemetry = telemetry,
                mediaInfo = mediaInfo,
                mediaPopupOpen = mediaPopupOpen,
                audioPopupOpen = audioPopupOpen,
                accentColor = stageAccent,
                soundEnabled = soundEnabled,
                themeVolume = themeVolume,
                palette = palette,
                onToggleMediaPopup = {
                    val next = !mediaPopupOpen
                    audioPopupOpen = false
                    mediaPopupOpen = next
                    onPopupFeedback(next)
                },
                onToggleAudioPopup = {
                    val next = !audioPopupOpen
                    mediaPopupOpen = false
                    audioPopupOpen = next
                    onPopupFeedback(next)
                },
                onExit = onExit
            )

            Spacer(modifier = Modifier.height(6.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(containerHeightPx) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var axis = 0
                                var accumDx = 0f
                                var accumDy = 0f
                                var lastDx = 0f
                                var lastDy = 0f

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    if (change.isConsumed) break

                                    val delta = change.positionChange()
                                    if (delta.x == 0f && delta.y == 0f) continue

                                    if (axis == 0) {
                                        accumDx += delta.x
                                        accumDy += delta.y
                                        if (abs(accumDx) > touchSlop || abs(accumDy) > touchSlop) {
                                            if (abs(accumDx) > abs(accumDy) * 1.15f &&
                                                sheetProgress.value < 0.08f &&
                                                currentGamesCount > 1
                                            ) {
                                                axis = 1
                                            } else {
                                                axis = 2
                                            }
                                        }
                                    }

                                    if (axis == 1) {
                                        change.consume()
                                        lastDx = delta.x
                                        val idx = currentSelectedIndex
                                        val maxIdx = (currentGamesCount - 1).coerceAtLeast(0)
                                        val cur = swipeOffsetX.value
                                        val atBoundary = (idx <= 0 && cur + delta.x > 0f) ||
                                            (idx >= maxIdx && cur + delta.x < 0f)
                                        val factor = if (atBoundary) 0.24f else 0.72f
                                        val nextX = (cur + delta.x * factor).coerceIn(-160f, 160f)
                                        scope.launch { swipeOffsetX.snapTo(nextX) }
                                    } else if (axis == 2) {
                                        change.consume()
                                        lastDy = delta.y
                                        lastDragDelta = delta.y
                                        val current = sheetProgress.value
                                        val deltaProgress = -delta.y / (containerHeightPx * 0.56f)
                                        val resistance = if (current > 1f || current < 0f) 0.36f else 1f
                                        val next = (current + deltaProgress * resistance).coerceIn(-0.20f, 1.24f)
                                        scope.launch { sheetProgress.snapTo(next) }
                                    }
                                }

                                if (axis == 1) {
                                    val totalX = swipeOffsetX.value
                                    val idx = currentSelectedIndex
                                    val maxIdx = (currentGamesCount - 1).coerceAtLeast(0)
                                    val targetIdx = when {
                                        (totalX <= -swipeSwitchThresholdPx || lastDx < -18f) && idx < maxIdx -> idx + 1
                                        (totalX >= swipeSwitchThresholdPx || lastDx > 18f) && idx > 0 -> idx - 1
                                        else -> idx
                                    }
                                    if (targetIdx != idx) {
                                        currentOnSelectIndex(targetIdx)
                                    }
                                    scope.launch {
                                        swipeOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = MendatMendutSwipeSpring
                                        )
                                    }
                                } else if (axis == 2) {
                                    val expand = when {
                                        lastDy < -9f -> true
                                        lastDy > 9f -> false
                                        else -> sheetProgress.value > 0.32f
                                    }
                                    animateSheetTo(expand)
                                }
                            }
                        }
                        .graphicsLayer {
                            val p = sheetProgress.value
                            val clamped = p.coerceIn(0f, 1f)
                            alpha = (1f - clamped * 1.45f).coerceIn(0f, 1f)
                            val overPull = if (p < 0f) -p else 0f
                            val s = 1f - clamped * 0.068f + overPull * 0.055f
                            scaleX = s
                            scaleY = s
                            translationY = -p * 42f
                        }
                ) {
                    LazyRow(
                        state = rowState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        itemsIndexed(
                            items = games,
                            key = { _, item -> item.packageName },
                            contentType = { _, _ -> "app_tile" }
                        ) { index, game ->
                            SpaceTopAppTile(
                                game = game,
                                selected = index == selectedIndex,
                                accentColor = stageAccent,
                                palette = palette,
                                onClick = { onSelectIndex(index) }
                            )
                        }

                        item(key = "top_row_library_tile", contentType = "lib_tile") {
                            SpaceTopLibraryTile(
                                accentColor = stageAccent,
                                palette = palette,
                                onClick = onOpenLibrary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        AnimatedContent(
                            targetState = heroSnapshot,
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .align(Alignment.BottomStart)
                                .padding(bottom = 14.dp)
                                .graphicsLayer {
                                    val dx = swipeOffsetX.value
                                    translationX = dx * 0.58f
                                    val stretch = (abs(dx) / 160f).coerceIn(0f, 1f)
                                    scaleX = 1f - stretch * 0.03f
                                    scaleY = 1f - stretch * 0.02f
                                },
                            transitionSpec = {
                                val forward = targetState.index >= initialState.index
                                val enter = fadeIn(tween(180)) +
                                    slideInHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = 0.52f,
                                            stiffness = 410f
                                        )
                                    ) { if (forward) it / 10 else -it / 10 } +
                                    scaleIn(
                                        initialScale = 0.94f,
                                        animationSpec = spring(
                                            dampingRatio = 0.52f,
                                            stiffness = 410f
                                        )
                                    )
                                val exit = fadeOut(tween(85)) +
                                    slideOutHorizontally(tween(115)) { if (forward) -it / 14 else it / 14 }
                                (enter togetherWith exit).using(SizeTransform(clip = false))
                            },
                            contentKey = { it.game?.packageName ?: "empty_deck" },
                            label = "consoleHeroSwap"
                        ) { state ->
                            if (state.game == null) {
                                SpaceStageEmptyHero(
                                    accentColor = stageAccent,
                                    palette = palette,
                                    onOpenLibrary = onOpenLibrary
                                )
                            } else {
                                SpaceStageActiveHero(
                                    game = state.game,
                                    accentColor = stageAccent,
                                    isLaunching = isLaunching,
                                    palette = palette,
                                    onStart = { onLaunchGame(state.game) },
                                    onSettings = { onOpenSettings(state.game) },
                                    onRemove = { onRemoveGame(state.game) }
                                )
                            }
                        }
                    }

                    SpaceTelemetryStrip(
                        moduleState = moduleState,
                        isRestartingDaemon = isRestartingDaemon,
                        telemetry = telemetry,
                        accentColor = stageAccent,
                        palette = palette,
                        onDaemonClick = onDaemonClick,
                        onExpandDashboard = { animateSheetTo(true) },
                        modifier = Modifier.graphicsLayer {
                            val p = sheetProgress.value
                            if (p < 0f) {
                                translationY = -p * 24f
                                scaleY = 1f - p * 0.085f
                                scaleX = 1f + p * 0.02f
                            }
                        }
                    )
                }

                if (sheetProgress.value > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(containerHeightPx) {
                                detectVerticalDragGestures(
                                    onDragStart = { lastDragDelta = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        lastDragDelta = dragAmount
                                        val current = sheetProgress.value
                                        val deltaProgress = -dragAmount / (containerHeightPx * 0.56f)
                                        val resistance = if (current > 1f || current < 0f) 0.34f else 1f
                                        val next = (current + deltaProgress * resistance).coerceIn(-0.20f, 1.24f)
                                        scope.launch { sheetProgress.snapTo(next) }
                                    },
                                    onDragEnd = {
                                        val keepOpen = when {
                                            lastDragDelta > 9f -> false
                                            lastDragDelta < -9f -> true
                                            else -> sheetProgress.value > 0.58f
                                        }
                                        animateSheetTo(keepOpen)
                                    },
                                    onDragCancel = {
                                        animateSheetTo(sheetProgress.value > 0.5f)
                                    }
                                )
                            }
                            .graphicsLayer {
                                val p = sheetProgress.value
                                val clamped = p.coerceIn(0f, 1f)
                                val overshoot = (p - 1f).coerceAtLeast(0f)
                                translationY = (1f - p) * containerHeightPx * 0.90f
                                alpha = (clamped * 1.48f).coerceIn(0f, 1f)
                                transformOrigin = TransformOrigin(0.5f, 0.22f)
                                scaleY = 0.91f + clamped * 0.09f + overshoot * 0.075f
                                scaleX = 0.95f + clamped * 0.05f - overshoot * 0.028f
                            }
                    ) {
                        SpaceSystemDashboardSheet(
                            moduleState = moduleState,
                            isRestartingDaemon = isRestartingDaemon,
                            telemetry = telemetry,
                            deviceModel = deviceModel,
                            socModel = socModel,
                            kernelVersion = kernelVersion,
                            managerVersion = managerVersion,
                            activeAppsCount = games.size,
                            totalAppsCount = totalAppsCount,
                            accentColor = stageAccent,
                            palette = palette,
                            progressProvider = { sheetProgress.value },
                            onDaemonClick = onDaemonClick,
                            onOpenLibrary = {
                                animateSheetTo(false)
                                onOpenLibrary()
                            },
                            onCollapse = { animateSheetTo(false) }
                        )
                    }
                }
            }
        }

        if (anyPopupOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { dismissPopups() }
                    )
            )
        }

        AnimatedVisibility(
            visible = mediaPopupOpen && hasMedia,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 52.dp, end = 20.dp),
            enter = fadeIn(tween(160)) + scaleIn(
                initialScale = 0.84f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 440f)
            ),
            exit = fadeOut(tween(120)) + scaleOut(
                targetScale = 0.88f,
                transformOrigin = TransformOrigin(1f, 0f)
            )
        ) {
            SpaceFloatingMediaPill(
                media = mediaInfo,
                accentColor = stageAccent,
                palette = palette,
                onPlayPause = onMediaPlayPause,
                onNext = onMediaNext
            )
        }

        AnimatedVisibility(
            visible = audioPopupOpen,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 52.dp, end = 20.dp),
            enter = fadeIn(tween(160)) + scaleIn(
                initialScale = 0.84f,
                transformOrigin = TransformOrigin(0.85f, 0f),
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 440f)
            ),
            exit = fadeOut(tween(120)) + scaleOut(
                targetScale = 0.88f,
                transformOrigin = TransformOrigin(0.85f, 0f)
            )
        ) {
            SpaceAudioControlPopup(
                soundEnabled = soundEnabled,
                themeVolume = themeVolume,
                accentColor = stageAccent,
                palette = palette,
                onToggleSound = onToggleSound,
                onThemeVolumeChange = onThemeVolumeChange
            )
        }
    }
}

@Composable
private fun SpaceTopAppTile(
    game: SpaceGameItem,
    selected: Boolean,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()

    val visualScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.86f
            selected -> 1.03f
            else -> 0.84f
        },
        animationSpec = spring(
            dampingRatio = 0.48f,
            stiffness = 430f
        ),
        label = "topTileScale"
    )
    val liftDp by animateDpAsState(
        targetValue = if (selected) (-4).dp else 1.dp,
        animationSpec = spring(
            dampingRatio = 0.48f,
            stiffness = 430f
        ),
        label = "topTileLift"
    )
    val tileAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.72f,
        animationSpec = tween(180),
        label = "topTileAlpha"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            pressed -> 13.dp
            selected -> 22.dp
            else -> 16.dp
        },
        animationSpec = spring(
            dampingRatio = 0.50f,
            stiffness = 460f
        ),
        label = "topTileCorner"
    )
    val plateColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.28f) else palette.panel,
        animationSpec = tween(220),
        label = "topTilePlate"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 26.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = 0.46f,
            stiffness = 440f
        ),
        label = "topTileIndicator"
    )

    Column(
        modifier = Modifier
            .width(68.dp)
            .fillMaxHeight()
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .graphicsLayer {
                    scaleX = visualScale
                    scaleY = visualScale
                    translationY = liftDp.toPx()
                    alpha = tileAlpha
                }
                .clip(RoundedCornerShape(cornerRadius))
                .background(plateColor),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = game.icon,
                contentDescription = game.label,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(RoundedCornerShape((cornerRadius - 3.dp).coerceAtLeast(10.dp))),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(3.5.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
    }
}

@Composable
private fun SpaceTopLibraryTile(
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 13.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 460f),
        label = "libTileMorph"
    )

    Column(
        modifier = Modifier
            .width(60.dp)
            .fillMaxHeight()
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .then(pressScale(source, 0.89f))
                .clip(RoundedCornerShape(corner))
                .background(palette.panelHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = "Library",
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(7.5.dp))
    }
}

@Composable
private fun SpaceStageActiveHero(
    game: SpaceGameItem,
    accentColor: Color,
    isLaunching: Boolean,
    palette: SpacePalette,
    onStart: () -> Unit,
    onSettings: () -> Unit,
    onRemove: () -> Unit
) {
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = game.label,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 33.sp,
                lineHeight = 37.sp,
                letterSpacing = (-0.7).sp
            ),
            fontWeight = FontWeight.Black,
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val startSource = remember { MutableInteractionSource() }
            val startPressed by startSource.collectIsPressedAsState()
            val startCorner by animateDpAsState(
                targetValue = if (startPressed) 13.dp else 23.dp,
                animationSpec = spring(dampingRatio = 0.48f, stiffness = 480f),
                label = "startBtnCorner"
            )

            Surface(
                modifier = Modifier
                    .width(168.dp)
                    .height(46.dp)
                    .then(pressScale(startSource, 0.92f, !isLaunching))
                    .clip(RoundedCornerShape(startCorner))
                    .clickable(
                        interactionSource = startSource,
                        indication = null,
                        enabled = !isLaunching,
                        onClick = onStart
                    ),
                shape = RoundedCornerShape(startCorner),
                color = accentColor
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Mulai",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = onAccent,
                        maxLines = 1
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val settingsSource = remember { MutableInteractionSource() }
                val settingsPressed by settingsSource.collectIsPressedAsState()
                val settingsOuter by animateDpAsState(
                    targetValue = if (settingsPressed) 12.dp else 23.dp,
                    animationSpec = spring(dampingRatio = 0.48f, stiffness = 480f),
                    label = "settingsBtnOuter"
                )
                val settingsShape = RoundedCornerShape(
                    topStart = settingsOuter,
                    bottomStart = settingsOuter,
                    topEnd = 7.dp,
                    bottomEnd = 7.dp
                )

                Surface(
                    modifier = Modifier
                        .height(46.dp)
                        .then(pressScale(settingsSource, 0.92f))
                        .clip(settingsShape)
                        .clickable(
                            interactionSource = settingsSource,
                            indication = null,
                            onClick = onSettings
                        ),
                    shape = settingsShape,
                    color = palette.panelHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = palette.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Pengaturan",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface,
                            maxLines = 1
                        )
                    }
                }

                val removeSource = remember { MutableInteractionSource() }
                val removePressed by removeSource.collectIsPressedAsState()
                val removeOuter by animateDpAsState(
                    targetValue = if (removePressed) 12.dp else 23.dp,
                    animationSpec = spring(dampingRatio = 0.48f, stiffness = 480f),
                    label = "removeBtnOuter"
                )
                val removeShape = RoundedCornerShape(
                    topStart = 7.dp,
                    bottomStart = 7.dp,
                    topEnd = removeOuter,
                    bottomEnd = removeOuter
                )

                Surface(
                    modifier = Modifier
                        .size(width = 48.dp, height = 46.dp)
                        .then(pressScale(removeSource, 0.90f))
                        .clip(removeShape)
                        .clickable(
                            interactionSource = removeSource,
                            indication = null,
                            onClick = onRemove
                        ),
                    shape = removeShape,
                    color = palette.panelHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus dari Deck",
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceStageEmptyHero(
    accentColor: Color,
    palette: SpacePalette,
    onOpenLibrary: () -> Unit
) {
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 13.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 480f),
        label = "emptyBtnCorner"
    )

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            text = "Game Deck Kosong",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = palette.onSurface
        )
        Text(
            text = "Buka Library untuk menambahkan app & mengaktifkan tweaks.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.onSurfaceVariant
        )
        Surface(
            modifier = Modifier
                .height(44.dp)
                .then(pressScale(source, 0.92f))
                .clip(RoundedCornerShape(corner))
                .clickable(
                    interactionSource = source,
                    indication = null,
                    onClick = onOpenLibrary
                ),
            shape = RoundedCornerShape(corner),
            color = accentColor
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = onAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Buka Library",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = onAccent
                )
            }
        }
    }
}
