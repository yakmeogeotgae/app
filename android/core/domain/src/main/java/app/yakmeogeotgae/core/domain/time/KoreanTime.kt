package app.yakmeogeotgae.core.domain.time

import java.time.Instant
import java.time.LocalDate

/**
 * 화면에 보일 시각과 날짜의 글자. 가족 시간대(Asia/Seoul)로 계산한다(04 7절).
 * 시각은 `오전 8:00`, `낮 12:00`, `오후 7:00`이다. 0시대는 `오전 0:30`이다. iOS `KoreanTime`과 같다.
 */
object KoreanTime {
    private val weekdays = listOf("월", "화", "수", "목", "금", "토", "일")

    fun time(instant: Instant): String {
        val time = instant.atZone(FamilyCalendar.zone).toLocalTime()
        val minute = time.minute.toString().padStart(2, '0')
        return when {
            time.hour < 12 -> "오전 ${time.hour}:$minute"
            time.hour == 12 -> "낮 12:$minute"
            else -> "오후 ${time.hour - 12}:$minute"
        }
    }

    /** `12월 4일 금요일` */
    fun date(day: LocalDate): String = "${day.monthValue}월 ${day.dayOfMonth}일 ${weekdays[day.dayOfWeek.ordinal]}요일"
}
