package com.luminatweaks.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import com.luminatweaks.model.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class DisplayRrMode(val id: Int, val hz: Int)

data class AngleStatus(
    val libraries: Boolean = false,
    val declared: Boolean = false,
    val packageInstalled: Boolean = false,
    val settingsKeys: Boolean = false,
    val usable: Boolean = false,
    val detail: String = "",
    val known: Boolean = false
)

data class DetectedGame(val packageName: String, val label: String)

data class TweaksUiState(
    val isGlobalLiteMode: Boolean = false,
    val isGlobalTextureEnabled: Boolean = false,
    val rrModes: List<DisplayRrMode> = emptyList(),
    val currentRrId: Int? = null,
    val currentRendererId: String = "default",
    val isAutoDnd: Boolean = false,
    val zramSizeGb: Int = 8,
    val zramAlgorithm: String = "zstd",
    val swappiness: Int = 100,
    val isLoaded: Boolean = false,
    val liteCpuFreqLimit: Int = 80,
    val isTweaksDisabled: Boolean = false
)

object ConfigRepository {
    private fun normalizeProfileName(raw: String): String {
        val value = raw.trim()
        return when (value.lowercase()) {
            "performance", "performa", "performance lite", "performance_lite",
            "performance-lite" -> "performance"
            "" -> "default"
            else -> value
        }
    }

    private fun isPerformanceLiteProfile(raw: String): Boolean = when (raw.trim().lowercase()) {
        "performance lite", "performance_lite", "performance-lite" -> true
        else -> false
    }

    private const val CONFIG_DIR = "/data/adb/.config/lumina"
    private const val GLOBAL_CONFIG_PATH = "$CONFIG_DIR/config.json"
    private const val APP_CONFIG_PATH = "$CONFIG_DIR/app_config.json"
    private const val IPC_SOCKET_PRIMARY = "$CONFIG_DIR/lumina.sock"
    private const val IPC_SOCKET_FALLBACK = "/data/local/tmp/lumina_ipc.sock"
    private const val BATCH_SEP = "___LUMINA_SEP___"

    private val GAMELIST_JSON_CANDIDATES = listOf(
        "/data/adb/.config/lumina/gamelist.json",
        "/data/adb/modules/luminatweaks/config/gamelist.json",
        "/data/adb/modules_update/luminatweaks/config/gamelist.json",
        "/data/adb/modules/luminatweaks/gamelist.json",
        "/data/adb/modules_update/luminatweaks/gamelist.json"
    )

    private val GAMELIST_TXT_CANDIDATES = listOf(
        "/data/adb/modules/luminatweaks/config/gamelist.txt",
        "/data/adb/modules_update/luminatweaks/config/gamelist.txt",
        "/data/adb/modules/luminatweaks/gamelist.txt",
        "/data/adb/modules_update/luminatweaks/gamelist.txt",
        "/data/adb/.config/lumina/gamelist.txt",
        "/data/adb/modules/luminatweaks/games.txt",
        "/data/adb/modules_update/luminatweaks/games.txt",
        "/data/adb/.config/lumina/games.txt"
    )

    private val fileMutex = Mutex()

    @Volatile
    var cachedTweaksState: TweaksUiState? = null

    @Volatile
    var cachedApps: List<AppItem>? = null

    @Volatile
    var cachedAppConfigs: Map<String, AppProfileConfig>? = null

    @Volatile
    var defaultGames: Set<String> = emptySet()

    @Volatile
    var disabledGames: Set<String> = emptySet()

    @Volatile
    var customGames: Set<String> = emptySet()

    @Volatile
    var cachedToastEnabled: Boolean = true

    @Volatile
    var cachedProfileNotifEnabled: Boolean = true

    @Volatile
    var cachedStartupNotifEnabled: Boolean = true

    @Volatile
    var cachedBackgroundGraceEnabled: Boolean = false

    @Volatile
    private var cachedAngleStatus: AngleStatus? = null

    private fun runSuCmd(cmd: String, timeoutSeconds: Long = 6): String {
        return try {
            val process = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return ""
            }
            process.inputStream.bufferedReader().use { it.readText() }.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun reloadCommand(): String =
        "(printf 'RELOAD\\n' | nc -w 1 -U $IPC_SOCKET_PRIMARY 2>/dev/null || " +
            "printf 'RELOAD\\n' | toybox nc -w 1 -U $IPC_SOCKET_PRIMARY 2>/dev/null || " +
            "printf 'RELOAD\\n' | nc -w 1 -U $IPC_SOCKET_FALLBACK 2>/dev/null || " +
            "printf 'RELOAD\\n' | toybox nc -w 1 -U $IPC_SOCKET_FALLBACK 2>/dev/null) >/dev/null 2>&1 &"

    private fun writeFileAtomically(
        targetPath: String,
        content: String,
        reloadDaemon: Boolean = false
    ) {
        val encoded = Base64.encodeToString(content.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        val tmpPath = "$targetPath.tmp"

        val notify = if (reloadDaemon) " && ( ${reloadCommand()} )" else ""
        runSuCmd(
            "mkdir -p $CONFIG_DIR && " +
                "printf '%s' '$encoded' | base64 -d > '$tmpPath' && " +
                "mv -f '$tmpPath' '$targetPath'$notify",
            5
        )
    }

    private fun notifyDaemonReload() {
        runSuCmd(reloadCommand(), 3)
    }

    fun killApp(packageName: String) {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isEmpty()) return
        Thread {
            runSuCmd("am force-stop $safePkg", 4)
        }.start()
    }

    private fun ensureDir() {
        runSuCmd("mkdir -p $CONFIG_DIR", 3)
    }

    private fun ensureNotificationDefaults(json: JSONObject) {
        if (!json.has("toast_notifications")) {
            json.put("toast_notifications", true)
        }
        if (!json.has("profile_notifications")) {
            json.put("profile_notifications", true)
        }
        if (!json.has("background_grace")) {
            json.put("background_grace", false)
        }
        json.put("startup_notifications", true)
    }

    private fun updateGlobalConfigInternal(updater: (JSONObject) -> Unit) {
        val currentContent = runSuCmd("cat $GLOBAL_CONFIG_PATH 2>/dev/null", 4)
        val json = try {
            if (currentContent.isNotBlank()) JSONObject(currentContent) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
        updater(json)
        ensureNotificationDefaults(json)
        writeFileAtomically(GLOBAL_CONFIG_PATH, json.toString(), reloadDaemon = true)
    }

    suspend fun reapplyGlobalTweaks() = withContext(Dispatchers.IO) {
        notifyDaemonReload()
    }

    suspend fun getCapabilityReport(): CapabilityReport? = withContext(Dispatchers.IO) {
        CapabilityReport.parse(
            runSuCmd("cat $CONFIG_DIR/capabilities.json 2>/dev/null", 4)
        )
    }

    suspend fun getTweaksState(forceRefresh: Boolean = false): TweaksUiState = withContext(Dispatchers.IO) {
        if (!forceRefresh && cachedTweaksState != null && cachedTweaksState!!.isLoaded) {
            return@withContext cachedTweaksState!!
        }

        val batchScript = listOf(
            "cat $GLOBAL_CONFIG_PATH 2>/dev/null",
            "echo '$BATCH_SEP'",
            "cat $CONFIG_DIR/rr_modes.json 2>/dev/null",
            "echo '$BATCH_SEP'",
            "cat $CONFIG_DIR/current_rr.txt 2>/dev/null",
            "echo '$BATCH_SEP'",
            "ren=\$(cat $CONFIG_DIR/current_renderer.txt 2>/dev/null); [ -z \"\$ren\" ] && ren=\$(getprop persist.lumina.renderer); [ -z \"\$ren\" ] && ren=\$(getprop debug.hwui.renderer); [ -z \"\$ren\" ] && ren=\"default\"; echo \"\$ren\"",
            "echo '$BATCH_SEP'",
            "cat $APP_CONFIG_PATH 2>/dev/null",
            "echo '$BATCH_SEP'",
            "dumpsys activity activities 2>/dev/null | grep -m1 -E 'topResumedActivity|mResumedActivity' | sed -n 's/.*{[^ ]* [^ ]* \\([^ \\/}]*\\)[\\/}].*/\\1/p'",
            "echo '$BATCH_SEP'",
            "mst=\$(cat $CONFIG_DIR/master.conf 2>/dev/null); [ -z \"\$mst\" ] && mst=\$(getprop persist.lumina.master); [ -z \"\$mst\" ] && mst=\"1\"; echo \"\$mst\""
        ).joinToString(" ; ")

        val output = runSuCmd(batchScript, 5)
        val parts = output.split(BATCH_SEP).map { it.trim() }

        val globalJson = if (parts.isNotEmpty() && parts[0].isNotBlank()) {
            try {
                JSONObject(parts[0])
            } catch (_: Exception) {
                null
            }
        } else null

        val isLite = globalJson?.optBoolean("lite_mode_global", false) ?: false
        val rawLiteLimit = when {
            globalJson == null -> 80
            globalJson.has("lite_cpu_freq_limit") -> globalJson.optInt("lite_cpu_freq_limit", 80)
            else -> globalJson.optInt("cpu_freq_limit", 80)
        }
        val liteCpuFreqLimit = normalizeLiteCpuFreqLimit(rawLiteLimit)
        val isAutoDnd = globalJson?.optBoolean("auto_dnd", false) ?: false
        val zramSize = if (globalJson != null && globalJson.has("zram_size_gb")) {
            globalJson.optInt("zram_size_gb", 0)
        } else {
            0
        }
        val zramAlgo = if (globalJson != null && globalJson.has("zram_algorithm")) {
            globalJson.optString("zram_algorithm", "")
        } else {
            ""
        }
        val swappiness = if (globalJson != null && globalJson.has("swappiness")) {
            globalJson.optInt("swappiness", -1)
        } else {
            -1
        }

        globalJson?.let {
            cachedToastEnabled = it.optBoolean("toast_notifications", true)
            cachedProfileNotifEnabled = it.optBoolean("profile_notifications", true)
            cachedBackgroundGraceEnabled = it.optBoolean("background_grace", false)
        }
        cachedStartupNotifEnabled = true

        val rrModes = if (parts.size > 1 && parts[1].isNotBlank()) {
            try {
                val arr = JSONArray(parts[1])
                val list = mutableListOf<DisplayRrMode>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(DisplayRrMode(obj.getInt("id"), obj.getInt("hz")))
                }
                list.sortedBy { it.hz }
            } catch (_: Exception) {
                emptyList()
            }
        } else emptyList()

        val currentRr = if (parts.size > 2) parts[2].toIntOrNull() else null
        val currentRenderer = if (parts.size > 3 && parts[3].isNotBlank()) parts[3] else "default"

        val anglePkgs = mutableSetOf<String>()
        if (parts.size > 4 && parts[4].isNotBlank()) {
            try {
                val arr = JSONArray(parts[4])
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pkg = obj.optString("pkg").trim()
                    if (pkg.isEmpty()) continue
                    val driver = obj.optString("texture_driver", "").trim().lowercase()
                    val legacyEnabled = obj.optBoolean("texture_enabled", false)
                    val lod = if (obj.has("texture_lod")) {
                        obj.optInt("texture_lod", obj.optInt("texture_detail", 0))
                    } else {
                        obj.optInt("texture_detail", 0)
                    }
                    if (driver == "angle" || legacyEnabled || lod > 0) {
                        anglePkgs.add(pkg)
                    }
                }
            } catch (_: Exception) {
                anglePkgs.clear()
            }
        }

        val foregroundPkg = if (parts.size > 5) parts[5].trim() else ""
        val isTextureGlobal = foregroundPkg.isNotEmpty() && anglePkgs.any {
            it.equals(foregroundPkg, ignoreCase = true)
        }

        val masterRaw = if (parts.size > 6) parts[6].trim().lowercase() else "1"
        val isTweaksDisabled = masterRaw == "0" || masterRaw == "false"

        val newState = TweaksUiState(
            isGlobalLiteMode = isLite,
            isGlobalTextureEnabled = isTextureGlobal,
            rrModes = rrModes,
            currentRrId = currentRr,
            currentRendererId = currentRenderer,
            isAutoDnd = isAutoDnd,
            zramSizeGb = zramSize,
            zramAlgorithm = zramAlgo,
            swappiness = swappiness,
            isLoaded = true,
            liteCpuFreqLimit = liteCpuFreqLimit,
            isTweaksDisabled = isTweaksDisabled
        )
        cachedTweaksState = newState
        newState
    }

    suspend fun loadInstalledApps(packageManager: PackageManager, forceRefresh: Boolean = false): List<AppItem> = withContext(Dispatchers.IO) {
        if (!forceRefresh && cachedApps != null) {
            return@withContext cachedApps!!
        }

        val installed = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        val parsedList = installed.map { appInfo ->
            val label = appInfo.loadLabel(packageManager).toString()
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            } else {
                @Suppress("DEPRECATION")
                (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }

            AppItem(
                name = label,
                packageName = appInfo.packageName,
                isSystemApp = isSystem,
                isGame = isGame,
                isEnabled = false
            )
        }
        cachedApps = parsedList
        parsedList
    }

    private fun normalizeLiteCpuFreqLimit(raw: Int): Int {
        if (raw <= 0 || raw >= 100) return 80
        return (((raw + 2) / 5) * 5).coerceIn(40, 95)
    }

    suspend fun setLiteCpuFreqLimit(percent: Int) = withContext(Dispatchers.IO) {
        val normalized = normalizeLiteCpuFreqLimit(percent)
        cachedTweaksState = cachedTweaksState?.copy(liteCpuFreqLimit = normalized)
        fileMutex.withLock {
            updateGlobalConfigInternal {
                it.put("lite_cpu_freq_limit", normalized)
                it.put("cpu_freq_limit", normalized)
            }
        }
    }

    suspend fun setGlobalLiteMode(enabled: Boolean) = withContext(Dispatchers.IO) {
        cachedTweaksState = cachedTweaksState?.copy(isGlobalLiteMode = enabled)
        fileMutex.withLock {
            val propVal = if (enabled) "1" else "0"
            runSuCmd("mkdir -p $CONFIG_DIR && setprop persist.lumina.litemode $propVal && echo '$propVal' > $CONFIG_DIR/lite_mode.conf", 4)
            updateGlobalConfigInternal { it.put("lite_mode_global", enabled) }
        }
    }

    suspend fun setMasterTweaksEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        cachedTweaksState = cachedTweaksState?.copy(isTweaksDisabled = !enabled)
        fileMutex.withLock {
            val propVal = if (enabled) "1" else "0"
            runSuCmd(
                "mkdir -p $CONFIG_DIR && setprop persist.lumina.master $propVal && echo '$propVal' > $CONFIG_DIR/master.conf",
                4
            )
        }
        DaemonManager.reloadConfig()
    }

    suspend fun getToastNotifications(): Boolean = withContext(Dispatchers.IO) {
        val content = runSuCmd("cat $GLOBAL_CONFIG_PATH 2>/dev/null", 4)
        val fromJson = if (content.isNotBlank()) {
            try {
                JSONObject(content).optBoolean("toast_notifications", true)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val resolved = fromJson ?: run {
            val prop = runSuCmd("getprop persist.lumina.toast", 3).trim()
            prop != "0" && !prop.equals("false", ignoreCase = true)
        }
        cachedToastEnabled = resolved
        resolved
    }

    suspend fun setToastNotifications(enabled: Boolean) = withContext(Dispatchers.IO) {
        cachedToastEnabled = enabled
        fileMutex.withLock {
            updateGlobalConfigInternal { it.put("toast_notifications", enabled) }
            val propVal = if (enabled) "1" else "0"
            runSuCmd("setprop persist.lumina.toast $propVal", 4)
        }
        DaemonManager.reloadConfig()
    }

    suspend fun getProfileNotifications(): Boolean = withContext(Dispatchers.IO) {
        val content = runSuCmd("cat $GLOBAL_CONFIG_PATH 2>/dev/null", 4)
        val fromJson = if (content.isNotBlank()) {
            try {
                JSONObject(content).optBoolean("profile_notifications", true)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val resolved = fromJson ?: run {
            val prop = runSuCmd("getprop persist.lumina.profilenotif", 3).trim()
            prop != "0" && !prop.equals("false", ignoreCase = true)
        }
        cachedProfileNotifEnabled = resolved
        resolved
    }

    suspend fun setProfileNotifications(enabled: Boolean) = withContext(Dispatchers.IO) {
        cachedProfileNotifEnabled = enabled
        fileMutex.withLock {
            updateGlobalConfigInternal { it.put("profile_notifications", enabled) }
            val propVal = if (enabled) "1" else "0"
            runSuCmd("setprop persist.lumina.profilenotif $propVal", 4)
        }
        DaemonManager.reloadConfig()
    }

    suspend fun getBackgroundGraceEnabled(): Boolean = withContext(Dispatchers.IO) {
        val content = runSuCmd("cat $GLOBAL_CONFIG_PATH 2>/dev/null", 4)
        val fromJson = if (content.isNotBlank()) {
            try {
                val json = JSONObject(content)
                if (json.has("background_grace")) json.optBoolean("background_grace", false) else null
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val resolved = fromJson ?: run {
            val prop = runSuCmd("getprop persist.lumina.bggrace", 3).trim()
            prop == "1" || prop.equals("true", ignoreCase = true)
        }
        cachedBackgroundGraceEnabled = resolved
        resolved
    }

    suspend fun setBackgroundGraceEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        cachedBackgroundGraceEnabled = enabled
        fileMutex.withLock {
            updateGlobalConfigInternal { it.put("background_grace", enabled) }
            val propVal = if (enabled) "1" else "0"
            runSuCmd("setprop persist.lumina.bggrace $propVal", 4)
        }
        DaemonManager.reloadConfig()
    }

    suspend fun getStartupNotifications(): Boolean = withContext(Dispatchers.IO) {
        cachedStartupNotifEnabled = true
        true
    }

    suspend fun setStartupNotifications(enabled: Boolean) = withContext(Dispatchers.IO) {
        cachedStartupNotifEnabled = true
        fileMutex.withLock {
            updateGlobalConfigInternal { it.put("startup_notifications", true) }
            runSuCmd("setprop persist.lumina.startupnotif 1", 4)
        }
        DaemonManager.reloadConfig()
    }

    suspend fun setAutoDnd(enabled: Boolean) = withContext(Dispatchers.IO) {
        cachedTweaksState = cachedTweaksState?.copy(isAutoDnd = enabled)
        fileMutex.withLock {
            updateGlobalConfigInternal { it.put("auto_dnd", enabled) }
            val propVal = if (enabled) "1" else "0"
            runSuCmd("setprop persist.lumina.autodnd $propVal", 4)
        }
    }

    suspend fun setZramConfig(
        sizeGb: Int? = null,
        algorithm: String? = null,
        swappiness: Int? = null
    ) = withContext(Dispatchers.IO) {
        if (sizeGb == null && algorithm == null && swappiness == null) {
            return@withContext
        }

        val cached = cachedTweaksState
        val resolvedSize = sizeGb ?: cached?.zramSizeGb?.takeIf { it > 0 }
        val resolvedAlgo = algorithm?.takeIf { it.isNotBlank() }
            ?: cached?.zramAlgorithm?.takeIf { it.isNotBlank() }

        if (cached != null) {
            cachedTweaksState = cached.copy(
                zramSizeGb = resolvedSize ?: cached.zramSizeGb,
                zramAlgorithm = resolvedAlgo ?: cached.zramAlgorithm,
                swappiness = swappiness ?: cached.swappiness
            )
        }

        fileMutex.withLock {
            updateGlobalConfigInternal { json ->
                sizeGb?.let { json.put("zram_size_gb", it) }
                algorithm?.takeIf { it.isNotBlank() }?.let { json.put("zram_algorithm", it) }
                swappiness?.let { json.put("swappiness", it) }
                if (sizeGb != null && !json.has("zram_algorithm") && resolvedAlgo != null) {
                    json.put("zram_algorithm", resolvedAlgo)
                }
                if (algorithm != null && !json.has("zram_size_gb") && resolvedSize != null) {
                    json.put("zram_size_gb", resolvedSize)
                }
            }
        }
        DaemonManager.reloadConfig()
    }

    private fun loadAppConfigsInternal(): Map<String, AppProfileConfig> {
        val content = runSuCmd("cat $APP_CONFIG_PATH 2>/dev/null", 4)
        if (content.isBlank()) return emptyMap()

        val result = mutableMapOf<String, AppProfileConfig>()
        try {
            val arr = JSONArray(content)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val pkg = obj.optString("pkg")
                if (pkg.isNotEmpty()) {
                    val rawDetail = obj.optInt("texture_detail", 0).coerceIn(0, 4)
                    val resolvedLod = (if (obj.has("texture_lod")) obj.optInt("texture_lod", rawDetail) else rawDetail).coerceIn(0, 4)

                    val rawDriver = obj.optString("texture_driver", "").trim().lowercase()
                    val legacyEnabled = obj.optBoolean("texture_enabled", false)
                    val resolvedDriver = when {
                        rawDriver == "angle" || rawDriver == "native" -> rawDriver
                        legacyEnabled || resolvedLod > 0 -> "angle"
                        else -> "native"
                    }
                    val resolvedTextureEnabled = resolvedDriver == "angle" || legacyEnabled
                    val rawProfile = obj.optString("profile", "default")
                    val rawLite = obj.optString("lite_mode", "default")
                    val resolvedLite = if (isPerformanceLiteProfile(rawProfile) && rawLite == "default") {
                        "on"
                    } else {
                        rawLite
                    }

                    result[pkg] = AppProfileConfig(
                        pkg = pkg,
                        saklarUtama = obj.optBoolean("saklar_utama", false),
                        disabled = obj.optBoolean("disabled", false),
                        custom = if (obj.has("custom")) {
                            obj.optBoolean("custom", false)
                        } else {
                            obj.optBoolean("saklar_utama", false)
                        },
                        liteMode = resolvedLite,
                        refreshRate = obj.optString("refresh_rate", "default"),
                        dnd = obj.optString("dnd", "default"),
                        chargeHold = obj.optString("charge_hold", "default"),
                        textureDriver = resolvedDriver,
                        textureLod = resolvedLod,
                        textureEnabled = resolvedTextureEnabled,
                        textureDetail = resolvedLod,
                        pixelSharp = obj.optBoolean("pixel_sharp", false),
                        hardDistance = obj.optBoolean("hard_distance", false),
                        benchmark = obj.optBoolean("benchmark", false)
                    )
                }
            }
        } catch (_: Exception) {}
        return result
    }

    suspend fun getAppConfigs(forceRefresh: Boolean = false): Map<String, AppProfileConfig> = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            if (!forceRefresh && cachedAppConfigs != null) {
                return@withLock cachedAppConfigs!!
            }
            val loaded = loadAppConfigsInternal()
            cachedAppConfigs = loaded
            refreshGameSets(loaded)
            loaded
        }
    }

    private fun persistAppConfigsInternal(configs: Map<String, AppProfileConfig>) {
        val arr = JSONArray()
        for (item in configs.values) {
            val normalizedLod = (if (item.textureLod > 0) item.textureLod else item.textureDetail).coerceIn(0, 4)
            val normalizedDriver = when {
                item.textureDriver.equals("angle", ignoreCase = true) -> "angle"
                item.textureDriver.equals("native", ignoreCase = true) -> "native"
                item.textureEnabled || normalizedLod > 0 -> "angle"
                else -> "native"
            }
            val normalizedEnabled = normalizedDriver == "angle" || item.textureEnabled

            val obj = JSONObject().apply {
                put("pkg", item.pkg)
                put("saklar_utama", item.saklarUtama)
                put("disabled", item.disabled)
                put("custom", item.custom)
                put("lite_mode", item.liteMode)
                put("refresh_rate", item.refreshRate)
                put("dnd", item.dnd)
                put("charge_hold", item.chargeHold)
                put("texture_driver", normalizedDriver)
                put("texture_lod", normalizedLod)
                put("texture_enabled", normalizedEnabled)
                put("texture_detail", normalizedLod)
                put("pixel_sharp", item.pixelSharp)
                put("hard_distance", item.hardDistance)
                put("benchmark", item.benchmark)
            }
            arr.put(obj)
        }
        writeFileAtomically(APP_CONFIG_PATH, arr.toString())

        val globalContent = runSuCmd("cat $GLOBAL_CONFIG_PATH 2>/dev/null", 4)
        val globalJson = try {
            if (globalContent.isNotBlank()) JSONObject(globalContent) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
        val disabledSet = JSONArray()
        configs.values.filter { it.disabled }.forEach { disabledSet.put(it.pkg) }
        globalJson.put("disabled_games", disabledSet)
        ensureNotificationDefaults(globalJson)
        writeFileAtomically(GLOBAL_CONFIG_PATH, globalJson.toString(), reloadDaemon = true)
    }

    suspend fun saveAppConfig(profile: AppProfileConfig) = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val normalizedLod = (if (profile.textureLod > 0) profile.textureLod else profile.textureDetail).coerceIn(0, 4)
            val normalizedDriver = when {
                profile.textureDriver.equals("angle", ignoreCase = true) -> "angle"
                profile.textureDriver.equals("native", ignoreCase = true) -> "native"
                profile.textureEnabled || normalizedLod > 0 -> "angle"
                else -> "native"
            }
            val resolvedLite = profile.liteMode
            val normalizedProfile = profile.copy(
                liteMode = resolvedLite,
                textureDriver = normalizedDriver,
                textureLod = normalizedLod,
                textureEnabled = normalizedDriver == "angle" || profile.textureEnabled,
                textureDetail = normalizedLod
            )

            val currentConfigs = (cachedAppConfigs ?: loadAppConfigsInternal()).toMutableMap()
            currentConfigs[normalizedProfile.pkg] = normalizedProfile
            cachedAppConfigs = currentConfigs
            refreshGameSets(currentConfigs)
            persistAppConfigsInternal(currentConfigs)
            cachedTweaksState = cachedTweaksState?.copy(isLoaded = false)
        }
    }

    private fun readFirstExisting(paths: List<String>): String {
        if (paths.isEmpty()) return ""
        val args = paths.joinToString(" ")
        val script = "for f in $args; do if [ -f \"\$f\" ]; then cat \"\$f\" 2>/dev/null; break; fi; done"
        return runSuCmd(script, 4)
    }

    private data class GameListMeta(
        val liteMode: String = "default",
        val dnd: String = "default"
    )

    private fun normalizeOption(value: String?): String = when (value?.trim()?.lowercase()) {
        "on", "true", "1" -> "on"
        "off", "false", "0" -> "off"
        else -> "default"
    }

    private fun loadGameWhitelist(): Map<String, GameListMeta> {
        val jsonContent = readFirstExisting(GAMELIST_JSON_CANDIDATES)
        if (jsonContent.isNotBlank()) {
            try {
                val obj = JSONObject(jsonContent)
                val keys = obj.keys()
                val map = mutableMapOf<String, GameListMeta>()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val pkg = key.substringBefore(':').trim()
                    if (pkg.isEmpty()) continue
                    val item = obj.optJSONObject(key)
                    val liteRaw = item?.optString("lite_mode")?.takeIf { it.isNotBlank() }
                        ?: item?.optString("liteMode")
                    map[pkg] = GameListMeta(
                        liteMode = normalizeOption(liteRaw),
                        dnd = normalizeOption(item?.optString("dnd"))
                    )
                }
                if (map.isNotEmpty()) {
                    defaultGames = map.keys.toSet()
                    return map
                }
            } catch (_: Exception) {}
        }

        val output = readFirstExisting(GAMELIST_TXT_CANDIDATES)
        if (output.isBlank()) return emptyMap()

        val map = mutableMapOf<String, GameListMeta>()
        output.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .map { it.substringBefore(' ').trim().substringBefore(':').trim() }
            .filter { it.isNotEmpty() }
            .forEach { map[it] = GameListMeta() }
        defaultGames = map.keys.toSet()
        return map
    }

    suspend fun syncInstalledGameWhitelist(installedPackages: Collection<String>): Map<String, AppProfileConfig> =
        withContext(Dispatchers.IO) {
            fileMutex.withLock {
                val whitelist = loadGameWhitelist()
                val targets = whitelist.keys.intersect(installedPackages.toSet())
                val currentConfigs = (cachedAppConfigs ?: loadAppConfigsInternal()).toMutableMap()

                if (targets.isEmpty()) {
                    cachedAppConfigs = currentConfigs
                    refreshGameSets(currentConfigs)
                    return@withLock currentConfigs
                }

                var changed = false
                for (pkg in targets) {
                    val existing = currentConfigs[pkg]
                    if (existing == null) {
                        val meta = whitelist[pkg] ?: GameListMeta()
                        currentConfigs[pkg] = AppProfileConfig(
                            pkg = pkg,
                            saklarUtama = true,
                            disabled = false,
                            custom = false,
                            liteMode = meta.liteMode,
                            dnd = meta.dnd
                        )
                        changed = true
                    } else if (!existing.disabled) {
                        val normalized = existing.copy(
                            saklarUtama = true,
                            custom = if (whitelist.containsKey(pkg)) false else existing.custom
                        )
                        if (normalized != existing) {
                            currentConfigs[pkg] = normalized
                            changed = true
                        }
                    }
                }

                if (changed) {
                    persistAppConfigsInternal(currentConfigs)
                }
                cachedAppConfigs = currentConfigs
                refreshGameSets(currentConfigs)
                currentConfigs
            }
        }

    suspend fun detectInstalledGames(packageManager: PackageManager): List<DetectedGame> =
        withContext(Dispatchers.IO) {
            val whitelist = fileMutex.withLock { loadGameWhitelist() }

            val installed = runCatching {
                packageManager.getInstalledPackages(0)
            }.getOrElse { emptyList() }

            installed.asSequence()
                .filter { info ->
                    val appInfo = info.applicationInfo
                    val isAndroidGame = if (appInfo == null) {
                        false
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        appInfo.category == ApplicationInfo.CATEGORY_GAME
                    } else {
                        @Suppress("DEPRECATION")
                        (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    }
                    whitelist.containsKey(info.packageName) || isAndroidGame
                }
                .map { info ->
                    val label = runCatching {
                        info.applicationInfo?.loadLabel(packageManager)?.toString()
                    }.getOrNull()
                    DetectedGame(
                        packageName = info.packageName,
                        label = label?.takeIf { it.isNotBlank() } ?: info.packageName
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
                .toList()
        }

    private fun refreshGameSets(configs: Map<String, AppProfileConfig>) {
        disabledGames = configs.values.filter { it.disabled }.map { it.pkg }.toSet()
        customGames = configs.values.filter { it.custom && !it.disabled }.map { it.pkg }.toSet()
    }

    fun isAppActive(pkg: String): Boolean {
        val isDefault = defaultGames.contains(pkg)
        val isCustom = customGames.contains(pkg)
        return !disabledGames.contains(pkg) && (isDefault || isCustom)
    }

    suspend fun getRefreshRateModes(): List<DisplayRrMode> = withContext(Dispatchers.IO) {
        cachedTweaksState?.let {
            if (it.rrModes.isNotEmpty()) return@withContext it.rrModes
        }
        val content = runSuCmd("cat $CONFIG_DIR/rr_modes.json 2>/dev/null", 4)
        if (content.isBlank()) return@withContext emptyList()
        val list = mutableListOf<DisplayRrMode>()
        try {
            val arr = JSONArray(content)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(DisplayRrMode(obj.getInt("id"), obj.getInt("hz")))
            }
        } catch (_: Exception) {}
        list.sortedBy { it.hz }
    }

    suspend fun getCurrentRefreshRateId(): Int? = withContext(Dispatchers.IO) {
        cachedTweaksState?.let { return@withContext it.currentRrId }
        val content = runSuCmd("cat $CONFIG_DIR/current_rr.txt 2>/dev/null", 3).trim()
        content.toIntOrNull()
    }

    suspend fun applyRefreshRateMode(id: Int?) = withContext(Dispatchers.IO) {
        if (id == null) {
            runSuCmd("/system/bin/service call SurfaceFlinger 1035 i32 -1", 3)
        } else {
            runSuCmd("/system/bin/service call SurfaceFlinger 1035 i32 $id", 4)
        }
    }

    suspend fun setRefreshRate(id: Int?) = withContext(Dispatchers.IO) {
        cachedTweaksState = cachedTweaksState?.copy(currentRrId = id)
        ensureDir()
        if (id != null) {
            runSuCmd(
                "echo $id > $CONFIG_DIR/current_rr.txt && " +
                    "/system/bin/service call SurfaceFlinger 1035 i32 $id",
                4
            )
        } else {
            runSuCmd("rm -f $CONFIG_DIR/current_rr.txt", 3)
        }
        notifyDaemonReload()
    }

    suspend fun setRenderer(id: String) = withContext(Dispatchers.IO) {
        val normalized = when (id.trim().lowercase()) {
            "skiavk", "skiavkthreaded", "vulkan", "vk" -> "skiavk"
            "skiagl", "skiaglthreaded", "opengl", "openglthreaded", "gles" -> "skiagl"
            else -> "default"
        }
        cachedTweaksState = cachedTweaksState?.copy(currentRendererId = normalized)
        ensureDir()
        val cmds = mutableListOf<String>()
        cmds.add("echo '$normalized' > $CONFIG_DIR/current_renderer.txt")
        cmds.add("setprop persist.lumina.renderer '$normalized'")
        cmds.add("setprop debug.hwui.render_thread ''")
        cmds.add("setprop debug.skia.threaded_mode ''")
        cmds.add("resetprop --delete ro.hwui.use_vulkan 2>/dev/null || resetprop ro.hwui.use_vulkan ''")

        when (normalized) {
            "skiavk" -> {
                cmds.add("setprop debug.hwui.renderer 'skiavk'")
                cmds.add("setprop debug.renderengine.backend 'vulkan'")
            }
            "skiagl" -> {
                cmds.add("setprop debug.hwui.renderer 'skiagl'")
                cmds.add("setprop debug.renderengine.backend 'gles'")
            }
            else -> {
                cmds.add("setprop debug.hwui.renderer ''")
                cmds.add("setprop debug.renderengine.backend ''")
            }
        }
        runSuCmd(cmds.joinToString(" && "), 5)
        notifyDaemonReload()
    }

    suspend fun getAngleStatus(@Suppress("UNUSED_PARAMETER") context: Context): AngleStatus = withContext(Dispatchers.IO) {
        cachedAngleStatus?.let { return@withContext it }

        val raw = runCatching { runSuCmd("cat $CONFIG_DIR/angle_status.json 2>/dev/null", 3) }.getOrNull()
        if (raw.isNullOrBlank()) {
            return@withContext AngleStatus(known = false)
        }

        val parsed = runCatching {
            val obj = JSONObject(raw)
            AngleStatus(
                libraries = obj.optBoolean("libraries", false),
                declared = obj.optBoolean("declared", false),
                packageInstalled = obj.optBoolean("package", false),
                settingsKeys = obj.optBoolean("settingsKeys", false),
                usable = obj.optBoolean("usable", false),
                detail = obj.optString("detail", ""),
                known = true
            )
        }.getOrNull() ?: return@withContext AngleStatus(known = false)

        cachedAngleStatus = parsed
        parsed
    }

    suspend fun readBackupSnapshot(): LuminaBackupSnapshot = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val batchScript = listOf(
                "cat $GLOBAL_CONFIG_PATH 2>/dev/null",
                "echo '$BATCH_SEP'",
                "cat $CONFIG_DIR/rr_modes.json 2>/dev/null",
                "echo '$BATCH_SEP'",
                "cat $CONFIG_DIR/current_rr.txt 2>/dev/null",
                "echo '$BATCH_SEP'",
                "ren=\$(cat $CONFIG_DIR/current_renderer.txt 2>/dev/null); [ -z \"\$ren\" ] && ren=\$(getprop persist.lumina.renderer); [ -z \"\$ren\" ] && ren=\$(getprop debug.hwui.renderer); [ -z \"\$ren\" ] && ren=\"default\"; echo \"\$ren\"",
                "echo '$BATCH_SEP'",
                "cat $APP_CONFIG_PATH 2>/dev/null"
            ).joinToString(" ; ")

            val output = runSuCmd(batchScript, 6)
            val parts = output.split(BATCH_SEP).map { it.trim() }

            val globalObj = parts.getOrNull(0)?.takeIf { it.isNotBlank() }?.let {
                runCatching { JSONObject(it) }.getOrNull()
            }
            val rrModes = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            add(DisplayRrMode(obj.getInt("id"), obj.getInt("hz")))
                        }
                    }
                }.getOrDefault(emptyList())
            } ?: emptyList()

            val currentRrId = parts.getOrNull(2)?.toIntOrNull()
            val currentRrHz = currentRrId?.let { id -> rrModes.firstOrNull { it.id == id }?.hz }
            val currentRenderer = parts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "default"
            val appArr = parts.getOrNull(4)?.takeIf { it.isNotBlank() }?.let {
                runCatching { JSONArray(it) }.getOrNull()
            }

            LuminaBackupSnapshot(
                globalConfigJson = globalObj,
                currentRrId = currentRrId,
                currentRrHz = currentRrHz,
                currentRenderer = currentRenderer,
                appProfilesJson = appArr
            )
        }
    }

    suspend fun restoreBackupSnapshot(
        globalConfig: JSONObject?,
        currentRrId: Int?,
        currentRrHz: Int?,
        currentRenderer: String?,
        appProfiles: JSONArray?,
        isSocMismatch: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            fileMutex.withLock {
                ensureDir()

                var restoredAppMap: Map<String, AppProfileConfig>? = null
                if (appProfiles != null) {
                    val parsed = mutableMapOf<String, AppProfileConfig>()
                    for (i in 0 until appProfiles.length()) {
                        val obj = appProfiles.optJSONObject(i) ?: continue
                        val pkg = obj.optString("pkg").trim()
                        if (pkg.isEmpty()) continue
                        val rawDetail = obj.optInt("texture_detail", 0).coerceIn(0, 4)
                        val resolvedLod = (if (obj.has("texture_lod")) obj.optInt("texture_lod", rawDetail) else rawDetail).coerceIn(0, 4)
                        val rawDriver = obj.optString("texture_driver", "").trim().lowercase()
                        val legacyEnabled = obj.optBoolean("texture_enabled", false)
                        val resolvedDriver = when {
                            rawDriver == "angle" || rawDriver == "native" -> rawDriver
                            legacyEnabled || resolvedLod > 0 -> "angle"
                            else -> "native"
                        }
                        val rawProfile = obj.optString("profile", "default")
                        val rawLite = obj.optString("lite_mode", "default")
                        val resolvedLite = if (isPerformanceLiteProfile(rawProfile) && rawLite == "default") "on" else rawLite

                        parsed[pkg] = AppProfileConfig(
                            pkg = pkg,
                            saklarUtama = obj.optBoolean("saklar_utama", false),
                            disabled = obj.optBoolean("disabled", false),
                            custom = if (obj.has("custom")) obj.optBoolean("custom", false) else obj.optBoolean("saklar_utama", false),
                            liteMode = resolvedLite,
                            refreshRate = obj.optString("refresh_rate", "default"),
                            dnd = obj.optString("dnd", "default"),
                        chargeHold = obj.optString("charge_hold", "default"),
                            textureDriver = resolvedDriver,
                            textureLod = resolvedLod,
                            textureEnabled = resolvedDriver == "angle" || legacyEnabled,
                            textureDetail = resolvedLod,
                            pixelSharp = obj.optBoolean("pixel_sharp", false),
                            hardDistance = obj.optBoolean("hard_distance", false),
                            benchmark = obj.optBoolean("benchmark", false)
                        )
                    }
                    restoredAppMap = parsed

                    val normalizedArr = JSONArray()
                    for (item in parsed.values) {
                        normalizedArr.put(
                            JSONObject().apply {
                                put("pkg", item.pkg)
                                put("saklar_utama", item.saklarUtama)
                                put("disabled", item.disabled)
                                put("custom", item.custom)
                                put("lite_mode", item.liteMode)
                                put("refresh_rate", item.refreshRate)
                                put("dnd", item.dnd)
                                put("texture_driver", item.textureDriver)
                                put("texture_lod", item.textureLod)
                                put("texture_enabled", item.textureEnabled)
                                put("texture_detail", item.textureLod)
                                put("pixel_sharp", item.pixelSharp)
                                put("hard_distance", item.hardDistance)
                                put("benchmark", item.benchmark)
                            }
                        )
                    }
                    writeFileAtomically(APP_CONFIG_PATH, normalizedArr.toString(), reloadDaemon = false)
                    cachedAppConfigs = parsed
                    refreshGameSets(parsed)
                }

                if (globalConfig != null) {
                    val existingGlobal = runSuCmd("cat $GLOBAL_CONFIG_PATH 2>/dev/null", 4)
                        .takeIf { it.isNotBlank() }
                        ?.let { runCatching { JSONObject(it) }.getOrNull() }
                    val merged = JSONObject(globalConfig.toString())

                    if (restoredAppMap != null) {
                        val disabledArr = JSONArray()
                        restoredAppMap.values.filter { it.disabled }.forEach { disabledArr.put(it.pkg) }
                        merged.put("disabled_games", disabledArr)
                    } else if (existingGlobal != null && existingGlobal.has("disabled_games")) {
                        merged.put("disabled_games", existingGlobal.optJSONArray("disabled_games") ?: JSONArray())
                    }

                    ensureNotificationDefaults(merged)
                    writeFileAtomically(GLOBAL_CONFIG_PATH, merged.toString(), reloadDaemon = false)

                    val liteProp = if (merged.optBoolean("lite_mode_global", false)) "1" else "0"
                    val dndProp = if (merged.optBoolean("auto_dnd", false)) "1" else "0"
                    val toastProp = if (merged.optBoolean("toast_notifications", true)) "1" else "0"
                    val profNotifProp = if (merged.optBoolean("profile_notifications", true)) "1" else "0"
                    val bgGraceProp = if (merged.optBoolean("background_grace", false)) "1" else "0"
                    cachedToastEnabled = merged.optBoolean("toast_notifications", true)
                    cachedProfileNotifEnabled = merged.optBoolean("profile_notifications", true)
                    cachedBackgroundGraceEnabled = merged.optBoolean("background_grace", false)

                    runSuCmd(
                        "setprop persist.lumina.litemode $liteProp && " +
                            "echo '$liteProp' > $CONFIG_DIR/lite_mode.conf && " +
                            "setprop persist.lumina.autodnd $dndProp && " +
                            "setprop persist.lumina.toast $toastProp && " +
                            "setprop persist.lumina.profilenotif $profNotifProp && " +
                            "setprop persist.lumina.bggrace $bgGraceProp && " +
                            "setprop persist.lumina.startupnotif 1",
                        5
                    )

                    if (currentRenderer != null) {
                        val normRen = when (currentRenderer.trim().lowercase()) {
                            "skiavk", "skiavkthreaded", "vulkan", "vk" -> "skiavk"
                            "skiagl", "skiaglthreaded", "opengl", "openglthreaded", "gles" -> "skiagl"
                            else -> "default"
                        }
                        val renCmds = mutableListOf(
                            "echo '$normRen' > $CONFIG_DIR/current_renderer.txt",
                            "setprop persist.lumina.renderer '$normRen'",
                            "setprop debug.hwui.render_thread ''",
                            "setprop debug.skia.threaded_mode ''",
                            "resetprop --delete ro.hwui.use_vulkan 2>/dev/null || resetprop ro.hwui.use_vulkan ''"
                        )
                        when (normRen) {
                            "skiavk" -> {
                                renCmds.add("setprop debug.hwui.renderer 'skiavk'")
                                renCmds.add("setprop debug.renderengine.backend 'vulkan'")
                            }
                            "skiagl" -> {
                                renCmds.add("setprop debug.hwui.renderer 'skiagl'")
                                renCmds.add("setprop debug.renderengine.backend 'gles'")
                            }
                            else -> {
                                renCmds.add("setprop debug.hwui.renderer ''")
                                renCmds.add("setprop debug.renderengine.backend ''")
                            }
                        }
                        runSuCmd(renCmds.joinToString(" && "), 5)
                    }

                    val rrContent = runSuCmd("cat $CONFIG_DIR/rr_modes.json 2>/dev/null", 4)
                    val availableModes = if (rrContent.isNotBlank()) {
                        runCatching {
                            val arr = JSONArray(rrContent)
                            buildList {
                                for (i in 0 until arr.length()) {
                                    val obj = arr.optJSONObject(i) ?: continue
                                    add(DisplayRrMode(obj.getInt("id"), obj.getInt("hz")))
                                }
                            }
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }

                    val matchedMode = when {
                        currentRrHz != null && currentRrHz > 0 ->
                            availableModes.firstOrNull { it.hz == currentRrHz }
                        !isSocMismatch && currentRrId != null ->
                            availableModes.firstOrNull { it.id == currentRrId }
                        else -> null
                    }

                    if (matchedMode != null) {
                        runSuCmd(
                            "echo ${matchedMode.id} > $CONFIG_DIR/current_rr.txt && " +
                                "/system/bin/service call SurfaceFlinger 1035 i32 ${matchedMode.id}",
                            4
                        )
                    } else if (currentRrId == null && currentRrHz == null && !isSocMismatch) {
                        runSuCmd("rm -f $CONFIG_DIR/current_rr.txt", 3)
                    }
                } else if (restoredAppMap != null) {
                    val globalContent = runSuCmd("cat $GLOBAL_CONFIG_PATH 2>/dev/null", 4)
                    val globalJson = runCatching {
                        if (globalContent.isNotBlank()) JSONObject(globalContent) else JSONObject()
                    }.getOrElse { JSONObject() }
                    val disabledArr = JSONArray()
                    restoredAppMap.values.filter { it.disabled }.forEach { disabledArr.put(it.pkg) }
                    globalJson.put("disabled_games", disabledArr)
                    ensureNotificationDefaults(globalJson)
                    writeFileAtomically(GLOBAL_CONFIG_PATH, globalJson.toString(), reloadDaemon = false)
                }

                cachedTweaksState = null
                notifyDaemonReload()
            }
            DaemonManager.reloadConfig()
            true
        }.getOrDefault(false)
    }
}
