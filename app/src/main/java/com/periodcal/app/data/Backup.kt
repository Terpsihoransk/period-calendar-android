package com.periodcal.app.data

import com.periodcal.app.domain.DayRecord
import com.periodcal.app.domain.Flow
import com.periodcal.app.domain.Symptom
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class BackupDay(
    val date: String,
    val isPeriod: Boolean = false,
    val flow: Int? = null,
    val mood: Int? = null,
    val symptoms: List<String> = emptyList(),
    val note: String = "",
    val temperature: Double? = null,
    val updatedAt: Long = 0L,
)

@Serializable
data class BackupSettings(
    val cycleLength: Int,
    val periodLength: Int,
)

@Serializable
data class BackupFile(
    val version: Int = 1,
    val exportedAt: Long,
    val settings: BackupSettings,
    val days: List<BackupDay>,
)

data class BackupData(
    val records: List<DayRecord>,
    val settings: BackupSettings,
)

object BackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(records: Collection<DayRecord>, settings: BackupSettings): String {
        val file = BackupFile(
            exportedAt = System.currentTimeMillis(),
            settings = settings,
            days = records.sortedBy { it.date }.map { record ->
                BackupDay(
                    date = record.date.toString(),
                    isPeriod = record.isPeriod,
                    flow = record.flow?.level,
                    mood = record.mood,
                    symptoms = record.symptoms.map { it.id },
                    note = record.note,
                    temperature = record.temperature,
                    updatedAt = record.updatedAt,
                )
            },
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    fun decode(text: String): BackupData? = runCatching {
        val file = json.decodeFromString(BackupFile.serializer(), text)
        val records = file.days.mapNotNull { day ->
            val date = runCatching { LocalDate.parse(day.date) }.getOrNull() ?: return@mapNotNull null
            DayRecord(
                date = date,
                isPeriod = day.isPeriod,
                flow = Flow.fromLevel(day.flow),
                mood = day.mood?.takeIf { it in 1..5 },
                symptoms = day.symptoms.mapNotNull { Symptom.fromId(it) }.toSet(),
                note = day.note,
                temperature = day.temperature?.takeIf { it in 30.0..45.0 },
                updatedAt = day.updatedAt,
            )
        }
        BackupData(records = records, settings = file.settings)
    }.getOrNull()
}
