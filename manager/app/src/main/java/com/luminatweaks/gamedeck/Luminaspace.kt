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

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SPACE_PREFS = "lumina_space_prefs"
private const val KEY_SAVED_GAMES = "saved_game_packages"
private const val KEY_PROFILE_PREFIX = "game_profile_"

enum class SpaceProfile(
    val id: String,
    val label: String,
    val icon: ImageVector
) {
    POWERSAVE("powersave", "Hemat", Icons.Rounded.BatterySaver),
    BALANCED("balanced", "Seimbang", Icons.Rounded.Tune),
    GAMING("gaming", "Gaming", Icons.Rounded.SportsEsports),
    PERFORMANCE("performance", "Performa", Icons.Rounded.Bolt);

    companion object {
        fun fromId(raw: String?): SpaceProfile =
            entries.firstOrNull { it.id == raw } ?: BALANCED
    }
}

private data class SpaceGameItem(
    val packageName: String,
    val label: String,
    val icon: Drawable?
)

private data class SpaceTelemetry(
    val timeText: String = "--:--",
    val batteryPct: Int = 0,
    val tempC: Float = 0f
)

private data class SpacePalette(
    val surface: Color,
    val surfaceLow: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color
)

@Composable
private fun rememberSpacePalette(): SpacePalette {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    return remember(scheme, isDark) {
        if (isDark) {
            SpacePalette(
                surface = scheme.surfaceContainer.copy(alpha = 0.62f),
                surfaceLow = scheme.surfaceContainerLow.copy(alpha = 0.54f),
                surfaceHigh = scheme.surfaceContainerHigh.copy(alpha = 0.76f),
                surfaceHighest = scheme.surfaceContainerHighest.copy(alpha = 0.9f),
                onSurface = scheme.onSurface,
                onSurfaceVariant = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        } else {
            SpacePalette(
                surface = Color(0xA6141924),
                surfaceLow = Color(0x8C0F141D),
                surfaceHigh = Color(0xC21A202E),
                surfaceHighest = Color(0xE0242C3D),
                onSurface = Color(0xFFF1F4FA),
                onSurfaceVariant = Color(0xFFB4BDCB),
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        }
    }
}

private object LuminaSpaceStore {
    fun loadPackages(context: Context): List<String> {
        val prefs = context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SAVED_GAMES, null) ?: return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun savePackages(context: Context, packages: List<String>) {
        context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAVED_GAMES, packages.distinct().joinToString(","))
            .apply()
    }

    fun hasInitialized(context: Context): Boolean {
        return context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
            .contains(KEY_SAVED_GAMES)
    }

    fun loadProfile(context: Context, packageName: String): SpaceProfile {
        val raw = context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
            .getString("$KEY_PROFILE_PREFIX$packageName", null)
        return SpaceProfile.fromId(raw)
    }

    fun saveProfile(context: Context, packageName: String, profile: SpaceProfile) {
        context.getSharedPreferences(SPACE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_PROFILE_PREFIX$packageName", profile.id)
            .apply()
    }
}

@Composable
fun LuminaSpaceScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val palette = rememberSpacePalette()

    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
        }
    }

    BackHandler(onBack = onBack)

    var allApps: List<SpaceGameItem> by remember { mutableStateOf(emptyList()) }
    var games: List<SpaceGameItem> by remember { mutableStateOf(emptyList()) }
    var profiles: Map<String, SpaceProfile> by remember { mutableStateOf(emptyMap()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var telemetry by remember { mutableStateOf(readSpaceTelemetry(context)) }
    var showPicker by remember { mutableStateOf(false) }
    var isLaunching by remember { mutableStateOf(false) }

    val warpAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val installed = loadLaunchableApps(context)
            val savedPackages = if (LuminaSpaceStore.hasInitialized(context)) {
                LuminaSpaceStore.loadPackages(context)
            } else {
                val detected = detectInstalledGamePackages(context)
                LuminaSpaceStore.savePackages(context, detected)
                detected
            }
            val installedMap = installed.associateBy { it.packageName }
            val resolvedGames = savedPackages.mapNotNull { installedMap[it] }
            val resolvedProfiles = resolvedGames.associate {
                it.packageName to LuminaSpaceStore.loadProfile(context, it.packageName)
            }
            withContext(Dispatchers.Main) {
                allApps = installed
                games = resolvedGames
                profiles = resolvedProfiles
                selectedIndex = 0
            }
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            telemetry = withContext(Dispatchers.IO) { readSpaceTelemetry(context) }
            delay(4000L)
        }
    }

    val safeIndex = if (games.isEmpty()) 0 else selectedIndex.coerceIn(0, games.lastIndex)
    val activeGame = games.getOrNull(safeIndex)
    val activeProfile = activeGame?.let { profiles[it.packageName] } ?: SpaceProfile.BALANCED

    val smoothParallax by animateFloatAsState(
        targetValue = safeIndex.toFloat() * 0.65f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "spaceRailParallax"
    )

    val warpProgress = warpAnim.value
    val hudAlpha = (1f - warpProgress * 2.2f).coerceIn(0f, 1f)

    fun togglePackage(pkg: String) {
        val currentList = games.map { it.packageName }.toMutableList()
        if (currentList.contains(pkg)) {
            currentList.remove(pkg)
        } else {
            currentList.add(pkg)
        }
        LuminaSpaceStore.savePackages(context, currentList)
        val appMap = allApps.associateBy { it.packageName }
        val updatedGames = currentList.mapNotNull { appMap[it] }
        games = updatedGames
        if (selectedIndex >= updatedGames.size) {
            selectedIndex = (updatedGames.size - 1).coerceAtLeast(0)
        }
        if (!profiles.containsKey(pkg)) {
            profiles = profiles + (pkg to LuminaSpaceStore.loadProfile(context, pkg))
        }
    }

    fun launchWithWarp(game: SpaceGameItem) {
        if (isLaunching) return
        isLaunching = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            warpAnim.snapTo(0f)
            warpAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutLinearInEasing)
            )
            val intent = context.packageManager.getLaunchIntentForPackage(game.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
            delay(260L)
            warpAnim.snapTo(0f)
            isLaunching = false
        }
    }

    val deviceLabel = remember {
        val brand = Build.MANUFACTURER.replaceFirstChar { it.uppercase(Locale.ROOT) }
        val model = Build.MODEL
        if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF04060C))
    ) {
        LuminaSpaceBackdrop(
            parallaxOffset = smoothParallax,
            warpProgress = warpProgress,
            accentColor = palette.primary
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x6604060C),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.42f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x9904060C),
                            Color(0xDD04060C)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = hudAlpha }
                .padding(horizontal = 30.dp, vertical = 18.dp)
        ) {
            SpaceTopHud(
                gameCount = games.size,
                telemetry = telemetry,
                palette = palette,
                onExit = onBack
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                SpaceGameRail(
                    games = games,
                    selectedIndex = safeIndex,
                    palette = palette,
                    onSelectGame = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedIndex = idx
                    },
                    onAddClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showPicker = true
                    }
                )
            }

            SpaceLowerDeck(
                activeGame = activeGame,
                activeProfile = activeProfile,
                deviceLabel = deviceLabel,
                isLaunching = isLaunching,
                palette = palette,
                onSelectProfile = { chosen ->
                    if (activeGame != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        LuminaSpaceStore.saveProfile(context, activeGame.packageName, chosen)
                        profiles = profiles + (activeGame.packageName to chosen)
                    }
                },
                onRemoveGame = {
                    if (activeGame != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        togglePackage(activeGame.packageName)
                    }
                },
                onStartClick = {
                    if (activeGame != null) {
                        launchWithWarp(activeGame)
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showPicker = true
                    }
                }
            )
        }
    }

    if (showPicker) {
        SpaceGamePickerDialog(
            allApps = allApps,
            selectedPackages = games.map { it.packageName }.toSet(),
            palette = palette,
            onToggle = { pkg ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                togglePackage(pkg)
            },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun SpaceTopHud(
    gameCount: Int,
    telemetry: SpaceTelemetry,
    palette: SpacePalette,
    onExit: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(palette.primary)
                )
                Text(
                    text = "Lumina Space",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 1
                )
                Surface(
                    shape = CircleShape,
                    color = palette.primaryContainer
                ) {
                    Text(
                        text = "$gameCount GAME",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "Pilih game, atur profil, lalu mulai.",
                style = MaterialTheme.typography.labelMedium,
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = palette.surface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    Text(
                        text = telemetry.timeText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.onSurface
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryStd,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${telemetry.batteryPct}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.onSurface
                        )
                    }

                    if (telemetry.tempC > 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeviceThermostat,
                                contentDescription = null,
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.0f°C", telemetry.tempC),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.onSurface
                            )
                        }
                    }
                }
            }

            val exitSource = remember { MutableInteractionSource() }
            val exitScale = pressScale(exitSource, 0.9f)
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .then(exitScale)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = exitSource,
                        indication = null,
                        onClick = onExit
                    ),
                shape = CircleShape,
                color = palette.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Keluar",
                        tint = palette.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceGameRail(
    games: List<SpaceGameItem>,
    selectedIndex: Int,
    palette: SpacePalette,
    onSelectGame: (Int) -> Unit,
    onAddClick: () -> Unit
) {
    if (games.isEmpty()) {
        val addSource = remember { MutableInteractionSource() }
        val addScale = pressScale(addSource, 0.94f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(92.dp)
                    .then(addScale)
                    .clip(RoundedCornerShape(30.dp))
                    .clickable(
                        interactionSource = addSource,
                        indication = null,
                        onClick = onAddClick
                    ),
                shape = RoundedCornerShape(30.dp),
                color = palette.surfaceHigh
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah Game",
                        tint = palette.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Text(
                text = "Tambahkan game pertamamu",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.onSurface
            )
            Text(
                text = "Game yang terpasang terdeteksi otomatis",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceVariant
            )
        }
        return
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        itemsIndexed(games, key = { _, item -> item.packageName }) { index, game ->
            val selected = index == selectedIndex
            val tileSize by animateDpAsState(
                targetValue = if (selected) 94.dp else 66.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "gameTileSize"
            )
            val corner by animateDpAsState(
                targetValue = if (selected) 31.dp else 21.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "gameTileCorner"
            )
            val lift by animateDpAsState(
                targetValue = if (selected) (-6).dp else 0.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "gameTileLift"
            )
            val tileAlpha by animateFloatAsState(
                targetValue = if (selected) 1f else 0.58f,
                animationSpec = tween(220),
                label = "gameTileAlpha"
            )
            val indicatorWidth by animateDpAsState(
                targetValue = if (selected) 30.dp else 8.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "gameIndicatorWidth"
            )
            val indicatorColor by animateColorAsState(
                targetValue = if (selected) palette.primary else palette.onSurfaceVariant.copy(alpha = 0.35f),
                animationSpec = tween(220),
                label = "gameIndicatorColor"
            )
            val itemSource = remember { MutableInteractionSource() }
            val itemScale = pressScale(itemSource, 0.93f)

            Column(
                modifier = Modifier.graphicsLayer { alpha = tileAlpha },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .height(112.dp)
                        .offset(y = lift),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .size(tileSize)
                            .then(itemScale)
                            .clip(RoundedCornerShape(corner))
                            .clickable(
                                interactionSource = itemSource,
                                indication = null
                            ) { onSelectGame(index) },
                        shape = RoundedCornerShape(corner),
                        color = if (selected) palette.surfaceHighest else palette.surfaceLow
                    ) {
                        AsyncImage(
                            model = game.icon,
                            contentDescription = game.label,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(if (selected) 5.dp else 3.dp)
                                .clip(RoundedCornerShape((corner - 6.dp).coerceAtLeast(15.dp))),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .width(indicatorWidth)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(indicatorColor)
                )
            }
        }

        item(key = "add_game_tile") {
            val addSource = remember { MutableInteractionSource() }
            val addScale = pressScale(addSource, 0.93f)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.height(112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .size(66.dp)
                            .then(addScale)
                            .clip(RoundedCornerShape(21.dp))
                            .clickable(
                                interactionSource = addSource,
                                indication = null,
                                onClick = onAddClick
                            ),
                        shape = RoundedCornerShape(21.dp),
                        color = palette.surfaceLow
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah Game",
                                tint = palette.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SpaceLowerDeck(
    activeGame: SpaceGameItem?,
    activeProfile: SpaceProfile,
    deviceLabel: String,
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelectProfile: (SpaceProfile) -> Unit,
    onRemoveGame: () -> Unit,
    onStartClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedContent(
                targetState = activeGame,
                transitionSpec = {
                    (slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { height -> height / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutVertically(tween(180)) { height -> -height / 4 } + fadeOut(tween(160)))
                },
                label = "spaceGameDetails"
            ) { game ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = game?.label ?: "Lumina Space",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (game != null) activeProfile.icon else Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = palette.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (game != null) {
                                        activeProfile.label.uppercase(Locale.ROOT)
                                    } else {
                                        "GAME SPACE"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onPrimaryContainer,
                                    maxLines = 1
                                )
                            }
                        }

                        Text(
                            text = if (game != null) {
                                "$deviceLabel • ${game.packageName}"
                            } else {
                                "$deviceLabel • Belum ada game dipilih"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = activeGame != null,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(140))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 430.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.surfaceHigh)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SpaceProfile.entries.forEachIndexed { idx, profile ->
                            val selected = profile == activeProfile
                            val bg by animateColorAsState(
                                targetValue = if (selected) palette.primaryContainer else Color.Transparent,
                                animationSpec = tween(200),
                                label = "profileChipBg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) palette.onPrimaryContainer else palette.onSurfaceVariant,
                                animationSpec = tween(200),
                                label = "profileChipFg"
                            )
                            val shape = spaceConnectedHorizontalShape(
                                index = idx,
                                count = SpaceProfile.entries.size,
                                outerRadius = 15.dp,
                                innerRadius = 11.dp
                            )

                            Row(
                                modifier = Modifier
                                    .clip(shape)
                                    .background(bg)
                                    .clickable(enabled = !isLaunching) { onSelectProfile(profile) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = profile.icon,
                                    contentDescription = null,
                                    tint = if (selected) palette.onPrimaryContainer else palette.primary.copy(alpha = 0.82f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = profile.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = fg,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    val removeSource = remember { MutableInteractionSource() }
                    val removeScale = pressScale(removeSource, 0.9f)
                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .then(removeScale)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = removeSource,
                                indication = null,
                                onClick = onRemoveGame
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surfaceHigh
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus Game",
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        val startSource = remember { MutableInteractionSource() }
        val startScale = pressScale(startSource, 0.94f, !isLaunching)

        Surface(
            modifier = Modifier
                .height(62.dp)
                .then(startScale)
                .clip(RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = startSource,
                    indication = null,
                    enabled = !isLaunching,
                    onClick = onStartClick
                ),
            shape = RoundedCornerShape(22.dp),
            color = palette.primary
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.onPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (activeGame != null) Icons.Rounded.PlayArrow else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = if (activeGame != null) "Start Game" else "Tambah Game",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

private fun spaceConnectedHorizontalShape(
    index: Int,
    count: Int,
    outerRadius: Dp = 16.dp,
    innerRadius: Dp = 4.dp
): Shape {
    return when {
        count <= 1 -> RoundedCornerShape(outerRadius)
        index <= 0 -> RoundedCornerShape(
            topStart = outerRadius,
            bottomStart = outerRadius,
            topEnd = innerRadius,
            bottomEnd = innerRadius
        )
        index >= count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            bottomStart = innerRadius,
            topEnd = outerRadius,
            bottomEnd = outerRadius
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

@Composable
private fun SpaceGamePickerDialog(
    allApps: List<SpaceGameItem>,
    selectedPackages: Set<String>,
    palette: SpacePalette,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(allApps, query) {
        if (query.isBlank()) {
            allApps
        } else {
            allApps.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
        }
    }
    val scheme = MaterialTheme.colorScheme

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.scrim.copy(alpha = 0.52f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.66f)
                    .fillMaxHeight(0.86f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(30.dp),
                color = palette.surfaceHighest
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Tambahkan Game",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurface
                            )
                            Text(
                                text = "${selectedPackages.size} game aktif di Lumina Space",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceVariant
                            )
                        }

                        val closeSource = remember { MutableInteractionSource() }
                        val closeScale = pressScale(closeSource, 0.9f)
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .then(closeScale)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = closeSource,
                                    indication = null,
                                    onClick = onDismiss
                                ),
                            shape = CircleShape,
                            color = palette.surfaceLow
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup",
                                    tint = palette.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.surfaceLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = "Cari game atau aplikasi...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = palette.onSurface,
                                        fontSize = 14.sp
                                    ),
                                    cursorBrush = SolidColor(palette.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        contentPadding = PaddingValues(bottom = 6.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            item(key = "empty_result") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Game tidak ditemukan",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.packageName }) { app ->
                                val checked = selectedPackages.contains(app.packageName)
                                val rowBg by animateColorAsState(
                                    targetValue = if (checked) {
                                        palette.primaryContainer.copy(alpha = 0.72f)
                                    } else {
                                        palette.surfaceLow
                                    },
                                    animationSpec = tween(180),
                                    label = "pickerRowBg"
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(rowBg)
                                        .clickable { onToggle(app.packageName) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(27.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (checked) palette.primary else palette.surfaceHighest
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (checked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.onPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun readSpaceTelemetry(context: Context): SpaceTelemetry {
    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) {
        ((level * 100f) / scale.toFloat()).roundToInt().coerceIn(0, 100)
    } else {
        0
    }
    val tempTenth = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val tempC = if (tempTenth > 0) tempTenth / 10f else 0f
    val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    return SpaceTelemetry(timeText = timeText, batteryPct = pct, tempC = tempC)
}

private fun loadLaunchableApps(context: Context): List<SpaceGameItem> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcherIntent, 0)
    }
    return resolved
        .mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val icon = runCatching { info.loadIcon(pm) }.getOrNull()
            SpaceGameItem(packageName = pkg, label = label, icon = icon)
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase(Locale.ROOT) }
}

private fun detectInstalledGamePackages(context: Context): List<String> {
    val pm = context.packageManager
    val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.getInstalledApplications(0)
    }
    return apps
        .filter { app ->
            val isGameCategory = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                app.category == ApplicationInfo.CATEGORY_GAME
            @Suppress("DEPRECATION")
            val isLegacyGame = (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            (isGameCategory || isLegacyGame) && pm.getLaunchIntentForPackage(app.packageName) != null
        }
        .map { it.packageName }
        .distinct()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
