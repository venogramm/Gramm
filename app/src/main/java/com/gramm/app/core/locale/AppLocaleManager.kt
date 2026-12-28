package com.gramm.app.core.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Handles system locale auto-detection and per-app language switching (RU / EN).
 * - Supported languages: Russian ("ru"), English ("en").
 * - Fallback for unsupported system locales: English ("en").
 * - Uses AndroidX AppCompat per-app locales for consistent UI, dialogs, and notifications.
 */
object AppLocaleManager {
    const val LANG_RU = "ru"
    const val LANG_EN = "en"
    val SUPPORTED_LANGUAGES = setOf(LANG_RU, LANG_EN)

    fun resolveSystemLanguageTag(systemLocale: Locale = Locale.getDefault()): String {
        val code = systemLocale.language.lowercase(Locale.ROOT)
        return when {
            code == LANG_RU -> LANG_RU
            code == LANG_EN -> LANG_EN
            else -> LANG_EN
        }
    }

    fun normalizeTag(tag: String?): String {
        val clean = tag?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return if (clean in SUPPORTED_LANGUAGES) clean else LANG_EN
    }

    fun applyLanguage(tag: String) {
        val normalized = normalizeTag(tag)
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().lowercase(Locale.ROOT)
        if (!current.startsWith(normalized)) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(normalized))
        }
    }

    fun isRussianActive(settingsLanguageTag: String?): Boolean {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val effective = if (!appLocales.isEmpty) {
            appLocales[0]?.language
        } else {
            settingsLanguageTag ?: Locale.getDefault().language
        }
        return effective.equals(LANG_RU, ignoreCase = true)
    }
}
