package com.periodcal.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.periodcal.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    val remindersEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val alertDaysBefore: Int = 2,
    val dailyLogEnabled: Boolean = false,
    val dailyLogHour: Int = 20,
    val dailyLogMinute: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingDone: Boolean = false,
)

class SettingsRepository(private val context: Context) {

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            AppSettings(
                cycleLength = prefs[Keys.CYCLE_LENGTH] ?: 28,
                periodLength = prefs[Keys.PERIOD_LENGTH] ?: 5,
                remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: true,
                reminderHour = prefs[Keys.REMINDER_HOUR] ?: 9,
                reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
                alertDaysBefore = prefs[Keys.ALERT_DAYS_BEFORE] ?: 2,
                dailyLogEnabled = prefs[Keys.DAILY_LOG_ENABLED] ?: false,
                dailyLogHour = prefs[Keys.DAILY_LOG_HOUR] ?: 20,
                dailyLogMinute = prefs[Keys.DAILY_LOG_MINUTE] ?: 0,
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME] ?: ThemeMode.SYSTEM.key),
                onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            )
        }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                cycleLength = prefs[Keys.CYCLE_LENGTH] ?: 28,
                periodLength = prefs[Keys.PERIOD_LENGTH] ?: 5,
                remindersEnabled = prefs[Keys.REMINDERS_ENABLED] ?: true,
                reminderHour = prefs[Keys.REMINDER_HOUR] ?: 9,
                reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
                alertDaysBefore = prefs[Keys.ALERT_DAYS_BEFORE] ?: 2,
                dailyLogEnabled = prefs[Keys.DAILY_LOG_ENABLED] ?: false,
                dailyLogHour = prefs[Keys.DAILY_LOG_HOUR] ?: 20,
                dailyLogMinute = prefs[Keys.DAILY_LOG_MINUTE] ?: 0,
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME] ?: ThemeMode.SYSTEM.key),
                onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            )
            val updated = transform(current)
            prefs[Keys.CYCLE_LENGTH] = updated.cycleLength.coerceIn(15, 60)
            prefs[Keys.PERIOD_LENGTH] = updated.periodLength.coerceIn(1, 14)
            prefs[Keys.REMINDERS_ENABLED] = updated.remindersEnabled
            prefs[Keys.REMINDER_HOUR] = updated.reminderHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = updated.reminderMinute.coerceIn(0, 59)
            prefs[Keys.ALERT_DAYS_BEFORE] = updated.alertDaysBefore.coerceIn(0, 7)
            prefs[Keys.DAILY_LOG_ENABLED] = updated.dailyLogEnabled
            prefs[Keys.DAILY_LOG_HOUR] = updated.dailyLogHour.coerceIn(0, 23)
            prefs[Keys.DAILY_LOG_MINUTE] = updated.dailyLogMinute.coerceIn(0, 59)
            prefs[Keys.THEME] = updated.themeMode.key
            prefs[Keys.ONBOARDING_DONE] = updated.onboardingDone
        }
    }

    private object Keys {
        val CYCLE_LENGTH = intPreferencesKey("cycle_length")
        val PERIOD_LENGTH = intPreferencesKey("period_length")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val ALERT_DAYS_BEFORE = intPreferencesKey("alert_days_before")
        val DAILY_LOG_ENABLED = booleanPreferencesKey("daily_log_enabled")
        val DAILY_LOG_HOUR = intPreferencesKey("daily_log_hour")
        val DAILY_LOG_MINUTE = intPreferencesKey("daily_log_minute")
        val THEME = stringPreferencesKey("theme")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }
}
