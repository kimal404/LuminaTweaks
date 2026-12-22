package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ScreenLockRotation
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
    SCREEN_RECORD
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
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isCompact = state.density == GameDeckDensity.COMPACT
    val outer = state.cornerRadiusDp.coerceIn(18, 28).dp
    val inner = 8.dp
    val pad = if (isCompact) 10.dp else 14.dp
    val sectionGap = if (isCompact) 10.dp else 13.dp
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
            ToolsSubpage.MAIN -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(pad),
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                // 1. Aksi Cepat — soft pastel connected duo
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolsSectionCaption("Aksi Cepat")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ToolsQuickActionCard(
                            icon = Icons.Rounded.PhotoCamera,
                            title = "Screenshot",
                            subtitle = "Tangkap layar",
                            containerColor = scheme.secondaryContainer.copy(alpha = 0.85f),
                            contentColor = scheme.onSecondaryContainer,
                            badgeColor = scheme.secondary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(
                                topStart = outer,
                                bottomStart = outer,
                                topEnd = inner,
                                bottomEnd = inner
                            ),
                            compact = isCompact,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTakeScreenshot()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsQuickActionCard(
                            icon = Icons.Rounded.CleaningServices,
                            title = "Bersih RAM",
                            subtitle = state.ramStatusLabel,
                            containerColor = scheme.tertiaryContainer.copy(alpha = 0.85f),
                            contentColor = scheme.onTertiaryContainer,
                            badgeColor = scheme.tertiary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(
                                topStart = inner,
                                bottomStart = inner,
                                topEnd = outer,
                                bottomEnd = outer
                            ),
                            compact = isCompact,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClearRam()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. Fokus & Layar — PixelPlayer soft grouped 2x2 matrix
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolsSectionCaption("Fokus & Layar")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ToolsSoftToggleTile(
                                icon = Icons.Rounded.DoNotDisturbOn,
                                title = "Jangan Ganggu",
                                subtitle = if (state.dndEnabled) "Aktif" else "Mati",
                                checked = state.dndEnabled,
                                topStart = outer,
                                topEnd = inner,
                                bottomStart = inner,
                                bottomEnd = inner,
                                compact = isCompact,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleDnd()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ToolsSoftToggleTile(
                                icon = Icons.Rounded.ScreenLockRotation,
                                title = "Kunci Rotasi",
                                subtitle = if (state.rotationLocked) "Terkunci" else "Otomatis",
                                checked = state.rotationLocked,
                                topStart = inner,
                                topEnd = outer,
                                bottomStart = inner,
                                bottomEnd = inner,
                                compact = isCompact,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleRotationLock()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ToolsSoftToggleTile(
                                icon = Icons.Rounded.BrightnessAuto,
                                title = "Kunci Cerah",
                                subtitle = if (state.autoBrightnessLocked) "Manual" else "Otomatis",
                                checked = state.autoBrightnessLocked,
                                topStart = inner,
                                topEnd = inner,
                                bottomStart = outer,
                                bottomEnd = inner,
                                compact = isCompact,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleAutoBrightnessLock()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ToolsSoftToggleTile(
                                icon = Icons.Rounded.Visibility,
                                title = "Layar Nyala",
                                subtitle = if (state.keepScreenOn) "Aktif" else "Mati",
                                checked = state.keepScreenOn,
                                topStart = inner,
                                topEnd = inner,
                                bottomStart = inner,
                                bottomEnd = outer,
                                compact = isCompact,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleKeepScreenOn()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Studio & Overlay — grouped soft feature cards
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolsSectionCaption("Studio & Overlay")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val recLive = state.isScreenRecording && !state.isScreenRecordPaused
                        val recPaused = state.isScreenRecording && state.isScreenRecordPaused
                        ToolsExpressiveFeatureRow(
                            icon = Icons.Rounded.Videocam,
                            title = "Rekam Layar",
                            subtitle = when {
                                state.isScreenRecordSaving -> "Menyimpan rekaman..."
                                recPaused -> "Dijeda · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                                recLive -> "Merekam · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                                else -> "${state.screenRecordConfig.quality.label} · ${state.screenRecordConfig.fps} FPS · ${state.screenRecordConfig.audioMode.label}"
                            },
                            pillText = when {
                                state.isScreenRecordSaving -> "SIMPAN"
                                recPaused -> "JEDA"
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
                            spinBadge = recLive,
                            shape = RoundedCornerShape(
                                topStart = outer,
                                topEnd = outer,
                                bottomStart = inner,
                                bottomEnd = inner
                            ),
                            compact = isCompact,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                subpage = ToolsSubpage.SCREEN_RECORD
                            }
                        )

                        ToolsExpressiveFeatureRow(
                            icon = Icons.Rounded.GpsFixed,
                            title = "Crosshair",
                            subtitle = if (state.crosshair.enabled) {
                                "Gaya ${state.crosshair.style.label}"
                            } else {
                                "Bidik presisi layar"
                            },
                            pillText = if (state.crosshair.enabled) "ON" else null,
                            active = state.crosshair.enabled,
                            accent = ToolsFeatureAccent.PRIMARY,
                            spinBadge = false,
                            shape = RoundedCornerShape(
                                topStart = inner,
                                topEnd = inner,
                                bottomStart = outer,
                                bottomEnd = outer
                            ),
                            compact = isCompact,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                subpage = ToolsSubpage.CROSSHAIR
                            }
                        )
                    }
                }

                ToolsOpenManagerPill(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenManager()
                    }
                )
            }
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
private fun ToolsSectionCaption(text: String) {
    Text(
        text = text,
        style = toolsText(10.5.sp, FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ToolsQuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    badgeColor: Color,
    shape: Shape,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .then(pressScale(src, 0.96f))
            .clip(shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = shape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = toolsText(12.sp, FontWeight.Bold),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = toolsText(10.sp, FontWeight.Medium, tnum = true),
                    color = contentColor.copy(alpha = 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolsSoftToggleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    topStart: Dp,
    topEnd: Dp,
    bottomStart: Dp,
    bottomEnd: Dp,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val src = remember { MutableInteractionSource() }

    val activeRadius = 18.dp
    val rTS by animateDpAsState(if (checked) activeRadius else topStart, motion.fastSpatialSpec(), label = "tTS")
    val rTE by animateDpAsState(if (checked) activeRadius else topEnd, motion.fastSpatialSpec(), label = "tTE")
    val rBS by animateDpAsState(if (checked) activeRadius else bottomStart, motion.fastSpatialSpec(), label = "tBS")
    val rBE by animateDpAsState(if (checked) activeRadius else bottomEnd, motion.fastSpatialSpec(), label = "tBE")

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

    val tileShape = RoundedCornerShape(
        topStart = rTS,
        topEnd = rTE,
        bottomStart = rBS,
        bottomEnd = rBE
    )

    Surface(
        modifier = modifier
            .height(if (compact) 58.dp else 64.dp)
            .then(pressScale(src, 0.96f))
            .clip(tileShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = tileShape,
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
private fun ToolsExpressiveFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    pillText: String?,
    active: Boolean,
    accent: ToolsFeatureAccent,
    spinBadge: Boolean,
    shape: Shape,
    compact: Boolean,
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
            .height(if (compact) 58.dp else 64.dp)
            .then(pressScale(src, 0.97f))
            .clip(shape)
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
            horizontalArrangement = Arrangement.spacedBy(11.dp)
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
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = toolsText(12.sp, FontWeight.Bold),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = toolsText(10.sp, FontWeight.Medium, tnum = true),
                    color = fg.copy(alpha = 0.74f),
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
private fun ToolsOpenManagerPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .then(pressScale(src, 0.97f))
            .clip(CircleShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Buka Lumina Manager",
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
