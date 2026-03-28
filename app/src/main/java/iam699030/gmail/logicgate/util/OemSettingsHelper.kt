package iam699030.gmail.logicgate.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import iam699030.gmail.logicgate.R

/**
 * Deep links and best-effort intents for OEM battery / autostart screens (Tasker/MacroDroid-style UX).
 * Many paths only exist on specific manufacturers; failures are silent or show a short toast.
 */
object OemSettingsHelper {

    fun openDontKillMyAppInBrowser(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://dontkillmyapp.com")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            toastUnavailable(context, R.string.settings_oem_intent_failed)
        }
    }

    /**
     * Lets the user allow exact alarms for this package (Android 12+). Useful for future time triggers
     * and some OEM alarm policies.
     */
    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            toastUnavailable(context, R.string.settings_oem_intent_failed)
        }
    }

    fun openThisAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            toastUnavailable(context, R.string.settings_oem_intent_failed)
        }
    }

    /** Samsung “Device care” / battery style screens (varies by One UI version). */
    fun tryOpenSamsungDeviceCare(context: Context): Boolean {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.samsung.android.lool",
                    "com.samsung.android.sm.ui.battery.BatteryActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.samsung.android.sm_cn",
                    "com.samsung.android.sm.ui.battery.BatteryActivity"
                )
            ),
            Intent().setClassName(
                "com.samsung.android.lool",
                "com.samsung.android.sm.ui.appdashboard.SmartManagerDashBoardActivity"
            )
        )
        return tryFirst(context, candidates)
    }

    /** MIUI autostart / power saver entry points (best effort). */
    fun tryOpenXiaomiAutostartOrBattery(context: Context): Boolean {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.powercenter.PowerSettings"
                )
            )
        )
        return tryFirst(context, candidates)
    }

    private fun tryFirst(context: Context, intents: List<Intent>): Boolean {
        for (raw in intents) {
            val i = raw.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
            try {
                context.startActivity(i)
                return true
            } catch (_: Exception) {
            }
        }
        toastUnavailable(context, R.string.settings_oem_not_supported)
        return false
    }

    private fun toastUnavailable(context: Context, @StringRes res: Int) {
        Toast.makeText(context.applicationContext, res, Toast.LENGTH_SHORT).show()
    }
}
