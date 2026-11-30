package com.periodcal.app.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DayRecordDao {

    @Query("SELECT * FROM day_records WHERE deleted = 0 ORDER BY date")
    fun observeAll(): Flow<List<DayRecordEntity>>

    @Query("SELECT * FROM day_records WHERE deleted = 0 ORDER BY date")
    suspend fun getAll(): List<DayRecordEntity>

    /** Включая надгробия — для синхронизации и экспорта. */
    @Query("SELECT * FROM day_records ORDER BY date")
    suspend fun getAllIncludingDeleted(): List<DayRecordEntity>

    @Query("SELECT * FROM day_records WHERE deleted = 1")
    suspend fun getDeleted(): List<DayRecordEntity>

    @Query("SELECT * FROM day_records WHERE date = :date LIMIT 1")
    suspend fun get(date: Long): DayRecordEntity?

    @Upsert
    suspend fun upsert(record: DayRecordEntity)

    @Upsert
    suspend fun upsertAll(records: List<DayRecordEntity>)

    /**
     * Мягкое удаление: запись должна доехать до сервера при синхронизации.
     * Содержимое стирается сразу — надгробию нужны только дата и отметка времени.
     */
    @Query(
        "UPDATE day_records SET deleted = 1, isPeriod = 0, flow = NULL, mood = NULL, " +
            "symptoms = '', note = '', temperature = NULL, updatedAt = :updatedAt " +
            "WHERE date = :date",
    )
    suspend fun softDelete(date: Long, updatedAt: Long)

    /** Удаляет все записи, оставляя пустые надгробия для синхронизации. */
    @Query(
        "UPDATE day_records SET deleted = 1, isPeriod = 0, flow = NULL, mood = NULL, " +
            "symptoms = '', note = '', temperature = NULL, updatedAt = :updatedAt " +
            "WHERE deleted = 0",
    )
    suspend fun softDeleteAll(updatedAt: Long)

    @Query("DELETE FROM day_records")
    suspend fun clear()

    @Query("DELETE FROM day_records WHERE deleted = 1 AND updatedAt < :olderThan")
    suspend fun purgeDeleted(olderThan: Long)
}
