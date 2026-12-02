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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RocketLaunch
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
    val panel: Color,
    val panelHigh: Color,
    val panelHighest: Color,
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
                panel = scheme.surfaceContainerLow.copy(alpha = 0.66f),
                panelHigh = scheme.surfaceContainerHigh.copy(alpha = 0.78f),
                panelHighest = scheme.surfaceContainerHighest.copy(alpha = 0.92f),
                onSurface = scheme.onSurface,
                onSurfaceVariant = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer
            )
        } else {
            SpacePalette(
                panel = Color(0xA6111620),
                panelHigh = Color(0xC2181E2A),
                panelHighest = Color(0xE0222A39),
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
        label = "spaceShelfParallax"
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
                .height(110.dp)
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
                .fillMaxHeight(0.38f)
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
                .padding(horizontal = 22.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                SpaceLibraryPanel(
                    modifier = Modifier
                        .width(280.dp)
                        .fillMaxHeight(),
                    games = games,
                    selectedIndex = safeIndex,
                    profiles = profiles,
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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    SpaceStatusStrip(
                        gameCount = games.size,
                        selectedIndex = safeIndex,
                        telemetry = telemetry,
                        palette = palette,
                        onExit = onBack
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SpaceHeroPane(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        activeGame = activeGame,
                        profiles = profiles,
                        deviceLabel = deviceLabel,
                        palette = palette,
                        onAddClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showPicker = true
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SpaceControlDock(
                activeGame = activeGame,
                activeProfile = activeProfile,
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
private fun SpaceLibraryPanel(
    modifier: Modifier,
    games: List<SpaceGameItem>,
    selectedIndex: Int,
    profiles: Map<String, SpaceProfile>,
    palette: SpacePalette,
    onSelectGame: (Int) -> Unit,
    onAddClick: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        color = palette.panel
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Spacer(modifier = Modifier.width(11.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lumina Space",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.primary)
                        )
                        Text(
                            text = "${games.size} game tersimpan",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                SpaceTonalIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Tambah Game",
                    containerColor = palette.panelHigh,
                    contentColor = palette.primary,
                    size = 38.dp,
                    onClick = onAddClick
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIBRARY",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.weight(1f))
                if (games.isNotEmpty()) {
                    Text(
                        text = "${selectedIndex + 1}/${games.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            if (games.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Rak masih kosong",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurface
                        )
                        Text(
                            text = "Tekan + untuk menambahkan game",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 4.dp)
                ) {
                    itemsIndexed(games, key = { _, item -> item.packageName }) { index, game ->
                        val selected = index == selectedIndex
                        val profile = profiles[game.packageName] ?: SpaceProfile.BALANCED
                        SpaceLibraryRow(
                            game = game,
                            profile = profile,
                            selected = selected,
                            palette = palette,
                            onClick = { onSelectGame(index) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceLibraryRow(
    game: SpaceGameItem,
    profile: SpaceProfile,
    selected: Boolean,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val corner by animateDpAsState(
        targetValue = if (selected) 22.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "libraryRowCorner"
    )
    val container by animateColorAsState(
        targetValue = if (selected) palette.panelHighest else Color.Transparent,
        animationSpec = tween(220),
        label = "libraryRowContainer"
    )
    val plate by animateColorAsState(
        targetValue = if (selected) palette.primaryContainer else palette.panelHigh,
        animationSpec = tween(220),
        label = "libraryRowPlate"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val rowScale = pressScale(interactionSource, 0.98f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(rowScale)
            .clip(RoundedCornerShape(corner))
            .background(container)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(plate),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = game.icon,
                contentDescription = game.label,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.width(11.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = game.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = profile.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) palette.primary else palette.onSurfaceVariant,
                maxLines = 1
            )
        }

        if (selected) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(palette.primary)
            )
        }
    }
}

@Composable
private fun SpaceStatusStrip(
    gameCount: Int,
    selectedIndex: Int,
    telemetry: SpaceTelemetry,
    palette: SpacePalette,
    onExit: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val compact = maxWidth < 430.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (compact) Arrangement.End else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
                    )
                    Text(
                        text = "MODE KONSOL",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (gameCount > 0) {
                        Text(
                            text = "${selectedIndex + 1} / $gameCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.panel
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Text(
                            text = telemetry.timeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.onSurface,
                            maxLines = 1
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatteryStd,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${telemetry.batteryPct}%",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.onSurface,
                                maxLines = 1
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
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = String.format(Locale.US, "%.0f°C", telemetry.tempC),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                SpaceTonalIconButton(
                    icon = Icons.Rounded.PowerSettingsNew,
                    contentDescription = "Keluar",
                    containerColor = palette.panel,
                    contentColor = palette.onSurfaceVariant,
                    size = 38.dp,
                    onClick = onExit
                )
            }
        }
    }
}

@Composable
private fun SpaceHeroPane(
    modifier: Modifier,
    activeGame: SpaceGameItem?,
    profiles: Map<String, SpaceProfile>,
    deviceLabel: String,
    palette: SpacePalette,
    onAddClick: () -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val artSize = minOf(maxWidth * 0.32f, maxHeight * 0.82f).coerceIn(96.dp, 176.dp)

        AnimatedContent(
            targetState = activeGame,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val enter = fadeIn(tween(240)) +
                    slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { width -> width / 8 } +
                    scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                val exit = fadeOut(tween(150)) +
                    slideOutHorizontally(tween(200)) { width -> -width / 12 } +
                    scaleOut(targetScale = 0.96f, animationSpec = tween(180))
                enter togetherWith exit
            },
            contentKey = { it?.packageName },
            contentAlignment = Alignment.Center,
            label = "spaceHeroSwap"
        ) { game ->
            if (game == null) {
                SpaceEmptyHero(
                    artSize = artSize,
                    palette = palette,
                    onAddClick = onAddClick
                )
            } else {
                val profile = profiles[game.packageName] ?: SpaceProfile.BALANCED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    SpaceHeroArtwork(
                        game = game,
                        size = artSize,
                        palette = palette
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "GAME TERPILIH",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = palette.primary,
                            maxLines = 1
                        )
                        Text(
                            text = game.label,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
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
                                    imageVector = profile.icon,
                                    contentDescription = null,
                                    tint = palette.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = profile.label.uppercase(Locale.ROOT),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onPrimaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                        Text(
                            text = "$deviceLabel • ${game.packageName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Profil ${profile.label} diterapkan otomatis saat game dimulai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceHeroArtwork(
    game: SpaceGameItem,
    size: Dp,
    palette: SpacePalette
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer { rotationZ = 8f }
                .clip(RoundedCornerShape(size * 0.34f))
                .background(palette.primary.copy(alpha = 0.16f))
        )
        Box(
            modifier = Modifier
                .size(size * 0.9f)
                .clip(RoundedCornerShape(size * 0.28f))
                .background(palette.panelHighest)
        ) {
            AsyncImage(
                model = game.icon,
                contentDescription = game.label,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.035f)
                    .clip(RoundedCornerShape(size * 0.24f)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun SpaceEmptyHero(
    artSize: Dp,
    palette: SpacePalette,
    onAddClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val interactionSource = remember { MutableInteractionSource() }
        val emptyScale = pressScale(interactionSource, 0.94f)
        Surface(
            modifier = Modifier
                .size(artSize.coerceAtMost(118.dp))
                .then(emptyScale)
                .clip(RoundedCornerShape(34.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onAddClick
                ),
            shape = RoundedCornerShape(34.dp),
            color = palette.panel
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah Game",
                    tint = palette.primary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
        Text(
            text = "Ruang game masih kosong",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.onSurface,
            maxLines = 1
        )
        Text(
            text = "Tambahkan game untuk mulai bermain.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun SpaceControlDock(
    activeGame: SpaceGameItem?,
    activeProfile: SpaceProfile,
    isLaunching: Boolean,
    palette: SpacePalette,
    onSelectProfile: (SpaceProfile) -> Unit,
    onRemoveGame: () -> Unit,
    onStartClick: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val compact = maxWidth < 640.dp

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = palette.panel
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeGame != null) {
                    if (!compact) {
                        Text(
                            text = "PROFIL",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurfaceVariant,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    SpaceProfileDeck(
                        activeProfile = activeProfile,
                        enabled = !isLaunching,
                        compact = compact,
                        palette = palette,
                        onSelectProfile = onSelectProfile
                    )
                } else {
                    Text(
                        text = "Pilih game dari library untuk mulai bermain.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                if (activeGame != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    SpaceTonalIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus Game",
                        containerColor = palette.panelHigh,
                        contentColor = palette.onSurfaceVariant,
                        size = 40.dp,
                        onClick = onRemoveGame
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                SpaceStartButton(
                    hasGame = activeGame != null,
                    isLaunching = isLaunching,
                    compact = compact,
                    palette = palette,
                    onClick = onStartClick
                )
            }
        }
    }
}

@Composable
private fun SpaceProfileDeck(
    activeProfile: SpaceProfile,
    enabled: Boolean,
    compact: Boolean,
    palette: SpacePalette,
    onSelectProfile: (SpaceProfile) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.panelHigh)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        SpaceProfile.entries.forEachIndexed { idx, profile ->
            val selected = profile == activeProfile
            val background by animateColorAsState(
                targetValue = if (selected) palette.primaryContainer else Color.Transparent,
                animationSpec = tween(200),
                label = "profileDeckBackground"
            )
            val content by animateColorAsState(
                targetValue = if (selected) palette.onPrimaryContainer else palette.onSurfaceVariant,
                animationSpec = tween(200),
                label = "profileDeckContent"
            )
            val shape = spaceConnectedShape(
                index = idx,
                count = SpaceProfile.entries.size,
                outerRadius = 13.dp,
                innerRadius = 8.dp
            )

            Text(
                text = profile.label,
                style = if (compact) {
                    MaterialTheme.typography.labelSmall
                } else {
                    MaterialTheme.typography.labelMedium
                },
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = content,
                maxLines = 1,
                modifier = Modifier
                    .clip(shape)
                    .background(background)
                    .clickable(enabled = enabled) { onSelectProfile(profile) }
                    .padding(
                        horizontal = if (compact) 9.dp else 12.dp,
                        vertical = 8.dp
                    )
            )
        }
    }
}

@Composable
private fun SpaceStartButton(
    hasGame: Boolean,
    isLaunching: Boolean,
    compact: Boolean,
    palette: SpacePalette,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val startScale = pressScale(interactionSource, 0.94f, !isLaunching)

    Surface(
        modifier = Modifier
            .height(if (compact) 48.dp else 54.dp)
            .then(startScale)
            .clip(RoundedCornerShape(if (compact) 17.dp else 19.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isLaunching,
                onClick = onClick
            ),
        shape = RoundedCornerShape(if (compact) 17.dp else 19.dp),
        color = palette.primary
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 26.dp else 30.dp)
                    .clip(CircleShape)
                    .background(palette.onPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasGame) Icons.Rounded.RocketLaunch else Icons.Rounded.Add,
                    contentDescription = null,
                    tint = palette.onPrimary,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
            }
            Text(
                text = when {
                    hasGame && compact -> "Mulai"
                    hasGame -> "Mulai Game"
                    compact -> "Tambah"
                    else -> "Tambah Game"
                },
                style = if (compact) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.Bold,
                color = palette.onPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SpaceTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    size: Dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val buttonScale = pressScale(interactionSource, 0.9f)

    Surface(
        modifier = Modifier
            .size(size)
            .then(buttonScale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

private fun spaceConnectedShape(
    index: Int,
    count: Int,
    outerRadius: Dp,
    innerRadius: Dp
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
                    .fillMaxWidth(0.72f)
                    .fillMaxHeight(0.9f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(32.dp),
                color = palette.panelHighest
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tambah Game",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = "${allApps.size} aplikasi terpasang",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        SpaceTonalIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            containerColor = palette.panelHigh,
                            contentColor = palette.onSurface,
                            size = 38.dp,
                            onClick = onDismiss
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.panelHigh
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
                                        color = palette.onSurfaceVariant,
                                        maxLines = 1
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
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            item(key = "empty_picker_result") {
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
                                val rowBackground by animateColorAsState(
                                    targetValue = if (checked) {
                                        palette.primaryContainer.copy(alpha = 0.72f)
                                    } else {
                                        palette.panelHigh
                                    },
                                    animationSpec = tween(180),
                                    label = "pickerRowBackground"
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(rowBackground)
                                        .clickable { onToggle(app.packageName) }
                                        .padding(horizontal = 11.dp, vertical = 10.dp),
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
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(27.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (checked) palette.primary else palette.panel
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedPackages.size} game dipilih",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onSurfaceVariant,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        val doneSource = remember { MutableInteractionSource() }
                        val doneScale = pressScale(doneSource, 0.95f)
                        Surface(
                            modifier = Modifier
                                .height(42.dp)
                                .then(doneScale)
                                .clip(RoundedCornerShape(15.dp))
                                .clickable(
                                    interactionSource = doneSource,
                                    indication = null,
                                    onClick = onDismiss
                                ),
                            shape = RoundedCornerShape(15.dp),
                            color = palette.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Selesai",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onPrimary,
                                    maxLines = 1
                                )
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
