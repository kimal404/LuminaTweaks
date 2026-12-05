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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SyncDisabled
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.ui.component.AospConnectedGroup
import com.luminatweaks.ui.component.AospPreferenceSwitch
import com.luminatweaks.ui.component.AospSectionHeader
import com.luminatweaks.ui.component.AospTopBar
import com.luminatweaks.ui.component.LuminaBackButton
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
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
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
    val bottomPadding = if (isFloating) 100.dp + navInset else 24.dp + navInset
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AospTopBar(
                title = stringResource(R.string.utility_screen_title),
                scrollBehavior = scrollBehavior,
                hazeState = hazeState,
                navigationIcon = { LuminaBackButton(onBack = onBack) }
            )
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
                start = 0.dp,
                end = 0.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "power_group") {
                Column {
                    AospSectionHeader(title = stringResource(R.string.utility_section_power))
                    AospConnectedGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
                        AospPreferenceSwitch(
                            index = 0,
                            count = 2,
                            icon = Icons.Rounded.BatterySaver,
                            title = stringResource(R.string.utility_doze_title),
                            subtitle = stringResource(R.string.utility_doze_desc),
                            checked = isDozeActive,
                            onCheckedChange = { newState ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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

                        AospPreferenceSwitch(
                            index = 1,
                            count = 2,
                            icon = Icons.Rounded.SyncDisabled,
                            title = stringResource(R.string.utility_gms_title),
                            subtitle = stringResource(R.string.utility_gms_desc),
                            checked = isGmsLimitActive,
                            onCheckedChange = { newState ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
            }

            item(key = "maintenance_group") {
                Column {
                    AospSectionHeader(title = stringResource(R.string.memory_section_maintenance))
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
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
            }

            item(key = "info_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.utility_info_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.utility_info_desc),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
