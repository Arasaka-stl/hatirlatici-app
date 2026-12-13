package org.hatirlatici.domain.time

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * System clock whose zone is read on every call. Clock.systemDefaultZone() captures the zone once, so after
 * the phone changes time zone (travel) every alarm would still be computed in the old zone.
 */
class LiveZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = Clock.system(zone)
    override fun instant(): Instant = Instant.now()
    override fun millis(): Long = System.currentTimeMillis()
}
