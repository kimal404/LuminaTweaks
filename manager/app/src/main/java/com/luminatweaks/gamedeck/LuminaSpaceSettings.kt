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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import java.util.Locale
import kotlin.math.roundToInt

private enum class AudioSubTab {
    OVERVIEW,
    SFX,
    BACKSOUND
}

private object SettingsPlaceholderShapes {
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
}

private data class SpaceRailCategoryMeta(
    val category: SpaceSettingsCategory,
    val titleId: String,
    val titleEn: String,
    val descId: String,
    val descEn: String,
    val icon: ImageVector,
    val tagsId: List<String>,
    val tagsEn: List<String>
)

private val SPACE_RAIL_CATEGORIES = listOf(
    SpaceRailCategoryMeta(
        category = SpaceSettingsCategory.AUDIO,
        titleId = "Audio & Suara",
        titleEn = "Audio & Sound",
        descId = "Backsound konsol, mixer volume & efek sentuhan",
        descEn = "Console backsound, volume mixer & touch SFX",
        icon = Icons.Rounded.GraphicEq,
        tagsId = emptyList(),
        tagsEn = emptyList()
    ),
    SpaceRailCategoryMeta(
        category = SpaceSettingsCategory.DISPLAY,
        titleId = "Layar & HUD",
        titleEn = "Display & HUD",
        descId = "Atur dekorasi 3D, aksen game, skala UI & isi Status Pill",
        descEn = "Configure 3D decor, game accent, UI scale & Status Pill",
        icon = Icons.Rounded.Layers,
        tagsId = emptyList(),
        tagsEn = emptyList()
    ),
    SpaceRailCategoryMeta(
        category = SpaceSettingsCategory.PERFORMANCE,
        titleId = "Performa & Daemon",
        titleEn = "Performance & Daemon",
        descId = "Kontrol strip telemetri & pantau kondisi daemon aktif",
        descEn = "Telemetry strip control & live daemon status monitor",
        icon = Icons.Rounded.Memory,
        tagsId = emptyList(),
        tagsEn = emptyList()
    ),
    SpaceRailCategoryMeta(
        category = SpaceSettingsCategory.DECK,
        titleId = "Panel Cepat",
        titleEn = "Quick Deck",
        descId = "Sinkronisasi Side Panel & Floating HUD saat meluncurkan game",
        descEn = "Side Panel & Floating HUD sync when launching games",
        icon = Icons.Rounded.Dashboard,
        tagsId = listOf("Side Panel", "Floating HUD", "Auto-Sync"),
        tagsEn = listOf("Side Panel", "Floating HUD", "Auto-Sync")
    ),
    SpaceRailCategoryMeta(
        category = SpaceSettingsCategory.SYSTEM,
        titleId = "Sistem & Sesi",
        titleEn = "System & Session",
        descId = "Perilaku layar aktif & kontrol sesi Lumina Space",
        descEn = "Keep-awake behavior & Lumina Space session controls",
        icon = Icons.Rounded.Tune,
        tagsId = emptyList(),
        tagsEn = emptyList()
    )
)

@Composable
internal fun SpaceSettingsView(
    selectedCategory: SpaceSettingsCategory,
    config: SpaceControlConfig,
    pillState: SpacePillMediaState,
    status: SpaceStatusSnapshot,
    telemetry: SpaceTelemetrySnapshot,
    backsoundPlaying: Boolean,
    systemVolumePercent: Int,
    compactWidth: Boolean,
    compactHeight: Boolean,
    onSelectCategory: (SpaceSettingsCategory) -> Unit,
    onConfigChange: (SpaceControlConfig) -> Unit,
    onPreviewSfx: (SpaceSfxEvent, SpaceControlConfig) -> Unit,
    onSubTabSwitch: () -> Unit,
    onToggleBacksound: () -> Unit,
    onNextBacksound: () -> Unit,
    onSelectBuiltInTrack: (Int) -> Unit,
    onPickCustomAudio: () -> Unit,
    onClearCustomAudio: () -> Unit,
    onSystemVolumeChange: (Int) -> Unit,
    onCloseSettings: () -> Unit,
    onExitSpace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = MaterialTheme.motionScheme
    val railTileSize = if (compactHeight) 44.dp else 48.dp
    val indicatorWidth = 4.dp
    val indicatorGap = 8.dp
    val railWidth = indicatorWidth + indicatorGap + railTileSize

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 16.dp else 22.dp)
    ) {
        Column(
            modifier = Modifier
                .width(railWidth)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(modifier = Modifier.padding(start = indicatorWidth + indicatorGap)) {
                RailUtilityTile(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = spaceLabel("Kembali ke Games", "Back to Games"),
                    size = railTileSize,
                    isError = false,
                    onClick = onCloseSettings
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.Start
            ) {
                SPACE_RAIL_CATEGORIES.forEach { meta ->
                    RailCategoryTile(
                        icon = meta.icon,
                        contentDescription = spaceLabel(meta.titleId, meta.titleEn),
                        selected = meta.category == selectedCategory,
                        tileSize = railTileSize,
                        indicatorWidth = indicatorWidth,
                        indicatorGap = indicatorGap,
                        onClick = { onSelectCategory(meta.category) }
                    )
                }
            }

            Box(modifier = Modifier.padding(start = indicatorWidth + indicatorGap)) {
                RailUtilityTile(
                    icon = Icons.Rounded.PowerSettingsNew,
                    contentDescription = spaceLabel("Keluar dari Space", "Exit Space"),
                    size = railTileSize,
                    isError = true,
                    onClick = onExitSpace
                )
            }
        }

        AnimatedContent(
            targetState = selectedCategory,
            transitionSpec = {
                fadeIn(motion.defaultEffectsSpec<Float>())
                    .togetherWith(fadeOut(motion.fastEffectsSpec<Float>()))
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = "luminaSettingsStage"
        ) { category ->
            val meta = remember(category) {
                SPACE_RAIL_CATEGORIES.first { it.category == category }
            }
            when (category) {
                SpaceSettingsCategory.AUDIO -> AudioBentoStage(
                    config = config,
                    pillState = pillState,
                    backsoundPlaying = backsoundPlaying,
                    systemVolumePercent = systemVolumePercent,
                    compactWidth = compactWidth,
                    onConfigChange = onConfigChange,
                    onPreviewSfx = onPreviewSfx,
                    onSubTabSwitch = onSubTabSwitch,
                    onToggleBacksound = onToggleBacksound,
                    onNextBacksound = onNextBacksound,
                    onSelectBuiltInTrack = onSelectBuiltInTrack,
                    onPickCustomAudio = onPickCustomAudio,
                    onClearCustomAudio = onClearCustomAudio,
                    onSystemVolumeChange = onSystemVolumeChange
                )

                SpaceSettingsCategory.DISPLAY -> DisplayBentoStage(
                    config = config,
                    status = status,
                    compactWidth = compactWidth,
                    onConfigChange = onConfigChange
                )

                SpaceSettingsCategory.PERFORMANCE -> PerformanceBentoStage(
                    config = config,
                    telemetry = telemetry,
                    compactWidth = compactWidth,
                    onConfigChange = onConfigChange
                )

                SpaceSettingsCategory.SYSTEM -> SystemBentoStage(
                    config = config,
                    compactWidth = compactWidth,
                    onConfigChange = onConfigChange,
                    onExitSpace = onExitSpace
                )

                SpaceSettingsCategory.DECK -> PlaceholderBentoStage(meta = meta)
            }
        }
    }
}

@Composable
private fun DisplayBentoStage(
    config: SpaceControlConfig,
    status: SpaceStatusSnapshot,
    compactWidth: Boolean,
    onConfigChange: (SpaceControlConfig) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val cardSurface = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsStageTitleRow(
            title = spaceLabel("Layar & HUD", "Display & HUD"),
            subtitle = spaceLabel("Animasi 3D · Aksen game · Status Pill", "3D decor · Game accent · Status Pill")
        )

        TwoColumnBentoLayout(
            compactWidth = compactWidth,
            leftWeight = 0.47f,
            rightWeight = 0.53f,
            leftContent = {
                BentoGroupLabel(spaceLabel("Skala Antarmuka", "Interface Scale"))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardSurface)
                        .padding(10.dp)
                ) {
                    UiScaleConnectedBar(
                        selected = config.uiScalePreset,
                        onSelect = { onConfigChange(config.copy(uiScalePreset = it)) }
                    )
                }

                BentoGroupLabel(spaceLabel("Visual & Animasi Latar", "Backdrop & Visuals"))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BentoToggleTile(
                        icon = Icons.Rounded.Layers,
                        title = spaceLabel("Dekorasi Latar 3D", "3D Background Decor"),
                        subtitle = spaceLabel("Ikon 3D mengambang parallax", "Floating 3D parallax tiles"),
                        checked = config.showBackgroundDecor,
                        surface = cardSurface,
                        shapeOverride = bentoStackShape(0, 2),
                        modifier = Modifier.fillMaxWidth(),
                        onToggle = { onConfigChange(config.copy(showBackgroundDecor = !config.showBackgroundDecor)) }
                    )
                    BentoToggleTile(
                        icon = Icons.Rounded.Palette,
                        title = spaceLabel("Glow Aksen Game", "Game Accent Glow"),
                        subtitle = spaceLabel("Warna latar ikut ikon game aktif", "Tint backdrop from active game"),
                        checked = config.useGameAccentGlow,
                        surface = cardSurface,
                        shapeOverride = bentoStackShape(1, 2),
                        modifier = Modifier.fillMaxWidth(),
                        onToggle = { onConfigChange(config.copy(useGameAccentGlow = !config.useGameAccentGlow)) }
                    )
                }
            },
            rightContent = {
                BentoGroupLabel(spaceLabel("Pratinjau Status Pill", "Status Pill Preview"))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardSurface)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.height(38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (config.showStatusPill) {
                            SpaceStatusReadout(status = status, config = config)
                        } else {
                            Text(
                                text = spaceLabel("Status Pill disembunyikan", "Status Pill hidden"),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }

                    BentoToggleTile(
                        icon = Icons.Rounded.Tune,
                        title = spaceLabel("Tampilkan Status Pill", "Show Status Pill"),
                        subtitle = spaceLabel("Kapsul status di pojok kanan atas", "Top-right status capsule"),
                        checked = config.showStatusPill,
                        surface = scheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.45f else 0.70f),
                        modifier = Modifier.fillMaxWidth(),
                        onToggle = { onConfigChange(config.copy(showStatusPill = !config.showStatusPill)) }
                    )
                }

                BentoGroupLabel(spaceLabel("Indikator Status Pill", "Status Pill Indicators"))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BentoCompactChipToggle(
                            icon = Icons.Rounded.Schedule,
                            label = spaceLabel("Jam", "Clock"),
                            checked = config.showClock,
                            enabled = config.showStatusPill,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f),
                            onToggle = { onConfigChange(config.copy(showClock = !config.showClock)) }
                        )
                        BentoCompactChipToggle(
                            icon = Icons.Rounded.Timer,
                            label = spaceLabel("Detik", "Seconds"),
                            checked = config.showSeconds,
                            enabled = config.showStatusPill && config.showClock,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f),
                            onToggle = { onConfigChange(config.copy(showSeconds = !config.showSeconds)) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BentoCompactChipToggle(
                            icon = Icons.Outlined.BatteryStd,
                            label = spaceLabel("Baterai", "Battery"),
                            checked = config.showBattery,
                            enabled = config.showStatusPill,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f),
                            onToggle = { onConfigChange(config.copy(showBattery = !config.showBattery)) }
                        )
                        BentoCompactChipToggle(
                            icon = Icons.Rounded.Wifi,
                            label = spaceLabel("Jaringan", "Network"),
                            checked = config.showNetwork,
                            enabled = config.showStatusPill,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f),
                            onToggle = { onConfigChange(config.copy(showNetwork = !config.showNetwork)) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BentoCompactChipToggle(
                            icon = Icons.Rounded.VolumeUp,
                            label = spaceLabel("Volume", "Volume"),
                            checked = config.showVolume,
                            enabled = config.showStatusPill,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f),
                            onToggle = { onConfigChange(config.copy(showVolume = !config.showVolume)) }
                        )
                        BentoCompactChipToggle(
                            icon = Icons.Rounded.NotificationsOff,
                            label = "DND",
                            checked = config.showDnd,
                            enabled = config.showStatusPill,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f),
                            onToggle = { onConfigChange(config.copy(showDnd = !config.showDnd)) }
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun PerformanceBentoStage(
    config: SpaceControlConfig,
    telemetry: SpaceTelemetrySnapshot,
    compactWidth: Boolean,
    onConfigChange: (SpaceControlConfig) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val cardSurface = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    val daemonAlive = telemetry.daemonPid != null

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsStageTitleRow(
            title = spaceLabel("Performa & Daemon", "Performance & Daemon"),
            subtitle = spaceLabel("Strip telemetri & pantauan status langsung", "Telemetry strip & live status monitor")
        )

        TwoColumnBentoLayout(
            compactWidth = compactWidth,
            leftWeight = 0.48f,
            rightWeight = 0.52f,
            leftContent = {
                BentoGroupLabel(spaceLabel("Tampilan Telemetri", "Telemetry Display"))
                BentoToggleTile(
                    icon = Icons.Rounded.Speed,
                    title = spaceLabel("Strip Telemetri Bawah", "Bottom Telemetry Strip"),
                    subtitle = spaceLabel(
                        "Tampilkan kartu daemon, suhu, profil & root",
                        "Show daemon, thermal, profile & root cards"
                    ),
                    checked = config.showTelemetryStrip,
                    surface = cardSurface,
                    modifier = Modifier.fillMaxWidth(),
                    onToggle = { onConfigChange(config.copy(showTelemetryStrip = !config.showTelemetryStrip)) }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardSurface)
                        .padding(14.dp)
                ) {
                    Text(
                        text = spaceLabel(
                            "Mematikan strip telemetri juga menghentikan polling background saat berada di halaman Games.",
                            "Turning off the telemetry strip also pauses background polling on the Games screen."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            },
            rightContent = {
                BentoGroupLabel(spaceLabel("Status Mesin Saat Ini", "Live Engine Status"))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BentoStatTile(
                            icon = Icons.Rounded.Memory,
                            label = "Daemon",
                            value = when {
                                !telemetry.isReady -> "..."
                                daemonAlive -> "ALIVE"
                                else -> "DEAD"
                            },
                            sub = telemetry.daemonPid?.let { "PID $it" } ?: spaceLabel("Tidak aktif", "Inactive"),
                            accent = if (telemetry.isReady && !daemonAlive) scheme.error else scheme.primary,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f)
                        )
                        BentoStatTile(
                            icon = Icons.Rounded.DeviceThermostat,
                            label = "Thermal",
                            value = telemetry.tempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--°C",
                            sub = spaceLabel("Suhu baterai", "Battery temp"),
                            accent = if ((telemetry.tempC ?: 0f) >= 44f) scheme.error else scheme.tertiary,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BentoStatTile(
                            icon = Icons.Rounded.Speed,
                            label = spaceLabel("Profil Aktif", "Active Profile"),
                            value = if (!telemetry.isReady) "..." else telemetry.activeProfile,
                            sub = "sys.lumina.profile",
                            accent = scheme.primary,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f)
                        )
                        BentoStatTile(
                            icon = Icons.Rounded.Security,
                            label = spaceLabel("Akses Root", "Root Access"),
                            value = when {
                                !telemetry.isReady -> "..."
                                telemetry.rootGranted -> spaceLabel("Aktif", "Granted")
                                else -> spaceLabel("Ditolak", "Denied")
                            },
                            sub = telemetry.rootProvider.ifBlank { "..." },
                            accent = if (telemetry.isReady && !telemetry.rootGranted) scheme.error else scheme.secondary,
                            surface = cardSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun SystemBentoStage(
    config: SpaceControlConfig,
    compactWidth: Boolean,
    onConfigChange: (SpaceControlConfig) -> Unit,
    onExitSpace: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val cardSurface = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    var launcherAliasOn by remember { mutableStateOf(isSpaceLauncherAliasEnabled(context)) }

    val pinInteraction = remember { MutableInteractionSource() }
    val pinPressed by pinInteraction.collectIsPressedAsState()
    val pinScale by animateFloatAsState(
        targetValue = if (pinPressed) 0.975f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "sysPinScale"
    )

    val exitInteraction = remember { MutableInteractionSource() }
    val exitPressed by exitInteraction.collectIsPressedAsState()
    val exitScale by animateFloatAsState(
        targetValue = if (exitPressed) 0.975f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "sysExitScale"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsStageTitleRow(
            title = spaceLabel("Sistem & Sesi", "System & Session"),
            subtitle = spaceLabel("Shortcut peluncur, layar & kontrol sesi", "Launcher shortcuts, display & session")
        )

        TwoColumnBentoLayout(
            compactWidth = compactWidth,
            leftWeight = 0.52f,
            rightWeight = 0.48f,
            leftContent = {
                BentoGroupLabel(spaceLabel("Shortcut Peluncur", "Launcher Shortcuts"))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = pinScale
                                scaleY = pinScale
                            }
                            .clip(bentoStackShape(0, 2))
                            .background(cardSurface)
                            .clickable(
                                interactionSource = pinInteraction,
                                indication = null,
                                onClick = { requestPinLuminaSpaceShortcut(context) }
                            )
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddToHomeScreen,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = spaceLabel("Tambah ke Layar Utama", "Pin to Home Screen"),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = spaceLabel("Buat ikon shortcut langsung ke Lumina Space", "Create direct Home Screen shortcut"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    BentoToggleTile(
                        icon = Icons.Rounded.Apps,
                        title = spaceLabel("Ikon di Laci Aplikasi", "App Drawer Icon"),
                        subtitle = spaceLabel("Tampilkan ikon Lumina Space terpisah", "Show standalone Lumina Space icon"),
                        checked = launcherAliasOn,
                        surface = cardSurface,
                        shapeOverride = bentoStackShape(1, 2),
                        modifier = Modifier.fillMaxWidth(),
                        onToggle = {
                            val next = !launcherAliasOn
                            if (setSpaceLauncherAliasEnabled(context, next)) {
                                launcherAliasOn = next
                            }
                        }
                    )
                }
            },
            rightContent = {
                BentoGroupLabel(spaceLabel("Layar & Sesi", "Display & Session"))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BentoToggleTile(
                        icon = Icons.Rounded.BrightnessHigh,
                        title = spaceLabel("Layar Tetap Menyala", "Keep Screen On"),
                        subtitle = spaceLabel("Cegah layar tidur selama di Space", "Prevent screen timeout inside Space"),
                        checked = config.keepScreenOn,
                        surface = cardSurface,
                        modifier = Modifier.fillMaxWidth(),
                        onToggle = { onConfigChange(config.copy(keepScreenOn = !config.keepScreenOn)) }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = exitScale
                                scaleY = exitScale
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .background(scheme.errorContainer.copy(alpha = if (isDark) 0.86f else 0.92f))
                            .clickable(
                                interactionSource = exitInteraction,
                                indication = null,
                                onClick = onExitSpace
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.error),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = null,
                                tint = scheme.onError,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spaceLabel("Keluar dari Lumina Space", "Exit Lumina Space"),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onErrorContainer,
                                maxLines = 1
                            )
                            Text(
                                text = spaceLabel("Tutup sesi Lumina Space", "Close Lumina Space session"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onErrorContainer.copy(alpha = 0.74f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsStageTitleRow(
    title: String,
    subtitle: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onBackground,
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium.copy(
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onBackground.copy(alpha = 0.60f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 2.dp)
        )
    }
}

@Composable
private fun UiScaleConnectedBar(
    selected: SpaceUiScalePreset,
    onSelect: (SpaceUiScalePreset) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val items = remember {
        listOf(
            SpaceUiScalePreset.COMPACT to spaceLabel("Kompak", "Compact"),
            SpaceUiScalePreset.NORMAL to spaceLabel("Normal", "Normal"),
            SpaceUiScalePreset.LARGE to spaceLabel("Besar", "Large")
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        items.forEachIndexed { index, (preset, label) ->
            val checked = preset == selected
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(preset) },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerLowest.copy(alpha = 0.56f),
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primary,
                    checkedContentColor = scheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoCompactChipToggle(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    enabled: Boolean,
    surface: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val bg by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer.copy(alpha = 0.90f) else surface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bentoChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bentoChipFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "bentoChipScale"
    )

    Row(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onToggle
            )
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (checked) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(scheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun BentoStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    accent: Color,
    surface: Color,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(surface)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RailCategoryTile(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    tileSize: Dp,
    indicatorWidth: Dp,
    indicatorGap: Dp,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val indicatorHeight by animateDpAsState(
        targetValue = if (selected) 22.dp else 0.dp,
        animationSpec = motion.defaultSpatialSpec<Dp>(),
        label = "railIndicatorH"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "railIndicatorC"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) {
            scheme.primaryContainer
        } else {
            scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.78f else 0.84f)
        },
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "railTileBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "railTileFg"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            pressed -> 12.dp
            selected -> 18.dp
            else -> tileSize / 2f
        },
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "railTileRadius"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "railTileScale"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(indicatorGap)
    ) {
        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(tileSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(indicatorHeight.coerceAtLeast(0.dp))
                    .clip(CircleShape)
                    .background(indicatorColor)
            )
        }

        Box(
            modifier = Modifier
                .size(tileSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)))
                .background(bg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun RailUtilityTile(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    isError: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "railUtilScale"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) 12.dp else 16.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "railUtilRadius"
    )
    val bg = if (isError) {
        scheme.errorContainer.copy(alpha = if (isDark) 0.84f else 0.90f)
    } else {
        scheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.76f else 0.84f)
    }
    val fg = if (isError) scheme.onErrorContainer else scheme.onSurface

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AudioBentoStage(
    config: SpaceControlConfig,
    pillState: SpacePillMediaState,
    backsoundPlaying: Boolean,
    systemVolumePercent: Int,
    compactWidth: Boolean,
    onConfigChange: (SpaceControlConfig) -> Unit,
    onPreviewSfx: (SpaceSfxEvent, SpaceControlConfig) -> Unit,
    onSubTabSwitch: () -> Unit,
    onToggleBacksound: () -> Unit,
    onNextBacksound: () -> Unit,
    onSelectBuiltInTrack: (Int) -> Unit,
    onPickCustomAudio: () -> Unit,
    onClearCustomAudio: () -> Unit,
    onSystemVolumeChange: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val cardSurface = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    var subTab by rememberSaveable { mutableStateOf(AudioSubTab.OVERVIEW) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = spaceLabel("Audio & Suara", "Audio & Sound"),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onBackground,
                maxLines = 1
            )

            AudioSubTabBar(
                selected = subTab,
                onSelect = { next ->
                    if (next != subTab) {
                        onSubTabSwitch()
                        subTab = next
                    }
                },
                modifier = Modifier.widthIn(min = 250.dp, max = 330.dp)
            )
        }

        AnimatedContent(
            targetState = subTab,
            transitionSpec = {
                fadeIn(motion.defaultEffectsSpec<Float>())
                    .togetherWith(fadeOut(motion.fastEffectsSpec<Float>()))
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            label = "audioSubTabContent"
        ) { tab ->
            when (tab) {
                AudioSubTab.OVERVIEW -> AudioOverviewPane(
                    config = config,
                    backsoundPlaying = backsoundPlaying,
                    systemVolumePercent = systemVolumePercent,
                    cardSurface = cardSurface,
                    compactWidth = compactWidth,
                    onConfigChange = onConfigChange,
                    onPreviewSfx = { onPreviewSfx(SpaceSfxEvent.CLICK, config) },
                    onToggleBacksound = onToggleBacksound,
                    onSystemVolumeChange = onSystemVolumeChange
                )

                AudioSubTab.SFX -> AudioSfxPane(
                    config = config,
                    cardSurface = cardSurface,
                    compactWidth = compactWidth,
                    onConfigChange = onConfigChange,
                    onPreviewSfx = onPreviewSfx
                )

                AudioSubTab.BACKSOUND -> AudioBacksoundPane(
                    config = config,
                    pillState = pillState,
                    backsoundPlaying = backsoundPlaying,
                    cardSurface = cardSurface,
                    compactWidth = compactWidth,
                    onConfigChange = onConfigChange,
                    onToggleBacksound = onToggleBacksound,
                    onNextBacksound = onNextBacksound,
                    onSelectBuiltInTrack = onSelectBuiltInTrack,
                    onPickCustomAudio = onPickCustomAudio,
                    onClearCustomAudio = onClearCustomAudio
                )
            }
        }
    }
}

@Composable
private fun AudioSubTabBar(
    selected: AudioSubTab,
    onSelect: (AudioSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val tabs = remember {
        listOf(
            AudioSubTab.OVERVIEW to spaceLabel("Ringkas", "Overview"),
            AudioSubTab.SFX to spaceLabel("Efek Suara", "SFX"),
            AudioSubTab.BACKSOUND to spaceLabel("Backsound", "Backsound")
        )
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        tabs.forEachIndexed { index, (tab, label) ->
            val checked = tab == selected
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(tab) },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.80f else 0.86f),
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primaryContainer,
                    checkedContentColor = scheme.onPrimaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AudioOverviewPane(
    config: SpaceControlConfig,
    backsoundPlaying: Boolean,
    systemVolumePercent: Int,
    cardSurface: Color,
    compactWidth: Boolean,
    onConfigChange: (SpaceControlConfig) -> Unit,
    onPreviewSfx: () -> Unit,
    onToggleBacksound: () -> Unit,
    onSystemVolumeChange: (Int) -> Unit
) {
    TwoColumnBentoLayout(
        compactWidth = compactWidth,
        leftWeight = 0.50f,
        rightWeight = 0.50f,
        leftContent = {
            BentoGroupLabel(spaceLabel("Mixer Utama", "Master Mixer"))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BentoVolumeCapsule(
                    icon = Icons.Rounded.VolumeUp,
                    label = spaceLabel("Efek Suara", "Sound FX"),
                    value = config.soundEffectsVolume,
                    range = 0f..1f,
                    valueText = if (config.soundEffectsEnabled) {
                        "${(config.soundEffectsVolume * 100f).roundToInt()}%"
                    } else {
                        "OFF"
                    },
                    enabled = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shape = bentoStackShape(0, 3),
                    onValueChange = { onConfigChange(config.copy(soundEffectsVolume = it)) },
                    onValueChangeFinished = onPreviewSfx
                )
                BentoVolumeCapsule(
                    icon = Icons.Rounded.Headphones,
                    label = spaceLabel("Backsound", "Backsound"),
                    value = config.backsoundVolume,
                    range = 0.05f..1f,
                    valueText = "${(config.backsoundVolume * 100f).roundToInt()}%",
                    enabled = true,
                    surface = cardSurface,
                    shape = bentoStackShape(1, 3),
                    onValueChange = { onConfigChange(config.copy(backsoundVolume = it)) }
                )
                BentoVolumeCapsule(
                    icon = Icons.Rounded.MusicNote,
                    label = spaceLabel("Media Sistem", "System Media"),
                    value = systemVolumePercent / 100f,
                    range = 0f..1f,
                    valueText = "$systemVolumePercent%",
                    enabled = true,
                    surface = cardSurface,
                    shape = bentoStackShape(2, 3),
                    onValueChange = { onSystemVolumeChange((it * 100f).roundToInt()) }
                )
            }

            BentoGroupLabel(spaceLabel("Sakelar Cepat", "Quick Switches"))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BentoToggleTile(
                    icon = Icons.Rounded.VolumeUp,
                    title = spaceLabel("Efek Suara", "Sound FX"),
                    subtitle = if (config.soundEffectsEnabled) spaceLabel("Aktif", "On") else spaceLabel("Mati", "Off"),
                    checked = config.soundEffectsEnabled,
                    surface = cardSurface,
                    modifier = Modifier.weight(1f),
                    onToggle = { onConfigChange(config.copy(soundEffectsEnabled = !config.soundEffectsEnabled)) }
                )
                BentoToggleTile(
                    icon = Icons.Rounded.GraphicEq,
                    title = spaceLabel("Backsound", "Backsound"),
                    subtitle = if (backsoundPlaying) spaceLabel("Diputar", "Playing") else spaceLabel("Jeda", "Paused"),
                    checked = backsoundPlaying,
                    surface = cardSurface,
                    modifier = Modifier.weight(1f),
                    onToggle = onToggleBacksound
                )
            }
        },
        rightContent = {
            BentoGroupLabel(spaceLabel("Sumber Media Pill", "Media Pill Source"))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardSurface)
                    .padding(10.dp)
            ) {
                AudioSourceConnectedBar(
                    selected = config.mediaSource,
                    onSelect = { onConfigChange(config.copy(mediaSource = it)) }
                )
            }

            BentoGroupLabel(spaceLabel("Tampilan & Perilaku", "Display & Behavior"))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BentoToggleTile(
                        icon = Icons.Rounded.MusicNote,
                        title = spaceLabel("Media Pill", "Media Pill"),
                        subtitle = spaceLabel("Pil bulat atas", "Top circle pill"),
                        checked = config.showMediaPill,
                        surface = cardSurface,
                        modifier = Modifier.weight(1f),
                        onToggle = { onConfigChange(config.copy(showMediaPill = !config.showMediaPill)) }
                    )
                    BentoToggleTile(
                        icon = Icons.Rounded.SkipNext,
                        title = spaceLabel("Tombol Skip", "Skip Controls"),
                        subtitle = spaceLabel("Ganti trek", "Prev & next"),
                        checked = config.showMediaSkipButtons,
                        enabled = config.showMediaPill,
                        surface = cardSurface,
                        modifier = Modifier.weight(1f),
                        onToggle = { onConfigChange(config.copy(showMediaSkipButtons = !config.showMediaSkipButtons)) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BentoToggleTile(
                        icon = Icons.Rounded.AutoAwesome,
                        title = spaceLabel("Auto-Play", "Auto-Play"),
                        subtitle = spaceLabel("Saat buka Space", "On Space open"),
                        checked = config.autoPlayBacksound,
                        surface = cardSurface,
                        modifier = Modifier.weight(1f),
                        onToggle = { onConfigChange(config.copy(autoPlayBacksound = !config.autoPlayBacksound)) }
                    )
                    BentoToggleTile(
                        icon = Icons.Rounded.Pause,
                        title = spaceLabel("Mengalah", "Yield Audio"),
                        subtitle = spaceLabel("Saat Spotify aktif", "On Spotify / YT"),
                        checked = config.autoPauseOnExternal,
                        surface = cardSurface,
                        modifier = Modifier.weight(1f),
                        onToggle = { onConfigChange(config.copy(autoPauseOnExternal = !config.autoPauseOnExternal)) }
                    )
                }
            }
        }
    )
}

@Composable
private fun AudioSfxPane(
    config: SpaceControlConfig,
    cardSurface: Color,
    compactWidth: Boolean,
    onConfigChange: (SpaceControlConfig) -> Unit,
    onPreviewSfx: (SpaceSfxEvent, SpaceControlConfig) -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    TwoColumnBentoLayout(
        compactWidth = compactWidth,
        leftWeight = 0.45f,
        rightWeight = 0.55f,
        leftContent = {
            BentoGroupLabel(spaceLabel("Utama", "Master"))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BentoToggleTile(
                    icon = Icons.Rounded.VolumeUp,
                    title = spaceLabel("Aktifkan Efek Suara", "Enable Sound Effects"),
                    subtitle = spaceLabel("Umpan balik suara antarmuka", "Interface sound feedback"),
                    checked = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shapeOverride = bentoStackShape(0, 2),
                    modifier = Modifier.fillMaxWidth(),
                    onToggle = {
                        val updated = config.copy(soundEffectsEnabled = !config.soundEffectsEnabled)
                        onConfigChange(updated)
                        if (updated.soundEffectsEnabled) {
                            onPreviewSfx(SpaceSfxEvent.CLICK, updated)
                        }
                    }
                )
                BentoVolumeCapsule(
                    icon = Icons.Rounded.Tune,
                    label = spaceLabel("Volume SFX", "SFX Volume"),
                    value = config.soundEffectsVolume,
                    range = 0f..1f,
                    valueText = "${(config.soundEffectsVolume * 100f).roundToInt()}%",
                    enabled = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shape = bentoStackShape(1, 2),
                    onValueChange = { onConfigChange(config.copy(soundEffectsVolume = it)) },
                    onValueChangeFinished = { onPreviewSfx(SpaceSfxEvent.CLICK, config) }
                )
            }

            BentoGroupLabel(spaceLabel("Karakter Suara", "Sound Pack"))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (config.soundEffectsEnabled) 1f else 0.45f }
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardSurface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SfxProfileSelector(
                    selected = config.sfxProfile,
                    enabled = config.soundEffectsEnabled,
                    onSelect = { nextProfile ->
                        val updated = config.copy(sfxProfile = nextProfile)
                        onConfigChange(updated)
                        onPreviewSfx(SpaceSfxEvent.CLICK, updated)
                    }
                )
                Text(
                    text = when (config.sfxProfile) {
                        SpaceSfxProfile.CONSOLE -> spaceLabel(
                            "Nada konsol hangat & halus untuk navigasi harian",
                            "Warm, soft console tones for daily navigation"
                        )
                        SpaceSfxProfile.CRYSTAL -> spaceLabel(
                            "Lonceng kaca jernih bernada tinggi & ringan",
                            "Crisp high-pitched glass chime tones"
                        )
                        SpaceSfxProfile.TACTILE -> spaceLabel(
                            "Ketukan kayu/switch bersih, halus & bebas desis",
                            "Clean muted tactile switch clicks without hiss"
                        )
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        },
        rightContent = {
            BentoGroupLabel(spaceLabel("Suara per Aksi", "Per-Action Sounds"))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SfxEventRow(
                    icon = Icons.Rounded.TouchApp,
                    title = spaceLabel("Klik Item & Tombol", "Item & Button Tap"),
                    subtitle = spaceLabel("Sakelar, media & tombol aksi", "Toggles, media & action buttons"),
                    checked = config.sfxOnClick,
                    enabled = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shape = bentoStackShape(0, 5),
                    onPreview = { onPreviewSfx(SpaceSfxEvent.CLICK, config) },
                    onToggle = {
                        val updated = config.copy(sfxOnClick = !config.sfxOnClick)
                        onConfigChange(updated)
                        if (updated.sfxOnClick) onPreviewSfx(SpaceSfxEvent.CLICK, updated)
                    }
                )
                SfxEventRow(
                    icon = Icons.Rounded.SwapHoriz,
                    title = spaceLabel("Perpindahan Halaman", "Page Transition"),
                    subtitle = spaceLabel("Buka pengaturan, tab & panel aplikasi", "Settings, tabs & app picker"),
                    checked = config.sfxOnPage,
                    enabled = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shape = bentoStackShape(1, 5),
                    onPreview = { onPreviewSfx(SpaceSfxEvent.PAGE, config) },
                    onToggle = {
                        val updated = config.copy(sfxOnPage = !config.sfxOnPage)
                        onConfigChange(updated)
                        if (updated.sfxOnPage) onPreviewSfx(SpaceSfxEvent.PAGE, updated)
                    }
                )
                SfxEventRow(
                    icon = Icons.Rounded.Layers,
                    title = spaceLabel("Geser & Pilih Game", "Swipe & Game Focus"),
                    subtitle = spaceLabel("Ganti game di dock atau geser layar", "Switching games on dock or swipe"),
                    checked = config.sfxOnNav,
                    enabled = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shape = bentoStackShape(2, 5),
                    onPreview = { onPreviewSfx(SpaceSfxEvent.NAV, config) },
                    onToggle = {
                        val updated = config.copy(sfxOnNav = !config.sfxOnNav)
                        onConfigChange(updated)
                        if (updated.sfxOnNav) onPreviewSfx(SpaceSfxEvent.NAV, updated)
                    }
                )
                SfxEventRow(
                    icon = Icons.Rounded.ArrowBack,
                    title = spaceLabel("Kembali & Tutup", "Back & Dismiss"),
                    subtitle = spaceLabel("Menutup panel atau keluar Space", "Closing sheets or exiting Space"),
                    checked = config.sfxOnBack,
                    enabled = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shape = bentoStackShape(3, 5),
                    onPreview = { onPreviewSfx(SpaceSfxEvent.BACK, config) },
                    onToggle = {
                        val updated = config.copy(sfxOnBack = !config.sfxOnBack)
                        onConfigChange(updated)
                        if (updated.sfxOnBack) onPreviewSfx(SpaceSfxEvent.BACK, updated)
                    }
                )
                SfxEventRow(
                    icon = Icons.Rounded.RocketLaunch,
                    title = spaceLabel("Luncurkan Game", "Launch Game"),
                    subtitle = spaceLabel("Bunyi konfirmasi saat menekan Mainkan", "Confirm chime when tapping Play"),
                    checked = config.sfxOnLaunch,
                    enabled = config.soundEffectsEnabled,
                    surface = cardSurface,
                    shape = bentoStackShape(4, 5),
                    onPreview = { onPreviewSfx(SpaceSfxEvent.LAUNCH, config) },
                    onToggle = {
                        val updated = config.copy(sfxOnLaunch = !config.sfxOnLaunch)
                        onConfigChange(updated)
                        if (updated.sfxOnLaunch) onPreviewSfx(SpaceSfxEvent.LAUNCH, updated)
                    }
                )
            }
        }
    )
}

@Composable
private fun AudioBacksoundPane(
    config: SpaceControlConfig,
    pillState: SpacePillMediaState,
    backsoundPlaying: Boolean,
    cardSurface: Color,
    compactWidth: Boolean,
    onConfigChange: (SpaceControlConfig) -> Unit,
    onToggleBacksound: () -> Unit,
    onNextBacksound: () -> Unit,
    onSelectBuiltInTrack: (Int) -> Unit,
    onPickCustomAudio: () -> Unit,
    onClearCustomAudio: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val heroBg by animateColorAsState(
        targetValue = if (backsoundPlaying) {
            scheme.primaryContainer.copy(alpha = 0.90f)
        } else {
            cardSurface
        },
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bsHeroBg"
    )
    val heroFg by animateColorAsState(
        targetValue = if (backsoundPlaying) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bsHeroFg"
    )

    TwoColumnBentoLayout(
        compactWidth = compactWidth,
        leftWeight = 0.46f,
        rightWeight = 0.54f,
        leftContent = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(heroBg)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpaceMediaMorphBadge(
                    isPlaying = backsoundPlaying,
                    size = 44.dp,
                    iconSize = 21.dp,
                    activeContainer = scheme.primary,
                    activeContent = scheme.onPrimary,
                    idleContainer = scheme.surfaceContainerHighest,
                    idleContent = scheme.onSurfaceVariant
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (pillState.isLuminaSource) {
                            pillState.title
                        } else {
                            val active = LuminaBacksoundTracks.all[
                                config.backsoundTrackIndex.coerceIn(0, LuminaBacksoundTracks.all.lastIndex)
                            ]
                            config.customBacksoundTitle ?: active.title
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = heroFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (backsoundPlaying) {
                            spaceLabel("Sedang diputar", "Now playing")
                        } else {
                            spaceLabel("Musik latar konsol", "Console ambience")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = heroFg.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpaceMediaPlayButton(
                        isPlaying = backsoundPlaying,
                        size = 38.dp,
                        iconSize = 20.dp,
                        onClick = onToggleBacksound
                    )
                    SpaceMediaActionButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = spaceLabel("Ganti trek", "Next track"),
                        tint = heroFg.copy(alpha = 0.85f),
                        size = 32.dp,
                        iconSize = 20.dp,
                        onClick = onNextBacksound
                    )
                }
            }

            BentoVolumeCapsule(
                icon = Icons.Rounded.Headphones,
                label = spaceLabel("Volume Backsound", "Backsound Volume"),
                value = config.backsoundVolume,
                range = 0.05f..1f,
                valueText = "${(config.backsoundVolume * 100f).roundToInt()}%",
                enabled = true,
                surface = cardSurface,
                shape = RoundedCornerShape(18.dp),
                onValueChange = { onConfigChange(config.copy(backsoundVolume = it)) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BentoToggleTile(
                    icon = Icons.Rounded.AutoAwesome,
                    title = spaceLabel("Auto-Play", "Auto-Play"),
                    subtitle = spaceLabel("Saat buka Space", "On open"),
                    checked = config.autoPlayBacksound,
                    surface = cardSurface,
                    modifier = Modifier.weight(1f),
                    onToggle = { onConfigChange(config.copy(autoPlayBacksound = !config.autoPlayBacksound)) }
                )
                BentoToggleTile(
                    icon = Icons.Rounded.Pause,
                    title = spaceLabel("Mengalah", "Yield"),
                    subtitle = spaceLabel("Ke media lain", "External media"),
                    checked = config.autoPauseOnExternal,
                    surface = cardSurface,
                    modifier = Modifier.weight(1f),
                    onToggle = { onConfigChange(config.copy(autoPauseOnExternal = !config.autoPauseOnExternal)) }
                )
            }
        },
        rightContent = {
            BentoGroupLabel(spaceLabel("Koleksi Trek & Lokal", "Soundtracks & Local"))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val total = LuminaBacksoundTracks.all.size + 1
                LuminaBacksoundTracks.all.forEachIndexed { idx, track ->
                    val selected = config.customBacksoundUri == null && config.backsoundTrackIndex == idx
                    BentoTrackRow(
                        title = track.title,
                        subtitle = spaceLabel(track.subtitleId, track.subtitleEn),
                        selected = selected,
                        playing = selected && backsoundPlaying,
                        surface = cardSurface,
                        shape = bentoStackShape(idx, total),
                        onClick = { onSelectBuiltInTrack(idx) }
                    )
                }
                val hasCustom = !config.customBacksoundUri.isNullOrBlank()
                BentoCustomAudioRow(
                    hasCustom = hasCustom,
                    title = config.customBacksoundTitle ?: spaceLabel("Audio Lokal", "Local Audio"),
                    surface = cardSurface,
                    shape = bentoStackShape(LuminaBacksoundTracks.all.size, total),
                    onPick = onPickCustomAudio,
                    onClear = onClearCustomAudio
                )
            }
        }
    )
}

@Composable
private fun TwoColumnBentoLayout(
    compactWidth: Boolean,
    leftWeight: Float,
    rightWeight: Float,
    leftContent: @Composable () -> Unit,
    rightContent: @Composable () -> Unit
) {
    if (compactWidth) {
        val scroll = rememberScrollState()
        FadingScrollBox(scrollState = scroll, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                leftContent()
                rightContent()
            }
        }
    } else {
        val leftScroll = rememberScrollState()
        val rightScroll = rememberScrollState()
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FadingScrollBox(
                scrollState = leftScroll,
                modifier = Modifier
                    .weight(leftWeight)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(leftScroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    leftContent()
                }
            }
            FadingScrollBox(
                scrollState = rightScroll,
                modifier = Modifier
                    .weight(rightWeight)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rightScroll),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rightContent()
                }
            }
        }
    }
}

@Composable
private fun SfxProfileSelector(
    selected: SpaceSfxProfile,
    enabled: Boolean,
    onSelect: (SpaceSfxProfile) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val items = remember {
        listOf(
            SpaceSfxProfile.CONSOLE to spaceLabel("Konsol", "Console"),
            SpaceSfxProfile.CRYSTAL to spaceLabel("Kristal", "Crystal"),
            SpaceSfxProfile.TACTILE to spaceLabel("Taktil", "Tactile")
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        items.forEachIndexed { index, (profile, label) ->
            val checked = profile == selected
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                enabled = enabled,
                onCheckedChange = { if (it) onSelect(profile) },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerLowest.copy(alpha = 0.56f),
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primary,
                    checkedContentColor = scheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SfxEventRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    surface: Color,
    shape: Shape,
    onPreview: () -> Unit,
    onToggle: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val bg by animateColorAsState(
        targetValue = if (checked && enabled) scheme.secondaryContainer.copy(alpha = 0.88f) else surface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "sfxRowBg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked && enabled) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "sfxRowFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "sfxRowScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onToggle
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = enabled,
                    onClick = onPreview
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = spaceLabel("Pratinjau", "Preview"),
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(if (checked) 8.dp else 12.dp))
                .background(if (checked) scheme.primary else scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun PlaceholderBentoStage(meta: SpaceRailCategoryMeta) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val cardSurface = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    val badgeMorph = remember { Morph(SettingsPlaceholderShapes.Clover4, SettingsPlaceholderShapes.Clover4) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(26.dp))
            .background(cardSurface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .drawBehind {
                        if (size.width <= 0f || size.height <= 0f) return@drawBehind
                        path.rewind()
                        val outline = badgeMorph.toPath(0f, path)
                        matrix.reset()
                        matrix.scale(size.width, size.height)
                        outline.transform(matrix)
                        drawPath(outline, scheme.primaryContainer)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = meta.icon,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = spaceLabel(meta.titleId, meta.titleEn),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = spaceLabel(meta.descId, meta.descEn),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            val tags = if (spaceLabel("id", "en") == "id") meta.tagsId else meta.tagsEn
            if (tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tags.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.secondaryContainer.copy(alpha = 0.78f))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioSourceConnectedBar(
    selected: SpaceMediaSource,
    onSelect: (SpaceMediaSource) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val items = remember {
        listOf(
            SpaceMediaSource.AUTO to spaceLabel("Otomatis", "Auto"),
            SpaceMediaSource.LUMINA to "Lumina",
            SpaceMediaSource.EXTERNAL to spaceLabel("Eksternal", "External")
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        items.forEachIndexed { index, (src, label) ->
            val checked = src == selected
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(src) },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerLowest.copy(alpha = 0.56f),
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primary,
                    checkedContentColor = scheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun BentoTrackRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    playing: Boolean,
    surface: Color,
    shape: Shape,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val bg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer.copy(alpha = 0.90f) else surface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bentoTrackBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bentoTrackFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "bentoTrackScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SpaceMediaMorphBadge(
            isPlaying = playing,
            size = 32.dp,
            iconSize = 16.dp,
            activeContainer = scheme.primary,
            activeContent = scheme.onPrimary,
            idleContainer = if (selected) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHighest,
            idleContent = if (selected) scheme.primary else scheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(if (selected) 8.dp else 12.dp))
                .background(if (selected) scheme.primary else scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun BentoCustomAudioRow(
    hasCustom: Boolean,
    title: String,
    surface: Color,
    shape: Shape,
    onPick: () -> Unit,
    onClear: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "bentoCustomScale"
    )
    val bg = if (hasCustom) scheme.secondaryContainer.copy(alpha = 0.90f) else surface
    val fg = if (hasCustom) scheme.onSecondaryContainer else scheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onPick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (hasCustom) scheme.primary else scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = if (hasCustom) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (hasCustom) title else spaceLabel("Audio Lokal...", "Local Audio..."),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (hasCustom) FontWeight.Bold else FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hasCustom) {
                    spaceLabel("Ketuk untuk ganti file", "Tap to replace file")
                } else {
                    spaceLabel("Pilih MP3, OGG, WAV, FLAC", "Pick MP3, OGG, WAV, FLAC")
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (hasCustom) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClear
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = spaceLabel("Hapus", "Clear"),
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun BentoVolumeCapsule(
    icon: ImageVector,
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    enabled: Boolean,
    surface: Color,
    shape: Shape,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinish by rememberUpdatedState(onValueChangeFinished)
    var dragging by remember { mutableStateOf(false) }

    val fraction = ((value - range.start) / (range.endInclusive - range.start).coerceAtLeast(0.001f))
        .coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = if (enabled) fraction else 0f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "bentoVolFill"
    )
    val scale by animateFloatAsState(
        targetValue = if (dragging) 0.985f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "bentoVolScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.48f
            }
            .clip(shape)
            .background(surface)
            .pointerInput(range, enabled) {
                if (!enabled) return@pointerInput
                fun emit(x: Float) {
                    val w = size.width.toFloat()
                    if (w <= 0f) return
                    val f = (x / w).coerceIn(0f, 1f)
                    val mapped = range.start + f * (range.endInclusive - range.start)
                    latestOnChange(mapped.coerceIn(range.start, range.endInclusive))
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragging = true
                    emit(down.position.x)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            emit(change.position.x)
                        }
                    } finally {
                        dragging = false
                        latestOnFinish?.invoke()
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                .background(scheme.secondaryContainer.copy(alpha = 0.88f))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (enabled) scheme.primary else scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BentoToggleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    surface: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shapeOverride: Shape? = null
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val bg by animateColorAsState(
        targetValue = if (checked) scheme.secondaryContainer.copy(alpha = 0.90f) else surface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bentoTileBg"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "bentoTileFg"
    )
    val radius by animateDpAsState(
        targetValue = when {
            pressed -> 12.dp
            checked -> 18.dp
            else -> 16.dp
        },
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "bentoTileRadius"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "bentoTileScale"
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shapeOverride ?: RoundedCornerShape(radius.coerceAtLeast(0.dp)))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onToggle
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) scheme.primary else scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (checked) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FadingScrollBox(
    scrollState: androidx.compose.foundation.ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val fadeTop by remember { derivedStateOf { scrollState.canScrollBackward } }
    val fadeBottom by remember { derivedStateOf { scrollState.canScrollForward } }

    Box(
        modifier = modifier
            .graphicsLayer {
                compositingStrategy = if (fadeTop || fadeBottom) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
            }
            .drawWithContent {
                drawContent()
                val fadePx = 18.dp.toPx()
                if (fadeTop && size.height > fadePx) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black),
                            startY = 0f,
                            endY = fadePx
                        ),
                        size = size.copy(height = fadePx),
                        blendMode = BlendMode.DstIn
                    )
                }
                if (fadeBottom && size.height > fadePx) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startY = size.height - fadePx,
                            endY = size.height
                        ),
                        topLeft = Offset(0f, size.height - fadePx),
                        size = size.copy(height = fadePx),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
    ) {
        content()
    }
}

private fun bentoStackShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(18.dp)
    index == 0 -> RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = 4.dp,
        bottomEnd = 4.dp
    )
    index == count - 1 -> RoundedCornerShape(
        topStart = 4.dp,
        topEnd = 4.dp,
        bottomStart = 18.dp,
        bottomEnd = 18.dp
    )
    else -> RoundedCornerShape(4.dp)
}
