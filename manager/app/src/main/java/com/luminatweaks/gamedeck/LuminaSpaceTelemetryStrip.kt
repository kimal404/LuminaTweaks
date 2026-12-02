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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.ui.component.OdometerNumber
import com.luminatweaks.ui.component.pressScale
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private fun ensureDarkCardLegibility(color: Color): Color {
    return if (color.luminance() < 0.42f) lerp(color, Color.White, 0.42f) else color
}

@Composable
internal fun SpaceTelemetryStrip(
    moduleState: SpaceHomeModuleState,
    isRestartingDaemon: Boolean,
    telemetry: SpaceTelemetry,
    accentColor: Color,
    palette: SpacePalette,
    onDaemonClick: () -> Unit,
    onExpandDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.onSurface.copy(alpha = 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExpandDashboard
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SpaceStripDaemonTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                state = moduleState,
                isRestarting = isRestartingDaemon,
                accentColor = accentColor,
                palette = palette,
                onClick = onDaemonClick
            )

            SpaceStripThermalTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = spaceConnectedShape(1, 4, outerRadius = 22.dp, innerRadius = 8.dp),
                batteryTempText = moduleState.batteryTempText,
                tempC = telemetry.tempC,
                accentColor = accentColor,
                palette = palette,
                onClick = onExpandDashboard
            )

            SpaceStripProfileTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = spaceConnectedShape(2, 4, outerRadius = 22.dp, innerRadius = 8.dp),
                profileName = moduleState.currentProfile,
                accentColor = accentColor,
                palette = palette,
                onClick = onExpandDashboard
            )

            SpaceStripMemoryBatteryTile(
                modifier = Modifier
                    .weight(1.16f)
                    .fillMaxHeight(),
                shape = spaceConnectedShape(3, 4, outerRadius = 22.dp, innerRadius = 8.dp),
                telemetry = telemetry,
                accentColor = accentColor,
                palette = palette,
                onClick = onExpandDashboard
            )
        }
    }
}

@Composable
internal fun SpaceSystemDashboardSheet(
    moduleState: SpaceHomeModuleState,
    isRestartingDaemon: Boolean,
    telemetry: SpaceTelemetry,
    deviceModel: String,
    socModel: String,
    kernelVersion: String,
    managerVersion: String,
    activeAppsCount: Int,
    totalAppsCount: Int,
    accentColor: Color,
    palette: SpacePalette,
    progressProvider: () -> Float,
    onDaemonClick: () -> Unit,
    onOpenLibrary: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    var uptimeText by remember { mutableStateOf(formatSpaceUptime()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            uptimeText = formatSpaceUptime()
            delay(1000L)
        }
    }

    val isAlive = moduleState.daemonPid != null && !isRestartingDaemon && moduleState.isRootGranted
    val scheme = MaterialTheme.colorScheme
    val legibleError = remember(scheme.error) { ensureDarkCardLegibility(scheme.error) }
    val legibleTertiary = remember(scheme.tertiary) { ensureDarkCardLegibility(scheme.tertiary) }
    val profileCardBg = remember(palette.panelHighest, accentColor) {
        lerp(palette.panelHighest, accentColor, 0.14f)
    }

    val daemonStatusColor by animateColorAsState(
        targetValue = when {
            moduleState.isChecking || isRestartingDaemon -> palette.onSurfaceVariant
            !moduleState.isRootGranted || !moduleState.isModuleInstalled -> legibleError
            isAlive -> accentColor
            moduleState.isRebootRequired -> legibleTertiary
            else -> legibleError
        },
        animationSpec = tween(220),
        label = "sheetDaemonColor"
    )
    val daemonStatusText = when {
        moduleState.isChecking -> "CHECKING"
        isRestartingDaemon -> "STARTING"
        !moduleState.isRootGranted -> "NO ROOT"
        isAlive -> "ALIVE"
        moduleState.isRebootRequired -> "REBOOT"
        !moduleState.isModuleInstalled -> "INACTIVE"
        else -> "SLEEP"
    }
    val cleanPid = moduleState.daemonPid?.takeIf { it.all(Char::isDigit) }

    val resolvedCelsius = remember(moduleState.batteryTempText, telemetry.tempC) {
        val normalized = moduleState.batteryTempText.replace(',', '.')
        Regex("""-?\d+(\.\d+)?""").find(normalized)?.value?.toFloatOrNull()
            ?: if (telemetry.tempC > 0f) telemetry.tempC else 35f
    }
    val thermalProgress by animateFloatAsState(
        targetValue = ((resolvedCelsius - 25f) / 25f).coerceIn(0.08f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "sheetThermalProgress"
    )
    val thermalColor by animateColorAsState(
        targetValue = when {
            resolvedCelsius >= 44f -> legibleError
            resolvedCelsius >= 40f -> legibleTertiary
            else -> accentColor
        },
        label = "sheetThermalColor"
    )
    val thermalStateLabel = when {
        resolvedCelsius >= 44f -> "Tinggi"
        resolvedCelsius >= 40f -> "Hangat"
        else -> "Normal"
    }

    val ramText = remember(telemetry.ramUsedGb, telemetry.ramTotalGb) {
        String.format(Locale.US, "%.1f / %.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb)
    }
    val batteryText = remember(telemetry.batteryPct, telemetry.batteryVoltageV) {
        if (telemetry.batteryVoltageV > 0f) {
            String.format(Locale.US, "%d%% • %.2f V", telemetry.batteryPct, telemetry.batteryVoltageV)
        } else {
            "${telemetry.batteryPct}%"
        }
    }
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(4.5.dp)
                .clip(CircleShape)
                .background(palette.onSurface.copy(alpha = 0.34f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCollapse
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.49f)
                .graphicsLayer {
                    val p = progressProvider()
                    val overshoot = (p - 1f)
                    translationY = -overshoot * 14f
                    scaleY = 1f + overshoot * 0.035f
                    scaleX = 1f - overshoot * 0.015f
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1.06f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(26.dp),
                color = profileCardBg
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd),
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.20f)
                    ) {
                        Text(
                            text = "AKTIF",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(accentColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = onAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Profil saat ini",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = moduleState.currentProfile,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = CircleShape,
                                color = palette.panel
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Uptime $uptimeText",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(0.94f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val daemonSource = remember { MutableInteractionSource() }
                val topShape = spaceVerticalConnectedShape(0, 2, outerRadius = 24.dp, innerRadius = 8.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(pressScale(daemonSource, 0.96f))
                        .clip(topShape)
                        .clickable(
                            interactionSource = daemonSource,
                            indication = null,
                            onClick = onDaemonClick
                        ),
                    shape = topShape,
                    color = if (isAlive) lerp(palette.panelHigh, accentColor, 0.10f) else palette.panelHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(daemonStatusColor.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                moduleState.isChecking || isRestartingDaemon -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = daemonStatusColor,
                                    strokeWidth = 2.dp
                                )
                                isAlive -> Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = daemonStatusColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                moduleState.isRebootRequired -> Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = daemonStatusColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                !moduleState.isRootGranted || !moduleState.isModuleInstalled -> Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = daemonStatusColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Rounded.HourglassEmpty,
                                    contentDescription = null,
                                    tint = daemonStatusColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daemon Status",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = daemonStatusText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = daemonStatusColor,
                                maxLines = 1
                            )
                        }

                        Text(
                            text = if (isAlive && cleanPid != null) "PID $cleanPid" else "Ketuk restart",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                val bottomShape = spaceVerticalConnectedShape(1, 2, outerRadius = 24.dp, innerRadius = 8.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = bottomShape,
                    color = palette.panelHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(thermalColor.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Thermostat,
                                contentDescription = null,
                                tint = thermalColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Thermal • $thermalStateLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = thermalColor,
                                    maxLines = 1
                                )
                                OdometerNumber(
                                    value = moduleState.batteryTempText,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Black
                                    ),
                                    color = palette.onSurface
                                )
                            }
                            SpaceWavyThermalBar(
                                progress = thermalProgress,
                                activeColor = thermalColor,
                                trackColor = thermalColor.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.51f)
                .graphicsLayer {
                    val p = progressProvider()
                    val overshoot = (p - 1f)
                    translationY = -overshoot * 28f
                    scaleY = 1f + overshoot * 0.05f
                    scaleX = 1f - overshoot * 0.02f
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val libSource = remember { MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .weight(0.84f)
                    .fillMaxHeight()
                    .then(pressScale(libSource, 0.96f))
                    .clip(RoundedCornerShape(26.dp))
                    .clickable(
                        interactionSource = libSource,
                        indication = null,
                        onClick = onOpenLibrary
                    ),
                shape = RoundedCornerShape(26.dp),
                color = accentColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(onAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = onAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Game Library",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = onAccent,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = onAccent.copy(alpha = 0.78f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Column {
                            Text(
                                text = "$activeAppsCount",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = onAccent
                            )
                            Text(
                                text = "Aktif di Deck",
                                style = MaterialTheme.typography.labelSmall,
                                color = onAccent.copy(alpha = 0.76f),
                                maxLines = 1
                            )
                        }
                        Column {
                            Text(
                                text = "$totalAppsCount",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = onAccent
                            )
                            Text(
                                text = "Terinstal",
                                style = MaterialTheme.typography.labelSmall,
                                color = onAccent.copy(alpha = 0.76f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1.16f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(26.dp),
                color = palette.panelHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 15.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(accentColor.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Devices,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = deviceModel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = socModel,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SpaceSpecMiniPill(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Memory,
                                text = ramText,
                                accentColor = accentColor,
                                palette = palette
                            )
                            SpaceSpecMiniPill(
                                modifier = Modifier.weight(1f),
                                icon = if (telemetry.isCharging) {
                                    Icons.Rounded.BatteryChargingFull
                                } else {
                                    Icons.Rounded.BatteryStd
                                },
                                text = batteryText,
                                accentColor = accentColor,
                                palette = palette
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SpaceSpecMiniPill(
                                modifier = Modifier.weight(1.25f),
                                icon = Icons.Rounded.Layers,
                                text = kernelVersion,
                                accentColor = accentColor,
                                palette = palette
                            )
                            SpaceSpecMiniPill(
                                modifier = Modifier.weight(0.75f),
                                icon = Icons.Rounded.Verified,
                                text = managerVersion,
                                accentColor = accentColor,
                                palette = palette
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceSpecMiniPill(
    modifier: Modifier,
    icon: ImageVector,
    text: String,
    accentColor: Color,
    palette: SpacePalette
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.panel
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.SemiBold,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpaceStripDaemonTile(
    modifier: Modifier,
    state: SpaceHomeModuleState,
    isRestarting: Boolean,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val isAlive = state.daemonPid != null && !isRestarting && state.isRootGranted
    val scheme = MaterialTheme.colorScheme
    val legibleError = remember(scheme.error) { ensureDarkCardLegibility(scheme.error) }
    val legibleTertiary = remember(scheme.tertiary) { ensureDarkCardLegibility(scheme.tertiary) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val morphOuter by animateDpAsState(
        targetValue = if (pressed) 13.dp else 22.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
        label = "daemonPressMorph"
    )
    val tileShape = RoundedCornerShape(
        topStart = morphOuter,
        bottomStart = morphOuter,
        topEnd = 8.dp,
        bottomEnd = 8.dp
    )

    val statusColor by animateColorAsState(
        targetValue = when {
            state.isChecking || isRestarting -> palette.onSurfaceVariant
            !state.isRootGranted || !state.isModuleInstalled -> legibleError
            isAlive -> accentColor
            state.isRebootRequired -> legibleTertiary
            else -> legibleError
        },
        animationSpec = tween(220),
        label = "stripDaemonColor"
    )
    val tileBg by animateColorAsState(
        targetValue = if (isAlive) lerp(palette.panelHigh, accentColor, 0.10f) else palette.panelHigh,
        animationSpec = tween(220),
        label = "stripDaemonBg"
    )
    val statusText = when {
        state.isChecking -> "CHECKING"
        isRestarting -> "STARTING"
        !state.isRootGranted -> "NO ROOT"
        isAlive -> "ALIVE"
        state.isRebootRequired -> "REBOOT"
        !state.isModuleInstalled -> "INACTIVE"
        else -> "SLEEP"
    }
    val cleanPid = state.daemonPid?.takeIf { it.all(Char::isDigit) }

    Column(
        modifier = modifier
            .then(pressScale(source, 0.96f))
            .clip(tileShape)
            .background(tileBg)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(statusColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    state.isChecking || isRestarting -> CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        color = statusColor,
                        strokeWidth = 1.6.dp
                    )
                    isAlive -> Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                    state.isRebootRequired -> Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                    !state.isRootGranted || !state.isModuleInstalled -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.HourglassEmpty,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Text(
                text = "Daemon",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1
            )
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Black,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = if (isAlive && cleanPid != null) "PID: $cleanPid" else "Ketuk restart",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = palette.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SpaceStripThermalTile(
    modifier: Modifier,
    shape: Shape,
    batteryTempText: String,
    tempC: Float,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val resolvedCelsius = remember(batteryTempText, tempC) {
        val normalized = batteryTempText.replace(',', '.')
        Regex("""-?\d+(\.\d+)?""").find(normalized)?.value?.toFloatOrNull()
            ?: if (tempC > 0f) tempC else 35f
    }
    val progressTarget = ((resolvedCelsius - 25f) / 25f).coerceIn(0.08f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "stripThermalProgress"
    )
    val scheme = MaterialTheme.colorScheme
    val legibleError = remember(scheme.error) { ensureDarkCardLegibility(scheme.error) }
    val legibleTertiary = remember(scheme.tertiary) { ensureDarkCardLegibility(scheme.tertiary) }
    val thermalColor by animateColorAsState(
        targetValue = when {
            resolvedCelsius >= 44f -> legibleError
            resolvedCelsius >= 40f -> legibleTertiary
            else -> accentColor
        },
        label = "stripThermalColor"
    )
    val stateLabel = when {
        resolvedCelsius >= 44f -> "Tinggi"
        resolvedCelsius >= 40f -> "Hangat"
        else -> "Normal"
    }
    val source = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .then(pressScale(source, 0.96f))
            .clip(shape)
            .background(palette.panelHigh)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(thermalColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = thermalColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = "Thermal",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = palette.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = thermalColor,
                maxLines = 1
            )
        }

        OdometerNumber(
            value = batteryTempText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.3).sp
            ),
            color = palette.onSurface
        )

        SpaceWavyThermalBar(
            progress = animatedProgress,
            activeColor = thermalColor,
            trackColor = thermalColor.copy(alpha = 0.22f),
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
        )
    }
}

@Composable
private fun SpaceStripProfileTile(
    modifier: Modifier,
    shape: Shape,
    profileName: String,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    var uptimeText by remember { mutableStateOf(formatSpaceUptime()) }
    val source = remember { MutableInteractionSource() }

    LaunchedEffect(Unit) {
        while (isActive) {
            uptimeText = formatSpaceUptime()
            delay(1000L)
        }
    }

    Column(
        modifier = modifier
            .then(pressScale(source, 0.96f))
            .clip(shape)
            .background(palette.panelHigh)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = "Profil aktif",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurfaceVariant,
                maxLines = 1
            )
        }

        AnimatedContent(
            targetState = profileName,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith
                    (fadeOut(tween(130)) + slideOutVertically { -it / 3 })
            },
            label = "stripProfileSwap"
        ) { target ->
            Text(
                text = target,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = "Uptime $uptimeText",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = palette.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SpaceStripMemoryBatteryTile(
    modifier: Modifier,
    shape: Shape,
    telemetry: SpaceTelemetry,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val animatedRam by animateFloatAsState(
        targetValue = telemetry.ramPercent.coerceIn(0.05f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
        label = "stripRamProgress"
    )
    val ramValueText = remember(telemetry.ramUsedGb, telemetry.ramTotalGb) {
        String.format(Locale.US, "%.1f/%.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb)
    }
    val usedPct = (telemetry.ramPercent * 100f).toInt().coerceIn(0, 100)
    val voltText = remember(telemetry.batteryVoltageV) {
        if (telemetry.batteryVoltageV > 0f) {
            String.format(Locale.US, "%.2f V", telemetry.batteryVoltageV)
        } else {
            ""
        }
    }
    val source = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .then(pressScale(source, 0.96f))
            .clip(shape)
            .background(palette.panelHigh)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = "RAM • $usedPct%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = palette.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = if (telemetry.isCharging) {
                        Icons.Rounded.BatteryChargingFull
                    } else {
                        Icons.Rounded.BatteryStd
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (voltText.isNotEmpty()) "${telemetry.batteryPct}% • $voltText" else "${telemetry.batteryPct}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = palette.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        OdometerNumber(
            value = ramValueText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.3).sp
            ),
            color = palette.onSurface
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.5.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.20f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedRam)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}
