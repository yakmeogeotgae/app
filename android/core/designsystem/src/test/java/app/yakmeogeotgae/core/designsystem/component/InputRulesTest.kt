package app.yakmeogeotgae.core.designsystem.component

import app.yakmeogeotgae.core.designsystem.LightAppColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalTime

/** 입력 칸의 글자 수, 초대 코드 거르기, 흔들림, 시각 휠 [#14 AC-13, AC-14, AC-15, AC-12] */
@RunWith(RobolectricTestRunner::class) // 글자 수 세기가 android.icu를 쓴다
class InputRulesTest {
    @Test
    fun `30자 최대에서 29자와 30자는 넘지 않고 31자는 넘는다 #14 AC-13`() {
        assertFalse(FieldCounter.of("가".repeat(29), 30).isOver)
        assertFalse(FieldCounter.of("가".repeat(30), 30).isOver)

        val over = FieldCounter.of("가".repeat(31), 30)
        assertTrue(over.isOver)
        assertEquals("31/30", over.text)
    }

    @Test
    fun `글자 수는 최대를 넘을 때만 빨강이고 다른 입력 오류는 색을 바꾸지 않는다 #19 AC-18`() {
        assertFalse(FieldCounter(count = 2, limit = 30).isOver)
        assertFalse(FieldCounter(count = 29, limit = 30).isOver)
        assertFalse(FieldCounter(count = 30, limit = 30).isOver)
        assertTrue(FieldCounter(count = 31, limit = 30).isOver)
    }

    @Test
    fun `이모지와 풀어 쓴 한글은 iOS처럼 보이는 글자 하나를 한 글자로 센다 #14 AC-13`() {
        assertEquals(1, FieldCounter.of("\uD83D\uDC4D\uD83C\uDFFB", 30).count) // 피부색 붙은 엄지
        assertEquals(1, FieldCounter.of("\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", 30).count) // ZWJ 가족
        assertEquals(1, FieldCounter.of("\uD83C\uDDF0\uD83C\uDDF7", 30).count) // 국기
        assertEquals(1, FieldCounter.of("\u1100\u1161", 30).count) // NFD 가
        assertEquals(3, FieldCounter.of("콩이!", 30).count)
    }

    @Test
    fun `소문자는 대문자로 바꾸고 영문과 숫자만 남긴다 #14 AC-14`() {
        assertEquals("KG4A", CodeFilter.filter("kg-4 a"))
        assertEquals("", CodeFilter.filter("가나!@"))
    }

    @Test
    fun `6자 뒤의 글자는 버린다 #14 AC-14`() {
        assertEquals("ABC123", CodeFilter.filter("abc1234"))
    }

    @Test
    fun `6칸이 처음 찰 때 한 번만 완료한다 #14 AC-14`() {
        assertEquals("ABC123" to "ABC123", CodeFilter.change("ABC12", "abc123"))
        // 거른 값을 다시 넣거나 7자째를 넣어도 다시 완료하지 않는다.
        assertNull(CodeFilter.change("ABC123", "ABC123").second)
        assertEquals("ABC123" to null, CodeFilter.change("ABC123", "ABC1234"))
        assertNull(CodeFilter.change("ABC1", "ABC12").second)
    }

    @Test
    fun `동작 줄이기면 흔들지 않는다 #14 AC-15`() {
        assertTrue(ShakeRule.plays(reduceMotion = false))
        assertFalse(ShakeRule.plays(reduceMotion = true))
    }

    @Test
    fun `오류 칸은 miss, 지금 칸은 accent 테두리다 #14 AC-15`() {
        val c = LightAppColors
        assertEquals(c.miss, codeCellBorder(c, isError = true, isCurrent = true))
        assertEquals(c.accent, codeCellBorder(c, isError = false, isCurrent = true))
        assertNull(codeCellBorder(c, isError = false, isCurrent = false))
    }

    @Test
    fun `시각 휠은 오전 오후, 1~12시, 분을 시각으로 바꾼다 #14 AC-12`() {
        listOf(LocalTime.of(0, 5), LocalTime.of(11, 59), LocalTime.of(12, 0), LocalTime.of(20, 30)).forEach { time ->
            val back = TimeWheelIndex.time(TimeWheelIndex.period(time), TimeWheelIndex.hour(time), time.minute)
            assertEquals(time, back)
        }
        assertEquals(11, TimeWheelIndex.hour(LocalTime.of(0, 0)))
        assertEquals(1, TimeWheelIndex.period(LocalTime.of(12, 0)))
    }

    @Test
    fun `시각 휠의 시와 분은 끝에서 처음으로 이어진다 #163`() {
        val start = TimeWheelLoop.start(index = 0, size = 60)
        assertEquals(0, TimeWheelLoop.value(start, 60))
        assertEquals(59, TimeWheelLoop.value(start - 1, 60))
        assertEquals(1, TimeWheelLoop.value(start + 61, 60))
        // 분을 여러 바퀴 돌려도 끝에 닿지 않는다
        assertTrue(start > 60 * 100 && TimeWheelLoop.count(60) - start > 60 * 100)
    }

    @Test
    fun `꺼진 칩을 누르면 selection 햅틱이 울리고 켜진 칩을 다시 누르면 울리지 않는다 #46 12-motion 1절`() {
        assertTrue(ChoiceChipRules.playsHaptic(isSelected = false))
        assertFalse(ChoiceChipRules.playsHaptic(isSelected = true))
    }
}
