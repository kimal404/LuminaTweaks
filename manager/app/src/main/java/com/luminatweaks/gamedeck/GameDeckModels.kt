package com.luminatweaks.gamedeck

import android.app.LocaleManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalContext
import com.luminatweaks.ui.screen.FloatingFpsConfig
import java.util.Locale

val DEFAULT_DASHBOARD_WIDGET_ORDER = listOf("telemetry", "profile", "refresh_rate", "music", "charge_hold", "fps_monitor", "screen_record", "fps_log", "sliders")

enum class GameDeckSide(val key: String) {
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromKey(raw: String?): GameDeckSide =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: LEFT
    }
}

enum class GameDeckTelemetryStyle(val key: String) {
    RING("ring"),
    BAR("bar"),
    GAUGE("gauge");

    companion object {
        fun fromKey(raw: String?): GameDeckTelemetryStyle =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: RING
    }
}

enum class GameDeckDensity(val key: String) {
    COMPACT("compact"),
    COMFORTABLE("comfortable");

    companion object {
        fun fromKey(raw: String?): GameDeckDensity =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: COMFORTABLE
    }
}

enum class GameDeckHandleStyle(val key: String) {
    PILL("pill"),
    LINE("line"),
    HIDDEN("hidden");

    companion object {
        fun fromKey(raw: String?): GameDeckHandleStyle =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: PILL
    }
}

data class GameDeckConfig(
    val enabled: Boolean = false,
    val autoGame: Boolean = true,
    val side: GameDeckSide = GameDeckSide.LEFT,
    val opacity: Float = 0.96f,
    val blurRadiusDp: Int = 24,
    val quickApps: Set<String> = emptySet(),
    val edgeYOffsetPx: Int = 0,
    val telemetryStyle: GameDeckTelemetryStyle = GameDeckTelemetryStyle.RING,
    val cornerRadiusDp: Int = 24,
    val density: GameDeckDensity = GameDeckDensity.COMFORTABLE,
    val handleStyle: GameDeckHandleStyle = GameDeckHandleStyle.PILL,
    val showRailApps: Boolean = true,
    val autoCollapseOnAppLaunch: Boolean = true,
    val hapticEnabled: Boolean = true,
    val handleAlpha: Float = 0.65f,
    val handleHeightDp: Int = 48,
    val handleHintPulse: Boolean = true,
    val panelHeightPercent: Int = 86
) {
    fun restoredDefaults(): GameDeckConfig = copy(
        autoGame = true,
        side = GameDeckSide.LEFT,
        opacity = 0.96f,
        blurRadiusDp = 24,
        edgeYOffsetPx = 0,
        telemetryStyle = GameDeckTelemetryStyle.RING,
        cornerRadiusDp = 24,
        density = GameDeckDensity.COMFORTABLE,
        handleStyle = GameDeckHandleStyle.PILL,
        showRailApps = true,
        autoCollapseOnAppLaunch = true,
        hapticEnabled = true,
        handleAlpha = 0.65f,
        handleHeightDp = 48,
        handleHintPulse = true,
        panelHeightPercent = 86
    )
}

@Immutable
data class GameDeckQuickApp(
    val packageName: String,
    val label: String
)

@Immutable
data class GameDeckUiState(
    val expanded: Boolean = false,
    val side: GameDeckSide = GameDeckSide.LEFT,
    val opacity: Float = 0.96f,
    val blurRadiusDp: Int = 24,
    val telemetryStyle: GameDeckTelemetryStyle = GameDeckTelemetryStyle.RING,
    val cornerRadiusDp: Int = 24,
    val density: GameDeckDensity = GameDeckDensity.COMFORTABLE,
    val handleStyle: GameDeckHandleStyle = GameDeckHandleStyle.PILL,
    val showRailApps: Boolean = true,
    val autoCollapseOnAppLaunch: Boolean = true,
    val hapticEnabled: Boolean = true,
    val handleAlpha: Float = 0.65f,
    val handleHeightDp: Int = 48,
    val handleHintPulse: Boolean = true,
    val panelHeightPercent: Int = 86,
    val fps: Int = 0,
    val frametimeMs: Float = 0f,
    val targetHz: Int = 60,
    val cpuPercent: Int = 0,
    val gpuPercent: Int = 0,
    val tempLabel: String = "--",
    val batteryPercent: Int = 0,
    val profile: String = "Balanced",
    val profileOverride: String = "Auto",
    val profileAutoMode: Boolean = true,
    val isCharging: Boolean = false,
    val isBatterySaver: Boolean = false,
    val chargeHoldEnabled: Boolean = false,
    val rrModes: List<Int> = emptyList(),
    val selectedRrHz: Int? = null,
    val rrPerApp: Boolean = false,
    val gamePackage: String? = null,
    val brightnessPercent: Int = 50,
    val volumePercent: Int = 50,
    val volumeMuted: Boolean = false,
    val dndEnabled: Boolean = false,
    val autoBrightnessLocked: Boolean = false,
    val rotationLocked: Boolean = false,
    val ramStatusLabel: String = "Pangkas latar",
    val showTelemetryWidget: Boolean = true,
    val showProfileWidget: Boolean = true,
    val showMusicWidget: Boolean = true,
    val showRefreshRateWidget: Boolean = true,
    val showChargeHoldWidget: Boolean = true,
    val showFpsMonitorWidget: Boolean = true,
    val showScreenRecordWidget: Boolean = true,
    val showFpsLogWidget: Boolean = true,
    val showKeepScreenOnWidget: Boolean = true,
    val showSlidersWidget: Boolean = true,
    val widgetOrder: List<String> = DEFAULT_DASHBOARD_WIDGET_ORDER,
    val keepScreenOn: Boolean = false,
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicPackage: String? = null,
    val musicArt: Bitmap? = null,
    val isMusicPlaying: Boolean = false,
    val musicPositionMs: Long = 0L,
    val musicDurationMs: Long = 0L,
    val floatingHud: FloatingFpsConfig = FloatingFpsConfig(),
    val statusBanner: String? = null,
    val statusBannerIcon: String = "check_circle",
    val statusBannerKey: Long = 0L,
    val crosshair: CrosshairConfig = CrosshairConfig(),
    val colorFilter: ColorFilterConfig = ColorFilterConfig(),
    val mapping: MappingConfig = MappingConfig(false, emptyList(), emptyList()),
    val mappingRootReady: Boolean = false,
    val mappingError: String? = null,
    val gameLock: GameLockConfig = GameLockConfig(),
    val gameLockCaps: GameLockCaps = GameLockCaps(),
    val screenRecordConfig: ScreenRecordConfig = ScreenRecordConfig(),
    val isScreenRecording: Boolean = false,
    val isScreenRecordPaused: Boolean = false,
    val isScreenRecordSaving: Boolean = false,
    val isBenchmarkRecording: Boolean = false,
    val screenRecordElapsedSec: Int = 0,
    val quickApps: List<GameDeckQuickApp> = emptyList()
)

object GameDeckPrefs {
    private const val PREF_NAME = "lumina_game_deck_prefs"

    fun load(context: Context): GameDeckConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return GameDeckConfig(
            enabled = sp.getBoolean("enabled", false),
            autoGame = true,
            side = GameDeckSide.fromKey(sp.getString("side", GameDeckSide.LEFT.key)),
            opacity = sp.getFloat("opacity", 0.96f).coerceIn(0.45f, 1f),
            blurRadiusDp = 24,
            quickApps = sp.getStringSet("quick_apps", emptySet()).orEmpty().toSet(),
            edgeYOffsetPx = sp.getInt("edge_y_offset_px", 0),
            telemetryStyle = GameDeckTelemetryStyle.RING,
            cornerRadiusDp = 24,
            density = GameDeckDensity.COMFORTABLE,
            handleStyle = GameDeckHandleStyle.fromKey(sp.getString("handle_style", GameDeckHandleStyle.PILL.key)),
            showRailApps = true,
            autoCollapseOnAppLaunch = true,
            hapticEnabled = sp.getBoolean("haptic_enabled", true),
            handleAlpha = sp.getFloat("handle_alpha", 0.65f).coerceIn(0.25f, 1f),
            handleHeightDp = 48,
            handleHintPulse = sp.getBoolean("handle_hint_pulse", true),
            panelHeightPercent = 86
        )
    }

    fun save(context: Context, config: GameDeckConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", config.enabled)
            .putBoolean("auto_game", true)
            .putString("side", config.side.key)
            .putFloat("opacity", config.opacity.coerceIn(0.45f, 1f))
            .putStringSet("quick_apps", config.quickApps)
            .putInt("edge_y_offset_px", config.edgeYOffsetPx)
            .remove("telemetry_style")
            .remove("blur_radius_dp")
            .remove("corner_radius_dp")
            .remove("density")
            .remove("dim_background")
            .remove("default_tab")
            .remove("last_tab")
            .remove("handle_show_arrow")
            .remove("keep_screen_on_default")
            .remove("show_rail_apps")
            .remove("auto_collapse_on_launch")
            .remove("handle_height_dp")
            .remove("panel_height_pct")
            .putString("handle_style", config.handleStyle.key)
            .putBoolean("haptic_enabled", config.hapticEnabled)
            .putFloat("handle_alpha", config.handleAlpha.coerceIn(0.25f, 1f))
            .putBoolean("handle_hint_pulse", config.handleHintPulse)
            .apply()
    }

    fun setRefreshRateHint(context: Context, hz: Int?) {
        val editor = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
        if (hz == null) editor.remove("rr_hint") else editor.putInt("rr_hint", hz)
        editor.apply()
    }

    fun refreshRateHint(context: Context): Int? {
        val value = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt("rr_hint", -1)
        return value.takeIf { it > 0 }
    }

    data class DashboardWidgets(
        val showTelemetry: Boolean = true,
        val showProfile: Boolean = true,
        val showMusic: Boolean = true,
        val showRefreshRate: Boolean = true,
        val showChargeHold: Boolean = true,
        val showFpsMonitor: Boolean = true,
        val showScreenRecord: Boolean = true,
        val showFpsLog: Boolean = true,
        val showKeepScreenOn: Boolean = true,
        val showSliders: Boolean = true,
        val order: List<String> = DEFAULT_DASHBOARD_WIDGET_ORDER
    )

    fun loadWidgets(context: Context): DashboardWidgets {
        val sp = context.getSharedPreferences("lumina_game_deck", Context.MODE_PRIVATE)
        return DashboardWidgets(
            showTelemetry = sp.getBoolean("widget_telemetry", true),
            showProfile = sp.getBoolean("widget_profile", true),
            showMusic = sp.getBoolean("widget_music", true),
            showRefreshRate = sp.getBoolean("widget_refresh_rate", true),
            showChargeHold = sp.getBoolean("widget_charge_hold", true),
            showFpsMonitor = sp.getBoolean("widget_fps_monitor", true),
            showScreenRecord = sp.getBoolean("widget_screen_record", true),
            showFpsLog = sp.getBoolean("widget_fps_log", true),
            showKeepScreenOn = sp.getBoolean("widget_keep_screen_on", true),
            showSliders = sp.getBoolean("widget_sliders", true),
            order = normalizeWidgetOrder(sp.getString("widget_order", null))
        )
    }

    fun saveWidgets(context: Context, widgets: DashboardWidgets) {
        context.getSharedPreferences("lumina_game_deck", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("widget_telemetry", widgets.showTelemetry)
            .putBoolean("widget_profile", widgets.showProfile)
            .putBoolean("widget_music", widgets.showMusic)
            .putBoolean("widget_refresh_rate", widgets.showRefreshRate)
            .putBoolean("widget_charge_hold", widgets.showChargeHold)
            .putBoolean("widget_fps_monitor", widgets.showFpsMonitor)
            .putBoolean("widget_screen_record", widgets.showScreenRecord)
            .putBoolean("widget_fps_log", widgets.showFpsLog)
            .putBoolean("widget_keep_screen_on", widgets.showKeepScreenOn)
            .putBoolean("widget_sliders", widgets.showSliders)
            .putString("widget_order", normalizeWidgetOrder(widgets.order.joinToString(",")).joinToString(","))
            .apply()
    }

    fun normalizeWidgetOrder(raw: String?): List<String> {
        val parsed = raw.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it in DEFAULT_DASHBOARD_WIDGET_ORDER }
            .distinct()
        return parsed + DEFAULT_DASHBOARD_WIDGET_ORDER.filterNot { it in parsed }
    }

    fun resetWidgets(context: Context): DashboardWidgets {
        val defaults = DashboardWidgets()
        saveWidgets(context, defaults)
        return defaults
    }
}

internal fun deckIsIndonesian(context: Context): Boolean {
    val appLang = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java)
            ?.applicationLocales
            ?.takeIf { !it.isEmpty }
            ?.get(0)
            ?.language
    } else {
        null
    }
    val lang = (appLang
        ?: context.resources.configuration.locales.takeIf { !it.isEmpty }?.get(0)?.language
        ?: Locale.getDefault().language)
        .lowercase(Locale.ROOT)
    return lang == "in" || lang == "id"
}

internal fun deckText(context: Context, id: String, en: String): String =
    if (deckIsIndonesian(context)) id else en

@Composable
internal fun deckLabel(id: String, en: String): String =
    deckText(LocalContext.current, id, en)
