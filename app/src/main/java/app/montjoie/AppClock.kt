package app.montjoie

import app.montjoie.location.DemoMode
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.Instant

/** The time used for sun, moon and countdowns: real time, or the demo clock in demo mode. */
object AppClock {
    fun millis(): Long = System.currentTimeMillis() + DemoMode.clockOffsetMillis
    fun instant(): Instant = Instant.fromEpochMilliseconds(millis())
    fun zoned(): ZonedDateTime = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis()), ZoneId.systemDefault())

    /** The time shown on the night sky: real time, or a night-time demo clock in demo mode. */
    fun skyInstant(): Instant = Instant.fromEpochMilliseconds(System.currentTimeMillis() + DemoMode.skyClockOffsetMillis)
}
