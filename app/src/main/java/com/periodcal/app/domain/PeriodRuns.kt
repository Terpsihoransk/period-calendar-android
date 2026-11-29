package com.periodcal.app.domain

import java.time.LocalDate

/** Непрерывный отрезок дней менструации, содержащий [date]. Пустой список, если день не отмечен. */
fun periodRun(date: LocalDate, periodDays: Set<LocalDate>): List<LocalDate> {
    if (date !in periodDays) return emptyList()

    var start = date
    while (start.minusDays(1) in periodDays) start = start.minusDays(1)

    val result = mutableListOf<LocalDate>()
    var current = start
    while (current in periodDays) {
        result += current
        current = current.plusDays(1)
    }
    return result
}

/** День начинает новую менструацию, а не продолжает предыдущую. */
fun isPeriodRunStart(date: LocalDate, periodDays: Set<LocalDate>): Boolean =
    date in periodDays && date.minusDays(1) !in periodDays

/**
 * Дни, которые нужно отметить вместе с первым днём менструации.
 *
 * Существующие записи не теряются: настроение, симптомы, заметки и температура
 * сохраняются, выставляется только флаг менструации и интенсивность по умолчанию.
 * Уже отмеченные дни менструации не дублируются.
 */
fun autoFillPeriod(
    records: Map<LocalDate, DayRecord>,
    start: LocalDate,
    length: Int,
): List<DayRecord> {
    if (length <= 1) return emptyList()

    return (1 until length).mapNotNull { offset ->
        val date = start.plusDays(offset.toLong())
        val existing = records[date]
        if (existing?.isPeriod == true) return@mapNotNull null

        (existing ?: DayRecord(date)).copy(
            isPeriod = true,
            flow = existing?.flow ?: Flow.MEDIUM,
        )
    }
}
