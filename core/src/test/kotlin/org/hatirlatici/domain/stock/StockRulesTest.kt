package org.hatirlatici.domain.stock

import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.model.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class StockRulesTest {
    private fun r(rec: Recurrence, times: Int, stock: Int?, units: Int = 1) = Reminder(
        title = "x", categoryId = 1, recurrence = rec, times = (0 until times).map { LocalTime.of(8 + it, 0) },
        startDate = LocalDate.of(2026, 12, 1), endDate = null, pausedUntil = null, persistentAlarm = false,
        dose = null, note = null, stockCount = stock, unitsPerDose = units,
    )

    @Test fun stock_daysLeft() {
        assertEquals(6, StockRules.daysLeft(r(Recurrence.Daily, 2, 13)))
        assertEquals(14, StockRules.daysLeft(r(Recurrence.Weekly(setOf(DayOfWeek.THURSDAY)), 1, 2)))
        assertEquals(6, StockRules.daysLeft(r(Recurrence.EveryNDays(3), 1, 2)))
        assertEquals(3, StockRules.daysLeft(r(Recurrence.Daily, 1, 7, units = 2)))
        assertNull(StockRules.daysLeft(r(Recurrence.Daily, 1, null)))
        assertNull(StockRules.daysLeft(r(Recurrence.Once, 1, 5)))
    }

    @Test fun stock_warnBelow7() {
        val s = Settings()
        assertTrue(StockRules.shouldWarn(r(Recurrence.Daily, 1, 6), s))
        assertFalse(StockRules.shouldWarn(r(Recurrence.Daily, 1, 7), s))
        assertFalse(StockRules.shouldWarn(r(Recurrence.Daily, 1, null), s))
    }
}
