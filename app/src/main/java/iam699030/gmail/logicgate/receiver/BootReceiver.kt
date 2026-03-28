package iam699030.gmail.logicgate.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import iam699030.gmail.logicgate.data.LogicGateDatabase
import iam699030.gmail.logicgate.service.ExecutionService
import iam699030.gmail.logicgate.util.DirectBootPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread

/**
 * Restarts [ExecutionService] after reboot. Handles Direct Boot ([LOCKED_BOOT_COMPLETED]) using
 * [DirectBootPrefs] before the user unlocks credential storage; after unlock, Room is authoritative.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        thread {
            try {
                val appCtx = context.applicationContext
                when (action) {
                    Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                        if (DirectBootPrefs.getAnyRunning(appCtx)) {
                            ExecutionService.ensureChannel(appCtx)
                            ContextCompat.startForegroundService(
                                appCtx,
                                Intent(appCtx, ExecutionService::class.java)
                            )
                        }
                    }
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_USER_UNLOCKED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_USER_PRESENT,
                    ACTION_QUICKBOOT_POWERON,
                    ACTION_HTC_QUICKBOOT_POWERON -> {
                        tryStartFromCredentialStorage(appCtx)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun tryStartFromCredentialStorage(appCtx: Context) {
        val count = runBlocking(Dispatchers.IO) {
            try {
                val n = LogicGateDatabase.getInstance(appCtx).processDao().countRunning()
                DirectBootPrefs.setAnyRunning(appCtx, n > 0)
                n
            } catch (_: Exception) {
                // CE storage not ready yet — USER_UNLOCKED may fire again, or next BOOT_COMPLETED
                -1
            }
        }
        if (count > 0) {
            ExecutionService.ensureChannel(appCtx)
            ContextCompat.startForegroundService(
                appCtx,
                Intent(appCtx, ExecutionService::class.java)
            )
        }
    }

    companion object {
        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"
    }
}
