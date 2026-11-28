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

package com.luminatweaks.receiver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.luminatweaks.MainActivity
import com.luminatweaks.R
import com.luminatweaks.data.ConfigRepository
import java.lang.ref.WeakReference

class LuminaReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_NOTIFY = "com.luminatweaks.ACTION_NOTIFY"
        private const val CHANNEL_PROFILES = "lumina_profiles"
        private const val CHANNEL_SYSTEM = "lumina_system"
        private const val PROFILE_NOTIFICATION_ID = 1002
        private const val SYSTEM_NOTIFICATION_ID = 1001

        @Volatile
        private var activeToast: WeakReference<Toast>? = null

        fun showToastIfEnabled(context: Context, message: String, longDuration: Boolean = false) {
            if (message.isBlank() || !ConfigRepository.cachedToastEnabled) return
            val appCtx = context.applicationContext
            activeToast?.get()?.cancel()
            val duration = if (longDuration) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            val toast = Toast.makeText(appCtx, message, duration)
            activeToast = WeakReference(toast)
            toast.show()
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_NOTIFY) return

        val targetPkg = intent.getStringExtra("targetpkg")?.trim().orEmpty()
        val resolvedAppName = if (targetPkg.isNotEmpty()) {
            resolveAppLabel(context, targetPkg)
        } else {
            ""
        }

        val toastRaw = intent.getStringExtra("toasttext")
        if (!toastRaw.isNullOrBlank()) {
            val toastMode = intent.getStringExtra("toast_mode").orEmpty()
            val finalToast = when {
                toastMode == "game_mode" && resolvedAppName.isNotEmpty() ->
                    "Game Mode: $resolvedAppName"
                resolvedAppName.isNotEmpty() ->
                    toastRaw.replace("{app}", resolvedAppName)
                else -> toastRaw
            }
            showToastIfEnabled(context, finalToast, longDuration = false)
        }

        val notifyText = intent.getStringExtra("notifytext")
        if (!notifyText.isNullOrBlank()) {
            handleNotification(context, intent, notifyText, resolvedAppName)
        }
    }

    private fun resolveAppLabel(context: Context, pkg: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            pm.getApplicationLabel(info).toString().takeIf { it.isNotBlank() } ?: pkg
        }.getOrDefault(pkg)
    }

    private fun handleNotification(
        context: Context,
        intent: Intent,
        rawText: String,
        resolvedAppName: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val notifType = intent.getStringExtra("notif_type").orEmpty()
        val isProfile = notifType == "profile"
        val channelId = if (isProfile) CHANNEL_PROFILES else CHANNEL_SYSTEM

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelName = if (isProfile) "Lumina Profiles" else "Lumina System"
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        val title = intent.getStringExtra("notifytitle")?.takeIf { it.isNotBlank() }
            ?: "LuminaTweaks"
        val message = if (resolvedAppName.isNotEmpty()) {
            rawText.replace("{app}", resolvedAppName)
        } else {
            rawText
        }

        val defaultId = if (isProfile) PROFILE_NOTIFICATION_ID else SYSTEM_NOTIFICATION_ID
        val notificationId = intent.getIntExtra("notif_id", defaultId)
        val timeoutMs = intent.getLongExtra("timeout", 0L)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentIntent = PendingIntent.getActivity(context, notificationId, launchIntent, pendingFlags)

        val smallIcon = context.applicationInfo.icon.takeIf { it != 0 }
            ?: R.mipmap.ic_launcher

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setOngoing(isProfile)
            .setAutoCancel(!isProfile)

        if (timeoutMs > 0L) {
            builder.setTimeoutAfter(timeoutMs)
        }

        runCatching {
            manager.notify(notificationId, builder.build())
        }
    }
}
