package com.periodcal.app

import android.app.Application
import com.periodcal.app.auth.AuthRepository
import com.periodcal.app.data.AccountStore
import com.periodcal.app.data.AppDatabase
import com.periodcal.app.data.DayRepository
import com.periodcal.app.data.SettingsRepository
import com.periodcal.app.data.SyncStore
import com.periodcal.app.data.SyncTrigger
import com.periodcal.app.drive.DriveApi
import com.periodcal.app.drive.SyncRepository
import com.periodcal.app.notifications.NotificationChannels
import com.periodcal.app.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: AppDatabase = AppDatabase.build(application)
    val syncTrigger = SyncTrigger()
    val dayRepository = DayRepository(database.dayRecordDao(), syncTrigger::notifyChange)
    val settingsRepository = SettingsRepository(application)
    val accountStore = AccountStore(application)
    val syncStore = SyncStore(application)
    val authRepository = AuthRepository(application)
    val syncRepository = SyncRepository(database.dayRecordDao(), DriveApi())
}

class PeriodCalendarApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.create(this)
        appScope.launch {
            container.settingsRepository.settings.collect { settings ->
                ReminderScheduler.sync(this@PeriodCalendarApp, settings)
            }
        }
    }
}
