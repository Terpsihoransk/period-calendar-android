package com.periodcal.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CyclePredictorTest {

    private fun period(start: LocalDate, length: Int): Set<LocalDate> =
        (0 until length).map { start.plusDays(it.toLong()) }.toSet()

    @Test
    fun `no data gives no forecast`() {
        val result = CyclePredictor.analyze(
            periodDays = emptySet(),
            today = LocalDate.of(2026, 1, 10),
        )
        assertNull(result.nextPeriodStart)
        assertNull(result.cycleDay)
        assertTrue(result.predictedPeriodDays.isEmpty())
        assertEquals(28, result.stats.averageCycleLength)
    }

    @Test
    fun `regular 28 day cycles are predicted forward`() {
        val start1 = LocalDate.of(2026, 1, 1)
        val start2 = start1.plusDays(28)
        val start3 = start2.plusDays(28)
        val days = period(start1, 5) + period(start2, 5) + period(start3, 5)
        val today = start3.plusDays(5)

        val result = CyclePredictor.analyze(days, today, fallbackCycleLength = 30)

        assertEquals(28, result.stats.averageCycleLength)
        assertEquals(2, result.stats.completedCycles)
        assertEquals(start3, result.lastPeriodStart)
        assertEquals(start3.plusDays(28), result.nextPeriodStart)
        assertEquals(start3.plusDays(28 - 14), result.ovulationDate)
        assertEquals(start3.plusDays(28 - 14 - 5), result.fertileStart)
        assertEquals(start3.plusDays(28 - 14 + 1), result.fertileEnd)
        assertTrue(result.predictedPeriodDays.contains(start3.plusDays(28)))
        assertEquals(23L, result.daysUntilNextPeriod)
        assertEquals(6, result.cycleDay)
    }

    @Test
    fun `average is used for irregular cycles`() {
        val start1 = LocalDate.of(2026, 1, 1)
        val start2 = start1.plusDays(26)
        val start3 = start2.plusDays(30)
        val days = period(start1, 4) + period(start2, 5) + period(start3, 6)
        val result = CyclePredictor.analyze(days, start3.plusDays(2))

        assertEquals(28, result.stats.averageCycleLength)
        assertEquals(2.0, result.stats.variabilityDays, 0.01)
        assertEquals(3, result.stats.cycles.size)
        assertEquals(26, result.stats.cycles[0].lengthDays)
        assertEquals(30, result.stats.cycles[1].lengthDays)
        assertNull(result.stats.cycles[2].lengthDays)
        assertEquals(5, result.stats.averagePeriodLength)
    }

    @Test
    fun `single marked period uses fallback settings`() {
        val start = LocalDate.of(2026, 2, 10)
        val result = CyclePredictor.analyze(
            periodDays = period(start, 3),
            today = start.plusDays(4),
            fallbackCycleLength = 32,
            fallbackPeriodLength = 6,
        )
        assertEquals(32, result.stats.averageCycleLength)
        assertEquals(6, result.stats.averagePeriodLength)
        assertEquals(start.plusDays(32), result.nextPeriodStart)
        assertEquals(32 - 14, result.ovulationDate!!.toEpochDay() - start.toEpochDay())
        assertEquals(0, result.stats.completedCycles)
        assertTrue(result.stats.isEstimate)
    }

    @Test
    fun `stale data forecasts the next future cycle`() {
        val start = LocalDate.of(2025, 10, 1)
        val today = LocalDate.of(2026, 1, 15)
        val result = CyclePredictor.analyze(period(start, 5), today, 28, 5)

        assertTrue(result.nextPeriodStart!!.isAfter(today) || result.nextPeriodStart == today)
        assertTrue(result.daysUntilNextPeriod!! >= 0)
        assertTrue(result.daysUntilNextPeriod!! < 28)
    }
}
