package com.luminatweaks.gamedeck

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale
import kotlinx.coroutines.launch

private val MendatMendutSpring = spring<Float>(
    dampingRatio = 0.56f,
    stiffness = 285f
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
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelectIndex: (Int) -> Unit,
    onLaunchGame: (SpaceGameItem) -> Unit,
    onOpenSettings: (SpaceGameItem) -> Unit,
    onRemoveGame: (SpaceGameItem) -> Unit,
    onOpenLibrary: () -> Unit,
    onDaemonClick: () -> Unit,
    onSheetFeedback: (Boolean) -> Unit,
    onToggleSound: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onExit: () -> Unit
) {
    val rowState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val sheetProgress = remember { Animatable(0f) }
    var lastDragDelta by remember { mutableFloatStateOf(0f) }
    var mediaPopupOpen by remember { mutableStateOf(false) }

    val hasMedia = mediaInfo.title.isNotEmpty() || mediaInfo.isPlaying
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

    BackHandler(enabled = mediaPopupOpen || sheetProgress.value > 0.35f) {
        when {
            mediaPopupOpen -> mediaPopupOpen = false
            else -> animateSheetTo(false)
        }
    }

    val heroSnapshot = remember(selectedIndex, activeGame?.packageName) {
        StageHeroSnapshot(
            index = selectedIndex,
            game = activeGame
        )
    }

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
                accentColor = stageAccent,
                soundEnabled = soundEnabled,
                palette = palette,
                onToggleMediaPopup = { mediaPopupOpen = !mediaPopupOpen },
                onToggleSound = onToggleSound,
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
                            detectVerticalDragGestures(
                                onDragStart = { lastDragDelta = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    lastDragDelta = dragAmount
                                    val current = sheetProgress.value
                                    val deltaProgress = -dragAmount / (containerHeightPx * 0.62f)
                                    val resistance = if (current > 1f || current < 0f) 0.32f else 1f
                                    val next = (current + deltaProgress * resistance).coerceIn(-0.14f, 1.18f)
                                    scope.launch { sheetProgress.snapTo(next) }
                                },
                                onDragEnd = {
                                    val expand = when {
                                        lastDragDelta < -10f -> true
                                        lastDragDelta > 10f -> false
                                        else -> sheetProgress.value > 0.34f
                                    }
                                    animateSheetTo(expand)
                                },
                                onDragCancel = {
                                    animateSheetTo(sheetProgress.value > 0.5f)
                                }
                            )
                        }
                        .graphicsLayer {
                            val p = sheetProgress.value
                            val clamped = p.coerceIn(0f, 1f)
                            alpha = (1f - clamped * 1.45f).coerceIn(0f, 1f)
                            val s = 1f - clamped * 0.055f + (if (p < 0f) -p * 0.04f else 0f)
                            scaleX = s
                            scaleY = s
                            translationY = -p * 34f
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
                                .padding(bottom = 14.dp),
                            transitionSpec = {
                                val forward = targetState.index >= initialState.index
                                val enter = fadeIn(tween(190)) +
                                    slideInHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = 480f
                                        )
                                    ) { if (forward) it / 14 else -it / 14 } +
                                    scaleIn(
                                        initialScale = 0.97f,
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = 480f
                                        )
                                    )
                                val exit = fadeOut(tween(95)) +
                                    slideOutHorizontally(tween(120)) { if (forward) -it / 18 else it / 18 }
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
                                translationY = -p * 18f
                                scaleY = 1f - p * 0.06f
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
                                        val deltaProgress = -dragAmount / (containerHeightPx * 0.62f)
                                        val resistance = if (current > 1f || current < 0f) 0.30f else 1f
                                        val next = (current + deltaProgress * resistance).coerceIn(-0.14f, 1.18f)
                                        scope.launch { sheetProgress.snapTo(next) }
                                    },
                                    onDragEnd = {
                                        val keepOpen = when {
                                            lastDragDelta > 10f -> false
                                            lastDragDelta < -10f -> true
                                            else -> sheetProgress.value > 0.62f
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
                                translationY = (1f - p) * containerHeightPx * 0.88f
                                alpha = (clamped * 1.45f).coerceIn(0f, 1f)
                                transformOrigin = TransformOrigin(0.5f, 0.25f)
                                scaleY = 0.94f + clamped * 0.06f + (p - 1f).coerceAtLeast(0f) * 0.045f
                                scaleX = 0.97f + clamped * 0.03f - (p - 1f).coerceAtLeast(0f) * 0.018f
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

        AnimatedVisibility(
            visible = mediaPopupOpen && hasMedia,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 52.dp, end = 20.dp),
            enter = fadeIn(tween(170)) + scaleIn(
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f)
            ),
            exit = fadeOut(tween(130)) + scaleOut(
                targetScale = 0.90f,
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
            pressed -> 0.90f
            selected -> 1.0f
            else -> 0.84f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 460f
        ),
        label = "topTileScale"
    )
    val liftDp by animateDpAsState(
        targetValue = if (selected) (-2).dp else 1.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 460f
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
            pressed -> 14.dp
            selected -> 22.dp
            else -> 16.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 500f
        ),
        label = "topTileCorner"
    )
    val plateColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.28f) else palette.panel,
        animationSpec = tween(220),
        label = "topTilePlate"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 24.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 480f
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
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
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
                .then(pressScale(source, 0.91f))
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
                targetValue = if (startPressed) 14.dp else 23.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
                label = "startBtnCorner"
            )

            Surface(
                modifier = Modifier
                    .width(168.dp)
                    .height(46.dp)
                    .then(pressScale(startSource, 0.94f, !isLaunching))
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
                    targetValue = if (settingsPressed) 13.dp else 23.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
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
                        .then(pressScale(settingsSource, 0.94f))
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
                    targetValue = if (removePressed) 13.dp else 23.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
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
                        .then(pressScale(removeSource, 0.92f))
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
        targetValue = if (pressed) 14.dp else 22.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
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
                .then(pressScale(source, 0.94f))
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
