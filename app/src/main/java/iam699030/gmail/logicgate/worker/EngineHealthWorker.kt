package iam699030.gmail.logicgate.worker

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import iam699030.gmail.logicgate.data.LogicGateDatabase
import iam699030.gmail.logicgate.service.ExecutionService
import iam699030.gmail.logicgate.util.DirectBootPrefs

/**
 * Periodic recovery: if Room still has running processes but the OS killed the engine,
 * bring [ExecutionService] back (idempotent start).
 */
class EngineHealthWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        return try {
            val count = LogicGateDatabase.getInstance(ctx).processDao().countRunning()
            DirectBootPrefs.setAnyRunning(ctx, count > 0)
            if (count > 0) {
                ExecutionService.ensureChannel(ctx)
                ContextCompat.startForegroundService(
                    ctx,
                    Intent(ctx, ExecutionService::class.java)
                )
            }
            Result.success()
        } catch (_: Exception) {
            // DB not ready (e.g. rare timing) — do not retry in a tight loop
            Result.success()
        }
    }
}
