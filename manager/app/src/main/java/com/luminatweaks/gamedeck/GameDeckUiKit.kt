package com.luminatweaks.gamedeck

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import kotlin.math.abs
import kotlin.math.round

internal object DeckMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
}

internal fun deckGroupedShape(
    index: Int,
    count: Int,
    outer: Dp,
    inner: Dp = 6.dp
): Shape = when {
    count <= 1 -> RoundedCornerShape(outer)
    index <= 0 -> RoundedCornerShape(
        topStart = outer,
        topEnd = outer,
        bottomStart = inner,
        bottomEnd = inner
    )
    index >= count - 1 -> RoundedCornerShape(
        topStart = inner,
        topEnd = inner,
        bottomStart = outer,
        bottomEnd = outer
    )
    else -> RoundedCornerShape(inner)
}

internal fun deckText(
    size: TextUnit,
    weight: FontWeight = FontWeight.SemiBold,
    tnum: Boolean = false,
    letterSpacing: TextUnit = TextUnit.Unspecified
): TextStyle = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = if (tnum) "tnum" else null,
    letterSpacing = letterSpacing,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

@Composable
internal fun DeckSubpageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val backSrc = remember { MutableInteractionSource() }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .then(pressScale(backSrc, 0.90f))
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh)
                .clickable(interactionSource = backSrc, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBack()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = deckLabel("Kembali", "Back"),
                tint = scheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }

        Text(
            text = title,
            style = deckText(13.5.sp, FontWeight.Bold),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        trailing()
    }
}

@Composable
internal fun DeckSectionLabel(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = deckText(11.sp, FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(start = 4.dp)
    )
}

@Suppress("DEPRECATION")
@Composable
internal fun DeckExpressiveSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    steps: Int = 0,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    hapticDetentStep: Float? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var lastBucket by remember { mutableIntStateOf(Int.MIN_VALUE) }
    val clampedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)

    fun fireDetentIfChanged(raw: Float) {
        val bucket = when {
            steps > 0 -> {
                val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
                round(((raw - valueRange.start) / span) * (steps + 1)).toInt()
            }
            hapticDetentStep != null && hapticDetentStep > 0f -> {
                round((raw - valueRange.start) / hapticDetentStep).toInt()
            }
            else -> return
        }
        if (bucket != lastBucket) {
            lastBucket = bucket
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Box(
        modifier = modifier.pointerInput(enabled, valueRange, steps) {
            if (!enabled) return@pointerInput
            val touchSlop = 10.dp.toPx()
            val edgeInset = 10.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val usable = (size.width - edgeInset * 2f).coerceAtLeast(1f)
                val ratio = ((down.position.x - edgeInset) / usable).coerceIn(0f, 1f)
                val span = valueRange.endInclusive - valueRange.start
                val raw = valueRange.start + ratio * span
                val snapped = if (steps > 0) {
                    val stepSize = span / (steps + 1)
                    valueRange.start + round((raw - valueRange.start) / stepSize) * stepSize
                } else {
                    raw
                }.coerceIn(valueRange.start, valueRange.endInclusive)

                var moved = false
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (!moved && abs(change.position.x - down.position.x) < touchSlop) {
                            fireDetentIfChanged(snapped)
                            onValueChange(snapped)
                            onValueChangeFinished()
                        }
                        break
                    }
                    if ((change.position - down.position).getDistance() > touchSlop) {
                        moved = true
                    }
                }
            }
        }
    ) {
        Slider(
            value = clampedValue,
            onValueChange = { next ->
                val bounded = next.coerceIn(valueRange.start, valueRange.endInclusive)
                fireDetentIfChanged(bounded)
                onValueChange(bounded)
            },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = scheme.surfaceContainerHighest,
                activeTickColor = scheme.onPrimary.copy(alpha = 0.5f),
                inactiveTickColor = scheme.onSurfaceVariant.copy(alpha = 0.35f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DeckConnectedSelector(
    labels: List<String>,
    selectedIndex: Int,
    enabledList: List<Boolean> = List(labels.size) { true },
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 34.dp,
    fontSize: TextUnit = 10.5.sp
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        labels.forEachIndexed { index, label ->
            val checked = index == selectedIndex
            val enabled = enabledList.getOrElse(index) { true }
            val shapes = when {
                labels.size == 1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it && enabled) onSelect(index) },
                enabled = enabled,
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primary,
                    checkedContentColor = scheme.onPrimary,
                    disabledContainerColor = scheme.surfaceContainerHigh.copy(alpha = 0.45f),
                    disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.38f)
                ),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = deckText(fontSize, if (checked) FontWeight.Bold else FontWeight.SemiBold, tnum = true),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun DeckToggleRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val badgeBg by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHigh,
        label = "deckToggleBadgeBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
        label = "deckToggleBadgeFg"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = scheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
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
                    style = deckText(11.5.sp, FontWeight.Bold),
                    color = if (enabled) scheme.onSurface else scheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = deckText(9.5.sp, FontWeight.Medium),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.size(2.dp))

            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                },
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (checked) scheme.primary else scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }
    }
}
