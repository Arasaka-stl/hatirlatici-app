package org.hatirlatici.domain.time

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class LiveZoneClockTest {
    private val original = TimeZone.getDefault()
    @After fun restore() = TimeZone.setDefault(original)

    @Test fun zone_followsTheSystemZoneAfterItChanges() {
        val clock = LiveZoneClock()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul"))
        assertEquals("Europe/Istanbul", clock.zone.id)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
        assertEquals("Asia/Tokyo", clock.zone.id)
    }

    @Test fun instant_isNow() {
        val before = System.currentTimeMillis()
        val t = LiveZoneClock().millis()
        assert(t >= before && t <= System.currentTimeMillis())
    }
}
