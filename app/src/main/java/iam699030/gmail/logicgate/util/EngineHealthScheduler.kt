package iam699030.gmail.logicgate.util

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import iam699030.gmail.logicgate.worker.EngineHealthWorker
import java.util.concurrent.TimeUnit

object EngineHealthScheduler {

    private const val UNIQUE_WORK_NAME = "logicgate_engine_health"

    /**
     * Ensures a low-frequency background check (WorkManager minimum interval: 15 minutes).
     */
    fun schedule(context: Context) {
        val appCtx = context.applicationContext
        val request = PeriodicWorkRequestBuilder<EngineHealthWorker>(
            15,
            TimeUnit.MINUTES
        ).build()
        WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
