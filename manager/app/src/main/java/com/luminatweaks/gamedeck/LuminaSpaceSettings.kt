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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.component.pressScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

private enum class SpaceSettingsCategory(
    val label: String,
    val icon: ImageVector
) {
    AUDIO("Audio & Musik", Icons.Rounded.GraphicEq),
    DISPLAY("Tampilan", Icons.Rounded.Palette),
    SYSTEM("Game & Sistem", Icons.Rounded.SportsEsports),
    ABOUT("Tentang", Icons.Rounded.Info)
}

@Composable
internal fun LuminaSpaceSettingsScreen(
    soundEnabled: Boolean,
    themeVolume: Float,
    autoDuckEnabled: Boolean,
    deviceModel: String,
    socModel: String,
    managerVersion: String,
    accentColor: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onToggleSound: () -> Unit,
    onThemeVolumeChange: (Float) -> Unit,
    onToggleAutoDuck: () -> Unit,
    onCategoryClick: () -> Unit,
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(SpaceSettingsCategory.AUDIO) }
    val scrollStates = remember { SpaceSettingsCategory.entries.associateWith { ScrollState(0) } }
    val activeScrollState = scrollStates.getValue(selectedCategory)
    val headerHazeState = remember { HazeState() }
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)
    val surfaceBase = Color(0xFF070B12)

    val scrollProgress by remember(activeScrollState) {
        derivedStateOf { (activeScrollState.value / 68f).coerceIn(0f, 1f) }
    }
    val headerBlurProgress by animateFloatAsState(
        targetValue = 0.54f + scrollProgress * 0.46f,
        animationSpec = tween(220),
        label = "spaceSettingsHeaderBlur"
    )
    val canScrollBottom by remember(activeScrollState) {
        derivedStateOf { activeScrollState.canScrollForward }
    }
    val bottomBlurProgress by animateFloatAsState(
        targetValue = if (canScrollBottom) 1f else 0f,
        animationSpec = tween(220),
        label = "spaceSettingsBottomBlur"
    )

    var placeholderIntroRocket by remember { mutableStateOf(true) }
    var placeholderAdaptiveTint by remember { mutableStateOf(true) }
    var placeholderAutoGameBar by remember { mutableStateOf(true) }
    var placeholderFocusDnd by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x6E050810))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = headerHazeState)
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(214.dp)
                    .fillMaxHeight()
                    .padding(top = 66.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SpaceSettingsCategory.entries.forEachIndexed { idx, cat ->
                    val selected = cat == selectedCategory
                    val shape = spaceVerticalConnectedShape(
                        index = idx,
                        count = SpaceSettingsCategory.entries.size,
                        outerRadius = 22.dp,
                        innerRadius = 7.dp
                    )
                    val accentTint by animateColorAsState(
                        targetValue = if (selected) accentColor.copy(alpha = 0.24f) else Color.Transparent,
                        animationSpec = tween(200),
                        label = "spaceSettingsCatTint"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) accentColor else palette.onSurface,
                        animationSpec = tween(200),
                        label = "spaceSettingsCatFg"
                    )
                    val source = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(pressScale(source, 0.96f))
                            .clip(shape)
                            .hazeEffect(
                                state = backdropHazeState,
                                style = HazeStyle(
                                    backgroundColor = Color(0xFF0C111B),
                                    tints = listOf(
                                        HazeTint(palette.panelHigh.copy(alpha = 0.48f)),
                                        HazeTint(accentTint)
                                    ),
                                    blurRadius = 11.dp,
                                    noiseFactor = 0.012f
                                )
                            )
                            .clickable(
                                interactionSource = source,
                                indication = null
                            ) {
                                if (selectedCategory != cat) {
                                    selectedCategory = cat
                                    onCategoryClick()
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = selectedCategory,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(110)) },
                label = "spaceSettingsPane"
            ) { category ->
                val paneScroll = scrollStates.getValue(category)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(paneScroll)
                        .padding(top = 66.dp, bottom = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when (category) {
                        SpaceSettingsCategory.AUDIO -> {
                            SpaceSettingsSwitchCard(
                                icon = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                title = "Efek Suara UI",
                                subtitle = "Suara klik, geser ikon, panel, & lepas landas roket",
                                checked = soundEnabled,
                                shape = spaceVerticalConnectedShape(0, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                onAccent = onAccent,
                                palette = palette,
                                backdropHazeState = backdropHazeState,
                                onCheckedChange = { onToggleSound() }
                            )
                            SpaceSettingsSliderCard(
                                icon = Icons.Rounded.MusicNote,
                                title = "Musik Utama (Tema Space)",
                                subtitle = "Atmosfer musik ruang angkasa saat berada di beranda",
                                value = themeVolume,
                                shape = spaceVerticalConnectedShape(1, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                palette = palette,
                                backdropHazeState = backdropHazeState,
                                onValueChange = onThemeVolumeChange
                            )
                            SpaceSettingsSwitchCard(
                                icon = Icons.Rounded.LibraryMusic,
                                title = "Jeda Otomatis Musik Pihak ke-3",
                                subtitle = "Hentikan musik utama saat Spotify, YT Music, atau media lain berputar",
                                checked = autoDuckEnabled,
                                shape = spaceVerticalConnectedShape(2, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                onAccent = onAccent,
                                palette = palette,
                                backdropHazeState = backdropHazeState,
                                onCheckedChange = { onToggleAutoDuck() }
                            )
                        }

                        SpaceSettingsCategory.DISPLAY -> {
                            SpaceSettingsSwitchCard(
                                icon = Icons.Rounded.RocketLaunch,
                                title = "Animasi Intro Roket",
                                subtitle = "Tampilkan peluncuran roket & sambutan saat membuka Lumina Space",
                                checked = placeholderIntroRocket,
                                badge = "Pratinjau",
                                shape = spaceVerticalConnectedShape(0, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                onAccent = onAccent,
                                palette = palette,
                                backdropHazeState = backdropHazeState,
                                onCheckedChange = {
                                    placeholderIntroRocket = it
                                    onCategoryClick()
                                }
                            )
                            SpaceSettingsSwitchCard(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Warna Aksen Adaptif Ikon",
                                subtitle = "Selaraskan nuansa latar dengan warna dominan game terpilih",
                                checked = placeholderAdaptiveTint,
                                badge = "Pratinjau",
                                shape = spaceVerticalConnectedShape(1, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                onAccent = onAccent,
                                palette = palette,
                                backdropHazeState = backdropHazeState,
                                onCheckedChange = {
                                    placeholderAdaptiveTint = it
                                    onCategoryClick()
                                }
                            )
                            SpaceSettingsInfoCard(
                                icon = Icons.Rounded.BlurOn,
                                title = "Gaya Latar MD3E",
                                subtitle = "Diffused Blur + Bokeh Geometris",
                                trailingLabel = "Aktif",
                                shape = spaceVerticalConnectedShape(2, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                palette = palette,
                                backdropHazeState = backdropHazeState
                            )
                        }

                        SpaceSettingsCategory.SYSTEM -> {
                            SpaceSettingsSwitchCard(
                                icon = Icons.Rounded.SportsEsports,
                                title = "Tampilkan Game Bar Otomatis",
                                subtitle = "Munculkan panel samping saat meluncurkan game dari Deck",
                                checked = placeholderAutoGameBar,
                                badge = "Segera",
                                shape = spaceVerticalConnectedShape(0, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                onAccent = onAccent,
                                palette = palette,
                                backdropHazeState = backdropHazeState,
                                onCheckedChange = {
                                    placeholderAutoGameBar = it
                                    onCategoryClick()
                                }
                            )
                            SpaceSettingsSwitchCard(
                                icon = Icons.Rounded.NotificationsOff,
                                title = "Mode Fokus (DND)",
                                subtitle = "Redam notifikasi mengambang selama sesi bermain",
                                checked = placeholderFocusDnd,
                                badge = "Segera",
                                shape = spaceVerticalConnectedShape(1, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                onAccent = onAccent,
                                palette = palette,
                                backdropHazeState = backdropHazeState,
                                onCheckedChange = {
                                    placeholderFocusDnd = it
                                    onCategoryClick()
                                }
                            )
                            SpaceSettingsInfoCard(
                                icon = Icons.Rounded.Tune,
                                title = "Sinkronisasi Daemon",
                                subtitle = "Hubungkan konfigurasi per-app langsung ke luminad",
                                trailingLabel = "Segera",
                                shape = spaceVerticalConnectedShape(2, 3, 24.dp, 8.dp),
                                accentColor = accentColor,
                                palette = palette,
                                backdropHazeState = backdropHazeState
                            )
                        }

                        SpaceSettingsCategory.ABOUT -> {
                            SpaceSettingsInfoCard(
                                icon = Icons.Rounded.RocketLaunch,
                                title = "Lumina Space",
                                subtitle = "Console Deck • Material 3 Expressive",
                                trailingLabel = managerVersion,
                                shape = spaceVerticalConnectedShape(0, 2, 24.dp, 8.dp),
                                accentColor = accentColor,
                                palette = palette,
                                backdropHazeState = backdropHazeState
                            )
                            SpaceSettingsInfoCard(
                                icon = Icons.Rounded.Info,
                                title = deviceModel,
                                subtitle = "$socModel • Apache 2.0 by kimal",
                                trailingLabel = "Astaroth",
                                shape = spaceVerticalConnectedShape(1, 2, 24.dp, 8.dp),
                                accentColor = accentColor,
                                palette = palette,
                                backdropHazeState = backdropHazeState
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .hazeEffect(
                    state = headerHazeState,
                    style = HazeStyle(
                        backgroundColor = surfaceBase,
                        tints = listOf(
                            HazeTint(surfaceBase.copy(alpha = 0.44f * headerBlurProgress))
                        ),
                        blurRadius = (20f * headerBlurProgress).dp,
                        noiseFactor = 0f
                    )
                ) {
                    progressive = HazeProgressive.verticalGradient(
                        startIntensity = 1f,
                        endIntensity = 0f
                    )
                }
                .background(
                    Brush.verticalGradient(
                        0.0f to surfaceBase.copy(alpha = 0.76f * headerBlurProgress),
                        0.68f to surfaceBase.copy(alpha = 0.36f * headerBlurProgress),
                        1.0f to Color.Transparent
                    )
                )
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpaceTonalIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    containerColor = palette.panelHigh.copy(alpha = 0.72f),
                    contentColor = palette.onSurface,
                    size = 38.dp,
                    iconSize = 19.dp,
                    onClick = onBack
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pengaturan Lumina Space",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "Konfigurasi audio, antarmuka, & ruang game",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (bottomBlurProgress > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.BottomCenter)
                    .hazeEffect(
                        state = headerHazeState,
                        style = HazeStyle(
                            backgroundColor = surfaceBase,
                            tints = listOf(
                                HazeTint(surfaceBase.copy(alpha = 0.34f * bottomBlurProgress))
                            ),
                            blurRadius = (12f * bottomBlurProgress).dp,
                            noiseFactor = 0f
                        )
                    ) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 0f,
                            endIntensity = 1f
                        )
                    }
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            1.0f to surfaceBase.copy(alpha = 0.56f * bottomBlurProgress)
                        )
                    )
            )
        }
    }
}

@Composable
private fun SpaceSettingsSwitchCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    accentColor: Color,
    onAccent: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    badge: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(source, 0.98f))
            .clip(shape)
            .hazeEffect(
                state = backdropHazeState,
                style = HazeStyle(
                    backgroundColor = Color(0xFF0C111B),
                    tints = listOf(HazeTint(palette.panelHigh.copy(alpha = 0.48f))),
                    blurRadius = 11.dp,
                    noiseFactor = 0.012f
                )
            )
            .clickable(
                interactionSource = source,
                indication = null
            ) { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (checked) accentColor.copy(alpha = 0.22f) else palette.panel),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accentColor else palette.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badge != null) {
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = onAccent,
                    checkedTrackColor = accentColor,
                    uncheckedThumbColor = palette.onSurfaceVariant,
                    uncheckedTrackColor = palette.panel
                )
            )
        }
    }
}

@Composable
private fun SpaceSettingsSliderCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    value: Float,
    shape: Shape,
    accentColor: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val pct = (value * 100f).roundToInt().coerceIn(0, 100)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .hazeEffect(
                state = backdropHazeState,
                style = HazeStyle(
                    backgroundColor = Color(0xFF0C111B),
                    tints = listOf(HazeTint(palette.panelHigh.copy(alpha = 0.48f))),
                    blurRadius = 11.dp,
                    noiseFactor = 0.012f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(accentColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (pct == 0) "Mati" else "$pct%",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Slider(
                value = value,
                onValueChange = { raw ->
                    val nextPct = (raw * 100f).roundToInt()
                    if (nextPct != pct && nextPct % 10 == 0) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onValueChange(raw)
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = palette.panel
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SpaceSettingsInfoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingLabel: String,
    shape: Shape,
    accentColor: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .hazeEffect(
                state = backdropHazeState,
                style = HazeStyle(
                    backgroundColor = Color(0xFF0C111B),
                    tints = listOf(HazeTint(palette.panelHigh.copy(alpha = 0.48f))),
                    blurRadius = 11.dp,
                    noiseFactor = 0.012f
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accentColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = palette.panel
            ) {
                Text(
                    text = trailingLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                )
            }
        }
    }
}
