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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ScreenLockRotation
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.luminatweaks.ui.component.pressScale

private enum class ToolsSubpage {
    MAIN,
    CROSSHAIR,
    SCREEN_RECORD,
    MAPPING
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object ToolsExpressiveShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

private fun toolsText(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false
) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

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
    mappingActions: MappingActions = MappingActions.None,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isCompact = state.density == GameDeckDensity.COMPACT
    val radius = state.cornerRadiusDp.coerceIn(16, 24).dp
    val innerRadius = 6.dp
    val tileHeight = if (isCompact) 54.dp else 60.dp
    val pad = if (isCompact) 10.dp else 14.dp
    val gridGap = if (isCompact) 6.dp else 8.dp
    val sectionGap = if (isCompact) 8.dp else 10.dp
    var subpage by remember { mutableStateOf(ToolsSubpage.MAIN) }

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
            ToolsSubpage.MAIN -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(pad),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 12.dp)
            ) {
                val cardShape = RoundedCornerShape(radius)
                val innerWellShape = RoundedCornerShape((radius - 6.dp).coerceAtLeast(10.dp))
                val showcaseHeight = if (isCompact) 114.dp else 124.dp
                val qsHeight = if (isCompact) 68.dp else 74.dp

                // Section 1: Big 2x2 Visual Feature Showcase Grid (elevated from reference #5)
                Text(
                    text = deckLabel("Fitur Overlay & Studio", "Overlay & Studio Features"),
                    style = toolsText(11.sp, FontWeight.Bold),
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 4.dp)
                )

                val recLive = state.isScreenRecording && !state.isScreenRecordPaused
                val recPaused = state.isScreenRecording && state.isScreenRecordPaused
                Column(verticalArrangement = Arrangement.spacedBy(gridGap)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gridGap)
                    ) {
                        ToolsShowcaseCard(
                            icon = Icons.Rounded.Videocam,
                            title = deckLabel("Rekam Layar", "Screen Record"),
                            subtitle = when {
                                state.isScreenRecordSaving -> deckLabel("Menyimpan...", "Saving...")
                                recPaused -> "${deckLabel("Jeda", "Paused")} · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                                recLive -> formatRecordDuration(state.screenRecordElapsedSec)
                                else -> "${state.screenRecordConfig.quality.localizedLabel()}@${state.screenRecordConfig.fps} · ${state.screenRecordConfig.bitrateMbps}M"
                            },
                            pillText = when {
                                state.isScreenRecordSaving -> deckLabel("SIMPAN", "SAVE")
                                recPaused -> deckLabel("JEDA", "PAUSE")
                                recLive -> "LIVE"
                                else -> null
                            },
                            active = state.isScreenRecording || state.isScreenRecordSaving,
                            accent = when {
                                recLive -> ToolsFeatureAccent.ERROR
                                recPaused -> ToolsFeatureAccent.TERTIARY
                                state.isScreenRecordSaving -> ToolsFeatureAccent.SECONDARY
                                else -> ToolsFeatureAccent.PRIMARY
                            },
                            spinHalo = recLive,
                            cardShape = cardShape,
                            wellShape = innerWellShape,
                            height = showcaseHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                subpage = ToolsSubpage.SCREEN_RECORD
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsShowcaseCard(
                            icon = Icons.Rounded.GpsFixed,
                            title = "Crosshair",
                            subtitle = if (state.crosshair.enabled) {
                                "${deckLabel("Aktif", "On")} · ${state.crosshair.style.localizedLabel()}"
                            } else {
                                deckLabel("Tidak aktif", "Inactive")
                            },
                            pillText = if (state.crosshair.enabled) "ON" else null,
                            active = state.crosshair.enabled,
                            accent = ToolsFeatureAccent.PRIMARY,
                            spinHalo = false,
                            cardShape = cardShape,
                            wellShape = innerWellShape,
                            height = showcaseHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                subpage = ToolsSubpage.CROSSHAIR
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gridGap)
                    ) {
                        ToolsShowcaseCard(
                            icon = Icons.Rounded.AutoAwesomeMotion,
                            title = deckLabel("Mapping & Makro", "Mapping & Macro"),
                            subtitle = when {
                                state.mapping.enabled -> "${state.mapping.buttons.size} trigger · ${state.mapping.macros.size} ${deckLabel("makro", "macros")}"
                                state.mapping.macros.isNotEmpty() -> "${state.mapping.macros.size} ${deckLabel("makro siap", "saved macros")}"
                                else -> deckLabel("Kelola & rekam", "Record & manage")
                            },
                            pillText = if (state.mapping.enabled) "ON" else null,
                            active = state.mapping.enabled,
                            accent = ToolsFeatureAccent.TERTIARY,
                            spinHalo = false,
                            cardShape = cardShape,
                            wellShape = innerWellShape,
                            height = showcaseHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                subpage = ToolsSubpage.MAPPING
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsShowcaseCard(
                            icon = Icons.Rounded.Tune,
                            title = "Manager",
                            subtitle = deckLabel("Setelan lengkap", "Full settings"),
                            pillText = null,
                            active = false,
                            accent = ToolsFeatureAccent.SECONDARY,
                            spinHalo = false,
                            cardShape = cardShape,
                            wellShape = innerWellShape,
                            height = showcaseHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenManager()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Section 2: Compact 3x2 Expressive Icon-Top Quick Controls
                Text(
                    text = deckLabel("Kontrol Cepat", "Quick Controls"),
                    style = toolsText(11.sp, FontWeight.Bold),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(gridGap)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gridGap)
                    ) {
                        ToolsQsSquareTile(
                            icon = Icons.Rounded.PhotoCamera,
                            label = deckLabel("Tangkap", "Capture"),
                            checked = false,
                            isAction = true,
                            accentBg = scheme.secondaryContainer,
                            accentFg = scheme.onSecondaryContainer,
                            shape = RoundedCornerShape(radius - 2.dp),
                            height = qsHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTakeScreenshot()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsQsSquareTile(
                            icon = Icons.Rounded.CleaningServices,
                            label = deckLabel("RAM", "RAM"),
                            checked = false,
                            isAction = true,
                            accentBg = scheme.tertiaryContainer,
                            accentFg = scheme.onTertiaryContainer,
                            shape = RoundedCornerShape(radius - 2.dp),
                            height = qsHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClearRam()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsQsSquareTile(
                            icon = Icons.Rounded.DoNotDisturbOn,
                            label = "DND",
                            checked = state.dndEnabled,
                            isAction = false,
                            accentBg = scheme.primaryContainer,
                            accentFg = scheme.onPrimaryContainer,
                            shape = RoundedCornerShape(radius - 2.dp),
                            height = qsHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleDnd()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gridGap)
                    ) {
                        ToolsQsSquareTile(
                            icon = Icons.Rounded.ScreenLockRotation,
                            label = deckLabel("Rotasi", "Rotate"),
                            checked = state.rotationLocked,
                            isAction = false,
                            accentBg = scheme.primaryContainer,
                            accentFg = scheme.onPrimaryContainer,
                            shape = RoundedCornerShape(radius - 2.dp),
                            height = qsHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRotationLock()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsQsSquareTile(
                            icon = Icons.Rounded.BrightnessAuto,
                            label = deckLabel("Cerah", "Bright"),
                            checked = state.autoBrightnessLocked,
                            isAction = false,
                            accentBg = scheme.primaryContainer,
                            accentFg = scheme.onPrimaryContainer,
                            shape = RoundedCornerShape(radius - 2.dp),
                            height = qsHeight,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleAutoBrightnessLock()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsQsSquareTile(
                            icon = Icons.Rounded.Visibility,
                            label = deckLabel("Nyala", "Awake"),
                            checked = state.keepScreenOn,
                            isAction = false,
                            accentBg = scheme.primaryContainer,
                            accentFg = scheme.onPrimaryContainer,
                            shape = RoundedCornerShape(radius - 2.dp),
                            height = qsHeight,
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
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolsShowcaseCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    pillText: String?,
    active: Boolean,
    accent: ToolsFeatureAccent,
    spinHalo: Boolean,
    cardShape: Shape,
    wellShape: Shape,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val src = remember { MutableInteractionSource() }

    val wellTargetBg = if (!active) {
        scheme.surfaceContainerHigh
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.errorContainer
        ToolsFeatureAccent.TERTIARY -> scheme.tertiaryContainer
        ToolsFeatureAccent.SECONDARY -> scheme.secondaryContainer
        ToolsFeatureAccent.PRIMARY -> scheme.primaryContainer
    }
    val iconTargetFg = if (!active) {
        scheme.onSurfaceVariant
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.onErrorContainer
        ToolsFeatureAccent.TERTIARY -> scheme.onTertiaryContainer
        ToolsFeatureAccent.SECONDARY -> scheme.onSecondaryContainer
        ToolsFeatureAccent.PRIMARY -> scheme.onPrimaryContainer
    }
    val haloTargetBg = if (!active) {
        scheme.surfaceContainerHighest.copy(alpha = 0.65f)
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.error
        ToolsFeatureAccent.TERTIARY -> scheme.tertiary
        ToolsFeatureAccent.SECONDARY -> scheme.secondary
        ToolsFeatureAccent.PRIMARY -> scheme.primary
    }
    val haloTargetFg = if (!active) {
        scheme.onSurface
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.onError
        ToolsFeatureAccent.TERTIARY -> scheme.onTertiary
        ToolsFeatureAccent.SECONDARY -> scheme.onSecondary
        ToolsFeatureAccent.PRIMARY -> scheme.onPrimary
    }

    val wellBg by animateColorAsState(wellTargetBg, motion.fastEffectsSpec(), label = "showcaseWellBg")
    val haloBg by animateColorAsState(haloTargetBg, motion.fastEffectsSpec(), label = "showcaseHaloBg")
    val haloFg by animateColorAsState(haloTargetFg, motion.fastEffectsSpec(), label = "showcaseHaloFg")
    val chevronFg by animateColorAsState(iconTargetFg.copy(alpha = 0.7f), motion.fastEffectsSpec(), label = "showcaseChevronFg")

    val morphProgress = remember { Animatable(if (active) 1f else 0f) }
    val spinDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active) {
        morphProgress.animateTo(if (active) 1f else 0f, motion.defaultSpatialSpec())
    }
    LaunchedEffect(spinHalo) {
        if (spinHalo) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { frameNs ->
                    if (lastNs != 0L) {
                        val dt = ((frameNs - lastNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                        spinDeg.floatValue = (spinDeg.floatValue + dt * 28f) % 360f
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
            .height(height)
            .then(pressScale(src, 0.96f))
            .clip(cardShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = cardShape,
        color = scheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) haloBg.copy(alpha = 0.35f) else scheme.outlineVariant.copy(alpha = 0.16f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(wellShape)
                    .background(wellBg)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (pillText != null) {
                    Surface(
                        shape = CircleShape,
                        color = haloBg,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            text = pillText,
                            style = toolsText(8.sp, FontWeight.ExtraBold),
                            color = haloFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = chevronFg,
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.TopEnd)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .align(Alignment.Center)
                        .drawBehind {
                            if (size.width <= 0f || size.height <= 0f) return@drawBehind
                            path.rewind()
                            val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), path)
                            matrix.reset()
                            matrix.scale(size.width, size.height)
                            outline.transform(matrix)
                            rotate(spinDeg.floatValue) {
                                drawPath(outline, haloBg)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = haloFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = toolsText(12.sp, FontWeight.Bold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = toolsText(9.5.sp, FontWeight.Medium, tnum = true),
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
private fun ToolsQsSquareTile(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    isAction: Boolean,
    accentBg: Color,
    accentFg: Color,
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
        label = "qsTileBg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec(),
        label = "qsTileFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            isAction -> accentBg
            checked -> scheme.primary
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "qsBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            isAction -> accentFg
            checked -> scheme.onPrimary
            else -> scheme.onSurfaceVariant
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "qsBadgeFg"
    )

    val morphProgress = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        morphProgress.animateTo(if (checked) 1f else 0f, motion.defaultSpatialSpec())
    }
    val morph = remember { Morph(ToolsExpressiveShapes.Circle, ToolsExpressiveShapes.Clover4) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }

    Surface(
        modifier = modifier
            .height(height)
            .then(pressScale(src, 0.94f))
            .clip(shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = bg,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (checked) scheme.primary.copy(alpha = 0.28f) else scheme.outlineVariant.copy(alpha = 0.14f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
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
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = toolsText(10.sp, if (checked) FontWeight.Bold else FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private enum class ToolsFeatureAccent {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    ERROR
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
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = scheme.surfaceContainer,
        contentColor = scheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = toolsText(11.5.sp, FontWeight.Bold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = toolsText(10.sp, FontWeight.Medium, tnum = true),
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
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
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
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = toolsText(11.5.sp, FontWeight.Bold),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = toolsText(10.sp, FontWeight.Medium),
                    color = fg.copy(alpha = 0.72f),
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
    accent: ToolsFeatureAccent,
    spinBadge: Boolean,
    shape: Shape,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val src = remember { MutableInteractionSource() }

    val targetBg = if (!active) {
        scheme.surfaceContainer
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.errorContainer
        ToolsFeatureAccent.TERTIARY -> scheme.tertiaryContainer
        ToolsFeatureAccent.SECONDARY -> scheme.secondaryContainer
        ToolsFeatureAccent.PRIMARY -> scheme.primaryContainer
    }
    val targetFg = if (!active) {
        scheme.onSurface
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.onErrorContainer
        ToolsFeatureAccent.TERTIARY -> scheme.onTertiaryContainer
        ToolsFeatureAccent.SECONDARY -> scheme.onSecondaryContainer
        ToolsFeatureAccent.PRIMARY -> scheme.onPrimaryContainer
    }
    val targetBadgeBg = if (!active) {
        scheme.surfaceContainerHighest
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.error
        ToolsFeatureAccent.TERTIARY -> scheme.tertiary
        ToolsFeatureAccent.SECONDARY -> scheme.secondary
        ToolsFeatureAccent.PRIMARY -> scheme.primary
    }
    val targetBadgeFg = if (!active) {
        scheme.onSurfaceVariant
    } else when (accent) {
        ToolsFeatureAccent.ERROR -> scheme.onError
        ToolsFeatureAccent.TERTIARY -> scheme.onTertiary
        ToolsFeatureAccent.SECONDARY -> scheme.onSecondary
        ToolsFeatureAccent.PRIMARY -> scheme.onPrimary
    }

    val bg by animateColorAsState(targetBg, motion.fastEffectsSpec(), label = "featBg")
    val fg by animateColorAsState(targetFg, motion.fastEffectsSpec(), label = "featFg")
    val badgeBg by animateColorAsState(targetBadgeBg, motion.fastEffectsSpec(), label = "featBadgeBg")
    val badgeFg by animateColorAsState(targetBadgeFg, motion.fastEffectsSpec(), label = "featBadgeFg")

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
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = bg,
        contentColor = fg,
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = if (active) 0.30f else 0.16f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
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
                    modifier = Modifier.size(17.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = toolsText(11.5.sp, FontWeight.Bold),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = toolsText(10.sp, FontWeight.Medium, tnum = true),
                    color = fg.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (pillText != null) {
                Surface(shape = CircleShape, color = badgeBg) {
                    Text(
                        text = pillText,
                        style = toolsText(9.sp, FontWeight.ExtraBold),
                        color = badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = fg.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ToolsOpenManagerRow(
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .then(pressScale(src, 0.97f))
            .clip(shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = deckLabel("Buka Lumina Manager", "Open Lumina Manager"),
                style = toolsText(11.5.sp, FontWeight.Bold),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
