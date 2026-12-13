package org.hatirlatici.testing

import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class MutableClock(var now: LocalDateTime, private val zoneId: ZoneId = ZoneId.of("Europe/Istanbul")) : Clock() {
    override fun getZone(): ZoneId = zoneId
    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
    override fun instant(): Instant = now.atZone(zoneId).toInstant()
}
