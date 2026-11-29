package com.periodcal.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.periodcal.app.R
import com.periodcal.app.domain.DayRecord
import com.periodcal.app.domain.Prediction
import com.periodcal.app.domain.Symptom
import com.periodcal.app.domain.periodRun
import com.periodcal.app.ui.AppUiState
import com.periodcal.app.util.formatDayMonth
import com.periodcal.app.util.pluralDays
import com.periodcal.app.util.title
import com.periodcal.app.util.weekdayShortNames
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    state: AppUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onSelectDate: (LocalDate?) -> Unit,
    onSaveRecord: (DayRecord, Boolean) -> Unit,
    onDeleteRecord: (LocalDate) -> Unit,
    onRemovePeriodRun: (LocalDate) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.calendar_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        MonthHeader(
            monthTitle = state.month.title(),
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
            onToday = onToday,
        )

        WeekdayHeader()

        MonthGrid(
            state = state,
            onSelectDate = { onSelectDate(it) },
        )

        Spacer(Modifier.height(16.dp))
        SummaryCard(state)

        Spacer(Modifier.height(12.dp))
        Legend()

        Text(
            text = stringResource(R.string.prediction_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }

    state.selectedDate?.let { date ->
        DayEditorSheet(
            date = date,
            record = state.records[date],
            averagePeriodLength = state.prediction.stats.averagePeriodLength,
            previousDayIsPeriod = state.records[date.minusDays(1)]?.isPeriod == true,
            periodRunDays = periodRun(
                date,
                state.records.values.filter { it.isPeriod }.map { it.date }.toSet(),
            ).size,
            onDismiss = { onSelectDate(null) },
            onSave = { record, autoFill ->
                onSaveRecord(record, autoFill)
                onSelectDate(null)
            },
            onDelete = {
                onDeleteRecord(date)
                onSelectDate(null)
            },
            onRemovePeriodRun = {
                onRemovePeriodRun(date)
                onSelectDate(null)
            },
            sheetState = sheetState,
        )
    }
}

@Composable
private fun MonthHeader(
    monthTitle: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.previous_month),
            )
        }
        Text(
            text = monthTitle,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onNextMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.next_month),
            )
        }
        TextButton(onClick = onToday) {
            Text(stringResource(R.string.today))
        }
    }
}

@Composable
private fun WeekdayHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        weekdayShortNames.forEach { name ->
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    state: AppUiState,
    onSelectDate: (LocalDate) -> Unit,
) {
    val month = state.month
    val firstDayOffset = month.atDay(1).dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val totalCells = ((firstDayOffset + daysInMonth + 6) / 7) * 7

    Column(modifier = Modifier.padding(top = 4.dp)) {
        repeat(totalCells / 7) { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val index = week * 7 + weekday
                    val dayOfMonth = index - firstDayOffset + 1
                    if (dayOfMonth in 1..daysInMonth) {
                        val date = month.atDay(dayOfMonth)
                        DayCell(
                            date = date,
                            state = state,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectDate(date) },
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    state: AppUiState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val actualPeriod = state.isPeriod(date)
    val predictedPeriod = !actualPeriod && state.prediction.predictedPeriodDays.contains(date)
    val ovulation = !actualPeriod && state.prediction.predictedOvulationDays.contains(date)
    val fertile = !actualPeriod && !ovulation && state.prediction.predictedFertileDays.contains(date)
    val isToday = date == state.today
    val selected = date == state.selectedDate

    val background = when {
        actualPeriod -> MaterialTheme.colorScheme.primary
        predictedPeriod -> MaterialTheme.colorScheme.primaryContainer
        fertile -> MaterialTheme.colorScheme.secondaryContainer
        else -> Color.Transparent
    }
    val textColor = when {
        actualPeriod -> MaterialTheme.colorScheme.onPrimary
        predictedPeriod -> MaterialTheme.colorScheme.onPrimaryContainer
        fertile -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onBackground
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(3.dp)
            .clip(CircleShape)
            .background(background)
            .then(
                when {
                    selected -> Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                    ovulation -> Modifier.border(2.dp, MaterialTheme.colorScheme.secondary, CircleShape)
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = textColor,
        )
        if (isToday) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(if (actualPeriod) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun SummaryCard(state: AppUiState) {
    val prediction = state.prediction
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        if (prediction.lastPeriodStart == null) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.no_data_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.no_data_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PredictionValue(
                    value = prediction.cycleDay?.toString() ?: "—",
                    label = stringResource(R.string.cycle_day),
                    modifier = Modifier.weight(1f),
                )
                VerticalSeparator()
                PredictionValue(
                    value = prediction.daysUntilNextPeriod
                        ?.coerceAtLeast(0)
                        ?.let { pluralDays(it.toInt()) } ?: "—",
                    label = stringResource(R.string.days_to_period),
                    modifier = Modifier.weight(1.2f),
                )
                VerticalSeparator()
                PredictionValue(
                    value = prediction.ovulationDate?.formatDayMonth() ?: "—",
                    label = stringResource(R.string.legend_ovulation),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PredictionValue(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VerticalSeparator() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(32.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun Legend() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem(MaterialTheme.colorScheme.primary, stringResource(R.string.legend_period))
            LegendItem(MaterialTheme.colorScheme.primaryContainer, stringResource(R.string.legend_predicted))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem(MaterialTheme.colorScheme.secondary, stringResource(R.string.legend_ovulation), outlined = true)
            LegendItem(MaterialTheme.colorScheme.secondaryContainer, stringResource(R.string.legend_fertile))
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, outlined: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .then(
                    if (outlined) Modifier.border(2.dp, color, CircleShape)
                    else Modifier.background(color),
                ),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun symptomLabel(symptom: Symptom): String = stringResource(
    when (symptom) {
        Symptom.CRAMPS -> R.string.symptom_cramps
        Symptom.HEADACHE -> R.string.symptom_headache
        Symptom.BACKACHE -> R.string.symptom_backache
        Symptom.BLOATING -> R.string.symptom_bloating
        Symptom.ACNE -> R.string.symptom_acne
        Symptom.FATIGUE -> R.string.symptom_fatigue
        Symptom.NAUSEA -> R.string.symptom_nausea
        Symptom.BREAST_TENDERNESS -> R.string.symptom_breast
        Symptom.INSOMNIA -> R.string.symptom_insomnia
        Symptom.CRAVINGS -> R.string.symptom_cravings
    },
)

@Composable
internal fun moodEmoji(mood: Int): String = when (mood) {
    1 -> "😖"
    2 -> "😕"
    3 -> "😐"
    4 -> "🙂"
    else -> "😄"
}

@Composable
internal fun moodLabel(mood: Int): String = stringResource(
    when (mood) {
        1 -> R.string.mood_1
        2 -> R.string.mood_2
        3 -> R.string.mood_3
        4 -> R.string.mood_4
        else -> R.string.mood_5
    },
)
