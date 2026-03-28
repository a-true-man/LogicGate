package iam699030.gmail.logicgate.util

import android.content.Context

/**
 * Device-protected mirror of "any automation is marked running" so [BootReceiver] can restart
 * the engine at [Intent.ACTION_LOCKED_BOOT_COMPLETED] before credential-encrypted storage (Room) exists.
 *
 * Keep in sync with the Room `isRunning` flag whenever running state changes.
 */
object DirectBootPrefs {

    private const val PREFS_NAME = "logicgate_direct_boot"
    private const val KEY_ANY_RUNNING = "any_running"

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getAnyRunning(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ANY_RUNNING, false)

    fun setAnyRunning(context: Context, anyRunning: Boolean) {
        prefs(context).edit().putBoolean(KEY_ANY_RUNNING, anyRunning).apply()
    }
}
