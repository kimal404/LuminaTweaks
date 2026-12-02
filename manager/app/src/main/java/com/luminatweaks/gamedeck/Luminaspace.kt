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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.pressScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SPACE_PREFS = "lumina_space_prefs"
private const val KEY_SAVED_GAMES = "saved_game_packages"
private const val KEY_PROFILE_PREFIX = "game_profile_"

private val DeepSpaceBase = Color(0xFF05060A)
private val GlassSurface = Color(0xCC111420)
private val GlassBorder = Color(0x28FFFFFF)

enum class SpaceProfile(
    val id: String,
    val label: String,
    val accent: Color,
    val icon: ImageVector
) {
    POWERSAVE("powersave", "Hemat", Color(0xFF2EE59D), Icons.Rounded.BatterySaver),
    BALANCED("balanced", "Seimbang", Color(0xFF38BDF8), Icons.Rounded.Tune),
    GAMING("gaming", "Gaming", Color(0xFFF43F8E), Icons.Rounded.SportsEsports),
    PERFORMANCE("performance", "Performa", Color(0xFFF59E0B), Icons.Rounded.Bolt);

    companion object {
        fun fromId(raw: String?): SpaceProfile =
            entries.firstOrNull { it.id == raw } ?: GAMING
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

private data class StarPoint(
    val x: Float,
    val y: Float,
    val depth: Float,
    val radius: Float,
    val baseAlpha: Float,
    val phase: Float
)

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

    var allApps by remember { mutableStateOf<List<SpaceGameItem>>(emptyList()) }
    var games by remember { mutableStateOf<List<SpaceGameItem>>(emptyList()) }
    var profiles: Map<String, SpaceProfile> by remember { mutableStateOf(emptyMap()) }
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
            }
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            telemetry = withContext(Dispatchers.IO) { readSpaceTelemetry(context) }
            delay(4000L)
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { games.size.coerceAtLeast(1) }
    )

    val activeGame = games.getOrNull(pagerState.currentPage)
    val activeProfile = activeGame?.let { profiles[it.packageName] } ?: SpaceProfile.GAMING
    val nebulaAccent by animateColorAsState(
        targetValue = activeProfile.accent,
        animationSpec = tween(420),
        label = "spaceNebulaAccent"
    )

    val scrollProgress = if (games.isNotEmpty()) {
        pagerState.currentPage.toFloat() + pagerState.currentPageOffsetFraction
    } else {
        0f
    }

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
        games = currentList.mapNotNull { appMap[it] }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceBase)
    ) {
        DeepSpaceCanvas(
            parallaxOffset = scrollProgress,
            nebulaColor = nebulaAccent,
            warpProgress = warpProgress
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            SpaceTopHudBar(
                telemetry = telemetry,
                accent = nebulaAccent,
                modifier = Modifier.graphicsLayer { alpha = hudAlpha },
                onBack = onBack,
                onAddClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showPicker = true
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (games.isEmpty()) {
                    SpaceEmptyState(
                        accent = nebulaAccent,
                        onAddClick = { showPicker = true }
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 210.dp),
                        pageSpacing = 18.dp,
                        userScrollEnabled = !isLaunching,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val game = games[page]
                        val pageOffset = abs(
                            (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        ).coerceIn(0f, 1f)
                        val isCenter = page == pagerState.currentPage
                        val baseScale = 1f - (pageOffset * 0.14f)
                        val launchBoost = if (isCenter) warpProgress * 0.14f else 0f
                        val cardAlpha = if (isCenter) {
                            (1f - warpProgress * 0.85f).coerceIn(0f, 1f)
                        } else {
                            ((1f - pageOffset * 0.45f) * hudAlpha).coerceIn(0f, 1f)
                        }
                        val cardProfile = profiles[game.packageName] ?: SpaceProfile.GAMING

                        SpaceGameCard(
                            game = game,
                            profile = cardProfile,
                            isFocused = isCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.84f)
                                .graphicsLayer {
                                    scaleX = baseScale + launchBoost
                                    scaleY = baseScale + launchBoost
                                    alpha = cardAlpha
                                },
                            onClick = {
                                if (isCenter) {
                                    launchWithWarp(game)
                                } else {
                                    scope.launch { pagerState.animateScrollToPage(page) }
                                }
                            },
                            onRemove = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                togglePackage(game.packageName)
                            }
                        )
                    }
                }
            }

            if (activeGame != null) {
                SpaceBottomDock(
                    selectedProfile = activeProfile,
                    isLaunching = isLaunching,
                    modifier = Modifier.graphicsLayer { alpha = hudAlpha },
                    onSelectProfile = { chosen ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        LuminaSpaceStore.saveProfile(context, activeGame.packageName, chosen)
                        profiles = profiles + (activeGame.packageName to chosen)
                    },
                    onLaunch = { launchWithWarp(activeGame) }
                )
            } else {
                Spacer(modifier = Modifier.height(54.dp))
            }
        }
    }

    if (showPicker) {
        SpaceGamePickerDialog(
            allApps = allApps,
            selectedPackages = games.map { it.packageName }.toSet(),
            accent = nebulaAccent,
            onToggle = { pkg ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                togglePackage(pkg)
            },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun DeepSpaceCanvas(
    parallaxOffset: Float,
    nebulaColor: Color,
    warpProgress: Float
) {
    val stars = remember {
        val rng = Random(404)
        List(110) {
            val layer = when {
                it < 55 -> 0.35f
                it < 90 -> 0.7f
                else -> 1.15f
            }
            StarPoint(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                depth = layer,
                radius = 0.8f + layer * 1.15f,
                baseAlpha = 0.28f + rng.nextFloat() * 0.62f,
                phase = rng.nextFloat() * 6.283f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "spaceTwinkle")
    val twinkleTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "twinklePhase"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    nebulaColor.copy(alpha = 0.22f + warpProgress * 0.14f),
                    nebulaColor.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(cx, cy * 0.96f),
                radius = maxOf(w, h) * (0.58f + warpProgress * 0.25f)
            )
        )

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF3B82F6).copy(alpha = 0.09f),
                    Color.Transparent
                ),
                center = Offset(w * 0.18f, h * 0.2f),
                radius = maxOf(w, h) * 0.42f
            )
        )

        stars.forEach { star ->
            val shiftedX = (star.x - parallaxOffset * 0.08f * star.depth) % 1f
            val normX = if (shiftedX < 0f) shiftedX + 1f else shiftedX
            val sx = normX * w
            val sy = star.y * h

            val twinkle = 0.65f + 0.35f * sin(twinkleTime + star.phase)
            val alpha = (star.baseAlpha * twinkle).coerceIn(0.1f, 1f)

            if (warpProgress > 0.01f) {
                val dx = sx - cx
                val dy = sy - cy
                val dist = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
                val ux = dx / dist
                val uy = dy / dist
                val streakLen = (18f + dist * 0.55f) * warpProgress * star.depth
                val headX = sx + ux * streakLen
                val headY = sy + uy * streakLen
                drawLine(
                    color = Color.White.copy(alpha = (alpha + warpProgress * 0.35f).coerceAtMost(1f)),
                    start = Offset(sx, sy),
                    end = Offset(headX, headY),
                    strokeWidth = (star.radius * 0.95f).dp.toPx().coerceAtMost(3.2.dp.toPx()),
                    cap = StrokeCap.Round
                )
            } else {
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = star.radius.dp.toPx(),
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

@Composable
private fun SpaceTopHudBar(
    telemetry: SpaceTelemetry,
    accent: Color,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onAddClick: () -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LuminaBackButton(
                onBack = onBack,
                contentDescription = "Kembali"
            )

            Surface(
                shape = CircleShape,
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RocketLaunch,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Lumina Space",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = telemetry.timeText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryStd,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${telemetry.batteryPct}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }

                    if (telemetry.tempC > 0f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeviceThermostat,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.0f°C", telemetry.tempC),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            val addSource = remember { MutableInteractionSource() }
            val addScale = pressScale(addSource, 0.9f)
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .then(addScale)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = addSource,
                        indication = null,
                        onClick = onAddClick
                    ),
                shape = CircleShape,
                color = accent.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah Game",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceGameCard(
    game: SpaceGameItem,
    profile: SpaceProfile,
    isFocused: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) profile.accent.copy(alpha = 0.72f) else GlassBorder,
        animationSpec = tween(260),
        label = "cardBorderColor"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.97f)

    Surface(
        modifier = modifier
            .then(scaleModifier)
            .clip(RoundedCornerShape(28.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(28.dp),
        color = GlassSurface,
        border = BorderStroke(if (isFocused) 1.5.dp else 1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            profile.accent.copy(alpha = if (isFocused) 0.22f else 0.08f),
                            Color(0xE60B0E17)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = profile.accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, profile.accent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = profile.icon,
                            contentDescription = null,
                            tint = profile.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = profile.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus",
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    AsyncImage(
                        model = game.icon,
                        contentDescription = game.label,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = game.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = game.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceBottomDock(
    selectedProfile: SpaceProfile,
    isLaunching: Boolean,
    modifier: Modifier = Modifier,
    onSelectProfile: (SpaceProfile) -> Unit,
    onLaunch: () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = GlassSurface,
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpaceProfile.entries.forEach { profile ->
                    val selected = profile == selectedProfile
                    val bg by animateColorAsState(
                        targetValue = if (selected) {
                            profile.accent.copy(alpha = 0.24f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(200),
                        label = "dockProfileBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                        animationSpec = tween(200),
                        label = "dockProfileFg"
                    )

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(enabled = !isLaunching) { onSelectProfile(profile) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = profile.icon,
                            contentDescription = null,
                            tint = if (selected) profile.accent else fg,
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

                Spacer(modifier = Modifier.width(6.dp))

                val launchSource = remember { MutableInteractionSource() }
                val launchScale = pressScale(launchSource, 0.94f, !isLaunching)

                Row(
                    modifier = Modifier
                        .then(launchScale)
                        .clip(CircleShape)
                        .background(selectedProfile.accent)
                        .clickable(
                            interactionSource = launchSource,
                            indication = null,
                            enabled = !isLaunching,
                            onClick = onLaunch
                        )
                        .padding(horizontal = 20.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF05060A),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Mainkan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF05060A)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceEmptyState(
    accent: Color,
    onAddClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.RocketLaunch,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = "Belum ada game di Lumina Space",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onAddClick),
            shape = CircleShape,
            color = accent
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color(0xFF05060A),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Tambah Game",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF05060A)
                )
            }
        }
    }
}

@Composable
private fun SpaceGamePickerDialog(
    allApps: List<SpaceGameItem>,
    selectedPackages: Set<String>,
    accent: Color,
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.66f)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xF20D101A),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pilih Game",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.07f),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Cari aplikasi atau game...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.45f)
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 14.sp
                                ),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val checked = selectedPackages.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (checked) accent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f)
                                )
                                .clickable { onToggle(app.packageName) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.5f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (checked) accent else Color.White.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (checked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF05060A),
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
