package org.hatirlatici.widget

import android.app.Application
import androidx.glance.action.actionParametersOf
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.container
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class MarkDoneActionTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun markDone_fromWidget_sameEffectAsNotification() = runTest {
        val c = app.container
        val today = LocalDate.now(c.clock)
        val slot = LocalTime.of(23, 59)
        val r0 = Reminder(
            title = "Su iç", categoryId = 1, recurrence = Recurrence.Daily, times = listOf(slot), startDate = today,
            endDate = null, pausedUntil = null, persistentAlarm = false, dose = null, note = null, stockCount = 3,
        )
        val id = c.repository.upsert(r0)
        val (_, before) = loadToday(app)
        assertEquals(null, before.single { it.reminder.id == id }.status)
        markDoneFromWidget(
            app,
            actionParametersOf(WidgetKeys.reminderId to id, WidgetKeys.minute to 23 * 60 + 59, WidgetKeys.epochDay to today.toEpochDay()),
        )
        assertEquals(DoseStatus.DONE, c.repository.log(id, today, slot)!!.status)
        assertEquals(2, c.repository.get(id)!!.stockCount)
        val (_, after) = loadToday(app)
        assertEquals(DoseStatus.DONE, after.single { it.reminder.id == id }.status)
    }

    @Test fun missingParameters_doNothing() = runTest {
        assertFalse(markDoneFromWidget(app, actionParametersOf()))
    }
}
