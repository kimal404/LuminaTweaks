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
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.luminatweaks.MainActivity
import com.luminatweaks.R
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.gamedeck.GameDeckService
import com.luminatweaks.util.DeviceUtil
import java.lang.ref.WeakReference
import java.util.Locale

class LuminaReceiver : BroadcastReceiver() {

    data class NotifyPayload(
        val gameDeckEvent: String? = null,
        val notifType: String? = null,
        val notifId: Int = 0,
        val notifyTitle: String? = null,
        val notifyText: String? = null,
        val targetPkg: String = "",
        val timeoutMs: Long = 0L,
        val toastText: String? = null,
        val toastMode: String = "",
        val playedMin: Int = 0,
        val batteryUsed: Int = -1,
        val peakTempX10: Int = 0
    )

    data class DispatchResult(
        val notifPosted: Boolean,
        val toastShown: Boolean,
        val deckTriggered: Boolean
    )

    companion object {
        private const val TAG = "LuminaReceiver"
        const val ACTION_NOTIFY = "com.luminatweaks.ACTION_NOTIFY"

        private const val LEGACY_CHANNEL_PROFILES = "lumina_profiles"
        private const val LEGACY_CHANNEL_SYSTEM = "lumina_system"
        private const val CHANNEL_PROFILES = "lumina_profiles_v2"
        private const val CHANNEL_SYSTEM = "lumina_system_v2"
        private const val CHANNEL_SUMMARY = "lumina_summary"

        private const val PROFILE_NOTIFICATION_ID = 1002
        private const val SYSTEM_NOTIFICATION_ID = 1001
        private const val SUMMARY_NOTIFICATION_ID = 1005

        private const val OVERLAY_TOAST_SHORT_MS = 2_200L
        private const val OVERLAY_TOAST_LONG_MS = 3_200L

        @Volatile
        private var activeToast: WeakReference<Toast>? = null

        @Volatile
        private var activeOverlayView: View? = null

        @Volatile
        private var activeOverlayWm: WindowManager? = null

        @Volatile
        private var dismissOverlayRunnable: Runnable? = null

        private val mainHandler = Handler(Looper.getMainLooper())

        private fun isToastAllowed(fromDaemon: Boolean): Boolean {
            val prop = DeviceUtil.readSystemProperty("persist.lumina.toast")?.trim()
            if (prop == "0" || prop.equals("false", ignoreCase = true)) return false
            if (prop == "1" || prop.equals("true", ignoreCase = true)) return true
            return fromDaemon || ConfigRepository.cachedToastEnabled
        }

        fun showToastIfEnabled(
            context: Context,
            message: String,
            longDuration: Boolean = false,
            fromDaemon: Boolean = false
        ): Boolean {
            if (message.isBlank() || !isToastAllowed(fromDaemon)) return false
            val appCtx = context.applicationContext
            val durationMs = if (longDuration) OVERLAY_TOAST_LONG_MS else OVERLAY_TOAST_SHORT_MS
            val toastDuration = if (longDuration) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            mainHandler.post {
                val overlayShown = showOverlayPill(appCtx, message, durationMs)
                if (!overlayShown) {
                    runCatching {
                        activeToast?.get()?.cancel()
                        val toast = Toast.makeText(appCtx, message, toastDuration)
                        activeToast = WeakReference(toast)
                        toast.show()
                    }.onFailure { err ->
                        Log.w(TAG, "Fallback Toast failed: ${err.message}")
                    }
                }
            }
            return true
        }

        private fun resolveOverlayWindowContext(appCtx: Context): Pair<Context, WindowManager>? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val dm = appCtx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
                if (display != null) {
                    val pair = runCatching {
                        val displayCtx = appCtx.createDisplayContext(display)
                        val winCtx = displayCtx.createWindowContext(
                            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            null
                        )
                        val wm = winCtx.getSystemService(WindowManager::class.java)
                        if (wm != null) winCtx to wm else null
                    }.getOrNull()
                    if (pair != null) return pair
                }
            }
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return null
            return appCtx to wm
        }

        private fun removeActiveOverlay() {
            dismissOverlayRunnable?.let { mainHandler.removeCallbacks(it) }
            dismissOverlayRunnable = null
            val view = activeOverlayView
            val wm = activeOverlayWm
            activeOverlayView = null
            activeOverlayWm = null
            if (view != null && wm != null) {
                runCatching { wm.removeViewImmediate(view) }
            }
        }

        private fun showOverlayPill(appCtx: Context, message: String, durationMs: Long): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appCtx)) {
                return false
            }
            val (uiCtx, wm) = resolveOverlayWindowContext(appCtx) ?: return false
            val density = uiCtx.resources.displayMetrics.density
            fun dp(v: Float): Int = (v * density + 0.5f).toInt()

            return runCatching {
                removeActiveOverlay()

                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(22f).toFloat()
                    setColor(Color.argb(232, 22, 24, 31))
                    setStroke(dp(1f).coerceAtLeast(1), Color.argb(46, 255, 255, 255))
                }

                val container = LinearLayout(uiCtx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = bg
                    elevation = dp(8f).toFloat()
                    setPadding(dp(14f), dp(9f), dp(16f), dp(9f))
                    alpha = 0f
                }

                val icon = ImageView(uiCtx).apply {
                    setImageResource(R.drawable.ic_lumina_mono)
                    imageTintList = ColorStateList.valueOf(Color.rgb(198, 214, 255))
                    layoutParams = LinearLayout.LayoutParams(dp(16f), dp(16f)).apply {
                        marginEnd = dp(8f)
                    }
                }

                val label = TextView(uiCtx).apply {
                    text = message
                    setTextColor(Color.rgb(244, 246, 252))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    maxWidth = dp(300f)
                }

                container.addView(icon)
                container.addView(label)

                val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = dp(68f)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }

                wm.addView(container, params)
                activeOverlayView = container
                activeOverlayWm = wm
                container.animate().alpha(1f).setDuration(150L).start()

                val dismiss = Runnable {
                    if (activeOverlayView !== container) return@Runnable
                    container.animate()
                        .alpha(0f)
                        .setDuration(200L)
                        .withEndAction {
                            if (activeOverlayView === container) {
                                removeActiveOverlay()
                            } else {
                                runCatching { wm.removeViewImmediate(container) }
                            }
                        }
                        .start()
                }
                dismissOverlayRunnable = dismiss
                mainHandler.postDelayed(dismiss, durationMs)
                true
            }.onFailure { err ->
                Log.w(TAG, "OverlayToast addView failed: ${err.message}")
            }.getOrDefault(false)
        }

        fun dispatchPayload(
            context: Context,
            payload: NotifyPayload,
            source: String = "broadcast"
        ): DispatchResult {
            val appCtx = context.applicationContext
            Log.i(
                TAG,
                "dispatch[$source] gamedeck=${payload.gameDeckEvent} notifType=${payload.notifType} " +
                    "hasToast=${!payload.toastText.isNullOrBlank()}"
            )

            var deckTriggered = false
            when (payload.gameDeckEvent) {
                "start" -> {
                    GameDeckService.onGameStart(appCtx)
                    deckTriggered = true
                }
                "stop" -> {
                    GameDeckService.onGameStop(appCtx)
                    deckTriggered = true
                }
            }

            val resolvedAppName = if (payload.targetPkg.isNotEmpty()) {
                resolveAppLabel(appCtx, payload.targetPkg)
            } else {
                ""
            }

            var toastShown = false
            val toastRaw = payload.toastText
            if (!toastRaw.isNullOrBlank()) {
                val finalToast = when {
                    payload.toastMode == "game_mode" && resolvedAppName.isNotEmpty() ->
                        "Game Mode: $resolvedAppName"
                    resolvedAppName.isNotEmpty() ->
                        toastRaw.replace("{app}", resolvedAppName)
                    else -> toastRaw
                }
                toastShown = showToastIfEnabled(appCtx, finalToast, longDuration = false, fromDaemon = true)
            }

            var notifPosted = false
            if (payload.notifType == "session_summary") {
                notifPosted = handleSessionSummary(appCtx, payload, resolvedAppName) || notifPosted
            }

            val notifyText = payload.notifyText
            if (!notifyText.isNullOrBlank()) {
                notifPosted = handleNotification(appCtx, payload, notifyText, resolvedAppName) || notifPosted
            }

            return DispatchResult(
                notifPosted = notifPosted,
                toastShown = toastShown,
                deckTriggered = deckTriggered
            )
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

        private fun canPostNotifications(context: Context): Boolean {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                Log.w(TAG, "App notifications disabled in system settings")
                return false
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.w(TAG, "POST_NOTIFICATIONS runtime permission not granted")
            }
            return granted
        }

        private fun ensureSilentChannel(
            manager: NotificationManager,
            channelId: String,
            channelName: String,
            legacyIdToDelete: String? = null
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            if (legacyIdToDelete != null) {
                runCatching { manager.deleteNotificationChannel(legacyIdToDelete) }
            }
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        private fun handleSessionSummary(
            context: Context,
            payload: NotifyPayload,
            resolvedAppName: String
        ): Boolean {
            if (!canPostNotifications(context)) return false
            val playedMin = payload.playedMin
            if (playedMin < 1) return false

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false

            ensureSilentChannel(manager, CHANNEL_SUMMARY, "Game Session Summary")

            val title = resolvedAppName.ifBlank { "LuminaTweaks" }
            val durationLabel = if (playedMin >= 60) {
                val hours = playedMin / 60
                val mins = playedMin % 60
                if (mins > 0) "${hours}h ${mins}m" else "${hours}h"
            } else {
                "$playedMin min"
            }

            val parts = mutableListOf("Played $durationLabel")
            if (payload.batteryUsed >= 0) {
                parts.add("Battery used ${payload.batteryUsed}%")
            }
            if (payload.peakTempX10 > 0) {
                val tempC = payload.peakTempX10 / 10.0
                parts.add("Peak ${String.format(Locale.getDefault(), "%.1f", tempC)} °C")
            }
            val summaryText = parts.joinToString(" · ")

            val notificationId = if (payload.notifId != 0) payload.notifId else SUMMARY_NOTIFICATION_ID
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val contentIntent = PendingIntent.getActivity(context, notificationId, launchIntent, pendingFlags)

            val builder = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
                .setSmallIcon(R.drawable.ic_lumina_mono)
                .setContentTitle(title)
                .setContentText(summaryText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(summaryText))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(contentIntent)
                .setSilent(true)
                .setOngoing(false)
                .setAutoCancel(true)

            return runCatching {
                manager.notify(notificationId, builder.build())
                true
            }.onFailure { err ->
                Log.w(TAG, "notify(summary) failed: ${err.message}")
            }.getOrDefault(false)
        }

        private fun handleNotification(
            context: Context,
            payload: NotifyPayload,
            rawText: String,
            resolvedAppName: String
        ): Boolean {
            if (!canPostNotifications(context)) return false

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false

            val notifType = payload.notifType.orEmpty()
            val isProfile = notifType == "profile"
            val channelId = if (isProfile) CHANNEL_PROFILES else CHANNEL_SYSTEM
            val channelName = if (isProfile) "Lumina Profiles" else "Lumina System"
            val legacyId = if (isProfile) LEGACY_CHANNEL_PROFILES else LEGACY_CHANNEL_SYSTEM

            ensureSilentChannel(manager, channelId, channelName, legacyIdToDelete = legacyId)

            val title = payload.notifyTitle?.takeIf { it.isNotBlank() } ?: "LuminaTweaks"
            val message = if (resolvedAppName.isNotEmpty()) {
                rawText.replace("{app}", resolvedAppName)
            } else {
                rawText
            }

            val defaultId = if (isProfile) PROFILE_NOTIFICATION_ID else SYSTEM_NOTIFICATION_ID
            val notificationId = if (payload.notifId != 0) payload.notifId else defaultId
            val timeoutMs = payload.timeoutMs

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val contentIntent = PendingIntent.getActivity(context, notificationId, launchIntent, pendingFlags)

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_lumina_mono)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(contentIntent)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setOngoing(isProfile)
                .setAutoCancel(!isProfile)

            if (timeoutMs > 0L) {
                builder.setTimeoutAfter(timeoutMs)
            }

            return runCatching {
                manager.notify(notificationId, builder.build())
                true
            }.onFailure { err ->
                Log.w(TAG, "notify($notifType) failed: ${err.message}")
            }.getOrDefault(false)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_NOTIFY) return
        val payload = NotifyPayload(
            gameDeckEvent = intent.getStringExtra("gamedeck_event"),
            notifType = intent.getStringExtra("notif_type"),
            notifId = intent.getIntExtra("notif_id", 0),
            notifyTitle = intent.getStringExtra("notifytitle"),
            notifyText = intent.getStringExtra("notifytext"),
            targetPkg = intent.getStringExtra("targetpkg")?.trim().orEmpty(),
            timeoutMs = intent.getLongExtra("timeout", 0L),
            toastText = intent.getStringExtra("toasttext"),
            toastMode = intent.getStringExtra("toast_mode").orEmpty(),
            playedMin = intent.getIntExtra("played_min", 0),
            batteryUsed = intent.getIntExtra("battery_used", -1),
            peakTempX10 = intent.getIntExtra("peak_temp_x10", 0)
        )
        dispatchPayload(context, payload, source = "broadcast")
    }
}
