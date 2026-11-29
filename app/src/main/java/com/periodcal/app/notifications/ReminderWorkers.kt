package com.periodcal.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.periodcal.app.MainActivity
import com.periodcal.app.PeriodCalendarApp
import com.periodcal.app.R
import com.periodcal.app.domain.CyclePredictor
import com.periodcal.app.util.pluralDays
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class PeriodReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PeriodCalendarApp
        val settings = app.container.settingsRepository.settings.first()
        if (!settings.remindersEnabled) return Result.success()

        val records = app.container.dayRepository.getAll()
        val today = LocalDate.now()
        if (records.any { it.date == today && it.isPeriod }) return Result.success()

        val prediction = CyclePredictor.analyze(
            periodDays = records.filter { it.isPeriod }.map { it.date }.toSet(),
            today = today,
            fallbackCycleLength = settings.cycleLength,
            fallbackPeriodLength = settings.periodLength,
        )
        val days = prediction.daysUntilNextPeriod ?: return Result.success()
        if (days != settings.alertDaysBefore.toLong() && days != 0L) return Result.success()

        val text = if (days == 0L) {
            "Сегодня ожидается начало менструации"
        } else {
            "Менструация ожидается через ${pluralDays(days.toInt())}"
        }
        Notifications.show(applicationContext, id = 1001, title = "Календарь цикла", text = text)
        return Result.success()
    }
}

class DailyLogReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PeriodCalendarApp
        val settings = app.container.settingsRepository.settings.first()
        if (!settings.dailyLogEnabled) return Result.success()

        val todayRecord = app.container.dayRepository.get(LocalDate.now())
        if (todayRecord != null && (todayRecord.mood != null || todayRecord.symptoms.isNotEmpty())) {
            return Result.success()
        }
        Notifications.show(
            applicationContext,
            id = 1002,
            title = "Как вы себя чувствуете?",
            text = "Отметьте настроение и симптомы — это улучшит прогноз",
        )
        return Result.success()
    }
}

internal object Notifications {

    fun show(context: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
