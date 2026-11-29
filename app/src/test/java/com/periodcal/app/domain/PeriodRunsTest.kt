package com.periodcal.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodRunsTest {

    private val start = LocalDate.of(2026, 11, 12)

    @Test
    fun `run is detected around any day`() {
        val days = (0 until 5).map { start.plusDays(it.toLong()) }.toSet()
        val run = periodRun(start.plusDays(2), days)
        assertEquals(5, run.size)
        assertEquals(start, run.first())
    }

    @Test
    fun `isolated day is a run of one`() {
        val run = periodRun(start, setOf(start))
        assertEquals(listOf(start), run)
        assertTrue(isPeriodRunStart(start, setOf(start)))
    }

    @Test
    fun `day after period day is not a start`() {
        val days = setOf(start, start.plusDays(1))
        assertFalse(isPeriodRunStart(start.plusDays(1), days))
    }

    @Test
    fun `auto fill adds following days and keeps existing data`() {
        val moodDay = start.plusDays(1)
        val records = mapOf(
            start to DayRecord(start, isPeriod = true),
            moodDay to DayRecord(moodDay, mood = 4, note = "болит голова"),
        )

        val filled = autoFillPeriod(records, start, length = 5)

        assertEquals(4, filled.size)
        val second = filled.first { it.date == moodDay }
        assertTrue(second.isPeriod)
        assertEquals(4, second.mood)
        assertEquals("болит голова", second.note)
        assertEquals(Flow.MEDIUM, second.flow)
        assertTrue(filled.none { it.date == start })
    }

    @Test
    fun `already marked days are not duplicated`() {
        val records = (0 until 3).associate { offset ->
            val day = start.plusDays(offset.toLong())
            day to DayRecord(day, isPeriod = true)
        }

        val filled = autoFillPeriod(records, start, length = 5)

        assertEquals(2, filled.size)
        assertTrue(filled.all { it.date >= start.plusDays(3) })
    }

    @Test
    fun `single day length fills nothing`() {
        assertTrue(autoFillPeriod(emptyMap(), start, length = 1).isEmpty())
    }
}
