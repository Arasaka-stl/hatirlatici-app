package org.hatirlatici.ui.reminders

import android.content.res.Resources
import org.hatirlatici.R
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object RecurrenceText {
    fun time(t: LocalTime) = String.format(Locale.ROOT, "%02d:%02d", t.hour, t.minute)

    /** e.g. "Her gün 09:00, 21:00", "Pzt, Çrş 18:00", "3 günde bir 09:00". */
    fun summary(res: Resources, r: Reminder): String = summary(res, r.recurrence, r.times, r.startDate)


    /** One-time reminders read "Bir kez · 9 Aralık 09:00" ([date] = their day). */
    fun summary(res: Resources, recurrence: Recurrence, times: List<LocalTime>, date: LocalDate? = null): String {
        val days = res.getStringArray(R.array.day_short)
        val head = when (val rec = recurrence) {
            Recurrence.Daily -> res.getString(R.string.every_day)
            Recurrence.Once -> res.getString(R.string.once) + (date?.let { " · " + it.format(DateTimeFormatter.ofPattern(res.getString(R.string.date_day_month), res.configuration.locales[0])) } ?: "")
            is Recurrence.Weekly -> rec.days.sorted().joinToString(", ") { days[it.value - 1] }
            is Recurrence.EveryNDays -> res.getQuantityString(R.plurals.every_n_days, rec.n, rec.n)
        }
        return head + " " + times.joinToString(", ") { time(it) }
    }
}
