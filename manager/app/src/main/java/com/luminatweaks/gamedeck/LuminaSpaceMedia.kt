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

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private object MediaMorphShapes {
    val Circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val Cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
}

internal data class SpacePillMediaState(
    val visible: Boolean,
    val title: String,
    val subtitle: String,
    val albumArt: Bitmap?,
    val isPlaying: Boolean,
    val isLuminaSource: Boolean
)

@Composable
internal fun SpaceMediaPill(
    state: SpacePillMediaState,
    showSkipButtons: Boolean,
    compact: Boolean,
    forceCollapse: Boolean,
    onInteractionTick: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f
    val containerColor = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.84f else 0.88f)
    val artBitmap = remember(state.albumArt) {
        state.albumArt?.takeIf { !it.isRecycled }?.asImageBitmap()
    }

    var expanded by remember { mutableStateOf(false) }
    var touchNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(forceCollapse) {
        if (forceCollapse) {
            expanded = false
        }
    }

    LaunchedEffect(expanded, touchNonce, forceCollapse) {
        if (expanded && !forceCollapse) {
            delay(5500L)
            expanded = false
        }
    }

    val collapsedInteraction = remember { MutableInteractionSource() }
    val collapsedPressed by collapsedInteraction.collectIsPressedAsState()
    val collapsedScale by animateFloatAsState(
        targetValue = if (!expanded && collapsedPressed) 0.90f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceMediaCollapsedScale"
    )
    val pillRadius by animateDpAsState(
        targetValue = if (!expanded && collapsedPressed) 13.dp else 19.dp,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "spaceMediaPillRadius"
    )

    AnimatedVisibility(
        visible = state.visible,
        modifier = modifier,
        enter = fadeIn(motion.defaultEffectsSpec<Float>()) +
            scaleIn(motion.defaultSpatialSpec<Float>(), initialScale = 0.88f),
        exit = fadeOut(motion.defaultEffectsSpec<Float>()) +
            scaleOut(motion.defaultSpatialSpec<Float>(), targetScale = 0.88f)
    ) {
        val pillShape = RoundedCornerShape(pillRadius.coerceAtLeast(0.dp))
        Row(
            modifier = Modifier
                .height(38.dp)
                .graphicsLayer {
                    scaleX = collapsedScale
                    scaleY = collapsedScale
                }
                .clip(pillShape)
                .background(containerColor)
                .animateContentSize(animationSpec = motion.defaultSpatialSpec<IntSize>())
                .then(
                    if (!expanded) {
                        Modifier.clickable(
                            interactionSource = collapsedInteraction,
                            indication = null,
                            onClick = {
                                onInteractionTick()
                                expanded = true
                                touchNonce += 1
                            }
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(
                    start = 5.dp,
                    end = if (expanded) 6.dp else 5.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (expanded) 8.dp else 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .then(
                        if (expanded) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    onInteractionTick()
                                    expanded = false
                                }
                            )
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (artBitmap != null && !state.isLuminaSource) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            bitmap = artBitmap,
                            contentDescription = state.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                        if (state.isPlaying && !expanded) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHigh)
                                    .padding(1.5.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary)
                            )
                        }
                    }
                } else {
                    SpaceMediaMorphBadge(
                        isPlaying = state.isPlaying,
                        size = 28.dp,
                        iconSize = 15.dp,
                        activeContainer = scheme.primary,
                        activeContent = scheme.onPrimary,
                        idleContainer = scheme.primaryContainer,
                        idleContent = scheme.onPrimaryContainer
                    )
                }
            }

            if (expanded) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 68.dp, max = if (compact) 118.dp else 164.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                expanded = false
                                onOpenAudioSettings()
                            }
                        ),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.subtitle.isNotBlank()) {
                        Text(
                            text = state.subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (showSkipButtons && !compact) {
                        SpaceMediaActionButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = spaceLabel("Sebelumnya", "Previous"),
                            tint = scheme.onSurfaceVariant,
                            size = 26.dp,
                            iconSize = 17.dp,
                            onClick = {
                                touchNonce += 1
                                onPrevious()
                            }
                        )
                    }

                    SpaceMediaPlayButton(
                        isPlaying = state.isPlaying,
                        size = 28.dp,
                        iconSize = 16.dp,
                        onClick = {
                            touchNonce += 1
                            onPlayPause()
                        }
                    )

                    if (showSkipButtons) {
                        SpaceMediaActionButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = spaceLabel("Berikutnya", "Next"),
                            tint = scheme.onSurfaceVariant,
                            size = 26.dp,
                            iconSize = 17.dp,
                            onClick = {
                                touchNonce += 1
                                onNext()
                            }
                        )
                    }

                    SpaceMediaActionButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = spaceLabel("Pengaturan Audio", "Audio Settings"),
                        tint = scheme.primary,
                        size = 26.dp,
                        iconSize = 15.dp,
                        onClick = {
                            expanded = false
                            onOpenAudioSettings()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpaceMediaMorphBadge(
    isPlaying: Boolean,
    size: Dp,
    iconSize: Dp,
    activeContainer: Color,
    activeContent: Color,
    idleContainer: Color,
    idleContent: Color
) {
    val motion = MaterialTheme.motionScheme
    val morphProgress = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec<Float>(),
        label = "spaceMediaMorphProgress"
    )
    val bgState = animateColorAsState(
        targetValue = if (isPlaying) activeContainer else idleContainer,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceMediaMorphBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (isPlaying) activeContent else idleContent,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceMediaMorphFg"
    )

    val spinDeg = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (isActive) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
                    spinDeg.floatValue = (spinDeg.floatValue + dt * 26f) % 360f
                }
                lastNs = frameNs
            }
        }
    }

    val morph = remember { Morph(MediaMorphShapes.Circle, MediaMorphShapes.Cookie9) }
    val path = remember { Path() }
    val matrix = remember { Matrix() }

    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                if (this.size.width <= 0f || this.size.height <= 0f) return@drawBehind
                path.rewind()
                val outline = morph.toPath(morphProgress.value.coerceIn(0f, 1f), path)
                matrix.reset()
                matrix.scale(this.size.width, this.size.height)
                outline.transform(matrix)
                rotate(spinDeg.floatValue) {
                    drawPath(outline, bgState.value)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
internal fun SpaceMediaPlayButton(
    isPlaying: Boolean,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceMediaPlayScale"
    )
    val radius by animateDpAsState(
        targetValue = if (pressed || isPlaying) size * 0.34f else size / 2f,
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "spaceMediaPlayRadius"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPlaying) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceMediaPlayBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (isPlaying) scheme.onPrimary else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "spaceMediaPlayFg"
    )
    val shape = RoundedCornerShape(radius.coerceAtLeast(0.dp))

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        val effects = motion.defaultEffectsSpec<Float>()
        val spatial = motion.fastSpatialSpec<Float>()
        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
                (fadeIn(effects) + scaleIn(spatial, initialScale = 0.65f))
                    .togetherWith(fadeOut(effects) + scaleOut(spatial, targetScale = 0.65f))
            },
            label = "spaceMediaPlayIcon"
        ) { playing ->
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = spaceLabel(
                    if (playing) "Jeda" else "Putar",
                    if (playing) "Pause" else "Play"
                ),
                tint = fgColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
internal fun SpaceMediaActionButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "spaceMediaActionScale"
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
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
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
