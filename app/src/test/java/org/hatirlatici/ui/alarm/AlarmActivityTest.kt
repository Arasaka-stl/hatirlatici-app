package org.hatirlatici.ui.alarm

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.alarm.DoseActions
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class AlarmActivityTest {
    @get:Rule val compose = createComposeRule()

    private val reminder = Reminder(
        id = 3, title = "Kalsiyum", categoryId = 1, recurrence = Recurrence.Daily, times = listOf(LocalTime.of(9, 0)),
        startDate = LocalDate.of(2026, 12, 1), endDate = null, pausedUntil = null, persistentAlarm = true,
        dose = "1 tablet", note = "tok karnına", stockCount = null,
    )

    @Test fun shows_title_dose_note() {
        compose.setContent { AlarmScreen(reminder, "09:00", {}, {}) }
        compose.onNodeWithText("Kalsiyum").assertExists()
        compose.onNodeWithText("1 tablet").assertExists()
        compose.onNodeWithText("tok karnına").assertExists()
        compose.onNodeWithText("09:00").assertExists()
    }

    @Test fun buttons_invokeCallbacks() {
        var done = 0
        var snooze = 0
        compose.setContent { AlarmScreen(reminder, "09:00", { done++ }, { snooze++ }) }
        compose.onNodeWithTag("alarm_done").performClick()
        compose.onNodeWithTag("alarm_snooze").performClick()
        assertEquals(1, done)
        assertEquals(1, snooze)
    }

    @Test fun activity_tapDone_sendsActionDone_andFinishes() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val intent = Intent(app, AlarmActivity::class.java)
            .putExtra(DoseActions.EXTRA_REMINDER_ID, 3L)
            .putExtra(DoseActions.EXTRA_MINUTE, 540)
            .putExtra(DoseActions.EXTRA_EPOCH_DAY, 20430L)
        ActivityScenario.launch<AlarmActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<android.view.View>(android.R.id.content)
                val method = AlarmActivity::class.java.getDeclaredMethod(
                    "send", String::class.java, Long::class.javaPrimitiveType, Int::class.javaPrimitiveType, Long::class.javaPrimitiveType,
                )
                method.isAccessible = true
                method.invoke(activity, DoseActions.ACTION_DONE, 3L, 540, 20430L)
                val sent = shadowOf(app).broadcastIntents.last()
                assertEquals(DoseActions.ACTION_DONE, sent.action)
                assertEquals(540, sent.getIntExtra(DoseActions.EXTRA_MINUTE, -1))
                assertTrue(activity.isFinishing)
            }
        }
    }
}
