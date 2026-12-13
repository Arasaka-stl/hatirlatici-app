package org.hatirlatici.domain.model

import java.time.DayOfWeek

sealed interface Recurrence {
    data object Daily : Recurrence

    /** Only on the start date ("Sadece 1 defa"). */
    data object Once : Recurrence

    data class Weekly(val days: Set<DayOfWeek>) : Recurrence {
        init { require(days.isNotEmpty()) { "Weekly recurrence needs at least one day" } }
    }

    data class EveryNDays(val n: Int) : Recurrence {
        init { require(n >= 2) { "EveryNDays needs n >= 2" } }
    }
}
