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

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LuminaArtworkManager
import com.luminatweaks.ui.theme.LuminaArtworkState
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class EditorControlTab {
    Zoom,
    Opacity,
    Fade,
    Frame
}

private fun editorLabel(id: String, en: String): String {
    val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
    return if (lang == "in" || lang == "id") id else en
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

    var sourceBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var rotationDegrees by remember { mutableIntStateOf(0) }
    var flipHorizontal by remember { mutableStateOf(false) }
    var flipVertical by remember { mutableStateOf(false) }

    var offsetX by remember { mutableFloatStateOf(if (sourceUri == null) initialState.offsetX else 0f) }
    var offsetY by remember { mutableFloatStateOf(if (sourceUri == null) initialState.offsetY else 0f) }
    var zoom by remember { mutableFloatStateOf(if (sourceUri == null) initialState.zoom else LuminaArtworkManager.DEFAULT_ZOOM) }
    var alpha by remember { mutableFloatStateOf(initialState.alpha) }
    var bannerHeightDp by remember { mutableFloatStateOf(initialState.bannerHeightDp) }
    var fadeStrength by remember { mutableFloatStateOf(initialState.fadeStrength) }
    var blurDp by remember { mutableFloatStateOf(initialState.blurDp) }

    var activeTab by remember { mutableStateOf(EditorControlTab.Zoom) }
    var isInteracting by remember { mutableStateOf(false) }

    LaunchedEffect(sourceUri) {
        isLoading = true
        val decoded = withContext(Dispatchers.IO) {
            LuminaArtworkManager.decodeSourceBitmap(context, sourceUri)
        }
        if (decoded == null) {
            onDismiss()
        } else {
            sourceBitmap = decoded
            isLoading = false
        }
    }

    val transformedBitmap = remember(sourceBitmap, rotationDegrees, flipHorizontal, flipVertical) {
        sourceBitmap?.let { src ->
            LuminaArtworkManager.createTransformedBitmap(
                source = src,
                rotationDegrees = rotationDegrees,
                flipHorizontal = flipHorizontal,
                flipVertical = flipVertical
            )
        }
    }
    val previewImageBitmap = remember(transformedBitmap) {
        transformedBitmap?.asImageBitmap()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val closeSource = remember { MutableInteractionSource() }
                val closePress = pressScale(closeSource, 0.92f)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .then(closePress)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh)
                        .clickable(
                            interactionSource = closeSource,
                            indication = null,
                            enabled = !isSaving,
                            onClick = onDismiss
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = editorLabel("Studio Header", "Header Studio"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = editorLabel(
                            "Pratinjau langsung tampilan beranda",
                            "Live home top-header framing"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        val bmp = transformedBitmap ?: return@Button
                        if (isSaving) return@Button
                        isSaving = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                LuminaArtworkManager.saveEditedArtwork(
                                    context = context,
                                    bitmap = bmp,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    zoom = zoom,
                                    alpha = alpha,
                                    bannerHeightDp = bannerHeightDp,
                                    fadeStrength = fadeStrength,
                                    blurDp = blurDp
                                )
                            }
                            isSaving = false
                            if (ok) onApplied() else onDismiss()
                        }
                    },
                    enabled = !isLoading && !isSaving && transformedBitmap != null,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = editorLabel("Terapkan", "Apply"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading || previewImageBitmap == null) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(40.dp),
                        color = scheme.primary
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val surfaceColor = scheme.background
                        val isDark = surfaceColor.luminance() < 0.5f
                        val effectiveAlpha = if (isDark) alpha * 0.88f else alpha
                        val fade = fadeStrength.coerceIn(0.2f, 1.0f)
                        val clearStop = (0.48f - fade * 0.28f).coerceIn(0.15f, 0.45f)
                        val midStop = (0.78f - fade * 0.20f).coerceIn(clearStop + 0.12f, 0.76f)
                        val endStop = (0.98f - fade * 0.10f).coerceIn(midStop + 0.10f, 0.98f)

                        var boxSize by remember { mutableStateOf(IntSize.Zero) }
                        val curX by rememberUpdatedState(offsetX)
                        val curY by rememberUpdatedState(offsetY)
                        val curZoom by rememberUpdatedState(zoom)

                        val gridAlpha by animateFloatAsState(
                            targetValue = if (isInteracting) 0.42f else 0.16f,
                            animationSpec = tween(180),
                            label = "editorGridAlpha"
                        )
                        val frameBorderColor by animateColorAsState(
                            targetValue = if (isInteracting) {
                                scheme.primary
                            } else {
                                scheme.outlineVariant.copy(alpha = 0.65f)
                            },
                            animationSpec = tween(180),
                            label = "editorFrameBorder"
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(bannerHeightDp.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(surfaceColor)
                                .border(1.5.dp, frameBorderColor, RoundedCornerShape(28.dp))
                                .onSizeChanged { boxSize = it }
                                .pointerInput(Unit) {
                                    detectTransformGestures(
                                        onGesture = { _, pan, zoomChange, _ ->
                                            isInteracting = true
                                            val w = boxSize.width.coerceAtLeast(1).toFloat()
                                            val h = boxSize.height.coerceAtLeast(1).toFloat()
                                            val nextZoom = (curZoom * zoomChange).coerceIn(
                                                LuminaArtworkManager.MIN_ZOOM,
                                                LuminaArtworkManager.MAX_ZOOM
                                            )
                                            val nextX = (curX + pan.x / (w * 0.35f)).coerceIn(-1f, 1f)
                                            val nextY = (curY + pan.y / (h * 0.40f)).coerceIn(-1f, 1f)
                                            zoom = nextZoom
                                            offsetX = nextX
                                            offsetY = nextY
                                        }
                                    )
                                }
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            if (event.changes.none { it.pressed }) {
                                                isInteracting = false
                                            }
                                        }
                                    }
                                }
                                .clipToBounds()
                        ) {
                            Image(
                                bitmap = previewImageBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center,
                                alpha = effectiveAlpha,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (blurDp > 0.5f) {
                                            Modifier.blur(blurDp.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .graphicsLayer {
                                        scaleX = zoom
                                        scaleY = zoom
                                        translationX = offsetX * size.width * 0.35f
                                        translationY = offsetY * size.height * 0.40f
                                    }
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to surfaceColor.copy(alpha = 0.32f),
                                            clearStop to Color.Transparent,
                                            midStop to surfaceColor.copy(alpha = 0.58f),
                                            endStop to surfaceColor.copy(alpha = 0.94f),
                                            1.0f to surfaceColor
                                        )
                                    )
                            )

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 1.dp.toPx()
                                val guideColor = scheme.onSurface.copy(alpha = gridAlpha)
                                val thirdW = size.width / 3f
                                val thirdH = size.height / 3f
                                for (i in 1..2) {
                                    drawLine(
                                        color = guideColor,
                                        start = Offset(thirdW * i, 0f),
                                        end = Offset(thirdW * i, size.height),
                                        strokeWidth = stroke
                                    )
                                    drawLine(
                                        color = guideColor,
                                        start = Offset(0f, thirdH * i),
                                        end = Offset(size.width, thirdH * i),
                                        strokeWidth = stroke
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopStart)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Filled.PowerSettingsNew,
                                    contentDescription = null,
                                    tint = scheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHigh)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenWith,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = editorLabel(
                                        "Geser & cubit untuk posisikan",
                                        "Drag & pinch to frame"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.secondaryContainer)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.2fx", zoom),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(scheme.surfaceContainerLow)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditorTransformTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.RotateRight,
                        label = editorLabel("Putar", "Rotate"),
                        active = rotationDegrees != 0,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rotationDegrees = (rotationDegrees + 90) % 360
                        }
                    )
                    EditorTransformTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Flip,
                        label = "Flip H",
                        active = flipHorizontal,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            flipHorizontal = !flipHorizontal
                        }
                    )
                    EditorTransformTile(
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
                    EditorTransformTile(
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
                        }
                    )
                }

                val tabs = EditorControlTab.entries
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val tabSource = remember { MutableInteractionSource() }
                        val tabPress = pressScale(tabSource, 0.95f)
                        ToggleButton(
                            checked = activeTab == tab,
                            onCheckedChange = { checked ->
                                if (checked && activeTab != tab) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeTab = tab
                                }
                            },
                            interactionSource = tabSource,
                            modifier = Modifier
                                .weight(1f)
                                .then(tabPress)
                                .semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                        ) {
                            Text(
                                text = when (tab) {
                                    EditorControlTab.Zoom -> "Zoom"
                                    EditorControlTab.Opacity -> editorLabel("Opasitas", "Opacity")
                                    EditorControlTab.Fade -> editorLabel("Pudar", "Fade")
                                    EditorControlTab.Frame -> editorLabel("Ukuran", "Frame")
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                when (activeTab) {
                    EditorControlTab.Zoom -> EditorSliderRow(
                        label = "Zoom",
                        valueText = String.format(Locale.US, "%.2fx", zoom),
                        value = zoom,
                        range = LuminaArtworkManager.MIN_ZOOM..LuminaArtworkManager.MAX_ZOOM,
                        onValueChange = { zoom = it }
                    )
                    EditorControlTab.Opacity -> EditorSliderRow(
                        label = editorLabel("Intensitas gambar", "Image opacity"),
                        valueText = "${(alpha * 100f).roundToInt()}%",
                        value = alpha,
                        range = LuminaArtworkManager.MIN_ALPHA..LuminaArtworkManager.MAX_ALPHA,
                        onValueChange = { alpha = it }
                    )
                    EditorControlTab.Fade -> EditorSliderRow(
                        label = editorLabel("Kehalusan pudar bawah", "Bottom fade gradient"),
                        valueText = "${(fadeStrength * 100f).roundToInt()}%",
                        value = fadeStrength,
                        range = LuminaArtworkManager.MIN_FADE..LuminaArtworkManager.MAX_FADE,
                        onValueChange = { fadeStrength = it }
                    )
                    EditorControlTab.Frame -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorSliderRow(
                            label = editorLabel("Tinggi banner", "Banner height"),
                            valueText = "${bannerHeightDp.roundToInt()} dp",
                            value = bannerHeightDp,
                            range = LuminaArtworkManager.MIN_HEIGHT_DP..LuminaArtworkManager.MAX_HEIGHT_DP,
                            onValueChange = { bannerHeightDp = it }
                        )
                        EditorSliderRow(
                            label = editorLabel("Blur latar", "Backdrop blur"),
                            valueText = "${blurDp.roundToInt()} dp",
                            value = blurDp,
                            range = LuminaArtworkManager.MIN_BLUR_DP..LuminaArtworkManager.MAX_BLUR_DP,
                            onValueChange = { blurDp = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorTransformTile(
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
    val bgColor by animateColorAsState(
        targetValue = if (active) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "editorTileBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (active) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = tween(180),
        label = "editorTileFg"
    )

    Column(
        modifier = modifier
            .then(scaleModifier)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fgColor,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { rotationZ = iconRotation }
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EditorSliderRow(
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
