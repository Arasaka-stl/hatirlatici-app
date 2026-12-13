package org.hatirlatici.compat

import android.content.Context
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.R
import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.testing.TestDeps
import org.hatirlatici.ui.common.displayName
import org.hatirlatici.ui.edit.EditReminderScreen
import org.hatirlatici.ui.edit.EditReminderViewModel
import org.hatirlatici.ui.reminders.RecurrenceText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

// Real text measuring (the default fake one never wraps text, so nothing could grow).
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(AndroidJUnit4::class)
class LanguageTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @After fun tearDown() = scope.cancel()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Config(qualifiers = "en")
    @Test fun english_phone_getsEnglishTexts() {
        val res = ctx.resources
        assertEquals("Today", res.getString(R.string.tab_today))
        assertEquals("1 reminder", res.getQuantityString(R.plurals.reminders_count, 1, 1))
        assertEquals("3 reminders", res.getQuantityString(R.plurals.reminders_count, 3, 3))
        assertEquals("Mon, Wed 09:00", RecurrenceText.summary(res, Recurrence.Weekly(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY)), listOf(LocalTime.of(9, 0))))
        assertEquals("Every 3 days 09:00", RecurrenceText.summary(res, Recurrence.EveryNDays(3), listOf(LocalTime.of(9, 0))))
        assertEquals("Once · December 9 09:00", RecurrenceText.summary(res, Recurrence.Once, listOf(LocalTime.of(9, 0)), LocalDate.of(2026, 12, 9)))
    }

    @Test fun turkish_isTheDefault() {
        val res = ctx.resources
        assertEquals("Bugün", res.getString(R.string.tab_today))
        assertEquals("Bir kez · 9 Aralık 09:00", RecurrenceText.summary(res, Recurrence.Once, listOf(LocalTime.of(9, 0)), LocalDate.of(2026, 12, 9)))
    }

    @Config(qualifiers = "de")
    @Test fun otherLanguages_fallBackToTurkish() {
        assertEquals("Bugün", ctx.resources.getString(R.string.tab_today))
    }

    @Config(qualifiers = "en")
    @Test fun builtInCategories_followTheLanguage_untilRenamed() {
        val res = ctx.resources
        assertEquals("Medicine", Category(name = "İlaç", colorArgb = 0, icon = "", key = "medication").displayName(res))
        assertEquals("Pills", Category(name = "Pills", colorArgb = 0, icon = "", key = "medication").displayName(res))
        assertEquals("Okuma", Category(name = "Okuma", colorArgb = 0, icon = "").displayName(res))
    }

    /** A small phone with the biggest system font: the repeat choices grow and stay the same height. */
    @Config(qualifiers = "en-w320dp-h640dp")
    @Test fun editScreen_bigFont_smallPhone_choicesGrowTogether() {
        val d = TestDeps(scope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        compose.setContent {
            // The phone's biggest font size (Android 14+ allows 200%).
            val base = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density, 2f),
            ) { EditReminderScreen(vm, 0L, -1) {} }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("repeat_once")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Days of the week").assertExists()
        // Unclipped: with big text the row sits below the first screenful.
        val boxes = listOf("repeat_daily", "repeat_weekly", "repeat_every_n", "repeat_once").map { compose.onNodeWithTag(it).getUnclippedBoundsInRoot() }
        // Two per row now; each row's pair is the same height and the long label made its row grow.
        assertEquals(boxes[0].height.value, boxes[1].height.value, 0.5f)
        assertEquals(boxes[2].height.value, boxes[3].height.value, 0.5f)
        assertTrue("grew past 56dp: ${boxes[1].height}", boxes[1].height.value > 56f)
        assertEquals("two per row", boxes[0].top.value, boxes[1].top.value, 0.5f)
        d.close()
    }
}
