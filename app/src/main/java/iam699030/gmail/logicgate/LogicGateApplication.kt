package iam699030.gmail.logicgate

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import iam699030.gmail.logicgate.bridge.BlocklyBridge
import iam699030.gmail.logicgate.service.ExecutionService
import iam699030.gmail.logicgate.settings.AppSettings
import iam699030.gmail.logicgate.util.EngineHealthScheduler

class LogicGateApplication : Application() {

    private val userUnlockReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (Intent.ACTION_USER_UNLOCKED != intent?.action) return
            val recv: BroadcastReceiver = this
            Handler(Looper.getMainLooper()).post {
                try {
                    unregisterReceiver(recv)
                } catch (_: Exception) {
                }
                finishCredentialStorageInit()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val um = getSystemService(UserManager::class.java)
            if (um != null && !um.isUserUnlocked) {
                createNotificationChannels()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(
                        userUnlockReceiver,
                        IntentFilter(Intent.ACTION_USER_UNLOCKED),
                        Context.RECEIVER_NOT_EXPORTED
                    )
                } else {
                    @Suppress("DEPRECATION")
                    registerReceiver(userUnlockReceiver, IntentFilter(Intent.ACTION_USER_UNLOCKED))
                }
                return
            }
        }
        finishCredentialStorageInit()
    }

    private fun finishCredentialStorageInit() {
        AppSettings.init(this)
        applyStoredLocale()
        createNotificationChannels()
        EngineHealthScheduler.schedule(this)
    }

    private fun applyStoredLocale() {
        val tag = AppSettings.getAppLanguageTag()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(NotificationManager::class.java) ?: return

        val actions = NotificationChannel(
            BlocklyBridge.NOTIFICATION_CHANNEL_ACTIONS,
            getString(R.string.notification_channel_actions_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notification_channel_actions_description)
        }
        mgr.createNotificationChannel(actions)

        ExecutionService.ensureChannel(this)
    }
}
