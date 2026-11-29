package com.periodcal.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService

object NotificationChannels {
    const val REMINDERS = "reminders"

    fun create(context: Context) {
        val manager = context.getSystemService<NotificationManager>() ?: return
        val channel = NotificationChannel(
            REMINDERS,
            "Напоминания",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Напоминания о цикле и ежедневных записях"
        }
        manager.createNotificationChannel(channel)
    }
}
