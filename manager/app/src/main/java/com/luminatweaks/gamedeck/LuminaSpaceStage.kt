package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale

@Composable
internal fun SpaceConsoleStage(
    games: List<SpaceGameItem>,
    selectedIndex: Int,
    activeGame: SpaceGameItem?,
    activeConfig: SpaceAppConfig,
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
    onToggleSound: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onExit: () -> Unit
) {
    val rowState = rememberLazyListState()

    LaunchedEffect(selectedIndex, games.size) {
        if (games.isNotEmpty() && selectedIndex in games.indices) {
            rowState.animateScrollToItem(selectedIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val glowCenterX = constraints.maxWidth * 0.62f
            val glowCenterY = constraints.maxHeight * 0.42f
            val glowRadius = constraints.maxWidth * 0.60f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                stageAccent.copy(alpha = 0.26f),
                                stageAccent.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(glowCenterX, glowCenterY),
                            radius = glowRadius
                        )
                    )
            )

            if (activeGame != null) {
                AsyncImage(
                    model = activeGame.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(maxHeight * 0.88f)
                        .graphicsLayer {
                            translationX = size.width * 0.10f
                            alpha = 0.085f
                        },
                    contentScale = ContentScale.Crop
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x9E04060C), Color.Transparent)
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.46f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x9904060C),
                            Color(0xE804060C)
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
                accentColor = stageAccent,
                soundEnabled = soundEnabled,
                palette = palette,
                onOpenLibrary = onOpenLibrary,
                onMediaPlayPause = onMediaPlayPause,
                onMediaNext = onMediaNext,
                onToggleSound = onToggleSound,
                onExit = onExit
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                state = rowState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                itemsIndexed(games, key = { _, item -> item.packageName }) { index, game ->
                    SpaceTopAppTile(
                        game = game,
                        selected = index == selectedIndex,
                        accentColor = stageAccent,
                        palette = palette,
                        onClick = { onSelectIndex(index) }
                    )
                }

                item(key = "top_row_library_tile") {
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
                SpaceDeviceGlassCard(
                    deviceModel = deviceModel,
                    socModel = socModel,
                    kernelVersion = kernelVersion,
                    managerVersion = managerVersion,
                    palette = palette,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(bottom = 8.dp)
                )

                AnimatedContent(
                    targetState = activeGame,
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .align(Alignment.BottomStart)
                        .padding(bottom = 12.dp),
                    transitionSpec = {
                        val enter = fadeIn(tween(220)) + slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { it / 14 }
                        val exit = fadeOut(tween(130)) + slideOutHorizontally(tween(150)) { -it / 18 }
                        enter togetherWith exit
                    },
                    contentKey = { it?.packageName },
                    label = "consoleHeroSwap"
                ) { game ->
                    if (game == null) {
                        SpaceStageEmptyHero(
                            accentColor = stageAccent,
                            palette = palette,
                            onOpenLibrary = onOpenLibrary
                        )
                    } else {
                        SpaceStageActiveHero(
                            game = game,
                            config = activeConfig,
                            accentColor = stageAccent,
                            isLaunching = isLaunching,
                            palette = palette,
                            onStart = { onLaunchGame(game) },
                            onSettings = { onOpenSettings(game) },
                            onRemove = { onRemoveGame(game) }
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
                onDaemonClick = onDaemonClick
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
    val tileSize by animateDpAsState(
        targetValue = if (selected) 64.dp else 52.dp,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "topAppTileSize"
    )
    val tileAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.74f,
        animationSpec = tween(200),
        label = "topAppTileAlpha"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(200),
        label = "topAppTileBorder"
    )
    val source = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(tileSize)
            .alpha(tileAlpha)
            .then(pressScale(source, 0.93f))
            .clip(RoundedCornerShape(if (selected) 16.dp else 14.dp))
            .background(if (selected) accentColor.copy(alpha = 0.22f) else palette.panel)
            .border(
                width = if (selected) 1.8.dp else 0.8.dp,
                color = borderColor,
                shape = RoundedCornerShape(if (selected) 16.dp else 14.dp)
            )
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = game.icon,
            contentDescription = game.label,
            modifier = Modifier
                .fillMaxSize()
                .padding(if (selected) 3.dp else 2.dp)
                .clip(RoundedCornerShape(if (selected) 13.dp else 12.dp)),
            contentScale = ContentScale.Crop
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
    Box(
        modifier = Modifier
            .size(52.dp)
            .then(pressScale(source, 0.93f))
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panel)
            .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = "Library",
            tint = accentColor,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SpaceStageActiveHero(
    game: SpaceGameItem,
    config: SpaceAppConfig,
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = game.label,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 30.sp,
                lineHeight = 34.sp,
                letterSpacing = (-0.6).sp
            ),
            fontWeight = FontWeight.Black,
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpaceStatusChip(
                text = if (config.isManualProfile) "Manual • ${config.profileSummary}" else "Profile: Otomatis",
                accentColor = accentColor,
                highlighted = config.isManualProfile,
                palette = palette
            )
            SpaceStatusChip(
                text = config.rrSummary,
                accentColor = accentColor,
                highlighted = config.refreshRate != SpaceRefreshRate.AUTO,
                palette = palette
            )
            Text(
                text = game.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val startSource = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .width(164.dp)
                    .height(42.dp)
                    .then(pressScale(startSource, 0.96f, !isLaunching))
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = startSource,
                        indication = null,
                        enabled = !isLaunching,
                        onClick = onStart
                    ),
                shape = RoundedCornerShape(10.dp),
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
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Mulai",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = onAccent,
                        maxLines = 1
                    )
                }
            }

            val settingsSource = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .height(42.dp)
                    .then(pressScale(settingsSource, 0.95f))
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = settingsSource,
                        indication = null,
                        onClick = onSettings
                    ),
                shape = RoundedCornerShape(10.dp),
                color = Color(0x8A121926)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = palette.onSurface,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Pengaturan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                }
            }

            val removeSource = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .size(42.dp)
                    .then(pressScale(removeSource, 0.93f))
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = removeSource,
                        indication = null,
                        onClick = onRemove
                    ),
                shape = RoundedCornerShape(10.dp),
                color = Color(0x7A121926)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus dari Deck",
                        tint = palette.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        val source = remember { MutableInteractionSource() }
        Surface(
            modifier = Modifier
                .height(40.dp)
                .then(pressScale(source, 0.96f))
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = source,
                    indication = null,
                    onClick = onOpenLibrary
                ),
            shape = RoundedCornerShape(10.dp),
            color = accentColor
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = onAccent,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "Buka Library",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = onAccent
                )
            }
        }
    }
}
