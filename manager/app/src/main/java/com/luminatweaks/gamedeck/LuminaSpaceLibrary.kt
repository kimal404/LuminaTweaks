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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.luminatweaks.ui.component.pressScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

private enum class SpaceLibraryFilter(val label: String) {
    ALL("Semua"),
    ACTIVE("Aktif"),
    GAMES("Game")
}

@Composable
internal fun SpaceFullScreenLibrary(
    allApps: List<SpaceGameItem>,
    activePackages: Set<String>,
    appConfigs: Map<String, SpaceAppConfig>,
    accentColor: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onSelectApp: (SpaceGameItem) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SpaceLibraryFilter.ALL) }
    val gridState = rememberLazyGridState()
    val headerHazeState = remember { HazeState() }

    val scrollProgress by remember {
        derivedStateOf {
            when {
                gridState.firstVisibleItemIndex > 0 -> 1f
                else -> (gridState.firstVisibleItemScrollOffset / 64f).coerceIn(0f, 1f)
            }
        }
    }
    val headerBlurProgress by animateFloatAsState(
        targetValue = 0.45f + scrollProgress * 0.55f,
        animationSpec = tween(200),
        label = "libHeaderBlur"
    )
    val canScrollBottom by remember {
        derivedStateOf { gridState.canScrollForward }
    }
    val bottomBlurProgress by animateFloatAsState(
        targetValue = if (canScrollBottom) 1f else 0f,
        animationSpec = tween(220),
        label = "libBottomBlur"
    )

    val filtered = remember(allApps, activePackages, query, filter) {
        allApps.filter { app ->
            val matchFilter = when (filter) {
                SpaceLibraryFilter.ALL -> true
                SpaceLibraryFilter.ACTIVE -> activePackages.contains(app.packageName)
                SpaceLibraryFilter.GAMES -> app.isGame
            }
            val matchQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            matchFilter && matchQuery
        }
    }

    val surfaceBase = Color(0xFF070B12)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x6E050810))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = headerHazeState)
        ) {
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada aplikasi yang cocok",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 196.dp),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 68.dp,
                        bottom = 26.dp
                    )
                ) {
                    items(
                        items = filtered,
                        key = { it.packageName },
                        contentType = { "lib_card" }
                    ) { app ->
                        val inDeck = activePackages.contains(app.packageName)
                        val cfg = appConfigs[app.packageName]
                        SpaceLibraryGridCard(
                            app = app,
                            inDeck = inDeck,
                            config = cfg,
                            accentColor = accentColor,
                            palette = palette,
                            backdropHazeState = backdropHazeState,
                            onClick = { onSelectApp(app) }
                        )
                    }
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
                        blurRadius = (18f * headerBlurProgress).dp,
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
                        0.0f to surfaceBase.copy(alpha = 0.74f * headerBlurProgress),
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

                Column {
                    Text(
                        text = "Library",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = palette.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${filtered.size} aplikasi • ${activePackages.size} aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .hazeEffect(
                            state = backdropHazeState,
                            style = HazeStyle(
                                backgroundColor = surfaceBase,
                                tints = listOf(HazeTint(palette.panelHigh.copy(alpha = 0.56f))),
                                blurRadius = 10.dp,
                                noiseFactor = 0.01f
                            )
                        )
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    SpaceLibraryFilter.entries.forEachIndexed { idx, tab ->
                        val selected = tab == filter
                        val bg by animateColorAsState(
                            targetValue = if (selected) accentColor.copy(alpha = 0.28f) else Color.Transparent,
                            animationSpec = tween(200),
                            label = "libFilterBg"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) accentColor else palette.onSurfaceVariant,
                            animationSpec = tween(200),
                            label = "libFilterFg"
                        )
                        val tabShape = if (selected) {
                            CircleShape
                        } else {
                            spaceConnectedShape(idx, SpaceLibraryFilter.entries.size, 16.dp, 8.dp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(tabShape)
                                .background(bg)
                                .clickable { filter = tab }
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = fg,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Box(
                    modifier = Modifier
                        .widthIn(min = 175.dp, max = 240.dp)
                        .clip(CircleShape)
                        .hazeEffect(
                            state = backdropHazeState,
                            style = HazeStyle(
                                backgroundColor = surfaceBase,
                                tints = listOf(HazeTint(palette.panelHigh.copy(alpha = 0.56f))),
                                blurRadius = 10.dp,
                                noiseFactor = 0.01f
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Cari aplikasi...",
                                    style = MaterialTheme.typography.labelMedium,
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
                                    fontSize = 13.sp
                                ),
                                cursorBrush = SolidColor(accentColor),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus pencarian",
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { query = "" }
                            )
                        }
                    }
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
    }
}

@Composable
private fun SpaceLibraryGridCard(
    app: SpaceGameItem,
    inDeck: Boolean,
    config: SpaceAppConfig?,
    accentColor: Color,
    palette: SpacePalette,
    backdropHazeState: HazeState,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = when {
            pressed -> 14.dp
            inDeck -> 24.dp
            else -> 20.dp
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
        label = "libCardCorner"
    )
    val baseTint by animateColorAsState(
        targetValue = if (inDeck) {
            Color(0xFF0E131D).copy(alpha = 0.44f)
        } else {
            palette.panelHigh.copy(alpha = 0.48f)
        },
        animationSpec = tween(220),
        label = "libCardBaseTint"
    )
    val accentTint by animateColorAsState(
        targetValue = if (inDeck) accentColor.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(220),
        label = "libCardAccentTint"
    )
    val subtitle = if (inDeck) {
        val prof = if (config?.isManualProfile == true) config.manualProfile.label else "Auto"
        val rr = config?.rrSummary ?: "Default"
        "$prof • $rr"
    } else {
        app.packageName
    }

    val shape = RoundedCornerShape(corner)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScale(interactionSource, 0.95f))
            .clip(shape)
            .hazeEffect(
                state = backdropHazeState,
                style = HazeStyle(
                    backgroundColor = Color(0xFF0C111B),
                    tints = listOf(
                        HazeTint(baseTint),
                        HazeTint(accentTint)
                    ),
                    blurRadius = 11.dp,
                    noiseFactor = 0.012f
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp)),
                contentScale = ContentScale.Crop
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (inDeck) accentColor else palette.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (inDeck) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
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
}
