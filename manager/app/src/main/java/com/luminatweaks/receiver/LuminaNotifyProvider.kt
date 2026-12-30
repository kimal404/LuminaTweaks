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

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.util.Log
import org.json.JSONObject

class LuminaNotifyProvider : ContentProvider() {

    companion object {
        private const val TAG = "LuminaNotifyProvider"
        private const val UID_ROOT = 0
        private const val UID_SHELL = 2000
        const val METHOD_DISPATCH = "dispatch"
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != METHOD_DISPATCH) return null
        val callingUid = Binder.getCallingUid()
        if (callingUid != UID_ROOT && callingUid != UID_SHELL) {
            throw SecurityException("Unauthorized notify bridge caller: uid=$callingUid")
        }

        val ctx = context ?: return Bundle().apply { putBoolean("ok", false) }
        val payload = parsePayload(arg, extras)
        val result = LuminaReceiver.dispatchPayload(ctx, payload, source = "provider")
        Log.i(
            TAG,
            "dispatch uid=$callingUid deck=${payload.gameDeckEvent} notif=${payload.notifType} " +
                "posted=${result.notifPosted} toast=${result.toastShown} deckOk=${result.deckTriggered}"
        )
        return Bundle().apply {
            putBoolean("ok", true)
            putBoolean("notif_posted", result.notifPosted)
            putBoolean("toast_shown", result.toastShown)
            putBoolean("deck_triggered", result.deckTriggered)
        }
    }

    private fun parsePayload(arg: String?, extras: Bundle?): LuminaReceiver.NotifyPayload {
        if (!arg.isNullOrBlank()) {
            val parsed = runCatching { JSONObject(arg) }.getOrNull()
            if (parsed != null) {
                return LuminaReceiver.NotifyPayload(
                    gameDeckEvent = parsed.optString("gamedeck_event").ifBlank { null },
                    notifType = parsed.optString("notif_type").ifBlank { null },
                    notifId = if (parsed.has("notif_id")) parsed.optInt("notif_id", 0) else 0,
                    notifyTitle = parsed.optString("notifytitle").ifBlank { null },
                    notifyText = parsed.optString("notifytext").ifBlank { null },
                    targetPkg = parsed.optString("targetpkg").trim(),
                    timeoutMs = parsed.optLong("timeout", 0L),
                    toastText = parsed.optString("toasttext").ifBlank { null },
                    toastMode = parsed.optString("toast_mode"),
                    playedMin = parsed.optInt("played_min", 0),
                    batteryUsed = parsed.optInt("battery_used", -1),
                    peakTempX10 = parsed.optInt("peak_temp_x10", 0)
                )
            }
        }
        return LuminaReceiver.NotifyPayload(
            gameDeckEvent = extras?.getString("gamedeck_event")?.ifBlank { null },
            notifType = extras?.getString("notif_type")?.ifBlank { null },
            notifId = extras?.getInt("notif_id", 0) ?: 0,
            notifyTitle = extras?.getString("notifytitle")?.ifBlank { null },
            notifyText = extras?.getString("notifytext")?.ifBlank { null },
            targetPkg = extras?.getString("targetpkg")?.trim().orEmpty(),
            timeoutMs = extras?.getLong("timeout", 0L) ?: 0L,
            toastText = extras?.getString("toasttext")?.ifBlank { null },
            toastMode = extras?.getString("toast_mode").orEmpty(),
            playedMin = extras?.getInt("played_min", 0) ?: 0,
            batteryUsed = extras?.getInt("battery_used", -1) ?: -1,
            peakTempX10 = extras?.getInt("peak_temp_x10", 0) ?: 0
        )
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
