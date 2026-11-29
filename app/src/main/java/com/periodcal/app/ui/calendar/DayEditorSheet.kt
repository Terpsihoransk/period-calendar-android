package com.periodcal.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.periodcal.app.R
import com.periodcal.app.domain.DayRecord
import com.periodcal.app.domain.Flow
import com.periodcal.app.domain.Symptom
import com.periodcal.app.util.formatFull
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DayEditorSheet(
    date: LocalDate,
    record: DayRecord?,
    averagePeriodLength: Int,
    previousDayIsPeriod: Boolean,
    periodRunDays: Int,
    onDismiss: () -> Unit,
    onSave: (DayRecord, Boolean) -> Unit,
    onDelete: () -> Unit,
    onRemovePeriodRun: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
    var isPeriod by remember(date) { mutableStateOf(record?.isPeriod == true) }
    var flow by remember(date) { mutableStateOf(record?.flow ?: Flow.MEDIUM) }
    var mood by remember(date) { mutableStateOf(record?.mood) }
    var symptoms by remember(date) { mutableStateOf(record?.symptoms ?: emptySet()) }
    var note by remember(date) { mutableStateOf(record?.note ?: "") }
    var temperature by remember(date) {
        mutableStateOf(
            record?.temperature?.let { String.format(Locale.US, "%.2f", it).trimEnd('0').trimEnd('.') }
                ?: "",
        )
    }
    var autoFill by remember(date) { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRemoveRunDialog by remember { mutableStateOf(false) }

    val initiallyPeriod = record?.isPeriod == true
    val showAutoFill = isPeriod && !initiallyPeriod && !previousDayIsPeriod && averagePeriodLength > 1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.day_details),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = date.formatFull(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))
            PeriodToggleRow(
                checked = isPeriod,
                onCheckedChange = { isPeriod = it },
            )

            if (showAutoFill) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.auto_fill_period,
                                averagePeriodLength - 1,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.auto_fill_period_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = autoFill, onCheckedChange = { autoFill = it })
                }
            }

            if (isPeriod) {
                Spacer(Modifier.height(12.dp))
                SectionTitle(stringResource(R.string.flow))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Flow.entries.forEach { value ->
                        FilterChip(
                            selected = flow == value,
                            onClick = { flow = value },
                            label = {
                                Text(
                                    when (value) {
                                        Flow.LIGHT -> stringResource(R.string.flow_light)
                                        Flow.MEDIUM -> stringResource(R.string.flow_medium)
                                        Flow.HEAVY -> stringResource(R.string.flow_heavy)
                                    },
                                )
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.mood))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                (1..5).forEach { value ->
                    val selected = mood == value
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            )
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { mood = if (selected) null else value },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = moodEmoji(value), fontSize = 22.sp)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = mood?.let { moodLabel(it) } ?: " ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))
            SectionTitle(stringResource(R.string.symptoms))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Symptom.entries.forEach { symptom ->
                    val selected = symptom in symptoms
                    FilterChip(
                        selected = selected,
                        onClick = {
                            symptoms = if (selected) symptoms - symptom else symptoms + symptom
                        },
                        label = { Text(symptomLabel(symptom)) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = temperature,
                onValueChange = { input ->
                    temperature = input.filter { it.isDigit() || it == ',' || it == '.' }.take(5)
                },
                label = { Text(stringResource(R.string.temperature)) },
                placeholder = { Text(stringResource(R.string.temperature_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(1000) },
                label = { Text(stringResource(R.string.note)) },
                placeholder = { Text(stringResource(R.string.note_hint)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    onSave(
                        DayRecord(
                            date = date,
                            isPeriod = isPeriod,
                            flow = if (isPeriod) flow else null,
                            mood = mood,
                            symptoms = symptoms,
                            note = note.trim(),
                            temperature = temperature
                                .replace(',', '.')
                                .toDoubleOrNull()
                                ?.takeIf { it in 30.0..45.0 },
                        ),
                        autoFill && showAutoFill,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.save))
            }

            if (periodRunDays > 0) {
                TextButton(
                    onClick = { showRemoveRunDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.remove_period_run, periodRunDays),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (record != null) {
                TextButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.delete_record),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                ) {
                    Text(stringResource(R.string.delete_record))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showRemoveRunDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveRunDialog = false },
            title = { Text(stringResource(R.string.remove_period_run_confirm_title)) },
            text = {
                Text(
                    stringResource(R.string.remove_period_run_confirm_text, periodRunDays),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveRunDialog = false
                        onRemovePeriodRun()
                    },
                ) {
                    Text(stringResource(R.string.remove_period_run_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveRunDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun PeriodToggleRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.period_toggle),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(6.dp))
}
