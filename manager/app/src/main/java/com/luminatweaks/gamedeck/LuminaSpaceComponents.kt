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
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntSize
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private object BrandMorphShapes {
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
    val Clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
}

@Composable
internal fun SpaceBrandHeader(
    inSettings: Boolean,
    sectionLabel: String?,
    activeIndex: Int,
    totalGames: Int,
    accentColor: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val containerColor = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceBrandScale"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) 13.dp else 19.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "spaceBrandRadius"
    )
    val morphProgress = animateFloatAsState(
        targetValue = if (inSettings) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "spaceBrandMorph"
    )
    val emblemRotation = animateFloatAsState(
        targetValue = if (inSettings) 45f else 0f,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "spaceBrandRot"
    )
    val emblemTargetColor = when {
        inSettings -> scheme.secondary
        accentColor != null -> lerp(scheme.primary, accentColor, 0.35f)
        else -> scheme.primary
    }
    val emblemColorState = animateColorAsState(
        targetValue = emblemTargetColor,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceBrandEmblemBg"
    )
    val emblemFg by animateColorAsState(
        targetValue = if (inSettings) scheme.onSecondary else scheme.onPrimary,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceBrandEmblemFg"
    )

    val morph = remember { Morph(BrandMorphShapes.Cookie9, BrandMorphShapes.Clover4) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }

    val badgeText = when {
        inSettings && !sectionLabel.isNullOrBlank() -> sectionLabel
        !inSettings && totalGames > 0 -> "$activeIndex/$totalGames"
        else -> null
    }

    Row(
        modifier = modifier
            .height(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)))
            .background(containerColor)
            .animateContentSize(animationSpec = motion.defaultSpatialSpec<IntSize>())
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(start = 5.dp, end = if (badgeText != null) 7.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .drawBehind {
                    if (size.width <= 0f || size.height <= 0f) return@drawBehind
                    path.rewind()
                    val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), path)
                    matrix.reset()
                    matrix.scale(size.width, size.height)
                    outline.transform(matrix)
                    rotate(emblemRotation.value) {
                        drawPath(outline, emblemColorState.value)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val effects = motion.defaultEffectsSpec<Float>()
            val spatial = motion.fastSpatialSpec<Float>()
            AnimatedContent(
                targetState = inSettings,
                transitionSpec = {
                    (fadeIn(effects) + scaleIn(spatial, initialScale = 0.65f))
                        .togetherWith(fadeOut(effects) + scaleOut(spatial, targetScale = 0.65f))
                },
                label = "spaceBrandIcon"
            ) { settingsMode ->
                Icon(
                    imageVector = if (settingsMode) Icons.Rounded.Tune else Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = emblemFg,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Lumina",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1
            )
            Text(
                text = "Space",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.primary,
                maxLines = 1
            )
        }

        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (inSettings) {
                            scheme.secondaryContainer
                        } else {
                            scheme.primary.copy(alpha = if (isDark) 0.20f else 0.14f)
                        }
                    )
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (inSettings) scheme.onSecondaryContainer else scheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun SpaceTopSearchPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val containerColor = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceSearchPillScale"
    )
    val radius by animateDpAsState(
        targetValue = if (pressed) 13.dp else 19.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "spaceSearchPillRadius"
    )

    Row(
        modifier = modifier
            .height(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp)))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(start = 11.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = spaceLabel("Cari aplikasi", "Search apps"),
            tint = scheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = spaceLabel("Cari game...", "Search games..."),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
internal fun SpaceStatusReadout(
    status: SpaceStatusSnapshot,
    config: SpaceControlConfig = SpaceControlConfig(),
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val containerColor = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    val muted = scheme.onSurfaceVariant
    val strong = scheme.onSurface

    val showNet = config.showNetwork && status.networkType != SpaceNetworkType.UNKNOWN
    val showVol = config.showVolume
    val showDnd = config.showDnd && status.isDndActive
    val showClock = config.showClock
    val showBatt = config.showBattery
    val hasAnyItem = showNet || showVol || showDnd || showClock || showBatt

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceStatusPillScale"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) 13.dp else 19.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "spaceStatusPillRadius"
    )

    AnimatedVisibility(
        visible = config.showStatusPill && hasAnyItem,
        modifier = modifier,
        enter = fadeIn(motion.defaultEffectsSpec<Float>()) +
            scaleIn(motion.defaultSpatialSpec<Float>(), initialScale = 0.92f),
        exit = fadeOut(motion.defaultEffectsSpec<Float>()) +
            scaleOut(motion.defaultSpatialSpec<Float>(), targetScale = 0.92f)
    ) {
        val pillShape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
        Row(
            modifier = Modifier
                .height(38.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(pillShape)
                .background(containerColor)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showDnd) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = "DND",
                    tint = scheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }

            if (showNet) {
                val netIcon = when (status.networkType) {
                    SpaceNetworkType.WIFI -> Icons.Rounded.Wifi
                    SpaceNetworkType.CELLULAR -> Icons.Rounded.SignalCellularAlt
                    else -> Icons.Rounded.WifiOff
                }
                Icon(
                    imageVector = netIcon,
                    contentDescription = null,
                    tint = if (status.networkType == SpaceNetworkType.NONE) scheme.error else muted,
                    modifier = Modifier.size(14.dp)
                )
            }

            if (showVol) {
                Icon(
                    imageVector = if (status.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = if (status.isMuted) scheme.error else muted,
                    modifier = Modifier.size(14.dp)
                )
            }

            val hasLeftIcons = showDnd || showNet || showVol
            val hasRightReadout = showClock || showBatt
            if (hasLeftIcons && hasRightReadout) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(muted.copy(alpha = 0.24f))
                )
            }

            if (showClock) {
                Text(
                    text = status.timeText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = strong,
                    maxLines = 1
                )
            }

            if (showBatt) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = if (status.isCharging) {
                            Icons.Rounded.BatteryChargingFull
                        } else {
                            Icons.Outlined.BatteryStd
                        },
                        contentDescription = null,
                        tint = when {
                            status.isCharging -> scheme.primary
                            status.batteryPercent <= 15 -> scheme.error
                            else -> muted
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${status.batteryPercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = muted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpaceSettingsButton(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val restContainer = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val containerColor by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else restContainer,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceSettingsBtnBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceSettingsBtnTint"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceSettingsBtnScale"
    )
    val radius by animateDpAsState(
        targetValue = if (pressed || active) 12.dp else 19.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "spaceSettingsBtnRadius"
    )
    val rotation by animateFloatAsState(
        targetValue = if (active) 90f else 0f,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "spaceSettingsBtnRot"
    )

    Box(
        modifier = modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp)))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = spaceLabel("Pengaturan Space", "Space Settings"),
            tint = iconTint,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = rotation }
        )
    }
}

@Composable
internal fun SpaceHeroTitleBlock(
    entry: SpaceGameEntry,
    index: Int,
    dragOffsetPx: Float,
    compactHeight: Boolean,
    accentColor: Color?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val slideEnterPx = with(density) { 28.dp.roundToPx() }
    val slideExitPx = with(density) { 18.dp.roundToPx() }
    val dotTint by animateColorAsState(
        targetValue = when {
            accentColor != null -> lerp(scheme.primary, accentColor, 0.35f)
            entry.liteEnabled -> scheme.secondary
            else -> scheme.primary
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = 450f),
        label = "spaceHeroDotTint"
    )

    AnimatedContent(
        targetState = HeroTransitionState(
            index = index,
            packageName = entry.app.packageName,
            name = entry.app.name,
            liteEnabled = entry.liteEnabled,
            refreshRateLabel = entry.refreshRateLabel
        ),
        transitionSpec = {
            if (targetState.packageName == initialState.packageName) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val direction = if (targetState.index >= initialState.index) 1 else -1
                val enter = fadeIn(
                    animationSpec = tween(durationMillis = 150, delayMillis = 65, easing = LinearEasing)
                ) + slideInHorizontally(
                    animationSpec = spring<IntOffset>(dampingRatio = 0.86f, stiffness = 520f)
                ) { direction * slideEnterPx }
                val exit = fadeOut(
                    animationSpec = tween(durationMillis = 65, easing = LinearEasing)
                ) + slideOutHorizontally(
                    animationSpec = tween<IntOffset>(durationMillis = 65, easing = LinearEasing)
                ) { -direction * slideExitPx }
                (enter togetherWith exit).using(SizeTransform(clip = false))
            }
        },
        contentAlignment = Alignment.BottomStart,
        modifier = modifier.graphicsLayer {
            translationX = dragOffsetPx
            clip = false
        },
        label = "spaceHeroTitle"
    ) { state ->
        val modeLabel = if (state.liteEnabled) "PERFORMANCE LITE" else "PERFORMANCE"
        val metaText = if (state.refreshRateLabel != null) {
            "$modeLabel  ·  ${state.refreshRateLabel.uppercase(Locale.US)}"
        } else {
            modeLabel
        }
        val titleSize = when {
            compactHeight && state.name.length > 18 -> 26.sp
            compactHeight -> 32.sp
            state.name.length > 22 -> 28.sp
            state.name.length > 14 -> 34.sp
            else -> 40.sp
        }
        val titleLineHeight = when {
            compactHeight && state.name.length > 18 -> 30.sp
            compactHeight -> 36.sp
            state.name.length > 22 -> 32.sp
            state.name.length > 14 -> 38.sp
            else -> 44.sp
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotTint)
                )
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = scheme.onBackground.copy(alpha = 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = state.name,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = titleSize,
                    lineHeight = titleLineHeight,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SpacePlayButton(
    height: Dp,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    selectionKey: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pageBounce = remember { Animatable(1f) }
    var bounceInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(selectionKey) {
        if (!bounceInitialized) {
            bounceInitialized = true
            return@LaunchedEffect
        }
        if (selectionKey == null) return@LaunchedEffect
        pageBounce.animateTo(
            targetValue = 1.05f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 1400f)
        )
        pageBounce.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 1200f)
        )
    }

    val radius by animateDpAsState(
        targetValue = if (pressed) 16.dp else height / 2f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 700f),
        label = "spacePlayRadius"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 750f),
        label = "spacePlayScale"
    )
    val shape = RoundedCornerShape(radius.coerceAtLeast(0.dp))

    Surface(
        shape = shape,
        color = scheme.primary,
        contentColor = scheme.onPrimary,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .height(height)
            .graphicsLayer {
                val combined = scale * pageBounce.value
                scaleX = combined
                scaleY = combined
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onPlay
            )
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = spaceLabel("Mainkan", "Play"),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SpaceDockTile(
    entry: SpaceGameEntry,
    selected: Boolean,
    selectedSize: Dp,
    unselectedSize: Dp,
    indicatorWidth: Dp,
    indicatorGap: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val tileSize by animateDpAsState(
        targetValue = if (selected) selectedSize else unselectedSize,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
        label = "spaceDockTileSize"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            pressed -> 12.dp
            selected -> 20.dp
            else -> 16.dp
        },
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "spaceDockTileCorner"
    )
    val tileAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.56f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 700f),
        label = "spaceDockTileAlpha"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 750f),
        label = "spaceDockTilePress"
    )
    val indicatorHeight by animateDpAsState(
        targetValue = if (selected) 24.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "spaceDockIndicatorHeight"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = spring(dampingRatio = 1f, stiffness = 620f),
        label = "spaceDockIndicatorColor"
    )

    val safeSize = tileSize.coerceAtLeast(0.dp)
    val safeShape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
    val safeIndicatorHeight = indicatorHeight.coerceAtLeast(0.dp)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(indicatorGap)
    ) {
        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(selectedSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(safeIndicatorHeight)
                    .clip(CircleShape)
                    .background(indicatorColor)
            )
        }

        Box(
            modifier = Modifier.width(selectedSize),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(safeSize)
                    .graphicsLayer {
                        alpha = tileAlpha
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(safeShape)
                    .background(scheme.surfaceContainerHigh)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                val bmp = entry.artwork
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = entry.app.name,
                        contentScale = ContentScale.Crop,
                        modifier = if (entry.isFullBleed) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        }
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = entry.app.name,
                        tint = scheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpaceDockAddTile(
    active: Boolean,
    size: Dp,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val cornerRadius by animateDpAsState(
        targetValue = if (pressed || active) 12.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "spaceDockAddCorner"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 750f),
        label = "spaceDockAddScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (active) {
            scheme.primaryContainer
        } else {
            scheme.surfaceContainerHighest.copy(alpha = 0.72f)
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = 650f),
        label = "spaceDockAddContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) {
            scheme.onPrimaryContainer
        } else {
            scheme.onSurface.copy(alpha = 0.86f)
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = 650f),
        label = "spaceDockAddContent"
    )
    val shape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = spaceLabel("Tambah aplikasi", "Add apps"),
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
internal fun SpaceEmptyState(
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val buttonRadius by animateDpAsState(
        targetValue = if (pressed) 14.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 700f),
        label = "spaceEmptyBtnRadius"
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 750f),
        label = "spaceEmptyBtnScale"
    )
    val buttonShape = RoundedCornerShape(buttonRadius.coerceAtLeast(0.dp))

    Column(
        modifier = modifier.widthIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = spaceLabel("Belum ada game aktif", "No active games"),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = scheme.onBackground
        )
        Text(
            text = spaceLabel(
                "Tambahkan game atau aplikasi untuk menampilkannya di sini.",
                "Add games or apps to display them here."
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onBackground.copy(alpha = 0.68f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = buttonShape,
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .height(44.dp)
                .graphicsLayer {
                    scaleX = buttonScale
                    scaleY = buttonScale
                }
                .clip(buttonShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onAddClick
                )
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = spaceLabel("Tambah aplikasi", "Add apps"),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1
                )
            }
        }
    }
}
