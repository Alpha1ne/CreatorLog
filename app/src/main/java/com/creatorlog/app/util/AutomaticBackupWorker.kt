package com.creatorlog.app.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException

class AutomaticBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = context.getSharedPreferences("vof_settings", Context.MODE_PRIVATE)

        val isEnabled = prefs.getBoolean("auto_backup_enabled", false)
        if (!isEnabled) {
            return Result.success()
        }

        try {
            AutomaticBackupEngine.performAutomaticBackup(context)

            prefs.edit()
                .putLong("auto_backup_last_time", System.currentTimeMillis())
                .putString("auto_backup_last_status", "SUCCESS")
                .putString("auto_backup_last_error", "")
                .apply()

            return Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("AutomaticBackupWorker", "Automatic backup worker failed", e)
            prefs.edit()
                .putLong("auto_backup_last_time", System.currentTimeMillis())
                .putString("auto_backup_last_status", "FAILED")
                .putString("auto_backup_last_error", e.message ?: "Unknown error")
                .apply()

            return if (runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}
