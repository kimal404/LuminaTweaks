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

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

private const val APP_SETTINGS_PREFS = "lumina_space_prefs"
private const val KEY_MANUAL_PROFILE_PREFIX = "app_manual_profile_"
private const val KEY_PROFILE_VALUE_PREFIX = "app_profile_val_"
private const val KEY_RR_VALUE_PREFIX = "app_rr_val_"

private enum class AppSettingsPopup {
    PROFILE,
    REFRESH_RATE
}

enum class SpaceManualProfile(
    val id: String,
    val label: String,
    val icon: ImageVector
) {
    PERFORMANCE("performance", "Performance", Icons.Rounded.Bolt),
    BALANCE("balance", "Balance", Icons.Rounded.Tune),
    ECO("eco", "Eco", Icons.Rounded.BatterySaver);

    companion object {
        fun fromId(raw: String?): SpaceManualProfile =
            entries.firstOrNull { it.id == raw } ?: BALANCE
    }
}

enum class SpaceRefreshRate(
    val id: String,
    val label: String
) {
    AUTO("auto", "Default"),
    HZ_60("60", "60 Hz"),
    HZ_90("90", "90 Hz"),
    HZ_120("120", "120 Hz");

    companion object {
        fun fromId(raw: String?): SpaceRefreshRate =
            entries.firstOrNull { it.id == raw } ?: AUTO
    }
}

internal data class SpaceAppConfig(
    val isManualProfile: Boolean = false,
    val manualProfile: SpaceManualProfile = SpaceManualProfile.BALANCE,
    val refreshRate: SpaceRefreshRate = SpaceRefreshRate.AUTO
) {
    val profileSummary: String
        get() = if (isManualProfile) manualProfile.label else "Otomatis"

    val rrSummary: String
        get() = if (refreshRate == SpaceRefreshRate.AUTO) "Default" else refreshRate.label
}

internal object SpaceAppConfigStore {
    fun load(context: Context, packageName: String): SpaceAppConfig {
        val prefs = context.getSharedPreferences(APP_SETTINGS_PREFS, Context.MODE_PRIVATE)
        val isManual = prefs.getBoolean("$KEY_MANUAL_PROFILE_PREFIX$packageName", false)
        val profile = SpaceManualProfile.fromId(
            prefs.getString("$KEY_PROFILE_VALUE_PREFIX$packageName", null)
        )
        val rr = SpaceRefreshRate.fromId(
            prefs.getString("$KEY_RR_VALUE_PREFIX$packageName", null)
        )
        return SpaceAppConfig(
            isManualProfile = isManual,
            manualProfile = profile,
            refreshRate = rr
        )
    }

    fun save(context: Context, packageName: String, config: SpaceAppConfig) {
        context.getSharedPreferences(APP_SETTINGS_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("$KEY_MANUAL_PROFILE_PREFIX$packageName", config.isManualProfile)
            .putString("$KEY_PROFILE_VALUE_PREFIX$packageName", config.manualProfile.id)
            .putString("$KEY_RR_VALUE_PREFIX$packageName", config.refreshRate.id)
            .apply()
    }
}

@Composable
internal fun LuminaSpaceAppSettingsScreen(
    app: SpaceGameItem,
    tweaksEnabled: Boolean,
    config: SpaceAppConfig,
    accentColor: Color,
    isLaunching: Boolean,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onToggleTweaks: (Boolean) -> Unit,
    onUpdateConfig: (SpaceAppConfig) -> Unit,
    onLaunchApp: () -> Unit,
    onBack: () -> Unit
) {
    var activePopup by remember { mutableStateOf<AppSettingsPopup?>(null) }
    val rightScrollState = rememberScrollState()
    val headerHazeState = remember { HazeState() }

    BackHandler(enabled = activePopup != null) {
        activePopup = null
    }

    val scrollProgress by remember {
        derivedStateOf { (rightScrollState.value / 68f).coerceIn(0f, 1f) }
    }
    val headerBlurProgress by animateFloatAsState(
        targetValue = 0.54f + scrollProgress * 0.46f,
        animationSpec = tween(220),
        label = "perAppHeaderBlur"
    )
    val canScrollBottom by remember {
        derivedStateOf { rightScrollState.canScrollForward }
    }
    val bottomBlurProgress by animateFloatAsState(
        targetValue = if (canScrollBottom) 1f else 0f,
        animationSpec = tween(220),
        label = "perAppBottomBlur"
    )

    val rightPaneAlpha by animateFloatAsState(
        targetValue = if (tweaksEnabled) 1f else 0.34f,
        animationSpec = tween(220),
        label = "perAppRightAlpha"
    )
    val tweaksAccentTint by animateColorAsState(
        targetValue = if (tweaksEnabled) accentColor.copy(alpha = 0.24f) else Color.Transparent,
        animationSpec = tween(220),
        label = "tweaksToggleTint"
    )
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)
    val surfaceBase = Color(0xFF070B12)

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
                    .width(250.dp)
                    .fillMaxHeight()
                    .padding(top = 66.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val topLeftShape = spaceVerticalConnectedShape(0, 2, outerRadius = 24.dp, innerRadius = 8.dp)
                val bottomLeftShape = spaceVerticalConnectedShape(1, 2, outerRadius = 24.dp, innerRadius = 8.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(topLeftShape)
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
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = app.icon,
                            contentDescription = app.label,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(15.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val tweaksSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(pressScale(tweaksSource, 0.97f))
                        .clip(bottomLeftShape)
                        .hazeEffect(
                            state = backdropHazeState,
                            style = HazeStyle(
                                backgroundColor = Color(0xFF0C111B),
                                tints = listOf(
                                    HazeTint(palette.panelHigh.copy(alpha = 0.48f)),
                                    HazeTint(tweaksAccentTint)
                                ),
                                blurRadius = 11.dp,
                                noiseFactor = 0.012f
                            )
                        )
                        .clickable(
                            interactionSource = tweaksSource,
                            indication = null
                        ) { onToggleTweaks(!tweaksEnabled) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aktifkan Tweaks",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurface,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (tweaksEnabled) {
                                    "Terdaftar di Game Deck"
                                } else {
                                    "Nyalakan untuk tambah ke Deck"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tweaksEnabled) accentColor else palette.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Switch(
                            checked = tweaksEnabled,
                            onCheckedChange = onToggleTweaks,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = onAccent,
                                checkedTrackColor = accentColor,
                                uncheckedThumbColor = palette.onSurfaceVariant,
                                uncheckedTrackColor = palette.panel
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                val launchSource = remember { MutableInteractionSource() }
                val launchPressed by launchSource.collectIsPressedAsState()
                val launchCorner by animateDpAsState(
                    targetValue = if (launchPressed) 14.dp else 23.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
                    label = "launchBtnCorner"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .then(pressScale(launchSource, 0.95f, !isLaunching))
                        .clip(RoundedCornerShape(launchCorner))
                        .clickable(
                            interactionSource = launchSource,
                            indication = null,
                            enabled = !isLaunching,
                            onClick = onLaunchApp
                        ),
                    shape = RoundedCornerShape(launchCorner),
                    color = accentColor
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "Mulai Sekarang",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = onAccent,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .alpha(rightPaneAlpha)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rightScrollState)
                        .padding(top = 66.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppSettingsPopupTriggerRow(
                        icon = if (config.isManualProfile) config.manualProfile.icon else Icons.Rounded.Tune,
                        title = "Profile",
                        subtitle = if (config.isManualProfile) {
                            "Manual aktif • ${config.manualProfile.label}"
                        } else {
                            "Mode bawaan otomatis"
                        },
                        valueLabel = config.profileSummary,
                        highlighted = config.isManualProfile,
                        enabled = tweaksEnabled,
                        shape = spaceVerticalConnectedShape(0, 2, outerRadius = 24.dp, innerRadius = 8.dp),
                        accentColor = accentColor,
                        palette = palette,
                        backdropHazeState = backdropHazeState,
                        onClick = { activePopup = AppSettingsPopup.PROFILE }
                    )

                    AppSettingsPopupTriggerRow(
                        icon = Icons.Rounded.Refresh,
                        title = "Refresh Rate (RR)",
                        subtitle = "Target layar khusus aplikasi ini",
                        valueLabel = config.rrSummary,
                        highlighted = config.refreshRate != SpaceRefreshRate.AUTO,
                        enabled = tweaksEnabled,
                        shape = spaceVerticalConnectedShape(1, 2, outerRadius = 24.dp, innerRadius = 8.dp),
                        accentColor = accentColor,
                        palette = palette,
                        backdropHazeState = backdropHazeState,
                        onClick = { activePopup = AppSettingsPopup.REFRESH_RATE }
                    )
                }

                if (!tweaksEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    )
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
                        text = "Pengaturan Per-App",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = app.label,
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

        AnimatedVisibility(
            visible = activePopup != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA804060C))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { activePopup = null }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visible = activePopup != null,
                    enter = scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(dampingRatio = 0.64f, stiffness = 440f)
                    ) + fadeIn(tween(160)),
                    exit = scaleOut(targetScale = 0.90f, animationSpec = tween(120)) + fadeOut(tween(120))
                ) {
                    when (activePopup) {
                        AppSettingsPopup.PROFILE -> ProfileSelectorPopup(
                            config = config,
                            accentColor = accentColor,
                            onAccent = onAccent,
                            palette = palette,
                            backdropHazeState = backdropHazeState,
                            onUpdate = { updated ->
                                onUpdateConfig(updated)
                            },
                            onDismiss = { activePopup = null }
                        )
                        AppSettingsPopup.REFRESH_RATE -> RefreshRateSelectorPopup(
                            current = config.refreshRate,
                            accentColor = accentColor,
                            palette = palette,
                            backdropHazeState = backdropHazeState,
                            onSelect = { rr ->
                                onUpdateConfig(config.copy(refreshRate = rr))
                                activePopup = null
                            },
                            onDismiss = { activePopup = null }
                        )
                        null -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSettingsPopupTriggerRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueLabel: String,
    highlighted: Boolean,
    enabled: Boolean,
    shape: Shape,
    accentColor: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(source, 0.97f, enabled))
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
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (highlighted) accentColor.copy(alpha = 0.22f) else palette.panel
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) accentColor else palette.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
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
                    color = if (highlighted) accentColor else palette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = if (highlighted) accentColor.copy(alpha = 0.22f) else palette.panel
            ) {
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (highlighted) accentColor else palette.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ProfileSelectorPopup(
    config: SpaceAppConfig,
    accentColor: Color,
    onAccent: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onUpdate: (SpaceAppConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val popupShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 390.dp)
            .clip(popupShape)
            .hazeEffect(
                state = backdropHazeState,
                style = HazeStyle(
                    backgroundColor = Color(0xFF101521),
                    tints = listOf(HazeTint(palette.panelHighest.copy(alpha = 0.78f))),
                    blurRadius = 16.dp,
                    noiseFactor = 0.015f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Pilih Profile",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = palette.onSurface
                )
                SpaceTonalIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Tutup",
                    containerColor = palette.panel,
                    contentColor = palette.onSurfaceVariant,
                    size = 32.dp,
                    iconSize = 16.dp,
                    onClick = onDismiss
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(palette.panel)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val autoSelected = !config.isManualProfile
                PopupModeChip(
                    modifier = Modifier.weight(1f),
                    label = "Otomatis",
                    selected = autoSelected,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    palette = palette,
                    onClick = {
                        onUpdate(config.copy(isManualProfile = false))
                        onDismiss()
                    }
                )
                PopupModeChip(
                    modifier = Modifier.weight(1f),
                    label = "Manual",
                    selected = !autoSelected,
                    accentColor = accentColor,
                    onAccent = onAccent,
                    palette = palette,
                    onClick = {
                        onUpdate(config.copy(isManualProfile = true))
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SpaceManualProfile.entries.forEachIndexed { idx, item ->
                    val selected = config.isManualProfile && config.manualProfile == item
                    PopupOptionRow(
                        label = item.label,
                        icon = item.icon,
                        selected = selected,
                        shape = spaceVerticalConnectedShape(
                            index = idx,
                            count = SpaceManualProfile.entries.size,
                            outerRadius = 18.dp,
                            innerRadius = 7.dp
                        ),
                        accentColor = accentColor,
                        palette = palette,
                        onClick = {
                            onUpdate(config.copy(isManualProfile = true, manualProfile = item))
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RefreshRateSelectorPopup(
    current: SpaceRefreshRate,
    accentColor: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onSelect: (SpaceRefreshRate) -> Unit,
    onDismiss: () -> Unit
) {
    val popupShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .widthIn(min = 310.dp, max = 370.dp)
            .clip(popupShape)
            .hazeEffect(
                state = backdropHazeState,
                style = HazeStyle(
                    backgroundColor = Color(0xFF101521),
                    tints = listOf(HazeTint(palette.panelHighest.copy(alpha = 0.78f))),
                    blurRadius = 16.dp,
                    noiseFactor = 0.015f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Refresh Rate (RR)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = palette.onSurface
                )
                SpaceTonalIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Tutup",
                    containerColor = palette.panel,
                    contentColor = palette.onSurfaceVariant,
                    size = 32.dp,
                    iconSize = 16.dp,
                    onClick = onDismiss
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SpaceRefreshRate.entries.forEachIndexed { idx, rr ->
                    PopupOptionRow(
                        label = rr.label,
                        icon = Icons.Rounded.Refresh,
                        selected = current == rr,
                        shape = spaceVerticalConnectedShape(
                            index = idx,
                            count = SpaceRefreshRate.entries.size,
                            outerRadius = 18.dp,
                            innerRadius = 7.dp
                        ),
                        accentColor = accentColor,
                        palette = palette,
                        onClick = { onSelect(rr) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PopupModeChip(
    modifier: Modifier,
    label: String,
    selected: Boolean,
    accentColor: Color,
    onAccent: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accentColor else Color.Transparent,
        animationSpec = tween(180),
        label = "popupModeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) onAccent else palette.onSurfaceVariant,
        animationSpec = tween(180),
        label = "popupModeFg"
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun PopupOptionRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    shape: Shape,
    accentColor: Color,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.24f) else palette.panel,
        animationSpec = tween(180),
        label = "popupOptBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) accentColor else palette.onSurface,
        animationSpec = tween(180),
        label = "popupOptFg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(source, 0.96f))
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.26f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
