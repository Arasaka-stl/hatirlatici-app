package org.hatirlatici.ui

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.testing.TestDeps
import org.hatirlatici.ui.edit.EditReminderScreen
import org.hatirlatici.ui.edit.EditReminderViewModel
import org.hatirlatici.ui.today.TodayScreen
import org.hatirlatici.ui.today.TodayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class StockDisplayTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @After fun tearDown() = scope.cancel()

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun today_showsRemainingCount_andItGoesDownWhenDone() {
        val d = TestDeps(scope, tmp.root)
        val id = runBlocking {
            val vitamin = d.repo.categories().first { it.key == "vitamin" }
            d.repo.upsert(d.reminder(LocalTime.of(9, 0)).copy(title = "D vitamini", categoryId = vitamin.id, stockCount = 30, dose = "1 tablet", note = "Kahvaltıdan sonra"))
        }
        val vm = TodayViewModel(d.repo, d.settings, d.engine, d.clock)
        compose.setContent { TodayScreen(vm, showPermissionBanner = false, onFixPermissions = {}) }
        waitForText("Kalan: 30 adet")
        compose.onNodeWithText("1 tablet").assertExists()
        compose.onNodeWithText("Kahvaltıdan sonra").assertExists()
        compose.onNodeWithTag("done_${id}_540").performClick()
        waitForText("Kalan: 29 adet")
        assertEquals(29, runBlocking { d.repo.get(id)!!.stockCount })
        d.close()
    }

    @Test fun today_doneByMistake_canBeUndone_fromTheBar_andFromTheDose() {
        val d = TestDeps(scope, tmp.root)
        val id = runBlocking {
            val vitamin = d.repo.categories().first { it.key == "vitamin" }
            d.repo.upsert(d.reminder(LocalTime.of(9, 0)).copy(title = "D vitamini", categoryId = vitamin.id, stockCount = 30, dose = "1 tablet"))
        }
        val vm = TodayViewModel(d.repo, d.settings, d.engine, d.clock)
        compose.setContent { TodayScreen(vm, showPermissionBanner = false, onFixPermissions = {}) }
        waitForText("Kalan: 30 adet")
        val barUndo = hasText("Geri al") and hasAnyAncestor(hasTestTag("undo_bar"))

        // From the bar shown right after pressing.
        compose.onNodeWithTag("done_${id}_540").performClick()
        waitForText("Kalan: 29 adet")
        compose.waitUntil(5_000) { compose.onAllNodes(barUndo).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(barUndo).performClick()
        waitForText("Kalan: 30 adet")
        assertEquals(30, runBlocking { d.repo.get(id)!!.stockCount })

        // From the done dose itself, any time later.
        compose.onNodeWithTag("done_${id}_540").performClick()
        waitForText("Kalan: 29 adet")
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("undo_${id}_540")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("undo_${id}_540").performScrollTo().performClick()
        waitForText("Kalan: 30 adet")
        assertEquals(30, runBlocking { d.repo.get(id)!!.stockCount })
        d.close()
    }

    @Test fun edit_vitaminCategory_showsDoseAndStockFields() {
        val d = TestDeps(scope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        compose.setContent { EditReminderScreen(vm, 0L, -1) {} }
        waitForText("Vitamin")
        compose.onNodeWithText("Vitamin").performClick()
        waitForText("Kutudaki adet")
        compose.onNodeWithText("Kutudaki adet").performScrollTo().assertExists()
        d.close()
    }
}
