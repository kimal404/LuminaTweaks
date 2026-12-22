package com.luminatweaks.gamedeck

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun DeckSlidersCard(
    brightnessPercent: Int,
    volumePercent: Int,
    volumeMuted: Boolean,
    onBrightnessChanged: (Int, Boolean) -> Unit,
    onVolumeChanged: (Int) -> Unit,
    onToggleMute: () -> Unit,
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
                .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 4.dp)
        ) {
            DeckSliderRow(
                icon = brightnessIcon,
                title = "Kecerahan",
                percent = brightnessPercent,
                minPercent = 5,
                muted = false,
                interactive = interactive,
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

            DeckSliderRow(
                icon = volumeIcon,
                title = "Volume",
                percent = if (volumeMuted) 0 else volumePercent,
                minPercent = 0,
                muted = volumeMuted,
                interactive = interactive,
                onIconClick = onToggleMute,
                onPercentChange = { pct, _ -> onVolumeChanged(pct) }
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
            onVolumeChanged = {},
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

@Composable
private fun DeckSliderRow(
    icon: ImageVector,
    title: String,
    percent: Int,
    minPercent: Int,
    muted: Boolean,
    interactive: Boolean,
    onIconClick: (() -> Unit)? = null,
    onBadgeClick: ((Int) -> Unit)? = null,
    onPercentChange: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var dragging by remember { mutableStateOf(false) }
    var localPct by remember { mutableIntStateOf(percent.coerceIn(minPercent, 100)) }

    LaunchedEffect(percent, dragging) {
        if (!dragging) {
            localPct = percent.coerceIn(minPercent, 100)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .then(
                        if (interactive && onIconClick != null) {
                            Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onIconClick()
                            }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (muted) scheme.onSurfaceVariant else scheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = if (muted) scheme.surfaceContainerHigh else scheme.primaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (interactive && onBadgeClick != null) {
                            Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBadgeClick(localPct)
                            }
                        } else {
                            Modifier
                        }
                    )
            ) {
                Text(
                    text = if (muted) "Mati" else "$localPct%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (muted) scheme.onSurfaceVariant else scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                )
            }
        }

        Slider(
            value = localPct.toFloat(),
            onValueChange = { raw ->
                dragging = true
                val next = raw.roundToInt().coerceIn(minPercent, 100)
                if (next != localPct) {
                    if (next == minPercent || next == 100 || next / 10 != localPct / 10) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    localPct = next
                    onPercentChange(next, false)
                }
            },
            onValueChangeFinished = {
                dragging = false
                onPercentChange(localPct, true)
            },
            valueRange = 0f..100f,
            enabled = interactive,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary,
                inactiveTrackColor = scheme.secondaryContainer,
                disabledThumbColor = scheme.primary,
                disabledActiveTrackColor = scheme.primary,
                disabledInactiveTrackColor = scheme.secondaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
