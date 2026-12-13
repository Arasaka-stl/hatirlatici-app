package org.hatirlatici.domain.model

import java.time.LocalTime

data class Settings(
    val quietStart: LocalTime? = null,
    val quietEnd: LocalTime? = null,
    val snoozeMinutes: Int = 10,
    val remindEveryMinutes: Int = 15,
    val maxReminds: Int = 3,
    val alarmMaxMinutes: Int = 5,
    val stockWarnDays: Int = 7,
)
