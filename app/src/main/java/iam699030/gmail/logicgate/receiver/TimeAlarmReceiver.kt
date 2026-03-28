package iam699030.gmail.logicgate.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import iam699030.gmail.logicgate.service.ExecutionService

/**
 * Delivers [AlarmManager] wall-clock alarms into [ExecutionService] as a time trigger for one process.
 */
class TimeAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val processId = intent?.getLongExtra(EXTRA_PROCESS_ID, -1L) ?: -1L
        if (processId <= 0L) return
        val repeatDaily = intent?.getBooleanExtra(EXTRA_REPEAT_DAILY, false) ?: false
        val appCtx = context.applicationContext
        ExecutionService.ensureChannel(appCtx)
        ContextCompat.startForegroundService(
            appCtx,
            Intent(appCtx, ExecutionService::class.java).apply {
                putExtra(EXTRA_FORWARD_PROCESS_ID, processId)
                putExtra(EXTRA_FORWARD_REPEAT_DAILY, repeatDaily)
            }
        )
    }

    companion object {
        const val EXTRA_PROCESS_ID = "iam699030.gmail.logicgate.extra.TIME_PROCESS_ID"
        const val EXTRA_REPEAT_DAILY = "iam699030.gmail.logicgate.extra.TIME_REPEAT_DAILY"
        /** Keys on the [ExecutionService] intent (avoid tight coupling to service class in extras). */
        const val EXTRA_FORWARD_PROCESS_ID = "iam699030.gmail.logicgate.extra.TIME_ALARM_PROCESS_ID"
        const val EXTRA_FORWARD_REPEAT_DAILY = "iam699030.gmail.logicgate.extra.TIME_ALARM_REPEAT_DAILY"
    }
}
