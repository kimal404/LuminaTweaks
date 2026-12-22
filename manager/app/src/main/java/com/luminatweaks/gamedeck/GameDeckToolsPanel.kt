package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.luminatweaks.ui.component.pressScale

private enum class ToolsSubpage {
    MAIN,
    CROSSHAIR,
    SCREEN_RECORD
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
    val isCompact = state.density == GameDeckDensity.COMPACT
    val radius = state.cornerRadiusDp.dp
    val pad = if (isCompact) 10.dp else 14.dp
    val gap = if (isCompact) 7.dp else 10.dp
    var subpage by remember { mutableStateOf(ToolsSubpage.MAIN) }

    AnimatedContent(
        targetState = subpage,
        transitionSpec = {
            if (targetState != ToolsSubpage.MAIN) {
                (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(160))) togetherWith
                    (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 6 } + fadeOut(tween(120)))
            } else {
                (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(160))) togetherWith
                    (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(120)))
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
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToolsActionTile(
                            icon = Icons.Rounded.PhotoCamera,
                            title = "Screenshot",
                            subtitle = "Tangkap layar",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTakeScreenshot()
                            },
                            cornerRadius = radius,
                            compact = isCompact,
                            modifier = Modifier.weight(1f)
                        )
                        ToolsActionTile(
                            icon = Icons.Rounded.CleaningServices,
                            title = "Bersih RAM",
                            subtitle = state.ramStatusLabel,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onClearRam()
                            },
                            cornerRadius = radius,
                            compact = isCompact,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToolsToggleTile(
                            icon = Icons.Rounded.DoNotDisturbOn,
                            title = "Jangan Ganggu",
                            subtitle = if (state.dndEnabled) "Aktif" else "Mati",
                            checked = state.dndEnabled,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleDnd()
                            },
                            cornerRadius = radius,
                            compact = isCompact,
                            modifier = Modifier.weight(1f)
                        )
                        ToolsToggleTile(
                            icon = Icons.Rounded.ScreenLockRotation,
                            title = "Kunci Rotasi",
                            subtitle = if (state.rotationLocked) "Terkunci" else "Otomatis",
                            checked = state.rotationLocked,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRotationLock()
                            },
                            cornerRadius = radius,
                            compact = isCompact,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToolsToggleTile(
                            icon = Icons.Rounded.BrightnessAuto,
                            title = "Kunci Cerah",
                            subtitle = if (state.autoBrightnessLocked) "Manual" else "Otomatis",
                            checked = state.autoBrightnessLocked,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleAutoBrightnessLock()
                            },
                            cornerRadius = radius,
                            compact = isCompact,
                            modifier = Modifier.weight(1f)
                        )
                        ToolsToggleTile(
                            icon = Icons.Rounded.Visibility,
                            title = "Layar Nyala",
                            subtitle = if (state.keepScreenOn) "Aktif" else "Mati",
                            checked = state.keepScreenOn,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleKeepScreenOn()
                            },
                            cornerRadius = radius,
                            compact = isCompact,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    ToolsNavTile(
                        icon = Icons.Rounded.Videocam,
                        title = "Rekam Layar",
                        subtitle = when {
                            state.isScreenRecordSaving -> "Menyimpan rekaman..."
                            state.isScreenRecording && state.isScreenRecordPaused ->
                                "Dijeda · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                            state.isScreenRecording ->
                                "Merekam · ${formatRecordDuration(state.screenRecordElapsedSec)}"
                            else ->
                                "${state.screenRecordConfig.quality.label} · ${state.screenRecordConfig.fps} FPS · ${state.screenRecordConfig.audioMode.label}"
                        },
                        active = state.isScreenRecording || state.isScreenRecordSaving,
                        errorAccent = state.isScreenRecording && !state.isScreenRecordPaused,
                        cornerRadius = radius,
                        compact = isCompact,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.SCREEN_RECORD
                        }
                    )

                    ToolsNavTile(
                        icon = Icons.Rounded.GpsFixed,
                        title = "Crosshair",
                        subtitle = if (state.crosshair.enabled) {
                            "Aktif · ${state.crosshair.style.label}"
                        } else {
                            "Mati"
                        },
                        active = state.crosshair.enabled,
                        cornerRadius = radius,
                        compact = isCompact,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            subpage = ToolsSubpage.CROSSHAIR
                        }
                    )
                }

                ToolsOpenManagerRow(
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
private fun ToolsNavTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    cornerRadius: Dp,
    compact: Boolean,
    onClick: () -> Unit,
    errorAccent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = when {
            active && errorAccent -> scheme.errorContainer
            active -> scheme.primaryContainer
            else -> scheme.surfaceContainer
        },
        animationSpec = tween(180),
        label = "toolsNavBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            active && errorAccent -> scheme.onErrorContainer
            active -> scheme.onPrimaryContainer
            else -> scheme.onSurface
        },
        animationSpec = tween(180),
        label = "toolsNavFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            active && errorAccent -> scheme.error
            active -> scheme.primary
            else -> scheme.surfaceContainerHighest
        },
        animationSpec = tween(180),
        label = "toolsNavBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            active && errorAccent -> scheme.onError
            active -> scheme.onPrimary
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "toolsNavBadgeFg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 52.dp else 60.dp)
            .then(pressScale(src, 0.96f))
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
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
                modifier = Modifier.size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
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
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = fg.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ToolsToggleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onClick: () -> Unit,
    cornerRadius: Dp = 22.dp,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val corner by animateDpAsState(
        targetValue = if (checked) (cornerRadius - 6.dp).coerceAtLeast(10.dp) else cornerRadius,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "toolsToggleCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (checked) scheme.primaryContainer else scheme.surfaceContainer,
        animationSpec = tween(180),
        label = "toolsToggleBg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = tween(180),
        label = "toolsToggleFg"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "toolsToggleBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "toolsToggleBadgeFg"
    )

    Row(
        modifier = modifier
            .height(if (compact) 52.dp else 60.dp)
            .then(pressScale(src, 0.95f))
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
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
                modifier = Modifier.size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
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

@Composable
private fun ToolsActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    cornerRadius: Dp = 22.dp,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .height(if (compact) 52.dp else 60.dp)
            .then(pressScale(src, 0.95f))
            .clip(RoundedCornerShape(cornerRadius))
            .background(scheme.surfaceContainer)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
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

@Composable
private fun ToolsOpenManagerRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Row(
            modifier = Modifier
                .height(34.dp)
                .then(pressScale(src, 0.92f))
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .clickable(interactionSource = src, indication = null, onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Buka Manager",
                tint = scheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Buka Manager",
                style = toolsText(11.5.sp, FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
