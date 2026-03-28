package iam699030.gmail.logicgate.trigger

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import iam699030.gmail.logicgate.R
import iam699030.gmail.logicgate.data.LogicGateDatabase
import iam699030.gmail.logicgate.data.ProcessEntity
import iam699030.gmail.logicgate.receiver.TimeAlarmReceiver
import iam699030.gmail.logicgate.util.LogicLogger
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Wall-clock alarms via [AlarmManager] for Blockly `trigger_time_reached` (local device time).
 * Uses exact alarms when [AlarmManager.canScheduleExactAlarms] allows (Android 12+); otherwise inexact wake.
 */
object TimeTriggerScheduler {

    private const val LOG_TAG = "TimeTrigger"

    suspend fun syncAlarms(context: Context) {
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val dao = LogicGateDatabase.getInstance(appCtx).processDao()
            val all = try {
                dao.getAllProcesses()
            } catch (_: Exception) {
                emptyList()
            }
            for (p in all) {
                cancelAlarm(appCtx, p.id)
            }
            for (p in all) {
                if (p.isRunning && p.timeTriggerHour >= 0) {
                    scheduleAlarmForProcess(appCtx, p)
                }
            }
        }
    }

    suspend fun scheduleForProcess(context: Context, processId: Long) {
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val entity = LogicGateDatabase.getInstance(appCtx).processDao().getById(processId)
                ?: return@withContext
            cancelAlarm(appCtx, processId)
            if (entity.isRunning && entity.timeTriggerHour >= 0) {
                scheduleAlarmForProcess(appCtx, entity)
            }
        }
    }

    fun cancelAlarm(context: Context, processId: Long) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent(appCtx, processId, false)
        am.cancel(pi)
        pi.cancel()
    }

    suspend fun rescheduleAfterDailyFire(context: Context, processId: Long) {
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val entity = LogicGateDatabase.getInstance(appCtx).processDao().getById(processId)
                ?: return@withContext
            if (!entity.isRunning || entity.timeTriggerHour < 0 || !entity.timeTriggerRepeatDaily) return@withContext
            cancelAlarm(appCtx, processId)
            val triggerAt = computeNextTriggerMillis(
                entity.timeTriggerHour,
                entity.timeTriggerMinute,
                System.currentTimeMillis() + 60_000L
            )
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return@withContext
            val pi = alarmPendingIntent(appCtx, processId, true)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (am.canScheduleExactAlarms()) {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    } else {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    @Suppress("DEPRECATION")
                    am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun scheduleAlarmForProcess(context: Context, entity: ProcessEntity) {
        val triggerAt = computeNextTriggerMillis(
            entity.timeTriggerHour,
            entity.timeTriggerMinute,
            System.currentTimeMillis()
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent(context, entity.id, entity.timeTriggerRepeatDaily)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                @Suppress("DEPRECATION")
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
            LogicLogger.i(
                context,
                LOG_TAG,
                context.getString(
                    R.string.log_time_alarm_scheduled,
                    entity.id,
                    entity.timeTriggerHour,
                    entity.timeTriggerMinute,
                    if (entity.timeTriggerRepeatDaily) "yes" else "no"
                )
            )
        } catch (e: Exception) {
            LogicLogger.w(
                context,
                LOG_TAG,
                context.getString(R.string.log_time_alarm_schedule_failed, e.message ?: "")
            )
        }
    }

    private fun alarmPendingIntent(context: Context, processId: Long, repeatDaily: Boolean): PendingIntent {
        val intent = Intent(context, TimeAlarmReceiver::class.java).apply {
            data = Uri.parse("logicgate://time-alarm/$processId")
            putExtra(TimeAlarmReceiver.EXTRA_PROCESS_ID, processId)
            putExtra(TimeAlarmReceiver.EXTRA_REPEAT_DAILY, repeatDaily)
        }
        val requestCode = (processId xor (processId shr 32)).toInt()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun computeNextTriggerMillis(hour: Int, minute: Int, minUtcMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, minute.coerceIn(0, 59))
        if (cal.timeInMillis <= minUtcMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}
