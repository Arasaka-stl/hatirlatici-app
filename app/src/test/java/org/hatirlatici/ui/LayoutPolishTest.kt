package org.hatirlatici.ui

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.testing.TestDeps
import org.hatirlatici.ui.edit.EditReminderScreen
import org.hatirlatici.ui.edit.EditReminderViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LayoutPolishTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @After fun tearDown() = scope.cancel()

    @Test fun repeatOptions_areTheSameSize_andSayXGundeBir() {
        val d = TestDeps(scope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        compose.setContent { EditReminderScreen(vm, 0L, -1) {} }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagExists("repeat_every_n") }
        compose.onNodeWithText("X günde bir").assertExists()
        compose.onNodeWithText("Sadece 1 defa").assertExists()
        val boxes = listOf("repeat_daily", "repeat_weekly", "repeat_every_n", "repeat_once").map { compose.onNodeWithTag(it).getBoundsInRoot() }
        boxes.forEach {
            // Weights split the row into fractional pixels; within 1 dp counts as the same size.
            assertEquals("width", boxes[0].width.value, it.width.value, 1f)
            assertEquals("height", boxes[0].height.value, it.height.value, 0.5f)
        }
        d.close()
    }

    @Test fun templateSheet_showsFourCards_andPicks() {
        var picked = -2
        compose.setContent { TemplateSheet(onTemplate = { picked = it }, onBlank = { picked = -1 }) }
        listOf("template_0", "template_1", "template_2", "template_3", "template_blank").forEach { compose.onNodeWithTag(it).assertExists() }
        compose.onNodeWithText("Vitamin").assertExists()
        compose.onNodeWithText("Her gün · günde 4 kez").assertExists()
        compose.onNodeWithTag("template_1").performClick()
        assertEquals(1, picked)
        compose.onNodeWithTag("template_blank").performClick()
        assertEquals(-1, picked)
    }

    @Test fun emptyRemindersScreen_showsTheChoicesInline() {
        val d = TestDeps(scope, tmp.root)
        val vm = org.hatirlatici.ui.reminders.RemindersViewModel(d.repo, d.scheduler, d.clock)
        var picked = -2
        compose.setContent { org.hatirlatici.ui.reminders.RemindersScreen(vm, onOpen = {}, onTemplate = { picked = it }, onBlank = { picked = -1 }) }
        compose.waitUntil(5_000) { compose.onAllNodesWithTagExists("reminders_empty") }
        compose.onNodeWithText("Ne hatırlatayım?").assertExists()
        compose.onNodeWithTag("template_0").performClick()
        assertEquals(0, picked)
        d.close()
    }

    @Test fun remindersScreen_withAReminder_showsTheListNotTheChoices() {
        val d = TestDeps(scope, tmp.root)
        kotlinx.coroutines.runBlocking { d.repo.upsert(d.reminder()) }
        val vm = org.hatirlatici.ui.reminders.RemindersViewModel(d.repo, d.scheduler, d.clock)
        compose.setContent { org.hatirlatici.ui.reminders.RemindersScreen(vm, onOpen = {}, onTemplate = {}, onBlank = {}) }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Kalsiyum")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ne hatırlatayım?").assertDoesNotExist()
        d.close()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagExists(tag: String): Boolean =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
}
