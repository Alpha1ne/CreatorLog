package com.creatorlog.app.util

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object AutomaticBackupScheduler {

    fun enable(context: Context) {
        val prefs = context.getSharedPreferences("vof_settings", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("auto_backup_enabled", true).apply()

        val workManager = WorkManager.getInstance(context)

        val periodicWorkRequest = PeriodicWorkRequestBuilder<AutomaticBackupWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(24, TimeUnit.HOURS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            "auto_backup_daily",
            ExistingPeriodicWorkPolicy.KEEP,
            periodicWorkRequest
        )

        val oneTimeWorkRequest = OneTimeWorkRequestBuilder<AutomaticBackupWorker>()
            .build()

        workManager.enqueueUniqueWork(
            "auto_backup_now",
            ExistingWorkPolicy.REPLACE,
            oneTimeWorkRequest
        )
    }

    fun disable(context: Context) {
        val prefs = context.getSharedPreferences("vof_settings", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("auto_backup_enabled", false).apply()

        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork("auto_backup_daily")
        workManager.cancelUniqueWork("auto_backup_now")
    }
}
