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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale

private const val APP_SETTINGS_PREFS = "lumina_space_prefs"
private const val KEY_MANUAL_PROFILE_PREFIX = "app_manual_profile_"
private const val KEY_PROFILE_VALUE_PREFIX = "app_profile_val_"
private const val KEY_RR_VALUE_PREFIX = "app_rr_val_"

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
        get() = if (refreshRate == SpaceRefreshRate.AUTO) "RR Default" else refreshRate.label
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
    onToggleTweaks: (Boolean) -> Unit,
    onUpdateConfig: (SpaceAppConfig) -> Unit,
    onLaunchApp: () -> Unit,
    onBack: () -> Unit
) {
    val rightPaneAlpha by animateFloatAsState(
        targetValue = if (tweaksEnabled) 1f else 0.30f,
        animationSpec = tween(220),
        label = "perAppRightAlpha"
    )
    val manualOptionsAlpha by animateFloatAsState(
        targetValue = if (config.isManualProfile) 1f else 0.42f,
        animationSpec = tween(200),
        label = "manualProfileAlpha"
    )
    val tweaksCardBg by animateColorAsState(
        targetValue = if (tweaksEnabled) accentColor.copy(alpha = 0.20f) else palette.panelHigh,
        animationSpec = tween(220),
        label = "tweaksToggleBg"
    )
    val tweaksCardBorder by animateColorAsState(
        targetValue = if (tweaksEnabled) accentColor.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.06f),
        animationSpec = tween(220),
        label = "tweaksToggleBorder"
    )
    val onAccent = if (accentColor.luminance() > 0.48f) Color(0xFF0A0F18) else Color(0xFFF7F9FC)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD605070E))
            .background(
                Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(180f, 120f),
                    radius = 760f
                )
            )
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpaceTonalIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    containerColor = palette.panelHigh,
                    contentColor = palette.onSurface,
                    size = 36.dp,
                    iconSize = 19.dp,
                    onClick = onBack
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pengaturan Per-App",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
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

                Surface(
                    shape = CircleShape,
                    color = if (tweaksEnabled) accentColor.copy(alpha = 0.18f) else palette.panelHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (tweaksEnabled) accentColor else palette.onSurfaceVariant)
                        )
                        Text(
                            text = if (tweaksEnabled) "Aktif di Game Deck" else "Belum Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (tweaksEnabled) accentColor else palette.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(248.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(22.dp)
                            ),
                        shape = RoundedCornerShape(22.dp),
                        color = palette.panelHigh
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
                                    .clip(RoundedCornerShape(14.dp)),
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

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .border(
                                width = 1.dp,
                                color = tweaksCardBorder,
                                shape = RoundedCornerShape(22.dp)
                            )
                            .clickable { onToggleTweaks(!tweaksEnabled) },
                        shape = RoundedCornerShape(22.dp),
                        color = tweaksCardBg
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
                                        "Terdaftar di rail Game Deck"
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
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .then(pressScale(launchSource, 0.96f, !isLaunching))
                            .clip(RoundedCornerShape(15.dp))
                            .clickable(
                                interactionSource = launchSource,
                                indication = null,
                                enabled = !isLaunching,
                                onClick = onLaunchApp
                            ),
                        shape = RoundedCornerShape(15.dp),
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
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = "Mulai Sekarang",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = onAccent,
                                maxLines = 1
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "KONFIGURASI TWEAKS",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (tweaksEnabled) accentColor else palette.onSurfaceVariant,
                            maxLines = 1
                        )
                        if (!tweaksEnabled) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = palette.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Nyalakan Tweaks untuk mengatur",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .alpha(rightPaneAlpha)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(22.dp)
                                    ),
                                shape = RoundedCornerShape(22.dp),
                                color = palette.panelHigh
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(
                                                        if (config.isManualProfile) {
                                                            accentColor.copy(alpha = 0.20f)
                                                        } else {
                                                            palette.panel
                                                        }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = null,
                                                    tint = if (config.isManualProfile) {
                                                        accentColor
                                                    } else {
                                                        palette.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = "Profile",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.onSurface
                                                )
                                                Text(
                                                    text = if (config.isManualProfile) {
                                                        "Manual aktif • ${config.manualProfile.label}"
                                                    } else {
                                                        "Bawaan Otomatis (klik Manual untuk ubah)"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (config.isManualProfile) {
                                                        accentColor
                                                    } else {
                                                        palette.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        val manualPillBg by animateColorAsState(
                                            targetValue = if (config.isManualProfile) {
                                                accentColor
                                            } else {
                                                palette.panel
                                            },
                                            animationSpec = tween(180),
                                            label = "manualPillBg"
                                        )
                                        val manualPillFg by animateColorAsState(
                                            targetValue = if (config.isManualProfile) {
                                                onAccent
                                            } else {
                                                palette.onSurfaceVariant
                                            },
                                            animationSpec = tween(180),
                                            label = "manualPillFg"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(manualPillBg)
                                                .clickable(enabled = tweaksEnabled) {
                                                    onUpdateConfig(
                                                        config.copy(isManualProfile = !config.isManualProfile)
                                                    )
                                                }
                                                .padding(horizontal = 13.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (config.isManualProfile) "Manual" else "Otomatis",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = manualPillFg,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(manualOptionsAlpha)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.panel)
                                            .padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        SpaceManualProfile.entries.forEachIndexed { idx, item ->
                                            val selected = config.isManualProfile && config.manualProfile == item
                                            val itemBg by animateColorAsState(
                                                targetValue = if (selected) {
                                                    accentColor.copy(alpha = 0.24f)
                                                } else {
                                                    Color.Transparent
                                                },
                                                animationSpec = tween(180),
                                                label = "manualOptionBg"
                                            )
                                            val itemFg by animateColorAsState(
                                                targetValue = if (selected) {
                                                    accentColor
                                                } else {
                                                    palette.onSurfaceVariant
                                                },
                                                animationSpec = tween(180),
                                                label = "manualOptionFg"
                                            )
                                            val shape = spaceConnectedShape(
                                                index = idx,
                                                count = SpaceManualProfile.entries.size,
                                                outerRadius = 11.dp,
                                                innerRadius = 7.dp
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(shape)
                                                    .background(itemBg)
                                                    .clickable(
                                                        enabled = tweaksEnabled && config.isManualProfile
                                                    ) {
                                                        onUpdateConfig(config.copy(manualProfile = item))
                                                    }
                                                    .padding(vertical = 9.dp, horizontal = 6.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = null,
                                                    tint = itemFg,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = itemFg,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(22.dp)
                                    ),
                                shape = RoundedCornerShape(22.dp),
                                color = palette.panelHigh
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(
                                                    if (config.refreshRate != SpaceRefreshRate.AUTO) {
                                                        accentColor.copy(alpha = 0.20f)
                                                    } else {
                                                        palette.panel
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = if (config.refreshRate != SpaceRefreshRate.AUTO) {
                                                    accentColor
                                                } else {
                                                    palette.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "Refresh Rate (RR)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.onSurface
                                            )
                                            Text(
                                                text = "Target layar per-app • ${config.refreshRate.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (config.refreshRate != SpaceRefreshRate.AUTO) {
                                                    accentColor
                                                } else {
                                                    palette.onSurfaceVariant
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.panel)
                                            .padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        SpaceRefreshRate.entries.forEachIndexed { idx, rr ->
                                            val selected = config.refreshRate == rr
                                            val rrBg by animateColorAsState(
                                                targetValue = if (selected) {
                                                    accentColor.copy(alpha = 0.24f)
                                                } else {
                                                    Color.Transparent
                                                },
                                                animationSpec = tween(180),
                                                label = "rrOptionBg"
                                            )
                                            val rrFg by animateColorAsState(
                                                targetValue = if (selected) {
                                                    accentColor
                                                } else {
                                                    palette.onSurfaceVariant
                                                },
                                                animationSpec = tween(180),
                                                label = "rrOptionFg"
                                            )
                                            val shape = spaceConnectedShape(
                                                index = idx,
                                                count = SpaceRefreshRate.entries.size,
                                                outerRadius = 11.dp,
                                                innerRadius = 7.dp
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(shape)
                                                    .background(rrBg)
                                                    .clickable(enabled = tweaksEnabled) {
                                                        onUpdateConfig(config.copy(refreshRate = rr))
                                                    }
                                                    .padding(vertical = 9.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = rr.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = rrFg,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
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
            }
        }
    }
}
