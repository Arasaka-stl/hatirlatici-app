package org.hatirlatici.domain

import androidx.annotation.StringRes
import org.hatirlatici.R
import org.hatirlatici.domain.model.Recurrence
import java.time.DayOfWeek
import java.time.LocalTime

data class Template(
    @StringRes val nameRes: Int,
    val categoryKey: String,
    val recurrence: Recurrence,
    val times: List<LocalTime>,
    val persistentAlarm: Boolean,
)

object Templates {
    val all: List<Template> = listOf(
        Template(R.string.template_medication, "medication", Recurrence.Daily, listOf(LocalTime.of(9, 0)), true),
        Template(R.string.template_vitamin, "vitamin", Recurrence.Daily, listOf(LocalTime.of(9, 30)), false),
        Template(
            R.string.template_sport, "sport",
            Recurrence.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)), listOf(LocalTime.of(18, 0)), false,
        ),
        Template(
            R.string.template_water, "other", Recurrence.Daily,
            listOf(10, 13, 16, 19).map { LocalTime.of(it, 0) }, false,
        ),
    )
}
