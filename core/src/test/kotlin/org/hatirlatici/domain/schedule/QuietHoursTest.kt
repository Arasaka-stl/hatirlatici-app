package org.hatirlatici.domain.schedule

import org.hatirlatici.domain.model.Settings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class QuietHoursTest {
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)

    @Test fun quietHours_wrapsMidnight() {
        val s = Settings(quietStart = t(23), quietEnd = t(7))
        assertTrue(QuietHours.isQuiet(s, t(23, 30)))
        assertTrue(QuietHours.isQuiet(s, t(6, 45)))
        assertTrue(QuietHours.isQuiet(s, t(23)))
        assertFalse(QuietHours.isQuiet(s, t(7)))
        assertFalse(QuietHours.isQuiet(s, t(22, 59)))
    }

    @Test fun quietHours_sameDay() {
        val s = Settings(quietStart = t(13), quietEnd = t(15))
        assertTrue(QuietHours.isQuiet(s, t(14)))
        assertFalse(QuietHours.isQuiet(s, t(15)))
        assertFalse(QuietHours.isQuiet(s, t(12, 59)))
    }

    @Test fun quietHours_unset_neverQuiet() {
        assertFalse(QuietHours.isQuiet(Settings(), t(3)))
        assertFalse(QuietHours.isQuiet(Settings(quietStart = t(23)), t(23, 30)))
    }
}
