package app.yakmeogeotgae.core.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 가족의 시간대(Asia/Seoul). 기기의 시간대는 쓰지 않는다(04 7절). */
object FamilyCalendar {
    val zone: ZoneId = ZoneId.of("Asia/Seoul")

    /** 그 시각이 속한 가족 시간대의 날짜 */
    fun date(instant: Instant): LocalDate = instant.atZone(zone).toLocalDate()

    /** 그날 0시 */
    fun startOfDay(date: LocalDate): Instant = date.atStartOfDay(zone).toInstant()

    /** 그날의 하루 중 시각 */
    fun instant(
        date: LocalDate,
        time: LocalTime,
    ): Instant = date.atTime(time).atZone(zone).toInstant()
}
