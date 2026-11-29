package com.periodcal.app.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.periodcal.app.data.AppSettings
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    private const val PERIOD_WORK = "period_reminder"
    private const val DAILY_LOG_WORK = "daily_log_reminder"

    fun sync(context: Context, settings: AppSettings) {
        val workManager = WorkManager.getInstance(context)

        if (settings.remindersEnabled) {
            val request = PeriodicWorkRequestBuilder<PeriodReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayUntil(settings.reminderHour, settings.reminderMinute), TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniquePeriodicWork(
                PERIOD_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        } else {
            workManager.cancelUniqueWork(PERIOD_WORK)
        }

        if (settings.dailyLogEnabled) {
            val request = PeriodicWorkRequestBuilder<DailyLogReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayUntil(settings.dailyLogHour, settings.dailyLogMinute), TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniquePeriodicWork(
                DAILY_LOG_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        } else {
            workManager.cancelUniqueWork(DAILY_LOG_WORK)
        }
    }

    private fun delayUntil(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!target.isAfter(now)) target = target.plusDays(1)
        return ChronoUnit.MILLIS.between(now, target).coerceAtLeast(1_000)
    }
}
