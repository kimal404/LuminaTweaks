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

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.luminatweaks.util.RootUtil
import java.util.Locale
import java.util.concurrent.TimeUnit

private object TelemetryShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Cookie4: RoundedPolygon by lazy { MaterialShapes.Cookie4Sided.normalized() }
    val Cookie6: RoundedPolygon by lazy { MaterialShapes.Cookie6Sided.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
    val Cookie12: RoundedPolygon by lazy { MaterialShapes.Cookie12Sided.normalized() }
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val Clover8: RoundedPolygon by lazy { MaterialShapes.Clover8Leaf.normalized() }
    val Sunny: RoundedPolygon by lazy { MaterialShapes.Sunny.normalized() }
    val SoftBurst: RoundedPolygon by lazy { MaterialShapes.SoftBurst.normalized() }
    val Slanted: RoundedPolygon by lazy { MaterialShapes.Slanted.normalized() }
}

private data class TelemetryTone(
    val container: Color,
    val content: Color,
    val muted: Color,
    val badge: Color,
    val onBadge: Color,
    val accent: Color
)

@Composable
internal fun SpaceTelemetryStrip(
    telemetry: SpaceTelemetrySnapshot,
    uptimeSeconds: Long,
    compactHeight: Boolean,
    compactWidth: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val surfaceAlpha = if (isDark) 0.84f else 0.88f
    val compact = compactHeight || compactWidth
    val badgeSize = if (compact) 34.dp else 40.dp
    val iconSize = if (compact) 16.dp else 19.dp
    val innerGap = if (compact) 8.dp else 10.dp
    val padH = if (compactWidth) 10.dp else 12.dp
    val padV = if (compactHeight) 8.dp else 10.dp
    val valueSize = if (compact) 15.sp else 17.sp

    val ready = telemetry.isReady
    val daemonAlive = telemetry.daemonPid != null

    val daemonTone = when {
        !ready -> TelemetryTone(
            container = scheme.surfaceContainerHigh.copy(alpha = surfaceAlpha),
            content = scheme.onSurface,
            muted = scheme.onSurfaceVariant,
            badge = scheme.surfaceContainerHighest,
            onBadge = scheme.onSurfaceVariant,
            accent = scheme.onSurfaceVariant
        )
        daemonAlive -> TelemetryTone(
            container = scheme.secondaryContainer.copy(alpha = surfaceAlpha),
            content = scheme.onSecondaryContainer,
            muted = scheme.onSecondaryContainer.copy(alpha = 0.74f),
            badge = scheme.secondary,
            onBadge = scheme.onSecondary,
            accent = scheme.onSecondaryContainer
        )
        else -> TelemetryTone(
            container = scheme.errorContainer.copy(alpha = surfaceAlpha),
            content = scheme.onErrorContainer,
            muted = scheme.onErrorContainer.copy(alpha = 0.76f),
            badge = scheme.error,
            onBadge = scheme.onError,
            accent = scheme.error
        )
    }
    val daemonShape = when {
        !ready -> TelemetryShapes.Circle
        daemonAlive -> TelemetryShapes.Cookie12
        else -> TelemetryShapes.Slanted
    }
    val daemonPressedShape = if (ready && daemonAlive) TelemetryShapes.Cookie6 else TelemetryShapes.Cookie4

    val tempC = telemetry.tempC
    val thermalTone = when {
        tempC == null -> TelemetryTone(
            container = scheme.surfaceContainerHigh.copy(alpha = surfaceAlpha),
            content = scheme.onSurface,
            muted = scheme.onSurfaceVariant,
            badge = scheme.surfaceContainerHighest,
            onBadge = scheme.onSurfaceVariant,
            accent = scheme.onSurfaceVariant
        )
        tempC >= 44f -> TelemetryTone(
            container = scheme.errorContainer.copy(alpha = surfaceAlpha),
            content = scheme.onErrorContainer,
            muted = scheme.onErrorContainer.copy(alpha = 0.76f),
            badge = scheme.error,
            onBadge = scheme.onError,
            accent = scheme.error
        )
        tempC >= 40f -> TelemetryTone(
            container = scheme.tertiaryContainer.copy(alpha = surfaceAlpha),
            content = scheme.onTertiaryContainer,
            muted = scheme.onTertiaryContainer.copy(alpha = 0.76f),
            badge = scheme.tertiary,
            onBadge = scheme.onTertiary,
            accent = scheme.tertiary
        )
        else -> TelemetryTone(
            container = scheme.surfaceContainerHigh.copy(alpha = surfaceAlpha),
            content = scheme.onSurface,
            muted = scheme.onSurfaceVariant,
            badge = scheme.primary.copy(alpha = if (isDark) 0.20f else 0.14f),
            onBadge = scheme.primary,
            accent = scheme.primary
        )
    }
    val thermalShape = when {
        tempC != null && tempC >= 44f -> TelemetryShapes.SoftBurst
        tempC != null && tempC >= 40f -> TelemetryShapes.Sunny
        else -> TelemetryShapes.Cookie9
    }
    val thermalPressedShape = when {
        tempC != null && tempC >= 44f -> TelemetryShapes.Sunny
        tempC != null && tempC >= 40f -> TelemetryShapes.Cookie9
        else -> TelemetryShapes.Circle
    }
    val thermalStatus = when {
        tempC == null -> ""
        tempC < 35f -> spaceLabel("Dingin", "Cool")
        tempC < 40f -> spaceLabel("Normal", "Normal")
        tempC < 44f -> spaceLabel("Hangat", "Warm")
        else -> spaceLabel("Panas", "Hot")
    }
    val thermalProgress by animateFloatAsState(
        targetValue = tempC?.let { ((it - 25f) / 30f).coerceIn(0.08f, 1f) } ?: 0f,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "spaceThermalProgress"
    )
    val thermalAccent by animateColorAsState(
        targetValue = thermalTone.accent,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceThermalAccent"
    )
    val thermalContent by animateColorAsState(
        targetValue = thermalTone.content,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceThermalContent"
    )

    val profileLower = telemetry.activeProfile.lowercase(Locale.ROOT)
    val (profileShape, profilePressedShape, profileIcon) = when {
        profileLower.contains("frame aware") || profileLower == "fas" ->
            Triple(TelemetryShapes.SoftBurst, TelemetryShapes.Sunny, Icons.Rounded.AutoGraph)
        profileLower.contains("perf") || profileLower.contains("game") ->
            Triple(TelemetryShapes.SoftBurst, TelemetryShapes.Sunny, Icons.Rounded.Bolt)
        profileLower.contains("eco") || profileLower.contains("save") || profileLower.contains("battery") ->
            Triple(TelemetryShapes.Clover4, TelemetryShapes.Clover8, Icons.Rounded.BatterySaver)
        else ->
            Triple(TelemetryShapes.Cookie9, TelemetryShapes.Sunny, Icons.Rounded.Speed)
    }
    val profileTone = TelemetryTone(
        container = scheme.primaryContainer.copy(alpha = surfaceAlpha),
        content = scheme.onPrimaryContainer,
        muted = scheme.onPrimaryContainer.copy(alpha = 0.74f),
        badge = scheme.primary,
        onBadge = scheme.onPrimary,
        accent = scheme.onPrimaryContainer
    )

    val rootTone = when {
        !ready -> TelemetryTone(
            container = scheme.surfaceContainerHigh.copy(alpha = surfaceAlpha),
            content = scheme.onSurface,
            muted = scheme.onSurfaceVariant,
            badge = scheme.surfaceContainerHighest,
            onBadge = scheme.onSurfaceVariant,
            accent = scheme.onSurfaceVariant
        )
        telemetry.rootGranted -> TelemetryTone(
            container = scheme.surfaceContainerHigh.copy(alpha = surfaceAlpha),
            content = scheme.onSurface,
            muted = scheme.onSurfaceVariant,
            badge = scheme.tertiary.copy(alpha = if (isDark) 0.20f else 0.14f),
            onBadge = scheme.tertiary,
            accent = scheme.tertiary
        )
        else -> TelemetryTone(
            container = scheme.errorContainer.copy(alpha = surfaceAlpha),
            content = scheme.onErrorContainer,
            muted = scheme.onErrorContainer.copy(alpha = 0.76f),
            badge = scheme.error,
            onBadge = scheme.onError,
            accent = scheme.error
        )
    }
    val rootShape = when {
        !ready -> TelemetryShapes.Circle
        telemetry.rootGranted -> TelemetryShapes.Clover4
        else -> TelemetryShapes.Slanted
    }
    val rootPressedShape = if (ready && telemetry.rootGranted) TelemetryShapes.Clover8 else TelemetryShapes.Cookie4

    val uptimeFormatted = formatSpaceUptime(uptimeSeconds)
    val uptimeLabel = if (compactWidth) uptimeFormatted else "Uptime $uptimeFormatted"

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpaceTelemetryCard(
            index = 0,
            count = 4,
            tone = daemonTone,
            badgeShape = daemonShape,
            badgePressedShape = daemonPressedShape,
            badgeSize = badgeSize,
            badgeSpin = 48f,
            label = "Daemon",
            horizontalPadding = padH,
            verticalPadding = padV,
            innerGap = innerGap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            badgeContent = { tint ->
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        ) { contentColor, mutedColor ->
            SpaceTelemetryValue(
                text = when {
                    !ready -> "..."
                    daemonAlive -> "ALIVE"
                    else -> "DEAD"
                },
                color = if (ready && !daemonAlive) scheme.error else contentColor,
                fontSize = valueSize,
                letterSpacing = 0.3.sp
            )
            Text(
                text = when {
                    !ready -> spaceLabel("Memeriksa", "Checking")
                    daemonAlive -> "PID: ${telemetry.daemonPid}"
                    else -> spaceLabel("Tidak aktif", "Inactive")
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        SpaceTelemetryCard(
            index = 1,
            count = 4,
            tone = thermalTone,
            badgeShape = thermalShape,
            badgePressedShape = thermalPressedShape,
            badgeSize = badgeSize,
            badgeSpin = -40f,
            label = "Thermal",
            trailingLabel = thermalStatus,
            trailingColor = thermalAccent,
            horizontalPadding = padH,
            verticalPadding = padV,
            innerGap = innerGap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            badgeContent = { tint ->
                Icon(
                    imageVector = Icons.Rounded.DeviceThermostat,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        ) { contentColor, _ ->
            Text(
                text = tempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--°C",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = valueSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LinearWavyProgressIndicator(
                progress = { thermalProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = thermalAccent,
                trackColor = thermalContent.copy(alpha = 0.15f)
            )
        }

        SpaceTelemetryCard(
            index = 2,
            count = 4,
            tone = profileTone,
            badgeShape = profileShape,
            badgePressedShape = profilePressedShape,
            badgeSize = badgeSize,
            badgeSpin = 32f,
            label = spaceLabel("Profil aktif", "Active profile"),
            horizontalPadding = padH,
            verticalPadding = padV,
            innerGap = innerGap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            badgeContent = { tint ->
                val effects = motion.defaultEffectsSpec<Float>()
                val spatial = motion.defaultSpatialSpec<Float>()
                AnimatedContent(
                    targetState = profileIcon,
                    transitionSpec = {
                        (fadeIn(effects) + scaleIn(spatial, initialScale = 0.5f))
                            .togetherWith(fadeOut(effects) + scaleOut(spatial, targetScale = 0.5f))
                    },
                    label = "spaceProfileIcon"
                ) { glyph ->
                    Icon(
                        imageVector = glyph,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        ) { contentColor, mutedColor ->
            SpaceTelemetryValue(
                text = if (!ready) "..." else telemetry.activeProfile,
                color = contentColor,
                fontSize = valueSize
            )
            Text(
                text = uptimeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        SpaceTelemetryCard(
            index = 3,
            count = 4,
            tone = rootTone,
            badgeShape = rootShape,
            badgePressedShape = rootPressedShape,
            badgeSize = badgeSize,
            badgeSpin = -42f,
            label = spaceLabel("Akses root", "Root access"),
            horizontalPadding = padH,
            verticalPadding = padV,
            innerGap = innerGap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            badgeContent = { tint ->
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        ) { contentColor, mutedColor ->
            SpaceTelemetryValue(
                text = when {
                    !ready -> "..."
                    telemetry.rootGranted -> spaceLabel("Aktif", "Granted")
                    else -> spaceLabel("Ditolak", "Denied")
                },
                color = if (ready && !telemetry.rootGranted) scheme.error else contentColor,
                fontSize = valueSize
            )
            Text(
                text = if (!ready) spaceLabel("Memeriksa", "Checking") else telemetry.rootProvider,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpaceTelemetryCard(
    index: Int,
    count: Int,
    tone: TelemetryTone,
    badgeShape: RoundedPolygon,
    badgePressedShape: RoundedPolygon,
    badgeSize: Dp,
    badgeSpin: Float,
    label: String,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    innerGap: Dp,
    modifier: Modifier = Modifier,
    trailingLabel: String = "",
    trailingColor: Color = Color.Unspecified,
    badgeContent: @Composable BoxScope.(tint: Color) -> Unit,
    content: @Composable ColumnScope.(contentColor: Color, mutedColor: Color) -> Unit
) {
    val motion = MaterialTheme.motionScheme
    val colorSpec = motion.defaultEffectsSpec<Color>()
    var pressed by remember { mutableStateOf(false) }
    val pressState = animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceTelemetryPress"
    )
    val containerState = animateColorAsState(
        targetValue = tone.container,
        animationSpec = colorSpec,
        label = "spaceTelemetryContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = tone.content,
        animationSpec = colorSpec,
        label = "spaceTelemetryContent"
    )
    val mutedColor by animateColorAsState(
        targetValue = tone.muted,
        animationSpec = colorSpec,
        label = "spaceTelemetryMuted"
    )
    val onBadgeColor by animateColorAsState(
        targetValue = tone.onBadge,
        animationSpec = colorSpec,
        label = "spaceTelemetryOnBadge"
    )

    val restStartCorner = if (count <= 1 || index == 0) 20.dp else 4.dp
    val restEndCorner = if (count <= 1 || index == count - 1) 20.dp else 4.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                val rawK = pressState.value
                val clampedK = rawK.coerceIn(0f, 1f)
                val scale = (1f - 0.038f * rawK.coerceIn(-0.15f, 1.2f)).coerceIn(0.90f, 1.02f)
                val startRadius = lerp(restStartCorner, 12.dp, clampedK).coerceAtLeast(0.dp)
                val endRadius = lerp(restEndCorner, 12.dp, clampedK).coerceAtLeast(0.dp)
                scaleX = scale
                scaleY = scale
                shape = RoundedCornerShape(
                    topStart = startRadius,
                    bottomStart = startRadius,
                    topEnd = endRadius,
                    bottomEnd = endRadius
                )
                clip = true
            }
            .drawBehind {
                drawRect(containerState.value)
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                        }
                    }
                )
            }
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(innerGap)
        ) {
            SpaceMorphBadge(
                shape = badgeShape,
                pressedShape = badgePressedShape,
                color = tone.badge,
                size = badgeSize,
                engaged = { pressState.value },
                spin = badgeSpin
            ) {
                badgeContent(onBadgeColor)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (trailingLabel.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = trailingLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = if (trailingColor != Color.Unspecified) trailingColor else mutedColor,
                            maxLines = 1
                        )
                    }
                }

                content(contentColor, mutedColor)
            }
        }
    }
}

@Composable
private fun SpaceMorphBadge(
    shape: RoundedPolygon,
    pressedShape: RoundedPolygon,
    color: Color,
    size: Dp,
    engaged: () -> Float,
    spin: Float,
    content: @Composable BoxScope.() -> Unit
) {
    val motion = MaterialTheme.motionScheme
    val swapSpec = motion.slowSpatialSpec<Float>()
    val tintState = animateColorAsState(
        targetValue = color,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceMorphTint"
    )

    var currentShape by remember { mutableStateOf(shape) }
    var swapMorph by remember { mutableStateOf(Morph(shape, shape)) }
    var pressMorph by remember(pressedShape) { mutableStateOf(Morph(currentShape, pressedShape)) }
    val swap = remember { Animatable(1f) }
    var turns by remember { mutableIntStateOf(0) }
    val turnState = animateFloatAsState(
        targetValue = turns * 120f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 180f),
        label = "spaceMorphTurn"
    )

    LaunchedEffect(shape, pressedShape) {
        if (shape === currentShape) {
            pressMorph = Morph(shape, pressedShape)
            return@LaunchedEffect
        }
        swapMorph = Morph(currentShape, shape)
        pressMorph = Morph(shape, pressedShape)
        currentShape = shape
        turns += 1
        swap.snapTo(0f)
        swap.animateTo(1f, swapSpec)
    }

    val path = remember { Path() }
    val matrix = remember { Matrix() }

    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                if (this.size.width <= 0f || this.size.height <= 0f) return@drawBehind
                val rawEngaged = engaged()
                val morph: Morph
                val progress: Float
                if (swap.isRunning) {
                    morph = swapMorph
                    progress = swap.value.coerceIn(0f, 1f)
                } else {
                    morph = pressMorph
                    progress = rawEngaged.coerceIn(0f, 1f)
                }
                path.rewind()
                val outline = morph.toPath(progress, path)
                matrix.reset()
                matrix.scale(this.size.width, this.size.height)
                outline.transform(matrix)
                rotate(turnState.value + rawEngaged * spin) {
                    drawPath(outline, tintState.value)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val scale = (1f + 0.10f * engaged().coerceIn(-0.15f, 1.2f)).coerceIn(0.95f, 1.15f)
                scaleX = scale
                scaleY = scale
            },
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
private fun SpaceTelemetryValue(
    text: String,
    color: Color,
    fontSize: TextUnit,
    letterSpacing: TextUnit = TextUnit.Unspecified
) {
    val motion = MaterialTheme.motionScheme
    val spatial = motion.defaultSpatialSpec<IntOffset>()
    val effects = motion.defaultEffectsSpec<Float>()

    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(spatial) { it / 3 } + fadeIn(effects))
                .togetherWith(slideOutVertically(spatial) { -it / 3 } + fadeOut(effects))
                .using(SizeTransform(clip = false))
        },
        label = "spaceTelemetryValue"
    ) { value ->
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = letterSpacing,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal suspend fun readSpaceTelemetry(context: Context): SpaceTelemetrySnapshot {
    val hasRootFast = runCatching { RootUtil.checkRootAccess() }.getOrDefault(false)
    val cmd = "echo UID=\$(id -u 2>/dev/null); " +
        "echo PID=\$(pidof luminad 2>/dev/null); " +
        "echo PROF=\$(getprop sys.lumina.profile 2>/dev/null); " +
        "if [ -d /data/adb/ksu ]; then echo MGR=KernelSU; " +
        "elif [ -d /data/adb/ap ]; then echo MGR=APatch; " +
        "elif [ -d /data/adb/magisk ]; then echo MGR=Magisk; " +
        "else echo MGR=Superuser; fi"

    val output = runCatching {
        val process = ProcessBuilder("su", "-c", cmd)
            .redirectErrorStream(true)
            .start()
        val raw = process.inputStream.bufferedReader().use { it.readText() }
        if (!process.waitFor(2, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            ""
        } else if (process.exitValue() == 0) {
            raw
        } else {
            ""
        }
    }.getOrDefault("")

    var uid = ""
    var pid = ""
    var profile = ""
    var manager = ""
    output.lineSequence().forEach { line ->
        when {
            line.startsWith("UID=") -> uid = line.removePrefix("UID=").trim()
            line.startsWith("PID=") -> pid = line.removePrefix("PID=").trim().substringBefore(' ')
            line.startsWith("PROF=") -> profile = line.removePrefix("PROF=").trim()
            line.startsWith("MGR=") -> manager = line.removePrefix("MGR=").trim()
        }
    }

    val rootGranted = uid == "0" || hasRootFast
    val resolvedProfile = profile.ifEmpty {
        runCatching {
            val proc = ProcessBuilder("getprop", "sys.lumina.profile")
                .redirectErrorStream(true)
                .start()
            val raw = proc.inputStream.bufferedReader().use { it.readText() }.trim()
            if (!proc.waitFor(1, TimeUnit.SECONDS)) proc.destroyForcibly()
            raw
        }.getOrDefault("")
    }.ifEmpty { "Unknown" }

    val batteryIntent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val tempTenth = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val tempC = if (tempTenth > 0) tempTenth / 10f else null

    return SpaceTelemetrySnapshot(
        isReady = true,
        daemonPid = pid.takeIf { it.isNotEmpty() },
        tempC = tempC,
        activeProfile = resolvedProfile,
        rootGranted = rootGranted,
        rootProvider = if (rootGranted) manager.ifEmpty { "uid=0" } else spaceLabel("Izin ditolak", "Not granted")
    )
}

private fun formatSpaceUptime(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val days = safe / 86_400L
    val hours = (safe % 86_400L) / 3_600L
    val minutes = (safe % 3_600L) / 60L
    val seconds = safe % 60L
    return if (days > 0L) {
        "${days}d ${hours}h ${minutes}m"
    } else {
        "${hours}h ${minutes}m ${seconds}s"
    }
}
