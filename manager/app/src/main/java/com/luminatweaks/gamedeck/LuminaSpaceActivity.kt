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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.lifecycleScope
import com.luminatweaks.R
import com.luminatweaks.data.LuminaBridge
import com.luminatweaks.ui.theme.HapticSettings
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticFeedback
import com.luminatweaks.ui.theme.LuminaTheme
import com.luminatweaks.ui.theme.ThemeController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val SPACE_SHORTCUT_ID = "lumina_space_direct"
private const val SPACE_LAUNCHER_ALIAS = "com.luminatweaks.gamedeck.LuminaSpaceLauncherAlias"

class LuminaSpaceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        syncLuminaSpaceDynamicShortcut(this)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { LuminaBridge.start(applicationContext) }
            if (runCatching { GameDeckPrefs.load(this@LuminaSpaceActivity).enabled }.getOrDefault(false)) {
                runCatching { GameDeckService.sync(this@LuminaSpaceActivity) }
            }
        }

        setContent {
            val context = this@LuminaSpaceActivity
            var hapticSettings by remember {
                val stored = ThemeController.getAppSettings(context)
                mutableStateOf(
                    HapticSettings(
                        enabled = stored.hapticEnabled,
                        intensity = stored.hapticIntensity
                    )
                )
            }
            DisposableEffect(context) {
                val settingsPrefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
                    if (key == "haptic_feedback_enabled" || key == "haptic_feedback_intensity") {
                        hapticSettings = HapticSettings(
                            enabled = p.getBoolean("haptic_feedback_enabled", true),
                            intensity = p.getFloat(
                                "haptic_feedback_intensity",
                                ThemeController.DEFAULT_HAPTIC_INTENSITY
                            ).coerceIn(
                                ThemeController.MIN_HAPTIC_INTENSITY,
                                ThemeController.MAX_HAPTIC_INTENSITY
                            )
                        )
                    }
                }
                settingsPrefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { settingsPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            val systemHaptic = LocalHapticFeedback.current
            val hapticFeedback = remember(hapticSettings, systemHaptic) {
                LuminaHapticFeedback(context, systemHaptic, hapticSettings)
            }
            CompositionLocalProvider(
                LocalHapticConfig provides hapticSettings,
                LocalHapticFeedback provides hapticFeedback
            ) {
                LuminaTheme {
                    LuminaSpaceScreen(onBack = { finish() })
                }
            }
        }
    }
}

private fun buildLuminaSpaceShortcut(context: Context): ShortcutInfo {
    val launchIntent = Intent(context, LuminaSpaceActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    return ShortcutInfo.Builder(context, SPACE_SHORTCUT_ID)
        .setShortLabel("Lumina Space")
        .setLongLabel(spaceLabel("Buka Lumina Space", "Open Lumina Space"))
        .setIcon(Icon.createWithResource(context, R.drawable.ic_lumina_space_shortcut))
        .setIntent(launchIntent)
        .build()
}

internal const val LUMINA_SPACE_ENABLED = false

internal fun syncLuminaSpaceDynamicShortcut(context: Context) {
    if (!LUMINA_SPACE_ENABLED) {
        runCatching {
            val alias = android.content.ComponentName(
                context.packageName,
                "com.luminatweaks.gamedeck.LuminaSpaceLauncherAlias"
            )
            val pm = context.packageManager
            if (pm.getComponentEnabledSetting(alias) == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    alias,
                    android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            runCatching {
                val sm = context.getSystemService(ShortcutManager::class.java) ?: return
                val spaceId = buildLuminaSpaceShortcut(context).id
                sm.removeDynamicShortcuts(listOf(spaceId))
                sm.disableShortcuts(listOf(spaceId))
            }
        }
        return
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
    runCatching {
        val sm = context.getSystemService(ShortcutManager::class.java) ?: return
        val shortcut = buildLuminaSpaceShortcut(context)
        sm.enableShortcuts(listOf(shortcut.id))
        sm.dynamicShortcuts = listOf(shortcut)
    }
}

internal fun requestPinLuminaSpaceShortcut(context: Context) {
    syncLuminaSpaceDynamicShortcut(context)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        Toast.makeText(
            context,
            spaceLabel("Perangkat tidak mendukung pin shortcut", "Pinned shortcuts not supported"),
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    val sm = context.getSystemService(ShortcutManager::class.java)
    if (sm == null || !sm.isRequestPinShortcutSupported) {
        Toast.makeText(
            context,
            spaceLabel("Launcher tidak mendukung pin shortcut", "Launcher does not support pinned shortcuts"),
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    val accepted = runCatching {
        sm.requestPinShortcut(buildLuminaSpaceShortcut(context), null)
    }.getOrDefault(false)
    if (!accepted) {
        Toast.makeText(
            context,
            spaceLabel("Gagal menambahkan shortcut", "Failed to add shortcut"),
            Toast.LENGTH_SHORT
        ).show()
    }
}

internal fun isSpaceLauncherAliasEnabled(context: Context): Boolean {
    val component = ComponentName(context.packageName, SPACE_LAUNCHER_ALIAS)
    return runCatching {
        context.packageManager.getComponentEnabledSetting(component) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)
}

internal fun setSpaceLauncherAliasEnabled(context: Context, enabled: Boolean): Boolean {
    val component = ComponentName(context.packageName, SPACE_LAUNCHER_ALIAS)
    val nextState = if (enabled) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } else {
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
    return runCatching {
        context.packageManager.setComponentEnabledSetting(
            component,
            nextState,
            PackageManager.DONT_KILL_APP
        )
        true
    }.getOrDefault(false)
}
