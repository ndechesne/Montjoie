package app.montjoie

import app.montjoie.location.DemoMode
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** The time used for sun, moon and countdowns: real time, or the demo clock in demo mode. */
object AppClock {
    fun millis(): Long = System.currentTimeMillis() + DemoMode.clockOffsetMillis
    fun instant(): Instant = Instant.ofEpochMilli(millis())
    fun zoned(): ZonedDateTime = ZonedDateTime.ofInstant(instant(), ZoneId.systemDefault())
}
