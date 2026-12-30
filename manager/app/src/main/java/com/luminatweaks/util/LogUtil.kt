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

package com.luminatweaks.util

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import androidx.core.content.FileProvider
import com.luminatweaks.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object LogUtil {

    private fun runSu(cmd: String): Boolean {
        return try {
            val process = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val tail = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            if (tail.length > 1024) {
                                tail.delete(0, tail.length - 512)
                            }
                            tail.append(line).append('\n')
                        }
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }
            if (!process.waitFor(45, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                android.util.Log.e("LogUtil", "dumpDiagnosticLogs timed out: $tail")
                return false
            }
            readerThread.join(1_000L)
            val exit = process.exitValue()
            if (exit != 0) {
                android.util.Log.e("LogUtil", "dumpDiagnosticLogs exit=$exit output=$tail")
            }
            exit == 0
        } catch (e: Exception) {
            android.util.Log.e("LogUtil", "dumpDiagnosticLogs exception", e)
            false
        }
    }

    suspend fun dumpDiagnosticLogs(context: Context, saveToDownloads: Boolean): File? = withContext(Dispatchers.IO) {
        val cacheDir = context.cacheDir
        cacheDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("Lumina_Logs_") && file.name.endsWith(".tar.gz")) {
                file.delete()
            }
        }

        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "Lumina_Logs_$timeStamp.tar.gz"
        val appUid = context.applicationInfo.uid

        val targetPath = if (saveToDownloads) {
            "/storage/emulated/0/Download/$fileName"
        } else {
            "${context.cacheDir.absolutePath}/$fileName"
        }

        val appVersion = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (e: Exception) {
            BuildConfig.VERSION_NAME
        }

        val d = "$"

        val script = """
            TMP_DIR="/data/local/tmp/lumina_logs_tmp"
            rm -rf ${d}TMP_DIR

            mkdir -p ${d}TMP_DIR/luminatweaks
            mkdir -p ${d}TMP_DIR/system

            # 1. Salin langsung berkas asli dari /data/adb/.config/lumina/
            cp -f /data/adb/.config/lumina/*.log* ${d}TMP_DIR/luminatweaks/ 2>/dev/null
            cp -f /data/local/tmp/lumina*.log* ${d}TMP_DIR/ 2>/dev/null
            cp -f /data/adb/.config/lumina/*.json ${d}TMP_DIR/luminatweaks/ 2>/dev/null
            cp -f /data/adb/.config/lumina/*.txt ${d}TMP_DIR/luminatweaks/ 2>/dev/null
            cp -f /data/adb/.config/lumina/*.conf ${d}TMP_DIR/luminatweaks/ 2>/dev/null

            # Salin metadata modul untuk verifikasi instalasi
            cp -f /data/adb/modules/luminatweaks/module.prop ${d}TMP_DIR/luminatweaks/ 2>/dev/null
            cp -f /data/adb/modules/luminatweaks/service.sh ${d}TMP_DIR/luminatweaks/ 2>/dev/null
            cp -f /data/adb/modules/luminatweaks/post-fs-data.sh ${d}TMP_DIR/luminatweaks/ 2>/dev/null

            # 2. Dump identitas perangkat dan status sistem
            INFO_FILE="${d}TMP_DIR/system/device_info.txt"

            MODULE_VER=${d}(grep '^version=' /data/adb/modules/luminatweaks/module.prop 2>/dev/null | cut -d= -f2)
            [ -z "${d}MODULE_VER" ] && MODULE_VER="unknown"

            KERNEL_INFO=${d}(uname -r -m)
            ANDROID_VER=${d}(getprop ro.build.version.release)
            API_LEVEL=${d}(getprop ro.build.version.sdk)
            DEVICE_MODEL=${d}(getprop ro.product.model)
            FINGERPRINT=${d}(getprop ro.build.fingerprint)
            SELINUX_STATUS=${d}(getenforce 2>/dev/null)
            DAEMON_PID=${d}(pidof luminad 2>/dev/null)
            ACTIVE_PROFILE=${d}(getprop sys.lumina.profile 2>/dev/null)
            [ -z "${d}ACTIVE_PROFILE" ] && ACTIVE_PROFILE="Balanced"
            MASTER_CONF=${d}(cat /data/adb/.config/lumina/master.conf 2>/dev/null | tr -d '[:space:]')
            [ -z "${d}MASTER_CONF" ] && MASTER_CONF="(unset)"
            MASTER_PROP=${d}(getprop persist.lumina.master 2>/dev/null)
            [ -z "${d}MASTER_PROP" ] && MASTER_PROP="(unset)"

            echo "================================================================" > "${d}INFO_FILE"
            echo "                     LuminaTweaks Diagnostics                   " >> "${d}INFO_FILE"
            echo "================================================================" >> "${d}INFO_FILE"
            echo "" >> "${d}INFO_FILE"
            echo "  [Device Information]" >> "${d}INFO_FILE"
            echo "    Device Model   : ${d}DEVICE_MODEL" >> "${d}INFO_FILE"
            echo "    Android Ver    : ${d}ANDROID_VER (API ${d}API_LEVEL)" >> "${d}INFO_FILE"
            echo "    Kernel         : ${d}KERNEL_INFO" >> "${d}INFO_FILE"
            echo "    SELinux Status : ${d}SELINUX_STATUS" >> "${d}INFO_FILE"
            echo "    Fingerprint    : ${d}FINGERPRINT" >> "${d}INFO_FILE"
            echo "" >> "${d}INFO_FILE"
            echo "  [Lumina Subsystem]" >> "${d}INFO_FILE"
            echo "    Manager Version: $appVersion" >> "${d}INFO_FILE"
            echo "    Module Version : ${d}MODULE_VER" >> "${d}INFO_FILE"
            echo "    Daemon PID     : ${d}DAEMON_PID" >> "${d}INFO_FILE"
            echo "    Active Profile : ${d}ACTIVE_PROFILE" >> "${d}INFO_FILE"
            echo "    Master Tweaks  : conf=${d}MASTER_CONF prop=${d}MASTER_PROP" >> "${d}INFO_FILE"
            echo "" >> "${d}INFO_FILE"
            echo "  [Active System Properties]" >> "${d}INFO_FILE"
            getprop | grep -iE "lumina|fpsgo|ged" >> "${d}INFO_FILE" 2>/dev/null
            echo "" >> "${d}INFO_FILE"
            echo "  [Display & Brightness Diagnostics]" >> "${d}INFO_FILE"
            echo "    wm size        : ${d}(wm size 2>/dev/null | tr '\n' ' ')" >> "${d}INFO_FILE"
            echo "    wm density     : ${d}(wm density 2>/dev/null | tr '\n' ' ')" >> "${d}INFO_FILE"
            echo "    bright_mode    : ${d}(settings get system screen_brightness_mode 2>/dev/null)" >> "${d}INFO_FILE"
            echo "    bright_int     : ${d}(settings get system screen_brightness 2>/dev/null)" >> "${d}INFO_FILE"
            echo "    bright_float   : ${d}(settings get system screen_brightness_float 2>/dev/null)" >> "${d}INFO_FILE"
            echo "    cmd_brightness : ${d}(cmd display get-brightness 2>/dev/null)" >> "${d}INFO_FILE"
            echo "    media_vol      : ${d}(cmd media_session volume --stream 3 --get 2>/dev/null | tr '\n' ' ')" >> "${d}INFO_FILE"
            echo "    -- dumpsys display --" >> "${d}INFO_FILE"
            timeout 3 dumpsys display 2>/dev/null | grep -E "mDisplayInfo|mCurrentOrientation|mBaseDisplayInfo|mActiveModeId" | head -n 12 >> "${d}INFO_FILE" || true
            echo "" >> "${d}INFO_FILE"
            echo "  [Screen Recorder & Audio Diagnostics]" >> "${d}INFO_FILE"
            echo "    screenrecord   : ${d}(ls -l /system/bin/screenrecord 2>&1)" >> "${d}INFO_FILE"
            echo "    -- screenrecord --help --" >> "${d}INFO_FILE"
            timeout 3 /system/bin/screenrecord --help 2>&1 | head -n 30 >> "${d}INFO_FILE" || true
            echo "    -- dumpsys media_projection --" >> "${d}INFO_FILE"
            timeout 3 dumpsys media_projection 2>/dev/null | head -n 25 >> "${d}INFO_FILE" || true
            echo "    -- audio_flinger summary --" >> "${d}INFO_FILE"
            timeout 3 dumpsys media.audio_flinger 2>/dev/null | grep -iE "Standby|Sample rate|HAL" | head -n 15 >> "${d}INFO_FILE" || true
            echo "    -- Movies/LuminaTweaks --" >> "${d}INFO_FILE"
            ls -lh /storage/emulated/0/Movies/LuminaTweaks 2>/dev/null | tail -n 20 >> "${d}INFO_FILE" || true
            echo "  [Notification & Background Policy]" >> "${d}INFO_FILE"
            echo "    standby_bucket : ${d}(am get-standby-bucket com.luminatweaks 2>/dev/null | tr '\n' ' ')" >> "${d}INFO_FILE"
            echo "    millet_norestr : ${d}(settings get system MILLET_NO_RESTRICT_APP 2>/dev/null | tr '\n' ' ')" >> "${d}INFO_FILE"
            echo "    game_allowlist : ${d}(settings get system com.miui.game.allowlist 2>/dev/null | tr '\n' ' ')" >> "${d}INFO_FILE"
            echo "    -- appops com.luminatweaks --" >> "${d}INFO_FILE"
            timeout 3 cmd appops get com.luminatweaks 2>/dev/null | grep -iE "POST_NOTIFICATION|RUN_IN_BACKGROUND|RUN_ANY_IN_BACKGROUND|START_FOREGROUND|SYSTEM_ALERT_WINDOW|10008|10053|10021|10022|10026" | head -n 20 >> "${d}INFO_FILE" || true
            echo "    -- dumpsys notification (lumina) --" >> "${d}INFO_FILE"
            timeout 3 dumpsys notification --noredact 2>/dev/null | grep -iE -A 2 "com\.luminatweaks|lumina_profile|lumina_startup|lumina_summary" | head -n 30 >> "${d}INFO_FILE" || true
            echo "" >> "${d}INFO_FILE"
            echo "================================================================" >> "${d}INFO_FILE"

            # 3. Ambil logcat, log fitur Lumina, & dmesg terbaru (ukuran tetap ringan)
            timeout 5 logcat -d -t 4000 > ${d}TMP_DIR/system/logcat_recent.txt 2>/dev/null || true
            timeout 5 logcat -d -s LuminaReceiver:V LuminaNotifyProvider:V GameDeckService:V FloatingFpsService:V -v threadtime 2>/dev/null | tail -n 500 > ${d}TMP_DIR/system/lumina_components.log 2>/dev/null || true
            timeout 5 logcat -d -t 4000 -v threadtime 2>/dev/null | grep -iE "LuminaReceiver|LuminaNotifyProvider|GameDeckRecord|GameDeckRecordRoot|LuminaRoot|GameDeckAudio|GameDeckService|FloatingFpsService|MediaCodec|CCodec|ACodec|OMX|MediaRecorder|MediaMuxer|VirtualDisplay|MediaProjection|AudioRecord|AudioPlaybackCapture|SurfaceFlinger|BufferQueue|screenrecord" | tail -n 1500 > ${d}TMP_DIR/system/lumina_features.log 2>/dev/null || true
            dmesg 2>/dev/null | tail -n 300 > ${d}TMP_DIR/system/dmesg_recent.txt 2>/dev/null || true

            # Ambil log root manager terbaru (dibatasi 300 baris terakhir)
            [ -f /data/adb/ksu/log/logcat.log ] && tail -n 300 /data/adb/ksu/log/logcat.log > ${d}TMP_DIR/system/ksu.log 2>/dev/null || true
            [ -f /data/adb/ap/log/logcat.log ] && tail -n 300 /data/adb/ap/log/logcat.log > ${d}TMP_DIR/system/apatch.log 2>/dev/null || true
            [ -f /data/adb/magisk.log ] && tail -n 300 /data/adb/magisk.log > ${d}TMP_DIR/system/magisk.log 2>/dev/null || true

            # 4. Arsipkan ke format tar.gz
            cd /data/local/tmp || exit 1
            tar -czf "$fileName" -C lumina_logs_tmp . || exit 2

            mkdir -p "${d}(dirname "$targetPath")"
            cp -f "$fileName" "$targetPath" || exit 3

            if [ "$saveToDownloads" = "true" ]; then
                chmod 666 "$targetPath" 2>/dev/null || true
            else
                chown $appUid:$appUid "$targetPath" 2>/dev/null || true
                chmod 600 "$targetPath" 2>/dev/null || true
                restorecon "$targetPath" 2>/dev/null || true
            fi

            rm -rf lumina_logs_tmp
            rm -f "$fileName"
        """.trimIndent()

        val success = runSu(script)
        val finalFile = File(targetPath)

        if (success && finalFile.exists() && finalFile.length() > 0L) {
            if (saveToDownloads) {
                MediaScannerConnection.scanFile(context, arrayOf(finalFile.absolutePath), null, null)
            }
            finalFile
        } else {
            null
        }
    }

    fun getShareLogIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gzip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Bagikan Berkas Log")
    }
}
