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

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SyncDisabled
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object UtilityUiCache {
    @Volatile var aggressiveDoze: Boolean? = null
    @Volatile var gmsLimit: Boolean? = null
}

@Composable
fun UtilityScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val isFloating = LocalFloatingNavBar.current
    var isDozeActive by remember { mutableStateOf(UtilityUiCache.aggressiveDoze ?: false) }
    var isGmsLimitActive by remember { mutableStateOf(UtilityUiCache.gmsLimit ?: false) }
    var isDroppingCaches by remember { mutableStateOf(false) }
    var isTrimmingStorage by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val dozeVal = runCatching {
                val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "cat /data/adb/.config/lumina/aggressive_doze 2>/dev/null"))
                proc.inputStream.bufferedReader().use { it.readText().trim() }
            }.getOrDefault("0")

            val gmsVal = runCatching {
                val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "cat /data/adb/.config/lumina/gms_limit 2>/dev/null"))
                proc.inputStream.bufferedReader().use { it.readText().trim() }
            }.getOrDefault("0")

            val dozeEnabled = dozeVal == "1"
            val gmsEnabled = gmsVal == "1"
            UtilityUiCache.aggressiveDoze = dozeEnabled
            UtilityUiCache.gmsLimit = gmsEnabled
            withContext(Dispatchers.Main) {
                isDozeActive = dozeEnabled
                isGmsLimitActive = gmsEnabled
            }
        }
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()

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
                    navigationIcon = { LuminaBackButton(onBack = onBack) },
                    title = {
                        Text(
                            text = stringResource(R.string.utility_screen_title),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        Spacer(modifier = Modifier.size(48.dp))
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    scrollBehavior = scrollBehavior,
                    windowInsets = TopAppBarDefaults.windowInsets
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
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "power_group") {
                ConnectedSectionGroup(
                    title = stringResource(R.string.utility_section_power)
                ) {
                    ConnectedTweakSwitchRow(
                        index = 0,
                        count = 2,
                        icon = Icons.Rounded.BatterySaver,
                        title = stringResource(R.string.utility_doze_title),
                        subtitle = stringResource(R.string.utility_doze_desc),
                        checked = isDozeActive,
                        onCheckedChange = { newState ->
                            isDozeActive = newState
                            UtilityUiCache.aggressiveDoze = newState
                            coroutineScope.launch(Dispatchers.IO) {
                                val flagVal = if (newState) "1" else "0"
                                runCatching {
                                    Runtime.getRuntime().exec(
                                        arrayOf(
                                            "su",
                                            "-c",
                                            "mkdir -p /data/adb/.config/lumina && echo $flagVal > /data/adb/.config/lumina/aggressive_doze"
                                        )
                                    )
                                }
                            }
                        }
                    )

                    ConnectedTweakSwitchRow(
                        index = 1,
                        count = 2,
                        icon = Icons.Rounded.SyncDisabled,
                        title = stringResource(R.string.utility_gms_title),
                        subtitle = stringResource(R.string.utility_gms_desc),
                        checked = isGmsLimitActive,
                        onCheckedChange = { newState ->
                            isGmsLimitActive = newState
                            UtilityUiCache.gmsLimit = newState
                            coroutineScope.launch(Dispatchers.IO) {
                                val flagVal = if (newState) "1" else "0"
                                runCatching {
                                    Runtime.getRuntime().exec(
                                        arrayOf(
                                            "su",
                                            "-c",
                                            "mkdir -p /data/adb/.config/lumina && echo $flagVal > /data/adb/.config/lumina/gms_limit"
                                        )
                                    )
                                }
                            }
                        }
                    )
                }
            }

            item(key = "maintenance_group") {
                ConnectedSectionGroup(
                    title = stringResource(R.string.memory_section_maintenance)
                ) {
                    ConnectedTweakActionRow(
                        index = 0,
                        count = 2,
                        icon = Icons.Rounded.CleaningServices,
                        title = stringResource(R.string.memory_action_drop_caches),
                        subtitle = if (isDroppingCaches) {
                            localizedLabel("Membersihkan cache...", "Clearing caches...")
                        } else {
                            stringResource(R.string.memory_action_drop_caches_desc)
                        },
                        enabled = !isDroppingCaches,
                        onClick = {
                            isDroppingCaches = true
                            coroutineScope.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val proc = Runtime.getRuntime()
                                            .exec(arrayOf("su", "-c", "echo 3 > /proc/sys/vm/drop_caches"))
                                        if (!proc.waitFor(5, TimeUnit.SECONDS)) proc.destroyForcibly()
                                    }
                                }
                                isDroppingCaches = false
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_drop_caches_success),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )

                    ConnectedTweakActionRow(
                        index = 1,
                        count = 2,
                        icon = Icons.Rounded.Storage,
                        title = stringResource(R.string.memory_action_fstrim),
                        subtitle = if (isTrimmingStorage) {
                            localizedLabel("Menjalankan FSTRIM...", "Running FSTRIM...")
                        } else {
                            stringResource(R.string.memory_action_fstrim_desc)
                        },
                        enabled = !isTrimmingStorage,
                        onClick = {
                            isTrimmingStorage = true
                            coroutineScope.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val proc = Runtime.getRuntime()
                                            .exec(arrayOf("su", "-c", "fstrim -v /data"))
                                        if (!proc.waitFor(15, TimeUnit.SECONDS)) proc.destroyForcibly()
                                    }
                                }
                                isTrimmingStorage = false
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_fstrim_success),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }

            item(key = "info_footer") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(scheme.surfaceContainerLow)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(scheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.utility_info_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
