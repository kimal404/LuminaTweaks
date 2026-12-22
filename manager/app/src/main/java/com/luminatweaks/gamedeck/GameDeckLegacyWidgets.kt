@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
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
import com.luminatweaks.ui.screen.FloatingFpsConfig
import java.util.Locale

internal val COMPACT_PILL_WIDGET_KEYS = setOf("charge_hold", "fps_monitor")

internal fun isCompactSingleRow(count: Int, maxWidth: Dp): Boolean = when {
    count <= 1 -> true
    count == 2 -> maxWidth >= 196.dp
    else -> maxWidth >= 290.dp
}

@Composable
internal fun CompactPillGroupSurface(
    count: Int,
    modifier: Modifier = Modifier,
    content: @Composable (singleRow: Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val singleRow = isCompactSingleRow(count, maxWidth)
        val groupShape = if (singleRow) CircleShape else RoundedCornerShape(26.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = groupShape,
            color = androidx.compose.ui.graphics.Color.Transparent
        ) {
            content(singleRow)
        }
    }
}

private data class DeckProfileOption(
    val key: String,
    val label: String
)

private val DECK_PROFILE_OPTIONS = listOf(
    DeckProfileOption("eco", "Eco"),
    DeckProfileOption("balanced", "Balance"),
    DeckProfileOption("performance", "Perf")
)

private fun resolveRefreshRateModes(state: GameDeckUiState): List<Int> {
    return (state.rrModes + listOfNotNull(state.targetHz.takeIf { it >= 30 }, state.selectedRrHz))
        .filter { it >= 30 }
        .distinct()
        .sorted()
}

@Composable
internal fun HeroFpsPill(fps: Int) {
    val scheme = MaterialTheme.colorScheme
    val hasFps = fps > 0
    val containerColor by animateColorAsState(
        targetValue = if (hasFps) scheme.primaryContainer else scheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "heroFpsBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (hasFps) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "heroFpsFg"
    )

    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Speed,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (hasFps) "$fps" else "--",
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "FPS",
            style = TextStyle(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor.copy(alpha = 0.80f),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun ChargeHoldPill(
    enabled: Boolean,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    fillWidth: Boolean = false,
    onClick: () -> Unit = {}
) {
    CompactTogglePill(
        label = "ChargeHold",
        enabled = enabled,
        interactive = interactive,
        modifier = modifier,
        height = height,
        fillWidth = fillWidth,
        onClick = onClick
    )
}

@Composable
internal fun FpsMonitorPill(
    enabled: Boolean,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    fillWidth: Boolean = false,
    onClick: () -> Unit = {}
) {
    CompactTogglePill(
        label = "FPS Monitor",
        enabled = enabled,
        interactive = interactive,
        modifier = modifier,
        height = height,
        fillWidth = fillWidth,
        onClick = onClick
    )
}

@Composable
private fun CompactTogglePill(
    label: String,
    enabled: Boolean,
    interactive: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    fillWidth: Boolean = false,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (enabled) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "compactPillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "compactPillFg"
    )

    Surface(
        modifier = modifier.then(pressScale(source, 0.94f, interactive)),
        shape = CircleShape,
        color = bg
    ) {
        Box(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .height(height)
                .clickable(
                    interactionSource = source,
                    indication = null,
                    enabled = interactive,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                )
                .padding(horizontal = if (fillWidth) 8.dp else 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontSize = 11.5.sp,
                    fontWeight = if (enabled) FontWeight.Bold else FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun RefreshRateSection(
    state: GameDeckUiState,
    onRefreshRateSelected: (Int?) -> Unit,
    interactive: Boolean = true,
    expanded: Boolean = false,
    onToggleExpanded: () -> Unit = {},
    onBoundsChanged: (Rect) -> Unit = {},
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    fillWidth: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val modes = remember(state.rrModes, state.targetHz, state.selectedRrHz) {
        resolveRefreshRateModes(state)
    }
    if (modes.isEmpty()) return

    val activeHz = state.selectedRrHz ?: state.targetHz
    val pillSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (expanded) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "rrPillBg"
    )
    val textFg by animateColorAsState(
        targetValue = if (expanded) scheme.onPrimary else scheme.onSurface,
        animationSpec = tween(180),
        label = "rrTextFg"
    )
    val arrowFg by animateColorAsState(
        targetValue = if (expanded) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "rrArrowFg"
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "rrTriggerArrowRot"
    )

    Surface(
        modifier = modifier
            .then(pressScale(pillSource, 0.94f, interactive))
            .onGloballyPositioned { onBoundsChanged(it.boundsInWindow()) },
        shape = CircleShape,
        color = bg
    ) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .height(height)
                .clickable(
                    interactionSource = pillSource,
                    indication = null,
                    enabled = interactive,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleExpanded()
                    }
                )
                .padding(
                    start = if (fillWidth) 10.dp else 13.dp,
                    end = if (fillWidth) 6.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
        ) {
            Text(
                text = "$activeHz Hz",
                style = TextStyle(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = textFg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = arrowFg,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(arrowRotation)
            )
        }
    }
}

@Composable
internal fun ProfileModeSection(
    state: GameDeckUiState,
    onProfileSelected: (String?) -> Unit,
    onSetAutoMode: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val autoMode = state.profileAutoMode
    val activeKey = remember(autoMode, state.profile, state.profileOverride) {
        val raw = if (autoMode) state.profile else state.profileOverride
        resolveProfileKey(raw)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val singleRow = maxWidth >= 304.dp
        val groupShape = if (singleRow) CircleShape else RoundedCornerShape(26.dp)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = groupShape,
            color = scheme.surfaceContainer
        ) {
            if (singleRow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProfilePillsTrack(
                        activeKey = activeKey,
                        autoMode = autoMode,
                        modifier = Modifier.weight(1f),
                        onSelect = { key ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onProfileSelected(key)
                        }
                    )
                    AutoModePill(
                        enabled = autoMode,
                        height = 42.dp,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAutoMode(!autoMode)
                        }
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        AutoModePill(
                            enabled = autoMode,
                            height = 28.dp,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetAutoMode(!autoMode)
                            }
                        )
                    }
                    ProfilePillsTrack(
                        activeKey = activeKey,
                        autoMode = autoMode,
                        modifier = Modifier.fillMaxWidth(),
                        onSelect = { key ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onProfileSelected(key)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfilePillsTrack(
    activeKey: String,
    autoMode: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = scheme.surfaceContainerHighest
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DECK_PROFILE_OPTIONS.forEach { option ->
                val selected = option.key == activeKey
                val bg by animateColorAsState(
                    targetValue = when {
                        selected && autoMode -> scheme.primaryContainer
                        selected -> scheme.primary
                        else -> scheme.surfaceContainer
                    },
                    animationSpec = tween(180),
                    label = "profilePillBg"
                )
                val fg by animateColorAsState(
                    targetValue = when {
                        selected && autoMode -> scheme.onPrimaryContainer
                        selected -> scheme.onPrimary
                        else -> scheme.onSurfaceVariant
                    },
                    animationSpec = tween(180),
                    label = "profilePillFg"
                )
                val source = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .then(pressScale(source, 0.92f))
                        .clip(CircleShape)
                        .background(bg)
                        .clickable(
                            interactionSource = source,
                            indication = null
                        ) {
                            onSelect(option.key)
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        style = TextStyle(
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoModePill(
    enabled: Boolean,
    height: Dp,
    interactive: Boolean = true,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (enabled) scheme.primaryContainer else scheme.surfaceContainerHighest,
        animationSpec = tween(180),
        label = "autoPillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (enabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "autoPillFg"
    )

    Row(
        modifier = Modifier
            .height(height)
            .then(pressScale(source, 0.92f, interactive))
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = interactive,
                onClick = onClick
            )
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = "Auto Mode",
            tint = fg,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = "Auto",
            style = TextStyle(
                fontSize = 10.5.sp,
                fontWeight = if (enabled) FontWeight.Bold else FontWeight.SemiBold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun resolveProfileKey(raw: String): String {
    val norm = raw.trim().lowercase(Locale.ROOT)
    return when {
        norm.contains("eco") || norm.contains("save") -> "eco"
        norm.contains("perf") -> "performance"
        else -> "balanced"
    }
}

@Composable
internal fun TelemetryGaugeSection(
    cpuPercent: Int,
    gpuPercent: Int
) {
    val scheme = MaterialTheme.colorScheme
    val safeCpu = cpuPercent.coerceIn(0, 100)
    val safeGpu = gpuPercent.coerceIn(0, 100)

    val cpuAccent by animateColorAsState(
        targetValue = when {
            safeCpu >= 85 -> scheme.error
            safeCpu >= 65 -> scheme.secondary
            else -> scheme.primary
        },
        animationSpec = tween(220),
        label = "cpuLoadAccent"
    )
    val cpuBadgeBg by animateColorAsState(
        targetValue = when {
            safeCpu >= 85 -> scheme.errorContainer
            safeCpu >= 65 -> scheme.secondaryContainer
            else -> scheme.primaryContainer
        },
        animationSpec = tween(220),
        label = "cpuBadgeBg"
    )
    val cpuBadgeFg by animateColorAsState(
        targetValue = when {
            safeCpu >= 85 -> scheme.onErrorContainer
            safeCpu >= 65 -> scheme.onSecondaryContainer
            else -> scheme.onPrimaryContainer
        },
        animationSpec = tween(220),
        label = "cpuBadgeFg"
    )

    val gpuAccent by animateColorAsState(
        targetValue = when {
            safeGpu >= 85 -> scheme.error
            safeGpu >= 65 -> scheme.secondary
            else -> scheme.tertiary
        },
        animationSpec = tween(220),
        label = "gpuLoadAccent"
    )
    val gpuBadgeBg by animateColorAsState(
        targetValue = when {
            safeGpu >= 85 -> scheme.errorContainer
            safeGpu >= 65 -> scheme.secondaryContainer
            else -> scheme.tertiaryContainer
        },
        animationSpec = tween(220),
        label = "gpuBadgeBg"
    )
    val gpuBadgeFg by animateColorAsState(
        targetValue = when {
            safeGpu >= 85 -> scheme.onErrorContainer
            safeGpu >= 65 -> scheme.onSecondaryContainer
            else -> scheme.onTertiaryContainer
        },
        animationSpec = tween(220),
        label = "gpuBadgeFg"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainer
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            val stacked = maxWidth < 240.dp
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleGaugeCard(
                        label = "CPU",
                        icon = Icons.Rounded.Memory,
                        percent = safeCpu,
                        accentColor = cpuAccent,
                        badgeBg = cpuBadgeBg,
                        badgeFg = cpuBadgeFg,
                        valueSize = 19.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                    )
                    ConsoleGaugeCard(
                        label = "GPU",
                        icon = Icons.Rounded.DeveloperBoard,
                        percent = safeGpu,
                        accentColor = gpuAccent,
                        badgeBg = gpuBadgeBg,
                        badgeFg = gpuBadgeFg,
                        valueSize = 19.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConsoleGaugeCard(
                        label = "CPU",
                        icon = Icons.Rounded.Memory,
                        percent = safeCpu,
                        accentColor = cpuAccent,
                        badgeBg = cpuBadgeBg,
                        badgeFg = cpuBadgeFg,
                        valueSize = 20.sp,
                        modifier = Modifier
                            .weight(1f)
                            .height(118.dp)
                    )
                    ConsoleGaugeCard(
                        label = "GPU",
                        icon = Icons.Rounded.DeveloperBoard,
                        percent = safeGpu,
                        accentColor = gpuAccent,
                        badgeBg = gpuBadgeBg,
                        badgeFg = gpuBadgeFg,
                        valueSize = 20.sp,
                        modifier = Modifier
                            .weight(1f)
                            .height(118.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsoleGaugeCard(
    label: String,
    icon: ImageVector,
    percent: Int,
    accentColor: Color,
    badgeBg: Color,
    badgeFg: Color,
    valueSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val animatedFrac by animateFloatAsState(
        targetValue = (percent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 300f),
        label = "consoleGaugeFrac"
    )
    val trackColor = scheme.onSurface.copy(alpha = 0.14f)
    val innerDiscBase = scheme.surfaceContainer
    val innerDiscTint = accentColor.copy(alpha = 0.10f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = scheme.surfaceContainerHighest
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(86.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val minSide = minOf(size.width, size.height)
                    val strokeW = (minSide * 0.075f).coerceIn(5.5.dp.toPx(), 7.dp.toPx())
                    val arcRadius = (minSide / 2f) - strokeW / 2f - 1.dp.toPx()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val center = Offset(cx, cy)

                    val discRadius = (arcRadius - strokeW * 0.5f - 1.5.dp.toPx()).coerceAtLeast(16.dp.toPx())
                    drawCircle(
                        color = innerDiscBase,
                        radius = discRadius,
                        center = center
                    )
                    drawCircle(
                        color = innerDiscTint,
                        radius = discRadius,
                        center = center
                    )

                    val startAngle = 135f
                    val totalSweep = 270f
                    val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
                    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                    drawArc(
                        color = trackColor,
                        startAngle = startAngle,
                        sweepAngle = totalSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    val activeSweep = (animatedFrac * totalSweep).coerceAtLeast(0f)
                    if (activeSweep > 0.5f) {
                        drawArc(
                            color = accentColor,
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "$percent",
                        style = TextStyle(
                            fontSize = valueSize,
                            lineHeight = valueSize,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.8).sp,
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "%",
                        style = TextStyle(
                            fontSize = 9.5.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = accentColor,
                        modifier = Modifier.padding(start = 1.dp, bottom = 2.5.dp),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .padding(horizontal = 7.dp, vertical = 2.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = label,
                        style = TextStyle(
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = badgeFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}