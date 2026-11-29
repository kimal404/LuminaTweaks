@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Deblur
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.AnimatedGifView
import com.luminatweaks.ui.theme.ArtworkMediaSource
import com.luminatweaks.ui.theme.FullBleedArtworkLayer
import com.luminatweaks.ui.theme.LoopingVideoView
import com.luminatweaks.ui.theme.LuminaArtworkManager
import com.luminatweaks.ui.theme.LuminaArtworkState
import com.luminatweaks.ui.theme.computeFullBleedPanRange
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FloatingEditorTool {
    Clip,
    Opacity,
    Fade,
    Height,
    Blur
}

private fun studioLabel(id: String, en: String): String {
    val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
    return if (lang == "in" || lang == "id") id else en
}

private fun formatClipSeconds(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

@Composable
fun HeaderArtworkEditorOverlay(
    sourceUri: Uri?,
    initialState: LuminaArtworkState,
    onDismiss: () -> Unit,
    onApplied: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val isVideoSource = remember(sourceUri, initialState.isVideo) {
        if (sourceUri != null) {
            LuminaArtworkManager.isVideoUri(context, sourceUri)
        } else {
            initialState.isVideo
        }
    }

    val isGifSource = remember(sourceUri, initialState.isGif, isVideoSource) {
        if (isVideoSource) {
            false
        } else if (sourceUri != null) {
            LuminaArtworkManager.isGifUri(context, sourceUri)
        } else {
            initialState.isGif
        }
    }

    var staticBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var existingMediaFile by remember(sourceUri) { mutableStateOf<File?>(null) }
    var mediaWidth by remember(sourceUri) { mutableIntStateOf(1) }
    var mediaHeight by remember(sourceUri) { mutableIntStateOf(1) }
    var videoDurationMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var trimStartMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var trimEndMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var videoAudioEnabled by remember(sourceUri) {
        mutableStateOf(if (sourceUri == null) initialState.videoAudioEnabled else false)
    }
    var isVideoPlaying by remember(sourceUri) { mutableStateOf(true) }
    var seekPreviewMs by remember(sourceUri) { mutableStateOf<Long?>(null) }

    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var rotationDegrees by remember { mutableIntStateOf(if (sourceUri == null) initialState.rotationDegrees else 0) }
    var flipHorizontal by remember { mutableStateOf(if (sourceUri == null) initialState.flipHorizontal else false) }
    var flipVertical by remember { mutableStateOf(if (sourceUri == null) initialState.flipVertical else false) }

    var offsetX by remember { mutableFloatStateOf(if (sourceUri == null) initialState.offsetX else 0f) }
    var offsetY by remember { mutableFloatStateOf(if (sourceUri == null) initialState.offsetY else 0f) }
    var zoom by remember { mutableFloatStateOf(if (sourceUri == null) initialState.zoom else LuminaArtworkManager.DEFAULT_ZOOM) }
    var alpha by remember { mutableFloatStateOf(initialState.alpha) }
    var bannerHeightDp by remember { mutableFloatStateOf(initialState.bannerHeightDp) }
    var fadeStrength by remember { mutableFloatStateOf(initialState.fadeStrength) }
    var blurDp by remember { mutableFloatStateOf(initialState.blurDp) }

    val availableTools = remember(isVideoSource) {
        if (isVideoSource) {
            listOf(
                FloatingEditorTool.Clip,
                FloatingEditorTool.Opacity,
                FloatingEditorTool.Fade,
                FloatingEditorTool.Height,
                FloatingEditorTool.Blur
            )
        } else {
            listOf(
                FloatingEditorTool.Opacity,
                FloatingEditorTool.Fade,
                FloatingEditorTool.Height,
                FloatingEditorTool.Blur
            )
        }
    }
    var activeTool by remember(isVideoSource) {
        mutableStateOf(if (isVideoSource) FloatingEditorTool.Clip else FloatingEditorTool.Opacity)
    }

    LaunchedEffect(sourceUri, isVideoSource, isGifSource) {
        isLoading = true
        when {
            isVideoSource -> {
                val meta = withContext(Dispatchers.IO) {
                    LuminaArtworkManager.probeVideoMetadata(context, sourceUri)
                }
                mediaWidth = meta.width
                mediaHeight = meta.height
                videoDurationMs = meta.durationMs
                val defaultEnd = meta.durationMs.coerceAtMost(LuminaArtworkManager.MAX_VIDEO_DURATION_MS)
                if (sourceUri == null && initialState.videoTrimEndMs > initialState.videoTrimStartMs) {
                    trimStartMs = initialState.videoTrimStartMs.coerceIn(0L, meta.durationMs)
                    trimEndMs = initialState.videoTrimEndMs.coerceIn(
                        (trimStartMs + LuminaArtworkManager.MIN_VIDEO_DURATION_MS).coerceAtMost(meta.durationMs),
                        (trimStartMs + LuminaArtworkManager.MAX_VIDEO_DURATION_MS).coerceAtMost(meta.durationMs)
                    )
                } else {
                    trimStartMs = 0L
                    trimEndMs = defaultEnd
                }
                existingMediaFile = if (sourceUri == null) LuminaArtworkManager.activeArtworkFile(context) else null
                isLoading = false
            }
            isGifSource -> {
                val dims = withContext(Dispatchers.IO) {
                    LuminaArtworkManager.probeGifDimensions(context, sourceUri)
                }
                mediaWidth = dims.width
                mediaHeight = dims.height
                existingMediaFile = if (sourceUri == null) LuminaArtworkManager.activeArtworkFile(context) else null
                isLoading = false
            }
            else -> {
                val decoded = withContext(Dispatchers.IO) {
                    LuminaArtworkManager.decodeSourceBitmap(context, sourceUri)
                }
                if (decoded == null) {
                    onDismiss()
                } else {
                    staticBitmap = decoded
                    mediaWidth = decoded.width
                    mediaHeight = decoded.height
                    isLoading = false
                }
            }
        }
    }

    val previewMedia = remember(staticBitmap) {
        staticBitmap?.let { ArtworkMediaSource.StaticBitmap(it.asImageBitmap()) }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(42.dp),
                        color = scheme.primary
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    val surfaceColor = scheme.background
                    val isDark = surfaceColor.luminance() < 0.5f
                    val effectiveAlpha = if (isDark) alpha * 0.88f else alpha
                    val fade = fadeStrength.coerceIn(0.2f, 1.0f)
                    val clearStop = (0.48f - fade * 0.28f).coerceIn(0.15f, 0.45f)
                    val midStop = (0.78f - fade * 0.20f).coerceIn(clearStop + 0.12f, 0.76f)
                    val endStop = (0.98f - fade * 0.10f).coerceIn(midStop + 0.10f, 0.98f)

                    val curX by rememberUpdatedState(offsetX)
                    val curY by rememberUpdatedState(offsetY)
                    val curZoom by rememberUpdatedState(zoom)
                    val curRot by rememberUpdatedState(rotationDegrees)
                    val curMediaW by rememberUpdatedState(mediaWidth)
                    val curMediaH by rememberUpdatedState(mediaHeight)

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bannerHeightDp.dp)
                            .clipToBounds()
                    ) {
                        val boxW = with(density) { maxWidth.toPx() }
                        val boxH = with(density) { maxHeight.toPx() }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoomChange, _ ->
                                        val nextZoom = (curZoom * zoomChange).coerceIn(
                                            LuminaArtworkManager.MIN_ZOOM,
                                            LuminaArtworkManager.MAX_ZOOM
                                        )
                                        val (maxPanX, maxPanY) = computeFullBleedPanRange(
                                            containerWidthPx = boxW,
                                            containerHeightPx = boxH,
                                            mediaWidth = curMediaW,
                                            mediaHeight = curMediaH,
                                            rotationDegrees = curRot,
                                            zoom = nextZoom
                                        )
                                        val nextX = if (maxPanX > 1f) {
                                            (curX + pan.x / maxPanX).coerceIn(-1f, 1f)
                                        } else {
                                            0f
                                        }
                                        val nextY = if (maxPanY > 1f) {
                                            (curY + pan.y / maxPanY).coerceIn(-1f, 1f)
                                        } else {
                                            0f
                                        }
                                        zoom = nextZoom
                                        offsetX = nextX
                                        offsetY = nextY
                                    }
                                }
                        ) {
                            val (maxPanX, maxPanY) = remember(boxW, boxH, mediaWidth, mediaHeight, rotationDegrees, zoom) {
                                computeFullBleedPanRange(
                                    containerWidthPx = boxW,
                                    containerHeightPx = boxH,
                                    mediaWidth = mediaWidth,
                                    mediaHeight = mediaHeight,
                                    rotationDegrees = rotationDegrees,
                                    zoom = zoom
                                )
                            }
                            val rotated = (rotationDegrees % 180) != 0
                            val baseExtraScale = if (rotated && boxW > 0f && boxH > 0f && mediaWidth > 0 && mediaHeight > 0) {
                                val origAspect = mediaWidth.toFloat() / mediaHeight.toFloat()
                                val rotAspect = mediaHeight.toFloat() / mediaWidth.toFloat()
                                val boxAspect = boxW / boxH
                                val origW = if (origAspect > boxAspect) boxH * origAspect else boxW
                                val origH = if (origAspect > boxAspect) boxH else boxW / origAspect
                                val targetW = if (rotAspect > boxAspect) boxH * rotAspect else boxW
                                val targetH = if (rotAspect > boxAspect) boxH else boxW / rotAspect
                                maxOf(targetW / origH, targetH / origW).coerceAtLeast(1f)
                            } else {
                                1f
                            }

                            val mediaTransformModifier = Modifier
                                .fillMaxSize()
                                .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)
                                .graphicsLayer {
                                    val totalScale = zoom * baseExtraScale
                                    scaleX = if (flipHorizontal) -totalScale else totalScale
                                    scaleY = if (flipVertical) -totalScale else totalScale
                                    rotationZ = rotationDegrees.toFloat()
                                    translationX = offsetX * maxPanX
                                    translationY = offsetY * maxPanY
                                    this.alpha = effectiveAlpha
                                }

                            when {
                                isVideoSource -> {
                                    LoopingVideoView(
                                        file = existingMediaFile,
                                        uri = sourceUri,
                                        videoWidth = mediaWidth,
                                        videoHeight = mediaHeight,
                                        trimStartMs = trimStartMs,
                                        trimEndMs = trimEndMs,
                                        audioEnabled = videoAudioEnabled,
                                        isPlaying = isVideoPlaying,
                                        seekPreviewMs = seekPreviewMs,
                                        modifier = mediaTransformModifier
                                    )
                                }
                                isGifSource -> {
                                    AnimatedGifView(
                                        file = existingMediaFile,
                                        uri = sourceUri,
                                        isPlaying = true,
                                        modifier = mediaTransformModifier
                                    )
                                }
                                previewMedia != null -> {
                                    FullBleedArtworkLayer(
                                        media = previewMedia,
                                        effectiveAlpha = effectiveAlpha,
                                        offsetX = offsetX,
                                        offsetY = offsetY,
                                        zoom = zoom,
                                        rotationDegrees = rotationDegrees,
                                        flipHorizontal = flipHorizontal,
                                        flipVertical = flipVertical,
                                        blurDp = blurDp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to surfaceColor.copy(alpha = 0.30f),
                                            clearStop to Color.Transparent,
                                            midStop to surfaceColor.copy(alpha = 0.58f),
                                            endStop to surfaceColor.copy(alpha = 0.94f),
                                            1.0f to surfaceColor
                                        )
                                    )
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Filled.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = scheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(scheme.secondaryContainer.copy(alpha = 0.45f))
                                        .padding(14.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Text(
                                        text = "ALIVE",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onSecondaryContainer.copy(alpha = 0.65f)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.6f))
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = studioLabel("Profil aktif", "Active profile"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.6f))
                                    .padding(16.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "36.0°C",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Black,
                                    color = scheme.onSurface.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.surfaceContainerHigh)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.RotateRight,
                        label = studioLabel("Putar", "Rotate"),
                        active = rotationDegrees != 0,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rotationDegrees = (rotationDegrees + 90) % 360
                        }
                    )
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Flip,
                        label = "Flip H",
                        active = flipHorizontal,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            flipHorizontal = !flipHorizontal
                        }
                    )
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Flip,
                        iconRotation = 90f,
                        label = "Flip V",
                        active = flipVertical,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            flipVertical = !flipVertical
                        }
                    )
                    CompactTransformChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Restore,
                        label = "Reset",
                        active = false,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            rotationDegrees = 0
                            flipHorizontal = false
                            flipVertical = false
                            offsetX = 0f
                            offsetY = 0f
                            zoom = LuminaArtworkManager.DEFAULT_ZOOM
                            alpha = LuminaArtworkManager.DEFAULT_ALPHA
                            bannerHeightDp = LuminaArtworkManager.DEFAULT_HEIGHT_DP
                            fadeStrength = LuminaArtworkManager.DEFAULT_FADE
                            blurDp = 0f
                            if (isVideoSource) {
                                trimStartMs = 0L
                                trimEndMs = videoDurationMs.coerceAtMost(LuminaArtworkManager.MAX_VIDEO_DURATION_MS)
                                videoAudioEnabled = false
                                isVideoPlaying = true
                                seekPreviewMs = 0L
                            }
                        }
                    )
                }

                AnimatedContent(
                    targetState = activeTool,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                    label = "floatingEditorSlider"
                ) { tool ->
                    when (tool) {
                        FloatingEditorTool.Clip -> VideoClipTrimPanel(
                            totalDurationMs = videoDurationMs,
                            trimStartMs = trimStartMs,
                            trimEndMs = trimEndMs,
                            isPlaying = isVideoPlaying,
                            audioEnabled = videoAudioEnabled,
                            onTogglePlay = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!isVideoPlaying) {
                                    seekPreviewMs = null
                                }
                                isVideoPlaying = !isVideoPlaying
                            },
                            onToggleAudio = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                videoAudioEnabled = !videoAudioEnabled
                            },
                            onRangeChange = { newStart, newEnd ->
                                val movedStart = newStart != trimStartMs
                                trimStartMs = newStart
                                trimEndMs = newEnd
                                isVideoPlaying = false
                                seekPreviewMs = if (movedStart) newStart else newEnd
                            },
                            onRangeFinish = {
                                seekPreviewMs = trimStartMs
                                isVideoPlaying = true
                            }
                        )
                        FloatingEditorTool.Opacity -> FloatingSliderRow(
                            label = studioLabel("Opasitas", "Opacity"),
                            valueText = "${(alpha * 100f).roundToInt()}%",
                            value = alpha,
                            range = LuminaArtworkManager.MIN_ALPHA..LuminaArtworkManager.MAX_ALPHA,
                            onValueChange = { alpha = it }
                        )
                        FloatingEditorTool.Fade -> FloatingSliderRow(
                            label = studioLabel("Pudar Bawah", "Bottom Fade"),
                            valueText = "${(fadeStrength * 100f).roundToInt()}%",
                            value = fadeStrength,
                            range = LuminaArtworkManager.MIN_FADE..LuminaArtworkManager.MAX_FADE,
                            onValueChange = { fadeStrength = it }
                        )
                        FloatingEditorTool.Height -> FloatingSliderRow(
                            label = studioLabel("Tinggi Area", "Header Height"),
                            valueText = "${bannerHeightDp.roundToInt()} dp",
                            value = bannerHeightDp,
                            range = LuminaArtworkManager.MIN_HEIGHT_DP..LuminaArtworkManager.MAX_HEIGHT_DP,
                            onValueChange = { bannerHeightDp = it }
                        )
                        FloatingEditorTool.Blur -> FloatingSliderRow(
                            label = "Blur",
                            valueText = "${blurDp.roundToInt()} dp",
                            value = blurDp,
                            range = LuminaArtworkManager.MIN_BLUR_DP..LuminaArtworkManager.MAX_BLUR_DP,
                            onValueChange = { blurDp = it }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    availableTools.forEachIndexed { index, tool ->
                        val tabSource = remember { MutableInteractionSource() }
                        val tabPress = pressScale(tabSource, 0.95f)
                        val toolIcon = when (tool) {
                            FloatingEditorTool.Clip -> Icons.Rounded.ContentCut
                            FloatingEditorTool.Opacity -> Icons.Rounded.Contrast
                            FloatingEditorTool.Fade -> Icons.Rounded.Gradient
                            FloatingEditorTool.Height -> Icons.Rounded.Height
                            FloatingEditorTool.Blur -> Icons.Rounded.Deblur
                        }
                        val toolLabel = when (tool) {
                            FloatingEditorTool.Clip -> studioLabel("Klip", "Clip")
                            FloatingEditorTool.Opacity -> studioLabel("Opasitas", "Opacity")
                            FloatingEditorTool.Fade -> studioLabel("Pudar", "Fade")
                            FloatingEditorTool.Height -> studioLabel("Tinggi", "Height")
                            FloatingEditorTool.Blur -> "Blur"
                        }

                        ToggleButton(
                            checked = activeTool == tool,
                            onCheckedChange = { checked ->
                                if (checked && activeTool != tool) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeTool = tool
                                }
                            },
                            interactionSource = tabSource,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .then(tabPress)
                                .semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                availableTools.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = toolIcon,
                                    contentDescription = toolLabel,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = toolLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cancelSource = remember { MutableInteractionSource() }
                    val cancelPress = pressScale(cancelSource, 0.96f)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .then(cancelPress)
                            .clip(CircleShape)
                            .background(scheme.surfaceContainerHighest)
                            .clickable(
                                interactionSource = cancelSource,
                                indication = null,
                                enabled = !isSaving,
                                onClick = onDismiss
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface
                        )
                    }

                    val applySource = remember { MutableInteractionSource() }
                    val applyPress = pressScale(applySource, 0.96f)
                    Row(
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp)
                            .then(applyPress)
                            .clip(CircleShape)
                            .background(scheme.primary)
                            .clickable(
                                interactionSource = applySource,
                                indication = null,
                                enabled = !isLoading && !isSaving
                            ) {
                                if (isSaving) return@clickable
                                isSaving = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        when {
                                            isVideoSource -> LuminaArtworkManager.saveEditedVideoArtwork(
                                                context = context,
                                                sourceUri = sourceUri,
                                                trimStartMs = trimStartMs,
                                                trimEndMs = trimEndMs,
                                                durationMs = videoDurationMs,
                                                audioEnabled = videoAudioEnabled,
                                                offsetX = offsetX,
                                                offsetY = offsetY,
                                                zoom = zoom,
                                                rotationDegrees = rotationDegrees,
                                                flipHorizontal = flipHorizontal,
                                                flipVertical = flipVertical,
                                                alpha = alpha,
                                                bannerHeightDp = bannerHeightDp,
                                                fadeStrength = fadeStrength,
                                                blurDp = blurDp
                                            )
                                            isGifSource -> LuminaArtworkManager.saveEditedGifArtwork(
                                                context = context,
                                                sourceUri = sourceUri,
                                                offsetX = offsetX,
                                                offsetY = offsetY,
                                                zoom = zoom,
                                                rotationDegrees = rotationDegrees,
                                                flipHorizontal = flipHorizontal,
                                                flipVertical = flipVertical,
                                                alpha = alpha,
                                                bannerHeightDp = bannerHeightDp,
                                                fadeStrength = fadeStrength,
                                                blurDp = blurDp
                                            )
                                            else -> {
                                                val bmp = staticBitmap ?: return@withContext false
                                                LuminaArtworkManager.saveEditedStaticArtwork(
                                                    context = context,
                                                    bitmap = bmp,
                                                    offsetX = offsetX,
                                                    offsetY = offsetY,
                                                    zoom = zoom,
                                                    rotationDegrees = rotationDegrees,
                                                    flipHorizontal = flipHorizontal,
                                                    flipVertical = flipVertical,
                                                    alpha = alpha,
                                                    bannerHeightDp = bannerHeightDp,
                                                    fadeStrength = fadeStrength,
                                                    blurDp = blurDp
                                                )
                                            }
                                        }
                                    }
                                    isSaving = false
                                    if (ok) onApplied() else onDismiss()
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Apply",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoClipTrimPanel(
    totalDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    isPlaying: Boolean,
    audioEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onToggleAudio: () -> Unit,
    onRangeChange: (Long, Long) -> Unit,
    onRangeFinish: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val maxTotalSec = (totalDurationMs.coerceAtLeast(LuminaArtworkManager.MIN_VIDEO_DURATION_MS) / 1000f)
    val startSec = (trimStartMs / 1000f).coerceIn(0f, maxTotalSec)
    val endSec = (trimEndMs / 1000f).coerceIn(startSec, maxTotalSec)
    val selectedDurationSec = ((trimEndMs - trimStartMs).coerceAtLeast(0L) / 1000f).roundToInt()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(scheme.secondaryContainer)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }

            val audioBg by animateColorAsState(
                targetValue = if (audioEnabled) scheme.primaryContainer else scheme.surfaceContainerHighest,
                animationSpec = tween(160),
                label = "clipAudioBg"
            )
            val audioFg by animateColorAsState(
                targetValue = if (audioEnabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                animationSpec = tween(160),
                label = "clipAudioFg"
            )
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(audioBg)
                    .clickable(onClick = onToggleAudio)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (audioEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = null,
                    tint = audioFg,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (audioEnabled) {
                        studioLabel("Suara On", "Audio On")
                    } else {
                        studioLabel("Bisu", "Muted")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = audioFg
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "${formatClipSeconds(trimStartMs)} – ${formatClipSeconds(trimEndMs)} · ${selectedDurationSec}s",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
        }

        if (maxTotalSec > 1.2f) {
            RangeSlider(
                value = startSec..endSec,
                onValueChange = { range ->
                    val maxSpanSec = (LuminaArtworkManager.MAX_VIDEO_DURATION_MS / 1000f).coerceAtMost(maxTotalSec)
                    val minSpanSec = (LuminaArtworkManager.MIN_VIDEO_DURATION_MS / 1000f).coerceAtMost(maxTotalSec)
                    var rawStart = range.start.coerceIn(0f, (maxTotalSec - minSpanSec).coerceAtLeast(0f))
                    var rawEnd = range.endInclusive.coerceIn(rawStart + minSpanSec, maxTotalSec)

                    if (rawEnd - rawStart > maxSpanSec) {
                        val startMoved = kotlin.math.abs(rawStart - startSec) > kotlin.math.abs(rawEnd - endSec)
                        if (startMoved) {
                            rawEnd = (rawStart + maxSpanSec).coerceAtMost(maxTotalSec)
                        } else {
                            rawStart = (rawEnd - maxSpanSec).coerceAtLeast(0f)
                        }
                    }

                    onRangeChange((rawStart * 1000f).toLong(), (rawEnd * 1000f).toLong())
                },
                onValueChangeFinished = onRangeFinish,
                valueRange = 0f..maxTotalSec,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CompactTransformChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRotation: Float = 0f
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.94f)
    val bg by animateColorAsState(
        targetValue = if (active) scheme.secondaryContainer else scheme.surfaceContainerHighest,
        animationSpec = tween(160),
        label = "compactChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = tween(160),
        label = "compactChipFg"
    )

    Row(
        modifier = modifier
            .height(36.dp)
            .then(scaleModifier)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = iconRotation }
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FloatingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
