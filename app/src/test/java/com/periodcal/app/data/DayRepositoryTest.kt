package com.periodcal.app.data

import com.periodcal.app.domain.DayRecord
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayRepositoryTest {

    private val dao = FakeDao()
    private val repository = DayRepository(dao)

    @Test
    fun `clear keeps tombstones and wipes the content`() = runTest {
        dao.rows[1] = entity(1, note = "заметка", symptoms = "cramps")
        dao.rows[2] = entity(2, note = "ещё", mood = 4)

        repository.clear()

        val rows = dao.rows.values.toList()
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.deleted })
        assertTrue(rows.all { it.note.isEmpty() && it.symptoms.isEmpty() && it.mood == null })
        assertTrue(rows.all { it.updatedAt > 0 })
    }

    @Test
    fun `clear does not touch already deleted rows`() = runTest {
        dao.rows[1] = entity(1, deleted = true, updatedAt = 5)

        repository.clear()

        assertEquals(5, dao.rows.getValue(1).updatedAt)
    }

    @Test
    fun `replaceAll deletes records missing from the backup`() = runTest {
        dao.rows[1] = entity(1, note = "старая")
        dao.rows[2] = entity(2, note = "пропадёт")

        repository.replaceAll(listOf(record(1, note = "новая"), record(3, note = "добавится")))

        assertEquals("новая", dao.rows.getValue(1).note)
        assertFalse(dao.rows.getValue(1).deleted)
        assertTrue(dao.rows.getValue(2).deleted)
        assertTrue(dao.rows.getValue(2).note.isEmpty())
        assertEquals("добавится", dao.rows.getValue(3).note)
    }

    @Test
    fun `replaceAll keeps existing tombstones`() = runTest {
        dao.rows[2] = entity(2, deleted = true, updatedAt = 10)

        repository.replaceAll(listOf(record(1)))

        assertTrue(dao.rows.getValue(2).deleted)
    }

    @Test
    fun `replaceAll ignores empty records`() = runTest {
        repository.replaceAll(listOf(record(1), DayRecord(date = LocalDate.ofEpochDay(2))))

        assertEquals(setOf(1L), dao.rows.keys)
    }

    @Test
    fun `soft delete clears the payload`() = runTest {
        dao.rows[1] = entity(1, note = "заметка", symptoms = "cramps", temperature = 36.6)

        repository.delete(LocalDate.ofEpochDay(1))

        val deleted = dao.rows.getValue(1)
        assertTrue(deleted.deleted)
        assertTrue(deleted.note.isEmpty())
        assertTrue(deleted.symptoms.isEmpty())
        assertNull(deleted.temperature)
    }

    private fun record(date: Long, note: String = "") = DayRecord(
        date = LocalDate.ofEpochDay(date),
        isPeriod = true,
        note = note,
    )

    private fun entity(
        date: Long,
        note: String = "",
        symptoms: String = "",
        mood: Int? = null,
        temperature: Double? = null,
        deleted: Boolean = false,
        updatedAt: Long = 100,
    ) = DayRecordEntity(
        date = date,
        isPeriod = true,
        symptoms = symptoms,
        note = note,
        mood = mood,
        temperature = temperature,
        deleted = deleted,
        updatedAt = updatedAt,
    )

    private class FakeDao : DayRecordDao {
        val rows = linkedMapOf<Long, DayRecordEntity>()

        override fun observeAll(): Flow<List<DayRecordEntity>> =
            flowOf(rows.values.filter { !it.deleted })

        override suspend fun getAll(): List<DayRecordEntity> =
            rows.values.filter { !it.deleted }.sortedBy { it.date }

        override suspend fun getAllIncludingDeleted(): List<DayRecordEntity> = rows.values.toList()

        override suspend fun getDeleted(): List<DayRecordEntity> = rows.values.filter { it.deleted }

        override suspend fun get(date: Long): DayRecordEntity? = rows[date]

        override suspend fun upsert(record: DayRecordEntity) {
            rows[record.date] = record
        }

        override suspend fun upsertAll(records: List<DayRecordEntity>) {
            records.forEach { rows[it.date] = it }
        }

        override suspend fun softDelete(date: Long, updatedAt: Long) {
            val row = rows[date] ?: return
            rows[date] = row.copy(
                deleted = true,
                isPeriod = false,
                flow = null,
                mood = null,
                symptoms = "",
                note = "",
                temperature = null,
                updatedAt = updatedAt,
            )
        }

        override suspend fun softDeleteAll(updatedAt: Long) {
            rows.keys.toList().forEach { date ->
                if (!rows.getValue(date).deleted) softDelete(date, updatedAt)
            }
        }

        override suspend fun clear() {
            rows.clear()
        }

        override suspend fun purgeDeleted(olderThan: Long) {
            rows.values.removeAll { it.deleted && it.updatedAt < olderThan }
        }
    }
}
