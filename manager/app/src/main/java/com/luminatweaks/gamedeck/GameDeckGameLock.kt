package com.luminatweaks.gamedeck

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.PanToolAlt
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.util.RootUtil
import kotlin.math.roundToInt
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class GameLockConfig(
    val blockNav: Boolean = false,
    val blockEdgePanel: Boolean = false,
    val blockThreeFingerShot: Boolean = false,
    val edgeAntiTouchDp: Int = 0,
    val touchSensitivity: Int? = null,
    val swipeStabilize: Boolean = false
) {
    fun sanitized(): GameLockConfig = copy(
        edgeAntiTouchDp = edgeAntiTouchDp.coerceIn(0, MAX_EDGE_ANTI_TOUCH_DP),
        touchSensitivity = touchSensitivity?.coerceIn(0, 100)
    )

    companion object {
        const val MAX_EDGE_ANTI_TOUCH_DP = 40
    }
}

data class GameLockCaps(
    val edgePanelKey: String? = null,
    val edgePanelNamespace: String = "secure",
    val threeFingerKey: String? = null,
    val threeFingerNamespace: String = "system",
    val touchSensitivityNode: String? = null,
    val swipeStabilizeNode: String? = null
) {
    val hasAnyRootControl: Boolean
        get() = edgePanelKey != null || threeFingerKey != null ||
            touchSensitivityNode != null || swipeStabilizeNode != null
}

/** Tracks original values before mutating system keys or sysfs nodes so restore always reverts cleanly. */
class GameLockRestoreTracker {
    private val originals = LinkedHashMap<String, String>()

    @Synchronized
    fun recordOriginal(targetKey: String, value: String): Boolean {
        if (originals.containsKey(targetKey)) return false
        originals[targetKey] = value
        return true
    }

    @Synchronized
    fun drain(): Map<String, String> {
        val snapshot = LinkedHashMap(originals)
        originals.clear()
        return snapshot
    }

    @Synchronized
    fun isEmpty(): Boolean = originals.isEmpty()
}

object GameLockPrefs {
    private const val PREFS = "lumina_game_lock_prefs"

    fun load(context: Context): GameLockConfig {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hasSens = sp.contains("touch_sensitivity")
        return GameLockConfig(
            blockNav = sp.getBoolean("block_nav", false),
            blockEdgePanel = sp.getBoolean("block_edge_panel", false),
            blockThreeFingerShot = sp.getBoolean("block_three_finger", false),
            edgeAntiTouchDp = sp.getInt("edge_anti_touch_dp", 0),
            touchSensitivity = if (hasSens) sp.getInt("touch_sensitivity", 50) else null,
            swipeStabilize = sp.getBoolean("swipe_stabilize", false)
        ).sanitized()
    }

    fun save(context: Context, config: GameLockConfig) {
        val safe = config.sanitized()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("block_nav", safe.blockNav)
            .putBoolean("block_edge_panel", safe.blockEdgePanel)
            .putBoolean("block_three_finger", safe.blockThreeFingerShot)
            .putInt("edge_anti_touch_dp", safe.edgeAntiTouchDp)
            .apply {
                if (safe.touchSensitivity == null) {
                    remove("touch_sensitivity")
                } else {
                    putInt("touch_sensitivity", safe.touchSensitivity)
                }
            }
            .putBoolean("swipe_stabilize", safe.swipeStabilize)
            .apply()
    }
}

object GameLockRoot {
    private val EDGE_PANEL_CANDIDATES = listOf(
        "secure" to "edge_enable",
        "system" to "edge_enable"
    )
    private val THREE_FINGER_CANDIDATES = listOf(
        "system" to "oplus_customize_screenshot_three_finger",
        "system" to "three_gesture_screenshot_enable",
        "system" to "palm_swipe_screenshot",
        "system" to "surface_palm_swipe"
    )
    private val SENSITIVITY_NODES = listOf(
        "/sys/class/touch/touch_dev/bump_sample_rate",
        "/proc/touchpanel/sensitive_level"
    )
    private val SWIPE_STABILIZE_NODES = listOf(
        "/sys/class/touch/touch_dev/game_mode",
        "/proc/touchpanel/game_switch_enable"
    )

    private val restoreTracker = GameLockRestoreTracker()
    private val ioMutex = Mutex()

    @Volatile
    private var cachedCaps: GameLockCaps? = null

    suspend fun probeCaps(forceRefresh: Boolean = false): GameLockCaps {
        val existing = cachedCaps
        if (!forceRefresh && existing != null) return existing

        val (sysOk, sysList) = RootUtil.runAsRootWithOutput("settings list system")
        val (secOk, secList) = RootUtil.runAsRootWithOutput("settings list secure")
        val systemKeys = if (sysOk) parseSettingKeys(sysList) else emptySet()
        val secureKeys = if (secOk) parseSettingKeys(secList) else emptySet()

        val edgeMatch = EDGE_PANEL_CANDIDATES.firstOrNull { (ns, key) ->
            (ns == "secure" && key in secureKeys) || (ns == "system" && key in systemKeys)
        }
        val threeFingerMatch = THREE_FINGER_CANDIDATES.firstOrNull { (ns, key) ->
            (ns == "secure" && key in secureKeys) || (ns == "system" && key in systemKeys)
        }
        val sensNode = probeWritableNode(SENSITIVITY_NODES)
        val swipeNode = probeWritableNode(SWIPE_STABILIZE_NODES)

        val caps = GameLockCaps(
            edgePanelKey = edgeMatch?.second,
            edgePanelNamespace = edgeMatch?.first ?: "secure",
            threeFingerKey = threeFingerMatch?.second,
            threeFingerNamespace = threeFingerMatch?.first ?: "system",
            touchSensitivityNode = sensNode,
            swipeStabilizeNode = swipeNode
        )
        cachedCaps = caps
        return caps
    }

    suspend fun apply(config: GameLockConfig, caps: GameLockCaps) = ioMutex.withLock {
        val safe = config.sanitized()
        if (caps.edgePanelKey != null) {
            val token = "settings:${caps.edgePanelNamespace}:${caps.edgePanelKey}"
            if (safe.blockEdgePanel) {
                rememberSettingOriginal(caps.edgePanelNamespace, caps.edgePanelKey, token)
                RootUtil.runAsRoot("settings put ${caps.edgePanelNamespace} ${caps.edgePanelKey} 0")
            } else {
                restoreSingleSetting(token, caps.edgePanelNamespace, caps.edgePanelKey)
            }
        }
        if (caps.threeFingerKey != null) {
            val token = "settings:${caps.threeFingerNamespace}:${caps.threeFingerKey}"
            if (safe.blockThreeFingerShot) {
                rememberSettingOriginal(caps.threeFingerNamespace, caps.threeFingerKey, token)
                RootUtil.runAsRoot("settings put ${caps.threeFingerNamespace} ${caps.threeFingerKey} 0")
            } else {
                restoreSingleSetting(token, caps.threeFingerNamespace, caps.threeFingerKey)
            }
        }
        if (caps.touchSensitivityNode != null && safe.touchSensitivity != null) {
            val token = "sysfs:${caps.touchSensitivityNode}"
            rememberNodeOriginal(caps.touchSensitivityNode, token)
            RootUtil.runAsRoot("echo ${safe.touchSensitivity} > '${caps.touchSensitivityNode}'")
        }
        if (caps.swipeStabilizeNode != null) {
            val token = "sysfs:${caps.swipeStabilizeNode}"
            if (safe.swipeStabilize) {
                rememberNodeOriginal(caps.swipeStabilizeNode, token)
                RootUtil.runAsRoot("echo 1 > '${caps.swipeStabilizeNode}'")
            } else {
                restoreSingleNode(token, caps.swipeStabilizeNode)
            }
        }
    }

    suspend fun restoreAll() = ioMutex.withLock {
        val entries = restoreTracker.drain()
        for ((token, value) in entries) {
            when {
                token.startsWith("settings:") -> {
                    val parts = token.split(":", limit = 3)
                    if (parts.size == 3) {
                        RootUtil.runAsRoot("settings put ${parts[1]} ${parts[2]} $value")
                    }
                }
                token.startsWith("sysfs:") -> {
                    val path = token.removePrefix("sysfs:")
                    RootUtil.runAsRoot("echo '$value' > '$path'")
                }
            }
        }
    }

    private suspend fun rememberSettingOriginal(namespace: String, key: String, token: String) {
        val (ok, out) = RootUtil.runAsRootWithOutput("settings get $namespace $key")
        if (ok) {
            val v = out.trim()
            if (v.isNotEmpty() && v != "null") {
                restoreTracker.recordOriginal(token, v)
            }
        }
    }

    private suspend fun rememberNodeOriginal(path: String, token: String) {
        val (ok, out) = RootUtil.runAsRootWithOutput("cat '$path' 2>/dev/null")
        if (ok) {
            val v = out.trim()
            if (v.isNotEmpty()) {
                restoreTracker.recordOriginal(token, v)
            }
        }
    }

    private suspend fun restoreSingleSetting(token: String, namespace: String, key: String) {
        val all = restoreTracker.drain()
        for ((k, v) in all) {
            if (k == token) {
                RootUtil.runAsRoot("settings put $namespace $key $v")
            } else {
                restoreTracker.recordOriginal(k, v)
            }
        }
    }

    private suspend fun restoreSingleNode(token: String, path: String) {
        val all = restoreTracker.drain()
        for ((k, v) in all) {
            if (k == token) {
                RootUtil.runAsRoot("echo '$v' > '$path'")
            } else {
                restoreTracker.recordOriginal(k, v)
            }
        }
    }

    private fun parseSettingKeys(raw: String): Set<String> = raw.lineSequence()
        .map { it.substringBefore("=").trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    private suspend fun probeWritableNode(paths: List<String>): String? {
        for (p in paths) {
            val ok = RootUtil.runAsRoot("[ -r '$p' ] && [ -w '$p' ]")
            if (ok) return p
        }
        return null
    }
}

/** Lightweight non-focusable transparent touch-consuming edge/bottom strips. */
internal class GameLockOverlay(
    private val context: Context,
    private val windowManager: WindowManager
) {
    private val activeViews = ArrayList<View>()

    fun sync(config: GameLockConfig, enabled: Boolean, avoidSide: GameDeckSide? = null) {
        hide()
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) return

        val safe = config.sanitized()
        val density = context.resources.displayMetrics.density
        val sideWidthDp = maxOf(
            if (safe.blockNav) NAV_SIDE_DP else 0,
            safe.edgeAntiTouchDp
        )

        if (safe.blockNav) {
            addStrip(
                widthPx = WindowManager.LayoutParams.MATCH_PARENT,
                heightPx = (NAV_BOTTOM_DP * density).roundToInt(),
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
        }
        if (sideWidthDp > 0) {
            val sidePx = (sideWidthDp * density).roundToInt()
            // Keep the bottom half guarded so the center edge handle stays effortless to swipe
            val sideHeightPx = (context.resources.displayMetrics.heightPixels * if (avoidSide == null) 0.90f else 0.42f).roundToInt()
            addStrip(
                widthPx = sidePx,
                heightPx = sideHeightPx,
                gravity = Gravity.BOTTOM or Gravity.START
            )
            addStrip(
                widthPx = sidePx,
                heightPx = sideHeightPx,
                gravity = Gravity.BOTTOM or Gravity.END
            )
        }
    }

    fun hide() {
        activeViews.forEach { runCatching { windowManager.removeViewImmediate(it) } }
        activeViews.clear()
    }

    private fun addStrip(widthPx: Int, heightPx: Int, gravity: Int) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val absorber = object : View(context) {
            override fun onTouchEvent(event: MotionEvent?): Boolean = true
        }
        runCatching {
            windowManager.addView(absorber, params)
            activeViews.add(absorber)
        }
    }

    private companion object {
        const val NAV_BOTTOM_DP = 24
        const val NAV_SIDE_DP = 16
    }
}

@Composable
internal fun DeckGameLockPanel(
    config: GameLockConfig,
    caps: GameLockCaps,
    rotationLocked: Boolean,
    autoBrightnessLocked: Boolean,
    dndEnabled: Boolean,
    cornerRadiusDp: Int,
    compact: Boolean,
    onConfigChange: (GameLockConfig) -> Unit,
    onToggleRotationLock: () -> Unit,
    onToggleAutoBrightnessLock: () -> Unit,
    onToggleDnd: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val pad = if (compact) 10.dp else 14.dp
    val gap = if (compact) 8.dp else 10.dp
    val radius = cornerRadiusDp.coerceIn(16, 24).dp

    val lockRows = buildList {
        add("nav")
        if (caps.edgePanelKey != null) add("edge")
        if (caps.threeFingerKey != null) add("three_finger")
        add("dnd")
        add("rotation")
        add("brightness")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        DeckSubpageHeader(
            title = deckLabel("Kunci Game", "Game Lock"),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .deckFadingScroll(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            DeckSectionLabel(title = deckLabel("Anti-Gangguan", "Anti-Interference"))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                lockRows.forEachIndexed { idx, rowKey ->
                    val shape = deckGroupedShape(idx, lockRows.size, radius)
                    when (rowKey) {
                        "nav" -> DeckToggleRowCard(
                            icon = Icons.Rounded.PanToolAlt,
                            title = deckLabel("Blokir Navigasi", "Block Navigation"),
                            subtitle = deckLabel("Tahan gestur & tombol bawah", "Absorb bottom & edge touches"),
                            checked = config.blockNav,
                            shape = shape,
                            onCheckedChange = { onConfigChange(config.copy(blockNav = it)) }
                        )
                        "edge" -> DeckToggleRowCard(
                            icon = Icons.AutoMirrored.Rounded.ViewSidebar,
                            title = deckLabel("Blokir Panel Tepi", "Block Edge Panel"),
                            subtitle = deckLabel("Nonaktifkan panel tepi sistem", "Disable OEM edge panel"),
                            checked = config.blockEdgePanel,
                            shape = shape,
                            onCheckedChange = { onConfigChange(config.copy(blockEdgePanel = it)) }
                        )
                        "three_finger" -> DeckToggleRowCard(
                            icon = Icons.Rounded.Screenshot,
                            title = deckLabel("Screenshot 3 Jari", "3-Finger Screenshot"),
                            subtitle = deckLabel("Cegah tangkap layar tak sengaja", "Prevent accidental captures"),
                            checked = config.blockThreeFingerShot,
                            shape = shape,
                            onCheckedChange = { onConfigChange(config.copy(blockThreeFingerShot = it)) }
                        )
                        "dnd" -> DeckToggleRowCard(
                            icon = Icons.Rounded.DoNotDisturbOn,
                            title = deckLabel("Jangan Ganggu", "Do Not Disturb"),
                            subtitle = deckLabel("Bisukan notifikasi saat main", "Silence notifications in game"),
                            checked = dndEnabled,
                            shape = shape,
                            onCheckedChange = { onToggleDnd() }
                        )
                        "rotation" -> DeckToggleRowCard(
                            icon = Icons.Rounded.ScreenLockRotation,
                            title = deckLabel("Kunci Rotasi", "Rotation Lock"),
                            subtitle = deckLabel("Pertahankan orientasi layar", "Lock current screen orientation"),
                            checked = rotationLocked,
                            shape = shape,
                            onCheckedChange = { onToggleRotationLock() }
                        )
                        "brightness" -> DeckToggleRowCard(
                            icon = Icons.Rounded.BrightnessAuto,
                            title = deckLabel("Kunci Kecerahan", "Brightness Lock"),
                            subtitle = deckLabel("Matikan kecerahan otomatis", "Disable auto brightness"),
                            checked = autoBrightnessLocked,
                            shape = shape,
                            onCheckedChange = { onToggleAutoBrightnessLock() }
                        )
                    }
                }
            }

            DeckSectionLabel(title = deckLabel("Sentuhan", "Touch Tuning"))
            val touchRows = buildList {
                add("anti_touch")
                if (caps.touchSensitivityNode != null) add("sensitivity")
                if (caps.swipeStabilizeNode != null) add("swipe")
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                touchRows.forEachIndexed { idx, rowKey ->
                    val shape = deckGroupedShape(idx, touchRows.size, radius)
                    when (rowKey) {
                        "anti_touch" -> {
                            var edgeVal by remember(config.edgeAntiTouchDp) {
                                mutableFloatStateOf(config.edgeAntiTouchDp.toFloat())
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = shape,
                                color = scheme.surfaceContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.TouchApp,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = deckLabel("Anti-Sentuh Tepi", "Edge Anti-Touch"),
                                            style = deckText(11.5.sp, FontWeight.Bold),
                                            color = scheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = scheme.primaryContainer
                                        ) {
                                            Text(
                                                text = if (edgeVal.roundToInt() == 0) {
                                                    deckLabel("Mati", "Off")
                                                } else {
                                                    "${edgeVal.roundToInt()} dp"
                                                },
                                                style = deckText(9.5.sp, FontWeight.Bold, tnum = true),
                                                color = scheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    DeckExpressiveSlider(
                                        value = edgeVal,
                                        valueRange = 0f..GameLockConfig.MAX_EDGE_ANTI_TOUCH_DP.toFloat(),
                                        hapticDetentStep = 4f,
                                        onValueChange = { raw ->
                                            val next = raw.roundToInt().coerceIn(0, GameLockConfig.MAX_EDGE_ANTI_TOUCH_DP)
                                            edgeVal = next.toFloat()
                                        },
                                        onValueChangeFinished = {
                                            val next = edgeVal.roundToInt().coerceIn(0, GameLockConfig.MAX_EDGE_ANTI_TOUCH_DP)
                                            if (next != config.edgeAntiTouchDp) {
                                                onConfigChange(config.copy(edgeAntiTouchDp = next))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        "sensitivity" -> {
                            var sensVal by remember(config.touchSensitivity) {
                                mutableFloatStateOf((config.touchSensitivity ?: 50).toFloat())
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = shape,
                                color = scheme.surfaceContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Gesture,
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = deckLabel("Sensitivitas Sentuh", "Touch Sensitivity"),
                                            style = deckText(11.5.sp, FontWeight.Bold),
                                            color = scheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(shape = CircleShape, color = scheme.primaryContainer) {
                                            Text(
                                                text = "${sensVal.roundToInt()}%",
                                                style = deckText(9.5.sp, FontWeight.Bold, tnum = true),
                                                color = scheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    DeckExpressiveSlider(
                                        value = sensVal,
                                        valueRange = 0f..100f,
                                        hapticDetentStep = 10f,
                                        onValueChange = { raw ->
                                            val next = raw.roundToInt().coerceIn(0, 100)
                                            sensVal = next.toFloat()
                                        },
                                        onValueChangeFinished = {
                                            val next = sensVal.roundToInt().coerceIn(0, 100)
                                            if (next != config.touchSensitivity) {
                                                onConfigChange(config.copy(touchSensitivity = next))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        "swipe" -> DeckToggleRowCard(
                            icon = Icons.Rounded.Gesture,
                            title = deckLabel("Stabilisasi Geser", "Swipe Stabilization"),
                            subtitle = deckLabel("Haluskan respons drag di game", "Smooth touch drag response"),
                            checked = config.swipeStabilize,
                            shape = shape,
                            onCheckedChange = { onConfigChange(config.copy(swipeStabilize = it)) }
                        )
                    }
                }
            }
            Spacer(Modifier.size(2.dp))
        }
    }
}
