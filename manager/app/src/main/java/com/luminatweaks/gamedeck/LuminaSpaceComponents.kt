/*
 * Copyright (C) 2026 kimal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private enum class MusicHubTab(
    val label: String,
    val icon: ImageVector
) {
    PRIMARY("Utama", Icons.Rounded.GraphicEq),
    THIRD_PARTY("Pihak ke-3", Icons.Rounded.LibraryMusic)
}

@Composable
internal fun SpaceTopBar(
    telemetry: SpaceTelemetry,
    mediaInfo: LiveMediaInfo,
    musicPopupOpen: Boolean,
    accentColor: Color,
    soundEnabled: Boolean,
    themeVolume: Float,
    palette: SpacePalette,
    onToggleMusicPopup: () -> Unit,
    onOpenSpaceSettings: () -> Unit,
    onExit: () -> Unit
) {
    val hasMedia = mediaInfo.title.isNotEmpty() || mediaInfo.isPlaying
    val audioActive = soundEnabled || themeVolume > 0.01f || hasMedia
    val artBitmap = remember(mediaInfo.albumArt) {
        mediaInfo.albumArt?.takeIf { !it.isRecycled }?.asImageBitmap()
    }
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Lumina Space",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.5).sp
            ),
            fontWeight = FontWeight.Black,
            color = palette.onSurface,
            maxLines = 1
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = telemetry.timeText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.onSurface,
                    maxLines = 1
                )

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
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.onSurface.copy(alpha = 0.88f),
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
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val musicSource = remember { MutableInteractionSource() }
                val musicShape = spaceConnectedShape(0, 3, outerRadius = 18.dp, innerRadius = 6.dp)
                val musicBg by animateColorAsState(
                    targetValue = when {
                        musicPopupOpen -> accentColor
                        hasMedia || audioActive -> accentColor.copy(alpha = 0.24f)
                        else -> palette.panelHigh
                    },
                    animationSpec = tween(200),
                    label = "topMusicBtnBg"
                )
                val musicFg by animateColorAsState(
                    targetValue = when {
                        musicPopupOpen -> onAccent
                        hasMedia || audioActive -> accentColor
                        else -> palette.onSurfaceVariant
                    },
                    animationSpec = tween(200),
                    label = "topMusicBtnFg"
                )

                Surface(
                    modifier = Modifier
                        .height(36.dp)
                        .then(pressScale(musicSource, 0.90f))
                        .clip(musicShape)
                        .clickable(
                            interactionSource = musicSource,
                            indication = null,
                            onClick = onToggleMusicPopup
                        ),
                    shape = musicShape,
                    color = musicBg
                ) {
                    Row(
                        modifier = Modifier.padding(
                            start = if (artBitmap != null && hasMedia) 5.dp else 11.dp,
                            end = 11.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (artBitmap != null && hasMedia && !musicPopupOpen) {
                            Image(
                                bitmap = artBitmap,
                                contentDescription = mediaInfo.title,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(11.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = if (hasMedia) Icons.Rounded.MusicNote else Icons.Rounded.GraphicEq,
                                contentDescription = "Musik",
                                tint = musicFg,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (hasMedia && mediaInfo.title.isNotEmpty()) {
                                mediaInfo.title
                            } else {
                                "Musik"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (musicPopupOpen) onAccent else palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 86.dp)
                        )
                    }
                }

                SpaceConnectedIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Pengaturan Lumina Space",
                    shape = spaceConnectedShape(1, 3, outerRadius = 18.dp, innerRadius = 6.dp),
                    containerColor = palette.panelHigh,
                    contentColor = palette.onSurface,
                    onClick = onOpenSpaceSettings
                )

                SpaceConnectedIconButton(
                    icon = Icons.Rounded.PowerSettingsNew,
                    contentDescription = "Keluar",
                    shape = spaceConnectedShape(2, 3, outerRadius = 18.dp, innerRadius = 6.dp),
                    containerColor = palette.panelHigh,
                    contentColor = palette.onSurfaceVariant,
                    onClick = onExit
                )
            }
        }
    }
}

@Composable
internal fun SpaceMusicHubPopup(
    media: LiveMediaInfo,
    soundEnabled: Boolean,
    themeVolume: Float,
    autoDuckEnabled: Boolean,
    accentColor: Color,
    palette: SpacePalette,
    onToggleSound: () -> Unit,
    onThemeVolumeChange: (Float) -> Unit,
    onToggleAutoDuck: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val hasMedia = media.title.isNotEmpty() || media.isPlaying
    var selectedTab by remember {
        mutableStateOf(if (media.isPlaying) MusicHubTab.THIRD_PARTY else MusicHubTab.PRIMARY)
    }
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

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
    val pct = (themeVolume * 100f).roundToInt().coerceIn(0, 100)

    Surface(
        modifier = modifier
            .widthIn(min = 278.dp, max = 314.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        shape = RoundedCornerShape(24.dp),
        color = palette.panelHighest
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(palette.panel)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                MusicHubTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val bg by animateColorAsState(
                        targetValue = if (selected) accentColor else Color.Transparent,
                        animationSpec = tween(180),
                        label = "musicTabBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) onAccent else palette.onSurfaceVariant,
                        animationSpec = tween(180),
                        label = "musicTabFg"
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedTab = tab
                            }
                            .padding(vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = fg,
                            maxLines = 1
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                label = "musicHubTabBody"
            ) { tab ->
                when (tab) {
                    MusicHubTab.PRIMARY -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.panel)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Tema Lumina Space",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (pct == 0) "Mati" else "$pct%",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentColor
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Slider(
                                    value = themeVolume,
                                    onValueChange = { raw ->
                                        val nextPct = (raw * 100f).roundToInt()
                                        if (nextPct != pct && nextPct % 10 == 0) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onThemeVolumeChange(raw)
                                    },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = accentColor,
                                        activeTrackColor = accentColor,
                                        inactiveTrackColor = palette.panelHigh
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.panel)
                                    .clickable(onClick = onToggleSound)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                    contentDescription = null,
                                    tint = if (soundEnabled) accentColor else palette.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Efek Suara UI",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (soundEnabled) "Klik & transisi aktif" else "Nonaktif",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Switch(
                                    checked = soundEnabled,
                                    onCheckedChange = { onToggleSound() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onAccent,
                                        checkedTrackColor = accentColor,
                                        uncheckedThumbColor = palette.onSurfaceVariant,
                                        uncheckedTrackColor = palette.panelHigh
                                    )
                                )
                            }
                        }
                    }

                    MusicHubTab.THIRD_PARTY -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.panel
                            ) {
                                if (!hasMedia) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(palette.panelHigh),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LibraryMusic,
                                                contentDescription = null,
                                                tint = palette.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Tidak ada media aktif",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.onSurface
                                            )
                                            Text(
                                                text = "Putar Spotify, YT Music, atau pemutar lain",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    Column {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(RoundedCornerShape(12.dp))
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
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = media.title.ifEmpty { "Media" },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (media.artist.isNotEmpty()) {
                                                    Text(
                                                        text = media.artist,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SpaceTonalIconButton(
                                                icon = Icons.Rounded.SkipPrevious,
                                                contentDescription = "Sebelumnya",
                                                containerColor = palette.panelHigh,
                                                contentColor = palette.onSurfaceVariant,
                                                size = 32.dp,
                                                iconSize = 18.dp,
                                                onClick = onMediaPrevious
                                            )
                                            Spacer(modifier = Modifier.size(10.dp))
                                            SpaceTonalIconButton(
                                                icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = "Putar atau Jeda",
                                                containerColor = accentColor,
                                                contentColor = onAccent,
                                                size = 36.dp,
                                                iconSize = 20.dp,
                                                onClick = onMediaPlayPause
                                            )
                                            Spacer(modifier = Modifier.size(10.dp))
                                            SpaceTonalIconButton(
                                                icon = Icons.Rounded.SkipNext,
                                                contentDescription = "Berikutnya",
                                                containerColor = palette.panelHigh,
                                                contentColor = palette.onSurfaceVariant,
                                                size = 32.dp,
                                                iconSize = 18.dp,
                                                onClick = onMediaNext
                                            )
                                        }

                                        if (media.durationMs > 0L) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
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

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.panel)
                                    .clickable(onClick = onToggleAutoDuck)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Jeda tema otomatis",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Senyapkan tema saat musik luar diputar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = autoDuckEnabled,
                                    onCheckedChange = { onToggleAutoDuck() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onAccent,
                                        checkedTrackColor = accentColor,
                                        uncheckedThumbColor = palette.onSurfaceVariant,
                                        uncheckedTrackColor = palette.panelHigh
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceConnectedIconButton(
    icon: ImageVector,
    contentDescription: String,
    shape: Shape,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(220),
        label = "connectedIconBg"
    )
    val fg by animateColorAsState(
        targetValue = contentColor,
        animationSpec = tween(220),
        label = "connectedIconFg"
    )

    Surface(
        modifier = Modifier
            .size(width = 38.dp, height = 36.dp)
            .then(pressScale(interactionSource, 0.88f))
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        color = bg
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(17.dp)
            )
        }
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
    val pressed by interactionSource.collectIsPressedAsState()
    val morphCorner by animateDpAsState(
        targetValue = if (pressed) size * 0.28f else size * 0.50f,
        animationSpec = spring(
            dampingRatio = 0.50f,
            stiffness = 480f
        ),
        label = "tonalBtnMorph"
    )
    val buttonScale = pressScale(interactionSource, 0.88f)

    Surface(
        modifier = Modifier
            .size(size)
            .then(buttonScale)
            .clip(RoundedCornerShape(morphCorner))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(morphCorner),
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

internal fun spaceVerticalConnectedShape(
    index: Int,
    count: Int,
    outerRadius: Dp,
    innerRadius: Dp
): Shape {
    return when {
        count <= 1 -> RoundedCornerShape(outerRadius)
        index <= 0 -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = innerRadius,
            bottomEnd = innerRadius
        )
        index >= count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomStart = outerRadius,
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
        val strokeWidth = 2.4.dp.toPx()
        val halfStroke = strokeWidth / 2f
        val centerY = size.height / 2f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)
        val clamped = progress.coerceIn(0f, 1f)
        val activeEnd = halfStroke + usableWidth * clamped
        val waveLength = 10.dp.toPx()
        val amplitude = 1.7.dp.toPx()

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
