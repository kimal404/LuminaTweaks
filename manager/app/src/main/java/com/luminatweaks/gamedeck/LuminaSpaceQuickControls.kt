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

import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class SpaceQuickState(
    val isReady: Boolean = false,
    val wifiEnabled: Boolean = false,
    val dataEnabled: Boolean = false,
    val hotspotEnabled: Boolean = false,
    val dndEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val brightnessPercent: Int = 50
)

@Composable
internal fun SpaceQuickControlsOverlay(
    visible: Boolean,
    activity: Activity?,
    volumePercent: Int,
    isMuted: Boolean,
    onVolumeChange: (Int) -> Unit,
    onStateMutated: () -> Unit,
    onFeedbackClick: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.background.luminance() < 0.5f

    var state by remember { mutableStateOf(SpaceQuickState()) }
    var brightnessDraft by remember { mutableIntStateOf(50) }
    var busyKey by remember {
        val initial: String? = null
        mutableStateOf(initial)
    }

    LaunchedEffect(visible) {
        if (visible) {
            val loaded = withContext(Dispatchers.IO) { readQuickControlState(context) }
            state = loaded
            brightnessDraft = loaded.brightnessPercent
        }
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { window ->
                val attrs = window.attributes
                if (attrs.screenBrightness >= 0f) {
                    attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    window.attributes = attrs
                }
            }
        }
    }

    fun runRootToggle(
        key: String,
        cmd: String,
        optimistic: SpaceQuickState.() -> SpaceQuickState
    ) {
        if (busyKey != null) return
        onFeedbackClick()
        val previous = state
        state = state.optimistic()
        busyKey = key
        scope.launch {
            val ok = withContext(Dispatchers.IO) { execQuickSu(cmd).first }
            if (!ok) {
                state = previous
                Toast.makeText(
                    context,
                    spaceLabel("Butuh akses root untuk mengubah pengaturan ini", "Root access required for this toggle"),
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                delay(550L)
                state = withContext(Dispatchers.IO) { readQuickControlState(context) }
                onStateMutated()
            }
            busyKey = null
        }
    }

    fun handleHotspotTap() {
        if (busyKey != null) return
        onFeedbackClick()
        if (state.hotspotEnabled) {
            runRootToggle(
                key = "hotspot",
                cmd = "cmd wifi stop-softap 2>/dev/null || svc wifi enable 2>/dev/null",
                optimistic = { copy(hotspotEnabled = false) }
            )
        } else {
            onDismiss()
            openHotspotSettings(context)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(motion.defaultEffectsSpec<Float>()),
            exit = fadeOut(motion.fastEffectsSpec<Float>())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.scrim.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .displayCutoutPadding()
                .padding(top = 60.dp, end = 20.dp, bottom = 16.dp, start = 16.dp),
            enter = fadeIn(motion.defaultEffectsSpec<Float>()) +
                scaleIn(
                    animationSpec = motion.defaultSpatialSpec<Float>(),
                    initialScale = 0.90f,
                    transformOrigin = TransformOrigin(0.92f, 0f)
                ),
            exit = fadeOut(motion.fastEffectsSpec<Float>()) +
                scaleOut(
                    animationSpec = motion.fastSpatialSpec<Float>(),
                    targetScale = 0.92f,
                    transformOrigin = TransformOrigin(0.92f, 0f)
                )
        ) {
            val panelShape = RoundedCornerShape(26.dp)
            val panelBg = scheme.surfaceContainer.copy(alpha = if (isDark) 0.95f else 0.97f)
            val tileIdleBg = scheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.88f else 0.92f)

            Surface(
                modifier = Modifier
                    .widthIn(min = 314.dp, max = 360.dp)
                    .clip(panelShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = panelShape,
                color = panelBg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = spaceLabel("Kontrol Cepat", "Quick Controls"),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = spaceLabel("Koneksi, DND, kecerahan & volume", "Network, DND, brightness & volume"),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        QuickIconPillButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = spaceLabel("Tutup", "Close"),
                            containerColor = scheme.surfaceContainerHighest,
                            contentColor = scheme.onSurfaceVariant,
                            onClick = onDismiss
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickControlTile(
                                icon = if (state.wifiEnabled) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                title = "Wi-Fi",
                                subtitle = if (state.wifiEnabled) spaceLabel("Aktif", "On") else spaceLabel("Mati", "Off"),
                                active = state.wifiEnabled,
                                busy = busyKey == "wifi",
                                idleSurface = tileIdleBg,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val next = !state.wifiEnabled
                                    runRootToggle(
                                        key = "wifi",
                                        cmd = if (next) "svc wifi enable" else "svc wifi disable",
                                        optimistic = { copy(wifiEnabled = next) }
                                    )
                                }
                            )
                            QuickControlTile(
                                icon = Icons.Rounded.SignalCellularAlt,
                                title = spaceLabel("Data Seluler", "Mobile Data"),
                                subtitle = if (state.dataEnabled) spaceLabel("Aktif", "On") else spaceLabel("Mati", "Off"),
                                active = state.dataEnabled,
                                busy = busyKey == "data",
                                idleSurface = tileIdleBg,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val next = !state.dataEnabled
                                    val action = if (next) "enable" else "disable"
                                    val flag = if (next) "1" else "0"
                                    val cmd = "SUB=\$(settings get global multi_sim_data_call 2>/dev/null); " +
                                        "(svc data $action 2>/dev/null || cmd phone data $action 2>/dev/null); " +
                                        "case \"\$SUB\" in ''|*[!0-9]*) ;; *) settings put global \"mobile_data\$SUB\" $flag 2>/dev/null ;; esac; " +
                                        "settings put global mobile_data $flag 2>/dev/null"
                                    runRootToggle(
                                        key = "data",
                                        cmd = cmd,
                                        optimistic = { copy(dataEnabled = next) }
                                    )
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickControlTile(
                                icon = Icons.Rounded.WifiTethering,
                                title = "Hotspot",
                                subtitle = if (state.hotspotEnabled) {
                                    spaceLabel("Aktif · Matikan", "On · Turn off")
                                } else {
                                    spaceLabel("Atur Hotspot", "Open settings")
                                },
                                active = state.hotspotEnabled,
                                busy = busyKey == "hotspot",
                                idleSurface = tileIdleBg,
                                modifier = Modifier.weight(1f),
                                onClick = { handleHotspotTap() }
                            )
                            QuickControlTile(
                                icon = Icons.Rounded.NotificationsOff,
                                title = "DND",
                                subtitle = if (state.dndEnabled) spaceLabel("Aktif", "On") else spaceLabel("Mati", "Off"),
                                active = state.dndEnabled,
                                busy = busyKey == "dnd",
                                idleSurface = tileIdleBg,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val next = !state.dndEnabled
                                    runRootToggle(
                                        key = "dnd",
                                        cmd = if (next) "cmd notification set_dnd priority" else "cmd notification set_dnd off",
                                        optimistic = { copy(dndEnabled = next) }
                                    )
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickControlTile(
                                icon = Icons.Rounded.Bluetooth,
                                title = "Bluetooth",
                                subtitle = if (state.bluetoothEnabled) spaceLabel("Aktif", "On") else spaceLabel("Mati", "Off"),
                                active = state.bluetoothEnabled,
                                busy = busyKey == "bt",
                                idleSurface = tileIdleBg,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val next = !state.bluetoothEnabled
                                    runRootToggle(
                                        key = "bt",
                                        cmd = if (next) "svc bluetooth enable" else "svc bluetooth disable",
                                        optimistic = { copy(bluetoothEnabled = next) }
                                    )
                                }
                            )
                            QuickControlTile(
                                icon = Icons.Rounded.Tune,
                                title = spaceLabel("Status Pill", "Status Pill"),
                                subtitle = spaceLabel("Atur indikator", "Edit indicators"),
                                active = false,
                                busy = false,
                                idleSurface = tileIdleBg,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onDismiss()
                                    onOpenDisplaySettings()
                                }
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        QuickCapsuleSlider(
                            icon = Icons.Rounded.BrightnessHigh,
                            label = spaceLabel("Kecerahan", "Brightness"),
                            value = brightnessDraft / 100f,
                            valueText = "$brightnessDraft%",
                            surface = tileIdleBg,
                            shape = quickStackShape(0, 2),
                            onValueChange = { frac ->
                                val pct = (frac * 100f).roundToInt().coerceIn(2, 100)
                                brightnessDraft = pct
                                activity?.window?.let { window ->
                                    val attrs = window.attributes
                                    attrs.screenBrightness = (pct / 100f).coerceIn(0.02f, 1f)
                                    window.attributes = attrs
                                }
                            },
                            onValueChangeFinished = {
                                val pct = brightnessDraft
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        writeSystemBrightness(context, pct)
                                    }
                                    state = state.copy(brightnessPercent = pct)
                                    if (ok) {
                                        activity?.window?.let { window ->
                                            val attrs = window.attributes
                                            attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                                            window.attributes = attrs
                                        }
                                    }
                                }
                            }
                        )

                        QuickCapsuleSlider(
                            icon = if (isMuted || volumePercent == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            label = spaceLabel("Volume Media", "Media Volume"),
                            value = (if (isMuted) 0 else volumePercent) / 100f,
                            valueText = if (isMuted) "0%" else "$volumePercent%",
                            surface = tileIdleBg,
                            shape = quickStackShape(1, 2),
                            onValueChange = { frac ->
                                val pct = (frac * 100f).roundToInt().coerceIn(0, 100)
                                onVolumeChange(pct)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickControlTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    busy: Boolean,
    idleSurface: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val bg by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else idleSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "quickTileBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "quickTileFg"
    )
    val iconBg by animateColorAsState(
        targetValue = if (active) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "quickTileIconBg"
    )
    val iconFg by animateColorAsState(
        targetValue = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "quickTileIconFg"
    )
    val radius by animateDpAsState(
        targetValue = when {
            pressed -> 12.dp
            active -> 19.dp
            else -> 15.dp
        },
        animationSpec = motion.fastSpatialSpec<Dp>(),
        label = "quickTileRadius"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "quickTileScale"
    )

    Row(
        modifier = modifier
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (busy) 0.65f else 1f
            }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp)))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !busy,
                onClick = onClick
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(if (active) 10.dp else 15.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconFg,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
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
                    fontSize = 10.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = fg.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickCapsuleSlider(
    icon: ImageVector,
    label: String,
    value: Float,
    valueText: String,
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

    val animatedFraction by animateFloatAsState(
        targetValue = value.coerceIn(0f, 1f),
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "quickSliderFill"
    )
    val scale by animateFloatAsState(
        targetValue = if (dragging) 0.985f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "quickSliderScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(surface)
            .pointerInput(Unit) {
                fun emit(x: Float) {
                    val w = size.width.toFloat()
                    if (w <= 0f) return
                    latestOnChange((x / w).coerceIn(0f, 1f))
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
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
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
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.primary
            )
        }
    }
}

@Composable
private fun QuickIconPillButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "quickCloseScale"
    )

    Box(
        modifier = Modifier
            .size(30.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(containerColor)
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
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun quickStackShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(16.dp)
    index == 0 -> RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = 4.dp,
        bottomEnd = 4.dp
    )
    index == count - 1 -> RoundedCornerShape(
        topStart = 4.dp,
        topEnd = 4.dp,
        bottomStart = 16.dp,
        bottomEnd = 16.dp
    )
    else -> RoundedCornerShape(4.dp)
}

private fun readQuickControlState(context: Context): SpaceQuickState {
    val cr = context.contentResolver
    val wifiFallback = runCatching {
        Settings.Global.getInt(cr, Settings.Global.WIFI_ON, 0) > 0
    }.getOrDefault(false)
    val subId = runCatching {
        Settings.Global.getInt(cr, "multi_sim_data_call", -1)
    }.getOrDefault(-1)
    val dataFallback = runCatching {
        val perSim = if (subId > 0) Settings.Global.getInt(cr, "mobile_data$subId", -1) else -1
        if (perSim == 0 || perSim == 1) {
            perSim == 1
        } else {
            Settings.Global.getInt(cr, "mobile_data", 0) == 1
        }
    }.getOrDefault(false)
    val btFallback = runCatching {
        Settings.Global.getInt(cr, Settings.Global.BLUETOOTH_ON, 0) > 0
    }.getOrDefault(false)
    val dndFallback = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nm = context.getSystemService(NotificationManager::class.java)
            val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        } else {
            false
        }
    }.getOrDefault(false)

    val brightnessPct = readSystemBrightnessPercent(context)

    val probeCmd = "echo W=\$(settings get global wifi_on 2>/dev/null); " +
        "SUB=\$(settings get global multi_sim_data_call 2>/dev/null); " +
        "M=''; " +
        "case \"\$SUB\" in ''|*[!0-9]*) ;; *) M=\$(settings get global \"mobile_data\$SUB\" 2>/dev/null) ;; esac; " +
        "if [ \"\$M\" != '0' ] && [ \"\$M\" != '1' ]; then M=\$(settings get global mobile_data 2>/dev/null); fi; " +
        "echo M=\$M; " +
        "echo B=\$(settings get global bluetooth_on 2>/dev/null); " +
        "echo Z=\$(settings get global zen_mode 2>/dev/null); " +
        "if ip link show 2>/dev/null | grep -E '(ap0|swlan0|wlan1|wlan2)' | grep -q 'UP'; then echo H=1; " +
        "elif dumpsys wifi 2>/dev/null | grep -m1 -q 'curState=StartedState'; then echo H=1; " +
        "else echo H=0; fi"

    val (ok, output) = execQuickSu(probeCmd)
    if (!ok || output.isBlank()) {
        return SpaceQuickState(
            isReady = true,
            wifiEnabled = wifiFallback,
            dataEnabled = dataFallback,
            hotspotEnabled = false,
            dndEnabled = dndFallback,
            bluetoothEnabled = btFallback,
            brightnessPercent = brightnessPct
        )
    }

    var wifi = wifiFallback
    var data = dataFallback
    var bt = btFallback
    var dnd = dndFallback
    var hotspot = false

    output.lineSequence().forEach { line ->
        when {
            line.startsWith("W=") -> {
                val v = line.removePrefix("W=").trim().toIntOrNull()
                if (v != null) wifi = v > 0
            }
            line.startsWith("M=") -> {
                val v = line.removePrefix("M=").trim().toIntOrNull()
                if (v != null) data = v == 1
            }
            line.startsWith("B=") -> {
                val v = line.removePrefix("B=").trim().toIntOrNull()
                if (v != null) bt = v > 0
            }
            line.startsWith("Z=") -> {
                val v = line.removePrefix("Z=").trim().toIntOrNull()
                if (v != null) dnd = v > 0
            }
            line.startsWith("H=") -> {
                hotspot = line.removePrefix("H=").trim() == "1"
            }
        }
    }

    return SpaceQuickState(
        isReady = true,
        wifiEnabled = wifi,
        dataEnabled = data,
        hotspotEnabled = hotspot,
        dndEnabled = dnd,
        bluetoothEnabled = bt,
        brightnessPercent = brightnessPct
    )
}

private fun readSystemBrightnessPercent(context: Context): Int {
    val cr = context.contentResolver
    val floatVal = runCatching {
        Settings.System.getFloat(cr, "screen_brightness_float", -1f)
    }.getOrDefault(-1f)
    if (floatVal in 0f..1f) {
        return (floatVal * 100f).roundToInt().coerceIn(2, 100)
    }
    val maxInt = resolveMaxBrightnessInt(context)
    val curInt = runCatching {
        Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, maxInt / 2)
    }.getOrDefault(maxInt / 2)
    return ((curInt.toFloat() / maxInt.toFloat()) * 100f).roundToInt().coerceIn(2, 100)
}

private fun writeSystemBrightness(context: Context, percent: Int): Boolean {
    val clamped = percent.coerceIn(2, 100)
    val floatStr = String.format(Locale.US, "%.4f", clamped / 100f)
    val maxInt = resolveMaxBrightnessInt(context)
    val intVal = ((clamped / 100f) * maxInt).roundToInt().coerceIn(1, maxInt)
    val hasFloatSetting = runCatching {
        Settings.System.getFloat(context.contentResolver, "screen_brightness_float", -1f) >= 0f
    }.getOrDefault(false)

    val cmd = if (hasFloatSetting) {
        "settings put system screen_brightness_mode 0; " +
            "settings put system screen_brightness_float $floatStr; " +
            "settings put system screen_brightness $intVal"
    } else {
        "settings put system screen_brightness_mode 0; " +
            "settings put system screen_brightness $intVal"
    }
    return execQuickSu(cmd).first
}

private fun resolveMaxBrightnessInt(context: Context): Int {
    val resId = context.resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
    val resMax = if (resId != 0) runCatching { context.resources.getInteger(resId) }.getOrDefault(255) else 255
    return resMax.coerceAtLeast(255)
}

private fun openHotspotSettings(context: Context) {
    val direct = Intent().apply {
        component = ComponentName("com.android.settings", "com.android.settings.TetherSettings")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching { context.startActivity(direct) }.isSuccess
    if (!opened) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

private fun execQuickSu(cmd: String): Pair<Boolean, String> = runCatching {
    val process = ProcessBuilder("su", "-c", cmd)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    if (!process.waitFor(2, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        false to ""
    } else {
        (process.exitValue() == 0) to output
    }
}.getOrDefault(false to "")
