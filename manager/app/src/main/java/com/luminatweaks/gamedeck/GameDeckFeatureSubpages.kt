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

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)

package com.luminatweaks.gamedeck

import androidx.compose.ui.res.stringResource
import com.luminatweaks.R
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.TouchOriginDialog
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.component.rememberDialogOrigin
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val subpageNoFontPadding = PlatformTextStyle(includeFontPadding = false)

private val MANAGER_CROSSHAIR_PRESETS = listOf(
    0xFFF5F7FA.toInt(),
    0xFF4ADE80.toInt(),
    0xFFF87171.toInt(),
    0xFF38BDF8.toInt(),
    0xFFFBBF24.toInt(),
    0xFFE879F9.toInt()
)

private val MANAGER_WHEEL_HUES = listOf(
    Color(0xFFFF0000),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF00FFFF),
    Color(0xFF0000FF),
    Color(0xFFFF00FF),
    Color(0xFFFF0000)
)

private val SATURATION_SAMPLE_COLORS = listOf(
    Color(0xFFE5484D),
    Color(0xFFF5A524),
    Color(0xFF46A758),
    Color(0xFF0090FF),
    Color(0xFF8E4EC6)
)

private const val MANAGER_AUDIO_BITRATE_BPS = 192_000L
private const val MANAGER_DEFAULT_TRIGGER_SIZE = 0.45f
private const val MANAGER_DEFAULT_TRIGGER_OPACITY = 0.85f
private const val MANAGER_DEFAULT_MACRO_SPEED = 1f
private const val MANAGER_MAX_NAME_LEN = 40

@Composable
private fun DeckSubpageScaffold(
    title: String,
    navBottomInset: Dp,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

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
                            text = title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    },
                    actions = actions,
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

private fun estimateRecordMbPerMin(bitrateMbps: Int, includeAudio: Boolean): Int {
    val videoBps = bitrateMbps.coerceIn(4, 16) * 1_000_000L
    val audioBps = if (includeAudio) MANAGER_AUDIO_BITRATE_BPS else 0L
    return (((videoBps + audioBps) * 60.0) / (8.0 * 1_000_000.0)).roundToInt().coerceAtLeast(1)
}

@Composable
internal fun ScreenRecordSettingsSubpage(
    config: ScreenRecordConfig,
    navBottomInset: Dp,
    onTick: () -> Unit,
    onChange: (ScreenRecordConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val session by GameDeckRecordService.sessionState.collectAsState()
    val locked = session.isRecording || session.isSaving
    val internalSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    val fpsOptions = remember(config.quality) {
        GameDeckCodecHelper.getFpsOptions(context, config.quality.maxShortSide)
    }
    val targetSize = remember(config.quality) {
        GameDeckCodecHelper.resolveTargetSize(context, config.quality.maxShortSide)
    }
    val effectiveFps = remember(config.fps, fpsOptions) {
        fpsOptions.firstOrNull { it.fps == config.fps && it.supported }?.fps
            ?: fpsOptions.lastOrNull { it.supported }?.fps
            ?: 60
    }
    val estMbPerMin = remember(config.bitrateMbps, config.audioMode) {
        estimateRecordMbPerMin(config.bitrateMbps, config.audioMode != ScreenRecordAudioMode.OFF)
    }

    LaunchedEffect(effectiveFps, config.fps, locked) {
        if (!locked && effectiveFps != config.fps) {
            onChange(config.copy(fps = effectiveFps))
        }
    }

    val unsupportedFps = remember(fpsOptions) { fpsOptions.filter { !it.supported } }
    val unsupportedText = if (unsupportedFps.isEmpty()) {
        null
    } else {
        val reasons = unsupportedFps.mapNotNull { it.reason }.distinct()
        val listStr = unsupportedFps.joinToString("/") { "${it.fps}" }
        when {
            reasons.size == 1 -> stringResource(R.string.deck_sr_fps_unavail_reason, listStr, reasons.first())
            reasons.isEmpty() -> stringResource(R.string.deck_sr_fps_unavail, listStr)
            else -> unsupportedFps.joinToString(" · ") { opt ->
                if (opt.reason.isNullOrBlank()) "${opt.fps} FPS" else "${opt.fps}: ${opt.reason}"
            }
        }
    }

    val heroBg by animateColorAsState(
        targetValue = when {
            session.isSaving -> scheme.secondaryContainer
            session.isRecording && session.isPaused -> scheme.tertiaryContainer
            session.isRecording -> scheme.errorContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "srMgrHeroBg"
    )
    val heroFg by animateColorAsState(
        targetValue = when {
            session.isSaving -> scheme.onSecondaryContainer
            session.isRecording && session.isPaused -> scheme.onTertiaryContainer
            session.isRecording -> scheme.onErrorContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.defaultEffectsSpec<Color>(),
        label = "srMgrHeroFg"
    )
    val audioIcon = when (config.audioMode) {
        ScreenRecordAudioMode.OFF -> Icons.AutoMirrored.Rounded.VolumeOff
        ScreenRecordAudioMode.INTERNAL -> Icons.Rounded.VideogameAsset
        ScreenRecordAudioMode.MIC -> Icons.Rounded.Mic
        ScreenRecordAudioMode.INTERNAL_AND_MIC -> Icons.Rounded.GraphicEq
    }

    DeckSubpageScaffold(
        title = stringResource(R.string.deck_mode_sr_title),
        navBottomInset = navBottomInset,
        onBack = onBack
    ) {
        item(key = "sr_status") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(heroBg)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(heroFg.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                session.isRecording && session.isPaused -> Icons.Rounded.Pause
                                session.isRecording -> Icons.Rounded.FiberManualRecord
                                else -> Icons.Rounded.Videocam
                            },
                            contentDescription = null,
                            tint = heroFg,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = when {
                                session.isSaving -> stringResource(R.string.deck_mode_sr_saving_video)
                                session.isRecording && session.isPaused -> stringResource(R.string.deck_sr_paused_fmt, formatRecordDuration(session.elapsedSec))
                                session.isRecording -> stringResource(R.string.deck_sr_recording_fmt, formatRecordDuration(session.elapsedSec))
                                else -> stringResource(R.string.deck_sr_ready)
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = if (session.isRecording) "tnum" else null,
                                platformStyle = subpageNoFontPadding
                            ),
                            color = heroFg
                        )
                        Text(
                            text = when {
                                session.isSaving -> stringResource(R.string.deck_sr_muxing)
                                session.isRecording -> stringResource(R.string.deck_sr_locked_desc)
                                else -> stringResource(R.string.deck_sr_start_hint)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = heroFg.copy(alpha = 0.78f)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeckInfoChip(config.quality.localizedLabel(), heroFg)
                    DeckInfoChip("$effectiveFps FPS", heroFg)
                    DeckInfoChip(config.audioMode.localizedLabel(), heroFg)
                    DeckInfoChip(stringResource(R.string.deck_sr_mb_per_min, estMbPerMin), heroFg)
                }

                if (session.isRecording && !session.isSaving) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val pauseLabel = if (session.isPaused) {
                            stringResource(R.string.deck_sr_resume)
                        } else {
                            stringResource(R.string.deck_sr_pause)
                        }
                        Button(
                            onClick = {
                                onTick()
                                GameDeckRecordService.togglePause(context)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (session.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(pauseLabel)
                        }
                        Button(
                            onClick = {
                                onTick()
                                GameDeckRecordService.stopRecording(context)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scheme.error,
                                contentColor = scheme.onError
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.deck_sr_stop))
                        }
                    }
                }
            }
        }

        item(key = "sr_video_group") {
            Column(modifier = Modifier.fillMaxWidth()) {
                DeckGroupHeader(
                    icon = Icons.Rounded.Movie,
                    title = stringResource(R.string.deck_sr_video)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DeckConnectedOptionChipsRow(
                        index = 0,
                        count = 3,
                        icon = Icons.Rounded.AspectRatio,
                        title = stringResource(R.string.deck_sr_resolution),
                        trailingLabel = "${targetSize.first}×${targetSize.second}",
                        options = ScreenRecordQuality.entries.map { it to it.localizedLabel() },
                        selected = config.quality,
                        enabled = !locked,
                        onSelect = { quality ->
                            onTick()
                            onChange(config.copy(quality = quality))
                        }
                    )

                    DeckConnectedOptionChipsRow(
                        index = 1,
                        count = 3,
                        icon = Icons.Rounded.Speed,
                        title = stringResource(R.string.deck_sr_frame_rate),
                        trailingLabel = "$effectiveFps FPS",
                        caption = unsupportedText,
                        options = fpsOptions.map { it.fps to "${it.fps}" },
                        enabledOptions = fpsOptions.map { it.supported },
                        selected = effectiveFps,
                        enabled = !locked,
                        onSelect = { fps ->
                            onTick()
                            onChange(config.copy(fps = fps))
                        }
                    )

                    DeckConnectedOptionChipsRow(
                        index = 2,
                        count = 3,
                        icon = Icons.Rounded.HighQuality,
                        title = "Bitrate",
                        trailingLabel = "${config.bitrateMbps} Mbps",
                        caption = stringResource(R.string.deck_sr_size_est, estMbPerMin),
                        options = RECORD_BITRATE_OPTIONS.map { it to "${it}M" },
                        selected = config.bitrateMbps,
                        enabled = !locked,
                        onSelect = { br ->
                            onTick()
                            onChange(config.copy(bitrateMbps = br))
                        }
                    )
                }
            }
        }

        item(key = "sr_audio_group") {
            Column(modifier = Modifier.fillMaxWidth()) {
                DeckGroupHeader(
                    icon = Icons.Rounded.GraphicEq,
                    title = stringResource(R.string.deck_sr_audio)
                )
                DeckConnectedOptionChipsRow(
                    index = 0,
                    count = 1,
                    icon = audioIcon,
                    title = stringResource(R.string.deck_sr_audio_source),
                    caption = when {
                        !internalSupported -> stringResource(R.string.deck_sr_audio_a10)
                        config.audioMode == ScreenRecordAudioMode.OFF -> stringResource(R.string.deck_sr_audio_off_desc)
                        config.audioMode == ScreenRecordAudioMode.INTERNAL -> stringResource(R.string.deck_sr_audio_int_desc)
                        config.audioMode == ScreenRecordAudioMode.MIC -> stringResource(R.string.deck_sr_audio_mic_desc)
                        else -> stringResource(R.string.deck_sr_audio_both_desc)
                    },
                    options = ScreenRecordAudioMode.entries.map { it to it.localizedLabel() },
                    enabledOptions = ScreenRecordAudioMode.entries.map { !it.usesInternal || internalSupported },
                    selected = config.audioMode,
                    enabled = !locked,
                    onSelect = { mode ->
                        onTick()
                        onChange(config.copy(audioMode = mode))
                    }
                )
            }
        }

        item(key = "sr_prefs_group") {
            Column(modifier = Modifier.fillMaxWidth()) {
                DeckGroupHeader(
                    icon = Icons.Rounded.Settings,
                    title = stringResource(R.string.settings_section_preferences)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DeckConnectedSwitchRow(
                        index = 0,
                        count = 2,
                        icon = Icons.Rounded.Visibility,
                        title = stringResource(R.string.deck_sr_auto_collapse),
                        subtitle = stringResource(R.string.deck_sr_auto_collapse_desc),
                        checked = config.autoCollapse,
                        onCheckedChange = { next ->
                            onTick()
                            onChange(config.copy(autoCollapse = next))
                        }
                    )

                    DeckConnectedActionRow(
                        index = 1,
                        count = 2,
                        icon = Icons.Rounded.Folder,
                        title = stringResource(R.string.deck_sr_save_location),
                        subtitle = "Movies/LuminaTweaks · MP4 H.264",
                        enabled = false,
                        showChevron = false,
                        onClick = {}
                    )
                }
            }
        }
    }
}

private fun snapChannel(raw: Float): Int {
    val rounded = ((raw / 10f).roundToInt() * 10)
        .coerceIn(ColorFilterConfig.MIN_CHANNEL_VALUE, ColorFilterConfig.MAX_CHANNEL_VALUE)
    val def = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
    return if (abs(rounded - def) <= 20) def else rounded
}

@Composable
internal fun ColorFilterSettingsSubpage(
    config: ColorFilterConfig,
    navBottomInset: Dp,
    onTick: () -> Unit,
    onChange: (ColorFilterConfig) -> Unit,
    onBack: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val latestConfig by rememberUpdatedState(config)
    val defaultVal = ColorFilterConfig.DEFAULT_CHANNEL_VALUE
    var satDraft by remember {
        mutableFloatStateOf((if (config.enabled) config.saturation else defaultVal).toFloat())
    }

    LaunchedEffect(config.enabled, config.saturation) {
        satDraft = (if (config.enabled) config.saturation else defaultVal).toFloat()
    }

    val pct = (satDraft / 10f).roundToInt()
    val canReset = config.enabled || satDraft.roundToInt() != defaultVal

    fun commitSat(sat: Int) {
        val safeSat = sat.coerceIn(
            ColorFilterConfig.MIN_CHANNEL_VALUE,
            ColorFilterConfig.MAX_CHANNEL_VALUE
        )
        val active = safeSat != defaultVal
        onChange(
            latestConfig.copy(
                enabled = active,
                preset = if (active) ColorFilterPreset.CUSTOM else ColorFilterPreset.DEFAULT,
                red = defaultVal,
                green = defaultVal,
                blue = defaultVal,
                saturation = safeSat,
                transitionDelayMs = ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS
            )
        )
    }

    DeckSubpageScaffold(
        title = stringResource(R.string.deck_cf_title),
        navBottomInset = navBottomInset,
        onBack = onBack,
        actions = {
            TextButton(
                enabled = canReset,
                onClick = {
                    onTick()
                    satDraft = defaultVal.toFloat()
                    commitSat(defaultVal)
                }
            ) {
                Text(stringResource(R.string.action_reset))
            }
        }
    ) {
        item(key = "cf_status") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (config.enabled) scheme.primaryContainer else scheme.surfaceContainerHigh)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val fg = if (config.enabled) scheme.onPrimaryContainer else scheme.onSurface
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(fg.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (config.enabled) {
                            stringResource(R.string.deck_cf_active)
                        } else {
                            stringResource(R.string.deck_cf_default)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                    Text(
                        text = stringResource(R.string.deck_cf_sub_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.78f)
                    )
                }
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = subpageNoFontPadding
                    ),
                    color = fg
                )
            }
        }

        item(key = "cf_controls") {
            Column(modifier = Modifier.fillMaxWidth()) {
                DeckGroupHeader(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.deck_cf_adjustment)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DeckConnectedFloatSliderRow(
                        index = 0,
                        count = 2,
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.deck_cf_saturation),
                        value = satDraft,
                        valueRange = ColorFilterConfig.MIN_CHANNEL_VALUE.toFloat()..ColorFilterConfig.MAX_CHANNEL_VALUE.toFloat(),
                        hapticStep = 100f,
                        valueLabel = { "${(it / 10f).roundToInt()}%" },
                        caption = stringResource(R.string.deck_cf_sat_caption),
                        onDraftChange = { satDraft = snapChannel(it).toFloat() },
                        onCommit = {
                            val snapped = snapChannel(satDraft)
                            satDraft = snapped.toFloat()
                            commitSat(snapped)
                        }
                    )

                    DeckConnectedSwitchRow(
                        index = 1,
                        count = 2,
                        icon = Icons.Rounded.RestartAlt,
                        title = stringResource(R.string.deck_cf_restore_title),
                        subtitle = stringResource(R.string.deck_cf_restore_sub_desc),
                        checked = config.autoRestoreOnExit,
                        onCheckedChange = { next ->
                            onTick()
                            onChange(
                                latestConfig.copy(
                                    autoRestoreOnExit = next,
                                    transitionDelayMs = ColorFilterConfig.DEFAULT_TRANSITION_DELAY_MS
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

private fun renderCrosshairPreviewBmp(
    context: Context,
    style: CrosshairStyle,
    colorArgb: Int,
    sizeDp: Int,
    thicknessDp: Float,
    density: Float
): Bitmap? {
    val drawable = ContextCompat.getDrawable(context, style.drawableRes)?.mutate() ?: return null
    val drawPx = (sizeDp * density).roundToInt().coerceAtLeast(8)
    val expandPx = thicknessDp.coerceIn(0f, 3f) * density
    val pad = ceil(expandPx).toInt() + 2
    val bmpSize = drawPx + pad * 2
    val solidColor = (0xFF shl 24) or (colorArgb and 0x00FFFFFF)
    drawable.alpha = 255
    drawable.colorFilter = PorterDuffColorFilter(solidColor, PorterDuff.Mode.SRC_IN)
    drawable.setBounds(pad, pad, pad + drawPx, pad + drawPx)
    val bmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    drawable.draw(canvas)
    if (expandPx > 0.1f) {
        val ringStep = (0.75f * density).coerceAtLeast(1f)
        val rings = ceil(expandPx / ringStep).toInt().coerceAtLeast(1)
        for (ring in 1..rings) {
            val r = expandPx * (ring.toFloat() / rings.toFloat())
            val samples = (2.0 * PI * r).roundToInt().coerceIn(8, 32)
            for (k in 0 until samples) {
                val angle = (2.0 * PI * k) / samples
                canvas.save()
                canvas.translate((cos(angle) * r).toFloat(), (sin(angle) * r).toFloat())
                drawable.draw(canvas)
                canvas.restore()
            }
        }
    }
    return bmp
}

@Composable
internal fun CrosshairSettingsSubpage(
    config: CrosshairConfig,
    navBottomInset: Dp,
    onTick: () -> Unit,
    onChange: (CrosshairConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val latestConfig by rememberUpdatedState(config)
    val styleRows = remember { CrosshairStyle.entries.chunked(4) }

    var sizeDraft by remember { mutableFloatStateOf(config.sizeDp.toFloat()) }
    var thicknessDraft by remember { mutableFloatStateOf(config.thicknessDp) }
    var alphaDraft by remember { mutableFloatStateOf(config.alpha) }
    var rotationDraft by remember { mutableFloatStateOf(config.rotationDeg.toFloat()) }
    var showWheel by remember { mutableStateOf(false) }
    var wheelHue by remember { mutableFloatStateOf(0f) }
    var wheelSat by remember { mutableFloatStateOf(0.8f) }
    var wheelVal by remember { mutableFloatStateOf(1f) }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(config.sizeDp) { sizeDraft = config.sizeDp.toFloat() }
    LaunchedEffect(config.thicknessDp) { thicknessDraft = config.thicknessDp }
    LaunchedEffect(config.alpha) { alphaDraft = config.alpha }
    LaunchedEffect(config.rotationDeg) { rotationDraft = config.rotationDeg.toFloat() }

    val previewSizeDp = sizeDraft.roundToInt().coerceIn(12, 54)
    val previewBmp = remember(config.style, config.colorArgb, previewSizeDp, thicknessDraft, density) {
        renderCrosshairPreviewBmp(context, config.style, config.colorArgb, previewSizeDp, thicknessDraft, density)
            ?.asImageBitmap()
    }
    val allSwatches = remember(config.customColors) {
        (config.customColors + MANAGER_CROSSHAIR_PRESETS).distinct()
    }
    val hexLabel = remember(config.colorArgb) {
        String.format(Locale.US, "#%06X", config.colorArgb and 0x00FFFFFF)
    }
    val pickedArgb = AndroidColor.HSVToColor(floatArrayOf(wheelHue, wheelSat, wheelVal))
    val pickedHex = String.format(Locale.US, "#%06X", pickedArgb and 0x00FFFFFF)

    DeckSubpageScaffold(
        title = "Crosshair",
        navBottomInset = navBottomInset,
        onBack = onBack,
        actions = {
            TextButton(onClick = {
                onTick()
                showResetDialog = true
            }) {
                Text(stringResource(R.string.action_reset))
            }
        }
    ) {
        item(key = "ch_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (config.enabled) scheme.primaryContainer.copy(alpha = 0.45f) else scheme.surfaceContainerLow)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.deck_ch_enable_cd),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface
                        )
                        Text(
                            text = if (config.enabled) {
                                stringResource(R.string.deck_ch_enabled_sub)
                            } else {
                                stringResource(R.string.status_off)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = { next ->
                            onTick()
                            onChange(latestConfig.copy(enabled = next))
                        },
                        thumbContent = {
                            Icon(
                                imageVector = if (config.enabled) Icons.Filled.Check else Icons.Filled.Close,
                                contentDescription = null,
                                tint = if (config.enabled) scheme.primary else scheme.surfaceContainerHighest,
                                modifier = Modifier.size(SwitchDefaults.IconSize)
                            )
                        }
                    )
                }

                val guide = scheme.outlineVariant.copy(alpha = 0.35f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(scheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawLine(guide, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx())
                        drawLine(guide, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.dp.toPx())
                    }
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp,
                            contentDescription = config.style.localizedLabel(),
                            contentScale = ContentScale.Fit,
                            alpha = if (config.enabled) alphaDraft else alphaDraft * 0.45f,
                            modifier = Modifier
                                .size((previewBmp.width / density).coerceAtMost(78f).dp)
                                .graphicsLayer { rotationZ = rotationDraft }
                        )
                    }
                }
            }
        }

        item(key = "ch_appearance") {
            Column(modifier = Modifier.fillMaxWidth()) {
                DeckGroupHeader(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.deck_ch_appearance)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(deckGroupedShape(0, 2, outer = 26.dp, inner = 4.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deck_ch_shape),
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurface
                        )
                        styleRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { st ->
                                    val selected = config.style == st
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) scheme.primaryContainer else scheme.surfaceContainerHighest,
                                        animationSpec = motion.fastEffectsSpec<Color>(),
                                        label = "mgrChStyleBg"
                                    )
                                    val fg by animateColorAsState(
                                        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                        animationSpec = motion.fastEffectsSpec<Color>(),
                                        label = "mgrChStyleFg"
                                    )
                                    val tileCorner by animateDpAsState(
                                        targetValue = if (selected) 22.dp else 14.dp,
                                        animationSpec = motion.fastSpatialSpec<Dp>(),
                                        label = "mgrChStyleCorner"
                                    )
                                    val src = remember { MutableInteractionSource() }
                                    val styleDesc = st.localizedLabel()
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .then(pressScale(src, 0.94f))
                                            .clip(RoundedCornerShape(tileCorner))
                                            .background(bg)
                                            .semantics {
                                                role = Role.RadioButton
                                                contentDescription = styleDesc
                                            }
                                            .clickable(interactionSource = src, indication = null) {
                                                onTick()
                                                onChange(latestConfig.copy(style = st))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(st.drawableRes),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(fg),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(deckGroupedShape(1, 2, outer = 26.dp, inner = 4.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.deck_ch_color),
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(config.colorArgb))
                                )
                                Text(
                                    text = hexLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                        platformStyle = subpageNoFontPadding
                                    ),
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val addSrc = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .then(pressScale(addSrc, 0.90f))
                                    .clip(CircleShape)
                                    .background(if (showWheel) scheme.primaryContainer else scheme.surfaceContainerHighest)
                                    .semantics { role = Role.Button }
                                    .clickable(interactionSource = addSrc, indication = null) {
                                        onTick()
                                        if (!showWheel) {
                                            val hsv = FloatArray(3)
                                            AndroidColor.colorToHSV(config.colorArgb, hsv)
                                            wheelHue = hsv[0]
                                            wheelSat = if (hsv[1] < 0.05f) 0.75f else hsv[1]
                                            wheelVal = hsv[2].coerceAtLeast(0.2f)
                                        }
                                        showWheel = !showWheel
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.deck_ch_add_custom_color),
                                    tint = if (showWheel) scheme.onPrimaryContainer else scheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            allSwatches.forEach { argb ->
                                val selected = config.colorArgb == argb
                                val src = remember { MutableInteractionSource() }
                                val swatchHex = remember(argb) {
                                    String.format(Locale.US, "#%06X", argb and 0x00FFFFFF)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .then(pressScale(src, 0.92f))
                                        .clip(CircleShape)
                                        .background(if (selected) scheme.primary else Color.Transparent)
                                        .semantics {
                                            role = Role.RadioButton
                                            contentDescription = swatchHex
                                        }
                                        .clickable(interactionSource = src, indication = null) {
                                            onTick()
                                            onChange(latestConfig.copy(colorArgb = argb))
                                        }
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) scheme.surfaceContainerHigh else Color.Transparent)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = showWheel,
                            enter = expandVertically(motion.defaultSpatialSpec<IntSize>()) + fadeIn(motion.fastEffectsSpec<Float>()),
                            exit = shrinkVertically(motion.fastSpatialSpec<IntSize>()) + fadeOut(motion.fastEffectsSpec<Float>())
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(scheme.surfaceContainer)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ManagerHsvColorWheel(
                                    hue = wheelHue,
                                    saturation = wheelSat,
                                    value = wheelVal,
                                    onHueSatChange = { h, s ->
                                        wheelHue = h
                                        wheelSat = s
                                    },
                                    modifier = Modifier.size(160.dp)
                                )
                                DeckExpressiveSlider(
                                    value = wheelVal,
                                    valueRange = 0.05f..1f,
                                    hapticDetentStep = 0.1f,
                                    onValueChange = { wheelVal = it.coerceIn(0.05f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(pickedArgb))
                                    )
                                    Text(
                                        text = pickedHex,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            platformStyle = subpageNoFontPadding
                                        ),
                                        color = scheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { showWheel = false }) {
                                        Text(stringResource(R.string.action_cancel))
                                    }
                                    Button(onClick = {
                                        onTick()
                                        val updatedColors = (listOf(pickedArgb) + latestConfig.customColors.filterNot { it == pickedArgb })
                                            .filterNot { it in MANAGER_CROSSHAIR_PRESETS }
                                            .take(6)
                                        onChange(latestConfig.copy(colorArgb = pickedArgb, customColors = updatedColors))
                                        showWheel = false
                                    }) {
                                        Text(stringResource(R.string.deck_ch_add))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "ch_tuning") {
            Column(modifier = Modifier.fillMaxWidth()) {
                DeckGroupHeader(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.deck_ch_tuning)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DeckConnectedFloatSliderRow(
                        index = 0,
                        count = 5,
                        icon = Icons.Rounded.OpenInFull,
                        title = stringResource(R.string.deck_ch_size),
                        value = sizeDraft,
                        valueRange = 12f..64f,
                        hapticStep = 4f,
                        valueLabel = { "${it.roundToInt().coerceIn(12, 64)} dp" },
                        onDraftChange = { sizeDraft = it.roundToInt().coerceIn(12, 64).toFloat() },
                        onCommit = {
                            val next = sizeDraft.roundToInt().coerceIn(12, 64)
                            if (next != latestConfig.sizeDp) onChange(latestConfig.copy(sizeDp = next))
                        }
                    )

                    val nativeThicknessLabel = stringResource(R.string.deck_ch_native)
                    DeckConnectedFloatSliderRow(
                        index = 1,
                        count = 5,
                        icon = Icons.Rounded.Tune,
                        title = stringResource(R.string.deck_ch_thickness),
                        value = thicknessDraft,
                        valueRange = 0f..3f,
                        hapticStep = 0.25f,
                        valueLabel = {
                            if (it <= 0.01f) nativeThicknessLabel
                            else String.format(Locale.US, "+%.2f dp", it)
                        },
                        onDraftChange = { thicknessDraft = ((it * 4f).roundToInt() / 4f).coerceIn(0f, 3f) },
                        onCommit = {
                            val stepped = ((thicknessDraft * 4f).roundToInt() / 4f).coerceIn(0f, 3f)
                            if (stepped != latestConfig.thicknessDp) onChange(latestConfig.copy(thicknessDp = stepped))
                        }
                    )

                    DeckConnectedFloatSliderRow(
                        index = 2,
                        count = 5,
                        icon = Icons.Rounded.Opacity,
                        title = stringResource(R.string.deck_ch_opacity),
                        value = alphaDraft,
                        valueRange = 0.25f..1f,
                        hapticStep = 0.05f,
                        valueLabel = { "${(it * 100f).roundToInt()}%" },
                        onDraftChange = { alphaDraft = it.coerceIn(0.25f, 1f) },
                        onCommit = {
                            val next = alphaDraft.coerceIn(0.25f, 1f)
                            if (next != latestConfig.alpha) onChange(latestConfig.copy(alpha = next))
                        }
                    )

                    DeckConnectedFloatSliderRow(
                        index = 3,
                        count = 5,
                        icon = Icons.Rounded.RotateRight,
                        title = stringResource(R.string.deck_ch_rotation),
                        value = rotationDraft,
                        valueRange = 0f..360f,
                        hapticStep = 15f,
                        valueLabel = { "${it.roundToInt().mod(360)}°" },
                        onDraftChange = { rotationDraft = it.roundToInt().mod(360).toFloat() },
                        onCommit = {
                            val next = rotationDraft.roundToInt().mod(360)
                            if (next != latestConfig.rotationDeg) onChange(latestConfig.copy(rotationDeg = next))
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(deckGroupedShape(4, 5, outer = 26.dp, inner = 4.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.deck_ch_position),
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurface
                            )
                            Text(
                                text = "X ${config.offsetXDp} · Y ${config.offsetYDp} dp",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum",
                                    platformStyle = subpageNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant
                            )
                        }
                        ManagerNudgeButton(Icons.Rounded.KeyboardArrowLeft, stringResource(R.string.deck_ch_move_left), onTick) {
                            onChange(latestConfig.copy(offsetXDp = (latestConfig.offsetXDp - 1).coerceIn(-60, 60)))
                        }
                        ManagerNudgeButton(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.deck_ch_move_up), onTick) {
                            onChange(latestConfig.copy(offsetYDp = (latestConfig.offsetYDp - 1).coerceIn(-60, 60)))
                        }
                        ManagerNudgeButton(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.deck_ch_move_down), onTick) {
                            onChange(latestConfig.copy(offsetYDp = (latestConfig.offsetYDp + 1).coerceIn(-60, 60)))
                        }
                        ManagerNudgeButton(Icons.Rounded.KeyboardArrowRight, stringResource(R.string.deck_ch_move_right), onTick) {
                            onChange(latestConfig.copy(offsetXDp = (latestConfig.offsetXDp + 1).coerceIn(-60, 60)))
                        }
                        ManagerNudgeButton(
                            icon = Icons.Rounded.RestartAlt,
                            contentDescription = stringResource(R.string.deck_ch_center_pos),
                            onTick = onTick,
                            repeatable = false
                        ) {
                            onChange(latestConfig.copy(offsetXDp = 0, offsetYDp = 0))
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        DeckConfirmDialog(
            icon = Icons.Rounded.RestartAlt,
            title = stringResource(R.string.deck_ch_reset_title),
            body = stringResource(R.string.deck_ch_reset_body),
            confirmLabel = "Reset",
            onDismiss = { showResetDialog = false },
            onConfirm = {
                onTick()
                showResetDialog = false
                onChange(
                    CrosshairConfig(
                        enabled = latestConfig.enabled,
                        customColors = latestConfig.customColors
                    )
                )
            }
        )
    }
}

@Composable
private fun ManagerHsvColorWheel(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueSatChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onHueSatChange)
    val selectedColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                fun update(pos: Offset) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = (minOf(size.width, size.height) / 2f - 4.dp.toPx()).coerceAtLeast(1f)
                    val dx = pos.x - cx
                    val dy = pos.y - cy
                    val sat = (hypot(dx, dy) / r).coerceIn(0f, 1f)
                    val h = ((atan2(dy, dx) * 180f / PI.toFloat()) + 360f) % 360f
                    latestOnChange(h, sat)
                }
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                update(down.position)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    update(change.position)
                }
            }
        }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = (size.minDimension / 2f - 4.dp.toPx()).coerceAtLeast(1f)
        val center = Offset(cx, cy)
        drawCircle(Brush.sweepGradient(MANAGER_WHEEL_HUES, center), r, center)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center, r), r, center)
        if (value < 0.999f) {
            drawCircle(Color.Black.copy(alpha = (1f - value).coerceIn(0f, 1f)), r, center)
        }
        val rad = hue * PI.toFloat() / 180f
        val tx = cx + cos(rad) * saturation.coerceIn(0f, 1f) * r
        val ty = cy + sin(rad) * saturation.coerceIn(0f, 1f) * r
        val thumbR = 7.5.dp.toPx()
        drawCircle(Color.Black.copy(alpha = 0.45f), thumbR + 1.5.dp.toPx(), Offset(tx, ty))
        drawCircle(selectedColor, thumbR, Offset(tx, ty))
        drawCircle(Color.White, thumbR, Offset(tx, ty), style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
private fun ManagerNudgeButton(
    icon: ImageVector,
    contentDescription: String,
    onTick: () -> Unit,
    repeatable: Boolean = true,
    onStep: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val latestOnStep by rememberUpdatedState(onStep)
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (pressed) scheme.primaryContainer else scheme.surfaceContainerHighest,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "mgrNudgeBg"
    )
    val fg by animateColorAsState(
        targetValue = if (pressed) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec<Color>(),
        label = "mgrNudgeFg"
    )

    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .semantics { role = Role.Button }
            .pointerInput(repeatable) {
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        pressed = true
                        onTick()
                        latestOnStep()
                        val job = if (repeatable) {
                            launch {
                                delay(280L)
                                while (true) {
                                    latestOnStep()
                                    delay(55L)
                                }
                            }
                        } else {
                            null
                        }
                        waitForUpOrCancellation()
                        job?.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun LandscapePhonePreview(
    cutoutOnRight: Boolean,
    modifier: Modifier = Modifier,
    screenOverlay: DrawScope.(left: Float, top: Float, width: Float, height: Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val bezelColor = if (scheme.surfaceContainerLowest == Color.Black) Color.Black else scheme.scrim
    val rimLight = scheme.outlineVariant.copy(alpha = 0.85f)
    val rimMid = scheme.onSurfaceVariant.copy(alpha = 0.42f)
    val buttonColor = scheme.outlineVariant.copy(alpha = 0.72f)
    val screenTop = scheme.surfaceContainerLow
    val screenBottom = scheme.surfaceContainer
    val dotColor = scheme.outlineVariant.copy(alpha = 0.22f)
    val gestureColor = scheme.onSurfaceVariant.copy(alpha = 0.34f)
    val lensHighlight = scheme.outlineVariant.copy(alpha = 0.24f)
    val innerRimColor = scheme.outlineVariant.copy(alpha = 0.24f)
    val screenPath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2.08f)
    ) {
        val btnThick = 2.4.dp.toPx()
        val btnGap = 1.dp.toPx()
        val padV = btnThick + btnGap
        val padH = 2.dp.toPx()
        val bodyLeft = padH
        val bodyTop = padV
        val bodyW = (size.width - padH * 2f).coerceAtLeast(1f)
        val bodyH = (size.height - padV * 2f).coerceAtLeast(1f)
        val outerR = (bodyH * 0.20f).coerceIn(16.dp.toPx(), 28.dp.toPx())
        val btnR = CornerRadius(btnThick * 0.5f, btnThick * 0.5f)

        val powerW = bodyW * 0.11f
        val volTinyW = bodyW * 0.045f
        val volW = bodyW * 0.082f
        val volGap = bodyW * 0.022f

        val topBtnY = bodyTop - btnThick + 0.5.dp.toPx()
        val bottomBtnY = bodyTop + bodyH - 0.5.dp.toPx()

        if (!cutoutOnRight) {
            val powerX = bodyLeft + bodyW * 0.27f
            drawRoundRect(buttonColor, Offset(powerX, topBtnY), Size(powerW, btnThick), btnR)

            val actionX = bodyLeft + bodyW * 0.17f
            val vol1X = actionX + volTinyW + volGap * 1.4f
            val vol2X = vol1X + volW + volGap
            drawRoundRect(buttonColor, Offset(actionX, bottomBtnY), Size(volTinyW, btnThick), btnR)
            drawRoundRect(buttonColor, Offset(vol1X, bottomBtnY), Size(volW, btnThick), btnR)
            drawRoundRect(buttonColor, Offset(vol2X, bottomBtnY), Size(volW, btnThick), btnR)
        } else {
            val actionX = bodyLeft + bodyW * 0.83f - volTinyW
            val vol1X = actionX - volGap * 1.4f - volW
            val vol2X = vol1X - volGap - volW
            drawRoundRect(buttonColor, Offset(actionX, topBtnY), Size(volTinyW, btnThick), btnR)
            drawRoundRect(buttonColor, Offset(vol1X, topBtnY), Size(volW, btnThick), btnR)
            drawRoundRect(buttonColor, Offset(vol2X, topBtnY), Size(volW, btnThick), btnR)

            val powerX = bodyLeft + bodyW * 0.73f - powerW
            drawRoundRect(buttonColor, Offset(powerX, bottomBtnY), Size(powerW, btnThick), btnR)
        }

        val rimBrush = Brush.linearGradient(
            colors = listOf(rimLight, rimMid, rimLight),
            start = Offset(bodyLeft, bodyTop),
            end = Offset(bodyLeft + bodyW, bodyTop + bodyH)
        )
        drawRoundRect(
            brush = rimBrush,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(outerR, outerR)
        )

        val metalThick = 2.dp.toPx()
        val bezelLeft = bodyLeft + metalThick
        val bezelTop = bodyTop + metalThick
        val bezelW = (bodyW - metalThick * 2f).coerceAtLeast(1f)
        val bezelH = (bodyH - metalThick * 2f).coerceAtLeast(1f)
        val bezelR = (outerR - metalThick).coerceAtLeast(10.dp.toPx())
        drawRoundRect(
            color = bezelColor,
            topLeft = Offset(bezelLeft, bezelTop),
            size = Size(bezelW, bezelH),
            cornerRadius = CornerRadius(bezelR, bezelR)
        )

        val screenInset = 4.dp.toPx()
        val sLeft = bezelLeft + screenInset
        val sTop = bezelTop + screenInset
        val sW = (bezelW - screenInset * 2f).coerceAtLeast(1f)
        val sH = (bezelH - screenInset * 2f).coerceAtLeast(1f)
        val sR = (bezelR - screenInset).coerceAtLeast(7.dp.toPx())

        screenPath.reset()
        screenPath.addRoundRect(
            RoundRect(
                left = sLeft,
                top = sTop,
                right = sLeft + sW,
                bottom = sTop + sH,
                cornerRadius = CornerRadius(sR, sR)
            )
        )

        clipPath(screenPath) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(screenTop, screenBottom),
                    startY = sTop,
                    endY = sTop + sH
                ),
                topLeft = Offset(sLeft, sTop),
                size = Size(sW, sH)
            )

            val dotStep = 14.dp.toPx()
            val dotR = 0.85.dp.toPx()
            var gy = sTop + dotStep * 0.6f
            while (gy < sTop + sH - dotStep * 0.3f) {
                var gx = sLeft + dotStep * 0.6f
                while (gx < sLeft + sW - dotStep * 0.3f) {
                    drawCircle(dotColor, dotR, Offset(gx, gy))
                    gx += dotStep
                }
                gy += dotStep
            }

            screenOverlay(sLeft, sTop, sW, sH)

            val gestW = sW * 0.24f
            val gestH = 2.4.dp.toPx()
            drawRoundRect(
                color = gestureColor,
                topLeft = Offset(sLeft + (sW - gestW) / 2f, sTop + sH - 5.5.dp.toPx()),
                size = Size(gestW, gestH),
                cornerRadius = CornerRadius(gestH / 2f, gestH / 2f)
            )

            val pillW = 6.dp.toPx()
            val pillH = (sH * 0.22f).coerceIn(20.dp.toPx(), 30.dp.toPx())
            val pillX = if (cutoutOnRight) {
                sLeft + sW - pillW - 4.5.dp.toPx()
            } else {
                sLeft + 4.5.dp.toPx()
            }
            val pillY = sTop + (sH - pillH) / 2f
            drawRoundRect(
                color = bezelColor,
                topLeft = Offset(pillX, pillY),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillW / 2f, pillW / 2f)
            )
            drawCircle(
                color = lensHighlight,
                radius = 1.6.dp.toPx(),
                center = Offset(pillX + pillW / 2f, pillY + pillH * 0.3f)
            )
        }

        drawRoundRect(
            color = innerRimColor,
            topLeft = Offset(sLeft, sTop),
            size = Size(sW, sH),
            cornerRadius = CornerRadius(sR, sR),
            style = Stroke(width = 0.75.dp.toPx())
        )
    }
}

@Composable
internal fun GameLockSettingsSubpage(
    config: GameLockConfig,
    navBottomInset: Dp,
    onTick: () -> Unit,
    onChange: (GameLockConfig) -> Unit,
    onBack: () -> Unit,
    panelSide: GameDeckSide = GameDeckSide.LEFT,
    handleStyle: GameDeckHandleStyle = GameDeckHandleStyle.PILL
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val maxDp = GameLockConfig.MAX_EDGE_ANTI_TOUCH_DP
    var edgeDraft by remember { mutableFloatStateOf(config.edgeAntiTouchDp.coerceIn(0, maxDp).toFloat()) }

    LaunchedEffect(config.edgeAntiTouchDp) {
        edgeDraft = config.edgeAntiTouchDp.coerceIn(0, maxDp).toFloat()
    }

    val currentDp = edgeDraft.roundToInt().coerceIn(0, maxDp)
    val navBlockActive = config.blockNav
    val topGuardDp = currentDp
    val effectiveSideDp = maxOf(if (navBlockActive) GameLockOverlay.NAV_SIDE_DP else 0, currentDp)
    val bottomGuardDp = maxOf(if (navBlockActive) GameLockOverlay.NAV_BOTTOM_DP else 0, currentDp)
    val screenCfg = LocalConfiguration.current
    val realLongSideDp = maxOf(screenCfg.screenWidthDp, screenCfg.screenHeightDp).coerceAtLeast(640)
    val realShortSideDp = minOf(screenCfg.screenWidthDp, screenCfg.screenHeightDp).coerceAtLeast(320)
    val sidePctText = String.format(
        java.util.Locale.US,
        "%.1f%%",
        (effectiveSideDp * 100f / realLongSideDp).coerceIn(0f, 100f)
    )
    val primary = scheme.primary
    val tertiary = scheme.tertiary
    val safeTickColor = scheme.onSurfaceVariant.copy(alpha = 0.24f)
    val handleVisible = handleStyle != GameDeckHandleStyle.HIDDEN
    val stripPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f) }

    val badgeActive = effectiveSideDp > 0 || bottomGuardDp > 0
    val badgeText = when {
        currentDp > 0 -> "$currentDp dp · $sidePctText"
        navBlockActive -> "Nav ${GameLockOverlay.NAV_SIDE_DP}/${GameLockOverlay.NAV_BOTTOM_DP} dp"
        else -> stringResource(R.string.opt_off)
    }

    DeckSubpageScaffold(
        title = stringResource(R.string.deck_gl_title),
        navBottomInset = navBottomInset,
        onBack = onBack,
        actions = {
            if (config.edgeAntiTouchDp > 0) {
                TextButton(onClick = {
                    onTick()
                    edgeDraft = 0f
                    onChange(config.copy(edgeAntiTouchDp = 0))
                }) {
                    Text(stringResource(R.string.deck_gl_turn_off))
                }
            }
        }
    ) {
        item(key = "gl_preview") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.deck_gl_preview),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (badgeActive) scheme.primaryContainer else scheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                platformStyle = subpageNoFontPadding
                            ),
                            color = if (badgeActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    LandscapePhonePreview(
                        cutoutOnRight = panelSide == GameDeckSide.LEFT
                    ) { sLeft, sTop, sW, sH ->
                        val stripW = if (effectiveSideDp > 0) {
                            ((effectiveSideDp.toFloat() / realLongSideDp.toFloat()) * sW)
                                .coerceIn(3.dp.toPx(), sW * 0.14f)
                        } else {
                            0f
                        }
                        val bottomH = if (bottomGuardDp > 0) {
                            ((bottomGuardDp.toFloat() / realShortSideDp.toFloat()) * sH)
                                .coerceIn(4.dp.toPx(), sH * 0.14f)
                        } else {
                            0f
                        }

                        // Subtle corner brackets marking the remaining playable area
                        val safeLeft = sLeft + stripW + 6.dp.toPx()
                        val safeRight = sLeft + sW - stripW - 6.dp.toPx()
                        val topH = if (topGuardDp > 0) {
                            ((topGuardDp.toFloat() / realShortSideDp.toFloat()) * sH)
                                .coerceIn(3.dp.toPx(), sH * 0.14f)
                        } else {
                            0f
                        }
                        val safeTop = sTop + topH + 6.dp.toPx()
                        val safeBottom = sTop + sH - bottomH - 6.dp.toPx()
                        if (safeRight - safeLeft > 24.dp.toPx() && safeBottom - safeTop > 24.dp.toPx()) {
                            val bLen = 8.dp.toPx()
                            val bStroke = 1.dp.toPx()
                            drawLine(safeTickColor, Offset(safeLeft, safeTop), Offset(safeLeft + bLen, safeTop), bStroke, StrokeCap.Round)
                            drawLine(safeTickColor, Offset(safeLeft, safeTop), Offset(safeLeft, safeTop + bLen), bStroke, StrokeCap.Round)
                            drawLine(safeTickColor, Offset(safeRight, safeTop), Offset(safeRight - bLen, safeTop), bStroke, StrokeCap.Round)
                            drawLine(safeTickColor, Offset(safeRight, safeTop), Offset(safeRight, safeTop + bLen), bStroke, StrokeCap.Round)
                            drawLine(safeTickColor, Offset(safeLeft, safeBottom), Offset(safeLeft + bLen, safeBottom), bStroke, StrokeCap.Round)
                            drawLine(safeTickColor, Offset(safeLeft, safeBottom), Offset(safeLeft, safeBottom - bLen), bStroke, StrokeCap.Round)
                            drawLine(safeTickColor, Offset(safeRight, safeBottom), Offset(safeRight - bLen, safeBottom), bStroke, StrokeCap.Round)
                            drawLine(safeTickColor, Offset(safeRight, safeBottom), Offset(safeRight, safeBottom - bLen), bStroke, StrokeCap.Round)
                        }

                        val borderColor = primary.copy(alpha = 0.90f)
                        val hatchColor = primary.copy(alpha = 0.34f)
                        val hatchStep = 6.dp.toPx()

                        if (topH > 0f) {
                            val topBrush = Brush.verticalGradient(
                                colors = listOf(primary.copy(alpha = 0.42f), primary.copy(alpha = 0.16f)),
                                startY = sTop,
                                endY = sTop + topH
                            )
                            drawRect(topBrush, Offset(sLeft, sTop), Size(sW, topH))
                            drawLine(
                                color = borderColor,
                                start = Offset(sLeft, sTop + topH),
                                end = Offset(sLeft + sW, sTop + topH),
                                strokeWidth = 1.1.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        if (bottomH > 0f) {
                            val by = sTop + sH - bottomH
                            val bottomColor = if (currentDp > 0) primary else tertiary
                            val bottomBrush = Brush.verticalGradient(
                                colors = listOf(bottomColor.copy(alpha = 0.16f), bottomColor.copy(alpha = 0.42f)),
                                startY = by,
                                endY = sTop + sH
                            )
                            drawRect(bottomBrush, Offset(sLeft, by), Size(sW, bottomH))
                            drawLine(
                                color = bottomColor.copy(alpha = 0.90f),
                                start = Offset(sLeft, by),
                                end = Offset(sLeft + sW, by),
                                strokeWidth = 1.1.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        if (stripW > 0f) {
                            val midTop = sTop + topH
                            val midBottom = (sTop + sH - bottomH).coerceAtLeast(midTop)
                            val handleHPreview = (sH * 0.13f).coerceIn(14.dp.toPx(), 24.dp.toPx())
                            val gapPad = 4.dp.toPx()
                            val gapTop = ((sTop + sH / 2f) - handleHPreview / 2f - gapPad).coerceIn(midTop, midBottom)
                            val gapBottom = ((sTop + sH / 2f) + handleHPreview / 2f + gapPad).coerceIn(midTop, midBottom)

                            listOf(true, false).forEach { isStart ->
                                val x0 = if (isStart) sLeft else sLeft + sW - stripW
                                val isHandleSide = (isStart && panelSide == GameDeckSide.LEFT) ||
                                    (!isStart && panelSide == GameDeckSide.RIGHT)
                                val segments = if (isHandleSide && handleVisible) {
                                    listOf(midTop to gapTop, gapBottom to midBottom)
                                } else {
                                    listOf(midTop to midBottom)
                                }
                                val gradBrush = Brush.horizontalGradient(
                                    colors = if (isStart) {
                                        listOf(primary.copy(alpha = 0.44f), primary.copy(alpha = 0.18f))
                                    } else {
                                        listOf(primary.copy(alpha = 0.18f), primary.copy(alpha = 0.44f))
                                    },
                                    startX = x0,
                                    endX = x0 + stripW
                                )
                                val innerEdgeX = if (isStart) x0 + stripW else x0
                                segments.forEach { (segTop, segBottom) ->
                                    if (segBottom <= segTop) return@forEach
                                    stripPath.reset()
                                    stripPath.addRect(androidx.compose.ui.geometry.Rect(x0, segTop, x0 + stripW, segBottom))
                                    drawPath(stripPath, gradBrush)
                                    clipPath(stripPath) {
                                        var hx = x0 - sH
                                        while (hx < x0 + stripW + sH) {
                                            drawLine(
                                                color = hatchColor,
                                                start = Offset(hx, segBottom),
                                                end = Offset(hx + (segBottom - segTop), segTop),
                                                strokeWidth = 0.9.dp.toPx()
                                            )
                                            hx += hatchStep
                                        }
                                    }
                                    drawLine(
                                        color = borderColor,
                                        start = Offset(innerEdgeX, segTop),
                                        end = Offset(innerEdgeX, segBottom),
                                        strokeWidth = 1.1.dp.toPx(),
                                        pathEffect = dashEffect
                                    )
                                }
                            }
                        }

                        if (handleVisible) {
                            val isLine = handleStyle == GameDeckHandleStyle.LINE
                            val hw = (if (isLine) 2.5f else 4.2f).dp.toPx()
                            val hh = (sH * 0.13f).coerceIn(14.dp.toPx(), 24.dp.toPx())
                            val hx = if (panelSide == GameDeckSide.LEFT) {
                                sLeft + 1.5.dp.toPx()
                            } else {
                                sLeft + sW - hw - 1.5.dp.toPx()
                            }
                            val hy = sTop + (sH - hh) / 2f
                            drawRoundRect(
                                color = primary,
                                topLeft = Offset(hx, hy),
                                size = Size(hw, hh),
                                cornerRadius = CornerRadius(hw / 2f, hw / 2f)
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !badgeActive,
                        enter = fadeIn(motion.fastEffectsSpec<Float>()),
                        exit = fadeOut(motion.fastEffectsSpec<Float>())
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.surfaceContainerHigh.copy(alpha = 0.90f)
                        ) {
                            Text(
                                text = stringResource(R.string.deck_gl_protection_off),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    platformStyle = subpageNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(scheme.primary.copy(alpha = 0.35f))
                        )
                        Text(
                            text = if (effectiveSideDp > 0) {
                                stringResource(R.string.deck_gl_edges_fmt, effectiveSideDp)
                            } else {
                                stringResource(R.string.deck_gl_edge_zone)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                platformStyle = subpageNoFontPadding
                            ),
                            color = scheme.onSurfaceVariant
                        )
                    }
                    if (navBlockActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 12.dp, height = 5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(scheme.tertiary.copy(alpha = 0.45f))
                            )
                            Text(
                                text = stringResource(R.string.deck_gl_nav_block_fmt, bottomGuardDp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    platformStyle = subpageNoFontPadding
                                ),
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                    if (handleVisible) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 4.dp, height = 11.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary)
                            )
                            Text(
                                text = stringResource(R.string.deck_gl_handle),
                                style = MaterialTheme.typography.labelSmall.copy(platformStyle = subpageNoFontPadding),
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item(key = "gl_controls") {
            Column(modifier = Modifier.fillMaxWidth()) {
                DeckGroupHeader(
                    icon = Icons.Rounded.Shield,
                    title = stringResource(R.string.deck_gl_edge_protection)
                )
                val offWidthLabel = stringResource(R.string.opt_off)
                DeckConnectedFloatSliderRow(
                    index = 0,
                    count = 1,
                    icon = Icons.Rounded.TouchApp,
                    title = stringResource(R.string.deck_gl_edge_width),
                    value = edgeDraft,
                    valueRange = 0f..maxDp.toFloat(),
                    hapticStep = 4f,
                    valueLabel = {
                        val v = it.roundToInt().coerceIn(0, maxDp)
                        if (v == 0) offWidthLabel else "$v dp"
                    },
                    caption = if (navBlockActive) {
                        stringResource(R.string.deck_gl_caption_nav, GameLockOverlay.NAV_SIDE_DP, GameLockOverlay.NAV_BOTTOM_DP)
                    } else {
                        stringResource(R.string.deck_gl_caption)
                    },
                    onDraftChange = { edgeDraft = it.roundToInt().coerceIn(0, maxDp).toFloat() },
                    onCommit = {
                        val next = edgeDraft.roundToInt().coerceIn(0, maxDp)
                        if (next != config.edgeAntiTouchDp) {
                            onChange(config.copy(edgeAntiTouchDp = next))
                        }
                    }
                )
            }
        }
    }
}

private sealed interface ManagerRenameTarget {
    data class MacroItem(val id: String, val currentName: String) : ManagerRenameTarget
    data class TriggerItem(val id: String, val currentName: String, val fallbackTitle: String) : ManagerRenameTarget
}

private sealed interface ManagerDeleteTarget {
    data class MacroItem(val id: String, val name: String) : ManagerDeleteTarget
    data class TriggerItem(val id: String, val name: String) : ManagerDeleteTarget
}

@Composable
internal fun MappingSettingsSubpage(
    config: MappingConfig,
    navBottomInset: Dp,
    onTick: () -> Unit,
    onChange: (MappingConfig) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val existingMacroIds = remember(config.macros) { config.macros.map { it.id }.toSet() }
    val standaloneTriggers = remember(config.buttons, existingMacroIds) {
        config.buttons.mapIndexedNotNull { idx, btn ->
            val boundToMacro = btn.mode == ButtonMode.MACRO && btn.macroId != null && btn.macroId in existingMacroIds
            if (boundToMacro) null else idx to btn
        }
    }
    var expandedKey by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<ManagerRenameTarget?>(null) }
    var deleteTarget by remember { mutableStateOf<ManagerDeleteTarget?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    val importOrigin = rememberDialogOrigin()
    var importOriginPoint by remember { mutableStateOf(Offset(0.5f, 0.5f)) }

    val savedMsgFmt = stringResource(R.string.deck_map_saved_fmt)
    val saveErrMsg = stringResource(R.string.deck_map_save_err)
    val importOkFmt = stringResource(R.string.deck_mp_imported_ok)
    val importDropFmt = stringResource(R.string.deck_mp_imported_drop)

    val hasItems = config.macros.isNotEmpty() || standaloneTriggers.isNotEmpty()

    DeckSubpageScaffold(
        title = stringResource(R.string.deck_map_title),
        navBottomInset = navBottomInset,
        onBack = onBack
    ) {
        item(key = "mp_import_hero") {
            val importSource = remember { MutableInteractionSource() }
            Row(
                modifier = importOrigin
                    .trackedModifier()
                    .fillMaxWidth()
                    .then(pressScale(importSource, 0.985f))
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.primaryContainer)
                    .semantics { role = Role.Button }
                    .clickable(
                        interactionSource = importSource,
                        indication = null
                    ) {
                        onTick()
                        importOriginPoint = importOrigin.origin
                        showImportDialog = true
                    }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.deck_map_import_preset),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            platformStyle = subpageNoFontPadding
                        ),
                        color = scheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.deck_mp_import_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(scheme.onPrimaryContainer.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (!hasItems) {
            item(key = "mp_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(scheme.surfaceContainerLow)
                        .padding(horizontal = 24.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.deck_map_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.deck_mp_empty_sub_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (config.macros.isNotEmpty()) {
            item(key = "mp_macros_group") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DeckGroupHeader(
                        icon = Icons.Rounded.Gesture,
                        title = stringResource(R.string.deck_mp_saved_macros_cnt, config.macros.size)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        config.macros.forEachIndexed { idx, macro ->
                            val boundIdx = config.buttons.indexOfFirst {
                                it.mode == ButtonMode.MACRO && it.macroId == macro.id
                            }
                            val boundBtn = boundIdx.takeIf { it >= 0 }?.let { config.buttons[it] }
                            val code = if (boundBtn != null) {
                                resolvedTriggerLabel(boundBtn, boundIdx + 1)
                            } else {
                                "M${idx + 1}"
                            }
                            val key = "macro:${macro.id}"
                            val expanded = expandedKey == key
                            val modeLabel = if (macro.repeat) "Loop" else stringResource(R.string.deck_map_once)
                            val turboLabel = if (macro.trimIdle) " · Turbo" else ""
                            val sub = "${String.format(Locale.US, "%.1fs", estimatedMacroDurationMs(macro) / 1000f)} · ${formatSpeed2(macro.speed)} · $modeLabel$turboLabel"

                            ManagerMacroRow(
                                macro = macro,
                                boundButton = boundBtn,
                                badgeLabel = code,
                                subtitle = sub,
                                shape = deckGroupedShape(idx, config.macros.size, outer = 26.dp, inner = 4.dp),
                                expanded = expanded,
                                canBind = boundBtn != null || config.buttons.size < MAX_BUTTONS,
                                onTick = onTick,
                                onToggleExpand = { expandedKey = if (expanded) null else key },
                                onToggle = { next ->
                                    if (boundBtn != null) {
                                        val nextBtns = config.buttons.map {
                                            if (it.id == boundBtn.id) it.copy(enabled = next) else it
                                        }
                                        onChange(config.copy(enabled = nextBtns.any { it.enabled }, lockPositions = true, buttons = nextBtns))
                                    } else if (next && config.buttons.size < MAX_BUTTONS) {
                                        val btn = newMapButton(config.buttons.size, ButtonMode.MACRO, macro.id)
                                        onChange(config.copy(enabled = true, lockPositions = true, buttons = config.buttons + btn))
                                    }
                                },
                                onSelectSlot = { slot ->
                                    if (boundBtn != null) {
                                        val nextBtns = config.buttons.map {
                                            if (it.id == boundBtn.id) it.copy(label = slot) else it
                                        }
                                        onChange(config.copy(lockPositions = true, buttons = nextBtns))
                                    } else if (config.buttons.size < MAX_BUTTONS) {
                                        val btn = newMapButton(config.buttons.size, ButtonMode.MACRO, macro.id).copy(label = slot)
                                        onChange(config.copy(enabled = true, lockPositions = true, buttons = config.buttons + btn))
                                    }
                                },
                                onUpdateMacro = { updated ->
                                    onChange(
                                        config.copy(
                                            lockPositions = true,
                                            macros = config.macros.map { if (it.id == macro.id) updated else it }
                                        )
                                    )
                                },
                                onUpdateButton = { updated ->
                                    onChange(
                                        config.copy(
                                            lockPositions = true,
                                            buttons = config.buttons.map { if (it.id == updated.id) updated else it }
                                        )
                                    )
                                },
                                onRename = { renameTarget = ManagerRenameTarget.MacroItem(macro.id, macro.name) },
                                onSave = {
                                    PresetFileIO.saveMacroToDownloads(context, macro, boundBtn)
                                        .onSuccess { savedName ->
                                            Toast.makeText(
                                                context,
                                                String.format(Locale.US, savedMsgFmt, savedName),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(
                                                context,
                                                err.message ?: saveErrMsg,
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                },
                                onDelete = { deleteTarget = ManagerDeleteTarget.MacroItem(macro.id, macro.name) }
                            )
                        }
                    }
                }
            }
        }

        if (standaloneTriggers.isNotEmpty()) {
            item(key = "mp_triggers_group") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DeckGroupHeader(
                        icon = Icons.Rounded.TouchApp,
                        title = stringResource(R.string.deck_mp_overlay_triggers_cnt, standaloneTriggers.size, MAX_BUTTONS)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        standaloneTriggers.forEachIndexed { listIdx, (btnIdx, btn) ->
                            val code = resolvedTriggerLabel(btn, btnIdx + 1)
                            val fallbackTitle = when (btn.mode) {
                                ButtonMode.TAP -> stringResource(R.string.deck_map_target_tap)
                                ButtonMode.TURBO -> "Repeat tap"
                                ButtonMode.MACRO -> stringResource(R.string.deck_map_macro_slot)
                            }
                            val title = btn.name?.takeIf { it.isNotBlank() } ?: fallbackTitle
                            val sub = if (btn.mode == ButtonMode.TURBO) {
                                "${btn.repeatIntervalMs}ms · ${btn.repeatHoldMs}ms · ${btn.repeatRadiusPct}%"
                            } else {
                                "${triggerChipHeightDp(btn.size)}dp · ${(btn.opacity * 100f).roundToInt()}%"
                            }
                            val key = "btn:${btn.id}"
                            val expanded = expandedKey == key

                            ManagerTriggerRow(
                                button = btn,
                                badgeLabel = code,
                                title = title,
                                subtitle = sub,
                                shape = deckGroupedShape(listIdx, standaloneTriggers.size, outer = 26.dp, inner = 4.dp),
                                expanded = expanded,
                                onTick = onTick,
                                onToggleExpand = { expandedKey = if (expanded) null else key },
                                onToggle = { next ->
                                    val nextBtns = config.buttons.map {
                                        if (it.id == btn.id) it.copy(enabled = next) else it
                                    }
                                    onChange(config.copy(enabled = nextBtns.any { it.enabled }, lockPositions = true, buttons = nextBtns))
                                },
                                onUpdateButton = { updated ->
                                    onChange(
                                        config.copy(
                                            lockPositions = true,
                                            buttons = config.buttons.map { if (it.id == updated.id) updated else it }
                                        )
                                    )
                                },
                                onRename = {
                                    renameTarget = ManagerRenameTarget.TriggerItem(
                                        id = btn.id,
                                        currentName = btn.name.orEmpty(),
                                        fallbackTitle = fallbackTitle
                                    )
                                },
                                onDelete = {
                                    deleteTarget = ManagerDeleteTarget.TriggerItem(btn.id, title)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        ManagerRenameDialog(
            target = target,
            onTick = onTick,
            onDismiss = { renameTarget = null },
            onSave = { nextText ->
                when (target) {
                    is ManagerRenameTarget.MacroItem -> {
                        val cleaned = nextText.trim().take(MANAGER_MAX_NAME_LEN)
                        if (cleaned.isNotEmpty()) {
                            onChange(
                                config.copy(
                                    lockPositions = true,
                                    macros = config.macros.map { if (it.id == target.id) it.copy(name = cleaned) else it }
                                )
                            )
                        }
                    }
                    is ManagerRenameTarget.TriggerItem -> {
                        val cleaned = nextText.trim().take(MANAGER_MAX_NAME_LEN)
                        onChange(
                            config.copy(
                                lockPositions = true,
                                buttons = config.buttons.map {
                                    if (it.id == target.id) it.copy(name = cleaned.ifEmpty { null }) else it
                                }
                            )
                        )
                    }
                }
                renameTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        val isMacro = target is ManagerDeleteTarget.MacroItem
        val name = when (target) {
            is ManagerDeleteTarget.MacroItem -> target.name
            is ManagerDeleteTarget.TriggerItem -> target.name
        }
        DeckConfirmDialog(
            icon = Icons.Rounded.DeleteOutline,
            title = if (isMacro) {
                stringResource(R.string.deck_mp_delete_macro_title)
            } else {
                stringResource(R.string.deck_mp_delete_trigger_title)
            },
            body = if (isMacro) {
                stringResource(R.string.deck_mp_delete_macro_body, name)
            } else {
                stringResource(R.string.deck_mp_delete_trigger_body, name)
            },
            confirmLabel = stringResource(R.string.deck_map_delete),
            destructive = true,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onTick()
                when (target) {
                    is ManagerDeleteTarget.MacroItem -> {
                        if (expandedKey == "macro:${target.id}") expandedKey = null
                        val nextBtns = config.buttons.filterNot { it.mode == ButtonMode.MACRO && it.macroId == target.id }
                        onChange(
                            config.copy(
                                enabled = nextBtns.any { it.enabled },
                                lockPositions = true,
                                macros = config.macros.filter { it.id != target.id },
                                buttons = nextBtns
                            )
                        )
                    }
                    is ManagerDeleteTarget.TriggerItem -> {
                        if (expandedKey == "btn:${target.id}") expandedKey = null
                        val nextBtns = config.buttons.filter { it.id != target.id }
                        onChange(
                            config.copy(
                                enabled = nextBtns.any { it.enabled },
                                lockPositions = true,
                                buttons = nextBtns
                            )
                        )
                    }
                }
                deleteTarget = null
            }
        )
    }

    ManagerImportPresetDialog(
        visible = showImportDialog,
        origin = importOriginPoint,
        hasExisting = config.macros.isNotEmpty() || config.buttons.isNotEmpty(),
        onTick = onTick,
        onDismiss = { showImportDialog = false },
        onImport = { payload, replaceAll ->
            val (nextCfg, summary) = MappingPresetCodec.applyImport(config, payload, replaceAll)
            onChange(
                nextCfg.copy(
                    enabled = nextCfg.buttons.any { it.enabled },
                    lockPositions = true
                )
            )
            val msg = if (summary.droppedButtons > 0) {
                String.format(
                    Locale.US,
                    importDropFmt,
                    summary.macroCount,
                    summary.addedButtons,
                    summary.droppedButtons
                )
            } else {
                String.format(
                    Locale.US,
                    importOkFmt,
                    summary.macroCount,
                    summary.addedButtons
                )
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            showImportDialog = false
        }
    )
}

@Composable
private fun ManagerImportPresetDialog(
    visible: Boolean,
    origin: Offset,
    hasExisting: Boolean,
    onTick: () -> Unit,
    onDismiss: () -> Unit,
    onImport: (PresetPayload, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    var rawInput by remember { mutableStateOf("") }
    var replaceAll by remember { mutableStateOf(false) }
    var fileError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible) {
        if (visible) {
            rawInput = ""
            replaceAll = false
            fileError = null
        }
    }

    val decoded = remember(rawInput) {
        if (rawInput.isBlank()) null else MappingPresetCodec.decode(rawInput)
    }
    val payload = decoded?.getOrNull()
    val errorMsg = fileError ?: decoded?.exceptionOrNull()?.message

    val unreadableFileMsg = stringResource(R.string.deck_mp_unreadable_file)
    val readFileErrMsg = stringResource(R.string.deck_mp_read_file_err)
    val clipboardEmptyMsg = stringResource(R.string.deck_mp_clipboard_empty)
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error(unreadableFileMsg)
        }.onSuccess { text ->
            fileError = null
            rawInput = text.trim()
        }.onFailure { err ->
            fileError = err.message ?: readFileErrMsg
        }
    }

    TouchOriginDialog(
        visible = visible,
        onDismiss = onDismiss,
        origin = origin
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.deck_mp_import_macro_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.deck_mp_import_macro_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        onTick()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                        if (!clip.isNullOrEmpty()) {
                            fileError = null
                            rawInput = clip
                        } else {
                            Toast.makeText(
                                context,
                                clipboardEmptyMsg,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.deck_mp_paste), maxLines = 1)
                }

                FilledTonalButton(
                    onClick = {
                        onTick()
                        filePicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.deck_mp_pick_file), maxLines = 1)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(scheme.surfaceContainerHighest)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (rawInput.isEmpty()) {
                    Text(
                        text = "LUMINA-MACRO:1:... / { ... }",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                BasicTextField(
                    value = rawInput,
                    onValueChange = {
                        fileError = null
                        rawInput = it
                    },
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (payload != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.deck_mp_ready_import, payload.macros.size, payload.buttons.size),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else if (!errorMsg.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.errorContainer.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (hasExisting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    listOf(
                        false to stringResource(R.string.deck_mp_merge),
                        true to stringResource(R.string.deck_mp_replace_all)
                    ).forEach { (isReplace, lbl) ->
                        val selected = replaceAll == isReplace
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) scheme.primary else Color.Transparent)
                                .semantics { role = Role.RadioButton }
                                .clickable {
                                    onTick()
                                    replaceAll = isReplace
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    enabled = payload != null,
                    onClick = {
                        onTick()
                        payload?.let { onImport(it, hasExisting && replaceAll) }
                    }
                ) {
                    Text(stringResource(R.string.deck_mp_import))
                }
            }
        }
    }
}

@Composable
private fun ManagerMacroRow(
    macro: Macro,
    boundButton: MapButton?,
    badgeLabel: String,
    subtitle: String,
    shape: androidx.compose.ui.graphics.Shape,
    expanded: Boolean,
    canBind: Boolean,
    onTick: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSelectSlot: (String) -> Unit,
    onUpdateMacro: (Macro) -> Unit,
    onUpdateButton: (MapButton) -> Unit,
    onRename: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val active = boundButton?.enabled == true
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "mgrMacroChevron"
    )
    var speedDraft by remember(macro.id, macro.speed) { mutableFloatStateOf(macro.speed.coerceIn(1f, 5f)) }
    var sizeDraft by remember(boundButton?.id, boundButton?.size) {
        mutableFloatStateOf(boundButton?.size ?: MANAGER_DEFAULT_TRIGGER_SIZE)
    }
    var opacityDraft by remember(boundButton?.id, boundButton?.opacity) {
        mutableFloatStateOf(boundButton?.opacity ?: MANAGER_DEFAULT_TRIGGER_OPACITY)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    onTick()
                    onToggleExpand()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (active) scheme.primaryContainer else scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = subpageNoFontPadding
                    ),
                    color = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = macro.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = subpageNoFontPadding
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRot }
            )
            Switch(
                checked = active,
                enabled = canBind,
                onCheckedChange = { next ->
                    onTick()
                    onToggle(next)
                },
                thumbContent = {
                    Icon(
                        imageVector = if (active) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (active) scheme.primary else scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = motion.defaultSpatialSpec<IntSize>(),
                expandFrom = Alignment.Top
            ) + fadeIn(animationSpec = motion.defaultEffectsSpec<Float>()),
            exit = shrinkVertically(
                animationSpec = motion.defaultSpatialSpec<IntSize>(),
                shrinkTowards = Alignment.Top
            ) + fadeOut(animationSpec = motion.fastEffectsSpec<Float>())
        ) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ManagerSlotRow(
                    selected = if (boundButton != null) badgeLabel else null,
                    enabled = canBind,
                    onTick = onTick,
                    onSelect = onSelectSlot
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val onceSelected = !macro.repeat
                    Row(
                        modifier = Modifier
                            .weight(1.8f)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        listOf(false to stringResource(R.string.deck_map_once), true to "Loop").forEach { (isLoop, lbl) ->
                            val selected = macro.repeat == isLoop
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (selected) scheme.primary else Color.Transparent)
                                    .semantics { role = Role.RadioButton }
                                    .clickable {
                                        if (macro.repeat != isLoop) {
                                            onTick()
                                            onUpdateMacro(macro.copy(repeat = isLoop))
                                        }
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (macro.trimIdle) scheme.primaryContainer else scheme.surfaceContainerHighest)
                            .semantics {
                                role = Role.Switch
                                toggleableState = if (macro.trimIdle) ToggleableState.On else ToggleableState.Off
                            }
                            .clickable {
                                onTick()
                                onUpdateMacro(macro.copy(trimIdle = !macro.trimIdle))
                            }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (macro.trimIdle) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Turbo",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (macro.trimIdle) scheme.onPrimaryContainer else scheme.onSurfaceVariant
                        )
                    }
                    if (onceSelected) Unit
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ManagerInlineSliderLabel(stringResource(R.string.deck_map_speed), formatSpeed2(speedDraft))
                    DeckExpressiveSlider(
                        value = speedDraft,
                        valueRange = 1f..5f,
                        hapticDetentStep = 0.5f,
                        onValueChange = { speedDraft = ((it * 2f).roundToInt() / 2f).coerceIn(1f, 5f) },
                        onValueChangeFinished = {
                            val snapped = ((speedDraft * 2f).roundToInt() / 2f).coerceIn(1f, 5f)
                            onUpdateMacro(macro.copy(speed = snapped))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (boundButton != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ManagerInlineSliderLabel(stringResource(R.string.deck_map_item_size_fmt, badgeLabel), "${triggerChipHeightDp(sizeDraft)} dp")
                        DeckExpressiveSlider(
                            value = sizeDraft,
                            valueRange = 0.2f..1f,
                            hapticDetentStep = 0.1f,
                            onValueChange = { sizeDraft = it.coerceIn(0.2f, 1f) },
                            onValueChangeFinished = { onUpdateButton(boundButton.copy(size = sizeDraft.coerceIn(0.2f, 1f))) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ManagerInlineSliderLabel(stringResource(R.string.deck_ch_opacity), "${(opacityDraft * 100f).roundToInt()}%")
                        DeckExpressiveSlider(
                            value = opacityDraft,
                            valueRange = 0.2f..1f,
                            hapticDetentStep = 0.1f,
                            onValueChange = { opacityDraft = it.coerceIn(0.2f, 1f) },
                            onValueChangeFinished = { onUpdateButton(boundButton.copy(opacity = opacityDraft.coerceIn(0.2f, 1f))) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            onTick()
                            speedDraft = MANAGER_DEFAULT_MACRO_SPEED
                            sizeDraft = MANAGER_DEFAULT_TRIGGER_SIZE
                            opacityDraft = MANAGER_DEFAULT_TRIGGER_OPACITY
                            onUpdateMacro(macro.copy(speed = MANAGER_DEFAULT_MACRO_SPEED, repeat = false, trimIdle = true))
                            if (boundButton != null) {
                                onUpdateButton(boundButton.copy(size = MANAGER_DEFAULT_TRIGGER_SIZE, opacity = MANAGER_DEFAULT_TRIGGER_OPACITY))
                            }
                        }
                    ) {
                        Text(stringResource(R.string.action_reset))
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .semantics { role = Role.Button }
                            .clickable {
                                onTick()
                                onRename()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, stringResource(R.string.deck_map_rename_macro), tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .semantics { role = Role.Button }
                            .clickable {
                                onTick()
                                onSave()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.FileDownload, stringResource(R.string.deck_map_save_preset_cd), tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.errorContainer)
                            .semantics { role = Role.Button }
                            .clickable {
                                onTick()
                                onDelete()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.deck_map_delete_macro_cd), tint = scheme.onErrorContainer, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerTriggerRow(
    button: MapButton,
    badgeLabel: String,
    title: String,
    subtitle: String,
    shape: androidx.compose.ui.graphics.Shape,
    expanded: Boolean,
    onTick: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUpdateButton: (MapButton) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.fastSpatialSpec<Float>(),
        label = "mgrTriggerChevron"
    )
    var sizeDraft by remember(button.id, button.size) { mutableFloatStateOf(button.size) }
    var opacityDraft by remember(button.id, button.opacity) { mutableFloatStateOf(button.opacity) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    onTick()
                    onToggleExpand()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (button.enabled) scheme.primaryContainer else scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        platformStyle = subpageNoFontPadding
                    ),
                    color = if (button.enabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                        platformStyle = subpageNoFontPadding
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRot }
            )
            Switch(
                checked = button.enabled,
                onCheckedChange = { next ->
                    onTick()
                    onToggle(next)
                },
                thumbContent = {
                    Icon(
                        imageVector = if (button.enabled) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (button.enabled) scheme.primary else scheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = motion.defaultSpatialSpec<IntSize>(),
                expandFrom = Alignment.Top
            ) + fadeIn(animationSpec = motion.defaultEffectsSpec<Float>()),
            exit = shrinkVertically(
                animationSpec = motion.defaultSpatialSpec<IntSize>(),
                shrinkTowards = Alignment.Top
            ) + fadeOut(animationSpec = motion.fastEffectsSpec<Float>())
        ) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ManagerSlotRow(
                    selected = badgeLabel,
                    enabled = true,
                    onTick = onTick,
                    onSelect = { slot -> onUpdateButton(button.copy(label = slot)) }
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ManagerInlineSliderLabel(stringResource(R.string.deck_map_item_size_fmt, badgeLabel), "${triggerChipHeightDp(sizeDraft)} dp")
                    DeckExpressiveSlider(
                        value = sizeDraft,
                        valueRange = 0.2f..1f,
                        hapticDetentStep = 0.1f,
                        onValueChange = { sizeDraft = it.coerceIn(0.2f, 1f) },
                        onValueChangeFinished = { onUpdateButton(button.copy(size = sizeDraft.coerceIn(0.2f, 1f))) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ManagerInlineSliderLabel(stringResource(R.string.deck_ch_opacity), "${(opacityDraft * 100f).roundToInt()}%")
                    DeckExpressiveSlider(
                        value = opacityDraft,
                        valueRange = 0.2f..1f,
                        hapticDetentStep = 0.1f,
                        onValueChange = { opacityDraft = it.coerceIn(0.2f, 1f) },
                        onValueChangeFinished = { onUpdateButton(button.copy(opacity = opacityDraft.coerceIn(0.2f, 1f))) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            onTick()
                            sizeDraft = MANAGER_DEFAULT_TRIGGER_SIZE
                            opacityDraft = MANAGER_DEFAULT_TRIGGER_OPACITY
                            onUpdateButton(button.copy(size = MANAGER_DEFAULT_TRIGGER_SIZE, opacity = MANAGER_DEFAULT_TRIGGER_OPACITY))
                        }
                    ) {
                        Text(stringResource(R.string.action_reset))
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .semantics { role = Role.Button }
                            .clickable {
                                onTick()
                                onRename()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, stringResource(R.string.deck_map_rename_trigger), tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.errorContainer)
                            .semantics { role = Role.Button }
                            .clickable {
                                onTick()
                                onDelete()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.deck_map_delete_button_cd), tint = scheme.onErrorContainer, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerSlotRow(
    selected: String?,
    enabled: Boolean,
    onTick: () -> Unit,
    onSelect: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .clip(CircleShape)
            .background(scheme.surfaceContainerHighest)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        TRIGGER_SLOT_LABELS.forEach { slot ->
            val active = slot == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (active) scheme.primary else Color.Transparent)
                    .semantics { role = Role.RadioButton }
                    .clickable(enabled = enabled) {
                        if (!active) {
                            onTick()
                            onSelect(slot)
                        }
                    }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = slot,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        platformStyle = subpageNoFontPadding
                    ),
                    color = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ManagerInlineSliderLabel(label: String, valueText: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = subpageNoFontPadding
            ),
            color = scheme.primary
        )
    }
}

@Composable
private fun ManagerRenameDialog(
    target: ManagerRenameTarget,
    onTick: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isMacro = target is ManagerRenameTarget.MacroItem
    val initial = when (target) {
        is ManagerRenameTarget.MacroItem -> target.currentName
        is ManagerRenameTarget.TriggerItem -> target.currentName
    }
    var fieldValue by remember(target) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val cleaned = fieldValue.text.trim().take(MANAGER_MAX_NAME_LEN)
    val canSave = if (isMacro) cleaned.isNotEmpty() && cleaned != initial.trim() else cleaned != initial.trim()
    val isAmoled = scheme.surfaceContainerLowest == Color.Black
    val scrimColor = if (isAmoled) Color.Black.copy(alpha = 0.5f) else scheme.scrim.copy(alpha = 0.32f)

    LaunchedEffect(target) {
        delay(80L)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    val commit: () -> Unit = {
        if (canSave) {
            onTick()
            keyboard?.hide()
            focusManager.clearFocus()
            onSave(cleaned)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 320.dp, max = 400.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isMacro) {
                            stringResource(R.string.deck_map_rename_macro)
                        } else {
                            stringResource(R.string.deck_map_rename_trigger)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(scheme.surfaceContainerHighest)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (fieldValue.text.isEmpty()) {
                                val hint = when (target) {
                                    is ManagerRenameTarget.MacroItem -> stringResource(R.string.deck_map_rename_macro_hint)
                                    is ManagerRenameTarget.TriggerItem -> target.fallbackTitle
                                }
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = fieldValue,
                                onValueChange = { if (it.text.length <= MANAGER_MAX_NAME_LEN) fieldValue = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = scheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(scheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { commit() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Button(onClick = commit, enabled = canSave) {
                            Text(stringResource(R.string.deck_map_save))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckInfoChip(text: String, contentColor: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(contentColor.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                platformStyle = subpageNoFontPadding
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun DeckConnectedFloatSliderRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    hapticStep: Float,
    valueLabel: (Float) -> String,
    caption: String? = null,
    enabled: Boolean = true,
    onDraftChange: (Float) -> Unit,
    onCommit: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = deckGroupedShape(index = index, count = count, outer = 26.dp, inner = 4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerHigh)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckSquircleIcon(icon = icon, enabled = enabled)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueLabel(value),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum",
                    platformStyle = subpageNoFontPadding
                ),
                fontWeight = FontWeight.Bold,
                color = if (enabled) scheme.primary else scheme.onSurfaceVariant
            )
        }

        DeckExpressiveSlider(
            value = value,
            valueRange = valueRange,
            enabled = enabled,
            hapticDetentStep = hapticStep,
            onValueChange = onDraftChange,
            onValueChangeFinished = onCommit,
            modifier = Modifier.fillMaxWidth()
        )

        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}
