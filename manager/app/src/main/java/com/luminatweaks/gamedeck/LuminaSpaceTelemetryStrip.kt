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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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

@Composable
internal fun SpaceDeviceGlassCard(
    deviceModel: String,
    socModel: String,
    kernelVersion: String,
    managerVersion: String,
    accentColor: Color,
    palette: SpacePalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(236.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.panel)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accentColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Devices,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = "Perangkat",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onSurface,
                maxLines = 1
            )
        }

        Text(
            text = "$deviceModel • $socModel",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.onSurface.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = kernelVersion,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = palette.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Lumina Manager $managerVersion",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = accentColor.copy(alpha = 0.88f),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SpaceTelemetryStrip(
    moduleState: SpaceHomeModuleState,
    isRestartingDaemon: Boolean,
    telemetry: SpaceTelemetry,
    accentColor: Color,
    palette: SpacePalette,
    onDaemonClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SpaceStripDaemonTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = spaceConnectedShape(0, 4, outerRadius = 22.dp, innerRadius = 8.dp),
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
            palette = palette
        )

        SpaceStripProfileTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = spaceConnectedShape(2, 4, outerRadius = 22.dp, innerRadius = 8.dp),
            profileName = moduleState.currentProfile,
            accentColor = accentColor,
            palette = palette
        )

        SpaceStripMemoryBatteryTile(
            modifier = Modifier
                .weight(1.18f)
                .fillMaxHeight(),
            shape = spaceConnectedShape(3, 4, outerRadius = 22.dp, innerRadius = 8.dp),
            telemetry = telemetry,
            accentColor = accentColor,
            palette = palette
        )
    }
}

@Composable
private fun SpaceStripDaemonTile(
    modifier: Modifier,
    shape: Shape,
    state: SpaceHomeModuleState,
    isRestarting: Boolean,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val isAlive = state.daemonPid != null && !isRestarting && state.isRootGranted
    val scheme = MaterialTheme.colorScheme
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
            !state.isRootGranted || !state.isModuleInstalled -> scheme.error
            isAlive -> accentColor
            state.isRebootRequired -> scheme.tertiary
            else -> scheme.error
        },
        animationSpec = tween(220),
        label = "stripDaemonColor"
    )
    val tileBg by animateColorAsState(
        targetValue = if (isAlive) accentColor.copy(alpha = 0.16f) else palette.panelHigh,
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
    palette: SpacePalette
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
    val thermalColor by animateColorAsState(
        targetValue = when {
            resolvedCelsius >= 44f -> scheme.error
            resolvedCelsius >= 40f -> scheme.tertiary
            else -> accentColor
        },
        label = "stripThermalColor"
    )
    val stateLabel = when {
        resolvedCelsius >= 44f -> "Tinggi"
        resolvedCelsius >= 40f -> "Hangat"
        else -> "Normal"
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.panelHigh)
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
    palette: SpacePalette
) {
    var uptimeText by remember { mutableStateOf(formatSpaceUptime()) }

    LaunchedEffect(Unit) {
        while (isActive) {
            uptimeText = formatSpaceUptime()
            delay(1000L)
        }
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.panelHigh)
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
    palette: SpacePalette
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

    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.panelHigh)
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
