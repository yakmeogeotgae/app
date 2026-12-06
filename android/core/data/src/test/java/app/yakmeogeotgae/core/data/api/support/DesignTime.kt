package app.yakmeogeotgae.core.data.api.support

import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** 시안(App-2-Home)의 날과 시각 */
object DesignTime {
    val day: LocalDate = LocalDate.of(2026, 12, 4)

    fun at(
        hour: Int,
        minute: Int,
        second: Int = 0,
    ): Instant = FamilyCalendar.instant(day, LocalTime.of(hour, minute, second))

    /** 오후 8:10 */
    val now: Instant = at(20, 10)

    fun fixed(instant: Instant = now): Clock = Clock.fixed(instant, ZoneOffset.UTC)
}
