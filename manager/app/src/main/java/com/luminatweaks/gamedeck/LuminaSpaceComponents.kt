package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
internal fun SpaceTopBar(
    telemetry: SpaceTelemetry,
    mediaInfo: LiveMediaInfo,
    accentColor: Color,
    soundEnabled: Boolean,
    palette: SpacePalette,
    onOpenLibrary: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onToggleSound: () -> Unit,
    onExit: () -> Unit
) {
    val hasMedia = mediaInfo.title.isNotEmpty() || mediaInfo.isPlaying

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Lumina Space",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 21.sp,
                lineHeight = 25.sp,
                letterSpacing = (-0.4).sp
            ),
            fontWeight = FontWeight.Black,
            color = palette.onSurface,
            maxLines = 1
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            AnimatedVisibility(
                visible = hasMedia,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.92f)
            ) {
                SpaceFloatingMediaPill(
                    media = mediaInfo,
                    accentColor = accentColor,
                    palette = palette,
                    onPlayPause = onMediaPlayPause,
                    onNext = onMediaNext
                )
            }

            SpaceTonalIconButton(
                icon = Icons.Rounded.Apps,
                contentDescription = "Library",
                containerColor = palette.panel,
                contentColor = palette.onSurface,
                size = 32.dp,
                iconSize = 16.dp,
                onClick = onOpenLibrary
            )

            SpaceTonalIconButton(
                icon = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                contentDescription = "Suara UI",
                containerColor = palette.panel,
                contentColor = if (soundEnabled) accentColor else palette.onSurfaceVariant,
                size = 32.dp,
                iconSize = 16.dp,
                onClick = onToggleSound
            )

            SpaceTonalIconButton(
                icon = Icons.Rounded.PowerSettingsNew,
                contentDescription = "Keluar",
                containerColor = palette.panel,
                contentColor = palette.onSurfaceVariant,
                size = 32.dp,
                iconSize = 16.dp,
                onClick = onExit
            )

            Row(
                modifier = Modifier.padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryStd,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${telemetry.batteryPct}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.onSurface,
                        maxLines = 1
                    )
                }

                if (telemetry.tempC > 0f) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeviceThermostat,
                            contentDescription = null,
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.0f°C", telemetry.tempC),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = telemetry.timeText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun SpaceFloatingMediaPill(
    media: LiveMediaInfo,
    accentColor: Color,
    palette: SpacePalette,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    var displayedPosMs by remember(media.positionMs, media.title) {
        mutableLongStateOf(media.positionMs)
    }

    LaunchedEffect(media.isPlaying, media.positionMs, media.durationMs) {
        displayedPosMs = media.positionMs
        if (media.isPlaying && media.durationMs > 0L) {
            while (isActive && displayedPosMs < media.durationMs) {
                delay(1000L)
                displayedPosMs = (displayedPosMs + 1000L).coerceAtMost(media.durationMs)
            }
        }
    }

    val progress = if (media.durationMs > 0L) {
        (displayedPosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val artBitmap = remember(media.albumArt) {
        media.albumArt?.takeIf { !it.isRecycled }?.asImageBitmap()
    }

    Surface(
        modifier = Modifier.widthIn(min = 148.dp, max = 212.dp),
        shape = RoundedCornerShape(16.dp),
        color = palette.panel
    ) {
        Column {
            Row(
                modifier = Modifier.padding(start = 5.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.panelHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (artBitmap != null) {
                        Image(
                            bitmap = artBitmap,
                            contentDescription = media.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Text(
                    text = media.title.ifEmpty { "Media" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                SpaceTonalIconButton(
                    icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Putar atau Jeda",
                    containerColor = accentColor.copy(alpha = 0.22f),
                    contentColor = accentColor,
                    size = 24.dp,
                    iconSize = 14.dp,
                    onClick = onPlayPause
                )

                SpaceTonalIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Berikutnya",
                    containerColor = Color.Transparent,
                    contentColor = palette.onSurfaceVariant,
                    size = 22.dp,
                    iconSize = 14.dp,
                    onClick = onNext
                )
            }

            if (media.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.8.dp)
                        .background(palette.panelHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpaceStatusChip(
    text: String,
    accentColor: Color,
    highlighted: Boolean,
    palette: SpacePalette
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) accentColor.copy(alpha = 0.22f) else Color(0x7A101622)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) accentColor else palette.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun SpaceTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    size: Dp,
    iconSize: Dp = 19.dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val buttonScale = pressScale(interactionSource, 0.9f)

    Surface(
        modifier = Modifier
            .size(size)
            .then(buttonScale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

internal fun spaceConnectedShape(
    index: Int,
    count: Int,
    outerRadius: Dp,
    innerRadius: Dp
): Shape {
    return when {
        count <= 1 -> RoundedCornerShape(outerRadius)
        index <= 0 -> RoundedCornerShape(
            topStart = outerRadius,
            bottomStart = outerRadius,
            topEnd = innerRadius,
            bottomEnd = innerRadius
        )
        index >= count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            bottomStart = innerRadius,
            topEnd = outerRadius,
            bottomEnd = outerRadius
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

@Composable
internal fun SpaceWavyThermalBar(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 2.2.dp.toPx()
        val halfStroke = strokeWidth / 2f
        val centerY = size.height / 2f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)
        val clamped = progress.coerceIn(0f, 1f)
        val activeEnd = halfStroke + usableWidth * clamped
        val waveLength = 10.dp.toPx()
        val amplitude = 1.6.dp.toPx()

        if (activeEnd < size.width - halfStroke) {
            val trackStart = (activeEnd + 3.dp.toPx()).coerceAtMost(size.width - halfStroke)
            drawLine(
                color = trackColor,
                start = Offset(trackStart, centerY),
                end = Offset(size.width - halfStroke, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        if (clamped > 0f) {
            val wavePath = Path()
            var x = halfStroke
            var isFirst = true
            while (x <= activeEnd) {
                val angle = ((x - halfStroke) / waveLength) * 2f * PI.toFloat()
                val y = centerY + sin(angle) * amplitude
                if (isFirst) {
                    wavePath.moveTo(x, y)
                    isFirst = false
                } else {
                    wavePath.lineTo(x, y)
                }
                x += 2f
            }
            val endAngle = ((activeEnd - halfStroke) / waveLength) * 2f * PI.toFloat()
            wavePath.lineTo(activeEnd, centerY + sin(endAngle) * amplitude)

            drawPath(
                path = wavePath,
                color = activeColor,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
