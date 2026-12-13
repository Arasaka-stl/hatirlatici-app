package org.hatirlatici.domain.stock

import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.model.Settings
import kotlin.math.floor

object StockRules {
    fun dosesPerDay(r: Reminder): Double = when (val rec = r.recurrence) {
        Recurrence.Daily -> r.times.size.toDouble()
        Recurrence.Once -> 0.0 // no daily use: the pill count never runs low
        is Recurrence.Weekly -> r.times.size * rec.days.size / 7.0
        is Recurrence.EveryNDays -> r.times.size.toDouble() / rec.n
    }

    fun daysLeft(r: Reminder): Int? {
        val stock = r.stockCount ?: return null
        val perDay = dosesPerDay(r) * r.unitsPerDose
        if (perDay <= 0.0) return null
        return floor(stock / perDay + 1e-9).toInt()
    }

    fun shouldWarn(r: Reminder, s: Settings): Boolean = daysLeft(r)?.let { it < s.stockWarnDays } ?: false
}
