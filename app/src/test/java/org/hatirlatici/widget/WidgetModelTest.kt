package org.hatirlatici.widget

import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.today.TodayItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class WidgetModelTest {
    private fun item(h: Int, status: DoseStatus?, id: Long = h.toLong()) = TodayItem(
        Reminder(
            id = id, title = "R$h", categoryId = 1, recurrence = Recurrence.Daily, times = listOf(LocalTime.of(h, 0)),
            startDate = LocalDate.of(2026, 1, 1), endDate = null, pausedUntil = null, persistentAlarm = false,
            dose = null, note = null, stockCount = null,
        ),
        LocalTime.of(h, 0), status,
    )

    @Test fun next_isTheFirstUpcomingNotDone() {
        val items = listOf(item(8, DoseStatus.DONE), item(13, null), item(18, null))
        assertEquals(13, WidgetModel.next(items, LocalTime.of(10, 0))!!.time.hour)
    }

    @Test fun next_prefersADoseThatIsAlreadyRinging() {
        val items = listOf(item(8, DoseStatus.PENDING), item(13, null))
        assertEquals(8, WidgetModel.next(items, LocalTime.of(10, 0))!!.time.hour)
    }

    @Test fun next_afterTheLastDose_isAnOpenEarlierOne_orNone() {
        assertEquals(18, WidgetModel.next(listOf(item(8, DoseStatus.DONE), item(18, null)), LocalTime.of(23, 0))!!.time.hour)
        assertNull(WidgetModel.next(listOf(item(8, DoseStatus.DONE)), LocalTime.of(23, 0)))
        assertNull(WidgetModel.next(listOf(item(8, DoseStatus.MISSED)), LocalTime.of(23, 0)))
    }

    @Test fun nodeStates() {
        val done = item(8, DoseStatus.DONE); val missed = item(9, DoseStatus.MISSED)
        val next = item(13, null); val later = item(18, null)
        assertEquals(Node.DONE, WidgetModel.node(done, next))
        assertEquals(Node.MISSED, WidgetModel.node(missed, next))
        assertEquals(Node.NOW, WidgetModel.node(next, next))
        assertEquals(Node.LATER, WidgetModel.node(later, next))
        assertEquals(Node.NOW, WidgetModel.node(item(10, DoseStatus.SNOOZED), next))
    }

    @Test fun progress_handlesAnEmptyDay() {
        assertEquals(0f, WidgetModel.progress(0, 0))
        assertEquals(0.4f, WidgetModel.progress(2, 5))
    }
}

class WidgetWindowTest {
    private fun items() = (8..15).map { h ->
        org.hatirlatici.domain.today.TodayItem(
            Reminder(
                id = h.toLong(), title = "R$h", categoryId = 1, recurrence = Recurrence.Daily, times = listOf(LocalTime.of(h, 0)),
                startDate = LocalDate.of(2026, 1, 1), endDate = null, pausedUntil = null, persistentAlarm = false,
                dose = null, note = null, stockCount = null,
            ),
            LocalTime.of(h, 0), null,
        )
    }

    @Test fun window_startsOneBeforeNext_andStaysInRange() {
        val all = items()
        assertEquals(listOf(10, 11, 12), WidgetModel.window(all, all[3], 3).map { it.time.hour })
        assertEquals(listOf(8, 9, 10), WidgetModel.window(all, all[0], 3).map { it.time.hour })
        assertEquals(listOf(13, 14, 15), WidgetModel.window(all, all[7], 3).map { it.time.hour })
        assertEquals(listOf(13, 14, 15), WidgetModel.window(all, null, 3).map { it.time.hour })
        assertEquals(2, WidgetModel.window(all.take(2), null, 3).size)
    }
}
