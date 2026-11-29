package com.periodcal.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CycleInfo(
    val start: LocalDate,
    /** Длина цикла в днях; null для последнего (ещё не завершённого) цикла. */
    val lengthDays: Int?,
    val periodLengthDays: Int,
)

data class CycleStats(
    val averageCycleLength: Int,
    val averagePeriodLength: Int,
    /** Стандартное отклонение длин циклов, в днях. */
    val variabilityDays: Double,
    val completedCycles: Int,
    val cycles: List<CycleInfo>,
) {
    val isEstimate: Boolean get() = completedCycles < 3
}

data class Prediction(
    val stats: CycleStats,
    val cycleDay: Int?,
    val lastPeriodStart: LocalDate?,
    val nextPeriodStart: LocalDate?,
    val daysUntilNextPeriod: Long?,
    val ovulationDate: LocalDate?,
    val fertileStart: LocalDate?,
    val fertileEnd: LocalDate?,
    val predictedPeriodDays: Set<LocalDate>,
    val predictedOvulationDays: Set<LocalDate>,
    val predictedFertileDays: Set<LocalDate>,
)

/**
 * Расчёт прогноза цикла.
 *
 * Логика сознательно простая и объяснимая:
 *  - длина цикла = разница между началами менструаций (15..60 дней считаются валидными);
 *  - прогноз следующего начала = последнее начало + средняя длина;
 *  - овуляция = следующее начало − 14 дней (лютеиновая фаза);
 *  - фертильное окно = овуляция − 5 .. овуляция + 1.
 *
 * Прогноз не является медицинским заключением.
 */
object CyclePredictor {

    const val LUTEAL_PHASE_DAYS = 14
    private const val MIN_VALID_CYCLE = 15
    private const val MAX_VALID_CYCLE = 60

    fun analyze(
        periodDays: Set<LocalDate>,
        today: LocalDate,
        fallbackCycleLength: Int = 28,
        fallbackPeriodLength: Int = 5,
        cyclesAhead: Int = 12,
    ): Prediction {
        val sortedDays = periodDays.sorted()
        val starts = sortedDays.filter { !periodDays.contains(it.minusDays(1)) }

        val cycleLengths = starts.zipWithNext { a, b ->
            ChronoUnit.DAYS.between(a, b).toInt()
        }.filter { it in MIN_VALID_CYCLE..MAX_VALID_CYCLE }

        val averageCycle = if (cycleLengths.isNotEmpty()) {
            cycleLengths.average().roundToInt()
        } else {
            fallbackCycleLength.coerceIn(MIN_VALID_CYCLE, MAX_VALID_CYCLE)
        }

        val variability = if (cycleLengths.size >= 2) {
            val mean = cycleLengths.average()
            sqrt(cycleLengths.sumOf { (it - mean) * (it - mean) } / cycleLengths.size)
        } else {
            0.0
        }

        // Непрерывные отрезки дней менструации -> (начало, конец).
        val runs = mutableListOf<Pair<LocalDate, LocalDate>>()
        var runStart: LocalDate? = null
        var previous: LocalDate? = null
        for (day in sortedDays) {
            if (runStart == null) {
                runStart = day
            } else if (previous != null && ChronoUnit.DAYS.between(previous, day) > 1) {
                runs += runStart!! to previous!!
                runStart = day
            }
            previous = day
        }
        if (runStart != null && previous != null && runs.none { it.first == runStart }) {
            runs += runStart!! to previous!!
        }

        val averagePeriod = if (runs.isNotEmpty()) {
            runs.map { ChronoUnit.DAYS.between(it.first, it.second).toInt() + 1 }
                .average().roundToInt().coerceAtLeast(1)
        } else {
            fallbackPeriodLength.coerceAtLeast(1)
        }
        // Для одного цикла средняя длительность недостоверна — берём настройку.
        val periodLengthForForecast =
            if (runs.size >= 2) averagePeriod else fallbackPeriodLength.coerceAtLeast(1)

        val lastStart = starts.lastOrNull()

        val stats = CycleStats(
            averageCycleLength = averageCycle,
            averagePeriodLength = periodLengthForForecast,
            variabilityDays = variability,
            completedCycles = cycleLengths.size,
            cycles = starts.mapIndexed { index, start ->
                CycleInfo(
                    start = start,
                    lengthDays = starts.getOrNull(index + 1)
                        ?.let { ChronoUnit.DAYS.between(start, it).toInt() },
                    periodLengthDays = runs.firstOrNull { it.first == start }
                        ?.let { ChronoUnit.DAYS.between(it.first, it.second).toInt() + 1 }
                        ?: fallbackPeriodLength,
                )
            },
        )

        if (lastStart == null) {
            return Prediction(
                stats = stats,
                cycleDay = null,
                lastPeriodStart = null,
                nextPeriodStart = null,
                daysUntilNextPeriod = null,
                ovulationDate = null,
                fertileStart = null,
                fertileEnd = null,
                predictedPeriodDays = emptySet(),
                predictedOvulationDays = emptySet(),
                predictedFertileDays = emptySet(),
            )
        }

        // Ближайшее расчётное начало цикла, не лежащее в прошлом.
        var nextStart = lastStart.plusDays(averageCycle.toLong())
        while (nextStart.isBefore(today)) {
            nextStart = nextStart.plusDays(averageCycle.toLong())
        }

        val predictedPeriods = mutableSetOf<LocalDate>()
        val predictedOvulation = mutableSetOf<LocalDate>()
        val predictedFertile = mutableSetOf<LocalDate>()

        var cycleStart = nextStart
        repeat(cyclesAhead) {
            for (offset in 0 until periodLengthForForecast) {
                predictedPeriods += cycleStart.plusDays(offset.toLong())
            }
            val ovulation = cycleStart.minusDays(LUTEAL_PHASE_DAYS.toLong())
            predictedOvulation += ovulation
            for (offset in -5..1) {
                predictedFertile += ovulation.plusDays(offset.toLong())
            }
            cycleStart = cycleStart.plusDays(averageCycle.toLong())
        }

        val currentOvulation = nextStart.minusDays(LUTEAL_PHASE_DAYS.toLong())

        return Prediction(
            stats = stats,
            cycleDay = (ChronoUnit.DAYS.between(lastStart, today) + 1).toInt().takeIf { it >= 1 },
            lastPeriodStart = lastStart,
            nextPeriodStart = nextStart,
            daysUntilNextPeriod = ChronoUnit.DAYS.between(today, nextStart),
            ovulationDate = currentOvulation,
            fertileStart = currentOvulation.minusDays(5),
            fertileEnd = currentOvulation.plusDays(1),
            predictedPeriodDays = predictedPeriods,
            predictedOvulationDays = predictedOvulation,
            predictedFertileDays = predictedFertile,
        )
    }
}
