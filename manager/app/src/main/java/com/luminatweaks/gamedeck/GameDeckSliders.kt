@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun DeckSlidersCard(
    brightnessPercent: Int,
    volumePercent: Int,
    volumeMuted: Boolean,
    onBrightnessChanged: (Int, Boolean) -> Unit,
    onVolumeChanged: (Int, Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onDragStateChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    cornerRadiusDp: Int = 22,
    compact: Boolean = true,
    interactive: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val brightnessIcon = when {
        brightnessPercent >= 70 -> Icons.Rounded.BrightnessHigh
        brightnessPercent >= 35 -> Icons.Rounded.BrightnessMedium
        else -> Icons.Rounded.BrightnessLow
    }
    val volumeIcon = when {
        volumeMuted || volumePercent == 0 -> Icons.Rounded.VolumeOff
        volumePercent < 45 -> Icons.Rounded.VolumeDown
        else -> Icons.Rounded.VolumeUp
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = scheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            ExpressivePillSlider(
                icon = brightnessIcon,
                title = deckLabel("Kecerahan", "Brightness"),
                percent = brightnessPercent,
                minPercent = 5,
                muted = false,
                activeColor = scheme.primary,
                onActiveColor = scheme.onPrimary,
                trackColor = scheme.surfaceContainerHighest,
                onTrackColor = scheme.onSurfaceVariant,
                interactive = interactive,
                compact = compact,
                onDragStateChanged = onDragStateChanged,
                onBadgeClick = { cur ->
                    val next = when {
                        cur < 30 -> 30
                        cur < 70 -> 70
                        cur < 100 -> 100
                        else -> 30
                    }
                    onBrightnessChanged(next, true)
                },
                onPercentChange = onBrightnessChanged
            )

            ExpressivePillSlider(
                icon = volumeIcon,
                title = deckLabel("Volume", "Volume"),
                percent = if (volumeMuted) 0 else volumePercent,
                minPercent = 0,
                muted = volumeMuted,
                activeColor = scheme.secondaryContainer,
                onActiveColor = scheme.onSecondaryContainer,
                trackColor = scheme.surfaceContainerHighest,
                onTrackColor = scheme.onSurfaceVariant,
                interactive = interactive,
                compact = compact,
                onDragStateChanged = onDragStateChanged,
                onIconClick = onToggleMute,
                onPercentChange = onVolumeChanged
            )
        }
    }
}

@Composable
internal fun DeckSlidersPreview(
    state: GameDeckUiState,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        DeckSlidersCard(
            brightnessPercent = state.brightnessPercent,
            volumePercent = state.volumePercent,
            volumeMuted = state.volumeMuted,
            onBrightnessChanged = { _, _ -> },
            onVolumeChanged = { _, _ -> },
            onToggleMute = {},
            cornerRadiusDp = state.cornerRadiusDp,
            compact = state.density == GameDeckDensity.COMPACT,
            interactive = false
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) {}
        )
    }
}

/**
 * Thick M3E rounded-pill fill slider with dual-layer clipped foreground rendering so the icon,
 * label, and tabular percentage remain crisp and high-contrast at every fill position.
 */
@Composable
private fun ExpressivePillSlider(
    icon: ImageVector,
    title: String,
    percent: Int,
    minPercent: Int,
    muted: Boolean,
    activeColor: Color,
    onActiveColor: Color,
    trackColor: Color,
    onTrackColor: Color,
    interactive: Boolean,
    compact: Boolean,
    onDragStateChanged: (Boolean) -> Unit = {},
    onIconClick: (() -> Unit)? = null,
    onBadgeClick: ((Int) -> Unit)? = null,
    onPercentChange: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val leftHotspotPx = with(density) { 42.dp.toPx() }
    val rightHotspotPx = with(density) { 58.dp.toPx() }
    var dragging by remember { mutableStateOf(false) }
    var localPct by remember { mutableIntStateOf(percent.coerceIn(minPercent, 100)) }
    val currentOnPercentChange by rememberUpdatedState(onPercentChange)
    val currentOnDragStateChanged by rememberUpdatedState(onDragStateChanged)
    val currentOnIconClick by rememberUpdatedState(onIconClick)
    val currentOnBadgeClick by rememberUpdatedState(onBadgeClick)

    LaunchedEffect(percent, dragging) {
        if (!dragging) {
            localPct = percent.coerceIn(minPercent, 100)
        }
    }

    val rawFrac = if (muted) 0f else (localPct / 100f).coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = rawFrac,
        animationSpec = if (dragging) snap() else tween(180, easing = DeckMotion.EmphasizedDecelerate),
        label = "pillSliderFrac"
    )
    val valueText = if (muted) deckLabel("Mati", "Mute") else "$localPct%"
    val sliderDesc = "$title $valueText"
    val barHeight = if (compact) 40.dp else 44.dp

    fun updateFromFraction(frac: Float, finished: Boolean) {
        val next = (frac * 100f).roundToInt().coerceIn(minPercent, 100)
        if (next != localPct) {
            if (next == minPercent || next == 100 || next / 10 != localPct / 10) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            localPct = next
            currentOnPercentChange(next, finished)
        } else if (finished) {
            currentOnPercentChange(localPct, true)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .semantics {
                role = Role.Button
                contentDescription = sliderDesc
            }
            .clip(CircleShape)
            .background(trackColor)
            .then(
                if (interactive) {
                    Modifier.pointerInput(minPercent, leftHotspotPx, rightHotspotPx) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val downX = down.position.x
                            val downY = down.position.y
                            val widthPx = size.width.toFloat().coerceAtLeast(1f)
                            val inLeftZone = currentOnIconClick != null && downX <= leftHotspotPx
                            val inRightZone = currentOnBadgeClick != null && downX >= (widthPx - rightHotspotPx)
                            var movedBeyondSlop = !(inLeftZone || inRightZone)
                            dragging = true
                            currentOnDragStateChanged(true)
                            try {
                                if (movedBeyondSlop) {
                                    updateFromFraction((downX / widthPx).coerceIn(0f, 1f), false)
                                }
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    if (!movedBeyondSlop) {
                                        val dx = abs(change.position.x - downX)
                                        val dy = abs(change.position.y - downY)
                                        if (dx > slop || dy > slop) {
                                            movedBeyondSlop = true
                                        }
                                    }
                                    if (movedBeyondSlop) {
                                        updateFromFraction((change.position.x / widthPx).coerceIn(0f, 1f), false)
                                    }
                                }
                                if (!movedBeyondSlop) {
                                    if (inLeftZone) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnIconClick?.invoke()
                                    } else if (inRightZone) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnBadgeClick?.invoke(localPct)
                                    } else {
                                        updateFromFraction((downX / widthPx).coerceIn(0f, 1f), true)
                                    }
                                } else {
                                    currentOnPercentChange(localPct, true)
                                }
                            } finally {
                                dragging = false
                                currentOnDragStateChanged(false)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // Active pill fill
        if (animatedFrac > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFrac)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(activeColor)
            )
        }

        // Base content layer (high contrast on track)
        PillSliderContentRow(
            icon = icon,
            title = title,
            valueText = valueText,
            contentColor = onTrackColor,
            modifier = Modifier.fillMaxSize()
        )

        // Clipped active content layer (high contrast on fill)
        if (animatedFrac > 0.01f) {
            PillSliderContentRow(
                icon = icon,
                title = title,
                valueText = valueText,
                contentColor = onActiveColor,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(right = size.width * animatedFrac) {
                            this@drawWithContent.drawContent()
                        }
                    }
            )
        }
    }
}

@Composable
private fun PillSliderContentRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
