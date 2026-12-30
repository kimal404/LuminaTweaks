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

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object AppLocaleHelper {
    private const val PREFS_NAME = "settings"
    private const val KEY_APP_LANGUAGE = "app_language"

    fun normalizeTag(raw: String?): String? {
        val lang = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
        return when {
            lang.startsWith("in") || lang.startsWith("id") -> "id"
            lang.startsWith("en") -> "en"
            else -> null
        }
    }

    fun getSavedLanguage(context: Context): String? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_APP_LANGUAGE, null)
        return normalizeTag(raw)
    }

    fun getEffectiveLanguage(context: Context): String {
        getSavedLanguage(context)?.let { return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
            if (locales != null && !locales.isEmpty) {
                normalizeTag(locales[0].language)?.let { return it }
            }
        }
        val configLang = context.resources.configuration.locales.takeIf { !it.isEmpty }?.get(0)?.language
        return normalizeTag(configLang ?: Locale.getDefault().language) ?: "en"
    }

    fun applyAndSaveLanguage(context: Context, languageTag: String) {
        val normalized = normalizeTag(languageTag) ?: "en"
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANGUAGE, normalized)
            .commit()

        val locale = Locale.forLanguageTag(normalized)
        Locale.setDefault(locale)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.forLanguageTags(normalized)
        } else {
            val config = context.resources.configuration
            config.setLocale(locale)
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
        }
    }

    fun wrapContext(base: Context): Context {
        val saved = getSavedLanguage(base) ?: return base
        val locale = Locale.forLanguageTag(saved)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    fun syncSystemLocaleManager(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val saved = getSavedLanguage(context) ?: return
        val lm = context.getSystemService(LocaleManager::class.java) ?: return
        val current = lm.applicationLocales
        val currentNorm = if (!current.isEmpty) normalizeTag(current[0].language) else null
        if (currentNorm != saved) {
            lm.applicationLocales = LocaleList.forLanguageTags(saved)
        }
    }
}
