package com.periodcal.app.domain

import java.time.LocalDate

/** Одна запись календаря: один день. */
data class DayRecord(
    val date: LocalDate,
    val isPeriod: Boolean = false,
    val flow: Flow? = null,
    val mood: Int? = null,
    val symptoms: Set<Symptom> = emptySet(),
    val note: String = "",
    val temperature: Double? = null,
    val updatedAt: Long = 0L,
) {
    val isEmpty: Boolean
        get() = !isPeriod && flow == null && mood == null &&
            symptoms.isEmpty() && note.isBlank() && temperature == null
}

enum class Flow(val level: Int) {
    LIGHT(1),
    MEDIUM(2),
    HEAVY(3);

    companion object {
        fun fromLevel(level: Int?): Flow? = entries.firstOrNull { it.level == level }
    }
}

/** Каталог симптомов. Id стабильные — используются в БД и при синхронизации. */
enum class Symptom(val id: String) {
    CRAMPS("cramps"),
    HEADACHE("headache"),
    BACKACHE("backache"),
    BLOATING("bloating"),
    ACNE("acne"),
    FATIGUE("fatigue"),
    NAUSEA("nausea"),
    BREAST_TENDERNESS("breast"),
    INSOMNIA("insomnia"),
    CRAVINGS("cravings");

    companion object {
        fun fromId(id: String): Symptom? = entries.firstOrNull { it.id == id }
    }
}
