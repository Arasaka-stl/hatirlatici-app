package org.hatirlatici.ui.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.today.TodayItem
import org.hatirlatici.testing.TestDeps
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class TodayViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun markDone_upcoming_createsDoneLog_updatesStock_andTodayFirePostsNothing() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val r0 = d.reminder().copy(stockCount = 20)
        val r = r0.copy(id = d.repo.upsert(r0))
        d.scheduler.scheduleReminder(r)
        val vm = TodayViewModel(d.repo, d.settings, d.engine, d.clock)
        vm.markDoneNow(TodayItem(r, LocalTime.of(9, 0), null))
        assertEquals(DoseStatus.DONE, d.repo.log(r.id, d.today, LocalTime.of(9, 0))!!.status)
        assertEquals(19, d.repo.get(r.id)!!.stockCount)
        d.clock.now = d.today.atTime(9, 0)
        d.engine.fire(r.id, 540, d.today.toEpochDay())
        assertEquals(DoseStatus.DONE, d.repo.log(r.id, d.today, LocalTime.of(9, 0))!!.status)
        assertEquals(0, org.robolectric.Shadows.shadowOf(d.app.getSystemService(android.app.NotificationManager::class.java))
            .allNotifications.count { it.channelId != org.hatirlatici.alarm.Notifier.CH_STOCK })
        d.close()
    }
}
