package com.luminatweaks.data

import android.content.Context
import com.luminatweaks.BuildConfig
import com.luminatweaks.R
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class LocalModuleInfo(
    val version: String,
    val versionCode: Int
)

data class RemoteReleaseInfo(
    val tagName: String,
    val title: String,
    val changelog: String,
    val zipUrl: String,
    val zipName: String,
    val sizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val local: LocalModuleInfo,
        val remote: RemoteReleaseInfo
    ) : UpdateCheckResult()

    data class UpToDate(
        val local: LocalModuleInfo,
        val latestTag: String
    ) : UpdateCheckResult()

    data class Error(val message: String) : UpdateCheckResult()
}

data class FlashResult(
    val success: Boolean,
    val output: String
)

object ModuleUpdateRepository {
    private const val REPO_LATEST_URL = "https://api.github.com/repos/kimal404/LuminaTweaks/releases/latest"
    private const val MODULE_PROP_PATH = "/data/adb/modules/luminatweaks/module.prop"
    private const val TMP_ZIP_PATH = "/data/local/tmp/lumina_update.zip"

    suspend fun readLocalModuleInfo(): LocalModuleInfo = withContext(Dispatchers.IO) {
        val fallbackVersion = "v" + BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V")
        val fallback = LocalModuleInfo(
            version = fallbackVersion,
            versionCode = BuildConfig.VERSION_CODE
        )
        runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "cat $MODULE_PROP_PATH 2>/dev/null"))
            val text = p.inputStream.bufferedReader().use { it.readText() }
            if (!p.waitFor(5, TimeUnit.SECONDS)) p.destroyForcibly()
            if (text.isBlank()) return@runCatching fallback

            var ver = ""
            var code = fallback.versionCode
            text.lineSequence().forEach { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("version=") -> ver = trimmed.substringAfter("=").trim()
                    trimmed.startsWith("versionCode=") -> {
                        code = trimmed.substringAfter("=").trim().toIntOrNull() ?: code
                    }
                }
            }
            if (ver.isEmpty()) fallback else LocalModuleInfo(ver, code)
        }.getOrDefault(fallback)
    }

    suspend fun checkLatestRelease(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val local = readLocalModuleInfo()
        runCatching {
            val conn = (URL(REPO_LATEST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "LuminaTweaks-Manager")
            }
            try {
                val code = conn.responseCode
                if (code == 404) {
                    return@withContext UpdateCheckResult.Error(context.getString(R.string.module_update_err_no_release))
                }
                if (code == 403) {
                    return@withContext UpdateCheckResult.Error(context.getString(R.string.module_update_err_rate_limit))
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Error(context.getString(R.string.module_update_err_http, code))
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name").trim()
                val title = json.optString("name").trim().ifEmpty { tag }
                val changelog = json.optString("body").trim()
                val assets = json.optJSONArray("assets")

                var zipUrl = ""
                var zipName = ""
                var sizeBytes = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val item = assets.optJSONObject(i) ?: continue
                        val name = item.optString("name")
                        if (name.endsWith(".zip", ignoreCase = true)) {
                            zipName = name
                            zipUrl = item.optString("browser_download_url")
                            sizeBytes = item.optLong("size", 0L)
                            break
                        }
                    }
                }

                if (tag.isEmpty() || zipUrl.isEmpty()) {
                    return@withContext UpdateCheckResult.Error(context.getString(R.string.module_update_err_no_zip))
                }

                if (isRemoteNewer(local.version, tag)) {
                    UpdateCheckResult.UpdateAvailable(
                        local = local,
                        remote = RemoteReleaseInfo(
                            tagName = tag,
                            title = title,
                            changelog = changelog,
                            zipUrl = zipUrl,
                            zipName = zipName,
                            sizeBytes = sizeBytes
                        )
                    )
                } else {
                    UpdateCheckResult.UpToDate(local = local, latestTag = tag)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.localizedMessage ?: context.getString(R.string.module_update_err_network))
        }
    }

    suspend fun downloadAndFlash(
        context: Context,
        release: RemoteReleaseInfo,
        onProgress: (Float) -> Unit,
        onFlashing: () -> Unit
    ): FlashResult = withContext(Dispatchers.IO) {
        val cacheZip = File(context.cacheDir, "lumina_update.zip")
        try {
            val conn = (URL(release.zipUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "LuminaTweaks-Manager")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext FlashResult(false, context.getString(R.string.module_update_err_download_http, code))
                }
                val total = conn.contentLengthLong.takeIf { it > 0L } ?: release.sizeBytes
                conn.inputStream.use { input ->
                    cacheZip.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (!cacheZip.exists() || cacheZip.length() <= 0L) {
                return@withContext FlashResult(false, context.getString(R.string.module_update_err_empty_zip))
            }

            onFlashing()

            val srcPath = cacheZip.absolutePath
            val noMgrMsg = context.getString(R.string.module_update_err_no_root_mgr)
            val cmd = """
                cp "$srcPath" "$TMP_ZIP_PATH" && chmod 644 "$TMP_ZIP_PATH" || exit 1
                if [ -x /data/adb/ksud ]; then
                  /data/adb/ksud module install "$TMP_ZIP_PATH"
                elif command -v ksud >/dev/null 2>&1; then
                  ksud module install "$TMP_ZIP_PATH"
                elif [ -x /data/adb/apd ]; then
                  /data/adb/apd module install "$TMP_ZIP_PATH"
                elif command -v apd >/dev/null 2>&1; then
                  apd module install "$TMP_ZIP_PATH"
                elif command -v magisk >/dev/null 2>&1; then
                  magisk --install-module "$TMP_ZIP_PATH"
                else
                  echo "$noMgrMsg"
                  exit 127
                fi
                RC=${'$'}?
                rm -f "$TMP_ZIP_PATH"
                exit ${'$'}RC
            """.trimIndent()

            val p = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val output = p.inputStream.bufferedReader().use { it.readText() }.trim()
            val finished = p.waitFor(180, TimeUnit.SECONDS)
            if (!finished) {
                p.destroyForcibly()
                return@withContext FlashResult(false, context.getString(R.string.module_update_err_timeout))
            }
            FlashResult(p.exitValue() == 0, output)
        } catch (e: Exception) {
            FlashResult(false, e.localizedMessage ?: context.getString(R.string.module_update_err_install_failed))
        } finally {
            runCatching { cacheZip.delete() }
        }
    }

    suspend fun rebootDevice() = withContext(Dispatchers.IO) {
        runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "svc power reboot || reboot"))
            p.waitFor(5, TimeUnit.SECONDS)
        }
    }

    private fun isRemoteNewer(localRaw: String, remoteRaw: String): Boolean {
        val localParts = parseSemver(localRaw)
        val remoteParts = parseSemver(remoteRaw)
        val maxLen = maxOf(localParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val l = localParts.getOrElse(i) { 0 }
            val r = remoteParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun parseSemver(raw: String): List<Int> {
        val core = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return core.split(".").map { it.toIntOrNull() ?: 0 }
    }
}
