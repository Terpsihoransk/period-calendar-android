package com.periodcal.app.data

import com.periodcal.app.domain.DayRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class DayRepository(
    private val dao: DayRecordDao,
    private val onLocalChange: () -> Unit = {},
) {

    fun observeAll(): Flow<Map<LocalDate, DayRecord>> =
        dao.observeAll().map { rows ->
            rows.associate { row ->
                val record = row.toDomain()
                record.date to record
            }
        }

    suspend fun getAll(): List<DayRecord> = dao.getAll().map { it.toDomain() }

    suspend fun getAllIncludingDeleted(): List<DayRecord> =
        dao.getAllIncludingDeleted().map { it.toDomain() }

    suspend fun get(date: LocalDate): DayRecord? = dao.get(date.toEpochDay())?.toDomain()

    suspend fun save(record: DayRecord) {
        if (record.isEmpty) {
            delete(record.date)
        } else {
            dao.upsert(record.toEntity())
            onLocalChange()
        }
    }

    /** Пакетное сохранение: несколько дней за одну операцию. */
    suspend fun saveAll(records: List<DayRecord>) {
        if (records.isEmpty()) return
        val now = System.currentTimeMillis()
        val entities = records.filter { !it.isEmpty }.map { it.toEntity(now) }
        val emptyDates = records.filter { it.isEmpty }.map { it.date.toEpochDay() }

        if (entities.isNotEmpty()) dao.upsertAll(entities)
        emptyDates.forEach { dao.softDelete(it, now) }
        onLocalChange()
    }

    suspend fun delete(date: LocalDate) {
        dao.softDelete(date.toEpochDay(), System.currentTimeMillis())
        onLocalChange()
    }

    suspend fun getDeleted(): List<DayRecord> = dao.getDeleted().map { it.toDomain() }

    /** Полная локальная замена данных (импорт резервной копии). */
    suspend fun replaceAll(records: List<DayRecord>) {
        dao.clear()
        dao.upsertAll(
            records.map { record ->
                record.toEntity(record.updatedAt.takeIf { it > 0 } ?: System.currentTimeMillis())
            },
        )
        onLocalChange()
    }

    suspend fun clear() {
        dao.clear()
        onLocalChange()
    }
}
