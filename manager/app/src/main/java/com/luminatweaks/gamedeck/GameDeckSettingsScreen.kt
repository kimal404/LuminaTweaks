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

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks.gamedeck

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun GameDeckSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    var config by remember { mutableStateOf(GameDeckPrefs.load(context)) }
    var busy by remember { mutableStateOf(false) }
    var showLuminaSpace by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(showLuminaSpace) {
        if (!showLuminaSpace) {
            config = GameDeckPrefs.load(context)
        }
    }

    BackHandler(enabled = showLuminaSpace) {
        showLuminaSpace = false
    }

    fun save(updated: GameDeckConfig) {
        config = updated
        GameDeckPrefs.save(context, updated)
        if (updated.enabled) {
            GameDeckService.sync(context, updated)
        }
    }



    fun setEnabled(enabled: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (enabled) {
            busy = true
            scope.launch {
                val granted = GameDeckService.ensureOverlayPermission(context)
                busy = false
                if (granted) {
                    save(config.copy(enabled = true, autoGame = true))
                }
            }
        } else {
            val updated = config.copy(enabled = false, autoGame = true)
            config = updated
            GameDeckPrefs.save(context, updated)
            GameDeckService.sync(context, updated)
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    AnimatedContent(
        targetState = showLuminaSpace,
        transitionSpec = {
            if (targetState) {
                (slideInHorizontally(tween(240, easing = DeckMotion.EmphasizedDecelerate)) { it / 5 } +
                    fadeIn(tween(200, easing = DeckMotion.EmphasizedDecelerate))) togetherWith
                    (slideOutHorizontally(tween(200, easing = DeckMotion.EmphasizedAccelerate)) { -it / 8 } +
                        fadeOut(tween(140, easing = DeckMotion.EmphasizedAccelerate)))
            } else {
                (slideInHorizontally(tween(240, easing = DeckMotion.EmphasizedDecelerate)) { -it / 8 } +
                    fadeIn(tween(200, easing = DeckMotion.EmphasizedDecelerate))) togetherWith
                    (slideOutHorizontally(tween(200, easing = DeckMotion.EmphasizedAccelerate)) { it / 5 } +
                        fadeOut(tween(140, easing = DeckMotion.EmphasizedAccelerate)))
            }
        },
        label = "gameDeckSpaceTransition"
    ) { inSpace ->
        if (inSpace) {
            LuminaSpaceScreen(onBack = { showLuminaSpace = false })
        } else {
            Scaffold(
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                contentWindowInsets = WindowInsets(0.dp),
                containerColor = scheme.background,
                topBar = {
                    Box(
                        modifier = Modifier.luminaHazeHeader(
                            hazeState = hazeState,
                            surfaceColor = scheme.background,
                            overlappedFraction = scrollBehavior.state.overlappedFraction
                        )
                    ) {
                        LargeFlexibleTopAppBar(
                            title = {
                                Text(
                                    text = "Side Panel",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                LuminaBackButton(onBack = onBack, contentDescription = deckLabel("Kembali", "Back"))
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                scrolledContainerColor = Color.Transparent
                            ),
                            scrollBehavior = scrollBehavior,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        )
                    }
                }
            ) { innerPadding ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = hazeState),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + 6.dp,
                        bottom = navBottomInset + 28.dp,
                        start = 16.dp,
                        end = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "hero_stage") {
                        GameDeckHeroStage(
                            enabled = config.enabled,
                            busy = busy,
                            onToggleEnabled = { setEnabled(it) }
                        )
                    }

                    if (LUMINA_SPACE_ENABLED) {
                        item(key = "lumina_space_entry") {
                            LuminaSpaceEntryCard(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showLuminaSpace = true
                                }
                            )
                        }
                    }

                    item(key = "appearance_group") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            DeckSectionLabel(title = deckLabel("Tampilan", "Appearance"), modifier = Modifier.padding(start = 8.dp, end = 12.dp, bottom = 6.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                DeckConnectedSideSelectorRow(
                                    index = 0,
                                    count = 3,
                                    side = config.side,
                                    onSelectSide = { newSide ->
                                        if (newSide != config.side) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            save(config.copy(side = newSide))
                                        }
                                    }
                                )

                                DeckConnectedOpacityRow(
                                    index = 1,
                                    count = 3,
                                    opacity = config.opacity,
                                    onOpacityChange = { newOpacity ->
                                        save(config.copy(opacity = newOpacity))
                                    }
                                )

                                DeckConnectedBlurRow(
                                    index = 2,
                                    count = 3,
                                    blurRadiusDp = config.blurRadiusDp,
                                    onBlurChange = { newBlur ->
                                        save(config.copy(blurRadiusDp = newBlur))
                                    }
                                )
                            }
                        }
                    }

                    item(key = "panel_custom_group") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            DeckSectionLabel(title = deckLabel("Kustomisasi panel", "Panel customization"), modifier = Modifier.padding(start = 8.dp, end = 12.dp, bottom = 6.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                DeckConnectedOptionChipsRow(
                                    index = 0,
                                    count = 4,
                                    icon = Icons.Rounded.Speed,
                                    title = deckLabel("Gaya telemetri", "Telemetry style"),
                                    options = listOf(
                                        GameDeckTelemetryStyle.RING to "Ring",
                                        GameDeckTelemetryStyle.BAR to "Bar",
                                        GameDeckTelemetryStyle.GAUGE to "Gauge"
                                    ),
                                    selected = config.telemetryStyle,
                                    onSelect = { style ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        save(config.copy(telemetryStyle = style))
                                    }
                                )

                                DeckConnectedOptionChipsRow(
                                    index = 1,
                                    count = 4,
                                    icon = Icons.Rounded.GridView,
                                    title = deckLabel("Kepadatan", "Density"),
                                    options = listOf(
                                        GameDeckDensity.COMPACT to deckLabel("Rapat", "Compact"),
                                        GameDeckDensity.COMFORTABLE to deckLabel("Lega", "Comfortable")
                                    ),
                                    selected = config.density,
                                    onSelect = { d ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        save(config.copy(density = d))
                                    }
                                )

                                DeckConnectedCornerRadiusRow(
                                    index = 2,
                                    count = 4,
                                    radiusDp = config.cornerRadiusDp,
                                    onRadiusChange = { r ->
                                        save(config.copy(cornerRadiusDp = r))
                                    }
                                )

                                DeckConnectedOptionChipsRow(
                                    index = 3,
                                    count = 4,
                                    icon = Icons.Rounded.Visibility,
                                    title = deckLabel("Gaya handle", "Handle style"),
                                    options = listOf(
                                        GameDeckHandleStyle.PILL to "Pill",
                                        GameDeckHandleStyle.LINE to deckLabel("Garis", "Line"),
                                        GameDeckHandleStyle.HIDDEN to deckLabel("Sembunyi", "Hidden")
                                    ),
                                    selected = config.handleStyle,
                                    onSelect = { hs ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        save(config.copy(handleStyle = hs))
                                    }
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
private fun GameDeckHeroStage(
    enabled: Boolean,
    busy: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val heroContainer by animateColorAsState(
        targetValue = if (enabled) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "deckHeroContainer"
    )
    val heroContent by animateColorAsState(
        targetValue = if (enabled) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "deckHeroContent"
    )
    val subContent = if (enabled) {
        scheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        scheme.onSurfaceVariant
    }

    val toggleSource = remember { MutableInteractionSource() }
    val toggleScale = pressScale(toggleSource, 0.985f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(toggleScale)
            .clip(RoundedCornerShape(28.dp))
            .background(heroContainer)
            .clickable(
                interactionSource = toggleSource,
                indication = null,
                enabled = !busy
            ) { onToggleEnabled(!enabled) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (enabled) scheme.primary else scheme.primary.copy(alpha = 0.14f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = null,
                tint = if (enabled) scheme.onPrimary else scheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Side Panel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = heroContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = deckLabel("Munculkan saat bermain game", "Show while playing games"),
                style = MaterialTheme.typography.bodySmall,
                color = subContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = enabled,
            enabled = !busy,
            onCheckedChange = onToggleEnabled,
            thumbContent = {
                if (enabled) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            }
        )
    }
}

@Composable
private fun LuminaSpaceEntryCard(
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.985f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .clip(RoundedCornerShape(26.dp))
            .background(scheme.surfaceContainerHigh)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeckSquircleIcon(icon = Icons.Rounded.Apps)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Lumina Space",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = deckLabel("Masuk ke Game Space & pustaka game", "Open Game Space & game library"),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DeckSquircleIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DeckConnectedSideSelectorRow(
    index: Int,
    count: Int,
    side: GameDeckSide,
    onSelectSide: (GameDeckSide) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeckSquircleIcon(icon = Icons.Rounded.ViewSidebar)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = deckLabel("Posisi dock rail", "Dock rail position"),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (side == GameDeckSide.LEFT) {
                    deckLabel("Tepi layar kiri", "Left screen edge")
                } else {
                    deckLabel("Tepi layar kanan", "Right screen edge")
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            DeckCompactSidePill(
                label = deckLabel("Kiri", "Left"),
                selected = side == GameDeckSide.LEFT,
                onClick = { onSelectSide(GameDeckSide.LEFT) }
            )
            DeckCompactSidePill(
                label = deckLabel("Kanan", "Right"),
                selected = side == GameDeckSide.RIGHT,
                onClick = { onSelectSide(GameDeckSide.RIGHT) }
            )
        }
    }
}

@Composable
private fun DeckCompactSidePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "compactSidePillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "compactSidePillFg"
    )

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .semantics { role = Role.RadioButton }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
private fun DeckConnectedOpacityRow(
    index: Int,
    count: Int,
    opacity: Float,
    onOpacityChange: (Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)
    var sliderVal by remember { mutableFloatStateOf(opacity.coerceIn(0.45f, 1f)) }
    LaunchedEffect(opacity) { sliderVal = opacity.coerceIn(0.45f, 1f) }
    val pct = (sliderVal * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckSquircleIcon(icon = Icons.Rounded.Opacity)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = deckLabel("Transparansi panel", "Panel opacity"),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
        }

        DeckExpressiveSlider(
            value = sliderVal,
            valueRange = 0.45f..1f,
            hapticDetentStep = 0.05f,
            onValueChange = { raw ->
                sliderVal = raw.coerceIn(0.45f, 1f)
            },
            onValueChangeFinished = {
                onOpacityChange(sliderVal.coerceIn(0.45f, 1f))
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DeckConnectedBlurRow(
    index: Int,
    count: Int,
    blurRadiusDp: Int,
    onBlurChange: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)
    var sliderVal by remember { mutableFloatStateOf(blurRadiusDp.coerceIn(0, 40).toFloat()) }
    LaunchedEffect(blurRadiusDp) { sliderVal = blurRadiusDp.coerceIn(0, 40).toFloat() }
    val displayed = sliderVal.roundToInt().coerceIn(0, 40)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckSquircleIcon(icon = Icons.Rounded.BlurOn)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deckLabel("Blur latar panel", "Panel background blur"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (supported) scheme.onSurface else scheme.onSurface.copy(alpha = 0.5f)
                )
                if (!supported) {
                    Text(
                        text = deckLabel("Perlu Android 12+", "Requires Android 12+"),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = if (!supported) "-" else if (displayed == 0) deckLabel("Mati", "Off") else "$displayed dp",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (supported) scheme.primary else scheme.onSurfaceVariant
            )
        }

        DeckExpressiveSlider(
            value = sliderVal,
            valueRange = 0f..40f,
            enabled = supported,
            hapticDetentStep = 4f,
            onValueChange = { raw ->
                sliderVal = raw.roundToInt().coerceIn(0, 40).toFloat()
            },
            onValueChangeFinished = {
                onBlurChange(sliderVal.roundToInt().coerceIn(0, 40))
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun <T> DeckConnectedOptionChipsRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckSquircleIcon(icon = icon)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val motion = MaterialTheme.motionScheme
            options.forEach { (value, label) ->
                val isSelected = value == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) scheme.primary else Color.Transparent,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "optChipBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = motion.fastEffectsSpec<Color>(),
                    label = "optChipFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(bg)
                        .semantics { role = Role.RadioButton }
                        .clickable { if (!isSelected) onSelect(value) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckConnectedCornerRadiusRow(
    index: Int,
    count: Int,
    radiusDp: Int,
    onRadiusChange: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)
    var sliderVal by remember { mutableFloatStateOf(radiusDp.coerceIn(14, 30).toFloat()) }
    LaunchedEffect(radiusDp) { sliderVal = radiusDp.coerceIn(14, 30).toFloat() }
    val displayed = sliderVal.roundToInt().coerceIn(14, 30)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckSquircleIcon(icon = Icons.Rounded.Widgets)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = deckLabel("Radius sudut", "Corner radius"),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$displayed dp",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
        }

        DeckExpressiveSlider(
            value = sliderVal,
            valueRange = 14f..30f,
            hapticDetentStep = 2f,
            onValueChange = { raw ->
                sliderVal = raw.roundToInt().coerceIn(14, 30).toFloat()
            },
            onValueChangeFinished = {
                onRadiusChange(sliderVal.roundToInt().coerceIn(14, 30))
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

