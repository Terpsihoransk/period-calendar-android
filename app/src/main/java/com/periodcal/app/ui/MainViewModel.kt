package com.periodcal.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.periodcal.app.PeriodCalendarApp
import com.periodcal.app.auth.GoogleConfig
import com.periodcal.app.data.Account
import com.periodcal.app.data.AppSettings
import com.periodcal.app.data.SyncStatus
import com.periodcal.app.domain.CyclePredictor
import com.periodcal.app.domain.DayRecord
import com.periodcal.app.domain.Flow
import com.periodcal.app.domain.Prediction
import com.periodcal.app.domain.autoFillPeriod
import com.periodcal.app.domain.periodRun
import com.periodcal.app.drive.friendlySyncError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class AppUiState(
    val today: LocalDate = LocalDate.now(),
    val month: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate? = null,
    val records: Map<LocalDate, DayRecord> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    val prediction: Prediction = CyclePredictor.analyze(
        periodDays = emptySet(),
        today = LocalDate.now(),
    ),
    val loading: Boolean = true,
) {
    fun record(date: LocalDate): DayRecord? = records[date]
    fun isPeriod(date: LocalDate): Boolean = records[date]?.isPeriod == true
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PeriodCalendarApp).container
    private val dayRepository = container.dayRepository
    private val settingsRepository = container.settingsRepository

    private val month = MutableStateFlow(YearMonth.now())
    private val selectedDate = MutableStateFlow<LocalDate?>(null)

    private val data = combine(
        dayRepository.observeAll(),
        settingsRepository.settings,
    ) { records, settings ->
        val today = LocalDate.now()
        val periodDays = records.values.filter { it.isPeriod }.map { it.date }.toSet()
        val prediction = CyclePredictor.analyze(
            periodDays = periodDays,
            today = today,
            fallbackCycleLength = settings.cycleLength,
            fallbackPeriodLength = settings.periodLength,
        )
        DataSnapshot(today, records, settings, prediction)
    }

    val state: StateFlow<AppUiState> =
        combine(data, month, selectedDate) { snapshot, monthValue, selected ->
            AppUiState(
                today = snapshot.today,
                month = monthValue,
                selectedDate = selected,
                records = snapshot.records,
                settings = snapshot.settings,
                prediction = snapshot.prediction,
                loading = false,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppUiState(),
        )

    fun selectDate(date: LocalDate?) {
        selectedDate.value = date
    }

    val account: StateFlow<Account?> = container.accountStore.account.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val syncStatus: StateFlow<SyncStatus> = container.syncStore.status.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncStatus(),
    )

    val googleConfigured: Boolean = GoogleConfig.isConfigured

    fun signIn(activity: android.app.Activity, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            runCatching { container.authRepository.signIn(activity) }
                .onSuccess { account ->
                    container.accountStore.save(account)
                    onResult(null)
                }
                .onFailure { error -> onResult(friendlyAuthError(error)) }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            container.authRepository.signOut()
            container.accountStore.clear()
        }
    }

    fun syncWithToken(token: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            runCatching { container.syncRepository.sync(token) }
                .onSuccess {
                    container.syncStore.success(System.currentTimeMillis())
                    onResult(null)
                }
                .onFailure { error ->
                    val message = friendlySyncError(error.message) ?: "Не удалось синхронизировать"
                    container.syncStore.failure(message)
                    onResult(message)
                }
        }
    }

    fun showMonth(value: YearMonth) {
        month.value = value
    }

    fun previousMonth() {
        month.value = month.value.minusMonths(1)
    }

    fun nextMonth() {
        month.value = month.value.plusMonths(1)
    }

    fun goToToday() {
        month.value = YearMonth.now()
        selectedDate.value = LocalDate.now()
    }

    fun togglePeriod(date: LocalDate) {
        val base = state.value.records[date] ?: DayRecord(date)
        val nowPeriod = !base.isPeriod
        viewModelScope.launch {
            dayRepository.save(
                base.copy(
                    isPeriod = nowPeriod,
                    flow = if (nowPeriod) base.flow ?: Flow.MEDIUM else null,
                ),
            )
        }
    }

    fun saveRecord(record: DayRecord, autoFill: Boolean = false) {
        viewModelScope.launch {
            val snapshot = state.value
            val periodDays = snapshot.records.values
                .asSequence()
                .filter { it.isPeriod }
                .map { it.date }
                .toSet()
            val previouslyPeriod = snapshot.records[record.date]?.isPeriod == true
            val startsNewRun = record.isPeriod && !previouslyPeriod &&
                record.date.minusDays(1) !in periodDays

            dayRepository.save(record)

            if (autoFill && startsNewRun) {
                val filled = autoFillPeriod(
                    records = snapshot.records + (record.date to record),
                    start = record.date,
                    length = snapshot.prediction.stats.averagePeriodLength,
                )
                dayRepository.saveAll(filled)
            }
        }
    }

    /** Снимает отметку менструации со всего непрерывного отрезка, сохраняя заметки и симптомы. */
    fun removePeriodRun(date: LocalDate) {
        viewModelScope.launch {
            val records = state.value.records
            val periodDays = records.values
                .asSequence()
                .filter { it.isPeriod }
                .map { it.date }
                .toSet()
            periodRun(date, periodDays).forEach { day ->
                records[day]?.let { record ->
                    dayRepository.save(record.copy(isPeriod = false, flow = null))
                }
            }
        }
    }

    fun deleteRecord(date: LocalDate) {
        viewModelScope.launch { dayRepository.delete(date) }
        selectedDate.value = null
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun importBackup(records: List<DayRecord>) {
        viewModelScope.launch { dayRepository.replaceAll(records) }
    }

    fun clearAllData() {
        viewModelScope.launch { dayRepository.clear() }
    }

    private data class DataSnapshot(
        val today: LocalDate,
        val records: Map<LocalDate, DayRecord>,
        val settings: AppSettings,
        val prediction: Prediction,
    )
}

private fun friendlyAuthError(error: Throwable): String {
    val message = error.message.orEmpty()
    return when {
        message.contains("No credentials", ignoreCase = true) ||
            message.contains("NoCredential", ignoreCase = true) ->
            "На устройстве нет Google-аккаунта. Добавьте его в настройках Android и повторите вход"
        message.contains("CANCELED", ignoreCase = true) ->
            "Вход отменён"
        message.contains("16") || message.contains("matching credential", ignoreCase = true) ->
            "На устройстве нет подходящего Google-аккаунта"
        message.contains("DEVELOPER_ERROR", ignoreCase = true) || message.startsWith("10:") ->
            "Google-вход настроен неверно: проверьте package name и SHA‑1"
        message.isBlank() -> "Не удалось войти через Google"
        else -> message.take(200)
    }
}
