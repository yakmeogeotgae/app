package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.medication.DoseAmount
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.core.domain.time.KoreanTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class KoreanTimeTest {
    private val day = LocalDate.of(2026, 12, 4)

    private fun at(
        hour: Int,
        minute: Int,
    ) = KoreanTime.time(FamilyCalendar.instant(day, LocalTime.of(hour, minute)))

    @Test
    fun `시각은 오전, 낮 12시, 오후로 적는다 (#23 AC-1)`() {
        assertEquals("오전 0:30", at(0, 30))
        assertEquals("오전 8:00", at(8, 0))
        assertEquals("낮 12:00", at(12, 0))
        assertEquals("오후 7:05", at(19, 5))
    }

    @Test
    fun `날짜는 월, 일, 요일이다 (#23 AC-1)`() {
        assertEquals("12월 4일 금요일", KoreanTime.date(day))
        assertEquals("12월 6일 일요일", KoreanTime.date(day.plusDays(2)))
    }

    @Test
    fun `양은 뒤의 0 없이 적는다 (#23 AC-1, RX-15)`() {
        assertEquals("1", DoseAmount.text(1.0))
        assertEquals("0.5", DoseAmount.text(0.5))
        assertEquals("0.25", DoseAmount.text(0.25))
    }
}
