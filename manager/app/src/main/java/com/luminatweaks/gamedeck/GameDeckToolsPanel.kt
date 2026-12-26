package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.screen.FloatingFpsConfig

@Composable
internal fun Modifier.deckFadingScroll(
    maxFade: Dp = 22.dp
): Modifier {
    val scrollState = rememberScrollState()
    return this
        .deckFadingEdges(scrollState, maxFade)
        .verticalScroll(scrollState)
}

internal fun Modifier.deckFadingEdges(
    scrollState: ScrollState,
    maxFade: Dp = 22.dp
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        val maxFadePx = maxFade.toPx()
        val topFade = scrollState.value.toFloat().coerceAtMost(maxFadePx)
        val maxScroll = scrollState.maxValue
        val remaining = if (maxScroll == Int.MAX_VALUE) 0 else (maxScroll - scrollState.value).coerceAtLeast(0)
        val bottomFade = remaining.toFloat().coerceAtMost(maxFadePx)
        drawDeckFadingEdges(topFade, bottomFade)
    }

internal fun Modifier.deckFadingEdges(
    gridState: LazyGridState,
    maxFade: Dp = 22.dp
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        val maxFadePx = maxFade.toPx()
        val topFade = when {
            !gridState.canScrollBackward -> 0f
            gridState.firstVisibleItemIndex > 0 -> maxFadePx
            else -> gridState.firstVisibleItemScrollOffset.toFloat().coerceAtMost(maxFadePx)
        }
        val bottomFade = if (gridState.canScrollForward) maxFadePx else 0f
        drawDeckFadingEdges(topFade, bottomFade)
    }

private fun ContentDrawScope.drawDeckFadingEdges(
    topFade: Float,
    bottomFade: Float
) {
    drawContent()
    if (size.height > 0f && (topFade > 0.5f || bottomFade > 0.5f)) {
        val topFrac = (topFade / size.height).coerceIn(0f, 0.25f)
        val bottomFrac = (bottomFade / size.height).coerceIn(0f, 0.25f)
        val stops = buildList {
            if (topFrac > 0f) {
                add(0f to Color.Transparent)
                add(topFrac to Color.Black)
            } else {
                add(0f to Color.Black)
            }
            if (bottomFrac > 0f) {
                add((1f - bottomFrac) to Color.Black)
                add(1f to Color.Transparent)
            } else {
                add(1f to Color.Black)
            }
        }.toTypedArray()
        drawRect(
            brush = Brush.verticalGradient(*stops, startY = 0f, endY = size.height),
            blendMode = BlendMode.DstIn
        )
    }
}

private enum class ToolsSubpage {
    MAIN,
    UTILITIES,
    CROSSHAIR,
    SCREEN_RECORD,
    FPS_METER,
    COLOR_FILTER,
    MAPPING,
    GAME_LOCK
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object ToolsExpressiveShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

private val toolsNoFontPadding = PlatformTextStyle(includeFontPadding = false)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DeckToolsPanel(
    state: GameDeckUiState,
    onToggleKeepScreenOn: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleAutoBrightnessLock: () -> Unit,
    onToggleRotationLock: () -> Unit,
    onClearRam: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onOpenManager: () -> Unit,
    onCrosshairChange: (CrosshairConfig) -> Unit = {},
    onScreenRecordConfigChange: (ScreenRecordConfig) -> Unit = {},
    onToggleScreenRecord: () -> Unit = {},
    onTogglePauseScreenRecord: () -> Unit = {},
    onGameLockChange: (GameLockConfig) -> Unit = {},
    onFloatingHudChange: (FloatingFpsConfig) -> Unit = {},
    onColorFilterChange: (ColorFilterConfig) -> Unit = {},
    mappingActions: MappingActions = MappingActions.None,
    onSubpageChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val isCompact = state.density == GameDeckDensity.COMPACT
    val radius = state.cornerRadiusDp.coerceIn(16, 24).dp
    val innerRadius = 6.dp
    val featureHeight = if (isCompact) 72.dp else 80.dp
    val pad = if (isCompact) 10.dp else 14.dp
    val sectionGap = if (isCompact) 8.dp else 10.dp
    var subpage by remember { mutableStateOf(ToolsSubpage.MAIN) }

    LaunchedEffect(subpage) {
        onSubpageChanged(subpage != ToolsSubpage.MAIN)
    }

    AnimatedContent(
        targetState = subpage,
        transitionSpec = {
            if (targetState != ToolsSubpage.MAIN) {
                (slideInHorizontally(motion.defaultSpatialSpec()) { it / 4 } + fadeIn(motion.fastEffectsSpec())) togetherWith
                    (slideOutHorizontally(motion.fastSpatialSpec()) { -it / 6 } + fadeOut(motion.fastEffectsSpec()))
            } else {
                (slideInHorizontally(motion.defaultSpatialSpec()) { -it / 6 } + fadeIn(motion.fastEffectsSpec())) togetherWith
                    (slideOutHorizontally(motion.fastSpatialSpec()) { it / 4 } + fadeOut(motion.fastEffectsSpec()))
            }
        },
        modifier = modifier.fillMaxSize(),
        label = "toolsSubpageSwitch"
    ) { page ->
        when (page) {
            ToolsSubpage.UTILITIES -> DeckUtilitiesPanel(
                state = state,
                cornerRadiusDp = state.cornerRadiusDp,
                compact = isCompact,
                onToggleKeepScreenOn = onToggleKeepScreenOn,
                onToggleDnd = onToggleDnd,
                onToggleAutoBrightnessLock = onToggleAutoBrightnessLock,
                onToggleRotationLock = onToggleRotationLock,
                onClearRam = onClearRam,
                onTakeScreenshot = onTakeScreenshot,
                onBack = { subpage = ToolsSubpage.MAIN }
            )
            ToolsSubpage.FPS_METER -> DeckFpsMeterPanel(
                state = state,
                config = state.floatingHud,
                cornerRadiusDp = state.cornerRadiusDp,
                compact = isCompact,
                onChange = onFloatingHudChange,
                onBack = { subpage = ToolsSubpage.MAIN }
            )
            ToolsSubpage.COLOR_FILTER -> DeckColorFilterPanel(
                config = state.colorFilter,
                cornerRadiusDp = state.cornerRadiusDp,
                compact = isCompact,
                onChange = onColorFilterChange,
                onBack = { subpage = ToolsSubpage.MAIN }
            )
            ToolsSubpage.CROSSHAIR -> DeckCrosshairPanel(
                config = state.crosshair,
                cornerRadiusDp = state.cornerRadiusDp,
                compact = isCompact,
                onChange = onCrosshairChange,
                onBack = { subpage = ToolsSubpage.MAIN }
            )
            ToolsSubpage.SCREEN_RECORD -> DeckScreenRecordPanel(
                config = state.screenRecordConfig,
                isRecording = state.isScreenRecording,
                isPaused = state.isScreenRecordPaused,
                isSaving = state.isScreenRecordSaving,
                elapsedSec = state.screenRecordElapsedSec,
                cornerRadiusDp = state.cornerRadiusDp,
                compact = isCompact,
                onConfigChange = onScreenRecordConfigChange,
                onToggleRecord = onToggleScreenRecord,
                onTogglePause = onTogglePauseScreenRecord,
                onBack = { subpage = ToolsSubpage.MAIN }
            )
            ToolsSubpage.MAPPING -> DeckMappingPanel(
                config = state.mapping,
                rootReady = state.mappingRootReady,
                errorNotice = state.mappingError,
                cornerRadiusDp = state.cornerRadiusDp,
                compact = isCompact,
                actions = mappingActions,
                onBack = { subpage = ToolsSubpage.MAIN }
            )
            ToolsSubpage.GAME_LOCK -> DeckGameLockPanel(
                config = state.gameLock,
                cornerRadiusDp = state.cornerRadiusDp,
                compact = isCompact,
                onConfigChange = onGameLockChange,
                onBack = { subpage = ToolsSubpage.MAIN }
            )
            ToolsSubpage.MAIN -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(pad),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                val activeUtils = buildList {
                    if (state.dndEnabled) add(deckLabel("DND", "DND"))
                    if (state.rotationLocked) add(deckLabel("Rotasi", "Rotation"))
                    if (state.autoBrightnessLocked) add(deckLabel("Cerah", "Brightness"))
                    if (state.keepScreenOn) add(deckLabel("Layar", "Screen"))
                }
                val recLive = state.isScreenRecording && !state.isScreenRecordPaused
                val recPaused = state.isScreenRecording && state.isScreenRecordPaused
                val edgeAntiTouchDp = state.gameLock.edgeAntiTouchDp.coerceIn(0, GameLockConfig.MAX_EDGE_ANTI_TOUCH_DP)
                val edgeAntiTouchOn = edgeAntiTouchDp > 0

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ToolsUniformFeatureRow(
                        icon = Icons.Rounded.Tune,
                        title = deckLabel("Utilitas", "Utilities"),
                        subtitle = if (activeUtils.isNotEmpty()) {
                            "${activeUtils.size} ${deckLabel("aktif", "active")} · ${activeUtils.joinToString(", ")}"
                        } else {
                            deckLabel("Screenshot, RAM & kontrol layar", "Screenshot, RAM & screen controls")
                        },
                        pillText = if (activeUtils.isNotEmpty()) "${activeUtils.size} ON" else null,
                        active = activeUtils.isNotEmpty(),
                        spinBadge = false,
                        shape = deckGroupedShape(0, 7, radius, innerRadius),
                        height = featureHeight,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.UTILITIES
                        }
                    )

                    ToolsUniformFeatureRow(
                        icon = Icons.Rounded.Videocam,
                        title = deckLabel("Rekam Layar", "Screen Record"),
                        subtitle = when {
                            state.isScreenRecordSaving -> deckLabel("Menyimpan rekaman...", "Saving recording...")
                            recPaused -> "${deckLabel("Dijeda", "Paused")} · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                            recLive -> "${deckLabel("Merekam", "Recording")} · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                            else -> "${state.screenRecordConfig.quality.localizedLabel()} · ${state.screenRecordConfig.fps} FPS · ${state.screenRecordConfig.audioMode.localizedLabel()}"
                        },
                        pillText = when {
                            state.isScreenRecordSaving -> deckLabel("SIMPAN", "SAVING")
                            recPaused -> deckLabel("JEDA", "PAUSED")
                            recLive -> "LIVE"
                            else -> null
                        },
                        active = state.isScreenRecording || state.isScreenRecordSaving,
                        spinBadge = recLive,
                        shape = deckGroupedShape(1, 7, radius, innerRadius),
                        height = featureHeight,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.SCREEN_RECORD
                        }
                    )

                    ToolsUniformFeatureRow(
                        icon = Icons.Rounded.Insights,
                        title = "FPS Meter",
                        subtitle = if (state.floatingHud.enabled) {
                            "${deckLabel("Aktif", "On")} · ${state.floatingHud.activeModuleCount} ${deckLabel("metrik", "metrics")}"
                        } else {
                            deckLabel("Overlay FPS & telemetri langsung", "Live FPS & telemetry overlay")
                        },
                        pillText = if (state.floatingHud.enabled) "ON" else null,
                        active = state.floatingHud.enabled,
                        spinBadge = false,
                        shape = deckGroupedShape(2, 7, radius, innerRadius),
                        height = featureHeight,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.FPS_METER
                        }
                    )

                    ToolsUniformFeatureRow(
                        icon = Icons.Rounded.Palette,
                        title = deckLabel("Skema warna", "Color filter"),
                        subtitle = if (state.colorFilter.enabled) {
                            "${deckLabel("Saturasi", "Saturation")} ${(state.colorFilter.saturation + 5) / 10}%"
                        } else {
                            deckLabel("Atur saturasi warna layar", "Adjust display saturation")
                        },
                        pillText = if (state.colorFilter.enabled) "ON" else null,
                        active = state.colorFilter.enabled,
                        spinBadge = false,
                        shape = deckGroupedShape(3, 7, radius, innerRadius),
                        height = featureHeight,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.COLOR_FILTER
                        }
                    )

                    ToolsUniformFeatureRow(
                        icon = Icons.Rounded.GpsFixed,
                        title = "Crosshair",
                        subtitle = if (state.crosshair.enabled) {
                            "${deckLabel("Aktif", "On")} · ${state.crosshair.style.localizedLabel()}"
                        } else {
                            deckLabel("Bidik kustom di tengah layar", "Custom center screen reticle")
                        },
                        pillText = if (state.crosshair.enabled) "ON" else null,
                        active = state.crosshair.enabled,
                        spinBadge = false,
                        shape = deckGroupedShape(4, 7, radius, innerRadius),
                        height = featureHeight,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.CROSSHAIR
                        }
                    )

                    ToolsUniformFeatureRow(
                        icon = Icons.Rounded.AutoAwesomeMotion,
                        title = deckLabel("Mapping & Makro", "Mapping & Macro"),
                        subtitle = if (state.mapping.enabled) {
                            "${deckLabel("Aktif", "On")} · ${state.mapping.buttons.size} trigger · ${state.mapping.macros.size} ${deckLabel("makro", "macros")}"
                        } else if (state.mapping.macros.isNotEmpty()) {
                            "${deckLabel("Siap", "Ready")} · ${state.mapping.macros.size} ${deckLabel("makro tersimpan", "saved macros")}"
                        } else {
                            deckLabel("Otomasi gerakan & trigger", "Action macro & triggers")
                        },
                        pillText = if (state.mapping.enabled) "ON" else null,
                        active = state.mapping.enabled,
                        spinBadge = false,
                        shape = deckGroupedShape(5, 7, radius, innerRadius),
                        height = featureHeight,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.MAPPING
                        }
                    )

                    ToolsUniformFeatureRow(
                        icon = Icons.Rounded.Shield,
                        title = deckLabel("Anti sentuh tepi", "Edge touch guard"),
                        subtitle = if (edgeAntiTouchOn) {
                            "${deckLabel("Anti-sentuh tepi", "Edge anti-touch")} · ${edgeAntiTouchDp} dp"
                        } else {
                            deckLabel("Anti-sentuh tepi layar", "Screen edge anti-touch")
                        },
                        pillText = if (edgeAntiTouchOn) "${edgeAntiTouchDp}dp" else null,
                        active = edgeAntiTouchOn,
                        spinBadge = false,
                        shape = deckGroupedShape(6, 7, radius, innerRadius),
                        height = featureHeight,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.GAME_LOCK
                        }
                    )
                }

                ToolsOpenManagerRow(
                    shape = RoundedCornerShape(radius),
                    height = if (isCompact) 46.dp else 50.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenManager()
                    }
                )
            }
        }
    }
}

@Composable
private fun DeckUtilitiesPanel(
    state: GameDeckUiState,
    cornerRadiusDp: Int,
    compact: Boolean,
    onToggleKeepScreenOn: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleAutoBrightnessLock: () -> Unit,
    onToggleRotationLock: () -> Unit,
    onClearRam: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val pad = if (compact) 10.dp else 14.dp
    val gridGap = if (compact) 7.dp else 9.dp
    val tileHeight = if (compact) 62.dp else 70.dp
    val tileShape = RoundedCornerShape(cornerRadiusDp.coerceIn(12, 28).dp)
    val scrollState = rememberScrollState()
    val activeCount = listOf(
        state.dndEnabled,
        state.rotationLocked,
        state.autoBrightnessLocked,
        state.keepScreenOn
    ).count { it }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
    ) {
        DeckSubpageHeader(
            title = deckLabel("Utilitas", "Utilities"),
            onBack = onBack,
            trailing = {
                if (activeCount > 0) {
                    Surface(shape = CircleShape, color = scheme.primaryContainer) {
                        Text(
                            text = "$activeCount ${deckLabel("aktif", "active")}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = toolsNoFontPadding
                            ),
                            color = scheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .deckFadingEdges(scrollState)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(gridGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gridGap)
            ) {
                ToolsUniformActionTile(
                    icon = Icons.Rounded.PhotoCamera,
                    title = deckLabel("Screenshot", "Screenshot"),
                    subtitle = deckLabel("Tangkap layar", "Capture screen"),
                    badgeBg = scheme.surfaceContainerHighest,
                    badgeFg = scheme.onSurfaceVariant,
                    shape = tileShape,
                    height = tileHeight,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTakeScreenshot()
                    },
                    modifier = Modifier.weight(1f)
                )
                ToolsUniformActionTile(
                    icon = Icons.Rounded.CleaningServices,
                    title = deckLabel("Bersih RAM", "Clear RAM"),
                    subtitle = state.ramStatusLabel,
                    badgeBg = scheme.surfaceContainerHighest,
                    badgeFg = scheme.onSurfaceVariant,
                    shape = tileShape,
                    height = tileHeight,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClearRam()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gridGap)
            ) {
                ToolsUniformToggleTile(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    title = deckLabel("Jangan Ganggu", "Do Not Disturb"),
                    subtitle = if (state.dndEnabled) deckLabel("Aktif", "On") else deckLabel("Mati", "Off"),
                    checked = state.dndEnabled,
                    shape = tileShape,
                    height = tileHeight,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleDnd()
                    },
                    modifier = Modifier.weight(1f)
                )
                ToolsUniformToggleTile(
                    icon = Icons.Rounded.ScreenLockRotation,
                    title = deckLabel("Kunci Rotasi", "Rotation Lock"),
                    subtitle = if (state.rotationLocked) deckLabel("Terkunci", "Locked") else deckLabel("Otomatis", "Auto"),
                    checked = state.rotationLocked,
                    shape = tileShape,
                    height = tileHeight,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleRotationLock()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gridGap)
            ) {
                ToolsUniformToggleTile(
                    icon = Icons.Rounded.BrightnessAuto,
                    title = deckLabel("Kunci Cerah", "Brightness Lock"),
                    subtitle = if (state.autoBrightnessLocked) deckLabel("Manual", "Manual") else deckLabel("Otomatis", "Auto"),
                    checked = state.autoBrightnessLocked,
                    shape = tileShape,
                    height = tileHeight,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleAutoBrightnessLock()
                    },
                    modifier = Modifier.weight(1f)
                )
                ToolsUniformToggleTile(
                    icon = Icons.Rounded.Visibility,
                    title = deckLabel("Layar Nyala", "Keep Screen On"),
                    subtitle = if (state.keepScreenOn) deckLabel("Aktif", "On") else deckLabel("Mati", "Off"),
                    checked = state.keepScreenOn,
                    shape = tileShape,
                    height = tileHeight,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleKeepScreenOn()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ToolsUniformActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeBg: Color,
    badgeFg: Color,
    shape: Shape,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .height(height)
            .then(pressScale(src, 0.96f))
            .clip(shape)
            .semantics { role = Role.Button }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = scheme.surfaceContainer,
        contentColor = scheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = toolsNoFontPadding
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = toolsNoFontPadding
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolsUniformToggleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val src = remember { MutableInteractionSource() }

    val bg by animateColorAsState(
        targetValue = if (checked) scheme.primaryContainer else scheme.surfaceContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "toolsToggleBg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec(),
        label = "toolsToggleFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = motion.fastEffectsSpec(),
        label = "toolsToggleBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec(),
        label = "toolsToggleBadgeFg"
    )

    val morphProgress = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        morphProgress.animateTo(
            targetValue = if (checked) 1f else 0f,
            animationSpec = motion.defaultSpatialSpec()
        )
    }
    val morph = remember { Morph(ToolsExpressiveShapes.Circle, ToolsExpressiveShapes.Clover4) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }

    Surface(
        modifier = modifier
            .height(height)
            .then(pressScale(src, 0.96f))
            .clip(shape)
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .drawBehind {
                        if (size.width <= 0f || size.height <= 0f) return@drawBehind
                        path.rewind()
                        val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), path)
                        matrix.reset()
                        matrix.scale(size.width, size.height)
                        outline.transform(matrix)
                        drawPath(outline, badgeBg)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = toolsNoFontPadding
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(platformStyle = toolsNoFontPadding),
                    color = if (checked) fg.copy(alpha = 0.80f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolsUniformFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    pillText: String?,
    active: Boolean,
    spinBadge: Boolean,
    shape: Shape,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val src = remember { MutableInteractionSource() }

    val bg = scheme.surfaceContainer
    val fg = scheme.onSurface
    val badgeBg by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else scheme.surfaceContainerHighest,
        animationSpec = motion.fastEffectsSpec(),
        label = "featBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec(),
        label = "featBadgeFg"
    )

    val morphProgress = remember { Animatable(if (active) 1f else 0f) }
    val spinDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active) {
        morphProgress.animateTo(
            targetValue = if (active) 1f else 0f,
            animationSpec = motion.defaultSpatialSpec()
        )
    }
    LaunchedEffect(spinBadge) {
        if (spinBadge) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { frameNs ->
                    if (lastNs != 0L) {
                        val dt = ((frameNs - lastNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        spinDeg.floatValue = (spinDeg.floatValue + dt * 26f) % 360f
                    }
                    lastNs = frameNs
                }
            }
        }
    }

    val morph = remember { Morph(ToolsExpressiveShapes.Circle, ToolsExpressiveShapes.Cookie9) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(pressScale(src, 0.97f))
            .clip(shape)
            .semantics { role = Role.Button }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .drawBehind {
                        if (size.width <= 0f || size.height <= 0f) return@drawBehind
                        path.rewind()
                        val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), path)
                        matrix.reset()
                        matrix.scale(size.width, size.height)
                        outline.transform(matrix)
                        rotate(spinDeg.floatValue) {
                            drawPath(outline, badgeBg)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        platformStyle = toolsNoFontPadding
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = toolsNoFontPadding
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (pillText != null) {
                Surface(
                    shape = CircleShape,
                    color = if (active) scheme.primaryContainer else scheme.surfaceContainerHighest
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = toolsNoFontPadding
                        ),
                        color = if (active) scheme.onPrimaryContainer else scheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ToolsOpenManagerRow(
    shape: Shape,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(pressScale(src, 0.97f))
            .clip(shape)
            .semantics { role = Role.Button }
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = deckLabel("Buka Lumina Manager", "Open Lumina Manager"),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = toolsNoFontPadding
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
