@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.luminatweaks

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import com.luminatweaks.data.LuminaBridge
import com.luminatweaks.gamedeck.GameDeckPrefs
import com.luminatweaks.gamedeck.GameDeckService
import com.luminatweaks.gamedeck.syncLuminaSpaceDynamicShortcut
import com.luminatweaks.ui.screen.HomeScreen
import com.luminatweaks.ui.screen.SetupWizardScreen
import com.luminatweaks.ui.theme.HapticSettings
import com.luminatweaks.ui.theme.LocalHapticConfig
import com.luminatweaks.ui.theme.LuminaHapticFeedback
import com.luminatweaks.ui.theme.LuminaTheme
import com.luminatweaks.ui.theme.ThemeController
import com.luminatweaks.util.RootUtil
import java.io.DataOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    companion object {
        private const val PREFS_NAME = "lumina_prefs"
        private const val KEY_SETUP_WIZARD_V2_COMPLETED = "setup_wizard_v2_completed"
    }

    private var rootServicesStarted = false

    private fun ensureRootServicesStarted() {
        if (rootServicesStarted) return
        rootServicesStarted = true
        LuminaBridge.start(applicationContext)
        if (GameDeckPrefs.load(this).enabled) {
            GameDeckService.sync(this)
        }
        lifecycleScope.launch(Dispatchers.IO) {
            val pkg = packageName
            val cmds = arrayOf(
                "pm grant $pkg android.permission.QUERY_ALL_PACKAGES",
                "pm grant $pkg com.android.permission.GET_INSTALLED_APPS",
                "appops set $pkg android:query_all_packages allow",
                "appops set $pkg query_all_packages allow",
                "appops set $pkg android:get_installed_apps allow",
                "appops set $pkg GET_INSTALLED_APPS allow",
                "appops set $pkg 10022 allow"
            )
            try {
                val p = Runtime.getRuntime().exec("su")
                val os = DataOutputStream(p.outputStream)
                for (cmd in cmds) {
                    os.writeBytes("$cmd 2>/dev/null\n")
                }
                os.writeBytes("exit\n")
                os.flush()
                if (!p.waitFor(15, TimeUnit.SECONDS)) p.destroyForcibly()
            } catch (_: Exception) {}
        }
    }

    private suspend fun verifyRootPrivilege(): Boolean = withContext(Dispatchers.IO) {
        if (runCatching { RootUtil.checkRootAccess() }.getOrDefault(false)) {
            return@withContext true
        }
        runCatching {
            val process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            exitCode == 0 && output.contains("uid=0")
        }.getOrDefault(false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        syncLuminaSpaceDynamicShortcut(this)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialSetupCompleted = prefs.getBoolean(KEY_SETUP_WIZARD_V2_COMPLETED, false)

        setContent {
            val context = this@MainActivity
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
                    var isSetupFinished by remember { mutableStateOf(initialSetupCompleted) }
                    var isRootGranted by remember { mutableStateOf(false) }
                    var isCheckingStartup by remember { mutableStateOf(initialSetupCompleted) }
                    var resumeCheckTick by remember { mutableIntStateOf(0) }

                    DisposableEffect(context) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                resumeCheckTick += 1
                            }
                        }
                        lifecycle.addObserver(observer)
                        onDispose { lifecycle.removeObserver(observer) }
                    }

                    LaunchedEffect(resumeCheckTick) {
                        val granted = verifyRootPrivilege()
                        isRootGranted = granted
                        if (granted) {
                            ensureRootServicesStarted()
                        }
                        isCheckingStartup = false
                    }

                    if (isCheckingStartup) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularWavyProgressIndicator(
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        val canEnterHome = isSetupFinished && isRootGranted
                        AnimatedContent(
                            targetState = canEnterHome,
                            transitionSpec = {
                                (fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.95f, animationSpec = tween(340, easing = FastOutSlowInEasing))) togetherWith
                                    (fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                        scaleOut(targetScale = 1.03f, animationSpec = tween(200, easing = FastOutSlowInEasing)))
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "setupToHome"
                        ) { ready ->
                            if (!ready) {
                                SetupWizardScreen(
                                    onComplete = {
                                        prefs.edit().putBoolean(KEY_SETUP_WIZARD_V2_COMPLETED, true).apply()
                                        isSetupFinished = true
                                        isRootGranted = true
                                        ensureRootServicesStarted()
                                    }
                                )
                            } else {
                                HomeScreen(
                                    onOpenSetupWizard = {
                                        prefs.edit().putBoolean(KEY_SETUP_WIZARD_V2_COMPLETED, false).apply()
                                        isSetupFinished = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
