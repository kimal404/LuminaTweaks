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

import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.model.AppItem
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SpaceAppPickerSheet(
    visible: Boolean,
    allApps: List<AppItem>,
    defaultGames: Set<String>,
    activePackages: Set<String>,
    pinnedActivePackages: Set<String>,
    savingPackages: Set<String>,
    query: String,
    filter: SpacePickerFilter,
    iconCache: LruCache<String, RenderedIcon>,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SpacePickerFilter) -> Unit,
    onToggleApp: (AppItem) -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val duplicateNames = remember(allApps) {
        allApps.groupingBy { it.name }.eachCount().filterValues { it > 1 }.keys
    }
    val filteredApps = remember(allApps, defaultGames, pinnedActivePackages, query, filter) {
        val needle = query.trim().lowercase(Locale.getDefault())
        allApps.asSequence()
            .filter { app ->
                when (filter) {
                    SpacePickerFilter.APPS -> !app.isSystemApp || app.packageName in pinnedActivePackages
                    SpacePickerFilter.GAMES -> app.isGame || app.packageName in defaultGames
                    SpacePickerFilter.SYSTEM -> app.isSystemApp
                }
            }
            .filter { app ->
                needle.isEmpty() ||
                    app.name.lowercase(Locale.getDefault()).contains(needle) ||
                    app.packageName.lowercase(Locale.getDefault()).contains(needle)
            }
            .sortedWith(
                if (needle.isEmpty()) {
                    compareBy<AppItem> { it.packageName !in pinnedActivePackages }
                        .thenBy { it.name.lowercase(Locale.getDefault()) }
                } else {
                    compareByDescending<AppItem> { it.name.equals(needle, ignoreCase = true) }
                        .thenByDescending { it.name.lowercase(Locale.getDefault()).startsWith(needle) }
                        .thenBy { it.packageName !in pinnedActivePackages }
                        .thenBy { it.name.lowercase(Locale.getDefault()) }
                }
            )
            .toList()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(spring(dampingRatio = 1f, stiffness = 420f)),
            exit = fadeOut(spring(dampingRatio = 1f, stiffness = 560f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.scrim.copy(alpha = 0.56f))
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
                .align(Alignment.CenterEnd)
                .displayCutoutPadding()
                .imePadding()
                .padding(16.dp),
            enter = slideInHorizontally(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
                initialOffsetX = { it + it / 5 }
            ) + fadeIn(spring(dampingRatio = 1f, stiffness = 520f)),
            exit = slideOutHorizontally(
                animationSpec = spring(dampingRatio = 1f, stiffness = 560f),
                targetOffsetX = { it + it / 5 }
            ) + fadeOut(spring(dampingRatio = 1f, stiffness = 620f))
        ) {
            val panelShape = RoundedCornerShape(28.dp)
            val doneInteraction = remember { MutableInteractionSource() }
            val donePressed by doneInteraction.collectIsPressedAsState()
            val doneRadius by animateDpAsState(
                targetValue = if (donePressed) 12.dp else 20.dp,
                animationSpec = spring(dampingRatio = 0.64f, stiffness = 700f),
                label = "spacePickerDoneRadius"
            )
            val doneScale by animateFloatAsState(
                targetValue = if (donePressed) 0.92f else 1f,
                animationSpec = spring(dampingRatio = 0.60f, stiffness = 750f),
                label = "spacePickerDoneScale"
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.48f)
                    .widthIn(min = 320.dp, max = 440.dp)
                    .fillMaxHeight()
                    .clip(panelShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = panelShape,
                color = scheme.surfaceContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = spaceLabel("Kelola aplikasi", "Manage apps"),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = spaceLabel(
                                    "${activePackages.size} aktif di Space",
                                    "${activePackages.size} active in Space"
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        val doneShape = RoundedCornerShape(doneRadius.coerceAtLeast(0.dp))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    scaleX = doneScale
                                    scaleY = doneScale
                                }
                                .clip(doneShape)
                                .background(scheme.primaryContainer)
                                .clickable(
                                    interactionSource = doneInteraction,
                                    indication = null,
                                    onClick = onDismiss
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = spaceLabel("Selesai", "Done"),
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = spaceLabel("Cari aplikasi", "Search apps"),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                cursorBrush = SolidColor(scheme.primary),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = scheme.onSurface,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { focusManager.clearFocus() }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { onQueryChange("") }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = spaceLabel("Hapus pencarian", "Clear search"),
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    SpacePickerFilterBar(
                        selected = filter,
                        onSelect = onFilterChange
                    )

                    if (filteredApps.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = spaceLabel(
                                    "Tidak ada aplikasi yang cocok",
                                    "No matching apps"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant
                            )
                            if (query.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = { onQueryChange("") },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text(
                                        text = spaceLabel("Hapus pencarian", "Clear search"),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(
                                items = filteredApps,
                                key = { _, app -> app.packageName }
                            ) { index, app ->
                                SpacePickerRow(
                                    app = app,
                                    active = app.packageName in activePackages,
                                    busy = app.packageName in savingPackages,
                                    showPackageName = app.name in duplicateNames,
                                    shape = pickerRowShape(index, filteredApps.size),
                                    iconCache = iconCache,
                                    onClick = { onToggleApp(app) }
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
private fun SpacePickerFilterBar(
    selected: SpacePickerFilter,
    onSelect: (SpacePickerFilter) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val items = remember {
        listOf(
            SpacePickerFilter.APPS to spaceLabel("Aplikasi", "Apps"),
            SpacePickerFilter.GAMES to spaceLabel("Game", "Games"),
            SpacePickerFilter.SYSTEM to spaceLabel("Sistem", "System")
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        items.forEachIndexed { index, (filter, label) ->
            val isSelected = filter == selected
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isSelected,
                onCheckedChange = { if (it) onSelect(filter) },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.secondaryContainer,
                    checkedContentColor = scheme.onSecondaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpacePickerRow(
    app: AppItem,
    active: Boolean,
    busy: Boolean,
    showPackageName: Boolean,
    shape: Shape,
    iconCache: LruCache<String, RenderedIcon>,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val icon by produceState<RenderedIcon?>(
        initialValue = iconCache.get(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null) {
            val loaded = withContext(Dispatchers.Default) {
                val drawable = runCatching {
                    context.packageManager.getApplicationIcon(app.packageName)
                }.getOrNull() ?: return@withContext null
                val (bmp, fullBleed) = renderIconBitmap(drawable, 96)
                RenderedIcon(bmp.asImageBitmap(), fullBleed)
            }
            if (loaded != null) {
                iconCache.put(app.packageName, loaded)
                value = loaded
            }
        }
    }

    val rowFill by animateColorAsState(
        targetValue = if (active) {
            scheme.secondaryContainer
        } else {
            scheme.surfaceContainerHigh.copy(alpha = 0.72f)
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = 650f),
        label = "spacePickerRowFill"
    )
    val titleColor by animateColorAsState(
        targetValue = if (active) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = spring(dampingRatio = 1f, stiffness = 650f),
        label = "spacePickerRowTitle"
    )
    val badgeFill by animateColorAsState(
        targetValue = if (active) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = spring(dampingRatio = 1f, stiffness = 650f),
        label = "spacePickerBadgeFill"
    )
    val badgeTint by animateColorAsState(
        targetValue = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = spring(dampingRatio = 1f, stiffness = 650f),
        label = "spacePickerBadgeTint"
    )
    val badgeRadius by animateDpAsState(
        targetValue = if (active) 10.dp else 14.dp,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 540f),
        label = "spacePickerBadgeRadius"
    )
    val rowScale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 750f),
        label = "spacePickerRowScale"
    )
    val rowAlpha by animateFloatAsState(
        targetValue = if (busy) 0.65f else 1f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 700f),
        label = "spacePickerRowAlpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
                alpha = rowAlpha
            }
            .clip(shape)
            .background(rowFill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !busy,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val iconShape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(iconShape)
                .background(scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            val rendered = icon
            if (rendered != null) {
                Image(
                    bitmap = rendered.bitmap,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    modifier = if (rendered.isFullBleed) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                    }
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = app.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showPackageName) {
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = titleColor.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(badgeRadius.coerceAtLeast(0.dp)))
                .background(badgeFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (active) Icons.Rounded.Check else Icons.Rounded.Add,
                contentDescription = null,
                tint = badgeTint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun pickerRowShape(index: Int, count: Int): Shape = when {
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
