package com.periodcal.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.periodcal.app.domain.DayRecord
import com.periodcal.app.domain.Flow
import com.periodcal.app.domain.Symptom
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Entity(tableName = "day_records")
@Serializable
data class DayRecordEntity(
    /** День, записанный как epochDay. */
    @PrimaryKey val date: Long,
    val isPeriod: Boolean = false,
    val flow: Int? = null,
    val mood: Int? = null,
    val symptoms: String = "",
    val note: String = "",
    val temperature: Double? = null,
    val updatedAt: Long = 0L,
    val deleted: Boolean = false,
)

fun DayRecordEntity.toDomain(): DayRecord = DayRecord(
    date = LocalDate.ofEpochDay(date),
    isPeriod = isPeriod,
    flow = Flow.fromLevel(flow),
    mood = mood,
    symptoms = symptoms.split(',')
        .mapNotNull { Symptom.fromId(it.trim()) }
        .toSet(),
    note = note,
    temperature = temperature,
    updatedAt = updatedAt,
)

fun DayRecord.toEntity(updatedAt: Long = System.currentTimeMillis()): DayRecordEntity = DayRecordEntity(
    date = date.toEpochDay(),
    isPeriod = isPeriod,
    flow = flow?.level,
    mood = mood,
    symptoms = symptoms.joinToString(",") { it.id },
    note = note,
    temperature = temperature,
    updatedAt = updatedAt,
)
