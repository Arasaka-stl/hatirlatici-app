package org.hatirlatici.widget

import android.app.Application
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.container
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class WidgetDataTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun loadsTodayWithCategoryColours() = runTest {
        val c = app.container
        val vitamin = c.repository.categories().first { it.key == "vitamin" }
        val today = LocalDate.now(c.clock)
        val id = c.repository.upsert(
            Reminder(
                title = "D vitamini", categoryId = vitamin.id, recurrence = Recurrence.Daily, times = listOf(LocalTime.of(23, 58)),
                startDate = today, endDate = null, pausedUntil = null, persistentAlarm = false, dose = "1 tablet", note = null, stockCount = 20,
            ),
        )
        invalidateWidgetData()
        val d = loadWidgetData(app)
        val item = d.items.single { it.reminder.id == id }
        assertEquals(0xFFFB8C00L, d.color(item))
        assertTrue(d.total >= 1)
    }

    @Test fun ringBitmap_hasTheRequestedSize() {
        val bmp = ringBitmap(app, 88.dp, 10.dp, 0.4f)
        val px = (88 * app.resources.displayMetrics.density).toInt()
        assertEquals(px, bmp.width)
        assertEquals(px, bmp.height)
    }

    @Test fun liveData_followsADoneTappedOnTheWidget() = runTest {
        val c = app.container
        val today = LocalDate.now(c.clock)
        val slot = LocalTime.of(23, 57)
        val id = c.repository.upsert(
            Reminder(
                title = "Su iç", categoryId = 1, recurrence = Recurrence.Daily, times = listOf(slot),
                startDate = today, endDate = null, pausedUntil = null, persistentAlarm = false, dose = null, note = null, stockCount = null,
            ),
        )
        val flow = widgetDataFlow(app)
        val before = flow.first().items.single { it.reminder.id == id }
        assertEquals(null, before.status)
        markDoneFromWidget(
            app,
            androidx.glance.action.actionParametersOf(
                WidgetKeys.reminderId to id, WidgetKeys.minute to 23 * 60 + 57, WidgetKeys.epochDay to today.toEpochDay(),
            ),
        )
        val after = flow.first().items.single { it.reminder.id == id }
        assertEquals(org.hatirlatici.domain.model.DoseStatus.DONE, after.status)
        undoDoneFromWidget(
            app,
            androidx.glance.action.actionParametersOf(
                WidgetKeys.reminderId to id, WidgetKeys.minute to 23 * 60 + 57, WidgetKeys.epochDay to today.toEpochDay(),
            ),
        )
        assertTrue(flow.first().items.single { it.reminder.id == id }.status != org.hatirlatici.domain.model.DoseStatus.DONE)
    }
}
