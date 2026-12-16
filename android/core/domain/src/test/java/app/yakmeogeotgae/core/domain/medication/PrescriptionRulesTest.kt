package app.yakmeogeotgae.core.domain.medication

import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PrescriptionRulesTest {
    private val friday = LocalDate.of(2026, 12, 4)

    @Test
    fun `양은 0보다 크고 999_9 이하, 소수 첫째 자리까지다 (RX-15)`() {
        fun invalid(reason: PrescriptionRules.AmountError) = PrescriptionRules.AmountResult.Invalid(reason)
        assertEquals(PrescriptionRules.AmountResult.Valid(0.5), PrescriptionRules.validate("0.5"))
        assertEquals(invalid(PrescriptionRules.AmountError.NOT_POSITIVE), PrescriptionRules.validate("0"))
        assertEquals(PrescriptionRules.AmountResult.Valid(0.1), PrescriptionRules.validate("0.1"))
        assertEquals(PrescriptionRules.AmountResult.Valid(999.8), PrescriptionRules.validate("999.8"))
        assertEquals(PrescriptionRules.AmountResult.Valid(999.9), PrescriptionRules.validate("999.9"))
        assertEquals(invalid(PrescriptionRules.AmountError.TOO_LARGE), PrescriptionRules.validate("1000.0"))
        assertEquals(invalid(PrescriptionRules.AmountError.TOO_PRECISE), PrescriptionRules.validate("0.25"))
        assertEquals(0.5, PrescriptionRules.stepped(0.5, up = false), 0.0)
        assertEquals(1.5, PrescriptionRules.stepped(1.0, up = true), 0.0)
    }

    @Test
    fun `밤 11시부터 늦은 시각이다 (DOSE-14)`() {
        assertFalse(PrescriptionRules.isLateDoseTime(LocalTime.of(22, 59)))
        assertTrue(PrescriptionRules.isLateDoseTime(LocalTime.of(23, 0)))
        assertTrue(PrescriptionRules.isLateDoseTime(LocalTime.of(23, 1)))
    }

    @Test
    fun `매달 31일은 짧은 달의 마지막 날이다 (RX-11)`() {
        val april = LocalDate.of(2027, 4, 30)
        assertTrue(RepeatRule.MonthlyDay(31).occurs(april, april))
        assertFalse(RepeatRule.MonthlyDay(31).occurs(april.minusDays(1), april))
    }

    @Test
    fun `요일과 며칠마다의 먹이는 날 (RX-11)`() {
        assertTrue(RepeatRule.Weekdays(listOf(Weekday.FRIDAY)).occurs(friday, friday))
        assertFalse(RepeatRule.Weekdays(listOf(Weekday.SATURDAY)).occurs(friday, friday))
        assertEquals(friday.plusDays(2), RepeatRule.EveryNDays(2).nextDate(friday.plusDays(1), friday))
    }
}
