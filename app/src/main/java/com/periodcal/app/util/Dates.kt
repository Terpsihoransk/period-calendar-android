package com.periodcal.app.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val RU: Locale = Locale.forLanguageTag("ru")

private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", RU)
private val dayMonthYearFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", RU)
private val monthYearFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", RU)
private val fullFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", RU)
private val shortFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", RU)
private val shortDateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm", RU)

fun LocalDate.formatDayMonth(): String = format(dayMonthFormatter)
fun LocalDate.formatDayMonthYear(): String = format(dayMonthYearFormatter)
fun LocalDate.formatFull(): String = format(fullFormatter)
fun LocalDate.formatShort(): String = format(shortFormatter)

fun YearMonth.title(): String = format(monthYearFormatter).replaceFirstChar { it.uppercase(RU) }

fun formatDateTime(epochMillis: Long): String =
    java.time.Instant.ofEpochMilli(epochMillis)
        .atZone(java.time.ZoneId.systemDefault())
        .format(shortDateTimeFormatter)

val weekdayShortNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

/** «1 день», «3 дня», «11 дней» — без ресурсов, чтобы работало и в тестах. */
fun daysWord(days: Int): String {
    val mod100 = days % 100
    val mod10 = days % 10
    return when {
        mod100 in 11..14 -> "дней"
        mod10 == 1 -> "день"
        mod10 in 2..4 -> "дня"
        else -> "дней"
    }
}

fun pluralDays(days: Int): String = "$days ${daysWord(days)}"
