package com.blankscreen.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * A [Clock] whose zone is read from [ZoneId.systemDefault] on every call.
 * [Clock.systemDefaultZone] snapshots the zone at creation and ignores later
 * timezone changes.
 */
class SystemZoneClock(
    private val instantSource: Clock = Clock.systemUTC(),
) : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = instantSource.withZone(zone)

    override fun instant(): Instant = instantSource.instant()
}
