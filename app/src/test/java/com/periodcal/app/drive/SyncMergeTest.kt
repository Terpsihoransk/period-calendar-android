package com.periodcal.app.drive

import com.periodcal.app.data.DayRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMergeTest {

    private fun record(date: Long, updatedAt: Long, note: String = "", deleted: Boolean = false) =
        DayRecordEntity(
            date = date,
            note = note,
            updatedAt = updatedAt,
            deleted = deleted,
        )

    @Test
    fun `newer local record wins`() {
        val merged = mergeRecords(
            local = listOf(record(1, 200, "local")),
            remote = listOf(record(1, 100, "remote")),
        )
        assertEquals("local", merged.single().note)
    }

    @Test
    fun `newer remote record wins`() {
        val merged = mergeRecords(
            local = listOf(record(1, 100, "local")),
            remote = listOf(record(1, 200, "remote")),
        )
        assertEquals("remote", merged.single().note)
    }

    @Test
    fun `tombstone survives merge and deletes the day`() {
        val merged = mergeRecords(
            local = listOf(record(1, 100, "period")),
            remote = listOf(record(1, 200, deleted = true)),
        )
        assertTrue(merged.single().deleted)
    }

    @Test
    fun `records are unioned by date`() {
        val merged = mergeRecords(
            local = listOf(record(1, 100), record(2, 100)),
            remote = listOf(record(2, 100), record(3, 100)),
        )
        assertEquals(listOf(1L, 2L, 3L), merged.map { it.date }.sorted())
    }
}
