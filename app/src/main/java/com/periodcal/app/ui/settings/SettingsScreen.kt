package com.periodcal.app.ui.settings

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.IntentSender
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.periodcal.app.auth.GoogleConfig
import com.periodcal.app.data.Account
import com.periodcal.app.data.SyncStatus
import com.periodcal.app.util.findActivity
import com.periodcal.app.util.formatDateTime
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.periodcal.app.BuildConfig
import com.periodcal.app.R
import com.periodcal.app.data.AppSettings
import com.periodcal.app.data.BackupCodec
import com.periodcal.app.data.BackupSettings
import com.periodcal.app.domain.DayRecord
import com.periodcal.app.ui.AppUiState
import com.periodcal.app.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    state: AppUiState,
    account: Account?,
    syncStatus: SyncStatus,
    googleConfigured: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onImport: (List<DayRecord>) -> Unit,
    onClearData: () -> Unit,
    onSignIn: (Activity, (String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onSyncWithToken: (String, (String?) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val settings = state.settings
    var showClearDialog by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    val importErrorText = stringResource(R.string.settings_import_error)
    val importSuccessFormat = stringResource(R.string.settings_import_success)
    val exportEmptyText = stringResource(R.string.settings_export_empty)
    val privacyPolicyUrl = stringResource(R.string.privacy_policy_url)

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
            }
        }.onSuccess {
            toast(context, "Резервная копия сохранена")
        }.onFailure {
            toast(context, "Не удалось сохранить файл")
        }
    }

    val openDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull()
        val data = text?.let { BackupCodec.decode(it) }
        if (data == null) {
            toast(context, importErrorText)
        } else {
            onImport(data.records)
            onUpdateSettings {
                it.copy(
                    cycleLength = data.settings.cycleLength,
                    periodLength = data.settings.periodLength,
                )
            }
            toast(
                context,
                String.format(java.util.Locale.getDefault(), importSuccessFormat, data.records.size),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        SettingsSection(stringResource(R.string.settings_cycle_section)) {
            StepperRow(
                label = stringResource(R.string.settings_cycle_length),
                value = settings.cycleLength,
                suffix = "дн.",
                onDecrease = {
                    onUpdateSettings { it.copy(cycleLength = (it.cycleLength - 1).coerceAtLeast(15)) }
                },
                onIncrease = {
                    onUpdateSettings { it.copy(cycleLength = (it.cycleLength + 1).coerceAtMost(60)) }
                },
            )
            StepperRow(
                label = stringResource(R.string.settings_period_length),
                value = settings.periodLength,
                suffix = "дн.",
                onDecrease = {
                    onUpdateSettings { it.copy(periodLength = (it.periodLength - 1).coerceAtLeast(1)) }
                },
                onIncrease = {
                    onUpdateSettings { it.copy(periodLength = (it.periodLength + 1).coerceAtMost(14)) }
                },
            )
            Text(
                text = stringResource(R.string.settings_cycle_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }

        SettingsSection(stringResource(R.string.settings_reminders)) {
            SwitchRow(
                label = stringResource(R.string.settings_reminders_enabled),
                checked = settings.remindersEnabled,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(remindersEnabled = checked) }
                },
            )
            if (settings.remindersEnabled) {
                StepperRow(
                    label = stringResource(R.string.settings_alert_before),
                    value = settings.alertDaysBefore,
                    suffix = "дн.",
                    onDecrease = {
                        onUpdateSettings { it.copy(alertDaysBefore = (it.alertDaysBefore - 1).coerceAtLeast(0)) }
                    },
                    onIncrease = {
                        onUpdateSettings { it.copy(alertDaysBefore = (it.alertDaysBefore + 1).coerceAtMost(7)) }
                    },
                )
                TimeRow(
                    label = stringResource(R.string.settings_reminder_time),
                    hour = settings.reminderHour,
                    minute = settings.reminderMinute,
                    onChange = { hour, minute ->
                        onUpdateSettings { it.copy(reminderHour = hour, reminderMinute = minute) }
                    },
                )
            }
            SwitchRow(
                label = stringResource(R.string.settings_daily_log),
                checked = settings.dailyLogEnabled,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(dailyLogEnabled = checked) }
                },
            )
            if (settings.dailyLogEnabled) {
                TimeRow(
                    label = stringResource(R.string.settings_reminder_time),
                    hour = settings.dailyLogHour,
                    minute = settings.dailyLogMinute,
                    onChange = { hour, minute ->
                        onUpdateSettings { it.copy(dailyLogHour = hour, dailyLogMinute = minute) }
                    },
                )
            }
        }

        SettingsSection(stringResource(R.string.settings_theme)) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                        label = {
                            Text(
                                when (mode) {
                                    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                    ThemeMode.DARK -> stringResource(R.string.theme_dark)
                                },
                            )
                        },
                    )
                }
            }
        }

        SettingsSection(stringResource(R.string.settings_data)) {
            ActionRow(
                icon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                label = stringResource(R.string.settings_export),
                onClick = {
                    if (state.records.isEmpty()) {
                        toast(context, exportEmptyText)
                    } else {
                        pendingExport = BackupCodec.encode(
                            records = state.records.values,
                            settings = BackupSettings(
                                cycleLength = settings.cycleLength,
                                periodLength = settings.periodLength,
                            ),
                        )
                        createDocument.launch("period-calendar-backup.json")
                    }
                },
            )
            ActionRow(
                icon = { Icon(Icons.Outlined.Upload, contentDescription = null) },
                label = stringResource(R.string.settings_import),
                onClick = { openDocument.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
            ActionRow(
                icon = {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                label = stringResource(R.string.settings_clear),
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { showClearDialog = true },
            )
        }

        SettingsSection(stringResource(R.string.settings_account)) {
            AccountSection(
                account = account,
                syncStatus = syncStatus,
                googleConfigured = googleConfigured,
                onSignIn = onSignIn,
                onSignOut = onSignOut,
                onSyncWithToken = onSyncWithToken,
            )
        }

        SettingsSection(stringResource(R.string.settings_about)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.settings_about_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { openUrl(context, privacyPolicyUrl) },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(stringResource(R.string.settings_privacy_policy))
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.settings_clear)) },
            text = { Text(stringResource(R.string.settings_clear_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearData()
                        toast(context, "Данные удалены")
                    },
                ) {
                    Text(stringResource(R.string.settings_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(20.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(8.dp))
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        Column(content = content)
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    suffix: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDecrease, enabled = true) {
            Text("−", fontSize = 22.sp)
        }
        Text(
            text = "$value $suffix",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
        IconButton(onClick = onIncrease) {
            Text("+", fontSize = 20.sp)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TimeRow(label: String, hour: Int, minute: Int, onChange: (Int, Int) -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                TimePickerDialog(
                    context,
                    { _, h, m -> onChange(h, m) },
                    hour,
                    minute,
                    true,
                ).show()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = String.format(java.util.Locale.US, "%02d:%02d", hour, minute),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ActionRow(
    icon: @Composable () -> Unit,
    label: String,
    labelColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
        )
    }
}

private fun toast(context: Context, text: String) {
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

@Composable
private fun AccountSection(
    account: Account?,
    syncStatus: SyncStatus,
    googleConfigured: Boolean,
    onSignIn: (Activity, (String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onSyncWithToken: (String, (String?) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var syncing by remember { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    fun syncWithToken(token: String) {
        syncing = true
        onSyncWithToken(token) { error ->
            syncing = false
            authError = error
        }
    }

    val driveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val data = result.data
        if (data != null && activity != null) {
            runCatching {
                Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
            }.onSuccess { authorization ->
                val token = authorization.accessToken
                if (token.isNullOrBlank()) {
                    authError = "Google не выдал доступ к Drive"
                } else {
                    syncWithToken(token)
                }
            }.onFailure {
                authError = it.message ?: "Доступ к Google Drive не получен"
            }
        }
    }

    fun startSync() {
        if (activity == null) {
            authError = "Синхронизация доступна только в открытом приложении"
            return
        }
        authError = null
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(GoogleConfig.DRIVE_APPDATA_SCOPE)))
            .build()
        Identity.getAuthorizationClient(activity).authorize(request)
            .addOnSuccessListener { authorization ->
                if (authorization.hasResolution()) {
                    val pending = authorization.pendingIntent
                    if (pending != null) {
                        driveLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                    }
                } else {
                    val token = authorization.accessToken
                    if (token.isNullOrBlank()) {
                        authError = "Google не выдал доступ к Drive"
                    } else {
                        syncWithToken(token)
                    }
                }
            }
            .addOnFailureListener {
                authError = it.message ?: "Не удалось получить доступ к Google Drive"
            }
    }

    fun signIn() {
        val current = activity ?: return
        signingIn = true
        authError = null
        onSignIn(current) { error ->
            signingIn = false
            authError = error
            if (error == null) startSync()
        }
    }

    Column(modifier = Modifier.padding(16.dp)) {
        when {
            !googleConfigured -> {
                Text(
                    text = stringResource(R.string.sync_not_configured_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.sync_not_configured_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            account == null -> {
                Text(
                    text = stringResource(R.string.sync_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { signIn() },
                    enabled = !signingIn && activity != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (signingIn) stringResource(R.string.sync_signing_in)
                        else stringResource(R.string.sync_sign_in),
                    )
                }
            }

            else -> {
                Text(
                    text = account.email,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        syncing -> stringResource(R.string.sync_in_progress)
                        syncStatus.error != null -> syncStatus.error
                        syncStatus.lastSyncAt != null -> stringResource(
                            R.string.sync_last_at,
                            formatDateTime(syncStatus.lastSyncAt),
                        )
                        else -> stringResource(R.string.sync_never)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (syncStatus.error != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { startSync() },
                    enabled = !syncing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (syncing) stringResource(R.string.sync_in_progress)
                        else stringResource(R.string.sync_now),
                    )
                }
                TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.sync_sign_out),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        authError?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (syncStatus.error?.contains("Drive API", ignoreCase = true) == true) {
            TextButton(
                onClick = { openUrl(context, GoogleConfig.DRIVE_API_CONSOLE_URL) },
            ) {
                Text(stringResource(R.string.sync_open_console))
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)),
        )
    }
}
