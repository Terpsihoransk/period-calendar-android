package com.periodcal.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.periodcal.app.data.Account
import com.periodcal.app.data.SyncStatus
import com.periodcal.app.drive.AutoSync
import com.periodcal.app.ui.AppUiState
import com.periodcal.app.ui.MainViewModel
import com.periodcal.app.ui.calendar.CalendarScreen
import com.periodcal.app.ui.settings.SettingsScreen
import com.periodcal.app.ui.stats.StatsScreen
import com.periodcal.app.ui.theme.PeriodCalendarTheme

class MainActivity : ComponentActivity() {

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* состояние уведомлений не блокирует работу приложения */ }

    private val autoSync: AutoSync by lazy {
        val container = (application as PeriodCalendarApp).container
        AutoSync(
            activity = this,
            account = container.accountStore,
            sync = container.syncRepository,
            syncStore = container.syncStore,
            trigger = container.syncTrigger,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val viewModel: MainViewModel = viewModel()
            val state by viewModel.state.collectAsStateWithLifecycle()
            val account by viewModel.account.collectAsStateWithLifecycle()
            val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) { autoSync.startIfStale() }
            LaunchedEffect(Unit) { autoSync.observeChanges() }

            PeriodCalendarTheme(themeMode = state.settings.themeMode) {
                PeriodCalendarRoot(
                    state = state,
                    account = account,
                    syncStatus = syncStatus,
                    viewModel = viewModel,
                )
            }
        }

        requestNotificationsIfNeeded()
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

private enum class Tab(val label: String) {
    CALENDAR("Календарь"),
    STATS("Статистика"),
    SETTINGS("Настройки"),
}

@Composable
private fun PeriodCalendarRoot(
    state: AppUiState,
    account: Account?,
    syncStatus: SyncStatus,
    viewModel: MainViewModel,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.CALENDAR) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = {
                            Icon(
                                imageVector = when (item) {
                                    Tab.CALENDAR -> Icons.Outlined.CalendarMonth
                                    Tab.STATS -> Icons.Outlined.BarChart
                                    Tab.SETTINGS -> Icons.Outlined.Settings
                                },
                                contentDescription = item.label,
                            )
                        },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (tab) {
                Tab.CALENDAR -> CalendarScreen(
                    state = state,
                    onPreviousMonth = viewModel::previousMonth,
                    onNextMonth = viewModel::nextMonth,
                    onToday = viewModel::goToToday,
                    onSelectDate = viewModel::selectDate,
                    onSaveRecord = viewModel::saveRecord,
                    onDeleteRecord = viewModel::deleteRecord,
                    onRemovePeriodRun = viewModel::removePeriodRun,
                )
                Tab.STATS -> StatsScreen(state = state)
                Tab.SETTINGS -> SettingsScreen(
                    state = state,
                    account = account,
                    syncStatus = syncStatus,
                    googleConfigured = viewModel.googleConfigured,
                    onUpdateSettings = viewModel::updateSettings,
                    onImport = viewModel::importBackup,
                    onClearData = viewModel::clearAllData,
                    onSignIn = viewModel::signIn,
                    onSignOut = viewModel::signOut,
                    onSyncWithToken = viewModel::syncWithToken,
                )
            }
        }
    }
}
