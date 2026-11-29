package com.creatorlog.app.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.data.model.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val db = AppDatabase.getDatabase(context)
            val reminderDao = db.reminderDao()
            val notificationHelper = NotificationHelper(context)

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val allReminders = reminderDao.getAllReminders().first()
                    allReminders.forEach { reminder ->
                        if (reminder.notificationsEnabled) {
                            notificationHelper.scheduleReminder(reminder)
                        }
                    }
                } finally {
                    pending.finish()
                }
            }
        } else {
            pending.finish()
        }
    }
}
