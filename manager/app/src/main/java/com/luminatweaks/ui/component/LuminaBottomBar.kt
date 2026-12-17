// Copyright (C) 2026 kimal
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import com.luminatweaks.ui.theme.LocalGlassBlurSettings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

private data class NavTab(
    val icon: ImageVector,
    val labelRes: Int
)

private val navTabs = listOf(
    NavTab(Icons.Rounded.Home, R.string.nav_home),
    NavTab(Icons.Rounded.Apps, R.string.nav_apps),
    NavTab(Icons.Rounded.Tune, R.string.nav_tweaks),
    NavTab(Icons.Rounded.Settings, R.string.nav_settings)
)

@Composable
fun LuminaBottomBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val isFloating = LocalFloatingNavBar.current

    if (isFloating) {
        LuminaFloatingDock(
            selectedTab = selectedTab.coerceIn(0, navTabs.lastIndex),
            onTabSelected = onTabSelected
        )
    } else {
        ShortNavigationBar(
            containerColor = MaterialTheme.colorScheme.background
        ) {
            LuminaBottomBarItems(selectedTab = selectedTab, onTabSelected = onTabSelected)
        }
    }
}

@Composable
private fun LuminaFloatingDock(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val blurSettings = LocalGlassBlurSettings.current
    val appHazeState = LocalAppHazeState.current
    val useGlass = blurSettings.enabled && appHazeState != null
    val pillBaseColor = scheme.surfaceContainer

    val currentSelected by rememberUpdatedState(selectedTab)
    val currentOnSelect by rememberUpdatedState(onTabSelected)

    var pressedTab by remember { mutableIntStateOf(-1) }
    var reselectTarget by remember { mutableIntStateOf(-1) }
    var reselectCounter by remember { mutableIntStateOf(0) }

    val tabLefts = remember { FloatArray(navTabs.size) }
    val tabWidths = remember { FloatArray(navTabs.size) }

    val animatedIndex by animateFloatAsState(
        targetValue = selectedTab.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = 380f
        ),
        label = "floatingDockSlideIndex"
    )

    val expandProgresses = navTabs.indices.map { idx ->
        animateFloatAsState(
            targetValue = if (selectedTab == idx) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = 410f
            ),
            label = "floatingTabExpand_$idx"
        ).value.coerceIn(0f, 1f)
    }

    val pressScales = navTabs.indices.map { idx ->
        animateFloatAsState(
            targetValue = if (pressedTab == idx) 0.91f else 1f,
            animationSpec = spring(
                dampingRatio = 0.65f,
                stiffness = 520f
            ),
            label = "floatingTabPress_$idx"
        ).value
    }

    val clampedIdx = animatedIndex.coerceIn(0f, navTabs.lastIndex.toFloat())
    val frac = clampedIdx - floor(clampedIdx)
    val travelArc = sin(frac * PI.toFloat()).coerceIn(0f, 1f)

    fun resolveTabAt(xPx: Float): Int {
        for (i in navTabs.indices) {
            val l = tabLefts[i]
            val r = l + tabWidths[i]
            if (xPx >= l && xPx <= r) return i
        }
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (i in navTabs.indices) {
            val center = tabLefts[i] + tabWidths[i] * 0.5f
            val d = abs(xPx - center)
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }
        return best
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.wrapContentWidth(),
            shape = CircleShape,
            color = if (useGlass) Color.Transparent else pillBaseColor,
            tonalElevation = if (useGlass) 0.dp else 4.dp,
            shadowElevation = if (useGlass) 5.dp else 10.dp
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .luminaGlassSurface(
                        hazeState = appHazeState,
                        baseColor = pillBaseColor,
                        blurSettings = blurSettings
                    )
                    .padding(6.dp)
                    .pointerInput(Unit) {
                        val slopPx = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            var lastX = startX
                            var lastY = down.position.y
                            var isScrubbing = false
                            val downTab = resolveTabAt(startX)
                            pressedTab = downTab

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                lastX = change.position.x
                                lastY = change.position.y
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                if (!isScrubbing && abs(lastX - startX) > slopPx) {
                                    isScrubbing = true
                                }
                                if (isScrubbing) {
                                    change.consume()
                                    val hovered = resolveTabAt(lastX)
                                    pressedTab = hovered
                                    if (hovered != currentSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnSelect(hovered)
                                    }
                                }
                            }

                            pressedTab = -1
                            if (!isScrubbing) {
                                val insideY = lastY >= -24f && lastY <= size.height + 24f
                                if (insideY) {
                                    val target = resolveTabAt(lastX)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (target == currentSelected) {
                                        reselectTarget = target
                                        reselectCounter += 1
                                    } else {
                                        currentOnSelect(target)
                                    }
                                }
                            }
                        }
                    }
            ) {
                Layout(
                    content = {
                        FloatingLiquidPill(
                            travelArc = travelArc,
                            pressScale = if (pressedTab == selectedTab) pressScales[selectedTab] else 1f
                        )

                        navTabs.forEachIndexed { index, tab ->
                            val overlap = (1f - abs(animatedIndex - index.toFloat())).coerceIn(0f, 1f)
                            val iconTint = lerp(scheme.onSurfaceVariant, scheme.onPrimary, overlap)
                            FloatingTabIcon(
                                index = index,
                                icon = tab.icon,
                                contentDescription = stringResource(tab.labelRes),
                                selected = selectedTab == index,
                                reselectPulse = if (reselectTarget == index) reselectCounter else 0,
                                tint = iconTint,
                                pressScale = pressScales[index]
                            )
                        }

                        navTabs.forEachIndexed { index, tab ->
                            FloatingTabLabel(
                                text = stringResource(tab.labelRes),
                                progress = expandProgresses[index],
                                color = scheme.onPrimary,
                                pressScale = pressScales[index]
                            )
                        }
                    }
                ) { measurables, constraints ->
                    val count = navTabs.size
                    val barHeight = 52.dp.roundToPx()
                    val idleTabW = 50.dp.roundToPx()
                    val itemGap = 4.dp.roundToPx()
                    val activePadH = 16.dp.roundToPx()
                    val iconLabelGap = 8.dp.roundToPx()

                    val indicatorMeasurable = measurables[0]
                    val iconPlaceables = List(count) { i ->
                        measurables[1 + i].measure(Constraints())
                    }
                    val labelPlaceables = List(count) { i ->
                        measurables[1 + count + i].measure(Constraints())
                    }

                    val expandedWidths = FloatArray(count) { i ->
                        val natural = activePadH * 2 + iconPlaceables[i].width + iconLabelGap + labelPlaceables[i].width
                        maxOf(idleTabW, natural).toFloat()
                    }

                    val currentWidths = FloatArray(count) { i ->
                        idleTabW + (expandedWidths[i] - idleTabW) * expandProgresses[i]
                    }

                    var rawTotal = itemGap * (count - 1).toFloat()
                    for (i in 0 until count) rawTotal += currentWidths[i]

                    val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else rawTotal
                    val scaleFit = if (rawTotal > maxW && rawTotal > 0f) maxW / rawTotal else 1f

                    val fittedGap = itemGap * scaleFit
                    var cursorX = 0f
                    for (i in 0 until count) {
                        val w = currentWidths[i] * scaleFit
                        tabLefts[i] = cursorX
                        tabWidths[i] = w
                        cursorX += w + fittedGap
                    }
                    val totalW = (cursorX - fittedGap).roundToInt().coerceAtLeast(1)

                    val a = floor(clampedIdx).toInt().coerceIn(0, count - 1)
                    val b = (a + 1).coerceIn(0, count - 1)
                    val f = clampedIdx - a

                    var pillLeft = tabLefts[a] + (tabLefts[b] - tabLefts[a]) * f
                    var pillRight = (tabLefts[a] + tabWidths[a]) + ((tabLefts[b] + tabWidths[b]) - (tabLefts[a] + tabWidths[a])) * f

                    val stretchPx = 6.dp.toPx() * travelArc
                    pillLeft -= stretchPx * 0.5f
                    pillRight += stretchPx * 0.5f

                    val edgeOvershoot = when {
                        animatedIndex < 0f -> animatedIndex.coerceAtLeast(-0.14f) * 18.dp.toPx()
                        animatedIndex > (count - 1).toFloat() -> (animatedIndex - (count - 1).toFloat()).coerceAtMost(0.14f) * 18.dp.toPx()
                        else -> 0f
                    }
                    pillLeft = (pillLeft + edgeOvershoot).coerceIn(0f, (totalW - 36).coerceAtLeast(0).toFloat())
                    pillRight = (pillRight + edgeOvershoot).coerceIn(pillLeft + 36f, totalW.toFloat())
                    val pillW = (pillRight - pillLeft).roundToInt().coerceAtLeast(1)

                    val indicatorPlaceable = indicatorMeasurable.measure(
                        Constraints.fixed(pillW, barHeight)
                    )

                    layout(totalW, barHeight) {
                        indicatorPlaceable.placeRelative(
                            x = pillLeft.roundToInt(),
                            y = 0
                        )

                        for (i in 0 until count) {
                            val iconP = iconPlaceables[i]
                            val labelP = labelPlaceables[i]
                            val p = expandProgresses[i]
                            val slotL = tabLefts[i]
                            val slotW = tabWidths[i]
                            val gapPx = iconLabelGap * scaleFit
                            val visibleLabelW = labelP.width * p
                            val contentW = iconP.width + (gapPx + labelP.width) * p

                            val iconX = (slotL + (slotW - contentW) * 0.5f).roundToInt()
                            val iconY = ((barHeight - iconP.height) * 0.5f).roundToInt()
                            iconP.placeRelative(x = iconX, y = iconY)

                            if (p > 0.06f && visibleLabelW > 1f) {
                                val labelX = (iconX + iconP.width + gapPx).roundToInt()
                                val labelY = ((barHeight - labelP.height) * 0.5f).roundToInt()
                                labelP.placeRelative(x = labelX, y = labelY)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingLiquidPill(
    travelArc: Float,
    pressScale: Float
) {
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = (1f + 0.025f * travelArc) * pressScale
                scaleY = (1f - 0.11f * travelArc) * pressScale
            }
            .clip(CircleShape)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primary,
                            lerp(primary, scheme.primaryContainer, 0.14f)
                        )
                    ),
                    cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                )
            }
    )
}

@Composable
private fun FloatingTabIcon(
    index: Int,
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    reselectPulse: Int,
    tint: Color,
    pressScale: Float
) {
    val rotAnim = remember { Animatable(0f) }
    val hopAnim = remember { Animatable(0f) }
    val popAnim = remember { Animatable(1f) }
    var initialized by remember { mutableIntStateOf(0) }

    val baseScale by animateFloatAsState(
        targetValue = if (selected) 1.0f else 0.92f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "floatingIconBaseScale_$index"
    )

    LaunchedEffect(selected, reselectPulse) {
        if (initialized == 0) {
            initialized = 1
            return@LaunchedEffect
        }
        if (!selected) return@LaunchedEffect

        when (index) {
            0 -> {
                launch {
                    hopAnim.animateTo(-5f, tween(110, easing = FastOutSlowInEasing))
                    hopAnim.animateTo(
                        0f,
                        spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium)
                    )
                }
                launch {
                    popAnim.animateTo(1.16f, tween(95, easing = FastOutSlowInEasing))
                    popAnim.animateTo(
                        1f,
                        spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium)
                    )
                }
            }
            1 -> {
                launch {
                    val targetRot = ((rotAnim.value / 90f).roundToInt() + 1) * 90f
                    rotAnim.animateTo(
                        targetRot,
                        spring(dampingRatio = 0.62f, stiffness = 360f)
                    )
                }
                launch {
                    popAnim.animateTo(1.15f, tween(90, easing = FastOutSlowInEasing))
                    popAnim.animateTo(
                        1f,
                        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                    )
                }
            }
            2 -> {
                launch {
                    rotAnim.animateTo(-16f, tween(80, easing = FastOutSlowInEasing))
                    rotAnim.animateTo(13f, tween(95, easing = FastOutSlowInEasing))
                    rotAnim.animateTo(
                        0f,
                        spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
                    )
                }
                launch {
                    popAnim.animateTo(1.18f, tween(90, easing = FastOutSlowInEasing))
                    popAnim.animateTo(
                        1f,
                        spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium)
                    )
                }
            }
            else -> {
                launch {
                    val targetRot = ((rotAnim.value / 120f).roundToInt() + 1) * 120f
                    rotAnim.animateTo(
                        targetRot,
                        spring(dampingRatio = 0.68f, stiffness = 300f)
                    )
                }
                launch {
                    popAnim.animateTo(1.14f, tween(95, easing = FastOutSlowInEasing))
                    popAnim.animateTo(
                        1f,
                        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                    )
                }
            }
        }
    }

    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier
            .size(24.dp)
            .graphicsLayer {
                val s = baseScale * popAnim.value * pressScale
                scaleX = s
                scaleY = s
                rotationZ = rotAnim.value
                translationY = hopAnim.value.dp.toPx()
            }
    )
}

@Composable
private fun FloatingTabLabel(
    text: String,
    progress: Float,
    color: Color,
    pressScale: Float
) {
    val labelAlpha = ((progress - 0.36f) / 0.64f).coerceIn(0f, 1f)
    val labelScale = 0.86f + 0.14f * progress

    Box(
        modifier = Modifier
            .clipToBounds()
            .graphicsLayer {
                alpha = labelAlpha
                scaleX = labelScale * pressScale
                scaleY = labelScale * pressScale
                translationX = (1f - progress) * (-10.dp.toPx())
            }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.15).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible
        )
    }
}

@Composable
private fun LuminaBottomBarItems(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    navTabs.forEachIndexed { index, tab ->
        val label = stringResource(tab.labelRes)
        ShortNavigationBarItem(
            selected = selectedTab == index,
            onClick = { onTabSelected(index) },
            icon = {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = label
                )
            },
            label = {
                Text(
                    text = label,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = ShortNavigationBarItemDefaults.colors(
                selectedIndicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedTextColorTopIconPosition = MaterialTheme.colorScheme.onSurface,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}
