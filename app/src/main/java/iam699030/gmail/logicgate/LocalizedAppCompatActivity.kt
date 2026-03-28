package iam699030.gmail.logicgate

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import iam699030.gmail.logicgate.settings.AppSettings

/**
 * Keeps [AppSettings] app language aligned with [AppCompatDelegate] on every activity attach.
 *
 * Do **not** wrap the base context with [Context.createConfigurationContext] here: AppCompat 1.6+
 * applies its own configuration overlay; a pre-wrapped base can end up with English resources on
 * API 33+ while Blockly (separate WebView locale) still follows [AppSettings] block language.
 */
abstract class LocalizedAppCompatActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        AppSettings.init(newBase.applicationContext)
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(AppSettings.getAppLanguageTag())
        )
        super.attachBaseContext(newBase)
    }
}
