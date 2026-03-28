package iam699030.gmail.logicgate.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object AppSettings {

    private const val PREFS = "logicgate_settings"
    /** Legacy single key — migrated once to [KEY_APP_LANGUAGE] and [KEY_BLOCK_LANGUAGE]. */
    private const val KEY_LEGACY_LANGUAGE = "language_tag"
    private const val KEY_APP_LANGUAGE = "app_language_tag"
    private const val KEY_BLOCK_LANGUAGE = "block_language_tag"

    const val LANGUAGE_ENGLISH = "en"
    const val LANGUAGE_HEBREW = "he"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        migrateLegacyLanguageIfNeeded()
    }

    private fun migrateLegacyLanguageIfNeeded() {
        if (!prefs.contains(KEY_LEGACY_LANGUAGE)) return
        val legacy = prefs.getString(KEY_LEGACY_LANGUAGE, LANGUAGE_ENGLISH) ?: LANGUAGE_ENGLISH
        prefs.edit()
            .remove(KEY_LEGACY_LANGUAGE)
            .putString(KEY_APP_LANGUAGE, legacy)
            .putString(KEY_BLOCK_LANGUAGE, legacy)
            .apply()
    }

    fun getAppLanguageTag(): String =
        prefs.getString(KEY_APP_LANGUAGE, LANGUAGE_HEBREW) ?: LANGUAGE_HEBREW

    fun setAppLanguageTag(tag: String) {
        prefs.edit().putString(KEY_APP_LANGUAGE, tag).apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    fun getBlockLanguageTag(): String =
        prefs.getString(KEY_BLOCK_LANGUAGE, LANGUAGE_ENGLISH) ?: LANGUAGE_ENGLISH

    fun setBlockLanguageTag(tag: String) {
        prefs.edit().putString(KEY_BLOCK_LANGUAGE, tag).apply()
    }

    fun isBlockEditorHebrew(): Boolean = getBlockLanguageTag() == LANGUAGE_HEBREW
}
