package com.luminatweaks.data

import android.content.Context
import android.net.Uri
import android.os.Build
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class LuminaBackupSnapshot(
    val globalConfigJson: JSONObject?,
    val currentRrId: Int?,
    val currentRrHz: Int?,
    val currentRenderer: String,
    val appProfilesJson: JSONArray?
)

data class LuminaBackupPreview(
    val deviceModel: String,
    val socModel: String,
    val exportedAtMs: Long,
    val hasGlobal: Boolean,
    val hasAppProfiles: Boolean,
    val appProfileCount: Int,
    val isSocMismatch: Boolean,
    val rawRoot: JSONObject
)

sealed interface BackupParseResult {
    data class Valid(val preview: LuminaBackupPreview) : BackupParseResult
    data class Invalid(val reason: String) : BackupParseResult
}

object BackupRepository {
    private const val BACKUP_FORMAT = "lumina_backup"
    private const val SCHEMA_VERSION = 1

    fun currentSocModel(): String {
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        } else {
            null
        }
        return soc ?: Build.HARDWARE.ifBlank { "unknown" }
    }

    private fun currentDeviceLabel(): String {
        val manu = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return if (model.startsWith(manu, ignoreCase = true)) {
            model.ifBlank { "Android" }
        } else {
            "$manu $model".trim().ifBlank { "Android" }
        }
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        includeGlobal: Boolean,
        includeAppProfiles: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        if (!includeGlobal && !includeAppProfiles) return@withContext false
        val snapshot = ConfigRepository.readBackupSnapshot()
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("schema_version", SCHEMA_VERSION)
            put("exported_at_ms", System.currentTimeMillis())
            put("device_model", currentDeviceLabel())
            put("soc_model", currentSocModel())

            if (includeGlobal) {
                val globalObj = JSONObject().apply {
                    put("config", snapshot.globalConfigJson ?: JSONObject())
                    if (snapshot.currentRrId != null) put("current_rr_id", snapshot.currentRrId)
                    if (snapshot.currentRrHz != null) put("current_rr_hz", snapshot.currentRrHz)
                    put("current_renderer", snapshot.currentRenderer)
                }
                put("global_tweaks", globalObj)
            }

            if (includeAppProfiles) {
                put("app_profiles", snapshot.appProfilesJson ?: JSONArray())
            }
        }

        val payload = root.toString(2).toByteArray(StandardCharsets.UTF_8)
        runCatching {
            val stream = runCatching {
                context.contentResolver.openOutputStream(uri, "wt")
            }.getOrNull() ?: context.contentResolver.openOutputStream(uri)
            stream?.use { out ->
                out.write(payload)
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun parseFromUri(
        context: Context,
        uri: Uri
    ): BackupParseResult = withContext(Dispatchers.IO) {
        val rawText = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(StandardCharsets.UTF_8)
            }
        }.getOrNull()

        if (rawText.isNullOrBlank()) {
            return@withContext BackupParseResult.Invalid("File backup kosong atau tidak dapat dibaca")
        }

        val root = runCatching { JSONObject(rawText) }.getOrNull()
            ?: return@withContext BackupParseResult.Invalid("Format file bukan JSON valid")

        val format = root.optString("format", "")
        val version = root.optInt("schema_version", 0)
        if (format != BACKUP_FORMAT || version !in 1..SCHEMA_VERSION) {
            return@withContext BackupParseResult.Invalid("File bukan backup LuminaTweaks yang didukung")
        }

        val globalObj = root.optJSONObject("global_tweaks")
        val appArr = root.optJSONArray("app_profiles")
        val hasGlobal = globalObj != null
        val hasAppProfiles = appArr != null
        if (!hasGlobal && !hasAppProfiles) {
            return@withContext BackupParseResult.Invalid("Tidak ada data konfigurasi di dalam file backup")
        }

        val backupSoc = root.optString("soc_model", "").trim()
        val currentSoc = currentSocModel()
        val mismatch = backupSoc.isNotEmpty() && !backupSoc.equals(currentSoc, ignoreCase = true)

        BackupParseResult.Valid(
            LuminaBackupPreview(
                deviceModel = root.optString("device_model", "Unknown").ifBlank { "Unknown" },
                socModel = backupSoc.ifBlank { "Unknown" },
                exportedAtMs = root.optLong("exported_at_ms", 0L),
                hasGlobal = hasGlobal,
                hasAppProfiles = hasAppProfiles,
                appProfileCount = appArr?.length() ?: 0,
                isSocMismatch = mismatch,
                rawRoot = root
            )
        )
    }

    suspend fun restoreFromPreview(
        preview: LuminaBackupPreview,
        restoreGlobal: Boolean,
        restoreAppProfiles: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        if (!restoreGlobal && !restoreAppProfiles) return@withContext false

        val globalWrapper = if (restoreGlobal) preview.rawRoot.optJSONObject("global_tweaks") else null
        val globalConfig = globalWrapper?.optJSONObject("config")
        val rrId = if (globalWrapper != null && globalWrapper.has("current_rr_id")) {
            globalWrapper.optInt("current_rr_id", -1).takeIf { it >= 0 }
        } else {
            null
        }
        val rrHz = if (globalWrapper != null && globalWrapper.has("current_rr_hz")) {
            globalWrapper.optInt("current_rr_hz", -1).takeIf { it > 0 }
        } else {
            null
        }
        val renderer = if (globalWrapper != null && globalWrapper.has("current_renderer")) {
            globalWrapper.optString("current_renderer", "default")
        } else {
            null
        }
        val appProfiles = if (restoreAppProfiles) preview.rawRoot.optJSONArray("app_profiles") else null

        ConfigRepository.restoreBackupSnapshot(
            globalConfig = globalConfig,
            currentRrId = rrId,
            currentRrHz = rrHz,
            currentRenderer = renderer,
            appProfiles = appProfiles,
            isSocMismatch = preview.isSocMismatch
        )
    }
}
